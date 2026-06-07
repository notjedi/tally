package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ThemeOptionsTest {
    @Test fun contrastLevelsMapToMaterialKolorScale() {
        assertThat(Contrast.STANDARD.level).isEqualTo(0.0)
        assertThat(Contrast.MEDIUM.level).isEqualTo(0.5)
        assertThat(Contrast.HIGH.level).isEqualTo(1.0)
    }
    @Test fun defaultsAreSystemStandardNoAmoled() {
        val o = ThemeOptions()
        assertThat(o.mode).isEqualTo(ThemeMode.SYSTEM)
        assertThat(o.contrast).isEqualTo(Contrast.STANDARD)
        assertThat(o.amoled).isFalse()
    }
}
