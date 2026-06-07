package com.notjedi.tally.di

import com.notjedi.tally.core.db.dao.AccountDao
import com.notjedi.tally.core.db.dao.BudgetCategoryDao
import com.notjedi.tally.core.db.dao.BudgetDao
import com.notjedi.tally.core.db.dao.CardDao
import com.notjedi.tally.core.db.dao.CategoryDao
import com.notjedi.tally.core.db.dao.TagDao
import com.notjedi.tally.core.db.dao.TransactionBudgetTagDao
import com.notjedi.tally.core.db.dao.TransactionDao
import com.notjedi.tally.core.db.dao.TransactionTagDao
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.repository.AccountRepositoryImpl
import com.notjedi.tally.core.repository.BudgetRepository
import com.notjedi.tally.core.repository.BudgetRepositoryImpl
import com.notjedi.tally.core.repository.CardRepository
import com.notjedi.tally.core.repository.CardRepositoryImpl
import com.notjedi.tally.core.repository.CategoryRepository
import com.notjedi.tally.core.repository.CategoryRepositoryImpl
import com.notjedi.tally.core.repository.TagRepository
import com.notjedi.tally.core.repository.TagRepositoryImpl
import com.notjedi.tally.core.repository.TransactionRepository
import com.notjedi.tally.core.repository.TransactionRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    fun provideAccountRepository(dao: AccountDao): AccountRepository =
        AccountRepositoryImpl(dao)

    @Provides
    fun provideCardRepository(dao: CardDao): CardRepository =
        CardRepositoryImpl(dao)

    @Provides
    fun provideCategoryRepository(dao: CategoryDao): CategoryRepository =
        CategoryRepositoryImpl(dao)

    @Provides
    fun provideTransactionRepository(
        txnDao: TransactionDao,
        accountDao: AccountDao,
        cardDao: CardDao,
    ): TransactionRepository = TransactionRepositoryImpl(txnDao, accountDao, cardDao)

    @Provides
    fun provideBudgetRepository(
        budgetDao: BudgetDao,
        budgetCategoryDao: BudgetCategoryDao,
        txnBudgetTagDao: TransactionBudgetTagDao,
    ): BudgetRepository = BudgetRepositoryImpl(budgetDao, budgetCategoryDao, txnBudgetTagDao)

    @Provides
    fun provideTagRepository(
        tagDao: TagDao,
        txnTagDao: TransactionTagDao,
    ): TagRepository = TagRepositoryImpl(tagDao, txnTagDao)
}
