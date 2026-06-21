package com.notjedi.tally.ui.budgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.BudgetSide
import com.notjedi.tally.design.components.AmountKeypad
import com.notjedi.tally.design.components.CategoryChip
import com.notjedi.tally.design.components.SegmentedSelector
import com.notjedi.tally.design.theme.LocalExpressiveEffects
import com.notjedi.tally.ui.pickers.DateTimePicker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
 * Stateless add/edit budget form, styled to match the transaction screen.
 *
 * Accent block holds the kind selector + animated amount (entered via [AmountKeypad]). Sections
 * group the form (Details / Scope / Period). Conditional fields reveal via [AnimatedVisibility]:
 *  - `side` when scope == ALL
 *  - category chips when scope == CATEGORIES
 *  - rolling-months stepper when period == ROLLING
 *  - start/end date chips (opening a [DateTimePicker]) when period == CUSTOM
 * The bottom CTA morphs to surface the next required step.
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
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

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

    val (ctaLabel, ctaEnabled) = when {
        state.name.isBlank() -> "Name your budget" to false
        state.amount.minor == 0L -> "Enter amount" to false
        else -> (if (state.id == 0L) "Create budget" else "Save changes") to true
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
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    onClick = { onEvent(BudgetFormEvent.Save) },
                    enabled = ctaEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(ctaLabel)
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            // Accent block: kind selector + animated amount
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SegmentedSelector(
                        options = BudgetKind.entries.map { it.label() },
                        selectedIndex = BudgetKind.entries.indexOf(state.kind),
                        onSelect = { idx -> onEvent(BudgetFormEvent.SetKind(BudgetKind.entries[idx])) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    AmountDisplay(
                        amountText = state.amountText.ifEmpty { "₹0" },
                        isZero = state.amount.minor == 0L,
                    )
                }
            }

            // Details
            FormSection(title = "Details") {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { onEvent(BudgetFormEvent.SetName(it)) },
                    label = { Text("Budget name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Scope
            FormSection(title = "Scope") {
                SegmentedSelector(
                    options = BudgetScope.entries.map { it.label() },
                    selectedIndex = BudgetScope.entries.indexOf(state.scope),
                    onSelect = { idx -> onEvent(BudgetFormEvent.SetScope(BudgetScope.entries[idx])) },
                    modifier = Modifier.fillMaxWidth(),
                )

                AnimatedVisibility(visible = state.scope == BudgetScope.ALL) {
                    Column {
                        FieldLabel("Side")
                        SegmentedSelector(
                            options = BudgetSide.entries.map { it.label() },
                            selectedIndex = BudgetSide.entries.indexOf(state.side),
                            onSelect = { idx -> onEvent(BudgetFormEvent.SetSide(BudgetSide.entries[idx])) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.scope == BudgetScope.CATEGORIES && state.allCategories.isNotEmpty(),
                ) {
                    Column {
                        FieldLabel("Categories")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            state.allCategories.forEach { category ->
                                CategoryChip(
                                    label = category.name,
                                    color = Color(category.color),
                                    emoji = category.icon,
                                    selected = category.id in state.selectedCategoryIds,
                                    onClick = { onEvent(BudgetFormEvent.ToggleCategory(category.id)) },
                                )
                            }
                        }
                    }
                }
            }

            // Period
            FormSection(title = "Period") {
                SegmentedSelector(
                    options = BudgetPeriod.entries.map { it.label() },
                    selectedIndex = BudgetPeriod.entries.indexOf(state.period),
                    onSelect = { idx -> onEvent(BudgetFormEvent.SetPeriod(BudgetPeriod.entries[idx])) },
                    modifier = Modifier.fillMaxWidth(),
                )

                AnimatedVisibility(visible = state.period == BudgetPeriod.ROLLING) {
                    Column {
                        FieldLabel("Rolling window")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    if (state.rollingMonths > 1) {
                                        onEvent(BudgetFormEvent.SetRollingMonths(state.rollingMonths - 1))
                                    }
                                },
                            ) { Icon(Icons.Default.Remove, contentDescription = "Fewer months") }
                            Text(
                                text = "${state.rollingMonths} months",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    if (state.rollingMonths < 24) {
                                        onEvent(BudgetFormEvent.SetRollingMonths(state.rollingMonths + 1))
                                    }
                                },
                            ) { Icon(Icons.Default.Add, contentDescription = "More months") }
                        }
                    }
                }

                AnimatedVisibility(visible = state.period == BudgetPeriod.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateChip(
                            label = state.startDate?.let { "Start: ${formatDate(it)}" } ?: "Start date",
                            onClick = { showStartPicker = true },
                        )
                        DateChip(
                            label = state.endDate?.let { "End: ${formatDate(it)}" } ?: "End date",
                            onClick = { showEndPicker = true },
                        )
                    }
                }
            }

            // Amount keypad — minor-unit entry (no decimal key)
            AmountKeypad(
                onDigit = { onEvent(BudgetFormEvent.Digit(it)) },
                onBackspace = { onEvent(BudgetFormEvent.Backspace) },
                onDecimal = {},
                showDecimal = false,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showStartPicker) {
        DateTimePicker(
            timestamp = state.startDate ?: System.currentTimeMillis(),
            onChange = { onEvent(BudgetFormEvent.SetStart(it)) },
            onDismiss = { showStartPicker = false },
        )
    }
    if (showEndPicker) {
        DateTimePicker(
            timestamp = state.endDate ?: System.currentTimeMillis(),
            onChange = { onEvent(BudgetFormEvent.SetEnd(it)) },
            onDismiss = { showEndPicker = false },
        )
    }
}

/** Big auto-sized amount on the primary accent block; animates on change when effects are on. */
@Composable
private fun AmountDisplay(amountText: String, isZero: Boolean) {
    val effects = LocalExpressiveEffects.current
    val style = MaterialTheme.typography.displayLarge.copy(
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = if (isZero) 0.6f else 1f),
    )

    @Composable
    fun text(value: String) {
        BasicText(
            text = value,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 57.sp),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        if (effects) {
            AnimatedContent(
                targetState = amountText,
                transitionSpec = {
                    (slideInVertically { h -> h / 4 } + fadeIn()) togetherWith
                        (slideOutVertically { h -> -h / 4 } + fadeOut())
                },
                label = "budget-amount",
            ) { value -> text(value) }
        } else {
            text(amountText)
        }
    }
}

@Composable
private fun FormSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DateChip(label: String, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                Icons.Default.DateRange,
                contentDescription = null,
                modifier = Modifier.width(18.dp),
            )
        },
        colors = AssistChipDefaults.assistChipColors(),
    )
}

private fun formatDate(epochMs: Long): String =
    SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(epochMs))

// Human-readable enum labels (avoid shouty raw .name like "SPENDING"/"MONTHLY").
private fun BudgetKind.label() = name.lowercase().replaceFirstChar { it.uppercase() }
private fun BudgetScope.label() = name.lowercase().replaceFirstChar { it.uppercase() }
private fun BudgetSide.label() = name.lowercase().replaceFirstChar { it.uppercase() }
private fun BudgetPeriod.label() = name.lowercase().replaceFirstChar { it.uppercase() }
