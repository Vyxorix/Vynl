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

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.VynlPaletteId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class VynlPaletteSpec(
    val id: VynlPaletteId,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkSecondary: Color,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightSecondary: Color
)

object VynlPalettes {
    val specs: Map<VynlPaletteId, VynlPaletteSpec> = listOf(
        VynlPaletteSpec(
            id = VynlPaletteId.VINYL_AMBER,
            darkPrimary = Color(0xFFE5A93C),
            darkOnPrimary = Color(0xFF1A1204),
            darkPrimaryContainer = Color(0xFF3E2D0F),
            darkSecondary = Color(0xFFD68B59),
            lightPrimary = Color(0xFFA66D07),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFF6E1B5),
            lightSecondary = Color(0xFF8C4E27)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.WAX_CRIMSON,
            darkPrimary = Color(0xFFE63946),
            darkOnPrimary = Color(0xFFFFFFFF),
            darkPrimaryContainer = Color(0xFF471217),
            darkSecondary = Color(0xFFF28482),
            lightPrimary = Color(0xFFB71C2B),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFFAD2D6),
            lightSecondary = Color(0xFF9C4246)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.COBALT_SAPPHIRE,
            darkPrimary = Color(0xFF4F8EF7),
            darkOnPrimary = Color(0xFF061630),
            darkPrimaryContainer = Color(0xFF13294B),
            darkSecondary = Color(0xFF7CA7F9),
            lightPrimary = Color(0xFF1E56C5),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFD6E4FF),
            lightSecondary = Color(0xFF43649E)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.PHOSPHOR_EMERALD,
            darkPrimary = Color(0xFF10B981),
            darkOnPrimary = Color(0xFF032117),
            darkPrimaryContainer = Color(0xFF0A3828),
            darkSecondary = Color(0xFF5EEAD4),
            lightPrimary = Color(0xFF057A55),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFCFF7E8),
            lightSecondary = Color(0xFF286B5B)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.COPPER_TAPE,
            darkPrimary = Color(0xFFD97757),
            darkOnPrimary = Color(0xFF260E07),
            darkPrimaryContainer = Color(0xFF472014),
            darkSecondary = Color(0xFFEAB39E),
            lightPrimary = Color(0xFFA3482B),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFF7DCD2),
            lightSecondary = Color(0xFF7F4F3F)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.JADE_PRESSING,
            darkPrimary = Color(0xFF2DD4BF),
            darkOnPrimary = Color(0xFF04221E),
            darkPrimaryContainer = Color(0xFF0C3B35),
            darkSecondary = Color(0xFF7BE8D9),
            lightPrimary = Color(0xFF0F766E),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFCCF5EF),
            lightSecondary = Color(0xFF2E6A65)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.SOLAR_OCHRE,
            darkPrimary = Color(0xFFF59E0B),
            darkOnPrimary = Color(0xFF241502),
            darkPrimaryContainer = Color(0xFF462A05),
            darkSecondary = Color(0xFFFCD34D),
            lightPrimary = Color(0xFFB45309),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFFDE6BF),
            lightSecondary = Color(0xFF8A5A1C)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.ELECTRIC_VIOLET,
            darkPrimary = Color(0xFF818CF8),
            darkOnPrimary = Color(0xFF0E1138),
            darkPrimaryContainer = Color(0xFF22275C),
            darkSecondary = Color(0xFFA5B4FC),
            lightPrimary = Color(0xFF4338CA),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFE0E2FF),
            lightSecondary = Color(0xFF565196)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.ROSE_QUARTZ,
            darkPrimary = Color(0xFFF472B6),
            darkOnPrimary = Color(0xFF2D071B),
            darkPrimaryContainer = Color(0xFF4E1433),
            darkSecondary = Color(0xFFF9A8D4),
            lightPrimary = Color(0xFFBE185D),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFFCE0ED),
            lightSecondary = Color(0xFF8D3E60)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.ACID_CITRUS,
            darkPrimary = Color(0xFFA3E635),
            darkOnPrimary = Color(0xFF162403),
            darkPrimaryContainer = Color(0xFF2B4507),
            darkSecondary = Color(0xFFBEF264),
            lightPrimary = Color(0xFF4D7C0F),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFE5F6C5),
            lightSecondary = Color(0xFF556E2C)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.ICE_CYAN,
            darkPrimary = Color(0xFF38BDF8),
            darkOnPrimary = Color(0xFF041D29),
            darkPrimaryContainer = Color(0xFF0D354A),
            darkSecondary = Color(0xFF7DD3FC),
            lightPrimary = Color(0xFF0369A1),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFD5EFFC),
            lightSecondary = Color(0xFF35637D)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.TERRACOTTA,
            darkPrimary = Color(0xFFE07A5F),
            darkOnPrimary = Color(0xFF270E08),
            darkPrimaryContainer = Color(0xFF4A2117),
            darkSecondary = Color(0xFFF2CC8F),
            lightPrimary = Color(0xFF9E3E26),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFF7DCD4),
            lightSecondary = Color(0xFF7B5449)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.SUNBURST_CORAL,
            darkPrimary = Color(0xFFFB7185),
            darkOnPrimary = Color(0xFF2E070E),
            darkPrimaryContainer = Color(0xFF52121D),
            darkSecondary = Color(0xFFFDA4AF),
            lightPrimary = Color(0xFFBE123C),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFFDDCE3),
            lightSecondary = Color(0xFF8C3D4D)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.OLIVE_STUDIO,
            darkPrimary = Color(0xFF84CC16),
            darkOnPrimary = Color(0xFF142102),
            darkPrimaryContainer = Color(0xFF273E06),
            darkSecondary = Color(0xFFA3E635),
            lightPrimary = Color(0xFF3F6212),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFE2F2C6),
            lightSecondary = Color(0xFF4E6234)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.PLUM_NOIR,
            darkPrimary = Color(0xFFC084FC),
            darkOnPrimary = Color(0xFF210938),
            darkPrimaryContainer = Color(0xFF3A165E),
            darkSecondary = Color(0xFFD8B4FE),
            lightPrimary = Color(0xFF7E22CE),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFEFDDFC),
            lightSecondary = Color(0xFF6B448D)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.SILVER_CHROME,
            darkPrimary = Color(0xFFD4D4D8),
            darkOnPrimary = Color(0xFF141417),
            darkPrimaryContainer = Color(0xFF2E2E34),
            darkSecondary = Color(0xFFA1A1AA),
            lightPrimary = Color(0xFF3F3F46),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFE4E4E7),
            lightSecondary = Color(0xFF52525B)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.GOLD_LEAF,
            darkPrimary = Color(0xFFFBBF24),
            darkOnPrimary = Color(0xFF241902),
            darkPrimaryContainer = Color(0xFF473307),
            darkSecondary = Color(0xFFFDE68A),
            lightPrimary = Color(0xFF92400E),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFFDF0C4),
            lightSecondary = Color(0xFF7C5A2B)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.OCEAN_TEAL,
            darkPrimary = Color(0xFF06B6D4),
            darkOnPrimary = Color(0xFF031F24),
            darkPrimaryContainer = Color(0xFF083942),
            darkSecondary = Color(0xFF67E8F9),
            lightPrimary = Color(0xFF0E7490),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFCFF4FA),
            lightSecondary = Color(0xFF316777)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.CRIMSON_EMBER,
            darkPrimary = Color(0xFFF97316),
            darkOnPrimary = Color(0xFF281002),
            darkPrimaryContainer = Color(0xFF4D2106),
            darkSecondary = Color(0xFFFDBA74),
            lightPrimary = Color(0xFFC2410C),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFFCE0CE),
            lightSecondary = Color(0xFF8C5332)
        ),
        VynlPaletteSpec(
            id = VynlPaletteId.MINT_CONSOLE,
            darkPrimary = Color(0xFF34D399),
            darkOnPrimary = Color(0xFF042216),
            darkPrimaryContainer = Color(0xFF0A3D29),
            darkSecondary = Color(0xFF6EE7B7),
            lightPrimary = Color(0xFF047857),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightPrimaryContainer = Color(0xFFCFF7E7),
            lightSecondary = Color(0xFF2D6B57)
        )
    ).associateBy { it.id }

    fun get(id: VynlPaletteId): VynlPaletteSpec = specs.getValue(id)
}

private data class ResolvedVynlAccents(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color
)

private fun resolveDarkFlag(surfaceMode: SurfaceMode, isSystemDark: Boolean): Boolean = when (surfaceMode) {
    SurfaceMode.DARK, SurfaceMode.AMOLED -> true
    SurfaceMode.LIGHT -> false
    SurfaceMode.SYSTEM -> isSystemDark
}

private fun resolveAccentPalette(
    spec: VynlPaletteSpec,
    useDark: Boolean,
    dynamicAccentColor: Color?
): ResolvedVynlAccents {
    val primary = when {
        dynamicAccentColor != null -> clampAccentForContrast(dynamicAccentColor, useDark)
        useDark -> spec.darkPrimary
        else -> spec.lightPrimary
    }
    val onPrimary = if (useDark && ColorUtils.calculateLuminance(primary.toArgb()) > 0.45) {
        Color(0xFF121110)
    } else {
        Color(0xFFFFFFFF)
    }
    val primaryContainer = when {
        dynamicAccentColor != null && useDark -> primary.copy(alpha = 0.22f)
        dynamicAccentColor != null -> primary.copy(alpha = 0.14f)
        useDark -> spec.darkPrimaryContainer
        else -> spec.lightPrimaryContainer
    }
    val onPrimaryContainer = if (useDark) Color(0xFFF7F4EE) else Color(0xFF1B1916)
    val secondary = if (useDark) spec.darkSecondary else spec.lightSecondary

    return ResolvedVynlAccents(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary
    )
}

private fun buildDarkVynlScheme(accents: ResolvedVynlAccents, useAmoled: Boolean): ColorScheme = darkColorScheme(
    primary = accents.primary,
    onPrimary = accents.onPrimary,
    primaryContainer = accents.primaryContainer,
    onPrimaryContainer = accents.onPrimaryContainer,
    secondary = accents.secondary,
    onSecondary = Color(0xFF141312),
    secondaryContainer = Color(0xFF282730),
    onSecondaryContainer = Color(0xFFE7E4DE),
    tertiary = accents.primary.copy(alpha = 0.85f),
    background = if (useAmoled) Color(0xFF000000) else Color(0xFF0B0B0E),
    onBackground = Color(0xFFF4F2EE),
    surface = if (useAmoled) Color(0xFF040406) else Color(0xFF131318),
    onSurface = Color(0xFFF4F2EE),
    surfaceVariant = if (useAmoled) Color(0xFF121216) else Color(0xFF1D1D25),
    onSurfaceVariant = Color(0xFFA3A09A),
    surfaceContainerLowest = if (useAmoled) Color(0xFF000000) else Color(0xFF0B0B0E),
    surfaceContainerLow = if (useAmoled) Color(0xFF0A0A0D) else Color(0xFF17171D),
    surfaceContainer = if (useAmoled) Color(0xFF121216) else Color(0xFF1D1D25),
    surfaceContainerHigh = if (useAmoled) Color(0xFF1A1A20) else Color(0xFF25252F),
    surfaceContainerHighest = if (useAmoled) Color(0xFF22222A) else Color(0xFF2E2E3A),
    outline = Color(0xFF474552),
    outlineVariant = if (useAmoled) Color(0xFF24242B) else Color(0xFF2C2B34),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF471214),
    onErrorContainer = Color(0xFFFCA5A5)
)

private fun buildLightVynlScheme(accents: ResolvedVynlAccents): ColorScheme = lightColorScheme(
    primary = accents.primary,
    onPrimary = accents.onPrimary,
    primaryContainer = accents.primaryContainer,
    onPrimaryContainer = accents.onPrimaryContainer,
    secondary = accents.secondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E1D7),
    onSecondaryContainer = Color(0xFF23201B),
    tertiary = accents.primary.copy(alpha = 0.85f),
    background = Color(0xFFF7F5F0),
    onBackground = Color(0xFF161513),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161513),
    surfaceVariant = Color(0xFFEAE6DF),
    onSurfaceVariant = Color(0xFF5E5B55),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1EEE8),
    surfaceContainer = Color(0xFFEAE6DF),
    surfaceContainerHigh = Color(0xFFE1DDD4),
    surfaceContainerHighest = Color(0xFFD8D3C9),
    outline = Color(0xFF8C877E),
    outlineVariant = Color(0xFFD5D0C6),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

fun resolveVynlColorScheme(
    surfaceMode: SurfaceMode,
    isSystemDark: Boolean,
    paletteId: VynlPaletteId,
    dynamicAccentColor: Color? = null
): ColorScheme {
    val useDark = resolveDarkFlag(surfaceMode, isSystemDark)
    val useAmoled = surfaceMode == SurfaceMode.AMOLED
    val spec = VynlPalettes.get(paletteId)
    val accents = resolveAccentPalette(spec, useDark, dynamicAccentColor)
    return if (useDark) {
        buildDarkVynlScheme(accents, useAmoled)
    } else {
        buildLightVynlScheme(accents)
    }
}

fun clampAccentForContrast(rawColor: Color, useDark: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rawColor.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.28f, 0.85f)
    hsl[2] = if (useDark) {
        hsl[2].coerceIn(0.56f, 0.74f)
    } else {
        hsl[2].coerceIn(0.30f, 0.45f)
    }
    return Color(ColorUtils.HSLToColor(hsl))
}

suspend fun extractDynamicAccentFromDrawable(context: Context, @DrawableRes drawableRes: Int): Color? =
    withContext(Dispatchers.Default) {
        val bitmap = BitmapFactory.decodeResource(context.resources, drawableRes) ?: return@withContext null
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val swatch = palette.vibrantSwatch
            ?: palette.lightVibrantSwatch
            ?: palette.mutedSwatch
            ?: palette.dominantSwatch
        bitmap.recycle()
        swatch?.let { Color(it.rgb) }
    }

suspend fun extractDynamicAccentFromArtwork(
    context: Context,
    artworkUrl: String?,
    @DrawableRes fallbackDrawableRes: Int
): Color? {
    if (artworkUrl.isNullOrBlank()) {
        return extractDynamicAccentFromDrawable(context, fallbackDrawableRes)
    }
    val urlAccent = withContext(Dispatchers.IO) {
        runCatching {
            val loader = coil.ImageLoader(context)
            val request = coil.request.ImageRequest.Builder(context)
                .data(artworkUrl)
                .size(160)
                .allowHardware(false)
                .build()
            val result = loader.execute(request)
            val drawable = (result as? coil.request.SuccessResult)?.drawable
            val bitmap = (drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return@runCatching null
            withContext(Dispatchers.Default) {
                val palette = Palette.from(bitmap).maximumColorCount(16).generate()
                val swatch = palette.vibrantSwatch
                    ?: palette.lightVibrantSwatch
                    ?: palette.mutedSwatch
                    ?: palette.dominantSwatch
                swatch?.let { Color(it.rgb) }
            }
        }.getOrNull()
    }
    return urlAccent ?: extractDynamicAccentFromDrawable(context, fallbackDrawableRes)
}
