/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.vynl.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SurfaceMode(val label: String) {
    DARK("Dark"),
    AMOLED("AMOLED"),
    LIGHT("Light"),
    SYSTEM("System")
}

@Serializable
enum class VynlPaletteId(val displayName: String, val tagline: String) {
    VINYL_AMBER("Warm Vinyl Amber", "Brass & gold stylus"),
    WAX_CRIMSON("Wax Crimson", "Classic red pressing"),
    COBALT_SAPPHIRE("Cobalt Sapphire", "Midnight studio LED"),
    PHOSPHOR_EMERALD("Phosphor Emerald", "Oscilloscope green"),
    COPPER_TAPE("Copper Tape", "Ferric oxide reel"),
    JADE_PRESSING("Jade Pressing", "Seafoam translucent"),
    SOLAR_OCHRE("Solar Ochre", "Tube amp filament"),
    ELECTRIC_VIOLET("Velvet Indigo", "Deep synth glow"),
    ROSE_QUARTZ("Rose Acetate", "Editorial magenta"),
    ACID_CITRUS("Acid Citrus", "Club strobe lime"),
    ICE_CYAN("Cryo Cyan", "Clean studio glass"),
    TERRACOTTA("Kiln Terracotta", "Warm acoustic wood"),
    SUNBURST_CORAL("Sunburst Coral", "Vintage sunburst edge"),
    OLIVE_STUDIO("Studio Olive", "Console chassis"),
    PLUM_NOIR("Plum Noir", "Late-night jazz"),
    SILVER_CHROME("Brushed Chrome", "Monochrome hi-fi"),
    GOLD_LEAF("Gold Leaf", "Archival master disc"),
    OCEAN_TEAL("Deep Fathom", "Sonar teal"),
    CRIMSON_EMBER("Ember Orange", "Warm vacuum glow"),
    MINT_CONSOLE("Mint Console", "Outboard analog mint")
}

@Serializable
enum class UiDensity(val label: String) {
    COMPACT("Compact"),
    STANDARD("Standard"),
    SPACIOUS("Spacious")
}

@Serializable
data class VynlThemeConfig(
    val surfaceMode: SurfaceMode = SurfaceMode.DARK,
    val paletteId: VynlPaletteId = VynlPaletteId.VINYL_AMBER,
    val dynamicArtColor: Boolean = false,
    val density: UiDensity = UiDensity.STANDARD,
    val animationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true
)
