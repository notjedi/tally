package com.notjedi.tally.ui.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.domain.BrandRegistry
import com.notjedi.tally.ui.components.brandLogoRes
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.design.components.MoneyText
import com.notjedi.tally.design.components.TransactionRow
import com.notjedi.tally.design.components.AmountSign

/**
 * Route composable — wires the Hilt ViewModel.
 */
@Composable
fun AccountDetailRoute(
    onTxnClick: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: AccountDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.notFound) {
        if (state.notFound) onBack?.invoke()
    }
    AccountDetailScreen(
        state = state,
        onTxnClick = onTxnClick,
        onEdit = { onEdit(state.id) },
        onBack = onBack,
        onAddCard = { last4, network -> viewModel.addCard(last4, network) },
        onClearCardErrors = viewModel::clearCardErrors,
    )
}

/**
 * Stateless account detail screen.
 *
 * Shows the account header (name, type label, balance), then a Cards section (BANK only),
 * then the transaction list. The "+ Add card" button opens an [AddCardSheet].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(
    state: AccountDetailUiState,
    onTxnClick: (Long) -> Unit,
    onEdit: () -> Unit,
    onBack: (() -> Unit)? = null,
    onAddCard: (last4: String, network: com.notjedi.tally.core.model.CardNetwork) -> Unit,
    onClearCardErrors: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddCardSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.cardErrors) {
        if (state.cardErrors.isNotEmpty()) {
            snackbarHostState.showSnackbar(state.cardErrors.joinToString("\n"))
            onClearCardErrors()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(state.name) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit account")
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
            // Account header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Text(
                    text = state.type.name.replace("_", " "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                MoneyText(
                    text = state.balanceText,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            HorizontalDivider()

            // Cards section (BANK only)
            if (state.canAddCard || state.cards.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = "Debit cards",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.canAddCard) {
                        TextButton(onClick = { showAddCardSheet = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text("Add card")
                        }
                    }
                }

                if (state.cards.isEmpty()) {
                    Text(
                        text = "No debit cards linked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                } else {
                    state.cards.forEach { card ->
                        Text(
                            text = "${card.network.name} ••••${card.last4}" +
                                (card.label?.let { " ($it)" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            }

            // Transactions section
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Transactions",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            if (state.transactions.isEmpty()) {
                Text(
                    text = "No transactions yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                state.transactions.forEach { txn ->
                    TransactionRow(
                        merchant = txn.merchant,
                        subtitle = txn.subtitle,
                        amount = txn.amountText,
                        leadingColor = BrandRegistry.brandColorArgb(txn.merchant)
                            ?.let { androidx.compose.ui.graphics.Color(it) }
                            ?: androidx.compose.ui.graphics.Color(txn.leadingColor),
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

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showAddCardSheet) {
        AddCardSheet(
            onAdd = { last4, network ->
                onAddCard(last4, network)
                showAddCardSheet = false
            },
            onDismiss = { showAddCardSheet = false },
        )
    }
}
