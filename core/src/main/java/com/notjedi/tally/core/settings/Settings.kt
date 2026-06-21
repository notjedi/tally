package com.notjedi.tally.core.settings

// All primitives; :app maps theme fields to :design ThemeOptions
data class Settings(
    val currencyCode: String = "INR",
    val localeTag: String = "en-IN",
    val themeMode: String = "SYSTEM",       // ThemeMode.name
    val useDynamic: Boolean = true,
    val presetId: String = "grape",
    val customSeedArgb: Int? = null,
    val amoled: Boolean = false,
    val contrast: String = "STANDARD",      // Contrast.name
    val paletteStyle: String = "VIBRANT",   // PaletteStyleOption / PaletteStyle name
    val animations: Boolean = true,         // master gate for motion + haptics
    val useGroupingSeparator: Boolean = true, // show thousands separator in amounts
    val categorySeedVersion: Int = 0,       // bumped when the default taxonomy changes → triggers reseed
)
