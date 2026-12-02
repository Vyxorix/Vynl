/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.source

import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceHealthStatus
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.TrackItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSourceRegistryTest {

    @Test
    fun searchMergesDeduplicatesInPriorityOrderAndIsolatesFailingSource() = runTest {
        val primaryTrack = TrackItem(
            id = "subsonic_1",
            title = "Midnight Drift",
            artist = "Kaito",
            album = "Tape",
            durationSeconds = 210,
            source = SourceKind.SUBSONIC,
            qualityBadge = "FLAC",
            artwork = ArtworkKey.COBALT_SLEEVE,
            sourceTrackId = "1"
        )
        val duplicateAudiusTrack = primaryTrack.copy(
            id = "audius_99",
            source = SourceKind.AUDIUS,
            qualityBadge = "320 kbps",
            durationSeconds = 211
        )
        val uniqueAudiusTrack = primaryTrack.copy(
            id = "audius_100",
            title = "Solar Echo",
            source = SourceKind.AUDIUS,
            durationSeconds = 185
        )

        val subsonic = fakeSource(
            kind = SourceKind.SUBSONIC,
            searchResult = SourceResult.Success(SourceSearchResult(tracks = listOf(primaryTrack)))
        )
        val audius = fakeSource(
            kind = SourceKind.AUDIUS,
            searchResult = SourceResult.Success(
                SourceSearchResult(tracks = listOf(duplicateAudiusTrack, uniqueAudiusTrack))
            )
        )
        val crashingArchive = object : MusicSource {
            override val kind: SourceKind = SourceKind.INTERNET_ARCHIVE
            override val capabilities: SourceCapabilities = SourceCapabilities()
            override suspend fun healthCheck(): SourceHealth = error("Probe crash")
            override suspend fun search(
                query: String,
                filter: SearchFilter,
                limit: Int
            ): SourceResult<SourceSearchResult> = error("Simulated source crash")
            override suspend fun lookupTrack(trackId: String): SourceResult<TrackItem> = error("boom")
            override suspend fun resolveStream(track: TrackItem): SourceResult<StreamResolution> = error("boom")
            override suspend fun fetchSuggestions(query: String): SourceResult<List<String>> = error("boom")
            override suspend fun fetchTrending(limit: Int): SourceResult<List<TrackItem>> = error("boom")
        }

        val configs = listOf(
            SourceConfigEntry(SourceKind.SUBSONIC, enabled = true, priorityOrder = 0),
            SourceConfigEntry(SourceKind.AUDIUS, enabled = true, priorityOrder = 1),
            SourceConfigEntry(SourceKind.INTERNET_ARCHIVE, enabled = true, priorityOrder = 2)
        )
        val registry = MusicSourceRegistry(
            sources = setOf(audius, subsonic, crashingArchive),
            configProvider = staticConfigProvider(configs)
        )

        val merged = registry.search(query = "drift", selectedSource = null, filter = SearchFilter.ALL)
        assertTrue(merged is SourceResult.Success)
        val data = (merged as SourceResult.Success).data
        assertEquals(2, data.tracks.size)
        // Higher priority SUBSONIC wins dedup over AUDIUS
        assertEquals(SourceKind.SUBSONIC, data.tracks[0].source)
        assertEquals("Solar Echo", data.tracks[1].title)
        assertEquals(1, data.errors.size)
        assertEquals(SourceKind.INTERNET_ARCHIVE, data.errors.single().source)

        // Health snapshots and error log capture the failure without crashing
        assertEquals(SourceHealthStatus.DEGRADED, registry.healthSnapshots.value[SourceKind.INTERNET_ARCHIVE]?.status)
        assertTrue(registry.errorLogs.value.any { it.source == SourceKind.INTERNET_ARCHIVE })
    }

    @Test
    fun singleSourceFilterQueriesOnlySelectedSource() = runTest {
        val audius = fakeSource(
            kind = SourceKind.AUDIUS,
            searchResult = SourceResult.Success(
                SourceSearchResult(
                    tracks = listOf(
                        TrackItem(
                            id = "a1",
                            title = "Audius One",
                            artist = "Artist",
                            album = "Alb",
                            durationSeconds = 120,
                            source = SourceKind.AUDIUS,
                            qualityBadge = "MP3",
                            artwork = ArtworkKey.AMBER_SLEEVE
                        )
                    )
                )
            )
        )
        val jamendo = fakeSource(
            kind = SourceKind.JAMENDO,
            searchResult = SourceResult.Success(
                SourceSearchResult(
                    tracks = listOf(
                        TrackItem(
                            id = "j1",
                            title = "Jamendo One",
                            artist = "Artist",
                            album = "Alb",
                            durationSeconds = 120,
                            source = SourceKind.JAMENDO,
                            qualityBadge = "MP3",
                            artwork = ArtworkKey.COBALT_SLEEVE
                        )
                    )
                )
            )
        )
        val configs = listOf(
            SourceConfigEntry(SourceKind.AUDIUS, enabled = true, priorityOrder = 0),
            SourceConfigEntry(SourceKind.JAMENDO, enabled = true, priorityOrder = 1)
        )
        val registry = MusicSourceRegistry(setOf(audius, jamendo), staticConfigProvider(configs))

        val res = registry.search(query = "one", selectedSource = SourceKind.JAMENDO)
        assertTrue(res is SourceResult.Success)
        val tracks = (res as SourceResult.Success).data.tracks
        assertEquals(1, tracks.size)
        assertEquals(SourceKind.JAMENDO, tracks.single().source)
    }

    private fun fakeSource(kind: SourceKind, searchResult: SourceResult<SourceSearchResult>): MusicSource =
        object : MusicSource {
            override val kind: SourceKind = kind
            override val capabilities: SourceCapabilities = SourceCapabilities()
            override suspend fun healthCheck() = SourceHealth(kind, true, 12L, "https://test", "OK")
            override suspend fun search(query: String, filter: SearchFilter, limit: Int) = searchResult
            override suspend fun lookupTrack(trackId: String) =
                SourceResult.Failure(SourceError.NotFound(kind, "Not found"))
            override suspend fun resolveStream(track: TrackItem) =
                SourceResult.Success(StreamResolution("https://stream.test/${track.id}.mp3"))
            override suspend fun fetchSuggestions(query: String) = SourceResult.Success(emptyList<String>())
            override suspend fun fetchTrending(limit: Int) = SourceResult.Success(emptyList<TrackItem>())
        }

    private fun staticConfigProvider(configs: List<SourceConfigEntry>): SourceConfigProvider =
        object : SourceConfigProvider {
            override fun observeSourceConfigs(): Flow<List<SourceConfigEntry>> = flowOf(configs)
            override suspend fun getSourceConfigsSnapshot(): List<SourceConfigEntry> = configs
            override suspend fun getQualityPreset(source: SourceKind) = SourceQualityPreset.HIGH
            override suspend fun isSourceEnabled(source: SourceKind): Boolean =
                configs.firstOrNull { it.source == source }?.enabled == true
            override suspend fun isYouTubeNoticeAccepted() = false
            override suspend fun getJamendoClientId(): String? = null
            override suspend fun getActiveSubsonicCredentials(): SubsonicCredentials? = null
        }
}
