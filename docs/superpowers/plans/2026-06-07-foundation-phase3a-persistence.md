# Foundation Phase 3a — Persistence Core (`:core`) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Build the transaction store's persistence layer in `:core` — `Money`, `CurrencyFormatter`, domain enums, Room entities + `TypeConverter`s, DAOs, the `TallyDatabase`, and a schema-v1 migration test — all TDD'd.

**Architecture:** `:core` is an Android library (Room needs Android). Room `@Entity` data classes double as domain models (no mapper layer, per spec §6). IDs are `Long` `@PrimaryKey(autoGenerate=true)` (SQLite rowid). Money is a `@JvmInline value class Money(val minor: Long)` persisted as `INTEGER` via a converter. Enums persist as `TEXT`. DAOs expose `Flow` reads + `suspend` writes. No `:design`/`:app`/Compose dependency.

**Tech Stack:** Kotlin 2.2.10, Room 2.8.4 (KSP), Coroutines, JUnit4 + Truth + Robolectric (in-memory Room DAO tests) + Turbine (Flow) + `room-testing` (migration).

> **REALITY NOTES:**
> - Catalog already has `room-*`, `kotlinx-coroutines-*`, `truth`, `turbine`, `robolectric`, `ksp` plugin (Phase 1). Just wire them into `:core`.
> - Adding KSP to `:core` adds a Java-compile step → the **GraalVM-21 `jlink` issue** will hit. Apply `kotlin { jvmToolchain(17) }` to `core/build.gradle.kts` (same fix as `:app`/`:design`). Also `android.disallowKotlinSourceSets=false` is already set globally.
> - Config cache off (tracked separately) — leave it. Use `./gradlew` (wrapper 9.4.1).
> - Money columns store the `Long` minor units via a converter; **never** `Double`.
> - Idiomatic Kotlin: `@JvmInline value class`, enums with properties + exhaustive `when`, `data class` entities, `Flow` reads.
> - This phase is headless (no UI) — verify with `:core:testDebugUnitTest`.

---

## File Structure (`core/src/main/java/com/notjedi/tally/core/`)

| File | Responsibility |
|---|---|
| `model/Money.kt` | `@JvmInline value class Money` + arithmetic ops |
| `model/Enums.kt` | all domain enums + `AccountType.accountClass` |
| `model/CurrencyFormatter.kt` | format/parse `Money` from currency + locale |
| `db/Converters.kt` | Room `TypeConverter`s (Money↔Long, each enum↔String) |
| `db/entity/*.kt` | the 9 `@Entity` data classes |
| `db/dao/*.kt` | one DAO per aggregate |
| `db/TallyDatabase.kt` | `@Database(version=1)` + DAO accessors |
| test: `core/src/test/.../**` | unit + Robolectric DAO + migration tests |
| `core/schemas/` | exported Room schema JSON (committed) |

---

## Task 1: `:core` Room wiring

**Files:** `core/build.gradle.kts`

- [ ] **Step 1: Edit `core/build.gradle.kts`** — add KSP + Room + jvmToolchain + schema export + test deps
```kotlin
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.notjedi.tally.core"
    compileSdk { version = release(36) { minorApiLevel = 1 } }
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin { jvmToolchain(17) }
    testOptions { unitTests.isIncludeAndroidResources = true }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.room.testing)
    testImplementation(libs.androidx.junit)
}
```
- [ ] **Step 2:** `./gradlew :core:compileDebugKotlin` → success. **Step 3: Commit** `build(core): wire Room + KSP + test deps`

---

## Task 2: Money value class

**Files:** Create `model/Money.kt`; Test `model/MoneyTest.kt`

- [ ] **Step 1: Failing test**
```kotlin
package com.notjedi.tally.core.model
import com.google.common.truth.Truth.assertThat
import org.junit.Test
class MoneyTest {
    @Test fun addsAndSubtracts() {
        assertThat(Money(1000) + Money(234)).isEqualTo(Money(1234))
        assertThat(Money(1234) - Money(34)).isEqualTo(Money(1200))
    }
    @Test fun comparable() {
        assertThat(Money(100) < Money(200)).isTrue()
        assertThat(maxOf(Money(5), Money(9))).isEqualTo(Money(9))
    }
    @Test fun zero() { assertThat(Money.ZERO).isEqualTo(Money(0)) }
}
```
- [ ] **Step 2: Run → FAIL.** **Step 3: Implement**
```kotlin
package com.notjedi.tally.core.model

@JvmInline
value class Money(val minor: Long) : Comparable<Money> {
    operator fun plus(other: Money) = Money(minor + other.minor)
    operator fun minus(other: Money) = Money(minor - other.minor)
    operator fun unaryMinus() = Money(-minor)
    override fun compareTo(other: Money) = minor.compareTo(other.minor)
    companion object { val ZERO = Money(0) }
}
```
- [ ] **Step 4: Run → PASS. Step 5: Commit** `feat(core): add Money value class`

---

## Task 3: Domain enums

**Files:** Create `model/Enums.kt`; Test `model/EnumsTest.kt`

- [ ] **Step 1: Failing test**
```kotlin
package com.notjedi.tally.core.model
import com.google.common.truth.Truth.assertThat
import org.junit.Test
class EnumsTest {
    @Test fun creditCardIsLiabilityOthersAsset() {
        assertThat(AccountType.CREDIT_CARD.accountClass).isEqualTo(AccountClass.LIABILITY)
        assertThat(AccountType.BANK.accountClass).isEqualTo(AccountClass.ASSET)
        assertThat(AccountType.CASH.accountClass).isEqualTo(AccountClass.ASSET)
        assertThat(AccountType.WALLET.accountClass).isEqualTo(AccountClass.ASSET)
    }
    @Test fun contrastUnused() { assertThat(BudgetSide.entries).hasSize(2) }
}
```
- [ ] **Step 2: Run → FAIL.** **Step 3: Implement**
```kotlin
package com.notjedi.tally.core.model

enum class AccountClass { ASSET, LIABILITY }
enum class AccountType(val accountClass: AccountClass) {
    BANK(AccountClass.ASSET),
    CREDIT_CARD(AccountClass.LIABILITY),
    CASH(AccountClass.ASSET),
    WALLET(AccountClass.ASSET),
}
enum class TxnType { EXPENSE, INCOME, TRANSFER }
enum class CardNetwork { VISA, MASTERCARD, RUPAY, AMEX, OTHER }
enum class CategoryKind { EXPENSE, INCOME }
enum class BudgetKind { SPENDING, SAVINGS }
enum class BudgetScope { ALL, CATEGORIES, MANUAL }
enum class BudgetSide { EXPENSE, INCOME }
enum class BudgetPeriod { MONTHLY, ROLLING, CUSTOM }
enum class TxnSource { MANUAL, SMS, RCS, PDF, UPI_IMPORT }
```
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add domain enums`

---

## Task 4: CurrencyFormatter

**Files:** Create `model/CurrencyFormatter.kt`; Test `model/CurrencyFormatterTest.kt`

- [ ] **Step 1: Failing test** (use `@RunWith(RobolectricTestRunner::class)` if `java.util.Currency`/`Locale` need it; usually plain JVM is fine)
```kotlin
package com.notjedi.tally.core.model
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test
class CurrencyFormatterTest {
    @Test fun formatsInrWithTwoDecimalsAndSymbol() {
        val f = CurrencyFormatter("INR", Locale("en", "IN"))
        assertThat(f.format(Money(123456))).isEqualTo("₹1,23,456.00".or("₹1,234.56")) // see note
    }
    @Test fun jpyHasNoDecimals() {
        val f = CurrencyFormatter("JPY", Locale.JAPAN)
        assertThat(f.format(Money(1200))).contains("1,200")
        assertThat(f.format(Money(1200))).doesNotContain(".")
    }
    @Test fun roundTripParse() {
        val f = CurrencyFormatter("USD", Locale.US)
        assertThat(f.parseToMinor("12.34")).isEqualTo(1234L)
    }
}
```
> Note: assert the *minor→major* math + symbol + fraction-digit count, not exact grouping (grouping is locale-specific). Prefer asserting `f.format(Money(1234))` contains the symbol and the right number of decimals. Adjust the test to robust assertions.
- [ ] **Step 2: Run → FAIL.** **Step 3: Implement** using `java.util.Currency` for fraction digits + symbol, `NumberFormat` for grouping
```kotlin
package com.notjedi.tally.core.model

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

class CurrencyFormatter(currencyCode: String, private val locale: Locale) {
    private val currency: Currency = Currency.getInstance(currencyCode)
    private val fractionDigits: Int = currency.defaultFractionDigits.coerceAtLeast(0)
    private val factor: Long = 10.0.pow(fractionDigits).toLong()

    val symbol: String get() = currency.getSymbol(locale)

    fun format(money: Money): String {
        val nf = NumberFormat.getCurrencyInstance(locale).apply {
            currency = this@CurrencyFormatter.currency
            minimumFractionDigits = fractionDigits
            maximumFractionDigits = fractionDigits
        }
        return nf.format(money.minor.toDouble() / factor)
    }

    /** Parses user input (major units) into minor units. */
    fun parseToMinor(input: String): Long {
        val major = input.trim().toDoubleOrNull() ?: 0.0
        return (major * factor).roundToLong()
    }
}
```
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add CurrencyFormatter`

---

## Task 5: Room TypeConverters

**Files:** Create `db/Converters.kt`; Test `db/ConvertersTest.kt`

- [ ] **Step 1: Failing test** — round-trip Money + each enum.
```kotlin
// e.g. assertThat(c.toMoney(c.fromMoney(Money(99)))).isEqualTo(Money(99))
//      assertThat(c.toTxnType(c.fromTxnType(TxnType.TRANSFER))).isEqualTo(TxnType.TRANSFER)
```
- [ ] **Step 2: FAIL → Step 3: Implement** — one `@TypeConverter` pair per type. Money↔Long; each enum↔String via `name`/`valueOf`.
```kotlin
package com.notjedi.tally.core.db

import androidx.room.TypeConverter
import com.notjedi.tally.core.model.*

class Converters {
    @TypeConverter fun fromMoney(m: Money): Long = m.minor
    @TypeConverter fun toMoney(v: Long): Money = Money(v)
    @TypeConverter fun fromAccountType(e: AccountType): String = e.name
    @TypeConverter fun toAccountType(s: String): AccountType = AccountType.valueOf(s)
    // ...repeat for TxnType, CardNetwork, CategoryKind, BudgetKind, BudgetScope, BudgetSide, BudgetPeriod, TxnSource
}
```
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add Room TypeConverters`

---

## Task 6: Entities

**Files:** Create `db/entity/{Account,Card,Category,Transaction,Budget,BudgetCategory,TransactionBudgetTag,Tag,TransactionTag}Entity.kt`

> No standalone unit test (covered by DAO tests in Task 7). Step = "create + compile".

- [ ] **Step 1: Write all 9 entities** (exact shapes from spec §5; `color` = ARGB `Int`, `icon` = `String?` key, timestamps = epoch-millis `Long`). Foreign keys: txn/card → account use `ForeignKey.RESTRICT` (we soft-delete via `archived`); join tables `CASCADE`.

```kotlin
// AccountEntity.kt
@Entity(tableName = "account")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    val openingBalanceMinor: Money,
    val icon: String? = null,
    val color: Int = 0,
    val archived: Boolean = false,
    val creditLimitMinor: Money? = null,
    val statementDay: Int? = null,
    val dueDay: Int? = null,
    val last4: String? = null,
    val network: CardNetwork? = null,
    val issuerBank: String? = null,
)

// CardEntity.kt  (debit cards only; accountId must be a BANK account — enforced in repo/Phase 3b)
@Entity(
    tableName = "card",
    foreignKeys = [ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("accountId")],
)
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val last4: String,
    val network: CardNetwork,
    val label: String? = null,
)

// CategoryEntity.kt  (self-referential parent, 2 levels — enforced in repo)
@Entity(
    tableName = "category",
    foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["parentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("parentId")],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val parentId: Long? = null,
    val name: String,
    val kind: CategoryKind,
    val icon: String? = null,
    val color: Int = 0,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

// TransactionEntity.kt
@Entity(
    tableName = "txn",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(AccountEntity::class, ["id"], ["toAccountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CardEntity::class, ["id"], ["cardId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("timestamp"), Index("accountId"), Index("categoryId")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TxnType,
    val amountMinor: Money,
    val accountId: Long,
    val toAccountId: Long? = null,
    val cardId: Long? = null,
    val categoryId: Long? = null,
    val timestamp: Long,
    val merchant: String? = null,
    val note: String? = null,
    val source: TxnSource = TxnSource.MANUAL,
    val externalRef: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

// BudgetEntity.kt
@Entity(tableName = "budget")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: BudgetKind,
    val scope: BudgetScope,
    val side: BudgetSide = BudgetSide.EXPENSE,
    val amountMinor: Money,
    val period: BudgetPeriod,
    val rollingMonths: Int? = null,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val archived: Boolean = false,
)

// BudgetCategoryEntity.kt  (join, scope=CATEGORIES)
@Entity(
    tableName = "budget_category",
    primaryKeys = ["budgetId", "categoryId"],
    foreignKeys = [
        ForeignKey(BudgetEntity::class, ["id"], ["budgetId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("categoryId")],
)
data class BudgetCategoryEntity(val budgetId: Long, val categoryId: Long)

// TransactionBudgetTagEntity.kt  (join, scope=MANUAL + overrides)
@Entity(
    tableName = "txn_budget_tag",
    primaryKeys = ["transactionId", "budgetId"],
    foreignKeys = [
        ForeignKey(TransactionEntity::class, ["id"], ["transactionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(BudgetEntity::class, ["id"], ["budgetId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("budgetId")],
)
data class TransactionBudgetTagEntity(
    val transactionId: Long,
    val budgetId: Long,
    val included: Boolean,
)

// TagEntity.kt
@Entity(tableName = "tag")
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int = 0,
)

// TransactionTagEntity.kt  (join)
@Entity(
    tableName = "txn_tag",
    primaryKeys = ["transactionId", "tagId"],
    foreignKeys = [
        ForeignKey(TransactionEntity::class, ["id"], ["transactionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TagEntity::class, ["id"], ["tagId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tagId")],
)
data class TransactionTagEntity(val transactionId: Long, val tagId: Long)
```
Add the needed imports (`androidx.room.*`, `com.notjedi.tally.core.model.*`).
- [ ] **Step 2:** `./gradlew :core:compileDebugKotlin` → success. **Step 3: Commit** `feat(core): add Room entities`

---

## Task 7: DAOs + database

**Files:** Create `db/dao/*.kt`, `db/TallyDatabase.kt`; Test `db/TransactionDaoTest.kt` (+ a smoke test per other DAO)

- [ ] **Step 1: Failing DAO test** (Robolectric + in-memory Room + Turbine)
```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionDaoTest {
    private lateinit var db: TallyDatabase
    private lateinit var accounts: AccountDao
    private lateinit var txns: TransactionDao

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), TallyDatabase::class.java
        ).build()
        accounts = db.accountDao(); txns = db.transactionDao()
    }
    @After fun tearDown() = db.close()

    @Test fun insertAndObserveByDateRange() = runTest {
        val acc = accounts.insert(AccountEntity(name="HDFC", type=AccountType.BANK, openingBalanceMinor=Money.ZERO))
        txns.insert(TransactionEntity(type=TxnType.EXPENSE, amountMinor=Money(420), accountId=acc,
            timestamp=1000, createdAt=0, updatedAt=0))
        txns.observeBetween(0, 2000).test {
            assertThat(awaitItem()).hasSize(1)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
```
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement DAOs.** `TransactionDao` (full), and the same CRUD+observe pattern for the others:
```kotlin
@Dao
interface TransactionDao {
    @Insert suspend fun insert(txn: TransactionEntity): Long
    @Update suspend fun update(txn: TransactionEntity)
    @Delete suspend fun delete(txn: TransactionEntity)
    @Query("SELECT * FROM txn WHERE id = :id") suspend fun byId(id: Long): TransactionEntity?
    @Query("SELECT * FROM txn ORDER BY timestamp DESC") fun observeAll(): Flow<List<TransactionEntity>>
    @Query("SELECT * FROM txn WHERE timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
    fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>>
    @Query("SELECT * FROM txn WHERE accountId = :accountId ORDER BY timestamp DESC")
    fun observeByAccount(accountId: Long): Flow<List<TransactionEntity>>
}
```
Other DAOs (create each file): `AccountDao`, `CardDao`, `CategoryDao`, `BudgetDao`, `TagDao`, plus join DAOs (`BudgetCategoryDao`, `TransactionBudgetTagDao`, `TransactionTagDao`). Each: `@Insert`(returns Long for autoGen) / `@Update` / `@Delete` / `byId` / `observeAll` (+ aggregate-specific observers, e.g. `CategoryDao.observeChildren(parentId)`, `CardDao.observeByAccount(accountId)`, join DAOs: `@Insert`, `@Delete`, and observe-by-foreign-key). Use `@Upsert` for join rows where natural.
- [ ] **Step 4: Implement `TallyDatabase`**
```kotlin
@Database(
    entities = [
        AccountEntity::class, CardEntity::class, CategoryEntity::class, TransactionEntity::class,
        BudgetEntity::class, BudgetCategoryEntity::class, TransactionBudgetTagEntity::class,
        TagEntity::class, TransactionTagEntity::class,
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
```
- [ ] **Step 5: Run DAO tests → PASS.** Schema JSON appears under `core/schemas/...1.json`.
- [ ] **Step 6: Commit** `feat(core): add DAOs + TallyDatabase (schema v1)` (include `core/schemas/`).

---

## Task 8: Migration test harness (schema v1 baseline)

**Files:** Test `core/src/androidTest`? No — keep on JVM: `db/MigrationTest.kt` (Robolectric) using `MigrationTestHelper`; ensure `core/schemas` committed.

- [ ] **Step 1: Implement a baseline migration test** that opens schema v1 via `MigrationTestHelper` and asserts it creates cleanly. (No migrations yet — this guards future ones.)
```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(), TallyDatabase::class.java,
    )
    @Test fun createV1() {
        helper.createDatabase("test.db", 1).close()
    }
}
```
> If `MigrationTestHelper` can't run under Robolectric on this stack, mark the migration test `@Ignore("instrumented")` with a note and rely on `room-testing` schema export only — report as DONE_WITH_CONCERNS. Do not block the phase.
- [ ] **Step 2: Run → PASS** (or ignored-with-note). **Step 3: Commit** `test(core): add schema-v1 migration baseline test`

---

## Task 9: Full verification

- [ ] **Step 1:** `./gradlew :core:testDebugUnitTest` → all model + DAO + migration tests PASS.
- [ ] **Step 2:** `./gradlew build` (no clean, faster) → BUILD SUCCESSFUL. (Avoid one giant silent task; if you want clean, run `:core:assembleDebug` + `:core:testDebugUnitTest` separately.)
- [ ] **Step 3: Commit** `build: verify Phase 3a persistence green` (allow-empty).

---

## Done when

- `Money`, `CurrencyFormatter`, enums, converters unit-tested green.
- 9 entities + 9 DAOs + `TallyDatabase` (schema v1 exported to `core/schemas/`), DAO tests green via in-memory Room.
- Migration baseline test green (or explicitly deferred with a note).
- `:core:testDebugUnitTest` green. Ready for Phase 3b (repositories + validation + seeder + settings).
