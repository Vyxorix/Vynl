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

import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceErrorLogEntry
import com.vynl.core.model.SourceHealthSnapshot
import com.vynl.core.model.SourceHealthStatus
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Singleton
class MusicSourceRegistry @Inject constructor(
    sources: Set<@JvmSuppressWildcards MusicSource>,
    private val configProvider: SourceConfigProvider = DefaultSourceConfigProvider
) {
    private val sourceMap: Map<SourceKind, MusicSource> = sources.associateBy { it.kind }

    private val _healthSnapshots = MutableStateFlow<Map<SourceKind, SourceHealthSnapshot>>(
        sources.associate { source ->
            source.kind to SourceHealthSnapshot(source = source.kind)
        }
    )
    val healthSnapshots: StateFlow<Map<SourceKind, SourceHealthSnapshot>> = _healthSnapshots.asStateFlow()

    private val _errorLogs = MutableStateFlow<List<SourceErrorLogEntry>>(emptyList())
    val errorLogs: StateFlow<List<SourceErrorLogEntry>> = _errorLogs.asStateFlow()

    fun registeredSources(): List<MusicSource> = sourceMap.values.sortedBy { it.kind.ordinal }

    fun get(kind: SourceKind): MusicSource? = sourceMap[kind]

    suspend fun enabledSources(): List<MusicSource> {
        val configs = configProvider.getSourceConfigsSnapshot().sortedBy { it.priorityOrder }
        if (configs.isEmpty()) {
            return registeredSources()
        }
        return configs.filter { it.enabled }.mapNotNull { sourceMap[it.source] }
    }

    suspend fun defaultSource(): MusicSource? {
        val configs = configProvider.getSourceConfigsSnapshot().sortedBy { it.priorityOrder }
        val configuredDefault = configs.firstOrNull { it.isDefault && it.enabled }?.let { sourceMap[it.source] }
        return configuredDefault ?: enabledSources().firstOrNull()
    }

    suspend fun search(
        query: String,
        selectedSource: SourceKind? = null,
        filter: SearchFilter = SearchFilter.ALL,
        limit: Int = 20
    ): SourceResult<SourceSearchResult> {
        val targets = resolveSearchTargets(selectedSource)
        if (targets.isEmpty()) {
            val missingKind = selectedSource ?: SourceKind.AUDIUS
            val error = SourceError.Unavailable(
                source = missingKind,
                message = "${missingKind.displayName} source is disabled or not installed."
            )
            recordFailure(missingKind, error.message, endpoint = null)
            return SourceResult.Failure(error)
        }
        return coroutineScope {
            val perSourceResults = targets.map { source ->
                async { executeSafeSearch(source, query, filter, limit) }
            }.awaitAll()

            val successes = perSourceResults.filterIsInstance<SourceResult.Success<SourceSearchResult>>()
            val failures = perSourceResults.filterIsInstance<SourceResult.Failure>().map { it.error }
            if (successes.isEmpty() && failures.isNotEmpty()) {
                return@coroutineScope SourceResult.Failure(failures.first())
            }
            val merged = mergeAndDeduplicate(
                results = successes.map { it.data },
                errors = failures + successes.flatMap { it.data.errors }
            )
            SourceResult.Success(merged)
        }
    }

    suspend fun lookupTrack(source: SourceKind, trackId: String): SourceResult<TrackItem> {
        val impl = sourceMap[source]
            ?: return SourceResult.Failure(
                SourceError.Unavailable(source, "${source.displayName} is not registered.")
            )
        return runCatching { impl.lookupTrack(trackId) }.getOrElse { ex ->
            val msg = ex.message ?: "Unexpected ${source.displayName} lookup failure."
            recordFailure(source, msg, endpoint = null)
            SourceResult.Failure(SourceError.Unavailable(source, msg))
        }
    }

    suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution> {
        track.streamUri?.takeIf { it.isNotBlank() }?.let { directUri ->
            return SourceResult.Success(StreamResolution(streamUrl = directUri))
        }
        val impl = sourceMap[track.source]
            ?: return SourceResult.Failure(
                SourceError.Unavailable(
                    source = track.source,
                    message = "${track.source.displayName} source is not available."
                )
            )
        val quality = configProvider.getQualityPreset(track.source)
        val start = System.currentTimeMillis()
        val result = runCatching { impl.resolveStream(track, quality) }.getOrElse { ex ->
            SourceResult.Failure(
                SourceError.Unavailable(
                    source = track.source,
                    message = ex.message ?: "Stream resolution threw an unexpected error."
                )
            )
        }
        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        when (result) {
            is SourceResult.Success -> recordSuccess(
                kind = track.source,
                latencyMs = latency,
                endpoint = result.data.streamUrl.substringBefore("?"),
                message = "Stream resolved (${quality.label})"
            )
            is SourceResult.Failure -> recordFailure(
                kind = track.source,
                message = result.error.message,
                endpoint = null,
                error = result.error
            )
        }
        return result
    }

    suspend fun fetchTrending(selectedSource: SourceKind? = null, limit: Int = 12): SourceResult<List<TrackItem>> {
        val target = selectedSource?.let { sourceMap[it] }
            ?: enabledSources().firstOrNull { it.capabilities.supportsTrending }
            ?: defaultSource()
            ?: return SourceResult.Failure(
                SourceError.Unavailable(SourceKind.AUDIUS, "No active music sources enabled.")
            )
        return runCatching { target.fetchTrending(limit) }.getOrElse { ex ->
            val msg = ex.message ?: "Failed to load trending from ${target.kind.displayName}."
            recordFailure(target.kind, msg, endpoint = null)
            SourceResult.Failure(SourceError.Unavailable(target.kind, msg))
        }
    }

    suspend fun fetchSuggestions(query: String, selectedSource: SourceKind? = null): SourceResult<List<String>> {
        val target = selectedSource?.let { sourceMap[it] } ?: defaultSource()
            ?: return SourceResult.Success(emptyList())
        return runCatching { target.fetchSuggestions(query) }.getOrElse {
            SourceResult.Success(emptyList())
        }
    }

    suspend fun checkSourceHealth(kind: SourceKind): SourceHealth {
        val impl = sourceMap[kind] ?: return SourceHealth(
            source = kind,
            isReachable = false,
            latencyMs = 0L,
            activeEndpoint = null,
            message = "${kind.displayName} source is not registered."
        ).also { recordFailure(kind, it.message, endpoint = null) }

        val health = runCatching { impl.healthCheck() }.getOrElse { ex ->
            SourceHealth(
                source = kind,
                isReachable = false,
                latencyMs = 0L,
                activeEndpoint = null,
                message = ex.message ?: "Health check failed."
            )
        }
        updateHealthFromProbe(health)
        return health
    }

    suspend fun checkAllHealth(): List<SourceHealth> = coroutineScope {
        val configs = configProvider.getSourceConfigsSnapshot().sortedBy { it.priorityOrder }
        val orderedKinds = configs.map { it.source }.ifEmpty { registeredSources().map { it.kind } }
        orderedKinds.map { kind -> async { checkSourceHealth(kind) } }.awaitAll()
    }

    suspend fun refreshResolver(kind: SourceKind): SourceResult<String> {
        val impl = sourceMap[kind] as? RefreshableMusicSource
            ?: return SourceResult.Failure(
                SourceError.Unavailable(kind, "${kind.displayName} does not use a refreshable resolver.")
            )
        val result = runCatching { impl.refreshResolver() }.getOrElse { ex ->
            SourceResult.Failure(SourceError.Unavailable(kind, ex.message ?: "Resolver refresh failed."))
        }
        when (result) {
            is SourceResult.Success -> checkSourceHealth(kind)
            is SourceResult.Failure -> recordFailure(kind, result.error.message, endpoint = null, error = result.error)
        }
        return result
    }

    fun clearErrorLogs() {
        _errorLogs.value = emptyList()
    }

    private suspend fun resolveSearchTargets(selectedSource: SourceKind?): List<MusicSource> {
        if (selectedSource != null) {
            val impl = sourceMap[selectedSource] ?: return emptyList()
            return if (impl.capabilities.supportsSearch) listOf(impl) else emptyList()
        }
        return enabledSources().filter { it.capabilities.supportsSearch }
    }

    private suspend fun executeSafeSearch(
        source: MusicSource,
        query: String,
        filter: SearchFilter,
        limit: Int
    ): SourceResult<SourceSearchResult> {
        val start = System.currentTimeMillis()
        val result = runCatching {
            source.search(query = query, filter = filter, limit = limit)
        }.getOrElse { ex ->
            SourceResult.Failure(
                SourceError.Unavailable(
                    source = source.kind,
                    message = "${source.kind.displayName} error: ${ex.message ?: "unexpected failure"}"
                )
            )
        }
        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        when (result) {
            is SourceResult.Success -> {
                recordSuccess(
                    kind = source.kind,
                    latencyMs = latency,
                    endpoint = null,
                    message = "Search returned ${result.data.tracks.size} tracks"
                )
                result.data.errors.forEach { err ->
                    recordFailure(source.kind, err.message, endpoint = null, error = err)
                }
            }
            is SourceResult.Failure -> recordFailure(
                kind = source.kind,
                message = result.error.message,
                endpoint = null,
                error = result.error
            )
        }
        return result
    }

    private fun mergeAndDeduplicate(results: List<SourceSearchResult>, errors: List<SourceError>): SourceSearchResult {
        val seenTracks = mutableListOf<TrackItem>()
        results.flatMap { it.tracks }.forEach { candidate ->
            if (seenTracks.none { existing -> isDuplicateTrack(existing, candidate) }) {
                seenTracks.add(candidate)
            }
        }
        val seenAlbums = mutableListOf<AlbumItem>()
        results.flatMap { it.albums }.forEach { candidate ->
            val key = normalizeKey(candidate.title, candidate.artist)
            if (seenAlbums.none { normalizeKey(it.title, it.artist) == key }) {
                seenAlbums.add(candidate)
            }
        }
        val seenArtists = mutableListOf<ArtistItem>()
        results.flatMap { it.artists }.forEach { candidate ->
            val key = normalizeToken(candidate.name)
            if (seenArtists.none { normalizeToken(it.name) == key }) {
                seenArtists.add(candidate)
            }
        }
        val seenPlaylists = mutableListOf<PlaylistItem>()
        results.flatMap { it.playlists }.forEach { candidate ->
            val key = normalizeToken(candidate.title)
            if (seenPlaylists.none { normalizeToken(it.title) == key }) {
                seenPlaylists.add(candidate)
            }
        }
        return SourceSearchResult(
            tracks = seenTracks,
            albums = seenAlbums,
            artists = seenArtists,
            playlists = seenPlaylists,
            errors = errors
        )
    }

    private fun updateHealthFromProbe(health: SourceHealth) {
        if (health.isReachable) {
            recordSuccess(health.source, health.latencyMs, health.activeEndpoint, health.message)
        } else {
            val status = classifyStatus(health.message)
            _healthSnapshots.update { current ->
                current + (
                    health.source to SourceHealthSnapshot(
                        source = health.source,
                        status = status,
                        latencyMs = health.latencyMs,
                        activeEndpoint = health.activeEndpoint,
                        message = health.message,
                        checkedAtEpochMs = health.checkedAtEpochMs
                    )
                    )
            }
            appendLog(health.source, health.message, health.activeEndpoint)
        }
    }

    private fun recordSuccess(kind: SourceKind, latencyMs: Long, endpoint: String?, message: String) {
        _healthSnapshots.update { current ->
            val existingEndpoint = endpoint ?: current[kind]?.activeEndpoint
            current + (
                kind to SourceHealthSnapshot(
                    source = kind,
                    status = SourceHealthStatus.ONLINE,
                    latencyMs = latencyMs,
                    activeEndpoint = existingEndpoint,
                    message = message,
                    checkedAtEpochMs = System.currentTimeMillis()
                )
                )
        }
    }

    private fun recordFailure(kind: SourceKind, message: String, endpoint: String?, error: SourceError? = null) {
        val status = when {
            error is SourceError.Network && error.isOffline -> SourceHealthStatus.OFFLINE
            else -> classifyStatus(message)
        }
        _healthSnapshots.update { current ->
            current + (
                kind to SourceHealthSnapshot(
                    source = kind,
                    status = status,
                    latencyMs = current[kind]?.latencyMs ?: 0L,
                    activeEndpoint = endpoint ?: current[kind]?.activeEndpoint,
                    message = message,
                    checkedAtEpochMs = System.currentTimeMillis()
                )
                )
        }
        appendLog(kind, message, endpoint)
    }

    private fun appendLog(kind: SourceKind, message: String, endpoint: String?) {
        val entry = SourceErrorLogEntry(
            id = UUID.randomUUID().toString(),
            source = kind,
            message = message,
            endpoint = endpoint
        )
        _errorLogs.update { list -> (listOf(entry) + list).take(MAX_ERROR_LOGS) }
    }

    private fun classifyStatus(message: String): SourceHealthStatus {
        val lower = message.lowercase(Locale.US)
        return when {
            "permission" in lower -> SourceHealthStatus.PERMISSION_REQUIRED
            "plugin" in lower && "not installed" in lower -> SourceHealthStatus.PLUGIN_MISSING
            "client id" in lower || "configure" in lower || "credentials" in lower ->
                SourceHealthStatus.CONFIG_REQUIRED
            "offline" in lower || "unable to reach" in lower -> SourceHealthStatus.OFFLINE
            else -> SourceHealthStatus.DEGRADED
        }
    }

    private fun isDuplicateTrack(a: TrackItem, b: TrackItem): Boolean {
        if (normalizeKey(a.title, a.artist) != normalizeKey(b.title, b.artist)) {
            return false
        }
        if (a.durationSeconds == 0 || b.durationSeconds == 0) {
            return true
        }
        return abs(a.durationSeconds - b.durationSeconds) <= 3
    }

    private fun normalizeKey(title: String, artist: String): String =
        "${normalizeToken(title)}::${normalizeToken(artist)}"

    private fun normalizeToken(raw: String): String = raw.lowercase(Locale.US).replace(NON_ALNUM_REGEX, "")

    companion object {
        private const val MAX_ERROR_LOGS = 40
        private val NON_ALNUM_REGEX = Regex("[^a-z0-9]")
    }
}
