package com.notjedi.tally.core.repository

import com.notjedi.tally.core.db.dao.AccountDao
import com.notjedi.tally.core.db.dao.CardDao
import com.notjedi.tally.core.db.dao.TransactionDao
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.TransactionValidator
import com.notjedi.tally.core.domain.ValidationError
import kotlinx.coroutines.flow.Flow

class TransactionRepositoryImpl(
    private val txnDao: TransactionDao,
    private val accountDao: AccountDao,
    private val cardDao: CardDao,
) : TransactionRepository {
    override fun observeAll(): Flow<List<TransactionEntity>> = txnDao.observeAll()
    override fun observeByAccount(accountId: Long): Flow<List<TransactionEntity>> = txnDao.observeByAccount(accountId)
    override fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>> = txnDao.observeBetween(start, end)
    override suspend fun delete(txn: TransactionEntity) = txnDao.delete(txn)

    override suspend fun save(txn: TransactionEntity): SaveResult {
        val account = accountDao.byId(txn.accountId)
            ?: return SaveResult.Invalid(listOf(ValidationError.UnknownAccount))
        val card = txn.cardId?.let { cardDao.byId(it) }
        val errors = TransactionValidator.validate(txn, account, card)
        if (errors.isNotEmpty()) return SaveResult.Invalid(errors)
        val id = if (txn.id == 0L) txnDao.insert(txn) else { txnDao.update(txn); txn.id }
        return SaveResult.Ok(id)
    }
}
