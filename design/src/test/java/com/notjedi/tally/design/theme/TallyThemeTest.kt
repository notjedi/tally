package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TallyThemeTest {
    @Test fun darkResolvesFromModeAndSystem() {
        assertThat(shouldUseDark(ThemeMode.DARK, systemDark = false)).isTrue()
        assertThat(shouldUseDark(ThemeMode.LIGHT, systemDark = true)).isFalse()
        assertThat(shouldUseDark(ThemeMode.SYSTEM, systemDark = true)).isTrue()
    }
    @Test fun customSeedOverridesPreset() {
        val spec = specFor(ThemeOptions(presetId = "grape", customSeedArgb = 0xFF112233.toInt()))
        assertThat(spec).isInstanceOf(ThemeSpec.Seed::class.java)
        assertThat((spec as ThemeSpec.Seed).seedArgb).isEqualTo(0xFF112233.toInt())
    }
    @Test fun fallsBackToGrapeForUnknownPreset() {
        val spec = specFor(ThemeOptions(presetId = "nope", customSeedArgb = null))
        assertThat(spec).isEqualTo(Presets.byId("grape")!!.spec)
    }
}
