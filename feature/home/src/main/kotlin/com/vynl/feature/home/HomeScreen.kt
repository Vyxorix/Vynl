/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.components.VynlArtistCircleTile
import com.vynl.core.designsystem.components.VynlAvatarButton
import com.vynl.core.designsystem.components.VynlMediaCard
import com.vynl.core.designsystem.components.VynlNotificationBell
import com.vynl.core.designsystem.components.VynlQuickAccessTile
import com.vynl.core.designsystem.components.VynlSectionHeader
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlTrackRow
import com.vynl.core.designsystem.components.VynlWordmark
import com.vynl.core.designsystem.components.toDrawableRes
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.TrackItem
import com.vynl.core.model.VynlThemeConfig

@Composable
fun HomeScreen(
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    discoveryEnabled: Boolean,
    notificationsEnabled: Boolean,
    showDebugGalleryShortcut: Boolean,
    bottomContentPadding: Dp,
    listState: LazyListState,
    onAvatarClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onOpenDesignGallery: () -> Unit,
    onTrackClick: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    modifier: Modifier = Modifier,
    pinnedPlaylists: List<PlaylistItem> = VynlShowcaseCatalog.playlists,
    recentTracks: List<TrackItem> = VynlShowcaseCatalog.tracks.take(3),
    onPlaylistClick: (PlaylistItem) -> Unit = {}
) {
    val spacing = VynlThemeTokens.spacing
    val tracks = VynlShowcaseCatalog.tracks
    val continueTrack = recentTracks.firstOrNull() ?: tracks.first()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = bottomContentPadding + spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen")
    ) {
        item(key = "home_header") {
            HomeHeaderBar(
                notificationsEnabled = notificationsEnabled,
                showDebugGalleryShortcut = showDebugGalleryShortcut,
                onAvatarClick = onAvatarClick,
                onNotificationsClick = onNotificationsClick,
                onOpenDesignGallery = onOpenDesignGallery
            )
        }
        item(key = "quick_access") {
            HomeQuickAccessGrid(
                playlists = pinnedPlaylists,
                onPlaylistClick = { playlist ->
                    onPlaylistClick(playlist)
                }
            )
        }
        item(key = "continue_listening") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                VynlSectionHeader(
                    title = "Continue Listening",
                    subtitle = "Pick up where the stylus left off"
                )
                ContinueListeningCard(
                    track = continueTrack,
                    progress = 0.42f,
                    onResumeClick = { onTrackClick(continueTrack) },
                    modifier = Modifier.padding(horizontal = spacing.md)
                )
            }
        }
        item(key = "recently_played") {
            HomeRecentlyPlayedSection(
                tracks = recentTracks,
                activeTrackId = activeTrackId,
                likedTrackIds = likedTrackIds,
                onTrackClick = onTrackClick,
                onToggleLike = onToggleLike
            )
        }
        item(key = "made_for_you") {
            HomeMadeForYouSection(
                visible = discoveryEnabled,
                onMixClick = { onTrackClick(tracks[1]) }
            )
        }
        item(key = "favorite_artists") {
            HomeFavoriteArtistsSection(
                onArtistClick = { onTrackClick(tracks[2]) }
            )
        }
        item(key = "recommended_albums") {
            HomeRecommendedAlbumsSection(
                visible = discoveryEnabled,
                onAlbumClick = { onTrackClick(tracks[0]) }
            )
        }
    }
}

@Composable
private fun HomeHeaderBar(
    notificationsEnabled: Boolean,
    showDebugGalleryShortcut: Boolean,
    onAvatarClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onOpenDesignGallery: () -> Unit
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
        VynlWordmark()
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showDebugGalleryShortcut) {
                IconButton(
                    onClick = onOpenDesignGallery,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("debug_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = "Open Design Gallery",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            VynlNotificationBell(
                visible = notificationsEnabled,
                onClick = onNotificationsClick
            )
            VynlAvatarButton(onClick = onAvatarClick)
        }
    }
}

@Composable
private fun HomeQuickAccessGrid(playlists: List<PlaylistItem>, onPlaylistClick: (PlaylistItem) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(
        modifier = Modifier.padding(horizontal = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        playlists.take(6).chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                rowItems.forEach { playlist ->
                    VynlQuickAccessTile(
                        title = playlist.title,
                        subtitle = "${playlist.trackCount} tracks",
                        artwork = playlist.artwork,
                        artworkUrl = playlist.artworkUrl,
                        onClick = { onPlaylistClick(playlist) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HomeRecentlyPlayedSection(
    tracks: List<TrackItem>,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onTrackClick: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Recently Played")
        tracks.take(4).forEach { track ->
            VynlTrackRow(
                title = track.title,
                artist = track.artist,
                durationSeconds = track.durationSeconds,
                sourceBadge = track.source.badgeLabel,
                artwork = track.artwork,
                artworkUrl = track.artworkUrl,
                isLiked = track.id in likedTrackIds,
                isActive = track.id == activeTrackId,
                onPlayClick = { onTrackClick(track) },
                onLikeClick = { onToggleLike(track.id) },
                onMoreClick = { onTrackClick(track) },
                modifier = Modifier.padding(horizontal = spacing.xs)
            )
        }
    }
}

@Composable
private fun HomeMadeForYouSection(visible: Boolean, onMixClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            VynlSectionHeader(
                title = "Made For You",
                subtitle = "On-device taste blends from enabled sources"
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                items(VynlShowcaseCatalog.mixes, key = { it.id }) { mix ->
                    VynlMediaCard(
                        title = mix.title,
                        subtitle = mix.subtitle,
                        artwork = mix.artwork,
                        badgeLabel = mix.tag,
                        onClick = onMixClick
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeFavoriteArtistsSection(onArtistClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        VynlSectionHeader(title = "Favorite Artists")
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            items(VynlShowcaseCatalog.artists, key = { it.id }) { artist ->
                VynlArtistCircleTile(
                    name = artist.name,
                    subtitle = artist.genre,
                    artwork = artist.artwork,
                    onClick = onArtistClick
                )
            }
        }
    }
}

@Composable
private fun HomeRecommendedAlbumsSection(visible: Boolean, onAlbumClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            VynlSectionHeader(title = "Recommended Albums")
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                items(VynlShowcaseCatalog.albums, key = { it.id }) { album ->
                    VynlMediaCard(
                        title = album.title,
                        subtitle = "${album.artist} · ${album.year}",
                        artwork = album.artwork,
                        badgeLabel = album.source.badgeLabel,
                        onClick = onAlbumClick
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueListeningCard(
    track: TrackItem,
    progress: Float,
    onResumeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glow = Brush.radialGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
            Color.Transparent
        )
    )
    Surface(
        shape = VynlShapeTokens.sleeveLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(VynlShapeTokens.sleeveLarge)
            .clickable(onClick = onResumeClick)
    ) {
        Box(modifier = Modifier.background(glow)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = track.artwork.toDrawableRes()),
                    contentDescription = "${track.album} artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(VynlShapeTokens.sleeveMedium)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VynlSourceBadge(label = track.source.badgeLabel, highlighted = true)
                        Text(
                            text = track.qualityBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} · ${track.album}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Resume ${track.title}",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeDarkPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.DARK)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeScreen(
                activeTrackId = "trk_01",
                likedTrackIds = setOf("trk_01", "trk_02"),
                discoveryEnabled = true,
                notificationsEnabled = true,
                showDebugGalleryShortcut = true,
                bottomContentPadding = 80.dp,
                listState = rememberLazyListState(),
                onAvatarClick = {},
                onNotificationsClick = {},
                onOpenDesignGallery = {},
                onTrackClick = {},
                onToggleLike = {}
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeLightPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.LIGHT)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeScreen(
                activeTrackId = "trk_01",
                likedTrackIds = setOf("trk_01"),
                discoveryEnabled = false,
                notificationsEnabled = false,
                showDebugGalleryShortcut = false,
                bottomContentPadding = 80.dp,
                listState = rememberLazyListState(),
                onAvatarClick = {},
                onNotificationsClick = {},
                onOpenDesignGallery = {},
                onTrackClick = {},
                onToggleLike = {}
            )
        }
    }
}
