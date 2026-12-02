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

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.vynl.core.model.BatchTagEditRequest
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface TagWriteResult {
    data class Success(val mediaStoreUpdatedCount: Int) : TagWriteResult
    data class RequiresWritePermission(val intentSender: IntentSender, val pendingRequest: BatchTagEditRequest) :
        TagWriteResult
    data class PartialFailure(val updatedCount: Int, val message: String) : TagWriteResult
}

@Singleton
class LocalAudioTagUpdater @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun updateMediaStoreTags(tracks: List<TrackItem>, request: BatchTagEditRequest): TagWriteResult =
        withContext(Dispatchers.IO) {
            val localTracks = tracks.filter { it.source == SourceKind.LOCAL }
            val values = buildContentValues(request, isSingleTrack = localTracks.size == 1 && tracks.size == 1)
            val uris = if (localTracks.isEmpty() || values.size() == 0) {
                emptyList()
            } else {
                localTracks.mapNotNull(::resolveMediaUri)
            }
            if (uris.isEmpty()) {
                return@withContext TagWriteResult.Success(mediaStoreUpdatedCount = 0)
            }
            applyUpdatesToUris(uris, values, request)
        }

    private fun applyUpdatesToUris(
        uris: List<Uri>,
        values: ContentValues,
        request: BatchTagEditRequest
    ): TagWriteResult {
        var updatedCount = 0
        val deniedUris = mutableListOf<Uri>()
        var recoverableSender: IntentSender? = null

        uris.forEach { uri ->
            try {
                if (context.contentResolver.update(uri, values, null, null) > 0) updatedCount++
            } catch (sec: SecurityException) {
                deniedUris += uri
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    recoverableSender = (sec as? RecoverableSecurityException)?.userAction?.actionIntent?.intentSender
                        ?: recoverableSender
                }
            } catch (_: IllegalArgumentException) {
                // Non-modifiable column or removed file; Room metadata remains updated.
            }
        }

        if (deniedUris.isEmpty()) return TagWriteResult.Success(mediaStoreUpdatedCount = updatedCount)
        return resolveWriteDenial(deniedUris, recoverableSender, updatedCount, request)
    }

    private fun resolveWriteDenial(
        deniedUris: List<Uri>,
        recoverableSender: IntentSender?,
        updatedCount: Int,
        request: BatchTagEditRequest
    ): TagWriteResult {
        val sender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                MediaStore.createWriteRequest(context.contentResolver, deniedUris).intentSender
            }.getOrNull()
        } else {
            recoverableSender
        }
        return if (sender != null) {
            TagWriteResult.RequiresWritePermission(intentSender = sender, pendingRequest = request)
        } else {
            TagWriteResult.PartialFailure(
                updatedCount = updatedCount,
                message = "Updated Vynl catalog; Android denied direct file write for ${deniedUris.size} file(s)."
            )
        }
    }

    private fun buildContentValues(request: BatchTagEditRequest, isSingleTrack: Boolean): ContentValues {
        val values = ContentValues()
        if (isSingleTrack) {
            request.title?.trim()?.takeIf { it.isNotEmpty() }?.let {
                values.put(MediaStore.Audio.Media.TITLE, it)
            }
        }
        request.artist?.trim()?.takeIf { it.isNotEmpty() }?.let {
            values.put(MediaStore.Audio.Media.ARTIST, it)
        }
        request.album?.trim()?.takeIf { it.isNotEmpty() }?.let {
            values.put(MediaStore.Audio.Media.ALBUM, it)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            request.genre?.trim()?.takeIf { it.isNotEmpty() }?.let {
                values.put(MediaStore.Audio.Media.GENRE, it)
            }
        }
        return values
    }

    private fun resolveMediaUri(track: TrackItem): Uri? {
        val raw = track.streamUri
        if (!raw.isNullOrBlank() && raw.startsWith("content://")) {
            return runCatching { Uri.parse(raw) }.getOrNull()
        }
        val numericId = track.sourceTrackId.ifBlank { track.id }.removePrefix("local_").toLongOrNull()
            ?: return null
        return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, numericId)
    }
}
