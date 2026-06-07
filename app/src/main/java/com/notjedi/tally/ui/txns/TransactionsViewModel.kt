package com.notjedi.tally.ui.txns

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.CurrencyFormatter
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.core.repository.TransactionRepository
import com.notjedi.tally.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val txnRepo: TransactionRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _typeFilter = MutableStateFlow<TxnType?>(null)

    val state: StateFlow<TransactionsUiState> = combine(
        txnRepo.observeAll(),
        settingsRepo.settings,
        _query,
        _typeFilter,
    ) { txns, settings, query, typeFilter ->
        val fmt = CurrencyFormatter(
            currencyCode = settings.currencyCode,
            locale = Locale.forLanguageTag(settings.localeTag),
        )
        val filtered = txns
            .filter { txn ->
                // Type filter
                typeFilter == null || txn.type == typeFilter
            }
            .filter { txn ->
                // Search filter (case-insensitive, matches merchant or note)
                if (query.isBlank()) true
                else {
                    val q = query.lowercase()
                    (txn.merchant?.lowercase()?.contains(q) == true) ||
                        (txn.note?.lowercase()?.contains(q) == true)
                }
            }
            .sortedByDescending { it.timestamp }
            .map { it.toRowUi(fmt) }

        TransactionsUiState(
            items = filtered,
            query = query,
            typeFilter = typeFilter,
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TransactionsUiState(),
    )

    fun onEvent(event: TransactionsEvent) {
        when (event) {
            is TransactionsEvent.SetQuery -> _query.update { event.query }
            is TransactionsEvent.SetTypeFilter -> _typeFilter.update { event.type }
        }
    }
}

private fun TransactionEntity.toRowUi(fmt: CurrencyFormatter): TxnRowUi {
    val isNegative = type == TxnType.EXPENSE
    val prefix = when (type) {
        TxnType.INCOME -> "+"
        TxnType.EXPENSE -> "-"
        TxnType.TRANSFER -> ""
    }
    return TxnRowUi(
        id = id,
        merchant = merchant ?: when (type) {
            TxnType.TRANSFER -> "Transfer"
            TxnType.INCOME -> "Income"
            TxnType.EXPENSE -> "Expense"
        },
        subtitle = type.name.lowercase().replaceFirstChar { it.uppercase() },
        amountText = prefix + fmt.format(amountMinor),
        negative = isNegative,
        leadingColor = 0xFF9E9E9E.toInt(),
        type = type,
    )
}
