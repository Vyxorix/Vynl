/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface VynlRoute {
    @Serializable
    data object Home : VynlRoute

    @Serializable
    data object Search : VynlRoute

    @Serializable
    data object Discover : VynlRoute

    @Serializable
    data object Library : VynlRoute

    @Serializable
    data object ProfileHub : VynlRoute

    @Serializable
    data object Sources : VynlRoute

    @Serializable
    data object DesignGallery : VynlRoute

    @Serializable
    data class PlaylistDetail(val playlistId: String) : VynlRoute

    @Serializable
    data class AutoPlaylistDetail(val kindName: String) : VynlRoute

    @Serializable
    data class AlbumDetail(
        val albumId: String,
        val title: String,
        val artist: String,
        val sourceName: String,
        val year: Int = 2026,
        val artworkUrl: String? = null
    ) : VynlRoute

    @Serializable
    data class ArtistDetail(
        val artistId: String,
        val name: String,
        val genre: String,
        val sourceName: String,
        val artworkUrl: String? = null
    ) : VynlRoute

    @Serializable
    data class CreateEditPlaylist(val playlistId: String? = null) : VynlRoute

    @Serializable
    data class SmartPlaylistBuilder(val playlistId: String? = null) : VynlRoute

    @Serializable
    data object LibraryScanner : VynlRoute

    @Serializable
    data class BatchTagEditor(val trackIdsCsv: String) : VynlRoute

    @Serializable
    data object ListeningHistory : VynlRoute
}
