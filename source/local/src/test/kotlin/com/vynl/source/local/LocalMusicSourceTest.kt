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
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceResult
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
class LocalMusicSourceTest {
    private lateinit var app: Application
    private lateinit var source: LocalMusicSource

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        source = LocalMusicSource(app)
    }

    @Test
    fun missingPermissionReportsRequiredStatusSafely() = runTest {
        shadowOf(app).denyPermissions(LocalAudioPermission.requiredPermission())
        val health = source.healthCheck()
        assertFalse(health.isReachable)
        assertTrue(health.message.contains("permission", ignoreCase = true))

        val search = source.search("vinyl")
        assertTrue(search is SourceResult.Failure)
        assertTrue((search as SourceResult.Failure).error is SourceError.Unavailable)
    }

    @Test
    fun grantedPermissionReadsMediaStoreTagsAndResolvesContentUri() = runTest {
        shadowOf(app).grantPermissions(LocalAudioPermission.requiredPermission())
        Robolectric.buildContentProvider(FakeMediaStoreProvider::class.java).create("media")

        val health = source.healthCheck()
        assertTrue(health.isReachable)
        assertTrue(health.message.contains("1 local audio"))

        val res = source.search("Analog", SearchFilter.ALL, 10)
        assertTrue(res is SourceResult.Success)
        val track = (res as SourceResult.Success).data.tracks.single()
        assertEquals("Analog Sunset", track.title)
        assertEquals("Studio Crate", track.artist)
        assertEquals("FLAC · 960kbps", track.qualityBadge)
        assertEquals("Ambient", track.genre)
        assertEquals(SourceKind.LOCAL, track.source)

        val stream = source.resolveStream(track)
        assertTrue(stream is SourceResult.Success)
        assertTrue((stream as SourceResult.Success).data.streamUrl.contains("/audio/media/42"))
    }
}

private class FakeMediaStoreProvider : ContentProvider() {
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
            MediaStore.Audio.Media.BITRATE,
            MediaStore.Audio.Media.GENRE
        )
        return MatrixCursor(cols).apply {
            addRow(
                arrayOf<Any>(
                    42L,
                    "Analog Sunset",
                    "Studio Crate",
                    "Tape Sessions",
                    77L,
                    205_000L,
                    "audio/flac",
                    960_000,
                    "Ambient"
                )
            )
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        0
}
