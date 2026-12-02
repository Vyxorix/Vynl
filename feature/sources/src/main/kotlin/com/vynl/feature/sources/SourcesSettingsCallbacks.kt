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

import androidx.compose.runtime.Immutable
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset

@Immutable
data class SourcesSettingsCallbacks(
    val onBack: () -> Unit = {},
    val onToggleSource: (SourceKind, Boolean) -> Unit = { _, _ -> },
    val onMovePriority: (SourceKind, Int) -> Unit = { _, _ -> },
    val onSetDefaultSource: (SourceKind) -> Unit = {},
    val onSelectQuality: (SourceKind, SourceQualityPreset) -> Unit = { _, _ -> },
    val onTestConnection: (SourceKind) -> Unit = {},
    val onTestAllConnections: () -> Unit = {},
    val onRefreshYouTubeResolver: () -> Unit = {},
    val onOpenJamendoDialog: () -> Unit = {},
    val onOpenSubsonicDialog: () -> Unit = {},
    val onSelectSubsonicServer: (String) -> Unit = {},
    val onDeleteSubsonicServer: (String) -> Unit = {},
    val onRequestLocalPermission: () -> Unit = {},
    val onClearErrorLogs: () -> Unit = {},
    val onConfirmYouTubeNotice: () -> Unit = {},
    val onDismissYouTubeNotice: () -> Unit = {},
    val onSaveJamendoClientId: (String) -> Unit = {},
    val onDismissJamendoDialog: () -> Unit = {},
    val onSaveSubsonicServer: (String, String, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    val onDismissSubsonicDialog: () -> Unit = {},
    val onClearActionMessage: () -> Unit = {}
)
