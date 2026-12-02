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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AudiusGatewayHostsResponse(val data: List<String> = emptyList())

@Serializable
internal data class AudiusTracksResponse(val data: List<AudiusTrackDto> = emptyList())

@Serializable
internal data class AudiusTrackLookupResponse(val data: AudiusTrackDto? = null)

@Serializable
internal data class AudiusUsersResponse(val data: List<AudiusUserDto> = emptyList())

@Serializable
internal data class AudiusPlaylistsResponse(val data: List<AudiusPlaylistDto> = emptyList())

@Serializable
internal data class AudiusArtworkDto(
    @SerialName("150x150") val small: String? = null,
    @SerialName("480x480") val medium: String? = null,
    @SerialName("1000x1000") val large: String? = null
) {
    fun bestUrl(): String? = medium ?: large ?: small
}

@Serializable
internal data class AudiusUserDto(
    val id: String = "",
    val name: String = "",
    val handle: String = "",
    val location: String? = null,
    @SerialName("profile_picture") val profilePicture: AudiusArtworkDto? = null,
    @SerialName("track_count") val trackCount: Int = 0
)

@Serializable
internal data class AudiusTrackDto(
    val id: String = "",
    val title: String = "",
    val duration: Int = 0,
    val genre: String? = null,
    val mood: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("is_streamable") val isStreamable: Boolean = true,
    val artwork: AudiusArtworkDto? = null,
    val user: AudiusUserDto? = null
)

@Serializable
internal data class AudiusPlaylistDto(
    val id: String = "",
    @SerialName("playlist_name") val playlistName: String = "",
    val description: String? = null,
    @SerialName("is_album") val isAlbum: Boolean = false,
    @SerialName("release_date") val releaseDate: String? = null,
    val artwork: AudiusArtworkDto? = null,
    val user: AudiusUserDto? = null,
    @SerialName("playlist_contents") val contents: List<AudiusPlaylistEntryDto> = emptyList(),
    @SerialName("total_play_count") val totalPlayCount: Long = 0L
)

@Serializable
internal data class AudiusPlaylistEntryDto(@SerialName("track_id") val trackId: String = "")
