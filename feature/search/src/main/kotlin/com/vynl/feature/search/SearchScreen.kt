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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.components.VynlArtistCircleTile
import com.vynl.core.designsystem.components.VynlFilterChip
import com.vynl.core.designsystem.components.VynlMediaCard
import com.vynl.core.designsystem.components.VynlSectionHeader
import com.vynl.core.designsystem.components.VynlShimmerRow
import com.vynl.core.designsystem.components.VynlStateKind
import com.vynl.core.designsystem.components.VynlStateView
import com.vynl.core.designsystem.components.VynlTrackRow
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ContentState
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.TrackItem
import com.vynl.core.model.VynlThemeConfig
import com.vynl.core.source.SourceSearchResult

@Composable
fun SearchRoute(
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    bottomContentPadding: Dp,
    listState: LazyListState,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onToggleLike: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(
        uiState = uiState,
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        bottomContentPadding = bottomContentPadding,
        listState = listState,
        callbacks = SearchScreenCallbacks(
            onQueryChange = viewModel::onQueryChange,
            onSubmitSearch = viewModel::onSubmitSearch,
            onSelectFilter = viewModel::onSelectFilter,
            onSelectSource = viewModel::onSelectSource,
            onDeleteHistoryItem = viewModel::onDeleteHistoryItem,
            onClearHistory = viewModel::onClearHistory,
            onRetry = viewModel::retrySearchOrTrending,
            onResetSearch = viewModel::resetSearch,
            onPlayTrack = onPlayTrack,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onToggleLike = onToggleLike
        ),
        modifier = modifier
    )
}

@Composable
fun SearchScreen(
    uiState: SearchUiState,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    bottomContentPadding: Dp,
    listState: LazyListState,
    callbacks: SearchScreenCallbacks,
    modifier: Modifier = Modifier
) {
    val spacing = VynlThemeTokens.spacing
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = bottomContentPadding + spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
        modifier = modifier
            .fillMaxSize()
            .testTag("search_screen")
    ) {
        item(key = "search_header") {
            SearchHeaderBar(
                query = uiState.query,
                onQueryChange = callbacks.onQueryChange,
                onSubmit = { callbacks.onSubmitSearch(uiState.query) }
            )
        }
        item(key = "source_chips") {
            SearchSourceChips(
                activeSources = uiState.activeSources,
                selectedSource = uiState.selectedSource,
                onSelectSource = callbacks.onSelectSource
            )
        }
        item(key = "type_filters") {
            SearchTypeChips(
                selectedFilter = uiState.selectedFilter,
                onSelectFilter = callbacks.onSelectFilter
            )
        }
        if (uiState.query.isBlank()) {
            item(key = "idle_discovery") {
                SearchIdleDiscoveryContent(
                    selectedSource = uiState.selectedSource,
                    history = uiState.history,
                    trendingState = uiState.trendingState,
                    activeTrackId = activeTrackId,
                    likedTrackIds = likedTrackIds,
                    callbacks = callbacks
                )
            }
        } else {
            item(key = "search_results") {
                SearchResultsStateContent(
                    resultsState = uiState.resultsState,
                    selectedFilter = uiState.selectedFilter,
                    activeTrackId = activeTrackId,
                    likedTrackIds = likedTrackIds,
                    callbacks = callbacks
                )
            }
        }
    }
}

@Composable
private fun SearchHeaderBar(query: String, onQueryChange: (String) -> Unit, onSubmit: () -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = spacing.md, vertical = spacing.sm)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = "Search tracks, artists, albums",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            leadingIcon = {
                Icon(imageVector = Icons.Outlined.Search, contentDescription = "Search")
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Clear search query")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            shape = VynlShapeTokens.pill,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_input_field")
        )
    }
}

@Composable
private fun SearchSourceChips(
    activeSources: List<SourceKind>,
    selectedSource: SourceKind?,
    onSelectSource: (SourceKind?) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    LazyRow(
        contentPadding = PaddingValues(horizontal = spacing.md),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        item(key = "src_all") {
            VynlFilterChip(
                label = "All sources",
                selected = selectedSource == null,
                onClick = { onSelectSource(null) },
                modifier = Modifier.testTag("search_source_chip_all")
            )
        }
        items(activeSources, key = { it.name }) { source ->
            VynlFilterChip(
                label = source.displayName,
                selected = selectedSource == source,
                onClick = { onSelectSource(source) },
                modifier = Modifier.testTag("search_source_chip_${source.name}")
            )
        }
    }
}

@Composable
private fun SearchTypeChips(selectedFilter: SearchFilter, onSelectFilter: (SearchFilter) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    LazyRow(
        contentPadding = PaddingValues(horizontal = spacing.md),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        items(SearchFilter.entries, key = { it.name }) { filter ->
            VynlFilterChip(
                label = filter.label,
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) }
            )
        }
    }
}

@Composable
private fun SearchIdleDiscoveryContent(
    selectedSource: SourceKind?,
    history: List<String>,
    trendingState: ContentState<List<TrackItem>>,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    callbacks: SearchScreenCallbacks
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        if (history.isNotEmpty()) {
            SearchHistorySection(
                history = history,
                onDeleteHistoryItem = callbacks.onDeleteHistoryItem,
                onClearHistory = callbacks.onClearHistory,
                onSelectQuery = { term -> callbacks.onSubmitSearch(term) }
            )
        }
        SearchTrendingContent(
            selectedSource = selectedSource,
            trendingState = trendingState,
            activeTrackId = activeTrackId,
            likedTrackIds = likedTrackIds,
            callbacks = callbacks
        )
        SearchGenreGrid(onSelectQuery = { term -> callbacks.onSubmitSearch(term) })
    }
}

@Composable
private fun SearchHistorySection(
    history: List<String>,
    onDeleteHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectQuery: (String) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Searches",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(
                onClick = onClearHistory,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("search_clear_history")
            ) {
                Text("Clear all", color = MaterialTheme.colorScheme.primary)
            }
        }
        history.forEach { term ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectQuery(term) }
                    .padding(start = spacing.md, end = spacing.xs, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = term,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onDeleteHistoryItem(term) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove $term from history",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTrendingContent(
    selectedSource: SourceKind?,
    trendingState: ContentState<List<TrackItem>>,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    callbacks: SearchScreenCallbacks
) {
    val spacing = VynlThemeTokens.spacing
    val heading = selectedSource?.let { "Trending on ${it.displayName}" } ?: "Trending"
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = heading)
        when (trendingState) {
            ContentState.Loading -> {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    repeat(3) { VynlShimmerRow() }
                }
            }
            is ContentState.Success -> {
                trendingState.data.forEach { track ->
                    VynlTrackRow(
                        title = track.title,
                        artist = track.artist,
                        durationSeconds = track.durationSeconds,
                        sourceBadge = track.source.badgeLabel,
                        artwork = track.artwork,
                        artworkUrl = track.artworkUrl,
                        isLiked = track.id in likedTrackIds,
                        isActive = track.id == activeTrackId,
                        onPlayClick = { callbacks.onPlayTrack(track, trendingState.data) },
                        onLikeClick = { callbacks.onToggleLike(track.id) },
                        onMoreClick = {},
                        onPlayNextClick = { callbacks.onPlayNext(track) },
                        onAddToQueueClick = { callbacks.onAddToQueue(track) },
                        modifier = Modifier.padding(horizontal = spacing.xs)
                    )
                }
            }
            is ContentState.Empty -> {
                VynlStateView(
                    kind = VynlStateKind.EMPTY,
                    title = trendingState.title,
                    message = trendingState.message,
                    modifier = Modifier.padding(horizontal = spacing.md)
                )
            }
            is ContentState.Error -> {
                VynlStateView(
                    kind = VynlStateKind.ERROR,
                    title = trendingState.title,
                    message = trendingState.message,
                    actionLabel = "Retry",
                    onActionClick = callbacks.onRetry,
                    modifier = Modifier.padding(horizontal = spacing.md)
                )
            }
            is ContentState.Offline -> {
                VynlStateView(
                    kind = VynlStateKind.OFFLINE,
                    title = trendingState.title,
                    message = trendingState.message,
                    actionLabel = "Retry",
                    onActionClick = callbacks.onRetry,
                    modifier = Modifier.padding(horizontal = spacing.md)
                )
            }
        }
    }
}

@Composable
private fun SearchGenreGrid(onSelectQuery: (String) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        VynlSectionHeader(title = "Browse by Genre")
        Column(
            modifier = Modifier.padding(horizontal = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            VynlShowcaseCatalog.genres.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    pair.forEach { genre ->
                        SearchGenreCard(
                            name = genre.name,
                            estimate = genre.trackEstimate,
                            accent = Color(genre.accentHex),
                            onClick = { onSelectQuery(genre.name.substringBefore(" ")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchGenreCard(
    name: String,
    estimate: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .height(78.dp)
            .clip(VynlShapeTokens.sleeveMedium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(40.dp)
                    .clip(VynlShapeTokens.pill)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = estimate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SearchResultsStateContent(
    resultsState: ContentState<SourceSearchResult>,
    selectedFilter: SearchFilter,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    callbacks: SearchScreenCallbacks
) {
    val spacing = VynlThemeTokens.spacing
    when (resultsState) {
        ContentState.Loading -> {
            Column(
                modifier = Modifier.padding(horizontal = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                repeat(5) { VynlShimmerRow() }
            }
        }
        is ContentState.Empty -> {
            VynlStateView(
                kind = VynlStateKind.EMPTY,
                title = resultsState.title,
                message = resultsState.message,
                actionLabel = "Reset search",
                onActionClick = callbacks.onResetSearch,
                modifier = Modifier.padding(horizontal = spacing.md)
            )
        }
        is ContentState.Error -> {
            VynlStateView(
                kind = VynlStateKind.ERROR,
                title = resultsState.title,
                message = resultsState.message,
                actionLabel = "Retry",
                onActionClick = callbacks.onRetry,
                modifier = Modifier.padding(horizontal = spacing.md)
            )
        }
        is ContentState.Offline -> {
            VynlStateView(
                kind = VynlStateKind.OFFLINE,
                title = resultsState.title,
                message = resultsState.message,
                actionLabel = "Retry",
                onActionClick = callbacks.onRetry,
                modifier = Modifier.padding(horizontal = spacing.md)
            )
        }
        is ContentState.Success -> {
            SearchMatchesList(
                matches = resultsState.data,
                selectedFilter = selectedFilter,
                activeTrackId = activeTrackId,
                likedTrackIds = likedTrackIds,
                callbacks = callbacks
            )
        }
    }
}

@Composable
private fun SearchMatchesList(
    matches: SourceSearchResult,
    selectedFilter: SearchFilter,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    callbacks: SearchScreenCallbacks
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        if (matches.errors.isNotEmpty()) {
            SearchPartialErrorNotice(errors = matches.errors)
        }
        if (matches.artists.isNotEmpty() && selectedFilter in setOf(SearchFilter.ALL, SearchFilter.ARTISTS)) {
            SearchArtistsResults(
                artists = matches.artists,
                onArtistClick = { artist -> callbacks.onSubmitSearch(artist.name) }
            )
        }
        if (matches.albums.isNotEmpty() && selectedFilter in setOf(SearchFilter.ALL, SearchFilter.ALBUMS)) {
            SearchAlbumsResults(
                albums = matches.albums,
                onAlbumClick = { album -> callbacks.onSubmitSearch(album.title) }
            )
        }
        if (matches.tracks.isNotEmpty() && selectedFilter in setOf(SearchFilter.ALL, SearchFilter.SONGS)) {
            SearchSongsResults(
                tracks = matches.tracks,
                activeTrackId = activeTrackId,
                likedTrackIds = likedTrackIds,
                callbacks = callbacks
            )
        }
        if (matches.playlists.isNotEmpty() && selectedFilter in setOf(SearchFilter.ALL, SearchFilter.PLAYLISTS)) {
            SearchPlaylistsResults(
                playlists = matches.playlists,
                onPlaylistClick = { playlist -> callbacks.onSubmitSearch(playlist.title) }
            )
        }
    }
}

@Composable
private fun SearchPartialErrorNotice(errors: List<com.vynl.core.source.SourceError>) {
    val spacing = VynlThemeTokens.spacing
    Surface(
        shape = VynlShapeTokens.sleeveSmall,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md)
            .testTag("search_partial_error_notice")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Some sources could not respond",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error
            )
            errors.distinctBy { it.source }.take(3).forEach { err ->
                Text(
                    text = "${err.source.displayName}: ${err.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SearchArtistsResults(artists: List<ArtistItem>, onArtistClick: (ArtistItem) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Artists")
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            items(artists, key = { it.id }) { artist ->
                VynlArtistCircleTile(
                    name = artist.name,
                    subtitle = artist.source.badgeLabel,
                    artwork = artist.artwork,
                    artworkUrl = artist.artworkUrl,
                    onClick = { onArtistClick(artist) }
                )
            }
        }
    }
}

@Composable
private fun SearchAlbumsResults(albums: List<AlbumItem>, onAlbumClick: (AlbumItem) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Albums")
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            items(albums, key = { it.id }) { album ->
                VynlMediaCard(
                    title = album.title,
                    subtitle = "${album.artist} · ${album.year}",
                    artwork = album.artwork,
                    artworkUrl = album.artworkUrl,
                    badgeLabel = album.source.badgeLabel,
                    onClick = { onAlbumClick(album) }
                )
            }
        }
    }
}

@Composable
private fun SearchSongsResults(
    tracks: List<TrackItem>,
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    callbacks: SearchScreenCallbacks
) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Songs")
        tracks.forEach { track ->
            VynlTrackRow(
                title = track.title,
                artist = track.artist,
                durationSeconds = track.durationSeconds,
                sourceBadge = track.source.badgeLabel,
                artwork = track.artwork,
                artworkUrl = track.artworkUrl,
                isLiked = track.id in likedTrackIds,
                isActive = track.id == activeTrackId,
                onPlayClick = { callbacks.onPlayTrack(track, tracks) },
                onLikeClick = { callbacks.onToggleLike(track.id) },
                onMoreClick = {},
                onPlayNextClick = { callbacks.onPlayNext(track) },
                onAddToQueueClick = { callbacks.onAddToQueue(track) },
                modifier = Modifier.padding(horizontal = spacing.xs)
            )
        }
    }
}

@Composable
private fun SearchPlaylistsResults(playlists: List<PlaylistItem>, onPlaylistClick: (PlaylistItem) -> Unit) {
    val spacing = VynlThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VynlSectionHeader(title = "Playlists")
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            items(playlists, key = { it.id }) { playlist ->
                VynlMediaCard(
                    title = playlist.title,
                    subtitle = playlist.subtitle,
                    artwork = playlist.artwork,
                    artworkUrl = playlist.artworkUrl,
                    badgeLabel = playlist.source.badgeLabel,
                    onClick = { onPlaylistClick(playlist) }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchDarkPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.DARK)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SearchScreen(
                uiState = SearchUiState(
                    activeSources = listOf(SourceKind.AUDIUS),
                    history = listOf("Analog Drift", "Ambient Dub"),
                    trendingState = ContentState.Success(VynlShowcaseCatalog.tracks.take(3))
                ),
                activeTrackId = "trk_01",
                likedTrackIds = setOf("trk_01"),
                bottomContentPadding = 80.dp,
                listState = rememberLazyListState(),
                callbacks = SearchScreenCallbacks()
            )
        }
    }
}
