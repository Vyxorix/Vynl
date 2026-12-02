/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vynl.core.model.UiDensity

@Immutable
data class VynlSpacingTokens(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val minTouchTarget: Dp = 48.dp,
    val miniPlayerHeight: Dp = 66.dp
)

fun spacingForDensity(density: UiDensity): VynlSpacingTokens = when (density) {
    UiDensity.COMPACT -> VynlSpacingTokens(
        xxs = 4.dp,
        xs = 6.dp,
        sm = 10.dp,
        md = 12.dp,
        lg = 18.dp,
        xl = 24.dp
    )
    UiDensity.STANDARD -> VynlSpacingTokens()
    UiDensity.SPACIOUS -> VynlSpacingTokens(
        xxs = 6.dp,
        xs = 10.dp,
        sm = 14.dp,
        md = 20.dp,
        lg = 28.dp,
        xl = 36.dp
    )
}

val VynlShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object VynlShapeTokens {
    val pill = CircleShape
    val sleeveSmall = RoundedCornerShape(8.dp)
    val sleeveMedium = RoundedCornerShape(14.dp)
    val sleeveLarge = RoundedCornerShape(20.dp)
    val miniPlayer = RoundedCornerShape(16.dp)
}

object VynlMotion {
    const val THEME_CROSSFADE_MS = 320
    const val REDUCED_MOTION_MS = 120
    const val SHIMMER_DURATION_MS = 1200
    const val STAGGER_STEP_MS = 45
    const val STAGGER_CAP_ITEMS = 6

    val emphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun <T> snappySpring(animationsEnabled: Boolean): SpringSpec<T> = if (animationsEnabled) {
        spring(dampingRatio = 0.72f, stiffness = 600f)
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    }

    fun <T> fluidSpring(animationsEnabled: Boolean): SpringSpec<T> = if (animationsEnabled) {
        spring(dampingRatio = 0.84f, stiffness = 360f)
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    }

    fun <T> expressiveSpring(animationsEnabled: Boolean): SpringSpec<T> = if (animationsEnabled) {
        spring(dampingRatio = 0.62f, stiffness = 420f)
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    }
}

enum class VynlHapticCue {
    SELECTION_TICK,
    TRANSPORT_CONFIRM,
    DESTRUCTIVE_ALERT
}

class VynlHapticsController(private val hapticFeedback: HapticFeedback, private val enabled: Boolean) {
    fun trigger(cue: VynlHapticCue) {
        if (!enabled) return
        when (cue) {
            VynlHapticCue.SELECTION_TICK -> hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            VynlHapticCue.TRANSPORT_CONFIRM -> hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            VynlHapticCue.DESTRUCTIVE_ALERT -> hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}
