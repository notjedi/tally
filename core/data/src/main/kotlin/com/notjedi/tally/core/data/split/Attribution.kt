package com.notjedi.tally.core.data.split

import com.notjedi.tally.core.data.mapper.toModel
import com.notjedi.tally.core.data.mapper.tone
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.AttributionDao
import com.notjedi.tally.core.database.dao.CounterpartyDao
import com.notjedi.tally.core.database.dao.SplitDao
import com.notjedi.tally.core.database.dao.TxnDao
import com.notjedi.tally.core.database.entity.AllocationEntity
import com.notjedi.tally.core.database.entity.CandidateRow
import com.notjedi.tally.core.database.entity.ShareLineRow
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TransferDirection
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.split.AttributionError
import com.notjedi.tally.core.model.split.AttributionPlan
import com.notjedi.tally.core.model.split.AttributionState
import com.notjedi.tally.core.model.split.PaidShare
import com.notjedi.tally.core.model.split.PersonPending
import com.notjedi.tally.core.model.split.Pick
import com.notjedi.tally.core.model.split.QueueItem
import com.notjedi.tally.core.model.split.ShareLine
import com.notjedi.tally.core.model.split.validatePicks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

sealed interface AttributeResult {
    data class Saved(val allocated: Money, val leftover: Money) : AttributeResult
    data class Invalid(val error: AttributionError) : AttributeResult

    /** Not income/expense with a person, or it's a split itself. */
    data object NotEligible : AttributeResult
}

/** How long money stays in the settlement queue. */
const val QUEUE_DAYS = 90L

/**
 * Phase 3: links money with a person to the split shares it pays back.
 * Tally never matches on its own; [attribute] stores exactly what you picked.
 */
interface AttributionRepository {
    suspend fun plan(txnId: TxnId): AttributionPlan?

    /** Replaces what this money pays with [picks]. Empty picks = undo. */
    suspend fun attribute(txnId: TxnId, picks: List<Pick>): AttributeResult

    /** "It's income": keep it as is, out of the queue. */
    suspend fun dismiss(txnId: TxnId)

    /** Recategorise as Refund and dismiss. */
    suspend fun markRefund(txnId: TxnId)

    /** Turns it into a transfer between your own accounts ([other] = the other side). False if it can't be. */
    suspend fun toTransfer(txnId: TxnId, other: AccountId): Boolean

    /** Removes what it pays and puts it back in the queue. */
    suspend fun undo(txnId: TxnId)

    /** True right after saving money with a person you have open splits with, the way it points. */
    suspend fun shouldAsk(txnId: TxnId): Boolean

    fun queue(): Flow<List<QueueItem>>
    fun pending(person: CounterpartyId): Flow<PersonPending?>
    fun paidBy(txnId: TxnId): Flow<List<PaidShare>>
}

class DefaultAttributionRepository @Inject constructor(
    private val dao: AttributionDao,
    private val splitDao: SplitDao,
    private val txnDao: TxnDao,
    private val people: CounterpartyDao,
    private val settings: SettingsRepository,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) : AttributionRepository {

    private suspend fun cur(): CurrencyUnit = settings.current().baseCurrency

    override suspend fun plan(txnId: TxnId): AttributionPlan? {
        val t = txnDao.byId(txnId.value) ?: return null
        val incoming = t.type == TransactionType.INCOME.name
        val person = t.counterpartyId?.let { people.byId(it) }?.takeIf { it.kind == CounterpartyKind.PERSON.name && !it.isSelf }
        val c = cur()
        val lines = person?.let { dao.shareLines(it.id, theyOwe = incoming, exclude = t.id) }.orEmpty()
            .filter { it.leftMinor > 0 || it.thisMinor > 0 }
            .map { it.toLine(c) }
        return AttributionPlan(
            txnId = txnId,
            amount = Money(t.amountMinor, c),
            person = person?.toModel(),
            incoming = incoming,
            accountName = t.accountId?.let { dao.accountName(it) },
            date = LocalDate.parse(t.localDate),
            shares = lines,
            state = t.attribution?.let(AttributionState::valueOf),
        )
    }

    override suspend fun attribute(txnId: TxnId, picks: List<Pick>): AttributeResult = tx { attributeInTx(txnId, picks) }

    private suspend fun attributeInTx(txnId: TxnId, picks: List<Pick>): AttributeResult {
        val t = txnDao.byId(txnId.value) ?: return AttributeResult.NotEligible
        if (t.type != TransactionType.INCOME.name && t.type != TransactionType.EXPENSE.name) return AttributeResult.NotEligible
        if (splitDao.byTxn(t.id) != null) return AttributeResult.NotEligible
        val person = t.counterpartyId?.let { people.byId(it) }
        if (person == null || person.kind != CounterpartyKind.PERSON.name || person.isSelf) return AttributeResult.NotEligible
        val merged = picks.groupBy { it.shareId }.map { (id, ps) -> Pick(id, ps.sumOf { it.amount }) }.filter { it.amount != 0L }
        val open = dao.shareLines(person.id, theyOwe = t.type == TransactionType.INCOME.name, exclude = t.id)
            .associate { it.shareId to it.leftMinor }
        validatePicks(t.amountMinor, merged, open)?.let { return AttributeResult.Invalid(it) }

        val now = clock.millis()
        dao.deleteByPayment(t.id)
        splitDao.insertAllocations(merged.map { AllocationEntity(UUID.randomUUID().toString(), it.shareId, t.id, it.amount, "PAYMENT", now) })
        dao.setState(t.id, if (merged.isEmpty()) null else AttributionState.DONE.name, now)
        val c = cur()
        val allocated = merged.sumOf { it.amount }
        return AttributeResult.Saved(Money(allocated, c), Money(t.amountMinor - allocated, c))
    }

    override suspend fun dismiss(txnId: TxnId) = tx {
        dao.deleteByPayment(txnId.value)
        dao.setState(txnId.value, AttributionState.DISMISSED.name, clock.millis())
    }

    override suspend fun markRefund(txnId: TxnId) = tx {
        val t = txnDao.byId(txnId.value) ?: return@tx
        val now = clock.millis()
        dao.deleteByPayment(t.id)
        if (t.type == TransactionType.INCOME.name) txnDao.update(listOf(t.copy(categoryId = REFUND_CATEGORY, updatedAt = now)))
        dao.setState(t.id, AttributionState.DISMISSED.name, now)
    }

    override suspend fun toTransfer(txnId: TxnId, other: AccountId): Boolean = tx { toTransferInTx(txnId, other) }

    private suspend fun toTransferInTx(txnId: TxnId, other: AccountId): Boolean {
        val t = txnDao.byId(txnId.value) ?: return false
        if (t.type != TransactionType.INCOME.name && t.type != TransactionType.EXPENSE.name) return false
        if (t.accountId == null || t.accountId == other.value || splitDao.byTxn(t.id) != null) return false
        val now = clock.millis()
        val transferId = UUID.randomUUID().toString()
        dao.deleteByPayment(t.id)
        // Income into X from your account Y: this row becomes the IN leg on X, a new OUT leg leaves Y. Expense: the reverse.
        val incoming = t.type == TransactionType.INCOME.name
        val thisLeg = t.copy(
            type = TransactionType.TRANSFER.name,
            direction = (if (incoming) TransferDirection.IN else TransferDirection.OUT).name,
            transferId = transferId, categoryId = null, counterpartyId = null, attribution = null, updatedAt = now,
        )
        val otherLeg = thisLeg.copy(
            id = UUID.randomUUID().toString(),
            direction = (if (incoming) TransferDirection.OUT else TransferDirection.IN).name,
            accountId = other.value, source = "MANUAL", sourceRef = null, createdAt = now,
        )
        txnDao.update(listOf(thisLeg))
        txnDao.insert(listOf(otherLeg))
        return true
    }

    override suspend fun undo(txnId: TxnId) = tx {
        dao.deleteByPayment(txnId.value)
        dao.setState(txnId.value, null, clock.millis())
    }

    override suspend fun shouldAsk(txnId: TxnId): Boolean {
        val t = txnDao.byId(txnId.value) ?: return false
        if (t.attribution != null || t.counterpartyId == null) return false
        if (t.type != TransactionType.INCOME.name && t.type != TransactionType.EXPENSE.name) return false
        if (splitDao.byTxn(t.id) != null) return false
        val person = people.byId(t.counterpartyId!!) ?: return false
        if (person.kind != CounterpartyKind.PERSON.name || person.isSelf) return false
        return dao.shareLines(person.id, theyOwe = t.type == TransactionType.INCOME.name, exclude = t.id).any { it.leftMinor > 0 }
    }

    override fun queue(): Flow<List<QueueItem>> =
        combine(dao.observeCandidates(LocalDate.now(clock).minusDays(QUEUE_DAYS).toString(), null, false), settings.settings) { rows, s ->
            rows.mapNotNull { it.toItem(s.baseCurrency) }
        }

    override fun pending(person: CounterpartyId): Flow<PersonPending?> =
        combine(
            dao.observeShareLines(person.value, true, ""),
            dao.observeShareLines(person.value, false, ""),
            dao.observeCandidates("0000-00-00", person.value, false),
            settings.settings,
        ) { owed, owe, money, s ->
            val c = s.baseCurrency
            val p = people.byId(person.value)?.toModel() ?: return@combine null
            val theyOwe = owed.filter { it.leftMinor > 0 }.map { it.toLine(c) }
            val youOwe = owe.filter { it.leftMinor > 0 }.map { it.toLine(c) }
            val settled = (owed + owe).filter { it.leftMinor <= 0 }.map { it.toLine(c) }.sortedByDescending { it.date }.take(10)
            val net = theyOwe.sumOf { it.left.minor } - youOwe.sumOf { it.left.minor }
            PersonPending(p, Money(net, c), theyOwe, youOwe, money.mapNotNull { it.toItem(c) }, settled)
        }

    override fun paidBy(txnId: TxnId): Flow<List<PaidShare>> =
        combine(dao.observePaidBy(txnId.value), settings.settings) { rows, s ->
            rows.map {
                PaidShare(
                    TxnId(it.splitTxnId), titleOf(it.note, it.counterpartyName, it.categoryName), Money(it.amountMinor, s.baseCurrency),
                    LocalDate.parse(it.localDate), it.categoryIcon, tone(it.categoryTone),
                )
            }
        }

    private suspend fun CandidateRow.toItem(c: CurrencyUnit): QueueItem? {
        val p = people.byId(counterpartyId)?.toModel() ?: return null
        return QueueItem(
            TxnId(id), p, Money(amountMinor, c), Money(allocatedMinor, c), type == TransactionType.INCOME.name,
            LocalDate.parse(localDate), accountName, attribution?.let(AttributionState::valueOf),
        )
    }

    companion object {
        const val REFUND_CATEGORY = "cat_refund"
    }
}

internal fun titleOf(note: String?, counterparty: String?, category: String?): String =
    counterparty ?: note?.takeIf { it.isNotBlank() } ?: category ?: "Split"

internal fun ShareLineRow.toLine(c: CurrencyUnit) = ShareLine(
    shareId = shareId,
    splitTxnId = TxnId(txnId),
    title = titleOf(note, counterpartyName, categoryName),
    groupName = groupName,
    date = LocalDate.parse(localDate),
    amount = Money(amountMinor, c),
    left = Money(leftMinor.coerceAtLeast(0), c),
    current = Money(thisMinor, c),
    icon = categoryIcon,
    tone = tone(categoryTone),
    note = note,
)

/**
 * Called when a transaction is edited in place. Keeps what it pays consistent:
 * - type or person changed → its allocations go and it's back to unreviewed
 * - amount dropped below what's allocated → newest allocations are trimmed first
 * Returns how many minor units were unlinked.
 */
internal suspend fun reconcileAllocations(
    splitDao: SplitDao,
    dao: AttributionDao,
    old: com.notjedi.tally.core.database.entity.TxnEntity,
    new: com.notjedi.tally.core.database.entity.TxnEntity,
    now: Long,
): Long {
    val allocations = splitDao.allocationsByPayment(new.id)
    if (allocations.isEmpty()) return 0
    val total = allocations.sumOf { it.amountMinor }
    if (old.type != new.type || old.counterpartyId != new.counterpartyId) {
        dao.deleteByPayment(new.id)
        dao.setState(new.id, null, now)
        return total
    }
    var over = total - new.amountMinor
    if (over <= 0) return 0
    val trimmed = over
    for (a in allocations.sortedByDescending { it.createdAt }) {
        if (over <= 0) break
        if (a.amountMinor <= over) {
            dao.delete(a.id); over -= a.amountMinor
        } else {
            dao.setAmount(a.id, a.amountMinor - over); over = 0
        }
    }
    return trimmed
}
