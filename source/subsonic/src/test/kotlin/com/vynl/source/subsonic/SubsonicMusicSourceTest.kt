/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.subsonic

import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.SubsonicServerConfig
import com.vynl.core.source.SourceConfigProvider
import com.vynl.core.source.SourceResult
import com.vynl.core.source.SubsonicCredentials
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SubsonicMusicSourceTest {
    private lateinit var server: MockWebServer
    private lateinit var source: SubsonicMusicSource
    private var activeCreds: SubsonicCredentials? = null

    private val configProvider = object : SourceConfigProvider {
        override fun observeSourceConfigs(): Flow<List<SourceConfigEntry>> = flowOf(emptyList())
        override suspend fun getSourceConfigsSnapshot(): List<SourceConfigEntry> = emptyList()
        override suspend fun getQualityPreset(source: SourceKind) = SourceQualityPreset.LOSSLESS
        override suspend fun isSourceEnabled(source: SourceKind) = true
        override suspend fun isYouTubeNoticeAccepted() = false
        override suspend fun getJamendoClientId(): String? = null
        override suspend fun getActiveSubsonicCredentials(): SubsonicCredentials? = activeCreds
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        activeCreds = SubsonicCredentials(
            server = SubsonicServerConfig(
                id = "nav_1",
                displayName = "Home Navidrome",
                baseUrl = server.url("/").toString().trimEnd('/'),
                username = "crate_user",
                isActive = true
            ),
            secretPassword = "super-secret-password"
        )
        source = SubsonicMusicSource(
            httpClient = OkHttpClient(),
            json = Json {
                ignoreUnknownKeys = true
                isLenient = true
            },
            configProvider = configProvider
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun pingAndAuthErrorHandleRecordedNavidromeResponses() = runTest {
        val okPing = """
            {"subsonic-response":{"status":"ok","version":"1.16.1","type":"navidrome","serverVersion":"0.54.3"}}
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(okPing))
        val healthy = source.healthCheck()
        assertTrue(healthy.isReachable)
        assertTrue(healthy.message.contains("navidrome"))

        val pingReq = server.takeRequest()
        assertTrue(pingReq.path.orEmpty().contains("u=crate_user"))
        assertTrue(pingReq.path.orEmpty().contains("t="))
        assertTrue(pingReq.path.orEmpty().contains("s="))
        assertFalse(pingReq.path.orEmpty().contains("super-secret-password"))

        val authFail = """
            {"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":40,"message":"Wrong username or password"}}}
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(authFail))
        val badHealth = source.healthCheck()
        assertFalse(badHealth.isReachable)
        assertTrue(badHealth.message.contains("Wrong username or password"))
    }

    @Test
    fun search3AndResolveStreamBuildLosslessAndTranscodedUrls() = runTest {
        val search3Payload = """
            {
              "subsonic-response": {
                "status": "ok",
                "version": "1.16.1",
                "searchResult3": {
                  "artist": [{"id":"ar-9","name":"Floating Points","albumCount":4,"coverArt":"ar-9"}],
                  "album": [{"id":"al-7","name":"Cascade","artist":"Floating Points","year":2024,"songCount":9,"coverArt":"al-7"}],
                  "song": [{
                    "id":"so-42",
                    "title":"Birth4000",
                    "album":"Cascade",
                    "artist":"Floating Points",
                    "duration":287,
                    "bitRate":1040,
                    "suffix":"flac",
                    "coverArt":"al-7",
                    "genre":"Electronic"
                  }]
                }
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(search3Payload))
        val emptyPlaylists = """{"subsonic-response":{"status":"ok","playlists":{"playlist":[]}}}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(emptyPlaylists))

        val searchRes = source.search("Birth4000", SearchFilter.ALL, 15)
        assertTrue(searchRes is SourceResult.Success)
        val data = (searchRes as SourceResult.Success).data
        assertEquals(1, data.tracks.size)
        val track = data.tracks.single()
        assertEquals("FLAC · 1040kbps", track.qualityBadge)

        val lossless = source.resolveStream(track, SourceQualityPreset.LOSSLESS)
        assertTrue(lossless is SourceResult.Success)
        assertTrue((lossless as SourceResult.Success).data.streamUrl.contains("format=raw"))

        val balanced = source.resolveStream(track, SourceQualityPreset.BALANCED)
        assertTrue(balanced is SourceResult.Success)
        assertTrue((balanced as SourceResult.Success).data.streamUrl.contains("maxBitRate=192"))
    }
}
