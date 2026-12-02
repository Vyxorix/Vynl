/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.source.local

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.BatchTagEditRequest
import com.vynl.core.model.LocalScannerConfig
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalLibraryScannerTest {

    private lateinit var app: Application
    private lateinit var scanner: LocalLibraryScanner
    private lateinit var tagUpdater: LocalAudioTagUpdater

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        scanner = LocalLibraryScanner(app)
        tagUpdater = LocalAudioTagUpdater(app)
        ScannerTestMediaProvider.shouldThrowSecurity = false
        ScannerTestMediaProvider.updatedCount = 1
    }

    @Test
    fun shouldIncludeFolderRespectsIncludeWhitelistAndExcludePrecedence() {
        val allowAll = LocalScannerConfig()
        assertTrue(scanner.shouldIncludeFolder("Music/Rock/", allowAll))

        val includeMusicOnly = LocalScannerConfig(includedFolders = listOf("Music/"))
        assertTrue(scanner.shouldIncludeFolder("Music/HiRes", includeMusicOnly))
        assertFalse(scanner.shouldIncludeFolder("Downloads/Audio", includeMusicOnly))

        val excludeSubfolder = LocalScannerConfig(
            includedFolders = listOf("Music/"),
            excludedFolders = listOf("Music/VoiceNotes/")
        )
        assertTrue(scanner.shouldIncludeFolder("Music/HiRes/", excludeSubfolder))
        assertFalse(scanner.shouldIncludeFolder("Music/VoiceNotes/", excludeSubfolder))
    }

    @Test
    fun scanWithConfigFiltersFoldersAndMinimumDuration() = runTest {
        shadowOf(app).grantPermissions(LocalAudioPermission.requiredPermission())
        Robolectric.buildContentProvider(ScannerTestMediaProvider::class.java).create("media")

        val result = scanner.scanWithConfig(
            LocalScannerConfig(
                includedFolders = listOf("Music/"),
                excludedFolders = listOf("Podcasts/"),
                minDurationSeconds = 15
            )
        )
        assertTrue(result.isSuccess)
        val scan = result.getOrThrow()
        assertEquals(3, scan.discoveredFolders.size)
        assertEquals(listOf("local_101"), scan.tracks.map { it.id })
        assertEquals("Music/HiRes/", scan.folderByTrackId["local_101"])
    }

    @Test
    fun tagUpdaterHandlesNonLocalNoopAndContentResolverUpdates() = runTest {
        Robolectric.buildContentProvider(ScannerTestMediaProvider::class.java).create("media")

        val remoteTrack = TrackItem(
            id = "aud_1",
            title = "Remote Cut",
            artist = "Artist",
            album = "Album",
            durationSeconds = 180,
            source = SourceKind.AUDIUS,
            qualityBadge = "320kbps",
            artwork = ArtworkKey.AMBER_SLEEVE
        )
        val noop = tagUpdater.updateMediaStoreTags(
            listOf(remoteTrack),
            BatchTagEditRequest(trackIds = listOf("aud_1"), artist = "New Artist")
        )
        assertEquals(TagWriteResult.Success(0), noop)

        val localTrack = remoteTrack.copy(
            id = "local_101",
            source = SourceKind.LOCAL,
            sourceTrackId = "101",
            streamUri = "content://media/external/audio/media/101"
        )
        val ok = tagUpdater.updateMediaStoreTags(
            listOf(localTrack),
            BatchTagEditRequest(trackIds = listOf("local_101"), artist = "Updated Artist", genre = "Ambient")
        )
        assertEquals(TagWriteResult.Success(1), ok)

        ScannerTestMediaProvider.shouldThrowSecurity = true
        val denied = tagUpdater.updateMediaStoreTags(
            listOf(localTrack),
            BatchTagEditRequest(trackIds = listOf("local_101"), album = "Locked Album")
        )
        assertFalse(denied is TagWriteResult.Success)
    }
}

private class ScannerTestMediaProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val cols = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.BITRATE,
            MediaStore.Audio.Media.GENRE
        )
        return MatrixCursor(cols).apply {
            addRow(
                arrayOf<Any>(
                    101L, "Deep Wax", "A. Cole", "Sessions", 11L,
                    210_000L, "audio/flac", "Music/HiRes/", 960_000, "Jazz"
                )
            )
            addRow(
                arrayOf<Any>(
                    102L, "Short Memo", "Self", "Notes", 12L,
                    6_000L, "audio/mp4", "Music/VoiceNotes/", 128_000, "Speech"
                )
            )
            addRow(
                arrayOf<Any>(
                    103L, "Long Pod", "Host", "Show", 13L,
                    400_000L, "audio/mpeg", "Podcasts/", 192_000, "Talk"
                )
            )
        }
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
        if (shouldThrowSecurity) throw SecurityException("Write denied in test")
        return updatedCount
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        var shouldThrowSecurity: Boolean = false
        var updatedCount: Int = 1
    }
}
