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
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.DeviceAudioFolder
import com.vynl.core.model.LocalScannerConfig
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalScanResult(
    val tracks: List<TrackItem>,
    val folderByTrackId: Map<String, String>,
    val discoveredFolders: List<DeviceAudioFolder>
)

@Singleton
class LocalLibraryScanner @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun scanWithConfig(config: LocalScannerConfig): Result<LocalScanResult> = withContext(Dispatchers.IO) {
        if (!LocalAudioPermission.hasAudioPermission(context)) {
            return@withContext Result.failure(
                SecurityException("Grant audio library permission to scan local folders.")
            )
        }
        val result = queryMediaStoreFoldersAndTracks(config)
        Result.success(result)
    }

    suspend fun discoverFolders(): List<DeviceAudioFolder> = withContext(Dispatchers.IO) {
        if (!LocalAudioPermission.hasAudioPermission(context)) return@withContext emptyList()
        queryMediaStoreFoldersAndTracks(LocalScannerConfig(minDurationSeconds = 0)).discoveredFolders
    }

    internal fun queryMediaStoreFoldersAndTracks(config: LocalScannerConfig): LocalScanResult {
        val projection = buildScanProjection()
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val folderCounts = linkedMapOf<String, Int>()
        val folderMap = mutableMapOf<String, String>()
        val tracks = mutableListOf<TrackItem>()

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                sortOrder
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val folder = extractFolderPath(cursor)
                    folderCounts[folder] = (folderCounts[folder] ?: 0) + 1

                    val durationSec = ((cursor.getLongOrNull(MediaStore.Audio.Media.DURATION) ?: 0L) / 1_000L).toInt()
                    if (durationSec >= config.minDurationSeconds && shouldIncludeFolder(folder, config)) {
                        cursorToFastTrack(cursor, durationSec)?.let { track ->
                            tracks += track
                            folderMap[track.id] = folder
                        }
                    }
                }
            }
        }

        val discovered = folderCounts.entries
            .map { (path, count) ->
                val cleanDisplay = path.trimEnd('/').substringAfterLast('/').ifBlank { "Device Audio" }
                DeviceAudioFolder(
                    relativePath = path,
                    displayName = cleanDisplay,
                    trackCount = count
                )
            }
            .sortedByDescending { it.trackCount }

        return LocalScanResult(
            tracks = tracks,
            folderByTrackId = folderMap,
            discoveredFolders = discovered
        )
    }

    internal fun shouldIncludeFolder(folderPath: String, config: LocalScannerConfig): Boolean {
        val normalized = normalizeFolderPath(folderPath)
        val excluded = config.excludedFolders.map(::normalizeFolderPath)
        if (excluded.any { normalized.startsWith(it, ignoreCase = true) }) {
            return false
        }
        val included = config.includedFolders.map(::normalizeFolderPath)
        return included.isEmpty() || included.any { normalized.startsWith(it, ignoreCase = true) }
    }

    private fun normalizeFolderPath(path: String): String =
        path.trim().replace('\\', '/').let { if (it.endsWith('/')) it else "$it/" }

    private fun extractFolderPath(cursor: Cursor): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rel = cursor.getStringOrNull(MediaStore.Audio.Media.RELATIVE_PATH)
            if (!rel.isNullOrBlank()) return normalizeFolderPath(rel)
        }
        @Suppress("DEPRECATION")
        val dataPath = cursor.getStringOrNull(MediaStore.Audio.Media.DATA)
        if (!dataPath.isNullOrBlank()) {
            val parent = dataPath.substringBeforeLast('/', missingDelimiterValue = "Music")
            return normalizeFolderPath(parent)
        }
        return "Music/"
    }

    private fun buildScanProjection(): Array<String> {
        val cols = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cols.add(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            cols.add(MediaStore.Audio.Media.DATA)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cols.add(MediaStore.Audio.Media.BITRATE)
            cols.add(MediaStore.Audio.Media.GENRE)
        }
        return cols.toTypedArray()
    }

    private fun cursorToFastTrack(cursor: Cursor, durationSec: Int): TrackItem? {
        val id = cursor.getLongOrNull(MediaStore.Audio.Media._ID) ?: return null
        val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
        val rawTitle = cursor.getStringOrNull(MediaStore.Audio.Media.TITLE).orEmpty()
        val rawArtist = cursor.getStringOrNull(MediaStore.Audio.Media.ARTIST).orEmpty()
        val rawAlbum = cursor.getStringOrNull(MediaStore.Audio.Media.ALBUM).orEmpty()
        val albumId = cursor.getLongOrNull(MediaStore.Audio.Media.ALBUM_ID)
        val mime = cursor.getStringOrNull(MediaStore.Audio.Media.MIME_TYPE).orEmpty()
        val kbps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cursor.getIntOrNull(MediaStore.Audio.Media.BITRATE)?.let { it / 1000 }?.takeIf { it > 0 }
        } else {
            null
        }
        val genre = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cursor.getStringOrNull(MediaStore.Audio.Media.GENRE)?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val artUri = albumId?.takeIf { it > 0L }?.let { alb ->
            ContentUris.withAppendedId(ALBUM_ART_URI, alb).toString()
        }
        return TrackItem(
            id = "local_$id",
            title = rawTitle.ifBlank { "Local Track #$id" },
            artist = rawArtist.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist",
            album = rawAlbum.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Local Storage",
            durationSeconds = durationSec.coerceAtLeast(0),
            source = SourceKind.LOCAL,
            qualityBadge = buildFastBadge(mime, kbps),
            artwork = ArtworkKey.entries[(id % 3L).toInt()],
            artworkUrl = artUri,
            sourceTrackId = id.toString(),
            streamUri = contentUri.toString(),
            genre = genre,
            isDownloaded = true,
            licenseNote = "On-Device Storage"
        )
    }

    private fun buildFastBadge(mime: String, kbps: Int?): String {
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
