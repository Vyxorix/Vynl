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

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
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
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.BatchTagEditRequest
import com.vynl.core.model.DeviceAudioFolder
import com.vynl.core.model.LibraryFilter
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibrarySort
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.LocalScannerConfig
import com.vynl.core.model.SmartPlaylistRuleSet
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import com.vynl.core.model.VynlThemeConfig
import com.vynl.feature.library.AlbumDetailScreen
import com.vynl.feature.library.ArtistDetailScreen
import com.vynl.feature.library.BatchTagEditorScreen
import com.vynl.feature.library.CreateEditPlaylistScreen
import com.vynl.feature.library.LibraryFilterControlsState
import com.vynl.feature.library.LibraryScannerUiState
import com.vynl.feature.library.LibraryScreen
import com.vynl.feature.library.LibraryScreenCallbacks
import com.vynl.feature.library.LibraryUiState
import com.vynl.feature.library.LocalScannerScreen
import com.vynl.feature.library.PlaylistDetailCallbacks
import com.vynl.feature.library.PlaylistDetailScreen
import com.vynl.feature.library.SmartPlaylistBuilderScreen
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VynlPhase3Test {

    @get:Rule
    val composeRule = createComposeRule()

    private fun samplePlaylists(): List<LibraryPlaylist> = listOf(
        LibraryPlaylist(
            id = "ply_01",
            title = "Late Night Turntable",
            description = "Warm sleeve cuts",
            folderName = "Evening",
            collageArtworkKeys = listOf(ArtworkKey.AMBER_SLEEVE),
            trackCount = 4
        )
    )

    @Test
    fun libraryFiltersCustomSortDragHandlesAndMultiSelectWork() {
        val sampleTracks = VynlShowcaseCatalog.tracks.map { LibraryTrackEntry(track = it) }
        var sortState by mutableStateOf(LibrarySort.RECENTLY_ADDED)
        var selectionMode by mutableStateOf(false)
        var selectedIds by mutableStateOf(emptySet<String>())
        var openedBatchTagIds: List<String> = emptyList()

        composeRule.setContent {
            VynlTheme(config = VynlThemeConfig()) {
                LibraryScreen(
                    uiState = LibraryUiState(
                        controls = LibraryFilterControlsState(
                            selectedFilter = LibraryFilter.ALL,
                            selectedSort = sortState,
                            selectionMode = selectionMode,
                            selectedTrackIds = selectedIds
                        ),
                        allTracks = sampleTracks,
                        filteredTracks = sampleTracks,
                        playlists = samplePlaylists(),
                        folders = listOf("Evening")
                    ),
                    activeTrackId = null,
                    likedTrackIds = setOf("trk_01"),
                    notificationsEnabled = false,
                    bottomContentPadding = 80.dp,
                    listState = rememberLazyListState(),
                    callbacks = LibraryScreenCallbacks(
                        onSelectSort = { sortState = it },
                        onToggleSelectionMode = { selectionMode = !selectionMode },
                        onToggleTrackSelected = { id ->
                            selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                        },
                        onOpenBatchTagEditor = { openedBatchTagIds = it }
                    )
                )
            }
        }

        composeRule.onNodeWithTag("library_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_sort_option_CUSTOM_ORDER").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("library_playlist_row_ply_01"))
        composeRule.onNodeWithTag("playlist_drag_ply_01", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("library_multiselect_button"))
        composeRule.onNodeWithTag("library_multiselect_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("library_song_row_trk_01"))
        composeRule.onNodeWithTag("library_song_row_trk_01").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_multiselect_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("multiselect_edit_tags").performClick()
        assertEquals(listOf("trk_01"), openedBatchTagIds)
    }

    @Test
    fun createPlaylistAndSmartBuilderSubmitValidPayloads() {
        var savedTitle = ""
        var savedPinned = false
        var showSmart by mutableStateOf(false)
        var smartSavedSet: SmartPlaylistRuleSet? = null

        composeRule.setContent {
            VynlTheme(config = VynlThemeConfig()) {
                if (!showSmart) {
                    CreateEditPlaylistScreen(
                        existingPlaylist = null,
                        existingFolders = listOf("Evening", "Hi-Res"),
                        onCopyCoverUri = { null },
                        onSave = { title, _, _, _, pinned ->
                            savedTitle = title
                            savedPinned = pinned
                        },
                        onDelete = null,
                        onBack = {}
                    )
                } else {
                    SmartPlaylistBuilderScreen(
                        existingPlaylist = null,
                        previewMatchCount = { it.rules.size * 12 },
                        onSave = { _, _, _, _, ruleSet -> smartSavedSet = ruleSet },
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("playlist_title_input").performTextInput("Vinyl Crate")
        composeRule.onNodeWithTag("create_edit_playlist_list")
            .performScrollToNode(hasTestTag("playlist_pin_switch"))
        composeRule.onNodeWithTag("playlist_pin_switch").performClick()
        composeRule.onNodeWithTag("create_edit_playlist_list")
            .performScrollToNode(hasTestTag("playlist_save_button"))
        composeRule.onNodeWithTag("playlist_save_button").performClick()
        assertEquals("Vinyl Crate", savedTitle)
        assertTrue(savedPinned)

        showSmart = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_playlist_builder_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_live_match_count").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_playlist_builder_list")
            .performScrollToNode(hasTestTag("smart_add_rule_button"))
        composeRule.onNodeWithTag("smart_add_rule_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_playlist_builder_list")
            .performScrollToNode(hasTestTag("smart_save_button"))
        composeRule.onNodeWithTag("smart_save_button").performClick()
        assertEquals(2, smartSavedSet?.rules?.size)
    }

    @Test
    fun detailScreensLocalScannerAndBatchTagEditorRenderAndRespond() {
        var screenIndex by mutableStateOf(0)
        var pinClicked = false
        var savedAlbum = false
        var followedArtist = false
        var scannedNow = false
        var appliedTags: BatchTagEditRequest? = null
        val tracks = VynlShowcaseCatalog.tracks.take(2).map { LibraryTrackEntry(track = it) }

        composeRule.setContent {
            VynlTheme(config = VynlThemeConfig()) {
                when (screenIndex) {
                    0 -> PlaylistDetailScreen(
                        playlist = samplePlaylists().first(),
                        tracks = tracks,
                        allLibraryTracks = tracks,
                        activeTrackId = null,
                        likedTrackIds = emptySet(),
                        callbacks = PlaylistDetailCallbacks(
                            onBack = {},
                            onPlayTrack = { _, _ -> },
                            onPlayNext = {},
                            onAddToQueue = {},
                            onToggleLike = {},
                            onTogglePinToHome = { pinClicked = true },
                            onEditPlaylist = {},
                            onAddTracksToPlaylist = {},
                            onRemoveTrackFromPlaylist = {},
                            onMovePlaylistTrack = { _, _ -> },
                            onOpenExport = {},
                            onOpenBatchTagEditor = {}
                        )
                    )
                    1 -> AlbumDetailScreen(
                        album = VynlShowcaseCatalog.albums.first(),
                        tracks = tracks.map { it.track },
                        isSaved = false,
                        activeTrackId = null,
                        likedTrackIds = emptySet(),
                        onBack = {},
                        onToggleSaveAlbum = { savedAlbum = true },
                        onPlayTrack = { _, _ -> },
                        onPlayNext = {},
                        onAddToQueue = {},
                        onToggleLike = {}
                    )
                    2 -> ArtistDetailScreen(
                        artist = VynlShowcaseCatalog.artists.first(),
                        tracks = tracks.map { it.track },
                        isFollowing = false,
                        activeTrackId = null,
                        likedTrackIds = emptySet(),
                        onBack = {},
                        onToggleFollow = { followedArtist = true },
                        onPlayTrack = { _, _ -> },
                        onPlayNext = {},
                        onAddToQueue = {},
                        onToggleLike = {}
                    )
                    3 -> LocalScannerScreen(
                        scannerState = LibraryScannerUiState(
                            config = LocalScannerConfig(minDurationSeconds = 15),
                            discoveredFolders = listOf(DeviceAudioFolder("Music/HiRes/", "HiRes", 42)),
                            hasAudioPermission = true
                        ),
                        onPermissionGranted = {},
                        onToggleIncludedFolder = {},
                        onToggleExcludedFolder = {},
                        onToggleWatchChanges = {},
                        onSelectMinDuration = {},
                        onScanNow = { scannedNow = true },
                        onBack = {}
                    )
                    else -> BatchTagEditorScreen(
                        selectedTracks = tracks,
                        pendingWriteSender = null,
                        onApplyTags = { appliedTags = it },
                        onWritePermissionResult = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("playlist_detail_pin_button").performClick()
        assertTrue(pinClicked)

        screenIndex = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_save_toggle").performClick()
        assertTrue(savedAlbum)

        screenIndex = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("artist_follow_button").performClick()
        assertTrue(followedArtist)

        screenIndex = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scanner_scan_now_button").performClick()
        assertTrue(scannedNow)

        screenIndex = 4
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tag_editor_artist_input").performTextInput("Remastered Collective")
        composeRule.onNodeWithTag("tag_editor_save_button").performClick()
        assertEquals("Remastered Collective", appliedTags?.artist)
    }

    @Test
    fun libraryScrollsFiveThousandTwoHundredTracksSmoothly() {
        val largeTracks = List(5_200) { idx ->
            LibraryTrackEntry(
                track = TrackItem(
                    id = "trk_$idx",
                    title = "Crate Cut #$idx",
                    artist = "Artist ${idx % 50}",
                    album = "Archive Vol ${idx % 12}",
                    durationSeconds = 180 + (idx % 90),
                    source = SourceKind.LOCAL,
                    qualityBadge = "FLAC",
                    artwork = ArtworkKey.entries[idx % 3]
                )
            )
        }
        lateinit var listState: LazyListState
        lateinit var scrollAction: () -> Unit

        composeRule.setContent {
            listState = rememberLazyListState()
            val scope = rememberCoroutineScope()
            scrollAction = {
                scope.launch {
                    listState.scrollToItem(5_105)
                }
            }
            VynlTheme(config = VynlThemeConfig()) {
                LibraryScreen(
                    uiState = LibraryUiState(
                        controls = LibraryFilterControlsState(selectedFilter = LibraryFilter.SONGS),
                        allTracks = largeTracks,
                        filteredTracks = largeTracks
                    ),
                    activeTrackId = null,
                    likedTrackIds = emptySet(),
                    notificationsEnabled = false,
                    bottomContentPadding = 80.dp,
                    listState = listState,
                    callbacks = LibraryScreenCallbacks()
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Saved Songs (5200)").assertIsDisplayed()
        composeRule.runOnIdle { scrollAction() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_song_row_trk_5100").assertIsDisplayed()
    }
}
