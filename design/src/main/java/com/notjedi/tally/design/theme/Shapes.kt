package com.notjedi.tally.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Tally shapes — rounder, M3 Expressive-inspired scale.
 * extraSmall → 10dp, small → 14dp, medium → 20dp, large → 26dp, extraLarge → 32dp.
 */
val tallyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small      = RoundedCornerShape(14.dp),
    medium     = RoundedCornerShape(20.dp),
    large      = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
