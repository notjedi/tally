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

    // ---- Reverse mapper tests (ThemeOptions -> Settings) ----

    @Test
    fun `round-trip default Settings through ThemeOptions`() {
        val base = Settings()
        val roundTripped = base.toThemeOptions().toSettings(base)
        assertThat(roundTripped.themeMode).isEqualTo(base.themeMode)
        assertThat(roundTripped.contrast).isEqualTo(base.contrast)
        assertThat(roundTripped.amoled).isEqualTo(base.amoled)
        assertThat(roundTripped.useDynamic).isEqualTo(base.useDynamic)
        assertThat(roundTripped.presetId).isEqualTo(base.presetId)
        assertThat(roundTripped.customSeedArgb).isEqualTo(base.customSeedArgb)
        assertThat(roundTripped.paletteStyle).isEqualTo(base.paletteStyle)
        // Currency and locale untouched
        assertThat(roundTripped.currencyCode).isEqualTo(base.currencyCode)
        assertThat(roundTripped.localeTag).isEqualTo(base.localeTag)
    }

    @Test
    fun `toSettings maps DARK mode, TonalSpot paletteStyle, amoled=true correctly`() {
        val base = Settings()
        val options = base.toThemeOptions().copy(
            mode = com.notjedi.tally.design.theme.ThemeMode.DARK,
            paletteStyle = PaletteStyle.TonalSpot,
            amoled = true,
        )
        val result = options.toSettings(base)
        assertThat(result.themeMode).isEqualTo("DARK")
        assertThat(result.paletteStyle).isEqualTo("TONAL")
        assertThat(result.amoled).isTrue()
    }

    @Test
    fun `toSettings preserves currency and locale from base`() {
        val base = Settings(currencyCode = "USD", localeTag = "en-US")
        val result = base.toThemeOptions().toSettings(base)
        assertThat(result.currencyCode).isEqualTo("USD")
        assertThat(result.localeTag).isEqualTo("en-US")
    }

    @Test
    fun `toSettings maps contrast HIGH`() {
        val base = Settings()
        val options = base.toThemeOptions().copy(contrast = Contrast.HIGH)
        val result = options.toSettings(base)
        assertThat(result.contrast).isEqualTo("HIGH")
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
