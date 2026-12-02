/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.local

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.TrackItem
import com.vynl.core.source.MusicSource
import com.vynl.core.source.SourceCapabilities
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceHealth
import com.vynl.core.source.SourceResult
import com.vynl.core.source.SourceSearchResult
import com.vynl.core.source.StreamResolution
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class LocalMusicSource @Inject constructor(@ApplicationContext private val context: Context) : MusicSource {

    override val kind: SourceKind = SourceKind.LOCAL

    override val capabilities: SourceCapabilities = SourceCapabilities(
        supportsSearch = true,
        supportsTrackLookup = true,
        supportsStreamResolution = true,
        supportsSuggestions = true,
        supportsTrending = false,
        supportsAlbums = true,
        supportsArtists = true,
        supportsPlaylists = false,
        supportsDownloads = false,
        supportsQualitySelection = false
    )

    override suspend fun healthCheck(): SourceHealth = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        if (!LocalAudioPermission.hasAudioPermission(context)) {
            return@withContext SourceHealth(
                source = SourceKind.LOCAL,
                isReachable = false,
                latencyMs = 0L,
                activeEndpoint = "MediaStore.Audio",
                message = "Audio permission required to scan local device music."
            )
        }
        val tracks = queryAllTracks(limit = 500, enrichTags = false)
        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        SourceHealth(
            source = SourceKind.LOCAL,
            isReachable = true,
            latencyMs = latency,
            activeEndpoint = "MediaStore.Audio",
            message = "Indexed ${tracks.size} local audio tracks (${latency}ms)"
        )
    }

    suspend fun scanAllTracks(limit: Int = 250): SourceResult<List<TrackItem>> = withContext(Dispatchers.IO) {
        if (!LocalAudioPermission.hasAudioPermission(context)) {
            return@withContext SourceResult.Failure(permissionError())
        }
        SourceResult.Success(queryAllTracks(limit = limit, enrichTags = true))
    }

    override suspend fun search(query: String, filter: SearchFilter, limit: Int): SourceResult<SourceSearchResult> =
        withContext(Dispatchers.IO) {
            if (!LocalAudioPermission.hasAudioPermission(context)) {
                return@withContext SourceResult.Failure(permissionError())
            }
            val trimmed = query.trim().lowercase(Locale.US)
            if (trimmed.isEmpty()) return@withContext SourceResult.Success(SourceSearchResult())

            val allTracks = queryAllTracks(limit = 400, enrichTags = true)
            val matchedTracks = allTracks.filter { track ->
                track.title.lowercase(Locale.US).contains(trimmed) ||
                    track.artist.lowercase(Locale.US).contains(trimmed) ||
                    track.album.lowercase(Locale.US).contains(trimmed) ||
                    (track.genre?.lowercase(Locale.US)?.contains(trimmed) == true)
            }.take(limit.coerceIn(1, 50))

            val tracks = if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) {
                matchedTracks
            } else {
                emptyList()
            }
            val albums = if (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) {
                buildAlbumItems(matchedTracks).take(12)
            } else {
                emptyList()
            }
            val artists = if (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) {
                buildArtistItems(matchedTracks).take(12)
            } else {
                emptyList()
            }
            SourceResult.Success(SourceSearchResult(tracks = tracks, albums = albums, artists = artists))
        }

    override suspend fun lookupTrack(trackId: String): SourceResult<TrackItem> = withContext(Dispatchers.IO) {
        if (!LocalAudioPermission.hasAudioPermission(context)) {
            return@withContext SourceResult.Failure(permissionError())
        }
        val numericId = trackId.removePrefix("local_").toLongOrNull()
            ?: return@withContext SourceResult.Failure(
                SourceError.NotFound(SourceKind.LOCAL, "Invalid local track ID.")
            )
        val track = queryTrackById(numericId)
            ?: return@withContext SourceResult.Failure(SourceError.NotFound(SourceKind.LOCAL, "Local file not found."))
        SourceResult.Success(track)
    }

    override suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution> =
        resolveStream(track, SourceQualityPreset.LOSSLESS)

    override suspend fun resolveStream(track: TrackItem, quality: SourceQualityPreset): SourceResult<StreamResolution> {
        track.streamUri?.takeIf { it.isNotBlank() }?.let { direct ->
            return SourceResult.Success(StreamResolution(streamUrl = direct))
        }
        if (!LocalAudioPermission.hasAudioPermission(context)) {
            return SourceResult.Failure(permissionError())
        }
        val id = track.sourceTrackId.ifBlank { track.id }.removePrefix("local_").toLongOrNull()
            ?: return SourceResult.Failure(
                SourceError.NotFound(SourceKind.LOCAL, "Malformed local MediaStore ID.")
            )
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
        return SourceResult.Success(StreamResolution(streamUrl = uri.toString()))
    }

    override suspend fun fetchSuggestions(query: String): SourceResult<List<String>> {
        if (!LocalAudioPermission.hasAudioPermission(context) || query.trim().length < 2) {
            return SourceResult.Success(emptyList())
        }
        return when (val res = search(query, SearchFilter.SONGS, limit = 6)) {
            is SourceResult.Success -> SourceResult.Success(
                res.data.tracks.flatMap { listOf(it.title, it.artist) }.distinct().take(8)
            )
            is SourceResult.Failure -> res
        }
    }

    override suspend fun fetchTrending(limit: Int): SourceResult<List<TrackItem>> = scanAllTracks(limit)

    private fun queryAllTracks(limit: Int, enrichTags: Boolean): List<TrackItem> {
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        return queryCursor(selection = selection, selectionArgs = null, limit = limit, enrichTags = enrichTags)
    }

    private fun queryTrackById(id: Long): TrackItem? = queryCursor(
        selection = "${MediaStore.Audio.Media._ID} = ?",
        selectionArgs = arrayOf(id.toString()),
        limit = 1,
        enrichTags = true
    ).firstOrNull()

    private fun queryCursor(
        selection: String,
        selectionArgs: Array<String>?,
        limit: Int,
        enrichTags: Boolean
    ): List<TrackItem> {
        val projection = buildProjection()
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val items = mutableListOf<TrackItem>()
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                while (cursor.moveToNext() && items.size < limit) {
                    cursorToTrack(cursor, enrichTags)?.let(items::add)
                }
            }
        }
        return items
    }

    private fun buildProjection(): Array<String> {
        val base = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            base.add(MediaStore.Audio.Media.BITRATE)
            base.add(MediaStore.Audio.Media.GENRE)
        }
        return base.toTypedArray()
    }

    private fun cursorToTrack(cursor: Cursor, enrichTags: Boolean): TrackItem? {
        val id = cursor.getLongOrNull(MediaStore.Audio.Media._ID) ?: return null
        val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
        val rawTitle = cursor.getStringOrNull(MediaStore.Audio.Media.TITLE).orEmpty()
        val rawArtist = cursor.getStringOrNull(MediaStore.Audio.Media.ARTIST).orEmpty()
        val rawAlbum = cursor.getStringOrNull(MediaStore.Audio.Media.ALBUM).orEmpty()
        val albumId = cursor.getLongOrNull(MediaStore.Audio.Media.ALBUM_ID)
        val durationMs = cursor.getLongOrNull(MediaStore.Audio.Media.DURATION) ?: 0L
        val mime = cursor.getStringOrNull(MediaStore.Audio.Media.MIME_TYPE).orEmpty()
        val rawBitrate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cursor.getIntOrNull(MediaStore.Audio.Media.BITRATE)
        } else {
            null
        }
        val rawGenre = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cursor.getStringOrNull(MediaStore.Audio.Media.GENRE)
        } else {
            null
        }

        val retrieved = if (enrichTags && (rawGenre.isNullOrBlank() || rawBitrate == null)) {
            readTagsWithRetriever(contentUri)
        } else {
            null
        }

        val finalTitle = rawTitle.ifBlank { retrieved?.title.orEmpty() }.ifBlank { "Local Track #$id" }
        val finalArtist = cleanTagValue(rawArtist, retrieved?.artist, "Unknown Artist")
        val finalAlbum = cleanTagValue(rawAlbum, retrieved?.album, "Local Storage")
        val finalGenre = rawGenre?.takeIf { it.isNotBlank() } ?: retrieved?.genre
        val kbps = ((rawBitrate ?: retrieved?.bitrateBps ?: 0) / 1000).takeIf { it > 0 }
        val badge = buildQualityBadge(mime, kbps)
        val artworkUrl = albumId?.takeIf { it > 0L }?.let { alb ->
            ContentUris.withAppendedId(ALBUM_ART_URI, alb).toString()
        }

        return TrackItem(
            id = "local_$id",
            title = finalTitle,
            artist = finalArtist,
            album = finalAlbum,
            durationSeconds = (durationMs / 1000L).toInt().coerceAtLeast(0),
            source = SourceKind.LOCAL,
            qualityBadge = badge,
            artwork = ArtworkKey.AMBER_SLEEVE,
            artworkUrl = artworkUrl,
            sourceTrackId = id.toString(),
            streamUri = contentUri.toString(),
            genre = finalGenre,
            isDownloaded = true,
            licenseNote = "On-Device Storage"
        )
    }

    private fun readTagsWithRetriever(uri: Uri): RetrievedAudioTags? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            RetrievedAudioTags(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE),
                bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
            )
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()

    private fun buildAlbumItems(tracks: List<TrackItem>): List<AlbumItem> = tracks
        .groupBy { it.album to it.artist }
        .map { (key, group) ->
            AlbumItem(
                id = "local_album_${key.first.hashCode()}",
                title = key.first,
                artist = key.second,
                year = 2026,
                trackCount = group.size,
                source = SourceKind.LOCAL,
                artwork = ArtworkKey.AMBER_SLEEVE,
                artworkUrl = group.firstOrNull()?.artworkUrl
            )
        }

    private fun buildArtistItems(tracks: List<TrackItem>): List<ArtistItem> = tracks
        .groupBy { it.artist }
        .map { (artist, group) ->
            ArtistItem(
                id = "local_artist_${artist.hashCode()}",
                name = artist,
                genre = "${group.size} local tracks",
                source = SourceKind.LOCAL,
                artwork = ArtworkKey.AMBER_SLEEVE,
                artworkUrl = group.firstOrNull()?.artworkUrl
            )
        }

    private fun permissionError(): SourceError = SourceError.Unavailable(
        source = SourceKind.LOCAL,
        message = "Grant audio library permission in Settings > Sources to read local files."
    )

    private fun cleanTagValue(primary: String, fallback: String?, defaultLabel: String): String {
        val candidate = primary.takeIf { it.isNotBlank() && it != "<unknown>" }
            ?: fallback?.takeIf { it.isNotBlank() && it != "<unknown>" }
        return candidate ?: defaultLabel
    }

    private fun buildQualityBadge(mime: String, kbps: Int?): String {
        val codec = when {
            mime.contains("flac", ignoreCase = true) -> "FLAC"
            mime.contains("mp4", ignoreCase = true) || mime.contains("aac", ignoreCase = true) -> "AAC"
            mime.contains("ogg", ignoreCase = true) || mime.contains("opus", ignoreCase = true) -> "OPUS"
            mime.contains("wav", ignoreCase = true) -> "WAV"
            else -> "LOCAL"
        }
        return kbps?.let { "$codec · ${it}kbps" } ?: codec
    }

    companion object {
        private val ALBUM_ART_URI: Uri = Uri.parse("content://media/external/audio/albumart")
    }
}

private data class RetrievedAudioTags(
    val title: String?,
    val artist: String?,
    val album: String?,
    val genre: String?,
    val bitrateBps: Int?
)

private fun Cursor.getLongOrNull(column: String): Long? {
    val idx = getColumnIndex(column)
    return if (idx >= 0 && !isNull(idx)) getLong(idx) else null
}

private fun Cursor.getIntOrNull(column: String): Int? {
    val idx = getColumnIndex(column)
    return if (idx >= 0 && !isNull(idx)) getInt(idx) else null
}

private fun Cursor.getStringOrNull(column: String): String? {
    val idx = getColumnIndex(column)
    return if (idx >= 0 && !isNull(idx)) getString(idx) else null
}
