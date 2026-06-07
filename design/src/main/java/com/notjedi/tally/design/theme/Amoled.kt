package com.notjedi.tally.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/** Pushes background/surface roles to true black for OLED. Keeps brand + content roles. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color.Black,
)
