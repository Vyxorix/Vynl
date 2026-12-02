/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.library

import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.PlaylistImportFormat
import com.vynl.core.model.PlaylistImportResult
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class VynlExportedTrackJson(
    val id: String = "",
    val title: String,
    val artist: String = "Unknown Artist",
    val album: String = "Imported",
    val durationSeconds: Int = 0,
    val source: String = SourceKind.LOCAL.name,
    val qualityBadge: String = "IMPORTED",
    val artworkUrl: String? = null,
    val streamUri: String? = null,
    val genre: String? = null
)

@Serializable
data class VynlPlaylistExportJson(
    val version: Int = 1,
    val title: String,
    val description: String = "",
    val folderName: String? = null,
    val exportedAtEpochMs: Long = 0L,
    val tracks: List<VynlExportedTrackJson> = emptyList()
)

object PlaylistParserSerializer {

    private val jsonCodec = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun detectAndParse(rawContent: String, fallbackTitle: String, fileExtension: String? = null): PlaylistImportResult {
        val cleaned = rawContent.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return PlaylistImportResult(
                playlistTitle = fallbackTitle,
                format = PlaylistImportFormat.M3U,
                tracks = emptyList(),
                warnings = listOf("Imported file is empty.")
            )
        }
        return when (detectFormat(cleaned, fileExtension)) {
            PlaylistImportFormat.JSON -> parseJson(cleaned, fallbackTitle)
            PlaylistImportFormat.PLS -> parsePls(cleaned, fallbackTitle)
            PlaylistImportFormat.CSV -> parseCsv(cleaned, fallbackTitle)
            PlaylistImportFormat.M3U -> parseM3u(cleaned, fallbackTitle)
        }
    }

    private fun detectFormat(cleaned: String, fileExtension: String?): PlaylistImportFormat {
        val ext = fileExtension?.lowercase()?.trim()
        val isPls = ext == "pls" || cleaned.lines().any { it.trim().equals("[playlist]", ignoreCase = true) }
        val isJson = !isPls && (ext == "json" || cleaned.startsWith("{") || cleaned.startsWith("["))
        val isM3u = ext == "m3u" ||
            ext == "m3u8" ||
            cleaned.startsWith("#EXTM3U") ||
            cleaned.lines().any { it.startsWith("#EXTINF:") }
        return when {
            isPls -> PlaylistImportFormat.PLS
            isJson -> PlaylistImportFormat.JSON
            isM3u -> PlaylistImportFormat.M3U
            ext == "csv" || looksLikeCsv(cleaned) -> PlaylistImportFormat.CSV
            else -> PlaylistImportFormat.M3U
        }
    }

    fun serializeToJson(
        playlist: LibraryPlaylist,
        tracks: List<TrackItem>,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val payload = VynlPlaylistExportJson(
            version = 1,
            title = playlist.title,
            description = playlist.description,
            folderName = playlist.folderName,
            exportedAtEpochMs = exportedAtEpochMs,
            tracks = tracks.map { track ->
                VynlExportedTrackJson(
                    id = track.id,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationSeconds = track.durationSeconds,
                    source = track.source.name,
                    qualityBadge = track.qualityBadge,
                    artworkUrl = track.artworkUrl,
                    streamUri = track.streamUri,
                    genre = track.genre
                )
            }
        )
        return jsonCodec.encodeToString(VynlPlaylistExportJson.serializer(), payload)
    }

    fun serializeToM3u(playlist: LibraryPlaylist, tracks: List<TrackItem>): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#PLAYLIST:${playlist.title}")
        tracks.forEach { track ->
            val safeDuration = track.durationSeconds.coerceAtLeast(0)
            appendLine("#EXTINF:$safeDuration,${track.artist} - ${track.title}")
            val location = track.streamUri?.takeIf { it.isNotBlank() } ?: "${track.artist} - ${track.title}"
            appendLine(location)
        }
    }

    private fun parseM3u(raw: String, fallbackTitle: String): PlaylistImportResult {
        var title = fallbackTitle
        var pendingDuration = 0
        var pendingArtist: String? = null
        var pendingTitle: String? = null
        val tracks = mutableListOf<TrackItem>()

        raw.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            when {
                trimmed.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    title = trimmed.substringAfter(":").trim().ifBlank { title }
                }
                trimmed.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val body = trimmed.substringAfter(":")
                    val durationPart = body.substringBefore(",").trim().toIntOrNull() ?: 0
                    val metaPart = body.substringAfter(",", "").trim()
                    pendingDuration = durationPart.coerceAtLeast(0)
                    val splitIdx = metaPart.indexOf(" - ")
                    if (splitIdx > 0) {
                        pendingArtist = metaPart.substring(0, splitIdx).trim()
                        pendingTitle = metaPart.substring(splitIdx + 3).trim()
                    } else if (metaPart.isNotEmpty()) {
                        pendingArtist = "Imported Artist"
                        pendingTitle = metaPart
                    }
                }
                trimmed.startsWith("#") -> Unit
                else -> {
                    val uri = trimmed
                    val inferredName = uri.substringAfterLast("/").substringBeforeLast(".")
                    val resolvedTitle = pendingTitle?.takeIf { it.isNotBlank() }
                        ?: inferredName.ifBlank { "Track ${tracks.size + 1}" }
                    val resolvedArtist = pendingArtist?.takeIf { it.isNotBlank() } ?: "Imported Artist"
                    tracks += buildImportedTrack(
                        index = tracks.size,
                        title = resolvedTitle,
                        artist = resolvedArtist,
                        album = title,
                        durationSeconds = pendingDuration,
                        streamUri = uri
                    )
                    pendingDuration = 0
                    pendingArtist = null
                    pendingTitle = null
                }
            }
        }
        return PlaylistImportResult(
            playlistTitle = title,
            format = PlaylistImportFormat.M3U,
            tracks = tracks,
            warnings = if (tracks.isEmpty()) listOf("No playable entries found in M3U file.") else emptyList()
        )
    }

    private fun parsePls(raw: String, fallbackTitle: String): PlaylistImportResult {
        val files = mutableMapOf<Int, String>()
        val titles = mutableMapOf<Int, String>()
        val lengths = mutableMapOf<Int, Int>()

        raw.lines().forEach { parsePlsLine(it, files, titles, lengths) }

        val indices = (files.keys + titles.keys).sorted()
        val tracks = indices.mapIndexed { pos, idx ->
            val rawTitle = titles[idx].orEmpty()
            val (artist, title) = splitArtistAndTitle(rawTitle, files[idx], pos)
            buildImportedTrack(
                index = pos,
                title = title,
                artist = artist,
                album = fallbackTitle,
                durationSeconds = lengths[idx] ?: 0,
                streamUri = files[idx]
            )
        }
        return PlaylistImportResult(
            playlistTitle = fallbackTitle,
            format = PlaylistImportFormat.PLS,
            tracks = tracks,
            warnings = if (tracks.isEmpty()) listOf("No entries found in PLS playlist.") else emptyList()
        )
    }

    private fun parsePlsLine(
        line: String,
        files: MutableMap<Int, String>,
        titles: MutableMap<Int, String>,
        lengths: MutableMap<Int, Int>
    ) {
        val trimmed = line.trim()
        val eqIdx = trimmed.indexOf('=')
        if (eqIdx <= 0) return
        val key = trimmed.substring(0, eqIdx).trim()
        val value = trimmed.substring(eqIdx + 1).trim()
        when {
            key.startsWith("File", ignoreCase = true) ->
                key.drop(4).toIntOrNull()?.let { files[it] = value }
            key.startsWith("Title", ignoreCase = true) ->
                key.drop(5).toIntOrNull()?.let { titles[it] = value }
            key.startsWith("Length", ignoreCase = true) ->
                key.drop(6).toIntOrNull()?.let { lengths[it] = (value.toIntOrNull() ?: 0).coerceAtLeast(0) }
        }
    }

    private fun splitArtistAndTitle(rawTitle: String, fileUri: String?, pos: Int): Pair<String, String> {
        val splitIdx = rawTitle.indexOf(" - ")
        if (splitIdx > 0) {
            return rawTitle.substring(0, splitIdx).trim() to rawTitle.substring(splitIdx + 3).trim()
        }
        val fallback = rawTitle.ifBlank { fileUri?.substringAfterLast("/") ?: "Track ${pos + 1}" }
        return "Imported Artist" to fallback
    }

    private data class CsvColumnMap(
        val titleCol: Int,
        val artistCol: Int,
        val albumCol: Int,
        val durationCol: Int,
        val durationInMs: Boolean,
        val uriCol: Int,
        val genreCol: Int,
        val sourceCol: Int
    )

    private fun parseCsv(raw: String, fallbackTitle: String): PlaylistImportResult {
        val rows = parseCsvRows(raw)
        if (rows.isEmpty()) {
            return PlaylistImportResult(fallbackTitle, format = PlaylistImportFormat.CSV, tracks = emptyList())
        }
        val headers = rows.first().map { it.trim().lowercase() }
        val titleCol = findHeaderIndex(headers, "title", "track name", "name", "song")
        val artistCol = findHeaderIndex(headers, "artist", "artist name(s)", "artists", "artist name")
        val durationCol = findHeaderIndex(headers, "duration", "duration_seconds", "duration_ms", "duration (ms)")
        val cols = CsvColumnMap(
            titleCol = if (titleCol >= 0) titleCol else 0,
            artistCol = if (artistCol >= 0) artistCol else 1,
            albumCol = findHeaderIndex(headers, "album", "album name"),
            durationCol = durationCol,
            durationInMs = durationCol >= 0 && headers[durationCol].contains("ms"),
            uriCol = findHeaderIndex(headers, "streamuri", "stream_uri", "uri", "url", "track uri"),
            genreCol = findHeaderIndex(headers, "genre", "genres"),
            sourceCol = findHeaderIndex(headers, "source")
        )
        val dataRows = if (titleCol >= 0 || artistCol >= 0) rows.drop(1) else rows
        val tracks = dataRows.mapIndexedNotNull { idx, row -> csvRowToTrack(idx, row, cols, fallbackTitle) }
        return PlaylistImportResult(
            playlistTitle = fallbackTitle,
            format = PlaylistImportFormat.CSV,
            tracks = tracks,
            warnings = if (tracks.isEmpty()) listOf("No valid track rows found in CSV.") else emptyList()
        )
    }

    private fun csvRowToTrack(idx: Int, row: List<String>, cols: CsvColumnMap, fallbackTitle: String): TrackItem? {
        val trackTitle = row.getOrNull(cols.titleCol)?.trim().orEmpty()
        if (trackTitle.isEmpty()) return null
        val artist = row.getOrNull(cols.artistCol)?.trim().orEmpty().ifBlank { "Imported Artist" }
        val album = row.getOrNullOrNull(cols.albumCol).orEmpty().ifBlank { fallbackTitle }
        val rawDuration = row.getOrNullOrNull(cols.durationCol)?.toLongOrNull() ?: 0L
        val durationSec = if (cols.durationInMs || rawDuration > 3_600L) {
            (rawDuration / 1_000L).toInt().coerceAtLeast(0)
        } else {
            rawDuration.toInt().coerceAtLeast(0)
        }
        return buildImportedTrack(
            index = idx,
            title = trackTitle,
            artist = artist,
            album = album,
            durationSeconds = durationSec,
            streamUri = row.getOrNullOrNull(cols.uriCol),
            genre = row.getOrNullOrNull(cols.genreCol),
            explicitSourceName = row.getOrNullOrNull(cols.sourceCol)
        )
    }

    private fun List<String>.getOrNullOrNull(index: Int): String? =
        if (index >= 0) getOrNull(index)?.trim()?.takeIf { it.isNotBlank() } else null

    private fun parseJson(raw: String, fallbackTitle: String): PlaylistImportResult {
        val warnings = mutableListOf<String>()
        val parsed = runCatching {
            if (raw.startsWith("{")) {
                jsonCodec.decodeFromString(VynlPlaylistExportJson.serializer(), raw)
            } else {
                val items = jsonCodec.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(VynlExportedTrackJson.serializer()),
                    raw
                )
                VynlPlaylistExportJson(title = fallbackTitle, tracks = items)
            }
        }.onFailure { err ->
            warnings += "JSON parse issue: ${err.message ?: "malformed payload"}"
        }.getOrNull()

        if (parsed == null) {
            return PlaylistImportResult(
                playlistTitle = fallbackTitle,
                format = PlaylistImportFormat.JSON,
                tracks = emptyList(),
                warnings = warnings
            )
        }

        val tracks = parsed.tracks.mapIndexed { idx, item ->
            buildImportedTrack(
                index = idx,
                title = item.title,
                artist = item.artist,
                album = item.album,
                durationSeconds = item.durationSeconds,
                streamUri = item.streamUri,
                genre = item.genre,
                artworkUrl = item.artworkUrl,
                explicitId = item.id.takeIf { it.isNotBlank() },
                explicitSourceName = item.source,
                explicitQuality = item.qualityBadge
            )
        }
        return PlaylistImportResult(
            playlistTitle = parsed.title.ifBlank { fallbackTitle },
            description = parsed.description,
            folderName = parsed.folderName,
            format = PlaylistImportFormat.JSON,
            tracks = tracks,
            warnings = warnings
        )
    }

    private fun buildImportedTrack(
        index: Int,
        title: String,
        artist: String,
        album: String,
        durationSeconds: Int,
        streamUri: String?,
        genre: String? = null,
        artworkUrl: String? = null,
        explicitId: String? = null,
        explicitSourceName: String? = null,
        explicitQuality: String? = null
    ): TrackItem {
        val source = explicitSourceName?.let { raw ->
            SourceKind.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        } ?: inferSourceFromUri(streamUri)
        val deterministicHash = abs("$title|$artist|${streamUri.orEmpty()}".hashCode())
        val trackId = explicitId ?: "imp_${source.name.lowercase()}_$deterministicHash"
        val artwork = ArtworkKey.entries[index % 3]
        return TrackItem(
            id = trackId,
            title = title,
            artist = artist,
            album = album,
            durationSeconds = durationSeconds,
            source = source,
            qualityBadge = explicitQuality?.takeIf { it.isNotBlank() } ?: "IMPORTED",
            artwork = artwork,
            artworkUrl = artworkUrl,
            sourceTrackId = trackId,
            streamUri = streamUri,
            genre = genre,
            isDownloaded = source == SourceKind.LOCAL
        )
    }

    private fun inferSourceFromUri(uri: String?): SourceKind {
        val lower = uri?.lowercase().orEmpty()
        return when {
            lower.contains("audius") -> SourceKind.AUDIUS
            lower.contains("jamendo") -> SourceKind.JAMENDO
            lower.contains("archive.org") -> SourceKind.INTERNET_ARCHIVE
            lower.contains("youtu") -> SourceKind.YOUTUBE
            else -> SourceKind.LOCAL
        }
    }

    private fun looksLikeCsv(raw: String): Boolean {
        val firstLine = raw.lineSequence().firstOrNull()?.trim().orEmpty()
        return firstLine.contains(',')
    }

    private fun findHeaderIndex(headers: List<String>, vararg candidates: String): Int {
        candidates.forEach { candidate ->
            val idx = headers.indexOfFirst { it == candidate }
            if (idx >= 0) return idx
        }
        return -1
    }

    private fun parseCsvRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (inQuotes) {
                val escaped = ch == '"' && i + 1 < input.length && input[i + 1] == '"'
                when {
                    escaped -> {
                        cell.append('"')
                        i++
                    }
                    ch == '"' -> inQuotes = false
                    else -> cell.append(ch)
                }
            } else {
                inQuotes = handleUnquotedCsvChar(ch, cell, currentRow, rows)
            }
            i++
        }
        currentRow += cell.toString()
        if (currentRow.any { it.isNotBlank() }) rows += currentRow.toList()
        return rows
    }

    private fun handleUnquotedCsvChar(
        ch: Char,
        cell: StringBuilder,
        currentRow: MutableList<String>,
        rows: MutableList<List<String>>
    ): Boolean = when (ch) {
        '"' -> true
        ',' -> {
            currentRow += cell.toString()
            cell.setLength(0)
            false
        }
        '\n' -> {
            currentRow += cell.toString()
            cell.setLength(0)
            if (currentRow.any { it.isNotBlank() }) rows += currentRow.toList()
            currentRow.clear()
            false
        }
        '\r' -> false
        else -> {
            cell.append(ch)
            false
        }
    }
}
