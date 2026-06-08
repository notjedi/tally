package com.notjedi.tally.ui.accounts

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.model.AccountType

@Immutable
data class AccountsUiState(
    val assets: List<AccountRowUi> = emptyList(),
    val liabilities: List<AccountRowUi> = emptyList(),
    val netWorthText: String = "",
    val loading: Boolean = true,
)

@Immutable
data class AccountRowUi(
    val id: Long,
    val name: String,
    val balanceText: String,
    val accentColor: Int,
    val type: AccountType,
)
