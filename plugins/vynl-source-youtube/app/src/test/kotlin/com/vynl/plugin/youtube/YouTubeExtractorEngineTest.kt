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

import android.os.Bundle
import java.io.IOException
import java.net.UnknownHostException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YouTubeExtractorEngineTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun retriesTransientIoAndFallsBackAcrossClientProfiles() {
        var searchAttempts = 0
        var resetCalls = 0
        val backend = object : YouTubeBackend {
            override fun initClientProfile(profile: YouTubeClientProfile) = Unit
            override fun resetResolverSession() {
                resetCalls++
            }

            override fun search(
                query: String,
                filter: String,
                limit: Int,
                profile: YouTubeClientProfile
            ): PluginSearchResponsePayload {
                searchAttempts++
                return when (profile) {
                    YouTubeClientProfile.YOUTUBE_MUSIC_WEB_REMIX -> throw IOException("Transient timeout")
                    YouTubeClientProfile.YOUTUBE_ANDROID_CLIENT -> PluginSearchResponsePayload(
                        tracks = listOf(
                            PluginTrackPayload(
                                id = "dQw4w9WgXcQ",
                                title = "Midnight Signal",
                                artist = "Kiasmos",
                                album = "YouTube Stream",
                                durationSeconds = 240,
                                qualityBadge = "YT · STREAM"
                            )
                        )
                    )
                    else -> PluginSearchResponsePayload()
                }
            }

            override fun resolveTrackAndStreams(
                videoIdOrUrl: String,
                profile: YouTubeClientProfile
            ): ResolvedStreamBundle = ResolvedStreamBundle(
                track = PluginTrackPayload(
                    id = "dQw4w9WgXcQ",
                    title = "Midnight Signal",
                    artist = "Kiasmos",
                    album = "YouTube Stream",
                    durationSeconds = 240,
                    qualityBadge = "OPUS · 160kbps"
                ),
                audioCandidates = listOf(
                    ResolvedAudioCandidate("https://stream.example/low.m4a", "audio/mp4", 64, 999999L),
                    ResolvedAudioCandidate("https://stream.example/high.webm", "audio/webm", 160, 999999L)
                )
            )

            override fun fetchSuggestions(query: String, profile: YouTubeClientProfile): List<String> =
                listOf("midnight signal")

            override fun fetchTrending(limit: Int, profile: YouTubeClientProfile): List<PluginTrackPayload> =
                emptyList()
        }

        val engine = YouTubeExtractorEngine(backend = backend, sleepFn = {})
        val res = engine.search("midnight", "ALL", 10)
        assertEquals(null, res.error)
        assertEquals(1, res.tracks.size)
        assertEquals(YouTubeClientProfile.YOUTUBE_ANDROID_CLIENT, engine.activeProfile())
        assertTrue(searchAttempts >= 3) // 2 retries on primary + 1 on fallback

        val highStream = engine.resolveStream("dQw4w9WgXcQ", "HIGH")
        assertEquals("https://stream.example/high.webm", highStream.streamUrl)
        assertEquals(160, highStream.bitrateKbps)

        val saverStream = engine.resolveStream("dQw4w9WgXcQ", "DATA_SAVER")
        assertEquals("https://stream.example/low.m4a", saverStream.streamUrl)
        assertEquals(64, saverStream.bitrateKbps)

        val refresh = engine.refreshResolver()
        assertTrue(refresh.ok)
        assertEquals(1, resetCalls)
        assertEquals(YouTubeClientProfile.YOUTUBE_WEB_STANDARD.label, refresh.activeClientProfile)
    }

    @Test
    fun mapsAgeRestrictedRateLimitedParseAndOfflineErrorsClearly() {
        var throwableToThrow: Throwable = AgeRestrictedContentException("Sign in to confirm age")
        val backend = object : YouTubeBackend {
            override fun initClientProfile(profile: YouTubeClientProfile) = Unit
            override fun resetResolverSession() = Unit
            override fun search(
                query: String,
                filter: String,
                limit: Int,
                profile: YouTubeClientProfile
            ): PluginSearchResponsePayload = throw throwableToThrow

            override fun resolveTrackAndStreams(
                videoIdOrUrl: String,
                profile: YouTubeClientProfile
            ): ResolvedStreamBundle = throw throwableToThrow

            override fun fetchSuggestions(query: String, profile: YouTubeClientProfile): List<String> = emptyList()
            override fun fetchTrending(limit: Int, profile: YouTubeClientProfile): List<PluginTrackPayload> = emptyList()
        }

        val engine = YouTubeExtractorEngine(backend = backend, sleepFn = {})

        val ageErr = engine.resolveStream("abc123", "HIGH").error
        assertNotNull(ageErr)
        assertEquals("UNAVAILABLE", ageErr!!.kind)
        assertTrue(ageErr.message.contains("Age-restricted"))

        throwableToThrow = ReCaptchaException("429", "https://youtube.com")
        val rateErr = engine.search("ambient", "ALL", 10).error
        assertEquals("RATE_LIMITED", rateErr?.kind)
        assertEquals(60L, rateErr?.retryAfterSeconds)

        throwableToThrow = UnknownHostException("offline")
        val offlineErr = engine.search("ambient", "ALL", 10).error
        assertEquals("NETWORK_OFFLINE", offlineErr?.kind)

        throwableToThrow = ParsingException("Cipher broken")
        val parseErr = engine.search("ambient", "ALL", 10).error
        assertEquals("PARSE", parseErr?.kind)
        assertTrue(parseErr?.message.orEmpty().contains("Refresh Resolver"))
    }

    @Test
    fun contentProviderExposesStreamingOnlyIpcContract() {
        val backend = object : YouTubeBackend {
            override fun initClientProfile(profile: YouTubeClientProfile) = Unit
            override fun resetResolverSession() = Unit
            override fun search(
                query: String,
                filter: String,
                limit: Int,
                profile: YouTubeClientProfile
            ): PluginSearchResponsePayload = PluginSearchResponsePayload(
                tracks = listOf(
                    PluginTrackPayload(
                        id = "yt_99",
                        title = "Live Modular Set",
                        artist = "Vyxorix Studio",
                        album = "YouTube Stream",
                        durationSeconds = 310,
                        qualityBadge = "YT · STREAM"
                    )
                )
            )

            override fun resolveTrackAndStreams(
                videoIdOrUrl: String,
                profile: YouTubeClientProfile
            ): ResolvedStreamBundle = ResolvedStreamBundle(
                track = PluginTrackPayload(
                    id = "yt_99",
                    title = "Live Modular Set",
                    artist = "Vyxorix Studio",
                    album = "YouTube Stream",
                    durationSeconds = 310,
                    qualityBadge = "OPUS · 128kbps"
                ),
                audioCandidates = listOf(
                    ResolvedAudioCandidate("https://rr1.googlevideo.com/videoplayback?id=99", "audio/webm", 128, 123456L)
                )
            )

            override fun fetchSuggestions(query: String, profile: YouTubeClientProfile): List<String> =
                listOf("live modular")

            override fun fetchTrending(limit: Int, profile: YouTubeClientProfile): List<PluginTrackPayload> =
                listOf(
                    PluginTrackPayload(
                        id = "yt_99",
                        title = "Live Modular Set",
                        artist = "Vyxorix Studio",
                        album = "Trending",
                        durationSeconds = 310,
                        qualityBadge = "YT · STREAM"
                    )
                )
        }

        val controller = Robolectric.buildContentProvider(VynlYouTubePluginProvider::class.java)
            .create("com.vynl.plugin.youtube.provider")
        val provider = controller.get()
        provider.engineProvider = { YouTubeExtractorEngine(backend = backend, sleepFn = {}) }

        val pingBundle = provider.call(PluginContract.METHOD_PING, null, Bundle())
        val health = json.decodeFromString<PluginHealthResponsePayload>(
            pingBundle.getString(PluginContract.KEY_PAYLOAD_JSON).orEmpty()
        )
        assertTrue(health.ok)
        assertTrue(health.streamingOnly)

        val searchExtras = Bundle().apply {
            putString(PluginContract.KEY_QUERY, "modular")
            putString(PluginContract.KEY_FILTER, "ALL")
            putInt(PluginContract.KEY_LIMIT, 10)
        }
        val searchBundle = provider.call(PluginContract.METHOD_SEARCH, null, searchExtras)
        val searchRes = json.decodeFromString<PluginSearchResponsePayload>(
            searchBundle.getString(PluginContract.KEY_PAYLOAD_JSON).orEmpty()
        )
        assertEquals("Live Modular Set", searchRes.tracks.single().title)

        val streamBundle = provider.call(
            PluginContract.METHOD_RESOLVE_STREAM,
            null,
            Bundle().apply {
                putString(PluginContract.KEY_TRACK_ID, "yt_99")
                putString(PluginContract.KEY_QUALITY, "HIGH")
            }
        )
        val streamRes = json.decodeFromString<PluginStreamResponsePayload>(
            streamBundle.getString(PluginContract.KEY_PAYLOAD_JSON).orEmpty()
        )
        assertFalse(streamRes.streamUrl.isNullOrBlank())
        assertTrue(streamRes.streamUrl!!.contains("videoplayback"))
    }
}
