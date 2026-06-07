package com.notjedi.tally.design.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Hand-authored M3 color schemes for Gruvbox and Catppuccin presets.
 * Colors sourced from the canonical community palettes, mapped to M3 roles.
 *
 * Mapping pattern:
 *   primary        = signature accent
 *   secondary      = secondary accent
 *   tertiary       = third accent / green
 *   background     = base background
 *   surface        = base background (same as background for flat feel)
 *   surfaceVariant = slightly lifted surface (surface0)
 *   onBackground   = primary text
 *   onSurface      = primary text
 *   onSurfaceVariant = secondary/subtext
 *   error          = red
 *   outline        = muted/border color
 */
object Palettes {

    // Catppuccin Mocha (dark)
    // base #1E1E2E  surface0 #313244  text #CDD6F4  subtext #A6ADC8
    // mauve #CBA6F7  blue #89B4FA  green #A6E3A1  red #F38BA8  peach #FAB387
    val CatppuccinMocha = darkColorScheme(
        primary          = Color(0xFFCBA6F7), onPrimary         = Color(0xFF1E1E2E),
        primaryContainer = Color(0xFF45395E), onPrimaryContainer = Color(0xFFE6D9FF),
        secondary        = Color(0xFF89B4FA), onSecondary       = Color(0xFF1E1E2E),
        secondaryContainer = Color(0xFF1F3A5F), onSecondaryContainer = Color(0xFFCDE4FF),
        tertiary         = Color(0xFFA6E3A1), onTertiary        = Color(0xFF1E1E2E),
        tertiaryContainer = Color(0xFF1E3B2B), onTertiaryContainer = Color(0xFFCCF2C8),
        background       = Color(0xFF1E1E2E), onBackground      = Color(0xFFCDD6F4),
        surface          = Color(0xFF1E1E2E), onSurface         = Color(0xFFCDD6F4),
        surfaceVariant   = Color(0xFF313244), onSurfaceVariant  = Color(0xFFA6ADC8),
        surfaceContainer = Color(0xFF313244),
        surfaceContainerLow = Color(0xFF24243A),
        surfaceContainerHigh = Color(0xFF3A3A52),
        surfaceContainerLowest = Color(0xFF181825),
        error            = Color(0xFFF38BA8), onError           = Color(0xFF1E1E2E),
        errorContainer   = Color(0xFF4A1A24), onErrorContainer  = Color(0xFFFFD7DF),
        outline          = Color(0xFF6C7086),
        outlineVariant   = Color(0xFF45475A),
    )

    // Catppuccin Latte (light)
    // base #EFF1F5  surface0 #CCD0DA  text #4C4F69
    // mauve #8839EF  blue #1E66F5  green #40A02B  red #D20F39  peach #FE640B
    val CatppuccinLatte = lightColorScheme(
        primary          = Color(0xFF8839EF), onPrimary         = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE8D8FF), onPrimaryContainer = Color(0xFF2A0066),
        secondary        = Color(0xFF1E66F5), onSecondary       = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD5E3FF), onSecondaryContainer = Color(0xFF001D6C),
        tertiary         = Color(0xFF40A02B), onTertiary        = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFCCEFC4), onTertiaryContainer = Color(0xFF032200),
        background       = Color(0xFFEFF1F5), onBackground      = Color(0xFF4C4F69),
        surface          = Color(0xFFEFF1F5), onSurface         = Color(0xFF4C4F69),
        surfaceVariant   = Color(0xFFCCD0DA), onSurfaceVariant  = Color(0xFF6C6F85),
        surfaceContainer = Color(0xFFCCD0DA),
        surfaceContainerLow = Color(0xFFDCE0E8),
        surfaceContainerHigh = Color(0xFFBFC4CF),
        surfaceContainerLowest = Color(0xFFE6E9EF),
        error            = Color(0xFFD20F39), onError           = Color(0xFFFFFFFF),
        errorContainer   = Color(0xFFFFD7DF), onErrorContainer  = Color(0xFF4A0010),
        outline          = Color(0xFF9CA0B0),
        outlineVariant   = Color(0xFFBCC0CC),
    )

    // Gruvbox dark
    // bg #282828  bg1 #3C3836  fg #EBDBB2  orange #FE8019  yellow #D79921
    // green #B8BB26  red #FB4934  blue #83A598  aqua #8EC07C
    val GruvboxDark = darkColorScheme(
        primary          = Color(0xFFFE8019), onPrimary         = Color(0xFF282828),
        primaryContainer = Color(0xFF3C3836), onPrimaryContainer = Color(0xFFFBD08A),
        secondary        = Color(0xFFD79921), onSecondary       = Color(0xFF282828),
        secondaryContainer = Color(0xFF3C3836), onSecondaryContainer = Color(0xFFFAEDB5),
        tertiary         = Color(0xFF8EC07C), onTertiary        = Color(0xFF282828),
        tertiaryContainer = Color(0xFF3C3836), onTertiaryContainer = Color(0xFFCAE8C0),
        background       = Color(0xFF282828), onBackground      = Color(0xFFEBDBB2),
        surface          = Color(0xFF282828), onSurface         = Color(0xFFEBDBB2),
        surfaceVariant   = Color(0xFF3C3836), onSurfaceVariant  = Color(0xFFBDAE93),
        surfaceContainer = Color(0xFF3C3836),
        surfaceContainerLow = Color(0xFF32302F),
        surfaceContainerHigh = Color(0xFF504945),
        surfaceContainerLowest = Color(0xFF1D2021),
        error            = Color(0xFFFB4934), onError           = Color(0xFF282828),
        errorContainer   = Color(0xFF3C1A17), onErrorContainer  = Color(0xFFFFCDC8),
        outline          = Color(0xFF665C54),
        outlineVariant   = Color(0xFF504945),
    )

    // Gruvbox light
    // bg #FBF1C7  bg1 #EBDBB2  fg #3C3836  orange #AF3A03  yellow #B57614
    // green #79740E  red #9D0006  blue #076678
    val GruvboxLight = lightColorScheme(
        primary          = Color(0xFFAF3A03), onPrimary         = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDBC5), onPrimaryContainer = Color(0xFF3B0C00),
        secondary        = Color(0xFFB57614), onSecondary       = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFF0C4), onSecondaryContainer = Color(0xFF3A2300),
        tertiary         = Color(0xFF79740E), onTertiary        = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFEBF0A0), onTertiaryContainer = Color(0xFF242400),
        background       = Color(0xFFFBF1C7), onBackground      = Color(0xFF3C3836),
        surface          = Color(0xFFFBF1C7), onSurface         = Color(0xFF3C3836),
        surfaceVariant   = Color(0xFFEBDBB2), onSurfaceVariant  = Color(0xFF665C54),
        surfaceContainer = Color(0xFFEBDBB2),
        surfaceContainerLow = Color(0xFFF2E5C0),
        surfaceContainerHigh = Color(0xFFDDC89C),
        surfaceContainerLowest = Color(0xFFFDF4D3),
        error            = Color(0xFF9D0006), onError           = Color(0xFFFFFFFF),
        errorContainer   = Color(0xFFFFD7D3), onErrorContainer  = Color(0xFF3B0001),
        outline          = Color(0xFF928374),
        outlineVariant   = Color(0xFFBDAE93),
    )
}
