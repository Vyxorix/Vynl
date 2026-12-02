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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.components.VynlArtworkImage
import com.vynl.core.designsystem.theme.VynlHapticCue
import com.vynl.core.designsystem.theme.VynlMotion
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.VynlThemeConfig
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GlobalMiniPlayer(
    playerState: PlayerShellState,
    onTogglePlayPause: () -> Unit,
    onNextClick: () -> Unit,
    onPreviousClick: () -> Unit = {},
    onExpandPlayer: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier
) {
    val track = playerState.currentTrack ?: return
    val haptics = VynlThemeTokens.haptics
    val animationsEnabled = VynlThemeTokens.config.animationsEnabled
    val scope = rememberCoroutineScope()
    val verticalDragOffset = remember { Animatable(0f) }
    var horizontalAccum by remember(track.id) { mutableFloatStateOf(0f) }

    val artworkSharedModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                state = rememberSharedContentState(key = "player_artwork_${track.id}"),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    } else {
        Modifier
    }

    Surface(
        shape = VynlShapeTokens.miniPlayer,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(0, verticalDragOffset.value.roundToInt()) }
            .miniPlayerGestures(
                trackId = track.id,
                animationsEnabled = animationsEnabled,
                verticalDragOffset = verticalDragOffset,
                onVerticalExpand = {
                    haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                    onExpandPlayer()
                },
                onNext = {
                    horizontalAccum = 0f
                    haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                    onNextClick()
                },
                onPrevious = {
                    horizontalAccum = 0f
                    haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                    onPreviousClick()
                },
                onHorizontalDelta = { horizontalAccum += it },
                onHorizontalReset = { horizontalAccum = 0f },
                currentHorizontalAccum = { horizontalAccum }
            )
            .clip(VynlShapeTokens.miniPlayer)
            .clickable { onExpandPlayer() }
            .testTag("global_mini_player")
    ) {
        Column {
            MiniPlayerRow(
                playerState = playerState,
                artworkSharedModifier = artworkSharedModifier,
                animationsEnabled = animationsEnabled,
                onTogglePlayPause = {
                    haptics?.trigger(VynlHapticCue.TRANSPORT_CONFIRM)
                    onTogglePlayPause()
                },
                onNextClick = {
                    haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                    onNextClick()
                }
            )
            MiniPlayerProgressBar(
                isBuffering = playerState.isBuffering,
                progressFraction = playerState.progressFraction
            )
        }
    }
}

@Composable
private fun Modifier.miniPlayerGestures(
    trackId: String,
    animationsEnabled: Boolean,
    verticalDragOffset: Animatable<Float, *>,
    onVerticalExpand: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onHorizontalDelta: (Float) -> Unit,
    onHorizontalReset: () -> Unit,
    currentHorizontalAccum: () -> Float
): Modifier {
    val scope = rememberCoroutineScope()
    return this
        .pointerInput(trackId) {
            detectVerticalDragGestures(
                onDragEnd = {
                    val shouldExpand = verticalDragOffset.value < -36f
                    scope.launch {
                        verticalDragOffset.animateTo(0f, VynlMotion.fluidSpring(animationsEnabled))
                    }
                    if (shouldExpand) onVerticalExpand()
                },
                onDragCancel = {
                    scope.launch {
                        verticalDragOffset.animateTo(0f, VynlMotion.fluidSpring(animationsEnabled))
                    }
                },
                onVerticalDrag = { _, dragAmount ->
                    scope.launch {
                        val next = (verticalDragOffset.value + dragAmount).coerceIn(-96f, 12f)
                        verticalDragOffset.snapTo(next)
                    }
                }
            )
        }
        .pointerInput(trackId) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val accum = currentHorizontalAccum()
                    when {
                        accum < -64f -> onNext()
                        accum > 64f -> onPrevious()
                        else -> onHorizontalReset()
                    }
                },
                onDragCancel = onHorizontalReset,
                onHorizontalDrag = { _, dragAmount -> onHorizontalDelta(dragAmount) }
            )
        }
}

@Composable
private fun MiniPlayerRow(
    playerState: PlayerShellState,
    artworkSharedModifier: Modifier,
    animationsEnabled: Boolean,
    onTogglePlayPause: () -> Unit,
    onNextClick: () -> Unit
) {
    val track = playerState.currentTrack ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedContent(
            targetState = track,
            transitionSpec = {
                fadeIn(tween(if (animationsEnabled) 260 else 0)) togetherWith
                    fadeOut(tween(if (animationsEnabled) 260 else 0))
            },
            label = "miniPlayerArtCrossfade",
            modifier = artworkSharedModifier
                .size(46.dp)
                .clip(VynlShapeTokens.sleeveSmall)
        ) { activeTrack ->
            VynlArtworkImage(
                artwork = activeTrack.artwork,
                artworkUrl = activeTrack.artworkUrl,
                contentDescription = "${activeTrack.album} artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (playerState.isBuffering) {
                    "Buffering · ${track.artist}"
                } else {
                    "${track.artist} · ${track.source.badgeLabel}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("mini_player_play_pause")
        ) {
            Icon(
                imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        IconButton(
            onClick = onNextClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("mini_player_next")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next track",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(isBuffering: Boolean, progressFraction: Float) {
    if (isBuffering) {
        LinearProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
        )
    } else {
        LinearProgressIndicator(
            progress = { progressFraction },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun MiniPlayerDarkPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.DARK)) {
        Box(modifier = Modifier.padding(12.dp)) {
            GlobalMiniPlayer(
                playerState = PlayerShellState(
                    currentTrack = VynlShowcaseCatalog.tracks.first(),
                    isPlaying = true,
                    positionSeconds = 108
                ),
                onTogglePlayPause = {},
                onNextClick = {},
                onExpandPlayer = {}
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun MiniPlayerLightPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.LIGHT)) {
        Box(modifier = Modifier.padding(12.dp)) {
            GlobalMiniPlayer(
                playerState = PlayerShellState(
                    currentTrack = VynlShowcaseCatalog.tracks[1],
                    isPlaying = false,
                    positionSeconds = 64
                ),
                onTogglePlayPause = {},
                onNextClick = {},
                onExpandPlayer = {}
            )
        }
    }
}
