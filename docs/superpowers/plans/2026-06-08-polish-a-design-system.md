# Polish A — Design System Upgrade + FAB Fix (`:design`) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`.

**Goal:** Raise `:design` to buckwheat-grade Material 3 Expressive: bundle Manrope (rounded geometric) + an emphasized type scale, a rounder shape scale, a bold accent **HeroBalanceCard**, restyled components (account card, transaction row, amount keypad, segmented selector), and **fix the FAB-on-every-screen bug**. All re-screenshotted across light/dark/AMOLED.

**Architecture:** `:design` only (+ one tiny `:app` edit for the FAB wiring). Components stay stateless. The hero/keypad/FAB use the live theme `primary`, so every preset stays coherent. No `:core` dependency.

> **REALITY NOTES:**
> - `--console=plain` on every gradle call; per-task `:design:testDebugUnitTest`; final verify = test + assemble separately; no whole-project `clean build`.
> - Verify which **Material 3 Expressive** APIs exist in Compose BOM 2026.02.01 (`SingleChoiceSegmentedButtonRow`, `MaterialExpressiveTheme`, expressive `NavigationBar`). Use stable ones; don't force experimental APIs — graceful standard-M3 fallback. Add `@OptIn(...)` as needed and note it.
> - **Bug-audit while you work:** every restyled component must be screenshotted in **light, dark, and AMOLED** and visually checked for contrast/overflow/legibility. Report anything off.
> - Manrope is OFL-licensed (free to bundle).

---

## File Structure (`design/src/main/`)

| File | Change |
|---|---|
| `res/font/manrope.ttf` + `java/.../theme/Type.kt` | bundle Manrope; emphasized `tallyTypography` |
| `java/.../theme/Shapes.kt` | rounder shape scale |
| `java/.../components/HeroBalanceCard.kt` | NEW bold accent hero block |
| `java/.../components/{AccountCard,TransactionRow,AmountKeypad,SegmentedSelector,MoneyText}.kt` | restyle |
| `java/.../components/TallyScaffold.kt` | add `showFab` param (FAB fix) |
| `app/.../nav/TallyNavHost.kt` | pass `showFab = (route is Home)` |
| test screenshots | re-record |

---

## Task 1: Bundle Manrope + emphasized typography

**Files:** `design/src/main/res/font/manrope.ttf` (download), `theme/Type.kt`; Test (visual, Task 6)

- [ ] **Step 1: Download Manrope (variable, OFL)** into the font dir:
```bash
mkdir -p design/src/main/res/font
curl -fsSL "https://github.com/google/fonts/raw/main/ofl/manrope/Manrope%5Bwght%5D.ttf" -o design/src/main/res/font/manrope.ttf
ls -la design/src/main/res/font/manrope.ttf   # expect ~100KB
```
> Resource font filenames must be lowercase + no brackets — `manrope.ttf` is correct. If that URL 404s, get Manrope from `https://fonts.google.com` or the `sharanda/manrope` repo; any Manrope ttf works. If a variable font is awkward with Compose here, download static weights (`Manrope-Regular/Medium/SemiBold/Bold/ExtraBold.ttf`) into `manrope_regular.ttf` etc. and build the family from them instead.
- [ ] **Step 2: Build the FontFamily + emphasized `tallyTypography`** in `theme/Type.kt`
```kotlin
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.notjedi.tally.design.R

private fun manrope(weight: FontWeight) =
    Font(R.font.manrope, weight = weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Manrope = FontFamily(
    manrope(FontWeight.Normal), manrope(FontWeight.Medium), manrope(FontWeight.SemiBold),
    manrope(FontWeight.Bold), manrope(FontWeight.ExtraBold),
)

private val base = Typography()
val tallyTypography = base.copy(
    displayLarge   = base.displayLarge.copy(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
    displayMedium  = base.displayMedium.copy(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold),
    headlineLarge  = base.headlineLarge.copy(fontFamily = Manrope, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = Manrope, fontWeight = FontWeight.Bold),
    titleLarge     = base.titleLarge.copy(fontFamily = Manrope, fontWeight = FontWeight.Bold),
    titleMedium    = base.titleMedium.copy(fontFamily = Manrope, fontWeight = FontWeight.SemiBold),
    bodyLarge      = base.bodyLarge.copy(fontFamily = Manrope),
    bodyMedium     = base.bodyMedium.copy(fontFamily = Manrope),
    labelLarge     = base.labelLarge.copy(fontFamily = Manrope, fontWeight = FontWeight.SemiBold),
    labelMedium    = base.labelMedium.copy(fontFamily = Manrope, fontWeight = FontWeight.SemiBold),
    labelSmall     = base.labelSmall.copy(fontFamily = Manrope, fontWeight = FontWeight.SemiBold),
)
```
- [ ] **Step 3:** `./gradlew :design:compileDebugKotlin --console=plain` → green. **Step 4: Commit** `feat(design): bundle Manrope + emphasized typography`

---

## Task 2: Rounder shape scale

**Files:** `theme/Shapes.kt`

- [ ] **Step 1: Update** to a rounder, more expressive scale:
```kotlin
val tallyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
```
- [ ] **Step 2:** compile green. **Step 3: Commit** `feat(design): rounder expressive shape scale`

---

## Task 3: HeroBalanceCard

**Files:** `components/HeroBalanceCard.kt`; Test `components/HeroBalanceCardScreenshotTest.kt`

- [ ] **Step 1: Failing screenshot test** — render in `TallyTheme` (grape light + grape dark + gruvbox).
- [ ] **Step 2: FAII → Step 3: Implement** — a bold accent block (the v1 hero): `Surface(color = colorScheme.primary, shape = extraLarge, ...)` filling width, padding 20dp; content in `onPrimary`: a small uppercase period label + optional trailing slot, a huge `MoneyText`-style amount (displayLarge), a subtitle, and a thin rounded progress bar (track `onPrimary @ 30%`, fill a contrasting tone). Stateless:
```kotlin
@Composable
fun HeroBalanceCard(
    amountText: String,
    periodLabel: String,
    subtitle: String,
    progress: Float?,          // null = no bar
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
)
```
- [ ] **Step 4: Record + verify. Step 5: Commit** `feat(design): add HeroBalanceCard`

---

## Task 4: Restyle AccountCard / TransactionRow / AmountKeypad / MoneyText

**Files:** the 4 component files; re-record their gallery screenshots

- [ ] **Step 1:** Update each (keep their public APIs stable so `:app` doesn't break):
  - `AccountCard`: `large` shape (24dp), tonal `surfaceContainerHigh` background, a rounded **square** color swatch (not a dot), name in `labelMedium`, balance in `titleLarge` (Manrope bold).
  - `TransactionRow`: rounded-square (15dp) leading color tile, merchant `titleMedium` bold + subtitle `bodySmall`, amount `titleMedium` bold.
  - `AmountKeypad`: bigger rounded keys (`shape = large`, `surfaceContainerHighest` background), `headlineSmall` digits, generous spacing.
  - `MoneyText`: ensure it uses the Manrope display styles (tabular feel).
- [ ] **Step 2: Record + verify** the component gallery across light/dark/AMOLED; eyeball contrast/legibility. **Step 3: Commit** `feat(design): restyle account/transaction/keypad/money components`

---

## Task 5: SegmentedSelector (expressive) + FAB fix

**Files:** `components/SegmentedSelector.kt`, `components/TallyScaffold.kt`; `app/.../nav/TallyNavHost.kt`; Test `TallyScaffoldTest.kt` (extend)

- [ ] **Step 1: SegmentedSelector** — use M3 `SingleChoiceSegmentedButtonRow` + `SegmentedButton` (expressive) if available in the BOM; ensure it fills width and the labels don't wrap for ≤4 short options (use `maxLines=1`, smaller label style). Keep the API (`options, selectedIndex, onSelect`).
- [ ] **Step 2: FAB fix — failing test** — `TallyScaffold(..., showFab = false)` renders **no** FAB node; `showFab = true` renders it.
- [ ] **Step 3: Implement** — add `showFab: Boolean = true` to `TallyScaffold`; only place the `FloatingActionButton` when `showFab`.
- [ ] **Step 4: Wire `:app`** — in `TallyNavHost.kt`, compute `val showFab = currentDestination?.hasRoute<Home>() == true` and pass `showFab = showFab` to `TallyScaffold`. (FAB appears only on Home; it navigates to `EditTransaction()`.)
- [ ] **Step 5:** `./gradlew :design:testDebugUnitTest :app:assembleDebug --console=plain` → green. **Step 6: Commit** `fix(design,app): FAB only on Home; expressive segmented selector`

---

## Task 6: Re-record + verify

- [ ] **Step 1:** `./gradlew :design:recordRoborazziDebug --console=plain` → regenerate all `:design` baselines with the new type/shapes/components. Eyeball: Manrope renders, hero is bold, components are rounder, contrast OK in light/dark/AMOLED.
- [ ] **Step 2:** `./gradlew :design:testDebugUnitTest :design:verifyRoborazziDebug :design:assembleDebug --console=plain` → all green.
- [ ] **Step 3:** `./gradlew :app:assembleDebug --console=plain` → green (FAB wiring compiles; `:app` screens unaffected by component API).
- [ ] **Step 4: Commit** `test(design): re-record expressive baselines` (include the new PNGs).

---

## Done when

- Manrope + emphasized type + rounder shapes live; `HeroBalanceCard` exists; account/txn/keypad/segmented components restyled (APIs stable); FAB shows only on Home.
- All `:design` tests + Roborazzi green; new baselines committed; `:app` still assembles.
- Ready for Polish B (screen re-skins) — which will use `HeroBalanceCard` + the restyled components.
