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
