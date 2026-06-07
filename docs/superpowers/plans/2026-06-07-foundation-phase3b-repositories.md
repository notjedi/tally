# Foundation Phase 3b — Repositories + Domain Logic (`:core`) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Make the transaction store usable: validation rules, repository interfaces + impls (Flow reads, validated `suspend` writes) over the Phase-3a DAOs, `CategorySeeder`, and a DataStore-backed `SettingsRepository`.

**Architecture:** Plain Kotlin in `:core` — **no Hilt** (repos take their DAO via constructor; Hilt bindings come in `:app`, Phase 4) and **no UI/`:design`** dependency (theme prefs persist as primitive strings/ints; `:app` maps them to `:design` `ThemeOptions`). Validation is pure functions returning a `List<ValidationError>`; validated writes return a sealed `SaveResult`. Reads are `Flow`.

**Tech Stack:** Kotlin 2.2.10, Room (DAOs from 3a), Coroutines/Flow, DataStore Preferences, JUnit4 + Truth + Robolectric (in-memory Room) + Turbine + coroutines-test.

> **REALITY NOTES:**
> - `:core` is wired for Room + KSP + Robolectric + Turbine + `jvmToolchain(17)` (Phase 3a). Add only `datastore-preferences` (Task 8).
> - **Build-watchdog rule:** put `--console=plain` on every `./gradlew` call; run small per-task `:core:testDebugUnitTest`; never a whole-project `clean build`.
> - Idiomatic Kotlin: sealed `ValidationError`/`SaveResult` + exhaustive `when`, `data class`, extension fns, `Flow`, no exceptions for control flow.
> - Repos are constructor-injected (no framework). Tests build an in-memory `TallyDatabase` and pass real DAOs.

---

## File Structure (`core/src/main/java/com/notjedi/tally/core/`)

| File | Responsibility |
|---|---|
| `domain/ValidationError.kt` | sealed errors + `SaveResult` |
| `domain/TransactionValidator.kt` | pure transaction validation |
| `repository/*.kt` | one interface + `*Impl` per aggregate |
| `domain/CategorySeeder.kt` | seed default taxonomy (idempotent) |
| `settings/Settings.kt`, `settings/SettingsRepository.kt` | DataStore prefs |
| test: `core/src/test/.../**` | unit + Robolectric repo tests |

---

## Task 1: Validation + SaveResult

**Files:** Create `domain/ValidationError.kt`, `domain/TransactionValidator.kt`; Test `domain/TransactionValidatorTest.kt`

- [ ] **Step 1: Failing tests** (cover every rule from spec §6)
```kotlin
package com.notjedi.tally.core.domain
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.*
import com.notjedi.tally.core.model.*
import org.junit.Test

class TransactionValidatorTest {
    private val bank = AccountEntity(id=1, name="HDFC", type=AccountType.BANK, openingBalanceMinor=Money.ZERO)
    private val bank2 = AccountEntity(id=2, name="Axis", type=AccountType.BANK, openingBalanceMinor=Money.ZERO)
    private val card = CardEntity(id=5, accountId=1, last4="1234", network=CardNetwork.VISA)

    private fun expense(amount: Long = 100, categoryId: Long? = 9, cardId: Long? = null, to: Long? = null) =
        TransactionEntity(type=TxnType.EXPENSE, amountMinor=Money(amount), accountId=1, toAccountId=to,
            cardId=cardId, categoryId=categoryId, timestamp=0, createdAt=0, updatedAt=0)

    @Test fun validExpenseHasNoErrors() {
        assertThat(TransactionValidator.validate(expense(), bank, null)).isEmpty()
    }
    @Test fun amountMustBePositive() {
        assertThat(TransactionValidator.validate(expense(amount=0), bank, null))
            .contains(ValidationError.NonPositiveAmount)
    }
    @Test fun expenseMustNotHaveToAccount() {
        assertThat(TransactionValidator.validate(expense(to=2), bank, null))
            .contains(ValidationError.UnexpectedToAccount)
    }
    @Test fun transferNeedsDistinctToAccountAndNoCategory() {
        val xferSame = TransactionEntity(type=TxnType.TRANSFER, amountMinor=Money(100), accountId=1,
            toAccountId=1, categoryId=null, timestamp=0, createdAt=0, updatedAt=0)
        assertThat(TransactionValidator.validate(xferSame, bank, null)).contains(ValidationError.TransferToSameAccount)

        val xferWithCat = xferSame.copy(toAccountId=2, categoryId=9)
        assertThat(TransactionValidator.validate(xferWithCat, bank, null)).contains(ValidationError.TransferHasCategory)
    }
    @Test fun cardMustBelongToTransactionAccount() {
        val mismatch = expense(cardId=5).copy(accountId=2) // card 5 belongs to account 1, txn on 2
        val errs = TransactionValidator.validate(mismatch, bank2, card)
        assertThat(errs).contains(ValidationError.CardAccountMismatch)
    }
}
```
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement**
```kotlin
// ValidationError.kt
package com.notjedi.tally.core.domain

sealed interface ValidationError {
    data object NonPositiveAmount : ValidationError
    data object UnexpectedToAccount : ValidationError       // expense/income with a toAccount
    data object TransferMissingToAccount : ValidationError
    data object TransferToSameAccount : ValidationError
    data object TransferHasCategory : ValidationError
    data object CardAccountMismatch : ValidationError       // card.accountId != txn.accountId
}

sealed interface SaveResult {
    data class Ok(val id: Long) : SaveResult
    data class Invalid(val errors: List<ValidationError>) : SaveResult
}
```
```kotlin
// TransactionValidator.kt
package com.notjedi.tally.core.domain

import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.TxnType

object TransactionValidator {
    /** [sourceAccount] = the txn's accountId row; [card] = the txn's cardId row (or null). */
    fun validate(txn: TransactionEntity, sourceAccount: AccountEntity, card: CardEntity?): List<ValidationError> =
        buildList {
            if (txn.amountMinor.minor <= 0) add(ValidationError.NonPositiveAmount)
            when (txn.type) {
                TxnType.TRANSFER -> {
                    when (txn.toAccountId) {
                        null -> add(ValidationError.TransferMissingToAccount)
                        txn.accountId -> add(ValidationError.TransferToSameAccount)
                    }
                    if (txn.categoryId != null) add(ValidationError.TransferHasCategory)
                }
                TxnType.EXPENSE, TxnType.INCOME -> {
                    if (txn.toAccountId != null) add(ValidationError.UnexpectedToAccount)
                }
            }
            if (card != null && card.accountId != txn.accountId) add(ValidationError.CardAccountMismatch)
        }
}
```
- [ ] **Step 4: Run → PASS. Step 5: Commit** `feat(core): add transaction validation + SaveResult`

---

## Task 2: Repository interfaces

**Files:** Create `repository/Repositories.kt` (or one file per repo)

- [ ] **Step 1: Define interfaces** (reads = `Flow`, writes = `suspend`; validated writes return `SaveResult`). No test (interfaces).
```kotlin
package com.notjedi.tally.core.repository

import com.notjedi.tally.core.db.entity.*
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
    suspend fun tagTransaction(transactionId: Long, budgetId: Long, included: Boolean)
}
interface TagRepository {
    fun observeAll(): Flow<List<TagEntity>>
    suspend fun upsert(tag: TagEntity): Long
    suspend fun setTransactionTags(transactionId: Long, tagIds: List<Long>)
}
```
- [ ] **Step 2: Compile.** **Step 3: Commit** `feat(core): add repository interfaces`

---

## Task 3: Account + Card repositories

**Files:** Create `repository/AccountRepositoryImpl.kt`, `repository/CardRepositoryImpl.kt`; Test `repository/AccountCardRepositoryTest.kt`

- [ ] **Step 1: Failing test** (in-memory Room + Turbine): upsert account observable; `CardRepository.add` returns `Invalid(WrongAccountType)` when account isn't BANK, `Ok` when BANK.
> Add a `ValidationError.CardRequiresBankAccount` to `ValidationError.kt` for this (Step 3).
- [ ] **Step 2: FAIL → Step 3: Implement.** `AccountRepositoryImpl(dao: AccountDao)` — `observeAll/observe` delegate; `upsert` insert-or-update (use `@Upsert` in DAO or check id==0). `CardRepositoryImpl(dao: CardDao)` — `add(card, account)`: if `account.type != BANK` → `Invalid([CardRequiresBankAccount])`; else `Ok(dao.insert(card))`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add Account + Card repositories`

---

## Task 4: Category repository (2-level)

**Files:** Create `repository/CategoryRepositoryImpl.kt`; Test `repository/CategoryRepositoryTest.kt`

- [ ] **Step 1: Failing test** — `upsert` of a child whose parent is itself a child → `Invalid([CategoryTooDeep])`; top-level + one-level child → `Ok`.
> Add `ValidationError.CategoryTooDeep`.
- [ ] **Step 2: FAIL → Step 3: Implement** — `CategoryRepositoryImpl(dao)`: on upsert, if `parentId != null`, load the parent; if `parent.parentId != null` → `Invalid([CategoryTooDeep])`; else upsert. `observeTopLevel` = `parentId IS NULL`; `observeChildren(parentId)`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add Category repository (2-level enforcement)`

---

## Task 5: Transaction repository (validated)

**Files:** Create `repository/TransactionRepositoryImpl.kt`; Test `repository/TransactionRepositoryTest.kt`

- [ ] **Step 1: Failing test** — `save` a valid expense → `Ok(id)` and it appears in `observeAll`; `save` a transfer to the same account → `Invalid([TransferToSameAccount])` and nothing persisted; `save` with a card from another account → `Invalid([CardAccountMismatch])`.
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
class TransactionRepositoryImpl(
    private val txnDao: TransactionDao,
    private val accountDao: AccountDao,
    private val cardDao: CardDao,
) : TransactionRepository {
    override fun observeAll() = txnDao.observeAll()
    override fun observeByAccount(accountId: Long) = txnDao.observeByAccount(accountId)
    override fun observeBetween(start: Long, end: Long) = txnDao.observeBetween(start, end)
    override suspend fun delete(txn: TransactionEntity) = txnDao.delete(txn)

    override suspend fun save(txn: TransactionEntity): SaveResult {
        val account = accountDao.byId(txn.accountId) ?: return SaveResult.Invalid(listOf(ValidationError.UnknownAccount))
        val card = txn.cardId?.let { cardDao.byId(it) }
        val errors = TransactionValidator.validate(txn, account, card)
        if (errors.isNotEmpty()) return SaveResult.Invalid(errors)
        val id = if (txn.id == 0L) txnDao.insert(txn) else { txnDao.update(txn); txn.id }
        return SaveResult.Ok(id)
    }
}
```
> Add `ValidationError.UnknownAccount`. Ensure DAOs have `byId` (3a has `TransactionDao.byId`; add `AccountDao.byId`, `CardDao.byId` if missing).
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add Transaction repository with validated writes`

---

## Task 6: Budget + Tag repositories (with joins)

**Files:** Create `repository/BudgetRepositoryImpl.kt`, `repository/TagRepositoryImpl.kt`; Test `repository/BudgetTagRepositoryTest.kt`

- [ ] **Step 1: Failing test** — `BudgetRepository.setCategories(budgetId, [c1,c2])` then observe budget categories returns those; `tagTransaction(txnId, budgetId, included=false)` upserts the join row; `TagRepository.setTransactionTags` replaces the txn's tags.
- [ ] **Step 2: FAIL → Step 3: Implement** — `BudgetRepositoryImpl(budgetDao, budgetCategoryDao, txnBudgetTagDao)`: `setCategories` = clear existing for budget + insert new; `tagTransaction` = upsert `TransactionBudgetTagEntity`. `TagRepositoryImpl(tagDao, txnTagDao)`: `setTransactionTags` = clear + insert. Add the join-clear queries to the join DAOs as needed.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add Budget + Tag repositories`

---

## Task 7: CategorySeeder

**Files:** Create `domain/CategorySeeder.kt`; Test `domain/CategorySeederTest.kt`

- [ ] **Step 1: Failing test** — `seedIfEmpty()` on an empty DB inserts the default taxonomy (assert top-level count + that "Food" has children); calling it again is a no-op (idempotent — count unchanged).
- [ ] **Step 2: FAIL → Step 3: Implement** — `CategorySeeder(categoryDao)`: `suspend fun seedIfEmpty()` returns early if `categoryDao.count() > 0`; else inserts a curated default set. Default taxonomy (EXPENSE unless noted):
  - Food → {Groceries, Dining, Coffee}; Transport → {Fuel, Cab, Public}; Bills → {Rent, Electricity, Internet, Phone}; Shopping → {Clothing, Electronics}; Health → {Pharmacy, Doctor}; Entertainment → {Streaming, Movies}; Misc.
  - INCOME: Salary, Interest, Refund.
  Insert parents first, then children with the parent's returned id. Give each a `color` (ARGB Int) + `sortOrder`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add CategorySeeder (default taxonomy, idempotent)`

---

## Task 8: DataStore settings

**Files:** `core/build.gradle.kts` (+datastore dep), Create `settings/Settings.kt`, `settings/SettingsRepository.kt`; Test `settings/SettingsRepositoryTest.kt`

- [ ] **Step 1: Add dep** — `implementation(libs.datastore.preferences)` to `core/build.gradle.kts`. Verify resolve.
- [ ] **Step 2: Failing test** — a fresh `SettingsRepositoryImpl` over a temp-file DataStore: `settings` Flow emits defaults (currency INR, themeMode SYSTEM, presetId grape, paletteStyle VIBRANT…); after `setCurrency("USD")` the Flow re-emits with USD. Use `coroutines-test` + Turbine + a `PreferenceDataStoreFactory.create` pointing at a `tmpFolder` file.
- [ ] **Step 3: Implement**
```kotlin
// Settings.kt — all primitives; :app maps theme fields to :design ThemeOptions
data class Settings(
    val currencyCode: String = "INR",
    val localeTag: String = "en-IN",
    val themeMode: String = "SYSTEM",      // ThemeMode.name
    val useDynamic: Boolean = true,
    val presetId: String = "grape",
    val customSeedArgb: Int? = null,
    val amoled: Boolean = false,
    val contrast: String = "STANDARD",     // Contrast.name
    val paletteStyle: String = "VIBRANT",  // PaletteStyleOption / PaletteStyle name
)
```
```kotlin
// SettingsRepository.kt
interface SettingsRepository {
    val settings: Flow<Settings>
    suspend fun setCurrency(code: String)
    suspend fun setLocale(tag: String)
    suspend fun setThemeMode(mode: String)
    suspend fun setUseDynamic(value: Boolean)
    suspend fun setPreset(id: String)
    suspend fun setCustomSeed(argb: Int?)
    suspend fun setAmoled(value: Boolean)
    suspend fun setContrast(value: String)
    suspend fun setPaletteStyle(value: String)
}

class SettingsRepositoryImpl(private val dataStore: DataStore<Preferences>) : SettingsRepository {
    private object Keys {
        val CURRENCY = stringPreferencesKey("currency"); /* ...one key per field... */
    }
    override val settings: Flow<Settings> = dataStore.data.map { p -> Settings(
        currencyCode = p[Keys.CURRENCY] ?: "INR", /* ...map each... */
    ) }
    override suspend fun setCurrency(code: String) { dataStore.edit { it[Keys.CURRENCY] = code } }
    // ...one setter per field...
}
```
- [ ] **Step 4: PASS. Step 5: Commit** `feat(core): add DataStore SettingsRepository`

---

## Task 9: Full verification

- [ ] **Step 1:** `./gradlew :core:testDebugUnitTest --console=plain` → all domain + repo + seeder + settings tests PASS.
- [ ] **Step 2:** `./gradlew :core:assembleDebug --console=plain` → success.
- [ ] **Step 3: Commit** `build: verify Phase 3b repositories green` (allow-empty).

---

## Done when

- Validation rules + `SaveResult` cover spec §6; pure + unit-tested.
- All 6 repositories implemented (constructor-injected, Flow reads, validated `suspend` writes), tested against in-memory Room.
- `CategorySeeder` seeds an idempotent default taxonomy.
- `SettingsRepository` persists currency/locale + theme prefs (primitives) via DataStore, tested.
- `:core:testDebugUnitTest` green. `:core` is now a complete, headless, tested data layer. Ready for Phase 4 (app: Hilt wiring + nav + CRUD screens).
