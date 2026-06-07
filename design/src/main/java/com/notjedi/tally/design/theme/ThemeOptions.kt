package com.notjedi.tally.design.theme

import androidx.compose.runtime.Immutable
import com.materialkolor.PaletteStyle

enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** Maps to MaterialKolor's contrastLevel scale (-1.0..1.0); we expose the non-negative range. */
enum class Contrast(val level: Double) { STANDARD(0.0), MEDIUM(0.5), HIGH(1.0) }

@Immutable
data class ThemeOptions(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val contrast: Contrast = Contrast.STANDARD,
    val amoled: Boolean = false,
    val presetId: String = "grape",   // default preset when dynamic is unavailable/off
    val useDynamic: Boolean = true,    // honor Material You on Android 12+
    val customSeedArgb: Int? = null,   // non-null selects a custom Seed spec
    val paletteStyle: PaletteStyle = PaletteStyle.Vibrant, // ignored for Mono (locked to Monochrome)
)
