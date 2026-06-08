package com.notjedi.tally.ui.accounts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.domain.accountBalance
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.CurrencyFormatter
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.repository.CardRepository
import com.notjedi.tally.core.repository.TransactionRepository
import com.notjedi.tally.core.settings.SettingsRepository
import com.notjedi.tally.nav.AccountDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class AccountDetailViewModel @Inject constructor(
    private val accountRepo: AccountRepository,
    private val cardRepo: CardRepository,
    private val txnRepo: TransactionRepository,
    private val settingsRepo: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val accountId: Long = savedStateHandle.toRoute<AccountDetail>().id

    private val _cardErrors = MutableStateFlow<List<String>>(emptyList())

    val state: StateFlow<AccountDetailUiState> = combine(
        accountRepo.observe(accountId),
        txnRepo.observeByAccount(accountId),
        cardRepo.observeByAccount(accountId),
        settingsRepo.settings,
        _cardErrors,
    ) { account, txns, cards, settings, cardErrors ->
        if (account == null) {
            // Bug #8 fix: stale/deleted account id — surface a not-found state instead of hanging.
            return@combine AccountDetailUiState(id = accountId, loading = false, notFound = true)
        }
        val fmt = CurrencyFormatter(
            currencyCode = settings.currencyCode,
            locale = Locale.forLanguageTag(settings.localeTag),
        )
        AccountDetailUiState(
            id = account.id,
            name = account.name,
            type = account.type,
            balanceText = fmt.format(accountBalance(account, txns)),
            accentColor = account.color,
            transactions = txns
                .sortedByDescending { it.timestamp }
                .map { it.toRowUi(fmt) },
            cards = cards.map { card ->
                CardRowUi(
                    id = card.id,
                    last4 = card.last4,
                    network = card.network,
                    label = card.label,
                )
            },
            canAddCard = account.type == AccountType.BANK,
            loading = false,
            cardErrors = cardErrors,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountDetailUiState(id = accountId),
    )

    /**
     * Adds a debit card to this account. Only valid for BANK accounts.
     * On success the card appears in [state.cards]; on failure [state.cardErrors] is populated.
     */
    fun addCard(last4: String, network: CardNetwork) {
        viewModelScope.launch {
            val account = accountRepo.observe(accountId).filterNotNull().first()
            val card = CardEntity(accountId = accountId, last4 = last4, network = network)
            when (val result = cardRepo.add(card, account)) {
                is SaveResult.Ok -> _cardErrors.update { emptyList() }
                is SaveResult.Invalid -> {
                    _cardErrors.update { result.errors.map { it.message() } }
                }
            }
        }
    }

    fun clearCardErrors() {
        _cardErrors.update { emptyList() }
    }
}

private fun ValidationError.message(): String = when (this) {
    ValidationError.CardRequiresBankAccount -> "Cards can only be added to bank accounts"
    ValidationError.CardAccountMismatch -> "Card account mismatch"
    ValidationError.UnknownAccount -> "Account not found"
    else -> toString()
}

private fun TransactionEntity.toRowUi(fmt: CurrencyFormatter): AccountTxnRowUi {
    val prefix = when (type) {
        TxnType.INCOME -> "+"
        TxnType.EXPENSE -> "-"
        TxnType.TRANSFER -> ""
    }
    return AccountTxnRowUi(
        id = id,
        merchant = merchant ?: when (type) {
            TxnType.TRANSFER -> "Transfer"
            TxnType.INCOME -> "Income"
            TxnType.EXPENSE -> "Expense"
        },
        subtitle = type.name.lowercase().replaceFirstChar { it.uppercase() },
        amountText = prefix + fmt.format(amountMinor),
        type = type,
        leadingColor = 0xFF9E9E9E.toInt(),
    )
}
