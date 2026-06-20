package com.notjedi.tally.design.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notjedi.tally.design.theme.LocalExpressiveEffects

/**
 * A bold accent hero block — the focal point of the home screen.
 *
 * Renders on [MaterialTheme.colorScheme.primary] so every theme preset stays coherent.
 * All content uses [onPrimary] for guaranteed contrast.
 *
 * @param amountText Pre-formatted balance string (e.g. "₹1,23,456.78").
 * @param periodLabel Small uppercase label shown above the amount (e.g. "THIS MONTH").
 * @param subtitle Secondary label below the amount (e.g. "Total Balance").
 * @param progress 0f–1f fill for a thin progress bar; null hides the bar entirely.
 * @param trailing Optional trailing slot in the header row (e.g. an icon button).
 */
@Composable
fun HeroBalanceCard(
    amountText: String,
    periodLabel: String,
    subtitle: String,
    progress: Float?,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val expressiveEffects = LocalExpressiveEffects.current
    Surface(
        color = colorScheme.primary,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
        ) {
            // Header row: period label + optional trailing
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colorScheme.onPrimary.copy(alpha = 0.75f),
                    modifier = Modifier.weight(1f),
                )
                if (trailing != null) {
                    trailing()
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main amount — auto-sizes between 28sp and 57sp so large values never truncate.
            // When expressive effects are on, wrap in AnimatedContent for a slide+fade on change.
            if (expressiveEffects) {
                AnimatedContent(
                    targetState = amountText,
                    transitionSpec = {
                        (slideInVertically { height -> height / 4 } + fadeIn()) togetherWith
                            (slideOutVertically { height -> -height / 4 } + fadeOut())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "HeroAmount",
                ) { animatedText ->
                    BasicText(
                        text = animatedText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            color = colorScheme.onPrimary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 57.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                BasicText(
                    text = amountText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        color = colorScheme.onPrimary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 57.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Subtitle
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onPrimary.copy(alpha = 0.8f),
                maxLines = 1,
            )

            // Progress bar
            if (progress != null) {
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = colorScheme.onPrimary,
                    trackColor = colorScheme.onPrimary.copy(alpha = 0.25f),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
    }
}
