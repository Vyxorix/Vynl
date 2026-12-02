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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.SpeakerGroup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.components.VynlArtworkImage
import com.vynl.core.designsystem.components.VynlSourceBadge
import com.vynl.core.designsystem.components.VynlStylusSlider
import com.vynl.core.designsystem.components.formatDurationSeconds
import com.vynl.core.designsystem.theme.VynlHapticCue
import com.vynl.core.designsystem.theme.VynlMotion
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlTextStyles
import com.vynl.core.designsystem.theme.VynlTheme
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.PlayerPanel
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.RepeatMode
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.TrackItem
import com.vynl.core.model.VynlThemeConfig
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FullPlayerScreen(
    playerState: PlayerShellState,
    likedTrackIds: Set<String>,
    callbacks: FullPlayerCallbacks,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = callbacks.onMinimize)

    val track = playerState.currentTrack ?: return
    val isLiked = track.id in likedTrackIds
    val spacing = VynlThemeTokens.spacing
    val haptics = VynlThemeTokens.haptics
    val animationsEnabled = VynlThemeTokens.config.animationsEnabled
    val scope = rememberCoroutineScope()
    val verticalDragOffset = remember { Animatable(0f) }

    val artScale by animateFloatAsState(
        targetValue = if (playerState.isPlaying) 1f else 0.94f,
        animationSpec = VynlMotion.fluidSpring(animationsEnabled),
        label = "artPlayingScale"
    )
    val ambientGlow = Brush.radialGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
            MaterialTheme.colorScheme.background
        )
    )

    val togglePanel: (PlayerPanel) -> Unit = { target ->
        callbacks.onSelectPanel(if (playerState.activePanel == target) PlayerPanel.NONE else target)
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(0, verticalDragOffset.value.roundToInt()) }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (verticalDragOffset.value > 180f) {
                            callbacks.onMinimize()
                        } else {
                            scope.launch {
                                verticalDragOffset.animateTo(0f, VynlMotion.fluidSpring(animationsEnabled))
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            verticalDragOffset.animateTo(0f, VynlMotion.fluidSpring(animationsEnabled))
                        }
                    },
                    onVerticalDrag = { _, dragAmount ->
                        scope.launch {
                            val next = (verticalDragOffset.value + dragAmount).coerceAtLeast(0f)
                            verticalDragOffset.snapTo(next)
                        }
                    }
                )
            }
            .testTag("full_player_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ambientGlow)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .align(Alignment.Center)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.lg, vertical = spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FullPlayerTopBar(
                    sourceBadge = "${track.source.badgeLabel} · ${track.qualityBadge}",
                    onMinimize = callbacks.onMinimize,
                    onToggleSongInfo = { togglePanel(PlayerPanel.SONG_INFO) }
                )
                if (playerState.playbackError != null) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    PlayerErrorBanner(
                        message = playerState.playbackError!!,
                        onDismiss = callbacks.onDismissError
                    )
                }
                Spacer(modifier = Modifier.height(spacing.md))
                FullPlayerArtworkSection(
                    track = track,
                    artScale = artScale,
                    animationsEnabled = animationsEnabled,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    onSwipeNext = callbacks.onNextClick,
                    onSwipePrevious = callbacks.onPreviousClick,
                    onDoubleTapSeek = callbacks.onSeekBySeconds
                )
                Spacer(modifier = Modifier.height(spacing.lg))
                FullPlayerMetadataRow(
                    track = track,
                    isLiked = isLiked,
                    onToggleLike = {
                        haptics?.trigger(VynlHapticCue.TRANSPORT_CONFIRM)
                        callbacks.onToggleLike(track.id)
                    }
                )
                Spacer(modifier = Modifier.height(spacing.md))
                FullPlayerSeekBar(
                    progressFraction = playerState.progressFraction,
                    positionSeconds = playerState.positionSeconds,
                    durationSeconds = playerState.effectiveDurationSeconds,
                    isBuffering = playerState.isBuffering,
                    onSeekFraction = callbacks.onSeekFraction
                )
                Spacer(modifier = Modifier.height(spacing.md))
                FullPlayerTransportControls(
                    playerState = playerState,
                    onToggleShuffle = {
                        haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                        callbacks.onToggleShuffle()
                    },
                    onPreviousClick = {
                        haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                        callbacks.onPreviousClick()
                    },
                    onTogglePlayPause = {
                        haptics?.trigger(VynlHapticCue.TRANSPORT_CONFIRM)
                        callbacks.onTogglePlayPause()
                    },
                    onNextClick = {
                        haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                        callbacks.onNextClick()
                    },
                    onCycleRepeat = {
                        haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                        callbacks.onCycleRepeat()
                    }
                )
                Spacer(modifier = Modifier.height(spacing.md))
                FullPlayerBottomActions(
                    activePanel = playerState.activePanel,
                    sleepTimerMinutes = playerState.sleepTimerMinutes,
                    playbackSpeed = playerState.playbackSpeed,
                    onTogglePanel = togglePanel
                )
                AnimatedVisibility(
                    visible = playerState.activePanel != PlayerPanel.NONE,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    PlayerContextPanel(
                        panel = playerState.activePanel,
                        playerState = playerState,
                        track = track,
                        callbacks = callbacks,
                        modifier = Modifier.padding(top = spacing.md, bottom = spacing.md)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        shape = VynlShapeTokens.sleeveSmall,
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("player_error_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss playback error",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun FullPlayerTopBar(sourceBadge: String, onMinimize: () -> Unit, onToggleSongInfo: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onMinimize,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("player_minimize_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Minimize player",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        VynlSourceBadge(label = sourceBadge, highlighted = true)
        IconButton(
            onClick = onToggleSongInfo,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Song info and options",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FullPlayerArtworkSection(
    track: TrackItem,
    artScale: Float,
    animationsEnabled: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    onDoubleTapSeek: (Int) -> Unit
) {
    val spacing = VynlThemeTokens.spacing
    val haptics = VynlThemeTokens.haptics
    val scope = rememberCoroutineScope()
    val horizontalDragX = remember(track.id) { Animatable(0f) }
    var seekCueText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(seekCueText) {
        if (seekCueText != null) {
            delay(650L)
            seekCueText = null
        }
    }

    val sharedMod = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                state = rememberSharedContentState(key = "player_artwork_${track.id}"),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm),
        contentAlignment = Alignment.Center
    ) {
        val artSize = minOf(maxWidth, 332.dp)
        val grooveStroke = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        Box(
            modifier = Modifier
                .size(artSize)
                .offset { IntOffset(horizontalDragX.value.roundToInt(), 0) }
                .pointerInput(track.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val finalX = horizontalDragX.value
                            scope.launch {
                                horizontalDragX.animateTo(0f, VynlMotion.fluidSpring(animationsEnabled))
                            }
                            when {
                                finalX < -90f -> {
                                    haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                                    onSwipeNext()
                                }
                                finalX > 90f -> {
                                    haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                                    onSwipePrevious()
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                horizontalDragX.animateTo(0f, VynlMotion.fluidSpring(animationsEnabled))
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            scope.launch {
                                val clamped = (horizontalDragX.value + dragAmount).coerceIn(-160f, 160f)
                                horizontalDragX.snapTo(clamped)
                            }
                        }
                    )
                }
                .pointerInput(track.id) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val delta = if (offset.x < size.width / 2f) -10 else 10
                            seekCueText = if (delta < 0) "-10s" else "+10s"
                            haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                            onDoubleTapSeek(delta)
                        }
                    )
                }
                .testTag("full_player_artwork"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = grooveStroke,
                    radius = size.minDimension * 0.495f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            AnimatedContent(
                targetState = track,
                transitionSpec = {
                    fadeIn(tween(if (animationsEnabled) 280 else 0)) togetherWith
                        fadeOut(tween(if (animationsEnabled) 280 else 0))
                },
                label = "fullPlayerArtworkCrossfade",
                modifier = sharedMod
                    .fillMaxSize()
                    .padding(10.dp)
                    .scale(artScale)
                    .aspectRatio(1f)
                    .clip(VynlShapeTokens.sleeveLarge)
            ) { activeTrack ->
                VynlArtworkImage(
                    artwork = activeTrack.artwork,
                    artworkUrl = activeTrack.artworkUrl,
                    contentDescription = "${activeTrack.album} artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            AnimatedVisibility(
                visible = seekCueText != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = VynlShapeTokens.pill,
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = seekCueText.orEmpty(),
                        style = VynlTextStyles.tabularMono,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FullPlayerMetadataRow(track: TrackItem, isLiked: Boolean, onToggleLike: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${track.artist} · ${track.album}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onToggleLike,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("player_like_button")
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (isLiked) "Unlike track" else "Like track",
                tint = if (isLiked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun FullPlayerSeekBar(
    progressFraction: Float,
    positionSeconds: Int,
    durationSeconds: Int,
    isBuffering: Boolean,
    onSeekFraction: (Float) -> Unit
) {
    if (isBuffering) {
        LinearProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        )
    } else {
        VynlStylusSlider(
            value = progressFraction,
            onValueChange = onSeekFraction
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = formatDurationSeconds(positionSeconds),
            style = VynlTextStyles.tabularMono,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = formatDurationSeconds(durationSeconds),
            style = VynlTextStyles.tabularMono,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FullPlayerTransportControls(
    playerState: PlayerShellState,
    onToggleShuffle: () -> Unit,
    onPreviousClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextClick: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val activeTint = MaterialTheme.colorScheme.primary
    val idleTint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.minimumInteractiveComponentSize()) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (playerState.isShuffleEnabled) activeTint else idleTint
            )
        }
        IconButton(onClick = onPreviousClick, modifier = Modifier.minimumInteractiveComponentSize()) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous track",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(34.dp)
            )
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .clickable(onClick = onTogglePlayPause)
                .testTag("player_play_pause_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        IconButton(onClick = onNextClick, modifier = Modifier.minimumInteractiveComponentSize()) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next track",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(34.dp)
            )
        }
        IconButton(onClick = onCycleRepeat, modifier = Modifier.minimumInteractiveComponentSize()) {
            val icon = if (playerState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
            Icon(
                imageVector = icon,
                contentDescription = "Repeat mode",
                tint = if (playerState.repeatMode != RepeatMode.OFF) activeTint else idleTint
            )
        }
    }
}

@Composable
private fun FullPlayerBottomActions(
    activePanel: PlayerPanel,
    sleepTimerMinutes: Int?,
    playbackSpeed: Float,
    onTogglePanel: (PlayerPanel) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        PlayerPanelToggle(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            label = "Queue",
            selected = activePanel == PlayerPanel.QUEUE,
            onClick = { onTogglePanel(PlayerPanel.QUEUE) },
            testTag = "panel_toggle_queue"
        )
        PlayerPanelToggle(
            icon = Icons.Outlined.Lyrics,
            label = "Lyrics",
            selected = activePanel == PlayerPanel.LYRICS,
            onClick = { onTogglePanel(PlayerPanel.LYRICS) },
            testTag = "panel_toggle_lyrics"
        )
        PlayerPanelToggle(
            icon = Icons.Outlined.Bedtime,
            label = sleepTimerMinutes?.let { "${it}m" } ?: "Timer",
            selected = activePanel == PlayerPanel.SLEEP_TIMER,
            onClick = { onTogglePanel(PlayerPanel.SLEEP_TIMER) },
            testTag = "panel_toggle_timer"
        )
        PlayerPanelToggle(
            icon = Icons.Outlined.SpeakerGroup,
            label = if (kotlin.math.abs(playbackSpeed - 1.0f) < 0.01f) "Output" else "${playbackSpeed}x",
            selected = activePanel == PlayerPanel.AUDIO_SETTINGS,
            onClick = { onTogglePanel(PlayerPanel.AUDIO_SETTINGS) },
            testTag = "panel_toggle_audio"
        )
    }
}

@Composable
private fun PlayerPanelToggle(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun FullPlayerDarkPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.DARK)) {
        FullPlayerScreen(
            playerState = PlayerShellState(
                currentTrack = VynlShowcaseCatalog.tracks.first(),
                isPlaying = true,
                positionSeconds = 108,
                queue = VynlShowcaseCatalog.tracks,
                activePanel = PlayerPanel.QUEUE
            ),
            likedTrackIds = setOf("trk_01"),
            callbacks = FullPlayerCallbacks()
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun FullPlayerLightPreview() {
    VynlTheme(config = VynlThemeConfig(surfaceMode = SurfaceMode.LIGHT)) {
        FullPlayerScreen(
            playerState = PlayerShellState(
                currentTrack = VynlShowcaseCatalog.tracks[1],
                isPlaying = false,
                positionSeconds = 75,
                queue = VynlShowcaseCatalog.tracks
            ),
            likedTrackIds = emptySet(),
            callbacks = FullPlayerCallbacks()
        )
    }
}
