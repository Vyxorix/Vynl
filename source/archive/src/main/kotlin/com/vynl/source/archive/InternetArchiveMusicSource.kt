/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.archive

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
import java.io.IOException
import java.net.UnknownHostException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

@Singleton
class InternetArchiveMusicSource internal constructor(
    private val httpClient: OkHttpClient,
    private val json: Json,
    private val baseUrl: String = DEFAULT_BASE_URL
) : MusicSource {

    @Inject
    constructor(httpClient: OkHttpClient, json: Json) : this(
        httpClient = httpClient,
        json = json,
        baseUrl = DEFAULT_BASE_URL
    )

    override val kind: SourceKind = SourceKind.INTERNET_ARCHIVE

    override val capabilities: SourceCapabilities = SourceCapabilities(
        supportsSearch = true,
        supportsTrackLookup = true,
        supportsStreamResolution = true,
        supportsSuggestions = true,
        supportsTrending = true,
        supportsAlbums = true,
        supportsArtists = true,
        supportsPlaylists = false
    )

    override suspend fun healthCheck(): SourceHealth {
        val start = System.currentTimeMillis()
        val probe = queryAdvancedSearch(
            queryExpr = "mediatype:(audio) AND collection:(netlabels OR etree)",
            rows = 1,
            sort = "downloads desc"
        )
        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        return when (probe) {
            is SourceResult.Success -> SourceHealth(
                source = SourceKind.INTERNET_ARCHIVE,
                isReachable = true,
                latencyMs = latency,
                activeEndpoint = baseUrl,
                message = "Connected to Internet Archive Audio (${latency}ms)"
            )
            is SourceResult.Failure -> SourceHealth(
                source = SourceKind.INTERNET_ARCHIVE,
                isReachable = false,
                latencyMs = latency,
                activeEndpoint = baseUrl,
                message = probe.error.message
            )
        }
    }

    override suspend fun search(query: String, filter: SearchFilter, limit: Int): SourceResult<SourceSearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SourceResult.Success(SourceSearchResult())
        val safeTerm = trimmed.replace("\"", "").replace("(", "").replace(")", "")
        val expr = "($safeTerm) AND mediatype:(audio)"
        return when (val res = queryAdvancedSearch(expr, limit.coerceIn(1, 30), sort = "downloads desc")) {
            is SourceResult.Success -> {
                val docs = res.data.response.docs.filter { it.identifier.isNotBlank() }
                val tracks = if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) {
                    docs.map { it.toTrackItem(baseUrl) }
                } else {
                    emptyList()
                }
                val albums = if (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) {
                    docs.take(8).map { it.toAlbumItem(baseUrl) }
                } else {
                    emptyList()
                }
                val artists = if (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) {
                    docs.mapNotNull { it.toArtistItem(baseUrl) }
                        .distinctBy { it.name.lowercase(Locale.US) }
                        .take(8)
                } else {
                    emptyList()
                }
                SourceResult.Success(
                    SourceSearchResult(tracks = tracks, albums = albums, artists = artists)
                )
            }
            is SourceResult.Failure -> res
        }
    }

    override suspend fun lookupTrack(trackId: String): SourceResult<TrackItem> {
        val identifier = trackId.removePrefix("archive_")
        return fetchMetadata(identifier).let { res ->
            when (res) {
                is SourceResult.Success -> {
                    val bestFile = selectAudioFile(res.data.files, SourceQualityPreset.HIGH)
                    val meta = res.data.metadata
                    val duration = parseLengthSeconds(bestFile?.length)
                    SourceResult.Success(
                        TrackItem(
                            id = "archive_$identifier",
                            title = bestFile?.title?.takeIf { it.isNotBlank() }
                                ?: meta.title.firstText() ?: identifier,
                            artist = bestFile?.artist?.takeIf { it.isNotBlank() }
                                ?: meta.creator.firstText() ?: "Internet Archive",
                            album = bestFile?.album?.takeIf { it.isNotBlank() }
                                ?: meta.album.firstText() ?: "Open Audio Archive",
                            durationSeconds = duration,
                            source = SourceKind.INTERNET_ARCHIVE,
                            qualityBadge = bestFile?.format?.takeIf { it.isNotBlank() } ?: "Archive Audio",
                            artwork = ArtworkKey.AMBER_SLEEVE,
                            artworkUrl = "$baseUrl/services/img/$identifier",
                            sourceTrackId = identifier,
                            licenseNote = meta.licenseUrl.firstText() ?: "Internet Archive Open Audio"
                        )
                    )
                }
                is SourceResult.Failure -> res
            }
        }
    }

    override suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution> =
        resolveStream(track, SourceQualityPreset.HIGH)

    override suspend fun resolveStream(track: TrackItem, quality: SourceQualityPreset): SourceResult<StreamResolution> {
        val identifier = track.sourceTrackId.ifBlank { track.id }.removePrefix("archive_")
        return when (val metaRes = fetchMetadata(identifier)) {
            is SourceResult.Success -> {
                val chosen = selectAudioFile(metaRes.data.files, quality)
                    ?: return SourceResult.Failure(
                        SourceError.NotFound(
                            SourceKind.INTERNET_ARCHIVE,
                            "No playable MP3/FLAC/OGG audio file found in archive item $identifier."
                        )
                    )
                val downloadUrl = buildDownloadUrl(identifier, chosen.name)
                    ?: return SourceResult.Failure(
                        SourceError.Unavailable(SourceKind.INTERNET_ARCHIVE, "Malformed Archive download URL.")
                    )
                SourceResult.Success(
                    StreamResolution(
                        streamUrl = downloadUrl,
                        mimeType = chosen.toMimeType(),
                        bitrateKbps = chosen.bitrate?.toIntOrNull()
                    )
                )
            }
            is SourceResult.Failure -> metaRes
        }
    }

    override suspend fun fetchSuggestions(query: String): SourceResult<List<String>> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return SourceResult.Success(emptyList())
        return when (val res = search(trimmed, SearchFilter.SONGS, limit = 6)) {
            is SourceResult.Success -> SourceResult.Success(
                res.data.tracks.flatMap { listOf(it.title, it.artist) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(8)
            )
            is SourceResult.Failure -> res
        }
    }

    override suspend fun fetchTrending(limit: Int): SourceResult<List<TrackItem>> {
        val expr = "mediatype:(audio) AND collection:(netlabels OR opensource_audio OR etree)"
        return when (val res = queryAdvancedSearch(expr, limit.coerceIn(1, 24), sort = "downloads desc")) {
            is SourceResult.Success -> SourceResult.Success(
                res.data.response.docs.filter { it.identifier.isNotBlank() }.map { it.toTrackItem(baseUrl) }
            )
            is SourceResult.Failure -> res
        }
    }

    private suspend fun queryAdvancedSearch(
        queryExpr: String,
        rows: Int,
        sort: String
    ): SourceResult<ArchiveSearchResponse> = withContext(Dispatchers.IO) {
        val urlBuilder = "${baseUrl.trimEnd('/')}/advancedsearch.php".toHttpUrlOrNull()?.newBuilder()
            ?: return@withContext SourceResult.Failure(
                SourceError.Unavailable(SourceKind.INTERNET_ARCHIVE, "Invalid Archive search URL.")
            )
        urlBuilder.addQueryParameter("q", queryExpr)
        urlBuilder.addQueryParameter("fl[]", "identifier")
        urlBuilder.addQueryParameter("fl[]", "title")
        urlBuilder.addQueryParameter("fl[]", "creator")
        urlBuilder.addQueryParameter("fl[]", "year")
        urlBuilder.addQueryParameter("fl[]", "collection")
        urlBuilder.addQueryParameter("fl[]", "licenseurl")
        urlBuilder.addQueryParameter("sort[]", sort)
        urlBuilder.addQueryParameter("rows", rows.toString())
        urlBuilder.addQueryParameter("page", "1")
        urlBuilder.addQueryParameter("output", "json")

        executeJsonRequest(urlBuilder.build().toString()) { body ->
            json.decodeFromString<ArchiveSearchResponse>(body)
        }
    }

    private suspend fun fetchMetadata(identifier: String): SourceResult<ArchiveMetadataResponse> =
        withContext(Dispatchers.IO) {
            val cleanId = identifier.trim().trimStart('/')
            val url = "${baseUrl.trimEnd('/')}/metadata/$cleanId"
            executeJsonRequest(url) { body ->
                json.decodeFromString<ArchiveMetadataResponse>(body)
            }
        }

    private fun <T> executeJsonRequest(url: String, decode: (String) -> T): SourceResult<T> {
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> {
                        val body = response.body?.string().orEmpty()
                        SourceResult.Success(decode(body))
                    }
                    response.code == 404 -> SourceResult.Failure(
                        SourceError.NotFound(SourceKind.INTERNET_ARCHIVE, "Item not found on Internet Archive.")
                    )
                    response.code == 429 -> SourceResult.Failure(
                        SourceError.RateLimited(
                            source = SourceKind.INTERNET_ARCHIVE,
                            message = "Internet Archive rate limit reached.",
                            retryAfterSeconds = response.header("Retry-After")?.toLongOrNull()
                        )
                    )
                    else -> SourceResult.Failure(
                        SourceError.Unavailable(
                            SourceKind.INTERNET_ARCHIVE,
                            "Internet Archive returned HTTP ${response.code}."
                        )
                    )
                }
            }
        } catch (ex: UnknownHostException) {
            SourceResult.Failure(
                SourceError.Network(
                    SourceKind.INTERNET_ARCHIVE,
                    "Internet Archive unreachable: ${ex.message ?: "offline"}",
                    isOffline = true
                )
            )
        } catch (ex: IOException) {
            SourceResult.Failure(
                SourceError.Network(
                    SourceKind.INTERNET_ARCHIVE,
                    "Internet Archive request failed: ${ex.message ?: "IO error"}",
                    isOffline = false
                )
            )
        } catch (ex: SerializationException) {
            SourceResult.Failure(
                SourceError.ParseError(
                    SourceKind.INTERNET_ARCHIVE,
                    "Unexpected Internet Archive response: ${ex.message}"
                )
            )
        }
    }

    private fun selectAudioFile(files: List<ArchiveFileDto>, quality: SourceQualityPreset): ArchiveFileDto? {
        val audioFiles = files.filter { file ->
            val ext = file.name.substringAfterLast('.', "").lowercase(Locale.US)
            ext in SUPPORTED_AUDIO_EXTENSIONS
        }
        if (audioFiles.isEmpty()) return null

        val rankedPredicates: List<(ArchiveFileDto) -> Boolean> = when (quality) {
            SourceQualityPreset.LOSSLESS -> listOf(
                { it.name.endsWith(".flac", ignoreCase = true) },
                { it.format.contains("MP3", ignoreCase = true) || it.name.endsWith(".mp3", ignoreCase = true) },
                { it.name.endsWith(".ogg", ignoreCase = true) || it.name.endsWith(".opus", ignoreCase = true) }
            )
            SourceQualityPreset.DATA_SAVER -> listOf(
                { it.format.contains("64Kbps", ignoreCase = true) || it.name.endsWith("_64kb.mp3", ignoreCase = true) },
                { it.name.endsWith(".ogg", ignoreCase = true) },
                { it.name.endsWith(".mp3", ignoreCase = true) }
            )
            else -> listOf(
                { it.format.contains("VBR MP3", ignoreCase = true) || it.name.endsWith(".mp3", ignoreCase = true) },
                { it.name.endsWith(".ogg", ignoreCase = true) || it.name.endsWith(".m4a", ignoreCase = true) },
                { it.name.endsWith(".flac", ignoreCase = true) }
            )
        }
        return rankedPredicates.firstNotNullOfOrNull { predicate -> audioFiles.firstOrNull(predicate) }
            ?: audioFiles.first()
    }

    private fun buildDownloadUrl(identifier: String, fileName: String): String? {
        val base = "${baseUrl.trimEnd('/')}/download/$identifier".toHttpUrlOrNull()?.newBuilder()
            ?: return null
        fileName.trimStart('/').split('/').forEach { segment ->
            if (segment.isNotEmpty()) base.addPathSegment(segment)
        }
        return base.build().toString()
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://archive.org"
        private const val USER_AGENT = "Vynl/1.0 (https://github.com/Vyxorix)"
        private val SUPPORTED_AUDIO_EXTENSIONS = setOf("mp3", "flac", "ogg", "opus", "m4a", "wav")
    }
}

private fun ArchiveDocDto.toTrackItem(baseUrl: String): TrackItem = TrackItem(
    id = "archive_$identifier",
    title = title.firstText() ?: identifier,
    artist = creator.firstText() ?: "Internet Archive Contributor",
    album = collection.firstText()?.replace("_", " ") ?: "Internet Archive Audio",
    durationSeconds = 0,
    source = SourceKind.INTERNET_ARCHIVE,
    qualityBadge = "Archive Audio",
    artwork = ArtworkKey.AMBER_SLEEVE,
    artworkUrl = "$baseUrl/services/img/$identifier",
    sourceTrackId = identifier,
    licenseNote = licenseUrl.firstText() ?: "Internet Archive · Open Preservation"
)

private fun ArchiveDocDto.toAlbumItem(baseUrl: String): AlbumItem = AlbumItem(
    id = "archive_album_$identifier",
    title = title.firstText() ?: identifier,
    artist = creator.firstText() ?: "Internet Archive",
    year = year.firstText()?.take(4)?.toIntOrNull() ?: 2024,
    trackCount = 1,
    source = SourceKind.INTERNET_ARCHIVE,
    artwork = ArtworkKey.AMBER_SLEEVE,
    artworkUrl = "$baseUrl/services/img/$identifier"
)

private fun ArchiveDocDto.toArtistItem(baseUrl: String): ArtistItem? {
    val name = creator.firstText() ?: return null
    return ArtistItem(
        id = "archive_artist_${name.lowercase(Locale.US).hashCode()}",
        name = name,
        genre = "Internet Archive",
        source = SourceKind.INTERNET_ARCHIVE,
        artwork = ArtworkKey.AMBER_SLEEVE,
        artworkUrl = "$baseUrl/services/img/$identifier"
    )
}

private fun ArchiveFileDto.toMimeType(): String = when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
    "flac" -> "audio/flac"
    "ogg", "opus" -> "audio/ogg"
    "m4a" -> "audio/mp4"
    "wav" -> "audio/wav"
    else -> "audio/mpeg"
}

private fun parseLengthSeconds(raw: String?): Int {
    if (raw.isNullOrBlank()) return 0
    if (':' in raw) {
        val parts = raw.split(':').mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }
    return raw.toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
}
