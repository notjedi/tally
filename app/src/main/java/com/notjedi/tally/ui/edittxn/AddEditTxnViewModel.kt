package com.notjedi.tally.ui.edittxn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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
        // Collect accounts + top-level categories + children + settings into state.
        // Bug #5 fix: accountName/toAccountName/categoryName are derived from loaded data on every
        // emission so they are never stale after a race or a currency change.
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

                // Bug #3 fix: eagerly load children for every top-level category
                val childrenByParent: Map<Long, List<CategoryEntity>> =
                    categories.associate { cat ->
                        cat.id to categoryRepo.observeChildren(cat.id).first()
                    }

                _state.update { s ->
                    // Bug #5 fix: re-derive names from fresh account/category lists
                    val accountName = if (s.accountId != null)
                        accounts.firstOrNull { it.id == s.accountId }?.name ?: s.accountName
                    else s.accountName
                    val toAccountName = if (s.toAccountId != null)
                        accounts.firstOrNull { it.id == s.toAccountId }?.name ?: s.toAccountName
                    else s.toAccountName
                    // Look in top-level + all children for category name / color / emoji
                    val allCats = categories + childrenByParent.values.flatten()
                    val cat = categoryFields(allCats, s.categoryId)

                    s.copy(
                        accounts = accounts,
                        topLevelCategories = categories,
                        childrenByParent = childrenByParent,
                        accountName = accountName,
                        toAccountName = toAccountName,
                        categoryName = cat.name,
                        categoryColor = cat.color,
                        categoryIcon = cat.icon,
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
                val categories = categoryRepo.observeTopLevel().first()
                // Also fetch children to resolve subcategory names
                val childrenMap = categories.associate { cat ->
                    cat.id to categoryRepo.observeChildren(cat.id).first()
                }
                val allCats = categories + childrenMap.values.flatten()

                val settings = settingsRepo.settings.first()
                val fmt = CurrencyFormatter(
                    currencyCode = settings.currencyCode,
                    locale = Locale.forLanguageTag(settings.localeTag),
                )

                // Bug #5 fix: resolve names immediately from freshly loaded data
                val accountName = accounts.firstOrNull { it.id == txn.accountId }?.name ?: ""
                val toAccountName = txn.toAccountId?.let { toId ->
                    accounts.firstOrNull { it.id == toId }?.name ?: ""
                } ?: ""
                val cat = categoryFields(allCats, txn.categoryId)

                // Bug #13 fix: store merchant from existing txn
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
                        categoryName = cat.name,
                        categoryColor = cat.color,
                        categoryIcon = cat.icon,
                        timestamp = txn.timestamp,
                        createdAt = txn.createdAt,
                        note = txn.note ?: "",
                        merchant = txn.merchant,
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
                // Look in top-level + children for name / color / emoji
                val s = _state.value
                val allCats = s.topLevelCategories + s.childrenByParent.values.flatten()
                val cat = categoryFields(allCats, event.id)
                _state.update {
                    it.copy(
                        categoryId = event.id,
                        categoryName = cat.name,
                        categoryColor = cat.color,
                        categoryIcon = cat.icon,
                    )
                }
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
            // Bug #13 fix: preserve merchant from state instead of hardcoding null
            merchant = s.merchant,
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

    /** Call from the screen after consuming the saved=true signal to prevent re-navigation. */
    fun onSavedConsumed() {
        _state.update { it.copy(saved = false) }
    }
}

/** Resolved display fields for a category id (name + accent color + emoji). */
private data class CategoryFields(val name: String, val color: Int, val icon: String?)

private fun categoryFields(allCats: List<CategoryEntity>, id: Long?): CategoryFields {
    if (id == null) return CategoryFields("Uncategorized", 0, null)
    val c = allCats.firstOrNull { it.id == id } ?: return CategoryFields("Uncategorized", 0, null)
    return CategoryFields(c.name, c.color, c.icon)
}
