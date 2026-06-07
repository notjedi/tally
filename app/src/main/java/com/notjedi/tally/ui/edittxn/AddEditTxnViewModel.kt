package com.notjedi.tally.ui.edittxn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.model.CurrencyFormatter
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnSource
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.repository.CategoryRepository
import com.notjedi.tally.core.repository.TransactionRepository
import com.notjedi.tally.core.settings.SettingsRepository
import com.notjedi.tally.nav.EditTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for the Add/Edit Transaction screen.
 *
 * In production (Hilt-wired), the edit id comes from [SavedStateHandle] via the nav route arg.
 * In tests, use the secondary constructor that takes [editId] directly.
 */
@HiltViewModel
class AddEditTxnViewModel @Inject constructor(
    private val txnRepo: TransactionRepository,
    private val accountRepo: AccountRepository,
    private val categoryRepo: CategoryRepository,
    private val settingsRepo: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** 0L = new transaction; non-zero = edit existing. */
    val editId: Long = savedStateHandle.toRoute<EditTransaction>().id

    private val _state = MutableStateFlow(AddEditTxnUiState())
    val state: StateFlow<AddEditTxnUiState> = _state.asStateFlow()

    init {
        // Collect accounts + categories into state
        viewModelScope.launch {
            combine(
                accountRepo.observeAll(),
                categoryRepo.observeTopLevel(),
                settingsRepo.settings,
            ) { accounts, categories, settings ->
                Triple(accounts, categories, settings)
            }.collect { (accounts, categories, settings) ->
                val fmt = CurrencyFormatter(
                    currencyCode = settings.currencyCode,
                    locale = Locale.forLanguageTag(settings.localeTag),
                )
                _state.update { s ->
                    s.copy(
                        accounts = accounts,
                        topLevelCategories = categories,
                        amountText = fmt.format(Money(s.amount.minor)),
                    )
                }
            }
        }

        // Edit mode: load existing transaction and prefill
        if (editId != 0L) {
            viewModelScope.launch {
                val txn = txnRepo.observeAll().first().firstOrNull { it.id == editId }
                    ?: return@launch

                val accounts = accountRepo.observeAll().first()
                val accountName = accounts.firstOrNull { it.id == txn.accountId }?.name ?: ""
                val toAccountName = txn.toAccountId?.let { toId ->
                    accounts.firstOrNull { it.id == toId }?.name ?: ""
                } ?: ""

                val settings = settingsRepo.settings.first()
                val fmt = CurrencyFormatter(
                    currencyCode = settings.currencyCode,
                    locale = Locale.forLanguageTag(settings.localeTag),
                )

                _state.update { s ->
                    s.copy(
                        id = txn.id,
                        type = txn.type,
                        amount = AmountInput(txn.amountMinor.minor),
                        amountText = fmt.format(txn.amountMinor),
                        accountId = txn.accountId,
                        accountName = accountName,
                        toAccountId = txn.toAccountId,
                        toAccountName = toAccountName,
                        cardId = txn.cardId,
                        categoryId = txn.categoryId,
                        timestamp = txn.timestamp,
                        createdAt = txn.createdAt,
                        note = txn.note ?: "",
                    )
                }
            }
        }
    }

    fun onEvent(event: AddEditTxnEvent) {
        when (event) {
            is AddEditTxnEvent.Digit -> {
                val newAmount = _state.value.amount.appendDigit(event.d)
                updateAmountFormatted(newAmount)
            }

            AddEditTxnEvent.Backspace -> {
                val newAmount = _state.value.amount.backspace()
                updateAmountFormatted(newAmount)
            }

            is AddEditTxnEvent.SetType -> {
                _state.update { it.copy(type = event.type, errors = emptyList()) }
            }

            is AddEditTxnEvent.SetAccount -> {
                val name = _state.value.accounts.firstOrNull { it.id == event.id }?.name ?: ""
                _state.update { it.copy(accountId = event.id, accountName = name) }
            }

            is AddEditTxnEvent.SetToAccount -> {
                val name = _state.value.accounts.firstOrNull { it.id == event.id }?.name ?: ""
                _state.update { it.copy(toAccountId = event.id, toAccountName = name) }
            }

            is AddEditTxnEvent.SetCategory -> {
                val name = if (event.id == null) "Uncategorized"
                else _state.value.topLevelCategories.firstOrNull { it.id == event.id }?.name ?: ""
                _state.update { it.copy(categoryId = event.id, categoryName = name) }
            }

            is AddEditTxnEvent.SetDate -> {
                _state.update { it.copy(timestamp = event.ts) }
            }

            is AddEditTxnEvent.SetNote -> {
                _state.update { it.copy(note = event.text) }
            }

            AddEditTxnEvent.Save -> save()
        }
    }

    private fun updateAmountFormatted(newAmount: AmountInput) {
        // Update amount immediately; the formatter flow will update amountText
        // on the next combine emission. For a snappier feel we also update amountText
        // inline if we already have the settings.
        _state.update { it.copy(amount = newAmount) }
        viewModelScope.launch {
            val settings = settingsRepo.settings.first()
            val fmt = CurrencyFormatter(
                currencyCode = settings.currencyCode,
                locale = Locale.forLanguageTag(settings.localeTag),
            )
            _state.update { it.copy(amountText = fmt.format(Money(it.amount.minor))) }
        }
    }

    private fun save() {
        val s = _state.value
        val accountId = s.accountId ?: run {
            _state.update { it.copy(errors = listOf("Pick an account")) }
            return
        }

        val now = System.currentTimeMillis()
        val txn = TransactionEntity(
            id = if (s.id == 0L) 0L else s.id,
            type = s.type,
            amountMinor = Money(s.amount.minor),
            accountId = accountId,
            // Only TRANSFER gets toAccountId; others must be null
            toAccountId = if (s.type == TxnType.TRANSFER) s.toAccountId else null,
            cardId = s.cardId,
            // Transfers must not have a category
            categoryId = if (s.type == TxnType.TRANSFER) null else s.categoryId,
            timestamp = s.timestamp,
            merchant = null,
            note = s.note.ifBlank { null },
            source = TxnSource.MANUAL,
            createdAt = if (s.id == 0L) now else s.createdAt,
            updatedAt = now,
        )

        viewModelScope.launch {
            val result = txnRepo.save(txn)
            when (result) {
                is SaveResult.Ok -> _state.update { it.copy(saved = true, errors = emptyList()) }
                is SaveResult.Invalid -> {
                    val messages = result.errors.map { it.message() }
                    _state.update { it.copy(errors = messages, saved = false) }
                }
            }
        }
    }
}
