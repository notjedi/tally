package com.notjedi.tally.feature.settings

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable data object SettingsRoute
@Serializable data object CurrencyRoute
@Serializable data object AccountsRoute
@Serializable data object CategoriesRoute

fun NavGraphBuilder.settingsScreens(
    navigate: (Any) -> Unit,
    onBack: () -> Unit,
    onPeople: () -> Unit,
    onGallery: () -> Unit,
) {
    composable<SettingsRoute> {
        val vm: SettingsViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        SettingsScreen(
            state, vm, onBack,
            onCurrency = { navigate(CurrencyRoute) },
            onAccounts = { navigate(AccountsRoute) },
            onCategories = { navigate(CategoriesRoute) },
            onPeople = onPeople,
            onContacts = { navigate(ContactsSettingsRoute) },
            onGallery = onGallery,
        )
    }
    composable<CurrencyRoute> {
        val vm: CurrencyViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.done) { if (state.done) onBack() }
        CurrencyScreen(state, vm, onBack)
    }
    composable<AccountsRoute> {
        val vm: AccountsViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        AccountsScreen(state, vm, onBack)
    }
    composable<CategoriesRoute> {
        val vm: CategoriesViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        CategoriesScreen(state, vm, onBack)
    }
    contactsSettingsScreen(onBack)
}
