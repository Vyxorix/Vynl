/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SourceQualityPreset(val label: String, val targetBitrateKbps: Int) {
    AUTO("Auto", 0),
    LOSSLESS("Lossless / Original", 0),
    HIGH("High · 320 kbps", 320),
    BALANCED("Balanced · 192 kbps", 192),
    DATA_SAVER("Data Saver · 96 kbps", 96)
}

@Serializable
data class SubsonicServerConfig(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val username: String,
    val useLegacyAuth: Boolean = false,
    val isActive: Boolean = false
)

@Serializable
enum class SourceHealthStatus(val label: String) {
    UNKNOWN("Not Checked"),
    ONLINE("Online"),
    DEGRADED("Error"),
    PERMISSION_REQUIRED("Permission Needed"),
    CONFIG_REQUIRED("Setup Required"),
    PLUGIN_MISSING("Plugin Required"),
    OFFLINE("Offline")
}

data class SourceHealthSnapshot(
    val source: SourceKind,
    val status: SourceHealthStatus = SourceHealthStatus.UNKNOWN,
    val latencyMs: Long = 0L,
    val activeEndpoint: String? = null,
    val message: String = "Tap Test Connection to probe source.",
    val checkedAtEpochMs: Long = 0L
)

data class SourceErrorLogEntry(
    val id: String,
    val source: SourceKind,
    val message: String,
    val endpoint: String? = null,
    val timestampEpochMs: Long = System.currentTimeMillis()
)

data class SourceConfigEntry(
    val source: SourceKind,
    val enabled: Boolean,
    val priorityOrder: Int,
    val qualityPreset: SourceQualityPreset = SourceQualityPreset.HIGH,
    val isDefault: Boolean = false
)

data class InstalledPluginInfo(
    val packageName: String,
    val authority: String,
    val sourceKind: SourceKind,
    val displayName: String,
    val versionName: String,
    val streamingOnly: Boolean = true,
    val activeClientProfile: String? = null
)
