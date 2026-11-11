package com.notjedi.tally.feature.splits

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.repository.CounterpartyRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.split.GroupRepository
import com.notjedi.tally.core.data.split.SplitRepository
import com.notjedi.tally.core.data.split.SplitSaveResult
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.split.Group
import com.notjedi.tally.core.model.split.GroupId
import com.notjedi.tally.core.model.split.SplitError
import com.notjedi.tally.core.model.split.SplitInput
import com.notjedi.tally.core.model.split.SplitMethod
import com.notjedi.tally.core.model.split.SplitResolution
import com.notjedi.tally.core.model.split.resolve
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject

/** Editable split: who's in, how it's divided, who paid. Text fields keep exactly what you typed. */
data class SplitForm(
    val people: List<Counterparty> = emptyList(),
    val method: SplitMethod = SplitMethod.EQUAL,
    val paidBy: CounterpartyId? = null,
    val groupId: GroupId? = null,
    val exact: Map<CounterpartyId, String> = emptyMap(),
    val percent: Map<CounterpartyId, String> = emptyMap(),
    val shares: Map<CounterpartyId, Int> = emptyMap(),
    val existing: Boolean = false,
    val ready: Boolean = false,
    val saving: Boolean = false,
    val done: Boolean = false,
    val notice: String? = null,
)

data class SplitEditorUiState(
    val txn: TransactionItem? = null,
    val selfId: CounterpartyId? = null,
    val form: SplitForm = SplitForm(),
    val resolution: SplitResolution? = null,
    val groups: List<Group> = emptyList(),
    val query: String = "",
    val searchResults: List<Counterparty> = emptyList(),
    /** Everyone, for making a new group from the editor. */
    val allPeople: List<Counterparty> = emptyList(),
) {
    val total: Money? get() = txn?.transaction?.amount
    val resolved: Map<CounterpartyId, Money> get() = (resolution as? SplitResolution.Ok)?.shares?.toMap().orEmpty()
    val paidByMe get() = form.paidBy == selfId
    val myShare: Money? get() = selfId?.let { resolved[it] }

    /** What this split leaves open with you: others' shares if you paid, yours if someone else did. */
    val owed: Money?
        get() {
            val t = total ?: return null
            return if (paidByMe) resolved.filterKeys { it != selfId }.values.fold(Money.zero(t.currency)) { a, m -> a + m } else myShare
        }

    /** Someone else paid an expense that's on one of your accounts: saving takes it off. */
    val willLeaveAccount get() = !paidByMe && txn?.transaction?.accountId != null
}

sealed interface SplitAction {
    data class TogglePerson(val person: Counterparty) : SplitAction
    data class SetMethod(val method: SplitMethod) : SplitAction
    data class SetPaidBy(val id: CounterpartyId) : SplitAction
    data class SetGroup(val group: Group?) : SplitAction

    /** Saves a new group and picks it. */
    data class CreateGroup(val group: Group) : SplitAction
    data class SetExact(val id: CounterpartyId, val text: String) : SplitAction
    data class SetPercent(val id: CounterpartyId, val text: String) : SplitAction
    data class StepShares(val id: CounterpartyId, val delta: Int) : SplitAction
    data class Search(val query: String) : SplitAction
    data class CreatePerson(val name: String) : SplitAction
    data object Save : SplitAction
    data object Remove : SplitAction
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SplitEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    transactions: TransactionRepository,
    private val splits: SplitRepository,
    private val groups: GroupRepository,
    private val people: CounterpartyRepository,
) : ViewModel() {
    val txnId = TxnId(savedStateHandle.toRoute<SplitEditorRoute>().txnId)
    private val form = MutableStateFlow(SplitForm())
    private val selfId = MutableStateFlow<CounterpartyId?>(null)
    private val query = MutableStateFlow("")
    private val results = query.flatMapLatest { people.search(it, CounterpartyKind.PERSON) }

    val state: StateFlow<SplitEditorUiState> = combine(
        transactions.observe(txnId),
        combine(form, selfId) { f, s -> f to s },
        groups.observeAll(),
        combine(query, results, people.observeAll(CounterpartyKind.PERSON)) { q, r, all -> Triple(q, r, all) },
    ) { txn, (f, self), gs, (q, r, all) ->
        val payer = f.paidBy ?: self
        val resolution = if (txn != null && payer != null && f.people.isNotEmpty()) {
            f.toInput(txn.transaction.amount.currency).resolve(txn.transaction.amount, payer)
        } else {
            null
        }
        SplitEditorUiState(txn, self, f, resolution, gs, q, r.filter { cp -> f.people.none { it.id == cp.id } }, all)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SplitEditorUiState())

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val self = splits.selfId()
        selfId.value = self
        val existing = splits.observe(txnId).first()
        if (existing != null) {
            form.value = SplitForm(
                people = existing.shares.map { it.person },
                method = existing.method,
                paidBy = existing.paidBy.id,
                groupId = existing.group?.id,
                exact = existing.shares.associate { it.person.id to it.amount.toBigDecimal().stripTrailingZeros().toPlainString() },
                percent = existing.shares.associate { it.person.id to (it.rawValue ?: "") },
                shares = existing.shares.associate { it.person.id to (it.rawValue?.toIntOrNull() ?: 1) },
                existing = true,
                ready = true,
            )
        } else {
            val pre = splits.prefill(txnId)
            form.value = SplitForm(
                people = pre.people.mapNotNull { people.get(it) },
                method = pre.method,
                paidBy = self,
                groupId = pre.groupId,
                ready = true,
            )
        }
    }

    fun onAction(a: SplitAction) {
        when (a) {
            is SplitAction.TogglePerson -> form.update { f ->
                val inSplit = f.people.any { it.id == a.person.id }
                // You can't remove the payer: they're always part of their own bill.
                if (inSplit && a.person.id == (f.paidBy ?: selfId.value)) f
                else f.copy(people = if (inSplit) f.people.filter { it.id != a.person.id } else f.people + a.person, notice = null)
            }
            is SplitAction.SetMethod -> form.update { it.copy(method = a.method, notice = null) }
            is SplitAction.SetPaidBy -> form.update { it.copy(paidBy = a.id, notice = null) }
            is SplitAction.SetGroup -> viewModelScope.launch {
                val g = a.group
                if (g == null) {
                    form.update { it.copy(groupId = null) }
                } else {
                    val members = g.members.mapNotNull { people.get(it) }
                    form.update { it.copy(groupId = g.id, people = members.ifEmpty { it.people }, method = g.defaultMethod) }
                }
            }
            is SplitAction.CreateGroup -> viewModelScope.launch {
                groups.save(a.group)
                onAction(SplitAction.SetGroup(a.group))
            }
            is SplitAction.SetExact -> form.update { it.copy(exact = it.exact + (a.id to a.text.filter { c -> c.isDigit() || c == '.' })) }
            is SplitAction.SetPercent -> form.update { it.copy(percent = it.percent + (a.id to a.text.filter { c -> c.isDigit() || c == '.' })) }
            is SplitAction.StepShares -> form.update { f -> f.copy(shares = f.shares + (a.id to ((f.shares[a.id] ?: 1) + a.delta).coerceIn(0, 99))) }
            is SplitAction.Search -> query.value = a.query
            is SplitAction.CreatePerson -> viewModelScope.launch {
                val id = people.create(a.name, CounterpartyKind.PERSON)
                people.get(id)?.let { cp -> form.update { it.copy(people = it.people + cp) } }
                query.value = ""
            }
            SplitAction.Save -> save()
            SplitAction.Remove -> viewModelScope.launch {
                splits.remove(txnId)
                form.update { it.copy(done = true) }
            }
        }
    }

    private fun save() {
        val f = form.value
        val payer = f.paidBy ?: selfId.value ?: return
        form.update { it.copy(saving = true) }
        viewModelScope.launch {
            val currency = state.value.total?.currency ?: return@launch
            when (val r = splits.save(txnId, f.toInput(currency), payer, f.groupId)) {
                is SplitSaveResult.Saved -> form.update {
                    it.copy(saving = false, done = true, notice = if (r.droppedAllocations > 0) "${r.droppedAllocations} settlements were unlinked" else null)
                }
                is SplitSaveResult.Invalid -> form.update { it.copy(saving = false, notice = r.error.message()) }
                SplitSaveResult.NotAnExpense -> form.update { it.copy(saving = false, notice = "Only expenses can be split") }
                SplitSaveResult.NeedsAccount -> form.update { it.copy(saving = false, notice = "Pick an account first") }
            }
        }
    }
}

/** The editor's form as a split input for the chosen method. */
fun SplitForm.toInput(currency: CurrencyUnit): SplitInput {
    val ids = people.map { it.id }
    return when (method) {
        SplitMethod.EQUAL -> SplitInput.Equal(ids)
        SplitMethod.SHARES -> SplitInput.Shares(ids.map { it to (shares[it] ?: 1) })
        SplitMethod.PERCENT -> SplitInput.Percent(ids.map { it to (percent[it]?.toBigDecimalOrNull() ?: BigDecimal.ZERO) })
        SplitMethod.EXACT -> SplitInput.Exact(
            ids.map { id -> id to (exact[id]?.toBigDecimalOrNull()?.let { Money.of(it, currency) } ?: Money.zero(currency)) },
        )
    }
}

fun SplitError.message(): String = when (this) {
    SplitError.NotASplit -> "Add at least one other person"
    SplitError.DuplicatePerson -> "Someone is in the split twice"
    SplitError.Negative -> "Amounts can't be negative"
    is SplitError.ExactMismatch -> if (left.isNegative) "Over by ${left.abs().toBigDecimal().toPlainString()}" else "${left.toBigDecimal().toPlainString()} left to assign"
    is SplitError.PercentNot100 -> "Percentages add up to ${total.stripTrailingZeros().toPlainString()}%, not 100%"
    SplitError.NoShares -> "Give at least one person a share"
}
