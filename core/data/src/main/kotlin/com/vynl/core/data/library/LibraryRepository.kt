/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.library

import com.vynl.core.data.db.FollowedArtistDao
import com.vynl.core.data.db.FollowedArtistEntity
import com.vynl.core.data.db.LibraryTrackDao
import com.vynl.core.data.db.LibraryTrackEntity
import com.vynl.core.data.db.LikedTrackDao
import com.vynl.core.data.db.LikedTrackEntity
import com.vynl.core.data.db.ListeningHistoryDao
import com.vynl.core.data.db.ListeningHistoryEntity
import com.vynl.core.data.db.LocalPlaylistDao
import com.vynl.core.data.db.LocalPlaylistEntity
import com.vynl.core.data.db.PlaylistTrackCrossRef
import com.vynl.core.data.db.PlaylistTrackDao
import com.vynl.core.data.db.SavedAlbumDao
import com.vynl.core.data.db.SavedAlbumEntity
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.BatchTagEditRequest
import com.vynl.core.model.DuplicateTrackGroup
import com.vynl.core.model.FollowedArtistEntry
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.ListeningHistoryEntry
import com.vynl.core.model.PlaylistExportFormat
import com.vynl.core.model.PlaylistImportResult
import com.vynl.core.model.SavedAlbumEntry
import com.vynl.core.model.SmartPlaylistRuleSet
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

@Singleton
class LibraryRepository @Inject constructor(
    private val libraryTrackDao: LibraryTrackDao,
    private val playlistDao: LocalPlaylistDao,
    private val playlistTrackDao: PlaylistTrackDao,
    private val savedAlbumDao: SavedAlbumDao,
    private val followedArtistDao: FollowedArtistDao,
    private val historyDao: ListeningHistoryDao,
    private val likedTrackDao: LikedTrackDao,
    private val scannerPrefs: LocalScannerPreferencesRepository
) {
    private val jsonCodec = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val seedMutex = Mutex()

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            if (scannerPrefs.isLibrarySeeded()) return
            if (libraryTrackDao.countAll() == 0 && playlistDao.getAllSnapshots().isEmpty()) {
                seedInitialCatalog()
            }
            scannerPrefs.markLibrarySeeded()
        }
    }

    fun observeTracks(): Flow<List<LibraryTrackEntry>> = combine(
        libraryTrackDao.observeAllTracks(),
        likedTrackDao.observeLikedIds()
    ) { entities, likedIds ->
        val likedSet = likedIds.toSet()
        entities.map { entity ->
            val liked = entity.isLiked || entity.trackId in likedSet
            entity.toDomain(likedOverride = liked)
        }
    }.flowOn(Dispatchers.Default)

    fun observePlaylists(): Flow<List<LibraryPlaylist>> = combine(
        playlistDao.observePlaylists(),
        playlistTrackDao.observeAllCrossRefs(),
        observeTracks()
    ) { playlists, crossRefs, tracks ->
        val tracksById = tracks.associateBy { it.track.id }
        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        playlists.map { entity ->
            val ruleSet = decodeRuleSet(entity.smartRulesJson)
            val resolvedTracks = if (entity.isSmartPlaylist && ruleSet != null) {
                SmartPlaylistEvaluator.evaluate(ruleSet, tracks)
            } else {
                refsByPlaylist[entity.id].orEmpty().mapNotNull { tracksById[it.trackId] }
            }
            entity.toDomain(ruleSet = ruleSet, resolvedTracks = resolvedTracks)
        }
    }.flowOn(Dispatchers.Default)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observePlaylistById(playlistId: String): Flow<LibraryPlaylist?> = observePlaylists()
        .map { list -> list.firstOrNull { it.id == playlistId } }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTracksForPlaylist(playlistId: String): Flow<List<LibraryTrackEntry>> = playlistDao.observePlaylists()
        .map { list -> list.firstOrNull { it.id == playlistId } }
        .flatMapLatest { playlist ->
            if (playlist == null) {
                flowOf(emptyList())
            } else if (playlist.isSmartPlaylist) {
                val ruleSet = decodeRuleSet(playlist.smartRulesJson) ?: SmartPlaylistRuleSet()
                observeTracks().map { allTracks ->
                    SmartPlaylistEvaluator.evaluate(ruleSet, allTracks)
                }
            } else {
                combine(
                    playlistTrackDao.observeTracksForPlaylist(playlistId),
                    likedTrackDao.observeLikedIds()
                ) { entities, likedIds ->
                    val likedSet = likedIds.toSet()
                    entities.map { entity ->
                        entity.toDomain(likedOverride = entity.isLiked || entity.trackId in likedSet)
                    }
                }
            }
        }.flowOn(Dispatchers.Default)

    fun observeAutoPlaylistTracks(kind: AutoPlaylistKind): Flow<List<TrackItem>> = combine(
        observeTracks(),
        observeListeningHistory()
    ) { tracks, history ->
        SmartPlaylistEvaluator.buildAutoPlaylistTracks(kind, tracks, history)
    }.flowOn(Dispatchers.Default)

    fun observeSavedAlbums(): Flow<List<SavedAlbumEntry>> = savedAlbumDao.observeSavedAlbums()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    fun observeFollowedArtists(): Flow<List<FollowedArtistEntry>> = followedArtistDao.observeFollowedArtists()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    fun observeListeningHistory(): Flow<List<ListeningHistoryEntry>> = historyDao.observeHistory()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    fun observeDuplicateGroups(): Flow<List<DuplicateTrackGroup>> = observeTracks()
        .map { tracks -> DuplicateDetector.findDuplicateGroups(tracks) }
        .flowOn(Dispatchers.Default)

    suspend fun getPlaylistSnapshot(playlistId: String): LibraryPlaylist? = withContext(Dispatchers.IO) {
        val entity = playlistDao.getById(playlistId) ?: return@withContext null
        val ruleSet = decodeRuleSet(entity.smartRulesJson)
        val tracks = if (entity.isSmartPlaylist && ruleSet != null) {
            SmartPlaylistEvaluator.evaluate(
                ruleSet,
                libraryTrackDao.getAllSnapshot().map { it.toDomain() }
            )
        } else {
            playlistTrackDao.getTracksForPlaylist(playlistId).map { it.toDomain() }
        }
        entity.toDomain(ruleSet = ruleSet, resolvedTracks = tracks)
    }

    suspend fun createOrUpdatePlaylist(
        playlistId: String? = null,
        title: String,
        description: String = "",
        folderName: String? = null,
        coverImageUri: String? = null,
        isPinnedToHome: Boolean = false,
        isSmartPlaylist: Boolean = false,
        smartRuleSet: SmartPlaylistRuleSet? = null,
        initialTrackIds: List<String> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = playlistId?.let { playlistDao.getById(it) }
        val resolvedId = existing?.id ?: "ply_${UUID.randomUUID().toString().take(8)}"
        val orderIdx = existing?.customOrderIndex ?: playlistDao.getAllSnapshots().size
        val cleanedFolder = folderName?.trim()?.takeIf { it.isNotEmpty() }
        val entity = LocalPlaylistEntity(
            id = resolvedId,
            title = title.trim().ifBlank { "Untitled Playlist" },
            folderName = cleanedFolder,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now,
            description = description.trim(),
            coverImageUri = coverImageUri ?: existing?.coverImageUri,
            isPinnedToHome = isPinnedToHome,
            isSmartPlaylist = isSmartPlaylist,
            smartRulesJson = smartRuleSet?.let { jsonCodec.encodeToString(SmartPlaylistRuleSet.serializer(), it) },
            customOrderIndex = orderIdx,
            lastPlayedAtEpochMs = existing?.lastPlayedAtEpochMs
        )
        playlistDao.upsertPlaylist(entity)
        if (existing == null && initialTrackIds.isNotEmpty() && !isSmartPlaylist) {
            val refs = initialTrackIds.distinct().mapIndexed { index, trackId ->
                PlaylistTrackCrossRef(
                    playlistId = resolvedId,
                    trackId = trackId,
                    positionIndex = index,
                    addedAtEpochMs = now
                )
            }
            playlistTrackDao.upsertCrossRefs(refs)
        }
        resolvedId
    }

    suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        playlistTrackDao.deleteAllForPlaylist(playlistId)
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun togglePinToHome(playlistId: String) = withContext(Dispatchers.IO) {
        val existing = playlistDao.getById(playlistId) ?: return@withContext
        playlistDao.upsertPlaylist(
            existing.copy(
                isPinnedToHome = !existing.isPinnedToHome,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun movePlaylistOrder(fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        val list = playlistDao.getAllSnapshots().toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return@withContext
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        val reindexed = list.mapIndexed { idx, item -> item.copy(customOrderIndex = idx) }
        playlistDao.upsertPlaylists(reindexed)
    }

    suspend fun addTracksToPlaylist(playlistId: String, tracks: List<TrackItem>) = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val existingTracks = libraryTrackDao.getByIds(tracks.map { it.id }).associateBy { it.trackId }
        val toUpsert = tracks.mapIndexed { idx, track ->
            existingTracks[track.id] ?: track.toEntity(addedAtEpochMs = now + idx)
        }
        libraryTrackDao.upsertAll(toUpsert)

        val currentRefs = playlistTrackDao.getCrossRefsForPlaylist(playlistId)
        val existingTrackIds = currentRefs.mapTo(mutableSetOf()) { it.trackId }
        var nextPos = currentRefs.size
        val newRefs = tracks.filter { it.id !in existingTrackIds }.map { track ->
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = track.id,
                positionIndex = nextPos++,
                addedAtEpochMs = now
            )
        }
        if (newRefs.isNotEmpty()) {
            playlistTrackDao.upsertCrossRefs(newRefs)
            playlistDao.getById(playlistId)?.let { playlist ->
                playlistDao.upsertPlaylist(playlist.copy(updatedAtEpochMs = now))
            }
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) = withContext(Dispatchers.IO) {
        playlistTrackDao.deleteCrossRef(playlistId, trackId)
        val remaining = playlistTrackDao.getCrossRefsForPlaylist(playlistId)
            .mapIndexed { idx, ref -> ref.copy(positionIndex = idx) }
        playlistTrackDao.replacePlaylistCrossRefs(playlistId, remaining)
        playlistDao.getById(playlistId)?.let { playlist ->
            playlistDao.upsertPlaylist(playlist.copy(updatedAtEpochMs = System.currentTimeMillis()))
        }
    }

    suspend fun movePlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        val current = playlistTrackDao.getCrossRefsForPlaylist(playlistId).toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return@withContext
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        val reindexed = current.mapIndexed { idx, ref -> ref.copy(positionIndex = idx) }
        playlistTrackDao.replacePlaylistCrossRefs(playlistId, reindexed)
        playlistDao.getById(playlistId)?.let { playlist ->
            playlistDao.upsertPlaylist(playlist.copy(updatedAtEpochMs = System.currentTimeMillis()))
        }
    }

    suspend fun toggleSaveAlbum(album: AlbumItem): Boolean = withContext(Dispatchers.IO) {
        val existing = savedAlbumDao.getAllSnapshot().firstOrNull { it.albumId == album.id }
        if (existing != null) {
            savedAlbumDao.deleteAlbum(album.id)
            false
        } else {
            val now = System.currentTimeMillis()
            val count = savedAlbumDao.getAllSnapshot().size
            savedAlbumDao.upsertAlbum(album.toEntity(savedAtEpochMs = now, orderIndex = count))
            true
        }
    }

    suspend fun toggleFollowArtist(artist: ArtistItem): Boolean = withContext(Dispatchers.IO) {
        val existing = followedArtistDao.getAllSnapshot().firstOrNull { it.artistId == artist.id }
        if (existing != null) {
            followedArtistDao.deleteArtist(artist.id)
            false
        } else {
            val now = System.currentTimeMillis()
            val count = followedArtistDao.getAllSnapshot().size
            followedArtistDao.upsertArtist(artist.toEntity(followedAtEpochMs = now, orderIndex = count))
            true
        }
    }

    suspend fun toggleLikeTrack(track: TrackItem): Boolean = withContext(Dispatchers.IO) {
        val existing = libraryTrackDao.getById(track.id)
        val newLiked = !(existing?.isLiked ?: track.isLiked)
        val now = System.currentTimeMillis()
        if (existing == null) {
            libraryTrackDao.upsertTrack(
                track.copy(isLiked = newLiked).toEntity(addedAtEpochMs = now)
            )
        } else {
            libraryTrackDao.setLiked(track.id, newLiked)
        }
        if (newLiked) {
            likedTrackDao.like(LikedTrackEntity(trackId = track.id, likedAtEpochMs = now))
        } else {
            likedTrackDao.unlike(track.id)
        }
        newLiked
    }

    suspend fun setLikedById(trackId: String, liked: Boolean) = withContext(Dispatchers.IO) {
        libraryTrackDao.setLiked(trackId, liked)
        if (liked) {
            likedTrackDao.like(LikedTrackEntity(trackId = trackId, likedAtEpochMs = System.currentTimeMillis()))
        } else {
            likedTrackDao.unlike(trackId)
        }
    }

    suspend fun recordTrackPlayed(track: TrackItem, playedAtEpochMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            val existing = libraryTrackDao.getById(track.id)
            if (existing == null) {
                libraryTrackDao.upsertTrack(
                    track.toEntity(
                        addedAtEpochMs = playedAtEpochMs,
                        lastPlayedAtEpochMs = playedAtEpochMs,
                        playCount = 1
                    )
                )
            } else {
                libraryTrackDao.recordPlay(track.id, playedAtEpochMs)
            }
            historyDao.insertEntry(
                ListeningHistoryEntity(
                    trackId = track.id,
                    sourceKind = track.source.name,
                    sourceTrackId = track.sourceTrackId,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationSeconds = track.durationSeconds,
                    qualityBadge = track.qualityBadge,
                    artworkKey = track.artwork.name,
                    artworkUrl = track.artworkUrl,
                    streamUri = track.streamUri,
                    genre = track.genre,
                    licenseNote = track.licenseNote,
                    playedAtEpochMs = playedAtEpochMs
                )
            )
        }

    suspend fun clearListeningHistory() = withContext(Dispatchers.IO) {
        historyDao.clearHistory()
    }

    suspend fun upsertBulkTracks(tracks: List<TrackItem>, folderByTrackId: Map<String, String?> = emptyMap()) =
        withContext(Dispatchers.IO) {
            if (tracks.isEmpty()) return@withContext
            val now = System.currentTimeMillis()
            val existingById = libraryTrackDao.getAllSnapshot().associateBy { it.trackId }
            val entities = tracks.mapIndexed { idx, track ->
                val old = existingById[track.id]
                LibraryTrackEntity(
                    trackId = track.id,
                    sourceKind = track.source.name,
                    sourceTrackId = track.sourceTrackId,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationSeconds = track.durationSeconds,
                    qualityBadge = track.qualityBadge,
                    artworkKey = track.artwork.name,
                    artworkUrl = track.artworkUrl,
                    streamUri = track.streamUri,
                    genre = track.genre,
                    licenseNote = track.licenseNote,
                    isLiked = old?.isLiked ?: track.isLiked,
                    isDownloaded = track.isDownloaded || (old?.isDownloaded == true),
                    playCount = old?.playCount ?: 0,
                    addedAtEpochMs = old?.addedAtEpochMs ?: (now - idx),
                    lastPlayedAtEpochMs = old?.lastPlayedAtEpochMs,
                    customOrderIndex = old?.customOrderIndex ?: idx,
                    folderPath = folderByTrackId[track.id] ?: old?.folderPath
                )
            }
            entities.chunked(500).forEach { batch ->
                libraryTrackDao.upsertAll(batch)
            }
        }

    suspend fun mergeDuplicateGroup(
        group: DuplicateTrackGroup,
        keepTrackId: String = group.recommendedPrimary.track.id,
        deleteRemovedTracks: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val keeper = group.candidates.firstOrNull { it.track.id == keepTrackId } ?: group.recommendedPrimary
        val removedIds = group.candidates.map { it.track.id }.filter { it != keeper.track.id }
        if (removedIds.isEmpty()) return@withContext

        val anyLiked = group.candidates.any { it.isLiked }
        val combinedPlays = group.candidates.sumOf { it.playCount }
        val latestPlayed = group.candidates.mapNotNull { it.lastPlayedAtEpochMs }.maxOrNull()

        libraryTrackDao.upsertTrack(
            keeper.track.toEntity(
                addedAtEpochMs = keeper.addedAtEpochMs,
                lastPlayedAtEpochMs = latestPlayed,
                playCount = combinedPlays,
                customOrderIndex = keeper.customOrderIndex,
                folderPath = keeper.folderPath
            ).copy(isLiked = anyLiked, isDownloaded = keeper.isDownloaded)
        )
        if (anyLiked) {
            likedTrackDao.like(LikedTrackEntity(trackId = keeper.track.id, likedAtEpochMs = System.currentTimeMillis()))
        }

        // Re-point any playlist cross-references from duplicate IDs to the keeper cleanly
        val allRefs = playlistTrackDao.getAllCrossRefsSnapshot().groupBy { it.playlistId }
        allRefs.forEach { (playlistId, refs) ->
            val touched = refs.any { it.trackId in removedIds }
            if (touched) {
                val mapped = refs.map { ref ->
                    if (ref.trackId in removedIds) ref.copy(trackId = keeper.track.id) else ref
                }.distinctBy { it.trackId }
                    .mapIndexed { idx, ref -> ref.copy(positionIndex = idx) }
                playlistTrackDao.replacePlaylistCrossRefs(playlistId, mapped)
            }
        }

        if (deleteRemovedTracks) {
            removedIds.forEach { likedTrackDao.unlike(it) }
            libraryTrackDao.deleteByIds(removedIds)
        }
    }

    suspend fun applyBatchTagEdit(request: BatchTagEditRequest): List<LibraryTrackEntry> = withContext(Dispatchers.IO) {
        if (request.trackIds.isEmpty()) return@withContext emptyList()
        val existing = libraryTrackDao.getByIds(request.trackIds)
        if (existing.isEmpty()) return@withContext emptyList()

        val newTitle = request.title?.trim()?.takeIf { it.isNotEmpty() }
        val newArtist = request.artist?.trim()?.takeIf { it.isNotEmpty() }
        val newAlbum = request.album?.trim()?.takeIf { it.isNotEmpty() }
        val newGenre = request.genre?.trim()?.takeIf { it.isNotEmpty() }

        val updated = existing.map { entity ->
            entity.copy(
                title = if (existing.size == 1 && newTitle != null) newTitle else entity.title,
                artist = newArtist ?: entity.artist,
                album = newAlbum ?: entity.album,
                genre = newGenre ?: entity.genre
            )
        }
        libraryTrackDao.upsertAll(updated)
        updated.map { it.toDomain() }
    }

    suspend fun importPlaylist(result: PlaylistImportResult): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        upsertBulkTracks(result.tracks)
        val playlistId = createOrUpdatePlaylist(
            title = result.playlistTitle,
            description = result.description.ifBlank {
                "Imported from ${result.format.label} (${result.tracks.size} tracks)"
            },
            folderName = result.folderName ?: "Imported",
            initialTrackIds = result.tracks.map { it.id }
        )
        playlistDao.getById(playlistId)?.let { playlist ->
            playlistDao.upsertPlaylist(playlist.copy(updatedAtEpochMs = now))
        }
        playlistId
    }

    suspend fun exportPlaylist(playlistId: String, format: PlaylistExportFormat): String = withContext(Dispatchers.IO) {
        val playlist = getPlaylistSnapshot(playlistId)
            ?: LibraryPlaylist(id = playlistId, title = "Vynl Playlist")
        val tracks = if (playlist.isSmartPlaylist && playlist.smartRuleSet != null) {
            SmartPlaylistEvaluator.evaluate(
                playlist.smartRuleSet!!,
                libraryTrackDao.getAllSnapshot().map { it.toDomain() }
            ).map { it.track }
        } else {
            playlistTrackDao.getTracksForPlaylist(playlistId).map { it.toDomain().track }
        }
        when (format) {
            PlaylistExportFormat.JSON -> PlaylistParserSerializer.serializeToJson(playlist, tracks)
            PlaylistExportFormat.M3U -> PlaylistParserSerializer.serializeToM3u(playlist, tracks)
        }
    }

    private suspend fun seedInitialCatalog() {
        val now = System.currentTimeMillis()
        val trackEntities = VynlShowcaseCatalog.tracks.mapIndexed { idx, track ->
            track.toEntity(
                addedAtEpochMs = now - (idx * 60_000L),
                lastPlayedAtEpochMs = if (idx < 3) now - (idx * 300_000L) else null,
                playCount = when (idx) {
                    0 -> 7
                    1 -> 5
                    2 -> 3
                    else -> 1
                },
                customOrderIndex = idx
            )
        }
        libraryTrackDao.upsertAll(trackEntities)
        trackEntities.filter { it.isLiked }.forEach { liked ->
            likedTrackDao.like(LikedTrackEntity(trackId = liked.trackId, likedAtEpochMs = now))
        }

        val playlists = listOf(
            LocalPlaylistEntity(
                id = "ply_01",
                title = "Late Night Turntable",
                folderName = "Evening",
                createdAtEpochMs = now - 86_400_000L,
                updatedAtEpochMs = now - 3_600_000L,
                description = "Warm nocturnal sleeve rotation",
                isPinnedToHome = true,
                customOrderIndex = 0
            ),
            LocalPlaylistEntity(
                id = "ply_02",
                title = "Subsonic Lossless",
                folderName = "Hi-Res",
                createdAtEpochMs = now - 172_800_000L,
                updatedAtEpochMs = now - 7_200_000L,
                description = "24-bit FLAC and archival WAV masters",
                isPinnedToHome = true,
                customOrderIndex = 1
            ),
            LocalPlaylistEntity(
                id = "ply_03",
                title = "Wax & Tape Cuts",
                folderName = "Independent",
                createdAtEpochMs = now - 259_200_000L,
                updatedAtEpochMs = now - 14_400_000L,
                description = "Independent Creative Commons pressings",
                isPinnedToHome = false,
                customOrderIndex = 2
            ),
            LocalPlaylistEntity(
                id = "ply_04",
                title = "Lossless Favorites",
                folderName = "Smart",
                createdAtEpochMs = now - 40_000_000L,
                updatedAtEpochMs = now - 1_800_000L,
                description = "Auto-curated high-bitrate liked cuts",
                isPinnedToHome = true,
                isSmartPlaylist = true,
                smartRulesJson = jsonCodec.encodeToString(
                    SmartPlaylistRuleSet.serializer(),
                    SmartPlaylistRuleSet(
                        matchAll = true,
                        limit = 50,
                        rules = listOf(
                            com.vynl.core.model.SmartPlaylistRule(
                                id = "seed_rule_liked",
                                field = com.vynl.core.model.SmartRuleField.LIKED_ONLY,
                                operator = com.vynl.core.model.SmartRuleOperator.IS_TRUE
                            )
                        )
                    )
                ),
                customOrderIndex = 3
            )
        )
        playlistDao.upsertPlaylists(playlists)

        val crossRefs = listOf(
            PlaylistTrackCrossRef("ply_01", "trk_01", 0, now),
            PlaylistTrackCrossRef("ply_01", "trk_02", 1, now),
            PlaylistTrackCrossRef("ply_01", "trk_05", 2, now),
            PlaylistTrackCrossRef("ply_02", "trk_01", 0, now),
            PlaylistTrackCrossRef("ply_02", "trk_04", 1, now),
            PlaylistTrackCrossRef("ply_02", "trk_05", 2, now),
            PlaylistTrackCrossRef("ply_03", "trk_02", 0, now),
            PlaylistTrackCrossRef("ply_03", "trk_03", 1, now),
            PlaylistTrackCrossRef("ply_03", "trk_06", 2, now)
        )
        playlistTrackDao.upsertCrossRefs(crossRefs)

        savedAlbumDao.upsertAlbums(
            VynlShowcaseCatalog.albums.mapIndexed { idx, album ->
                album.toEntity(savedAtEpochMs = now - idx * 50_000L, orderIndex = idx)
            }
        )
        followedArtistDao.upsertArtists(
            VynlShowcaseCatalog.artists.mapIndexed { idx, artist ->
                artist.toEntity(followedAtEpochMs = now - idx * 50_000L, orderIndex = idx)
            }
        )
        historyDao.insertEntries(
            VynlShowcaseCatalog.tracks.take(4).mapIndexed { idx, track ->
                ListeningHistoryEntity(
                    trackId = track.id,
                    sourceKind = track.source.name,
                    sourceTrackId = track.sourceTrackId,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationSeconds = track.durationSeconds,
                    qualityBadge = track.qualityBadge,
                    artworkKey = track.artwork.name,
                    artworkUrl = track.artworkUrl,
                    streamUri = track.streamUri,
                    genre = track.genre,
                    licenseNote = track.licenseNote,
                    playedAtEpochMs = now - idx * 600_000L
                )
            }
        )
    }

    private fun decodeRuleSet(raw: String?): SmartPlaylistRuleSet? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            jsonCodec.decodeFromString(SmartPlaylistRuleSet.serializer(), raw)
        }.getOrNull()
    }
}

private fun TrackItem.toEntity(
    addedAtEpochMs: Long,
    lastPlayedAtEpochMs: Long? = null,
    playCount: Int = 0,
    customOrderIndex: Int = 0,
    folderPath: String? = null
): LibraryTrackEntity = LibraryTrackEntity(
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
    licenseNote = licenseNote,
    isLiked = isLiked,
    isDownloaded = isDownloaded,
    playCount = playCount,
    addedAtEpochMs = addedAtEpochMs,
    lastPlayedAtEpochMs = lastPlayedAtEpochMs,
    customOrderIndex = customOrderIndex,
    folderPath = folderPath
)

private fun LibraryTrackEntity.toDomain(likedOverride: Boolean? = null): LibraryTrackEntry {
    val resolvedLiked = likedOverride ?: isLiked
    val resolvedSource = SourceKind.entries.firstOrNull { it.name == sourceKind } ?: SourceKind.LOCAL
    val resolvedArt = ArtworkKey.entries.firstOrNull { it.name == artworkKey } ?: ArtworkKey.AMBER_SLEEVE
    return LibraryTrackEntry(
        track = TrackItem(
            id = trackId,
            title = title,
            artist = artist,
            album = album,
            durationSeconds = durationSeconds,
            source = resolvedSource,
            qualityBadge = qualityBadge,
            artwork = resolvedArt,
            artworkUrl = artworkUrl,
            sourceTrackId = sourceTrackId,
            streamUri = streamUri,
            genre = genre,
            isLiked = resolvedLiked,
            isDownloaded = isDownloaded,
            licenseNote = licenseNote
        ),
        addedAtEpochMs = addedAtEpochMs,
        lastPlayedAtEpochMs = lastPlayedAtEpochMs,
        playCount = playCount,
        isLiked = resolvedLiked,
        isDownloaded = isDownloaded,
        customOrderIndex = customOrderIndex,
        folderPath = folderPath
    )
}

private fun LocalPlaylistEntity.toDomain(
    ruleSet: SmartPlaylistRuleSet?,
    resolvedTracks: List<LibraryTrackEntry>
): LibraryPlaylist = LibraryPlaylist(
    id = id,
    title = title,
    description = description,
    folderName = folderName,
    coverImageUri = coverImageUri,
    collageArtworkKeys = resolvedTracks.take(4).map { it.track.artwork },
    collageArtworkUrls = resolvedTracks.take(4).map { it.track.artworkUrl },
    isPinnedToHome = isPinnedToHome,
    isSmartPlaylist = isSmartPlaylist,
    smartRuleSet = ruleSet,
    customOrderIndex = customOrderIndex,
    trackCount = resolvedTracks.size,
    totalDurationSeconds = resolvedTracks.sumOf { it.track.durationSeconds },
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    lastPlayedAtEpochMs = lastPlayedAtEpochMs
)

private fun AlbumItem.toEntity(savedAtEpochMs: Long, orderIndex: Int): SavedAlbumEntity = SavedAlbumEntity(
    albumId = id,
    title = title,
    artist = artist,
    year = year,
    trackCount = trackCount,
    sourceKind = source.name,
    artworkKey = artwork.name,
    artworkUrl = artworkUrl,
    savedAtEpochMs = savedAtEpochMs,
    customOrderIndex = orderIndex
)

private fun SavedAlbumEntity.toDomain(): SavedAlbumEntry = SavedAlbumEntry(
    album = AlbumItem(
        id = albumId,
        title = title,
        artist = artist,
        year = year,
        trackCount = trackCount,
        source = SourceKind.entries.firstOrNull { it.name == sourceKind } ?: SourceKind.LOCAL,
        artwork = ArtworkKey.entries.firstOrNull { it.name == artworkKey } ?: ArtworkKey.AMBER_SLEEVE,
        artworkUrl = artworkUrl
    ),
    savedAtEpochMs = savedAtEpochMs,
    lastPlayedAtEpochMs = lastPlayedAtEpochMs,
    customOrderIndex = customOrderIndex
)

private fun ArtistItem.toEntity(followedAtEpochMs: Long, orderIndex: Int): FollowedArtistEntity = FollowedArtistEntity(
    artistId = id,
    name = name,
    genre = genre,
    sourceKind = source.name,
    artworkKey = artwork.name,
    artworkUrl = artworkUrl,
    followedAtEpochMs = followedAtEpochMs,
    customOrderIndex = orderIndex
)

private fun FollowedArtistEntity.toDomain(): FollowedArtistEntry = FollowedArtistEntry(
    artist = ArtistItem(
        id = artistId,
        name = name,
        genre = genre,
        source = SourceKind.entries.firstOrNull { it.name == sourceKind } ?: SourceKind.LOCAL,
        artwork = ArtworkKey.entries.firstOrNull { it.name == artworkKey } ?: ArtworkKey.AMBER_SLEEVE,
        artworkUrl = artworkUrl
    ),
    followedAtEpochMs = followedAtEpochMs,
    lastPlayedAtEpochMs = lastPlayedAtEpochMs,
    customOrderIndex = customOrderIndex
)

private fun ListeningHistoryEntity.toDomain(): ListeningHistoryEntry = ListeningHistoryEntry(
    id = id,
    track = TrackItem(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationSeconds = durationSeconds,
        source = SourceKind.entries.firstOrNull { it.name == sourceKind } ?: SourceKind.LOCAL,
        qualityBadge = qualityBadge,
        artwork = ArtworkKey.entries.firstOrNull { it.name == artworkKey } ?: ArtworkKey.AMBER_SLEEVE,
        artworkUrl = artworkUrl,
        sourceTrackId = sourceTrackId,
        streamUri = streamUri,
        genre = genre,
        licenseNote = licenseNote
    ),
    playedAtEpochMs = playedAtEpochMs
)
