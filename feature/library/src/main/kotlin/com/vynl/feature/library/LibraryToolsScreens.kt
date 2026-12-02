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

import android.content.IntentSender
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vynl.core.designsystem.components.VynlFilterChip
import com.vynl.core.designsystem.components.VynlPrimaryButton
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlStateKind
import com.vynl.core.designsystem.components.VynlStateView
import com.vynl.core.designsystem.components.VynlTonalButton
import com.vynl.core.designsystem.components.VynlTrackRow
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.BatchTagEditRequest
import com.vynl.core.model.DuplicateTrackGroup
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.ListeningHistoryEntry
import com.vynl.core.model.PlaylistExportFormat
import com.vynl.core.model.TrackItem
import com.vynl.source.local.LocalAudioPermission
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LocalScannerScreen(
    scannerState: LibraryScannerUiState,
    onPermissionGranted: () -> Unit,
    onToggleIncludedFolder: (String) -> Unit,
    onToggleExcludedFolder: (String) -> Unit,
    onToggleWatchChanges: (Boolean) -> Unit,
    onSelectMinDuration: (Int) -> Unit,
    onScanNow: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val spacing = VynlThemeTokens.spacing
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onPermissionGranted()
    }
    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val seg = uri?.lastPathSegment?.substringAfter(':', "")
            ?.takeIf { it.isNotBlank() }
        if (seg != null) {
            onToggleIncludedFolder("$seg/")
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("local_scanner_screen")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = spacing.xl + spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            item(key = "scanner_topbar") {
                EditorTopBar(title = "Local Library Scanner", onBack = onBack)
            }

            if (!scannerState.hasAudioPermission) {
                item(key = "permission_banner") {
                    ScannerPermissionBanner(
                        onGrantClick = { permissionLauncher.launch(LocalAudioPermission.requiredPermission()) }
                    )
                }
            }

            item(key = "scanner_controls") {
                ScannerControlsCard(
                    scannerState = scannerState,
                    onToggleWatchChanges = onToggleWatchChanges,
                    onSelectMinDuration = onSelectMinDuration,
                    onScanNow = onScanNow,
                    onAddFolder = { folderTreeLauncher.launch(null) }
                )
            }

            item(key = "folders_title") {
                Text(
                    text = "Folder Rules (${scannerState.discoveredFolders.size} detected)",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs)
                )
            }

            if (scannerState.discoveredFolders.isEmpty()) {
                item(key = "no_folders") {
                    Text(
                        text = "No device audio folders discovered yet. Tap Scan Now or Add Folder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing.md)
                    )
                }
            } else {
                items(scannerState.discoveredFolders, key = { it.relativePath }) { folder ->
                    ScannerFolderCard(
                        folder = folder,
                        isIncluded = folder.relativePath in scannerState.config.includedFolders,
                        isExcluded = folder.relativePath in scannerState.config.excludedFolders,
                        onToggleIncluded = { onToggleIncludedFolder(folder.relativePath) },
                        onToggleExcluded = { onToggleExcludedFolder(folder.relativePath) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerPermissionBanner(onGrantClick: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Audio Library Permission Needed", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Grant read access to local audio files so Vynl can index folders " +
                    "and watch MediaStore changes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            VynlPrimaryButton(text = "Grant Audio Access", onClick = onGrantClick)
        }
    }
}

@Composable
private fun ScannerControlsCard(
    scannerState: LibraryScannerUiState,
    onToggleWatchChanges: (Boolean) -> Unit,
    onSelectMinDuration: (Int) -> Unit,
    onScanNow: () -> Unit,
    onAddFolder: () -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Watch MediaStore Changes", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Automatically refresh when tracks are added or updated on device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = scannerState.config.watchMediaStoreChanges,
                    onCheckedChange = onToggleWatchChanges,
                    modifier = Modifier.testTag("scanner_watch_switch")
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ignore tracks shorter than", style = MaterialTheme.typography.titleSmall)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(0, 15, 30, 60).forEach { secs ->
                        VynlFilterChip(
                            label = "${secs}s",
                            selected = scannerState.config.minDurationSeconds == secs,
                            onClick = { onSelectMinDuration(secs) }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                VynlPrimaryButton(
                    text = if (scannerState.isScanning) "Scanning..." else "Scan Now",
                    leadingIcon = Icons.Rounded.Refresh,
                    enabled = !scannerState.isScanning,
                    onClick = onScanNow,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scanner_scan_now_button")
                )
                VynlTonalButton(text = "Add Folder", leadingIcon = Icons.Outlined.Folder, onClick = onAddFolder)
            }
            if (scannerState.isScanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Indexing MediaStore library...", style = MaterialTheme.typography.bodySmall)
                }
            } else if (scannerState.config.lastScanEpochMs != null) {
                Text(
                    text = "Last scan indexed ${scannerState.config.lastScannedCount} local track(s).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ScannerFolderCard(
    folder: com.vynl.core.model.DeviceAudioFolder,
    isIncluded: Boolean,
    isExcluded: Boolean,
    onToggleIncluded: () -> Unit,
    onToggleExcluded: () -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isExcluded) Icons.Outlined.FolderOff else Icons.Outlined.Folder,
                contentDescription = null,
                tint = if (isExcluded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(folder.displayName, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${folder.relativePath} · ${folder.trackCount} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VynlFilterChip(label = "Include", selected = isIncluded, onClick = onToggleIncluded)
                VynlFilterChip(label = "Exclude", selected = isExcluded, onClick = onToggleExcluded)
            }
        }
    }
}

@Composable
fun BatchTagEditorScreen(
    selectedTracks: List<LibraryTrackEntry>,
    pendingWriteSender: IntentSender?,
    onApplyTags: (BatchTagEditRequest) -> Unit,
    onWritePermissionResult: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val spacing = VynlThemeTokens.spacing
    val isSingle = selectedTracks.size == 1
    val first = selectedTracks.firstOrNull()?.track

    var title by remember(selectedTracks) { mutableStateOf(if (isSingle) first?.title.orEmpty() else "") }
    var artist by remember(selectedTracks) { mutableStateOf(if (isSingle) first?.artist.orEmpty() else "") }
    var album by remember(selectedTracks) { mutableStateOf(if (isSingle) first?.album.orEmpty() else "") }
    var genre by remember(selectedTracks) { mutableStateOf(if (isSingle) first?.genre.orEmpty() else "") }

    val writeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        onWritePermissionResult(res.resultCode == android.app.Activity.RESULT_OK)
    }

    LaunchedEffect(pendingWriteSender) {
        pendingWriteSender?.let { sender ->
            writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("batch_tag_editor_screen")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = spacing.xl + spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            item(key = "tag_header") {
                EditorTopBar(title = "Batch Tag Editor", onBack = onBack)
            }
            item(key = "tag_summary") {
                Surface(
                    shape = VynlShapeTokens.sleeveMedium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.md)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "${selectedTracks.size} track(s) selected",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Leave any field blank to keep existing per-track values.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item(key = "tag_inputs") {
                BatchTagInputsSection(
                    isSingle = isSingle,
                    title = title,
                    artist = artist,
                    album = album,
                    genre = genre,
                    onTitleChange = { title = it },
                    onArtistChange = { artist = it },
                    onAlbumChange = { album = it },
                    onGenreChange = { genre = it }
                )
            }
            item(key = "tag_save_btn") {
                val hasChanges = title.isNotBlank() || artist.isNotBlank() || album.isNotBlank() || genre.isNotBlank()
                Box(modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs)) {
                    VynlPrimaryButton(
                        text = "Apply Tags",
                        leadingIcon = Icons.Rounded.Check,
                        enabled = selectedTracks.isNotEmpty() && hasChanges,
                        onClick = {
                            onApplyTags(
                                BatchTagEditRequest(
                                    trackIds = selectedTracks.map { it.track.id },
                                    title = title.takeIf { isSingle && it.isNotBlank() },
                                    artist = artist.takeIf { it.isNotBlank() },
                                    album = album.takeIf { it.isNotBlank() },
                                    genre = genre.takeIf { it.isNotBlank() }
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tag_editor_save_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchTagInputsSection(
    isSingle: Boolean,
    title: String,
    artist: String,
    album: String,
    genre: String,
    onTitleChange: (String) -> Unit,
    onArtistChange: (String) -> Unit,
    onAlbumChange: (String) -> Unit,
    onGenreChange: (String) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = Modifier.padding(horizontal = spacing.md)
    ) {
        if (isSingle) {
            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                label = { Text("Track title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tag_editor_title_input")
            )
        }
        OutlinedTextField(
            value = artist,
            onValueChange = onArtistChange,
            label = { Text("Artist") },
            placeholder = { Text(if (isSingle) "Artist" else "Keep unchanged") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tag_editor_artist_input")
        )
        OutlinedTextField(
            value = album,
            onValueChange = onAlbumChange,
            label = { Text("Album") },
            placeholder = { Text(if (isSingle) "Album" else "Keep unchanged") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tag_editor_album_input")
        )
        OutlinedTextField(
            value = genre,
            onValueChange = onGenreChange,
            label = { Text("Genre") },
            placeholder = { Text(if (isSingle) "Genre" else "Keep unchanged") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tag_editor_genre_input")
        )
    }
}

@Composable
fun ListeningHistoryScreen(
    history: List<ListeningHistoryEntry>,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onToggleLike: (String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val spacing = VynlThemeTokens.spacing
    val formatter = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }
    var confirmClear by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("listening_history_screen")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = spacing.xl + spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            item(key = "history_topbar") {
                EditorTopBar(
                    title = "Listening History",
                    onBack = onBack,
                    trailingAction = {
                        if (history.isNotEmpty()) {
                            IconButton(
                                onClick = { confirmClear = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("history_clear_button")
                            ) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear history")
                            }
                        }
                    }
                )
            }
            if (history.isEmpty()) {
                item(key = "history_empty") {
                    VynlStateView(
                        kind = VynlStateKind.EMPTY,
                        title = "No Listening History",
                        message = "Tracks you play across enabled sources are logged locally on this device.",
                        modifier = Modifier.padding(spacing.md)
                    )
                }
            } else {
                val allQueue = history.map { it.track }
                items(history, key = { "hist_${it.id}" }, contentType = { "history_row" }) { entry ->
                    val stamp = remember(entry.playedAtEpochMs) {
                        formatter.format(Date(entry.playedAtEpochMs))
                    }
                    Column(modifier = Modifier.padding(horizontal = spacing.xs)) {
                        Text(
                            text = stamp,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                        )
                        VynlTrackRow(
                            title = entry.track.title,
                            artist = entry.track.artist,
                            durationSeconds = entry.track.durationSeconds,
                            sourceBadge = entry.track.source.badgeLabel,
                            artwork = entry.track.artwork,
                            artworkUrl = entry.track.artworkUrl,
                            isLiked = entry.track.id in likedTrackIds,
                            isActive = entry.track.id == activeTrackId,
                            onPlayClick = { onPlayTrack(entry.track, allQueue) },
                            onLikeClick = { onToggleLike(entry.track.id) },
                            onMoreClick = { onPlayTrack(entry.track, allQueue) }
                        )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear listening history?") },
            text = { Text("Removes all local session history entries from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearHistory()
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun DuplicateCleanerDialog(
    duplicateGroups: List<DuplicateTrackGroup>,
    onMergeGroup: (DuplicateTrackGroup, String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cross-Source Duplicates (${duplicateGroups.size})") },
        text = {
            if (duplicateGroups.isEmpty()) {
                Text("No duplicate tracks found across your library.")
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(320.dp)
                ) {
                    items(duplicateGroups, key = { it.normalizedKey }) { group ->
                        var selectedId by remember(group) { mutableStateOf(group.recommendedPrimary.track.id) }
                        Surface(
                            shape = VynlShapeTokens.sleeveSmall,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val headerTitle = "${group.recommendedPrimary.track.title} · " +
                                    group.recommendedPrimary.track.artist
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                group.candidates.forEach { cand ->
                                    val isBest = cand.track.id == selectedId
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(VynlShapeTokens.sleeveSmall)
                                            .clickable { selectedId = cand.track.id }
                                            .padding(4.dp)
                                    ) {
                                        VynlSourceBadge(label = cand.track.source.badgeLabel, highlighted = isBest)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = cand.track.qualityBadge,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isBest) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Keep version",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onMergeGroup(group, selectedId) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("merge_duplicate_group_${group.normalizedKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Merge,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Merge Into Selected")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun PlaylistImportDialog(
    onPickFile: () -> Unit,
    onImportRawText: (rawText: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Playlist (M3U / PLS / CSV / JSON)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VynlPrimaryButton(
                    text = "Pick File (.m3u, .pls, .csv, .json)",
                    onClick = {
                        onDismiss()
                        onPickFile()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_pick_file_button")
                )
                Text(
                    text = "Or paste playlist text / Spotify CSV / M3U below:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Playlist title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Playlist data") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_raw_text_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = rawText.isNotBlank(),
                onClick = {
                    onImportRawText(rawText, title)
                    onDismiss()
                },
                modifier = Modifier.testTag("import_paste_confirm")
            ) {
                Text("Import Text")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<LibraryPlaylist>,
    onSelectPlaylist: (LibraryPlaylist) -> Unit,
    onDismiss: () -> Unit
) {
    val editable = remember(playlists) { playlists.filter { !it.isSmartPlaylist } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Playlist") },
        text = {
            if (editable.isEmpty()) {
                Text("Create a playlist first to add tracks.")
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(260.dp)
                ) {
                    items(editable, key = { it.id }) { playlist ->
                        Surface(
                            shape = VynlShapeTokens.sleeveSmall,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(VynlShapeTokens.sleeveSmall)
                                .clickable {
                                    onSelectPlaylist(playlist)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VynlPlaylistCoverArt(playlist = playlist, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(playlist.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${playlist.trackCount} tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun PickTracksForPlaylistDialog(
    allTracks: List<LibraryTrackEntry>,
    existingTrackIds: Set<String>,
    onConfirmAdd: (List<TrackItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val candidates = remember(allTracks, existingTrackIds) {
        allTracks.map { it.track }.filter { it.id !in existingTrackIds }
    }
    val chosenIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Tracks (${chosenIds.size} selected)") },
        text = {
            if (candidates.isEmpty()) {
                Text("All tracks in your Library are already in this playlist.")
            } else {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(candidates.take(200), key = { it.id }) { track ->
                        val checked = track.id in chosenIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) chosenIds.remove(track.id) else chosenIds.add(track.id)
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (checked) chosenIds.remove(track.id) else chosenIds.add(track.id)
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = chosenIds.isNotEmpty(),
                onClick = {
                    val selected = candidates.filter { it.id in chosenIds }
                    onConfirmAdd(selected)
                    onDismiss()
                }
            ) {
                Text("Add Selected")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PlaylistExportFormatDialog(
    playlistTitle: String,
    onSelectFormat: (PlaylistExportFormat) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export \"$playlistTitle\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Choose export file format:",
                    style = MaterialTheme.typography.bodyMedium
                )
                PlaylistExportFormat.entries.forEach { format ->
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSelectFormat(format)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_format_${format.name}")
                    ) {
                        Text(format.label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
