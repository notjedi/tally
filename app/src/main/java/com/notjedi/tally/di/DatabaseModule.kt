package com.notjedi.tally.di

import android.content.Context
import androidx.room.Room
import com.notjedi.tally.core.db.TallyDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TallyDatabase =
        Room.databaseBuilder(context, TallyDatabase::class.java, "tally.db").build()

    @Provides
    fun provideAccountDao(db: TallyDatabase) = db.accountDao()

    @Provides
    fun provideCardDao(db: TallyDatabase) = db.cardDao()

    @Provides
    fun provideCategoryDao(db: TallyDatabase) = db.categoryDao()

    @Provides
    fun provideTransactionDao(db: TallyDatabase) = db.transactionDao()

    @Provides
    fun provideBudgetDao(db: TallyDatabase) = db.budgetDao()

    @Provides
    fun provideBudgetCategoryDao(db: TallyDatabase) = db.budgetCategoryDao()

    @Provides
    fun provideTransactionBudgetTagDao(db: TallyDatabase) = db.transactionBudgetTagDao()

    @Provides
    fun provideTagDao(db: TallyDatabase) = db.tagDao()

    @Provides
    fun provideTransactionTagDao(db: TallyDatabase) = db.transactionTagDao()
}
