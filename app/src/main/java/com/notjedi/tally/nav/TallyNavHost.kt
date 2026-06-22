package com.notjedi.tally.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.notjedi.tally.design.components.TallyScaffold
import com.notjedi.tally.ui.accounts.AccountDetailRoute
import com.notjedi.tally.ui.accounts.AccountFormRoute
import com.notjedi.tally.ui.accounts.AccountsRoute
import com.notjedi.tally.ui.budgets.BudgetFormRoute
import com.notjedi.tally.ui.budgets.BudgetsRoute
import com.notjedi.tally.ui.categories.CategoriesRoute
import com.notjedi.tally.ui.edittxn.AddEditTxnRoute
import com.notjedi.tally.ui.home.HomeRoute
import com.notjedi.tally.ui.about.AboutRoute
import com.notjedi.tally.ui.more.MoreRoute
import com.notjedi.tally.ui.settings.SettingsRoute
import com.notjedi.tally.ui.tags.TagsRoute
import com.notjedi.tally.ui.txns.TransactionsRoute

@Composable
fun TallyNavHost(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    // Determine selected route for bottom bar highlighting
    val selectedRoute = when {
        destination?.hasRoute<Home>() == true -> "home"
        destination?.hasRoute<Accounts>() == true -> "accounts"
        destination?.hasRoute<Budgets>() == true -> "budgets"
        destination?.hasRoute<More>() == true -> "more"
        else -> "home"
    }

    // FAB shows only on Home — the add-transaction button is not relevant on other tabs
    val showFab = destination?.hasRoute<Home>() == true

    TallyScaffold(
        items = bottomNavItems,
        selectedRoute = selectedRoute,
        showFab = showFab,
        onSelect = { route ->
            val dest = when (route) {
                "home" -> Home
                "accounts" -> Accounts
                "budgets" -> Budgets
                "more" -> More
                else -> Home
            }
            navController.navigate(dest) {
                launchSingleTop = true
                popUpTo(Home) { saveState = true }
                restoreState = true
            }
        },
        onFab = { navController.navigate(EditTransaction()) },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.padding(padding),
        ) {
            composable<Home> {
                HomeRoute(
                    onTxnClick = { id -> navController.navigate(EditTransaction(id)) },
                    onAccountClick = { id -> navController.navigate(AccountDetail(id)) },
                    onSeeAllTxns = { navController.navigate(Transactions) },
                )
            }
            composable<Accounts> {
                AccountsRoute(
                    onAccountClick = { id -> navController.navigate(AccountDetail(id)) },
                    onAdd = { navController.navigate(AccountForm()) },
                )
            }
            composable<AccountForm> {
                AccountFormRoute(onClose = { navController.popBackStack() })
            }
            composable<AccountDetail> {
                AccountDetailRoute(
                    onTxnClick = { id -> navController.navigate(EditTransaction(id)) },
                    onEdit = { id -> navController.navigate(AccountForm(id)) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable<Budgets> {
                BudgetsRoute(
                    onItem = { id -> navController.navigate(BudgetForm(id)) },
                    onAdd = { navController.navigate(BudgetForm()) },
                )
            }
            composable<BudgetForm> {
                BudgetFormRoute(onClose = { navController.popBackStack() })
            }
            composable<More> {
                MoreRoute(
                    onCategories = { navController.navigate(Categories) },
                    onTags = { navController.navigate(Tags) },
                    onSettings = { navController.navigate(SettingsRoute) },
                    onAbout = { navController.navigate(AboutRoute) },
                )
            }
            composable<SettingsRoute> {
                SettingsRoute(onClose = { navController.popBackStack() })
            }
            composable<AboutRoute> {
                AboutRoute(onClose = { navController.popBackStack() })
            }
            composable<Categories> {
                CategoriesRoute(onClose = { navController.popBackStack() })
            }
            composable<Tags> {
                TagsRoute(onClose = { navController.popBackStack() })
            }
            composable<Transactions> {
                TransactionsRoute(
                    onTxnClick = { id -> navController.navigate(EditTransaction(id)) },
                    onClose = { navController.popBackStack() },
                )
            }
            composable<EditTransaction> {
                AddEditTxnRoute(onClose = { navController.popBackStack() })
            }
        }
    }
}
