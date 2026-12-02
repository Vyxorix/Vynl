/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.player

import android.content.ComponentName
import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.vynl.core.data.library.LibraryRepository
import com.vynl.core.data.preferences.PlaybackPersistenceRepository
import com.vynl.core.data.preferences.ThemePreferencesRepository
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.model.PlayerPanel
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.RepeatMode
import com.vynl.core.model.TrackItem
import com.vynl.core.player.service.VynlMediaLibraryService
import com.vynl.core.player.service.toDomainRepeatMode
import com.vynl.core.player.service.toMedia3RepeatMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Singleton
class VynlPlaybackController @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val persistenceRepository: PlaybackPersistenceRepository,
    private val preferencesRepository: ThemePreferencesRepository,
    private val libraryRepository: LibraryRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playerState = MutableStateFlow(
        PlayerShellState(
            currentTrack = null,
            queue = emptyList()
        )
    )
    val playerState: StateFlow<PlayerShellState> = _playerState.asStateFlow()

    private var controller: MediaController? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastRecordedHistoryTrackId: String? = null

    private val controllerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromController(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            val detail = error.cause?.message ?: error.message ?: "Unable to stream this track."
            _playerState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    playbackError = detail
                )
            }
        }
    }

    init {
        observeAudioPreferences()
        hydrateInitialStateAndConnect()
    }

    private fun observeAudioPreferences() {
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _playerState.update {
                    it.copy(
                        audioFocusMode = prefs.audioFocusMode,
                        pauseOnHeadphoneUnplug = prefs.pauseOnHeadphoneUnplug,
                        bluetoothAutoResume = prefs.bluetoothAutoResume
                    )
                }
            }
        }
    }

    private fun hydrateInitialStateAndConnect() {
        scope.launch {
            val snapshot = persistenceRepository.loadSnapshot()
            if (snapshot != null && snapshot.queue.isNotEmpty()) {
                val safeIdx = snapshot.currentIndex.coerceIn(0, snapshot.queue.lastIndex)
                _playerState.update {
                    it.copy(
                        queue = snapshot.queue,
                        currentIndex = safeIdx,
                        currentTrack = snapshot.queue[safeIdx],
                        positionSeconds = (snapshot.positionMs / 1_000L).toInt(),
                        isPlaying = false,
                        isShuffleEnabled = snapshot.shuffleEnabled,
                        repeatMode = snapshot.repeatMode,
                        playbackSpeed = snapshot.playbackSpeed
                    )
                }
            } else {
                val seedTracks = VynlShowcaseCatalog.tracks
                _playerState.update {
                    it.copy(
                        queue = seedTracks,
                        currentIndex = 0,
                        currentTrack = seedTracks.firstOrNull(),
                        positionSeconds = 0,
                        isPlaying = false
                    )
                }
            }
            connectToService()
        }
    }

    private suspend fun connectToService() {
        runCatching {
            val token = SessionToken(
                appContext,
                ComponentName(appContext, VynlMediaLibraryService::class.java)
            )
            val browser = MediaBrowser.Builder(appContext, token).buildAsync().await()
            controller = browser
            browser.addListener(controllerListener)
            if (browser.mediaItemCount > 0) {
                syncFromController(browser)
            } else {
                val current = _playerState.value
                if (current.queue.isNotEmpty()) {
                    val items = current.queue.map(VynlMediaItemMapper::toMediaItem)
                    val safeIdx = current.currentIndex.coerceIn(0, items.lastIndex)
                    val startMs = current.positionSeconds * 1_000L
                    browser.setMediaItems(items, safeIdx, startMs)
                    browser.shuffleModeEnabled = current.isShuffleEnabled
                    browser.repeatMode = current.repeatMode.toMedia3RepeatMode()
                    browser.setPlaybackSpeed(current.playbackSpeed)
                    browser.prepare()
                }
            }
            startPositionTicker()
        }
    }

    fun playTrack(track: TrackItem, queueContext: List<TrackItem>? = null) {
        val targetQueue = when {
            !queueContext.isNullOrEmpty() && queueContext.any { it.id == track.id } -> queueContext
            !queueContext.isNullOrEmpty() -> queueContext + track
            _playerState.value.queue.any { it.id == track.id } -> _playerState.value.queue
            else -> listOf(track) + _playerState.value.queue
        }
        val targetIndex = targetQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playQueue(targetQueue, targetIndex)
    }

    fun playQueue(tracks: List<TrackItem>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        _playerState.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIdx,
                currentTrack = tracks[safeIdx],
                positionSeconds = 0,
                durationSecondsOverride = null,
                isPlaying = true,
                isBuffering = true,
                playbackError = null
            )
        }
        persistQueueAndSession(tracks, safeIdx, positionMs = 0L, isPlaying = true)
        recordPlayHistoryIfChanged(tracks[safeIdx])

        controller?.let { mediaController ->
            val mediaItems = tracks.map(VynlMediaItemMapper::toMediaItem)
            mediaController.setMediaItems(mediaItems, safeIdx, 0L)
            mediaController.prepare()
            mediaController.play()
        }
    }

    fun playNext(track: TrackItem) {
        val current = _playerState.value
        val mutation = QueueReducer.playNext(current.queue, current.currentIndex, track)
        applyQueueMutation(mutation) { mediaController ->
            val insertPos = (mediaController.currentMediaItemIndex + 1)
                .coerceIn(0, mediaController.mediaItemCount)
            val existingIdx = findMediaItemIndex(mediaController, track.id)
            if (existingIdx >= 0 && existingIdx != mediaController.currentMediaItemIndex) {
                mediaController.moveMediaItem(existingIdx, insertPos.coerceAtMost(mediaController.mediaItemCount - 1))
            } else if (existingIdx < 0) {
                mediaController.addMediaItem(insertPos, VynlMediaItemMapper.toMediaItem(track))
            }
        }
    }

    fun addToQueue(track: TrackItem) {
        val current = _playerState.value
        val mutation = QueueReducer.addToQueue(current.queue, current.currentIndex, track)
        if (mutation.queue == current.queue) return
        applyQueueMutation(mutation) { mediaController ->
            mediaController.addMediaItem(VynlMediaItemMapper.toMediaItem(track))
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _playerState.value
        val mutation = QueueReducer.moveItem(current.queue, current.currentIndex, fromIndex, toIndex)
        applyQueueMutation(mutation) { mediaController ->
            if (fromIndex in 0 until mediaController.mediaItemCount &&
                toIndex in 0 until mediaController.mediaItemCount
            ) {
                mediaController.moveMediaItem(fromIndex, toIndex)
            }
        }
    }

    fun removeQueueItem(index: Int) {
        val current = _playerState.value
        val mutation = QueueReducer.removeItem(current.queue, current.currentIndex, index)
        if (mutation.queue.isEmpty()) {
            clearQueue()
            return
        }
        applyQueueMutation(mutation) { mediaController ->
            if (index in 0 until mediaController.mediaItemCount) {
                mediaController.removeMediaItem(index)
            }
        }
    }

    fun clearQueue() {
        _playerState.update {
            it.copy(
                queue = emptyList(),
                currentIndex = 0,
                currentTrack = null,
                isPlaying = false,
                isBuffering = false,
                positionSeconds = 0,
                durationSecondsOverride = null,
                playbackError = null
            )
        }
        controller?.clearMediaItems()
        scope.launch(Dispatchers.IO) {
            persistenceRepository.saveQueue(emptyList())
            persistenceRepository.saveSession(
                currentIndex = 0,
                positionMs = 0L,
                isPlaying = false,
                shuffleEnabled = _playerState.value.isShuffleEnabled,
                repeatMode = _playerState.value.repeatMode,
                playbackSpeed = _playerState.value.playbackSpeed
            )
        }
    }

    fun togglePlayPause() {
        val mediaController = controller
        if (mediaController != null && mediaController.mediaItemCount > 0) {
            if (mediaController.isPlaying) {
                mediaController.pause()
            } else {
                _playerState.update { it.copy(playbackError = null) }
                if (mediaController.playbackState == Player.STATE_IDLE) {
                    mediaController.prepare()
                }
                mediaController.play()
            }
        } else {
            _playerState.update { it.copy(isPlaying = !it.isPlaying, playbackError = null) }
        }
    }

    fun skipNext() {
        val mediaController = controller
        if (mediaController != null && mediaController.mediaItemCount > 0) {
            if (mediaController.hasNextMediaItem()) {
                mediaController.seekToNextMediaItem()
                mediaController.play()
            } else if (mediaController.mediaItemCount > 1) {
                mediaController.seekTo(0, 0L)
                mediaController.play()
            }
        } else {
            val current = _playerState.value
            if (current.queue.isEmpty()) return
            val nextIdx = (current.currentIndex + 1) % current.queue.size
            playQueue(current.queue, nextIdx)
        }
    }

    fun skipPrevious() {
        val mediaController = controller
        if (mediaController != null && mediaController.mediaItemCount > 0) {
            if (mediaController.currentPosition > 3_000L) {
                mediaController.seekTo(0L)
            } else if (mediaController.hasPreviousMediaItem()) {
                mediaController.seekToPreviousMediaItem()
            } else {
                mediaController.seekTo(mediaController.mediaItemCount - 1, 0L)
            }
            mediaController.play()
        } else {
            val current = _playerState.value
            if (current.queue.isEmpty()) return
            val prevIdx = if (current.currentIndex <= 0) current.queue.lastIndex else current.currentIndex - 1
            playQueue(current.queue, prevIdx)
        }
    }

    fun seekToFraction(fraction: Float) {
        val total = _playerState.value.effectiveDurationSeconds
        if (total <= 0) return
        val clamped = fraction.coerceIn(0f, 1f)
        val targetMs = (total * 1_000L * clamped).toLong()
        _playerState.update { it.copy(positionSeconds = (targetMs / 1_000L).toInt()) }
        controller?.seekTo(targetMs)
    }

    fun seekBySeconds(deltaSeconds: Int) {
        val current = _playerState.value
        val total = current.effectiveDurationSeconds.coerceAtLeast(1)
        val targetSec = (current.positionSeconds + deltaSeconds).coerceIn(0, total)
        _playerState.update { it.copy(positionSeconds = targetSec) }
        controller?.seekTo(targetSec * 1_000L)
    }

    fun toggleShuffle() {
        val newValue = !_playerState.value.isShuffleEnabled
        _playerState.update { it.copy(isShuffleEnabled = newValue) }
        controller?.shuffleModeEnabled = newValue
        persistCurrentSnapshot()
    }

    fun cycleRepeat() {
        val next = when (_playerState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _playerState.update { it.copy(repeatMode = next) }
        controller?.repeatMode = next.toMedia3RepeatMode()
        persistCurrentSnapshot()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _playerState.update { it.copy(playbackSpeed = clamped) }
        controller?.playbackParameters = PlaybackParameters(clamped)
        persistCurrentSnapshot()
    }

    fun selectPlayerPanel(panel: PlayerPanel) {
        _playerState.update { it.copy(activePanel = panel) }
    }

    fun selectSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        _playerState.update { it.copy(sleepTimerMinutes = minutes) }
        if (minutes != null && minutes > 0) {
            sleepTimerJob = scope.launch {
                delay(minutes * 60_000L)
                controller?.pause()
                _playerState.update { it.copy(isPlaying = false, sleepTimerMinutes = null) }
            }
        }
    }

    fun dismissError() {
        _playerState.update { it.copy(playbackError = null) }
    }

    private fun applyQueueMutation(mutation: QueueMutationResult, controllerAction: (MediaController) -> Unit) {
        val track = mutation.queue.getOrNull(mutation.currentIndex)
        _playerState.update {
            it.copy(
                queue = mutation.queue,
                currentIndex = mutation.currentIndex,
                currentTrack = track ?: it.currentTrack
            )
        }
        controller?.let(controllerAction)
        persistQueueAndSession(
            queue = mutation.queue,
            currentIndex = mutation.currentIndex,
            positionMs = (_playerState.value.positionSeconds * 1_000L),
            isPlaying = _playerState.value.isPlaying
        )
    }

    private fun syncFromController(player: Player) {
        val queue = buildList {
            for (i in 0 until player.mediaItemCount) {
                VynlMediaItemMapper.fromMediaItem(player.getMediaItemAt(i))?.let(::add)
            }
        }
        val index = player.currentMediaItemIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
        val currentTrack = queue.getOrNull(index)
        val rawDurationMs = player.duration
        val durationSec = if (rawDurationMs > 0L && rawDurationMs != Long.MIN_VALUE + 1) {
            (rawDurationMs / 1_000L).toInt()
        } else {
            null
        }
        val positionSec = (player.currentPosition.coerceAtLeast(0L) / 1_000L).toInt()
        val buffering = player.playbackState == Player.STATE_BUFFERING

        _playerState.update { existing ->
            existing.copy(
                queue = if (queue.isNotEmpty()) queue else existing.queue,
                currentIndex = if (queue.isNotEmpty()) index else existing.currentIndex,
                currentTrack = currentTrack ?: existing.currentTrack,
                isPlaying = player.isPlaying,
                isBuffering = buffering,
                positionSeconds = positionSec,
                durationSecondsOverride = durationSec,
                playbackSpeed = player.playbackParameters.speed,
                isShuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode.toDomainRepeatMode(),
                playbackError = if (player.isPlaying) null else existing.playbackError
            )
        }
        if (player.isPlaying && currentTrack != null) {
            recordPlayHistoryIfChanged(currentTrack)
        }
    }

    private fun recordPlayHistoryIfChanged(track: TrackItem) {
        if (lastRecordedHistoryTrackId == track.id) return
        lastRecordedHistoryTrackId = track.id
        scope.launch(Dispatchers.IO) {
            runCatching { libraryRepository.recordTrackPlayed(track) }
        }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val active = controller
                if (active != null && active.isPlaying) {
                    val posSec = (active.currentPosition.coerceAtLeast(0L) / 1_000L).toInt()
                    val durMs = active.duration
                    val durSec = if (durMs > 0L && durMs != androidx.media3.common.C.TIME_UNSET) {
                        (durMs / 1_000L).toInt()
                    } else {
                        null
                    }
                    _playerState.update {
                        it.copy(
                            positionSeconds = posSec,
                            durationSecondsOverride = durSec ?: it.durationSecondsOverride
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    private fun findMediaItemIndex(player: Player, trackId: String): Int {
        for (i in 0 until player.mediaItemCount) {
            if (player.getMediaItemAt(i).mediaId == trackId) return i
        }
        return -1
    }

    private fun persistCurrentSnapshot() {
        val current = _playerState.value
        persistQueueAndSession(
            queue = current.queue,
            currentIndex = current.currentIndex,
            positionMs = current.positionSeconds * 1_000L,
            isPlaying = current.isPlaying
        )
    }

    private fun persistQueueAndSession(
        queue: List<TrackItem>,
        currentIndex: Int,
        positionMs: Long,
        isPlaying: Boolean
    ) {
        val snapshot = _playerState.value
        scope.launch(Dispatchers.IO) {
            persistenceRepository.saveQueue(queue)
            persistenceRepository.saveSession(
                currentIndex = currentIndex,
                positionMs = positionMs,
                isPlaying = isPlaying,
                shuffleEnabled = snapshot.isShuffleEnabled,
                repeatMode = snapshot.repeatMode,
                playbackSpeed = snapshot.playbackSpeed
            )
        }
    }

    fun hasActiveTimeline(): Boolean = controller?.currentTimeline != Timeline.EMPTY
}
