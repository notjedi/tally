package com.notjedi.tally.core.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.notjedi.tally.core.database.dao.AccountDao
import com.notjedi.tally.core.database.dao.AttributionDao
import com.notjedi.tally.core.database.dao.CategoryDao
import com.notjedi.tally.core.database.dao.CounterpartyDao
import com.notjedi.tally.core.database.dao.GroupDao
import com.notjedi.tally.core.database.dao.SplitDao
import com.notjedi.tally.core.database.dao.SettingsDao
import com.notjedi.tally.core.database.dao.TxnDao
import com.notjedi.tally.core.database.entity.AccountBalanceView
import com.notjedi.tally.core.database.entity.AllocationEntity
import com.notjedi.tally.core.database.entity.GroupMemberEntity
import com.notjedi.tally.core.database.entity.MyDebtView
import com.notjedi.tally.core.database.entity.ShareOutstandingView
import com.notjedi.tally.core.database.entity.SplitEntity
import com.notjedi.tally.core.database.entity.SplitGroupEntity
import com.notjedi.tally.core.database.entity.SplitShareEntity
import com.notjedi.tally.core.database.entity.TxnEffectiveView
import com.notjedi.tally.core.database.entity.AccountEntity
import com.notjedi.tally.core.database.entity.CategoryEntity
import com.notjedi.tally.core.database.entity.CounterpartyAliasEntity
import com.notjedi.tally.core.database.entity.CounterpartyEntity
import com.notjedi.tally.core.database.entity.CounterpartyFts
import com.notjedi.tally.core.database.entity.SettingsEntity
import com.notjedi.tally.core.database.entity.TxnEntity
import com.notjedi.tally.core.database.entity.TxnFts

@Database(
    entities = [
        SettingsEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        CounterpartyEntity::class,
        CounterpartyAliasEntity::class,
        TxnEntity::class,
        TxnFts::class,
        CounterpartyFts::class,
        SplitGroupEntity::class,
        GroupMemberEntity::class,
        SplitEntity::class,
        SplitShareEntity::class,
        AllocationEntity::class,
    ],
    views = [AccountBalanceView::class, TxnEffectiveView::class, ShareOutstandingView::class, MyDebtView::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class TallyDatabase : RoomDatabase() {
    abstract fun settingsDao(): SettingsDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun counterpartyDao(): CounterpartyDao
    abstract fun txnDao(): TxnDao
    abstract fun splitDao(): SplitDao
    abstract fun groupDao(): GroupDao
    abstract fun attributionDao(): AttributionDao

    companion object {
        const val NAME = "tally.db"

        /**
         * The only way to build the database, so the app and tests behave the same.
         * Pre-release: from v3 on there are no hand-written migrations; an upgrade without one clears the data.
         */
        fun build(context: Context, inMemory: Boolean = false): TallyDatabase {
            val builder = if (inMemory) {
                Room.inMemoryDatabaseBuilder(context, TallyDatabase::class.java).allowMainThreadQueries()
            } else {
                Room.databaseBuilder(context, TallyDatabase::class.java, NAME)
            }
            return builder
                .addCallback(
                    object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            db.execSQL("PRAGMA foreign_keys = ON")
                        }
                    },
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}

/** Runs a block in one database transaction. Injected so repositories don't depend on Room APIs directly. */
class DatabaseTransactionRunner @javax.inject.Inject constructor(private val db: TallyDatabase) {
    suspend operator fun <T> invoke(block: suspend () -> T): T = db.withTransaction { block() }
}
