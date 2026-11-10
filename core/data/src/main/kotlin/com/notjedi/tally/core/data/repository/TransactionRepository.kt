package com.notjedi.tally.core.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.notjedi.tally.core.data.mapper.toEntity
import com.notjedi.tally.core.data.mapper.toItem
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.AccountDao
import com.notjedi.tally.core.database.dao.CategoryDao
import com.notjedi.tally.core.database.dao.SplitDao
import com.notjedi.tally.core.database.dao.TxnDao
import com.notjedi.tally.core.database.dao.TxnQueryFilter
import com.notjedi.tally.core.database.dao.TxnSql
import com.notjedi.tally.core.database.entity.AllocationEntity
import com.notjedi.tally.core.database.entity.SplitEntity
import com.notjedi.tally.core.database.entity.SplitShareEntity
import com.notjedi.tally.core.database.entity.TxnEntity
import com.notjedi.tally.core.data.split.resplit
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.ActivityFilter
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.DayTotal
import com.notjedi.tally.core.model.ledger.DraftError
import com.notjedi.tally.core.model.ledger.MonthSummary
import com.notjedi.tally.core.model.ledger.Transaction
import com.notjedi.tally.core.model.ledger.TransactionDraft
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TransferDirection
import com.notjedi.tally.core.model.ledger.TransferId
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.ledger.categoryKind
import com.notjedi.tally.core.model.ledger.validate
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.period.Period
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class CounterpartyTotals(val paid: Money, val received: Money, val count: Int)

sealed interface SaveResult {
    data class Saved(val id: TxnId) : SaveResult
    data class Invalid(val errors: List<DraftError>) : SaveResult
}

/** Handed back by [TransactionRepository.delete] so the UI can offer Undo. Opaque on purpose. */
class DeletedTransaction internal constructor(
    internal val rows: List<TxnEntity>,
    internal val splits: List<SplitEntity> = emptyList(),
    internal val shares: List<SplitShareEntity> = emptyList(),
    internal val allocations: List<AllocationEntity> = emptyList(),
    /** Allocations paid by a deleted settlement (they cascade away); Undo re-inserts them. */
    internal val paymentAllocations: List<AllocationEntity> = emptyList(),
)

interface TransactionRepository {
    fun activity(filter: ActivityFilter): Flow<PagingData<TransactionItem>>
    fun recent(limit: Int): Flow<List<TransactionItem>>

    /** A short, non-paged list (e.g. a person's latest transactions). */
    fun list(filter: ActivityFilter, limit: Int): Flow<List<TransactionItem>>
    fun observe(id: TxnId): Flow<TransactionItem?>
    fun summary(period: Period): Flow<MonthSummary>

    /** Totals with one person/merchant: [period] null means all time. */
    fun counterpartyTotals(id: CounterpartyId, period: Period?): Flow<CounterpartyTotals>

    /** Loads a stored row (or a transfer's OUT leg) back into an editable draft. */
    suspend fun draftFor(id: TxnId): TransactionDraft?

    /** Insert or update. A transfer always writes both legs in one DB transaction. */
    suspend fun save(draft: TransactionDraft): SaveResult

    /** Deletes the row, or both legs of a transfer. */
    suspend fun delete(id: TxnId): DeletedTransaction?
    suspend fun restore(deleted: DeletedTransaction)
}

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultTransactionRepository @Inject constructor(
    private val dao: TxnDao,
    private val splitDao: SplitDao,
    private val attributionDao: com.notjedi.tally.core.database.dao.AttributionDao,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val settings: SettingsRepository,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) : TransactionRepository {

    override fun activity(filter: ActivityFilter): Flow<PagingData<TransactionItem>> =
        settings.settings.flatMapLatest { s ->
            Pager(PagingConfig(pageSize = 60, enablePlaceholders = false)) {
                dao.pagingSource(TxnSql.activity(filter.toQuery(s.baseCurrency.fractionDigits)))
            }.flow.map { page -> page.map { it.toItem(s.baseCurrency) } }
        }

    override fun recent(limit: Int): Flow<List<TransactionItem>> =
        combine(dao.observeRecent(limit), settings.settings) { rows, s -> rows.map { it.toItem(s.baseCurrency) } }

    override fun list(filter: ActivityFilter, limit: Int): Flow<List<TransactionItem>> =
        settings.settings.flatMapLatest { s ->
            dao.observeRows(TxnSql.activity(filter.toQuery(s.baseCurrency.fractionDigits).copy(limit = limit)))
                .map { rows -> rows.map { it.toItem(s.baseCurrency) } }
        }

    override fun observe(id: TxnId): Flow<TransactionItem?> =
        combine(dao.observeRow(id.value), settings.settings) { row, s -> row?.toItem(s.baseCurrency) }

    override fun summary(period: Period): Flow<MonthSummary> =
        combine(dao.observeDayTotals(period.start.toString(), period.endInclusive.toString()), settings.settings) { rows, s ->
            val cur = s.baseCurrency
            MonthSummary.of(
                period,
                rows.map { DayTotal(LocalDate.parse(it.localDate), Money(it.spent, cur), Money(it.income, cur), Money(it.fronted, cur)) },
                Money.zero(cur),
            )
        }

    override fun counterpartyTotals(id: CounterpartyId, period: Period?): Flow<CounterpartyTotals> =
        combine(dao.observeCounterpartyTotals(id.value, period?.start?.toString(), period?.endInclusive?.toString()), settings.settings) { r, s ->
            CounterpartyTotals(Money(r.spent, s.baseCurrency), Money(r.income, s.baseCurrency), r.count)
        }

    override suspend fun draftFor(id: TxnId): TransactionDraft? {
        val row = dao.byId(id.value) ?: return null
        val legs = row.transferId?.let { dao.byTransferId(it) }.orEmpty()
        val out = legs.firstOrNull { it.direction == TransferDirection.OUT.name } ?: row
        val inLeg = legs.firstOrNull { it.direction == TransferDirection.IN.name }
        val cur = settings.current().baseCurrency
        return TransactionDraft(
            type = TransactionType.valueOf(out.type),
            amount = Money(out.amountMinor, cur),
            accountId = out.accountId?.let(::AccountId),
            toAccountId = inLeg?.accountId?.let(::AccountId),
            categoryId = out.categoryId?.let(::CategoryId),
            counterpartyId = out.counterpartyId?.let(::CounterpartyId),
            note = out.note,
            occurredAt = java.time.Instant.ofEpochMilli(out.occurredAt),
            zone = clock.zone,
            excludeFromReports = out.excludeFromReports,
            editing = TxnId(out.id),
            paidByOther = out.accountId == null && splitDao.byTxn(out.id) != null,
        )
    }

    override suspend fun save(draft: TransactionDraft): SaveResult = tx { saveInTx(draft) }

    private suspend fun saveInTx(draft: TransactionDraft): SaveResult {
        val errors = draft.validate().toMutableList()
        if (draft.type != TransactionType.TRANSFER && draft.categoryId != null) {
            val cat = categoryDao.byId(draft.categoryId!!.value)
            if (cat == null || cat.kind != draft.type.categoryKind()?.name) errors += DraftError.CategoryWrongKind
        }
        listOfNotNull(draft.accountId, draft.toAccountId).forEach { id ->
            if (accountDao.byId(id.value) == null) errors += DraftError.AccountMissing
        }
        if (errors.isNotEmpty()) return SaveResult.Invalid(errors.distinct())

        val now = clock.millis()
        val previous = draft.editing?.let { editingId ->
            val row = dao.byId(editingId.value)
            when {
                row == null -> emptyList()
                row.transferId != null -> dao.byTransferId(row.transferId!!)
                else -> listOf(row)
            }
        }.orEmpty()
        val createdAt = previous.minOfOrNull { it.createdAt } ?: now

        val built = buildRows(draft, previous).map { it.toEntity(createdAt, now) }
        val single = previous.size == 1 && built.size == 1
        // Keep the review state; reconcileAllocations resets it when the edit breaks the link.
        val rows = if (single) listOf(built[0].copy(attribution = previous[0].attribution)) else built
        if (single) {
            // Update in place so a split (and its settlements) attached to this row survives the edit.
            dao.update(rows)
            com.notjedi.tally.core.data.split.reconcileAllocations(splitDao, attributionDao, previous[0], rows[0], now)
            val split = splitDao.byTxn(rows[0].id)
            when {
                split == null -> Unit
                draft.type != TransactionType.EXPENSE -> splitDao.deleteByTxn(rows[0].id)
                previous[0].amountMinor != rows[0].amountMinor -> resplit(splitDao, rows[0].id, draft.amount!!, now)
            }
        } else {
            if (previous.isNotEmpty()) dao.delete(previous)
            dao.insert(rows)
        }
        return SaveResult.Saved(TxnId(rows.first().id))
    }

    /** Keeps ids stable on edit: the main row keeps its id; a transfer's IN leg keeps its id if it had one. */
    private fun buildRows(d: TransactionDraft, previous: List<TxnEntity>): List<Transaction> {
        val amount = d.amount!!
        val localDate = d.occurredAt.atZone(d.zone).toLocalDate()
        val mainId = d.editing ?: TxnId.new()
        val base = Transaction(
            id = mainId,
            type = d.type,
            direction = null,
            accountId = d.accountId,
            amount = amount,
            transferId = null,
            categoryId = d.categoryId,
            counterpartyId = d.counterpartyId,
            note = d.note,
            occurredAt = d.occurredAt,
            localDate = localDate,
            excludeFromReports = d.excludeFromReports,
        )
        if (d.type != TransactionType.TRANSFER) return listOf(base)

        val transferId = previous.firstNotNullOfOrNull { it.transferId }?.let(::TransferId) ?: TransferId.new()
        val inId = previous.firstOrNull { it.direction == TransferDirection.IN.name }?.id?.let(::TxnId) ?: TxnId.new()
        val out = base.copy(direction = TransferDirection.OUT, transferId = transferId, categoryId = null, counterpartyId = null)
        val inLeg = out.copy(id = inId, direction = TransferDirection.IN, accountId = d.toAccountId)
        return listOf(out, inLeg)
    }

    override suspend fun delete(id: TxnId): DeletedTransaction? = tx { deleteInTx(id) }

    private suspend fun deleteInTx(id: TxnId): DeletedTransaction? {
        val row = dao.byId(id.value) ?: return null
        val rows = row.transferId?.let { dao.byTransferId(it) } ?: listOf(row)
        // Capture everything that cascades with the rows so Undo can bring it all back.
        val splits = rows.mapNotNull { splitDao.byTxn(it.id) }
        val shares = splits.flatMap { splitDao.sharesOf(it.id) }
        val allocations = splits.flatMap { splitDao.allocationsOf(it.id) }
        val paymentAllocations = rows.flatMap { splitDao.allocationsByPayment(it.id) }
            .filter { a -> allocations.none { it.id == a.id } }
        dao.delete(rows)
        return DeletedTransaction(rows, splits, shares, allocations, paymentAllocations)
    }

    override suspend fun restore(deleted: DeletedTransaction) = tx {
        dao.insert(deleted.rows)
        deleted.splits.forEach { splitDao.insert(it) }
        if (deleted.shares.isNotEmpty()) splitDao.insertShares(deleted.shares)
        if (deleted.allocations.isNotEmpty()) splitDao.insertAllocations(deleted.allocations)
        if (deleted.paymentAllocations.isNotEmpty()) splitDao.insertAllocations(deleted.paymentAllocations)
    }

    /** Turns typed search into SQL filters. "₹3,840" or "38.4" also matches amounts within ±1 major unit. */
    private fun ActivityFilter.toQuery(fractionDigits: Int) = TxnQueryFilter(
        types = types.map { it.name }.toSet(),
        accountId = accountId?.value,
        categoryIds = categoryIds.map { it.value }.toSet(),
        counterpartyId = counterpartyId?.value,
        fromDate = from?.toString(),
        toDate = to?.toString(),
        search = search.trim().ifEmpty { null },
        searchAmountMinor = amountRange(search, fractionDigits),
        onlySplits = onlySplits,
        groupId = groupId,
    )

    private fun amountRange(text: String, digits: Int): LongRange? {
        val cleaned = text.trim().removePrefix("₹").replace(",", "").trim()
        val value = cleaned.toBigDecimalOrNull() ?: return null
        if (value.signum() <= 0) return null
        val minor = value.movePointRight(digits).toLong()
        val unit = BigDecimal.ONE.movePointRight(digits).toLong()
        return (minor - unit).coerceAtLeast(0)..(minor + unit)
    }
}
