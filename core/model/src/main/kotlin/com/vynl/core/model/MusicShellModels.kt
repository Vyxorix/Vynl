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

enum class SourceKind(val displayName: String, val badgeLabel: String) {
    LOCAL("Local Device", "LOCAL"),
    SUBSONIC("Subsonic", "SUBSONIC"),
    AUDIUS("Audius", "AUDIUS"),
    JAMENDO("Jamendo", "JAMENDO"),
    INTERNET_ARCHIVE("Internet Archive", "ARCHIVE"),
    YOUTUBE("YouTube", "YT")
}

enum class ArtworkKey {
    AMBER_SLEEVE,
    CRIMSON_SLEEVE,
    COBALT_SLEEVE,
    AVATAR
}

data class TrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val source: SourceKind,
    val qualityBadge: String,
    val artwork: ArtworkKey,
    val artworkUrl: String? = null,
    val sourceTrackId: String = id,
    val streamUri: String? = null,
    val genre: String? = null,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
    val licenseNote: String? = null
)

data class AlbumItem(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int,
    val trackCount: Int,
    val source: SourceKind,
    val artwork: ArtworkKey,
    val artworkUrl: String? = null
)

data class ArtistItem(
    val id: String,
    val name: String,
    val genre: String,
    val source: SourceKind,
    val artwork: ArtworkKey,
    val artworkUrl: String? = null
)

data class PlaylistItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val trackCount: Int,
    val folderName: String? = null,
    val artwork: ArtworkKey,
    val artworkUrl: String? = null,
    val source: SourceKind = SourceKind.LOCAL
)

data class MixCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val artwork: ArtworkKey,
    val isPersonalized: Boolean = true
)

data class GenreCardItem(val id: String, val name: String, val trackEstimate: String, val accentHex: Long)

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class AudioFocusMode(val label: String) {
    PAUSE("Pause on interruption"),
    DUCK("Duck volume")
}

object VynlPlaybackSpeeds {
    val presets: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    SONGS("Songs")
}

enum class LibrarySort(val label: String) {
    RECENTLY_ADDED("Recently Added"),
    RECENTLY_PLAYED("Recently Played"),
    ALPHABETICAL("Alphabetical"),
    CUSTOM_ORDER("Custom Order")
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists")
}

enum class PlayerPanel {
    NONE,
    QUEUE,
    LYRICS,
    SONG_INFO,
    SLEEP_TIMER,
    AUDIO_SETTINGS
}

data class PlayerShellState(
    val currentTrack: TrackItem?,
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionSeconds: Int = 0,
    val durationSecondsOverride: Int? = null,
    val playbackSpeed: Float = 1.0f,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val queue: List<TrackItem> = emptyList(),
    val activePanel: PlayerPanel = PlayerPanel.NONE,
    val sleepTimerMinutes: Int? = null,
    val audioFocusMode: AudioFocusMode = AudioFocusMode.PAUSE,
    val pauseOnHeadphoneUnplug: Boolean = true,
    val bluetoothAutoResume: Boolean = true,
    val playbackError: String? = null
) {
    val effectiveDurationSeconds: Int
        get() = (durationSecondsOverride ?: currentTrack?.durationSeconds ?: 0).coerceAtLeast(0)

    val progressFraction: Float
        get() {
            val total = effectiveDurationSeconds
            if (total <= 0) return 0f
            return (positionSeconds.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}

sealed interface ContentState<out T> {
    data object Loading : ContentState<Nothing>
    data class Success<T>(val data: T) : ContentState<T>
    data class Empty(val title: String, val message: String) : ContentState<Nothing>
    data class Error(val title: String, val message: String) : ContentState<Nothing>
    data class Offline(val title: String, val message: String) : ContentState<Nothing>
}
