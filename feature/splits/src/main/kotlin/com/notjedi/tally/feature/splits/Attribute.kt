package com.notjedi.tally.feature.splits

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.repository.AccountRepository
import com.notjedi.tally.core.data.split.AttributeResult
import com.notjedi.tally.core.data.split.AttributionRepository
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.LoadingScreen
import com.notjedi.tally.core.designsystem.component.MeterSegment
import com.notjedi.tally.core.designsystem.component.SegmentedMeter
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyButtonStyle
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyFilterChip
import com.notjedi.tally.core.designsystem.component.TallyPill
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.TallyMotion
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountWithBalance
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.split.AttributionPlan
import com.notjedi.tally.core.model.split.Pick
import com.notjedi.tally.core.model.split.ShareLine
import com.notjedi.tally.core.model.split.Suggestion
import com.notjedi.tally.core.model.split.suggest
import com.notjedi.tally.core.model.split.tickAmount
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.sin

/** Attribute money with a person to the splits it pays back. [fresh] = opened right after saving it. */
@Serializable data class AttributeRoute(val txnId: String, val fresh: Boolean = false)

enum class AttributeMode { SETTLE, INCOME, REFUND, TRANSFER }

data class AttributeUiState(
    val plan: AttributionPlan? = null,
    /** shareId → minor units you put on it. Starts empty, or with what this money already pays. */
    val picks: Map<String, Long> = emptyMap(),
    val mode: AttributeMode = AttributeMode.SETTLE,
    val accounts: List<AccountWithBalance> = emptyList(),
    val transferAccount: AccountId? = null,
    val rejects: Int = 0,
    val done: Boolean = false,
    val fresh: Boolean = false,
) {
    val allocated: Long get() = picks.values.sum()
    val remaining: Long get() = (plan?.amount?.minor ?: 0) - allocated
    val over: Boolean get() = remaining < 0 || picks.any { (id, v) -> v > (plan?.shares?.firstOrNull { it.shareId == id }?.left?.minor ?: 0) }

    /** Hint for what's still uncovered. Never applied unless you tap Use this. */
    val suggestion: Suggestion?
        get() = plan?.let { p -> suggest(p.amount.minor, p.shares.map { it.ref }, picks.map { (id, v) -> Pick(id, v) }) }
}

sealed interface AttributeAction {
    data class Toggle(val shareId: String) : AttributeAction
    data class SetAmount(val shareId: String, val text: String) : AttributeAction
    data object UseSuggestion : AttributeAction
    data class SetMode(val mode: AttributeMode) : AttributeAction
    data class SetTransferAccount(val id: AccountId) : AttributeAction
    data object Save : AttributeAction
    data object Undo : AttributeAction
}

@HiltViewModel
class AttributeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: AttributionRepository,
    accounts: AccountRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<AttributeRoute>()
    private val txnId = TxnId(route.txnId)
    private val form = MutableStateFlow(AttributeUiState(fresh = route.fresh))

    val state: StateFlow<AttributeUiState> = combine(form, accounts.observeAll()) { f, accs -> f.copy(accounts = accs) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AttributeUiState(fresh = route.fresh))

    init {
        viewModelScope.launch {
            val plan = repo.plan(txnId)
            form.update { it.copy(plan = plan, picks = plan?.existing?.associate { p -> p.shareId to p.amount }.orEmpty()) }
        }
    }

    fun onAction(a: AttributeAction) {
        when (a) {
            is AttributeAction.Toggle -> form.update { s ->
                val line = s.plan?.shares?.firstOrNull { it.shareId == a.shareId } ?: return@update s
                if (a.shareId in s.picks) s.copy(picks = s.picks - a.shareId)
                else s.copy(picks = s.picks + (a.shareId to tickAmount(line.left.minor, s.remaining)))
            }
            is AttributeAction.SetAmount -> form.update { s ->
                val cur = s.plan?.amount?.currency ?: return@update s
                val minor = a.text.filter { it.isDigit() || it == '.' }.toBigDecimalOrNull()?.let { Money.of(it, cur).minor } ?: 0L
                s.copy(picks = s.picks + (a.shareId to minor))
            }
            AttributeAction.UseSuggestion -> form.update { s ->
                val sg = s.suggestion ?: return@update s
                s.copy(picks = s.picks + sg.picks.associate { it.shareId to it.amount })
            }
            is AttributeAction.SetMode -> form.update { it.copy(mode = a.mode) }
            is AttributeAction.SetTransferAccount -> form.update { it.copy(transferAccount = a.id) }
            AttributeAction.Save -> save()
            AttributeAction.Undo -> viewModelScope.launch { repo.undo(txnId); form.update { it.copy(done = true) } }
        }
    }

    private fun reject() = form.update { it.copy(rejects = it.rejects + 1) }

    private fun save() {
        val s = state.value
        viewModelScope.launch {
            val ok = when (s.mode) {
                AttributeMode.SETTLE -> {
                    val picks = s.picks.filterValues { it > 0 }.map { (id, v) -> Pick(id, v) }
                    picks.isNotEmpty() && repo.attribute(txnId, picks) is AttributeResult.Saved
                }
                AttributeMode.INCOME -> { repo.dismiss(txnId); true }
                AttributeMode.REFUND -> { repo.markRefund(txnId); true }
                AttributeMode.TRANSFER -> s.transferAccount?.let { repo.toTransfer(txnId, it) } ?: false
            }
            if (ok) form.update { it.copy(done = true) } else reject()
        }
    }
}

private val shortDate = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

@Composable
fun AttributeScreen(state: AttributeUiState, onAction: (AttributeAction) -> Unit, onLater: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val haptic = LocalHapticFeedback.current
    val plan = state.plan ?: return LoadingScreen()
    val cur = plan.amount.currency
    val person = plan.person

    // Refused Save: reject buzz and the standard 320ms shake on the meter.
    val shake = remember { Animatable(0f) }
    LaunchedEffect(state.rejects) {
        if (state.rejects == 0) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.Reject)
        shake.snapTo(0f)
        shake.animateTo(1f, tween(320, easing = LinearEasing))
        shake.snapTo(0f)
    }
    val shakePx = with(LocalDensity.current) { 10.dp.toPx() }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TallyTopBar(if (plan.incoming) "Money in" else "Money out", onBack = onLater)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (person != null) CounterpartyAvatar(person.name, person.kind, person.tone, person.photoPath, size = 52.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (plan.incoming) "+" else "−") + fmt.format(plan.amount) + (person?.let { (if (plan.incoming) " from " else " to ") + it.name } ?: ""),
                        style = t.titleMedium, color = c.content,
                    )
                    Text(listOfNotNull(plan.accountName, plan.date.format(shortDate)).joinToString(" · "), style = t.caption, color = c.contentTertiary)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TallyFilterChip("Settle splits", state.mode == AttributeMode.SETTLE, { onAction(AttributeAction.SetMode(AttributeMode.SETTLE)) }, icon = TallyIcons.Split)
                if (plan.incoming) {
                    TallyFilterChip("Income", state.mode == AttributeMode.INCOME, { onAction(AttributeAction.SetMode(AttributeMode.INCOME)) })
                    TallyFilterChip("Refund", state.mode == AttributeMode.REFUND, { onAction(AttributeAction.SetMode(AttributeMode.REFUND)) })
                } else {
                    TallyFilterChip("Just spend", state.mode == AttributeMode.INCOME, { onAction(AttributeAction.SetMode(AttributeMode.INCOME)) })
                }
                TallyFilterChip("Transfer", state.mode == AttributeMode.TRANSFER, { onAction(AttributeAction.SetMode(AttributeMode.TRANSFER)) })
            }

            when (state.mode) {
                AttributeMode.SETTLE -> SettleBlock(state, plan, onAction, Modifier.graphicsLayer {
                    val p = shake.value
                    translationX = sin(p * 4 * PI).toFloat() * shakePx * (1 - p)
                })
                AttributeMode.INCOME -> Note(
                    if (plan.incoming) "Keeps it as income. It won't show up as a repayment again." else "Keeps it as spending. It won't show up as a repayment again.",
                )
                AttributeMode.REFUND -> Note("Moves it to the Refund category and keeps it out of the queue. Linking it to the purchase comes later.")
                AttributeMode.TRANSFER -> {
                    Note(if (plan.incoming) "It came from one of your own accounts. Which one?" else "It went to one of your own accounts. Which one?")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.accounts.filter { it.account.name != plan.accountName }.take(4).forEach { a ->
                            TallyFilterChip(a.account.name, a.account.id == state.transferAccount, { onAction(AttributeAction.SetTransferAccount(a.account.id)) })
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (plan.state != null) {
                TallyButton("Undo", { onAction(AttributeAction.Undo) }, style = TallyButtonStyle.Secondary, modifier = Modifier.weight(1f))
            } else {
                TallyButton("Later", onLater, style = TallyButtonStyle.Secondary, modifier = Modifier.weight(1f))
            }
            val label = when (state.mode) {
                AttributeMode.SETTLE -> "Attribute " + fmt.format(Money(state.allocated.coerceAtLeast(0), cur))
                AttributeMode.INCOME -> if (plan.incoming) "Keep as income" else "Keep as spend"
                AttributeMode.REFUND -> "Mark refund"
                AttributeMode.TRANSFER -> "Make transfer"
            }
            TallyButton(
                label,
                {
                    val blocked = state.mode == AttributeMode.SETTLE && (state.over || state.allocated <= 0) ||
                        state.mode == AttributeMode.TRANSFER && state.transferAccount == null
                    // A blocked save is refused by the VM, which buzzes and shakes instead.
                    if (!blocked) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onAction(AttributeAction.Save)
                },
                icon = TallyIcons.Check,
                modifier = Modifier.weight(1.6f),
            )
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = TallyTheme.typography.bodySmall, color = TallyTheme.colors.contentSecondary)
}

@Composable
private fun SettleBlock(state: AttributeUiState, plan: AttributionPlan, onAction: (AttributeAction) -> Unit, meterModifier: Modifier) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val cur = plan.amount.currency
    if (plan.shares.isEmpty()) {
        Note(if (plan.person == null) "Add who it's from to settle splits with them." else "Nothing open with ${plan.person!!.name}.")
        return
    }

    // Hint: lilac banner, only ever applied by tapping Use this.
    state.suggestion?.let { sg ->
        val names = sg.picks.mapNotNull { p -> plan.shares.firstOrNull { it.shareId == p.shareId }?.title }
        val text = when (sg.kind) {
            Suggestion.Kind.EXACT_ONE -> "${names.first()} matches exactly"
            Suggestion.Kind.EXACT_COMBO ->
                if (names.size == 2) "${names[0]} + ${names[1]} add up to ${fmt.format(Money(state.remaining, cur))}"
                else "${names.size} splits add up to ${fmt.format(Money(state.remaining, cur))}"
            Suggestion.Kind.OLDEST_FIRST ->
                "Oldest first covers ${names.size} ${if (names.size == 1) "split" else "splits"}" +
                    (if (sg.leftover > 0) " · ${fmt.format(Money(sg.leftover, cur))} left over" else "")
        }
        val prefix = if (state.picks.isNotEmpty()) "${fmt.format(Money(state.remaining, cur))} left · " else ""
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.splitContainer).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(TallyIcons.Sparkle, null, Modifier.size(16.dp), tint = c.splitStrong)
            Text(prefix + text, style = t.captionStrong, color = c.splitInk, modifier = Modifier.weight(1f))
            Box(Modifier.clip(CircleShape).background(c.inverseSurface).clickable { onAction(AttributeAction.UseSuggestion) }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("Use this", style = t.labelSmall, color = c.accentOnInverse)
            }
        }
    }

    // Meter: one segment per pick; warning when over.
    val palette = listOf(c.split, c.splitStrong, c.income, c.info, c.rose)
    val segColor by animateColorAsState(if (state.over) c.warning else c.split, TallyMotion.standard(), label = "meter")
    Column(meterModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            AmountText(Money(state.allocated, cur), t.amountSmall, color = if (state.over) c.warningStrong else c.content, rolling = true)
            Text(" / " + fmt.format(plan.amount) + " allocated", style = t.caption, color = c.contentTertiary, modifier = Modifier.padding(bottom = 3.dp))
        }
        val total = plan.amount.minor.coerceAtLeast(state.allocated).toFloat()
        SegmentedMeter(
            plan.shares.mapIndexedNotNull { i, s ->
                state.picks[s.shareId]?.takeIf { it > 0 }?.let { MeterSegment(it.toFloat(), if (state.over) segColor else palette[i % palette.size]) }
            } + listOfNotNull(state.remaining.takeIf { it > 0 }?.let { MeterSegment(it.toFloat(), c.border) }),
            height = 10.dp,
        )
        if (total > 0 && state.over) Text("More than the money. Lower an amount.", style = t.captionStrong, color = c.warningStrong)
    }

    TallyCard(Modifier.animateContentSize(TallyMotion.standard())) {
        plan.shares.forEachIndexed { i, s ->
            if (i > 0) TallyDivider()
            ShareRow(
                s, picked = state.picks[s.shareId], exact = s.shareId !in state.picks && s.left.minor == state.remaining && state.remaining > 0,
                onToggle = { onAction(AttributeAction.Toggle(s.shareId)) },
                onAmount = { onAction(AttributeAction.SetAmount(s.shareId, it)) },
            )
        }
    }
}

@Composable
private fun ShareRow(s: ShareLine, picked: Long?, exact: Boolean, onToggle: () -> Unit, onAmount: (String) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val on = picked != null
    val box by animateColorAsState(if (on) c.inverseSurface else c.surface, TallyMotion.standard(), label = "check")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(box)
                .then(if (on) Modifier else Modifier.border(1.5.dp, c.border, RoundedCornerShape(7.dp))),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(TallyIcons.Check, null, Modifier.size(14.dp), tint = c.accentOnInverse) }
        IconTile(categoryIcon(s.icon), s.tone.toTone(), size = 36.dp, iconSize = 16.dp)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.title, style = t.bodyStrong, color = c.content, maxLines = 1)
                if (exact) TallyPill("exact", c.splitContainer, c.splitStrong)
            }
            Text(listOfNotNull(s.note?.takeIf { it.isNotBlank() && it != s.title }, s.groupName, s.date.format(shortDate)).joinToString(" · "), style = t.caption, color = c.contentTertiary)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (on) {
                AmountField(Money(picked!!, s.amount.currency), onAmount)
            } else {
                Text(fmt.format(s.left), style = t.label, color = c.content)
            }
            Text("of " + fmt.format(s.amount), style = t.caption, color = c.contentTertiary)
        }
    }
}

/** Compact editable amount for a ticked share. */
@Composable
private fun AmountField(value: Money, onChange: (String) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val text = value.toBigDecimal().stripTrailingZeros().let { if (it.signum() == 0) BigDecimal.ZERO else it }.toPlainString()
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(c.splitContainer).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(LocalMoneyFormatter.current.symbol(value.currency.code.value), style = t.label, color = c.splitStrong)
        BasicTextField(
            value = text,
            onValueChange = onChange,
            singleLine = true,
            textStyle = t.label.copy(color = c.splitInk, textAlign = TextAlign.End),
            cursorBrush = SolidColor(c.splitStrong),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(72.dp),
        )
    }
}
