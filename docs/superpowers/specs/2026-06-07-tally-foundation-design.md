# tally — Foundation slice design

**Date:** 2026-06-07
**Status:** Approved (brainstorm) — pending spec review
**Scope:** Layer 0 (Foundation) only. Later layers referenced for context, not built here.

---

## 1. What tally is

A personal money tracker for Android: expenses, budgets, savings/investment goals, multi-account and card tracking. Long-term vision ingests transactions automatically (SMS/RCS, PDF, UPI-app exports, bank statements), detects recurring payments, gives insights with rich visualizations, and offers an on-device AI chat over your data.

**Guiding principles**

- **KISS** — the simplest thing that works. "No fancy abstractions" targets over-engineered *architecture* (needless layers, patterns for their own sake) — **not** Kotlin language idioms.
- **Idiomatic Kotlin** — lean fully into the language: `@JvmInline value class`es, sealed interfaces / `data` classes with exhaustive `when` (and `when` guards), extension functions over util classes, delegation (`by`, property delegates), coroutines + `Flow`, immutable data, operator overloads, scope functions used with taste. Prefer the language's zero-cost expressiveness to boilerplate.
- **UNIX philosophy** — small composable units, well-defined interfaces, high interoperability. The whole app is built around one clean, well-tagged **transaction store**. Everything else is a *producer* (writes transactions) or a *consumer* (reads them).
- **Interoperable** — the user can get any data out, easily.
- **Test-driven** — tests first; correctness is a feature.
- **Lean** — small APK, low runtime memory. Primitive types, few dependencies, no speculative abstractions. Optimized, but not prematurely.
- **Single currency** — money stored as `Long` *minor units* (exact paise/cents); never floating point. The active currency's symbol is shown, derived from the chosen country/locale.

## 2. Roadmap (context — most of this is NOT in this spec)

| Layer | Slices | Notes |
|---|---|---|
| **0 Foundation** *(this spec)* | scaffold + architecture + core domain + Room store + M3 theming + manual CRUD | walking skeleton + test data |
| 1 Ingest | UPI exports → SMS/RCS → bank PDF | producers; structured-first |
| 2 Intelligence | tag/categorize engine → recurring detect → budget engine (monthly + rolling 3m/6m/1y/custom) → savings + investment goals | consumers |
| 3 Output | export (interop) → insights + viz → on-device AI chat | AI last |

**Out of scope for Foundation (named, with hooks left in place):** all parsers, budget *math* (rolling-window computation, progress), recurring detection, insights/visualizations, export *implementation*, AI chat. The schema and screens leave hooks (`source`, `externalRef`, budget scope, shared editor, More→Export stub) so later slices need no migrations or rework.

## 3. Tech stack (decided)

| Concern | Choice |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 (incl. Expressive type/shape/motion tokens) |
| Modules | Light multi-module: `:app`, `:core`, `:design`. Add `:feature:*` / `:parser:*` as the roadmap reaches them. |
| DI | Hilt (compile-time graph; wiring errors fail at build) |
| Persistence | Room (KSP), SQLite under the hood |
| Async | Coroutines + Flow; `StateFlow` for UI state |
| Navigation | Navigation-Compose, type-safe routes (`@Serializable` destinations) |
| Presentation | UDF / MVI-lite: ViewModel exposes immutable `UiState` `StateFlow` + handles `Event`s. No MVI framework. |
| Prefs | DataStore (Preferences) for theme/currency/locale (single-row settings) — not a Room table |
| Build | Gradle Kotlin DSL + version catalog (`libs.versions.toml`) + convention plugins |
| SDK | minSdk 26, targetSdk latest stable; on-device AI (later) gates at runtime |
| Color | `material-color-utilities` (HCT) for seed→scheme generation |

Exact library versions pinned in the build setup (version catalog) at implementation time, latest stable.

**Footprint:** minimal dependencies; R8 + resource shrinking for release; vector (not raster) icons; `Long` rowid PKs; no per-row wrapper objects. Target a small APK and low heap. Measure before optimizing further — no premature optimization.

## 4. Architecture

### Module graph (dependencies point downward; no cycles)

```
:app   ─→ :core
  │    ─→ :design
:design (Compose + M3 only; no :core)
:core  (Room, Coroutines, DataStore; no Android UI)
```

- **`:core`** — the spine. Room entities (which double as domain models — no separate mapper layer; see §6), DAOs, the database, repository interfaces + implementations, DataStore prefs, domain logic (validation, `Money`, seeders). Kept free of Compose/UI. Internal packages: `model/`, `db/` (entities, daos, converters), `repository/`, `prefs/`, `domain/` (pure logic).
- **`:design`** — the design system: `ThemeSpec`, `ThemeGenerator`, color schemes, typography/shape/motion tokens, AMOLED transform, and reusable Compose components (`TallyScaffold`, `MoneyText`, `AmountKeypad`, `CategoryChip`, account card, segmented control, pickers). Depends only on Compose + M3. No knowledge of `:core` types.
- **`:app`** — screens (Compose), ViewModels, navigation graph, Hilt setup, DI wiring. Composes `:core` data into `:design` components.

Foundation keeps ViewModels + screens in `:app`; feature modules (`:feature:*`) get extracted later as the app grows. Stated now so the boundary is intentional.

### UDF pattern

Each screen: a `ViewModel` exposing `val uiState: StateFlow<XxxUiState>` (immutable data class) and a single `onEvent(event: XxxEvent)` entry point. Repositories expose `Flow`s; ViewModels combine + map them into `UiState`. No state mutation from the UI except through events. This makes ViewModels trivially testable with Turbine.

### Money

A **zero-cost value class** over a `Long` of minor units (the currency's smallest unit — paise for INR, cents for USD):

```kotlin
@JvmInline value class Money(val minor: Long)   // compiles to a bare `long`: no object, no heap, no GC
```

`@JvmInline` erases the wrapper — at runtime it *is* a primitive `long`, so it stays within the lean/primitives goal. The win is compile-time type-safety: a timestamp or count can't be passed where money is expected, and money math/formatting hang off the type. `₹12.34` → `Money(1234)`. `Double` is never used (binary float can't hold `0.10` exactly → sums drift).

Persisted in Room via a `TypeConverter (Money ↔ Long)`, so columns stay `INTEGER` and entities hold `Money` directly — **no mapper layer**. Define only the operators needed (`plus`, `minus`, `compareTo`).

A pure `CurrencyFormatter` renders/parses `Money` using the active currency + locale from prefs:

- fraction digits come from the currency (INR/USD = 2, JPY = 0, KWD = 3) → non-2-decimal currencies work with no special-casing;
- the **symbol** (₹, $, €, ¥) is derived via `Currency.getInstance(code).getSymbol(locale)`, not hard-coded.

All amounts (`Transaction.amountMinor`, `Account.openingBalanceMinor`, `Budget.amountMinor`) are `Money`.

## 5. Data model (approved ERD)

IDs are **`Long` `INTEGER PRIMARY KEY`** (SQLite `rowid` alias): smallest, fastest to index/join, zero allocation — the lean choice for a single-user local DB. Parser dedup (later) keys off `externalRef` + content, not the PK, so sequential IDs are fine. *(If you ever want opaque, globally-unique, export-stable IDs — e.g. multi-device sync — switch to time-ordered **UUIDv7 stored as a 16-byte `BLOB`**, which keeps index locality unlike random UUIDv4. Avoid UUIDv4-as-TEXT: 36 bytes/row + fragmented indexes. Use rowid now; revisit only if sync arrives.)* Enums stored as `TEXT` via Room `TypeConverter`s. All money columns `INTEGER` (a `Money` value class persisted as its `Long` minor units via a `TypeConverter`). Timestamps are epoch-millis `INTEGER`.

### Enums

- `AccountType` = `BANK` · `CREDIT_CARD` · `CASH` · `WALLET` → `class` derived: `ASSET` / `LIABILITY` (`CREDIT_CARD` = liability)
- `TxnType` = `EXPENSE` · `INCOME` · `TRANSFER`
- `CardNetwork` = `VISA` · `MASTERCARD` · `RUPAY` · `AMEX` · `OTHER` (no `CardKind` — `Card` rows are always debit; credit cards are `CREDIT_CARD` accounts)
- `CategoryKind` = `EXPENSE` · `INCOME`
- `BudgetKind` = `SPENDING` · `SAVINGS`
- `BudgetScope` = `ALL` · `CATEGORIES` · `MANUAL`
- `BudgetPeriod` = `MONTHLY` · `ROLLING` · `CUSTOM`
- `TxnSource` = `MANUAL` · `SMS` · `RCS` · `PDF` · `UPI_IMPORT` (Foundation writes `MANUAL` only)

### Entities

**Account** — `id` (PK), `name`, `type`, `openingBalanceMinor`, `icon`, `color`, `archived`; credit-card-only nullable: `creditLimitMinor`, `statementDay`, `dueDay`, `last4`, `network`, `issuerBank`. A **credit card is its own `CREDIT_CARD` account** — it does *not* require a bank account (matches: you can hold credit cards without an account at that bank). Its balance is the outstanding due; `issuerBank` is just a label.

**Card** — `id` (PK), `accountId` (FK→**BANK** Account, **mandatory**), `last4`, `network`, `label`. The `Card` table is **debit cards only** — a debit card always draws from a bank account (mandatory). Credit cards are not rows here; they are `CREDIT_CARD` accounts (above). A bank account may have several debit cards. (Later SMS parser matches "card xx1234" → a `Card` row or a `CREDIT_CARD` account's `last4`.)

**Category** — `id` (PK), `parentId` (FK→Category, null = top level; **max 2 levels**), `name`, `kind`, `icon`, `color`, `sortOrder`, `archived`.

**Transaction** (`txn`) — `id` (PK), `type`, `amountMinor`, `accountId` (FK, source), `toAccountId` (FK, null unless `TRANSFER`), `cardId` (FK, null), `categoryId` (FK, null = uncategorized), `timestamp`, `merchant`, `note`, `source`, `externalRef` (null; dedup/audit hook for parsers), `createdAt`, `updatedAt`. Index on `timestamp`; index on `accountId`.

**Budget** — `id` (PK), `name`, `kind`, `scope`, `side` (`EXPENSE`/`INCOME`, used for `ALL` scope), `amountMinor` (limit for SPENDING, target for SAVINGS), `period`, `rollingMonths` (null unless `ROLLING`), `startDate`/`endDate` (null unless `CUSTOM`), `archived`. *(Definition only in Foundation; progress math is Layer 2c.)*

**BudgetCategory** (join, `scope=CATEGORIES`) — `budgetId` (FK), `categoryId` (FK); composite PK.

**TransactionBudgetTag** (join, `scope=MANUAL` + overrides) — `transactionId` (FK), `budgetId` (FK), `included: Boolean` (`true` = force-in, `false` = force-exclude); composite PK. One join serves both manual membership and overrides on ALL/CATEGORIES budgets.

**Tag** — `id` (PK), `name`, `color`. **TransactionTag** (join) — `transactionId` (FK), `tagId` (FK); composite PK.

### Relationships

**Notation:** `1` = exactly one · `0..1` = optional (zero or one) · `*` = many. So `A 1—* B` = each B has exactly one A, an A has many B; `A 0..1—* B` = each B has zero-or-one A (nullable link); `A *—* B` = many-to-many (join table).

`BankAccount 1—* Card` (debit) · `Account 1—* Transaction` (source) · `Account 0..1—* Transaction` (transfer dest) · `Card 0..1—* Transaction` · `Category 0..1—* Category` (parent→child) · `Category 0..1—* Transaction` · `Budget *—* Category` · `Budget *—* Transaction` (include/exclude) · `Tag *—* Transaction`.

### Settings (DataStore, not Room)

`currencyCode` (single-currency), `locale`, and theme prefs (see §6): `themeMode`, `useDynamicColor`, `presetId`/`customSeed`, `amoled`, `contrast`.

### Seed data

On first run, `CategorySeeder` inserts a default editable taxonomy (e.g. Food→{Groceries, Dining, …}, Transport, Bills, Shopping, Health, Entertainment; Income→{Salary, Interest, …}). Idempotent.

### Migrations

`room.schemaLocation` exports schema JSON; migrations covered by `MigrationTestHelper` tests. Foundation ships schema v1.

## 6. Domain decisions & validation

- **No separate mapper layer.** Room `@Entity` data classes serve as domain models (KISS). Pure domain logic (validation, money, period math later) lives in `:core/domain` as functions/use-cases operating on these types. Revisit only if persistence concerns leak.
- **Validation rules** (enforced in domain before persist; unit-tested):
  - `amountMinor > 0`.
  - `TRANSFER` requires `toAccountId != null && toAccountId != accountId`, and `categoryId == null`.
  - `EXPENSE`/`INCOME` require `toAccountId == null`.
  - A `Card` (debit) must reference a `BANK` account; credit cards are `CREDIT_CARD` accounts, never `Card` rows.
  - If `Transaction.cardId != null`, the card's `accountId` must equal the transaction's `accountId` (debit spend from that bank account). Credit-card spends set `accountId` = the `CREDIT_CARD` account and leave `cardId` null.
  - `Category.parentId`’s parent must itself be top-level (enforce 2-level max).
  - A `SPENDING` budget’s `side` is `EXPENSE`; `SAVINGS` may track `INCOME`/contributions.
- **Uncategorized** is represented by `categoryId == null` (no magic row), surfaced in UI as “Uncategorized.”

## 7. Theming system

### Model

```kotlin
sealed interface ThemeSpec {
  data class Seed(val seedArgb: Int) : ThemeSpec          // MCU generates tonal palette
  data class Explicit(val light: ColorScheme,             // hand-authored palettes
                      val dark: ColorScheme) : ThemeSpec
}
```

- **Sources:** Dynamic (Material You, Android 12+); **Seed presets** — Forest, Ocean, Grape, Sunset, Rose, Mono; **Explicit presets** — Gruvbox (light+dark), Catppuccin (Latte+Mocha), authored from their canonical hexes mapped to M3 roles; **Custom** — user-picked seed (`Seed`).
- **`ThemeGenerator`** (pure, in `:design`): `(ThemeSpec, mode, contrast) → ColorScheme`. Seed specs use `material-color-utilities` (HCT) at the requested contrast (`standard`/`medium`/`high`). Explicit specs return their authored scheme (contrast `standard`; medium/high may be added later).
- **Modes:** `Light` / `Dark` / `System`, plus **AMOLED** — a transform applied to any *dark* scheme overriding surface/background roles to true black (`#000`).
- **Contrast:** standard / medium / high are in scope (generated for seed specs). Not mocked in brainstorm; UI exposes a selector.
- **Default:** Dynamic when supported (Android 12+), else the **Grape** preset.
- **Persistence:** all theme prefs in DataStore; applied at the Compose root via a `TallyTheme` composable.

### Testability

`ThemeGenerator` is a pure function → unit tests assert role values for known seeds. **Roborazzi** screenshot tests render representative screens across a theme × mode matrix to catch contrast/regression issues.

## 8. Navigation & screens

- **Design language:** Material 3 Expressive hybrid — expressive where it draws the eye (hero balance, accent FAB, big amount entry), restrained where you read/work (lists, forms).
- **Bottom nav:** Home · Accounts · Budgets · More, with a center **＋ FAB** (add transaction). (Insights tab deferred to Layer 3.)
- **Screens (Foundation):**
  - **Home** — expressive hero (month, left-to-spend, progress), horizontal account cards, recent transactions.
  - **Add/Edit Transaction** — amount-first big number + custom `AmountKeypad`; type segmented (Expense/Income/Transfer; Transfer swaps Account→From/To and hides Category); field rows for account(+card), category›subcategory, datetime, note; chips for `+ Tag` and `+ Budget/goal` (MANUAL-scope assignment). **This same editor is reused by later parsers for review/fix → one code path.**
  - **Transactions list** — all transactions, filter/search.
  - **Accounts** — list + detail + add/edit form.
  - **Category manager** — 2-level tree, add/edit/reorder/archive.
  - **Budget list + create/edit form** — definition only (no progress math yet).
  - **Tag manager.**
  - **Settings** — theme picker (mode, dynamic toggle, preset grid, custom seed, AMOLED, contrast), currency, locale.
  - **More** — Categories, Tags, Settings, Export *(Export = Layer 3; stub/disabled entry now)*.

## 9. Component / unit inventory (isolation)

Each unit has one purpose, a clear interface, and is independently testable:

- `Money` (zero-cost `@JvmInline value class` over `Long` minor units) + `CurrencyFormatter` (pure: `Money` ↔ display, symbol + fraction digits from currency/locale).
- `ThemeGenerator` (pure: spec→scheme), `AmoledTransform` (pure), preset registry.
- `:design` components: `TallyScaffold`, `MoneyText`, `AmountKeypad`, `SegmentedTypeSelector`, `CategoryChip`, `AccountCard`, `TransactionRow`, pickers (account, category, datetime), `ColorSchemePicker`.
- `:core` repositories (one per aggregate): `AccountRepository`, `CardRepository`, `CategoryRepository`, `TransactionRepository`, `BudgetRepository`, `TagRepository`, `SettingsRepository` — interfaces in `:core`, Room/DataStore-backed impls.
- `CategorySeeder`, transaction validation use-cases.
- One ViewModel per screen, each with an immutable `UiState` + `onEvent`.

## 10. Error handling

- Repositories return domain `Result`/sealed outcomes for fallible writes; reads are `Flow`. Validation failures surface as typed errors mapped to UI messages (snackbar/inline field errors).
- DB constraints (FKs, composite PKs, NOT NULL) enforce integrity; `ON DELETE` rules defined per relationship (e.g. deleting an Account is blocked/soft via `archived` rather than cascading transactions).
- UI handles loading / empty / error states explicitly for every screen (empty home, no accounts yet, etc.).

## 11. Testing strategy (TDD)

Tests first, per unit. Stack: **JUnit4 + Google Truth + MockK + Turbine + Robolectric + Roborazzi**.

- **Pure/domain** (`:core/domain`, `:design` generators, `MoneyFormatter`, validation): JVM unit tests.
- **DB** (`:core`): Room in-memory DAO tests; `MigrationTestHelper` migration tests against exported schema.
- **Repositories:** against in-memory Room + fake DataStore.
- **ViewModels** (`:app`): Turbine on `UiState` `StateFlow`; MockK for repositories.
- **Compose UI:** `createComposeRule` + semantics for key flows (add transaction, switch theme).
- **Screenshot:** Roborazzi over a representative theme × mode matrix for Home, Add-Txn, Settings — guards the whole theming system.

## 12. Assumptions

- Single currency app-wide (from Settings); multi-currency explicitly out of scope.
- Android 12+ gets dynamic color; older devices fall back to Grape.
- Gruvbox/Catppuccin use their canonical community palettes mapped to M3 roles.
- Visual mockups from the brainstorm live under `.superpowers/brainstorm/.../content/` (gitignored) for reference.

## 13. Definition of done (Foundation)

- All entities + DAOs + repositories implemented, with migration test (schema v1).
- Theming system: dynamic + 6 seed presets + Gruvbox + Catppuccin + custom seed; Light/Dark/System + AMOLED; contrast selector; default dynamic→Grape; persisted; screenshot-tested.
- Manual CRUD working end-to-end for account, card, category, tag, transaction (incl. transfer), and budget *definition*.
- Navigation shell (bottom nav + FAB + More) wired.
- Test suites green; TDD followed throughout.
