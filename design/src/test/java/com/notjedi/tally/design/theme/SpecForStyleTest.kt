package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import com.materialkolor.PaletteStyle
import org.junit.Test

class SpecForStyleTest {
    @Test fun userStyleAppliesToColorSeedPresets() {
        val spec = specFor(ThemeOptions(presetId = "grape", paletteStyle = PaletteStyle.TonalSpot))
        assertThat((spec as ThemeSpec.Seed).style).isEqualTo(PaletteStyle.TonalSpot)
    }

    @Test fun userStyleAppliesToCustomSeed() {
        val spec = specFor(ThemeOptions(customSeedArgb = 0xFF112233.toInt(), paletteStyle = PaletteStyle.Expressive))
        assertThat((spec as ThemeSpec.Seed).style).isEqualTo(PaletteStyle.Expressive)
    }

    @Test fun monoStaysMonochromeRegardlessOfUserStyle() {
        val spec = specFor(ThemeOptions(presetId = "mono", paletteStyle = PaletteStyle.Expressive))
        assertThat((spec as ThemeSpec.Seed).style).isEqualTo(PaletteStyle.Monochrome)
    }
}
