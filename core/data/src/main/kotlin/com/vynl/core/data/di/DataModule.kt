/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.vynl.core.data.db.FollowedArtistDao
import com.vynl.core.data.db.LibraryTrackDao
import com.vynl.core.data.db.LikedTrackDao
import com.vynl.core.data.db.ListeningHistoryDao
import com.vynl.core.data.db.LocalPlaylistDao
import com.vynl.core.data.db.LocalProfileDao
import com.vynl.core.data.db.PlaybackQueueDao
import com.vynl.core.data.db.PlaybackSessionDao
import com.vynl.core.data.db.PlaylistTrackDao
import com.vynl.core.data.db.SavedAlbumDao
import com.vynl.core.data.db.SearchHistoryDao
import com.vynl.core.data.db.SourcePreferenceDao
import com.vynl.core.data.db.VynlDatabase
import com.vynl.core.data.preferences.SourceSettingsRepository
import com.vynl.core.source.SourceConfigProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.vynlDataStore: DataStore<Preferences> by preferencesDataStore(name = "vynl_prefs")

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> = context.vynlDataStore

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VynlDatabase = Room.databaseBuilder(
        context,
        VynlDatabase::class.java,
        "vynl.db"
    )
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    @Provides
    fun provideLocalProfileDao(db: VynlDatabase): LocalProfileDao = db.localProfileDao()

    @Provides
    fun provideSourcePreferenceDao(db: VynlDatabase): SourcePreferenceDao = db.sourcePreferenceDao()

    @Provides
    fun provideLocalPlaylistDao(db: VynlDatabase): LocalPlaylistDao = db.localPlaylistDao()

    @Provides
    fun provideLibraryTrackDao(db: VynlDatabase): LibraryTrackDao = db.libraryTrackDao()

    @Provides
    fun providePlaylistTrackDao(db: VynlDatabase): PlaylistTrackDao = db.playlistTrackDao()

    @Provides
    fun provideSavedAlbumDao(db: VynlDatabase): SavedAlbumDao = db.savedAlbumDao()

    @Provides
    fun provideFollowedArtistDao(db: VynlDatabase): FollowedArtistDao = db.followedArtistDao()

    @Provides
    fun provideListeningHistoryDao(db: VynlDatabase): ListeningHistoryDao = db.listeningHistoryDao()

    @Provides
    fun providePlaybackQueueDao(db: VynlDatabase): PlaybackQueueDao = db.playbackQueueDao()

    @Provides
    fun providePlaybackSessionDao(db: VynlDatabase): PlaybackSessionDao = db.playbackSessionDao()

    @Provides
    fun provideSearchHistoryDao(db: VynlDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    fun provideLikedTrackDao(db: VynlDatabase): LikedTrackDao = db.likedTrackDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindingsModule {
    @Binds
    abstract fun bindSourceConfigProvider(impl: SourceSettingsRepository): SourceConfigProvider
}
