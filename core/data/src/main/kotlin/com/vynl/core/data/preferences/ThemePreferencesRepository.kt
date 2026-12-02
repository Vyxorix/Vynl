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

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.vynl.core.model.AudioFocusMode
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.UiDensity
import com.vynl.core.model.VynlPaletteId
import com.vynl.core.model.VynlThemeConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class VynlAppPreferences(
    val themeConfig: VynlThemeConfig = VynlThemeConfig(),
    val discoveryEnabled: Boolean = true,
    val localNotificationsEnabled: Boolean = false,
    val audioFocusMode: AudioFocusMode = AudioFocusMode.PAUSE,
    val pauseOnHeadphoneUnplug: Boolean = true,
    val bluetoothAutoResume: Boolean = true
)

@Singleton
class ThemePreferencesRepository @Inject constructor(private val dataStore: DataStore<Preferences>) {
    private object Keys {
        val SURFACE_MODE = stringPreferencesKey("surface_mode")
        val PALETTE_ID = stringPreferencesKey("palette_id")
        val DYNAMIC_ART = booleanPreferencesKey("dynamic_art_color")
        val DENSITY = stringPreferencesKey("ui_density")
        val ANIMATIONS = booleanPreferencesKey("animations_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val DISCOVERY_ENABLED = booleanPreferencesKey("discovery_enabled")
        val LOCAL_NOTIFICATIONS = booleanPreferencesKey("local_notifications_enabled")
        val AUDIO_FOCUS_MODE = stringPreferencesKey("audio_focus_mode")
        val PAUSE_HEADPHONE_UNPLUG = booleanPreferencesKey("pause_headphone_unplug")
        val BLUETOOTH_AUTO_RESUME = booleanPreferencesKey("bluetooth_auto_resume")
    }

    val preferences: Flow<VynlAppPreferences> = dataStore.data.map { prefs ->
        val surface = prefs[Keys.SURFACE_MODE]
            ?.let { name -> SurfaceMode.entries.firstOrNull { it.name == name } }
            ?: SurfaceMode.DARK
        val palette = prefs[Keys.PALETTE_ID]
            ?.let { name -> VynlPaletteId.entries.firstOrNull { it.name == name } }
            ?: VynlPaletteId.VINYL_AMBER
        val density = prefs[Keys.DENSITY]
            ?.let { name -> UiDensity.entries.firstOrNull { it.name == name } }
            ?: UiDensity.STANDARD
        val audioFocus = prefs[Keys.AUDIO_FOCUS_MODE]
            ?.let { name -> AudioFocusMode.entries.firstOrNull { it.name == name } }
            ?: AudioFocusMode.PAUSE

        VynlAppPreferences(
            themeConfig = VynlThemeConfig(
                surfaceMode = surface,
                paletteId = palette,
                dynamicArtColor = prefs[Keys.DYNAMIC_ART] ?: false,
                density = density,
                animationsEnabled = prefs[Keys.ANIMATIONS] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true
            ),
            discoveryEnabled = prefs[Keys.DISCOVERY_ENABLED] ?: true,
            localNotificationsEnabled = prefs[Keys.LOCAL_NOTIFICATIONS] ?: false,
            audioFocusMode = audioFocus,
            pauseOnHeadphoneUnplug = prefs[Keys.PAUSE_HEADPHONE_UNPLUG] ?: true,
            bluetoothAutoResume = prefs[Keys.BLUETOOTH_AUTO_RESUME] ?: true
        )
    }

    suspend fun setSurfaceMode(mode: SurfaceMode) {
        dataStore.edit { it[Keys.SURFACE_MODE] = mode.name }
    }

    suspend fun setPalette(paletteId: VynlPaletteId) {
        dataStore.edit { it[Keys.PALETTE_ID] = paletteId.name }
    }

    suspend fun setDynamicArtColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_ART] = enabled }
    }

    suspend fun setDensity(density: UiDensity) {
        dataStore.edit { it[Keys.DENSITY] = density.name }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.ANIMATIONS] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setDiscoveryEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DISCOVERY_ENABLED] = enabled }
    }

    suspend fun setLocalNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.LOCAL_NOTIFICATIONS] = enabled }
    }

    suspend fun setAudioFocusMode(mode: AudioFocusMode) {
        dataStore.edit { it[Keys.AUDIO_FOCUS_MODE] = mode.name }
    }

    suspend fun setPauseOnHeadphoneUnplug(enabled: Boolean) {
        dataStore.edit { it[Keys.PAUSE_HEADPHONE_UNPLUG] = enabled }
    }

    suspend fun setBluetoothAutoResume(enabled: Boolean) {
        dataStore.edit { it[Keys.BLUETOOTH_AUTO_RESUME] = enabled }
    }
}
