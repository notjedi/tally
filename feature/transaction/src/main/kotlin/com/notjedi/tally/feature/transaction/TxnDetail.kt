package com.notjedi.tally.feature.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.format.SignStyle
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.repository.UndoCenter
import com.notjedi.tally.core.data.split.SplitRepository
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.MetaPill
import com.notjedi.tally.core.designsystem.component.MeterSegment
import com.notjedi.tally.core.designsystem.component.SegmentedMeter
import com.notjedi.tally.core.designsystem.component.SettingsRow
import com.notjedi.tally.core.designsystem.component.SplitPill
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyButtonStyle
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyPill
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.containerTransform
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.designsystem.theme.Tone
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TransferDirection
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.split.SplitDetail
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.LocalMoneyFormatter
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

data class TxnDetailUiState(
    val loading: Boolean = true,
    val item: TransactionItem? = null,
    val deleted: Boolean = false,
    val split: SplitDetail? = null,
    /** Splits this money pays back (Phase 3). */
    val paid: List<com.notjedi.tally.core.model.split.PaidShare> = emptyList(),
)

@HiltViewModel
class TxnDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val transactions: TransactionRepository,
    private val undo: UndoCenter,
    splits: SplitRepository,
    private val attribution: com.notjedi.tally.core.data.split.AttributionRepository,
) : ViewModel() {
    private val id = TxnId(savedStateHandle.toRoute<TxnDetailRoute>().id)
    private val deleted = MutableStateFlow(false)

    val state: StateFlow<TxnDetailUiState> = combine(transactions.observe(id), deleted, splits.observe(id), attribution.paidBy(id)) { item, gone, split, paid ->
        TxnDetailUiState(loading = false, item = item, deleted = gone, split = split, paid = paid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TxnDetailUiState())

    fun undoAttribution() = viewModelScope.launch { attribution.undo(id) }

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
    onSplit: () -> Unit = {},
    onSettle: (personId: String) -> Unit = {},
    sharedKey: String? = null,
    onAttribute: () -> Unit = {},
    onUndoAttribution: () -> Unit = {},
    onOpenSplit: (txnId: String) -> Unit = {},
    onOpenPending: (personId: String) -> Unit = {},
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier.then(if (sharedKey != null) Modifier.containerTransform(sharedKey, TallyShapes.Card) else Modifier).fillMaxSize().background(c.background).statusBarsPadding().padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp),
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
                TransactionType.SETTLEMENT -> AmountText(
                    if (txn.direction == TransferDirection.IN) txn.amount else -txn.amount, t.amountLarge, color = c.splitStrong, sign = SignStyle.Always,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.category?.let { MetaPill(it.name, icon = TallyIcons.Tag) }
                item.accountName?.let { MetaPill(it, icon = TallyIcons.Bank) }
                if (txn.excludeFromReports) MetaPill("Excluded", icon = TallyIcons.EyeOff)
            }
        }

        state.split?.let { SplitSection(it, onSplit, onSettle, onOpenPending) }
        if (state.paid.isNotEmpty()) {
            PaidSection(state.paid, onAttribute, onUndoAttribution, onOpenSplit)
        } else if (state.split == null && cp?.kind == CounterpartyKind.PERSON &&
            (txn.type == TransactionType.INCOME || txn.type == TransactionType.EXPENSE)
        ) {
            TallyButton(
                if (txn.type == TransactionType.INCOME) "This pays back a split" else "This pays back what I owe",
                onAttribute, style = TallyButtonStyle.Secondary, icon = TallyIcons.Link, modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.split == null && txn.type == TransactionType.EXPENSE) {
            TallyButton("Split this expense", onSplit, style = TallyButtonStyle.Secondary, icon = TallyIcons.Split, modifier = Modifier.fillMaxWidth())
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

/** Mockup 04: real cost banner + who owes what on this bill. */
@Composable
private fun SplitSection(split: SplitDetail, onEdit: () -> Unit, onSettle: (String) -> Unit, onOpenPerson: (String) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    Row(
        Modifier.fillMaxWidth().background(c.inverseSurface, TallyShapes.Control).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Your real cost", style = t.caption, color = c.onInverseSurface.copy(alpha = 0.6f))
            AmountText(split.myShare, t.amountMedium, color = c.accentOnInverse)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("Only this counts toward", style = t.caption, color = c.onInverseSurface.copy(alpha = 0.6f))
            Text("your spending", style = t.labelSmall, color = c.onInverseSurface)
        }
    }
    TallyCard(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SplitPill("Split · ${split.shares.size} ways")
            Text(split.method.name.lowercase().replaceFirstChar { it.uppercase() }, style = t.caption, color = c.contentTertiary)
            Spacer(Modifier.weight(1f))
            Text(
                if (split.paidByMe) "${fmt.format(split.relevantSettled)} of ${fmt.format(split.relevantTotal)} back"
                else "Paid by ${split.paidBy.name}",
                style = t.labelSmall,
                color = c.content,
            )
        }
        Spacer(Modifier.height(10.dp))
        val relevant = split.relevant.filter { it.amount.isPositive }
        if (relevant.isNotEmpty()) {
            SegmentedMeter(relevant.map { MeterSegment(it.amount.minor.toFloat(), if (it.isSettled) c.income else c.warning) })
        }
        split.shares.forEach { share ->
            val isMe = share.person.id == split.selfId
            val tracked = share in split.relevant
            TallyDivider()
            // Tap a person to see everything pending with them.
            Row(
                Modifier.fillMaxWidth().then(if (isMe) Modifier else Modifier.clickable { onOpenPerson(share.person.id.value) }).padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                CounterpartyAvatar(share.person.name, share.person.kind, share.person.tone, share.person.photoPath, size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text("${if (isMe) "You" else share.person.name}  ·  ${fmt.format(share.amount)}", style = t.bodyStrong, color = c.content)
                    Text(
                        when {
                            isMe && split.paidByMe -> "Your share"
                            !tracked -> "Between them"
                            share.isSettled -> "Settled"
                            share.settled.isPositive -> "${fmt.format(share.settled)} paid so far"
                            isMe -> "You owe ${split.paidBy.name}"
                            else -> "Owes you"
                        },
                        style = t.caption,
                        color = if (tracked && !share.isSettled) c.splitStrong else c.contentTertiary,
                    )
                }
                when {
                    !tracked -> Unit
                    share.isSettled -> TallyPill("Settled", Tone.Mint, icon = TallyIcons.Check)
                    else -> {
                        val who = if (isMe) split.paidBy.id.value else share.person.id.value
                        Box(Modifier.clip(CircleShape).clickable { onSettle(who) }) {
                            TallyPill("${fmt.format(share.outstanding)} · Settle", c.inverseSurface, c.accentOnInverse, padding = PaddingValues(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TallyButton("Edit split", onEdit, style = TallyButtonStyle.Secondary, icon = TallyIcons.Split, modifier = Modifier.weight(1f))
        split.group?.let { g -> MetaPill(g.name, icon = TallyIcons.Users) }
    }
}

/** "Settles 2 splits": what this money paid back, each split tappable. */
@Composable
private fun PaidSection(paid: List<com.notjedi.tally.core.model.split.PaidShare>, onEdit: () -> Unit, onUndo: () -> Unit, onOpen: (String) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val total = paid.fold(com.notjedi.tally.core.model.money.Money.zero(paid.first().amount.currency)) { a, p -> a + p.amount }
    Column(
        Modifier.fillMaxWidth().clip(TallyShapes.Card).background(c.splitContainer).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Settles ${paid.size} ${if (paid.size == 1) "split" else "splits"}",
                style = t.label, color = c.splitInk, modifier = Modifier.weight(1f),
            )
            Text(fmt.format(total), style = t.label, color = c.splitStrong)
        }
        Text("This part isn't counted as income or spend.", style = t.caption, color = c.splitStrong)
        paid.forEach { p ->
            Row(
                Modifier.fillMaxWidth().clip(TallyShapes.ControlInner).background(c.surface).clickable { onOpen(p.splitTxnId.value) }.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(categoryIcon(p.icon), p.tone.toTone(), size = 32.dp, iconSize = 15.dp)
                Column(Modifier.weight(1f)) {
                    Text(p.title, style = t.bodyStrong, color = c.content, maxLines = 1)
                    Text(p.date.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)), style = t.caption, color = c.contentTertiary)
                }
                Text(fmt.format(p.amount), style = t.label, color = c.content)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TallyButton("Undo", onUndo, style = TallyButtonStyle.Secondary, modifier = Modifier.weight(1f))
            TallyButton("Edit", onEdit, icon = TallyIcons.Edit, modifier = Modifier.weight(1f))
        }
    }
}
