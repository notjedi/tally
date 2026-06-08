package com.notjedi.tally.ui.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.BudgetSide
import com.notjedi.tally.design.components.CategoryChip
import com.notjedi.tally.design.components.SegmentedSelector

/**
 * Route composable — wires the Hilt ViewModel.
 */
@Composable
fun BudgetFormRoute(
    onClose: () -> Unit,
    viewModel: BudgetFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BudgetFormScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onClose = onClose,
        onSavedConsumed = viewModel::onSavedConsumed,
    )
}

/**
 * Stateless add/edit budget form screen.
 *
 * Conditional fields:
 *  - `side` shown when scope == ALL
 *  - `rollingMonths` stepper shown when period == ROLLING
 *  - start/end date fields shown when period == CUSTOM
 *  - category multi-select chips shown when scope == CATEGORIES
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetFormScreen(
    state: BudgetFormUiState,
    onEvent: (BudgetFormEvent) -> Unit,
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
                title = { Text(if (state.id == 0L) "New budget" else "Edit budget") },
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

            // Kind selector: SPENDING / SAVINGS
            val kindLabels = BudgetKind.entries.map { it.name }
            SegmentedSelector(
                options = kindLabels,
                selectedIndex = BudgetKind.entries.indexOf(state.kind),
                onSelect = { idx -> onEvent(BudgetFormEvent.SetKind(BudgetKind.entries[idx])) },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            // Name field
            OutlinedTextField(
                value = state.name,
                onValueChange = { onEvent(BudgetFormEvent.SetName(it)) },
                label = { Text("Budget name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            // Amount field
            OutlinedTextField(
                value = state.amountText,
                onValueChange = { onEvent(BudgetFormEvent.SetAmount(it)) },
                label = { Text("Amount") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            // Scope selector: ALL / CATEGORIES / MANUAL
            Text(
                text = "Scope",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            val scopeLabels = BudgetScope.entries.map { it.name }
            SegmentedSelector(
                options = scopeLabels,
                selectedIndex = BudgetScope.entries.indexOf(state.scope),
                onSelect = { idx -> onEvent(BudgetFormEvent.SetScope(BudgetScope.entries[idx])) },
                modifier = Modifier.fillMaxWidth(),
            )

            // Conditional: side selector when scope == ALL
            if (state.scope == BudgetScope.ALL) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Side",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                val sideLabels = BudgetSide.entries.map { it.name }
                SegmentedSelector(
                    options = sideLabels,
                    selectedIndex = BudgetSide.entries.indexOf(state.side),
                    onSelect = { idx -> onEvent(BudgetFormEvent.SetSide(BudgetSide.entries[idx])) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Conditional: category multi-select when scope == CATEGORIES
            if (state.scope == BudgetScope.CATEGORIES && state.allCategories.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    state.allCategories.forEach { category ->
                        CategoryChip(
                            label = category.name,
                            color = Color(category.color),
                            selected = category.id in state.selectedCategoryIds,
                            onClick = { onEvent(BudgetFormEvent.ToggleCategory(category.id)) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Period selector: MONTHLY / ROLLING / CUSTOM
            Text(
                text = "Period",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            val periodLabels = BudgetPeriod.entries.map { it.name }
            SegmentedSelector(
                options = periodLabels,
                selectedIndex = BudgetPeriod.entries.indexOf(state.period),
                onSelect = { idx -> onEvent(BudgetFormEvent.SetPeriod(BudgetPeriod.entries[idx])) },
                modifier = Modifier.fillMaxWidth(),
            )

            // Conditional: rolling months stepper when period == ROLLING
            if (state.period == BudgetPeriod.ROLLING) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Rolling months",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Button(
                        onClick = {
                            if (state.rollingMonths > 1) {
                                onEvent(BudgetFormEvent.SetRollingMonths(state.rollingMonths - 1))
                            }
                        },
                    ) { Text("−") }
                    Text(
                        text = state.rollingMonths.toString(),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(
                        onClick = { onEvent(BudgetFormEvent.SetRollingMonths(state.rollingMonths + 1)) },
                    ) { Text("+") }
                }
            }

            // Conditional: start/end date fields when period == CUSTOM
            if (state.period == BudgetPeriod.CUSTOM) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.startDate?.toString() ?: "",
                    onValueChange = { v -> onEvent(BudgetFormEvent.SetStart(v.toLongOrNull())) },
                    label = { Text("Start date (epoch ms)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.endDate?.toString() ?: "",
                    onValueChange = { v -> onEvent(BudgetFormEvent.SetEnd(v.toLongOrNull())) },
                    label = { Text("End date (epoch ms)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { onEvent(BudgetFormEvent.Save) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
