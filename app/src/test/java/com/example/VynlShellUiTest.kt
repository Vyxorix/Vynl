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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.vynl.core.data.preferences.VynlAppPreferences
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.theme.VynlPalettes
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.resolveVynlColorScheme
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.VynlPaletteId
import com.vynl.core.model.VynlThemeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VynlShellUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allTwentyPalettesResolveAcrossAllSurfaceModes() {
        assertTrue(VynlPaletteId.entries.size >= 19)
        assertEquals(20, VynlPalettes.specs.size)
        VynlPaletteId.entries.forEach { palette ->
            SurfaceMode.entries.forEach { mode ->
                val scheme = resolveVynlColorScheme(
                    surfaceMode = mode,
                    isSystemDark = true,
                    paletteId = palette
                )
                assertTrue(scheme.primary != scheme.background)
            }
        }
    }

    @Test
    fun navigationAndHeaderAvatarRulesAndMiniPlayerFlowWork() {
        var prefs by mutableStateOf(VynlAppPreferences(discoveryEnabled = true))
        var playerState by mutableStateOf(
            PlayerShellState(
                currentTrack = VynlShowcaseCatalog.tracks.first(),
                isPlaying = false,
                queue = VynlShowcaseCatalog.tracks
            )
        )
        var expanded by mutableStateOf(false)

        composeRule.setContent {
            VynlTheme(config = prefs.themeConfig) {
                VynlAppShell(
                    uiState = VynlShellUiState(
                        preferences = prefs,
                        playerState = playerState,
                        likedTrackIds = setOf("trk_01"),
                        isPlayerExpanded = expanded,
                        isDebugBuild = true
                    ),
                    callbacks = VynlShellCallbacks(
                        onTrackClick = { track ->
                            playerState = playerState.copy(currentTrack = track, isPlaying = true)
                        },
                        onTogglePlayPause = {
                            playerState = playerState.copy(isPlaying = !playerState.isPlaying)
                        },
                        onNextClick = {},
                        onPreviousClick = {},
                        onSeekFraction = {},
                        onToggleLike = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onSelectPlayerPanel = {},
                        onSelectSleepTimer = {},
                        onExpandPlayer = { expanded = true },
                        onMinimizePlayer = { expanded = false },
                        onSelectSurfaceMode = { mode ->
                            prefs = prefs.copy(themeConfig = prefs.themeConfig.copy(surfaceMode = mode))
                        },
                        onSelectPalette = { palette ->
                            prefs = prefs.copy(themeConfig = prefs.themeConfig.copy(paletteId = palette))
                        },
                        onToggleDynamicArt = {},
                        onSelectDensity = {},
                        onToggleAnimations = {},
                        onToggleDiscovery = { enabled ->
                            prefs = prefs.copy(discoveryEnabled = enabled)
                        },
                        onToggleNotifications = {}
                    )
                )
            }
        }

        composeRule.waitForIdle()
        // Home shows wordmark, avatar button, and mini-player
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("vynl_wordmark").assertIsDisplayed()
        composeRule.onNodeWithTag("header_avatar_button").assertIsDisplayed()
        composeRule.onNodeWithTag("global_mini_player").assertIsDisplayed()

        // Search tab must NEVER show avatar button
        composeRule.onNodeWithTag("nav_tab_search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("search_input_field").assertIsDisplayed()
        composeRule.onNodeWithTag("header_avatar_button").assertDoesNotExist()

        // Discover tab shows heading + avatar
        composeRule.onNodeWithTag("nav_tab_discover").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("discover_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("header_avatar_button").assertIsDisplayed()
        composeRule.onNodeWithText("Unheard Pressings").assertIsDisplayed()

        // Library tab shows sort, create-playlist, and avatar
        composeRule.onNodeWithTag("nav_tab_library").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("library_sort_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_create_playlist_button").assertIsDisplayed()
        composeRule.onNodeWithTag("header_avatar_button").assertIsDisplayed()

        // Expand mini-player into full player and minimize back
        composeRule.onNodeWithTag("global_mini_player").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("full_player_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("player_minimize_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("full_player_screen").assertDoesNotExist()

        // Open Profile Hub from avatar, check interactive row feedback, then open Debug Design Gallery
        composeRule.onNodeWithTag("header_avatar_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_hub_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_hub_list")
            .performScrollToNode(hasTestTag("profile_row_listening_statistics"))
        composeRule.onNodeWithTag("profile_row_listening_statistics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_hub_list").performScrollToNode(hasText("Open"))
        composeRule.onNodeWithText("Open").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("design_gallery_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_mode_${SurfaceMode.LIGHT.name}").performClick()
        composeRule.waitForIdle()
        assertEquals(SurfaceMode.LIGHT, prefs.themeConfig.surfaceMode)
    }

    @Test
    fun discoveryOffCollapsesDiscoverToBrowseOnly() {
        composeRule.setContent {
            VynlTheme(config = VynlThemeConfig()) {
                VynlAppShell(
                    uiState = VynlShellUiState(
                        preferences = VynlAppPreferences(discoveryEnabled = false),
                        playerState = PlayerShellState(currentTrack = VynlShowcaseCatalog.tracks.first()),
                        likedTrackIds = emptySet(),
                        isPlayerExpanded = false,
                        isDebugBuild = true
                    ),
                    callbacks = VynlShellCallbacks(
                        onTrackClick = {},
                        onTogglePlayPause = {},
                        onNextClick = {},
                        onPreviousClick = {},
                        onSeekFraction = {},
                        onToggleLike = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onSelectPlayerPanel = {},
                        onSelectSleepTimer = {},
                        onExpandPlayer = {},
                        onMinimizePlayer = {},
                        onSelectSurfaceMode = {},
                        onSelectPalette = {},
                        onToggleDynamicArt = {},
                        onSelectDensity = {},
                        onToggleAnimations = {},
                        onToggleDiscovery = {},
                        onToggleNotifications = {}
                    )
                )
            }
        }

        composeRule.onNodeWithTag("nav_tab_discover").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Unheard Pressings").assertDoesNotExist()
        composeRule.onNodeWithText("Browse Moods").assertIsDisplayed()
        composeRule.onNodeWithTag("discover_screen").performScrollToNode(hasText("Browse Genres"))
        composeRule.onNodeWithText("Browse Genres").assertIsDisplayed()
    }
}
