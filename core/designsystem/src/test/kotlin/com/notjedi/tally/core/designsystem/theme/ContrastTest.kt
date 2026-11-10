package com.notjedi.tally.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Guards WCAG contrast for the colour roles text is drawn with, in both themes. */
class ContrastTest {

    private fun channel(v: Float) = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

    private fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)

    private fun ratio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun check(name: String, fg: Color, bg: Color, min: Double) {
        val r = ratio(fg, bg)
        assertTrue("$name contrast %.2f < %.1f".format(r, min), r >= min)
    }

    private fun checkTheme(label: String, c: TallyColors) {
        for ((bgName, bg) in listOf("background" to c.background, "surface" to c.surface)) {
            check("$label content/$bgName", c.content, bg, 4.5)
            check("$label contentSecondary/$bgName", c.contentSecondary, bg, 4.5)
            check("$label contentTertiary/$bgName", c.contentTertiary, bg, 3.0)
        }
        check("$label onInverseSurface/inverseSurface", c.onInverseSurface, c.inverseSurface, 4.5)
        check("$label onAccent/accent", c.onAccent, c.accent, 4.5)
        // Small text (Net, Today, amounts), so the full 4.5:1, not the 3:1 for large text.
        check("$label accentOnInverse/inverseSurface", c.accentOnInverse, c.inverseSurface, 4.5)
        check("$label splitStrong/splitContainer", c.splitStrong, c.splitContainer, 4.5)
        check("$label warningStrong/warningContainer", c.warningStrong, c.warningContainer, 3.0)
    }

    @Test
    fun lightThemeMeetsContrast() = checkTheme("light", LightTallyColors)

    @Test
    fun darkThemeMeetsContrast() = checkTheme("dark", DarkTallyColors)
}
