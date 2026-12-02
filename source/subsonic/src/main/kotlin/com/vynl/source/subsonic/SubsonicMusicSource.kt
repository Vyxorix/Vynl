/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.subsonic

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
import com.vynl.core.source.SubsonicCredentials
import java.io.IOException
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

@Singleton
class SubsonicMusicSource @Inject constructor(
    private val httpClient: OkHttpClient,
    private val json: Json,
    private val configProvider: SourceConfigProvider
) : MusicSource {

    override val kind: SourceKind = SourceKind.SUBSONIC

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
        val creds = configProvider.getActiveSubsonicCredentials()
            ?: return SourceHealth(
                source = SourceKind.SUBSONIC,
                isReachable = false,
                latencyMs = 0L,
                activeEndpoint = null,
                message = "Configure a Navidrome, Subsonic, or Airsonic server in Settings > Sources."
            )
        val start = System.currentTimeMillis()
        val res = executeView(creds, "ping.view")
        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        return when (res) {
            is SourceResult.Success -> {
                val nodeName = res.data.type?.ifBlank { null } ?: creds.server.displayName
                val ver = res.data.serverVersion ?: res.data.version
                SourceHealth(
                    source = SourceKind.SUBSONIC,
                    isReachable = true,
                    latencyMs = latency,
                    activeEndpoint = creds.server.baseUrl,
                    message = "Connected to $nodeName ($ver · ${latency}ms)"
                )
            }
            is SourceResult.Failure -> SourceHealth(
                source = SourceKind.SUBSONIC,
                isReachable = false,
                latencyMs = latency,
                activeEndpoint = creds.server.baseUrl,
                message = res.error.message
            )
        }
    }

    override suspend fun search(query: String, filter: SearchFilter, limit: Int): SourceResult<SourceSearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SourceResult.Success(SourceSearchResult())
        val creds = configProvider.getActiveSubsonicCredentials()
            ?: return SourceResult.Failure(
                SourceError.Unavailable(SourceKind.SUBSONIC, "Configure a Subsonic server in Settings > Sources.")
            )
        val safeLimit = limit.coerceIn(1, 50)
        if (filter == SearchFilter.PLAYLISTS) {
            return searchPlaylistsOnly(creds, trimmed, safeLimit)
        }
        val params = mapOf(
            "query" to trimmed,
            "songCount" to if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) "$safeLimit" else "0",
            "albumCount" to if (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) "12" else "0",
            "artistCount" to if (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) "12" else "0"
        )
        return when (val res = executeView(creds, "search3.view", params)) {
            is SourceResult.Success -> {
                val result3 = res.data.searchResult3 ?: SubsonicSearchResult3Dto()
                val tracks = result3.song.map { it.toTrackItem(creds, ::buildCoverArtUrl) }
                val albums = result3.album.map { it.toAlbumItem(creds, ::buildCoverArtUrl) }
                val artists = result3.artist.map { it.toArtistItem(creds, ::buildCoverArtUrl) }
                val playlists = if (filter == SearchFilter.ALL) {
                    (searchPlaylistsOnly(creds, trimmed, 8) as? SourceResult.Success)?.data?.playlists.orEmpty()
                } else {
                    emptyList()
                }
                SourceResult.Success(
                    SourceSearchResult(
                        tracks = tracks,
                        albums = albums,
                        artists = artists,
                        playlists = playlists
                    )
                )
            }
            is SourceResult.Failure -> res
        }
    }

    override suspend fun lookupTrack(trackId: String): SourceResult<TrackItem> {
        val creds = configProvider.getActiveSubsonicCredentials()
            ?: return SourceResult.Failure(
                SourceError.Unavailable(SourceKind.SUBSONIC, "Configure a Subsonic server first.")
            )
        val cleanId = trackId.removePrefix("subsonic_")
        return when (val res = executeView(creds, "getSong.view", mapOf("id" to cleanId))) {
            is SourceResult.Success -> {
                val song = res.data.song
                    ?: return SourceResult.Failure(SourceError.NotFound(SourceKind.SUBSONIC, "Song not found."))
                SourceResult.Success(song.toTrackItem(creds, ::buildCoverArtUrl))
            }
            is SourceResult.Failure -> res
        }
    }

    override suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution> =
        resolveStream(track, SourceQualityPreset.LOSSLESS)

    override suspend fun resolveStream(track: TrackItem, quality: SourceQualityPreset): SourceResult<StreamResolution> {
        val creds = configProvider.getActiveSubsonicCredentials()
            ?: return SourceResult.Failure(
                SourceError.Unavailable(SourceKind.SUBSONIC, "No active Subsonic server configured.")
            )
        val cleanId = track.sourceTrackId.ifBlank { track.id }.removePrefix("subsonic_")
        val extraParams = buildMap {
            put("id", cleanId)
            when (quality) {
                SourceQualityPreset.LOSSLESS, SourceQualityPreset.AUTO -> {
                    put("format", "raw")
                }
                else -> {
                    put("maxBitRate", quality.targetBitrateKbps.toString())
                    put("format", "mp3")
                }
            }
        }
        val streamUrl = buildAuthenticatedUrl(creds, "stream.view", extraParams)
            ?: return SourceResult.Failure(
                SourceError.Unavailable(SourceKind.SUBSONIC, "Invalid Subsonic server URL.")
            )
        return SourceResult.Success(
            StreamResolution(
                streamUrl = streamUrl,
                mimeType = if (quality == SourceQualityPreset.LOSSLESS) null else "audio/mpeg",
                bitrateKbps = quality.targetBitrateKbps.takeIf { it > 0 }
            )
        )
    }

    override suspend fun fetchSuggestions(query: String): SourceResult<List<String>> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return SourceResult.Success(emptyList())
        return when (val res = search(trimmed, SearchFilter.SONGS, limit = 6)) {
            is SourceResult.Success -> SourceResult.Success(
                res.data.tracks.flatMap { listOf(it.title, it.artist) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(8)
            )
            is SourceResult.Failure -> res
        }
    }

    override suspend fun fetchTrending(limit: Int): SourceResult<List<TrackItem>> {
        val creds = configProvider.getActiveSubsonicCredentials()
            ?: return SourceResult.Failure(
                SourceError.Unavailable(SourceKind.SUBSONIC, "Configure a Subsonic server first.")
            )
        val params = mapOf("size" to limit.coerceIn(1, 25).toString())
        return when (val res = executeView(creds, "getRandomSongs.view", params)) {
            is SourceResult.Success -> SourceResult.Success(
                res.data.randomSongs?.song.orEmpty().map { it.toTrackItem(creds, ::buildCoverArtUrl) }
            )
            is SourceResult.Failure -> res
        }
    }

    private suspend fun searchPlaylistsOnly(
        creds: SubsonicCredentials,
        query: String,
        limit: Int
    ): SourceResult<SourceSearchResult> = when (val res = executeView(creds, "getPlaylists.view")) {
        is SourceResult.Success -> {
            val matched = res.data.playlists?.playlist.orEmpty()
                .filter { it.name.contains(query, ignoreCase = true) }
                .take(limit)
                .map { it.toPlaylistItem(creds, ::buildCoverArtUrl) }
            SourceResult.Success(SourceSearchResult(playlists = matched))
        }
        is SourceResult.Failure -> res
    }

    private suspend fun executeView(
        creds: SubsonicCredentials,
        endpoint: String,
        params: Map<String, String> = emptyMap()
    ): SourceResult<SubsonicBody> = withContext(Dispatchers.IO) {
        val url = buildAuthenticatedUrl(creds, endpoint, params)
            ?: return@withContext SourceResult.Failure(
                SourceError.Unavailable(SourceKind.SUBSONIC, "Malformed Subsonic server URL.")
            )
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        try {
            httpClient.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> {
                        val body = response.body?.string().orEmpty()
                        val parsed = json.decodeFromString<SubsonicEnvelope>(body).subsonicResponse
                        if (parsed.status.equals("ok", ignoreCase = true)) {
                            SourceResult.Success(parsed)
                        } else {
                            val err = parsed.error
                            val msg = mapSubsonicErrorCode(err?.code ?: 0, err?.message.orEmpty())
                            SourceResult.Failure(SourceError.Unavailable(SourceKind.SUBSONIC, msg))
                        }
                    }
                    response.code == 401 || response.code == 403 -> SourceResult.Failure(
                        SourceError.Unavailable(
                            source = SourceKind.SUBSONIC,
                            message = "Subsonic authentication failed (HTTP ${response.code})."
                        )
                    )
                    else -> SourceResult.Failure(
                        SourceError.Unavailable(SourceKind.SUBSONIC, "Subsonic server returned HTTP ${response.code}.")
                    )
                }
            }
        } catch (ex: UnknownHostException) {
            SourceResult.Failure(
                SourceError.Network(
                    SourceKind.SUBSONIC,
                    "Subsonic server unreachable: ${ex.message ?: "offline"}",
                    isOffline = true
                )
            )
        } catch (ex: IOException) {
            SourceResult.Failure(
                SourceError.Network(
                    SourceKind.SUBSONIC,
                    "Connection to Subsonic failed: ${ex.message ?: "IO error"}",
                    isOffline = false
                )
            )
        } catch (ex: SerializationException) {
            SourceResult.Failure(
                SourceError.ParseError(SourceKind.SUBSONIC, "Unexpected Subsonic JSON: ${ex.message}")
            )
        }
    }

    private fun buildCoverArtUrl(creds: SubsonicCredentials, coverArtId: String?): String? {
        val id = coverArtId?.takeIf { it.isNotBlank() } ?: return null
        return buildAuthenticatedUrl(creds, "getCoverArt.view", mapOf("id" to id, "size" to "600"))
    }

    private fun buildAuthenticatedUrl(
        creds: SubsonicCredentials,
        endpoint: String,
        params: Map<String, String>
    ): String? {
        val cleanBase = creds.server.baseUrl.trim().trimEnd('/')
        val builder = "$cleanBase/rest/${endpoint.trimStart('/')}".toHttpUrlOrNull()?.newBuilder()
            ?: return null
        builder.addQueryParameter("u", creds.server.username)
        if (creds.server.useLegacyAuth) {
            val hex = creds.secretPassword.toByteArray(StandardCharsets.UTF_8)
                .joinToString("") { "%02x".format(it) }
            builder.addQueryParameter("p", "enc:$hex")
        } else {
            val salt = generateSalt()
            val token = md5Hex(creds.secretPassword + salt)
            builder.addQueryParameter("t", token)
            builder.addQueryParameter("s", salt)
        }
        builder.addQueryParameter("v", SUBSONIC_API_VERSION)
        builder.addQueryParameter("c", CLIENT_ID)
        builder.addQueryParameter("f", "json")
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private fun generateSalt(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val random = SecureRandom()
        return buildString(8) {
            repeat(8) { append(chars[random.nextInt(chars.length)]) }
        }
    }

    private fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun mapSubsonicErrorCode(code: Int, rawMessage: String): String = when (code) {
        40 -> "Wrong username or password on Subsonic server."
        50 -> "Subsonic account lacks permission for this action."
        70 -> "Requested media item was not found on Subsonic server."
        else -> rawMessage.ifBlank { "Subsonic server error (code $code)." }
    }

    companion object {
        private const val SUBSONIC_API_VERSION = "1.16.1"
        private const val CLIENT_ID = "Vynl"
        private const val USER_AGENT = "Vynl/1.0 (https://github.com/Vyxorix)"
    }
}

private fun SubsonicSongDto.toTrackItem(
    creds: SubsonicCredentials,
    coverBuilder: (SubsonicCredentials, String?) -> String?
): TrackItem {
    val codec = suffix?.uppercase() ?: "STREAM"
    val rate = bitRate?.let { " · ${it}kbps" }.orEmpty()
    return TrackItem(
        id = "subsonic_$id",
        title = title.ifBlank { "Untitled Track" },
        artist = artist.ifBlank { "Unknown Artist" },
        album = album.ifBlank { creds.server.displayName },
        durationSeconds = duration.coerceAtLeast(0),
        source = SourceKind.SUBSONIC,
        qualityBadge = "$codec$rate",
        artwork = ArtworkKey.COBALT_SLEEVE,
        artworkUrl = coverBuilder(creds, coverArt),
        sourceTrackId = id,
        genre = genre,
        licenseNote = "${creds.server.displayName} (Self-hosted)"
    )
}

private fun SubsonicAlbumDto.toAlbumItem(
    creds: SubsonicCredentials,
    coverBuilder: (SubsonicCredentials, String?) -> String?
): AlbumItem = AlbumItem(
    id = "subsonic_album_$id",
    title = name,
    artist = artist.ifBlank { "Unknown Artist" },
    year = year ?: 2025,
    trackCount = songCount.coerceAtLeast(1),
    source = SourceKind.SUBSONIC,
    artwork = ArtworkKey.COBALT_SLEEVE,
    artworkUrl = coverBuilder(creds, coverArt)
)

private fun SubsonicArtistDto.toArtistItem(
    creds: SubsonicCredentials,
    coverBuilder: (SubsonicCredentials, String?) -> String?
): ArtistItem = ArtistItem(
    id = "subsonic_artist_$id",
    name = name,
    genre = "$albumCount albums · ${creds.server.displayName}",
    source = SourceKind.SUBSONIC,
    artwork = ArtworkKey.COBALT_SLEEVE,
    artworkUrl = coverBuilder(creds, coverArt)
)

private fun SubsonicPlaylistDto.toPlaylistItem(
    creds: SubsonicCredentials,
    coverBuilder: (SubsonicCredentials, String?) -> String?
): PlaylistItem = PlaylistItem(
    id = "subsonic_playlist_$id",
    title = name,
    subtitle = owner?.let { "By $it · $songCount tracks" } ?: "$songCount tracks",
    trackCount = songCount,
    artwork = ArtworkKey.COBALT_SLEEVE,
    artworkUrl = coverBuilder(creds, coverArt),
    source = SourceKind.SUBSONIC
)
