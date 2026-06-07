package com.notjedi.tally.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamicColorScheme

/** Pure: (spec, dark, amoled, contrast) -> M3 ColorScheme. No Compose runtime needed → unit-testable. */
fun resolveColorScheme(
    spec: ThemeSpec,
    dark: Boolean,
    amoled: Boolean,
    contrast: Contrast,
): ColorScheme = when (spec) {
    is ThemeSpec.Seed -> dynamicColorScheme(
        seedColor = Color(spec.seedArgb),
        isDark = dark,
        isAmoled = amoled,
        style = spec.style,
        contrastLevel = contrast.level,
    )
    is ThemeSpec.Explicit -> {
        val base = if (dark) spec.dark else spec.light
        if (amoled && dark) base.toAmoled() else base
    }
}
