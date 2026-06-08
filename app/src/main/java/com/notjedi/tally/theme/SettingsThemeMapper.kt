package com.notjedi.tally.theme

import com.notjedi.tally.core.settings.Settings
import com.notjedi.tally.design.components.PaletteStyleOption
import com.notjedi.tally.design.theme.Contrast
import com.notjedi.tally.design.theme.ThemeMode
import com.notjedi.tally.design.theme.ThemeOptions

/**
 * Maps :core [Settings] (primitive strings) to :design [ThemeOptions].
 * Keeps :core and :design decoupled; :app owns the bridge.
 */
fun Settings.toThemeOptions(): ThemeOptions = ThemeOptions(
    mode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM),
    contrast = runCatching { Contrast.valueOf(contrast) }.getOrDefault(Contrast.STANDARD),
    amoled = amoled,
    presetId = presetId,
    useDynamic = useDynamic,
    customSeedArgb = customSeedArgb,
    paletteStyle = PaletteStyleOption.entries
        .firstOrNull { it.name == paletteStyle }
        ?.style
        ?: PaletteStyleOption.VIBRANT.style,
)

/**
 * Maps :design [ThemeOptions] back to :core [Settings].
 * [base] supplies currency/locale fields that are not part of ThemeOptions.
 */
fun ThemeOptions.toSettings(base: Settings): Settings = base.copy(
    themeMode = mode.name,
    contrast = contrast.name,
    amoled = amoled,
    presetId = presetId,
    useDynamic = useDynamic,
    customSeedArgb = customSeedArgb,
    paletteStyle = PaletteStyleOption.from(paletteStyle).name,
)
