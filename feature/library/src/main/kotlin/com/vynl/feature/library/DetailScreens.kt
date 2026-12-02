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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vynl.core.designsystem.components.VynlArtworkImage
import com.vynl.core.designsystem.components.VynlPrimaryButton
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlStateKind
import com.vynl.core.designsystem.components.VynlStateView
import com.vynl.core.designsystem.components.VynlTonalButton
import com.vynl.core.designsystem.components.VynlTrackRow
import com.vynl.core.designsystem.components.formatDurationSeconds
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.TrackItem

@Composable
fun PlaylistDetailScreen(
    playlist: LibraryPlaylist,
    tracks: List<LibraryTrackEntry>,
    allLibraryTracks: List<LibraryTrackEntry>,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    callbacks: PlaylistDetailCallbacks,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = callbacks.onBack)
    var showAddTracksDialog by remember { mutableStateOf(false) }
    val domainTracks = remember(tracks) { tracks.map { it.track } }
    val totalMinutes = remember(playlist.totalDurationSeconds) { (playlist.totalDurationSeconds / 60).coerceAtLeast(0) }

    CollapsingParallaxHeroScaffold(
        collapsedTitle = playlist.title,
        testTag = "playlist_detail_screen",
        onBack = callbacks.onBack,
        topBarActions = {
            PlaylistDetailTopActions(
                isPinned = playlist.isPinnedToHome,
                onTogglePinToHome = callbacks.onTogglePinToHome,
                onOpenExport = callbacks.onOpenExport,
                onEditPlaylist = callbacks.onEditPlaylist
            )
        },
        heroContent = {
            PlaylistHeroSection(
                playlist = playlist,
                trackCount = tracks.size,
                totalMinutes = totalMinutes,
                hasTracks = domainTracks.isNotEmpty(),
                onPlayAll = {
                    domainTracks.firstOrNull()?.let { callbacks.onPlayTrack(it, domainTracks) }
                },
                onShuffle = {
                    if (domainTracks.isNotEmpty()) {
                        val shuffled = domainTracks.shuffled()
                        callbacks.onPlayTrack(shuffled.first(), shuffled)
                    }
                },
                onAddTracks = if (!playlist.isSmartPlaylist) {
                    { showAddTracksDialog = true }
                } else {
                    null
                },
                onBatchTags = if (domainTracks.isNotEmpty()) {
                    { callbacks.onOpenBatchTagEditor(domainTracks.map { it.id }) }
                } else {
                    null
                }
            )
        },
        bodyContent = {
            if (tracks.isEmpty()) {
                item(key = "empty_playlist") {
                    VynlStateView(
                        kind = VynlStateKind.EMPTY,
                        title = if (playlist.isSmartPlaylist) "No Rules Match Yet" else "Empty Sleeve",
                        message = if (playlist.isSmartPlaylist) {
                            "Adjust smart playlist rules to pull matching tracks from your library."
                        } else {
                            "Add tracks from your library to build this crate."
                        },
                        actionLabel = if (playlist.isSmartPlaylist) "Edit Rules" else "Add Tracks",
                        onActionClick = if (playlist.isSmartPlaylist) {
                            callbacks.onEditPlaylist
                        } else {
                            { showAddTracksDialog = true }
                        },
                        modifier = Modifier.padding(horizontal = VynlThemeTokens.spacing.md)
                    )
                }
            } else {
                itemsIndexed(
                    items = tracks,
                    key = { _, entry -> "ply_trk_${entry.track.id}" },
                    contentType = { _, _ -> "playlist_track" }
                ) { index, entry ->
                    PlaylistTrackDetailRow(
                        index = index,
                        totalCount = tracks.size,
                        entry = entry,
                        canReorder = !playlist.isSmartPlaylist,
                        isActive = entry.track.id == activeTrackId,
                        isLiked = entry.track.id in likedTrackIds,
                        onMove = callbacks.onMovePlaylistTrack,
                        onPlay = { callbacks.onPlayTrack(entry.track, domainTracks) },
                        onPlayNext = { callbacks.onPlayNext(entry.track) },
                        onAddToQueue = { callbacks.onAddToQueue(entry.track) },
                        onToggleLike = { callbacks.onToggleLike(entry.track.id) },
                        onRemove = if (!playlist.isSmartPlaylist) {
                            { callbacks.onRemoveTrackFromPlaylist(entry.track.id) }
                        } else {
                            null
                        }
                    )
                }
            }
        },
        modifier = modifier
    )

    if (showAddTracksDialog) {
        PickTracksForPlaylistDialog(
            allTracks = allLibraryTracks,
            existingTrackIds = tracks.mapTo(mutableSetOf()) { it.track.id },
            onConfirmAdd = callbacks.onAddTracksToPlaylist,
            onDismiss = { showAddTracksDialog = false }
        )
    }
}

@Composable
private fun PlaylistDetailTopActions(
    isPinned: Boolean,
    onTogglePinToHome: () -> Unit,
    onOpenExport: () -> Unit,
    onEditPlaylist: () -> Unit
) {
    IconButton(
        onClick = onTogglePinToHome,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("playlist_detail_pin_button")
    ) {
        val tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        Icon(
            imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
            contentDescription = if (isPinned) "Unpin from Home" else "Pin to Home",
            tint = tint
        )
    }
    IconButton(
        onClick = onOpenExport,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("playlist_detail_export_button")
    ) {
        Icon(Icons.Outlined.FileUpload, contentDescription = "Export playlist")
    }
    IconButton(
        onClick = onEditPlaylist,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("playlist_detail_edit_button")
    ) {
        Icon(Icons.Outlined.Edit, contentDescription = "Edit playlist")
    }
}

@Composable
private fun PlaylistHeroSection(
    playlist: LibraryPlaylist,
    trackCount: Int,
    totalMinutes: Int,
    hasTracks: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onAddTracks: (() -> Unit)?,
    onBatchTags: (() -> Unit)?
) {
    val spacing = VynlThemeTokens.spacing
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        VynlPlaylistCoverArt(
            playlist = playlist,
            size = 192.dp,
            shape = VynlShapeTokens.sleeveLarge
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (playlist.isSmartPlaylist) {
                VynlSourceBadge(label = "SMART RULES", highlighted = true)
            }
            playlist.folderName?.let { folder ->
                Surface(
                    shape = VynlShapeTokens.pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(folder, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text(
                text = "$trackCount tracks · $totalMinutes min",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = playlist.title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (playlist.description.isNotBlank()) {
            Text(
                text = playlist.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            modifier = Modifier.fillMaxWidth()
        ) {
            VynlPrimaryButton(
                text = "Play All",
                leadingIcon = Icons.Rounded.PlayArrow,
                enabled = hasTracks,
                onClick = onPlayAll,
                modifier = Modifier
                    .weight(1f)
                    .testTag("detail_play_all_button")
            )
            VynlTonalButton(
                text = "Shuffle",
                leadingIcon = Icons.Rounded.Shuffle,
                enabled = hasTracks,
                onClick = onShuffle,
                modifier = Modifier
                    .weight(1f)
                    .testTag("detail_shuffle_button")
            )
        }
        if (onAddTracks != null || onBatchTags != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (onAddTracks != null) {
                    VynlTonalButton(
                        text = "Add Tracks",
                        leadingIcon = Icons.Rounded.Add,
                        onClick = onAddTracks,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("playlist_add_tracks_button")
                    )
                }
                if (onBatchTags != null) {
                    VynlTonalButton(
                        text = "Edit Tags",
                        leadingIcon = Icons.Outlined.Edit,
                        onClick = onBatchTags,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("playlist_batch_tags_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistTrackDetailRow(
    index: Int,
    totalCount: Int,
    entry: LibraryTrackEntry,
    canReorder: Boolean,
    isActive: Boolean,
    isLiked: Boolean,
    onMove: (Int, Int) -> Unit,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleLike: () -> Unit,
    onRemove: (() -> Unit)?
) {
    val content: @Composable (Modifier) -> Unit = { dragModifier ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (canReorder) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = dragModifier
                        .minimumInteractiveComponentSize()
                        .padding(start = 4.dp)
                        .testTag("playlist_track_drag_$index")
                ) {
                    PlaylistDragHandleIcon()
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                VynlTrackRow(
                    title = entry.track.title,
                    artist = entry.track.artist,
                    durationSeconds = entry.track.durationSeconds,
                    sourceBadge = entry.track.source.badgeLabel,
                    artwork = entry.track.artwork,
                    artworkUrl = entry.track.artworkUrl,
                    isLiked = isLiked,
                    isActive = isActive,
                    onPlayClick = onPlay,
                    onLikeClick = onToggleLike,
                    onMoreClick = onPlay,
                    onPlayNextClick = onPlayNext,
                    onAddToQueueClick = onAddToQueue
                )
            }
            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("playlist_remove_track_${entry.track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove from playlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (canReorder) {
        DraggableOrderRowContainer(
            index = index,
            itemCount = totalCount,
            onMove = onMove,
            content = content
        )
    } else {
        content(Modifier)
    }
}

@Composable
fun AutoPlaylistDetailScreen(
    kind: AutoPlaylistKind,
    tracks: List<TrackItem>,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val spacing = VynlThemeTokens.spacing
    val totalMinutes = remember(tracks) { (tracks.sumOf { it.durationSeconds } / 60).coerceAtLeast(0) }

    CollapsingParallaxHeroScaffold(
        collapsedTitle = kind.title,
        testTag = "auto_playlist_detail_screen",
        onBack = onBack,
        heroContent = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
            ) {
                VynlArtworkImage(
                    artwork = kind.artwork,
                    artworkUrl = tracks.firstOrNull()?.artworkUrl,
                    contentDescription = "${kind.title} artwork",
                    modifier = Modifier
                        .size(180.dp)
                        .clip(VynlShapeTokens.sleeveLarge)
                )
                VynlSourceBadge(label = "AUTO PLAYLIST · ${tracks.size} TRACKS · $totalMinutes MIN", highlighted = true)
                Text(kind.title, style = MaterialTheme.typography.displaySmall)
                Text(
                    text = kind.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VynlPrimaryButton(
                        text = "Play All",
                        leadingIcon = Icons.Rounded.PlayArrow,
                        enabled = tracks.isNotEmpty(),
                        onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } },
                        modifier = Modifier.weight(1f)
                    )
                    VynlTonalButton(
                        text = "Shuffle",
                        leadingIcon = Icons.Rounded.Shuffle,
                        enabled = tracks.isNotEmpty(),
                        onClick = {
                            if (tracks.isNotEmpty()) {
                                val shuffled = tracks.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        bodyContent = {
            if (tracks.isEmpty()) {
                item(key = "auto_empty") {
                    VynlStateView(
                        kind = VynlStateKind.EMPTY,
                        title = "Listening Data Building",
                        message = "Spin a few tracks across Vynl and this dynamic crate populates automatically.",
                        modifier = Modifier.padding(spacing.md)
                    )
                }
            } else {
                itemsIndexed(tracks, key = { idx, trk -> "auto_${trk.id}_$idx" }) { _, track ->
                    VynlTrackRow(
                        title = track.title,
                        artist = track.artist,
                        durationSeconds = track.durationSeconds,
                        sourceBadge = track.source.badgeLabel,
                        artwork = track.artwork,
                        artworkUrl = track.artworkUrl,
                        isLiked = track.id in likedTrackIds,
                        isActive = track.id == activeTrackId,
                        onPlayClick = { onPlayTrack(track, tracks) },
                        onLikeClick = { onToggleLike(track.id) },
                        onMoreClick = { onPlayTrack(track, tracks) },
                        onPlayNextClick = { onPlayNext(track) },
                        onAddToQueueClick = { onAddToQueue(track) }
                    )
                }
            }
        },
        modifier = modifier
    )
}

@Composable
fun AlbumDetailScreen(
    album: AlbumItem,
    tracks: List<TrackItem>,
    isSaved: Boolean,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onToggleSaveAlbum: () -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val spacing = VynlThemeTokens.spacing
    val totalDuration = remember(tracks) { formatDurationSeconds(tracks.sumOf { it.durationSeconds }) }

    CollapsingParallaxHeroScaffold(
        collapsedTitle = album.title,
        testTag = "album_detail_screen",
        onBack = onBack,
        topBarActions = {
            IconButton(
                onClick = onToggleSaveAlbum,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("album_save_toggle")
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Outlined.BookmarkAdded else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isSaved) "Remove saved album" else "Save album",
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        },
        heroContent = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
            ) {
                VynlArtworkImage(
                    artwork = album.artwork,
                    artworkUrl = album.artworkUrl ?: tracks.firstOrNull()?.artworkUrl,
                    contentDescription = "${album.title} sleeve",
                    modifier = Modifier
                        .size(196.dp)
                        .clip(VynlShapeTokens.sleeveLarge)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VynlSourceBadge(label = album.source.badgeLabel, highlighted = true)
                    Text(
                        text = "${album.year} · ${tracks.size.coerceAtLeast(album.trackCount)} tracks · $totalDuration",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(album.title, style = MaterialTheme.typography.displaySmall)
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VynlPrimaryButton(
                        text = "Play Album",
                        leadingIcon = Icons.Rounded.PlayArrow,
                        enabled = tracks.isNotEmpty(),
                        onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } },
                        modifier = Modifier.weight(1f)
                    )
                    VynlTonalButton(
                        text = if (isSaved) "Saved" else "Save Album",
                        leadingIcon = if (isSaved) Icons.Outlined.BookmarkAdded else Icons.Outlined.BookmarkBorder,
                        onClick = onToggleSaveAlbum,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        bodyContent = {
            if (tracks.isEmpty()) {
                item(key = "album_empty") {
                    VynlStateView(
                        kind = VynlStateKind.EMPTY,
                        title = "No Indexed Tracks",
                        message = "Tracks matching \"${album.title}\" will appear here once scanned or streamed.",
                        modifier = Modifier.padding(spacing.md)
                    )
                }
            } else {
                itemsIndexed(tracks, key = { idx, trk -> "alb_${trk.id}_$idx" }) { _, track ->
                    VynlTrackRow(
                        title = track.title,
                        artist = track.artist,
                        durationSeconds = track.durationSeconds,
                        sourceBadge = track.source.badgeLabel,
                        artwork = track.artwork,
                        artworkUrl = track.artworkUrl,
                        isLiked = track.id in likedTrackIds,
                        isActive = track.id == activeTrackId,
                        onPlayClick = { onPlayTrack(track, tracks) },
                        onLikeClick = { onToggleLike(track.id) },
                        onMoreClick = { onPlayTrack(track, tracks) },
                        onPlayNextClick = { onPlayNext(track) },
                        onAddToQueueClick = { onAddToQueue(track) }
                    )
                }
            }
        },
        modifier = modifier
    )
}

@Composable
fun ArtistDetailScreen(
    artist: ArtistItem,
    tracks: List<TrackItem>,
    isFollowing: Boolean,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onToggleFollow: () -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val spacing = VynlThemeTokens.spacing

    CollapsingParallaxHeroScaffold(
        collapsedTitle = artist.name,
        testTag = "artist_detail_screen",
        onBack = onBack,
        heroContent = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                ) {
                    VynlArtworkImage(
                        artwork = artist.artwork,
                        artworkUrl = artist.artworkUrl ?: tracks.firstOrNull()?.artworkUrl,
                        contentDescription = "${artist.name} portrait",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VynlSourceBadge(label = artist.source.badgeLabel, highlighted = true)
                    Text(
                        text = artist.genre,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(artist.name, style = MaterialTheme.typography.displaySmall)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VynlPrimaryButton(
                        text = "Play Top Cuts",
                        leadingIcon = Icons.Rounded.PlayArrow,
                        enabled = tracks.isNotEmpty(),
                        onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } },
                        modifier = Modifier.weight(1f)
                    )
                    VynlTonalButton(
                        text = if (isFollowing) "Following" else "Follow",
                        onClick = onToggleFollow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("artist_follow_button")
                    )
                }
            }
        },
        bodyContent = {
            if (tracks.isEmpty()) {
                item(key = "artist_empty") {
                    VynlStateView(
                        kind = VynlStateKind.EMPTY,
                        title = "No Tracks Cached",
                        message = "Tracks by ${artist.name} from Search or Local Scanner will appear here.",
                        modifier = Modifier.padding(spacing.md)
                    )
                }
            } else {
                itemsIndexed(tracks, key = { idx, trk -> "art_${trk.id}_$idx" }) { _, track ->
                    VynlTrackRow(
                        title = track.title,
                        artist = track.album,
                        durationSeconds = track.durationSeconds,
                        sourceBadge = track.source.badgeLabel,
                        artwork = track.artwork,
                        artworkUrl = track.artworkUrl,
                        isLiked = track.id in likedTrackIds,
                        isActive = track.id == activeTrackId,
                        onPlayClick = { onPlayTrack(track, tracks) },
                        onLikeClick = { onToggleLike(track.id) },
                        onMoreClick = { onPlayTrack(track, tracks) },
                        onPlayNextClick = { onPlayNext(track) },
                        onAddToQueueClick = { onAddToQueue(track) }
                    )
                }
            }
        },
        modifier = modifier
    )
}

@Composable
private fun CollapsingParallaxHeroScaffold(
    collapsedTitle: String,
    testTag: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    topBarActions: @Composable () -> Unit = {},
    heroContent: @Composable () -> Unit,
    bodyContent: LazyListScope.() -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    val listState = rememberLazyListState()
    val scrollOffset by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 600f else listState.firstVisibleItemScrollOffset.toFloat()
        }
    }
    val showCollapsedTitle by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 280 }
    }
    val glowBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
            Color.Transparent
        )
    )

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag(testTag)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 64.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                item(key = "hero_header") {
                    val collapseProgress = (scrollOffset / 420f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(glowBrush)
                            .graphicsLayer {
                                translationY = scrollOffset * 0.28f
                                alpha = 1f - (collapseProgress * 0.65f)
                                val scale = 1f - (collapseProgress * 0.08f)
                                scaleX = scale
                                scaleY = scale
                            }
                            .padding(vertical = spacing.md)
                    ) {
                        heroContent()
                    }
                }
                bodyContent()
            }

            Surface(
                color = if (showCollapsedTitle) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                } else {
                    Color.Transparent
                },
                border = if (showCollapsedTitle) {
                    BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xs, vertical = 4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showCollapsedTitle,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Text(
                                text = collapsedTitle,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    topBarActions()
                }
            }
        }
    }
}
