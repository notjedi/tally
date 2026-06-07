package com.notjedi.tally.core.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Schema v1 migration baseline test.
 *
 * MigrationTestHelper requires a real instrumentation environment (real SQLite on device/emulator).
 * Under Robolectric on this stack (Room 2.8.4 + KSP, AGP 9.2.1, no emulator), the
 * InstrumentationRegistry is a stub that returns a null instrumentation, causing
 * MigrationTestHelper to fail at construction. This test is deferred to instrumented testing.
 *
 * Schema correctness is validated by:
 *  1. The exported schema JSON at core/schemas/com.notjedi.tally.core.db.TallyDatabase/1.json
 *  2. The in-memory DAO tests (TransactionDaoTest) that exercise the full schema on Robolectric.
 */
@Ignore("instrumented — MigrationTestHelper requires real instrumentation; schema verified via exported JSON + DAO tests")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        TallyDatabase::class.java,
    )

    @Test fun createV1() {
        helper.createDatabase("test.db", 1).close()
    }
}
