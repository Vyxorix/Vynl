/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.audius

import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AudiusMusicSourceTest {

    private lateinit var server: MockWebServer
    private lateinit var source: AudiusMusicSource
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val baseUrl = server.url("/").toString().trimEnd('/')
        val client = AudiusDiscoveryClient(
            httpClient = OkHttpClient(),
            json = json,
            gatewayUrl = "$baseUrl/gateway",
            fallbackHosts = listOf(baseUrl)
        )
        source = AudiusMusicSource(client = client, json = json)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun searchMapsTracksArtistsAlbumsAndPlaylists() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/gateway") -> MockResponse().setBody("""{"data":["$baseUrl"]}""")
                    path.startsWith("/v1/tracks/search") -> MockResponse().setBody(
                        """
                        {
                          "data": [
                            {
                              "id": "D7g5W",
                              "title": "Analog Drift",
                              "duration": 215,
                              "genre": "Electronic",
                              "release_date": "2025-11-01",
                              "is_streamable": true,
                              "artwork": {"480x480": "https://cdn.audius.test/art.jpg"},
                              "user": {"id": "u1", "name": "Kaito", "handle": "kaito"}
                            }
                          ]
                        }
                        """.trimIndent()
                    )
                    path.startsWith("/v1/users/search") -> MockResponse().setBody(
                        """
                        {
                          "data": [
                            {
                              "id": "u1",
                              "name": "Kaito",
                              "handle": "kaito",
                              "location": "Tokyo",
                              "track_count": 14,
                              "profile_picture": {"480x480": "https://cdn.audius.test/user.jpg"}
                            }
                          ]
                        }
                        """.trimIndent()
                    )
                    path.startsWith("/v1/playlists/search") -> MockResponse().setBody(
                        """
                        {
                          "data": [
                            {
                              "id": "al1",
                              "playlist_name": "Late Session",
                              "is_album": true,
                              "release_date": "2024-06-10",
                              "user": {"id": "u1", "name": "Kaito"},
                              "playlist_contents": [{"track_id": "D7g5W"}]
                            },
                            {
                              "id": "pl1",
                              "playlist_name": "Night Tapes",
                              "is_album": false,
                              "user": {"id": "u2", "name": "Nadia"},
                              "playlist_contents": [{"track_id": "D7g5W"}, {"track_id": "X9"}]
                            }
                          ]
                        }
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val result = source.search(query = "Analog", filter = SearchFilter.ALL)
        assertTrue(result is SourceResult.Success)
        val data = (result as SourceResult.Success).data
        assertEquals(1, data.tracks.size)
        assertEquals("D7g5W", data.tracks.first().sourceTrackId)
        assertEquals(SourceKind.AUDIUS, data.tracks.first().source)
        assertEquals("https://cdn.audius.test/art.jpg", data.tracks.first().artworkUrl)
        assertEquals(1, data.artists.size)
        assertEquals("Kaito", data.artists.first().name)
        assertEquals(1, data.albums.size)
        assertEquals("Late Session", data.albums.first().title)
        assertEquals(1, data.playlists.size)
        assertEquals("Night Tapes", data.playlists.first().title)
    }

    @Test
    fun resolveStreamFollowsRedirectLocationHeader() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/gateway") -> MockResponse().setBody("""{"data":["$baseUrl"]}""")
                    path.startsWith("/v1/tracks/D7g5W/stream") -> MockResponse()
                        .setResponseCode(302)
                        .addHeader("Location", "https://content.audius.test/stream/D7g5W.mp3")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val lookupRes = source.lookupTrack("D7g5W")
        assertTrue(lookupRes is SourceResult.Failure)

        val streamRes = source.resolveStream(
            com.vynl.core.model.TrackItem(
                id = "audius_D7g5W",
                title = "Analog Drift",
                artist = "Kaito",
                album = "Electronic",
                durationSeconds = 215,
                source = SourceKind.AUDIUS,
                qualityBadge = "320 kbps",
                artwork = com.vynl.core.model.ArtworkKey.AMBER_SLEEVE,
                sourceTrackId = "D7g5W"
            )
        )
        assertTrue(streamRes is SourceResult.Success)
        assertEquals(
            "https://content.audius.test/stream/D7g5W.mp3",
            (streamRes as SourceResult.Success).data.streamUrl
        )
    }

    @Test
    fun rateLimitedResponseMapsToRateLimitedError() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/gateway") -> MockResponse().setBody("""{"data":["$baseUrl"]}""")
                    else -> MockResponse()
                        .setResponseCode(429)
                        .addHeader("Retry-After", "15")
                }
            }
        }

        val result = source.fetchTrending(limit = 5)
        assertTrue(result is SourceResult.Failure)
        val err = (result as SourceResult.Failure).error
        assertTrue(err is SourceError.RateLimited)
        assertEquals(15L, (err as SourceError.RateLimited).retryAfterSeconds)
    }
}
