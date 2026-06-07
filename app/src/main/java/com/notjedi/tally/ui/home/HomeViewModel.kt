package com.notjedi.tally.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.CurrencyFormatter
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.repository.TransactionRepository
import com.notjedi.tally.core.settings.Settings
import com.notjedi.tally.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val accountRepo: AccountRepository,
    private val txnRepo: TransactionRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    val uiState = combine(
        accountRepo.observeAll(),
        txnRepo.observeAll(),
        settingsRepo.settings,
    ) { accounts, txns, settings ->
        val fmt = CurrencyFormatter(
            currencyCode = settings.currencyCode,
            locale = Locale.forLanguageTag(settings.localeTag),
        )
        HomeUiState(
            loading = false,
            netBalanceText = fmt.format(netBalance(accounts, txns)),
            monthLabel = currentMonthLabel(),
            accounts = accounts.map { it.toRowUi(fmt) },
            recent = txns.sortedByDescending { it.timestamp }.take(10).map { it.toRowUi(fmt) },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun onEvent(event: HomeEvent) {
        // Events (navigate to txn/account detail) handled by the Route composable via callbacks
    }
}

/** Net balance = sum of account opening balances + all income − all expenses. Transfers net to zero. */
private fun netBalance(accounts: List<AccountEntity>, txns: List<TransactionEntity>): Money {
    val openingSum = accounts.fold(Money.ZERO) { acc, a -> acc + a.openingBalanceMinor }
    val txnNet = txns.fold(Money.ZERO) { acc, t ->
        when (t.type) {
            TxnType.INCOME -> acc + t.amountMinor
            TxnType.EXPENSE -> acc - t.amountMinor
            TxnType.TRANSFER -> acc // transfers cancel out
        }
    }
    return openingSum + txnNet
}

private fun currentMonthLabel(): String =
    LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"))

private fun AccountEntity.toRowUi(fmt: CurrencyFormatter): AccountRowUi = AccountRowUi(
    id = id,
    name = name,
    balanceText = fmt.format(openingBalanceMinor),
    accentColor = color,
)

private fun TransactionEntity.toRowUi(fmt: CurrencyFormatter): TxnRowUi {
    val isNegative = type == TxnType.EXPENSE
    val prefix = when (type) {
        TxnType.INCOME -> "+"
        TxnType.EXPENSE -> "-"
        TxnType.TRANSFER -> ""
    }
    return TxnRowUi(
        id = id,
        merchant = merchant ?: "Transaction",
        subtitle = type.name.lowercase().replaceFirstChar { it.uppercase() },
        amountText = prefix + fmt.format(amountMinor),
        negative = isNegative,
        leadingColor = 0xFF9E9E9E.toInt(), // neutral grey; category color wired in Phase 4b
    )
}
