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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.vynl.core.data.db.VynlDatabase
import com.vynl.core.data.preferences.SourceSettingsRepository
import com.vynl.core.data.preferences.VynlAppPreferences
import com.vynl.core.data.preferences.VynlEncryptedSecretStore
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.model.ContentState
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceErrorLogEntry
import com.vynl.core.model.SourceHealthSnapshot
import com.vynl.core.model.SourceHealthStatus
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.VynlThemeConfig
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceSearchResult
import com.vynl.feature.search.SearchScreen
import com.vynl.feature.search.SearchScreenCallbacks
import com.vynl.feature.search.SearchUiState
import com.vynl.feature.sources.SourcesSettingsCallbacks
import com.vynl.feature.sources.SourcesSettingsScreen
import com.vynl.feature.sources.SourcesUiState
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VynlPhase2Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun encryptedSecretStoreAndSourceSettingsPersistSafely() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val tempFile = File(context.cacheDir, "vynl_test_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { tempFile }
        )
        val db = Room.inMemoryDatabaseBuilder(context, VynlDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val secretStore = VynlEncryptedSecretStore(context, dataStore)
            val repo = SourceSettingsRepository(
                sourcePreferenceDao = db.sourcePreferenceDao(),
                dataStore = dataStore,
                secretStore = secretStore
            )

            repo.setJamendoClientId("jamendo_secret_9876")
            assertEquals("jamendo_secret_9876", repo.getJamendoClientId())
            assertTrue(repo.hasJamendoClientId.first())

            val badServer = repo.saveSubsonicServer("Home", "ftp://invalid", "u", "p")
            assertTrue(badServer.isFailure)

            val saved = repo.saveSubsonicServer("Home Navidrome", "https://navidrome.local/", "anita", "token123")
            assertTrue(saved.isSuccess)
            val creds = repo.getActiveSubsonicCredentials()
            assertNotNull(creds)
            assertEquals("https://navidrome.local", creds!!.server.baseUrl)
            assertEquals("token123", creds.secretPassword)

            assertFalse(repo.isYouTubeNoticeAccepted())
            repo.acceptYouTubeNotice()
            assertTrue(repo.isYouTubeNoticeAccepted())

            repo.setSourceQuality(SourceKind.INTERNET_ARCHIVE, SourceQualityPreset.LOSSLESS)
            assertEquals(SourceQualityPreset.LOSSLESS, repo.getQualityPreset(SourceKind.INTERNET_ARCHIVE))
        } finally {
            db.close()
            tempFile.delete()
        }
    }

    @Test
    fun profileHubNavigatesToSourcesAndShowsYouTubeNoticeAndDialogs() {
        var openedSources = false
        var showYtNotice by mutableStateOf(false)
        var showJamendo by mutableStateOf(false)
        composeRule.setContent {
            VynlTheme(config = VynlThemeConfig()) {
                VynlAppShell(
                    uiState = VynlShellUiState(
                        preferences = VynlAppPreferences(),
                        playerState = PlayerShellState(currentTrack = null),
                        likedTrackIds = emptySet(),
                        isPlayerExpanded = false,
                        isDebugBuild = true
                    ),
                    callbacks = VynlShellCallbacks(),
                    sourcesSlot = { onBack ->
                        openedSources = true
                        SourcesSettingsScreen(
                            uiState = SourcesUiState(
                                configs = listOf(
                                    SourceConfigEntry(
                                        source = SourceKind.AUDIUS,
                                        enabled = true,
                                        priorityOrder = 0,
                                        isDefault = true
                                    ),
                                    SourceConfigEntry(SourceKind.JAMENDO, enabled = false, priorityOrder = 1),
                                    SourceConfigEntry(SourceKind.YOUTUBE, enabled = false, priorityOrder = 2)
                                ),
                                healthSnapshots = mapOf(
                                    SourceKind.AUDIUS to SourceHealthSnapshot(
                                        source = SourceKind.AUDIUS,
                                        status = SourceHealthStatus.ONLINE,
                                        latencyMs = 34L,
                                        message = "Connected",
                                        checkedAtEpochMs = 10L
                                    )
                                ),
                                errorLogs = listOf(
                                    SourceErrorLogEntry(
                                        id = "err_1",
                                        source = SourceKind.JAMENDO,
                                        message = "Missing Client ID"
                                    )
                                ),
                                showYouTubeNoticeDialog = showYtNotice,
                                showJamendoDialog = showJamendo
                            ),
                            callbacks = SourcesSettingsCallbacks(
                                onBack = onBack,
                                onToggleSource = { source, checked ->
                                    if (source == SourceKind.YOUTUBE && checked) {
                                        showYtNotice = true
                                    }
                                },
                                onConfirmYouTubeNotice = { showYtNotice = false },
                                onDismissYouTubeNotice = { showYtNotice = false },
                                onOpenJamendoDialog = { showJamendo = true },
                                onDismissJamendoDialog = { showJamendo = false }
                            )
                        )
                    }
                )
            }
        }

        composeRule.onNodeWithTag("header_avatar_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_hub_list")
            .performScrollToNode(hasTestTag("profile_row_sources_&_health"))
        composeRule.onNodeWithTag("profile_row_sources_&_health").performClick()
        composeRule.waitForIdle()

        assertTrue(openedSources)
        composeRule.onNodeWithTag("sources_settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("health_dashboard_card").assertIsDisplayed()

        // Toggling YouTube opens the one-time Terms of Service choice notice
        composeRule.onNodeWithTag("sources_settings_list")
            .performScrollToNode(hasTestTag("source_toggle_YOUTUBE"))
        composeRule.onNodeWithTag("source_toggle_YOUTUBE").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("youtube_tos_notice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("youtube_notice_confirm").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("youtube_tos_notice_dialog").assertDoesNotExist()

        // Jamendo Client ID dialog opens cleanly
        composeRule.onNodeWithTag("sources_settings_list")
            .performScrollToNode(hasTestTag("jamendo_configure_button"))
        composeRule.onNodeWithTag("jamendo_configure_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("jamendo_client_id_input").performTextInput("demo_id")
        composeRule.onNodeWithTag("jamendo_save_button").assertIsDisplayed()
    }

    @Test
    fun searchDisplaysSourceChipsAndNonBlockingPartialErrors() {
        var selectedSource: SourceKind? = null
        composeRule.setContent {
            VynlTheme(config = VynlThemeConfig()) {
                SearchScreen(
                    uiState = SearchUiState(
                        query = "ambient",
                        activeSources = listOf(SourceKind.AUDIUS, SourceKind.INTERNET_ARCHIVE, SourceKind.LOCAL),
                        resultsState = ContentState.Success(
                            SourceSearchResult(
                                errors = listOf(
                                    SourceError.Unavailable(SourceKind.LOCAL, "Grant audio permission")
                                )
                            )
                        )
                    ),
                    activeTrackId = null,
                    likedTrackIds = emptySet(),
                    bottomContentPadding = 80.dp,
                    listState = rememberLazyListState(),
                    callbacks = SearchScreenCallbacks(
                        onSelectSource = { selectedSource = it }
                    )
                )
            }
        }

        composeRule.onNodeWithTag("search_source_chip_all").assertIsDisplayed()
        composeRule.onNodeWithTag("search_source_chip_INTERNET_ARCHIVE").performClick()
        assertEquals(SourceKind.INTERNET_ARCHIVE, selectedSource)
        composeRule.onNodeWithTag("search_partial_error_notice").assertIsDisplayed()
        composeRule.onNodeWithText("Some sources could not respond").assertIsDisplayed()
    }
}
