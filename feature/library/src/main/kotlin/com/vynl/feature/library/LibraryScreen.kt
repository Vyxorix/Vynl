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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.components.VynlArtistCircleTile
import com.vynl.core.designsystem.components.VynlArtworkImage
import com.vynl.core.designsystem.components.VynlAvatarButton
import com.vynl.core.designsystem.components.VynlFilterChip
import com.vynl.core.designsystem.components.VynlNotificationBell
import com.vynl.core.designsystem.components.VynlSectionHeader
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlTrackRow
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.LibraryFilter
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibrarySort
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.PlaylistExportFormat
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.TrackItem
import com.vynl.core.model.VynlThemeConfig

@Composable
fun LibraryRoute(
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    notificationsEnabled: Boolean,
    bottomContentPadding: Dp,
    listState: LazyListState,
    navigation: LibraryRouteNavigation,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    onShowMessage: (String) -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingExport by remember { mutableStateOf<Pair<LibraryPlaylist, PlaylistExportFormat>?>(null) }

    val importPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importPlaylistFromUri(uri)
    }

    val exportCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pending = pendingExport
        pendingExport = null
        if (uri != null && pending != null) {
            viewModel.exportPlaylistToUri(pending.first.id, pending.second, uri)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            onShowMessage(msg)
            viewModel.clearStatusMessage()
        }
    }

    LibraryScreen(
        uiState = uiState,
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        notificationsEnabled = notificationsEnabled,
        bottomContentPadding = bottomContentPadding,
        listState = listState,
        callbacks = LibraryScreenCallbacks(
            onAvatarClick = navigation.onAvatarClick,
            onNotificationsClick = navigation.onNotificationsClick,
            onSelectFilter = viewModel::selectFilter,
            onSelectSort = viewModel::selectSort,
            onSelectFolder = viewModel::selectFolderFilter,
            onQuickSearchChange = viewModel::updateQuickSearch,
            onOpenCreatePlaylist = navigation.onOpenCreatePlaylist,
            onOpenSmartPlaylistBuilder = navigation.onOpenSmartPlaylistBuilder,
            onOpenLocalScanner = navigation.onOpenLocalScanner,
            onOpenListeningHistory = navigation.onOpenListeningHistory,
            onOpenPlaylistDetail = navigation.onOpenPlaylistDetail,
            onOpenAutoPlaylist = navigation.onOpenAutoPlaylist,
            onOpenAlbumDetail = navigation.onOpenAlbumDetail,
            onOpenArtistDetail = navigation.onOpenArtistDetail,
            onTrackClick = onPlayTrack,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onToggleLike = onToggleLike,
            onTogglePinPlaylist = viewModel::togglePinToHome,
            onMovePlaylistOrder = viewModel::movePlaylistOrder,
            onToggleSelectionMode = { viewModel.toggleSelectionMode() },
            onToggleTrackSelected = viewModel::toggleSelectTrack,
            onClearSelection = viewModel::clearSelection,
            onAddSelectedToPlaylist = { playlist ->
                val selected = uiState.allTracks
                    .filter { it.track.id in uiState.controls.selectedTrackIds }
                    .map { it.track }
                viewModel.addTracksToPlaylist(playlist.id, selected)
            },
            onOpenBatchTagEditor = navigation.onOpenBatchTagEditor,
            onMergeDuplicateGroup = { group, keepId -> viewModel.mergeDuplicateGroup(group, keepId) },
            onPickImportFile = {
                importPickerLauncher.launch(
                    arrayOf("audio/x-mpegurl", "audio/mpegurl", "text/*", "application/json", "*/*")
                )
            },
            onImportRawText = viewModel::importPlaylistFromRawText,
            onRequestExportPlaylist = { playlist, format ->
                pendingExport = playlist to format
                val safeName = playlist.title.replace(Regex("[^A-Za-z0-9_-]"), "_").lowercase()
                exportCreateLauncher.launch("$safeName.${format.extension}")
            }
        )
    )
}

@Composable
fun LibraryScreen(
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    notificationsEnabled: Boolean,
    bottomContentPadding: Dp,
    listState: LazyListState,
    onAvatarClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onTrackClick: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val fallbackState = remember(likedTrackIds) {
        LibraryUiState(
            allTracks = VynlShowcaseCatalog.tracks.map { LibraryTrackEntry(track = it) },
            filteredTracks = VynlShowcaseCatalog.tracks.map { LibraryTrackEntry(track = it) },
            playlists = VynlShowcaseCatalog.playlists.map {
                LibraryPlaylist(
                    id = it.id,
                    title = it.title,
                    description = it.subtitle,
                    folderName = it.folderName,
                    collageArtworkKeys = listOf(it.artwork),
                    trackCount = it.trackCount
                )
            },
            likedCount = likedTrackIds.size
        )
    }
    LibraryScreen(
        uiState = fallbackState,
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        notificationsEnabled = notificationsEnabled,
        bottomContentPadding = bottomContentPadding,
        listState = listState,
        callbacks = LibraryScreenCallbacks(
            onAvatarClick = onAvatarClick,
            onNotificationsClick = onNotificationsClick,
            onTrackClick = { track, _ -> onTrackClick(track) },
            onToggleLike = onToggleLike
        ),
        modifier = modifier
    )
}

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    notificationsEnabled: Boolean,
    bottomContentPadding: Dp,
    listState: LazyListState,
    callbacks: LibraryScreenCallbacks,
    modifier: Modifier = Modifier
) {
    val spacing = VynlThemeTokens.spacing
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var toolsMenuExpanded by remember { mutableStateOf(false) }
    var showDuplicatesDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var exportTargetPlaylist by remember { mutableStateOf<LibraryPlaylist?>(null) }
    val selectedFilter = uiState.controls.selectedFilter
    val selectedSort = uiState.controls.selectedSort
    val songQueue = remember(uiState.filteredTracks) { uiState.filteredTracks.map { it.track } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = bottomContentPadding + spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier
                .fillMaxSize()
                .testTag("library_screen")
        ) {
            item(key = "library_header") {
                LibraryHeaderBar(
                    selectedSort = selectedSort,
                    sortMenuExpanded = sortMenuExpanded,
                    toolsMenuExpanded = toolsMenuExpanded,
                    selectionMode = uiState.controls.selectionMode,
                    notificationsEnabled = notificationsEnabled,
                    onToggleSortMenu = { sortMenuExpanded = it },
                    onToggleToolsMenu = { toolsMenuExpanded = it },
                    actions = LibraryHeaderActions(
                        onSelectSort = {
                            callbacks.onSelectSort(it)
                            sortMenuExpanded = false
                        },
                        onToggleSelectionMode = callbacks.onToggleSelectionMode,
                        onOpenCreatePlaylist = callbacks.onOpenCreatePlaylist,
                        onOpenSmartBuilder = {
                            toolsMenuExpanded = false
                            callbacks.onOpenSmartPlaylistBuilder()
                        },
                        onOpenScanner = {
                            toolsMenuExpanded = false
                            callbacks.onOpenLocalScanner()
                        },
                        onOpenImport = {
                            toolsMenuExpanded = false
                            showImportDialog = true
                        },
                        onOpenDuplicates = {
                            toolsMenuExpanded = false
                            showDuplicatesDialog = true
                        },
                        onNotificationsClick = callbacks.onNotificationsClick,
                        onAvatarClick = callbacks.onAvatarClick
                    )
                )
            }

            item(key = "library_filters") {
                LibraryFilterRow(
                    selectedFilter = selectedFilter,
                    folders = uiState.folders,
                    selectedFolder = uiState.controls.selectedFolder,
                    onSelectFilter = callbacks.onSelectFilter,
                    onSelectFolder = callbacks.onSelectFolder
                )
            }

            item(key = "library_quick_search") {
                LibraryQuickSearchField(
                    query = uiState.controls.quickSearchQuery,
                    onQueryChange = callbacks.onQuickSearchChange
                )
            }

            item(key = "pinned_collections") {
                LibraryPinnedBuckets(
                    likedCount = likedTrackIds.size.coerceAtLeast(uiState.likedCount),
                    downloadedCount = uiState.downloadedCount,
                    historyCount = uiState.history.size,
                    duplicateGroupCount = uiState.duplicateGroups.size,
                    onOpenSongs = { callbacks.onSelectFilter(LibraryFilter.SONGS) },
                    onOpenHistory = callbacks.onOpenListeningHistory,
                    onOpenDuplicates = { showDuplicatesDialog = true }
                )
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.PLAYLISTS) {
                libraryPlaylistsSection(
                    uiState = uiState,
                    selectedSort = selectedSort,
                    callbacks = callbacks,
                    onExportPlaylist = { exportTargetPlaylist = it }
                )
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.ALBUMS) {
                item(key = "library_albums") {
                    SavedAlbumsSection(
                        albums = uiState.savedAlbums.map { it.album },
                        onAlbumClick = callbacks.onOpenAlbumDetail
                    )
                }
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.ARTISTS) {
                item(key = "library_artists") {
                    FollowedArtistsSection(
                        artists = uiState.followedArtists.map { it.artist },
                        onArtistClick = callbacks.onOpenArtistDetail
                    )
                }
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.SONGS) {
                librarySongsSection(
                    uiState = uiState,
                    activeTrackId = activeTrackId,
                    likedTrackIds = likedTrackIds,
                    songQueue = songQueue,
                    callbacks = callbacks
                )
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = uiState.controls.selectionMode,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomContentPadding + 8.dp, start = spacing.md, end = spacing.md)
        ) {
            MultiSelectActionBar(
                selectedCount = uiState.controls.selectedTrackIds.size,
                onAddToPlaylist = { showAddToPlaylistDialog = true },
                onBatchTagEdit = {
                    val ids = uiState.controls.selectedTrackIds.toList()
                    if (ids.isNotEmpty()) callbacks.onOpenBatchTagEditor(ids)
                },
                onClear = callbacks.onClearSelection
            )
        }
    }

    LibraryDialogsHost(
        uiState = uiState,
        showDuplicatesDialog = showDuplicatesDialog,
        showImportDialog = showImportDialog,
        showAddToPlaylistDialog = showAddToPlaylistDialog,
        exportTargetPlaylist = exportTargetPlaylist,
        callbacks = callbacks,
        onDismissDuplicates = { showDuplicatesDialog = false },
        onDismissImport = { showImportDialog = false },
        onDismissAddToPlaylist = { showAddToPlaylistDialog = false },
        onDismissExport = { exportTargetPlaylist = null }
    )
}

@Composable
private fun LibraryQuickSearchField(query: String, onQueryChange: (String) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Filter playlists, artists, or tracks") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear filter")
                }
            }
        },
        singleLine = true,
        shape = VynlShapeTokens.pill,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
            .testTag("library_quick_search_input")
    )
}

private fun LazyListScope.libraryPlaylistsSection(
    uiState: LibraryUiState,
    selectedSort: LibrarySort,
    callbacks: LibraryScreenCallbacks,
    onExportPlaylist: (LibraryPlaylist) -> Unit
) {
    if (uiState.autoPlaylists.isNotEmpty()) {
        item(key = "auto_playlists_section") {
            AutoPlaylistsSection(
                autoPlaylists = uiState.autoPlaylists,
                onSelectAutoPlaylist = callbacks.onOpenAutoPlaylist
            )
        }
    }
    item(key = "library_playlists_header") {
        VynlSectionHeader(
            title = "Playlists (${uiState.playlists.size})",
            subtitle = if (selectedSort == LibrarySort.CUSTOM_ORDER) {
                "Hold & drag handles to reorder"
            } else {
                "Sorted by ${selectedSort.label}"
            }
        )
    }
    itemsIndexed(
        items = uiState.playlists,
        key = { _, ply -> ply.id },
        contentType = { _, _ -> "library_playlist" }
    ) { index, playlist ->
        val canDrag = selectedSort == LibrarySort.CUSTOM_ORDER &&
            uiState.controls.selectedFolder == null &&
            uiState.controls.quickSearchQuery.isBlank()
        val rowContent: @Composable (Modifier) -> Unit = { dragMod ->
            val spacing = VynlThemeTokens.spacing
            LibraryPlaylistRow(
                playlist = playlist,
                showDragHandle = canDrag,
                dragModifier = dragMod,
                onClick = { callbacks.onOpenPlaylistDetail(playlist) },
                onTogglePin = { callbacks.onTogglePinPlaylist(playlist.id) },
                onExport = { onExportPlaylist(playlist) },
                modifier = Modifier.padding(horizontal = spacing.md)
            )
        }
        if (canDrag) {
            DraggableOrderRowContainer(
                index = index,
                itemCount = uiState.playlists.size,
                onMove = callbacks.onMovePlaylistOrder,
                content = rowContent
            )
        } else {
            rowContent(Modifier)
        }
    }
}

private fun LazyListScope.librarySongsSection(
    uiState: LibraryUiState,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    songQueue: List<TrackItem>,
    callbacks: LibraryScreenCallbacks
) {
    item(key = "library_songs_header") {
        VynlSectionHeader(
            title = "Saved Songs (${uiState.filteredTracks.size})",
            subtitle = if (uiState.controls.selectionMode) {
                "${uiState.controls.selectedTrackIds.size} selected"
            } else {
                null
            }
        )
    }
    items(
        items = uiState.filteredTracks,
        key = { "lib_trk_${it.track.id}" },
        contentType = { "library_track" }
    ) { entry ->
        val track = entry.track
        val isSelected = track.id in uiState.controls.selectedTrackIds
        LibrarySongItemRow(
            track = track,
            selectionMode = uiState.controls.selectionMode,
            isSelected = isSelected,
            isLiked = track.id in likedTrackIds || entry.isLiked,
            isActive = track.id == activeTrackId,
            onClick = {
                if (uiState.controls.selectionMode) {
                    callbacks.onToggleTrackSelected(track.id)
                } else {
                    callbacks.onTrackClick(track, songQueue)
                }
            },
            onToggleLike = { callbacks.onToggleLike(track.id) },
            onPlayNext = { callbacks.onPlayNext(track) },
            onAddToQueue = { callbacks.onAddToQueue(track) }
        )
    }
}

@Composable
private fun LibraryDialogsHost(
    uiState: LibraryUiState,
    showDuplicatesDialog: Boolean,
    showImportDialog: Boolean,
    showAddToPlaylistDialog: Boolean,
    exportTargetPlaylist: LibraryPlaylist?,
    callbacks: LibraryScreenCallbacks,
    onDismissDuplicates: () -> Unit,
    onDismissImport: () -> Unit,
    onDismissAddToPlaylist: () -> Unit,
    onDismissExport: () -> Unit
) {
    if (showDuplicatesDialog) {
        DuplicateCleanerDialog(
            duplicateGroups = uiState.duplicateGroups,
            onMergeGroup = callbacks.onMergeDuplicateGroup,
            onDismiss = onDismissDuplicates
        )
    }
    if (showImportDialog) {
        PlaylistImportDialog(
            onPickFile = callbacks.onPickImportFile,
            onImportRawText = callbacks.onImportRawText,
            onDismiss = onDismissImport
        )
    }
    if (showAddToPlaylistDialog) {
        AddToPlaylistDialog(
            playlists = uiState.playlists,
            onSelectPlaylist = callbacks.onAddSelectedToPlaylist,
            onDismiss = onDismissAddToPlaylist
        )
    }
    exportTargetPlaylist?.let { target ->
        PlaylistExportFormatDialog(
            playlistTitle = target.title,
            onSelectFormat = { fmt -> callbacks.onRequestExportPlaylist(target, fmt) },
            onDismiss = onDismissExport
        )
    }
}

@Composable
private fun LibraryHeaderBar(
    selectedSort: LibrarySort,
    sortMenuExpanded: Boolean,
    toolsMenuExpanded: Boolean,
    selectionMode: Boolean,
    notificationsEnabled: Boolean,
    onToggleSortMenu: (Boolean) -> Unit,
    onToggleToolsMenu: (Boolean) -> Unit,
    actions: LibraryHeaderActions
) {
    val spacing = VynlThemeTokens.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Your Library",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = actions.onToggleSelectionMode,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_multiselect_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Checklist,
                    contentDescription = "Multi-select tracks",
                    tint = if (selectionMode) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            LibrarySortMenu(
                selectedSort = selectedSort,
                expanded = sortMenuExpanded,
                onToggle = onToggleSortMenu,
                onSelectSort = actions.onSelectSort
            )
            LibraryToolsMenu(
                expanded = toolsMenuExpanded,
                onToggle = onToggleToolsMenu,
                onOpenSmartBuilder = actions.onOpenSmartBuilder,
                onOpenScanner = actions.onOpenScanner,
                onOpenImport = actions.onOpenImport,
                onOpenDuplicates = actions.onOpenDuplicates
            )
            IconButton(
                onClick = actions.onOpenCreatePlaylist,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_create_playlist_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Create playlist",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            VynlNotificationBell(visible = notificationsEnabled, onClick = actions.onNotificationsClick)
            VynlAvatarButton(onClick = actions.onAvatarClick)
        }
    }
}

@Composable
private fun LibrarySortMenu(
    selectedSort: LibrarySort,
    expanded: Boolean,
    onToggle: (Boolean) -> Unit,
    onSelectSort: (LibrarySort) -> Unit
) {
    Box {
        IconButton(
            onClick = { onToggle(true) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("library_sort_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Sort,
                contentDescription = "Sort library",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onToggle(false) }) {
            LibrarySort.entries.forEach { sort ->
                val isSelected = sort == selectedSort
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isSelected) "• ${sort.label}" else sort.label,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    },
                    onClick = { onSelectSort(sort) },
                    modifier = Modifier.testTag("library_sort_option_${sort.name}")
                )
            }
        }
    }
}

@Composable
private fun LibraryToolsMenu(
    expanded: Boolean,
    onToggle: (Boolean) -> Unit,
    onOpenSmartBuilder: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenDuplicates: () -> Unit
) {
    Box {
        IconButton(
            onClick = { onToggle(true) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("library_tools_button")
        ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "Library tools")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onToggle(false) }) {
            DropdownMenuItem(
                text = { Text("New Smart Playlist") },
                leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                onClick = onOpenSmartBuilder,
                modifier = Modifier.testTag("library_tool_smart_playlist")
            )
            DropdownMenuItem(
                text = { Text("Import Playlist (M3U/PLS/CSV/JSON)") },
                leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                onClick = onOpenImport,
                modifier = Modifier.testTag("library_tool_import")
            )
            DropdownMenuItem(
                text = { Text("Local Folder Scanner") },
                leadingIcon = { Icon(Icons.Outlined.FolderCopy, contentDescription = null) },
                onClick = onOpenScanner,
                modifier = Modifier.testTag("library_tool_scanner")
            )
            DropdownMenuItem(
                text = { Text("Cross-Source Duplicates") },
                leadingIcon = { Icon(Icons.Outlined.Merge, contentDescription = null) },
                onClick = onOpenDuplicates,
                modifier = Modifier.testTag("library_tool_duplicates")
            )
        }
    }
}

@Composable
private fun LibraryFilterRow(
    selectedFilter: LibraryFilter,
    folders: List<String>,
    selectedFolder: String?,
    onSelectFilter: (LibraryFilter) -> Unit,
    onSelectFolder: (String?) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            items(LibraryFilter.entries, key = { it.name }) { filter ->
                VynlFilterChip(
                    label = filter.label,
                    selected = filter == selectedFilter,
                    onClick = { onSelectFilter(filter) },
                    modifier = Modifier.testTag("library_filter_${filter.name}")
                )
            }
        }
        val showFolders = folders.isNotEmpty() &&
            (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.PLAYLISTS)
        if (showFolders) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                item(key = "folder_all") {
                    VynlFilterChip(
                        label = "All Folders",
                        selected = selectedFolder == null,
                        onClick = { onSelectFolder(null) }
                    )
                }
                items(folders, key = { "folder_$it" }) { folder ->
                    VynlFilterChip(
                        label = folder,
                        selected = folder == selectedFolder,
                        onClick = { onSelectFolder(if (folder == selectedFolder) null else folder) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryPinnedBuckets(
    likedCount: Int,
    downloadedCount: Int,
    historyCount: Int,
    duplicateGroupCount: Int,
    onOpenSongs: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDuplicates: () -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(
        modifier = Modifier.padding(horizontal = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            PinnedBucketCard(
                icon = Icons.Filled.Favorite,
                title = "Liked Songs",
                subtitle = "$likedCount saved",
                onClick = onOpenSongs,
                modifier = Modifier.weight(1f)
            )
            PinnedBucketCard(
                icon = Icons.Filled.DownloadDone,
                title = "Downloaded",
                subtitle = "$downloadedCount offline",
                onClick = onOpenSongs,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            PinnedBucketCard(
                icon = Icons.Outlined.History,
                title = "Listening History",
                subtitle = "$historyCount plays logged",
                onClick = onOpenHistory,
                modifier = Modifier
                    .weight(1f)
                    .testTag("library_history_bucket")
            )
            PinnedBucketCard(
                icon = Icons.Outlined.Merge,
                title = "Duplicates",
                subtitle = if (duplicateGroupCount == 0) "Clean library" else "$duplicateGroupCount group(s)",
                onClick = onOpenDuplicates,
                modifier = Modifier
                    .weight(1f)
                    .testTag("library_duplicates_bucket")
            )
        }
    }
}

@Composable
private fun AutoPlaylistsSection(
    autoPlaylists: List<AutoPlaylistSummary>,
    onSelectAutoPlaylist: (AutoPlaylistKind) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Auto-Playlists")
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            items(autoPlaylists, key = { it.kind.id }) { summary ->
                Surface(
                    shape = VynlShapeTokens.sleeveMedium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .width(190.dp)
                        .clip(VynlShapeTokens.sleeveMedium)
                        .clickable { onSelectAutoPlaylist(summary.kind) }
                        .testTag("auto_playlist_card_${summary.kind.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VynlArtworkImage(
                            artwork = summary.kind.artwork,
                            artworkUrl = summary.previewTracks.firstOrNull()?.artworkUrl,
                            contentDescription = "${summary.kind.title} artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(VynlShapeTokens.sleeveSmall)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = summary.kind.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${summary.trackCount} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPlaylistRow(
    playlist: LibraryPlaylist,
    showDragHandle: Boolean,
    dragModifier: Modifier,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(VynlShapeTokens.sleeveMedium)
            .clickable(onClick = onClick)
            .testTag("library_playlist_row_${playlist.id}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDragHandle) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = dragModifier
                        .minimumInteractiveComponentSize()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Reorder ${playlist.title}"
                        }
                        .testTag("playlist_drag_${playlist.id}")
                ) {
                    PlaylistDragHandleIcon()
                }
            }
            VynlPlaylistCoverArt(playlist = playlist, size = 56.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (playlist.description.isNotBlank()) {
                        "${playlist.trackCount} tracks · ${playlist.description}"
                    } else {
                        "${playlist.trackCount} tracks"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (playlist.folderName != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = playlist.folderName.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onTogglePin,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (playlist.isPinnedToHome) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = "Pin to Home",
                    tint = if (playlist.isPinnedToHome) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onExport,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileUpload,
                    contentDescription = "Export playlist",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SavedAlbumsSection(albums: List<AlbumItem>, onAlbumClick: (AlbumItem) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Saved Albums (${albums.size})")
        albums.forEach { album ->
            Surface(
                shape = VynlShapeTokens.sleeveMedium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
                    .clip(VynlShapeTokens.sleeveMedium)
                    .clickable { onAlbumClick(album) }
                    .testTag("library_album_card_${album.id}")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VynlArtworkImage(
                        artwork = album.artwork,
                        artworkUrl = album.artworkUrl,
                        contentDescription = "${album.title} cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(VynlShapeTokens.sleeveSmall)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(album.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${album.artist} · ${album.year} · ${album.trackCount} tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VynlSourceBadge(label = album.source.badgeLabel)
                }
            }
        }
    }
}

@Composable
private fun FollowedArtistsSection(artists: List<ArtistItem>, onArtistClick: (ArtistItem) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Followed Artists (${artists.size})")
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            items(artists, key = { "lib_${it.id}" }) { artist ->
                VynlArtistCircleTile(
                    name = artist.name,
                    subtitle = artist.genre,
                    artwork = artist.artwork,
                    artworkUrl = artist.artworkUrl,
                    onClick = { onArtistClick(artist) },
                    modifier = Modifier.testTag("library_artist_card_${artist.id}")
                )
            }
        }
    }
}

@Composable
private fun LibrarySongItemRow(
    track: TrackItem,
    selectionMode: Boolean,
    isSelected: Boolean,
    isLiked: Boolean,
    isActive: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xs)
            .testTag("library_song_row_${track.id}")
    ) {
        if (selectionMode) {
            IconButton(
                onClick = onClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Selected" else "Select track",
                    tint = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            VynlTrackRow(
                title = track.title,
                artist = track.artist,
                durationSeconds = track.durationSeconds,
                sourceBadge = track.source.badgeLabel,
                artwork = track.artwork,
                artworkUrl = track.artworkUrl,
                isLiked = isLiked,
                isActive = isActive,
                onPlayClick = onClick,
                onLikeClick = onToggleLike,
                onMoreClick = onClick,
                onPlayNextClick = onPlayNext,
                onAddToQueueClick = onAddToQueue
            )
        }
    }
}

@Composable
private fun MultiSelectActionBar(
    selectedCount: Int,
    onAddToPlaylist: () -> Unit,
    onBatchTagEdit: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        shape = VynlShapeTokens.sleeveLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_multiselect_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.titleSmall
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    enabled = selectedCount > 0,
                    onClick = onAddToPlaylist,
                    modifier = Modifier.testTag("multiselect_add_to_playlist")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Playlist")
                }
                TextButton(
                    enabled = selectedCount > 0,
                    onClick = onBatchTagEdit,
                    modifier = Modifier.testTag("multiselect_edit_tags")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tags")
                }
                IconButton(onClick = onClear) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close selection")
                }
            }
        }
    }
}

@Composable
private fun PinnedBucketCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .clip(VynlShapeTokens.sleeveMedium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryDarkPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.DARK)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            LibraryScreen(
                activeTrackId = "trk_01",
                likedTrackIds = setOf("trk_01", "trk_02"),
                notificationsEnabled = false,
                bottomContentPadding = 80.dp,
                listState = rememberLazyListState(),
                onAvatarClick = {},
                onNotificationsClick = {},
                onTrackClick = {},
                onToggleLike = {}
            )
        }
    }
}
