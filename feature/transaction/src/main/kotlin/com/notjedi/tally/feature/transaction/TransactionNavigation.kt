package com.notjedi.tally.feature.transaction

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.notjedi.tally.core.designsystem.motion.ProvideNavAnimation
import com.notjedi.tally.core.designsystem.motion.SharedKeys
import kotlinx.serialization.Serializable

/** New transaction ([editId] null) or edit. [type] preselects Expense/Income/Transfer. */
@Serializable
data class AddTxnRoute(val editId: String? = null, val type: String? = null)

@Serializable
data class TxnDetailRoute(val id: String, val from: String? = null)

fun NavGraphBuilder.transactionScreens(
    onClose: () -> Unit,
    onEdit: (id: String) -> Unit,
    onOpenCounterparty: (id: String) -> Unit = {},
    onSplit: (txnId: String) -> Unit = {},
    onSettle: (personId: String) -> Unit = {},
    onSplitNew: (txnId: String) -> Unit = {},
    onAttributeNew: (txnId: String) -> Unit = {},
    onAttribute: (txnId: String) -> Unit = {},
    onOpenSplit: (txnId: String) -> Unit = {},
    onOpenPending: (personId: String) -> Unit = {},
) {
    composable<AddTxnRoute> { entry ->
        val route = entry.toRoute<AddTxnRoute>()
        val vm: AddTxnViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.savedId) {
            val id = state.savedId ?: return@LaunchedEffect
            when {
                state.splitAfterSave -> onSplitNew(id.value)
                state.attributeAfterSave -> onAttributeNew(id.value)
                else -> onClose()
            }
        }
        val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickContact()) { uri ->
            uri?.let { vm.onAction(AddTxnAction.ImportContact(it.toString())) }
        }
        ProvideNavAnimation {
            AddTxnScreen(
                state, vm::onAction, onClose, onPickContact = { picker.launch(null) },
                sharedKey = SharedKeys.ADD.takeIf { route.editId == null },
            )
        }
    }
    composable<TxnDetailRoute> { entry ->
        val route = entry.toRoute<TxnDetailRoute>()
        val vm: TxnDetailViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.deleted) { if (state.deleted) onClose() }
        ProvideNavAnimation {
        TxnDetailScreen(state, sharedKey = route.from?.let { SharedKeys.txn(route.id, it) }, onBack = onClose, onEdit = { state.item?.let { onEdit(it.id.value) } }, onDelete = vm::delete, onDuplicate = vm::duplicate, onOpenCounterparty = onOpenCounterparty,
            onSplit = { state.item?.let { onSplit(it.id.value) } }, onSettle = onSettle,
            onAttribute = { onAttribute(route.id) }, onUndoAttribution = { vm.undoAttribution() }, onOpenSplit = onOpenSplit, onOpenPending = onOpenPending,
        )
        }
    }
}
