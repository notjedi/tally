package com.notjedi.tally.core.repository

import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.BudgetEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.db.entity.TagEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun observeAll(): Flow<List<AccountEntity>>
    fun observe(id: Long): Flow<AccountEntity?>
    suspend fun upsert(account: AccountEntity): Long
    suspend fun setArchived(id: Long, archived: Boolean)
}

interface CardRepository {
    fun observeByAccount(accountId: Long): Flow<List<CardEntity>>
    suspend fun add(card: CardEntity, account: AccountEntity): SaveResult   // must be a BANK account
    suspend fun delete(card: CardEntity)
}

interface CategoryRepository {
    fun observeTopLevel(): Flow<List<CategoryEntity>>
    fun observeChildren(parentId: Long): Flow<List<CategoryEntity>>
    suspend fun upsert(category: CategoryEntity): SaveResult                // enforce 2-level
    suspend fun setArchived(id: Long, archived: Boolean)
    suspend fun count(): Int
}

interface TransactionRepository {
    fun observeAll(): Flow<List<TransactionEntity>>
    fun observeByAccount(accountId: Long): Flow<List<TransactionEntity>>
    fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>>
    suspend fun save(txn: TransactionEntity): SaveResult                    // validated
    suspend fun delete(txn: TransactionEntity)
}

interface BudgetRepository {
    fun observeAll(): Flow<List<BudgetEntity>>
    suspend fun upsert(budget: BudgetEntity): Long
    suspend fun setCategories(budgetId: Long, categoryIds: List<Long>)
    suspend fun categoryIdsFor(budgetId: Long): List<Long>
    suspend fun tagTransaction(transactionId: Long, budgetId: Long, included: Boolean)
}

interface TagRepository {
    fun observeAll(): Flow<List<TagEntity>>
    suspend fun upsert(tag: TagEntity): Long
    suspend fun setTransactionTags(transactionId: Long, tagIds: List<Long>)
}
