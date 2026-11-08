package com.notjedi.tally.core.data.repository

import com.notjedi.tally.core.data.mapper.toEntity
import com.notjedi.tally.core.data.mapper.toModel
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.AccountDao
import com.notjedi.tally.core.database.dao.SettingsDao
import com.notjedi.tally.core.model.ledger.Account
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountWithBalance
import com.notjedi.tally.core.model.money.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject

interface AccountRepository {
    fun observeAll(includeArchived: Boolean = false): Flow<List<AccountWithBalance>>
    suspend fun get(id: AccountId): Account?

    /** Insert or update. In Phase 1 the account's currency is forced to the base currency. */
    suspend fun save(account: Account): AccountId

    suspend fun setArchived(id: AccountId, archived: Boolean)

    /** Persists a drag-to-reorder result: [ids] in display order. */
    suspend fun reorder(ids: List<AccountId>)
}

class DefaultAccountRepository @Inject constructor(
    private val dao: AccountDao,
    private val settingsDao: SettingsDao,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) : AccountRepository {

    override fun observeAll(includeArchived: Boolean): Flow<List<AccountWithBalance>> =
        dao.observeWithBalances(includeArchived).map { rows ->
            rows.map { row ->
                val account = row.account.toModel()
                AccountWithBalance(account, Money(row.balanceMinor, account.currency))
            }
        }

    override suspend fun get(id: AccountId) = dao.byId(id.value)?.toModel()

    override suspend fun save(account: Account): AccountId = tx {
        require(account.name.isNotBlank()) { "Account name is required" }
        val now = clock.millis()
        val existing = dao.byId(account.id.value)
        val base = settingsDao.get()?.baseCurrency
        val forced = if (base != null && account.currency.code.value != base) {
            val unit = com.notjedi.tally.core.model.money.CurrencyUnit.of(base)
            account.copy(currency = unit, openingBalance = Money(account.openingBalance.minor, unit))
        } else {
            account
        }
        dao.upsert(forced.toEntity(existing?.createdAt ?: now, now, existing?.archivedAt))
        account.id
    }

    override suspend fun setArchived(id: AccountId, archived: Boolean) {
        val now = clock.millis()
        dao.setArchived(id.value, if (archived) now else null, now)
    }

    override suspend fun reorder(ids: List<AccountId>) = tx {
        val now = clock.millis()
        ids.forEachIndexed { i, id -> dao.setSortOrder(id.value, i, now) }
    }
}
