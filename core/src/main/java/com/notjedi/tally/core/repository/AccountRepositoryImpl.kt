package com.notjedi.tally.core.repository

import com.notjedi.tally.core.db.dao.AccountDao
import com.notjedi.tally.core.db.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

class AccountRepositoryImpl(private val dao: AccountDao) : AccountRepository {
    override fun observeAll(): Flow<List<AccountEntity>> = dao.observeAll()
    override fun observe(id: Long): Flow<AccountEntity?> = dao.observe(id)

    override suspend fun upsert(account: AccountEntity): Long =
        if (account.id == 0L) dao.insert(account)
        else { dao.update(account); account.id }

    override suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived)
}
