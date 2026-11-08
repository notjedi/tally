package com.notjedi.tally.feature.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.format.SignStyle
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.repository.UndoCenter
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.MetaPill
import com.notjedi.tally.core.designsystem.component.SettingsRow
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.designsystem.theme.Tone
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.categoryIcon
import com.notjedi.tally.core.ui.toTone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class TxnDetailUiState(val loading: Boolean = true, val item: TransactionItem? = null, val deleted: Boolean = false)

@HiltViewModel
class TxnDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val transactions: TransactionRepository,
    private val undo: UndoCenter,
) : ViewModel() {
    private val id = TxnId(savedStateHandle.toRoute<TxnDetailRoute>().id)
    private val deleted = MutableStateFlow(false)

    val state: StateFlow<TxnDetailUiState> = combine(transactions.observe(id), deleted) { item, gone ->
        TxnDetailUiState(loading = false, item = item, deleted = gone)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TxnDetailUiState())

    fun delete() = viewModelScope.launch {
        val removed = transactions.delete(id) ?: return@launch
        undo.deleted("Transaction deleted", removed)
        deleted.value = true
    }

    /** Saves a copy dated now; you land on the copy's detail via the list. */
    fun duplicate() = viewModelScope.launch {
        val draft = transactions.draftFor(id) ?: return@launch
        transactions.save(draft.copy(editing = null, occurredAt = java.time.Instant.now()))
    }
}

private val whenFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy · h:mm a", Locale.ENGLISH)

@Composable
fun TxnDetailScreen(
    state: TxnDetailUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onOpenCounterparty: (String) -> Unit = {},
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().padding(horizontal = 20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TallyTopBar(title = "", onBack = onBack) {
            TallyIconButton(TallyIcons.Edit, "Edit", onEdit)
            Box {
                TallyIconButton(TallyIcons.More, "More", { menu = true })
                DropdownMenu(menu, { menu = false }, containerColor = c.surface) {
                    DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Delete", color = c.expense) }, onClick = { menu = false; onDelete() })
                }
            }
        }
        val item = state.item ?: return@Column
        val txn = item.transaction
        val cp = item.counterparty

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                txn.type == TransactionType.TRANSFER -> IconTile(TallyIcons.Transfer, Tone.Neutral, size = 64.dp, iconSize = 28.dp)
                cp != null && cp.kind == CounterpartyKind.PERSON -> CounterpartyAvatar(cp.name, cp.kind, cp.tone, cp.photoPath, size = 64.dp)
                item.category != null -> IconTile(categoryIcon(item.category!!.icon), item.category!!.tone.toTone(), size = 64.dp, iconSize = 28.dp)
                cp != null -> CounterpartyAvatar(cp.name, cp.kind, cp.tone, cp.photoPath, size = 64.dp)
            }
            Text(item.title, style = t.bodyStrong.copy(fontSize = t.titleSmall.fontSize), color = c.contentSecondary)
            when (txn.type) {
                TransactionType.EXPENSE -> AmountText(-txn.amount, t.amountLarge)
                TransactionType.INCOME -> AmountText(txn.amount, t.amountLarge, color = c.income, sign = SignStyle.Always)
                TransactionType.TRANSFER -> AmountText(txn.amount, t.amountLarge, sign = SignStyle.Never)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.category?.let { MetaPill(it.name, icon = TallyIcons.Tag) }
                item.accountName?.let { MetaPill(it, icon = TallyIcons.Bank) }
                if (txn.excludeFromReports) MetaPill("Excluded", icon = TallyIcons.EyeOff)
            }
        }

        TallyCard {
            if (txn.type == TransactionType.TRANSFER) {
                SettingsRow("From", value = item.accountName, icon = TallyIcons.Outgoing)
                TallyDivider()
                SettingsRow("To", value = item.otherAccountName ?: "Unmatched", icon = TallyIcons.Incoming)
                TallyDivider()
            } else if (cp != null) {
                SettingsRow(if (txn.type == TransactionType.INCOME) "From" else "Paid to", value = cp.name, icon = if (cp.kind == CounterpartyKind.PERSON) TallyIcons.Person else TallyIcons.Store, onClick = { onOpenCounterparty(cp.id.value) })
                TallyDivider()
            }
            SettingsRow("When", value = txn.occurredAt.atZone(ZoneId.systemDefault()).format(whenFormat), icon = TallyIcons.Calendar)
            txn.note?.let {
                TallyDivider()
                SettingsRow("Note", value = it, icon = TallyIcons.Edit)
            }
            TallyDivider()
            SettingsRow("Source", value = "Added manually", icon = TallyIcons.Sms)
        }
    }
}
