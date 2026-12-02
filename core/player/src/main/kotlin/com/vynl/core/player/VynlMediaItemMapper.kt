/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.player

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem

internal object VynlMediaItemMapper {
    private const val EXTRA_TRACK_ID = "vynl.track.id"
    private const val EXTRA_SOURCE_KIND = "vynl.track.source"
    private const val EXTRA_SOURCE_TRACK_ID = "vynl.track.sourceTrackId"
    private const val EXTRA_ALBUM = "vynl.track.album"
    private const val EXTRA_DURATION_SEC = "vynl.track.durationSec"
    private const val EXTRA_QUALITY = "vynl.track.quality"
    private const val EXTRA_ARTWORK_KEY = "vynl.track.artworkKey"
    private const val EXTRA_ARTWORK_URL = "vynl.track.artworkUrl"
    private const val EXTRA_STREAM_URI = "vynl.track.streamUri"
    private const val EXTRA_GENRE = "vynl.track.genre"
    private const val EXTRA_LIKED = "vynl.track.liked"
    private const val EXTRA_DOWNLOADED = "vynl.track.downloaded"
    private const val EXTRA_LICENSE = "vynl.track.license"

    const val RESOLVE_SCHEME = "vynl"
    const val RESOLVE_HOST = "resolve"

    fun toMediaItem(track: TrackItem): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_TRACK_ID, track.id)
            putString(EXTRA_SOURCE_KIND, track.source.name)
            putString(EXTRA_SOURCE_TRACK_ID, track.sourceTrackId)
            putString(EXTRA_ALBUM, track.album)
            putInt(EXTRA_DURATION_SEC, track.durationSeconds)
            putString(EXTRA_QUALITY, track.qualityBadge)
            putString(EXTRA_ARTWORK_KEY, track.artwork.name)
            putString(EXTRA_ARTWORK_URL, track.artworkUrl)
            putString(EXTRA_STREAM_URI, track.streamUri)
            putString(EXTRA_GENRE, track.genre)
            putBoolean(EXTRA_LIKED, track.isLiked)
            putBoolean(EXTRA_DOWNLOADED, track.isDownloaded)
            putString(EXTRA_LICENSE, track.licenseNote)
        }
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(extras)
        track.artworkUrl?.takeIf { it.isNotBlank() }?.let { art ->
            metadataBuilder.setArtworkUri(Uri.parse(art))
        }
        val playbackUri = track.streamUri?.takeIf { it.isNotBlank() }
            ?: "$RESOLVE_SCHEME://$RESOLVE_HOST/${track.source.name}/${Uri.encode(track.sourceTrackId)}"

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(playbackUri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    fun fromMediaItem(item: MediaItem): TrackItem? {
        val extras = item.mediaMetadata.extras ?: Bundle.EMPTY
        val trackId = extras.getString(EXTRA_TRACK_ID) ?: item.mediaId
        if (trackId.isBlank()) return null

        val source = parseSourceKind(extras.getString(EXTRA_SOURCE_KIND))
        val artworkKey = parseArtworkKey(extras.getString(EXTRA_ARTWORK_KEY))
        val meta = item.mediaMetadata

        return TrackItem(
            id = trackId,
            title = meta.title?.toString().orFallback("Unknown Title"),
            artist = meta.artist?.toString().orFallback("Unknown Artist"),
            album = extras.getString(EXTRA_ALBUM) ?: meta.albumTitle?.toString() ?: "Single",
            durationSeconds = extras.getInt(EXTRA_DURATION_SEC, 0),
            source = source,
            qualityBadge = extras.getString(EXTRA_QUALITY) ?: source.badgeLabel,
            artwork = artworkKey,
            artworkUrl = extras.getString(EXTRA_ARTWORK_URL) ?: meta.artworkUri?.toString(),
            sourceTrackId = extras.getString(EXTRA_SOURCE_TRACK_ID) ?: trackId,
            streamUri = extras.getString(EXTRA_STREAM_URI),
            genre = extras.getString(EXTRA_GENRE),
            isLiked = extras.getBoolean(EXTRA_LIKED, false),
            isDownloaded = extras.getBoolean(EXTRA_DOWNLOADED, false),
            licenseNote = extras.getString(EXTRA_LICENSE)
        )
    }

    private fun parseSourceKind(raw: String?): SourceKind =
        SourceKind.entries.firstOrNull { it.name == raw } ?: SourceKind.AUDIUS

    private fun parseArtworkKey(raw: String?): ArtworkKey =
        ArtworkKey.entries.firstOrNull { it.name == raw } ?: ArtworkKey.AMBER_SLEEVE

    private fun String?.orFallback(default: String): String = if (this.isNullOrBlank()) default else this
}
