package com.notjedi.tally.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.notjedi.tally.design.theme.LocalExpressiveEffects

/**
 * A stateless 3×4 numeric keypad for amount entry.
 *
 * Layout:
 *   1  2  3
 *   4  5  6
 *   7  8  9
 *   .  0  ⌫
 *
 * Keys use [MaterialTheme.shapes.large] (26dp corners) and
 * [surfaceContainerHighest] fill for a rounder, bolder look.
 * Each key emits its event without holding state.
 */
/**
 * @param showDecimal When false the decimal (".") cell is replaced with an empty inert box,
 *   suitable for minor-unit entry where a decimal point is meaningless.
 */
@Composable
fun AmountKeypad(
    onDigit: (Char) -> Unit,
    onDecimal: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    showDecimal: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val expressiveEffects = LocalExpressiveEffects.current

    fun tap() {
        if (expressiveEffects) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEach { digit ->
                    KeyButton(
                        modifier = Modifier.weight(1f),
                        contentDescription = "digit $digit",
                        onClick = {
                            tap()
                            onDigit(digit)
                        },
                    ) {
                        Text(
                            text = digit.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                }
            }
        }
        // Bottom row: [. or blank]  0  ⌫
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showDecimal) {
                KeyButton(
                    modifier = Modifier.weight(1f),
                    contentDescription = "decimal point",
                    onClick = {
                        tap()
                        onDecimal()
                    },
                ) {
                    Text(text = ".", style = MaterialTheme.typography.headlineSmall)
                }
            } else {
                Box(modifier = Modifier.weight(1f))
            }
            KeyButton(
                modifier = Modifier.weight(1f),
                contentDescription = "digit 0",
                onClick = {
                    tap()
                    onDigit('0')
                },
            ) {
                Text(text = "0", style = MaterialTheme.typography.headlineSmall)
            }
            KeyButton(
                modifier = Modifier.weight(1f),
                contentDescription = "backspace",
                onClick = {
                    tap()
                    onBackspace()
                },
            ) {
                Text(text = "⌫", style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun KeyButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier
            .height(72.dp)
            .semantics { this.contentDescription = contentDescription },
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
