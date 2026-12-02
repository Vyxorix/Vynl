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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.VynlThemeConfig

val LocalVynlSpacing = staticCompositionLocalOf { VynlSpacingTokens() }
val LocalVynlThemeConfig = staticCompositionLocalOf { VynlThemeConfig() }
val LocalVynlHaptics = staticCompositionLocalOf<VynlHapticsController?> { null }
val LocalVynlIsDark = staticCompositionLocalOf { true }

object VynlThemeTokens {
    val spacing: VynlSpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalVynlSpacing.current

    val config: VynlThemeConfig
        @Composable
        @ReadOnlyComposable
        get() = LocalVynlThemeConfig.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalVynlIsDark.current

    val haptics: VynlHapticsController?
        @Composable
        @ReadOnlyComposable
        get() = LocalVynlHaptics.current
}

@Composable
fun VynlTheme(
    config: VynlThemeConfig = VynlThemeConfig(),
    dynamicAccentColor: Color? = null,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (config.surfaceMode) {
        SurfaceMode.DARK, SurfaceMode.AMOLED -> true
        SurfaceMode.LIGHT -> false
        SurfaceMode.SYSTEM -> systemDark
    }
    val targetScheme = remember(config.surfaceMode, systemDark, config.paletteId, dynamicAccentColor) {
        resolveVynlColorScheme(
            surfaceMode = config.surfaceMode,
            isSystemDark = systemDark,
            paletteId = config.paletteId,
            dynamicAccentColor = if (config.dynamicArtColor) dynamicAccentColor else null
        )
    }

    val duration = if (config.animationsEnabled) {
        VynlMotion.THEME_CROSSFADE_MS
    } else {
        VynlMotion.REDUCED_MOTION_MS
    }

    val animatedScheme = animateVynlColorScheme(target = targetScheme, durationMs = duration)
    val spacing = remember(config.density) { spacingForDensity(config.density) }
    val hapticFeedback = LocalHapticFeedback.current
    val hapticsController = remember(hapticFeedback, config.hapticsEnabled) {
        VynlHapticsController(hapticFeedback, config.hapticsEnabled)
    }

    CompositionLocalProvider(
        LocalVynlSpacing provides spacing,
        LocalVynlThemeConfig provides config,
        LocalVynlHaptics provides hapticsController,
        LocalVynlIsDark provides effectiveDark
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = VynlTypography,
            shapes = VynlShapes,
            content = content
        )
    }
}

@Composable
private fun animateVynlColorScheme(target: ColorScheme, durationMs: Int): ColorScheme {
    val spec = tween<Color>(durationMillis = durationMs, easing = VynlMotion.emphasizedEasing)
    val primary = animateColorAsState(target.primary, spec, label = "primary").value
    val onPrimary = animateColorAsState(target.onPrimary, spec, label = "onPrimary").value
    val primaryContainer = animateColorAsState(target.primaryContainer, spec, label = "primaryContainer").value
    val onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer").value
    val secondary = animateColorAsState(target.secondary, spec, label = "secondary").value
    val background = animateColorAsState(target.background, spec, label = "background").value
    val onBackground = animateColorAsState(target.onBackground, spec, label = "onBackground").value
    val surface = animateColorAsState(target.surface, spec, label = "surface").value
    val onSurface = animateColorAsState(target.onSurface, spec, label = "onSurface").value
    val surfaceVariant = animateColorAsState(target.surfaceVariant, spec, label = "surfaceVariant").value
    val onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVariant").value
    val surfaceContainerLow = animateColorAsState(target.surfaceContainerLow, spec, label = "surfaceLow").value
    val surfaceContainer = animateColorAsState(target.surfaceContainer, spec, label = "surfaceContainer").value
    val surfaceContainerHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "surfaceHigh").value
    val outlineVariant = animateColorAsState(target.outlineVariant, spec, label = "outlineVariant").value

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        outlineVariant = outlineVariant
    )
}
