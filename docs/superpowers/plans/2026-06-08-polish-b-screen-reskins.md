# Polish B — Screen Re-skins (`:app`) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`.

**Goal:** Apply the new buckwheat-grade design system to the app's screens — Home gets the bold `HeroBalanceCard`, Add-Transaction gets the accent amount block, the Transactions type-filter becomes scrollable chips, the hero auto-sizes large amounts, empty states + deprecations cleaned up. Re-screenshot everything.

**Architecture:** `:app` screens (+ one `:design` `HeroBalanceCard` auto-size fix). Most list/detail screens **auto-improve** because they already use the now-restyled `:design` components (`AccountCard`, `TransactionRow`, `AmountKeypad`, `SegmentedSelector`) with unchanged APIs — so the work is targeted, not a full rewrite.

> **REALITY NOTES:**
> - `--console=plain` on every gradle call; per-task `:app:testDebugUnitTest`; final verify = test + assemble + verifyRoborazzi separately; no whole-project `clean build`.
> - **Bug-audit while you work** (user asked): for each re-skinned screen, screenshot in light + dark, check overflow/contrast/empty-state/large-values. Report anything off.
> - `:design` exposes `HeroBalanceCard(amountText, periodLabel, subtitle, progress, modifier, trailing)`, restyled `AccountCard`/`TransactionRow`/`AmountKeypad`/`SegmentedSelector`, `MoneyText`, `Manrope`/`tallyTypography`/`tallyShapes`, `TallyScaffold(showFab=...)`.

---

## Task 1: HeroBalanceCard auto-size fix (`:design`)

**Files:** `design/.../components/HeroBalanceCard.kt`; re-record hero screenshots

- [ ] **Step 1: Failing screenshot** — render `HeroBalanceCard(amountText = "₹1,23,45,678.00", ...)` (a large value); it must fit on one line, not ellipsize.
- [ ] **Step 2: FAIL → Step 3: Implement** — make the amount auto-size to fit one line. Prefer `BasicText(..., autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 57.sp))` if available in Compose BOM 2026.02.01; otherwise fall back to `Text(maxLines = 1, softWrap = false, style = displayLarge)` with a manual down-scale (measure → shrink) or simply a smaller responsive style. The number must never clip with "…".
- [ ] **Step 4: Re-record + verify hero baselines.** **Step 5: Commit** `fix(design): auto-size HeroBalanceCard amount for large values`

---

## Task 2: Home re-skin (hero block + cards + recent)

**Files:** `app/.../ui/home/HomeScreen.kt`; re-record home screenshots

- [ ] **Step 1: Failing screenshot** — `HomeScreen(sampleState)` should show the **bold `HeroBalanceCard`** (not plain text), a horizontal `AccountCard` row, and a `TransactionRow` "Recent" list, plus a "See all" affordance.
- [ ] **Step 2: FAIL → Step 3: Implement** — replace the plain balance header with `HeroBalanceCard(amountText = state.netBalanceText, periodLabel = state.monthLabel, subtitle = "Total balance", progress = null)`; keep the accounts `LazyRow` of `AccountCard` and the recent `TransactionRow` list; preserve the empty state. (HomeViewModel/UiState unchanged — purely visual.)
- [ ] **Step 4: Record + verify (light + dark).** **Step 5: Commit** `feat(app): re-skin Home with HeroBalanceCard`

---

## Task 3: Add-Transaction re-skin (accent amount block)

**Files:** `app/.../ui/edittxn/AddEditTxnScreen.kt`; re-record screenshots

- [ ] **Step 1: Failing screenshot** — the amount + type selector sit on a **bold accent block** (primary background, `onPrimary` text) at the top; keypad below; full-width accent Save.
- [ ] **Step 2: FAIL → Step 3: Implement** — wrap the type `SegmentedSelector` + the big `MoneyText` amount in a `Surface(color = colorScheme.primary, shape = ...)` accent block (matching the approved mockup); keep field rows + `AmountKeypad` + Save below. (ViewModel unchanged.) Ensure amount text on the accent block uses `onPrimary` and doesn't clip (reuse the auto-size approach or a fitting style).
- [ ] **Step 4: Record + verify. Step 5: Commit** `feat(app): re-skin Add/Edit transaction with accent amount block`

---

## Task 4: Transactions type-filter → scrollable chips

**Files:** `app/.../ui/txns/TransactionsScreen.kt`; re-record

- [ ] **Step 1: Failing screenshot** — the type filter (All/Expense/Income/Transfer) renders as a **horizontally-scrollable `FilterChip` row** that does NOT wrap/clip (the current 4-option segmented control wraps text).
- [ ] **Step 2: FAIL → Step 3: Implement** — replace the 4-option `SegmentedSelector` with a `LazyRow`/`Row(horizontalScroll)` of M3 `FilterChip`s (All + each `TxnType`), selected state driven by the existing `typeFilter`. Search field unchanged.
- [ ] **Step 4: Record + verify. Step 5: Commit** `fix(app): scrollable filter chips for transactions type filter`

---

## Task 5: Empty states + deprecation cleanup

**Files:** various `:app` screens

- [ ] **Step 1:** Audit each screen's empty state (no accounts / no txns / no budgets / no categories / no tags) — ensure a friendly centered message + an action where relevant; fix any that are blank or awkward.
- [ ] **Step 2: Deprecations** — resolve the benign warnings flagged earlier: `ExposedDropdownMenuBox` `MenuAnchorType` (pass `MenuAnchorType.PrimaryNotEditable` to `menuAnchor(...)`) and the `hiltViewModel` import relocation (use the current package). Confirm `./gradlew :app:compileDebugKotlin --console=plain` shows fewer/no deprecation warnings.
- [ ] **Step 3:** `:app:testDebugUnitTest` green. **Step 4: Commit** `chore(app): polish empty states + clear deprecation warnings`

---

## Task 6: Full re-record + verify

- [ ] **Step 1:** `./gradlew :app:recordRoborazziDebug --console=plain` → regenerate all `:app` baselines with the new design.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest :app:verifyRoborazziDebug :app:assembleDebug --console=plain` → all green.
- [ ] **Step 3: Eyeball** the key baselines (home, add-txn, transactions, accounts) — confirm the bold hero, accent block, chips, Manrope, no clipping. Report.
- [ ] **Step 4: Commit** `test(app): re-record screenshots for re-skin` (include PNGs).

---

## Done when

- Home shows the bold `HeroBalanceCard`; Add-Transaction has the accent amount block; the transactions filter is scrollable chips; large amounts never clip; empty states are friendly; deprecation warnings cleared.
- `:app` tests + Roborazzi + assemble green; baselines re-recorded.
- Ready for Polish C (dedicated bug audit / code review across the whole app).
