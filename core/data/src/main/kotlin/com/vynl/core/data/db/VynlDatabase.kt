/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_profile")
data class LocalProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String,
    val username: String,
    val createdAtEpochMs: Long
)

@Entity(tableName = "source_preferences")
data class SourcePreferenceEntity(
    @PrimaryKey val sourceId: String,
    val enabled: Boolean,
    val priorityOrder: Int,
    val preferredQuality: String
)

@Entity(
    tableName = "local_playlists",
    indices = [
        Index(value = ["customOrderIndex"]),
        Index(value = ["updatedAtEpochMs"])
    ]
)
data class LocalPlaylistEntity(
    @PrimaryKey val id: String,
    val title: String,
    val folderName: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val description: String = "",
    val coverImageUri: String? = null,
    val isPinnedToHome: Boolean = false,
    val isSmartPlaylist: Boolean = false,
    val smartRulesJson: String? = null,
    val customOrderIndex: Int = 0,
    val lastPlayedAtEpochMs: Long? = null
)

@Entity(
    tableName = "library_tracks",
    indices = [
        Index(value = ["title"]),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["addedAtEpochMs"]),
        Index(value = ["lastPlayedAtEpochMs"]),
        Index(value = ["playCount"]),
        Index(value = ["isLiked"]),
        Index(value = ["isDownloaded"]),
        Index(value = ["sourceKind"]),
        Index(value = ["customOrderIndex"])
    ]
)
data class LibraryTrackEntity(
    @PrimaryKey val trackId: String,
    val sourceKind: String,
    val sourceTrackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val qualityBadge: String,
    val artworkKey: String,
    val artworkUrl: String?,
    val streamUri: String?,
    val genre: String?,
    val licenseNote: String?,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
    val playCount: Int = 0,
    val addedAtEpochMs: Long = 0L,
    val lastPlayedAtEpochMs: Long? = null,
    val customOrderIndex: Int = 0,
    val folderPath: String? = null
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["trackId"]),
        Index(value = ["playlistId", "positionIndex"])
    ]
)
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val positionIndex: Int,
    val addedAtEpochMs: Long
)

@Entity(
    tableName = "saved_albums",
    indices = [
        Index(value = ["title"]),
        Index(value = ["savedAtEpochMs"]),
        Index(value = ["customOrderIndex"])
    ]
)
data class SavedAlbumEntity(
    @PrimaryKey val albumId: String,
    val title: String,
    val artist: String,
    val year: Int,
    val trackCount: Int,
    val sourceKind: String,
    val artworkKey: String,
    val artworkUrl: String?,
    val savedAtEpochMs: Long,
    val lastPlayedAtEpochMs: Long? = null,
    val customOrderIndex: Int = 0
)

@Entity(
    tableName = "followed_artists",
    indices = [
        Index(value = ["name"]),
        Index(value = ["followedAtEpochMs"]),
        Index(value = ["customOrderIndex"])
    ]
)
data class FollowedArtistEntity(
    @PrimaryKey val artistId: String,
    val name: String,
    val genre: String,
    val sourceKind: String,
    val artworkKey: String,
    val artworkUrl: String?,
    val followedAtEpochMs: Long,
    val lastPlayedAtEpochMs: Long? = null,
    val customOrderIndex: Int = 0
)

@Entity(
    tableName = "listening_history",
    indices = [Index(value = ["playedAtEpochMs"])]
)
data class ListeningHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val sourceKind: String,
    val sourceTrackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val qualityBadge: String,
    val artworkKey: String,
    val artworkUrl: String?,
    val streamUri: String?,
    val genre: String?,
    val licenseNote: String?,
    val playedAtEpochMs: Long
)

@Entity(tableName = "playback_queue")
data class PlaybackQueueEntity(
    @PrimaryKey val positionIndex: Int,
    val trackId: String,
    val sourceKind: String,
    val sourceTrackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val qualityBadge: String,
    val artworkKey: String,
    val artworkUrl: String?,
    val streamUri: String?,
    val genre: String?,
    val isLiked: Boolean,
    val isDownloaded: Boolean,
    val licenseNote: String?
)

@Entity(tableName = "playback_session")
data class PlaybackSessionEntity(
    @PrimaryKey val id: Int = 1,
    val currentIndex: Int,
    val positionMs: Long,
    val isPlaying: Boolean,
    val shuffleEnabled: Boolean,
    val repeatMode: String,
    val playbackSpeed: Float,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(@PrimaryKey val query: String, val searchedAtEpochMs: Long)

@Entity(tableName = "liked_tracks")
data class LikedTrackEntity(@PrimaryKey val trackId: String, val likedAtEpochMs: Long)

@Dao
interface LocalProfileDao {
    @Query("SELECT * FROM local_profile WHERE id = 1")
    fun observeProfile(): Flow<LocalProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: LocalProfileEntity)
}

@Dao
interface SourcePreferenceDao {
    @Query("SELECT * FROM source_preferences ORDER BY priorityOrder ASC")
    fun observeSources(): Flow<List<SourcePreferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSources(sources: List<SourcePreferenceEntity>)
}

@Dao
interface LocalPlaylistDao {
    @Query("SELECT * FROM local_playlists ORDER BY customOrderIndex ASC, updatedAtEpochMs DESC")
    fun observePlaylists(): Flow<List<LocalPlaylistEntity>>

    @Query("SELECT * FROM local_playlists ORDER BY customOrderIndex ASC, updatedAtEpochMs DESC")
    suspend fun getAllSnapshots(): List<LocalPlaylistEntity>

    @Query("SELECT * FROM local_playlists WHERE id = :playlistId")
    suspend fun getById(playlistId: String): LocalPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: LocalPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylists(playlists: List<LocalPlaylistEntity>)

    @Query("DELETE FROM local_playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)
}

@Dao
interface LibraryTrackDao {
    @Query("SELECT * FROM library_tracks ORDER BY addedAtEpochMs DESC")
    fun observeAllTracks(): Flow<List<LibraryTrackEntity>>

    @Query("SELECT * FROM library_tracks ORDER BY addedAtEpochMs DESC")
    suspend fun getAllSnapshot(): List<LibraryTrackEntity>

    @Query("SELECT * FROM library_tracks WHERE trackId = :trackId")
    suspend fun getById(trackId: String): LibraryTrackEntity?

    @Query("SELECT * FROM library_tracks WHERE trackId IN (:trackIds)")
    suspend fun getByIds(trackIds: List<String>): List<LibraryTrackEntity>

    @Query("SELECT COUNT(*) FROM library_tracks")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: LibraryTrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<LibraryTrackEntity>)

    @Query("UPDATE library_tracks SET isLiked = :liked WHERE trackId = :trackId")
    suspend fun setLiked(trackId: String, liked: Boolean)

    @Query(
        """
        UPDATE library_tracks
        SET playCount = playCount + 1, lastPlayedAtEpochMs = :playedAtEpochMs
        WHERE trackId = :trackId
        """
    )
    suspend fun recordPlay(trackId: String, playedAtEpochMs: Long)

    @Query("DELETE FROM library_tracks WHERE trackId IN (:trackIds)")
    suspend fun deleteByIds(trackIds: List<String>)
}

@Dao
interface PlaylistTrackDao {
    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, positionIndex ASC")
    fun observeAllCrossRefs(): Flow<List<PlaylistTrackCrossRef>>

    @Query(
        """
        SELECT lt.* FROM library_tracks lt
        INNER JOIN playlist_tracks pt ON lt.trackId = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.positionIndex ASC
        """
    )
    fun observeTracksForPlaylist(playlistId: String): Flow<List<LibraryTrackEntity>>

    @Query(
        """
        SELECT lt.* FROM library_tracks lt
        INNER JOIN playlist_tracks pt ON lt.trackId = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.positionIndex ASC
        """
    )
    suspend fun getTracksForPlaylist(playlistId: String): List<LibraryTrackEntity>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY positionIndex ASC")
    suspend fun getCrossRefsForPlaylist(playlistId: String): List<PlaylistTrackCrossRef>

    @Query("SELECT * FROM playlist_tracks")
    suspend fun getAllCrossRefsSnapshot(): List<PlaylistTrackCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrossRefs(refs: List<PlaylistTrackCrossRef>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deleteAllForPlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun deleteCrossRef(playlistId: String, trackId: String)

    @Query("DELETE FROM playlist_tracks WHERE trackId IN (:trackIds)")
    suspend fun deleteByTrackIds(trackIds: List<String>)

    @Transaction
    suspend fun replacePlaylistCrossRefs(playlistId: String, refs: List<PlaylistTrackCrossRef>) {
        deleteAllForPlaylist(playlistId)
        if (refs.isNotEmpty()) {
            upsertCrossRefs(refs)
        }
    }
}

@Dao
interface SavedAlbumDao {
    @Query("SELECT * FROM saved_albums ORDER BY customOrderIndex ASC, savedAtEpochMs DESC")
    fun observeSavedAlbums(): Flow<List<SavedAlbumEntity>>

    @Query("SELECT * FROM saved_albums")
    suspend fun getAllSnapshot(): List<SavedAlbumEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlbum(album: SavedAlbumEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlbums(albums: List<SavedAlbumEntity>)

    @Query("DELETE FROM saved_albums WHERE albumId = :albumId")
    suspend fun deleteAlbum(albumId: String)
}

@Dao
interface FollowedArtistDao {
    @Query("SELECT * FROM followed_artists ORDER BY customOrderIndex ASC, followedAtEpochMs DESC")
    fun observeFollowedArtists(): Flow<List<FollowedArtistEntity>>

    @Query("SELECT * FROM followed_artists")
    suspend fun getAllSnapshot(): List<FollowedArtistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtist(artist: FollowedArtistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtists(artists: List<FollowedArtistEntity>)

    @Query("DELETE FROM followed_artists WHERE artistId = :artistId")
    suspend fun deleteArtist(artistId: String)
}

@Dao
interface ListeningHistoryDao {
    @Query("SELECT * FROM listening_history ORDER BY playedAtEpochMs DESC LIMIT 200")
    fun observeHistory(): Flow<List<ListeningHistoryEntity>>

    @Insert
    suspend fun insertEntry(entry: ListeningHistoryEntity)

    @Insert
    suspend fun insertEntries(entries: List<ListeningHistoryEntity>)

    @Query("DELETE FROM listening_history")
    suspend fun clearHistory()
}

@Dao
interface PlaybackQueueDao {
    @Query("SELECT * FROM playback_queue ORDER BY positionIndex ASC")
    fun observeQueue(): Flow<List<PlaybackQueueEntity>>

    @Query("SELECT * FROM playback_queue ORDER BY positionIndex ASC")
    suspend fun getQueueSnapshot(): List<PlaybackQueueEntity>

    @Query("DELETE FROM playback_queue")
    suspend fun clearQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PlaybackQueueEntity>)

    @Transaction
    suspend fun replaceQueue(items: List<PlaybackQueueEntity>) {
        clearQueue()
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface PlaybackSessionDao {
    @Query("SELECT * FROM playback_session WHERE id = 1")
    fun observeSession(): Flow<PlaybackSessionEntity?>

    @Query("SELECT * FROM playback_session WHERE id = 1")
    suspend fun getSessionSnapshot(): PlaybackSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: PlaybackSessionEntity)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT query FROM search_history ORDER BY searchedAtEpochMs DESC LIMIT 20")
    fun observeQueries(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuery(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface LikedTrackDao {
    @Query("SELECT trackId FROM liked_tracks")
    fun observeLikedIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun like(entry: LikedTrackEntity)

    @Query("DELETE FROM liked_tracks WHERE trackId = :trackId")
    suspend fun unlike(trackId: String)
}

@Database(
    entities = [
        LocalProfileEntity::class,
        SourcePreferenceEntity::class,
        LocalPlaylistEntity::class,
        LibraryTrackEntity::class,
        PlaylistTrackCrossRef::class,
        SavedAlbumEntity::class,
        FollowedArtistEntity::class,
        ListeningHistoryEntity::class,
        PlaybackQueueEntity::class,
        PlaybackSessionEntity::class,
        SearchHistoryEntity::class,
        LikedTrackEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class VynlDatabase : RoomDatabase() {
    abstract fun localProfileDao(): LocalProfileDao
    abstract fun sourcePreferenceDao(): SourcePreferenceDao
    abstract fun localPlaylistDao(): LocalPlaylistDao
    abstract fun libraryTrackDao(): LibraryTrackDao
    abstract fun playlistTrackDao(): PlaylistTrackDao
    abstract fun savedAlbumDao(): SavedAlbumDao
    abstract fun followedArtistDao(): FollowedArtistDao
    abstract fun listeningHistoryDao(): ListeningHistoryDao
    abstract fun playbackQueueDao(): PlaybackQueueDao
    abstract fun playbackSessionDao(): PlaybackSessionDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun likedTrackDao(): LikedTrackDao
}
