package com.notjedi.tally.ui.txns

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.model.TxnType

@Immutable
data class TransactionsUiState(
    val items: List<TxnRowUi> = emptyList(),
    val query: String = "",
    val typeFilter: TxnType? = null,
    val loading: Boolean = true,
)

@Immutable
data class TxnRowUi(
    val id: Long,
    val merchant: String,
    val subtitle: String,
    val amountText: String,
    val negative: Boolean,
    val leadingColor: Int,
    val type: TxnType,
)

sealed interface TransactionsEvent {
    data class SetQuery(val query: String) : TransactionsEvent
    data class SetTypeFilter(val type: TxnType?) : TransactionsEvent
}
