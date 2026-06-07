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
import androidx.compose.ui.unit.dp

/**
 * A chip displaying a category with a colored dot indicator.
 *
 * [color] is the category's accent color — shown as a small circle leading icon.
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
) {
    FilterChip(
        selected = selected,
        onClick = onClick ?: {},
        enabled = onClick != null,
        label = { Text(label) },
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color = color, shape = CircleShape),
            )
        },
        modifier = modifier,
    )
}
