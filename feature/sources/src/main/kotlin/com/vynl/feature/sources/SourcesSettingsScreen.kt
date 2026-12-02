/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.sources

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vynl.core.designsystem.components.VynlFilterChip
import com.vynl.core.designsystem.components.VynlSectionHeader
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlTonalButton
import com.vynl.core.designsystem.theme.VynlHapticCue
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTextStyles
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceErrorLogEntry
import com.vynl.core.model.SourceHealthSnapshot
import com.vynl.core.model.SourceHealthStatus
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.SubsonicServerConfig
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.VynlThemeConfig
import com.vynl.source.local.LocalAudioPermission
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SourcesSettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SourcesSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = viewModel::onLocalPermissionResult
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshEnvironmentState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SourcesSettingsScreen(
        uiState = uiState,
        callbacks = SourcesSettingsCallbacks(
            onBack = onBack,
            onToggleSource = viewModel::onToggleSource,
            onMovePriority = viewModel::movePriority,
            onSetDefaultSource = viewModel::setDefaultSource,
            onSelectQuality = viewModel::selectQuality,
            onTestConnection = viewModel::testConnection,
            onTestAllConnections = viewModel::testAllConnections,
            onRefreshYouTubeResolver = viewModel::refreshYouTubeResolver,
            onOpenJamendoDialog = viewModel::openJamendoDialog,
            onOpenSubsonicDialog = viewModel::openSubsonicDialog,
            onSelectSubsonicServer = viewModel::selectSubsonicServer,
            onDeleteSubsonicServer = viewModel::deleteSubsonicServer,
            onRequestLocalPermission = {
                permissionLauncher.launch(LocalAudioPermission.requiredPermission())
            },
            onClearErrorLogs = viewModel::clearErrorLogs,
            onConfirmYouTubeNotice = viewModel::confirmYouTubeNoticeAndEnable,
            onDismissYouTubeNotice = viewModel::dismissYouTubeNotice,
            onSaveJamendoClientId = viewModel::saveJamendoClientId,
            onDismissJamendoDialog = viewModel::dismissJamendoDialog,
            onSaveSubsonicServer = viewModel::saveSubsonicServer,
            onDismissSubsonicDialog = viewModel::dismissSubsonicDialog,
            onClearActionMessage = viewModel::clearActionMessage
        ),
        modifier = modifier
    )
}

@Composable
fun SourcesSettingsScreen(uiState: SourcesUiState, callbacks: SourcesSettingsCallbacks, modifier: Modifier = Modifier) {
    BackHandler(onBack = callbacks.onBack)
    val spacing = VynlThemeTokens.spacing
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.actionMessage) {
        val message = uiState.actionMessage ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(message)
        callbacks.onClearActionMessage()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("sources_settings_screen")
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
                    .testTag("sources_settings_list")
            ) {
                item(key = "sources_top_bar") {
                    SourcesTopBar(
                        isTestingAll = uiState.isTestingAll,
                        onBack = callbacks.onBack,
                        onTestAll = callbacks.onTestAllConnections
                    )
                }
                item(key = "health_summary_card") {
                    HealthDashboardSummaryCard(
                        uiState = uiState,
                        onSetDefaultSource = callbacks.onSetDefaultSource
                    )
                }
                item(key = "priority_header") {
                    VynlSectionHeader(
                        title = "Configured Sources (Priority Order)",
                        actionLabel = "Search queries enabled sources top-down"
                    )
                }
                itemsIndexed(
                    items = uiState.configs,
                    key = { _, item -> item.source.name }
                ) { index, config ->
                    SourceConfigurationCard(
                        index = index,
                        totalCount = uiState.configs.size,
                        config = config,
                        health = uiState.healthSnapshots[config.source],
                        uiState = uiState,
                        callbacks = callbacks
                    )
                }
                item(key = "error_log_card") {
                    SourceErrorLogCard(
                        logs = uiState.errorLogs,
                        onClear = callbacks.onClearErrorLogs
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

    if (uiState.showYouTubeNoticeDialog) {
        YouTubeNoticeDialog(
            onConfirm = callbacks.onConfirmYouTubeNotice,
            onDismiss = callbacks.onDismissYouTubeNotice
        )
    }
    if (uiState.showJamendoDialog) {
        JamendoClientIdDialog(
            errorText = uiState.formError,
            onSave = callbacks.onSaveJamendoClientId,
            onDismiss = callbacks.onDismissJamendoDialog
        )
    }
    if (uiState.showSubsonicDialog) {
        SubsonicServerDialog(
            errorText = uiState.formError,
            onSave = callbacks.onSaveSubsonicServer,
            onDismiss = callbacks.onDismissSubsonicDialog
        )
    }
}

@Composable
private fun SourcesTopBar(isTestingAll: Boolean, onBack: () -> Unit, onTestAll: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sources_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Sources & Health",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        VynlTonalButton(
            text = if (isTestingAll) "Probing..." else "Test All",
            leadingIcon = Icons.Outlined.NetworkCheck,
            onClick = onTestAll,
            modifier = Modifier.testTag("sources_test_all_button")
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HealthDashboardSummaryCard(uiState: SourcesUiState, onSetDefaultSource: (SourceKind) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    val enabledCount = uiState.configs.count { it.enabled }
    val onlineCount = uiState.healthSnapshots.values.count { it.status == SourceHealthStatus.ONLINE }

    Surface(
        shape = VynlShapeTokens.sleeveLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
            .testTag("health_dashboard_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Source Health Dashboard", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "$enabledCount enabled · $onlineCount verified online · " +
                            "${uiState.errorLogs.size} errors logged",
                        style = VynlTextStyles.tabularMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VynlSourceBadge(label = "LOCAL-FIRST", highlighted = true)
            }

            Text("Default Source", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.configs.filter { it.enabled }.forEach { entry ->
                    VynlFilterChip(
                        label = entry.source.displayName,
                        selected = entry.isDefault,
                        onClick = { onSetDefaultSource(entry.source) },
                        modifier = Modifier.testTag("default_source_chip_${entry.source.name}")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceConfigurationCard(
    index: Int,
    totalCount: Int,
    config: SourceConfigEntry,
    health: SourceHealthSnapshot?,
    uiState: SourcesUiState,
    callbacks: SourcesSettingsCallbacks
) {
    val spacing = VynlThemeTokens.spacing
    val haptics = VynlThemeTokens.haptics
    val isTesting = uiState.testingSource == config.source
    val status = health?.status ?: SourceHealthStatus.UNKNOWN
    val statusText = buildStatusSummary(status, health)

    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (config.enabled) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
            .testTag("source_card_${config.source.name}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#%02d".format(index + 1),
                        style = VynlTextStyles.tabularMono,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(config.source.displayName, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.width(8.dp))
                            VynlSourceBadge(
                                label = config.source.badgeLabel,
                                highlighted = status == SourceHealthStatus.ONLINE
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColorFor(status),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { checked ->
                        haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                        callbacks.onToggleSource(config.source, checked)
                    },
                    modifier = Modifier.testTag("source_toggle_${config.source.name}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { callbacks.onMovePriority(config.source, -1) },
                        enabled = index > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("source_priority_up_${config.source.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Increase ${config.source.displayName} priority"
                        )
                    }
                    IconButton(
                        onClick = { callbacks.onMovePriority(config.source, 1) },
                        enabled = index < totalCount - 1,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("source_priority_down_${config.source.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Decrease ${config.source.displayName} priority"
                        )
                    }
                }
                TextButton(
                    onClick = { callbacks.onTestConnection(config.source) },
                    enabled = !isTesting,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("source_test_${config.source.name}")
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(if (isTesting) "Testing..." else "Test Connection")
                }
            }

            if (config.source != SourceKind.LOCAL) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SourceQualityPreset.entries.forEach { preset ->
                        VynlFilterChip(
                            label = preset.label,
                            selected = config.qualityPreset == preset,
                            onClick = { callbacks.onSelectQuality(config.source, preset) },
                            modifier = Modifier.testTag("source_quality_${config.source.name}_${preset.name}")
                        )
                    }
                }
            }

            SourceSpecificSection(
                source = config.source,
                uiState = uiState,
                callbacks = callbacks
            )
        }
    }
}

@Composable
private fun SourceSpecificSection(source: SourceKind, uiState: SourcesUiState, callbacks: SourcesSettingsCallbacks) {
    when (source) {
        SourceKind.LOCAL -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.localPermissionGranted) {
                        "MediaStore permission granted"
                    } else {
                        "Audio permission needed for on-device files"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                VynlTonalButton(
                    text = if (uiState.localPermissionGranted) "Rescan" else "Grant Access",
                    leadingIcon = Icons.Outlined.FolderOpen,
                    onClick = {
                        if (uiState.localPermissionGranted) {
                            callbacks.onTestConnection(SourceKind.LOCAL)
                        } else {
                            callbacks.onRequestLocalPermission()
                        }
                    },
                    modifier = Modifier.testTag("local_grant_permission_button")
                )
            }
        }
        SourceKind.JAMENDO -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.hasJamendoClientId) {
                        "Encrypted Client ID saved · CC attributions enabled"
                    } else {
                        "Requires personal Jamendo v3.0 Client ID"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                VynlTonalButton(
                    text = if (uiState.hasJamendoClientId) "Update ID" else "Set Client ID",
                    leadingIcon = Icons.Outlined.Key,
                    onClick = callbacks.onOpenJamendoDialog,
                    modifier = Modifier.testTag("jamendo_configure_button")
                )
            }
        }
        SourceKind.SUBSONIC -> SubsonicServersInlineSection(
            servers = uiState.subsonicServers,
            onAddServer = callbacks.onOpenSubsonicDialog,
            onSelectServer = callbacks.onSelectSubsonicServer,
            onDeleteServer = callbacks.onDeleteSubsonicServer
        )
        SourceKind.YOUTUBE -> YouTubePluginInlineSection(
            uiState = uiState,
            onRefreshResolver = callbacks.onRefreshYouTubeResolver
        )
        SourceKind.INTERNET_ARCHIVE -> Text(
            text = "Open audio collections from archive.org (live recordings, netlabels, lossless FLAC/MP3).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SourceKind.AUDIUS -> Text(
            text = "Decentralized discovery nodes with automatic gateway failover.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SubsonicServersInlineSection(
    servers: List<SubsonicServerConfig>,
    onAddServer: () -> Unit,
    onSelectServer: (String) -> Unit,
    onDeleteServer: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        servers.forEach { server ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    RadioButton(
                        selected = server.isActive,
                        onClick = { onSelectServer(server.id) }
                    )
                    Column {
                        Text(server.displayName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${server.username} @ ${server.baseUrl}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { onDeleteServer(server.id) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${server.displayName}"
                    )
                }
            }
        }
        VynlTonalButton(
            text = "Add Navidrome / Subsonic Server",
            leadingIcon = Icons.Outlined.Add,
            onClick = onAddServer,
            modifier = Modifier.testTag("subsonic_add_server_button")
        )
    }
}

@Composable
private fun YouTubePluginInlineSection(uiState: SourcesUiState, onRefreshResolver: () -> Unit) {
    val plugin = uiState.youtubePlugin
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VynlSourceBadge(
                label = if (plugin != null) "PLUGIN v${plugin.versionName}" else "SEPARATE PLUGIN APK",
                highlighted = plugin != null
            )
            VynlSourceBadge(label = "STREAM ONLY · NO DOWNLOADS")
        }
        Text(
            text = if (plugin != null) {
                "Detected ${plugin.packageName}. Isolated via Android IPC; zero YouTube code in main APK."
            } else {
                "Not bundled in Vynl APK. Install companion plugin package com.vynl.plugin.youtube " +
                    "(built from plugins/vynl-source-youtube)."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (uiState.youtubeNoticeAccepted) "ToS notice accepted" else "First enable shows notice",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            VynlTonalButton(
                text = "Refresh Resolver",
                leadingIcon = Icons.Outlined.Refresh,
                onClick = onRefreshResolver,
                modifier = Modifier.testTag("youtube_refresh_resolver_button")
            )
        }
    }
}

@Composable
private fun SourceErrorLogCard(logs: List<SourceErrorLogEntry>, onClear: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    val formatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
            .testTag("sources_error_log_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Source Error Log (${logs.size})", style = MaterialTheme.typography.titleMedium)
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sources_clear_logs_button")
                    ) {
                        Text("Clear")
                    }
                }
            }
            if (logs.isEmpty()) {
                Text(
                    text = "No source failures recorded in this session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                logs.take(12).forEach { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${formatter.format(Date(entry.timestampEpochMs))} · ${entry.source.badgeLabel}",
                            style = VynlTextStyles.tabularMono,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun buildStatusSummary(status: SourceHealthStatus, health: SourceHealthSnapshot?): String {
    if (health == null || health.checkedAtEpochMs == 0L) {
        return "${status.label} · ${health?.message ?: "Tap Test Connection to probe"}"
    }
    val latencyPart = if (health.latencyMs > 0L) " (${health.latencyMs}ms)" else ""
    return "${status.label}$latencyPart · ${health.message}"
}

@Composable
private fun statusColorFor(status: SourceHealthStatus) = when (status) {
    SourceHealthStatus.ONLINE -> MaterialTheme.colorScheme.primary
    SourceHealthStatus.DEGRADED, SourceHealthStatus.OFFLINE -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Preview(showBackground = true)
@Composable
private fun SourcesSettingsPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.DARK)) {
        SourcesSettingsScreen(
            uiState = SourcesUiState(
                configs = listOf(
                    SourceConfigEntry(SourceKind.AUDIUS, enabled = true, priorityOrder = 0, isDefault = true),
                    SourceConfigEntry(SourceKind.INTERNET_ARCHIVE, enabled = true, priorityOrder = 1),
                    SourceConfigEntry(SourceKind.YOUTUBE, enabled = false, priorityOrder = 2)
                ),
                healthSnapshots = mapOf(
                    SourceKind.AUDIUS to SourceHealthSnapshot(
                        source = SourceKind.AUDIUS,
                        status = SourceHealthStatus.ONLINE,
                        latencyMs = 48L,
                        message = "Connected to Audius Discovery",
                        checkedAtEpochMs = 1L
                    )
                )
            ),
            callbacks = SourcesSettingsCallbacks()
        )
    }
}
