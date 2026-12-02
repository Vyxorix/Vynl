/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.feature.player

import androidx.compose.runtime.Immutable
import com.vynl.core.model.AudioFocusMode
import com.vynl.core.model.PlayerPanel
import com.vynl.core.model.TrackItem

@Immutable
data class FullPlayerCallbacks(
    val onMinimize: () -> Unit = {},
    val onTogglePlayPause: () -> Unit = {},
    val onPreviousClick: () -> Unit = {},
    val onNextClick: () -> Unit = {},
    val onSeekFraction: (Float) -> Unit = {},
    val onSeekBySeconds: (Int) -> Unit = {},
    val onToggleLike: (String) -> Unit = {},
    val onToggleShuffle: () -> Unit = {},
    val onCycleRepeat: () -> Unit = {},
    val onSelectPanel: (PlayerPanel) -> Unit = {},
    val onSelectSleepTimer: (Int?) -> Unit = {},
    val onSelectQueueTrack: (TrackItem) -> Unit = {},
    val onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    val onRemoveQueueItem: (Int) -> Unit = {},
    val onClearQueue: () -> Unit = {},
    val onSelectPlaybackSpeed: (Float) -> Unit = {},
    val onSelectAudioFocusMode: (AudioFocusMode) -> Unit = {},
    val onTogglePauseOnHeadphoneUnplug: (Boolean) -> Unit = {},
    val onToggleBluetoothAutoResume: (Boolean) -> Unit = {},
    val onDismissError: () -> Unit = {}
)
