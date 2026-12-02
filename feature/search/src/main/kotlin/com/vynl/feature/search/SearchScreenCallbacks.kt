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
import com.vynl.core.model.SearchFilter
import com.vynl.core.model.SourceKind
import com.vynl.core.model.TrackItem

@Immutable
data class SearchScreenCallbacks(
    val onQueryChange: (String) -> Unit = {},
    val onSubmitSearch: (String) -> Unit = {},
    val onSelectFilter: (SearchFilter) -> Unit = {},
    val onSelectSource: (SourceKind?) -> Unit = {},
    val onDeleteHistoryItem: (String) -> Unit = {},
    val onClearHistory: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onResetSearch: () -> Unit = {},
    val onPlayTrack: (TrackItem, List<TrackItem>) -> Unit = { _, _ -> },
    val onPlayNext: (TrackItem) -> Unit = {},
    val onAddToQueue: (TrackItem) -> Unit = {},
    val onToggleLike: (String) -> Unit = {}
)
