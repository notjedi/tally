# Foundation Phase 4c-iv — Settings + More + Finalize — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`.

**Goal:** The Settings screen (live `:design` `ThemePicker` wired both ways + currency) and the More menu (Categories / Tags / Settings / Export-stub), replacing the `More` placeholder. This makes the theme picker live and finishes the Foundation app.

**Architecture:** `SettingsViewModel` reads `:core` `Settings` → maps to `:design` `ThemeOptions` (existing `Settings.toThemeOptions()` from 4a) for the `ThemePicker`, and maps `ThemePicker` changes back to `Settings` (new reverse mapper) → persists via `SettingsRepository` setters. More menu links the `Categories`/`Tags` (4c-ii) + `Settings` routes.

> **REALITY NOTES:** `--console=plain`; per-task tests; no whole clean build; `:app` only. `:design` `ThemePicker(options, dynamicSupported, onChange)` + `PaletteStyleOption`. `dynamicSupported = Build.VERSION.SDK_INT >= S`. Export is a **disabled stub** (real export = Layer 3). Idiomatic UDF.

---

## File Structure (`app/src/main/java/com/notjedi/tally/ui/`)

| File | Responsibility |
|---|---|
| `theme/SettingsThemeMapper.kt` | add `ThemeOptions.applyTo(...)` reverse mapping |
| `settings/SettingsUiState.kt`, `SettingsViewModel.kt`, `SettingsScreen.kt` | theme picker + currency |
| `more/MoreScreen.kt` | menu |
| `nav/Routes.kt`, `nav/TallyNavHost.kt` | `Settings` route; `More` (replace placeholder) → menu |

---

## Task 1: ThemeOptions → Settings reverse mapper

**Files:** Modify `theme/SettingsThemeMapper.kt`; Test (extend `SettingsThemeMapperTest.kt`)

- [ ] **Step 1: Failing test** — `Settings().toThemeOptions().copy(mode=DARK, paletteStyle=TonalSpot, amoled=true).toSettingsPatch(base)` produces a `Settings` with `themeMode="DARK"`, `paletteStyle="TONAL"` (the `PaletteStyleOption.name`), `amoled=true`; round-trips with `toThemeOptions()`.
- [ ] **Step 2: FAIL → Step 3: Implement** — `fun ThemeOptions.toSettings(base: Settings): Settings` mapping enums→strings (`mode.name`, `contrast.name`, `PaletteStyleOption.from(paletteStyle).name`), plus `useDynamic`, `presetId`, `customSeedArgb`, `amoled` straight through. (Currency/locale untouched — they come from elsewhere on `base`.)
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add ThemeOptions->Settings reverse mapping`

---

## Task 2: Settings ViewModel

**Files:** `settings/SettingsUiState.kt`, `settings/SettingsViewModel.kt`; Test `SettingsViewModelTest.kt`

- [ ] **Step 1: Failing tests** (fake/temp DataStore-backed `SettingsRepository`): `uiState` exposes the current `ThemeOptions` + `currencyCode`; `onThemeChange(newOptions)` persists (re-emits with the change); `onCurrencyChange("USD")` persists.
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
@Immutable data class SettingsUiState(
    val themeOptions: ThemeOptions = ThemeOptions(),
    val currencyCode: String = "INR",
    val dynamicSupported: Boolean = false,
)
@HiltViewModel
class SettingsViewModel @Inject constructor(private val repo: SettingsRepository) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = repo.settings
        .map { SettingsUiState(it.toThemeOptions(), it.currencyCode, Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onThemeChange(options: ThemeOptions) = viewModelScope.launch {
        val base = repo.settings.first()
        val s = options.toSettings(base)
        // apply each changed field via repo setters
        repo.setThemeMode(s.themeMode); repo.setUseDynamic(s.useDynamic); repo.setPreset(s.presetId)
        repo.setCustomSeed(s.customSeedArgb); repo.setAmoled(s.amoled); repo.setContrast(s.contrast)
        repo.setPaletteStyle(s.paletteStyle)
    }
    fun onCurrencyChange(code: String) = viewModelScope.launch { repo.setCurrency(code) }
}
```
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Settings ViewModel`

---

## Task 3: Settings screen + nav

**Files:** `settings/SettingsScreen.kt`; Modify `nav/Routes.kt`, `nav/TallyNavHost.kt`; Test screenshot

- [ ] **Step 1:** add `@Serializable data object Settings` to `Routes.kt` (alias-import to avoid clashing with `:core` `Settings` — e.g. `SettingsRoute` object, or fully-qualify).
- [ ] **Step 2: Failing screenshot** for `SettingsScreen(state, ...)` (ThemePicker + currency).
- [ ] **Step 3: Implement** — a scrolling column: section "Appearance" embedding `:design` `ThemePicker(options = state.themeOptions, dynamicSupported = state.dynamicSupported, onChange = onThemeChange)`; section "Currency" — a dropdown of a curated list (INR ₹, USD $, EUR €, GBP £, JPY ¥) → `onCurrencyChange(code)`. `SettingsRoute`.
- [ ] **Step 4: Wire nav** — `composable<SettingsRoute> { SettingsRoute() }`.
- [ ] **Step 5: Record + verify. Step 6: Commit** `feat(app): add Settings screen (theme picker + currency)`

---

## Task 4: More menu + finalize nav

**Files:** `more/MoreScreen.kt`; Modify `nav/TallyNavHost.kt`; Test screenshot

- [ ] **Step 1: Failing screenshot** for `MoreScreen(...)`.
- [ ] **Step 2: Implement** — a menu `LazyColumn` of rows (icon + label + chevron): **Categories**, **Tags**, **Settings**, **Export** (disabled/greyed, trailing "Soon"). Each enabled row calls a nav callback. `MoreRoute(onCategories, onTags, onSettings)`.
- [ ] **Step 3: Wire nav** — replace the `More` placeholder: `composable<More> { MoreRoute(onCategories = { navController.navigate(Categories) }, onTags = { navController.navigate(Tags) }, onSettings = { navController.navigate(SettingsRoute) }) }`. Confirm `Categories`/`Tags` routes (4c-ii) + `SettingsRoute` are all registered in the `NavHost`.
- [ ] **Step 4: Record + verify. Step 5: Commit** `feat(app): add More menu + wire all routes`

---

## Task 5: Foundation verification

- [ ] **Step 1:** `./gradlew :app:testDebugUnitTest --console=plain` → all green.
- [ ] **Step 2:** `./gradlew :app:assembleDebug --console=plain` → APK builds.
- [ ] **Step 3:** `./gradlew :app:verifyRoborazziDebug --console=plain` → screenshots green.
- [ ] **Step 4: (manual/deferred)** launch: every bottom-nav tab works, More → Categories/Tags/Settings, theme picker changes the app live.
- [ ] **Step 5: Commit** `build: verify Phase 4c-iv (Foundation complete)` (allow-empty).

## Done when

- Settings screen drives the live `ThemePicker` (changes persist + re-theme the app) + currency selection.
- More menu links Categories / Tags / Settings; Export stub present (disabled).
- All four bottom-nav tabs + More fully wired (no placeholders left).
- `:app` tests + assemble + Roborazzi green. **Foundation (Layer 0) is complete.**
