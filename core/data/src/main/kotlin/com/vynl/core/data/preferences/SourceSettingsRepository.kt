/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.vynl.core.data.db.SourcePreferenceDao
import com.vynl.core.data.db.SourcePreferenceEntity
import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.SubsonicServerConfig
import com.vynl.core.source.SourceConfigProvider
import com.vynl.core.source.SubsonicCredentials
import java.net.URI
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

@Singleton
class SourceSettingsRepository @Inject constructor(
    private val sourcePreferenceDao: SourcePreferenceDao,
    private val dataStore: DataStore<Preferences>,
    private val secretStore: VynlEncryptedSecretStore
) : SourceConfigProvider {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val DEFAULT_SOURCE = stringPreferencesKey("default_source_kind")
        val YOUTUBE_NOTICE_ACCEPTED = booleanPreferencesKey("youtube_notice_accepted")
        val SUBSONIC_SERVERS_JSON = stringPreferencesKey("subsonic_servers_json")
    }

    val youtubeNoticeAccepted: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.YOUTUBE_NOTICE_ACCEPTED] ?: false
    }

    val hasJamendoClientId: Flow<Boolean> = secretStore.observeHasSecret(SECRET_JAMENDO_CLIENT_ID)

    val subsonicServers: Flow<List<SubsonicServerConfig>> = dataStore.data.map { prefs ->
        decodeSubsonicServers(prefs[Keys.SUBSONIC_SERVERS_JSON])
    }

    override fun observeSourceConfigs(): Flow<List<SourceConfigEntry>> = combine(
        sourcePreferenceDao.observeSources(),
        dataStore.data
    ) { entities, prefs ->
        mergeEntitiesWithDefaults(
            entities = entities,
            defaultKind = parseSourceKind(prefs[Keys.DEFAULT_SOURCE]) ?: SourceKind.AUDIUS
        )
    }

    override suspend fun getSourceConfigsSnapshot(): List<SourceConfigEntry> = observeSourceConfigs().first()

    override suspend fun getQualityPreset(source: SourceKind): SourceQualityPreset =
        getSourceConfigsSnapshot().firstOrNull { it.source == source }?.qualityPreset
            ?: SourceQualityPreset.HIGH

    override suspend fun isSourceEnabled(source: SourceKind): Boolean =
        getSourceConfigsSnapshot().firstOrNull { it.source == source }?.enabled ?: false

    override suspend fun isYouTubeNoticeAccepted(): Boolean = youtubeNoticeAccepted.first()

    override suspend fun getJamendoClientId(): String? = secretStore.getSecret(SECRET_JAMENDO_CLIENT_ID)

    override suspend fun getActiveSubsonicCredentials(): SubsonicCredentials? {
        val servers = subsonicServers.first()
        val active = servers.firstOrNull { it.isActive } ?: servers.firstOrNull() ?: return null
        val password = secretStore.getSecret("$SECRET_SUBSONIC_PASS_PREFIX${active.id}") ?: return null
        return SubsonicCredentials(server = active, secretPassword = password)
    }

    suspend fun setSourceEnabled(source: SourceKind, enabled: Boolean) {
        val current = getSourceConfigsSnapshot().toMutableList()
        val updated = current.map { entry ->
            if (entry.source == source) entry.copy(enabled = enabled) else entry
        }
        persistSourceEntities(updated)
    }

    suspend fun moveSourcePriority(source: SourceKind, delta: Int) {
        val ordered = getSourceConfigsSnapshot().sortedBy { it.priorityOrder }.toMutableList()
        val index = ordered.indexOfFirst { it.source == source }
        if (index < 0) return
        val target = (index + delta).coerceIn(0, ordered.lastIndex)
        if (target == index) return
        val moved = ordered.removeAt(index)
        ordered.add(target, moved)
        val reindexed = ordered.mapIndexed { idx, entry -> entry.copy(priorityOrder = idx) }
        persistSourceEntities(reindexed)
    }

    suspend fun setSourceQuality(source: SourceKind, preset: SourceQualityPreset) {
        val current = getSourceConfigsSnapshot()
        val updated = current.map { entry ->
            if (entry.source == source) entry.copy(qualityPreset = preset) else entry
        }
        persistSourceEntities(updated)
    }

    suspend fun setDefaultSource(source: SourceKind) {
        dataStore.edit { it[Keys.DEFAULT_SOURCE] = source.name }
        setSourceEnabled(source, enabled = true)
    }

    suspend fun acceptYouTubeNotice() {
        dataStore.edit { it[Keys.YOUTUBE_NOTICE_ACCEPTED] = true }
    }

    suspend fun setJamendoClientId(clientId: String) {
        secretStore.putSecret(SECRET_JAMENDO_CLIENT_ID, clientId)
    }

    suspend fun saveSubsonicServer(
        displayName: String,
        rawUrl: String,
        username: String,
        password: String,
        useLegacyAuth: Boolean = false
    ): Result<SubsonicServerConfig> {
        val validatedUrl = validateServerUrl(rawUrl).getOrElse { return Result.failure(it) }
        val cleanUser = username.trim()
        if (cleanUser.isEmpty()) {
            return Result.failure(IllegalArgumentException("Username cannot be empty."))
        }
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("Password or app token cannot be empty."))
        }
        val id = UUID.randomUUID().toString()
        val cleanLabel = displayName.trim().ifBlank { URI(validatedUrl).host ?: "Subsonic Server" }
        val newServer = SubsonicServerConfig(
            id = id,
            displayName = cleanLabel,
            baseUrl = validatedUrl,
            username = cleanUser,
            useLegacyAuth = useLegacyAuth,
            isActive = true
        )
        secretStore.putSecret("$SECRET_SUBSONIC_PASS_PREFIX$id", password)
        val existing = subsonicServers.first().map { it.copy(isActive = false) }
        val updated = listOf(newServer) + existing
        dataStore.edit { prefs ->
            prefs[Keys.SUBSONIC_SERVERS_JSON] = json.encodeToString(updated)
        }
        setSourceEnabled(SourceKind.SUBSONIC, enabled = true)
        return Result.success(newServer)
    }

    suspend fun setActiveSubsonicServer(serverId: String) {
        val updated = subsonicServers.first().map { it.copy(isActive = it.id == serverId) }
        dataStore.edit { prefs ->
            prefs[Keys.SUBSONIC_SERVERS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun deleteSubsonicServer(serverId: String) {
        secretStore.deleteSecret("$SECRET_SUBSONIC_PASS_PREFIX$serverId")
        val remaining = subsonicServers.first().filterNot { it.id == serverId }
        val normalized = if (remaining.isNotEmpty() && remaining.none { it.isActive }) {
            remaining.mapIndexed { idx, server -> server.copy(isActive = idx == 0) }
        } else {
            remaining
        }
        dataStore.edit { prefs ->
            prefs[Keys.SUBSONIC_SERVERS_JSON] = json.encodeToString(normalized)
        }
    }

    fun validateServerUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Server URL cannot be empty."))
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return Result.failure(
                IllegalArgumentException("Enter a valid server URL (e.g. https://music.example.com).")
            )
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") {
            return Result.failure(IllegalArgumentException("Server URL must start with https:// or http://."))
        }
        if (uri.host.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Server URL is missing a valid hostname."))
        }
        return Result.success(trimmed)
    }

    private suspend fun persistSourceEntities(configs: List<SourceConfigEntry>) {
        val entities = configs.sortedBy { it.priorityOrder }.mapIndexed { idx, entry ->
            SourcePreferenceEntity(
                sourceId = entry.source.name,
                enabled = entry.enabled,
                priorityOrder = idx,
                preferredQuality = entry.qualityPreset.name
            )
        }
        sourcePreferenceDao.upsertSources(entities)
    }

    private fun mergeEntitiesWithDefaults(
        entities: List<SourcePreferenceEntity>,
        defaultKind: SourceKind
    ): List<SourceConfigEntry> {
        val entityByKind = entities.mapNotNull { entity ->
            parseSourceKind(entity.sourceId)?.let { kind -> kind to entity }
        }.toMap()

        val defaults = listOf(
            SourceKind.AUDIUS to true,
            SourceKind.INTERNET_ARCHIVE to true,
            SourceKind.LOCAL to false,
            SourceKind.JAMENDO to false,
            SourceKind.SUBSONIC to false,
            SourceKind.YOUTUBE to false
        )

        return defaults.mapIndexed { idx, (kind, defaultEnabled) ->
            val stored = entityByKind[kind]
            SourceConfigEntry(
                source = kind,
                enabled = stored?.enabled ?: defaultEnabled,
                priorityOrder = stored?.priorityOrder ?: idx,
                qualityPreset = stored?.preferredQuality?.let { name ->
                    SourceQualityPreset.entries.firstOrNull { it.name == name }
                } ?: if (kind == SourceKind.LOCAL || kind == SourceKind.SUBSONIC) {
                    SourceQualityPreset.LOSSLESS
                } else {
                    SourceQualityPreset.HIGH
                },
                isDefault = kind == defaultKind
            )
        }.sortedBy { it.priorityOrder }
    }

    private fun decodeSubsonicServers(raw: String?): List<SubsonicServerConfig> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SubsonicServerConfig>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun parseSourceKind(raw: String?): SourceKind? =
        raw?.let { name -> SourceKind.entries.firstOrNull { it.name == name } }

    companion object {
        private const val SECRET_JAMENDO_CLIENT_ID = "jamendo_client_id"
        private const val SECRET_SUBSONIC_PASS_PREFIX = "subsonic_pass_"
    }
}
