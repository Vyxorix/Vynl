/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vynl.core.data.preferences.PlaybackPersistenceRepository
import com.vynl.core.model.ContentState
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceConfigEntry
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem
import com.vynl.core.source.MusicSourceRegistry
import com.vynl.core.source.SourceConfigProvider
import com.vynl.core.source.SourceError
import com.vynl.core.source.SourceResult
import com.vynl.core.source.SourceSearchResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class SearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilter = SearchFilter.ALL,
    val selectedSource: SourceKind? = null,
    val activeSources: List<SourceKind> = emptyList(),
    val history: List<String> = emptyList(),
    val trendingState: ContentState<List<TrackItem>> = ContentState.Loading,
    val resultsState: ContentState<SourceSearchResult> = ContentState.Empty("", "")
)

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val sourceRegistry: MusicSourceRegistry,
    private val sourceConfigProvider: SourceConfigProvider,
    private val persistenceRepository: PlaybackPersistenceRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(SearchFilter.ALL)
    private val sourceFlow = MutableStateFlow<SourceKind?>(null)
    private val trendingStateFlow = MutableStateFlow<ContentState<List<TrackItem>>>(ContentState.Loading)
    private val resultsStateFlow = MutableStateFlow<ContentState<SourceSearchResult>>(
        ContentState.Empty("", "")
    )
    private var searchJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        queryFlow,
        filterFlow,
        sourceFlow,
        sourceConfigProvider.observeSourceConfigs(),
        persistenceRepository.observeSearchHistory(),
        trendingStateFlow,
        resultsStateFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val configs = values[3] as List<SourceConfigEntry>
        val enabledKinds = resolveEnabledSourceKinds(configs)
        val selected = (values[2] as SourceKind?)?.takeIf { it in enabledKinds }
        @Suppress("UNCHECKED_CAST")
        SearchUiState(
            query = values[0] as String,
            selectedFilter = values[1] as SearchFilter,
            selectedSource = selected,
            activeSources = enabledKinds,
            history = values[4] as List<String>,
            trendingState = values[5] as ContentState<List<TrackItem>>,
            resultsState = values[6] as ContentState<SourceSearchResult>
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(
            activeSources = sourceRegistry.registeredSources().map { it.kind }
        )
    )

    init {
        loadTrending()
        observeSearchInputs()
    }

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
    }

    fun onSubmitSearch(term: String = queryFlow.value) {
        val cleaned = term.trim()
        if (cleaned.isEmpty()) return
        queryFlow.value = cleaned
        viewModelScope.launch {
            persistenceRepository.recordSearchQuery(cleaned)
        }
        executeSearch(cleaned, sourceFlow.value, filterFlow.value)
    }

    fun onSelectFilter(filter: SearchFilter) {
        filterFlow.value = filter
        val q = queryFlow.value.trim()
        if (q.isNotEmpty()) {
            executeSearch(q, sourceFlow.value, filter)
        }
    }

    fun onSelectSource(source: SourceKind?) {
        val next = if (sourceFlow.value == source) null else source
        sourceFlow.value = next
        val q = queryFlow.value.trim()
        if (q.isNotEmpty()) {
            executeSearch(q, next, filterFlow.value)
        }
        loadTrending(next)
    }

    fun onDeleteHistoryItem(term: String) {
        viewModelScope.launch {
            persistenceRepository.deleteSearchQuery(term)
        }
    }

    fun onClearHistory() {
        viewModelScope.launch {
            persistenceRepository.clearSearchHistory()
        }
    }

    fun retrySearchOrTrending() {
        val q = queryFlow.value.trim()
        if (q.isNotEmpty()) {
            executeSearch(q, sourceFlow.value, filterFlow.value)
        } else {
            loadTrending(sourceFlow.value)
        }
    }

    fun resetSearch() {
        queryFlow.value = ""
        sourceFlow.value = null
        filterFlow.value = SearchFilter.ALL
        resultsStateFlow.value = ContentState.Empty("", "")
    }

    private fun observeSearchInputs() {
        viewModelScope.launch {
            queryFlow
                .debounce(350L)
                .distinctUntilChanged()
                .collect { raw ->
                    val cleaned = raw.trim()
                    if (cleaned.isEmpty()) {
                        searchJob?.cancel()
                        resultsStateFlow.value = ContentState.Empty("", "")
                    } else {
                        executeSearch(cleaned, sourceFlow.value, filterFlow.value)
                    }
                }
        }
    }

    private fun loadTrending(source: SourceKind? = sourceFlow.value) {
        viewModelScope.launch {
            trendingStateFlow.value = ContentState.Loading
            when (val res = sourceRegistry.fetchTrending(selectedSource = source, limit = 8)) {
                is SourceResult.Success -> {
                    trendingStateFlow.value = if (res.data.isEmpty()) {
                        ContentState.Empty(
                            title = "No trending tracks",
                            message = "Try searching across your enabled sources above."
                        )
                    } else {
                        ContentState.Success(res.data)
                    }
                }
                is SourceResult.Failure -> {
                    trendingStateFlow.value = res.error.toContentState()
                }
            }
        }
    }

    private fun executeSearch(query: String, source: SourceKind?, filter: SearchFilter) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            resultsStateFlow.value = ContentState.Loading
            when (
                val res = sourceRegistry.search(
                    query = query,
                    selectedSource = source,
                    filter = filter,
                    limit = 20
                )
            ) {
                is SourceResult.Success -> {
                    val data = res.data
                    resultsStateFlow.value = if (data.isEmpty) {
                        ContentState.Empty(
                            title = "No matching records",
                            message = "No tracks, artists, or playlists matched \"$query\"."
                        )
                    } else {
                        ContentState.Success(data)
                    }
                }
                is SourceResult.Failure -> {
                    resultsStateFlow.value = res.error.toContentState()
                }
            }
        }
    }

    private fun resolveEnabledSourceKinds(configs: List<SourceConfigEntry>): List<SourceKind> {
        val registered = sourceRegistry.registeredSources().map { it.kind }.toSet()
        if (configs.isEmpty()) return registered.toList()
        return configs
            .sortedBy { it.priorityOrder }
            .filter { it.enabled && it.source in registered }
            .map { it.source }
    }
}

private fun SourceError.toContentState(): ContentState<Nothing> = when (this) {
    is SourceError.Network -> if (isOffline) {
        ContentState.Offline(
            title = "${source.displayName} is offline",
            message = message
        )
    } else {
        ContentState.Error(
            title = "${source.displayName} connection failed",
            message = message
        )
    }
    is SourceError.RateLimited -> ContentState.Error(
        title = "Rate limited by ${source.displayName}",
        message = retryAfterSeconds?.let { "Try again in ${it}s." } ?: message
    )
    else -> ContentState.Error(
        title = "${source.displayName} unavailable",
        message = message
    )
}
