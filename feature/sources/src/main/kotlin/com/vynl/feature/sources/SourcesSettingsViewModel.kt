/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.sources

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vynl.core.data.preferences.SourceSettingsRepository
import com.vynl.core.model.InstalledPluginInfo
import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceErrorLogEntry
import com.vynl.core.model.SourceHealthSnapshot
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SourceQualityPreset
import com.vynl.core.model.SubsonicServerConfig
import com.vynl.core.source.MusicSourceRegistry
import com.vynl.core.source.PluginDiscoveryManager
import com.vynl.core.source.SourceResult
import com.vynl.source.local.LocalAudioPermission
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SourcesUiState(
    val configs: List<SourceConfigEntry> = emptyList(),
    val healthSnapshots: Map<SourceKind, SourceHealthSnapshot> = emptyMap(),
    val errorLogs: List<SourceErrorLogEntry> = emptyList(),
    val youtubeNoticeAccepted: Boolean = false,
    val youtubePlugin: InstalledPluginInfo? = null,
    val hasJamendoClientId: Boolean = false,
    val subsonicServers: List<SubsonicServerConfig> = emptyList(),
    val localPermissionGranted: Boolean = false,
    val testingSource: SourceKind? = null,
    val isTestingAll: Boolean = false,
    val showYouTubeNoticeDialog: Boolean = false,
    val showJamendoDialog: Boolean = false,
    val showSubsonicDialog: Boolean = false,
    val formError: String? = null,
    val actionMessage: String? = null
)

@Immutable
private data class SourcesModalState(
    val youtubePlugin: InstalledPluginInfo? = null,
    val localPermissionGranted: Boolean = false,
    val testingSource: SourceKind? = null,
    val isTestingAll: Boolean = false,
    val showYouTubeNoticeDialog: Boolean = false,
    val showJamendoDialog: Boolean = false,
    val showSubsonicDialog: Boolean = false,
    val formError: String? = null,
    val actionMessage: String? = null
)

@HiltViewModel
class SourcesSettingsViewModel @Inject constructor(
    private val settingsRepository: SourceSettingsRepository,
    private val sourceRegistry: MusicSourceRegistry,
    private val pluginDiscoveryManager: PluginDiscoveryManager,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val modalState = MutableStateFlow(
        SourcesModalState(
            youtubePlugin = pluginDiscoveryManager.findPluginFor(SourceKind.YOUTUBE),
            localPermissionGranted = LocalAudioPermission.hasAudioPermission(appContext)
        )
    )

    val uiState: StateFlow<SourcesUiState> = combine(
        settingsRepository.observeSourceConfigs(),
        sourceRegistry.healthSnapshots,
        sourceRegistry.errorLogs,
        settingsRepository.youtubeNoticeAccepted,
        settingsRepository.hasJamendoClientId,
        settingsRepository.subsonicServers,
        modalState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val configs = values[0] as List<SourceConfigEntry>

        @Suppress("UNCHECKED_CAST")
        val health = values[1] as Map<SourceKind, SourceHealthSnapshot>

        @Suppress("UNCHECKED_CAST")
        val logs = values[2] as List<SourceErrorLogEntry>
        val ytAccepted = values[3] as Boolean
        val hasJamendo = values[4] as Boolean

        @Suppress("UNCHECKED_CAST")
        val servers = values[5] as List<SubsonicServerConfig>
        val modal = values[6] as SourcesModalState

        SourcesUiState(
            configs = configs,
            healthSnapshots = health,
            errorLogs = logs,
            youtubeNoticeAccepted = ytAccepted,
            youtubePlugin = modal.youtubePlugin,
            hasJamendoClientId = hasJamendo,
            subsonicServers = servers,
            localPermissionGranted = modal.localPermissionGranted,
            testingSource = modal.testingSource,
            isTestingAll = modal.isTestingAll,
            showYouTubeNoticeDialog = modal.showYouTubeNoticeDialog,
            showJamendoDialog = modal.showJamendoDialog,
            showSubsonicDialog = modal.showSubsonicDialog,
            formError = modal.formError,
            actionMessage = modal.actionMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SourcesUiState(
            youtubePlugin = modalState.value.youtubePlugin,
            localPermissionGranted = modalState.value.localPermissionGranted
        )
    )

    fun refreshEnvironmentState() {
        modalState.update { current ->
            current.copy(
                youtubePlugin = pluginDiscoveryManager.findPluginFor(SourceKind.YOUTUBE),
                localPermissionGranted = LocalAudioPermission.hasAudioPermission(appContext)
            )
        }
    }

    fun onToggleSource(source: SourceKind, enabled: Boolean) {
        viewModelScope.launch {
            if (source == SourceKind.YOUTUBE && enabled && !settingsRepository.isYouTubeNoticeAccepted()) {
                modalState.update { it.copy(showYouTubeNoticeDialog = true) }
                return@launch
            }
            settingsRepository.setSourceEnabled(source, enabled)
            if (enabled) {
                testConnection(source)
            }
        }
    }

    fun confirmYouTubeNoticeAndEnable() {
        viewModelScope.launch {
            settingsRepository.acceptYouTubeNotice()
            settingsRepository.setSourceEnabled(SourceKind.YOUTUBE, true)
            val plugin = pluginDiscoveryManager.findPluginFor(SourceKind.YOUTUBE)
            val note = if (plugin == null) {
                "Notice accepted. Install the separate YouTube plugin package to stream."
            } else {
                "YouTube plugin enabled (streaming only)."
            }
            modalState.update {
                it.copy(
                    showYouTubeNoticeDialog = false,
                    youtubePlugin = plugin,
                    actionMessage = note
                )
            }
            testConnection(SourceKind.YOUTUBE)
        }
    }

    fun dismissYouTubeNotice() {
        modalState.update { it.copy(showYouTubeNoticeDialog = false) }
    }

    fun movePriority(source: SourceKind, delta: Int) {
        viewModelScope.launch {
            settingsRepository.moveSourcePriority(source, delta)
        }
    }

    fun setDefaultSource(source: SourceKind) {
        viewModelScope.launch {
            settingsRepository.setDefaultSource(source)
            modalState.update { it.copy(actionMessage = "${source.displayName} set as default source") }
        }
    }

    fun selectQuality(source: SourceKind, preset: SourceQualityPreset) {
        viewModelScope.launch {
            settingsRepository.setSourceQuality(source, preset)
        }
    }

    fun testConnection(source: SourceKind) {
        viewModelScope.launch {
            refreshEnvironmentState()
            modalState.update { it.copy(testingSource = source) }
            val result = sourceRegistry.checkSourceHealth(source)
            modalState.update {
                it.copy(
                    testingSource = null,
                    actionMessage = "${source.displayName}: ${result.message}"
                )
            }
        }
    }

    fun testAllConnections() {
        viewModelScope.launch {
            refreshEnvironmentState()
            modalState.update { it.copy(isTestingAll = true) }
            val results = sourceRegistry.checkAllHealth()
            val onlineCount = results.count { it.isReachable }
            modalState.update {
                it.copy(
                    isTestingAll = false,
                    actionMessage = "$onlineCount of ${results.size} sources reachable"
                )
            }
        }
    }

    fun refreshYouTubeResolver() {
        viewModelScope.launch {
            refreshEnvironmentState()
            modalState.update { it.copy(testingSource = SourceKind.YOUTUBE) }
            val message = when (val res = sourceRegistry.refreshResolver(SourceKind.YOUTUBE)) {
                is SourceResult.Success -> res.data
                is SourceResult.Failure -> res.error.message
            }
            modalState.update {
                it.copy(
                    testingSource = null,
                    actionMessage = message
                )
            }
        }
    }

    fun onLocalPermissionResult(granted: Boolean) {
        viewModelScope.launch {
            modalState.update {
                it.copy(
                    localPermissionGranted = granted,
                    actionMessage = if (granted) {
                        "Local audio permission granted. Scanning MediaStore..."
                    } else {
                        "Audio permission denied. Grant access in system settings to play local files."
                    }
                )
            }
            if (granted) {
                settingsRepository.setSourceEnabled(SourceKind.LOCAL, true)
                sourceRegistry.checkSourceHealth(SourceKind.LOCAL)
            }
        }
    }

    fun openJamendoDialog() {
        modalState.update { it.copy(showJamendoDialog = true, formError = null) }
    }

    fun dismissJamendoDialog() {
        modalState.update { it.copy(showJamendoDialog = false, formError = null) }
    }

    fun saveJamendoClientId(clientId: String) {
        viewModelScope.launch {
            val cleaned = clientId.trim()
            if (cleaned.isEmpty()) {
                modalState.update { it.copy(formError = "Jamendo Client ID cannot be empty.") }
                return@launch
            }
            settingsRepository.setJamendoClientId(cleaned)
            settingsRepository.setSourceEnabled(SourceKind.JAMENDO, true)
            modalState.update {
                it.copy(
                    showJamendoDialog = false,
                    formError = null,
                    actionMessage = "Jamendo Client ID stored encrypted. Probing API..."
                )
            }
            testConnection(SourceKind.JAMENDO)
        }
    }

    fun openSubsonicDialog() {
        modalState.update { it.copy(showSubsonicDialog = true, formError = null) }
    }

    fun dismissSubsonicDialog() {
        modalState.update { it.copy(showSubsonicDialog = false, formError = null) }
    }

    fun saveSubsonicServer(
        displayName: String,
        url: String,
        username: String,
        password: String,
        useLegacyAuth: Boolean
    ) {
        viewModelScope.launch {
            val saveRes = settingsRepository.saveSubsonicServer(
                displayName = displayName,
                rawUrl = url,
                username = username,
                password = password,
                useLegacyAuth = useLegacyAuth
            )
            saveRes.onSuccess { server ->
                modalState.update {
                    it.copy(
                        showSubsonicDialog = false,
                        formError = null,
                        actionMessage = "Saved ${server.displayName}. Testing connection..."
                    )
                }
                testConnection(SourceKind.SUBSONIC)
            }.onFailure { err ->
                modalState.update { it.copy(formError = err.message ?: "Invalid server settings.") }
            }
        }
    }

    fun selectSubsonicServer(serverId: String) {
        viewModelScope.launch {
            settingsRepository.setActiveSubsonicServer(serverId)
            testConnection(SourceKind.SUBSONIC)
        }
    }

    fun deleteSubsonicServer(serverId: String) {
        viewModelScope.launch {
            settingsRepository.deleteSubsonicServer(serverId)
            modalState.update { it.copy(actionMessage = "Subsonic server removed") }
        }
    }

    fun clearErrorLogs() {
        sourceRegistry.clearErrorLogs()
    }

    fun clearActionMessage() {
        modalState.update { it.copy(actionMessage = null) }
    }
}
