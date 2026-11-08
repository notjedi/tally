package com.notjedi.tally.feature.splits

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable data class SplitEditorRoute(val txnId: String)

fun NavGraphBuilder.splitEditorScreen(onClose: () -> Unit) {
    composable<SplitEditorRoute> {
        val vm: SplitEditorViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.form.done) { if (state.form.done) onClose() }
        SplitEditorScreen(state, vm::onAction, onClose)
    }
}

fun NavGraphBuilder.splitsScreens(
    onBack: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenTxn: (String) -> Unit,
    onSettle: (String) -> Unit,
) {
    composable<SplitsHubRoute> {
        val vm: SplitsHubViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        SplitsHubScreen(
            state,
            onSaveGroup = vm::saveGroup,
            onOpenGroup = { onOpenGroup(it.value) },
            onOpenPerson = { onOpenPerson(it.value) },
            onSettle = { onSettle(it.value) },
        )
    }
    composable<GroupRoute> {
        val vm: GroupViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        GroupScreen(state, vm, onBack, onOpenTxn = { onOpenTxn(it.value) }, onOpenPerson = { onOpenPerson(it.value) }, onSettle = { onSettle(it.value) })
    }
    composable<SettleUpRoute> {
        val vm: SettleUpViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.done) { if (state.done) onBack() }
        SettleUpScreen(state, vm, onBack)
    }
}
