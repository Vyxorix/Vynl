/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.player.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.vynl.core.data.preferences.PlaybackPersistenceRepository
import com.vynl.core.data.preferences.ThemePreferencesRepository
import com.vynl.core.model.RepeatMode
import com.vynl.core.model.TrackItem
import com.vynl.core.player.VynlAudioFocusManager
import com.vynl.core.player.VynlMediaItemMapper
import com.vynl.core.player.VynlResolvingDataSourceFactory
import com.vynl.core.source.MusicSourceRegistry
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

@OptIn(UnstableApi::class)
@AndroidEntryPoint
class VynlMediaLibraryService : MediaLibraryService() {

    @Inject
    lateinit var sourceRegistry: MusicSourceRegistry

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var persistenceRepository: PlaybackPersistenceRepository

    @Inject
    lateinit var preferencesRepository: ThemePreferencesRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var player: ExoPlayer
    private lateinit var audioFocusManager: VynlAudioFocusManager
    private lateinit var audioManager: AudioManager
    private var mediaLibrarySession: MediaLibrarySession? = null
    private var positionPersistJob: Job? = null
    private var bluetoothAutoResumeEnabled: Boolean = true
    private var pauseOnHeadphoneUnplugEnabled: Boolean = true
    private var initialDeviceCallbackSkipped: Boolean = false
    private var pausedByOutputDisconnect: Boolean = false

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            if (!initialDeviceCallbackSkipped) {
                initialDeviceCallbackSkipped = true
                return
            }
            if (!bluetoothAutoResumeEnabled) return
            val hasBtOrHeadset = addedDevices.any { it.isBluetoothOrHeadsetOutput() }
            if (hasBtOrHeadset && player.mediaItemCount > 0 && !player.isPlaying) {
                if (pausedByOutputDisconnect || player.playbackState == Player.STATE_READY) {
                    pausedByOutputDisconnect = false
                    if (audioFocusManager.requestFocus()) {
                        player.playWhenReady = true
                        player.play()
                    }
                }
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            val removedAudio = removedDevices.any { it.isBluetoothOrHeadsetOutput() }
            if (removedAudio && player.isPlaying) {
                pausedByOutputDisconnect = true
                if (pauseOnHeadphoneUnplugEnabled) {
                    player.pause()
                }
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                pausedByOutputDisconnect = false
                audioFocusManager.requestFocus()
                startPeriodicPositionPersist()
            } else {
                stopPeriodicPositionPersist()
                persistCurrentState()
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) {
                pausedByOutputDisconnect = true
            }
            if (playWhenReady) {
                audioFocusManager.requestFocus()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            persistCurrentState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            persistCurrentState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            persistCurrentState()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            persistCurrentState()
        }

        override fun onPlayerError(error: PlaybackException) {
            stopPeriodicPositionPersist()
            persistCurrentState()
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val dataSourceFactory = VynlResolvingDataSourceFactory(
            context = applicationContext,
            okHttpClient = okHttpClient,
            sourceRegistry = sourceRegistry
        )
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, false)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        audioFocusManager = VynlAudioFocusManager(
            context = this,
            onSetVolume = { volume -> player.volume = volume },
            onPause = { player.pause() },
            onResume = { player.play() },
            isCurrentlyPlaying = { player.isPlaying }
        )

        player.addListener(playerListener)
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)

        val sessionBuilder = MediaLibrarySession.Builder(this, player, VynlSessionCallback())
        createLaunchPendingIntent()?.let { sessionBuilder.setSessionActivity(it) }
        mediaLibrarySession = sessionBuilder.build()

        observePlaybackPreferences()
        restoreSavedQueueIfEmpty()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaLibrarySession

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistCurrentState()
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopPeriodicPositionPersist()
        persistCurrentState()
        audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        audioFocusManager.abandonFocus()
        player.removeListener(playerListener)
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        player.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observePlaybackPreferences() {
        serviceScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                audioFocusManager.setAudioFocusMode(prefs.audioFocusMode)
                bluetoothAutoResumeEnabled = prefs.bluetoothAutoResume
                pauseOnHeadphoneUnplugEnabled = prefs.pauseOnHeadphoneUnplug
                player.setHandleAudioBecomingNoisy(prefs.pauseOnHeadphoneUnplug)
            }
        }
    }

    private fun restoreSavedQueueIfEmpty() {
        serviceScope.launch {
            if (player.mediaItemCount > 0) return@launch
            val snapshot = persistenceRepository.loadSnapshot() ?: return@launch
            if (snapshot.queue.isEmpty()) return@launch
            val mediaItems = snapshot.queue.map(VynlMediaItemMapper::toMediaItem)
            player.setMediaItems(mediaItems, snapshot.currentIndex, snapshot.positionMs)
            player.shuffleModeEnabled = snapshot.shuffleEnabled
            player.repeatMode = snapshot.repeatMode.toMedia3RepeatMode()
            player.setPlaybackSpeed(snapshot.playbackSpeed)
            player.prepare()
            player.playWhenReady = false
        }
    }

    private fun startPeriodicPositionPersist() {
        if (positionPersistJob?.isActive == true) return
        positionPersistJob = serviceScope.launch {
            while (isActive && player.isPlaying) {
                persistCurrentState()
                delay(PERSIST_INTERVAL_MS)
            }
        }
    }

    private fun stopPeriodicPositionPersist() {
        positionPersistJob?.cancel()
        positionPersistJob = null
    }

    private fun persistCurrentState() {
        if (!::player.isInitialized) return
        val items = buildList<TrackItem> {
            for (idx in 0 until player.mediaItemCount) {
                VynlMediaItemMapper.fromMediaItem(player.getMediaItemAt(idx))?.let(::add)
            }
        }
        val currentIndex = player.currentMediaItemIndex.coerceAtLeast(0)
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val isPlaying = player.isPlaying
        val shuffleEnabled = player.shuffleModeEnabled
        val repeatMode = player.repeatMode.toDomainRepeatMode()
        val speed = player.playbackParameters.speed

        serviceScope.launch(Dispatchers.IO) {
            if (items.isNotEmpty()) {
                persistenceRepository.saveQueue(items)
            }
            persistenceRepository.saveSession(
                currentIndex = currentIndex,
                positionMs = positionMs,
                isPlaying = isPlaying,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                playbackSpeed = speed
            )
        }
    }

    private fun createLaunchPendingIntent(): PendingIntent? {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        launchIntent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        return PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private inner class VynlSessionCallback : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootMetadata = MediaMetadata.Builder()
                .setTitle("Vynl")
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .build()
            val rootItem = MediaItem.Builder()
                .setMediaId(ROOT_MEDIA_ID)
                .setMediaMetadata(rootMetadata)
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            if (parentId != ROOT_MEDIA_ID) {
                return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params))
            }
            val items = buildList {
                for (i in 0 until player.mediaItemCount) {
                    add(player.getMediaItemAt(i))
                }
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = serviceScope.future {
            val snapshot = persistenceRepository.loadSnapshot()
            if (snapshot == null || snapshot.queue.isEmpty()) {
                MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L)
            } else {
                player.shuffleModeEnabled = snapshot.shuffleEnabled
                player.repeatMode = snapshot.repeatMode.toMedia3RepeatMode()
                player.setPlaybackSpeed(snapshot.playbackSpeed)
                val items = snapshot.queue.map(VynlMediaItemMapper::toMediaItem)
                MediaSession.MediaItemsWithStartPosition(items, snapshot.currentIndex, snapshot.positionMs)
            }
        }
    }

    companion object {
        private const val ROOT_MEDIA_ID = "vynl_root"
        private const val PERSIST_INTERVAL_MS = 2_000L
    }
}

private fun AudioDeviceInfo.isBluetoothOrHeadsetOutput(): Boolean {
    if (!isSink) return false
    val basicMatch = type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
        type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
        type == AudioDeviceInfo.TYPE_USB_HEADSET
    if (basicMatch) return true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER) {
            return true
        }
    }
    return false
}

internal fun RepeatMode.toMedia3RepeatMode(): Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
}

internal fun Int.toDomainRepeatMode(): RepeatMode = when (this) {
    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
    else -> RepeatMode.OFF
}
