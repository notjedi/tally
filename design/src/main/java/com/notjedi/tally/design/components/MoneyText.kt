package com.notjedi.tally.design.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.notjedi.tally.design.theme.LocalExpressiveEffects

enum class AmountSign { NEUTRAL, POSITIVE, NEGATIVE }

/**
 * Renders a pre-formatted money string with sign-aware color.
 *
 * Colors: POSITIVE → tertiary (green-ish), NEGATIVE → error (red), NEUTRAL → onSurface.
 * Text is always capped at 1 line and rendered in displaySmall (Manrope Bold) by default,
 * giving a strong tabular feel for balance amounts.
 *
 * Domain data (currency symbol, amount value) must be formatted by the caller — this component
 * takes a plain [String] so `:design` has no dependency on `:core`.
 */
@Composable
fun MoneyText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    sign: AmountSign = AmountSign.NEUTRAL,
) {
    val color = when (sign) {
        AmountSign.POSITIVE -> MaterialTheme.colorScheme.tertiary
        AmountSign.NEGATIVE -> MaterialTheme.colorScheme.error
        AmountSign.NEUTRAL  -> MaterialTheme.colorScheme.onSurface
    }
    val expressiveEffects = LocalExpressiveEffects.current

    if (expressiveEffects) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (slideInVertically { height -> height / 4 } + fadeIn()) togetherWith
                    (slideOutVertically { height -> -height / 4 } + fadeOut())
            },
            modifier = modifier,
            label = "MoneyText",
        ) { animatedText ->
            Text(
                text = animatedText,
                color = color,
                style = style,
                maxLines = 1,
            )
        }
    } else {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = style,
            maxLines = 1,
        )
    }
}
