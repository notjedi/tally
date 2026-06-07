package com.notjedi.tally.theme

import com.google.common.truth.Truth.assertThat
import com.materialkolor.PaletteStyle
import com.notjedi.tally.core.settings.Settings
import com.notjedi.tally.design.theme.Contrast
import com.notjedi.tally.design.theme.ThemeMode
import com.notjedi.tally.design.theme.ThemeOptions
import org.junit.Test

class SettingsThemeMapperTest {

    @Test
    fun `default Settings maps to default ThemeOptions`() {
        val settings = Settings()
        val options = settings.toThemeOptions()
        assertThat(options.mode).isEqualTo(ThemeMode.SYSTEM)
        assertThat(options.contrast).isEqualTo(Contrast.STANDARD)
        assertThat(options.amoled).isFalse()
        assertThat(options.useDynamic).isTrue()
        assertThat(options.presetId).isEqualTo("grape")
        assertThat(options.paletteStyle).isEqualTo(PaletteStyle.Vibrant)
        assertThat(options.customSeedArgb).isNull()
    }

    @Test
    fun `DARK themeMode maps to ThemeMode DARK`() {
        val settings = Settings(themeMode = "DARK")
        assertThat(settings.toThemeOptions().mode).isEqualTo(ThemeMode.DARK)
    }

    @Test
    fun `LIGHT themeMode maps to ThemeMode LIGHT`() {
        val settings = Settings(themeMode = "LIGHT")
        assertThat(settings.toThemeOptions().mode).isEqualTo(ThemeMode.LIGHT)
    }

    @Test
    fun `unknown themeMode falls back to SYSTEM`() {
        val settings = Settings(themeMode = "INVALID")
        assertThat(settings.toThemeOptions().mode).isEqualTo(ThemeMode.SYSTEM)
    }

    @Test
    fun `HIGH contrast maps correctly`() {
        val settings = Settings(contrast = "HIGH")
        assertThat(settings.toThemeOptions().contrast).isEqualTo(Contrast.HIGH)
    }

    @Test
    fun `MEDIUM contrast maps correctly`() {
        val settings = Settings(contrast = "MEDIUM")
        assertThat(settings.toThemeOptions().contrast).isEqualTo(Contrast.MEDIUM)
    }

    @Test
    fun `unknown contrast falls back to STANDARD`() {
        val settings = Settings(contrast = "INVALID")
        assertThat(settings.toThemeOptions().contrast).isEqualTo(Contrast.STANDARD)
    }

    @Test
    fun `TONAL paletteStyle maps to PaletteStyle TonalSpot`() {
        val settings = Settings(paletteStyle = "TONAL")
        assertThat(settings.toThemeOptions().paletteStyle).isEqualTo(PaletteStyle.TonalSpot)
    }

    @Test
    fun `EXPRESSIVE paletteStyle maps to PaletteStyle Expressive`() {
        val settings = Settings(paletteStyle = "EXPRESSIVE")
        assertThat(settings.toThemeOptions().paletteStyle).isEqualTo(PaletteStyle.Expressive)
    }

    @Test
    fun `unknown paletteStyle falls back to Vibrant`() {
        val settings = Settings(paletteStyle = "UNKNOWN")
        assertThat(settings.toThemeOptions().paletteStyle).isEqualTo(PaletteStyle.Vibrant)
    }

    @Test
    fun `all fields map through correctly`() {
        val settings = Settings(
            themeMode = "DARK",
            paletteStyle = "TONAL",
            presetId = "ocean",
            contrast = "HIGH",
            amoled = true,
            useDynamic = false,
            customSeedArgb = 0xFF112233.toInt(),
        )
        val options = settings.toThemeOptions()
        assertThat(options).isEqualTo(
            ThemeOptions(
                mode = ThemeMode.DARK,
                contrast = Contrast.HIGH,
                amoled = true,
                presetId = "ocean",
                useDynamic = false,
                customSeedArgb = 0xFF112233.toInt(),
                paletteStyle = PaletteStyle.TonalSpot,
            )
        )
    }
}
