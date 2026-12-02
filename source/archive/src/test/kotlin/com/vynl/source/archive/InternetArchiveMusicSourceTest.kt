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

import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.source.SourceResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InternetArchiveMusicSourceTest {
    private lateinit var server: MockWebServer
    private lateinit var source: InternetArchiveMusicSource

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        source = InternetArchiveMusicSource(
            httpClient = OkHttpClient(),
            json = Json {
                ignoreUnknownKeys = true
                isLenient = true
            },
            baseUrl = server.url("/").toString().trimEnd('/')
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun searchAndResolveMetadataPreferQualityFormat() = runTest {
        val searchPayload = """
            {
              "response": {
                "numFound": 1,
                "docs": [{
                  "identifier": "gd1977-05-08.sbd.hicks.4982.sbeok.shnf",
                  "title": "Grateful Dead Live at Barton Hall, Cornell University on 1977-05-08",
                  "creator": ["Grateful Dead"],
                  "year": "1977",
                  "collection": ["GratefulDead", "etree"],
                  "licenseurl": "https://creativecommons.org/licenses/by-nc-sa/3.0/"
                }]
              }
            }
        """.trimIndent()
        val metadataPayload = """
            {
              "metadata": {
                "identifier": "gd1977-05-08.sbd.hicks.4982.sbeok.shnf",
                "title": "Barton Hall 1977-05-08",
                "creator": "Grateful Dead"
              },
              "files": [
                {"name": "gd77-05-08d1t01.afpk", "format": "Columbia Peaks"},
                {"name": "gd77-05-08d1t01.flac", "format": "Flac", "length": "412.5", "bitrate": "960"},
                {"name": "gd77-05-08d1t01.mp3", "format": "VBR MP3", "length": "412.5", "bitrate": "192"}
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(searchPayload))
        val res = source.search("Cornell 1977", SearchFilter.ALL, 10)
        assertTrue(res is SourceResult.Success)
        val track = (res as SourceResult.Success).data.tracks.single()
        assertEquals(SourceKind.INTERNET_ARCHIVE, track.source)
        assertEquals("Grateful Dead", track.artist)

        server.enqueue(MockResponse().setResponseCode(200).setBody(metadataPayload))
        val lossless = source.resolveStream(track, SourceQualityPreset.LOSSLESS)
        assertTrue(lossless is SourceResult.Success)
        assertTrue((lossless as SourceResult.Success).data.streamUrl.endsWith("/gd77-05-08d1t01.flac"))

        server.enqueue(MockResponse().setResponseCode(200).setBody(metadataPayload))
        val high = source.resolveStream(track, SourceQualityPreset.HIGH)
        assertTrue(high is SourceResult.Success)
        assertTrue((high as SourceResult.Success).data.streamUrl.endsWith("/gd77-05-08d1t01.mp3"))
    }
}
