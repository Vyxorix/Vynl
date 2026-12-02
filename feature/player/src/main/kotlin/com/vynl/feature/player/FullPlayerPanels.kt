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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vynl.core.designsystem.components.VynlFilterChip
import com.vynl.core.designsystem.components.formatDurationSeconds
import com.vynl.core.designsystem.theme.VynlHapticCue
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTextStyles
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.AudioFocusMode
import com.vynl.core.model.PlayerPanel
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.TrackItem
import com.vynl.core.model.VynlPlaybackSpeeds

@Composable
internal fun PlayerContextPanel(
    panel: PlayerPanel,
    playerState: PlayerShellState,
    track: TrackItem,
    callbacks: FullPlayerCallbacks,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = VynlShapeTokens.sleeveMedium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (panel) {
                PlayerPanel.QUEUE -> QueuePanelContent(playerState = playerState, callbacks = callbacks)
                PlayerPanel.LYRICS -> LyricsPanelContent()
                PlayerPanel.SONG_INFO -> SongInfoPanelContent(track = track)
                PlayerPanel.SLEEP_TIMER -> SleepTimerPanelContent(
                    sleepTimerMinutes = playerState.sleepTimerMinutes,
                    onSelectSleepTimer = callbacks.onSelectSleepTimer
                )
                PlayerPanel.AUDIO_SETTINGS -> AudioSettingsPanelContent(
                    playerState = playerState,
                    callbacks = callbacks
                )
                PlayerPanel.NONE -> Unit
            }
        }
    }
}

@Composable
private fun QueuePanelContent(playerState: PlayerShellState, callbacks: FullPlayerCallbacks) {
    val haptics = VynlThemeTokens.haptics
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Queue (${playerState.queue.size})",
            style = MaterialTheme.typography.titleMedium
        )
        if (playerState.queue.isNotEmpty()) {
            TextButton(
                onClick = {
                    haptics?.trigger(VynlHapticCue.DESTRUCTIVE_ALERT)
                    callbacks.onClearQueue()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("queue_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear")
            }
        }
    }
    if (playerState.queue.isEmpty()) {
        Text(
            text = "Queue is empty. Search Audius or tap any track to begin playback.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        playerState.queue.forEachIndexed { idx, item ->
            val isCurrent = idx == playerState.currentIndex && item.id == playerState.currentTrack?.id
            QueueRowItem(
                index = idx,
                totalCount = playerState.queue.size,
                item = item,
                isCurrent = isCurrent,
                onSelect = { callbacks.onSelectQueueTrack(item) },
                onMoveUp = { callbacks.onMoveQueueItem(idx, idx - 1) },
                onMoveDown = { callbacks.onMoveQueueItem(idx, idx + 1) },
                onRemove = { callbacks.onRemoveQueueItem(idx) }
            )
        }
    }
}

@Composable
private fun QueueRowItem(
    index: Int,
    totalCount: Int,
    item: TrackItem,
    isCurrent: Boolean,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val haptics = VynlThemeTokens.haptics
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onSelect)
            .padding(vertical = 4.dp, horizontal = 4.dp)
            .testTag("queue_item_$index"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "%02d".format(index + 1),
            style = VynlTextStyles.tabularMono,
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${item.artist} · ${formatDurationSeconds(item.durationSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = {
                haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                onMoveUp()
            },
            enabled = index > 0,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("queue_move_up_$index")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Move ${item.title} up",
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(
            onClick = {
                haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                onMoveDown()
            },
            enabled = index < totalCount - 1,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("queue_move_down_$index")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Move ${item.title} down",
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(
            onClick = {
                haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                onRemove()
            },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("queue_remove_$index")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove ${item.title} from queue",
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun LyricsPanelContent() {
    Text("Lyrics", style = MaterialTheme.typography.titleMedium)
    Text(
        text = "Synced LRCLIB lyrics integration unlocks in a later phase.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SongInfoPanelContent(track: TrackItem) {
    Text("Recording & Source Details", style = MaterialTheme.typography.titleMedium)
    Text("Source: ${track.source.displayName}", style = MaterialTheme.typography.bodyMedium)
    Text("Format: ${track.qualityBadge}", style = MaterialTheme.typography.bodyMedium)
    Text("Source ID: ${track.sourceTrackId}", style = VynlTextStyles.tabularMono)
    Text(
        text = "Attribution: ${track.licenseNote ?: "User Library"}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SleepTimerPanelContent(sleepTimerMinutes: Int?, onSelectSleepTimer: (Int?) -> Unit) {
    Text("Sleep Timer", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(null to "Off", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
            VynlFilterChip(
                label = label,
                selected = sleepTimerMinutes == mins,
                onClick = { onSelectSleepTimer(mins) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioSettingsPanelContent(playerState: PlayerShellState, callbacks: FullPlayerCallbacks) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.GraphicEq,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Playback Speed & Audio Routing", style = MaterialTheme.typography.titleMedium)
    }

    Text("Playback Speed", style = MaterialTheme.typography.labelLarge)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        VynlPlaybackSpeeds.presets.forEach { speed ->
            val label = "${speed}x"
            VynlFilterChip(
                label = label,
                selected = kotlin.math.abs(playerState.playbackSpeed - speed) < 0.01f,
                onClick = { callbacks.onSelectPlaybackSpeed(speed) },
                modifier = Modifier.testTag("speed_chip_$label")
            )
        }
    }

    Text("Audio Focus Interruption", style = MaterialTheme.typography.labelLarge)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AudioFocusMode.entries.forEach { mode ->
            VynlFilterChip(
                label = mode.label,
                selected = playerState.audioFocusMode == mode,
                onClick = { callbacks.onSelectAudioFocusMode(mode) },
                modifier = Modifier.testTag("focus_chip_${mode.name}")
            )
        }
    }

    AudioSwitchRow(
        title = "Pause on headphone unplug",
        subtitle = "Automatically pause when wired or BT output becomes noisy",
        checked = playerState.pauseOnHeadphoneUnplug,
        onCheckedChange = callbacks.onTogglePauseOnHeadphoneUnplug,
        testTag = "toggle_headphone_unplug"
    )
    AudioSwitchRow(
        title = "Bluetooth auto-resume",
        subtitle = "Resume playback when paired Bluetooth audio reconnects",
        checked = playerState.bluetoothAutoResume,
        onCheckedChange = callbacks.onToggleBluetoothAutoResume,
        testTag = "toggle_bluetooth_auto_resume"
    )
}

@Composable
private fun AudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
