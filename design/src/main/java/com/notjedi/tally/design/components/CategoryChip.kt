package com.notjedi.tally.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.notjedi.tally.design.theme.LocalExpressiveEffects

/**
 * A chip displaying a category, with a leading emoji when available else a colored dot.
 *
 * [color] is the category's accent color. [emoji] (if non-null) is shown as the leading glyph;
 * otherwise a small colored circle is drawn.
 * [selected] toggles the chip's selected state (filled container).
 * [onClick] is nullable; when null the chip is display-only (no interaction).
 */
@Composable
fun CategoryChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    emoji: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    val expressiveEffects = LocalExpressiveEffects.current

    FilterChip(
        selected = selected,
        onClick = {
            if (onClick != null) {
                if (expressiveEffects) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        },
        enabled = onClick != null,
        label = { Text(label) },
        leadingIcon = {
            if (emoji != null) {
                Text(emoji)
            } else {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(color = color, shape = CircleShape),
                )
            }
        },
        modifier = modifier,
    )
}
