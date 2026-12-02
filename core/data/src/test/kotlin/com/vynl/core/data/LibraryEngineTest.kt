/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.vynl.core.data.db.VynlDatabase
import com.vynl.core.data.library.DuplicateDetector
import com.vynl.core.data.library.LibraryRepository
import com.vynl.core.data.library.LocalScannerPreferencesRepository
import com.vynl.core.data.library.PlaylistParserSerializer
import com.vynl.core.data.library.SmartPlaylistEvaluator
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.BatchTagEditRequest
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibrarySort
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.ListeningHistoryEntry
import com.vynl.core.model.PlaylistExportFormat
import com.vynl.core.model.PlaylistImportFormat
import com.vynl.core.model.SmartPlaylistRule
import com.vynl.core.model.SmartPlaylistRuleSet
import com.vynl.core.model.SmartRuleField
import com.vynl.core.model.SmartRuleOperator
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryEngineTest {

    private fun sampleEntry(
        id: String,
        title: String,
        artist: String = "Miles Mono",
        album: String = "Wax Cut",
        genre: String = "Jazz",
        durationSec: Int = 210,
        source: SourceKind = SourceKind.LOCAL,
        quality: String = "FLAC",
        playCount: Int = 2,
        liked: Boolean = false,
        downloaded: Boolean = false,
        lastPlayedMs: Long? = null
    ) = LibraryTrackEntry(
        track = TrackItem(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationSeconds = durationSec,
            source = source,
            qualityBadge = quality,
            artwork = ArtworkKey.AMBER_SLEEVE,
            genre = genre,
            isLiked = liked,
            isDownloaded = downloaded
        ),
        addedAtEpochMs = 1_000L,
        lastPlayedAtEpochMs = lastPlayedMs,
        playCount = playCount,
        isLiked = liked,
        isDownloaded = downloaded
    )

    @Test
    fun smartPlaylistEvaluatorHandlesAndOrNumericBooleanLimitAndAutoPlaylists() {
        val tracks = listOf(
            sampleEntry(
                "t1",
                "Alpha Cut",
                genre = "Ambient",
                durationSec = 240,
                playCount = 9,
                liked = true,
                lastPlayedMs = 900L
            ),
            sampleEntry(
                "t2",
                "Beta Dub",
                genre = "Dub",
                durationSec = 180,
                playCount = 1,
                liked = true,
                lastPlayedMs = 50L
            ),
            sampleEntry("t3", "Gamma Drone", genre = "Ambient", durationSec = 310, playCount = 4, downloaded = true),
            sampleEntry("t4", "Delta Sketch", genre = "Folk", durationSec = 95, playCount = 0, liked = true)
        )

        val andResult = SmartPlaylistEvaluator.evaluate(
            SmartPlaylistRuleSet(
                matchAll = true,
                sortBy = LibrarySort.ALPHABETICAL,
                limit = 5,
                rules = listOf(
                    SmartPlaylistRule("r1", SmartRuleField.GENRE, SmartRuleOperator.CONTAINS, "Ambient"),
                    SmartPlaylistRule("r2", SmartRuleField.DURATION_SECONDS, SmartRuleOperator.GREATER_THAN, "250")
                )
            ),
            tracks
        )
        assertEquals(listOf("t3"), andResult.map { it.track.id })

        val orLimited = SmartPlaylistEvaluator.evaluate(
            SmartPlaylistRuleSet(
                matchAll = false,
                sortBy = LibrarySort.ALPHABETICAL,
                limit = 2,
                rules = listOf(
                    SmartPlaylistRule("r3", SmartRuleField.DOWNLOADED_ONLY, SmartRuleOperator.IS_TRUE),
                    SmartPlaylistRule("r4", SmartRuleField.PLAY_COUNT, SmartRuleOperator.GREATER_THAN, "8")
                )
            ),
            tracks
        )
        assertEquals(listOf("t1", "t3"), orLimited.map { it.track.id })

        val history = listOf(
            ListeningHistoryEntry(1L, tracks[1].track, 500L),
            ListeningHistoryEntry(2L, tracks[0].track, 900L)
        )
        assertEquals(
            listOf("t1", "t2"),
            SmartPlaylistEvaluator.buildAutoPlaylistTracks(AutoPlaylistKind.RECENTLY_PLAYED, tracks, history)
                .map { it.id }
        )
        assertEquals(
            "t1",
            SmartPlaylistEvaluator.buildAutoPlaylistTracks(AutoPlaylistKind.ON_REPEAT, tracks, history)
                .first().id
        )
        assertEquals(
            listOf("t4", "t2"),
            SmartPlaylistEvaluator.buildAutoPlaylistTracks(AutoPlaylistKind.FORGOTTEN_FAVORITES, tracks, history)
                .map { it.id }
        )
    }

    @Test
    fun duplicateDetectorNormalizesRemastersAndRanksHigherQualitySources() {
        val localFlac = sampleEntry(
            id = "dup_local",
            title = "Midnight Velvet (Remastered 2024)",
            artist = "Elena & Quartet",
            durationSec = 212,
            source = SourceKind.LOCAL,
            quality = "FLAC · 24-bit",
            downloaded = true
        )
        val audiusStream = sampleEntry(
            id = "dup_audius",
            title = "Midnight Velvet",
            artist = "Elena & Quartet feat. Sol",
            durationSec = 211,
            source = SourceKind.AUDIUS,
            quality = "320kbps MP3"
        )
        val youtubeStream = sampleEntry(
            id = "dup_yt",
            title = "Midnight Velvet [Live]",
            artist = "Elena & Quartet",
            durationSec = 213,
            source = SourceKind.YOUTUBE,
            quality = "OPUS"
        )
        val distinctTrack = sampleEntry(id = "uniq_1", title = "Dawn Signal", durationSec = 190)

        val groups = DuplicateDetector.findDuplicateGroups(
            listOf(youtubeStream, audiusStream, localFlac, distinctTrack)
        )
        assertEquals(1, groups.size)
        val group = groups.single()
        assertEquals("dup_local", group.recommendedPrimary.track.id)
        assertEquals(3, group.candidates.size)
    }

    @Test
    fun playlistParserSerializerParsesM3uPlsCsvJsonAndRoundTripsExports() {
        val m3u = """
            #EXTM3U
            #PLAYLIST:Crate Test
            #EXTINF:195,Studio Band - Tape Loop
            https://cdn.audius.co/tracks/101/stream
        """.trimIndent()
        val m3uParsed = PlaylistParserSerializer.detectAndParse(m3u, "Fallback")
        assertEquals(PlaylistImportFormat.M3U, m3uParsed.format)
        assertEquals("Crate Test", m3uParsed.playlistTitle)
        assertEquals("Studio Band", m3uParsed.tracks.single().artist)
        assertEquals("Tape Loop", m3uParsed.tracks.single().title)
        assertEquals(SourceKind.AUDIUS, m3uParsed.tracks.single().source)

        val pls = """
            [playlist]
            File1=https://archive.org/download/item1/cut.flac
            Title1=Archive Ensemble - Warm Grain
            Length1=240
            NumberOfEntries=1
        """.trimIndent()
        val plsParsed = PlaylistParserSerializer.detectAndParse(pls, "PLS Import")
        assertEquals(PlaylistImportFormat.PLS, plsParsed.format)
        assertEquals("Warm Grain", plsParsed.tracks.single().title)
        assertEquals(240, plsParsed.tracks.single().durationSeconds)

        val csv = """
            Track Name,Artist Name(s),Album Name,Duration (ms)
            "Solstice, Pt. 1","Mira Cole",Horizon,185000
        """.trimIndent()
        val csvParsed = PlaylistParserSerializer.detectAndParse(csv, "Spotify Export", "csv")
        assertEquals(PlaylistImportFormat.CSV, csvParsed.format)
        assertEquals("Solstice, Pt. 1", csvParsed.tracks.single().title)
        assertEquals("Mira Cole", csvParsed.tracks.single().artist)
        assertEquals(185, csvParsed.tracks.single().durationSeconds)

        val playlist = LibraryPlaylist(id = "ply_x", title = "Roundtrip", description = "Hi-Res", folderName = "Gold")
        val jsonOut = PlaylistParserSerializer.serializeToJson(playlist, csvParsed.tracks, exportedAtEpochMs = 42L)
        val jsonBack = PlaylistParserSerializer.detectAndParse(jsonOut, "Unused")
        assertEquals(PlaylistImportFormat.JSON, jsonBack.format)
        assertEquals("Roundtrip", jsonBack.playlistTitle)
        assertEquals("Gold", jsonBack.folderName)
        assertEquals(1, jsonBack.tracks.size)

        val m3uOut = PlaylistParserSerializer.serializeToM3u(playlist, m3uParsed.tracks)
        val m3uBack = PlaylistParserSerializer.detectAndParse(m3uOut, "Unused")
        assertEquals("Roundtrip", m3uBack.playlistTitle)
        assertEquals("Tape Loop", m3uBack.tracks.single().title)
    }

    @Test
    fun libraryRepositoryCrudReorderingMergeBatchTagAndBulk5200Tracks() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dsFile = File(context.cacheDir, "vynl_lib_test_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { dsFile }
        )
        val db = Room.inMemoryDatabaseBuilder(context, VynlDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = LibraryRepository(
                libraryTrackDao = db.libraryTrackDao(),
                playlistDao = db.localPlaylistDao(),
                playlistTrackDao = db.playlistTrackDao(),
                savedAlbumDao = db.savedAlbumDao(),
                followedArtistDao = db.followedArtistDao(),
                historyDao = db.listeningHistoryDao(),
                likedTrackDao = db.likedTrackDao(),
                scannerPrefs = LocalScannerPreferencesRepository(dataStore)
            )

            val trackA = sampleEntry("t_a", "Evening Glow (Remastered)", quality = "320kbps", liked = true).track
            val trackB = sampleEntry("t_b", "Evening Glow", quality = "FLAC", source = SourceKind.LOCAL).track
            repo.upsertBulkTracks(listOf(trackA, trackB))

            val p1 = repo.createOrUpdatePlaylist(title = "First", initialTrackIds = listOf("t_a"))
            val p2 = repo.createOrUpdatePlaylist(title = "Second", isPinnedToHome = true)
            repo.movePlaylistOrder(1, 0)
            val orderedTitles = repo.observePlaylists().first().map { it.title }
            assertEquals(listOf("Second", "First"), orderedTitles)

            repo.addTracksToPlaylist(p1, listOf(trackB))
            repo.movePlaylistTrack(p1, 1, 0)
            assertEquals(listOf("t_b", "t_a"), repo.observeTracksForPlaylist(p1).first().map { it.track.id })

            val dupGroup = DuplicateDetector.findDuplicateGroups(repo.observeTracks().first()).single()
            repo.mergeDuplicateGroup(dupGroup, keepTrackId = "t_b")
            val postMergeIds = repo.observeTracks().first().map { it.track.id }
            assertEquals(listOf("t_b"), postMergeIds)
            assertEquals(listOf("t_b"), repo.observeTracksForPlaylist(p1).first().map { it.track.id })

            repo.applyBatchTagEdit(
                BatchTagEditRequest(trackIds = listOf("t_b"), artist = "Edited Artist", genre = "Hi-Fi")
            )
            val updated = repo.observeTracks().first().single()
            assertEquals("Edited Artist", updated.track.artist)
            assertEquals("Hi-Fi", updated.track.genre)

            val album =
                AlbumItem(
                    "alb_test",
                    "Night Tape",
                    "Edited Artist",
                    2025,
                    10,
                    SourceKind.LOCAL,
                    ArtworkKey.AMBER_SLEEVE
                )
            val artist = ArtistItem("art_test", "Edited Artist", "Hi-Fi", SourceKind.LOCAL, ArtworkKey.CRIMSON_SLEEVE)
            assertTrue(repo.toggleSaveAlbum(album))
            assertTrue(repo.toggleFollowArtist(artist))
            repo.recordTrackPlayed(updated.track, playedAtEpochMs = 9_999L)
            assertEquals(1, repo.observeListeningHistory().first().size)
            assertFalse(repo.toggleSaveAlbum(album))

            val exportedJson = repo.exportPlaylist(p2, PlaylistExportFormat.JSON)
            assertTrue(exportedJson.contains("Second"))

            // Bulk 5,200+ track scale test
            val bulk = (1..5_200).map { idx ->
                sampleEntry("bulk_$idx", "Bulk Track $idx", artist = "Artist ${idx % 40}").track
            }
            repo.upsertBulkTracks(bulk)
            val allStored = repo.observeTracks().first()
            assertTrue(allStored.size >= 5_201)
        } finally {
            db.close()
            dsFile.delete()
        }
    }
}
