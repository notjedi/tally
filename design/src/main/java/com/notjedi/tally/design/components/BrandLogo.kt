package com.notjedi.tally.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A leading tile for an account (bank) or transaction (merchant / category).
 *
 * Two looks, both offline and asset-free:
 *  - [emoji] non-null → a soft [tint]-washed tile holding the emoji (category look).
 *  - [emoji] null → a solid [tint] tile holding the 1–2 letter monogram of [name] in a
 *    contrast-aware color (bank / merchant look).
 *
 * [tint] is the resolved brand color (or a category/accent fallback) — the name→color resolution
 * lives in the caller (`:core` BrandRegistry) so `:design` stays free of domain logic, matching
 * the other components. Real brand logo images are a future drop-in behind this same surface.
 */
@Composable
fun BrandLogo(
    name: String,
    tint: Color,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.36f))
            .background(if (emoji != null) tint.copy(alpha = 0.18f) else tint),
        contentAlignment = Alignment.Center,
    ) {
        if (emoji != null) {
            Text(text = emoji, fontSize = (size.value * 0.5f).sp)
        } else {
            Text(
                text = monogram(name),
                color = if (tint.luminance() < 0.5f) Color.White else Color(0xFF1A1A1A),
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.4f).sp,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** First letters of the first two words, uppercased; "?" when blank. */
private fun monogram(name: String): String {
    val words = name.trim().split(' ', '\t', '\n').filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}
