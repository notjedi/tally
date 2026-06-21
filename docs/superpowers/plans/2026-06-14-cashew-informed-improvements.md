# Cashew-Informed Improvements — Backlog + Polish Round

**Date:** 2026-06-14
**Source:** multi-agent research of Cashew (jameskokoska/Cashew) + buckwheat / Cashiro / pennywiseai, audited against the current app.

## Verdict

Foundation (Layer 0) is complete + polished (MaterialKolor theming, 8 presets + AMOLED/contrast/palette-style/dynamic, Manrope, expressive shapes, reskinned screens). The biggest **design** gap vs Cashew/buckwheat is **motion + haptics** — there is *zero* animation/Canvas/SharedTransition/haptic code in main source; every number/balance/progress renders statically. The biggest **functionality** gap is that the app is a clean manual ledger missing every intelligence/output layer. Several pre-wired affordances exist with no UI (custom accent seed, hero `progress`/trailing slots, `setLocale`).

---

## Backlog — Design refinements (prioritized)

| Item | Pri | Effort | Notes |
|---|---|---|---|
| Custom accent color picker (hex + HSV) in `ThemePicker` | high | M | **Pre-wired:** `customSeedArgb` already threads through `ThemeOptions`→`resolveColorScheme`; `SettingsViewModel` already calls `setCustomSeed`. Only UI missing. |
| Animate hero/balance numbers (rolling/AnimatedContent) | high | M | No motion anywhere. Gate behind an effects pref. |
| Haptics on keypad / segmented / chips | high | S | `LocalHapticFeedback`; gate behind effects pref. |
| Surface Settings: locale dropdown, animations toggle, number-format | med | M | `setLocale` exists, never called; add an effects pref + decimal/grouping pref (`CurrencyFormatter` already derives fraction digits). |
| Fix dead `AmountKeypad` decimal key (reads as broken) | low | S | Minor-unit entry needs none — hide it (`showDecimal` param). |
| Category emoji/icon on colored tile (`TransactionRow`, pickers) | low | M | `CategoryEntity` already has `icon`+`color`. |
| Budget/balance progress animation + confetti on completion | med | M | After budget-progress math lands; hero `progress` slot already exists. |
| `SharedTransitionLayout` row/card→detail, FAB→editor | med | L | **Highest-risk** (experimental API, touches nav + many components + all Roborazzi baselines). Sequence AFTER cheap per-element motion proves out. |
| Reorderable / section-toggle Home dashboard | med | L | Persist ordered+enabled sections in DataStore; long-press edit mode. |

## Backlog — Functionality gaps (mapped to roadmap layers)

| Item | Layer | Pri |
|---|---|---|
| Budget progress + period computation (pure `:core`, mirror `AccountBalance.kt`) | 2 intelligence | high |
| Charts + insights (pie/bar/line + calendar + GitHub-style heatmap) — needs a 5th nav slot | 2 intelligence | high |
| CSV/JSON **export** (wire the greyed `Export "Soon"` row in `MoreScreen`) | 3 output | high |
| Full-DB backup/restore (round-trippable JSON/SQLite via SAF) *(critique add)* | 3 output | high |
| Auto-categorization / "Custom Titles" (rules table; precursor to SMS parser) *(critique add)* | 2 intelligence | med |
| Recurring txns + subscription tracking (Room migration + scheduler + reminders) | 2 intelligence | med |
| Swipe-to-edit/delete + long-press multi-select | foundation-polish | med |
| SMS/RCS auto-parsing (parser module + rules engine + review screen + permission) | 1 parsers | med |
| Biometric app lock (`BiometricPrompt`, Settings toggle) | foundation-polish | med |
| CSV **import** (split from export — harder: mapping/resolution/dedup/validation) *(critique)* | 3 output | med |
| Per-account currency + display → live FX *(critique: L, multi-table migration; `Money` carries no currency tag, `AccountBalance` would silently sum mixed currencies)* | 2 intelligence | med |
| Calendar view (per-day activity, distinct from heatmap) *(critique add)* | 2 intelligence | low |
| Receipt/photo attachments (table + picker + migration) | foundation-polish | low |
| Home-screen Glance widget + quick-add shortcut + deep-link App Links *(critique add)* | 3 output | low |
| Debts/loans tracking | 2 intelligence | low |
| On-device AI chat — **cut-candidate** *(critique: large ML dep for questionable ROI on a manual ledger; mark optional)* | 3 output | low |

---

## Immediate execution: "Cashew Polish Round"

Scope: the pre-wired, no-migration design/interaction wins that finish the polish arc with Cashew/buckwheat feel. All `:design` + `:app`, no schema changes.

> **Build rules:** `--console=plain` on every gradle call; commit per task; do NOT run screenshot record/verify (controller re-records foreground after). Gate is `:app:assembleDebug` + touched unit tests green.

- [ ] **Task 1 — Effects pref + CompositionLocal.** Add `animations: Boolean = true` to `:core` `Settings` + DataStore (`SettingsRepository.setAnimations`). In `:design`, add `LocalExpressiveEffects` (`staticCompositionLocalOf { true }`); provide it from `TallyTheme` (new `effects: Boolean = true` param). `:app` `MainActivity`/`TallyTheme` call site passes `settings.animations`. TDD the repo setter + mapper.
- [ ] **Task 2 — Custom accent color picker.** In `ThemePicker.kt`, add a "Custom" section: a hex `OutlinedTextField` (parse `#RRGGBB`) + a simple HSV wheel/sliders → `onChange(options.copy(customSeedArgb = argb))`; show the current custom swatch as selected. Persisted path already exists (`SettingsViewModel.onThemeChange` → `setCustomSeed`). Screenshot it.
- [ ] **Task 3 — Haptics.** Wire `LocalHapticFeedback` into `AmountKeypad` key presses, `SegmentedSelector` selection, `CategoryChip`/`FilterChip` taps — only when `LocalExpressiveEffects.current`. Interaction tests stay green.
- [ ] **Task 4 — Animated numbers.** In `HeroBalanceCard` + `MoneyText`, wrap the amount in `AnimatedContent` (slide+fade on change) when `LocalExpressiveEffects.current`, else static. Keep the auto-size behavior.
- [ ] **Task 5 — Decimal key.** Add `showDecimal: Boolean = true` to `AmountKeypad`; `AddEditTxnScreen` passes `false` (minor-unit entry). Hide/blank the cell when false.
- [ ] **Task 6 — Settings rows.** `SettingsScreen` adds: language dropdown (`onLocaleChange` → `setLocale`), an "Animations & haptics" switch (→ `setAnimations`), and a number-format/decimal toggle (grouping). Wire through `SettingsViewModel`.
- [ ] **Task 7 — Verify.** Controller re-records Roborazzi baselines + runs full `:app`/`:core` tests + assemble foreground; eyeball custom-picker + keypad.

Deferred (next rounds, in priority order): budget-progress math → charts/insights (+nav slot) → CSV export + backup/restore → recurring → swipe/multi-select → auto-categorize → SMS parser → biometric → multi-currency → widgets/deep-links → AI (optional).

---

## Cashew/Cashiro Redesign Round — SHIPPED (2026-06-14)

Plan: `2026-06-14-cashew-redesign-build.md`. All KISS, zero new deps.

- ✅ Home account-tap → AccountDetail (`89205e2`); light-mode status bar contrast (`35743b9`).
- ✅ **Rich emoji category taxonomy** — 13 expense + Income, 2-level, emoji in `CategoryEntity.icon`, child colors inherited; hidden archived "Transfer" (`c814db2`).
- ✅ **Unified BrandLogo** — `:core BrandRegistry` (name→brand-color, normalized substring + cred-guard) + `:design BrandLogo` (brand-colored monogram / emoji tile). Wired into AccountCard, account/category pickers, TransactionRow, account detail (`35a7f7a`).
- ✅ **Add-transaction redesign** — animated amount, bank-logo / emoji-disc field rows + chevron, emoji-grid category picker, logo account picker, sticky morphing CTA (`38a6048`).
- ✅ **Budget-form redesign** — human-labeled enums, shared accent amount + keypad (VM now minor-unit AmountInput), DateTimePicker chips (killed the epoch-ms fields), section cards, tonal stepper, emoji category chips, sticky CTA (`5e5c52b`).
- ✅ **Chip-overuse cut** — category *selection* moved from chip-walls to an emoji grid + rich field rows; chips now reserved for multi-select (budget categories) + the transactions type-filter, where they're the right component.

### New deferred items (from this round)

| Item | Pri | Notes |
|---|---|---|
| **Real brand-logo IMAGE assets** (banks + merchants) | med | Replace monograms with curated **simple-icons CC0 vectors** + downscaled WebP for gaps; drop into `BrandRegistry`'s (future) name→drawable map. **BLOCKED on a per-mark license audit**: repo is GPL-3.0 and brand logos are trademarks (nominative use only) — each mark's redistribution terms must be checked, plus an About/Licenses NOTICE. Monogram is the safe v1; this is the enrichment. |
| **Category emoji on TransactionRow** | low | Rows currently show the brand monogram (or merchant initial). To also show the category emoji + true category color, join transactions→categories in Home/Transactions/AccountDetail VMs and populate `TxnRowUi.leadingEmoji`/`leadingColor` (TransactionRow already accepts `emoji`). |

### Follow-up: full Cashiro taxonomy adopted (2026-06-14)

Per user request ("pick all sub categories from cashiro"), the default seed is now **Cashiro's complete taxonomy** — 33 expense groups + Income (~215 subcategories, India/UAE brands included), each with a faithful emoji + color, plus a hidden reserved Transfer group. The earlier "defer India/UAE brands to a locale pack" plan is superseded. A **version-gated re-seed** (`SEED_VERSION` + `Settings.categorySeedVersion`) replaces stale defaults on existing installs (txn.categoryId → SET_NULL, budget links → CASCADE, so no data loss). Emoji now renders on the Categories screen (was missing the `emoji=` arg). A few of Cashiro's duplicate red/blue category colors were nudged to distinct hues for tile contrast.
| Budget-progress `:core` math + progress card | high | Prerequisite for the "X left of Y + Today marker" card; mirror `AccountBalance.kt`. (Kept out of the redesign per scope.) |
