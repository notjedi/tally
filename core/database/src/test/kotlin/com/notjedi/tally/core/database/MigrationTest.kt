package com.notjedi.tally.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), TallyDatabase::class.java)

    @Test
    fun `v1 data survives the move to v2 and totals are unchanged`() {
        helper.createDatabase("migrate.db", 1).use { db ->
            db.execSQL("INSERT INTO account VALUES ('a','HDFC','BANK','INR',100000,NULL,NULL,'Sky',0,1,NULL,0,0)")
            db.execSQL("INSERT INTO category VALUES ('c','Food','EXPENSE','food','Sun',NULL,1,0,NULL,0,0)")
            db.execSQL(
                "INSERT INTO txn (id,type,direction,account_id,amount_minor,transfer_id,category_id,counterparty_id,note,occurred_at,local_date,source,source_ref,exclude_from_reports,created_at,updated_at) " +
                    "VALUES ('t','EXPENSE',NULL,'a',38400,NULL,'c',NULL,'dinner',0,'2026-11-24','MANUAL',NULL,0,0,0)",
            )
        }
        // Room validates every table and view against schema 2 here.
        helper.runMigrationsAndValidate("migrate.db", 2, true).use { db ->
            db.query("SELECT effective_minor, fronted_minor FROM txn_effective WHERE id = 't'").use {
                it.moveToFirst()
                assertEquals(38400L, it.getLong(0))
                assertEquals(0L, it.getLong(1))
            }
            db.query("SELECT balance_minor FROM account_balance WHERE account_id = 'a'").use {
                it.moveToFirst()
                assertEquals(100000L - 38400L, it.getLong(0))
            }
        }
    }
}
