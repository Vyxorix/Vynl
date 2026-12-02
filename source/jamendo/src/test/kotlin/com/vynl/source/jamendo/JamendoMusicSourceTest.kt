/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.jamendo

import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.source.SourceConfigProvider
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceResult
import com.vynl.core.source.SubsonicCredentials
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class JamendoMusicSourceTest {
    private lateinit var server: MockWebServer
    private lateinit var source: JamendoMusicSource
    private var configuredClientId: String? = "test_jamendo_client_123"

    private val configProvider = object : SourceConfigProvider {
        override fun observeSourceConfigs(): Flow<List<SourceConfigEntry>> = flowOf(emptyList())
        override suspend fun getSourceConfigsSnapshot(): List<SourceConfigEntry> = emptyList()
        override suspend fun getQualityPreset(source: SourceKind) = SourceQualityPreset.HIGH
        override suspend fun isSourceEnabled(source: SourceKind) = true
        override suspend fun isYouTubeNoticeAccepted() = false
        override suspend fun getJamendoClientId(): String? = configuredClientId
        override suspend fun getActiveSubsonicCredentials(): SubsonicCredentials? = null
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        source = JamendoMusicSource(
            httpClient = OkHttpClient(),
            json = Json {
                ignoreUnknownKeys = true
                isLenient = true
            },
            configProvider = configProvider,
            baseUrl = server.url("/").toString().trimEnd('/')
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun missingClientIdReturnsClearSetupError() = runTest {
        configuredClientId = null
        val health = source.healthCheck()
        assertFalse(health.isReachable)
        assertTrue(health.message.contains("Client ID"))

        val result = source.search("ambient")
        assertTrue(result is SourceResult.Failure)
        assertTrue((result as SourceResult.Failure).error is SourceError.Unavailable)
    }

    @Test
    fun searchAndResolveStreamParseRecordedJamendoPayload() = runTest {
        val tracksPayload = """
            {
              "headers": {"status": "success", "code": 0, "error_message": "", "results_count": 1},
              "results": [{
                "id": "1889042",
                "name": "Nocturnal Horizon",
                "duration": 218,
                "artist_name": "Kiasmos Project",
                "album_name": "Glass Tapes",
                "releasedate": "2024-06-14",
                "audio": "https://prod-1.storage.jamendo.com/?trackid=1889042&format=mp32",
                "audiodownload": "https://prod-1.storage.jamendo.com/download/track/1889042/mp32/",
                "image": "https://usercontent.jamendo.com?type=album&id=501&width=600",
                "license_ccurl": "https://creativecommons.org/licenses/by-nc-sa/4.0/",
                "musicinfo": {"tags": {"genres": ["electronic", "ambient"]}}
              }]
            }
        """.trimIndent()
        val emptyPayload = """{"headers":{"status":"success","code":0},"results":[]}"""
        val recordedPaths = mutableListOf<String>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                synchronized(recordedPaths) { recordedPaths += path }
                val body = if (path.startsWith("/tracks/")) tracksPayload else emptyPayload
                return MockResponse().setResponseCode(200).setBody(body)
            }
        }

        val searchRes = source.search("nocturnal", SearchFilter.ALL, limit = 10)
        assertTrue(searchRes is SourceResult.Success)
        val track = (searchRes as SourceResult.Success).data.tracks.single()
        assertEquals("Nocturnal Horizon", track.title)
        assertEquals("Kiasmos Project", track.artist)
        assertEquals("electronic", track.genre)
        assertEquals("https://creativecommons.org/licenses/by-nc-sa/4.0/", track.licenseNote)

        val stream = source.resolveStream(track, SourceQualityPreset.LOSSLESS)
        assertTrue(stream is SourceResult.Success)
        assertTrue((stream as SourceResult.Success).data.streamUrl.contains("1889042"))
        assertTrue(recordedPaths.any { it.contains("client_id=test_jamendo_client_123") && it.contains("/tracks/") })
    }
}
