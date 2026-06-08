package com.notjedi.tally.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.accountBalance
import com.notjedi.tally.core.model.AccountClass
import com.notjedi.tally.core.model.CurrencyFormatter
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.repository.TransactionRepository
import com.notjedi.tally.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val accountRepo: AccountRepository,
    private val txnRepo: TransactionRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<AccountsUiState> = combine(
        accountRepo.observeAll(),
        txnRepo.observeAll(),
        settingsRepo.settings,
    ) { accounts, txns, settings ->
        val fmt = CurrencyFormatter(
            currencyCode = settings.currencyCode,
            locale = Locale.forLanguageTag(settings.localeTag),
        )

        val active = accounts.filter { !it.archived }
        val assets = active.filter { it.type.accountClass == AccountClass.ASSET }
        val liabilities = active.filter { it.type.accountClass == AccountClass.LIABILITY }

        // Bug #4 fix: compute live running balance instead of opening balance
        val totalAssets = assets.sumOf { accountBalance(it, txns).minor }
        val totalLiabilities = liabilities.sumOf { accountBalance(it, txns).minor }
        val netWorth = totalAssets - totalLiabilities

        AccountsUiState(
            assets = assets.map { it.toRowUi(fmt, txns) },
            liabilities = liabilities.map { it.toRowUi(fmt, txns) },
            netWorthText = fmt.format(Money(netWorth)),
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountsUiState(),
    )
}

private fun AccountEntity.toRowUi(fmt: CurrencyFormatter, txns: List<TransactionEntity>): AccountRowUi = AccountRowUi(
    id = id,
    name = name,
    balanceText = fmt.format(accountBalance(this, txns)),
    accentColor = color,
    type = type,
)
