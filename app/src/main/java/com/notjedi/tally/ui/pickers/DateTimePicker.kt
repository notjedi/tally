package com.notjedi.tally.ui.pickers

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * A stateless date picker dialog backed by Material 3 [DatePickerDialog].
 *
 * [timestamp] is the current selection in epoch-millis.
 * [onChange] fires with the newly selected epoch-millis when confirmed.
 * [onDismiss] is called when the user cancels.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePicker(
    timestamp: Long,
    onChange: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = timestamp)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = state.selectedDateMillis
                    if (selected != null) {
                        // DatePicker returns the picked date as midnight UTC. Combine that calendar
                        // date with the original local time-of-day so the day doesn't shift (IST etc.)
                        // and the time component isn't lost.
                        val zone = ZoneId.systemDefault()
                        val pickedDate = Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate()
                        val originalTime = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalTime()
                        val combined = pickedDate.atTime(originalTime).atZone(zone).toInstant().toEpochMilli()
                        onChange(combined)
                    }
                    onDismiss()
                },
            ) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        modifier = modifier,
    ) {
        DatePicker(state = state)
    }
}
