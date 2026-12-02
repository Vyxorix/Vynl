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

import android.content.ContentResolver
import android.net.Uri
import android.os.Bundle
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.InstalledPluginInfo
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.TrackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class InstalledPluginMusicSource(
    private val contentResolver: ContentResolver,
    private val pluginInfoProvider: () -> InstalledPluginInfo?,
    override val kind: SourceKind = SourceKind.YOUTUBE,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : RefreshableMusicSource {

    override val capabilities: SourceCapabilities
        get() {
            val info = pluginInfoProvider()
            return SourceCapabilities(
                supportsSearch = true,
                supportsTrackLookup = true,
                supportsStreamResolution = true,
                supportsSuggestions = true,
                supportsTrending = true,
                supportsAlbums = false,
                supportsArtists = true,
                supportsPlaylists = true,
                supportsDownloads = info?.streamingOnly == false
            )
        }

    override suspend fun healthCheck(): SourceHealth {
        val info = pluginInfoProvider() ?: return SourceHealth(
            source = kind,
            isReachable = false,
            latencyMs = 0L,
            activeEndpoint = null,
            message = "Install the separate ${kind.displayName} plugin package " +
                "(${VynlPluginContract.YOUTUBE_PLUGIN_PACKAGE}) to enable playback."
        )
        val startMs = System.currentTimeMillis()
        val response = callPlugin(info.authority, VynlPluginContract.METHOD_PING)
        val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        if (response == null) {
            return SourceHealth(
                source = kind,
                isReachable = false,
                latencyMs = latency,
                activeEndpoint = info.authority,
                message = "Plugin provider ${info.packageName} did not respond."
            )
        }
        return runCatching {
            val parsed = json.decodeFromString<PluginHealthResponsePayload>(response)
            SourceHealth(
                source = kind,
                isReachable = parsed.ok,
                latencyMs = if (parsed.latencyMs > 0L) parsed.latencyMs else latency,
                activeEndpoint = parsed.activeEndpoint ?: info.packageName,
                message = parsed.message
            )
        }.getOrElse { err ->
            SourceHealth(
                source = kind,
                isReachable = false,
                latencyMs = latency,
                activeEndpoint = info.authority,
                message = "Malformed plugin health payload: ${err.message}"
            )
        }
    }

    override suspend fun refreshResolver(): SourceResult<String> {
        val info = pluginInfoProvider() ?: return SourceResult.Failure(missingPluginError())
        val response = callPlugin(info.authority, VynlPluginContract.METHOD_REFRESH_RESOLVER)
            ?: return SourceResult.Failure(
                SourceError.Unavailable(kind, "Could not reach ${info.packageName} to refresh resolver.")
            )
        return runCatching {
            val parsed = json.decodeFromString<PluginRefreshResponsePayload>(response)
            if (parsed.ok) {
                SourceResult.Success(parsed.message)
            } else {
                SourceResult.Failure(SourceError.Unavailable(kind, parsed.message))
            }
        }.getOrElse { err ->
            SourceResult.Failure(SourceError.ParseError(kind, "Plugin refresh failed: ${err.message}"))
        }
    }

    override suspend fun search(query: String, filter: SearchFilter, limit: Int): SourceResult<SourceSearchResult> {
        val info = pluginInfoProvider() ?: return SourceResult.Failure(missingPluginError())
        val extras = Bundle().apply {
            putString(VynlPluginContract.KEY_QUERY, query)
            putString(VynlPluginContract.KEY_FILTER, filter.name)
            putInt(VynlPluginContract.KEY_LIMIT, limit)
        }
        val raw = callPlugin(info.authority, VynlPluginContract.METHOD_SEARCH, extras)
            ?: return SourceResult.Failure(pluginUnreachableError(info))
        return decodeJson(raw) { body ->
            val payload = json.decodeFromString<PluginSearchResponsePayload>(body)
            payload.error?.let { return@decodeJson SourceResult.Failure(it.toSourceError(kind)) }
            SourceResult.Success(
                SourceSearchResult(
                    tracks = payload.tracks.map { it.toTrackItem(kind) },
                    albums = payload.albums.map { it.toAlbumItem(kind) },
                    artists = payload.artists.map { it.toArtistItem(kind) },
                    playlists = payload.playlists.map { it.toPlaylistItem(kind) }
                )
            )
        }
    }

    override suspend fun lookupTrack(trackId: String): SourceResult<TrackItem> {
        val info = pluginInfoProvider() ?: return SourceResult.Failure(missingPluginError())
        val extras = Bundle().apply { putString(VynlPluginContract.KEY_TRACK_ID, trackId) }
        val raw = callPlugin(info.authority, VynlPluginContract.METHOD_LOOKUP_TRACK, extras)
            ?: return SourceResult.Failure(pluginUnreachableError(info))
        return decodeJson(raw) { body ->
            val payload = json.decodeFromString<PluginTrackLookupPayload>(body)
            payload.error?.let { return@decodeJson SourceResult.Failure(it.toSourceError(kind)) }
            val track = payload.track?.toTrackItem(kind)
                ?: return@decodeJson SourceResult.Failure(SourceError.NotFound(kind, "Track not found."))
            SourceResult.Success(track)
        }
    }

    override suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution> =
        resolveStream(track, SourceQualityPreset.HIGH)

    override suspend fun resolveStream(track: TrackItem, quality: SourceQualityPreset): SourceResult<StreamResolution> {
        val info = pluginInfoProvider() ?: return SourceResult.Failure(missingPluginError())
        val extras = Bundle().apply {
            putString(VynlPluginContract.KEY_TRACK_ID, track.sourceTrackId.ifBlank { track.id })
            putString(VynlPluginContract.KEY_QUALITY, quality.name)
        }
        val raw = callPlugin(info.authority, VynlPluginContract.METHOD_RESOLVE_STREAM, extras)
            ?: return SourceResult.Failure(pluginUnreachableError(info))
        return decodeJson(raw) { body ->
            val payload = json.decodeFromString<PluginStreamResponsePayload>(body)
            payload.error?.let { return@decodeJson SourceResult.Failure(it.toSourceError(kind)) }
            val url = payload.streamUrl?.takeIf { it.isNotBlank() }
                ?: return@decodeJson SourceResult.Failure(
                    SourceError.Unavailable(kind, "Plugin returned no playable stream URL.")
                )
            SourceResult.Success(
                StreamResolution(
                    streamUrl = url,
                    mimeType = payload.mimeType,
                    bitrateKbps = payload.bitrateKbps,
                    headers = payload.headers,
                    expiresAtEpochMs = payload.expiresAtEpochMs
                )
            )
        }
    }

    override suspend fun fetchSuggestions(query: String): SourceResult<List<String>> {
        val info = pluginInfoProvider() ?: return SourceResult.Success(emptyList())
        val extras = Bundle().apply { putString(VynlPluginContract.KEY_QUERY, query) }
        val raw = callPlugin(info.authority, VynlPluginContract.METHOD_FETCH_SUGGESTIONS, extras)
            ?: return SourceResult.Failure(pluginUnreachableError(info))
        return decodeJson(raw) { body ->
            val payload = json.decodeFromString<PluginSuggestionsPayload>(body)
            payload.error?.let { return@decodeJson SourceResult.Failure(it.toSourceError(kind)) }
            SourceResult.Success(payload.suggestions)
        }
    }

    override suspend fun fetchTrending(limit: Int): SourceResult<List<TrackItem>> {
        val info = pluginInfoProvider() ?: return SourceResult.Failure(missingPluginError())
        val extras = Bundle().apply { putInt(VynlPluginContract.KEY_LIMIT, limit) }
        val raw = callPlugin(info.authority, VynlPluginContract.METHOD_FETCH_TRENDING, extras)
            ?: return SourceResult.Failure(pluginUnreachableError(info))
        return decodeJson(raw) { body ->
            val payload = json.decodeFromString<PluginTracksListPayload>(body)
            payload.error?.let { return@decodeJson SourceResult.Failure(it.toSourceError(kind)) }
            SourceResult.Success(payload.tracks.map { it.toTrackItem(kind) })
        }
    }

    private suspend fun callPlugin(authority: String, method: String, extras: Bundle = Bundle()): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.Builder().scheme("content").authority(authority).build()
                contentResolver.call(uri, method, null, extras)
                    ?.getString(VynlPluginContract.KEY_PAYLOAD_JSON)
            }.getOrNull()
        }

    private inline fun <T> decodeJson(raw: String, block: (String) -> SourceResult<T>): SourceResult<T> =
        runCatching { block(raw) }.getOrElse { err ->
            SourceResult.Failure(SourceError.ParseError(kind, "Plugin response error: ${err.message}"))
        }

    private fun missingPluginError(): SourceError = SourceError.Unavailable(
        source = kind,
        message = "YouTube plugin (${VynlPluginContract.YOUTUBE_PLUGIN_PACKAGE}) is not installed."
    )

    private fun pluginUnreachableError(info: InstalledPluginInfo): SourceError = SourceError.Unavailable(
        source = kind,
        message = "Unable to reach plugin ${info.packageName}. Refresh resolver or check plugin install."
    )
}

private fun PluginErrorPayload.toSourceError(source: SourceKind): SourceError = when (kind) {
    "NETWORK_OFFLINE" -> SourceError.Network(source, message, isOffline = true)
    "NETWORK" -> SourceError.Network(source, message, isOffline = false)
    "RATE_LIMITED" -> SourceError.RateLimited(source, message, retryAfterSeconds)
    "NOT_FOUND" -> SourceError.NotFound(source, message)
    "PARSE" -> SourceError.ParseError(source, message)
    else -> SourceError.Unavailable(source, message)
}

private fun PluginTrackPayload.toTrackItem(kind: SourceKind): TrackItem = TrackItem(
    id = "${kind.name.lowercase()}_$id",
    title = title,
    artist = artist,
    album = album,
    durationSeconds = durationSeconds.coerceAtLeast(0),
    source = kind,
    qualityBadge = qualityBadge,
    artwork = ArtworkKey.CRIMSON_SLEEVE,
    artworkUrl = artworkUrl,
    sourceTrackId = sourceTrackId,
    genre = genre,
    licenseNote = licenseNote ?: "Streaming only · No downloads"
)

private fun PluginAlbumPayload.toAlbumItem(kind: SourceKind): AlbumItem = AlbumItem(
    id = "${kind.name.lowercase()}_album_$id",
    title = title,
    artist = artist,
    year = year,
    trackCount = trackCount,
    source = kind,
    artwork = ArtworkKey.CRIMSON_SLEEVE,
    artworkUrl = artworkUrl
)

private fun PluginArtistPayload.toArtistItem(kind: SourceKind): ArtistItem = ArtistItem(
    id = "${kind.name.lowercase()}_artist_$id",
    name = name,
    genre = genre,
    source = kind,
    artwork = ArtworkKey.CRIMSON_SLEEVE,
    artworkUrl = artworkUrl
)

private fun PluginPlaylistPayload.toPlaylistItem(kind: SourceKind): PlaylistItem = PlaylistItem(
    id = "${kind.name.lowercase()}_playlist_$id",
    title = title,
    subtitle = subtitle,
    trackCount = trackCount,
    artwork = ArtworkKey.CRIMSON_SLEEVE,
    artworkUrl = artworkUrl,
    source = kind
)
