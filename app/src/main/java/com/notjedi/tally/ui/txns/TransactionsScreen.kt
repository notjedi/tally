package com.notjedi.tally.ui.txns

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.notjedi.tally.design.theme.LocalExpressiveEffects
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.domain.BrandRegistry
import com.notjedi.tally.ui.components.brandLogoRes
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.design.components.TransactionRow

/**
 * Route composable — wires the Hilt ViewModel.
 */
@Composable
fun TransactionsRoute(
    onTxnClick: (Long) -> Unit,
    onClose: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TransactionsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onTxnClick = onTxnClick,
        onClose = onClose,
    )
}

/**
 * Stateless Transactions list screen with search + type filter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: TransactionsUiState,
    onEvent: (TransactionsEvent) -> Unit,
    onTxnClick: (Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val expressiveEffects = LocalExpressiveEffects.current

    fun chipTap() {
        if (expressiveEffects) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Transactions") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Search
            OutlinedTextField(
                value = state.query,
                onValueChange = { onEvent(TransactionsEvent.SetQuery(it)) },
                placeholder = { Text("Search transactions…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            // Type filter: scrollable FilterChip row (All / Expense / Income / Transfer)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                // "All" chip
                FilterChip(
                    selected = state.typeFilter == null,
                    onClick = {
                        chipTap()
                        onEvent(TransactionsEvent.SetTypeFilter(null))
                    },
                    label = { Text("All") },
                )
                // Per-type chips
                TxnType.entries.forEach { type ->
                    FilterChip(
                        selected = state.typeFilter == type,
                        onClick = {
                            chipTap()
                            onEvent(TransactionsEvent.SetTypeFilter(if (state.typeFilter == type) null else type))
                        },
                        label = {
                            Text(
                                type.name.lowercase()
                                    .replaceFirstChar { it.uppercaseChar() },
                            )
                        },
                    )
                }
            }

            // Content
            if (state.items.isEmpty() && !state.loading) {
                // Empty state
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (state.query.isNotBlank() || state.typeFilter != null) {
                            "No transactions match your filter."
                        } else {
                            "No transactions yet. Tap + to add one."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(state.items, key = { it.id }) { txn ->
                        TransactionRow(
                            merchant = txn.merchant,
                            subtitle = txn.subtitle,
                            amount = txn.amountText,
                            leadingColor = BrandRegistry.brandColorArgb(txn.merchant)?.let { Color(it) }
                                ?: Color(txn.leadingColor),
                            logoRes = brandLogoRes(txn.merchant),
                            amountColor = when (txn.type) {
                                TxnType.EXPENSE -> MaterialTheme.colorScheme.error
                                TxnType.INCOME -> MaterialTheme.colorScheme.tertiary
                                TxnType.TRANSFER -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            onClick = { onTxnClick(txn.id) },
                        )
                    }
                }
            }
        }
    }
}
