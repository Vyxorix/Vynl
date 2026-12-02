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
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.TrackItem

data class SourceCapabilities(
    val supportsSearch: Boolean = true,
    val supportsTrackLookup: Boolean = true,
    val supportsStreamResolution: Boolean = true,
    val supportsSuggestions: Boolean = true,
    val supportsTrending: Boolean = true,
    val supportsAlbums: Boolean = true,
    val supportsArtists: Boolean = true,
    val supportsPlaylists: Boolean = true,
    val supportsDownloads: Boolean = true,
    val supportsQualitySelection: Boolean = true
)

data class SourceHealth(
    val source: SourceKind,
    val isReachable: Boolean,
    val latencyMs: Long,
    val activeEndpoint: String?,
    val message: String,
    val checkedAtEpochMs: Long = System.currentTimeMillis()
)

data class StreamResolution(
    val streamUrl: String,
    val mimeType: String? = null,
    val bitrateKbps: Int? = null,
    val headers: Map<String, String> = emptyMap(),
    val expiresAtEpochMs: Long? = null
)

data class SourceSearchResult(
    val tracks: List<TrackItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val playlists: List<PlaylistItem> = emptyList(),
    val errors: List<SourceError> = emptyList()
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && albums.isEmpty() && artists.isEmpty() && playlists.isEmpty()
}

sealed interface SourceError {
    val source: SourceKind
    val message: String

    data class Network(override val source: SourceKind, override val message: String, val isOffline: Boolean = false) :
        SourceError

    data class RateLimited(
        override val source: SourceKind,
        override val message: String,
        val retryAfterSeconds: Long? = null
    ) : SourceError

    data class NotFound(override val source: SourceKind, override val message: String) : SourceError

    data class Unavailable(override val source: SourceKind, override val message: String) : SourceError

    data class ParseError(override val source: SourceKind, override val message: String) : SourceError
}

sealed interface SourceResult<out T> {
    data class Success<T>(val data: T) : SourceResult<T>
    data class Failure(val error: SourceError) : SourceResult<Nothing>
}

interface MusicSource {
    val kind: SourceKind
    val capabilities: SourceCapabilities

    suspend fun healthCheck(): SourceHealth

    suspend fun search(
        query: String,
        filter: SearchFilter = SearchFilter.ALL,
        limit: Int = 20
    ): SourceResult<SourceSearchResult>

    suspend fun lookupTrack(trackId: String): SourceResult<TrackItem>

    suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution>

    suspend fun resolveStream(track: TrackItem, quality: SourceQualityPreset): SourceResult<StreamResolution> =
        resolveStream(track)

    suspend fun fetchSuggestions(query: String): SourceResult<List<String>>

    suspend fun fetchTrending(limit: Int = 12): SourceResult<List<TrackItem>>
}

interface RefreshableMusicSource : MusicSource {
    suspend fun refreshResolver(): SourceResult<String>
}
