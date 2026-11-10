package com.notjedi.tally.core.database.di

import android.content.Context
import com.notjedi.tally.core.database.TallyDatabase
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
    fun database(@ApplicationContext context: Context): TallyDatabase = TallyDatabase.build(context)

    @Provides fun settingsDao(db: TallyDatabase) = db.settingsDao()
    @Provides fun accountDao(db: TallyDatabase) = db.accountDao()
    @Provides fun categoryDao(db: TallyDatabase) = db.categoryDao()
    @Provides fun counterpartyDao(db: TallyDatabase) = db.counterpartyDao()
    @Provides fun txnDao(db: TallyDatabase) = db.txnDao()
    @Provides fun splitDao(db: TallyDatabase) = db.splitDao()
    @Provides fun groupDao(db: TallyDatabase) = db.groupDao()
    @Provides fun attributionDao(db: TallyDatabase) = db.attributionDao()
}
