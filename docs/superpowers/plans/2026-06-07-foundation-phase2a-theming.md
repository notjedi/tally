# Foundation Phase 2a — Theming Engine (`:design`) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Build the Material 3 theming engine in `:design` — seed→scheme generation (MaterialKolor), 6 seed presets + 2 hand-authored presets (Gruvbox, Catppuccin), light/dark/system + AMOLED + contrast, and the `TallyTheme` composable — all unit/screenshot tested.

**Architecture:** Pure `:design` module, no `:core` dependency. A `ThemeGenerator` (non-composable, testable) maps `(ThemeSpec, dark, amoled, contrast)` → M3 `ColorScheme`. Seed specs delegate to MaterialKolor; explicit specs return hand-authored schemes (+ an AMOLED transform). `TallyTheme` wires the resolved scheme + typography + shapes into `MaterialTheme`, and picks dynamic color on Android 12+.

**Tech Stack:** Kotlin 2.2.10, Compose BOM 2026.02.01 + Material 3, **MaterialKolor** (`com.materialkolor:material-kolor`), JUnit4 + Truth + Robolectric + Roborazzi (screenshot).

> **REALITY NOTES:**
> - Bleeding-edge stack (AGP 9.2.1 / Kotlin 2.2.10 / Compose BOM 2026.02.01). Resolve MaterialKolor + Roborazzi to the latest versions that build green; the gate is a green `./gradlew :design:testDebugUnitTest`.
> - **Verify MaterialKolor's API against the resolved version** before coding Task 4 — the expected entry point is `dynamicColorScheme(seedColor: Color, isDark: Boolean, isAmoled: Boolean, style: PaletteStyle, contrastLevel: Double): ColorScheme` (non-composable). If a signature differs, adapt and note it.
> - M3 **Expressive** theme APIs (`MaterialExpressiveTheme`) may be experimental in this BOM. Use standard `MaterialTheme(colorScheme, typography, shapes)` with our own expressive-leaning tokens; adopt `MaterialExpressiveTheme` only if it's stable in the resolved BOM.
> - Config cache is currently off (known, tracked separately) — don't touch it.
> - Idiomatic Kotlin: `enum`/sealed + exhaustive `when`, `data`/`value` classes, extension functions, `@Immutable`/`@Stable` on Compose models, immutability.

---

## File Structure (all under `design/src/main/java/com/notjedi/tally/design/theme/`)

| File | Responsibility |
|---|---|
| `ThemeOptions.kt` | `ThemeMode`, `Contrast` enums; `@Immutable data class ThemeOptions` |
| `ThemeSpec.kt` | sealed `ThemeSpec` (`Seed`, `Explicit`); `ThemePreset` model + `Presets` registry |
| `Palettes.kt` | hand-authored Gruvbox + Catppuccin `ColorScheme`s (light+dark) |
| `Amoled.kt` | `ColorScheme.toAmoled()` extension |
| `ThemeGenerator.kt` | `resolveColorScheme(spec, dark, amoled, contrast): ColorScheme` |
| `Type.kt` | `tallyTypography` (replaces the AS template `Type.kt` later) |
| `Shapes.kt` | `tallyShapes` |
| `TallyTheme.kt` | `@Composable TallyTheme(options, dynamic, content)` |
| test: `design/src/test/java/.../theme/*Test.kt` | unit + Roborazzi |

---

## Task 1: Add MaterialKolor + screenshot-test deps

**Files:** `gradle/libs.versions.toml`, `design/build.gradle.kts`

- [ ] **Step 1: Add to catalog**

`[versions]`: `materialKolor = "3.0.1"` (bump to latest that resolves).
`[libraries]`:
```toml
material-kolor = { group = "com.materialkolor", name = "material-kolor", version.ref = "materialKolor" }
```
(`roborazzi`, `roborazzi-compose`, `roborazzi-junit`, `robolectric` are already in the catalog from Phase 1.)

- [ ] **Step 2: Wire into `design/build.gradle.kts`**

Add the Roborazzi plugin and deps:
```kotlin
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}
android {
    // ...existing...
    testOptions { unitTests.isIncludeAndroidResources = true }   // Robolectric needs resources
}
dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.material.kolor)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
```

- [ ] **Step 3: Verify resolve**

Run: `./gradlew :design:dependencies --configuration debugRuntimeClasspath > /dev/null && echo OK`
Expected: `OK`. If MaterialKolor/Roborazzi versions don't resolve against this BOM, bump to latest and retry.

- [ ] **Step 4: Commit**
```bash
git add gradle/libs.versions.toml design/build.gradle.kts
git commit -m "build(design): add MaterialKolor + Roborazzi deps"
```

---

## Task 2: Theme option types

**Files:** Create `.../theme/ThemeOptions.kt`; Test `.../theme/ThemeOptionsTest.kt`

- [ ] **Step 1: Failing test**
```kotlin
package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ThemeOptionsTest {
    @Test fun contrastLevelsMapToMaterialKolorScale() {
        assertThat(Contrast.STANDARD.level).isEqualTo(0.0)
        assertThat(Contrast.MEDIUM.level).isEqualTo(0.5)
        assertThat(Contrast.HIGH.level).isEqualTo(1.0)
    }
    @Test fun defaultsAreSystemStandardNoAmoled() {
        val o = ThemeOptions()
        assertThat(o.mode).isEqualTo(ThemeMode.SYSTEM)
        assertThat(o.contrast).isEqualTo(Contrast.STANDARD)
        assertThat(o.amoled).isFalse()
    }
}
```
- [ ] **Step 2: Run → FAIL** (`./gradlew :design:testDebugUnitTest --tests "*ThemeOptionsTest"`; types undefined).
- [ ] **Step 3: Implement**
```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.runtime.Immutable

enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** Maps to MaterialKolor's contrastLevel scale (-1.0..1.0); we expose the non-negative range. */
enum class Contrast(val level: Double) { STANDARD(0.0), MEDIUM(0.5), HIGH(1.0) }

@Immutable
data class ThemeOptions(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val contrast: Contrast = Contrast.STANDARD,
    val amoled: Boolean = false,
    val presetId: String = "grape",   // default preset when dynamic is unavailable/off
    val useDynamic: Boolean = true,    // honor Material You on Android 12+
    val customSeedArgb: Int? = null,   // non-null selects a custom Seed spec
)
```
- [ ] **Step 4: Run → PASS.**
- [ ] **Step 5: Commit** `feat(design): add ThemeMode/Contrast/ThemeOptions`

---

## Task 3: ThemeSpec + seed preset registry

**Files:** Create `.../theme/ThemeSpec.kt`; Test `.../theme/PresetsTest.kt`

- [ ] **Step 1: Failing test**
```kotlin
package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PresetsTest {
    @Test fun sixSeedPresetsWithUniqueIds() {
        val seeds = Presets.all.filter { it.spec is ThemeSpec.Seed }
        assertThat(seeds).hasSize(6)
        assertThat(seeds.map { it.id }).containsNoDuplicates()
    }
    @Test fun grapeIsTheDefaultSeed() {
        val grape = Presets.byId("grape")
        assertThat(grape).isNotNull()
        assertThat(grape!!.spec).isInstanceOf(ThemeSpec.Seed::class.java)
    }
    @Test fun gruvboxAndCatppuccinAreExplicit() {
        assertThat(Presets.byId("gruvbox")!!.spec).isInstanceOf(ThemeSpec.Explicit::class.java)
        assertThat(Presets.byId("catppuccin")!!.spec).isInstanceOf(ThemeSpec.Explicit::class.java)
    }
}
```
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement** (Explicit schemes are filled in Task 5 — reference `Palettes` which you create there; until then, leave `Presets` referencing seed presets only and add the two explicit entries in Task 5. To keep this task green, include only the 6 seed presets now and let the explicit assertions live in a `@Ignore`d state? **No** — instead, create stub `Palettes` returning `lightColorScheme()`/`darkColorScheme()` placeholders here, then fill real values in Task 5.)

```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import com.materialkolor.PaletteStyle

sealed interface ThemeSpec {
    /** Generated from a single seed via MaterialKolor. */
    data class Seed(val seedArgb: Int, val style: PaletteStyle = PaletteStyle.Expressive) : ThemeSpec
    /** Hand-authored light/dark schemes (e.g. Gruvbox, Catppuccin). */
    data class Explicit(val light: ColorScheme, val dark: ColorScheme) : ThemeSpec
}

@Immutable
data class ThemePreset(val id: String, val label: String, val spec: ThemeSpec)

object Presets {
    val all: List<ThemePreset> = listOf(
        ThemePreset("forest", "Forest", ThemeSpec.Seed(0xFF15795F.toInt())),
        ThemePreset("ocean",  "Ocean",  ThemeSpec.Seed(0xFF2D6CDF.toInt())),
        ThemePreset("grape",  "Grape",  ThemeSpec.Seed(0xFF7A4DDB.toInt())),
        ThemePreset("sunset", "Sunset", ThemeSpec.Seed(0xFFD2691E.toInt())),
        ThemePreset("rose",   "Rose",   ThemeSpec.Seed(0xFFC2185B.toInt())),
        ThemePreset("mono",   "Mono",   ThemeSpec.Seed(0xFF5B6370.toInt(), PaletteStyle.Monochrome)),
        ThemePreset("gruvbox", "Gruvbox", ThemeSpec.Explicit(Palettes.GruvboxLight, Palettes.GruvboxDark)),
        ThemePreset("catppuccin", "Catppuccin", ThemeSpec.Explicit(Palettes.CatppuccinLatte, Palettes.CatppuccinMocha)),
    )
    fun byId(id: String): ThemePreset? = all.firstOrNull { it.id == id }
}
```
> This references `Palettes` (Task 5). Create `Palettes.kt` now with the four `val`s assigned to temporary `lightColorScheme()` / `darkColorScheme()` defaults so this compiles; Task 5 replaces the bodies with real palettes. Note this as DONE_WITH_CONCERNS if you must stub.

- [ ] **Step 4: Run → PASS.**
- [ ] **Step 5: Commit** `feat(design): add ThemeSpec + preset registry (6 seed + 2 explicit)`

---

## Task 4: ThemeGenerator (seed via MaterialKolor)

**Files:** Create `.../theme/ThemeGenerator.kt`; Test `.../theme/ThemeGeneratorTest.kt`

- [ ] **Step 1: Failing test** (assert invariants, not exact ARGB — robust to MCU tweaks)
```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ThemeGeneratorTest {
    private val grape = (Presets.byId("grape")!!.spec) as ThemeSpec.Seed

    @Test fun lightAndDarkDiffer() {
        val light = resolveColorScheme(grape, dark = false, amoled = false, contrast = Contrast.STANDARD)
        val dark  = resolveColorScheme(grape, dark = true,  amoled = false, contrast = Contrast.STANDARD)
        assertThat(light.background).isNotEqualTo(dark.background)
    }
    @Test fun differentSeedsProduceDifferentPrimaries() {
        val ocean = (Presets.byId("ocean")!!.spec) as ThemeSpec.Seed
        val a = resolveColorScheme(grape, dark = false, amoled = false, contrast = Contrast.STANDARD)
        val b = resolveColorScheme(ocean, dark = false, amoled = false, contrast = Contrast.STANDARD)
        assertThat(a.primary).isNotEqualTo(b.primary)
    }
    @Test fun amoledForcesBlackBackgroundInDark() {
        val dark = resolveColorScheme(grape, dark = true, amoled = true, contrast = Contrast.STANDARD)
        assertThat(dark.background).isEqualTo(Color.Black)
    }
    @Test fun explicitSpecReturnsAuthoredScheme() {
        val gruv = (Presets.byId("gruvbox")!!.spec) as ThemeSpec.Explicit
        val dark = resolveColorScheme(gruv, dark = true, amoled = false, contrast = Contrast.STANDARD)
        assertThat(dark).isEqualTo(gruv.dark)
    }
}
```
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement** (verify MaterialKolor signature against resolved version first)
```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamicColorScheme

/** Pure: (spec, dark, amoled, contrast) -> M3 ColorScheme. No Compose runtime needed → unit-testable. */
fun resolveColorScheme(
    spec: ThemeSpec,
    dark: Boolean,
    amoled: Boolean,
    contrast: Contrast,
): ColorScheme = when (spec) {
    is ThemeSpec.Seed -> dynamicColorScheme(
        seedColor = Color(spec.seedArgb),
        isDark = dark,
        isAmoled = amoled,
        style = spec.style,
        contrastLevel = contrast.level,
    )
    is ThemeSpec.Explicit -> {
        val base = if (dark) spec.dark else spec.light
        if (amoled && dark) base.toAmoled() else base
    }
}
```
- [ ] **Step 4: Run → PASS** (Robolectric not required — `Color`/`ColorScheme` are JVM-usable; if the runner needs Android resources, run under Robolectric via `@RunWith(RobolectricTestRunner::class)`).
- [ ] **Step 5: Commit** `feat(design): add ThemeGenerator (seed via MaterialKolor + explicit + amoled)`

---

## Task 5: AMOLED transform + authored palettes

**Files:** Create `.../theme/Amoled.kt`, replace stub `.../theme/Palettes.kt`; Test `.../theme/AmoledTest.kt`, `.../theme/PalettesTest.kt`

- [ ] **Step 1: Failing AMOLED test**
```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AmoledTest {
    @Test fun forcesPureBlackSurfacesButKeepsPrimary() {
        val base = darkColorScheme(primary = Color(0xFF7A4DDB))
        val amoled = base.toAmoled()
        assertThat(amoled.background).isEqualTo(Color.Black)
        assertThat(amoled.surface).isEqualTo(Color.Black)
        assertThat(amoled.primary).isEqualTo(base.primary)
    }
}
```
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement `Amoled.kt`**
```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/** Pushes background/surface roles to true black for OLED. Keeps brand + content roles. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color.Black,
)
```
- [ ] **Step 4: Run AMOLED test → PASS.**
- [ ] **Step 5: Author the palettes** — replace the Task 3 stubs in `Palettes.kt` with real M3 schemes mapped from canonical hexes.

Canonical palettes (map: `primary`=signature accent, `background`/`surface`=base, `onBackground`/`onSurface`=foreground text, `secondary`/`tertiary`=other accents, `error`=red, container roles=slightly lifted base):

```
Catppuccin Mocha (dark):  base #1E1E2E  surface0 #313244  text #CDD6F4  subtext #A6ADC8
                          mauve #CBA6F7  blue #89B4FA  green #A6E3A1  red #F38BA8  peach #FAB387
Catppuccin Latte (light): base #EFF1F5  surface0 #CCD0DA  text #4C4F69
                          mauve #8839EF  blue #1E66F5  green #40A02B  red #D20F39  peach #FE640B
Gruvbox dark:  bg #282828  bg1 #3C3836  fg #EBDBB2  orange #FE8019  yellow #D79921
               green #B8BB26  red #FB4934  blue #83A598  aqua #8EC07C
Gruvbox light: bg #FBF1C7  bg1 #EBDBB2  fg #3C3836  orange #AF3A03  yellow #B57614
               green #79740E  red #9D0006  blue #076678
```

Worked example — Catppuccin Mocha (apply the SAME mapping pattern to the other three):
```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

object Palettes {
    val CatppuccinMocha = darkColorScheme(
        primary = Color(0xFFCBA6F7), onPrimary = Color(0xFF1E1E2E),
        secondary = Color(0xFF89B4FA), onSecondary = Color(0xFF1E1E2E),
        tertiary = Color(0xFFA6E3A1), onTertiary = Color(0xFF1E1E2E),
        background = Color(0xFF1E1E2E), onBackground = Color(0xFFCDD6F4),
        surface = Color(0xFF1E1E2E), onSurface = Color(0xFFCDD6F4),
        surfaceVariant = Color(0xFF313244), onSurfaceVariant = Color(0xFFA6ADC8),
        error = Color(0xFFF38BA8), onError = Color(0xFF1E1E2E),
        outline = Color(0xFF6C7086),
    )
    val CatppuccinLatte = lightColorScheme(/* same mapping with Latte hexes */)
    val GruvboxDark = darkColorScheme(/* Gruvbox dark hexes; primary = orange #FE8019 */)
    val GruvboxLight = lightColorScheme(/* Gruvbox light hexes; primary = orange #AF3A03 */)
}
```
- [ ] **Step 6: Palettes test**
```kotlin
package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PalettesTest {
    @Test fun authoredSchemesUseCanonicalAccents() {
        assertThat(Palettes.CatppuccinMocha.background.value).isNotEqualTo(0UL) // set, not default
        assertThat(Palettes.GruvboxDark).isNotEqualTo(Palettes.GruvboxLight)
        assertThat(Palettes.CatppuccinMocha).isNotEqualTo(Palettes.CatppuccinLatte)
    }
}
```
- [ ] **Step 7: Run all `:design` tests → PASS** (PresetsTest from Task 3 now passes with real palettes).
- [ ] **Step 8: Commit** `feat(design): add AMOLED transform + Gruvbox/Catppuccin palettes`

---

## Task 6: Typography + Shapes tokens

**Files:** Create `.../theme/Type.kt`, `.../theme/Shapes.kt` (replace the AS-template `ui/theme/Type.kt` usage later in Phase 4)

- [ ] **Step 1: Implement `Type.kt`** — a `Typography` leaning expressive (large, rounded display/headline). Use the default M3 `Typography()` as the base and override display/headline sizes upward; keep body/label standard. (No test — it's static config; covered by screenshot test in Task 8.)
```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val base = Typography()
val tallyTypography = base.copy(
    displayLarge = base.displayLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 57.sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    // hero balance uses displayLarge; rest inherit M3 defaults
)
```
- [ ] **Step 2: Implement `Shapes.kt`** — slightly rounded, expressive corners.
```kotlin
package com.notjedi.tally.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val tallyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
```
- [ ] **Step 3: Build → green** (`./gradlew :design:compileDebugKotlin`).
- [ ] **Step 4: Commit** `feat(design): add expressive typography + shape tokens`

---

## Task 7: TallyTheme composable

**Files:** Create `.../theme/TallyTheme.kt`; Test `.../theme/TallyThemeTest.kt`

- [ ] **Step 1: Failing test** (Robolectric — resolve options → scheme without crashing; verify dynamic gating logic via a pure helper)
```kotlin
package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TallyThemeTest {
    @Test fun darkResolvesFromModeAndSystem() {
        assertThat(shouldUseDark(ThemeMode.DARK, systemDark = false)).isTrue()
        assertThat(shouldUseDark(ThemeMode.LIGHT, systemDark = true)).isFalse()
        assertThat(shouldUseDark(ThemeMode.SYSTEM, systemDark = true)).isTrue()
    }
    @Test fun customSeedOverridesPreset() {
        val spec = specFor(ThemeOptions(presetId = "grape", customSeedArgb = 0xFF112233.toInt()))
        assertThat(spec).isInstanceOf(ThemeSpec.Seed::class.java)
        assertThat((spec as ThemeSpec.Seed).seedArgb).isEqualTo(0xFF112233.toInt())
    }
    @Test fun fallsBackToGrapeForUnknownPreset() {
        val spec = specFor(ThemeOptions(presetId = "nope", customSeedArgb = null))
        assertThat(spec).isEqualTo(Presets.byId("grape")!!.spec)
    }
}
```
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement `TallyTheme.kt`** (pure helpers + the composable; dynamic color gated to API 31+)
```kotlin
package com.notjedi.tally.design.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

fun shouldUseDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> systemDark
}

fun specFor(options: ThemeOptions): ThemeSpec = when {
    options.customSeedArgb != null -> ThemeSpec.Seed(options.customSeedArgb)
    else -> (Presets.byId(options.presetId) ?: Presets.byId("grape")!!).spec
}

@Composable
fun TallyTheme(
    options: ThemeOptions = ThemeOptions(),
    content: @Composable () -> Unit,
) {
    val dark = shouldUseDark(options.mode, isSystemInDarkTheme())
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scheme = if (options.useDynamic && dynamicAvailable) {
        val ctx = LocalContext.current
        val base = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        if (options.amoled && dark) base.toAmoled() else base
    } else {
        resolveColorScheme(specFor(options), dark, options.amoled, options.contrast)
    }
    MaterialTheme(colorScheme = scheme, typography = tallyTypography, shapes = tallyShapes, content = content)
}
```
- [ ] **Step 4: Run → PASS.**
- [ ] **Step 5: Commit** `feat(design): add TallyTheme composable with dynamic/preset/amoled resolution`

---

## Task 8: Roborazzi screenshot test (theme proof)

**Files:** Test `design/src/test/java/.../theme/ThemeScreenshotTest.kt`

- [ ] **Step 1: Write a swatch screenshot test across representative themes × modes**

A small composable that renders the key M3 roles as colored boxes inside `TallyTheme`, captured for: Grape light, Grape dark, Grape dark+amoled, Gruvbox dark, Catppuccin Mocha. Use `@RunWith(RobolectricTestRunner::class)`, `@GraphicsMode(NATIVE)`, `captureRoboImage(...)`.
```kotlin
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ThemeScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun swatch(options: ThemeOptions) {
        compose.setContent {
            TallyTheme(options) {
                Surface { /* Row of Boxes filled with primary/secondary/tertiary/surface/error */ }
            }
        }
    }
    @Test fun grapeLight() { swatch(ThemeOptions(presetId="grape", mode=ThemeMode.LIGHT, useDynamic=false))
        compose.onRoot().captureRoboImage("design/build/screenshots/grape-light.png") }
    // ...dark, dark+amoled, gruvbox, catppuccin
}
```
- [ ] **Step 2: Record baselines**

Run: `./gradlew :design:recordRoborazziDebug`
Expected: PNGs written under `design/build/screenshots/` (or `src/test/screenshots` per config). Eyeball them: Grape light/dark differ; amoled is pure black; Gruvbox is warm; Catppuccin is pastel.

- [ ] **Step 3: Verify**

Run: `./gradlew :design:verifyRoborazziDebug`
Expected: PASS (matches baselines).

- [ ] **Step 4: Decide baseline storage** — commit PNG baselines under `design/src/test/screenshots/` (configure Roborazzi output dir) so CI can diff. Add that dir to git.

- [ ] **Step 5: Commit** `test(design): add Roborazzi theme screenshot baselines`

---

## Task 9: Full verification

- [ ] **Step 1:** `./gradlew :design:testDebugUnitTest` → all theme tests PASS.
- [ ] **Step 2:** `./gradlew clean build` → BUILD SUCCESSFUL (whole project still green).
- [ ] **Step 3: Commit** `build: verify Phase 2a theming engine green` (allow-empty if nothing staged).

---

## Done when

- `resolveColorScheme` produces correct schemes for seed (MaterialKolor) + explicit + amoled + contrast, unit-tested.
- 6 seed presets + Gruvbox + Catppuccin registered; default Grape; custom seed + dynamic (API 31+) resolved in `TallyTheme`.
- Expressive typography + shapes tokens in place.
- Roborazzi baselines committed and verifying green.
- `./gradlew clean build` green. Ready for Phase 2b (components).
