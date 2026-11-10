package com.notjedi.tally.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Raw palette, taken from the Figma file (Tally — Expense Tracker, page "Tally — Screens").
 * UI code should use [TallyColors] roles, never these values directly.
 */
object TallyPalette {
    // Light
    val Paper = Color(0xFFF4F1EA)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF16150F)
    val Ink2 = Color(0xFF5E5A4F)

    // Figma used #9A958A; darkened slightly so meta text keeps >= 3:1 contrast on Paper.
    val Ink3 = Color(0xFF8A8478)
    val Line = Color(0xFFE8E3D7)
    val Graphite = Color(0xFF2A2923)

    val Lime = Color(0xFFD4F25A)
    val LimeDeep = Color(0xFF6F8C0C)

    /** Lime for small text on the light hero card in dark mode: 5.3:1 on NightInk (LimeDeep is only 3.3:1). */
    val LimeInk = Color(0xFF4E6A08)
    val Tomato = Color(0xFFE5533D)
    val TomatoSoft = Color(0xFFFBE5DF)
    val Mint = Color(0xFF1E9A68)
    val MintDeep = Color(0xFF0F5E3F)
    val MintSoft = Color(0xFFDCF2E7)
    val Lilac = Color(0xFF8B78F6)
    val LilacDeep = Color(0xFF5B47D6)
    val LilacInk = Color(0xFF2A1F7A)
    val LilacSoft = Color(0xFFECE8FF)
    val Sun = Color(0xFFE9A626)
    val SunDeep = Color(0xFFA9740C)
    val SunSoft = Color(0xFFFCEFD3)
    val Sky = Color(0xFF3E98EE)
    val SkySoft = Color(0xFFE0EEFC)
    val Rose = Color(0xFFD9468F)
    val RoseSoft = Color(0xFFFBE3EF)

    // Dark
    val NightPaper = Color(0xFF0F0E0B)
    val NightCard = Color(0xFF1A1915)
    val NightLine = Color(0xFF2B2924)
    val NightInk = Color(0xFFF1EEE6)
    val NightInk2 = Color(0xFFB8B3A7)
    val NightInk3 = Color(0xFF7F7A6F)
    val NightGraphite = Color(0xFFDDD9CE)
    val NightTomato = Color(0xFF3B1D17)
    val NightMint = Color(0xFF11301F)
    val NightLilac = Color(0xFF231D47)
    val NightSun = Color(0xFF372B12)
    val NightSky = Color(0xFF14283D)
    val NightRose = Color(0xFF3A1628)
    val LilacBright = Color(0xFFB4A8FF)
    val MintBright = Color(0xFF3FCB8E)
}

/**
 * Semantic colour roles. Every composable reads colours from here via `TallyTheme.colors`.
 *
 * Rules from the design:
 * - Lime ([accent]) is the one loud colour: primary action, today, "real cost".
 * - Lilac ([split]) always means splits / money owed to you.
 * - Mint means money in, Tomato means over budget, Sun means "needs attention".
 * - [inverseSurface] is the ink hero card and bottom bar. It flips to light ink in dark mode.
 */
@Immutable
data class TallyColors(
    val background: Color,
    val surface: Color,
    val border: Color,
    val content: Color,
    val contentSecondary: Color,
    val contentTertiary: Color,
    val inverseSurface: Color,
    val onInverseSurface: Color,
    val inverseSurfaceRaised: Color,
    val accent: Color,
    val onAccent: Color,
    val accentOnSurface: Color,
    /** Accent for text/icons drawn on [inverseSurface] (lime on ink; deep lime on light ink in dark mode). */
    val accentOnInverse: Color,
    val split: Color,
    val splitStrong: Color,
    val splitInk: Color,
    val splitContainer: Color,
    val income: Color,
    val incomeStrong: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val warning: Color,
    val warningStrong: Color,
    val warningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val rose: Color,
    val roseContainer: Color,
    val scrim: Color,
    val isDark: Boolean,
)

val LightTallyColors = with(TallyPalette) {
    TallyColors(
        background = Paper,
        surface = Card,
        border = Line,
        content = Ink,
        contentSecondary = Ink2,
        contentTertiary = Ink3,
        inverseSurface = Ink,
        onInverseSurface = Paper,
        inverseSurfaceRaised = Graphite,
        accent = Lime,
        onAccent = Ink,
        accentOnSurface = LimeDeep,
        accentOnInverse = Lime,
        split = Lilac,
        splitStrong = LilacDeep,
        splitInk = LilacInk,
        splitContainer = LilacSoft,
        income = Mint,
        incomeStrong = MintDeep,
        incomeContainer = MintSoft,
        expense = Tomato,
        expenseContainer = TomatoSoft,
        warning = Sun,
        warningStrong = SunDeep,
        warningContainer = SunSoft,
        info = Sky,
        infoContainer = SkySoft,
        rose = Rose,
        roseContainer = RoseSoft,
        scrim = Color(0x800C0B08),
        isDark = false,
    )
}

val DarkTallyColors = with(TallyPalette) {
    TallyColors(
        background = NightPaper,
        surface = NightCard,
        border = NightLine,
        content = NightInk,
        contentSecondary = NightInk2,
        contentTertiary = NightInk3,
        inverseSurface = NightInk,
        onInverseSurface = NightPaper,
        inverseSurfaceRaised = NightGraphite,
        accent = Lime,
        onAccent = Ink,
        accentOnSurface = Lime,
        accentOnInverse = LimeInk,
        split = Lilac,
        splitStrong = LilacBright,
        splitInk = LilacBright,
        splitContainer = NightLilac,
        income = MintBright,
        incomeStrong = MintBright,
        incomeContainer = NightMint,
        expense = Tomato,
        expenseContainer = NightTomato,
        warning = Sun,
        warningStrong = Sun,
        warningContainer = NightSun,
        info = Sky,
        infoContainer = NightSky,
        rose = Rose,
        roseContainer = NightRose,
        scrim = Color(0xB3000000),
        isDark = true,
    )
}

/** Category / status tones used by icon tiles, pills and charts. */
enum class Tone { Sun, Sky, Tomato, Mint, Lilac, Rose, Neutral }

@Immutable
data class ToneColors(val content: Color, val container: Color)

fun TallyColors.tone(tone: Tone): ToneColors = when (tone) {
    Tone.Sun -> ToneColors(warning, warningContainer)
    Tone.Sky -> ToneColors(info, infoContainer)
    Tone.Tomato -> ToneColors(expense, expenseContainer)
    Tone.Mint -> ToneColors(income, incomeContainer)
    Tone.Lilac -> ToneColors(splitStrong, splitContainer)
    Tone.Rose -> ToneColors(rose, roseContainer)
    Tone.Neutral -> ToneColors(contentSecondary, background)
}
