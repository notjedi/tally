package com.notjedi.tally.design.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AmoledTest {
    @Test fun forcesPureBlackSurfacesButKeepsPrimary() {
        val base = darkColorScheme(primary = Color(0xFF7A4DDB))
        val amoled = base.toAmoled()
        assertThat(amoled.background).isEqualTo(Color.Black)
        assertThat(amoled.surface).isEqualTo(Color.Black)
        assertThat(amoled.primary).isEqualTo(base.primary)
    }
}
