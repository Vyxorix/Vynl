/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.jamendo

import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.TrackItem
import com.vynl.core.source.MusicSource
import com.vynl.core.source.SourceCapabilities
import com.vynl.core.source.SourceConfigProvider
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceHealth
import com.vynl.core.source.SourceResult
import com.vynl.core.source.SourceSearchResult
import com.vynl.core.source.StreamResolution
import java.io.IOException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

@Singleton
class JamendoMusicSource internal constructor(
    private val httpClient: OkHttpClient,
    private val json: Json,
    private val configProvider: SourceConfigProvider,
    private val baseUrl: String = DEFAULT_BASE_URL
) : MusicSource {

    @Inject
    constructor(
        httpClient: OkHttpClient,
        json: Json,
        configProvider: SourceConfigProvider
    ) : this(
        httpClient = httpClient,
        json = json,
        configProvider = configProvider,
        baseUrl = DEFAULT_BASE_URL
    )

    override val kind: SourceKind = SourceKind.JAMENDO

    override val capabilities: SourceCapabilities = SourceCapabilities(
        supportsSearch = true,
        supportsTrackLookup = true,
        supportsStreamResolution = true,
        supportsSuggestions = true,
        supportsTrending = true,
        supportsAlbums = true,
        supportsArtists = true,
        supportsPlaylists = true
    )

    override suspend fun healthCheck(): SourceHealth {
        val start = System.currentTimeMillis()
        val clientId = requireClientId() ?: return SourceHealth(
            source = SourceKind.JAMENDO,
            isReachable = false,
            latencyMs = 0L,
            activeEndpoint = baseUrl,
            message = MISSING_CLIENT_ID_MSG
        )
        val probe = executeGet(
            path = "/tracks/",
            clientId = clientId,
            params = mapOf("limit" to "1", "order" to "popularity_week")
        ) { body ->
            val parsed = json.decodeFromString<JamendoTracksResponse>(body)
            validateApiHeaders(parsed.headers)
            parsed
        }
        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        return when (probe) {
            is SourceResult.Success -> SourceHealth(
                source = SourceKind.JAMENDO,
                isReachable = true,
                latencyMs = latency,
                activeEndpoint = baseUrl,
                message = "Connected to Jamendo v3.0 (${latency}ms)"
            )
            is SourceResult.Failure -> SourceHealth(
                source = SourceKind.JAMENDO,
                isReachable = false,
                latencyMs = latency,
                activeEndpoint = baseUrl,
                message = probe.error.message
            )
        }
    }

    override suspend fun search(query: String, filter: SearchFilter, limit: Int): SourceResult<SourceSearchResult> =
        coroutineScope {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@coroutineScope SourceResult.Success(SourceSearchResult())
            val clientId = requireClientId()
                ?: return@coroutineScope SourceResult.Failure(
                    SourceError.Unavailable(SourceKind.JAMENDO, MISSING_CLIENT_ID_MSG)
                )

            val safeLimit = limit.coerceIn(1, 40)
            val tracksDef = if (filter.wantsTracks()) {
                async { searchTracks(trimmed, clientId, safeLimit) }
            } else {
                null
            }
            val albumsDef = if (filter.wantsAlbums()) {
                async { searchAlbums(trimmed, clientId, safeLimit.coerceAtMost(12)) }
            } else {
                null
            }
            val artistsDef = if (filter.wantsArtists()) {
                async { searchArtists(trimmed, clientId, safeLimit.coerceAtMost(12)) }
            } else {
                null
            }
            val playlistsDef = if (filter.wantsPlaylists()) {
                async { searchPlaylists(trimmed, clientId, safeLimit.coerceAtMost(12)) }
            } else {
                null
            }

            val errors = mutableListOf<SourceError>()
            val tracks = tracksDef?.await().collectOr(emptyList(), errors)
            val albums = albumsDef?.await().collectOr(emptyList(), errors)
            val artists = artistsDef?.await().collectOr(emptyList(), errors)
            val playlists = playlistsDef?.await().collectOr(emptyList(), errors)

            val result = SourceSearchResult(
                tracks = tracks,
                albums = albums,
                artists = artists,
                playlists = playlists,
                errors = errors
            )
            if (result.isEmpty && errors.isNotEmpty()) {
                SourceResult.Failure(errors.first())
            } else {
                SourceResult.Success(result)
            }
        }

    override suspend fun lookupTrack(trackId: String): SourceResult<TrackItem> {
        val clientId = requireClientId()
            ?: return SourceResult.Failure(SourceError.Unavailable(SourceKind.JAMENDO, MISSING_CLIENT_ID_MSG))
        val cleanId = trackId.removePrefix("jamendo_")
        return executeGet(
            path = "/tracks/",
            clientId = clientId,
            params = mapOf("id" to cleanId, "include" to "musicinfo", "audioformat" to "mp32")
        ) { body ->
            val parsed = json.decodeFromString<JamendoTracksResponse>(body)
            validateApiHeaders(parsed.headers)
            val dto = parsed.results.firstOrNull()
                ?: throw JamendoApiException(SourceError.NotFound(SourceKind.JAMENDO, "Track $cleanId not found."))
            dto.toTrackItem()
        }
    }

    override suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution> =
        resolveStream(track, SourceQualityPreset.HIGH)

    override suspend fun resolveStream(track: TrackItem, quality: SourceQualityPreset): SourceResult<StreamResolution> {
        val clientId = requireClientId()
            ?: return SourceResult.Failure(SourceError.Unavailable(SourceKind.JAMENDO, MISSING_CLIENT_ID_MSG))
        val cleanId = track.sourceTrackId.ifBlank { track.id }.removePrefix("jamendo_")
        val audioFormat = quality.toJamendoFormat()
        return executeGet(
            path = "/tracks/",
            clientId = clientId,
            params = mapOf("id" to cleanId, "audioformat" to audioFormat)
        ) { body ->
            val parsed = json.decodeFromString<JamendoTracksResponse>(body)
            validateApiHeaders(parsed.headers)
            val dto = parsed.results.firstOrNull()
                ?: throw JamendoApiException(SourceError.NotFound(SourceKind.JAMENDO, "Jamendo track not found."))
            val streamUrl = dto.audio.ifBlank { dto.audioDownload }
            if (streamUrl.isBlank()) {
                throw JamendoApiException(
                    SourceError.Unavailable(SourceKind.JAMENDO, "No playable stream URL returned by Jamendo.")
                )
            }
            StreamResolution(
                streamUrl = streamUrl,
                mimeType = quality.toMimeType(),
                bitrateKbps = quality.targetBitrateKbps.takeIf { it > 0 }
            )
        }
    }

    override suspend fun fetchSuggestions(query: String): SourceResult<List<String>> {
        val trimmed = query.trim()
        val clientId = requireClientId()
        if (trimmed.length < 2 || clientId == null) return SourceResult.Success(emptyList())
        return when (val tracks = searchTracks(trimmed, clientId, limit = 6)) {
            is SourceResult.Success -> SourceResult.Success(
                tracks.data.flatMap { listOf(it.title, it.artist) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(8)
            )
            is SourceResult.Failure -> tracks
        }
    }

    override suspend fun fetchTrending(limit: Int): SourceResult<List<TrackItem>> {
        val clientId = requireClientId()
            ?: return SourceResult.Failure(SourceError.Unavailable(SourceKind.JAMENDO, MISSING_CLIENT_ID_MSG))
        return executeGet(
            path = "/tracks/",
            clientId = clientId,
            params = mapOf(
                "limit" to limit.coerceIn(1, 30).toString(),
                "order" to "popularity_week",
                "include" to "musicinfo",
                "audioformat" to "mp32"
            )
        ) { body ->
            val parsed = json.decodeFromString<JamendoTracksResponse>(body)
            validateApiHeaders(parsed.headers)
            parsed.results.filter { it.id.isNotBlank() && it.audio.isNotBlank() }.map { it.toTrackItem() }
        }
    }

    private suspend fun searchTracks(query: String, clientId: String, limit: Int): SourceResult<List<TrackItem>> =
        executeGet(
            path = "/tracks/",
            clientId = clientId,
            params = mapOf(
                "search" to query,
                "limit" to limit.toString(),
                "include" to "musicinfo",
                "audioformat" to "mp32"
            )
        ) { body ->
            val parsed = json.decodeFromString<JamendoTracksResponse>(body)
            validateApiHeaders(parsed.headers)
            parsed.results.filter { it.id.isNotBlank() && it.audio.isNotBlank() }.map { it.toTrackItem() }
        }

    private suspend fun searchAlbums(query: String, clientId: String, limit: Int): SourceResult<List<AlbumItem>> =
        executeGet(
            path = "/albums/",
            clientId = clientId,
            params = mapOf("namesearch" to query, "limit" to limit.toString())
        ) { body ->
            val parsed = json.decodeFromString<JamendoAlbumsResponse>(body)
            validateApiHeaders(parsed.headers)
            parsed.results.filter { it.id.isNotBlank() && it.name.isNotBlank() }.map { it.toAlbumItem() }
        }

    private suspend fun searchArtists(query: String, clientId: String, limit: Int): SourceResult<List<ArtistItem>> =
        executeGet(
            path = "/artists/",
            clientId = clientId,
            params = mapOf("namesearch" to query, "limit" to limit.toString())
        ) { body ->
            val parsed = json.decodeFromString<JamendoArtistsResponse>(body)
            validateApiHeaders(parsed.headers)
            parsed.results.filter { it.id.isNotBlank() && it.name.isNotBlank() }.map { it.toArtistItem() }
        }

    private suspend fun searchPlaylists(query: String, clientId: String, limit: Int): SourceResult<List<PlaylistItem>> =
        executeGet(
            path = "/playlists/",
            clientId = clientId,
            params = mapOf("namesearch" to query, "limit" to limit.toString())
        ) { body ->
            val parsed = json.decodeFromString<JamendoPlaylistsResponse>(body)
            validateApiHeaders(parsed.headers)
            parsed.results.filter { it.id.isNotBlank() && it.name.isNotBlank() }.map { it.toPlaylistItem() }
        }

    private suspend fun requireClientId(): String? =
        configProvider.getJamendoClientId()?.trim()?.takeIf { it.isNotEmpty() }

    private fun validateApiHeaders(headers: JamendoHeadersDto) {
        if (headers.code != 0 || headers.status.equals("failed", ignoreCase = true)) {
            val msg = headers.errorMessage.ifBlank { "Jamendo API error code ${headers.code}." }
            val err = if (headers.code == 5 || "client" in msg.lowercase()) {
                SourceError.Unavailable(SourceKind.JAMENDO, "Invalid Jamendo Client ID: $msg")
            } else {
                SourceError.Unavailable(SourceKind.JAMENDO, msg)
            }
            throw JamendoApiException(err)
        }
    }

    private suspend fun <T> executeGet(
        path: String,
        clientId: String,
        params: Map<String, String>,
        decode: (String) -> T
    ): SourceResult<T> = withContext(Dispatchers.IO) {
        val builder = "${baseUrl.trimEnd('/')}/${path.trimStart('/')}".toHttpUrlOrNull()?.newBuilder()
            ?: return@withContext SourceResult.Failure(
                SourceError.Unavailable(SourceKind.JAMENDO, "Malformed Jamendo endpoint URL.")
            )
        builder.addQueryParameter("client_id", clientId)
        builder.addQueryParameter("format", "json")
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }

        val request = Request.Builder()
            .url(builder.build())
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                mapHttpResponse(
                    response.code,
                    response.header("Retry-After"),
                    response.body?.string().orEmpty(),
                    decode
                )
            }
        } catch (ex: JamendoApiException) {
            SourceResult.Failure(ex.error)
        } catch (ex: UnknownHostException) {
            SourceResult.Failure(
                SourceError.Network(SourceKind.JAMENDO, "Jamendo unreachable: ${ex.message ?: "offline"}", true)
            )
        } catch (ex: IOException) {
            SourceResult.Failure(
                SourceError.Network(SourceKind.JAMENDO, "Jamendo request failed: ${ex.message ?: "IO error"}", false)
            )
        } catch (ex: SerializationException) {
            SourceResult.Failure(
                SourceError.ParseError(SourceKind.JAMENDO, "Unexpected Jamendo JSON: ${ex.message}")
            )
        }
    }

    private fun <T> mapHttpResponse(
        statusCode: Int,
        retryAfterHeader: String?,
        body: String,
        decode: (String) -> T
    ): SourceResult<T> = when {
        statusCode in 200..299 -> SourceResult.Success(decode(body))
        statusCode == 401 || statusCode == 403 -> SourceResult.Failure(
            SourceError.Unavailable(SourceKind.JAMENDO, "Jamendo rejected the configured Client ID.")
        )
        statusCode == 429 -> SourceResult.Failure(
            SourceError.RateLimited(
                source = SourceKind.JAMENDO,
                message = "Jamendo rate limit reached.",
                retryAfterSeconds = retryAfterHeader?.toLongOrNull()
            )
        )
        else -> SourceResult.Failure(
            SourceError.Unavailable(SourceKind.JAMENDO, "Jamendo returned HTTP $statusCode.")
        )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.jamendo.com/v3.0"
        private const val USER_AGENT = "Vynl/1.0 (https://github.com/Vyxorix)"
        private const val MISSING_CLIENT_ID_MSG =
            "Configure your Jamendo Client ID in Settings > Sources to enable Jamendo."
    }
}

private class JamendoApiException(val error: SourceError) : RuntimeException(error.message)

private fun JamendoTrackDto.toTrackItem(): TrackItem {
    val art = image.ifBlank { albumImage }.ifBlank { null }
    val license = licenseCcUrl.ifBlank { "Creative Commons · Jamendo" }
    return TrackItem(
        id = "jamendo_$id",
        title = name.ifBlank { "Untitled Jamendo Track" },
        artist = artistName.ifBlank { "Jamendo Artist" },
        album = albumName.ifBlank { "Jamendo Release" },
        durationSeconds = duration.coerceAtLeast(0),
        source = SourceKind.JAMENDO,
        qualityBadge = "CC · MP3",
        artwork = ArtworkKey.COBALT_SLEEVE,
        artworkUrl = art,
        sourceTrackId = id,
        genre = musicinfo?.tags?.firstGenre(),
        licenseNote = license
    )
}

private fun JamendoAlbumDto.toAlbumItem(): AlbumItem = AlbumItem(
    id = "jamendo_album_$id",
    title = name,
    artist = artistName.ifBlank { "Jamendo Artist" },
    year = releaseDate.take(4).toIntOrNull() ?: 2025,
    trackCount = 1,
    source = SourceKind.JAMENDO,
    artwork = ArtworkKey.COBALT_SLEEVE,
    artworkUrl = image.ifBlank { null }
)

private fun JamendoArtistDto.toArtistItem(): ArtistItem = ArtistItem(
    id = "jamendo_artist_$id",
    name = name,
    genre = "Jamendo Independent",
    source = SourceKind.JAMENDO,
    artwork = ArtworkKey.COBALT_SLEEVE,
    artworkUrl = image.ifBlank { null }
)

private fun JamendoPlaylistDto.toPlaylistItem(): PlaylistItem = PlaylistItem(
    id = "jamendo_playlist_$id",
    title = name,
    subtitle = userName.takeIf { it.isNotBlank() }?.let { "Curated by $it" } ?: "Jamendo Playlist",
    trackCount = 0,
    artwork = ArtworkKey.COBALT_SLEEVE,
    source = SourceKind.JAMENDO
)

private fun SourceQualityPreset.toJamendoFormat(): String = when (this) {
    SourceQualityPreset.LOSSLESS -> "flac"
    SourceQualityPreset.DATA_SAVER -> "mp31"
    SourceQualityPreset.AUTO, SourceQualityPreset.HIGH, SourceQualityPreset.BALANCED -> "mp32"
}

private fun SourceQualityPreset.toMimeType(): String = when (this) {
    SourceQualityPreset.LOSSLESS -> "audio/flac"
    else -> "audio/mpeg"
}

private fun SearchFilter.wantsTracks(): Boolean = this == SearchFilter.ALL || this == SearchFilter.SONGS
private fun SearchFilter.wantsAlbums(): Boolean = this == SearchFilter.ALL || this == SearchFilter.ALBUMS
private fun SearchFilter.wantsArtists(): Boolean = this == SearchFilter.ALL || this == SearchFilter.ARTISTS
private fun SearchFilter.wantsPlaylists(): Boolean = this == SearchFilter.ALL || this == SearchFilter.PLAYLISTS

private fun <T> SourceResult<T>?.collectOr(default: T, errors: MutableList<SourceError>): T = when (this) {
    is SourceResult.Success -> data
    is SourceResult.Failure -> {
        errors.add(error)
        default
    }
    null -> default
}
