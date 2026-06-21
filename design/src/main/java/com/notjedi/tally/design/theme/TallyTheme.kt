package com.notjedi.tally.design.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.materialkolor.PaletteStyle

/** When true, animations, haptics, and other expressive effects are enabled. */
val LocalExpressiveEffects = staticCompositionLocalOf { true }

/** Returns true if dark theme should be used based on the mode and system dark preference. */
fun shouldUseDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.LIGHT  -> false
    ThemeMode.DARK   -> true
    ThemeMode.SYSTEM -> systemDark
}

/** Resolves the active [ThemeSpec] from [options]. Custom seed takes priority over preset.
 *  The user's [ThemeOptions.paletteStyle] is applied to all Seed specs except Mono (Monochrome is locked). */
fun specFor(options: ThemeOptions): ThemeSpec {
    val base: ThemeSpec = when {
        options.customSeedArgb != null -> ThemeSpec.Seed(options.customSeedArgb)
        else -> (Presets.byId(options.presetId) ?: Presets.byId("grape")!!).spec
    }
    return if (base is ThemeSpec.Seed && base.style != PaletteStyle.Monochrome) {
        base.copy(style = options.paletteStyle)
    } else {
        base
    }
}

/**
 * Root Compose theme for tally.
 *
 * On API 31+ uses Material You dynamic color when [ThemeOptions.useDynamic] is true,
 * otherwise falls back to the preset or custom seed scheme via [resolveColorScheme].
 *
 * @param effects When false, [LocalExpressiveEffects] is provided as false — gating all
 *   animations and haptics without touching component code.
 */
@Composable
fun TallyTheme(
    options: ThemeOptions = ThemeOptions(),
    effects: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = shouldUseDark(options.mode, isSystemInDarkTheme())

    // Match system-bar icon contrast to the APP theme (not the system theme), so a light
    // app on a dark-mode device still gets dark, visible status-bar icons (and vice versa).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
    }

    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scheme = if (options.useDynamic && dynamicAvailable) {
        val ctx = LocalContext.current
        val base = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        if (options.amoled && dark) base.toAmoled() else base
    } else {
        resolveColorScheme(specFor(options), dark, options.amoled, options.contrast)
    }
    CompositionLocalProvider(LocalExpressiveEffects provides effects) {
        MaterialTheme(
            colorScheme = scheme,
            typography  = tallyTypography,
            shapes      = tallyShapes,
            content     = content,
        )
    }
}
