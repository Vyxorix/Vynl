/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.discover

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.vynl.core.designsystem.components.VynlFilterChip
import com.vynl.core.designsystem.components.VynlMediaCard
import com.vynl.core.designsystem.components.VynlNotificationBell
import com.vynl.core.designsystem.components.VynlPrimaryButton
import com.vynl.core.designsystem.components.VynlSectionHeader
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlTrackRow
import com.vynl.core.designsystem.components.toDrawableRes
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.TrackItem
import com.vynl.core.model.VynlThemeConfig

@Composable
fun DiscoverScreen(
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    discoveryEnabled: Boolean,
    notificationsEnabled: Boolean,
    bottomContentPadding: Dp,
    listState: LazyListState,
    onAvatarClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onTrackClick: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VynlThemeTokens.spacing
    val tracks = VynlShowcaseCatalog.tracks
    var selectedMood by rememberSaveable { mutableStateOf(VynlShowcaseCatalog.moods.first()) }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = bottomContentPadding + spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
        modifier = modifier
            .fillMaxSize()
            .testTag("discover_screen")
    ) {
        item(key = "discover_header") {
            DiscoverHeader(
                notificationsEnabled = notificationsEnabled,
                onAvatarClick = onAvatarClick,
                onNotificationsClick = onNotificationsClick
            )
        }
        if (!discoveryEnabled) {
            item(key = "discovery_off_notice") {
                DiscoveryOffBanner()
            }
        }
        item(key = "discover_weekly_hero") {
            AnimatedVisibility(
                visible = discoveryEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                DiscoverFeatureCard(
                    onPlayMix = { onTrackClick(tracks[1]) },
                    modifier = Modifier.padding(horizontal = spacing.md)
                )
            }
        }
        item(key = "browse_moods") {
            DiscoverBrowseMoodsSection(
                selectedMood = selectedMood,
                onSelectMood = { selectedMood = it }
            )
        }
        item(key = "new_releases") {
            DiscoverNewReleasesSection(onAlbumClick = { onTrackClick(tracks[2]) })
        }
        item(key = "music_radio") {
            DiscoverMusicRadioSection(
                visible = discoveryEnabled,
                onAmbientClick = { onTrackClick(tracks[1]) },
                onJamendoClick = { onTrackClick(tracks[2]) }
            )
        }
        item(key = "browse_genres") {
            DiscoverBrowseGenresSection(onGenreClick = { onTrackClick(tracks[3]) })
        }
        item(key = "deep_cuts_and_charts") {
            DiscoverChartsSection(
                discoveryEnabled = discoveryEnabled,
                activeTrackId = activeTrackId,
                likedTrackIds = likedTrackIds,
                onTrackClick = onTrackClick,
                onToggleLike = onToggleLike
            )
        }
        item(key = "recommended_artists") {
            DiscoverRecommendedArtistsSection(
                visible = discoveryEnabled,
                onArtistClick = { onTrackClick(tracks[0]) }
            )
        }
    }
}

@Composable
private fun DiscoverHeader(notificationsEnabled: Boolean, onAvatarClick: () -> Unit, onNotificationsClick: () -> Unit) {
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
            text = "Discover",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            VynlNotificationBell(
                visible = notificationsEnabled,
                onClick = onNotificationsClick
            )
            VynlAvatarButton(onClick = onAvatarClick)
        }
    }
}

@Composable
private fun DiscoveryOffBanner() {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Text(
            text = "Discovery personalization is OFF. Showing browse-only genres, moods, charts, " +
                "and new releases with zero recommendation requests.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoverBrowseMoodsSection(selectedMood: String, onSelectMood: (String) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        VynlSectionHeader(
            title = "Browse Moods",
            subtitle = "Select a sonic atmosphere"
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            VynlShowcaseCatalog.moods.forEach { mood ->
                VynlFilterChip(
                    label = mood,
                    selected = mood == selectedMood,
                    onClick = { onSelectMood(mood) }
                )
            }
        }
    }
}

@Composable
private fun DiscoverNewReleasesSection(onAlbumClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        VynlSectionHeader(
            title = "New Releases",
            subtitle = "Latest drops across open & self-hosted catalogs"
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            items(VynlShowcaseCatalog.albums.reversed(), key = { "new_${it.id}" }) { album ->
                VynlMediaCard(
                    title = album.title,
                    subtitle = "${album.artist} · ${album.trackCount} tracks",
                    artwork = album.artwork,
                    badgeLabel = album.source.badgeLabel,
                    onClick = onAlbumClick
                )
            }
        }
    }
}

@Composable
private fun DiscoverMusicRadioSection(visible: Boolean, onAmbientClick: () -> Unit, onJamendoClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            VynlSectionHeader(title = "Music Radio")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                RadioTile(
                    title = "Ambient Tape FM",
                    subtitle = "Audius · Endless flow",
                    onClick = onAmbientClick,
                    modifier = Modifier.weight(1f)
                )
                RadioTile(
                    title = "CC Crate Radio",
                    subtitle = "Jamendo · Creative Commons",
                    onClick = onJamendoClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DiscoverBrowseGenresSection(onGenreClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        VynlSectionHeader(title = "Browse Genres")
        Column(
            modifier = Modifier.padding(horizontal = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            VynlShowcaseCatalog.genres.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    pair.forEach { genre ->
                        Surface(
                            shape = VynlShapeTokens.sleeveMedium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clip(VynlShapeTokens.sleeveMedium)
                                .clickable(onClick = onGenreClick)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(VynlShapeTokens.pill)
                                        .background(Color(genre.accentHex))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = genre.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = genre.trackEstimate,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverChartsSection(
    discoveryEnabled: Boolean,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onTrackClick: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(
            title = if (discoveryEnabled) "Deep Cuts & Charts" else "Trending Charts",
            subtitle = "From enabled sources only"
        )
        VynlShowcaseCatalog.tracks.take(4).forEach { track ->
            VynlTrackRow(
                title = track.title,
                artist = track.artist,
                durationSeconds = track.durationSeconds,
                sourceBadge = track.source.badgeLabel,
                artwork = track.artwork,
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
private fun DiscoverRecommendedArtistsSection(visible: Boolean, onArtistClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            VynlSectionHeader(title = "Recommended Artists")
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                items(VynlShowcaseCatalog.artists, key = { "rec_${it.id}" }) { artist ->
                    VynlArtistCircleTile(
                        name = artist.name,
                        subtitle = artist.source.displayName,
                        artwork = artist.artwork,
                        onClick = onArtistClick
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverFeatureCard(onPlayMix: () -> Unit, modifier: Modifier = Modifier) {
    val glow = Brush.radialGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
            Color.Transparent
        )
    )
    Surface(
        shape = VynlShapeTokens.sleeveLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.background(glow)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = ArtworkKey.COBALT_SLEEVE.toDrawableRes()),
                        contentDescription = "Discover Weekly artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(VynlShapeTokens.sleeveMedium)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        VynlSourceBadge(label = "DISCOVER WEEKLY", highlighted = true)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Unheard Pressings",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "30 hand-matched tracks from Audius, Jamendo, and Internet Archive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                VynlPrimaryButton(
                    text = "Play Weekly Mix",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    onClick = onPlayMix
                )
            }
        }
    }
}

@Composable
private fun RadioTile(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(VynlShapeTokens.sleeveMedium)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = Icons.Rounded.Radio,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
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

@Preview(showBackground = true)
@Composable
private fun DiscoverDarkPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.DARK)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            DiscoverScreen(
                activeTrackId = "trk_01",
                likedTrackIds = setOf("trk_01"),
                discoveryEnabled = true,
                notificationsEnabled = true,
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
