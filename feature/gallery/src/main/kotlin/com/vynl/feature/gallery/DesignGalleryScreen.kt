/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.components.VynlArtistCircleTile
import com.vynl.core.designsystem.components.VynlBottomBar
import com.vynl.core.designsystem.components.VynlFilterChip
import com.vynl.core.designsystem.components.VynlMediaCard
import com.vynl.core.designsystem.components.VynlOutlinedButton
import com.vynl.core.designsystem.components.VynlPrimaryButton
import com.vynl.core.designsystem.components.VynlQuickAccessTile
import com.vynl.core.designsystem.components.VynlSectionHeader
import com.vynl.core.designsystem.components.VynlShimmerCard
import com.vynl.core.designsystem.components.VynlShimmerRow
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlStateKind
import com.vynl.core.designsystem.components.VynlStateView
import com.vynl.core.designsystem.components.VynlStylusSlider
import com.vynl.core.designsystem.components.VynlTabDestination
import com.vynl.core.designsystem.components.VynlTonalButton
import com.vynl.core.designsystem.components.VynlTrackRow
import com.vynl.core.designsystem.components.VynlWordmark
import com.vynl.core.designsystem.theme.VynlPalettes
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTextStyles
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.UiDensity
import com.vynl.core.model.VynlPaletteId
import com.vynl.core.model.VynlThemeConfig
import com.vynl.feature.player.GlobalMiniPlayer

@Composable
fun DesignGalleryScreen(
    themeConfig: VynlThemeConfig,
    onSelectSurfaceMode: (SurfaceMode) -> Unit,
    onSelectPalette: (VynlPaletteId) -> Unit,
    onToggleDynamicArt: (Boolean) -> Unit,
    onSelectDensity: (UiDensity) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val spacing = VynlThemeTokens.spacing
    var sliderValue by remember { mutableFloatStateOf(0.54f) }
    var previewTab by remember { mutableStateOf(VynlTabDestination.HOME) }
    var previewLiked by remember { mutableStateOf(true) }
    var previewPlaying by remember { mutableStateOf(true) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("design_gallery_screen")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            item(key = "gallery_header") {
                GalleryTopBar(onBack = onBack)
            }
            item(key = "theme_controls") {
                GalleryThemeControlsCard(
                    themeConfig = themeConfig,
                    onSelectSurfaceMode = onSelectSurfaceMode,
                    onSelectDensity = onSelectDensity,
                    onToggleDynamicArt = onToggleDynamicArt,
                    onToggleAnimations = onToggleAnimations
                )
            }
            item(key = "palette_strip") {
                GalleryPaletteStrip(
                    selectedPalette = themeConfig.paletteId,
                    onSelectPalette = onSelectPalette
                )
            }
            item(key = "typography_specimen") {
                GalleryTypographySpecimen()
            }
            item(key = "buttons_chips_slider") {
                GalleryControlsShowcase(
                    sliderValue = sliderValue,
                    onSliderChange = { sliderValue = it }
                )
            }
            item(key = "cards_tiles_rows") {
                GalleryMediaShowcase(
                    previewLiked = previewLiked,
                    previewPlaying = previewPlaying,
                    onTogglePlay = { previewPlaying = !previewPlaying },
                    onToggleLike = { previewLiked = !previewLiked }
                )
            }
            item(key = "chrome_preview") {
                GalleryChromeShowcase(
                    previewTab = previewTab,
                    previewPlaying = previewPlaying,
                    onSelectTab = { previewTab = it },
                    onTogglePlay = { previewPlaying = !previewPlaying }
                )
            }
            item(key = "skeletons_and_states") {
                GalleryStatesShowcase()
            }
        }
    }
}

@Composable
private fun GalleryTopBar(onBack: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Design Gallery",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Debug Component & Theme Inspector · 20 Palettes",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        VynlSourceBadge(label = "DEBUG", highlighted = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GalleryThemeControlsCard(
    themeConfig: VynlThemeConfig,
    onSelectSurfaceMode: (SurfaceMode) -> Unit,
    onSelectDensity: (UiDensity) -> Unit,
    onToggleDynamicArt: (Boolean) -> Unit,
    onToggleAnimations: (Boolean) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Surface Mode", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SurfaceMode.entries.forEach { mode ->
                    VynlFilterChip(
                        label = mode.label,
                        selected = themeConfig.surfaceMode == mode,
                        onClick = { onSelectSurfaceMode(mode) },
                        modifier = Modifier.testTag("gallery_mode_${mode.name}")
                    )
                }
            }
            Text("Interface Density", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UiDensity.entries.forEach { density ->
                    VynlFilterChip(
                        label = density.label,
                        selected = themeConfig.density == density,
                        onClick = { onSelectDensity(density) }
                    )
                }
            }
            GalleryToggleRow(
                title = "Dynamic Album-Art Color",
                subtitle = "Palette swatch extraction from active sleeve",
                checked = themeConfig.dynamicArtColor,
                onCheckedChange = onToggleDynamicArt
            )
            GalleryToggleRow(
                title = "Spring Motion & Shimmer",
                subtitle = "Disable to preview reduced-motion fallback",
                checked = themeConfig.animationsEnabled,
                onCheckedChange = onToggleAnimations
            )
        }
    }
}

@Composable
private fun GalleryToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GalleryPaletteStrip(selectedPalette: VynlPaletteId, onSelectPalette: (VynlPaletteId) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(
            title = "20 Curated Palettes",
            subtitle = "${selectedPalette.displayName} — ${selectedPalette.tagline}"
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(VynlPaletteId.entries, key = { it.name }) { palette ->
                val spec = VynlPalettes.get(palette)
                val swatch = if (VynlThemeTokens.isDark) spec.darkPrimary else spec.lightPrimary
                val selected = palette == selectedPalette
                Surface(
                    shape = VynlShapeTokens.sleeveMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .clip(VynlShapeTokens.sleeveMedium)
                        .clickable { onSelectPalette(palette) }
                        .testTag("gallery_palette_${palette.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(0.2f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = palette.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryTypographySpecimen() {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Brand & Typography")
        Surface(
            shape = VynlShapeTokens.sleeveMedium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VynlWordmark()
                Text("Syne Display Headline", style = MaterialTheme.typography.displayMedium)
                Text(
                    "Plus Jakarta Sans body copy tuned for crisp editorial contrast.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "JETBRAINS MONO · 03:42 / 05:18 · FLAC 24-BIT / 96KHZ",
                    style = VynlTextStyles.tabularMono,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GalleryControlsShowcase(sliderValue: Float, onSliderChange: (Float) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(
        modifier = Modifier.padding(horizontal = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        Text("Buttons, Chips & Stylus Slider", style = MaterialTheme.typography.headlineMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VynlPrimaryButton(text = "Play Album", leadingIcon = Icons.Rounded.PlayArrow, onClick = {})
            VynlTonalButton(text = "Shuffle", leadingIcon = Icons.Rounded.Shuffle, onClick = {})
            VynlOutlinedButton(text = "Save Crate", onClick = {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VynlSourceBadge(label = "SUBSONIC", highlighted = true)
            VynlSourceBadge(label = "AUDIUS")
            VynlSourceBadge(label = "JAMENDO CC")
            VynlSourceBadge(label = "ARCHIVE")
        }
        VynlStylusSlider(value = sliderValue, onValueChange = onSliderChange)
    }
}

@Composable
private fun GalleryMediaShowcase(
    previewLiked: Boolean,
    previewPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onToggleLike: () -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        VynlSectionHeader(title = "Cards, Tiles & Track Rows")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val p1 = VynlShowcaseCatalog.playlists[0]
            val p2 = VynlShowcaseCatalog.playlists[1]
            VynlQuickAccessTile(
                title = p1.title,
                subtitle = "${p1.trackCount} tracks",
                artwork = p1.artwork,
                onClick = {},
                modifier = Modifier.weight(1f)
            )
            VynlQuickAccessTile(
                title = p2.title,
                subtitle = "${p2.trackCount} tracks",
                artwork = p2.artwork,
                onClick = {},
                modifier = Modifier.weight(1f)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(VynlShowcaseCatalog.albums.take(3), key = { "gal_${it.id}" }) { album ->
                VynlMediaCard(
                    title = album.title,
                    subtitle = album.artist,
                    artwork = album.artwork,
                    badgeLabel = album.source.badgeLabel,
                    onClick = {}
                )
            }
            item(key = "gal_artist") {
                val artist = VynlShowcaseCatalog.artists.first()
                VynlArtistCircleTile(
                    name = artist.name,
                    subtitle = artist.genre,
                    artwork = artist.artwork,
                    onClick = {}
                )
            }
        }
        val track = VynlShowcaseCatalog.tracks.first()
        VynlTrackRow(
            title = track.title,
            artist = track.artist,
            durationSeconds = track.durationSeconds,
            sourceBadge = track.source.badgeLabel,
            artwork = track.artwork,
            isLiked = previewLiked,
            isActive = previewPlaying,
            onPlayClick = onTogglePlay,
            onLikeClick = onToggleLike,
            onMoreClick = {},
            modifier = Modifier.padding(horizontal = spacing.xs)
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun GalleryChromeShowcase(
    previewTab: VynlTabDestination,
    previewPlaying: Boolean,
    onSelectTab: (VynlTabDestination) -> Unit,
    onTogglePlay: () -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        VynlSectionHeader(title = "Mini-Player & Bottom Nav")
        GlobalMiniPlayer(
            playerState = PlayerShellState(
                currentTrack = VynlShowcaseCatalog.tracks.first(),
                isPlaying = previewPlaying,
                positionSeconds = 112
            ),
            onTogglePlayPause = onTogglePlay,
            onNextClick = {},
            onExpandPlayer = {},
            modifier = Modifier.padding(horizontal = spacing.md)
        )
        VynlBottomBar(selectedTab = previewTab, onSelectTab = onSelectTab)
    }
}

@Composable
private fun GalleryStatesShowcase() {
    val spacing = VynlThemeTokens.spacing
    Column(
        modifier = Modifier.padding(horizontal = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        Text("Skeletons & Non-Happy States", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VynlShimmerCard(cardWidth = 140.dp)
            VynlShimmerCard(cardWidth = 140.dp)
        }
        VynlShimmerRow()
        VynlStateView(
            kind = VynlStateKind.EMPTY,
            title = "Crate is Empty",
            message = "Add local tracks or enable an open streaming source to populate this shelf.",
            actionLabel = "Browse Sources",
            onActionClick = {}
        )
        VynlStateView(
            kind = VynlStateKind.ERROR,
            title = "Source Timeout",
            message = "Subsonic node did not respond within 10 seconds.",
            actionLabel = "Retry",
            onActionClick = {}
        )
        VynlStateView(
            kind = VynlStateKind.OFFLINE,
            title = "Offline Mode",
            message = "Showing downloaded FLAC & Opus crates only.",
            actionLabel = "Open Downloads",
            onActionClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DesignGalleryDarkPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.DARK)) {
        DesignGalleryScreen(
            themeConfig = VynlThemeConfig(surfaceMode = SurfaceMode.DARK),
            onSelectSurfaceMode = {},
            onSelectPalette = {},
            onToggleDynamicArt = {},
            onSelectDensity = {},
            onToggleAnimations = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DesignGalleryLightPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.LIGHT)) {
        DesignGalleryScreen(
            themeConfig = VynlThemeConfig(surfaceMode = SurfaceMode.LIGHT),
            onSelectSurfaceMode = {},
            onSelectPalette = {},
            onToggleDynamicArt = {},
            onSelectDensity = {},
            onToggleAnimations = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DesignGalleryAmoledPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.AMOLED)) {
        DesignGalleryScreen(
            themeConfig = VynlThemeConfig(surfaceMode = SurfaceMode.AMOLED),
            onSelectSurfaceMode = {},
            onSelectPalette = {},
            onToggleDynamicArt = {},
            onSelectDensity = {},
            onToggleAnimations = {},
            onBack = {}
        )
    }
}
