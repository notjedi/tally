# Foundation Phase 4a — App Shell (DI + Nav + Theme + Home) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Turn the modules into a running app: Hilt DI (DB → DAOs → repositories → settings), type-safe Navigation + `TallyScaffold`, map `:core` `Settings` → `:design` `ThemeOptions` and apply `TallyTheme`, first-run category seeding, and a working **Home** screen with a UDF ViewModel.

**Architecture:** `:app` wires `:core` (data) into `:design` (UI). Hilt provides the singletons (`TallyDatabase`, DAOs, `DataStore`, `SettingsRepository`, the 6 repositories — all `@Provides`, since `:core` is Hilt-free). Screens use UDF: a `@HiltViewModel` exposes an immutable `UiState` `StateFlow` + `onEvent`. `:design` components take pre-formatted strings, so the ViewModel formats money via a `CurrencyFormatter` built from the active `Settings`.

**Tech Stack:** Hilt + hilt-navigation-compose, Navigation-Compose (type-safe), Lifecycle ViewModel Compose, DataStore, Coroutines/Flow, JUnit4 + Truth + Turbine + Robolectric (+ Roborazzi for the Home shot).

> **REALITY NOTES:**
> - `:app` already has Hilt + KSP + Compose + `:core`/`:design` deps + `jvmToolchain(17)` (Phase 1/2). Add nav + datastore + lifecycle-viewmodel-compose + hilt-navigation-compose + test libs.
> - **Build-watchdog rule:** `--console=plain` on every `./gradlew`; per-task `:app:testDebugUnitTest`; for final verify run `:app:testDebugUnitTest` and `:app:assembleDebug` separately — never a whole-project `clean build`.
> - `:core` repos are plain classes (no `@Inject`) → wire them with `@Provides` in `:app`.
> - Theme prefs in `Settings` are primitive strings → map to `:design` enums in `:app` (`:design`/`:core` stay decoupled).
> - Idiomatic Kotlin/Compose: immutable `UiState`, sealed events, hoisted state, `combine` of Flows, `stateIn`.
> - No emulator — ViewModel tests on JVM (Turbine), Home rendering via Roborazzi/Robolectric.

---

## File Structure (`app/src/main/java/com/notjedi/tally/`)

| File | Responsibility |
|---|---|
| `di/DatabaseModule.kt` | provide `TallyDatabase` + 9 DAOs |
| `di/DataStoreModule.kt` | provide `DataStore<Preferences>` + `SettingsRepository` |
| `di/RepositoryModule.kt` | `@Provides` the 6 repositories |
| `theme/SettingsThemeMapper.kt` | `Settings.toThemeOptions()` |
| `nav/Routes.kt` | `@Serializable` destinations + nav items |
| `nav/TallyNavHost.kt` | `NavHost` + scaffold wiring |
| `MainActivity.kt` | observe settings → `TallyTheme` → nav; trigger seeding |
| `ui/home/HomeViewModel.kt`, `ui/home/HomeScreen.kt`, `ui/home/HomeUiState.kt` | Home |
| test: `app/src/test/.../**` | mapper + ViewModel + Home render |

---

## Task 1: `:app` deps + Hilt DI modules

**Files:** `app/build.gradle.kts`; Create `di/DatabaseModule.kt`, `di/DataStoreModule.kt`, `di/RepositoryModule.kt`

- [ ] **Step 1: Add deps** to `app/build.gradle.kts`
```kotlin
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.truth)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit)
```
Also apply the Roborazzi plugin + `testOptions { unitTests.isIncludeAndroidResources = true }`. Add the app's own `src/test/AndroidManifest.xml` (ComponentActivity) like `:design` has, for Robolectric Compose tests.

- [ ] **Step 2: `DatabaseModule.kt`**
```kotlin
@Module @InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton fun db(@ApplicationContext c: Context): TallyDatabase =
        Room.databaseBuilder(c, TallyDatabase::class.java, "tally.db")
            .setQueryCallback(/* optional */ ) // omit if not needed
            .build()
    @Provides fun accountDao(db: TallyDatabase) = db.accountDao()
    @Provides fun cardDao(db: TallyDatabase) = db.cardDao()
    @Provides fun categoryDao(db: TallyDatabase) = db.categoryDao()
    @Provides fun transactionDao(db: TallyDatabase) = db.transactionDao()
    @Provides fun budgetDao(db: TallyDatabase) = db.budgetDao()
    @Provides fun budgetCategoryDao(db: TallyDatabase) = db.budgetCategoryDao()
    @Provides fun txnBudgetTagDao(db: TallyDatabase) = db.transactionBudgetTagDao()
    @Provides fun tagDao(db: TallyDatabase) = db.tagDao()
    @Provides fun txnTagDao(db: TallyDatabase) = db.transactionTagDao()
}
```
> Drop the `setQueryCallback` line — keep the builder minimal.
Enable foreign keys: Room enables them by default on supported APIs; no extra config needed.

- [ ] **Step 3: `DataStoreModule.kt`**
```kotlin
private val Context.dataStore by preferencesDataStore(name = "settings")

@Module @InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides @Singleton fun dataStore(@ApplicationContext c: Context): DataStore<Preferences> = c.dataStore
    @Provides @Singleton fun settingsRepository(ds: DataStore<Preferences>): SettingsRepository =
        SettingsRepositoryImpl(ds)
    @Provides fun categorySeeder(dao: CategoryDao): CategorySeeder = CategorySeeder(dao)
}
```

- [ ] **Step 4: `RepositoryModule.kt`** — `@Provides` each repo
```kotlin
@Module @InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides fun accountRepo(dao: AccountDao): AccountRepository = AccountRepositoryImpl(dao)
    @Provides fun cardRepo(dao: CardDao): CardRepository = CardRepositoryImpl(dao)
    @Provides fun categoryRepo(dao: CategoryDao): CategoryRepository = CategoryRepositoryImpl(dao)
    @Provides fun txnRepo(t: TransactionDao, a: AccountDao, c: CardDao): TransactionRepository =
        TransactionRepositoryImpl(t, a, c)
    @Provides fun budgetRepo(b: BudgetDao, bc: BudgetCategoryDao, tbt: TransactionBudgetTagDao): BudgetRepository =
        BudgetRepositoryImpl(b, bc, tbt)
    @Provides fun tagRepo(t: TagDao, tt: TransactionTagDao): TagRepository = TagRepositoryImpl(t, tt)
}
```
> Match the actual repo-impl constructor signatures from Phase 3b — adjust params if they differ.

- [ ] **Step 5:** `./gradlew :app:assembleDebug --console=plain` → success (Hilt graph compiles). **Step 6: Commit** `feat(app): add Hilt DI modules (db, datastore, repositories)`

---

## Task 2: Settings → ThemeOptions mapper

**Files:** Create `theme/SettingsThemeMapper.kt`; Test `theme/SettingsThemeMapperTest.kt`

- [ ] **Step 1: Failing test** — maps strings to `:design` enums; unknown strings fall back to defaults.
```kotlin
// assertThat(Settings(themeMode="DARK", paletteStyle="TONAL", presetId="ocean").toThemeOptions())
//   .isEqualTo(ThemeOptions(mode=ThemeMode.DARK, paletteStyle=PaletteStyle.TonalSpot, presetId="ocean"))
// unknown mode -> SYSTEM; unknown paletteStyle -> Vibrant
```
- [ ] **Step 2: FAIL → Step 3: Implement** — `fun Settings.toThemeOptions(): ThemeOptions` using `enumValueOrNull`/`runCatching` for `ThemeMode`/`Contrast`, and `PaletteStyleOption.entries` (from `:design`) to resolve the palette-style name → `PaletteStyle`, defaulting safely. Maps `customSeedArgb`, `useDynamic`, `amoled`, `presetId` straight through.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): map Settings to design ThemeOptions`

---

## Task 3: Navigation + MainActivity (theme + scaffold + seeding)

**Files:** Create `nav/Routes.kt`, `nav/TallyNavHost.kt`; Modify `MainActivity.kt`

- [ ] **Step 1: `Routes.kt`** — type-safe destinations + nav items
```kotlin
@Serializable data object Home
@Serializable data object Accounts
@Serializable data object Budgets
@Serializable data object More
@Serializable data class EditTransaction(val id: Long = 0L)   // 0 = new

// nav items for the bottom bar (route key string from the serializable name)
val bottomNavItems = listOf(
    NavItem("home", "Home", Icons.Default.Home),
    NavItem("accounts", "Accounts", Icons.Default.AccountBalance),
    NavItem("budgets", "Budgets", Icons.Default.Savings),
    NavItem("more", "More", Icons.Default.Menu),
)
```
- [ ] **Step 2: `TallyNavHost.kt`** — `TallyScaffold` (from `:design`) wrapping a `NavHost`; bottom items navigate; FAB → `EditTransaction()`. Placeholder composables for Accounts/Budgets/More (filled in 4c); Home wired in Task 5/6; `EditTransaction` placeholder (4b).
```kotlin
@Composable
fun TallyNavHost(navController: NavHostController = rememberNavController()) {
    val backStack by navController.currentBackStackEntryAsState()
    val selected = backStack?.destination?.route?.substringAfterLast('.')?.lowercase() ?: "home"
    TallyScaffold(
        items = bottomNavItems,
        selectedRoute = selected,
        onSelect = { route -> navController.navigate(routeFor(route)) { launchSingleTop = true; popUpTo(Home){} } },
        onFab = { navController.navigate(EditTransaction()) },
    ) { padding ->
        NavHost(navController, startDestination = Home, modifier = Modifier.padding(padding)) {
            composable<Home> { HomeRoute() }
            composable<Accounts> { PlaceholderScreen("Accounts") }
            composable<Budgets> { PlaceholderScreen("Budgets") }
            composable<More> { PlaceholderScreen("More") }
            composable<EditTransaction> { PlaceholderScreen("Edit transaction") }
        }
    }
}
```
> `routeFor(key)` maps the nav-item key back to the serializable destination. Keep a small `when`.
- [ ] **Step 3: `MainActivity.kt`** — observe settings → theme; seed on start
```kotlin
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var categorySeeder: CategorySeeder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch { categorySeeder.seedIfEmpty() }   // first-run seed
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = Settings())
            TallyTheme(options = settings.toThemeOptions()) {
                TallyNavHost()
            }
        }
    }
}
```
- [ ] **Step 4:** `./gradlew :app:assembleDebug --console=plain` → success. **Step 5: Commit** `feat(app): type-safe nav + scaffold + theme wiring + first-run seeding`

---

## Task 4: HomeUiState + HomeViewModel (UDF)

**Files:** Create `ui/home/HomeUiState.kt`, `ui/home/HomeViewModel.kt`; Test `ui/home/HomeViewModelTest.kt`

- [ ] **Step 1: Failing test** (Turbine; construct VM with in-memory-Room-backed repos + a fake/real SettingsRepository)
```kotlin
// after inserting an account + a couple txns, uiState emits: formatted netBalance, accounts list, recent txns (newest first)
// monthSpent reflects expense sum; currency symbol from settings
```
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
@Immutable
data class HomeUiState(
    val loading: Boolean = true,
    val netBalanceText: String = "",
    val monthLabel: String = "",
    val accounts: List<AccountRowUi> = emptyList(),
    val recent: List<TxnRowUi> = emptyList(),
)
@Immutable data class AccountRowUi(val id: Long, val name: String, val balanceText: String, val accentColor: Int)
@Immutable data class TxnRowUi(val id: Long, val merchant: String, val subtitle: String, val amountText: String, val negative: Boolean, val leadingColor: Int)

@HiltViewModel
class HomeViewModel @Inject constructor(
    accountRepo: AccountRepository,
    txnRepo: TransactionRepository,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> =
        combine(accountRepo.observeAll(), txnRepo.observeAll(), settingsRepo.settings) { accounts, txns, settings ->
            val fmt = CurrencyFormatter(settings.currencyCode, Locale.forLanguageTag(settings.localeTag))
            HomeUiState(
                loading = false,
                netBalanceText = fmt.format(netBalance(accounts, txns)),
                accounts = accounts.map { it.toRowUi(fmt) },
                recent = txns.take(10).map { it.toRowUi(fmt) },
                monthLabel = currentMonthLabel(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
```
> Keep `netBalance`, `currentMonthLabel`, and the `toRowUi` mappers as small private helpers (pure, unit-test the money math). `netBalance` = sum of account opening balances + income − expense (transfers net to zero). Don't overbuild — basic correctness only.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Home UDF ViewModel + UiState`

---

## Task 5: HomeScreen

**Files:** Create `ui/home/HomeScreen.kt` (+ `HomeRoute` collecting the VM); Test `ui/home/HomeScreenScreenshotTest.kt`

- [ ] **Step 1: Failing render test** — Roborazzi: render `HomeScreen(state = sampleState)` inside `TallyTheme`; capture; eyeball later.
- [ ] **Step 2: FAIL → Step 3: Implement** — stateless `HomeScreen(state: HomeUiState, onTxnClick, onAccountClick)` using `:design` components: expressive hero (`MoneyText` netBalance + month), horizontal `AccountCard` row, "Recent" `TransactionRow` list. `HomeRoute()` = `hiltViewModel()` + `collectAsStateWithLifecycle` → `HomeScreen(...)`. Handle empty state (no accounts yet).
- [ ] **Step 4: Record + verify** `./gradlew :app:recordRoborazziDebug --console=plain` then `:app:verifyRoborazziDebug`. **Step 5: Commit** `feat(app): add Home screen`

---

## Task 6: Full verification

- [ ] **Step 1:** `./gradlew :app:testDebugUnitTest --console=plain` → mapper + ViewModel + Home tests PASS.
- [ ] **Step 2:** `./gradlew :app:assembleDebug --console=plain` → APK builds (Hilt graph valid end-to-end).
- [ ] **Step 3: (manual/deferred)** install + launch — verify Home renders + bottom nav works + theme applies. Not a gate (no device here).
- [ ] **Step 4: Commit** `build: verify Phase 4a app shell green` (allow-empty).

---

## Done when

- Hilt graph compiles end-to-end (DB → DAOs → repos → settings → ViewModels).
- App applies `TallyTheme` from persisted `Settings`; bottom-nav scaffold + FAB navigate (placeholders for not-yet-built screens).
- First run seeds default categories.
- Home shows net balance + accounts + recent transactions from the store, money formatted per settings; ViewModel UDF-tested + Home screenshot recorded.
- `:app:testDebugUnitTest` + `:app:assembleDebug` green. Ready for Phase 4b (add/edit transaction + transactions list).
