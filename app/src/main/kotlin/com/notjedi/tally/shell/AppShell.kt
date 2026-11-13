package com.notjedi.tally.shell

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.repository.UndoCenter
import com.notjedi.tally.core.data.usecase.SeedDefaults
import com.notjedi.tally.core.designsystem.component.DefaultNavItems
import com.notjedi.tally.core.designsystem.component.TallyBottomBar
import com.notjedi.tally.core.designsystem.component.TallySnackbarHost
import com.notjedi.tally.core.designsystem.motion.LocalSharedTransitionScope
import com.notjedi.tally.core.designsystem.motion.ProvideNavAnimation
import com.notjedi.tally.core.designsystem.motion.SharedKeys
import com.notjedi.tally.core.designsystem.motion.TallyMotion
import com.notjedi.tally.core.designsystem.motion.aboveSharedRows
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.settings.UiPrefs
import com.notjedi.tally.core.ui.ComingSoonScreen
import com.notjedi.tally.feature.activity.ActivityRoute
import com.notjedi.tally.feature.activity.PreloadActivity
import com.notjedi.tally.feature.activity.activityScreen
import com.notjedi.tally.feature.activity.rememberSearchActivity
import com.notjedi.tally.feature.counterparty.CounterpartyDetailRoute
import com.notjedi.tally.feature.counterparty.CounterpartyListRoute
import com.notjedi.tally.feature.counterparty.counterpartyScreens
import com.notjedi.tally.feature.home.HomeRoute
import com.notjedi.tally.feature.home.homeScreen
import com.notjedi.tally.feature.settings.SettingsRoute
import com.notjedi.tally.feature.settings.settingsScreens
import com.notjedi.tally.feature.splits.AttributeRoute
import com.notjedi.tally.feature.splits.GroupRoute
import com.notjedi.tally.feature.splits.PendingRoute
import com.notjedi.tally.feature.splits.SettlementQueueRoute
import com.notjedi.tally.feature.splits.SettleUpRoute
import com.notjedi.tally.feature.splits.SplitEditorRoute
import com.notjedi.tally.feature.splits.SplitsHubRoute
import com.notjedi.tally.feature.splits.splitEditorScreen
import com.notjedi.tally.feature.splits.splitsScreens
import com.notjedi.tally.feature.transaction.AddTxnRoute
import com.notjedi.tally.feature.transaction.TxnDetailRoute
import com.notjedi.tally.feature.transaction.transactionScreens
import com.notjedi.tally.gallery.DesignSystemGallery
import com.notjedi.tally.lock.AppLockState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object InsightsRoute
@Serializable data object GalleryRoute

data class AppState(val ready: Boolean = false, val prefs: UiPrefs = UiPrefs())

/** Seeds the database on first run and exposes device prefs (theme, photos). */
@HiltViewModel
class AppViewModel @Inject constructor(
    seed: SeedDefaults,
    settings: SettingsRepository,
    merchants: com.notjedi.tally.core.data.merchant.MerchantCatalogRepository,
) : ViewModel() {
    /** Lives here so rotating or switching theme (which recreates the activity) doesn't re-lock. */
    val lock = AppLockState()

    private val seeded = MutableStateFlow(false)

    val state: StateFlow<AppState> = combine(seeded, settings.uiPrefs) { ready, prefs -> AppState(ready, prefs) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppState())

    init {
        viewModelScope.launch {
            seed()
            seeded.value = true
            // Give merchants you already have their logos (once per catalog version).
            runCatching { merchants.matchExistingOnce() }
        }
    }
}

/** Shows "Deleted · Undo" for deletes made anywhere, and restores on tap. */
@HiltViewModel
class ShellViewModel @Inject constructor(val undo: UndoCenter, private val transactions: TransactionRepository) : ViewModel() {
    fun restore(e: UndoCenter.Event) = viewModelScope.launch { transactions.restore(e.deleted) }
    fun run(p: UndoCenter.Prompt) = viewModelScope.launch { p.run() }
}

private val tabs = listOf<Any>(HomeRoute, ActivityRoute, SplitsHubRoute, InsightsRoute)

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun TallyAppShell(nav: NavHostController = rememberNavController()) {
    val shell: ShellViewModel = hiltViewModel()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        shell.undo.events.collect { e ->
            val r = snackbar.showSnackbar(e.message, actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) shell.restore(e)
        }
    }
    LaunchedEffect(Unit) {
        shell.undo.prompts.collect { p ->
            val r = snackbar.showSnackbar(p.message, actionLabel = p.action, duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) shell.run(p)
        }
    }

    val activity = LocalActivity.current as ViewModelStoreOwner
    PreloadActivity(activity)
    val searchActivity = rememberSearchActivity(activity)

    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val tabIndex = tabs.indexOfFirst { route -> dest?.hasRoute(route::class) == true }

    fun selectTab(i: Int) = nav.navigate(tabs[i]) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    SharedTransitionLayout(Modifier.fillMaxSize().background(TallyTheme.colors.background)) {
      CompositionLocalProvider(LocalSharedTransitionScope provides this) {
      Box(Modifier.fillMaxSize()) {
        NavHost(
            nav,
            startDestination = HomeRoute,
            enterTransition = { enterFor(initialState, targetState) },
            exitTransition = { exitFor(initialState, targetState) },
            popEnterTransition = { popEnterFor(initialState, targetState) },
            popExitTransition = { popExitFor(initialState, targetState) },
        ) {
            homeScreen(
                onOpen = { nav.navigate(TxnDetailRoute(it.value, SharedKeys.FROM_HOME)) },
                onAttribute = { nav.navigate(AttributeRoute(it.value)) },
                onSeeAll = { selectTab(1) },
                onAdd = { nav.navigate(AddTxnRoute()) },
                onSettings = { nav.navigate(SettingsRoute) },
                onSearch = {
                    searchActivity()
                    selectTab(1)
                },
            )
            activityScreen(
                owner = activity,
                onOpen = { nav.navigate(TxnDetailRoute(it.value, SharedKeys.FROM_ACTIVITY)) },
                onSplit = { nav.navigate(SplitEditorRoute(it.value)) },
            )
            splitEditorScreen(onClose = { nav.popBackStack() })
            splitsScreens(
                onBack = { nav.popBackStack() },
                onOpenGroup = { nav.navigate(GroupRoute(it)) },
                onOpenPerson = { nav.navigate(CounterpartyDetailRoute(it)) },
                onOpenTxn = { nav.navigate(TxnDetailRoute(it)) },
                onSettle = { nav.navigate(SettleUpRoute(it)) },
                onOpenPending = { nav.navigate(PendingRoute(it)) },
                onOpenQueue = { nav.navigate(SettlementQueueRoute) },
                onAttribute = { nav.navigate(AttributeRoute(it)) },
            )
            composable<InsightsRoute> {
                ComingSoonScreen("Insights", "Your-share analytics and Ask Tally, the on-device assistant. Arrives in Phase 6.")
            }
            transactionScreens(
                onClose = { nav.popBackStack() },
                onEdit = { nav.navigate(AddTxnRoute(editId = it)) },
                onOpenCounterparty = { nav.navigate(CounterpartyDetailRoute(it)) },
                onSplit = { nav.navigate(SplitEditorRoute(it)) },
                onSettle = { nav.navigate(SettleUpRoute(it)) },
                // "Split this" on Add: replace the Add screen with the editor.
                onSplitNew = { id -> nav.navigate(SplitEditorRoute(id)) { popUpTo<AddTxnRoute> { inclusive = true } } },
                // Money from someone who owes you: replace Add with the Attribute screen.
                onAttributeNew = { id -> nav.navigate(AttributeRoute(id, fresh = true)) { popUpTo<AddTxnRoute> { inclusive = true } } },
                onAttribute = { nav.navigate(AttributeRoute(it)) },
                onOpenSplit = { nav.navigate(TxnDetailRoute(it)) },
                onOpenPending = { nav.navigate(PendingRoute(it)) },
            )
            settingsScreens(
                navigate = { nav.navigate(it) },
                onBack = { nav.popBackStack() },
                onPeople = { nav.navigate(CounterpartyListRoute) },
                onGallery = { nav.navigate(GalleryRoute) },
            )
            counterpartyScreens(
                onBack = { nav.popBackStack() },
                onOpen = { nav.navigate(CounterpartyDetailRoute(it.value)) },
                onOpenTxn = { nav.navigate(TxnDetailRoute(it.value)) },
                onSettle = { nav.navigate(SettleUpRoute(it.value)) },
                onPending = { nav.navigate(PendingRoute(it.value)) },
            )
            composable<GalleryRoute> { DesignSystemGallery(dark = TallyTheme.colors.isDark, onToggleTheme = {}) }
        }

        // The bar slides away on pushed screens. Its visibility scope is what lets the + button
        // morph into the Add screen (and back).
        var lastTab by remember { mutableIntStateOf(0) }
        if (tabIndex >= 0) lastTab = tabIndex
        AnimatedVisibility(
            visible = tabIndex >= 0,
            modifier = Modifier.align(Alignment.BottomCenter).aboveSharedRows(),
            enter = fadeIn(TallyMotion.standard()) + slideInVertically(TallyMotion.standard()) { it / 2 },
            // Gone fast (the 90ms fade-out) and all the way down, so it never ghosts over the next screen's own buttons.
            exit = fadeOut(TallyMotion.standard(TallyMotion.FADE_OUT)) + slideOutVertically(TallyMotion.standard()) { it },
        ) {
            ProvideNavAnimation {
                TallyBottomBar(
                    items = DefaultNavItems,
                    selectedIndex = lastTab,
                    onSelect = ::selectTab,
                    onAdd = { nav.navigate(AddTxnRoute()) },
                    modifier = Modifier.navigationBarsPadding().padding(bottom = 12.dp),
                )
            }
        }
        TallySnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = if (tabIndex >= 0) 88.dp else 16.dp),
        )
      }
      }
    }
}

// ---------------------------------------------------------------- screen transitions

private fun NavBackStackEntry.isTab() = tabs.any { destination.hasRoute(it::class) }

/** Screens that grow out of the element you tapped (row → detail, + → Add). */
private fun NavBackStackEntry.isContainer() =
    destination.hasRoute(TxnDetailRoute::class) ||
        (destination.hasRoute(AddTxnRoute::class) && toRoute<AddTxnRoute>().editId == null)

/**
 * Screens that shrink back into what they came from. Only detail: its row is on the screen
 * underneath, so a back swipe can follow it. The + button only returns once back completes (the
 * bar follows the current screen), so Add goes back like any other screen.
 */
private fun NavBackStackEntry.shrinksBack() = destination.hasRoute(TxnDetailRoute::class)

private const val UNDER_SHIFT = 0.25f

/**
 * Tab ↔ tab: fade through. The old tab is gone in 90ms; the new one fades in and settles from 92%.
 * Rows on both tabs slide across on top (see sharedRow).
 */
private fun fadeThroughIn(): EnterTransition {
    val d = TallyMotion.DURATION - TallyMotion.FADE_OUT
    return fadeIn(TallyMotion.standard(d, TallyMotion.FADE_OUT)) + scaleIn(TallyMotion.standard(d, TallyMotion.FADE_OUT), initialScale = 0.92f)
}

private fun fadeThroughOut(): ExitTransition = fadeOut(TallyMotion.standard(TallyMotion.FADE_OUT))

private fun enterFor(from: NavBackStackEntry, to: NavBackStackEntry): EnterTransition = when {
    from.isTab() && to.isTab() -> fadeThroughIn()
    to.isContainer() -> fadeIn(TallyMotion.standard())
    // The next screen slides in from the right edge, over the current one.
    else -> slideInHorizontally(TallyMotion.standard()) { it }
}

private fun exitFor(from: NavBackStackEntry, to: NavBackStackEntry): ExitTransition = when {
    from.isTab() && to.isTab() -> fadeThroughOut()
    // Stay put under the growing container, then go.
    to.isContainer() -> fadeOut(tween(1, delayMillis = TallyMotion.DURATION))
    // ...while this one drifts a quarter-width left and fades behind it.
    else -> fadeOut(TallyMotion.standard()) + slideOutHorizontally(TallyMotion.standard()) { -(it * UNDER_SHIFT).toInt() }
}

/**
 * Back. The predictive back gesture drives these too, so they follow your finger: the screen
 * shrinks and drifts right while the one underneath settles in, like the system's back-to-home
 * preview. Containers shrink back into the row or + button they came from.
 */
private fun popEnterFor(from: NavBackStackEntry, to: NavBackStackEntry): EnterTransition = when {
    from.isTab() && to.isTab() -> fadeThroughIn()
    from.shrinksBack() -> EnterTransition.None
    else -> fadeIn(TallyMotion.standard()) + scaleIn(TallyMotion.standard(), initialScale = 0.94f)
}

private fun popExitFor(from: NavBackStackEntry, to: NavBackStackEntry): ExitTransition = when {
    from.isTab() && to.isTab() -> fadeThroughOut()
    from.shrinksBack() -> fadeOut(TallyMotion.standard())
    // Stays solid while it shrinks and drifts with your finger; fades only in the last stretch,
    // so it never double-exposes over the screen underneath.
    else -> fadeOut(lateFade) + scaleOut(TallyMotion.standard(), targetScale = 0.9f) +
        slideOutHorizontally(TallyMotion.standard()) { it / 8 }
}

private val lateFade = keyframes<Float> {
    durationMillis = TallyMotion.DURATION
    1f at (TallyMotion.DURATION * 0.75f).toInt() using LinearEasing
}
