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

import androidx.compose.runtime.Immutable
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.DuplicateTrackGroup
import com.vynl.core.model.LibraryFilter
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibrarySort
import com.vynl.core.model.PlaylistExportFormat
import com.vynl.core.model.TrackItem

@Immutable
data class LibraryRouteNavigation(
    val onAvatarClick: () -> Unit = {},
    val onNotificationsClick: () -> Unit = {},
    val onOpenCreatePlaylist: () -> Unit = {},
    val onOpenSmartPlaylistBuilder: () -> Unit = {},
    val onOpenLocalScanner: () -> Unit = {},
    val onOpenListeningHistory: () -> Unit = {},
    val onOpenPlaylistDetail: (LibraryPlaylist) -> Unit = {},
    val onOpenAutoPlaylist: (AutoPlaylistKind) -> Unit = {},
    val onOpenAlbumDetail: (AlbumItem) -> Unit = {},
    val onOpenArtistDetail: (ArtistItem) -> Unit = {},
    val onOpenBatchTagEditor: (List<String>) -> Unit = {}
)

@Immutable
data class LibraryScreenCallbacks(
    val onAvatarClick: () -> Unit = {},
    val onNotificationsClick: () -> Unit = {},
    val onSelectFilter: (LibraryFilter) -> Unit = {},
    val onSelectSort: (LibrarySort) -> Unit = {},
    val onSelectFolder: (String?) -> Unit = {},
    val onQuickSearchChange: (String) -> Unit = {},
    val onOpenCreatePlaylist: () -> Unit = {},
    val onOpenSmartPlaylistBuilder: () -> Unit = {},
    val onOpenLocalScanner: () -> Unit = {},
    val onOpenListeningHistory: () -> Unit = {},
    val onOpenPlaylistDetail: (LibraryPlaylist) -> Unit = {},
    val onOpenAutoPlaylist: (AutoPlaylistKind) -> Unit = {},
    val onOpenAlbumDetail: (AlbumItem) -> Unit = {},
    val onOpenArtistDetail: (ArtistItem) -> Unit = {},
    val onTrackClick: (TrackItem, List<TrackItem>) -> Unit = { _, _ -> },
    val onPlayNext: (TrackItem) -> Unit = {},
    val onAddToQueue: (TrackItem) -> Unit = {},
    val onToggleLike: (String) -> Unit = {},
    val onTogglePinPlaylist: (String) -> Unit = {},
    val onMovePlaylistOrder: (Int, Int) -> Unit = { _, _ -> },
    val onToggleSelectionMode: () -> Unit = {},
    val onToggleTrackSelected: (String) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onAddSelectedToPlaylist: (LibraryPlaylist) -> Unit = {},
    val onOpenBatchTagEditor: (List<String>) -> Unit = {},
    val onMergeDuplicateGroup: (DuplicateTrackGroup, String) -> Unit = { _, _ -> },
    val onPickImportFile: () -> Unit = {},
    val onImportRawText: (String, String) -> Unit = { _, _ -> },
    val onRequestExportPlaylist: (LibraryPlaylist, PlaylistExportFormat) -> Unit = { _, _ -> }
)

@Immutable
data class LibraryHeaderActions(
    val onSelectSort: (LibrarySort) -> Unit,
    val onToggleSelectionMode: () -> Unit,
    val onOpenCreatePlaylist: () -> Unit,
    val onOpenSmartBuilder: () -> Unit,
    val onOpenScanner: () -> Unit,
    val onOpenImport: () -> Unit,
    val onOpenDuplicates: () -> Unit,
    val onNotificationsClick: () -> Unit,
    val onAvatarClick: () -> Unit
)

@Immutable
data class PlaylistDetailCallbacks(
    val onBack: () -> Unit,
    val onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    val onPlayNext: (TrackItem) -> Unit,
    val onAddToQueue: (TrackItem) -> Unit,
    val onToggleLike: (String) -> Unit,
    val onTogglePinToHome: () -> Unit,
    val onEditPlaylist: () -> Unit,
    val onAddTracksToPlaylist: (List<TrackItem>) -> Unit,
    val onRemoveTrackFromPlaylist: (String) -> Unit,
    val onMovePlaylistTrack: (Int, Int) -> Unit,
    val onOpenExport: () -> Unit,
    val onOpenBatchTagEditor: (List<String>) -> Unit
)
