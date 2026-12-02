/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.showcase

import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.GenreCardItem
import com.vynl.core.model.MixCardItem
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem

object VynlShowcaseCatalog {
    val tracks: List<TrackItem> = listOf(
        TrackItem(
            id = "trk_01",
            title = "Amber Needle Nocturne",
            artist = "Kaito Takahashi",
            album = "Tape Echoes Vol. II",
            durationSeconds = 262,
            source = SourceKind.SUBSONIC,
            qualityBadge = "FLAC 24-bit",
            artwork = ArtworkKey.AMBER_SLEEVE,
            isLiked = true,
            isDownloaded = true,
            licenseNote = "Personal Navidrome Server"
        ),
        TrackItem(
            id = "trk_02",
            title = "Velvet Subharmonic",
            artist = "Nadia Okafor",
            album = "Red Pressing",
            durationSeconds = 214,
            source = SourceKind.AUDIUS,
            qualityBadge = "320 kbps",
            artwork = ArtworkKey.CRIMSON_SLEEVE,
            isLiked = true,
            isDownloaded = false,
            licenseNote = "Audius Open Stream"
        ),
        TrackItem(
            id = "trk_03",
            title = "Modular Horizon 04",
            artist = "Soren Lindqvist",
            album = "Cold Patch",
            durationSeconds = 308,
            source = SourceKind.JAMENDO,
            qualityBadge = "CC BY-SA",
            artwork = ArtworkKey.COBALT_SLEEVE,
            isLiked = false,
            isDownloaded = true,
            licenseNote = "Jamendo CC BY-SA 4.0"
        ),
        TrackItem(
            id = "trk_04",
            title = "78 RPM Archive Reel",
            artist = "Clara Vance Quartet",
            album = "Preservation Sessions",
            durationSeconds = 195,
            source = SourceKind.INTERNET_ARCHIVE,
            qualityBadge = "24-bit WAV",
            artwork = ArtworkKey.AMBER_SLEEVE,
            isLiked = false,
            isDownloaded = false,
            licenseNote = "Internet Archive Public Domain"
        ),
        TrackItem(
            id = "trk_05",
            title = "Midnight Cartridge",
            artist = "Elena Rostova",
            album = "Analog Floor",
            durationSeconds = 247,
            source = SourceKind.LOCAL,
            qualityBadge = "FLAC 16-bit",
            artwork = ArtworkKey.CRIMSON_SLEEVE,
            isLiked = true,
            isDownloaded = true,
            licenseNote = "Local Device Storage"
        ),
        TrackItem(
            id = "trk_06",
            title = "Signal Path Drift",
            artist = "Kaito Takahashi",
            album = "Tape Echoes Vol. II",
            durationSeconds = 188,
            source = SourceKind.YOUTUBE,
            qualityBadge = "Opus 160",
            artwork = ArtworkKey.COBALT_SLEEVE,
            isLiked = false,
            isDownloaded = false,
            licenseNote = "Extracted Audio Stream"
        )
    )

    val albums: List<AlbumItem> = listOf(
        AlbumItem(
            id = "alb_01",
            title = "Tape Echoes Vol. II",
            artist = "Kaito Takahashi",
            year = 2025,
            trackCount = 11,
            source = SourceKind.SUBSONIC,
            artwork = ArtworkKey.AMBER_SLEEVE
        ),
        AlbumItem(
            id = "alb_02",
            title = "Red Pressing",
            artist = "Nadia Okafor",
            year = 2024,
            trackCount = 9,
            source = SourceKind.AUDIUS,
            artwork = ArtworkKey.CRIMSON_SLEEVE
        ),
        AlbumItem(
            id = "alb_03",
            title = "Cold Patch",
            artist = "Soren Lindqvist",
            year = 2026,
            trackCount = 14,
            source = SourceKind.JAMENDO,
            artwork = ArtworkKey.COBALT_SLEEVE
        ),
        AlbumItem(
            id = "alb_04",
            title = "Preservation Sessions",
            artist = "Clara Vance Quartet",
            year = 2023,
            trackCount = 8,
            source = SourceKind.INTERNET_ARCHIVE,
            artwork = ArtworkKey.AMBER_SLEEVE
        )
    )

    val artists: List<ArtistItem> = listOf(
        ArtistItem("art_01", "Kaito Takahashi", "Ambient Dub", SourceKind.SUBSONIC, ArtworkKey.AMBER_SLEEVE),
        ArtistItem("art_02", "Nadia Okafor", "Nu-Jazz", SourceKind.AUDIUS, ArtworkKey.CRIMSON_SLEEVE),
        ArtistItem("art_03", "Soren Lindqvist", "Modular Synth", SourceKind.JAMENDO, ArtworkKey.COBALT_SLEEVE),
        ArtistItem("art_04", "Elena Rostova", "Deep House", SourceKind.LOCAL, ArtworkKey.CRIMSON_SLEEVE)
    )

    val playlists: List<PlaylistItem> = listOf(
        PlaylistItem(
            id = "ply_01",
            title = "Late Night Turntable",
            subtitle = "Curated sleeve rotation · 24 tracks",
            trackCount = 24,
            folderName = "Evening",
            artwork = ArtworkKey.AMBER_SLEEVE
        ),
        PlaylistItem(
            id = "ply_02",
            title = "Subsonic Lossless",
            subtitle = "24-bit home server archive · 42 tracks",
            trackCount = 42,
            folderName = "Hi-Res",
            artwork = ArtworkKey.COBALT_SLEEVE
        ),
        PlaylistItem(
            id = "ply_03",
            title = "Wax & Tape Cuts",
            subtitle = "Independent CC pressings · 18 tracks",
            trackCount = 18,
            folderName = "Independent",
            artwork = ArtworkKey.CRIMSON_SLEEVE
        ),
        PlaylistItem(
            id = "ply_04",
            title = "Offline Flight Crate",
            subtitle = "Downloaded FLAC & Opus · 31 tracks",
            trackCount = 31,
            folderName = null,
            artwork = ArtworkKey.AMBER_SLEEVE
        )
    )

    val mixes: List<MixCardItem> = listOf(
        MixCardItem(
            id = "mix_01",
            title = "Discover Weekly",
            subtitle = "Fresh open-source pressings tailored locally",
            tag = "PERSONAL MIX",
            artwork = ArtworkKey.AMBER_SLEEVE,
            isPersonalized = true
        ),
        MixCardItem(
            id = "mix_02",
            title = "Midnight Analog",
            subtitle = "Warm tape saturation & downtempo vinyl",
            tag = "MADE FOR YOU",
            artwork = ArtworkKey.CRIMSON_SLEEVE,
            isPersonalized = true
        ),
        MixCardItem(
            id = "mix_03",
            title = "Modular Pulse",
            subtitle = "Eurorack patches from Jamendo & Audius",
            tag = "MIX",
            artwork = ArtworkKey.COBALT_SLEEVE,
            isPersonalized = true
        )
    )

    val genres: List<GenreCardItem> = listOf(
        GenreCardItem("gen_01", "Ambient & Drone", "1,420 releases", 0xFFE5A93C),
        GenreCardItem("gen_02", "Nu-Jazz & Soul", "890 releases", 0xFFE63946),
        GenreCardItem("gen_03", "Modular Electronic", "2,110 releases", 0xFF4F8EF7),
        GenreCardItem("gen_04", "Archival Folk", "640 releases", 0xFF10B981),
        GenreCardItem("gen_05", "Post-Rock", "775 releases", 0xFFD97757),
        GenreCardItem("gen_06", "Classical Vinyl", "1,180 releases", 0xFF818CF8)
    )

    val moods: List<String> = listOf(
        "Late Night",
        "Deep Focus",
        "Warm Analog",
        "Rainy Morning",
        "Studio Session",
        "Weekend Crate"
    )

    val recentSearches: List<String> = listOf(
        "Kaito Takahashi",
        "24-bit FLAC Subsonic",
        "CC BY-SA Ambient",
        "Modular Horizon"
    )
}
