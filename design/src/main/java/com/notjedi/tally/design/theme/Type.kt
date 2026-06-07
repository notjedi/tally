package com.notjedi.tally.design.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val base = Typography()

/**
 * Tally typography — expressive-leaning: large, bold display/headline for the hero balance,
 * standard M3 defaults for body/label where readability matters.
 */
val tallyTypography = base.copy(
    displayLarge = base.displayLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 57.sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    // hero balance uses displayLarge; rest inherit M3 defaults
)
