/*
 * Vynl YouTube Source Plugin — Separate Standalone Plugin Package
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.plugin.youtube

import java.util.Locale
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

enum class YouTubeClientProfile(val label: String, val userAgent: String, val preferMusicFilter: Boolean) {
    YOUTUBE_MUSIC_WEB_REMIX(
        label = "YT Music Web Remix",
        userAgent = NewPipeOkHttpDownloader.DEFAULT_WEB_UA,
        preferMusicFilter = true
    ),
    YOUTUBE_ANDROID_CLIENT(
        label = "YouTube Android Client",
        userAgent = "com.google.android.youtube/19.45.36 (Linux; U; Android 14) gzip",
        preferMusicFilter = false
    ),
    YOUTUBE_WEB_STANDARD(
        label = "YouTube Web Standard",
        userAgent = NewPipeOkHttpDownloader.DEFAULT_WEB_UA,
        preferMusicFilter = false
    )
}

data class ResolvedAudioCandidate(
    val streamUrl: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val expiresAtEpochMs: Long?
)

data class ResolvedStreamBundle(
    val track: PluginTrackPayload,
    val audioCandidates: List<ResolvedAudioCandidate>
)

interface YouTubeBackend {
    fun initClientProfile(profile: YouTubeClientProfile)
    fun resetResolverSession()
    fun search(
        query: String,
        filter: String,
        limit: Int,
        profile: YouTubeClientProfile
    ): PluginSearchResponsePayload

    fun resolveTrackAndStreams(
        videoIdOrUrl: String,
        profile: YouTubeClientProfile
    ): ResolvedStreamBundle

    fun fetchSuggestions(query: String, profile: YouTubeClientProfile): List<String>
    fun fetchTrending(limit: Int, profile: YouTubeClientProfile): List<PluginTrackPayload>
}

class RealNewPipeYouTubeBackend(
    private val downloader: NewPipeOkHttpDownloader = NewPipeOkHttpDownloader()
) : YouTubeBackend {

    private var initialized = false

    @Synchronized
    override fun initClientProfile(profile: YouTubeClientProfile) {
        downloader.setClientProfileUserAgent(profile.userAgent)
        if (!initialized) {
            NewPipe.init(downloader, Localization(Locale.ENGLISH.language, "US"))
            initialized = true
        }
    }

    @Synchronized
    override fun resetResolverSession() {
        downloader.resetSession()
        initialized = false
        initClientProfile(YouTubeClientProfile.YOUTUBE_MUSIC_WEB_REMIX)
    }

    override fun search(
        query: String,
        filter: String,
        limit: Int,
        profile: YouTubeClientProfile
    ): PluginSearchResponsePayload {
        initClientProfile(profile)
        val service = ServiceList.YouTube
        val contentFilters = resolveContentFilters(filter, profile)
        val linkHandler = service.searchQHFactory.fromQuery(query, contentFilters, "")
        val searchInfo = SearchInfo.getInfo(service, linkHandler)

        val tracks = mutableListOf<PluginTrackPayload>()
        val albums = mutableListOf<PluginAlbumPayload>()
        val artists = mutableListOf<PluginArtistPayload>()
        val playlists = mutableListOf<PluginPlaylistPayload>()

        for (item in searchInfo.relatedItems) {
            when (item.infoType) {
                InfoItem.InfoType.STREAM -> {
                    val streamItem = item as? StreamInfoItem ?: continue
                    val videoId = extractVideoId(streamItem.url) ?: continue
                    tracks.add(
                        PluginTrackPayload(
                            id = videoId,
                            title = streamItem.name.orEmpty().ifBlank { "Untitled" },
                            artist = streamItem.uploaderName.orEmpty().ifBlank { "YouTube Creator" },
                            album = "YouTube Stream",
                            durationSeconds = streamItem.duration.toInt().coerceAtLeast(0),
                            qualityBadge = "YT · STREAM",
                            artworkUrl = bestThumbnailUrl(streamItem.thumbnails),
                            sourceTrackId = videoId,
                            licenseNote = "YouTube · Streaming only"
                        )
                    )
                }
                InfoItem.InfoType.CHANNEL -> {
                    val channel = item as? ChannelInfoItem ?: continue
                    val id = channel.url.substringAfterLast('/').ifBlank { channel.name }
                    artists.add(
                        PluginArtistPayload(
                            id = id,
                            name = channel.name.orEmpty(),
                            genre = "YouTube Channel",
                            artworkUrl = bestThumbnailUrl(channel.thumbnails)
                        )
                    )
                }
                InfoItem.InfoType.PLAYLIST -> {
                    val playlist = item as? PlaylistInfoItem ?: continue
                    val id = playlist.url.substringAfter("list=").ifBlank { playlist.url }
                    val count = playlist.streamCount.toInt().coerceAtLeast(0)
                    val payload = PluginPlaylistPayload(
                        id = id,
                        title = playlist.name.orEmpty(),
                        subtitle = playlist.uploaderName.orEmpty().ifBlank { "YouTube Playlist" },
                        trackCount = count,
                        artworkUrl = bestThumbnailUrl(playlist.thumbnails)
                    )
                    if (filter == "ALBUMS") {
                        albums.add(
                            PluginAlbumPayload(
                                id = id,
                                title = payload.title,
                                artist = payload.subtitle,
                                trackCount = count.coerceAtLeast(1),
                                artworkUrl = payload.artworkUrl
                            )
                        )
                    } else {
                        playlists.add(payload)
                    }
                }
                else -> Unit
            }
        }

        return PluginSearchResponsePayload(
            tracks = tracks.take(limit),
            albums = albums.take(12),
            artists = artists.take(12),
            playlists = playlists.take(12)
        )
    }

    override fun resolveTrackAndStreams(
        videoIdOrUrl: String,
        profile: YouTubeClientProfile
    ): ResolvedStreamBundle {
        initClientProfile(profile)
        val watchUrl = normalizeWatchUrl(videoIdOrUrl)
        val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
        val videoId = extractVideoId(info.url) ?: videoIdOrUrl
        val candidates = info.audioStreams
            .filter { !it.content.isNullOrBlank() }
            .map { audio ->
                val mime = audio.format?.mimeType ?: "audio/mp4"
                val kbps = audio.averageBitrate.takeIf { it > 0 } ?: 128
                ResolvedAudioCandidate(
                    streamUrl = audio.content,
                    mimeType = mime,
                    bitrateKbps = kbps,
                    expiresAtEpochMs = System.currentTimeMillis() + DEFAULT_STREAM_TTL_MS
                )
            }

        val bestBitrate = candidates.maxOfOrNull { it.bitrateKbps }
        val track = PluginTrackPayload(
            id = videoId,
            title = info.name.orEmpty().ifBlank { "YouTube Track" },
            artist = info.uploaderName.orEmpty().ifBlank { "YouTube Creator" },
            album = "YouTube Stream",
            durationSeconds = info.duration.toInt().coerceAtLeast(0),
            qualityBadge = bestBitrate?.let { "OPUS/M4A · ${it}kbps" } ?: "YT · STREAM",
            artworkUrl = bestThumbnailUrl(info.thumbnails),
            sourceTrackId = videoId,
            genre = info.category,
            licenseNote = "YouTube · Streaming only"
        )
        return ResolvedStreamBundle(track = track, audioCandidates = candidates)
    }

    override fun fetchSuggestions(query: String, profile: YouTubeClientProfile): List<String> {
        initClientProfile(profile)
        return ServiceList.YouTube.suggestionExtractor.suggestionList(query)
            .filter { it.isNotBlank() }
            .take(8)
    }

    override fun fetchTrending(limit: Int, profile: YouTubeClientProfile): List<PluginTrackPayload> {
        initClientProfile(profile)
        val kioskList = ServiceList.YouTube.kioskList
        val kioskId = if ("Trending" in kioskList.availableKiosks) {
            "Trending"
        } else {
            kioskList.defaultKioskId
        }
        val extractor = kioskList.getExtractorById(kioskId, null)
        extractor.fetchPage()
        return extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .mapNotNull { item ->
                val videoId = extractVideoId(item.url) ?: return@mapNotNull null
                PluginTrackPayload(
                    id = videoId,
                    title = item.name.orEmpty().ifBlank { "Untitled" },
                    artist = item.uploaderName.orEmpty().ifBlank { "YouTube Creator" },
                    album = "Trending on YouTube",
                    durationSeconds = item.duration.toInt().coerceAtLeast(0),
                    qualityBadge = "YT · STREAM",
                    artworkUrl = bestThumbnailUrl(item.thumbnails),
                    sourceTrackId = videoId,
                    licenseNote = "YouTube · Streaming only"
                )
            }
            .take(limit)
    }

    private fun resolveContentFilters(filter: String, profile: YouTubeClientProfile): List<String> {
        if (!profile.preferMusicFilter) {
            return when (filter.uppercase(Locale.US)) {
                "ARTISTS" -> listOf("channels")
                "PLAYLISTS", "ALBUMS" -> listOf("playlists")
                else -> listOf("videos")
            }
        }
        return when (filter.uppercase(Locale.US)) {
            "SONGS" -> listOf("music_songs")
            "ALBUMS" -> listOf("music_albums")
            "ARTISTS" -> listOf("music_artists")
            "PLAYLISTS" -> listOf("music_playlists")
            else -> listOf("music_songs")
        }
    }

    private fun bestThumbnailUrl(images: List<org.schabi.newpipe.extractor.Image>): String? =
        images.maxByOrNull { it.width * it.height }?.url

    companion object {
        private const val DEFAULT_STREAM_TTL_MS = 5 * 60 * 60 * 1000L

        fun normalizeWatchUrl(videoIdOrUrl: String): String {
            val cleaned = videoIdOrUrl.removePrefix("youtube_").trim()
            return if (cleaned.startsWith("http://") || cleaned.startsWith("https://")) {
                cleaned
            } else {
                "https://www.youtube.com/watch?v=$cleaned"
            }
        }

        fun extractVideoId(url: String?): String? {
            if (url.isNullOrBlank()) return null
            val vParam = url.substringAfter("v=", "").substringBefore('&')
            if (vParam.isNotBlank() && vParam != url) return vParam
            if (url.contains("youtu.be/")) {
                return url.substringAfter("youtu.be/").substringBefore('?').takeIf { it.isNotBlank() }
            }
            return null
        }
    }
}
