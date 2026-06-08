package com.notjedi.tally.ui.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.design.components.SegmentedSelector

/**
 * Route composable — wires the Hilt ViewModel.
 */
@Composable
fun AccountFormRoute(
    onClose: () -> Unit,
    viewModel: AccountFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AccountFormScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onClose = onClose,
        onSavedConsumed = viewModel::onSavedConsumed,
    )
}

/**
 * Stateless add/edit account screen.
 *
 * Shows a [SegmentedSelector] for account type. Credit-card-only fields (limit, statement day,
 * due day, last4, network, issuer bank) are only shown when [AccountFormUiState.type] is
 * [AccountType.CREDIT_CARD]. Errors appear in a snackbar; [saved=true] triggers [onClose].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountFormScreen(
    state: AccountFormUiState,
    onEvent: (AccountFormEvent) -> Unit,
    onClose: () -> Unit,
    onSavedConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            onSavedConsumed()
            onClose()
        }
    }

    LaunchedEffect(state.errors) {
        if (state.errors.isNotEmpty()) {
            snackbarHostState.showSnackbar(state.errors.joinToString("\n"))
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (state.id == 0L) "New account" else "Edit account") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(8.dp))

            // Account type selector
            val typeLabels = AccountType.entries.map { it.name.replace("_", " ") }
            SegmentedSelector(
                options = typeLabels,
                selectedIndex = AccountType.entries.indexOf(state.type),
                onSelect = { idx -> onEvent(AccountFormEvent.SetType(AccountType.entries[idx])) },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            // Name field
            OutlinedTextField(
                value = state.name,
                onValueChange = { onEvent(AccountFormEvent.SetName(it)) },
                label = { Text("Account name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            // Opening balance
            OutlinedTextField(
                value = state.openingBalanceText,
                onValueChange = { onEvent(AccountFormEvent.SetOpeningBalance(it)) },
                label = { Text("Opening balance") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            // Credit-card-only fields
            if (state.type == AccountType.CREDIT_CARD) {
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.creditLimitText,
                    onValueChange = { onEvent(AccountFormEvent.SetCreditLimit(it)) },
                    label = { Text("Credit limit") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = state.statementDay?.toString() ?: "",
                        onValueChange = { onEvent(AccountFormEvent.SetStatementDay(it.toIntOrNull())) },
                        label = { Text("Statement day") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.padding(horizontal = 8.dp))
                    OutlinedTextField(
                        value = state.dueDay?.toString() ?: "",
                        onValueChange = { onEvent(AccountFormEvent.SetDueDay(it.toIntOrNull())) },
                        label = { Text("Due day") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.last4,
                    onValueChange = { onEvent(AccountFormEvent.SetLast4(it.take(4))) },
                    label = { Text("Last 4 digits") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))

                // Network dropdown
                NetworkDropdown(
                    selected = state.network,
                    onSelect = { onEvent(AccountFormEvent.SetNetwork(it)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.issuerBank,
                    onValueChange = { onEvent(AccountFormEvent.SetIssuerBank(it)) },
                    label = { Text("Issuer bank") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { onEvent(AccountFormEvent.Save) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NetworkDropdown(
    selected: CardNetwork,
    onSelect: (CardNetwork) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected.name,
            onValueChange = {},
            readOnly = true,
            label = { Text("Card network") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            CardNetwork.entries.forEach { network ->
                DropdownMenuItem(
                    text = { Text(network.name) },
                    onClick = {
                        onSelect(network)
                        expanded = false
                    },
                )
            }
        }
    }
}
