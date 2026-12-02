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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.vynl.core.designsystem.components.VynlSectionHeader
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlTonalButton
import com.vynl.core.designsystem.components.toDrawableRes
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.ArtworkKey
import kotlinx.coroutines.launch

@Composable
fun ProfileHubScreen(
    discoveryEnabled: Boolean,
    notificationsEnabled: Boolean,
    showDebugGallery: Boolean,
    onToggleDiscovery: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onOpenSources: () -> Unit = {},
    onOpenHistory: (() -> Unit)? = null,
    onOpenDesignGallery: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val spacing = VynlThemeTokens.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showDestinationFeedback: (String, String) -> Unit = { title, phaseNote ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("$title: $phaseNote")
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_hub_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = spacing.xl + 56.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("profile_hub_list")
            ) {
                item(key = "profile_topbar") {
                    ProfileTopBar(onBack = onBack)
                }
                item(key = "local_identity_card") {
                    ProfileIdentityCard()
                }
                if (showDebugGallery) {
                    item(key = "debug_gallery_card") {
                        DebugGalleryEntryCard(onOpenDesignGallery = onOpenDesignGallery)
                    }
                }
                item(key = "shell_controls") {
                    ProfileControlsCard(
                        discoveryEnabled = discoveryEnabled,
                        notificationsEnabled = notificationsEnabled,
                        onToggleDiscovery = onToggleDiscovery,
                        onToggleNotifications = onToggleNotifications
                    )
                }
                item(key = "personal_music_section") {
                    ProfilePersonalMusicSection(
                        onOpenHistory = onOpenHistory,
                        onItemClick = showDestinationFeedback
                    )
                }
                item(key = "application_section") {
                    ProfileApplicationSection(
                        onOpenSources = onOpenSources,
                        onItemClick = showDestinationFeedback
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(spacing.md)
            )
        }
    }
}

@Composable
private fun ProfileTopBar(onBack: () -> Unit) {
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
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Close Profile Hub"
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Profile Hub",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ProfileIdentityCard() {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = ArtworkKey.AVATAR.toDrawableRes()),
                contentDescription = "Local profile avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                VynlSourceBadge(label = "LOCAL PROFILE · NO ACCOUNT", highlighted = true)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Vynl Listener",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "@local_crate · Stored on device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DebugGalleryEntryCard(onOpenDesignGallery: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Debug Design Gallery", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Inspect 20 palettes, Light/Dark/AMOLED, and all components",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            VynlTonalButton(
                text = "Open",
                leadingIcon = Icons.Outlined.Palette,
                onClick = onOpenDesignGallery
            )
        }
    }
}

@Composable
private fun ProfileControlsCard(
    discoveryEnabled: Boolean,
    notificationsEnabled: Boolean,
    onToggleDiscovery: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Discovery Personalization", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "When OFF, Home & Discover hide personalized mixes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = discoveryEnabled,
                    onCheckedChange = onToggleDiscovery,
                    modifier = Modifier.testTag("profile_discovery_switch")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Local Notifications (Opt-In)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Controls visibility of the header bell icon",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = onToggleNotifications,
                    modifier = Modifier.testTag("profile_notifications_switch")
                )
            }
        }
    }
}

@Composable
private fun ProfilePersonalMusicSection(onOpenHistory: (() -> Unit)? = null, onItemClick: (String, String) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Personal Music")
        ProfileHubRow(
            icon = Icons.Outlined.BarChart,
            title = "Listening Statistics",
            subtitle = "Computed locally · 14h 22m this week",
            onClick = { onItemClick("Listening Statistics", "On-device metrics roll out in Phase 4") }
        )
        ProfileHubRow(
            icon = Icons.Outlined.History,
            title = "Listening History",
            subtitle = "Recent sessions across enabled sources",
            onClick = {
                if (onOpenHistory != null) {
                    onOpenHistory()
                } else {
                    onItemClick("Listening History", "Open from Library or Profile Hub")
                }
            }
        )
        ProfileHubRow(
            icon = Icons.Outlined.Radio,
            title = "Music Personality",
            subtitle = "Nocturnal Crate Digger · Ambient & Nu-Jazz",
            onClick = { onItemClick("Music Personality", "Calculated locally from playback history") }
        )
    }
}

@Composable
private fun ProfileApplicationSection(onOpenSources: () -> Unit, onItemClick: (String, String) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Application")
        ProfileHubRow(
            icon = Icons.Outlined.Code,
            title = "Sources & Health",
            subtitle = "Audius, Archive, Jamendo, Subsonic, Local & YouTube plugin",
            onClick = onOpenSources
        )
        ProfileHubRow(
            icon = Icons.Outlined.Download,
            title = "Downloads",
            subtitle = "Offline crate storage management",
            onClick = { onItemClick("Downloads", "Offline download manager arrives in Phase 3") }
        )
        ProfileHubRow(
            icon = Icons.Outlined.Restore,
            title = "Backup & Restore",
            subtitle = "Export local playlists, M3U/CSV/JSON",
            onClick = { onItemClick("Backup & Restore", "Playlist export & import arrives in Phase 3") }
        )
        ProfileHubRow(
            icon = Icons.Outlined.Lock,
            title = "Privacy",
            subtitle = "Zero telemetry, zero ads, nothing is collected",
            onClick = { onItemClick("Privacy", "100% local-first · zero analytics SDKs bundled") }
        )
        ProfileHubRow(
            icon = Icons.Outlined.Info,
            title = "About Vynl",
            subtitle = "GPL-3.0 · Vyxorix (github.com/Vyxorix) · v${BuildConfig.VERSION_NAME}",
            onClick = { onItemClick("About Vynl", "GPL-3.0 open-source by Vyxorix") }
        )
    }
}

@Composable
private fun ProfileHubRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
            .clip(VynlShapeTokens.sleeveMedium)
            .clickable(onClick = onClick)
            .testTag("profile_row_${title.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
