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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

@Serializable
internal data class JamendoHeadersDto(
    val status: String = "",
    val code: Int = 0,
    @SerialName("error_message") val errorMessage: String = "",
    @SerialName("results_count") val resultsCount: Int = 0
)

@Serializable
internal data class JamendoTracksResponse(
    val headers: JamendoHeadersDto = JamendoHeadersDto(),
    val results: List<JamendoTrackDto> = emptyList()
)

@Serializable
internal data class JamendoTrackDto(
    val id: String = "",
    val name: String = "",
    val duration: Int = 0,
    @SerialName("artist_name") val artistName: String = "",
    @SerialName("album_name") val albumName: String = "",
    @SerialName("releasedate") val releaseDate: String = "",
    val audio: String = "",
    @SerialName("audiodownload") val audioDownload: String = "",
    @SerialName("image") val image: String = "",
    @SerialName("album_image") val albumImage: String = "",
    @SerialName("license_ccurl") val licenseCcUrl: String = "",
    val musicinfo: JamendoMusicInfoDto? = null
)

@Serializable
internal data class JamendoMusicInfoDto(val tags: JamendoTagsDto? = null)

@Serializable
internal data class JamendoTagsDto(val genres: JsonElement? = null) {
    fun firstGenre(): String? = when (val elem = genres) {
        is JsonPrimitive -> elem.contentOrNull?.takeIf { it.isNotBlank() }
        null -> null
        else -> runCatching {
            elem.jsonArray.firstOrNull()?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}

@Serializable
internal data class JamendoAlbumsResponse(
    val headers: JamendoHeadersDto = JamendoHeadersDto(),
    val results: List<JamendoAlbumDto> = emptyList()
)

@Serializable
internal data class JamendoAlbumDto(
    val id: String = "",
    val name: String = "",
    @SerialName("artist_name") val artistName: String = "",
    @SerialName("releasedate") val releaseDate: String = "",
    val image: String = ""
)

@Serializable
internal data class JamendoArtistsResponse(
    val headers: JamendoHeadersDto = JamendoHeadersDto(),
    val results: List<JamendoArtistDto> = emptyList()
)

@Serializable
internal data class JamendoArtistDto(val id: String = "", val name: String = "", val image: String = "")

@Serializable
internal data class JamendoPlaylistsResponse(
    val headers: JamendoHeadersDto = JamendoHeadersDto(),
    val results: List<JamendoPlaylistDto> = emptyList()
)

@Serializable
internal data class JamendoPlaylistDto(
    val id: String = "",
    val name: String = "",
    @SerialName("user_name") val userName: String = ""
)
