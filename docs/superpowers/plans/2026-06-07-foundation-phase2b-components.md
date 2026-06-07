# Foundation Phase 2b — Design Components (`:design`) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Build the reusable Compose UI components for tally in `:design` — dumb, parameterized widgets (no `:core` dependency) — plus a user-configurable palette style, all covered by Compose semantics tests and Roborazzi screenshots.

**Architecture:** Every component is a stateless composable taking primitives/strings/colors + callbacks (no domain types — `:design` must not depend on `:core`). Money/category/account data are passed in pre-formatted by `:app` later (Phase 4). Components live under `design/src/main/java/com/notjedi/tally/design/components/`.

**Tech Stack:** Kotlin 2.2.10, Compose BOM 2026.02.01 + Material 3, MaterialKolor, Robolectric + Roborazzi + Compose UI test (semantics).

> **REALITY NOTES:**
> - `:design` already has the theming engine (Phase 2a): `TallyTheme`, `ThemeOptions`, `Presets`, `resolveColorScheme`, tokens. Reuse them.
> - `:design` must NOT depend on `:core`. Components take `String`/`Long`/`Color`/callbacks only.
> - Idiomatic Kotlin + Compose: stateless composables, hoisted state, `@Immutable`/`@Stable` params, slot APIs, exhaustive `when`, trailing-lambda content slots.
> - Test each component two ways: a **semantics/interaction test** (clicks/callbacks via `createComposeRule`) where it has behavior, and a **Roborazzi screenshot** for appearance. Use `@RunWith(RobolectricTestRunner::class)`, `@GraphicsMode(NATIVE)`, `@Config(sdk=[34])`, and the existing `design/src/test/AndroidManifest.xml`.
> - Keypad/inputs are dumb: they emit events, hold no state.

---

## File Structure (`design/src/main/java/com/notjedi/tally/design/components/`)

| File | Component | API (params) |
|---|---|---|
| `MoneyText.kt` | `MoneyText` | `text: String, modifier, style, sign: AmountSign` |
| `AmountKeypad.kt` | `AmountKeypad` | `onDigit:(Char)->Unit, onDecimal:()->Unit, onBackspace:()->Unit, modifier` |
| `SegmentedSelector.kt` | `SegmentedSelector` | `options: List<String>, selectedIndex: Int, onSelect:(Int)->Unit, modifier` |
| `CategoryChip.kt` | `CategoryChip` | `label: String, color: Color, selected: Boolean, onClick:(()->Unit)?` |
| `AccountCard.kt` | `AccountCard` | `name: String, balance: String, accentColor: Color, onClick:(()->Unit)?` |
| `TransactionRow.kt` | `TransactionRow` | `merchant: String, subtitle: String, amount: String, leadingColor: Color, amountColor: Color, onClick:(()->Unit)?` |
| `TallyScaffold.kt` | `TallyScaffold`, `NavItem` | `items: List<NavItem>, selectedRoute: String, onSelect:(String)->Unit, onFab:()->Unit, content: @Composable (PaddingValues)->Unit` |
| `ThemePicker.kt` | `ThemePicker`, `PaletteStyleOption` | `options: ThemeOptions, dynamicSupported: Boolean, onChange:(ThemeOptions)->Unit` |
| (engine) `theme/ThemeOptions.kt`, `theme/TallyTheme.kt` | add `paletteStyle` | — |

---

## Task 1: User-configurable palette style (engine)

**Files:** Modify `theme/ThemeOptions.kt`, `theme/TallyTheme.kt`; Test `theme/SpecForStyleTest.kt`

- [ ] **Step 1: Failing test**
```kotlin
package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import com.materialkolor.PaletteStyle
import org.junit.Test

class SpecForStyleTest {
    @Test fun userStyleAppliesToColorSeedPresets() {
        val spec = specFor(ThemeOptions(presetId = "grape", paletteStyle = PaletteStyle.TonalSpot))
        assertThat((spec as ThemeSpec.Seed).style).isEqualTo(PaletteStyle.TonalSpot)
    }
    @Test fun userStyleAppliesToCustomSeed() {
        val spec = specFor(ThemeOptions(customSeedArgb = 0xFF112233.toInt(), paletteStyle = PaletteStyle.Expressive))
        assertThat((spec as ThemeSpec.Seed).style).isEqualTo(PaletteStyle.Expressive)
    }
    @Test fun monoStaysMonochromeRegardlessOfUserStyle() {
        val spec = specFor(ThemeOptions(presetId = "mono", paletteStyle = PaletteStyle.Expressive))
        assertThat((spec as ThemeSpec.Seed).style).isEqualTo(PaletteStyle.Monochrome)
    }
}
```
- [ ] **Step 2: Run → FAIL** (`paletteStyle` param doesn't exist).
- [ ] **Step 3: Add `paletteStyle` to `ThemeOptions`**
```kotlin
import com.materialkolor.PaletteStyle
// ...add field:
    val paletteStyle: PaletteStyle = PaletteStyle.Vibrant,
```
- [ ] **Step 4: Update `specFor` in `TallyTheme.kt`** to bake the user style into non-Monochrome seeds
```kotlin
import com.materialkolor.PaletteStyle

fun specFor(options: ThemeOptions): ThemeSpec {
    val base = when {
        options.customSeedArgb != null -> ThemeSpec.Seed(options.customSeedArgb)
        else -> (Presets.byId(options.presetId) ?: Presets.byId("grape")!!).spec
    }
    return if (base is ThemeSpec.Seed && base.style != PaletteStyle.Monochrome) {
        base.copy(style = options.paletteStyle)
    } else base
}
```
> No `resolveColorScheme` change needed — it already reads `spec.style`. No screenshot re-record needed (default stays Vibrant).
- [ ] **Step 5: Run → PASS;** also re-run existing `TallyThemeTest` → still green.
- [ ] **Step 6: Commit** `feat(design): make palette style a user setting (ThemeOptions.paletteStyle)`

---

## Task 2: MoneyText

**Files:** Create `components/MoneyText.kt`; Test `components/MoneyTextTest.kt`

- [ ] **Step 1: Failing screenshot/semantics test** — assert it renders the given text and applies sign color.
```kotlin
// MoneyTextTest: createComposeRule; setContent { TallyTheme { MoneyText("₹1,234", sign = AmountSign.NEGATIVE) } }
// compose.onNodeWithText("₹1,234").assertExists()
```
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement** — a styled `Text` with tabular figures; `AmountSign { NEUTRAL, POSITIVE, NEGATIVE }` maps to color (positive=tertiary/green-ish, negative=error, neutral=onSurface). Default style `MaterialTheme.typography.displaySmall`.
```kotlin
enum class AmountSign { NEUTRAL, POSITIVE, NEGATIVE }

@Composable
fun MoneyText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    sign: AmountSign = AmountSign.NEUTRAL,
) {
    val color = when (sign) {
        AmountSign.POSITIVE -> MaterialTheme.colorScheme.tertiary
        AmountSign.NEGATIVE -> MaterialTheme.colorScheme.error
        AmountSign.NEUTRAL  -> MaterialTheme.colorScheme.onSurface
    }
    Text(text, modifier, color = color, style = style, maxLines = 1)
}
```
- [ ] **Step 4: Run → PASS.** **Step 5: Commit** `feat(design): add MoneyText`

---

## Task 3: AmountKeypad

**Files:** Create `components/AmountKeypad.kt`; Test `components/AmountKeypadTest.kt`

- [ ] **Step 1: Failing interaction test**
```kotlin
// records callbacks; click "7" -> onDigit('7'); click "." -> onDecimal; click "⌫" -> onBackspace
// compose.onNodeWithContentDescription("digit 7").performClick(); assertThat(digits).containsExactly('7')
```
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement** — 3×4 grid (1-9, then `.` `0` `⌫`), big rounded keys, each with `Modifier.semantics { contentDescription = ... }` for testability. Stateless (emits events only).
```kotlin
@Composable
fun AmountKeypad(
    onDigit: (Char) -> Unit,
    onDecimal: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) { /* Column of 4 Rows; keys via a private Key(...) composable with weight(1f) */ }
```
- [ ] **Step 4: Run → PASS.** **Step 5: Commit** `feat(design): add AmountKeypad`

---

## Task 4: SegmentedSelector

**Files:** Create `components/SegmentedSelector.kt`; Test `components/SegmentedSelectorTest.kt`

- [ ] **Step 1: Failing interaction test** — render `["Expense","Income","Transfer"]`, selectedIndex 0; click "Income" → `onSelect(1)`.
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement** using M3 `SingleChoiceSegmentedButtonRow` + `SegmentedButton` (or a custom pill row if the M3 API isn't stable in this BOM — verify). Stateless.
```kotlin
@Composable
fun SegmentedSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
)
```
- [ ] **Step 4: PASS.** **Step 5: Commit** `feat(design): add SegmentedSelector`

---

## Task 5: CategoryChip

**Files:** Create `components/CategoryChip.kt`; Test `components/CategoryChipTest.kt`

- [ ] **Step 1: Failing test** — renders label; click fires `onClick`.
- [ ] **Step 2: FAIL → Step 3: Implement** — M3 `FilterChip`/`AssistChip` (or a pill) with a leading color dot (`color` param) + `label`. `selected` toggles container tint. `onClick` nullable (null = display-only).
- [ ] **Step 4: PASS. Step 5: Commit** `feat(design): add CategoryChip`

---

## Task 6: AccountCard

**Files:** Create `components/AccountCard.kt`; Test `components/AccountCardTest.kt`

- [ ] **Step 1: Failing test** — renders name + balance; click fires `onClick`.
- [ ] **Step 2: FAIL → Step 3: Implement** — tonal `Card` (M3 `surfaceContainer`), `name` (labelMedium, dimmed) over `balance` (titleLarge), small `accentColor` dot/stripe. Min width for horizontal-scroll row use.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(design): add AccountCard`

---

## Task 7: TransactionRow

**Files:** Create `components/TransactionRow.kt`; Test `components/TransactionRowTest.kt`

- [ ] **Step 1: Failing test** — renders merchant + subtitle + amount; click fires `onClick`.
- [ ] **Step 2: FAIL → Step 3: Implement** — `Row`: leading 32dp circle (`leadingColor`), column(merchant titleMedium / subtitle bodySmall dimmed) with `weight(1f)`, trailing amount (`amountColor`). `onClick` nullable.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(design): add TransactionRow`

---

## Task 8: TallyScaffold + NavItem

**Files:** Create `components/TallyScaffold.kt`; Test `components/TallyScaffoldTest.kt`

- [ ] **Step 1: Failing test** — render with 4 nav items, selectedRoute "home"; click "Budgets" → `onSelect("budgets")`; click FAB → `onFab`.
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
@Immutable data class NavItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun TallyScaffold(
    items: List<NavItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    onFab: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) { /* Scaffold( bottomBar = NavigationBar { items.forEach { NavigationBarItem(...) } },
       floatingActionButton = FloatingActionButton(onClick=onFab){ Icon(Add) },
       floatingActionButtonPosition = Center ) { content(it) } */ }
```
Use M3 `Icons.Default.*` for icons. FAB content description "Add transaction".
- [ ] **Step 4: PASS. Step 5: Commit** `feat(design): add TallyScaffold + NavItem`

---

## Task 9: ThemePicker (incl. palette-style dropdown)

**Files:** Create `components/ThemePicker.kt`; Test `components/ThemePickerTest.kt`

- [ ] **Step 1: Failing interaction tests**
  - Toggling mode "Dark" → `onChange` with `mode = DARK`.
  - Selecting preset "Forest" → `onChange` with `presetId = "forest"`.
  - Toggling AMOLED → `onChange` with `amoled = true`.
  - Selecting palette style "TonalSpot" from the dropdown → `onChange` with `paletteStyle = TonalSpot`.
  - Dynamic switch hidden when `dynamicSupported = false`.
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement** — a settings column, fully stateless (drives `ThemeOptions` via `onChange(options.copy(...))`):
  - **Mode**: `SegmentedSelector(["Light","Dark","System"], ...)`.
  - **Dynamic**: M3 `Switch` row, shown only if `dynamicSupported`.
  - **Preset grid**: `Presets.all` as tappable swatches (use `resolveColorScheme(preset.spec, dark=false, amoled=false, STANDARD)` primary for the swatch fill); selected ring on `options.presetId`.
  - **AMOLED**: `Switch` row.
  - **Contrast**: `SegmentedSelector(["Standard","Medium","High"], ...)`.
  - **Palette style**: a dropdown (`ExposedDropdownMenuBox`) over `PaletteStyleOption` entries.
```kotlin
enum class PaletteStyleOption(val label: String, val style: PaletteStyle) {
    VIBRANT("Vibrant", PaletteStyle.Vibrant),
    TONAL("Tonal Spot", PaletteStyle.TonalSpot),
    EXPRESSIVE("Expressive", PaletteStyle.Expressive);
    companion object { fun from(s: PaletteStyle) = entries.firstOrNull { it.style == s } ?: VIBRANT }
}

@Composable
fun ThemePicker(
    options: ThemeOptions,
    dynamicSupported: Boolean,
    onChange: (ThemeOptions) -> Unit,
    modifier: Modifier = Modifier,
)
```
> The palette-style dropdown only affects color seed presets/custom; Mono stays Monochrome (handled by `specFor` from Task 1). Optionally disable/grey the dropdown when the selected preset is an Explicit one (Gruvbox/Catppuccin) or Mono, since style doesn't apply — nice-to-have, note if skipped.
- [ ] **Step 4: Run → PASS.** **Step 5: Commit** `feat(design): add ThemePicker with palette-style dropdown`

---

## Task 10: Roborazzi component gallery

**Files:** Test `components/ComponentGalleryScreenshotTest.kt`

- [ ] **Step 1:** A gallery composable rendering one of each component with sample data, captured inside `TallyTheme` for 2 themes (Grape light, Catppuccin Mocha) → 2 baselines. Also capture the `ThemePicker` once.
- [ ] **Step 2:** `./gradlew :design:recordRoborazziDebug` → eyeball: keypad grid, segmented control, chips, account card, transaction row, scaffold bottom-bar + FAB, theme picker with dropdown all look right.
- [ ] **Step 3:** `./gradlew :design:verifyRoborazziDebug` → PASS. Commit baselines.
- [ ] **Step 4: Commit** `test(design): add component gallery screenshot baselines`

---

## Task 11: Full verification

- [ ] **Step 1:** `./gradlew :design:testDebugUnitTest` → all component + theme tests PASS.
- [ ] **Step 2:** `./gradlew clean build :design:verifyRoborazziDebug` → BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `build: verify Phase 2b components green` (allow-empty).

---

## Done when

- All 8 components implemented as stateless, `:core`-free composables with semantics/interaction tests.
- Palette style is a user setting (`ThemeOptions.paletteStyle`), wired into a dropdown in `ThemePicker`; Mono stays Monochrome.
- Roborazzi gallery baselines committed + verifying green.
- `./gradlew clean build` green. Ready for Phase 3 (data layer).
