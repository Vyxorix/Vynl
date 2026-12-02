/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SmartRuleField(val label: String, val isNumeric: Boolean = false, val isBoolean: Boolean = false) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    GENRE("Genre"),
    SOURCE("Source"),
    DURATION_SECONDS("Duration (sec)", isNumeric = true),
    PLAY_COUNT("Play count", isNumeric = true),
    LIKED_ONLY("Liked track", isBoolean = true),
    DOWNLOADED_ONLY("Downloaded offline", isBoolean = true)
}

@Serializable
enum class SmartRuleOperator(val label: String) {
    CONTAINS("contains"),
    EQUALS("equals"),
    GREATER_THAN("at least"),
    LESS_THAN("at most"),
    IS_TRUE("is true")
}

@Serializable
data class SmartPlaylistRule(
    val id: String,
    val field: SmartRuleField,
    val operator: SmartRuleOperator,
    val value: String = ""
)

@Serializable
data class SmartPlaylistRuleSet(
    val matchAll: Boolean = true,
    val limit: Int? = 50,
    val sortBy: LibrarySort = LibrarySort.RECENTLY_ADDED,
    val rules: List<SmartPlaylistRule> = emptyList()
)

enum class AutoPlaylistKind(val id: String, val title: String, val subtitle: String, val artwork: ArtworkKey) {
    RECENTLY_PLAYED(
        id = "auto_recently_played",
        title = "Recently Played",
        subtitle = "Most recent rotations across all sources",
        artwork = ArtworkKey.AMBER_SLEEVE
    ),
    ON_REPEAT(
        id = "auto_on_repeat",
        title = "On Repeat",
        subtitle = "Most-spun tracks from your local ledger",
        artwork = ArtworkKey.CRIMSON_SLEEVE
    ),
    FORGOTTEN_FAVORITES(
        id = "auto_forgotten_favorites",
        title = "Forgotten Favorites",
        subtitle = "Liked cuts waiting for another spin",
        artwork = ArtworkKey.COBALT_SLEEVE
    )
}

data class LibraryPlaylist(
    val id: String,
    val title: String,
    val description: String = "",
    val folderName: String? = null,
    val coverImageUri: String? = null,
    val collageArtworkKeys: List<ArtworkKey> = emptyList(),
    val collageArtworkUrls: List<String?> = emptyList(),
    val isPinnedToHome: Boolean = false,
    val isSmartPlaylist: Boolean = false,
    val smartRuleSet: SmartPlaylistRuleSet? = null,
    val customOrderIndex: Int = 0,
    val trackCount: Int = 0,
    val totalDurationSeconds: Int = 0,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
    val lastPlayedAtEpochMs: Long? = null
) {
    fun toPlaylistItem(): PlaylistItem {
        val summarySubtitle = when {
            isSmartPlaylist -> "Smart · $trackCount tracks"
            description.isNotBlank() -> "$description · $trackCount tracks"
            else -> "$trackCount tracks"
        }
        return PlaylistItem(
            id = id,
            title = title,
            subtitle = summarySubtitle,
            trackCount = trackCount,
            folderName = folderName,
            artwork = collageArtworkKeys.firstOrNull() ?: ArtworkKey.AMBER_SLEEVE,
            artworkUrl = coverImageUri ?: collageArtworkUrls.firstOrNull { !it.isNullOrBlank() }
        )
    }
}

data class LibraryTrackEntry(
    val track: TrackItem,
    val addedAtEpochMs: Long = 0L,
    val lastPlayedAtEpochMs: Long? = null,
    val playCount: Int = 0,
    val isLiked: Boolean = track.isLiked,
    val isDownloaded: Boolean = track.isDownloaded,
    val customOrderIndex: Int = 0,
    val folderPath: String? = null
)

data class SavedAlbumEntry(
    val album: AlbumItem,
    val savedAtEpochMs: Long = 0L,
    val lastPlayedAtEpochMs: Long? = null,
    val customOrderIndex: Int = 0
)

data class FollowedArtistEntry(
    val artist: ArtistItem,
    val followedAtEpochMs: Long = 0L,
    val lastPlayedAtEpochMs: Long? = null,
    val customOrderIndex: Int = 0
)

data class ListeningHistoryEntry(val id: Long, val track: TrackItem, val playedAtEpochMs: Long)

data class DuplicateTrackGroup(
    val normalizedKey: String,
    val recommendedPrimary: LibraryTrackEntry,
    val candidates: List<LibraryTrackEntry>
)

data class BatchTagEditRequest(
    val trackIds: List<String>,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null
)

data class DeviceAudioFolder(val relativePath: String, val displayName: String, val trackCount: Int)

data class LocalScannerConfig(
    val includedFolders: List<String> = emptyList(),
    val excludedFolders: List<String> = emptyList(),
    val watchMediaStoreChanges: Boolean = true,
    val minDurationSeconds: Int = 15,
    val lastScanEpochMs: Long? = null,
    val lastScannedCount: Int = 0
)

enum class PlaylistExportFormat(val label: String, val extension: String, val mimeType: String) {
    JSON("JSON (.json)", "json", "application/json"),
    M3U("M3U8 (.m3u8)", "m3u8", "audio/x-mpegurl")
}

enum class PlaylistImportFormat(val label: String) {
    M3U("M3U / M3U8"),
    PLS("PLS"),
    CSV("CSV"),
    JSON("JSON")
}

data class PlaylistImportResult(
    val playlistTitle: String,
    val description: String = "",
    val folderName: String? = null,
    val format: PlaylistImportFormat,
    val tracks: List<TrackItem>,
    val warnings: List<String> = emptyList()
)
