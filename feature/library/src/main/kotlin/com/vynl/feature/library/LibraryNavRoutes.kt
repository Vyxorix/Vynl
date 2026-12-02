/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.PlaylistExportFormat
import com.vynl.core.model.TrackItem

@Composable
fun PlaylistDetailRoute(
    playlistId: String,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onEditManualPlaylist: (String) -> Unit,
    onEditSmartPlaylist: (String) -> Unit,
    onOpenBatchTagEditor: (List<String>) -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    onShowMessage: (String) -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playlist by remember(playlistId) { viewModel.observePlaylist(playlistId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val tracks by remember(playlistId) { viewModel.observePlaylistTracks(playlistId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingFormat by remember { mutableStateOf<PlaylistExportFormat?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fmt = pendingFormat
        pendingFormat = null
        if (uri != null && fmt != null) {
            viewModel.exportPlaylistToUri(playlistId, fmt, uri)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            onShowMessage(msg)
            viewModel.clearStatusMessage()
        }
    }

    val currentPlaylist = playlist
    if (currentPlaylist == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    PlaylistDetailScreen(
        playlist = currentPlaylist,
        tracks = tracks,
        allLibraryTracks = uiState.allTracks,
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        callbacks = PlaylistDetailCallbacks(
            onBack = onBack,
            onPlayTrack = onPlayTrack,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onToggleLike = onToggleLike,
            onTogglePinToHome = { viewModel.togglePinToHome(playlistId) },
            onEditPlaylist = {
                if (currentPlaylist.isSmartPlaylist) {
                    onEditSmartPlaylist(playlistId)
                } else {
                    onEditManualPlaylist(playlistId)
                }
            },
            onAddTracksToPlaylist = { picked -> viewModel.addTracksToPlaylist(playlistId, picked) },
            onRemoveTrackFromPlaylist = { trackId -> viewModel.removeTrackFromPlaylist(playlistId, trackId) },
            onMovePlaylistTrack = { from, to -> viewModel.movePlaylistTrack(playlistId, from, to) },
            onOpenExport = { showExportDialog = true },
            onOpenBatchTagEditor = onOpenBatchTagEditor
        )
    )

    if (showExportDialog) {
        PlaylistExportFormatDialog(
            playlistTitle = currentPlaylist.title,
            onSelectFormat = { format ->
                pendingFormat = format
                val safe = currentPlaylist.title.replace(Regex("[^A-Za-z0-9_-]"), "_").lowercase()
                exportLauncher.launch("$safe.${format.extension}")
            },
            onDismiss = { showExportDialog = false }
        )
    }
}

@Composable
fun AutoPlaylistDetailRoute(
    kind: AutoPlaylistKind,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val tracks by remember(kind) { viewModel.observeAutoPlaylistTracks(kind) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    AutoPlaylistDetailScreen(
        kind = kind,
        tracks = tracks,
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        onBack = onBack,
        onPlayTrack = onPlayTrack,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onToggleLike = onToggleLike
    )
}

@Composable
fun AlbumDetailRoute(
    album: AlbumItem,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tracks by remember(album.title, album.artist) {
        viewModel.tracksForAlbum(album.title, album.artist)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val isSaved = remember(uiState.savedAlbums, album.id) {
        uiState.savedAlbums.any { it.album.id == album.id }
    }
    AlbumDetailScreen(
        album = album,
        tracks = tracks,
        isSaved = isSaved,
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        onBack = onBack,
        onToggleSaveAlbum = { viewModel.toggleSaveAlbum(album) },
        onPlayTrack = onPlayTrack,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onToggleLike = onToggleLike
    )
}

@Composable
fun ArtistDetailRoute(
    artist: ArtistItem,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tracks by remember(artist.name) {
        viewModel.tracksForArtist(artist.name)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val isFollowing = remember(uiState.followedArtists, artist.id) {
        uiState.followedArtists.any { it.artist.id == artist.id }
    }
    ArtistDetailScreen(
        artist = artist,
        tracks = tracks,
        isFollowing = isFollowing,
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        onBack = onBack,
        onToggleFollow = { viewModel.toggleFollowArtist(artist) },
        onPlayTrack = onPlayTrack,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onToggleLike = onToggleLike
    )
}

@Composable
fun CreateEditPlaylistRoute(
    playlistId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val existing: LibraryPlaylist? = remember(uiState.playlists, playlistId) {
        playlistId?.let { id -> uiState.playlists.firstOrNull { it.id == id } }
    }
    CreateEditPlaylistScreen(
        existingPlaylist = existing,
        existingFolders = uiState.folders,
        onCopyCoverUri = { uri -> viewModel.copyCoverImageToAppStorage(uri) },
        onSave = { title, desc, folder, coverUri, pinned ->
            viewModel.createOrUpdatePlaylist(
                playlistId = playlistId,
                title = title,
                description = desc,
                folderName = folder,
                coverImageUri = coverUri,
                isPinnedToHome = pinned,
                isSmartPlaylist = false,
                onSaved = onSaved
            )
        },
        onDelete = if (playlistId != null) {
            { viewModel.deletePlaylist(playlistId, onDeleted = onBack) }
        } else {
            null
        },
        onBack = onBack
    )
}

@Composable
fun SmartPlaylistBuilderRoute(
    playlistId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val existing: LibraryPlaylist? = remember(uiState.playlists, playlistId) {
        playlistId?.let { id -> uiState.playlists.firstOrNull { it.id == id } }
    }
    SmartPlaylistBuilderScreen(
        existingPlaylist = existing,
        previewMatchCount = viewModel::previewSmartRuleCount,
        onSave = { title, desc, folder, pinned, ruleSet ->
            viewModel.createOrUpdatePlaylist(
                playlistId = playlistId,
                title = title,
                description = desc,
                folderName = folder,
                coverImageUri = null,
                isPinnedToHome = pinned,
                isSmartPlaylist = true,
                smartRuleSet = ruleSet,
                onSaved = onSaved
            )
        },
        onBack = onBack
    )
}

@Composable
fun LocalScannerRoute(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            onShowMessage(msg)
            viewModel.clearStatusMessage()
        }
    }
    LocalScannerScreen(
        scannerState = uiState.scannerState,
        onPermissionGranted = {
            viewModel.refreshScannerPermissionAndFolders()
            viewModel.scanLocalLibrary()
        },
        onToggleIncludedFolder = viewModel::toggleIncludedFolder,
        onToggleExcludedFolder = viewModel::toggleExcludedFolder,
        onToggleWatchChanges = viewModel::setWatchMediaStoreChanges,
        onSelectMinDuration = viewModel::setMinDurationSeconds,
        onScanNow = { viewModel.scanLocalLibrary() },
        onBack = onBack
    )
}

@Composable
fun BatchTagEditorRoute(
    trackIds: List<String>,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val targetTracks = remember(uiState.allTracks, trackIds) {
        val idSet = trackIds.toSet()
        uiState.allTracks.filter { it.track.id in idSet }
    }
    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            onShowMessage(msg)
            viewModel.clearStatusMessage()
        }
    }
    BatchTagEditorScreen(
        selectedTracks = targetTracks,
        pendingWriteSender = uiState.pendingTagWriteSender,
        onApplyTags = { req -> viewModel.applyBatchTagEdit(req, onDone = onBack) },
        onWritePermissionResult = { granted ->
            viewModel.onMediaStoreWritePermissionResult(granted, onDone = onBack)
        },
        onBack = onBack
    )
}

@Composable
fun ListeningHistoryRoute(
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onToggleLike: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ListeningHistoryScreen(
        history = uiState.history,
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        onPlayTrack = onPlayTrack,
        onToggleLike = onToggleLike,
        onClearHistory = viewModel::clearHistory,
        onBack = onBack
    )
}
