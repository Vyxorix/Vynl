/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.source

import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.SubsonicServerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

data class SubsonicCredentials(val server: SubsonicServerConfig, val secretPassword: String)

interface SourceConfigProvider {
    fun observeSourceConfigs(): Flow<List<SourceConfigEntry>>
    suspend fun getSourceConfigsSnapshot(): List<SourceConfigEntry>
    suspend fun getQualityPreset(source: SourceKind): SourceQualityPreset
    suspend fun isSourceEnabled(source: SourceKind): Boolean
    suspend fun isYouTubeNoticeAccepted(): Boolean
    suspend fun getJamendoClientId(): String?
    suspend fun getActiveSubsonicCredentials(): SubsonicCredentials?
}

object DefaultSourceConfigProvider : SourceConfigProvider {
    private val defaults = listOf(
        SourceConfigEntry(
            source = SourceKind.AUDIUS,
            enabled = true,
            priorityOrder = 0,
            qualityPreset = SourceQualityPreset.HIGH,
            isDefault = true
        ),
        SourceConfigEntry(
            source = SourceKind.INTERNET_ARCHIVE,
            enabled = true,
            priorityOrder = 1,
            qualityPreset = SourceQualityPreset.HIGH
        ),
        SourceConfigEntry(
            source = SourceKind.LOCAL,
            enabled = false,
            priorityOrder = 2,
            qualityPreset = SourceQualityPreset.LOSSLESS
        ),
        SourceConfigEntry(
            source = SourceKind.JAMENDO,
            enabled = false,
            priorityOrder = 3,
            qualityPreset = SourceQualityPreset.HIGH
        ),
        SourceConfigEntry(
            source = SourceKind.SUBSONIC,
            enabled = false,
            priorityOrder = 4,
            qualityPreset = SourceQualityPreset.LOSSLESS
        ),
        SourceConfigEntry(
            source = SourceKind.YOUTUBE,
            enabled = false,
            priorityOrder = 5,
            qualityPreset = SourceQualityPreset.HIGH
        )
    )

    override fun observeSourceConfigs(): Flow<List<SourceConfigEntry>> = flowOf(defaults)

    override suspend fun getSourceConfigsSnapshot(): List<SourceConfigEntry> = defaults

    override suspend fun getQualityPreset(source: SourceKind): SourceQualityPreset =
        defaults.firstOrNull { it.source == source }?.qualityPreset ?: SourceQualityPreset.HIGH

    override suspend fun isSourceEnabled(source: SourceKind): Boolean =
        defaults.firstOrNull { it.source == source }?.enabled ?: false

    override suspend fun isYouTubeNoticeAccepted(): Boolean = false

    override suspend fun getJamendoClientId(): String? = null

    override suspend fun getActiveSubsonicCredentials(): SubsonicCredentials? = null
}
