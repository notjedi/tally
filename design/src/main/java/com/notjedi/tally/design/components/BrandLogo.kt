package com.notjedi.tally.design.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A leading tile for an account (bank) or transaction (merchant / category).
 *
 * Three looks, all offline:
 *  - [logoRes] non-null → the real brand logo on a clean light tile (strongest identifier; wins).
 *  - [emoji] non-null → a soft [tint]-washed tile holding the emoji (category look).
 *  - both null → a solid [tint] tile holding the 1–2 letter monogram of [name].
 *
 * [tint] is the resolved brand color (or a category/accent fallback). Name→slug→[logoRes]
 * resolution lives in the caller (`:app`), so `:design` stays domain-free.
 */
@Composable
fun BrandLogo(
    name: String,
    tint: Color,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    @DrawableRes logoRes: Int? = null,
    size: Dp = 40.dp,
) {
    val shape = RoundedCornerShape(size * 0.36f)
    when {
        logoRes != null -> Box(
            modifier = modifier
                .size(size)
                // border before clip so the full 1.dp stroke is drawn (clip would shave its outer half)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape)
                .clip(shape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(logoRes),
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size).padding(size * 0.18f),
            )
        }

        emoji != null -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = emoji, fontSize = (size.value * 0.5f).sp)
        }

        else -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(tint),
            contentAlignment = Alignment.Center,
        ) {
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
