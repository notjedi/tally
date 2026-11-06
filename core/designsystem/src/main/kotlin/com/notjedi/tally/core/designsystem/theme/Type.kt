@file:OptIn(ExperimentalTextApi::class)

package com.notjedi.tally.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.notjedi.tally.core.designsystem.R

private fun variable(res: Int, weight: Int) = Font(
    resId = res,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Bricolage Grotesque — figures and headlines. */
val BricolageGrotesque = FontFamily(
    variable(R.font.bricolage_grotesque, 500),
    variable(R.font.bricolage_grotesque, 600),
    variable(R.font.bricolage_grotesque, 700),
)

/** Geist — interface text. */
val Geist = FontFamily(
    variable(R.font.geist, 400),
    variable(R.font.geist, 500),
    variable(R.font.geist, 600),
    variable(R.font.geist, 700),
)

/** Geist Mono — codes, hex values, references. */
val GeistMono = FontFamily(
    variable(R.font.geist_mono, 400),
    variable(R.font.geist_mono, 500),
)

/** Instrument Serif — warmth, used sparingly (greeting, tagline). */
val InstrumentSerif = FontFamily(
    Font(R.font.instrument_serif_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic),
)

private val Trim = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both,
)

private fun style(
    family: FontFamily,
    weight: Int,
    size: Float,
    lineHeight: Float,
    tracking: TextUnit = 0.em,
    italic: Boolean = false,
) = TextStyle(
    fontFamily = family,
    fontWeight = FontWeight(weight),
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = Trim,
)

/**
 * Type scale from the mockups. Sizes are in sp, matching Figma px at 1x.
 */
@Immutable
data class TallyTypography(
    /** Hero amount, e.g. "₹38,420" on Home. */
    val amountHero: TextStyle = style(BricolageGrotesque, 600, 54f, 58f, (-0.04).em),
    /** Detail / insights amount. */
    val amountLarge: TextStyle = style(BricolageGrotesque, 600, 46f, 50f, (-0.04).em),
    /** Keypad entry amount. */
    val amountEntry: TextStyle = style(BricolageGrotesque, 600, 72f, 76f, (-0.05).em),
    val amountMedium: TextStyle = style(BricolageGrotesque, 600, 28f, 32f, (-0.02).em),
    val amountSmall: TextStyle = style(BricolageGrotesque, 600, 22f, 26f, (-0.02).em),
    /** Screen titles: "Activity", "Splits". */
    val titleLarge: TextStyle = style(BricolageGrotesque, 600, 30f, 34f, (-0.02).em),
    /** Section headers: "Budgets", "Today". */
    val titleMedium: TextStyle = style(BricolageGrotesque, 600, 21f, 26f, (-0.01).em),
    /** Top-bar titles: "Split expense". */
    val titleSmall: TextStyle = style(Geist, 600, 17f, 22f),
    val greeting: TextStyle = style(InstrumentSerif, 400, 19f, 24f, italic = true),
    val bodyStrong: TextStyle = style(Geist, 500, 15f, 20f),
    val body: TextStyle = style(Geist, 400, 15f, 21f),
    val bodySmall: TextStyle = style(Geist, 400, 13.5f, 19f),
    val label: TextStyle = style(Geist, 600, 15f, 20f),
    val labelSmall: TextStyle = style(Geist, 600, 13f, 17f),
    val caption: TextStyle = style(Geist, 400, 12.5f, 16f),
    val captionStrong: TextStyle = style(Geist, 500, 12.5f, 16f),
    /** All-caps group labels: "TODAY · TUE 24". */
    val overline: TextStyle = style(Geist, 600, 11.5f, 14f, 0.08.em),
    /** Pill / badge text. */
    val micro: TextStyle = style(Geist, 600, 11f, 14f),
    val mono: TextStyle = style(GeistMono, 500, 12f, 16f),
    /** Keypad digits. */
    val key: TextStyle = style(BricolageGrotesque, 500, 26f, 30f),
)
