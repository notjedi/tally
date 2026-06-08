# Foundation Phase 4c-i — Accounts + Cards — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Accounts management in `:app` — a list (grouped assets/liabilities), an add/edit form (bank/credit/cash/wallet with conditional credit-card fields), an account detail (balance + its transactions + its debit cards), and adding a debit card to a bank account through the validated `CardRepository`.

**Architecture:** `:app` UDF screens over `:core` `AccountRepository`/`CardRepository`/`TransactionRepository`. Credit card = its own `CREDIT_CARD` account (carries limit/statement/due/last4/network); debit card = a `Card` row added on a BANK account's detail. Opening balance / credit fields entered via text fields parsed by `CurrencyFormatter.parseToMinor`. Forms build entities and save through the repos, mapping `SaveResult`.

**Tech Stack:** Compose + M3, Hilt ViewModels, Nav-Compose, Turbine + Robolectric + Roborazzi.

> **REALITY NOTES:**
> - Built on 4a/4b: Hilt graph, `nav/` (replace the `Accounts` placeholder; add account-detail + account-form routes), `TallyScaffold`, `:design` `AccountCard`/`SegmentedSelector`/`TransactionRow`/`MoneyText`.
> - `:core`: `AccountRepository` (`observeAll`, `observe(id)`, `upsert`, `setArchived`), `CardRepository` (`observeByAccount`, `add(card, account): SaveResult`, `delete`), `TransactionRepository.observeByAccount`, `CurrencyFormatter`, `AccountType`/`AccountClass`/`CardNetwork`, `SaveResult`.
> - **Build-watchdog rule:** `--console=plain` everywhere; per-task `:app:testDebugUnitTest`; final verify = test + assemble separately; never whole-project `clean build`.
> - Idiomatic: immutable `UiState`, sealed `Event`, `update {}`, exhaustive `when` over `AccountType`/`SaveResult`.
> - Credit-card fields show only when `type == CREDIT_CARD`.

---

## File Structure (`app/src/main/java/com/notjedi/tally/ui/accounts/`)

| File | Responsibility |
|---|---|
| `AccountFormUiState.kt`, `AccountFormViewModel.kt`, `AccountFormScreen.kt` | add/edit account |
| `AccountsUiState.kt`, `AccountsViewModel.kt`, `AccountsScreen.kt` | list (grouped) |
| `AccountDetailUiState.kt`, `AccountDetailViewModel.kt`, `AccountDetailScreen.kt` | detail + txns + cards |
| `nav/Routes.kt`, `nav/TallyNavHost.kt` | `Accounts` (replace placeholder), `AccountDetail(id)`, `AccountForm(id)` |
| test: `app/src/test/.../accounts/**` | ViewModels + screenshots |

---

## Task 1: Account form ViewModel

**Files:** Create `AccountFormUiState.kt`, `AccountFormViewModel.kt`; Test `AccountFormViewModelTest.kt`

- [ ] **Step 1: Failing tests** (Turbine + in-memory Room + `SavedStateHandle` via Robolectric)
  - new BANK account: set name + opening balance "1000.00" → `Save` → `AccountRepository.observeAll()` has it with `openingBalanceMinor == 100000`; `saved=true`.
  - new CREDIT_CARD: credit fields (limit/statementDay/dueDay/last4/network) persist.
  - edit mode (id != 0): prefilled.
  - blank name → `errors` contains "Name required" (a local form check; no repo call).
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
@Immutable
data class AccountFormUiState(
    val id: Long = 0L,
    val name: String = "",
    val type: AccountType = AccountType.BANK,
    val openingBalanceText: String = "",     // raw user input (major units)
    val color: Int = 0xFF6750A4.toInt(),
    val creditLimitText: String = "",
    val statementDay: Int? = null,
    val dueDay: Int? = null,
    val last4: String = "",
    val network: CardNetwork = CardNetwork.OTHER,
    val issuerBank: String = "",
    val errors: List<String> = emptyList(),
    val saved: Boolean = false,
)
sealed interface AccountFormEvent {
    data class SetName(val v: String) : AccountFormEvent
    data class SetType(val v: AccountType) : AccountFormEvent
    data class SetOpeningBalance(val v: String) : AccountFormEvent
    data class SetColor(val v: Int) : AccountFormEvent
    data class SetCreditLimit(val v: String) : AccountFormEvent
    data class SetStatementDay(val v: Int?) : AccountFormEvent
    data class SetDueDay(val v: Int?) : AccountFormEvent
    data class SetLast4(val v: String) : AccountFormEvent
    data class SetNetwork(val v: CardNetwork) : AccountFormEvent
    data class SetIssuerBank(val v: String) : AccountFormEvent
    data object Save : AccountFormEvent
}
```
`AccountFormViewModel(@HiltViewModel, accountRepo, settingsRepo, savedStateHandle)`: read `AccountForm.id`; if non-zero, load + prefill (format opening balance via `CurrencyFormatter` — store raw major string). `Save`: local-validate (name non-blank); build `AccountEntity` (parse balances via `CurrencyFormatter.parseToMinor`; credit fields only when `type==CREDIT_CARD`, else null); `accountRepo.upsert(...)` → `saved=true`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Account form ViewModel`

---

## Task 2: Account form screen + nav

**Files:** Create `AccountFormScreen.kt`; Modify `nav/Routes.kt`, `nav/TallyNavHost.kt`; Test screenshot

- [ ] **Step 1: `Routes.kt`** add `@Serializable data class AccountForm(val id: Long = 0L)` and `@Serializable data class AccountDetail(val id: Long)`.
- [ ] **Step 2: Failing screenshot test** — `AccountFormScreen(bankState)` + `AccountFormScreen(creditState)` (credit fields visible).
- [ ] **Step 3: Implement** — top bar (close + title), `SegmentedSelector` for type (Bank/Credit/Cash/Wallet → `AccountType.entries`), name `OutlinedTextField`, opening-balance field, a simple color row; **conditional block** when `type==CREDIT_CARD`: credit limit, statement day, due day, last4, network dropdown/`SegmentedSelector`, issuer bank. Save button → `onEvent(Save)`; snackbar errors; `LaunchedEffect(saved){ onClose() }`. `AccountFormRoute(onClose)`.
- [ ] **Step 4: Wire nav** — `composable<AccountForm> { AccountFormRoute(onClose = { navController.popBackStack() }) }`.
- [ ] **Step 5: Record + verify screenshots. Step 6: Commit** `feat(app): add Account form screen`

---

## Task 3: Accounts list ViewModel

**Files:** Create `AccountsUiState.kt`, `AccountsViewModel.kt`; Test `AccountsViewModelTest.kt`

- [ ] **Step 1: Failing tests** — `combine(accountRepo.observeAll(), settings)` → groups into `assets` + `liabilities` by `type.accountClass`; each row has formatted balance; `netWorth` = assets − liabilities (formatted). Archived accounts excluded.
- [ ] **Step 2: FAIL → Step 3: Implement** — `AccountsUiState(assets: List<AccountRowUi>, liabilities: List<AccountRowUi>, netWorthText: String)`; balance per account = opening balance (live txn-derived balances are a later enhancement — note it). Filter `!archived`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Accounts list ViewModel`

---

## Task 4: Accounts screen + nav

**Files:** Create `AccountsScreen.kt`; Modify `nav/TallyNavHost.kt`; Test screenshot

- [ ] **Step 1: Failing screenshot test** for `AccountsScreen(state, ...)`.
- [ ] **Step 2: Implement** — sections "Assets" / "Cards & Loans" (liabilities); each a column of `AccountCard` (tap → `AccountDetail(id)`); a net-worth header; a "+ Add account" action (FAB or button) → `AccountForm()`. Empty state. `AccountsRoute`.
- [ ] **Step 3: Wire nav** — replace the `Accounts` placeholder: `composable<Accounts> { AccountsRoute(onAccountClick = { navController.navigate(AccountDetail(it)) }, onAdd = { navController.navigate(AccountForm()) }) }`.
- [ ] **Step 4: Record + verify. Step 5: Commit** `feat(app): add Accounts list screen`

---

## Task 5: Account detail (info + transactions + cards) + nav

**Files:** Create `AccountDetailUiState.kt`, `AccountDetailViewModel.kt`, `AccountDetailScreen.kt`; Modify `nav/TallyNavHost.kt`; Test ViewModel + screenshot

- [ ] **Step 1: Failing test** — VM (id from `SavedStateHandle`) emits the account + its transactions (`txnRepo.observeByAccount`) + its debit cards (`cardRepo.observeByAccount`), all formatted.
- [ ] **Step 2: FAIL → Step 3: Implement VM** — `combine(accountRepo.observe(id), txnRepo.observeByAccount(id), cardRepo.observeByAccount(id), settings)`.
- [ ] **Step 4: Implement screen** — header (name, type, balance), "Cards" section (debit cards list + "+ Add card" → opens a card sheet, BANK accounts only), "Transactions" `TransactionRow` list (tap → `EditTransaction(id)`), edit-account action → `AccountForm(id)`. `AccountDetailRoute`.
- [ ] **Step 5: Wire nav** — `composable<AccountDetail> { AccountDetailRoute(onTxnClick = { navController.navigate(EditTransaction(it)) }, onEdit = { navController.navigate(AccountForm(it)) }) }`.
- [ ] **Step 6: Record + verify. Step 7: Commit** `feat(app): add Account detail screen`

---

## Task 6: Add debit card (validated)

**Files:** Create `ui/accounts/AddCardSheet.kt`; extend `AccountDetailViewModel` with `addCard(...)`; Test `AddCardTest.kt`

- [ ] **Step 1: Failing test** — `AccountDetailViewModel.addCard(last4, network)` on a BANK account → `CardRepository.add` returns `Ok`, card appears in `observeByAccount`; on a non-BANK account the path is unreachable (the "+ Add card" UI is only shown for BANK accounts) — assert the VM exposes `canAddCard = account.type == BANK`.
- [ ] **Step 2: FAIL → Step 3: Implement** — `AddCardSheet(onAdd: (last4: String, network: CardNetwork) -> Unit)` (`ModalBottomSheet` with last4 field + network selector). `AccountDetailViewModel.addCard` builds `CardEntity(accountId, last4, network)` + the account, calls `cardRepo.add(card, account)`; surface `Invalid` errors via `it.message()`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add debit card from account detail`

---

## Task 7: Full verification

- [ ] **Step 1:** `./gradlew :app:testDebugUnitTest --console=plain` → all account ViewModel + card tests PASS.
- [ ] **Step 2:** `./gradlew :app:assembleDebug --console=plain` → success.
- [ ] **Step 3: Commit** `build: verify Phase 4c-i accounts green` (allow-empty).

---

## Done when

- Accounts list (grouped assets/liabilities + net worth), tap → detail; "+ Add account" → form.
- Account form creates/edits bank/credit/cash/wallet, with conditional credit-card fields, saving via `AccountRepository`.
- Account detail shows balance + its transactions + its debit cards; can add a debit card (BANK only, validated) and edit the account.
- Nav placeholders for `Accounts` replaced; detail + form routes wired.
- `:app:testDebugUnitTest` + `:app:assembleDebug` green; screenshots recorded. Ready for Phase 4c-ii (Categories + Tags).
