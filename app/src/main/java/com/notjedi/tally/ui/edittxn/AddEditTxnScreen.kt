package com.notjedi.tally.ui.edittxn

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.design.components.AmountKeypad
import com.notjedi.tally.design.components.SegmentedSelector
import com.notjedi.tally.ui.pickers.AccountPickerSheet
import com.notjedi.tally.ui.pickers.CategoryPickerSheet
import com.notjedi.tally.ui.pickers.DateTimePicker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Route composable — wires the Hilt ViewModel.
 */
@Composable
fun AddEditTxnRoute(
    onClose: () -> Unit,
    viewModel: AddEditTxnViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    AddEditTxnScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onClose = onClose,
        childrenOf = { parentId ->
            // Children are loaded lazily; CategoryPickerSheet passes top-level categories
            // The VM doesn't hold children directly — they're fetched from the category repo.
            // For now return empty; a real implementation would inject CategoryRepository here.
            emptyList()
        },
    )
}

/**
 * Stateless Add/Edit Transaction screen.
 *
 * Amount is entered via the [AmountKeypad] in minor-unit mode (digits shift left).
 * Pickers (account, category, date) are modal bottom sheets / dialogs.
 * Validation errors appear in a snackbar; [saved=true] triggers [onClose].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTxnScreen(
    state: AddEditTxnUiState,
    onEvent: (AddEditTxnEvent) -> Unit,
    onClose: () -> Unit,
    childrenOf: (Long) -> List<CategoryEntity>,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    // Navigate back when saved
    LaunchedEffect(state.saved) {
        if (state.saved) onClose()
    }

    // Show validation errors in snackbar
    LaunchedEffect(state.errors) {
        if (state.errors.isNotEmpty()) {
            snackbarHostState.showSnackbar(state.errors.joinToString("\n"))
        }
    }

    // Picker visibility flags
    var showAccountPicker by remember { mutableStateOf(false) }
    var showToAccountPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(if (state.id == 0L) "New transaction" else "Edit transaction")
                },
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
                .verticalScroll(rememberScrollState()),
        ) {
            // Accent block: primary bg with type selector + auto-sized amount
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    // Type selector: Expense / Income / Transfer
                    val typeLabels = listOf("Expense", "Income", "Transfer")
                    SegmentedSelector(
                        options = typeLabels,
                        selectedIndex = state.type.ordinal,
                        onSelect = { idx -> onEvent(AddEditTxnEvent.SetType(TxnType.entries[idx])) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(12.dp))

                    // Big amount — auto-sizes so large values never clip
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        BasicText(
                            text = state.amountText.ifEmpty { "₹0" },
                            style = MaterialTheme.typography.displayLarge.copy(
                                color = MaterialTheme.colorScheme.onPrimary,
                            ),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 57.sp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Account field
            FieldRow(
                label = if (state.type == TxnType.TRANSFER) "From" else "Account",
                value = state.accountName.ifEmpty { "Select account" },
                onClick = { showAccountPicker = true },
            )

            // To Account (only for transfers)
            if (state.type == TxnType.TRANSFER) {
                FieldRow(
                    label = "To",
                    value = state.toAccountName.ifEmpty { "Select account" },
                    onClick = { showToAccountPicker = true },
                )
            }

            // Category (hidden for transfers)
            if (state.type != TxnType.TRANSFER) {
                FieldRow(
                    label = "Category",
                    value = state.categoryName,
                    onClick = { showCategoryPicker = true },
                )
            }

            // Date
            val dateText = remember(state.timestamp) {
                SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                    .format(Date(state.timestamp))
            }
            FieldRow(
                label = "When",
                value = dateText,
                onClick = { showDatePicker = true },
            )

            // Note
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.note,
                onValueChange = { onEvent(AddEditTxnEvent.SetNote(it)) },
                label = { Text("Note") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                singleLine = true,
            )

            Spacer(Modifier.height(12.dp))

            // Amount keypad
            AmountKeypad(
                onDigit = { onEvent(AddEditTxnEvent.Digit(it)) },
                onBackspace = { onEvent(AddEditTxnEvent.Backspace) },
                onDecimal = { /* no-op: minor-unit entry */ },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(12.dp))

            // Save button
            androidx.compose.material3.Button(
                onClick = { onEvent(AddEditTxnEvent.Save) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Text("Save")
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // Pickers (shown conditionally)
    if (showAccountPicker) {
        AccountPickerSheet(
            accounts = state.accounts,
            onPick = {
                onEvent(AddEditTxnEvent.SetAccount(it))
                showAccountPicker = false
            },
            onDismiss = { showAccountPicker = false },
        )
    }

    if (showToAccountPicker) {
        AccountPickerSheet(
            accounts = state.accounts,
            onPick = {
                onEvent(AddEditTxnEvent.SetToAccount(it))
                showToAccountPicker = false
            },
            onDismiss = { showToAccountPicker = false },
        )
    }

    if (showCategoryPicker) {
        CategoryPickerSheet(
            topLevel = state.topLevelCategories,
            childrenOf = childrenOf,
            onPick = {
                onEvent(AddEditTxnEvent.SetCategory(it))
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false },
        )
    }

    if (showDatePicker) {
        DateTimePicker(
            timestamp = state.timestamp,
            onChange = { onEvent(AddEditTxnEvent.SetDate(it)) },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun FieldRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}
