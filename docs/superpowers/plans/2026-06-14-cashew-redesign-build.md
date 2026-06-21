# Cashew/Cashiro Redesign — Build Plan

**Date:** 2026-06-14 · derived from 2 research workflows (Cashew/buckwheat screenshots, Cashew+Cashiro taxonomies, bank+merchant logo sourcing) + adversarial critique.

**Guardrails (KISS):** zero new deps (Compose + Material3 + material-kolor only; **no Coil, no charts lib**). Emoji-as-icon (stored in existing `CategoryEntity.icon`) → no asset bundle, no migration. Reuse existing components (`AmountKeypad`, `SegmentedSelector`, `CategoryChip`, `MoneyText`/`HeroBalanceCard` motion via `LocalExpressiveEffects`, `DateTimePicker`, `AccountPickerSheet`, `CategoryPickerSheet`). Money stays minor-unit `Long`/`AmountInput`, never Float. No schema migrations (entities already have the fields). **Cut chip overuse**: category *selection* moves from chip-walls → emoji grid; rich field-rows replace settings-list rows; keep segmented only for ≤4 mutually-exclusive options.

**Build rules:** `--console=plain`; commit per task; gate on `:app:assembleDebug` + touched unit tests; controller re-records Roborazzi baselines (don't record/verify inline).

**Done already (this session):** Home account-tap → AccountDetail (`89205e2`); light-mode status bar (`35743b9`).

---

## Chunk 1 — Category taxonomy + seeder (`:core`)

Rewrite `core/.../domain/CategorySeeder.kt` to the merged emoji taxonomy. Store emoji in `CategoryEntity.icon`; **set `color` on every child too** (inherit parent color — current seeder leaves children color=0/transparent, which would make the new emoji tiles transparent). Keep exactly 2 levels. Add a reserved **hidden `Transfer` 🔁 category** (`archived = true`) so transfers stay out of analytics. Mark seed idempotent (existing `count()>0` guard).

**Top-level taxonomy (emoji · subcategories):**
- **Food & Dining** 🍽️ — Restaurants 🍴, Fast Food 🍔, Coffee & Tea ☕, Bars & Drinks 🍻, Takeout & Delivery 🥡, Snacks 🍪
- **Groceries** 🛒 — Supermarket 🛒, Fruits & Vegetables 🥦, Meat & Seafood 🥩, Bakery 🥖, Dairy 🥛, Household 🧴
- **Transport** 🚌 — Fuel ⛽, Public Transit 🚆, Taxi & Rideshare 🚕, Parking 🅿️, Tolls 🛣️, Maintenance 🔧
- **Shopping** 🛍️ — Clothing 👕, Electronics 📱, Home & Furniture 🛋️, Books & Media 📚, Cosmetics 💄, Online 📦
- **Bills & Utilities** 🧾 — Rent 🏠, Electricity 💡, Water 🚰, Gas 🔥, Internet 🌐, Phone 📞, Subscriptions 🎬, Bank Fees 🏦
- **Entertainment** 🍿 — Movies & Shows 🎬, Games 🎮, Music 🎵, Events 🎫, Hobbies 🎨, Sports ⚽
- **Health & Medical** 💊 — Pharmacy 💊, Doctor 🩺, Hospital 🏥, Dental 🦷, Lab Tests 🧪, Insurance 🛡️
- **Personal Care** 💇 — Haircut 💇, Skincare 🧴, Spa & Salon 💅, Grooming 🪒
- **Fitness** 🏋️ — Gym 🏋️, Sports ⚽, Classes 🧘, Equipment 🏀, Nutrition 🥗
- **Travel** ✈️ — Flights ✈️, Hotels 🏨, Activities 🎡, Local Transport 🚖, Visas 🛂
- **Education** 🎓 — Tuition 🎓, Courses 📖, Books 📚, Fees 🏫
- **Gifts & Donations** 🎁 — Gifts 🎁, Charity 🤝, Donations 💝
- **Miscellaneous** 📋 — Other 📋, Fees 💳, Cash Withdrawal 💵
- **Income** 💰 (kind=INCOME) — Salary 💵, Freelance 💻, Business 🏢, Bonus 🎉, Interest 🏦, Investments 📈, Refunds ↩️, Gifts Received 🎁, Other 📋
- **Transfer** 🔁 (kind=EXPENSE, `archived=true`, no children) — reserved/hidden

**Test fix (REQUIRED):** `CategorySeederTest.kt` hard-asserts top-level "Food" with children "Groceries"/"Dining". Update: top-level is now **"Food & Dining"**, **Groceries is a separate top-level**, and `foodCategoryHasChildren` → "Restaurants"/"Fast Food". Keep the idempotency test. Add an assertion that a child carries a non-zero `color` (guards the transparent-tile bug).

---

## Chunk 2 — Unified `BrandLogo` system (`:core` registry + `:design` component)

**`core/.../domain/BrandRegistry.kt`** (pure, unit-tested): `resolve(name: String?): BrandLogoSpec`.
- `normalize(name)` = lowercase, trim, strip SMS noise (`upi/`, `pos `, trailing `*1234`, `@okhdfcbank`, ` pvt ltd`, digits).
- Alias map `Map<String, BrandColor>` (brand key → brand hex). Resolution: exact key → else longest-key-first `contains` match → else null. Keep Cashiro's `cred`-vs-`credit` guard.
- Brand-color table for the common merchants/banks (colors are NOT trademarks — safe): Zomato `#E23744`, Swiggy `#FC8019`, Blinkit `#F8CB46`, Zepto `#7C3AED`, PhonePe `#5F259F`, Paytm `#00BAF2`, GPay `#4285F4`, CRED `#0E0E0E`, Amazon `#FF9900`, Flipkart `#2874F0`, Netflix `#E50914`, Spotify `#1DB954`, Uber `#000000`, Ola `#CBF26C`, HDFC `#004C8F`, ICICI `#AE282E`, SBI `#22409A`, Axis `#97144D`, Kotak `#003874`, etc. (+ aliases: "state bank"→sbi, "amex"→amexcolor…).
- `BrandLogoSpec = Monogram(initials, color)` for now; structure leaves room for a future `Drawable(resId)` variant.

**`design/.../components/BrandLogo.kt`**: `@Composable fun BrandLogo(name: String?, modifier, size: Dp = 40.dp, fallbackColor: Color? = null)`.
- v1 renders the **monogram**: a `size` rounded-square (`shapes` 15.dp, matching `TransactionRow`) filled with the resolved brand color (or `fallbackColor`, or a hashed-from-name palette color), with the 1–2 initials in a contrasting bold `MoneyText`-style label. Domain-free (takes `String?` + `Color`), matching the `:design` convention. Roborazzi-tested.
- **Real logo images = follow-up** (backlog): drop curated **simple-icons CC0 vectors** (Zomato/Swiggy/PhonePe/Paytm/banks/Netflix/Uber…) + downscaled WebP for gaps into the registry's (future) resId map, with a trademark/nominative-use NOTICE in an About/Licenses screen. **Not in this build** (GPL-repo + trademark audit needed; monogram is the safe, KISS v1).

**Wire it:** `AccountCard` (`:design`) gains a leading `BrandLogo` slot → add `brandName`(issuerBank ?: name) to `AccountRowUi` + map in `HomeViewModel` (re-baselines `AccountCardTest`). Also render in `AccountPickerSheet` rows, `AccountDetail` header, and `TransactionRow` (add `brandName: String?` to `TxnRowUi`/`AccountTxnRowUi` + map in `HomeViewModel`/`TransactionsViewModel`/`AccountDetailViewModel`).

---

## Chunk 3 — Add-Transaction redesign (`:app`)

`AddEditTxnScreen.kt` + `AddEditTxnViewModel`/`UiState`:
- **Amount block**: replace the hand-rolled `BasicText` with `MoneyText`-style `AnimatedContent` (reuse `LocalExpressiveEffects` motion); `₹0` placeholder at `onPrimary` α0.6 when amount==0. Keep the primary accent `Surface`.
- **Selected-category header**: 56dp circular `Surface` tinted `Color(categoryColor)` holding `Text(categoryIcon ?: "🏷️")` + `categoryName`. Add `categoryColor: Int` + `categoryIcon: String?` to `AddEditTxnUiState`; populate in **all 3** VM derivation sites (live ~L86, edit-load ~L127, `SetCategory` ~L186). Hidden for TRANSFER.
- **Category picker → emoji grid**: `CategoryPickerSheet` leaf view = `LazyVerticalGrid(Adaptive(72.dp))` of colored rounded-square tiles (`Color(category.color)`) with `Text(emoji,24sp)` + name `labelSmall`. Keep the 2-level drill. **(reduces chip overuse — this was a candidate for chips; grid is better.)**
- **Account field row** shows `BrandLogo(account)`; field rows get a leading slot + trailing chevron + `AnimatedVisibility` on type-conditional rows.
- **Morphing CTA**: bottom `Button` whose label/enabled derive from completeness (no account → "Select account" disabled; amount==0 → "Enter amount" disabled; else "Add transaction"). Disabled during async save.
- **Keypad**: keep `showDecimal=false`; swap "⌫" glyph for `Icons.AutoMirrored.Filled.Backspace`.
- Re-baseline `AddEditTxnScreenshotTest`; `AddEditTxnViewModelTest` stays green if new fields default sensibly.

---

## Chunk 4 — Budget redesign (`:app`)

`BudgetFormScreen.kt` + `BudgetFormViewModel`/`UiState`:
- **Human-label enums** (stop rendering `.name`): `SegmentedSelector` fed title-cased labels (Spending/Categories/Monthly…).
- **Shared amount treatment**: replace the decimal `OutlinedTextField` with the **same accent `Surface` + `MoneyText` + `AmountKeypad(showDecimal=false)`** as the txn screen → switches the VM from `amountText`+`parseToMinor` to `AmountInput` (a real VM-contract change; mirror the txn VM; update `BudgetFormViewModelTest`).
- **Date picker (critical)**: delete the literal "Start date (epoch ms)"/"End date (epoch ms)" `OutlinedTextField`s; for CUSTOM period show two `AssistChip`s (calendar icon + formatted date) opening the existing `DateTimePicker`.
- **Category multi-select**: keep `FlowRow` of `CategoryChip` but show the category **emoji** as a leading glyph (`CategoryChip` gains optional `emoji: String?`). `AnimatedVisibility` on conditional sections. *(multi-select chips are appropriate here — keep.)*
- **Section cards**: group into tonal `Surface` sections (Basics / Scope / Period). **Rolling stepper**: `FilledTonalIconButton(Remove/Add)` clamped 1..24 + "months" suffix. **Sticky morphing CTA** in `Scaffold` bottomBar.
- Re-baseline `BudgetFormScreenshotTest`.

---

## Sequencing & exclusions

Order: **1 (seeder) → 2 (BrandLogo) → 3 (add-txn) → 4 (budget)**. 1 + 2 feed 3.
**Excluded from this batch** (separate PRs): swipe-to-edit/delete + long-press multi-select (orthogonal interaction-model change); budget-progress `:core` math + progress UI (prerequisite not built — mirror `AccountBalance.kt` first); custom-accent picker (already shipped); real brand-logo image assets (trademark audit); SharedTransitionLayout (experimental/high-risk); India/UAE category locale pack.
