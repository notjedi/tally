package com.notjedi.tally.core.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.notjedi.tally.core.db.dao.AccountDao
import com.notjedi.tally.core.db.dao.BudgetCategoryDao
import com.notjedi.tally.core.db.dao.BudgetDao
import com.notjedi.tally.core.db.dao.CardDao
import com.notjedi.tally.core.db.dao.CategoryDao
import com.notjedi.tally.core.db.dao.TagDao
import com.notjedi.tally.core.db.dao.TransactionBudgetTagDao
import com.notjedi.tally.core.db.dao.TransactionDao
import com.notjedi.tally.core.db.dao.TransactionTagDao
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.BudgetCategoryEntity
import com.notjedi.tally.core.db.entity.BudgetEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.db.entity.TagEntity
import com.notjedi.tally.core.db.entity.TransactionBudgetTagEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.db.entity.TransactionTagEntity

@Database(
    entities = [
        AccountEntity::class,
        CardEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        BudgetCategoryEntity::class,
        TransactionBudgetTagEntity::class,
        TagEntity::class,
        TransactionTagEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class TallyDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun cardDao(): CardDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun budgetCategoryDao(): BudgetCategoryDao
    abstract fun transactionBudgetTagDao(): TransactionBudgetTagDao
    abstract fun tagDao(): TagDao
    abstract fun transactionTagDao(): TransactionTagDao
}
