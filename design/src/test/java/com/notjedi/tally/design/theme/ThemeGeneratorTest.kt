package com.notjedi.tally.design.theme

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ThemeGeneratorTest {
    private val grape = (Presets.byId("grape")!!.spec) as ThemeSpec.Seed

    @Test fun lightAndDarkDiffer() {
        val light = resolveColorScheme(grape, dark = false, amoled = false, contrast = Contrast.STANDARD)
        val dark  = resolveColorScheme(grape, dark = true,  amoled = false, contrast = Contrast.STANDARD)
        assertThat(light.background).isNotEqualTo(dark.background)
    }
    @Test fun differentSeedsProduceDifferentPrimaries() {
        val ocean = (Presets.byId("ocean")!!.spec) as ThemeSpec.Seed
        val a = resolveColorScheme(grape, dark = false, amoled = false, contrast = Contrast.STANDARD)
        val b = resolveColorScheme(ocean, dark = false, amoled = false, contrast = Contrast.STANDARD)
        assertThat(a.primary).isNotEqualTo(b.primary)
    }
    @Test fun amoledForcesBlackBackgroundInDark() {
        val dark = resolveColorScheme(grape, dark = true, amoled = true, contrast = Contrast.STANDARD)
        assertThat(dark.background).isEqualTo(Color.Black)
    }
    @Test fun explicitSpecReturnsAuthoredScheme() {
        val gruv = (Presets.byId("gruvbox")!!.spec) as ThemeSpec.Explicit
        val dark = resolveColorScheme(gruv, dark = true, amoled = false, contrast = Contrast.STANDARD)
        assertThat(dark).isEqualTo(gruv.dark)
    }
}
