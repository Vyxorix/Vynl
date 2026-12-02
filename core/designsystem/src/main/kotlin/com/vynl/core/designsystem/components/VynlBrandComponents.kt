/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vynl.core.designsystem.R
import com.vynl.core.designsystem.theme.VynlMotion
import com.vynl.core.designsystem.theme.VynlTextStyles
import com.vynl.core.designsystem.theme.VynlThemeTokens

fun Modifier.vynlPressScale(
    pressedScale: Float = 0.96f,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val animationsEnabled = VynlThemeTokens.config.animationsEnabled
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = VynlMotion.snappySpring(animationsEnabled),
        label = "pressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun VynlDiscEmblem(modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val accent = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Vynl emblem" }
    ) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(color = surfaceColor, radius = radius, center = center)
        drawCircle(color = ringColor, radius = radius * 0.92f, center = center, style = Stroke(width = 1.2.dp.toPx()))
        drawCircle(color = ringColor, radius = radius * 0.64f, center = center, style = Stroke(width = 0.9.dp.toPx()))
        drawCircle(color = accent, radius = radius * 0.24f, center = center)
        drawCircle(color = surfaceColor, radius = radius * 0.08f, center = center)
        // Stylized tonearm needle cut
        drawLine(
            color = accent,
            start = Offset(center.x + radius * 0.66f, center.y - radius * 0.56f),
            end = Offset(center.x + radius * 0.16f, center.y + radius * 0.28f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun VynlWordmark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.testTag("vynl_wordmark"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VynlDiscEmblem(size = 28.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "VYNL",
            style = VynlTextStyles.wordmark,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun VynlAvatarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescriptionText: String = "Open local profile hub"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val ringColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .vynlPressScale(0.93f, interactionSource)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("header_avatar_button"),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_profile_avatar),
            contentDescription = contentDescriptionText,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .border(width = 1.5.dp, color = ringColor, shape = CircleShape)
        )
    }
}

@Composable
fun VynlNotificationBell(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (!visible) return
    IconButton(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("header_notifications_button")
    ) {
        Icon(
            imageVector = Icons.Outlined.Notifications,
            contentDescription = "Local notifications",
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun VynlSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = VynlThemeTokens.spacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
