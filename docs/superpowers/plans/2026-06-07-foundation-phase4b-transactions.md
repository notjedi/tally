# Foundation Phase 4b — Add/Edit Transaction + Transactions List — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** The core money-entry flow: an amount-first **Add/Edit Transaction** screen (keypad, type, account/card/category/date pickers) that saves through the validated `TransactionRepository`, plus a **Transactions list** (search + type filter). After this you can actually record money.

**Architecture:** `:app` UDF screens. ViewModels build a `TransactionEntity` from immutable form state and call `TransactionRepository.save(...)`, mapping `SaveResult.Invalid(errors)` → field/snackbar messages and `Ok` → navigate back. Amount is entered as minor units via the `:design` `AmountKeypad` (each digit shifts: `minor = minor*10 + d`). Pickers are `:app` composables bound to `:core` repos.

**Tech Stack:** Compose + Material 3 (DatePicker/TimePicker, ModalBottomSheet), Hilt ViewModels, Nav-Compose, Turbine + Robolectric + Roborazzi.

> **REALITY NOTES:**
> - Built on Phase 4a: Hilt graph, nav (`EditTransaction(id)` route exists as a placeholder — replace it), `TallyScaffold`, repos. `:design` has `AmountKeypad`, `SegmentedSelector`, `CategoryChip`, `TransactionRow`, `MoneyText`.
> - **Build-watchdog rule:** `--console=plain` on every `./gradlew`; per-task `:app:testDebugUnitTest`; final verify = `:app:testDebugUnitTest` + `:app:assembleDebug` separately; never whole-project `clean build`.
> - **Deferred to later (out of scope here):** tag + budget/goal assignment chips in the editor (need the tags/budgets screens from 4c); advanced filters (date-range, account, category) — 4b ships **search + type filter** only.
> - Amount-keypad scheme: digits build minor units (`*10 + d`); backspace `/10`; the decimal key is a no-op for now (minor-unit entry needs none). Note this in the screen.
> - Idiomatic: immutable `UiState`, sealed `Event`, `update {}` on a `MutableStateFlow`, exhaustive `when` over `SaveResult`/`ValidationError`.

---

## File Structure (`app/src/main/java/com/notjedi/tally/`)

| File | Responsibility |
|---|---|
| `ui/edittxn/AddEditTxnUiState.kt` | immutable form state + `AddEditTxnEvent` |
| `ui/edittxn/AddEditTxnViewModel.kt` | load(edit)/build/validate/save |
| `ui/edittxn/AddEditTxnScreen.kt` | amount + keypad + type + field rows + pickers |
| `ui/edittxn/ValidationMessages.kt` | `ValidationError` → user string |
| `ui/pickers/AccountPickerSheet.kt`, `CategoryPickerSheet.kt`, `DateTimePicker.kt` | data-bound pickers |
| `ui/txns/TransactionsUiState.kt`, `TransactionsViewModel.kt`, `TransactionsScreen.kt` | list + search + type filter |
| `nav/Routes.kt`, `nav/TallyNavHost.kt` | add `Transactions` route; wire `EditTransaction` |
| test: `app/src/test/.../**` | ViewModel (Turbine) + screenshots |

---

## Task 1: Validation messages + amount logic helper

**Files:** Create `ui/edittxn/ValidationMessages.kt`, `ui/edittxn/AmountInput.kt`; Test `ui/edittxn/AmountInputTest.kt`

- [ ] **Step 1: Failing test** for amount input
```kotlin
// AmountInput.appendDigit('4').appendDigit('2').appendDigit('0').minor == 420
// AmountInput(minor=420).backspace().minor == 42
// AmountInput.appendDigit caps at a sane max (e.g. < 1_000_000_000_00)
```
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
@JvmInline value class AmountInput(val minor: Long = 0) {
    fun appendDigit(d: Char): AmountInput {
        if (!d.isDigit()) return this
        val next = minor * 10 + (d - '0')
        return if (next > 99_999_999_999L) this else AmountInput(next)
    }
    fun backspace() = AmountInput(minor / 10)
}
```
And `ValidationMessages.kt`:
```kotlin
fun ValidationError.message(): String = when (this) {
    ValidationError.NonPositiveAmount -> "Amount must be greater than zero"
    ValidationError.UnexpectedToAccount -> "Only transfers have a destination account"
    ValidationError.TransferMissingToAccount -> "Pick a destination account"
    ValidationError.TransferToSameAccount -> "Destination must differ from source"
    ValidationError.TransferHasCategory -> "Transfers don't take a category"
    ValidationError.CardAccountMismatch -> "That card belongs to a different account"
    ValidationError.UnknownAccount -> "Pick an account"
    // add any remaining variants (e.g. CardRequiresBankAccount, CategoryTooDeep) -> messages
}
```
> Make the `when` exhaustive over the actual `ValidationError` variants present.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add amount input + validation messages`

---

## Task 2: Pickers (account / category / datetime)

**Files:** Create `ui/pickers/AccountPickerSheet.kt`, `ui/pickers/CategoryPickerSheet.kt`, `ui/pickers/DateTimePicker.kt`; Test `ui/pickers/CategoryPickerTest.kt`

- [ ] **Step 1: Failing interaction test** — `CategoryPickerSheet(parents, childrenOf, onPick)`: tapping a parent shows its children; tapping a child fires `onPick(childId)`.
- [ ] **Step 2: FAIL → Step 3: Implement** (stateless, data passed in):
  - `AccountPickerSheet(accounts: List<AccountEntity>, onPick: (Long) -> Unit)` — `ModalBottomSheet` list (name + formatted balance).
  - `CategoryPickerSheet(topLevel: List<CategoryEntity>, children: (Long) -> List<CategoryEntity>, onPick: (Long?) -> Unit)` — drill from parent to child; allow "Uncategorized" (`null`).
  - `DateTimePicker(timestamp: Long, onChange: (Long) -> Unit)` — M3 `DatePickerDialog` + a time step; convert epoch-millis. `@OptIn(ExperimentalMaterial3Api::class)`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add account/category/datetime pickers`

---

## Task 3: AddEditTxn UiState + ViewModel

**Files:** Create `ui/edittxn/AddEditTxnUiState.kt`, `ui/edittxn/AddEditTxnViewModel.kt`; Test `ui/edittxn/AddEditTxnViewModelTest.kt`

- [ ] **Step 1: Failing tests** (Turbine + in-memory-Room repos)
  - new expense: set amount 420, account, category → `onEvent(Save)` → `TransactionRepository` has 1 txn; state emits `saved=true`.
  - transfer to same account → `Save` → state.errors contains the mapped "Destination must differ…" message; nothing saved.
  - edit mode: VM loaded with an existing id → form pre-filled (type/amount/account); `Save` updates it.
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
@Immutable
data class AddEditTxnUiState(
    val id: Long = 0,
    val type: TxnType = TxnType.EXPENSE,
    val amount: AmountInput = AmountInput(),
    val amountText: String = "",       // formatted by VM
    val accountId: Long? = null,
    val accountName: String = "",
    val toAccountId: Long? = null,
    val cardId: Long? = null,
    val categoryId: Long? = null,
    val categoryName: String = "Uncategorized",
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = "",
    val accounts: List<AccountEntity> = emptyList(),
    val errors: List<String> = emptyList(),
    val saved: Boolean = false,
)
sealed interface AddEditTxnEvent {
    data class Digit(val d: Char) : AddEditTxnEvent
    data object Backspace : AddEditTxnEvent
    data class SetType(val type: TxnType) : AddEditTxnEvent
    data class SetAccount(val id: Long) : AddEditTxnEvent
    data class SetToAccount(val id: Long) : AddEditTxnEvent
    data class SetCategory(val id: Long?) : AddEditTxnEvent
    data class SetDate(val ts: Long) : AddEditTxnEvent
    data class SetNote(val text: String) : AddEditTxnEvent
    data object Save : AddEditTxnEvent
}

@HiltViewModel
class AddEditTxnViewModel @Inject constructor(
    private val txnRepo: TransactionRepository,
    private val accountRepo: AccountRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val route: EditTransaction = savedStateHandle.toRoute()
    private val _state = MutableStateFlow(AddEditTxnUiState())
    val state: StateFlow<AddEditTxnUiState> = _state.asStateFlow()
    // init: collect accounts into state; if route.id != 0L load the txn and prefill
    // onEvent: update _state; on Save -> build TransactionEntity, txnRepo.save, map SaveResult
}
```
> Format `amountText` from `amount` via a `CurrencyFormatter` built from settings (inject `SettingsRepository`, read `.first()` for the active currency, or pass a formatter). On `Save`: build `TransactionEntity` (clearing `toAccountId`/`categoryId` per type), call `txnRepo.save`; `when (result) { Ok -> saved=true; Invalid -> errors = result.errors.map { it.message() } }`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Add/Edit transaction ViewModel`

---

## Task 4: AddEditTxnScreen + nav wiring

**Files:** Create `ui/edittxn/AddEditTxnScreen.kt`; Modify `nav/TallyNavHost.kt`; Test screenshot `ui/edittxn/AddEditTxnScreenshotTest.kt`

- [ ] **Step 1: Failing screenshot test** — render `AddEditTxnScreen(state = sampleExpenseState, ...)` in `TallyTheme`; capture.
- [ ] **Step 2: FAIL → Step 3: Implement** — `AddEditTxnScreen(state, onEvent, onClose)`:
  - top bar (✕ close, "New/Edit transaction"),
  - `SegmentedSelector(["Expense","Income","Transfer"], selectedIndex = state.type.ordinal, onSelect)`,
  - big `MoneyText(state.amountText, style = displayLarge)`,
  - field rows: Account (opens `AccountPickerSheet`), for Transfer a second "To" row, Category (opens `CategoryPickerSheet`, hidden when `type==TRANSFER`), When (opens `DateTimePicker`), Note (`OutlinedTextField`),
  - `AmountKeypad(onDigit = { onEvent(Digit(it)) }, onBackspace = { onEvent(Backspace) }, onDecimal = {})`,
  - Save button → `onEvent(Save)`; show `state.errors` in a snackbar; when `state.saved` flips true, call `onClose()`.
  Then `AddEditTxnRoute(onClose)` = `hiltViewModel()` + collect + render.
- [ ] **Step 4: Wire nav** — in `TallyNavHost.kt` replace the `EditTransaction` placeholder with `composable<EditTransaction> { AddEditTxnRoute(onClose = { navController.popBackStack() }) }`. Home's recent-row tap + FAB already navigate to `EditTransaction(id)`.
- [ ] **Step 5: Record + verify screenshot.** **Step 6: Commit** `feat(app): add Add/Edit transaction screen + nav`

---

## Task 5: Transactions list UiState + ViewModel

**Files:** Create `ui/txns/TransactionsUiState.kt`, `ui/txns/TransactionsViewModel.kt`; Test `ui/txns/TransactionsViewModelTest.kt`

- [ ] **Step 1: Failing tests** — observe all txns formatted; setting a search query filters by merchant/note (case-insensitive); setting a type filter narrows to that type.
- [ ] **Step 2: FAIL → Step 3: Implement** — `@HiltViewModel`; hold `MutableStateFlow` of `query: String` + `typeFilter: TxnType?`; `combine(txnRepo.observeAll(), settings, queryFlow, typeFilterFlow)` → filtered + formatted `TransactionsUiState(items: List<TxnRowUi>, query, typeFilter)`. `onEvent(SetQuery/SetTypeFilter)`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Transactions list ViewModel (search + type filter)`

---

## Task 6: TransactionsScreen + nav entry

**Files:** Create `ui/txns/TransactionsScreen.kt`; Modify `nav/Routes.kt`, `nav/TallyNavHost.kt`, Home (recent → "See all"); Test screenshot

- [ ] **Step 1:** add `@Serializable data object Transactions` to `Routes.kt`.
- [ ] **Step 2: Failing screenshot test** for `TransactionsScreen(state, ...)`.
- [ ] **Step 3: Implement** — search `TextField` + a type `SegmentedSelector` (All/Expense/Income/Transfer) + `LazyColumn` of `TransactionRow` (tap → `EditTransaction(id)`). Empty state. `TransactionsRoute(onTxnClick)`.
- [ ] **Step 4: Wire nav** — `composable<Transactions> { TransactionsRoute(onTxnClick = { navController.navigate(EditTransaction(it)) }) }`. Add a "See all" affordance on Home's Recent section → `navigate(Transactions)`.
- [ ] **Step 5: Record + verify screenshot. Step 6: Commit** `feat(app): add Transactions list screen`

---

## Task 7: Full verification

- [ ] **Step 1:** `./gradlew :app:testDebugUnitTest --console=plain` → all ViewModel + picker + screenshot tests PASS.
- [ ] **Step 2:** `./gradlew :app:assembleDebug --console=plain` → success.
- [ ] **Step 3: (manual/deferred)** launch → add an expense via the keypad, see it on Home + the list. Not a gate (no device).
- [ ] **Step 4: Commit** `build: verify Phase 4b transactions green` (allow-empty).

---

## Done when

- Add/Edit Transaction works: amount keypad, type, account/card/category/date pickers; saves via the validated repo; validation errors surface as messages; edit mode prefills. UDF-tested.
- Transactions list shows all txns with search + type filter; rows open the editor.
- Nav wired (FAB + Home recent + "See all" → editor/list).
- `:app:testDebugUnitTest` + `:app:assembleDebug` green; screenshots recorded. Ready for Phase 4c (accounts/categories/budgets/tags/settings screens).
