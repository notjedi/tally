package com.notjedi.tally.feature.counterparty

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.ledger.TxnId

fun NavGraphBuilder.counterpartyScreens(
    onBack: () -> Unit,
    onOpen: (CounterpartyId) -> Unit,
    onOpenTxn: (TxnId) -> Unit,
    onSettle: (CounterpartyId) -> Unit = {},
    onPending: (CounterpartyId) -> Unit = {},
) {
    composable<CounterpartyListRoute> {
        val vm: CounterpartyListViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.createdId) {
            state.createdId?.let { onOpen(it); vm.consumeCreated() }
        }
        CounterpartyListScreen(state, vm, onBack, onOpen)
    }
    composable<CounterpartyDetailRoute> {
        val vm: CounterpartyDetailViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        // System contact picker: one-time access to the chosen contact, no permission needed.
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
            uri?.let { vm.linkContact(it.toString()) }
        }
        CounterpartyDetailScreen(state, vm, onBack, onOpenTxn, onPickContact = { picker.launch(null) }, onSettle = { onSettle(vm.id) }, onPending = { onPending(vm.id) })
    }
}
