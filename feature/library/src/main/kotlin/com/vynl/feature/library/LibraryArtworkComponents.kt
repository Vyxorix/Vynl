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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.vynl.core.designsystem.components.VynlArtworkImage
import com.vynl.core.designsystem.theme.VynlHapticCue
import com.vynl.core.designsystem.theme.VynlShapeTokens
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.LibraryPlaylist

@Composable
fun VynlPlaylistCoverArt(
    playlist: LibraryPlaylist,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = VynlShapeTokens.sleeveSmall
) {
    val customUri = playlist.coverImageUri?.takeIf { it.isNotBlank() }
    val keys = playlist.collageArtworkKeys
    val urls = playlist.collageArtworkUrls

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
    ) {
        when {
            customUri != null -> {
                VynlArtworkImage(
                    artwork = keys.firstOrNull() ?: ArtworkKey.AMBER_SLEEVE,
                    artworkUrl = customUri,
                    contentDescription = "${playlist.title} custom cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            keys.size >= 4 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CollageCell(keys[0], urls.getOrNull(0), Modifier.weight(1f).fillMaxHeight())
                        CollageCell(keys[1], urls.getOrNull(1), Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CollageCell(keys[2], urls.getOrNull(2), Modifier.weight(1f).fillMaxHeight())
                        CollageCell(keys[3], urls.getOrNull(3), Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            keys.size >= 2 -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    CollageCell(keys[0], urls.getOrNull(0), Modifier.weight(1f).fillMaxHeight())
                    CollageCell(keys[1], urls.getOrNull(1), Modifier.weight(1f).fillMaxHeight())
                }
            }
            else -> {
                VynlArtworkImage(
                    artwork = keys.firstOrNull() ?: ArtworkKey.AMBER_SLEEVE,
                    artworkUrl = urls.firstOrNull(),
                    contentDescription = "${playlist.title} cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (playlist.isSmartPlaylist) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Smart playlist",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(3.dp)
                        .size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun CollageCell(artwork: ArtworkKey, artworkUrl: String?, modifier: Modifier = Modifier) {
    VynlArtworkImage(
        artwork = artwork,
        artworkUrl = artworkUrl,
        contentDescription = "",
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

@Composable
fun DraggableOrderRowContainer(
    index: Int,
    itemCount: Int,
    itemHeightDp: Dp = 76.dp,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (dragHandleModifier: Modifier) -> Unit
) {
    val itemHeightPx = with(LocalDensity.current) { itemHeightDp.toPx() }
    val haptics = VynlThemeTokens.haptics
    val currentIndex by rememberUpdatedState(index)
    val currentCount by rememberUpdatedState(itemCount)
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableFloatStateOf(0f) }

    val dragHandleModifier = Modifier.pointerInput(itemHeightPx) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                isDragging = 1f
                haptics?.trigger(VynlHapticCue.SELECTION_TICK)
            },
            onDragEnd = {
                isDragging = 0f
                dragOffsetY = 0f
            },
            onDragCancel = {
                isDragging = 0f
                dragOffsetY = 0f
            },
            onDrag = { change, dragAmount ->
                change.consume()
                dragOffsetY += dragAmount.y
                val threshold = itemHeightPx * 0.65f
                if (dragOffsetY > threshold && currentIndex < currentCount - 1) {
                    val from = currentIndex
                    val to = currentIndex + 1
                    dragOffsetY -= itemHeightPx
                    haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                    onMove(from, to)
                } else if (dragOffsetY < -threshold && currentIndex > 0) {
                    val from = currentIndex
                    val to = currentIndex - 1
                    dragOffsetY += itemHeightPx
                    haptics?.trigger(VynlHapticCue.SELECTION_TICK)
                    onMove(from, to)
                }
            }
        )
    }

    Box(
        modifier = modifier
            .zIndex(if (isDragging > 0f) 10f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                val scale = if (isDragging > 0f) 1.02f else 1f
                scaleX = scale
                scaleY = scale
            }
    ) {
        content(dragHandleModifier)
    }
}

@Composable
fun PlaylistDragHandleIcon(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Rounded.DragHandle,
        contentDescription = "Drag to reorder",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.size(22.dp)
    )
}
