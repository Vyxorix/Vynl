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

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vynl.core.designsystem.components.VynlFilterChip
import com.vynl.core.designsystem.components.VynlPrimaryButton
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibrarySort
import com.vynl.core.model.SmartPlaylistRule
import com.vynl.core.model.SmartPlaylistRuleSet
import com.vynl.core.model.SmartRuleField
import com.vynl.core.model.SmartRuleOperator
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun CreateEditPlaylistScreen(
    existingPlaylist: LibraryPlaylist?,
    existingFolders: List<String>,
    onCopyCoverUri: suspend (Uri) -> String?,
    onSave: (
        title: String,
        description: String,
        folderName: String?,
        coverImageUri: String?,
        isPinnedToHome: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val spacing = VynlThemeTokens.spacing
    val scope = rememberCoroutineScope()

    var title by remember(existingPlaylist?.id) { mutableStateOf(existingPlaylist?.title.orEmpty()) }
    var description by remember(existingPlaylist?.id) { mutableStateOf(existingPlaylist?.description.orEmpty()) }
    var folderName by remember(existingPlaylist?.id) { mutableStateOf(existingPlaylist?.folderName.orEmpty()) }
    var coverUri by remember(existingPlaylist?.id) { mutableStateOf(existingPlaylist?.coverImageUri) }
    var isPinned by remember(existingPlaylist?.id) { mutableStateOf(existingPlaylist?.isPinnedToHome ?: false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                coverUri = onCopyCoverUri(uri) ?: uri.toString()
            }
        }
    }

    val previewPlaylist = remember(existingPlaylist, title, coverUri) {
        (existingPlaylist ?: LibraryPlaylist(id = "preview", title = title.ifBlank { "New Playlist" }))
            .copy(title = title.ifBlank { "New Playlist" }, coverImageUri = coverUri)
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("create_edit_playlist_screen")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = spacing.xl + spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .testTag("create_edit_playlist_list")
        ) {
            item(key = "header") {
                EditorTopBar(
                    title = if (existingPlaylist == null) "Create Playlist" else "Edit Playlist",
                    onBack = onBack,
                    trailingAction = {
                        if (existingPlaylist != null && onDelete != null) {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("playlist_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete playlist",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                )
            }

            item(key = "cover_preview") {
                PlaylistCoverPreviewSection(
                    previewPlaylist = previewPlaylist,
                    hasCustomCover = coverUri != null,
                    onPickCover = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClearCover = { coverUri = null }
                )
            }

            item(key = "form_fields") {
                PlaylistFormFieldsSection(
                    title = title,
                    description = description,
                    folderName = folderName,
                    existingFolders = existingFolders,
                    onTitleChange = { title = it },
                    onDescriptionChange = { description = it },
                    onFolderChange = { folderName = it }
                )
            }

            item(key = "pin_toggle") {
                PlaylistPinToggleCard(isPinned = isPinned, onTogglePinned = { isPinned = it })
            }

            item(key = "save_cta") {
                Box(modifier = Modifier.padding(horizontal = spacing.md)) {
                    VynlPrimaryButton(
                        text = if (existingPlaylist == null) "Create Playlist" else "Save Changes",
                        leadingIcon = Icons.Rounded.Check,
                        enabled = title.trim().isNotEmpty(),
                        onClick = {
                            onSave(
                                title.trim(),
                                description.trim(),
                                folderName.trim().takeIf { it.isNotEmpty() },
                                coverUri,
                                isPinned
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playlist_save_button")
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && onDelete != null) {
        DeletePlaylistConfirmDialog(
            playlistTitle = existingPlaylist?.title.orEmpty(),
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun PlaylistCoverPreviewSection(
    previewPlaylist: LibraryPlaylist,
    hasCustomCover: Boolean,
    onPickCover: () -> Unit,
    onClearCover: () -> Unit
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
            playlist = previewPlaylist,
            size = 160.dp,
            shape = VynlShapeTokens.sleeveLarge
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            OutlinedButton(
                onClick = onPickCover,
                modifier = Modifier.testTag("playlist_pick_cover_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Choose Cover Photo")
            }
            if (hasCustomCover) {
                TextButton(onClick = onClearCover) { Text("Use Collage") }
            }
        }
    }
}

@Composable
private fun PlaylistFormFieldsSection(
    title: String,
    description: String,
    folderName: String,
    existingFolders: List<String>,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onFolderChange: (String) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text("Playlist name") },
            placeholder = { Text("Late Night Turntable") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("playlist_title_input")
        )
        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            label = { Text("Description") },
            placeholder = { Text("Editorial notes, pressing details, or mood") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("playlist_description_input")
        )
        OutlinedTextField(
            value = folderName,
            onValueChange = onFolderChange,
            label = { Text("Folder (optional)") },
            placeholder = { Text("e.g. Evening, Hi-Res, Crate") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("playlist_folder_input")
        )
        if (existingFolders.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                existingFolders.forEach { folder ->
                    val selected = folderName.equals(folder, ignoreCase = true)
                    VynlFilterChip(
                        label = folder,
                        selected = selected,
                        onClick = { onFolderChange(if (selected) "" else folder) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistPinToggleCard(isPinned: Boolean, onTogglePinned: (Boolean) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Pin to Home", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Show in Quick Access tiles on the Home tab",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = isPinned,
                onCheckedChange = onTogglePinned,
                modifier = Modifier.testTag("playlist_pin_switch")
            )
        }
    }
}

@Composable
private fun DeletePlaylistConfirmDialog(playlistTitle: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete playlist?") },
        text = { Text("Tracks stay in your Library, but \"$playlistTitle\" will be removed.") },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("playlist_confirm_delete")) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SmartPlaylistBuilderScreen(
    existingPlaylist: LibraryPlaylist?,
    previewMatchCount: (SmartPlaylistRuleSet) -> Int,
    onSave: (
        title: String,
        description: String,
        folderName: String?,
        isPinnedToHome: Boolean,
        ruleSet: SmartPlaylistRuleSet
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val spacing = VynlThemeTokens.spacing
    val initialRules = existingPlaylist?.smartRuleSet ?: SmartPlaylistRuleSet(
        matchAll = true,
        limit = 50,
        sortBy = LibrarySort.RECENTLY_ADDED,
        rules = listOf(
            SmartPlaylistRule(
                id = "rule_initial",
                field = SmartRuleField.GENRE,
                operator = SmartRuleOperator.CONTAINS,
                value = ""
            )
        )
    )

    var title by remember(existingPlaylist?.id) {
        mutableStateOf(existingPlaylist?.title ?: "Smart Crate")
    }
    var description by remember(existingPlaylist?.id) {
        mutableStateOf(existingPlaylist?.description.orEmpty())
    }
    var folderName by remember(existingPlaylist?.id) {
        mutableStateOf(existingPlaylist?.folderName ?: "Smart")
    }
    var isPinned by remember(existingPlaylist?.id) {
        mutableStateOf(existingPlaylist?.isPinnedToHome ?: false)
    }
    var matchAll by remember(existingPlaylist?.id) { mutableStateOf(initialRules.matchAll) }
    var sortBy by remember(existingPlaylist?.id) { mutableStateOf(initialRules.sortBy) }
    var limit by remember(existingPlaylist?.id) { mutableStateOf(initialRules.limit) }
    var rules by remember(existingPlaylist?.id) { mutableStateOf(initialRules.rules) }

    val currentRuleSet = remember(matchAll, sortBy, limit, rules) {
        SmartPlaylistRuleSet(
            matchAll = matchAll,
            limit = limit,
            sortBy = sortBy,
            rules = rules
        )
    }
    val matchedCount = remember(currentRuleSet) { previewMatchCount(currentRuleSet) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("smart_playlist_builder_screen")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = spacing.xl + spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .testTag("smart_playlist_builder_list")
        ) {
            item(key = "smart_header") {
                EditorTopBar(
                    title = if (existingPlaylist == null) "New Smart Playlist" else "Edit Smart Rules",
                    onBack = onBack
                )
            }

            item(key = "live_preview_banner") {
                SmartRulePreviewBanner(matchedCount = matchedCount, matchAll = matchAll)
            }

            item(key = "smart_meta_inputs") {
                SmartRuleMetaSection(
                    title = title,
                    description = description,
                    folderName = folderName,
                    onTitleChange = { title = it },
                    onDescriptionChange = { description = it },
                    onFolderChange = { folderName = it }
                )
            }

            item(key = "smart_match_controls") {
                SmartMatchLogicSection(
                    matchAll = matchAll,
                    limit = limit,
                    onSelectMatchAll = { matchAll = it },
                    onSelectLimit = { limit = it }
                )
            }

            items(rules, key = { it.id }) { rule ->
                SmartRuleEditorCard(
                    rule = rule,
                    canRemove = rules.size > 1,
                    onUpdate = { updated ->
                        rules = rules.map { if (it.id == updated.id) updated else it }
                    },
                    onRemove = {
                        rules = rules.filterNot { it.id == rule.id }
                    },
                    modifier = Modifier.padding(horizontal = spacing.md)
                )
            }

            item(key = "add_rule_btn") {
                Box(modifier = Modifier.padding(horizontal = spacing.md)) {
                    OutlinedButton(
                        onClick = {
                            rules = rules + SmartPlaylistRule(
                                id = "rule_${UUID.randomUUID().toString().take(6)}",
                                field = SmartRuleField.ARTIST,
                                operator = SmartRuleOperator.CONTAINS,
                                value = ""
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_add_rule_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Rule")
                    }
                }
            }

            item(key = "save_smart_btn") {
                Box(modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs)) {
                    VynlPrimaryButton(
                        text = if (existingPlaylist == null) "Create Smart Playlist" else "Save Smart Rules",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        enabled = title.trim().isNotEmpty(),
                        onClick = {
                            onSave(
                                title.trim(),
                                description.trim(),
                                folderName.trim().takeIf { it.isNotEmpty() },
                                isPinned,
                                currentRuleSet
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_save_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartRulePreviewBanner(matchedCount: Int, matchAll: Boolean) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("Live Rule Match", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "$matchedCount track(s) match right now",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("smart_live_match_count")
                    )
                }
            }
            VynlSourceBadge(label = if (matchAll) "ALL (AND)" else "ANY (OR)", highlighted = true)
        }
    }
}

@Composable
private fun SmartRuleMetaSection(
    title: String,
    description: String,
    folderName: String,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onFolderChange: (String) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = Modifier.padding(horizontal = spacing.md)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text("Smart playlist name") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_playlist_title_input")
        )
        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            label = { Text("Description") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = folderName,
            onValueChange = onFolderChange,
            label = { Text("Folder") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SmartMatchLogicSection(
    matchAll: Boolean,
    limit: Int?,
    onSelectMatchAll: (Boolean) -> Unit,
    onSelectLimit: (Int?) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = Modifier.padding(horizontal = spacing.md)
    ) {
        Text("Match Logic & Track Cap", style = MaterialTheme.typography.titleSmall)
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            VynlFilterChip(label = "Match All (AND)", selected = matchAll, onClick = { onSelectMatchAll(true) })
            VynlFilterChip(label = "Match Any (OR)", selected = !matchAll, onClick = { onSelectMatchAll(false) })
            listOf(25, 50, 100, null).forEach { cap ->
                VynlFilterChip(
                    label = cap?.let { "Cap $it" } ?: "Unlimited",
                    selected = limit == cap,
                    onClick = { onSelectLimit(cap) }
                )
            }
        }
    }
}

@Composable
private fun SmartRuleEditorCard(
    rule: SmartPlaylistRule,
    canRemove: Boolean,
    onUpdate: (SmartPlaylistRule) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var fieldMenuOpen by remember { mutableStateOf(false) }
    var opMenuOpen by remember { mutableStateOf(false) }

    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { fieldMenuOpen = true }) {
                            Text(rule.field.label)
                        }
                        DropdownMenu(expanded = fieldMenuOpen, onDismissRequest = { fieldMenuOpen = false }) {
                            SmartRuleField.entries.forEach { field ->
                                DropdownMenuItem(
                                    text = { Text(field.label) },
                                    onClick = {
                                        fieldMenuOpen = false
                                        val defaultOp = when {
                                            field.isBoolean -> SmartRuleOperator.IS_TRUE
                                            field.isNumeric -> SmartRuleOperator.GREATER_THAN
                                            else -> SmartRuleOperator.CONTAINS
                                        }
                                        onUpdate(rule.copy(field = field, operator = defaultOp))
                                    }
                                )
                            }
                        }
                    }

                    if (!rule.field.isBoolean) {
                        Box {
                            OutlinedButton(onClick = { opMenuOpen = true }) {
                                Text(rule.operator.label)
                            }
                            DropdownMenu(expanded = opMenuOpen, onDismissRequest = { opMenuOpen = false }) {
                                val ops = if (rule.field.isNumeric) {
                                    listOf(
                                        SmartRuleOperator.GREATER_THAN,
                                        SmartRuleOperator.LESS_THAN,
                                        SmartRuleOperator.EQUALS
                                    )
                                } else {
                                    listOf(SmartRuleOperator.CONTAINS, SmartRuleOperator.EQUALS)
                                }
                                ops.forEach { op ->
                                    DropdownMenuItem(
                                        text = { Text(op.label) },
                                        onClick = {
                                            opMenuOpen = false
                                            onUpdate(rule.copy(operator = op))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove rule")
                    }
                }
            }

            if (!rule.field.isBoolean) {
                OutlinedTextField(
                    value = rule.value,
                    onValueChange = { onUpdate(rule.copy(value = it)) },
                    label = {
                        Text(if (rule.field.isNumeric) "Number value" else "Match text")
                    },
                    singleLine = true,
                    keyboardOptions = if (rule.field.isNumeric) {
                        KeyboardOptions(keyboardType = KeyboardType.Number)
                    } else {
                        KeyboardOptions.Default
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
internal fun EditorTopBar(title: String, onBack: () -> Unit, trailingAction: @Composable () -> Unit = {}) {
    val spacing = VynlThemeTokens.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("editor_back_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        trailingAction()
    }
}
