/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.preferences

import com.vynl.core.data.db.LikedTrackDao
import com.vynl.core.data.db.LikedTrackEntity
import com.vynl.core.data.db.PlaybackQueueDao
import com.vynl.core.data.db.PlaybackQueueEntity
import com.vynl.core.data.db.PlaybackSessionDao
import com.vynl.core.data.db.PlaybackSessionEntity
import com.vynl.core.data.db.SearchHistoryDao
import com.vynl.core.data.db.SearchHistoryEntity
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.RepeatMode
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class PersistedPlaybackSnapshot(
    val queue: List<TrackItem>,
    val currentIndex: Int,
    val positionMs: Long,
    val isPlaying: Boolean,
    val shuffleEnabled: Boolean,
    val repeatMode: RepeatMode,
    val playbackSpeed: Float
)

@Singleton
class PlaybackPersistenceRepository @Inject constructor(
    private val queueDao: PlaybackQueueDao,
    private val sessionDao: PlaybackSessionDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val likedTrackDao: LikedTrackDao
) {
    fun observeSearchHistory(): Flow<List<String>> = searchHistoryDao.observeQueries()

    fun observeLikedTrackIds(): Flow<Set<String>> = likedTrackDao.observeLikedIds().map { it.toSet() }

    suspend fun recordSearchQuery(query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        searchHistoryDao.upsertQuery(
            SearchHistoryEntity(query = cleaned, searchedAtEpochMs = System.currentTimeMillis())
        )
    }

    suspend fun deleteSearchQuery(query: String) {
        searchHistoryDao.deleteQuery(query)
    }

    suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    suspend fun setLiked(trackId: String, liked: Boolean) {
        if (liked) {
            likedTrackDao.like(LikedTrackEntity(trackId = trackId, likedAtEpochMs = System.currentTimeMillis()))
        } else {
            likedTrackDao.unlike(trackId)
        }
    }

    suspend fun saveQueue(queue: List<TrackItem>) {
        val entities = queue.mapIndexed { index, track -> track.toQueueEntity(index) }
        queueDao.replaceQueue(entities)
    }

    suspend fun saveSession(
        currentIndex: Int,
        positionMs: Long,
        isPlaying: Boolean,
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
        playbackSpeed: Float
    ) {
        sessionDao.upsertSession(
            PlaybackSessionEntity(
                id = 1,
                currentIndex = currentIndex.coerceAtLeast(0),
                positionMs = positionMs.coerceAtLeast(0L),
                isPlaying = isPlaying,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode.name,
                playbackSpeed = playbackSpeed.coerceIn(0.5f, 2.5f),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun loadSnapshot(): PersistedPlaybackSnapshot? {
        val queue = queueDao.getQueueSnapshot().map { it.toTrackItem() }
        val session = sessionDao.getSessionSnapshot()
        if (queue.isEmpty() && session == null) return null
        val repeatMode = session?.repeatMode
            ?.let { raw -> RepeatMode.entries.firstOrNull { it.name == raw } }
            ?: RepeatMode.OFF
        return PersistedPlaybackSnapshot(
            queue = queue,
            currentIndex = (session?.currentIndex ?: 0).coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
            positionMs = (session?.positionMs ?: 0L).coerceAtLeast(0L),
            isPlaying = session?.isPlaying ?: false,
            shuffleEnabled = session?.shuffleEnabled ?: false,
            repeatMode = repeatMode,
            playbackSpeed = (session?.playbackSpeed ?: 1.0f).coerceIn(0.5f, 2.5f)
        )
    }
}

private fun TrackItem.toQueueEntity(index: Int): PlaybackQueueEntity = PlaybackQueueEntity(
    positionIndex = index,
    trackId = id,
    sourceKind = source.name,
    sourceTrackId = sourceTrackId,
    title = title,
    artist = artist,
    album = album,
    durationSeconds = durationSeconds,
    qualityBadge = qualityBadge,
    artworkKey = artwork.name,
    artworkUrl = artworkUrl,
    streamUri = streamUri,
    genre = genre,
    isLiked = isLiked,
    isDownloaded = isDownloaded,
    licenseNote = licenseNote
)

private fun PlaybackQueueEntity.toTrackItem(): TrackItem = TrackItem(
    id = trackId,
    title = title,
    artist = artist,
    album = album,
    durationSeconds = durationSeconds,
    source = SourceKind.entries.firstOrNull { it.name == sourceKind } ?: SourceKind.AUDIUS,
    qualityBadge = qualityBadge,
    artwork = ArtworkKey.entries.firstOrNull { it.name == artworkKey } ?: ArtworkKey.AMBER_SLEEVE,
    artworkUrl = artworkUrl,
    sourceTrackId = sourceTrackId,
    streamUri = streamUri,
    genre = genre,
    isLiked = isLiked,
    isDownloaded = isDownloaded,
    licenseNote = licenseNote
)
