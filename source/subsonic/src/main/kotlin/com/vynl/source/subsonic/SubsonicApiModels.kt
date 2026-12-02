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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class SubsonicEnvelope(
    @SerialName("subsonic-response") val subsonicResponse: SubsonicBody = SubsonicBody()
)

@Serializable
internal data class SubsonicBody(
    val status: String = "",
    val version: String = "",
    val type: String? = null,
    val serverVersion: String? = null,
    val error: SubsonicErrorDto? = null,
    val searchResult3: SubsonicSearchResult3Dto? = null,
    val song: SubsonicSongDto? = null,
    val randomSongs: SubsonicSongsWrapperDto? = null,
    val playlists: SubsonicPlaylistsWrapperDto? = null
)

@Serializable
internal data class SubsonicErrorDto(val code: Int = 0, val message: String = "")

@Serializable
internal data class SubsonicSearchResult3Dto(
    val artist: List<SubsonicArtistDto> = emptyList(),
    val album: List<SubsonicAlbumDto> = emptyList(),
    val song: List<SubsonicSongDto> = emptyList()
)

@Serializable
internal data class SubsonicSongsWrapperDto(val song: List<SubsonicSongDto> = emptyList())

@Serializable
internal data class SubsonicPlaylistsWrapperDto(val playlist: List<SubsonicPlaylistDto> = emptyList())

@Serializable
internal data class SubsonicSongDto(
    val id: String = "",
    val title: String = "",
    val album: String = "",
    val artist: String = "",
    val duration: Int = 0,
    val bitRate: Int? = null,
    val suffix: String? = null,
    val contentType: String? = null,
    val coverArt: String? = null,
    val genre: String? = null,
    val year: Int? = null
)

@Serializable
internal data class SubsonicAlbumDto(
    val id: String = "",
    val name: String = "",
    val artist: String = "",
    val year: Int? = null,
    val songCount: Int = 1,
    val coverArt: String? = null
)

@Serializable
internal data class SubsonicArtistDto(
    val id: String = "",
    val name: String = "",
    val albumCount: Int = 0,
    val coverArt: String? = null
)

@Serializable
internal data class SubsonicPlaylistDto(
    val id: String = "",
    val name: String = "",
    val owner: String? = null,
    val songCount: Int = 0,
    val coverArt: String? = null
)
