# Foundation Phase 4c-iii — Budgets (list + form) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`.

**Goal:** A Budgets list + a create/edit **definition** form (kind, scope, side, amount, period, category selection). **No progress math** (rolling-window computation is Layer 2c). Replaces the `Budgets` nav placeholder.

**Architecture:** UDF over `:core` `BudgetRepository` (`observeAll`, `upsert(budget): Long`, `setCategories(budgetId, ids)`, `tagTransaction`), `CategoryRepository` (for the CATEGORIES-scope picker). Amount via `CurrencyFormatter.parseToMinor`. Enums: `BudgetKind` (SPENDING/SAVINGS), `BudgetScope` (ALL/CATEGORIES/MANUAL), `BudgetSide` (EXPENSE/INCOME), `BudgetPeriod` (MONTHLY/ROLLING/CUSTOM).

> **REALITY NOTES:** `--console=plain`; per-task tests; no whole clean build; `:app` only. Idiomatic UDF. Conditional fields: `side` shown for `scope==ALL`; `rollingMonths` for `period==ROLLING`; start/end dates for `period==CUSTOM`; category multi-select for `scope==CATEGORIES`. Definition-only — the list shows the budget's amount/period, **not** spent-progress.

---

## File Structure (`app/src/main/java/com/notjedi/tally/ui/budgets/`)

| File | Responsibility |
|---|---|
| `BudgetsUiState.kt`, `BudgetsViewModel.kt`, `BudgetsScreen.kt` | list |
| `BudgetFormUiState.kt`, `BudgetFormViewModel.kt`, `BudgetFormScreen.kt` | create/edit |
| `nav/Routes.kt`, `nav/TallyNavHost.kt` | `Budgets` (replace placeholder), `BudgetForm(id)` |

---

## Task 1: Budgets list ViewModel + screen + nav

**Files:** `BudgetsUiState.kt`, `BudgetsViewModel.kt`, `BudgetsScreen.kt`; Modify nav; Test VM + screenshot

- [ ] **Step 1: Failing VM test** — `combine(budgetRepo.observeAll(), settings)` → rows with name, formatted amount, a period/scope label, kind; excludes archived.
- [ ] **Step 2: FAIL → Step 3: Implement VM** — `BudgetsUiState(items: List<BudgetRowUi>)`, `BudgetRowUi(id, name, amountText, subtitle = "$kind · $period · $scope")`.
- [ ] **Step 4: Screen** — `LazyColumn` of cards (name, amount, subtitle; tap → `BudgetForm(id)`); FAB → `BudgetForm()`; empty state. Replace `Budgets` placeholder: `composable<Budgets> { BudgetsRoute(onItem = { navController.navigate(BudgetForm(it)) }, onAdd = { navController.navigate(BudgetForm()) }) }`. Add `@Serializable data class BudgetForm(val id: Long = 0L)`.
- [ ] **Step 5: Record + verify. Step 6: Commit** `feat(app): add Budgets list + nav`

---

## Task 2: Budget form ViewModel

**Files:** `BudgetFormUiState.kt`, `BudgetFormViewModel.kt`; Test `BudgetFormViewModelTest.kt`

- [ ] **Step 1: Failing tests** — new SPENDING/MONTHLY/ALL budget with amount "5000" → `Save` → repo has it (`amountMinor==500000`, `side==EXPENSE`); CATEGORIES scope with selected ids → `setCategories` called with them; ROLLING with `rollingMonths=3` persists; edit prefills.
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
@Immutable
data class BudgetFormUiState(
    val id: Long = 0L,
    val name: String = "",
    val kind: BudgetKind = BudgetKind.SPENDING,
    val scope: BudgetScope = BudgetScope.ALL,
    val side: BudgetSide = BudgetSide.EXPENSE,
    val amountText: String = "",
    val period: BudgetPeriod = BudgetPeriod.MONTHLY,
    val rollingMonths: Int = 3,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val allCategories: List<CategoryEntity> = emptyList(),
    val selectedCategoryIds: Set<Long> = emptySet(),
    val errors: List<String> = emptyList(),
    val saved: Boolean = false,
)
sealed interface BudgetFormEvent { /* SetName, SetKind, SetScope, SetSide, SetAmount, SetPeriod, SetRollingMonths, SetStart, SetEnd, ToggleCategory(id), Save */ }
```
`BudgetFormViewModel(@HiltViewModel, budgetRepo, categoryRepo, settingsRepo, savedStateHandle)`: load all categories for the picker; if `id!=0` prefill (+ load its categories). `Save`: name non-blank check; build `BudgetEntity` (`rollingMonths` only when ROLLING; start/end only when CUSTOM); `val newId = budgetRepo.upsert(entity)`; if `scope==CATEGORIES` `budgetRepo.setCategories(newId, selectedCategoryIds.toList())`; `saved=true`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Budget form ViewModel`

---

## Task 3: Budget form screen + nav

**Files:** `BudgetFormScreen.kt`; Modify `nav/TallyNavHost.kt`; Test screenshot

- [ ] **Step 1: Failing screenshots** — spending/ALL/monthly state + a CATEGORIES-scope state (category multiselect visible).
- [ ] **Step 2: Implement** — name field; `SegmentedSelector` for kind, scope, period; conditional: `side` selector (scope==ALL), `rollingMonths` stepper (period==ROLLING), date pickers (period==CUSTOM), category multi-select chips (scope==CATEGORIES, toggle via `ToggleCategory`); amount field; Save. `BudgetFormRoute(onClose)`.
- [ ] **Step 3: Wire nav** — `composable<BudgetForm> { BudgetFormRoute(onClose = { navController.popBackStack() }) }`.
- [ ] **Step 4: Record + verify. Step 5: Commit** `feat(app): add Budget form screen`

---

## Task 4: Verify

- [ ] `:app:testDebugUnitTest` + `:app:assembleDebug` green (`--console=plain`). Commit `build: verify Phase 4c-iii budgets green` (allow-empty).

## Done when

- Budgets tab live: list + create/edit form covering all scope/period combinations (definition only), CATEGORIES scope persists category links. Tests + screenshots green.
