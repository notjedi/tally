package com.notjedi.tally.ui.home

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.model.TxnType

@Immutable
data class HomeUiState(
    val loading: Boolean = true,
    val netBalanceText: String = "",
    val monthLabel: String = "",
    val accounts: List<AccountRowUi> = emptyList(),
    val recent: List<TxnRowUi> = emptyList(),
)

@Immutable
data class AccountRowUi(
    val id: Long,
    val name: String,
    val balanceText: String,
    val accentColor: Int,
)

@Immutable
data class TxnRowUi(
    val id: Long,
    val merchant: String,
    val subtitle: String,
    val amountText: String,
    val type: TxnType,
    val leadingColor: Int,
)

sealed interface HomeEvent {
    data class TxnClick(val id: Long) : HomeEvent
    data class AccountClick(val id: Long) : HomeEvent
}
