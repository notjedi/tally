package com.notjedi.tally.feature.splits

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.format.MoneyFormatter
import com.notjedi.tally.core.data.repository.CounterpartyRepository
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.split.AttributionRepository
import com.notjedi.tally.core.designsystem.component.EmptyState
import com.notjedi.tally.core.designsystem.component.GroupLabel
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.LoadingScreen
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyButtonStyle
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.TallyMotion
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.counterparty.AliasKind
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.split.PersonPending
import com.notjedi.tally.core.model.split.QueueItem
import com.notjedi.tally.core.model.split.Remind
import com.notjedi.tally.core.model.split.RemindItem
import com.notjedi.tally.core.model.split.ShareLine
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.categoryIcon
import com.notjedi.tally.core.ui.toTone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@Serializable data object SettlementQueueRoute
@Serializable data class PendingRoute(val personId: String)

private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

// ================================================================ Queue

data class QueueUiState(val items: List<QueueItem>? = null)

@HiltViewModel
class SettlementQueueViewModel @Inject constructor(private val repo: AttributionRepository) : ViewModel() {
    val state: StateFlow<QueueUiState> = repo.queue().map { QueueUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QueueUiState())

    fun dismiss(id: TxnId) { viewModelScope.launch { repo.dismiss(id) } }
}

@Composable
fun SettlementQueueScreen(state: QueueUiState, onBack: () -> Unit, onAttribute: (TxnId) -> Unit, onDismiss: (TxnId) -> Unit, onOpenPerson: (CounterpartyId) -> Unit) {
    val c = TallyTheme.colors
    val items = state.items ?: return LoadingScreen()
    val haptic = LocalHapticFeedback.current
    LazyColumn(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { TallyTopBar("Repayments?", onBack = onBack) }
        item {
            Text(
                "Money with people you have open splits with. Pick what it pays back, or keep it as income.",
                style = TallyTheme.typography.bodySmall, color = c.contentSecondary,
            )
        }
        if (items.isEmpty()) item { EmptyState("Nothing to sort", "Money from people who owe you shows up here.", icon = TallyIcons.Check) }
        items(items, key = { it.txnId.value }) { item ->
            TallyCard(Modifier.animateItem(fadeInSpec = TallyMotion.standard(), placementSpec = TallyMotion.standard(), fadeOutSpec = TallyMotion.standard()), contentPadding = PaddingValues(14.dp)) {
                MoneyRow(item, onClick = { onOpenPerson(item.person.id) })
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TallyButton(if (item.incoming) "It's income" else "Just spend", { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onDismiss(item.txnId) }, style = TallyButtonStyle.Secondary, modifier = Modifier.weight(1f))
                    TallyButton("Settle splits", { onAttribute(item.txnId) }, icon = TallyIcons.Split, modifier = Modifier.weight(1.3f))
                }
            }
        }
    }
}

@Composable
internal fun MoneyRow(item: QueueItem, onClick: (() -> Unit)?) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CounterpartyAvatar(item.person.name, item.person.kind, item.person.tone, item.person.photoPath, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text((if (item.incoming) "From " else "To ") + item.person.name, style = t.bodyStrong, color = c.content)
            Text(listOfNotNull(item.date.format(dayMonth), item.accountName).joinToString(" · "), style = t.caption, color = c.contentTertiary)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text((if (item.incoming) "+" else "−") + fmt.format(item.amount), style = t.label, color = if (item.incoming) c.incomeStrong else c.content)
            if (item.allocated.isPositive) Text("${fmt.format(item.unallocated)} not attributed", style = t.caption, color = c.contentTertiary)
        }
    }
}

/** Lilac banner on the Splits tab: "2 look like repayments". */
@Composable
internal fun QueueBanner(items: List<QueueItem>, onClick: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.inverseSurface).clickable(onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(TallyIcons.Incoming, null, Modifier.size(18.dp), tint = c.onAccent)
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (items.size == 1) "1 payment looks like a repayment" else "${items.size} payments look like repayments",
                style = t.label, color = c.onInverseSurface,
            )
            Text(items.take(2).joinToString(" · ") { "${it.person.name} ${fmt.format(it.amount)}" }, style = t.caption, color = c.onInverseSurface.copy(alpha = 0.7f), maxLines = 1)
        }
        Icon(TallyIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.accentOnInverse)
    }
}

// ================================================================ Pending with one person

data class PendingUiState(
    val pending: PersonPending? = null,
    val phone: String? = null,
    val myUpi: String? = null,
    val myName: String? = null,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PendingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repo: AttributionRepository,
    people: CounterpartyRepository,
    settings: SettingsRepository,
) : ViewModel() {
    private val id = CounterpartyId(savedStateHandle.toRoute<PendingRoute>().personId)

    val state: StateFlow<PendingUiState> = combine(
        repo.pending(id),
        people.observe(id),
        settings.settings.flatMapLatest { s -> s.selfCounterpartyId?.let { people.observe(it) } ?: flowOf(null) },
        settings.settings,
    ) { p, person, self, s ->
        PendingUiState(
            pending = p,
            phone = person?.aliases?.firstOrNull { it.kind == AliasKind.PHONE }?.displayValue,
            myUpi = self?.aliases?.firstOrNull { it.kind == AliasKind.UPI }?.displayValue,
            myName = s.displayName ?: self?.counterparty?.name,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PendingUiState())
}

/** Builds the WhatsApp reminder for what [p] owes you. Nothing is sent: WhatsApp's compose screen opens. */
fun remindText(p: PersonPending, fmt: MoneyFormatter, myUpi: String?, myName: String?): String {
    val items = p.theyOwe.map { RemindItem(it.label, fmt.format(it.left), it.date.format(dayMonth)) }
    val total = p.theyOwe.fold(Money.zero(p.net.currency)) { a, s -> a + s.left }
    val link = myUpi?.let { Remind.upiLink(it, myName, total.toBigDecimal(), total.currency.code.value, if (items.size == 1) items.single().title else "Splits") }
    return Remind.message(p.person.name.substringBefore(' '), items, fmt.format(total), link)
}

fun openWhatsApp(context: Context, phone: String?, text: String) {
    val wa = Intent(Intent.ACTION_VIEW, Remind.whatsAppUrl(phone, text).toUri())
    try {
        context.startActivity(wa)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Remind"))
    }
}

@Composable
fun PendingScreen(
    state: PendingUiState,
    onBack: () -> Unit,
    onOpenTxn: (TxnId) -> Unit,
    onAttribute: (TxnId) -> Unit,
    onSettle: (CounterpartyId) -> Unit,
    onRemind: (String) -> Unit,
    onProfile: (CounterpartyId) -> Unit,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val p = state.pending ?: return LoadingScreen()
    var showSettled by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TallyTopBar("Pending", onBack = onBack)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.splitContainer).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onProfile(p.person.id) }) {
                CounterpartyAvatar(p.person.name, p.person.kind, p.person.tone, p.person.photoPath, size = 44.dp)
                Text(p.person.name, style = t.titleSmall, color = c.splitInk, modifier = Modifier.weight(1f))
                Icon(TallyIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.splitStrong)
            }
            Text(
                when {
                    p.net.isZero -> "All square"
                    p.net.isPositive -> "${p.person.name.substringBefore(' ')} owes you"
                    else -> "You owe ${p.person.name.substringBefore(' ')}"
                },
                style = t.captionStrong, color = if (p.net.isNegative) c.expense else c.splitStrong,
            )
            AmountText(p.net.abs(), t.amountLarge, color = c.splitInk, rolling = true)
            if (!p.net.isZero) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (p.theyOwe.isNotEmpty()) {
                        TallyButton("Remind", { onRemind(remindText(p, fmt, state.myUpi, state.myName)) }, style = TallyButtonStyle.Secondary, icon = TallyIcons.Send, modifier = Modifier.weight(1f))
                    }
                    TallyButton("Settle up", { onSettle(p.person.id) }, icon = TallyIcons.Check, modifier = Modifier.weight(1f))
                }
                if (p.theyOwe.isNotEmpty() && state.myUpi == null) {
                    Text("Add your UPI ID in Settings to put a pay link in reminders.", style = t.caption, color = c.splitStrong)
                }
            }
        }

        if (p.unattributed.isNotEmpty()) {
            GroupLabel("Not attributed yet")
            TallyCard {
                p.unattributed.forEachIndexed { i, item ->
                    if (i > 0) TallyDivider()
                    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) { MoneyRow(item, onClick = null) }
                        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(c.inverseSurface).clickable { onAttribute(item.txnId) }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text("Attribute", style = t.labelSmall, color = c.accentOnInverse)
                        }
                    }
                }
            }
        }
        ShareSection("They owe you", p.theyOwe, fmt, onOpenTxn)
        ShareSection("You owe them", p.youOwe, fmt, onOpenTxn)
        if (p.theyOwe.isEmpty() && p.youOwe.isEmpty() && p.unattributed.isEmpty()) {
            EmptyState("Nothing pending", "Splits with ${p.person.name} show up here.", icon = TallyIcons.Split)
        }
        if (p.settled.isNotEmpty()) {
            Text(
                if (showSettled) "Hide settled" else "Settled recently (${p.settled.size})",
                style = t.captionStrong, color = c.contentSecondary,
                modifier = Modifier.clickable { showSettled = !showSettled }.padding(vertical = 4.dp),
            )
            if (showSettled) Box(Modifier.animateContentSize(TallyMotion.standard())) { ShareSection(null, p.settled, fmt, onOpenTxn) }
        }
    }
}

@Composable
private fun ShareSection(label: String?, lines: List<ShareLine>, fmt: MoneyFormatter, onOpenTxn: (TxnId) -> Unit) {
    if (lines.isEmpty()) return
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (label != null) {
            val total = lines.fold(Money.zero(lines.first().amount.currency)) { a, s -> a + s.left }
            GroupLabel(label, trailing = fmt.format(total))
        }
        TallyCard {
            lines.forEachIndexed { i, s ->
                if (i > 0) TallyDivider()
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenTxn(s.splitTxnId) }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(categoryIcon(s.icon), s.tone.toTone(), size = 36.dp, iconSize = 16.dp)
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = t.bodyStrong, color = c.content, maxLines = 1)
                        Text(listOfNotNull(s.note?.takeIf { it.isNotBlank() && it != s.title }, s.groupName, s.date.format(dayMonth)).joinToString(" · "), style = t.caption, color = c.contentTertiary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(if (s.left.isZero) "Settled" else fmt.format(s.left), style = t.label, color = if (s.left.isZero) c.contentTertiary else c.content)
                        if (s.left != s.amount) Text("of " + fmt.format(s.amount), style = t.caption, color = c.contentTertiary)
                    }
                }
            }
        }
    }
}

/** Opens WhatsApp from a composable. */
@Composable
fun rememberRemind(phone: String?): (String) -> Unit {
    val context = LocalContext.current
    return remember(phone) { { text: String -> openWhatsApp(context, phone, text) } }
}
