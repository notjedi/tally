package com.notjedi.tally.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.domain.BrandRegistry
import com.notjedi.tally.ui.components.brandLogoRes
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.design.components.AccountCard
import com.notjedi.tally.design.components.HeroBalanceCard
import com.notjedi.tally.design.components.TransactionRow

/**
 * Route composable: injects [HomeViewModel], collects state, delegates to stateless [HomeScreen].
 */
@Composable
fun HomeRoute(
    viewModel: HomeViewModel = hiltViewModel(),
    onTxnClick: (Long) -> Unit = {},
    onAccountClick: (Long) -> Unit = {},
    onSeeAllTxns: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onTxnClick = { id ->
            viewModel.onEvent(HomeEvent.TxnClick(id))
            onTxnClick(id)
        },
        onAccountClick = { id ->
            viewModel.onEvent(HomeEvent.AccountClick(id))
            onAccountClick(id)
        },
        onSeeAllTxns = onSeeAllTxns,
    )
}

/**
 * Stateless Home screen: hero balance + account strip + recent transactions.
 * All text is pre-formatted by the ViewModel.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onTxnClick: (Long) -> Unit = {},
    onAccountClick: (Long) -> Unit = {},
    onSeeAllTxns: () -> Unit = {},
) {
    if (state.loading) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        // Hero section — bold accent card with month label + net balance
        item {
            HeroBalanceCard(
                amountText = state.netBalanceText,
                periodLabel = state.monthLabel.uppercase(),
                subtitle = "Total Balance",
                progress = null,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }

        // Accounts strip
        if (state.accounts.isNotEmpty()) {
            item {
                Text(
                    text = "Accounts",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.accounts, key = { it.id }) { account ->
                        AccountCard(
                            name = account.name,
                            balance = account.balanceText,
                            accentColor = Color(account.accentColor),
                            brandTint = BrandRegistry.brandColorArgb(account.name)?.let { Color(it) },
                            logoRes = brandLogoRes(account.name),
                            onClick = { onAccountClick(account.id) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        } else {
            item {
                Text(
                    text = "No accounts yet — add one to get started.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }

        // Recent transactions
        if (state.recent.isNotEmpty()) {
            item {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Recent",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                    TextButton(onClick = onSeeAllTxns) {
                        Text("See all")
                    }
                }
            }
            items(state.recent, key = { it.id }) { txn ->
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
