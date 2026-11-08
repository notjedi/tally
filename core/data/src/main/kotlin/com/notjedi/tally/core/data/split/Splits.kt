package com.notjedi.tally.core.data.split

import com.notjedi.tally.core.data.mapper.currency
import com.notjedi.tally.core.data.mapper.toModel
import com.notjedi.tally.core.data.mapper.tone
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.CounterpartyDao
import com.notjedi.tally.core.database.dao.GroupDao
import com.notjedi.tally.core.database.dao.SettingsDao
import com.notjedi.tally.core.database.dao.SplitDao
import com.notjedi.tally.core.database.dao.TxnDao
import com.notjedi.tally.core.database.entity.AllocationEntity
import com.notjedi.tally.core.database.entity.GroupMemberEntity
import com.notjedi.tally.core.database.entity.GroupWithMembers
import com.notjedi.tally.core.database.entity.SplitEntity
import com.notjedi.tally.core.database.entity.SplitGroupEntity
import com.notjedi.tally.core.database.entity.SplitShareEntity
import com.notjedi.tally.core.database.entity.TxnEntity
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.TransactionSource
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TransferDirection
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.split.Group
import com.notjedi.tally.core.model.split.GroupId
import com.notjedi.tally.core.model.split.NetBalance
import com.notjedi.tally.core.model.split.PersonBalance
import com.notjedi.tally.core.model.split.ShareStatus
import com.notjedi.tally.core.model.split.SplitDetail
import com.notjedi.tally.core.model.split.SplitError
import com.notjedi.tally.core.model.split.SplitId
import com.notjedi.tally.core.model.split.SplitInput
import com.notjedi.tally.core.model.split.SplitMethod
import com.notjedi.tally.core.model.split.SplitResolution
import com.notjedi.tally.core.model.split.proportional
import com.notjedi.tally.core.model.split.rawValueOf
import com.notjedi.tally.core.model.split.resolve
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

sealed interface SplitSaveResult {
    /** [droppedAllocations] = settlements that no longer had a matching person and were unlinked. */
    data class Saved(val droppedAllocations: Int) : SplitSaveResult
    data class Invalid(val error: SplitError) : SplitSaveResult

    /** Only expenses can be split. */
    data object NotAnExpense : SplitSaveResult

    /** You paid but the transaction has no account and none was given. */
    data object NeedsAccount : SplitSaveResult
}

/** Editor prefill: people and group to start from. */
data class SplitPrefill(val people: List<CounterpartyId>, val groupId: GroupId?, val method: SplitMethod)

interface SplitRepository {
    fun observe(txnId: TxnId): Flow<SplitDetail?>

    /**
     * Creates or replaces the split on an expense. If someone else paid, the transaction leaves your account
     * (no balance change). If you paid and it has no account, [account] is used.
     * Existing settlements are kept for people who are still in the split.
     */
    suspend fun save(txnId: TxnId, input: SplitInput, paidBy: CounterpartyId, groupId: GroupId?, account: AccountId? = null): SplitSaveResult

    /** Deletes the split, its shares and their allocations. Settlement transactions stay. */
    suspend fun remove(txnId: TxnId)

    fun balances(): Flow<List<PersonBalance>>
    fun net(): Flow<NetBalance>
    fun groupBalances(groupId: GroupId): Flow<List<PersonBalance>>

    /** Your net with each group: positive = owed to you. */
    fun groupNets(): Flow<Map<GroupId, Money>>
    suspend fun prefill(txnId: TxnId): SplitPrefill
    suspend fun selfId(): CounterpartyId
}

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSplitRepository @Inject constructor(
    private val dao: SplitDao,
    private val txnDao: TxnDao,
    private val groupDao: GroupDao,
    private val people: CounterpartyDao,
    private val settingsDao: SettingsDao,
    private val settings: SettingsRepository,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) : SplitRepository {

    override suspend fun selfId(): CounterpartyId =
        CounterpartyId(settingsDao.get()?.selfCounterpartyId ?: error("Settings not seeded"))

    override fun observe(txnId: TxnId): Flow<SplitDetail?> =
        dao.observeByTxn(txnId.value).flatMapLatest { split ->
            if (split == null) return@flatMapLatest flowOf(null)
            combine(dao.observeShares(split.id), settings.settings, groupFlow(split.groupId)) { rows, s, group ->
                val txn = txnDao.byId(txnId.value) ?: return@combine null
                val cur = s.baseCurrency
                val self = s.selfCounterpartyId ?: return@combine null
                val byId = rows.mapNotNull { r -> people.byId(r.counterpartyId)?.let { r.counterpartyId to it.toModel() } }.toMap()
                SplitDetail(
                    id = SplitId(split.id),
                    txnId = txnId,
                    method = SplitMethod.valueOf(split.method),
                    paidBy = people.byId(split.paidBy)!!.toModel(),
                    group = group,
                    total = Money(txn.amountMinor, cur),
                    shares = rows.mapNotNull { r ->
                        val person = byId[r.counterpartyId] ?: return@mapNotNull null
                        ShareStatus(r.shareId, person, Money(r.amountMinor, cur), Money(r.settledMinor, cur), r.lastPayment?.let(::TxnId), r.rawValue)
                    }.sortedBy { if (it.person.id == self) 0 else 1 },
                    selfId = self,
                )
            }
        }

    private fun groupFlow(id: String?): Flow<Group?> =
        if (id == null) flowOf(null) else groupDao.observe(id).map { it?.toModel() }

    override suspend fun save(txnId: TxnId, input: SplitInput, paidBy: CounterpartyId, groupId: GroupId?, account: AccountId?): SplitSaveResult =
        tx { saveInTx(txnId, input, paidBy, groupId, account) }

    private suspend fun saveInTx(txnId: TxnId, input: SplitInput, paidBy: CounterpartyId, groupId: GroupId?, account: AccountId?): SplitSaveResult {
        val txn = txnDao.byId(txnId.value) ?: error("Transaction not found")
        if (txn.type != TransactionType.EXPENSE.name) return SplitSaveResult.NotAnExpense
        val self = selfId()
        val cur = currency(settingsDao.get()?.baseCurrency, CurrencyUnit.INR)
        val resolved = when (val r = input.resolve(Money(txn.amountMinor, cur), paidBy)) {
            is SplitResolution.Invalid -> return SplitSaveResult.Invalid(r.error)
            is SplitResolution.Ok -> r.shares
        }
        val now = clock.millis()

        // Who paid decides whether the money left your account.
        val accountId = when {
            paidBy != self -> null
            txn.accountId != null -> txn.accountId
            account != null -> account.value
            else -> settingsDao.get()?.defaultAccountId ?: return SplitSaveResult.NeedsAccount
        }
        if (accountId != txn.accountId) txnDao.update(listOf(txn.copy(accountId = accountId, updatedAt = now)))

        // Keep settlements for people who are still in the split.
        val old = dao.byTxn(txnId.value)
        val oldAllocations: Map<String, List<AllocationEntity>> = old?.let { split ->
            val owner = dao.sharesOf(split.id).associate { it.id to it.counterpartyId }
            dao.allocationsOf(split.id).groupBy { owner.getValue(it.shareId) }
        }.orEmpty()
        if (old != null) dao.deleteByTxn(txnId.value)

        val splitId = old?.id ?: UUID.randomUUID().toString()
        dao.insert(SplitEntity(splitId, txnId.value, input.method.name, paidBy.value, groupId?.value, old?.createdAt ?: now, now))
        val shares = resolved.map { (who, amount) ->
            SplitShareEntity(UUID.randomUUID().toString(), splitId, who.value, amount.minor, input.rawValueOf(who))
        }
        dao.insertShares(shares)
        val kept = shares.flatMap { sh -> oldAllocations[sh.counterpartyId].orEmpty().map { it.copy(id = UUID.randomUUID().toString(), shareId = sh.id) } }
        dao.insertAllocations(kept)
        groupId?.let { groupDao.get(it.value)?.let { g -> groupDao.upsert(g.group.copy(updatedAt = now)) } }
        return SplitSaveResult.Saved(oldAllocations.values.sumOf { it.size } - kept.size)
    }

    override suspend fun remove(txnId: TxnId) = dao.deleteByTxn(txnId.value)

    override fun balances(): Flow<List<PersonBalance>> =
        combine(dao.observeBalances(), settings.settings) { rows, s ->
            rows.mapNotNull { r ->
                val p = people.byId(r.personId)?.toModel() ?: return@mapNotNull null
                PersonBalance(p, Money(r.balanceMinor, s.baseCurrency), r.openCount)
            }.sortedByDescending { kotlin.math.abs(it.balance.minor) }
        }

    override fun net(): Flow<NetBalance> = balances().map { list ->
        val cur = list.firstOrNull()?.balance?.currency ?: settings.current().baseCurrency
        val owed = list.filter { it.balance.isPositive }
        val owe = list.filter { it.balance.isNegative }
        NetBalance(
            owedToYou = owed.fold(Money.zero(cur)) { a, b -> a + b.balance },
            youOwe = owe.fold(Money.zero(cur)) { a, b -> a - b.balance },
            owedBy = owed.size,
            oweTo = owe.size,
        )
    }

    override fun groupBalances(groupId: GroupId): Flow<List<PersonBalance>> =
        combine(dao.observeGroupBalances(groupId.value), settings.settings) { rows, s ->
            rows.mapNotNull { r ->
                val p = people.byId(r.personId)?.toModel() ?: return@mapNotNull null
                PersonBalance(p, Money(r.balanceMinor, s.baseCurrency), r.openCount)
            }
        }

    override fun groupNets(): Flow<Map<GroupId, Money>> =
        combine(dao.observeGroupNets(), settings.settings) { rows, s -> rows.associate { GroupId(it.personId) to Money(it.balanceMinor, s.baseCurrency) } }

    override suspend fun prefill(txnId: TxnId): SplitPrefill {
        val self = selfId()
        val txn = txnDao.byId(txnId.value)
        val groupId = txn?.counterpartyId?.let { dao.lastGroupFor(it) }
        val group = groupId?.let { groupDao.get(it) }
        val people = group?.members?.sortedBy { it.sortOrder }?.map { CounterpartyId(it.counterpartyId) }
            ?: dao.lastSplitPeople().map(::CounterpartyId).ifEmpty { listOf(self) }
        val withSelf = if (self in people) listOf(self) + (people - self) else listOf(self) + people
        return SplitPrefill(withSelf, group?.group?.id?.let(::GroupId), group?.group?.defaultMethod?.let(SplitMethod::valueOf) ?: SplitMethod.EQUAL)
    }
}

/**
 * Called when an expense's amount changes: re-divides the split so it still adds up.
 * Equal / % / Shares use what you typed; Exact rescales in proportion to the old amounts.
 * Share ids are kept so settlements stay attached.
 */
internal suspend fun resplit(dao: SplitDao, txnId: String, newTotal: Money, now: Long) {
    val split = dao.byTxn(txnId) ?: return
    val shares = dao.sharesOf(split.id)
    val payer = CounterpartyId(split.paidBy)
    val result = when (SplitMethod.valueOf(split.method)) {
        SplitMethod.EQUAL -> SplitInput.Equal(shares.map { CounterpartyId(it.counterpartyId) }).resolve(newTotal, payer)
        SplitMethod.PERCENT -> SplitInput.Percent(shares.map { CounterpartyId(it.counterpartyId) to (it.rawValue?.toBigDecimalOrNull() ?: BigDecimal.ZERO) }).resolve(newTotal, payer)
        SplitMethod.SHARES -> SplitInput.Shares(shares.map { CounterpartyId(it.counterpartyId) to (it.rawValue?.toIntOrNull() ?: 1) }).resolve(newTotal, payer)
        SplitMethod.EXACT -> proportional(newTotal, payer, shares.map { CounterpartyId(it.counterpartyId) to BigDecimal.valueOf(it.amountMinor) })
    }
    val ok = result as? SplitResolution.Ok ?: return
    ok.shares.forEachIndexed { i, (_, amount) -> dao.setShareAmount(shares[i].id, amount.minor) }
    dao.touch(split.id, now)
}

internal fun GroupWithMembers.toModel() = Group(
    id = GroupId(group.id),
    name = group.name,
    icon = group.icon,
    tone = tone(group.tone),
    defaultMethod = runCatching { SplitMethod.valueOf(group.defaultMethod) }.getOrDefault(SplitMethod.EQUAL),
    members = members.sortedBy { it.sortOrder }.map { CounterpartyId(it.counterpartyId) },
    archived = group.archivedAt != null,
)

// ================================================================ Groups

interface GroupRepository {
    fun observeAll(includeArchived: Boolean = false): Flow<List<Group>>
    fun observe(id: GroupId): Flow<Group?>
    fun spent(id: GroupId): Flow<Money>
    suspend fun save(group: Group): GroupId
    suspend fun setArchived(id: GroupId, archived: Boolean)
}

class DefaultGroupRepository @Inject constructor(
    private val dao: GroupDao,
    private val splitDao: SplitDao,
    private val settings: SettingsRepository,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) : GroupRepository {
    override fun observeAll(includeArchived: Boolean) = dao.observeAll(includeArchived).map { list -> list.map { it.toModel() } }
    override fun observe(id: GroupId) = dao.observe(id.value).map { it?.toModel() }
    override fun spent(id: GroupId) = combine(splitDao.observeGroupSpend(id.value), settings.settings) { v, s -> Money(v, s.baseCurrency) }

    override suspend fun save(group: Group): GroupId = tx {
        require(group.name.isNotBlank()) { "Group name is required" }
        val now = clock.millis()
        val existing = dao.get(group.id.value)?.group
        dao.upsert(
            SplitGroupEntity(
                group.id.value, group.name.trim(), group.icon, group.tone.name, group.defaultMethod.name,
                existing?.archivedAt, existing?.createdAt ?: now, now,
            ),
        )
        dao.clearMembers(group.id.value)
        dao.insertMembers(group.members.distinct().mapIndexed { i, m -> GroupMemberEntity(group.id.value, m.value, i) })
        group.id
    }

    override suspend fun setArchived(id: GroupId, archived: Boolean) {
        val now = clock.millis()
        dao.setArchived(id.value, if (archived) now else null, now)
    }
}

// ================================================================ Settle up

sealed interface SettleResult {
    data class Settled(val payment: TxnId?, val allocated: Money, val unallocated: Money) : SettleResult
    data object NothingOpen : SettleResult
    data object NeedsAccount : SettleResult
}

/**
 * Records money changing hands with a person and pays off their open shares oldest-first.
 * Positive balance (they owe you) → a SETTLEMENT IN on [account]; negative → a SETTLEMENT OUT.
 * [writeOff] instead clears what's open without any money moving ("forget it").
 */
class SettleUp @Inject constructor(
    private val splitDao: SplitDao,
    private val txnDao: TxnDao,
    private val settingsDao: SettingsDao,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) {
    suspend operator fun invoke(person: CounterpartyId, amount: Money, theyPay: Boolean, account: AccountId?, date: LocalDate): SettleResult =
        tx { pay(person, amount, theyPay, account, date) }

    private suspend fun pay(person: CounterpartyId, amount: Money, theyPay: Boolean, account: AccountId?, date: LocalDate): SettleResult {
        require(amount.isPositive) { "Amount must be positive" }
        val open = splitDao.openShares(person.value, theyOwe = theyPay)
        if (open.isEmpty()) return SettleResult.NothingOpen
        val accountId = account?.value ?: settingsDao.get()?.defaultAccountId ?: return SettleResult.NeedsAccount
        val now = clock.millis()
        val at = date.atTime(java.time.LocalTime.now(clock)).atZone(clock.zone).toInstant()
        val paymentId = UUID.randomUUID().toString()
        txnDao.insert(
            listOf(
                TxnEntity(
                    id = paymentId, type = TransactionType.SETTLEMENT.name,
                    direction = (if (theyPay) TransferDirection.IN else TransferDirection.OUT).name,
                    accountId = accountId, amountMinor = amount.minor, transferId = null, categoryId = null,
                    counterpartyId = person.value, note = null, occurredAt = at.toEpochMilli(), localDate = date.toString(),
                    source = TransactionSource.MANUAL.name, sourceRef = null, excludeFromReports = false, createdAt = now, updatedAt = now,
                ),
            ),
        )
        val allocated = allocate(open, amount.minor, paymentId, "PAYMENT", now)
        return SettleResult.Settled(TxnId(paymentId), Money(allocated, amount.currency), Money(amount.minor - allocated, amount.currency))
    }

    suspend fun writeOff(person: CounterpartyId, theyOwe: Boolean, currency: CurrencyUnit): SettleResult = tx {
        val open = splitDao.openShares(person.value, theyOwe = theyOwe)
        val total = open.sumOf { it.amountMinor }
        if (open.isNotEmpty()) allocate(open, total, null, "WRITE_OFF", clock.millis())
        if (open.isEmpty()) SettleResult.NothingOpen else SettleResult.Settled(null, Money(total, currency), Money.zero(currency))
    }

    private suspend fun allocate(open: List<com.notjedi.tally.core.database.entity.OpenShareRow>, amount: Long, txnId: String?, kind: String, now: Long): Long {
        var left = amount
        val rows = mutableListOf<AllocationEntity>()
        for (share in open) {
            if (left <= 0) break
            val take = minOf(left, share.amountMinor)
            rows += AllocationEntity(UUID.randomUUID().toString(), share.shareId, txnId, take, kind, now)
            left -= take
        }
        splitDao.insertAllocations(rows)
        return amount - left
    }
}

