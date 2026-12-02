/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.library

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vynl.core.data.library.LibraryRepository
import com.vynl.core.data.library.LocalScannerPreferencesRepository
import com.vynl.core.data.library.PlaylistParserSerializer
import com.vynl.core.data.library.SmartPlaylistEvaluator
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.BatchTagEditRequest
import com.vynl.core.model.DeviceAudioFolder
import com.vynl.core.model.DuplicateTrackGroup
import com.vynl.core.model.FollowedArtistEntry
import com.vynl.core.model.LibraryFilter
import com.vynl.core.model.LibraryPlaylist
import com.vynl.core.model.LibrarySort
import com.vynl.core.model.LibraryTrackEntry
import com.vynl.core.model.ListeningHistoryEntry
import com.vynl.core.model.LocalScannerConfig
import com.vynl.core.model.PlaylistExportFormat
import com.vynl.core.model.SavedAlbumEntry
import com.vynl.core.model.SmartPlaylistRuleSet
import com.vynl.core.model.TrackItem
import com.vynl.source.local.LocalAudioPermission
import com.vynl.source.local.LocalAudioTagUpdater
import com.vynl.source.local.LocalLibraryScanner
import com.vynl.source.local.MediaStoreChangeObserver
import com.vynl.source.local.TagWriteResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class AutoPlaylistSummary(val kind: AutoPlaylistKind, val trackCount: Int, val previewTracks: List<TrackItem>)

@Immutable
data class LibraryFilterControlsState(
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val selectedSort: LibrarySort = LibrarySort.RECENTLY_ADDED,
    val selectedFolder: String? = null,
    val quickSearchQuery: String = "",
    val selectionMode: Boolean = false,
    val selectedTrackIds: Set<String> = emptySet()
)

@Immutable
data class LibraryScannerUiState(
    val config: LocalScannerConfig = LocalScannerConfig(),
    val discoveredFolders: List<DeviceAudioFolder> = emptyList(),
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false
)

@Immutable
data class LibraryUiState(
    val controls: LibraryFilterControlsState = LibraryFilterControlsState(),
    val allTracks: List<LibraryTrackEntry> = emptyList(),
    val filteredTracks: List<LibraryTrackEntry> = emptyList(),
    val playlists: List<LibraryPlaylist> = emptyList(),
    val folders: List<String> = emptyList(),
    val autoPlaylists: List<AutoPlaylistSummary> = emptyList(),
    val savedAlbums: List<SavedAlbumEntry> = emptyList(),
    val followedArtists: List<FollowedArtistEntry> = emptyList(),
    val history: List<ListeningHistoryEntry> = emptyList(),
    val duplicateGroups: List<DuplicateTrackGroup> = emptyList(),
    val scannerState: LibraryScannerUiState = LibraryScannerUiState(),
    val likedCount: Int = 0,
    val downloadedCount: Int = 0,
    val pendingTagWriteSender: IntentSender? = null,
    val pendingTagRequest: BatchTagEditRequest? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val localScanner: LocalLibraryScanner,
    private val scannerPrefs: LocalScannerPreferencesRepository,
    private val mediaStoreObserver: MediaStoreChangeObserver,
    private val tagUpdater: LocalAudioTagUpdater,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val controlsState = MutableStateFlow(LibraryFilterControlsState())
    private val discoveredFolders = MutableStateFlow<List<DeviceAudioFolder>>(emptyList())
    private val isScanning = MutableStateFlow(false)
    private val hasPermission = MutableStateFlow(LocalAudioPermission.hasAudioPermission(appContext))
    private val pendingWriteIntent = MutableStateFlow<Pair<IntentSender, BatchTagEditRequest>?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val scannerUiFlow: Flow<LibraryScannerUiState> = combine(
        scannerPrefs.config,
        discoveredFolders,
        hasPermission,
        isScanning
    ) { cfg, folders, perm, scanning ->
        LibraryScannerUiState(
            config = cfg,
            discoveredFolders = folders,
            hasAudioPermission = perm,
            isScanning = scanning
        )
    }

    private val coreCollectionsFlow = combine(
        libraryRepository.observeTracks(),
        libraryRepository.observePlaylists(),
        libraryRepository.observeSavedAlbums(),
        libraryRepository.observeFollowedArtists(),
        libraryRepository.observeListeningHistory()
    ) { tracks, playlists, albums, artists, history ->
        CoreCollections(tracks, playlists, albums, artists, history)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        controlsState,
        coreCollectionsFlow,
        libraryRepository.observeDuplicateGroups(),
        scannerUiFlow,
        pendingWriteIntent,
        statusMessage
    ) { values ->
        val controls = values[0] as LibraryFilterControlsState
        val core = values[1] as CoreCollections

        @Suppress("UNCHECKED_CAST")
        val duplicates = values[2] as List<DuplicateTrackGroup>
        val scanner = values[3] as LibraryScannerUiState

        @Suppress("UNCHECKED_CAST")
        val writePending = values[4] as Pair<IntentSender, BatchTagEditRequest>?
        val message = values[5] as String?

        buildUiState(
            controls = controls,
            core = core,
            duplicates = duplicates,
            scanner = scanner,
            writePending = writePending,
            message = message
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LibraryUiState()
        )

    init {
        viewModelScope.launch {
            libraryRepository.ensureSeeded()
            refreshScannerPermissionAndFolders()
        }
        observeMediaStoreAutoWatch()
    }

    private fun observeMediaStoreAutoWatch() {
        viewModelScope.launch {
            mediaStoreObserver.observeAudioLibraryChanges().collect {
                val cfg = scannerPrefs.config.first()
                if (cfg.watchMediaStoreChanges && LocalAudioPermission.hasAudioPermission(appContext)) {
                    scanLocalLibrary(silent = true)
                }
            }
        }
    }

    fun refreshScannerPermissionAndFolders() {
        val granted = LocalAudioPermission.hasAudioPermission(appContext)
        hasPermission.value = granted
        if (!granted) return
        viewModelScope.launch {
            discoveredFolders.value = localScanner.discoverFolders()
        }
    }

    fun selectFilter(filter: LibraryFilter) {
        controlsState.update { it.copy(selectedFilter = filter) }
    }

    fun selectSort(sort: LibrarySort) {
        controlsState.update { it.copy(selectedSort = sort) }
    }

    fun selectFolderFilter(folder: String?) {
        controlsState.update { it.copy(selectedFolder = folder) }
    }

    fun updateQuickSearch(query: String) {
        controlsState.update { it.copy(quickSearchQuery = query) }
    }

    fun toggleSelectionMode(enabled: Boolean? = null) {
        controlsState.update { current ->
            val next = enabled ?: !current.selectionMode
            current.copy(
                selectionMode = next,
                selectedTrackIds = if (next) current.selectedTrackIds else emptySet()
            )
        }
    }

    fun toggleSelectTrack(trackId: String) {
        controlsState.update { current ->
            val updated = if (trackId in current.selectedTrackIds) {
                current.selectedTrackIds - trackId
            } else {
                current.selectedTrackIds + trackId
            }
            current.copy(
                selectionMode = updated.isNotEmpty() || current.selectionMode,
                selectedTrackIds = updated
            )
        }
    }

    fun selectAllVisibleTracks() {
        val visibleIds = uiState.value.filteredTracks.map { it.track.id }.toSet()
        controlsState.update { it.copy(selectionMode = true, selectedTrackIds = visibleIds) }
    }

    fun clearSelection() {
        controlsState.update { it.copy(selectionMode = false, selectedTrackIds = emptySet()) }
    }

    fun observePlaylist(playlistId: String): Flow<LibraryPlaylist?> = libraryRepository.observePlaylistById(playlistId)

    fun observePlaylistTracks(playlistId: String): Flow<List<LibraryTrackEntry>> =
        libraryRepository.observeTracksForPlaylist(playlistId)

    fun observeAutoPlaylistTracks(kind: AutoPlaylistKind): Flow<List<TrackItem>> =
        libraryRepository.observeAutoPlaylistTracks(kind)

    fun tracksForAlbum(title: String, artist: String): Flow<List<TrackItem>> = uiState.map { state ->
        state.allTracks
            .map { it.track }
            .filter { it.album.equals(title, ignoreCase = true) && it.artist.equals(artist, ignoreCase = true) }
    }

    fun tracksForArtist(artistName: String): Flow<List<TrackItem>> = uiState.map { state ->
        state.allTracks
            .map { it.track }
            .filter { it.artist.equals(artistName, ignoreCase = true) }
    }

    fun createOrUpdatePlaylist(
        playlistId: String? = null,
        title: String,
        description: String,
        folderName: String?,
        coverImageUri: String?,
        isPinnedToHome: Boolean,
        isSmartPlaylist: Boolean = false,
        smartRuleSet: SmartPlaylistRuleSet? = null,
        initialTrackIds: List<String> = emptyList(),
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = libraryRepository.createOrUpdatePlaylist(
                playlistId = playlistId,
                title = title,
                description = description,
                folderName = folderName,
                coverImageUri = coverImageUri,
                isPinnedToHome = isPinnedToHome,
                isSmartPlaylist = isSmartPlaylist,
                smartRuleSet = smartRuleSet,
                initialTrackIds = initialTrackIds
            )
            statusMessage.value = if (playlistId == null) "Created \"$title\"" else "Updated \"$title\""
            onSaved(id)
        }
    }

    fun deletePlaylist(playlistId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
            statusMessage.value = "Playlist removed"
            onDeleted()
        }
    }

    fun togglePinToHome(playlistId: String) {
        viewModelScope.launch {
            libraryRepository.togglePinToHome(playlistId)
        }
    }

    fun movePlaylistOrder(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            libraryRepository.movePlaylistOrder(fromIndex, toIndex)
        }
    }

    fun addTracksToPlaylist(playlistId: String, tracks: List<TrackItem>) {
        viewModelScope.launch {
            libraryRepository.addTracksToPlaylist(playlistId, tracks)
            statusMessage.value = "Added ${tracks.size} track(s) to playlist"
            clearSelection()
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            libraryRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun movePlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            libraryRepository.movePlaylistTrack(playlistId, fromIndex, toIndex)
        }
    }

    fun toggleSaveAlbum(album: AlbumItem) {
        viewModelScope.launch {
            val saved = libraryRepository.toggleSaveAlbum(album)
            statusMessage.value = if (saved) "Saved \"${album.title}\" to Library" else "Removed album from Library"
        }
    }

    fun toggleFollowArtist(artist: ArtistItem) {
        viewModelScope.launch {
            val followed = libraryRepository.toggleFollowArtist(artist)
            statusMessage.value = if (followed) "Following ${artist.name}" else "Unfollowed ${artist.name}"
        }
    }

    fun mergeDuplicateGroup(group: DuplicateTrackGroup, keepTrackId: String, deleteRemovedTracks: Boolean = true) {
        viewModelScope.launch {
            libraryRepository.mergeDuplicateGroup(group, keepTrackId, deleteRemovedTracks)
            statusMessage.value = "Merged ${group.candidates.size} versions into preferred track"
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            libraryRepository.clearListeningHistory()
            statusMessage.value = "Listening history cleared"
        }
    }

    fun toggleIncludedFolder(path: String) {
        viewModelScope.launch { scannerPrefs.toggleIncludedFolder(path) }
    }

    fun toggleExcludedFolder(path: String) {
        viewModelScope.launch { scannerPrefs.toggleExcludedFolder(path) }
    }

    fun setWatchMediaStoreChanges(enabled: Boolean) {
        viewModelScope.launch { scannerPrefs.setWatchMediaStoreChanges(enabled) }
    }

    fun setMinDurationSeconds(seconds: Int) {
        viewModelScope.launch { scannerPrefs.setMinDurationSeconds(seconds) }
    }

    fun scanLocalLibrary(silent: Boolean = false) {
        if (isScanning.value) return
        viewModelScope.launch {
            hasPermission.value = LocalAudioPermission.hasAudioPermission(appContext)
            if (!hasPermission.value) {
                if (!silent) statusMessage.value = "Grant audio permission to scan device folders."
                return@launch
            }
            isScanning.value = true
            try {
                val config = scannerPrefs.config.first()
                localScanner.scanWithConfig(config).onSuccess { result ->
                    discoveredFolders.value = result.discoveredFolders
                    libraryRepository.upsertBulkTracks(result.tracks, result.folderByTrackId)
                    scannerPrefs.recordScanCompleted(result.tracks.size)
                    if (!silent) {
                        statusMessage.value = "Indexed ${result.tracks.size} local track(s)"
                    }
                }.onFailure { err ->
                    if (!silent) statusMessage.value = err.message ?: "Scan failed"
                }
            } finally {
                isScanning.value = false
            }
        }
    }

    fun applyBatchTagEdit(request: BatchTagEditRequest, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val updatedEntries = libraryRepository.applyBatchTagEdit(request)
            val result = tagUpdater.updateMediaStoreTags(updatedEntries.map { it.track }, request)
            when (result) {
                is TagWriteResult.Success -> {
                    statusMessage.value = if (result.mediaStoreUpdatedCount > 0) {
                        "Updated tags on ${updatedEntries.size} track(s) " +
                            "& ${result.mediaStoreUpdatedCount} audio file(s)"
                    } else {
                        "Updated tags on ${updatedEntries.size} track(s)"
                    }
                    onDone()
                }
                is TagWriteResult.RequiresWritePermission -> {
                    pendingWriteIntent.value = result.intentSender to result.pendingRequest
                }
                is TagWriteResult.PartialFailure -> {
                    statusMessage.value = result.message
                    onDone()
                }
            }
        }
    }

    fun onMediaStoreWritePermissionResult(granted: Boolean, onDone: () -> Unit = {}) {
        val pending = pendingWriteIntent.value
        pendingWriteIntent.value = null
        if (granted && pending != null) {
            applyBatchTagEdit(pending.second, onDone)
        } else {
            statusMessage.value = "Updated Vynl catalog tags (device file write declined)"
            onDone()
        }
    }

    fun importPlaylistFromUri(uri: Uri) {
        viewModelScope.launch {
            val resolved = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = resolveFileName(appContext, uri) ?: "Imported Playlist"
                    val baseTitle = fileName.substringBeforeLast('.').ifBlank { "Imported Playlist" }
                    val ext = fileName.substringAfterLast('.', "")
                    val rawText = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    }.orEmpty()
                    PlaylistParserSerializer.detectAndParse(rawText, baseTitle, ext)
                }
            }
            resolved.onSuccess { result ->
                if (result.tracks.isEmpty()) {
                    statusMessage.value = result.warnings.firstOrNull() ?: "No tracks found in file."
                } else {
                    libraryRepository.importPlaylist(result)
                    statusMessage.value = "Imported \"${result.playlistTitle}\" (${result.tracks.size} tracks)"
                }
            }.onFailure { err ->
                statusMessage.value = "Import failed: ${err.message ?: "unreadable file"}"
            }
        }
    }

    fun importPlaylistFromRawText(rawText: String, title: String) {
        viewModelScope.launch {
            val result = PlaylistParserSerializer.detectAndParse(
                rawContent = rawText,
                fallbackTitle = title.trim().ifBlank { "Imported Mix" }
            )
            if (result.tracks.isEmpty()) {
                statusMessage.value = result.warnings.firstOrNull() ?: "No valid tracks detected."
            } else {
                libraryRepository.importPlaylist(result)
                statusMessage.value = "Imported \"${result.playlistTitle}\" (${result.tracks.size} tracks)"
            }
        }
    }

    fun exportPlaylistToUri(playlistId: String, format: PlaylistExportFormat, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val content = libraryRepository.exportPlaylist(playlistId, format)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(content)
                    }
                }
            }.onSuccess {
                statusMessage.value = "Exported ${format.label} playlist"
            }.onFailure { err ->
                statusMessage.value = "Export failed: ${err.message ?: "cannot write file"}"
            }
        }
    }

    suspend fun copyCoverImageToAppStorage(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(appContext.filesDir, "playlist_covers").apply { mkdirs() }
            val dest = File(dir, "cover_${UUID.randomUUID().toString().take(8)}.jpg")
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            Uri.fromFile(dest).toString()
        }.getOrNull()
    }

    fun previewSmartRuleCount(ruleSet: SmartPlaylistRuleSet): Int =
        SmartPlaylistEvaluator.evaluate(ruleSet, uiState.value.allTracks).size

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    private fun buildUiState(
        controls: LibraryFilterControlsState,
        core: CoreCollections,
        duplicates: List<DuplicateTrackGroup>,
        scanner: LibraryScannerUiState,
        writePending: Pair<IntentSender, BatchTagEditRequest>?,
        message: String?
    ): LibraryUiState {
        val folders = core.playlists
            .mapNotNull { it.folderName?.trim()?.takeIf { f -> f.isNotEmpty() } }
            .distinct()
            .sorted()

        val sortedPlaylists = sortPlaylists(
            playlists = core.playlists.filter { playlist ->
                val folderOk = controls.selectedFolder == null ||
                    playlist.folderName.equals(controls.selectedFolder, ignoreCase = true)
                val queryOk = controls.quickSearchQuery.isBlank() ||
                    playlist.title.contains(controls.quickSearchQuery, ignoreCase = true)
                folderOk && queryOk
            },
            sort = controls.selectedSort
        )

        val sortedAlbums = sortAlbums(
            albums = core.albums.filter { entry ->
                controls.quickSearchQuery.isBlank() ||
                    entry.album.title.contains(controls.quickSearchQuery, ignoreCase = true) ||
                    entry.album.artist.contains(controls.quickSearchQuery, ignoreCase = true)
            },
            sort = controls.selectedSort
        )

        val sortedArtists = sortArtists(
            artists = core.artists.filter { entry ->
                controls.quickSearchQuery.isBlank() ||
                    entry.artist.name.contains(controls.quickSearchQuery, ignoreCase = true)
            },
            sort = controls.selectedSort
        )

        val filteredTracks = sortTracks(
            tracks = core.tracks.filter { entry ->
                val q = controls.quickSearchQuery
                q.isBlank() ||
                    entry.track.title.contains(q, ignoreCase = true) ||
                    entry.track.artist.contains(q, ignoreCase = true) ||
                    entry.track.album.contains(q, ignoreCase = true)
            },
            sort = controls.selectedSort
        )

        val autoSummaries = AutoPlaylistKind.entries.map { kind ->
            val items = SmartPlaylistEvaluator.buildAutoPlaylistTracks(kind, core.tracks, core.history)
            AutoPlaylistSummary(
                kind = kind,
                trackCount = items.size,
                previewTracks = items.take(4)
            )
        }

        return LibraryUiState(
            controls = controls,
            allTracks = core.tracks,
            filteredTracks = filteredTracks,
            playlists = sortedPlaylists,
            folders = folders,
            autoPlaylists = autoSummaries,
            savedAlbums = sortedAlbums,
            followedArtists = sortedArtists,
            history = core.history,
            duplicateGroups = duplicates,
            scannerState = scanner,
            likedCount = core.tracks.count { it.isLiked },
            downloadedCount = core.tracks.count { it.isDownloaded },
            pendingTagWriteSender = writePending?.first,
            pendingTagRequest = writePending?.second,
            statusMessage = message
        )
    }

    private fun sortPlaylists(playlists: List<LibraryPlaylist>, sort: LibrarySort): List<LibraryPlaylist> =
        when (sort) {
            LibrarySort.RECENTLY_ADDED -> playlists.sortedByDescending { it.createdAtEpochMs }
            LibrarySort.RECENTLY_PLAYED ->
                playlists.sortedByDescending { it.lastPlayedAtEpochMs ?: it.updatedAtEpochMs }
            LibrarySort.ALPHABETICAL -> playlists.sortedBy { it.title.lowercase() }
            LibrarySort.CUSTOM_ORDER -> playlists.sortedBy { it.customOrderIndex }
        }

    private fun sortAlbums(albums: List<SavedAlbumEntry>, sort: LibrarySort): List<SavedAlbumEntry> = when (sort) {
        LibrarySort.RECENTLY_ADDED -> albums.sortedByDescending { it.savedAtEpochMs }
        LibrarySort.RECENTLY_PLAYED -> albums.sortedByDescending { it.lastPlayedAtEpochMs ?: it.savedAtEpochMs }
        LibrarySort.ALPHABETICAL -> albums.sortedBy { it.album.title.lowercase() }
        LibrarySort.CUSTOM_ORDER -> albums.sortedBy { it.customOrderIndex }
    }

    private fun sortArtists(artists: List<FollowedArtistEntry>, sort: LibrarySort): List<FollowedArtistEntry> =
        when (sort) {
            LibrarySort.RECENTLY_ADDED -> artists.sortedByDescending { it.followedAtEpochMs }
            LibrarySort.RECENTLY_PLAYED -> artists.sortedByDescending { it.lastPlayedAtEpochMs ?: it.followedAtEpochMs }
            LibrarySort.ALPHABETICAL -> artists.sortedBy { it.artist.name.lowercase() }
            LibrarySort.CUSTOM_ORDER -> artists.sortedBy { it.customOrderIndex }
        }

    private fun sortTracks(tracks: List<LibraryTrackEntry>, sort: LibrarySort): List<LibraryTrackEntry> = when (sort) {
        LibrarySort.RECENTLY_ADDED -> tracks.sortedByDescending { it.addedAtEpochMs }
        LibrarySort.RECENTLY_PLAYED -> tracks.sortedByDescending { it.lastPlayedAtEpochMs ?: 0L }
        LibrarySort.ALPHABETICAL -> tracks.sortedBy { it.track.title.lowercase() }
        LibrarySort.CUSTOM_ORDER -> tracks.sortedBy { it.customOrderIndex }
    }

    private fun resolveFileName(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return c.getString(idx)
                }
            }
        }
        return uri.lastPathSegment
    }

    private data class CoreCollections(
        val tracks: List<LibraryTrackEntry>,
        val playlists: List<LibraryPlaylist>,
        val albums: List<SavedAlbumEntry>,
        val artists: List<FollowedArtistEntry>,
        val history: List<ListeningHistoryEntry>
    )
}
