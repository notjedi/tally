package com.notjedi.tally.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.repository.UndoCenter
import com.notjedi.tally.core.data.usecase.SeedDefaults
import com.notjedi.tally.core.designsystem.component.DefaultNavItems
import com.notjedi.tally.core.designsystem.component.SettingsRow
import com.notjedi.tally.core.designsystem.component.TallyBottomBar
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallySnackbarHost
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.settings.UiPrefs
import com.notjedi.tally.core.ui.ComingSoonScreen
import com.notjedi.tally.feature.activity.ActivityRoute
import com.notjedi.tally.feature.activity.activityScreen
import com.notjedi.tally.feature.home.HomeRoute
import com.notjedi.tally.feature.home.homeScreen
import com.notjedi.tally.feature.transaction.AddTxnRoute
import com.notjedi.tally.feature.transaction.TxnDetailRoute
import com.notjedi.tally.feature.transaction.transactionScreens
import com.notjedi.tally.gallery.DesignSystemGallery
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object SplitsRoute
@Serializable data object InsightsRoute
@Serializable data object SettingsRoute
@Serializable data object GalleryRoute

data class AppState(val ready: Boolean = false, val prefs: UiPrefs = UiPrefs())

/** Seeds the database on first run and exposes device prefs (theme, photos). */
@HiltViewModel
class AppViewModel @Inject constructor(seed: SeedDefaults, settings: SettingsRepository) : ViewModel() {
    private val seeded = MutableStateFlow(false)

    val state: StateFlow<AppState> = combine(seeded, settings.uiPrefs) { ready, prefs -> AppState(ready, prefs) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppState())

    init {
        viewModelScope.launch {
            seed()
            seeded.value = true
        }
    }
}

/** Shows "Deleted · Undo" for deletes made anywhere, and restores on tap. */
@HiltViewModel
class ShellViewModel @Inject constructor(val undo: UndoCenter, private val transactions: TransactionRepository) : ViewModel() {
    fun restore(e: UndoCenter.Event) = viewModelScope.launch { transactions.restore(e.deleted) }
}

private val tabs = listOf<Any>(HomeRoute, ActivityRoute, SplitsRoute, InsightsRoute)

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

    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val tabIndex = tabs.indexOfFirst { route -> dest?.hasRoute(route::class) == true }

    fun selectTab(i: Int) = nav.navigate(tabs[i]) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Box(Modifier.fillMaxSize().background(TallyTheme.colors.background)) {
        NavHost(nav, startDestination = HomeRoute) {
            homeScreen(
                onOpen = { nav.navigate(TxnDetailRoute(it.value)) },
                onSeeAll = { selectTab(1) },
                onAdd = { nav.navigate(AddTxnRoute()) },
                onSettings = { nav.navigate(SettingsRoute) },
            )
            activityScreen(onOpen = { nav.navigate(TxnDetailRoute(it.value)) })
            composable<SplitsRoute> {
                ComingSoonScreen("Splits", "Split bills with friends, track who owes what, and settle up. Arrives in Phase 2.")
            }
            composable<InsightsRoute> {
                ComingSoonScreen("Insights", "Your-share analytics and Ask Tally, the on-device assistant. Arrives in Phase 6.")
            }
            transactionScreens(
                onClose = { nav.popBackStack() },
                onEdit = { nav.navigate(AddTxnRoute(editId = it)) },
            )
            composable<SettingsRoute> { SettingsPlaceholder(onBack = { nav.popBackStack() }, onGallery = { nav.navigate(GalleryRoute) }) }
            composable<GalleryRoute> { DesignSystemGallery(dark = TallyTheme.colors.isDark, onToggleTheme = {}) }
        }

        if (tabIndex >= 0) {
            TallyBottomBar(
                items = DefaultNavItems,
                selectedIndex = tabIndex,
                onSelect = ::selectTab,
                onAdd = { nav.navigate(AddTxnRoute()) },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
            )
        }
        TallySnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = if (tabIndex >= 0) 88.dp else 16.dp),
        )
    }
}

/** Settings arrive in step 10; until then this only links to the design-system gallery. */
@Composable
private fun SettingsPlaceholder(onBack: () -> Unit, onGallery: () -> Unit) {
    Column(Modifier.fillMaxSize().background(TallyTheme.colors.background).statusBarsPadding().padding(horizontal = 20.dp)) {
        TallyTopBar("Settings", onBack = onBack)
        TallyCard {
            SettingsRow("Design system", subtitle = "Tokens and components", icon = TallyIcons.Grid, onClick = onGallery)
        }
    }
}
