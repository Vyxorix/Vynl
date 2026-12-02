/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.audius

import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import com.vynl.core.source.MusicSource
import com.vynl.core.source.SourceCapabilities
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceHealth
import com.vynl.core.source.SourceResult
import com.vynl.core.source.SourceSearchResult
import com.vynl.core.source.StreamResolution
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

@Singleton
class AudiusMusicSource internal constructor(private val client: AudiusDiscoveryClient, private val json: Json) :
    MusicSource {

    @Inject
    constructor(httpClient: OkHttpClient, json: Json) : this(
        client = AudiusDiscoveryClient(httpClient = httpClient, json = json),
        json = json
    )

    override val kind: SourceKind = SourceKind.AUDIUS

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
        val startMs = System.currentTimeMillis()
        val host = client.activeHost()
        val probe = client.getJson("/v1/tracks/trending", mapOf("limit" to "1")) { body ->
            json.decodeFromString<AudiusTracksResponse>(body)
        }
        val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        return when (probe) {
            is SourceResult.Success -> SourceHealth(
                source = SourceKind.AUDIUS,
                isReachable = true,
                latencyMs = latency,
                activeEndpoint = host,
                message = "Connected to Audius Discovery (${latency}ms)"
            )
            is SourceResult.Failure -> SourceHealth(
                source = SourceKind.AUDIUS,
                isReachable = false,
                latencyMs = latency,
                activeEndpoint = host,
                message = probe.error.message
            )
        }
    }

    override suspend fun search(query: String, filter: SearchFilter, limit: Int): SourceResult<SourceSearchResult> =
        coroutineScope {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                return@coroutineScope SourceResult.Success(SourceSearchResult())
            }
            val safeLimit = limit.coerceIn(1, 50)
            val tracksDeferred = if (filter.includesTracks()) {
                async { searchTracks(trimmed, safeLimit) }
            } else {
                null
            }
            val artistsDeferred = if (filter.includesArtists()) {
                async { searchArtists(trimmed, safeLimit.coerceAtMost(12)) }
            } else {
                null
            }
            val collectionsDeferred = if (filter.includesCollections()) {
                async { searchCollections(trimmed, safeLimit.coerceAtMost(12)) }
            } else {
                null
            }

            val errors = mutableListOf<SourceError>()
            val tracks = tracksDeferred?.await().unwrapOrRecordError(emptyList(), errors)
            val artists = artistsDeferred?.await().unwrapOrRecordError(emptyList(), errors)
            val (albums, playlists) = collectionsDeferred?.await()
                .unwrapOrRecordError(emptyList<AlbumItem>() to emptyList(), errors)

            val combined = SourceSearchResult(
                tracks = tracks,
                albums = albums,
                artists = artists,
                playlists = playlists,
                errors = errors
            )
            if (combined.hasNoMatches() && errors.isNotEmpty()) {
                SourceResult.Failure(errors.first())
            } else {
                SourceResult.Success(combined)
            }
        }

    override suspend fun lookupTrack(trackId: String): SourceResult<TrackItem> {
        val result = client.getJson("/v1/tracks/$trackId") { body ->
            json.decodeFromString<AudiusTrackLookupResponse>(body)
        }
        return when (result) {
            is SourceResult.Success -> {
                val dto = result.data.data
                if (dto == null || dto.id.isBlank()) {
                    SourceResult.Failure(SourceError.NotFound(SourceKind.AUDIUS, "Track $trackId not found."))
                } else {
                    SourceResult.Success(dto.toTrackItem())
                }
            }
            is SourceResult.Failure -> result
        }
    }

    override suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution> {
        val remoteId = track.sourceTrackId.ifBlank { track.id }
        return when (val resolved = client.resolveStreamUrl(remoteId)) {
            is SourceResult.Success -> SourceResult.Success(
                StreamResolution(
                    streamUrl = resolved.data,
                    mimeType = "audio/mpeg",
                    bitrateKbps = 320
                )
            )
            is SourceResult.Failure -> resolved
        }
    }

    override suspend fun fetchSuggestions(query: String): SourceResult<List<String>> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return SourceResult.Success(emptyList())
        return when (val tracks = searchTracks(trimmed, limit = 6)) {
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
        val safeLimit = limit.coerceIn(1, 30)
        return client.getJson("/v1/tracks/trending", mapOf("limit" to safeLimit.toString())) { body ->
            json.decodeFromString<AudiusTracksResponse>(body)
                .data
                .filter { it.id.isNotBlank() && it.isStreamable }
                .map { it.toTrackItem() }
        }
    }

    private suspend fun searchTracks(query: String, limit: Int): SourceResult<List<TrackItem>> = client.getJson(
        path = "/v1/tracks/search",
        queryParams = mapOf("query" to query, "limit" to limit.toString())
    ) { body ->
        json.decodeFromString<AudiusTracksResponse>(body)
            .data
            .filter { it.id.isNotBlank() && it.isStreamable }
            .map { it.toTrackItem() }
    }

    private suspend fun searchArtists(query: String, limit: Int): SourceResult<List<ArtistItem>> = client.getJson(
        path = "/v1/users/search",
        queryParams = mapOf("query" to query, "limit" to limit.toString())
    ) { body ->
        json.decodeFromString<AudiusUsersResponse>(body)
            .data
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
            .map { it.toArtistItem() }
    }

    private suspend fun searchCollections(
        query: String,
        limit: Int
    ): SourceResult<Pair<List<AlbumItem>, List<PlaylistItem>>> = client.getJson(
        path = "/v1/playlists/search",
        queryParams = mapOf("query" to query, "limit" to limit.toString())
    ) { body ->
        val items = json.decodeFromString<AudiusPlaylistsResponse>(body)
            .data
            .filter { it.id.isNotBlank() && it.playlistName.isNotBlank() }
        val albums = items.filter { it.isAlbum }.map { it.toAlbumItem() }
        val playlists = items.filterNot { it.isAlbum }.map { it.toPlaylistItem() }
        albums to playlists
    }
}

private fun AudiusTrackDto.toTrackItem(): TrackItem {
    val artistName = user?.name?.takeIf { it.isNotBlank() } ?: "Independent Artist"
    val fallbackArt = fallbackArtworkForId(id)
    val yearNote = releaseDate?.take(4)?.let { " · $it" }.orEmpty()
    return TrackItem(
        id = "audius_$id",
        title = title.ifBlank { "Untitled Track" },
        artist = artistName,
        album = genre?.takeIf { it.isNotBlank() } ?: "Audius Single",
        durationSeconds = duration.coerceAtLeast(0),
        source = SourceKind.AUDIUS,
        qualityBadge = "320 kbps",
        artwork = fallbackArt,
        artworkUrl = artwork?.bestUrl(),
        sourceTrackId = id,
        genre = genre,
        licenseNote = "Audius Open Stream$yearNote"
    )
}

private fun AudiusUserDto.toArtistItem(): ArtistItem = ArtistItem(
    id = "audius_user_$id",
    name = name,
    genre = location?.takeIf { it.isNotBlank() } ?: "$trackCount tracks on Audius",
    source = SourceKind.AUDIUS,
    artwork = fallbackArtworkForId(id),
    artworkUrl = profilePicture?.bestUrl()
)

private fun AudiusPlaylistDto.toAlbumItem(): AlbumItem = AlbumItem(
    id = "audius_album_$id",
    title = playlistName,
    artist = user?.name?.takeIf { it.isNotBlank() } ?: "Audius Artist",
    year = releaseDate?.take(4)?.toIntOrNull() ?: 2026,
    trackCount = contents.size.coerceAtLeast(1),
    source = SourceKind.AUDIUS,
    artwork = fallbackArtworkForId(id),
    artworkUrl = artwork?.bestUrl()
)

private fun AudiusPlaylistDto.toPlaylistItem(): PlaylistItem = PlaylistItem(
    id = "audius_playlist_$id",
    title = playlistName,
    subtitle = user?.name?.let { "By $it · ${contents.size} tracks" } ?: "${contents.size} tracks",
    trackCount = contents.size,
    artwork = fallbackArtworkForId(id),
    artworkUrl = artwork?.bestUrl(),
    source = SourceKind.AUDIUS
)

private fun fallbackArtworkForId(id: String): ArtworkKey {
    val keys = listOf(ArtworkKey.AMBER_SLEEVE, ArtworkKey.CRIMSON_SLEEVE, ArtworkKey.COBALT_SLEEVE)
    return keys[(id.hashCode().ushr(1)) % keys.size]
}

private fun SearchFilter.includesTracks(): Boolean = this == SearchFilter.ALL || this == SearchFilter.SONGS

private fun SearchFilter.includesArtists(): Boolean = this == SearchFilter.ALL || this == SearchFilter.ARTISTS

private fun SearchFilter.includesCollections(): Boolean =
    this == SearchFilter.ALL || this == SearchFilter.ALBUMS || this == SearchFilter.PLAYLISTS

private fun <T> SourceResult<T>?.unwrapOrRecordError(defaultValue: T, errors: MutableList<SourceError>): T =
    when (this) {
        is SourceResult.Success -> data
        is SourceResult.Failure -> {
            errors.add(error)
            defaultValue
        }
        null -> defaultValue
    }

private fun SourceSearchResult.hasNoMatches(): Boolean =
    tracks.isEmpty() && artists.isEmpty() && albums.isEmpty() && playlists.isEmpty()
