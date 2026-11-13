package com.notjedi.tally.feature.transaction

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.repository.AccountRepository
import com.notjedi.tally.core.data.repository.CategoryRepository
import com.notjedi.tally.core.data.repository.CounterpartyRepository
import com.notjedi.tally.core.data.repository.SaveResult
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountWithBalance
import com.notjedi.tally.core.model.ledger.Category
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.DraftError
import com.notjedi.tally.core.model.ledger.TransactionDraft
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.ledger.categoryKind
import com.notjedi.tally.core.model.money.AmountExpression
import com.notjedi.tally.core.model.money.AmountResult
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.ExpressionKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import javax.inject.Inject

/** Everything the Add/Edit screen draws. */
data class AddTxnUiState(
    val loading: Boolean = true,
    val editing: Boolean = false,
    val type: TransactionType = TransactionType.EXPENSE,
    val currency: CurrencyUnit = CurrencyUnit.INR,
    val expression: String = "",
    val result: AmountResult = AmountResult.Empty,
    val account: AccountWithBalance? = null,
    val toAccount: AccountWithBalance? = null,
    val category: Category? = null,
    val counterparty: Counterparty? = null,
    val note: String = "",
    val date: LocalDate = LocalDate.MIN,
    val time: LocalTime = LocalTime.MIDNIGHT,
    val excludeFromReports: Boolean = false,
    /** Open the split editor right after saving. */
    val splitAfterSave: Boolean = false,
    /** Open the Attribute sheet right after saving: money with someone you have open splits with. */
    val attributeAfterSave: Boolean = false,
    val errors: List<DraftError> = emptyList(),
    val saving: Boolean = false,
    /** Set once saved; the screen navigates back when it sees this. */
    val savedId: TxnId? = null,
    /** Bumped when a key or Save is refused, so the screen can buzz and shake. */
    val rejects: Int = 0,
    // Picker data
    val accounts: List<AccountWithBalance> = emptyList(),
    val categories: List<Category> = emptyList(),
    val counterpartyQuery: String = "",
    val counterpartyResults: List<Counterparty> = emptyList(),
    /** Popular merchants matching what you typed that you haven't used yet, with logos. */
    val catalogResults: List<com.notjedi.tally.core.model.counterparty.CatalogMerchant> = emptyList(),
) {
    val canSave get() = result is AmountResult.Valid && !saving
}

sealed interface AddTxnAction {
    data class SetType(val type: TransactionType) : AddTxnAction
    data class Key(val key: ExpressionKey) : AddTxnAction
    data class PickAccount(val id: AccountId) : AddTxnAction
    data class PickToAccount(val id: AccountId) : AddTxnAction
    data object SwapAccounts : AddTxnAction
    data class PickCategory(val id: CategoryId) : AddTxnAction
    data class PickCounterparty(val counterparty: Counterparty?) : AddTxnAction
    data class CreateCounterparty(val name: String, val kind: CounterpartyKind) : AddTxnAction
    /** Make a new sub-category under [parent] and pick it. */
    data class CreateSubCategory(val parent: CategoryId, val name: String) : AddTxnAction
    data class PickCatalogMerchant(val merchant: com.notjedi.tally.core.model.counterparty.CatalogMerchant) : AddTxnAction
    data class CounterpartyQuery(val query: String) : AddTxnAction
    data class ImportContact(val uri: String) : AddTxnAction
    data class SetNote(val note: String) : AddTxnAction
    data class SetDate(val date: LocalDate) : AddTxnAction
    data class SetTime(val time: LocalTime) : AddTxnAction
    data class SetExclude(val exclude: Boolean) : AddTxnAction
    data class SetSplit(val split: Boolean) : AddTxnAction
    data object Save : AddTxnAction
}

/** Form state kept separately from the picker data so process death can restore it later. */
private data class Form(
    val type: TransactionType = TransactionType.EXPENSE,
    val expression: AmountExpression = AmountExpression.empty(CurrencyUnit.INR),
    val accountId: AccountId? = null,
    val toAccountId: AccountId? = null,
    val categoryId: CategoryId? = null,
    /** True when [categoryId] was filled in from the payee's default, not picked by you. */
    val categoryFromPayee: Boolean = false,
    val counterparty: Counterparty? = null,
    val note: String = "",
    val date: LocalDate = LocalDate.MIN,
    val time: LocalTime = LocalTime.MIDNIGHT,
    val exclude: Boolean = false,
    val split: Boolean = false,
    val errors: List<DraftError> = emptyList(),
    val saving: Boolean = false,
    val savedId: TxnId? = null,
    val attributeAfterSave: Boolean = false,
    val rejects: Int = 0,
    val editing: TxnId? = null,
    val ready: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AddTxnViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val counterparties: CounterpartyRepository,
    private val settings: SettingsRepository,
    private val importContact: com.notjedi.tally.core.data.contacts.ImportContact,
    private val attribution: com.notjedi.tally.core.data.split.AttributionRepository,
    private val prompts: com.notjedi.tally.core.data.repository.UndoCenter,
    private val catalog: com.notjedi.tally.core.data.merchant.MerchantCatalogRepository,
    private val clock: Clock,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<AddTxnRoute>()
    private val form = MutableStateFlow(Form())
    private val query = MutableStateFlow("")

    private val categoryList = form.map { it.type }.flatMapLatest { type ->
        type.categoryKind()?.let { categories.observe(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }

    private val counterpartyResults = query.flatMapLatest { counterparties.search(it) }
    private val catalogResults = query.mapLatest { q -> if (q.isBlank()) emptyList() else catalog.suggest(q) }

    val state: StateFlow<AddTxnUiState> = combine(
        form,
        accounts.observeAll(),
        categoryList,
        combine(query, counterpartyResults, catalogResults) { q, r, c -> Triple(q, r, c) },
        settings.settings,
    ) { f, accs, cats, (q, results, fromCatalog), s ->
        val byId = accs.associateBy { it.account.id }
        AddTxnUiState(
            loading = !f.ready,
            editing = f.editing != null,
            type = f.type,
            currency = s.baseCurrency,
            expression = f.expression.text,
            result = f.expression.evaluate(s.baseCurrency),
            account = f.accountId?.let(byId::get),
            toAccount = f.toAccountId?.let(byId::get),
            category = cats.firstOrNull { it.id == f.categoryId },
            counterparty = f.counterparty,
            note = f.note,
            date = f.date,
            time = f.time,
            excludeFromReports = f.exclude,
            splitAfterSave = f.split && f.type == TransactionType.EXPENSE,
            errors = f.errors,
            saving = f.saving,
            savedId = f.savedId,
            attributeAfterSave = f.attributeAfterSave,
            rejects = f.rejects,
            accounts = accs,
            categories = cats,
            counterpartyQuery = q,
            counterpartyResults = results,
            catalogResults = fromCatalog,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddTxnUiState())

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val s = settings.current()
        val now = ZonedDateTime.now(clock)
        val editId = route.editId?.let(::TxnId)
        val draft = editId?.let { transactions.draftFor(it) }
        if (draft != null) {
            val at = draft.occurredAt.atZone(clock.zone)
            form.value = Form(
                type = draft.type,
                expression = draft.amount?.let(AmountExpression::of) ?: AmountExpression.empty(s.baseCurrency),
                accountId = draft.accountId,
                toAccountId = draft.toAccountId,
                categoryId = draft.categoryId,
                counterparty = draft.counterpartyId?.let { counterparties.get(it) },
                note = draft.note.orEmpty(),
                date = at.toLocalDate(),
                time = at.toLocalTime(),
                exclude = draft.excludeFromReports,
                editing = draft.editing,
                ready = true,
            )
        } else {
            val firstAccount = s.defaultAccountId ?: accountsSnapshot().firstOrNull()
            form.value = Form(
                type = route.type?.let { t -> TransactionType.entries.firstOrNull { it.name == t } } ?: TransactionType.EXPENSE,
                expression = AmountExpression.empty(s.baseCurrency),
                accountId = firstAccount,
                date = now.toLocalDate(),
                time = now.toLocalTime().withSecond(0).withNano(0),
                ready = true,
            )
        }
    }

    private suspend fun accountsSnapshot(): List<AccountId> = accounts.observeAll().first().map { it.account.id }

    fun onAction(action: AddTxnAction) {
        when (action) {
            is AddTxnAction.SetType -> form.update {
                if (it.type == action.type) it
                else it.copy(type = action.type, categoryId = null, categoryFromPayee = false, counterparty = if (action.type == TransactionType.TRANSFER) null else it.counterparty, errors = emptyList())
            }
            is AddTxnAction.Key -> form.update {
                val next = it.expression.input(action.key)
                // A refused key (second ".", too many digits) leaves the expression as it was.
                if (next === it.expression) it.copy(rejects = it.rejects + 1)
                else it.copy(expression = next, errors = emptyList())
            }
            is AddTxnAction.PickAccount -> form.update { it.copy(accountId = action.id, errors = emptyList()) }
            is AddTxnAction.PickToAccount -> form.update { it.copy(toAccountId = action.id, errors = emptyList()) }
            AddTxnAction.SwapAccounts -> form.update { it.copy(accountId = it.toAccountId, toAccountId = it.accountId) }
            is AddTxnAction.PickCategory -> form.update { it.copy(categoryId = action.id, categoryFromPayee = false, errors = emptyList()) }
            is AddTxnAction.PickCounterparty -> form.update { f ->
                val (cat, fromPayee) = categoryAfterPayee(f.categoryId, f.categoryFromPayee, action.counterparty?.defaultCategoryId, f.type)
                f.copy(counterparty = action.counterparty, categoryId = cat, categoryFromPayee = fromPayee)
            }
            is AddTxnAction.CreateCounterparty -> viewModelScope.launch {
                val id = counterparties.create(action.name, action.kind)
                onAction(AddTxnAction.PickCounterparty(counterparties.get(id)))
                query.value = ""
            }
            is AddTxnAction.CreateSubCategory -> viewModelScope.launch {
                val parent = categories.get(action.parent) ?: return@launch
                val id = categories.save(
                    com.notjedi.tally.core.model.ledger.Category(
                        CategoryId.new(), action.name, parent.kind, parent.icon, parent.tone, parentId = parent.id, sortOrder = Int.MAX_VALUE / 2,
                    ),
                )
                onAction(AddTxnAction.PickCategory(id))
            }
            is AddTxnAction.PickCatalogMerchant -> viewModelScope.launch {
                val id = catalog.adopt(action.merchant)
                onAction(AddTxnAction.PickCounterparty(counterparties.get(id)))
                query.value = ""
            }
            is AddTxnAction.CounterpartyQuery -> query.value = action.query
            is AddTxnAction.ImportContact -> viewModelScope.launch {
                val id = importContact(action.uri) ?: return@launch
                onAction(AddTxnAction.PickCounterparty(counterparties.get(id)))
            }
            is AddTxnAction.SetNote -> form.update { it.copy(note = action.note) }
            is AddTxnAction.SetDate -> form.update { it.copy(date = action.date) }
            is AddTxnAction.SetTime -> form.update { it.copy(time = action.time) }
            is AddTxnAction.SetExclude -> form.update { it.copy(exclude = action.exclude) }
            is AddTxnAction.SetSplit -> form.update { it.copy(split = action.split) }
            AddTxnAction.Save -> save()
        }
    }

    private fun save() {
        val f = form.value
        if (f.saving) return
        val amount = (f.expression.evaluate(state.value.currency) as? AmountResult.Valid)?.money
        val draft = TransactionDraft(
            type = f.type,
            amount = amount,
            accountId = f.accountId,
            toAccountId = f.toAccountId.takeIf { f.type == TransactionType.TRANSFER },
            categoryId = f.categoryId.takeIf { f.type != TransactionType.TRANSFER },
            counterpartyId = f.counterparty?.id.takeIf { f.type != TransactionType.TRANSFER },
            note = f.note,
            occurredAt = f.date.atTime(f.time).atZone(clock.zone).toInstant(),
            zone = clock.zone,
            excludeFromReports = f.exclude,
            editing = f.editing,
        )
        form.update { it.copy(saving = true) }
        viewModelScope.launch {
            when (val r = transactions.save(draft)) {
                is SaveResult.Saved -> {
                    // Only for new money: an edit keeps whatever you attributed before.
                    val ask = f.editing == null && !f.split && attribution.shouldAsk(r.id)
                    form.update { it.copy(saving = false, savedId = r.id, attributeAfterSave = ask) }
                    offerMerchantDefault(f)
                }
                is SaveResult.Invalid -> form.update { it.copy(saving = false, errors = r.errors, rejects = it.rejects + 1) }
            }
        }
    }

    /** You picked a category for a merchant yourself: offer to make it that merchant's default. */
    private fun offerMerchantDefault(f: Form) {
        val cp = f.counterparty ?: return
        val cat = f.categoryId ?: return
        if (!shouldOfferDefault(cp, cat, f.categoryFromPayee, f.type)) return
        val label = categoryLabel(state.value.categories.firstOrNull { it.id == cat }, state.value.categories) ?: return
        prompts.prompt("Always use $label for ${cp.name}?", "Yes") {
            counterparties.get(cp.id)?.let { counterparties.update(it.copy(defaultCategoryId = cat)) }
        }
    }
}

/** Copy for each validation error, shown above the keypad. */
fun DraftError.message(): String = when (this) {
    DraftError.AmountMissing -> "Enter an amount"
    DraftError.AmountNotPositive -> "Amount must be more than zero"
    DraftError.AccountMissing -> "Pick an account"
    DraftError.ToAccountMissing -> "Pick the account to move money to"
    DraftError.SameAccount -> "From and to must be different accounts"
    DraftError.CategoryMissing -> "Pick a category"
    DraftError.CategoryWrongKind -> "That category doesn't fit this type"
    DraftError.CounterpartyOnTransfer -> "Transfers don't have a payee"
}

/**
 * The category after you pick a payee. A merchant's default fills in when you haven't chosen a
 * category yourself, and replaces one the previous payee filled in (Swiggy → Food, then Zepto →
 * Groceries). A category you picked is kept. Only expenses take payee defaults.
 * Returns the category and whether it came from the payee.
 */
internal fun categoryAfterPayee(
    current: CategoryId?,
    currentFromPayee: Boolean,
    payeeDefault: CategoryId?,
    type: TransactionType,
): Pair<CategoryId?, Boolean> {
    if (current != null && !currentFromPayee) return current to false
    val fill = payeeDefault?.takeIf { type == TransactionType.EXPENSE }
    return if (fill != null) fill to true else (if (currentFromPayee) null else current) to false
}

/** Only for expenses with a merchant, when you chose the category and it isn't already the merchant's default. */
internal fun shouldOfferDefault(cp: Counterparty, picked: CategoryId, fromPayee: Boolean, type: TransactionType): Boolean =
    cp.kind == CounterpartyKind.MERCHANT && type == TransactionType.EXPENSE && !fromPayee && picked != cp.defaultCategoryId
