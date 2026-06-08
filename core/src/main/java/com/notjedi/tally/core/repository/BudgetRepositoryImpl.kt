package com.notjedi.tally.core.repository

import com.notjedi.tally.core.db.dao.BudgetCategoryDao
import com.notjedi.tally.core.db.dao.BudgetDao
import com.notjedi.tally.core.db.dao.TransactionBudgetTagDao
import com.notjedi.tally.core.db.entity.BudgetCategoryEntity
import com.notjedi.tally.core.db.entity.BudgetEntity
import com.notjedi.tally.core.db.entity.TransactionBudgetTagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class BudgetRepositoryImpl(
    private val budgetDao: BudgetDao,
    private val budgetCategoryDao: BudgetCategoryDao,
    private val txnBudgetTagDao: TransactionBudgetTagDao,
) : BudgetRepository {
    override fun observeAll(): Flow<List<BudgetEntity>> = budgetDao.observeAll()

    override suspend fun upsert(budget: BudgetEntity): Long =
        if (budget.id == 0L) budgetDao.insert(budget)
        else { budgetDao.update(budget); budget.id }

    override suspend fun setCategories(budgetId: Long, categoryIds: List<Long>) {
        budgetCategoryDao.deleteAllForBudget(budgetId)
        categoryIds.forEach { catId ->
            budgetCategoryDao.upsert(BudgetCategoryEntity(budgetId = budgetId, categoryId = catId))
        }
    }

    override suspend fun categoryIdsFor(budgetId: Long): List<Long> =
        budgetCategoryDao.observeByBudget(budgetId).first().map { it.categoryId }

    override suspend fun tagTransaction(transactionId: Long, budgetId: Long, included: Boolean) {
        txnBudgetTagDao.upsert(TransactionBudgetTagEntity(transactionId = transactionId, budgetId = budgetId, included = included))
    }
}
