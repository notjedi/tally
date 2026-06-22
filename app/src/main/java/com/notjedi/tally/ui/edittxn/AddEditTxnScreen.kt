package com.notjedi.tally.ui.edittxn

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.domain.BrandRegistry
import com.notjedi.tally.ui.components.brandLogoRes
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.design.components.AmountKeypad
import com.notjedi.tally.design.components.BrandLogo
import com.notjedi.tally.design.components.SegmentedSelector
import com.notjedi.tally.design.theme.LocalExpressiveEffects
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
        onSavedConsumed = viewModel::onSavedConsumed,
        childrenOf = { state.childrenByParent[it] ?: emptyList() },
    )
}

/**
 * Stateless Add/Edit Transaction screen.
 *
 * The amount is entered via [AmountKeypad] in minor-unit mode and animates on change (gated on
 * [LocalExpressiveEffects]). Account / category fields are rich rows with a leading [BrandLogo] /
 * emoji disc and a chevron, opening modal pickers. The bottom CTA morphs to show the next required
 * step (select account → enter amount → add). Validation errors also appear in a snackbar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTxnScreen(
    state: AddEditTxnUiState,
    onEvent: (AddEditTxnEvent) -> Unit,
    onClose: () -> Unit,
    onSavedConsumed: () -> Unit = {},
    childrenOf: (Long) -> List<CategoryEntity>,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    // Navigate back when saved — consume the flag to prevent re-navigation on recomposition
    LaunchedEffect(state.saved) {
        if (state.saved) {
            onSavedConsumed()
            onClose()
        }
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

    // Morphing CTA — surfaces the next required step.
    val (ctaLabel, ctaEnabled) = when {
        state.accountId == null -> "Select account" to false
        state.type == TxnType.TRANSFER && state.toAccountId == null -> "Select destination" to false
        state.amount.minor == 0L -> "Enter amount" to false
        else -> (if (state.id == 0L) "Add transaction" else "Save changes") to true
    }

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
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    onClick = { onEvent(AddEditTxnEvent.Save) },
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
                .verticalScroll(rememberScrollState()),
        ) {
            // Accent block: primary bg with type selector + animated amount
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    val typeLabels = listOf("Expense", "Income", "Transfer")
                    SegmentedSelector(
                        options = typeLabels,
                        selectedIndex = state.type.ordinal,
                        onSelect = { idx -> onEvent(AddEditTxnEvent.SetType(TxnType.entries[idx])) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(12.dp))

                    AmountDisplay(
                        amountText = state.amountText.ifEmpty { "₹0" },
                        isZero = state.amount.minor == 0L,
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Account field (with bank logo)
            FieldRow(
                label = if (state.type == TxnType.TRANSFER) "From" else "Account",
                value = state.accountName.ifEmpty { "Select account" },
                onClick = { showAccountPicker = true },
                leading = { AccountLogo(state.accountName) },
            )

            // To Account (only for transfers)
            AnimatedVisibility(visible = state.type == TxnType.TRANSFER) {
                FieldRow(
                    label = "To",
                    value = state.toAccountName.ifEmpty { "Select account" },
                    onClick = { showToAccountPicker = true },
                    leading = { AccountLogo(state.toAccountName) },
                )
            }

            // Category (hidden for transfers)
            AnimatedVisibility(visible = state.type != TxnType.TRANSFER) {
                FieldRow(
                    label = "Category",
                    value = state.categoryName,
                    onClick = { showCategoryPicker = true },
                    leading = {
                        BrandLogo(
                            name = state.categoryName,
                            tint = if (state.categoryColor != 0) Color(state.categoryColor)
                            else MaterialTheme.colorScheme.secondaryContainer,
                            emoji = state.categoryIcon,
                        )
                    },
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

            // Amount keypad — decimal hidden because entry is in minor-unit mode
            AmountKeypad(
                onDigit = { onEvent(AddEditTxnEvent.Digit(it)) },
                onBackspace = { onEvent(AddEditTxnEvent.Backspace) },
                onDecimal = {},
                showDecimal = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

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
                label = "amount",
            ) { value -> text(value) }
        } else {
            text(amountText)
        }
    }
}

/** Leading bank logo for an account row; tinted by the resolved brand color when known. */
@Composable
private fun AccountLogo(accountName: String) {
    val tint = BrandRegistry.brandColorArgb(accountName)?.let { Color(it) }
        ?: MaterialTheme.colorScheme.secondaryContainer
    BrandLogo(
        name = accountName.ifEmpty { "?" },
        tint = tint,
        logoRes = brandLogoRes(accountName),
    )
}

@Composable
private fun FieldRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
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
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}
