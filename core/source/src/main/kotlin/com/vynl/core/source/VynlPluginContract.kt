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

import kotlinx.serialization.Serializable

object VynlPluginContract {
    const val ACTION_PLUGIN_PROVIDER = "com.vynl.source.PLUGIN"
    const val YOUTUBE_PLUGIN_PACKAGE = "com.vynl.plugin.youtube"
    const val YOUTUBE_PLUGIN_AUTHORITY = "com.vynl.plugin.youtube.provider"

    const val META_SOURCE_KIND = "vynl.plugin.source_kind"
    const val META_DISPLAY_NAME = "vynl.plugin.display_name"
    const val META_STREAMING_ONLY = "vynl.plugin.streaming_only"

    const val METHOD_PING = "ping"
    const val METHOD_SEARCH = "search"
    const val METHOD_LOOKUP_TRACK = "lookup_track"
    const val METHOD_RESOLVE_STREAM = "resolve_stream"
    const val METHOD_FETCH_SUGGESTIONS = "fetch_suggestions"
    const val METHOD_FETCH_TRENDING = "fetch_trending"
    const val METHOD_REFRESH_RESOLVER = "refresh_resolver"

    const val KEY_PAYLOAD_JSON = "payload_json"
    const val KEY_QUERY = "query"
    const val KEY_FILTER = "filter"
    const val KEY_LIMIT = "limit"
    const val KEY_TRACK_ID = "track_id"
    const val KEY_QUALITY = "quality"
}

@Serializable
data class PluginTrackPayload(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val qualityBadge: String,
    val artworkUrl: String? = null,
    val sourceTrackId: String = id,
    val genre: String? = null,
    val licenseNote: String? = null
)

@Serializable
data class PluginAlbumPayload(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int = 2026,
    val trackCount: Int = 1,
    val artworkUrl: String? = null
)

@Serializable
data class PluginArtistPayload(val id: String, val name: String, val genre: String = "", val artworkUrl: String? = null)

@Serializable
data class PluginPlaylistPayload(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val trackCount: Int = 0,
    val artworkUrl: String? = null
)

@Serializable
data class PluginErrorPayload(
    val kind: String = "UNAVAILABLE",
    val message: String,
    val retryAfterSeconds: Long? = null
)

@Serializable
data class PluginSearchResponsePayload(
    val tracks: List<PluginTrackPayload> = emptyList(),
    val albums: List<PluginAlbumPayload> = emptyList(),
    val artists: List<PluginArtistPayload> = emptyList(),
    val playlists: List<PluginPlaylistPayload> = emptyList(),
    val error: PluginErrorPayload? = null
)

@Serializable
data class PluginHealthResponsePayload(
    val ok: Boolean,
    val latencyMs: Long = 0L,
    val activeEndpoint: String? = null,
    val message: String,
    val versionName: String = "1.0.0",
    val streamingOnly: Boolean = true,
    val activeClientProfile: String? = null
)

@Serializable
data class PluginStreamResponsePayload(
    val streamUrl: String? = null,
    val mimeType: String? = null,
    val bitrateKbps: Int? = null,
    val headers: Map<String, String> = emptyMap(),
    val expiresAtEpochMs: Long? = null,
    val error: PluginErrorPayload? = null
)

@Serializable
data class PluginTrackLookupPayload(val track: PluginTrackPayload? = null, val error: PluginErrorPayload? = null)

@Serializable
data class PluginTracksListPayload(
    val tracks: List<PluginTrackPayload> = emptyList(),
    val error: PluginErrorPayload? = null
)

@Serializable
data class PluginSuggestionsPayload(val suggestions: List<String> = emptyList(), val error: PluginErrorPayload? = null)

@Serializable
data class PluginRefreshResponsePayload(val ok: Boolean, val activeClientProfile: String? = null, val message: String)
