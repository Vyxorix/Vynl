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

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.feature.search.SearchRoute
import com.vynl.feature.sources.SourcesSettingsRoute
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var jankStats: JankStats? = null

    private val jankFrameListener = JankStats.OnFrameListener { frameData ->
        if (BuildConfig.DEBUG && frameData.isJank) {
            Log.d(
                TAG,
                "Jank frame: durationMs=${frameData.frameDurationUiNanos / 1_000_000.0}, states=${frameData.states}"
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val metricsStateHolder = PerformanceMetricsState.getHolderForHierarchy(window.decorView)
        metricsStateHolder.state?.putState("Activity", "MainActivity")
        jankStats = JankStats.createAndTrack(window, jankFrameListener)

        setContent {
            val viewModel: VynlMainViewModel = hiltViewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val playerState by viewModel.playerState.collectAsStateWithLifecycle()
            val likedTrackIds by viewModel.likedTrackIds.collectAsStateWithLifecycle()
            val pinnedPlaylists by viewModel.pinnedPlaylists.collectAsStateWithLifecycle()
            val recentTracks by viewModel.recentTracks.collectAsStateWithLifecycle()
            val isPlayerExpanded by viewModel.isPlayerExpanded.collectAsStateWithLifecycle()
            val dynamicAccent by viewModel.dynamicAccentColor.collectAsStateWithLifecycle()
            val feedbackScope = rememberCoroutineScope()
            val stateHolder = remember { metricsStateHolder }

            LaunchedEffect(isPlayerExpanded, playerState.isPlaying) {
                stateHolder.state?.putState("PlayerExpanded", isPlayerExpanded.toString())
                stateHolder.state?.putState("PlaybackActive", playerState.isPlaying.toString())
            }

            VynlTheme(
                config = preferences.themeConfig,
                dynamicAccentColor = dynamicAccent
            ) {
                VynlAppShell(
                    uiState = VynlShellUiState(
                        preferences = preferences,
                        playerState = playerState,
                        likedTrackIds = likedTrackIds,
                        isPlayerExpanded = isPlayerExpanded,
                        isDebugBuild = BuildConfig.DEBUG,
                        pinnedPlaylists = pinnedPlaylists,
                        recentTracks = recentTracks
                    ),
                    callbacks = VynlShellCallbacks(
                        onTrackClick = { track -> viewModel.selectTrack(track) },
                        onPlayTrackInContext = { track, context -> viewModel.selectTrack(track, context) },
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        onMoveQueueItem = viewModel::moveQueueItem,
                        onRemoveQueueItem = viewModel::removeQueueItem,
                        onClearQueue = viewModel::clearQueue,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onNextClick = viewModel::skipNext,
                        onPreviousClick = viewModel::skipPrevious,
                        onSeekFraction = viewModel::seekToFraction,
                        onSeekBySeconds = viewModel::seekBySeconds,
                        onToggleLike = viewModel::toggleLike,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeat,
                        onSelectPlaybackSpeed = viewModel::setPlaybackSpeed,
                        onSelectPlayerPanel = viewModel::selectPlayerPanel,
                        onSelectSleepTimer = viewModel::selectSleepTimer,
                        onDismissPlaybackError = viewModel::dismissPlaybackError,
                        onExpandPlayer = viewModel::expandPlayer,
                        onMinimizePlayer = viewModel::minimizePlayer,
                        onSelectSurfaceMode = viewModel::setSurfaceMode,
                        onSelectPalette = viewModel::setPalette,
                        onToggleDynamicArt = viewModel::setDynamicArtColor,
                        onSelectDensity = viewModel::setDensity,
                        onToggleAnimations = viewModel::setAnimationsEnabled,
                        onToggleDiscovery = viewModel::setDiscoveryEnabled,
                        onToggleNotifications = viewModel::setLocalNotificationsEnabled,
                        onSelectAudioFocusMode = viewModel::setAudioFocusMode,
                        onTogglePauseOnHeadphoneUnplug = viewModel::setPauseOnHeadphoneUnplug,
                        onToggleBluetoothAutoResume = viewModel::setBluetoothAutoResume
                    ),
                    searchSlot = { bottomPadding, listState ->
                        SearchRoute(
                            activeTrackId = playerState.currentTrack?.id,
                            likedTrackIds = likedTrackIds,
                            bottomContentPadding = bottomPadding,
                            listState = listState,
                            onPlayTrack = { track, context ->
                                feedbackScope.launch { viewModel.selectTrack(track, context) }
                            },
                            onPlayNext = viewModel::playNext,
                            onAddToQueue = viewModel::addToQueue,
                            onToggleLike = viewModel::toggleLike
                        )
                    },
                    sourcesSlot = { onBack ->
                        SourcesSettingsRoute(onBack = onBack)
                    },
                    useHiltLibraryRoutes = true
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        jankStats?.isTrackingEnabled = true
    }

    override fun onPause() {
        super.onPause()
        jankStats?.isTrackingEnabled = false
    }

    companion object {
        private const val TAG = "VynlJankStats"
    }
}
