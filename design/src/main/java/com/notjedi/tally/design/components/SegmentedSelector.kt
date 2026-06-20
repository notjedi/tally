package com.notjedi.tally.design.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.notjedi.tally.design.theme.LocalExpressiveEffects

/**
 * A stateless segmented button row for single-choice selection (e.g. Expense / Income / Transfer).
 *
 * Uses M3 [SingleChoiceSegmentedButtonRow] + [SegmentedButton] (stable in BOM 2026.02.01 via
 * [ExperimentalMaterial3Api]). Labels are single-line using [labelLarge] style to avoid wrapping
 * for up to 4 short options on a 360dp+ screen.
 *
 * Stateless: the caller holds the selected index and provides [onSelect] to update it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegmentedSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val expressiveEffects = LocalExpressiveEffects.current

    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        options.forEachIndexed { index, label ->
            SegmentedButton(
                selected = index == selectedIndex,
                onClick = {
                    if (expressiveEffects) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onSelect(index)
                },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                },
                icon = { SegmentedButtonDefaults.Icon(active = index == selectedIndex) },
            )
        }
    }
}
