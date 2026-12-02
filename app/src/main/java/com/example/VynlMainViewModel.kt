/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vynl.core.data.library.LibraryRepository
import com.vynl.core.data.preferences.PlaybackPersistenceRepository
import com.vynl.core.data.preferences.ThemePreferencesRepository
import com.vynl.core.data.preferences.VynlAppPreferences
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.components.toDrawableRes
import com.vynl.core.designsystem.theme.extractDynamicAccentFromArtwork
import com.vynl.core.model.AudioFocusMode
import com.vynl.core.model.PlayerPanel
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.TrackItem
import com.vynl.core.model.UiDensity
import com.vynl.core.model.VynlPaletteId
import com.vynl.core.player.VynlPlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class VynlMainViewModel @Inject constructor(
    private val preferencesRepository: ThemePreferencesRepository,
    private val persistenceRepository: PlaybackPersistenceRepository,
    private val libraryRepository: LibraryRepository,
    private val playbackController: VynlPlaybackController,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    val preferences: StateFlow<VynlAppPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VynlAppPreferences()
        )

    val playerState: StateFlow<PlayerShellState> = playbackController.playerState

    private val defaultLiked = VynlShowcaseCatalog.tracks.filter { it.isLiked }.map { it.id }.toSet()
    val likedTrackIds: StateFlow<Set<String>> = persistenceRepository.observeLikedTrackIds()
        .map { persisted -> if (persisted.isEmpty()) defaultLiked else persisted }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = defaultLiked
        )

    val pinnedPlaylists: StateFlow<List<PlaylistItem>> = libraryRepository.observePlaylists()
        .map { playlists ->
            val pinned = playlists.filter { it.isPinnedToHome }
            val chosen = if (pinned.isNotEmpty()) pinned else playlists.take(4)
            if (chosen.isNotEmpty()) chosen.map { it.toPlaylistItem() } else VynlShowcaseCatalog.playlists
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VynlShowcaseCatalog.playlists
        )

    val recentTracks: StateFlow<List<TrackItem>> = libraryRepository.observeListeningHistory()
        .map { history ->
            val distinct = history.distinctBy { it.track.id }.map { it.track }
            distinct.ifEmpty { VynlShowcaseCatalog.tracks.take(3) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VynlShowcaseCatalog.tracks.take(3)
        )

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    private val _dynamicAccentColor = MutableStateFlow<Color?>(null)
    val dynamicAccentColor: StateFlow<Color?> = _dynamicAccentColor.asStateFlow()

    init {
        viewModelScope.launch { libraryRepository.ensureSeeded() }
        observeCurrentTrackForPalette()
    }

    fun selectTrack(track: TrackItem, queueContext: List<TrackItem>? = null) {
        playbackController.playTrack(track, queueContext)
    }

    fun playNext(track: TrackItem) {
        playbackController.playNext(track)
    }

    fun addToQueue(track: TrackItem) {
        playbackController.addToQueue(track)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playbackController.moveQueueItem(fromIndex, toIndex)
    }

    fun removeQueueItem(index: Int) {
        playbackController.removeQueueItem(index)
    }

    fun clearQueue() {
        playbackController.clearQueue()
        _isPlayerExpanded.value = false
    }

    fun togglePlayPause() {
        playbackController.togglePlayPause()
    }

    fun skipNext() {
        playbackController.skipNext()
    }

    fun skipPrevious() {
        playbackController.skipPrevious()
    }

    fun seekToFraction(fraction: Float) {
        playbackController.seekToFraction(fraction)
    }

    fun seekBySeconds(deltaSeconds: Int) {
        playbackController.seekBySeconds(deltaSeconds)
    }

    fun toggleLike(trackId: String) {
        val currentlyLiked = trackId in likedTrackIds.value
        viewModelScope.launch {
            if (currentlyLiked) {
                libraryRepository.setLikedById(trackId, false)
            } else {
                likedTrackIds.value.forEach { existingId ->
                    libraryRepository.setLikedById(existingId, true)
                }
                libraryRepository.setLikedById(trackId, true)
            }
        }
    }

    fun toggleShuffle() {
        playbackController.toggleShuffle()
    }

    fun cycleRepeat() {
        playbackController.cycleRepeat()
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackController.setPlaybackSpeed(speed)
    }

    fun selectPlayerPanel(panel: PlayerPanel) {
        playbackController.selectPlayerPanel(panel)
    }

    fun selectSleepTimer(minutes: Int?) {
        playbackController.selectSleepTimer(minutes)
    }

    fun dismissPlaybackError() {
        playbackController.dismissError()
    }

    fun expandPlayer() {
        _isPlayerExpanded.value = true
    }

    fun minimizePlayer() {
        _isPlayerExpanded.value = false
    }

    fun setSurfaceMode(mode: SurfaceMode) {
        viewModelScope.launch { preferencesRepository.setSurfaceMode(mode) }
    }

    fun setPalette(paletteId: VynlPaletteId) {
        viewModelScope.launch { preferencesRepository.setPalette(paletteId) }
    }

    fun setDynamicArtColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicArtColor(enabled) }
    }

    fun setDensity(density: UiDensity) {
        viewModelScope.launch { preferencesRepository.setDensity(density) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAnimationsEnabled(enabled) }
    }

    fun setDiscoveryEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDiscoveryEnabled(enabled) }
    }

    fun setLocalNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setLocalNotificationsEnabled(enabled) }
    }

    fun setAudioFocusMode(mode: AudioFocusMode) {
        viewModelScope.launch { preferencesRepository.setAudioFocusMode(mode) }
    }

    fun setPauseOnHeadphoneUnplug(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPauseOnHeadphoneUnplug(enabled) }
    }

    fun setBluetoothAutoResume(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBluetoothAutoResume(enabled) }
    }

    private fun observeCurrentTrackForPalette() {
        viewModelScope.launch {
            playerState
                .map { it.currentTrack }
                .distinctUntilChangedBy { track -> "${track?.id}:${track?.artworkUrl}" }
                .collect { track ->
                    if (track == null) {
                        _dynamicAccentColor.value = null
                    } else {
                        _dynamicAccentColor.value = extractDynamicAccentFromArtwork(
                            context = appContext,
                            artworkUrl = track.artworkUrl,
                            fallbackDrawableRes = track.artwork.toDrawableRes()
                        )
                    }
                }
        }
    }
}
