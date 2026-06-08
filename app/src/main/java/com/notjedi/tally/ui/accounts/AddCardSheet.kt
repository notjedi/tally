package com.notjedi.tally.ui.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.model.CardNetwork

/**
 * Bottom sheet for adding a debit card to a bank account.
 *
 * Captures last 4 digits and card network. [onAdd] is called when the user taps "Add card".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCardSheet(
    onAdd: (last4: String, network: CardNetwork) -> Unit,
    onDismiss: () -> Unit,
) {
    var last4 by remember { mutableStateOf("") }
    var network by remember { mutableStateOf(CardNetwork.OTHER) }
    var networkExpanded by remember { mutableStateOf(false) }
    var last4Error by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = "Add debit card",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = last4,
                onValueChange = {
                    last4 = it.take(4)
                    last4Error = ""
                },
                label = { Text("Last 4 digits") },
                singleLine = true,
                isError = last4Error.isNotEmpty(),
                supportingText = if (last4Error.isNotEmpty()) {
                    { Text(last4Error) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            ExposedDropdownMenuBox(
                expanded = networkExpanded,
                onExpandedChange = { networkExpanded = it },
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = network.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Card network") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = networkExpanded)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                )
                ExposedDropdownMenu(
                    expanded = networkExpanded,
                    onDismissRequest = { networkExpanded = false },
                ) {
                    CardNetwork.entries.forEach { n ->
                        DropdownMenuItem(
                            text = { Text(n.name) },
                            onClick = {
                                network = n
                                networkExpanded = false
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    if (last4.length != 4) {
                        last4Error = "Enter 4 digits"
                    } else {
                        onAdd(last4, network)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Add card")
            }
        }
    }
}
