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

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.vynl.core.data.db.VynlDatabase
import com.vynl.core.data.preferences.PlaybackPersistenceRepository
import com.vynl.core.data.preferences.VynlAppPreferences
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.AudioFocusMode
import com.vynl.core.model.ContentState
import com.vynl.core.model.PlayerPanel
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.RepeatMode
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import com.vynl.core.model.VynlThemeConfig
import com.vynl.core.source.SourceSearchResult
import com.vynl.feature.search.SearchScreen
import com.vynl.feature.search.SearchScreenCallbacks
import com.vynl.feature.search.SearchUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VynlPhase1Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun roomPersistsQueuePositionSpeedAndSearchHistoryAcrossRestarts() = runTest {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            VynlDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val repo = PlaybackPersistenceRepository(
                queueDao = db.playbackQueueDao(),
                sessionDao = db.playbackSessionDao(),
                searchHistoryDao = db.searchHistoryDao(),
                likedTrackDao = db.likedTrackDao()
            )

            val audiusTrack = TrackItem(
                id = "audius_D7g5W",
                title = "Tape Resonance",
                artist = "Kaito",
                album = "Electronic",
                durationSeconds = 228,
                source = SourceKind.AUDIUS,
                qualityBadge = "320 kbps",
                artwork = ArtworkKey.AMBER_SLEEVE,
                artworkUrl = "https://cdn.audius.test/art.jpg",
                sourceTrackId = "D7g5W"
            )
            val secondTrack = audiusTrack.copy(id = "audius_X9p1Q", title = "Velvet Static", sourceTrackId = "X9p1Q")

            repo.saveQueue(listOf(audiusTrack, secondTrack))
            repo.saveSession(
                currentIndex = 1,
                positionMs = 42_000L,
                isPlaying = false,
                shuffleEnabled = true,
                repeatMode = RepeatMode.ALL,
                playbackSpeed = 1.25f
            )

            val restored = repo.loadSnapshot()
            assertNotNull(restored)
            assertEquals(2, restored!!.queue.size)
            assertEquals("audius_D7g5W", restored.queue[0].id)
            assertEquals("https://cdn.audius.test/art.jpg", restored.queue[0].artworkUrl)
            assertEquals(1, restored.currentIndex)
            assertEquals(42_000L, restored.positionMs)
            assertTrue(restored.shuffleEnabled)
            assertEquals(RepeatMode.ALL, restored.repeatMode)
            assertEquals(1.25f, restored.playbackSpeed, 0.001f)

            repo.recordSearchQuery("Ambient Dub")
            repo.recordSearchQuery("Analog Synth")
            assertEquals(listOf("Analog Synth", "Ambient Dub"), repo.observeSearchHistory().first())
            repo.deleteSearchQuery("Ambient Dub")
            assertEquals(listOf("Analog Synth"), repo.observeSearchHistory().first())
            repo.clearSearchHistory()
            assertTrue(repo.observeSearchHistory().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun fullPlayerQueueAndAudioSettingsControlsWork() {
        var playerState by mutableStateOf(
            PlayerShellState(
                currentTrack = VynlShowcaseCatalog.tracks.first(),
                currentIndex = 0,
                queue = VynlShowcaseCatalog.tracks.take(3),
                activePanel = PlayerPanel.NONE
            )
        )
        var cleared = false
        var movedPair: Pair<Int, Int>? = null
        var selectedSpeed = 1.0f
        var selectedFocus = AudioFocusMode.PAUSE
        var btAutoResume = true

        composeRule.setContent {
            VynlTheme(config = VynlThemeConfig()) {
                VynlAppShell(
                    uiState = VynlShellUiState(
                        preferences = VynlAppPreferences(),
                        playerState = playerState,
                        likedTrackIds = emptySet(),
                        isPlayerExpanded = true,
                        isDebugBuild = true
                    ),
                    callbacks = VynlShellCallbacks(
                        onMoveQueueItem = { from, to -> movedPair = from to to },
                        onClearQueue = {
                            cleared = true
                            playerState = playerState.copy(queue = emptyList(), currentTrack = null)
                        },
                        onSelectPlaybackSpeed = { speed ->
                            selectedSpeed = speed
                            playerState = playerState.copy(playbackSpeed = speed)
                        },
                        onSelectAudioFocusMode = { mode ->
                            selectedFocus = mode
                            playerState = playerState.copy(audioFocusMode = mode)
                        },
                        onToggleBluetoothAutoResume = { enabled ->
                            btAutoResume = enabled
                            playerState = playerState.copy(bluetoothAutoResume = enabled)
                        },
                        onSelectPlayerPanel = { panel ->
                            playerState = playerState.copy(activePanel = panel)
                        }
                    )
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("panel_toggle_audio").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("speed_chip_1.5x").performScrollTo().performClick()
        assertEquals(1.5f, selectedSpeed, 0.001f)

        composeRule.onNodeWithTag("focus_chip_DUCK").performScrollTo().performClick()
        assertEquals(AudioFocusMode.DUCK, selectedFocus)

        composeRule.onNodeWithTag("toggle_bluetooth_auto_resume").performScrollTo().performClick()
        assertEquals(false, btAutoResume)

        composeRule.onNodeWithTag("panel_toggle_queue").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_move_down_0").performScrollTo().performClick()
        assertEquals(0 to 1, movedPair)

        composeRule.onNodeWithTag("queue_clear_button").performScrollTo().performClick()
        assertTrue(cleared)
    }

    @Test
    fun searchScreenRendersAudiusResultsAndClearHistory() {
        var clearedHistory = false
        val audiusTrack = TrackItem(
            id = "audius_D7g5W",
            title = "Audius Night Signal",
            artist = "Solaris",
            album = "Electronic",
            durationSeconds = 200,
            source = SourceKind.AUDIUS,
            qualityBadge = "320 kbps",
            artwork = ArtworkKey.COBALT_SLEEVE,
            sourceTrackId = "D7g5W"
        )

        composeRule.setContent {
            VynlTheme(config = VynlThemeConfig()) {
                SearchScreen(
                    uiState = SearchUiState(
                        query = "Solaris",
                        activeSources = listOf(SourceKind.AUDIUS),
                        resultsState = ContentState.Success(
                            SourceSearchResult(tracks = listOf(audiusTrack))
                        )
                    ),
                    activeTrackId = null,
                    likedTrackIds = emptySet(),
                    bottomContentPadding = 80.dp,
                    listState = rememberLazyListState(),
                    callbacks = SearchScreenCallbacks(
                        onClearHistory = { clearedHistory = true }
                    )
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Audius Night Signal").assertIsDisplayed()
        composeRule.onNodeWithText("AUDIUS").assertIsDisplayed()
        assertEquals(false, clearedHistory)
    }
}
