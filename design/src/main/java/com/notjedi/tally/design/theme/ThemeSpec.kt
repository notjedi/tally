package com.notjedi.tally.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import com.materialkolor.PaletteStyle

sealed interface ThemeSpec {
    /** Generated from a single seed via MaterialKolor. */
    data class Seed(val seedArgb: Int, val style: PaletteStyle = PaletteStyle.Expressive) : ThemeSpec
    /** Hand-authored light/dark schemes (e.g. Gruvbox, Catppuccin). */
    data class Explicit(val light: ColorScheme, val dark: ColorScheme) : ThemeSpec
}

@Immutable
data class ThemePreset(val id: String, val label: String, val spec: ThemeSpec)

object Presets {
    val all: List<ThemePreset> = listOf(
        ThemePreset("forest",     "Forest",     ThemeSpec.Seed(0xFF15795F.toInt())),
        ThemePreset("ocean",      "Ocean",      ThemeSpec.Seed(0xFF2D6CDF.toInt())),
        ThemePreset("grape",      "Grape",      ThemeSpec.Seed(0xFF7A4DDB.toInt())),
        ThemePreset("sunset",     "Sunset",     ThemeSpec.Seed(0xFFD2691E.toInt())),
        ThemePreset("rose",       "Rose",       ThemeSpec.Seed(0xFFC2185B.toInt())),
        ThemePreset("mono",       "Mono",       ThemeSpec.Seed(0xFF5B6370.toInt(), PaletteStyle.Monochrome)),
        ThemePreset("gruvbox",    "Gruvbox",    ThemeSpec.Explicit(Palettes.GruvboxLight, Palettes.GruvboxDark)),
        ThemePreset("catppuccin", "Catppuccin", ThemeSpec.Explicit(Palettes.CatppuccinLatte, Palettes.CatppuccinMocha)),
    )
    fun byId(id: String): ThemePreset? = all.firstOrNull { it.id == id }
}
