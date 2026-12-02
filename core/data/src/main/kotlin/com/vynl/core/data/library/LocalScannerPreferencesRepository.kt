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

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.vynl.core.model.LocalScannerConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class LocalScannerPreferencesRepository @Inject constructor(private val dataStore: DataStore<Preferences>) {
    private val includedFoldersKey = stringSetPreferencesKey("scanner_included_folders")
    private val excludedFoldersKey = stringSetPreferencesKey("scanner_excluded_folders")
    private val watchChangesKey = booleanPreferencesKey("scanner_watch_mediastore")
    private val minDurationKey = intPreferencesKey("scanner_min_duration_sec")
    private val lastScanEpochKey = longPreferencesKey("scanner_last_scan_epoch_ms")
    private val lastScanCountKey = intPreferencesKey("scanner_last_scan_count")
    private val librarySeededKey = booleanPreferencesKey("library_seeded_v3")

    val config: Flow<LocalScannerConfig> = dataStore.data.map { prefs ->
        LocalScannerConfig(
            includedFolders = (prefs[includedFoldersKey] ?: emptySet()).sorted(),
            excludedFolders = (prefs[excludedFoldersKey] ?: emptySet()).sorted(),
            watchMediaStoreChanges = prefs[watchChangesKey] ?: true,
            minDurationSeconds = prefs[minDurationKey] ?: 15,
            lastScanEpochMs = prefs[lastScanEpochKey],
            lastScannedCount = prefs[lastScanCountKey] ?: 0
        )
    }

    suspend fun toggleIncludedFolder(folderPath: String) {
        dataStore.edit { prefs ->
            val included = (prefs[includedFoldersKey] ?: emptySet()).toMutableSet()
            val excluded = (prefs[excludedFoldersKey] ?: emptySet()).toMutableSet()
            if (folderPath in included) {
                included.remove(folderPath)
            } else {
                included.add(folderPath)
                excluded.remove(folderPath)
            }
            prefs[includedFoldersKey] = included
            prefs[excludedFoldersKey] = excluded
        }
    }

    suspend fun toggleExcludedFolder(folderPath: String) {
        dataStore.edit { prefs ->
            val excluded = (prefs[excludedFoldersKey] ?: emptySet()).toMutableSet()
            val included = (prefs[includedFoldersKey] ?: emptySet()).toMutableSet()
            if (folderPath in excluded) {
                excluded.remove(folderPath)
            } else {
                excluded.add(folderPath)
                included.remove(folderPath)
            }
            prefs[excludedFoldersKey] = excluded
            prefs[includedFoldersKey] = included
        }
    }

    suspend fun setWatchMediaStoreChanges(enabled: Boolean) {
        dataStore.edit { it[watchChangesKey] = enabled }
    }

    suspend fun setMinDurationSeconds(seconds: Int) {
        dataStore.edit { it[minDurationKey] = seconds.coerceIn(0, 120) }
    }

    suspend fun recordScanCompleted(count: Int, epochMs: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            prefs[lastScanCountKey] = count
            prefs[lastScanEpochKey] = epochMs
        }
    }

    suspend fun isLibrarySeeded(): Boolean {
        var seeded = false
        dataStore.edit { prefs ->
            seeded = prefs[librarySeededKey] == true
        }
        return seeded
    }

    suspend fun markLibrarySeeded() {
        dataStore.edit { it[librarySeededKey] = true }
    }
}
