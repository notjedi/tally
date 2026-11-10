package com.notjedi.tally.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.notjedi.tally.core.data.format.MoneyStyle
import com.notjedi.tally.core.data.format.SignStyle
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.split.SplitRepository
import com.notjedi.tally.core.designsystem.component.DayBar
import com.notjedi.tally.core.designsystem.component.EmptyState
import com.notjedi.tally.core.designsystem.component.SectionHeader
import com.notjedi.tally.core.designsystem.component.TallyBarChart
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyPill
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.ProvideNavAnimation
import com.notjedi.tally.core.designsystem.motion.SharedKeys
import com.notjedi.tally.core.designsystem.motion.containerTransform
import com.notjedi.tally.core.designsystem.motion.sharedRow
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.ledger.MonthSummary
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.period.Period
import com.notjedi.tally.core.model.split.NetBalance
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.TransactionItemRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@Serializable
data object HomeRoute

data class HomeUiState(
    val loading: Boolean = true,
    val greeting: String = "",
    val name: String? = null,
    val summary: MonthSummary? = null,
    val today: LocalDate = LocalDate.MIN,
    val recent: List<TransactionItem> = emptyList(),
    val net: NetBalance? = null,
    /** Newest money that looks like a repayment (the lime nudge). */
    val nudge: com.notjedi.tally.core.model.split.QueueItem? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    transactions: TransactionRepository,
    settings: SettingsRepository,
    splits: SplitRepository,
    private val attribution: com.notjedi.tally.core.data.split.AttributionRepository,
    private val clock: Clock,
) : ViewModel() {

    private val period = settings.settings.map { Period.containing(LocalDate.now(clock), it.monthStartDay) }

    val state: StateFlow<HomeUiState> = combine(
        settings.settings,
        period.flatMapLatest { transactions.summary(it) },
        transactions.recent(5),
        splits.net(),
        attribution.queue(),
    ) { s, summary, recent, net, queue ->
        HomeUiState(
            loading = false,
            greeting = greeting(LocalTime.now(clock)),
            name = s.displayName,
            summary = summary,
            today = LocalDate.now(clock),
            recent = recent,
            net = net,
            nudge = queue.firstOrNull(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun dismissNudge(id: TxnId) { viewModelScope.launch { attribution.dismiss(id) } }

    private fun greeting(t: LocalTime) = when (t.hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
}

fun NavGraphBuilder.homeScreen(
    onOpen: (TxnId) -> Unit,
    onSeeAll: () -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit = onSeeAll,
    onAttribute: (TxnId) -> Unit = {},
) {
    composable<HomeRoute> {
        val vm: HomeViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        ProvideNavAnimation { HomeScreen(state, onOpen, onSeeAll, onAdd, onSettings, onSearch, onAttribute, vm::dismissNudge) }
    }
}

private val monthFormat = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onOpen: (TxnId) -> Unit,
    onSeeAll: () -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit = onSeeAll,
    onAttribute: (TxnId) -> Unit = {},
    onDismissNudge: (TxnId) -> Unit = {},
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("${state.greeting},".takeIf { state.name != null } ?: state.greeting, style = t.greeting, color = c.contentSecondary)
                Text(state.name ?: "Tally", style = t.titleLarge, color = c.content)
            }
            TallyIconButton(TallyIcons.Search, "Search", onSearch)
            TallyIconButton(TallyIcons.Settings, "Settings", onSettings)
        }

        state.summary?.let { HeroCard(it, state.today, state.net) }

        // Collapses away once you attribute or dismiss it; the hero's Income stat rolls with it.
        androidx.compose.animation.AnimatedVisibility(
            state.nudge != null,
            enter = androidx.compose.animation.expandVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                androidx.compose.animation.fadeIn(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
            exit = androidx.compose.animation.shrinkVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                androidx.compose.animation.fadeOut(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
        ) {
            // Keep showing the last item while it animates out.
            var last by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(state.nudge) }
            state.nudge?.let { last = it }
            last?.let { RepaymentNudge(it, onAttribute, onDismissNudge) }
        }

        if (state.recent.isEmpty() && !state.loading) {
            EmptyState(
                title = "Log your first expense",
                body = "Everything you add shows up here, grouped by day in Activity.",
                action = "Add expense",
                onAction = onAdd,
            )
        } else if (state.recent.isNotEmpty()) {
            SectionHeader("Recent", action = "See all", onAction = onSeeAll)
            TallyCard {
                state.recent.forEachIndexed { i, item ->
                    if (i > 0) TallyDivider()
                    TransactionItemRow(
                        item,
                        onClick = { onOpen(item.id) },
                        modifier = Modifier.containerTransform(SharedKeys.txn(item.id.value, SharedKeys.FROM_HOME), TallyShapes.Control).background(c.surface)
                            .sharedRow(SharedKeys.row(item.id.value)),
                    )
                }
            }
        }
    }
}

/** Ink hero from mockup 01: month spend, day bars, Income · Spent · Net. */
@Composable
private fun HeroCard(s: MonthSummary, today: LocalDate, net: NetBalance?) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val on = c.onInverseSurface
    val elapsed = s.period.daysElapsed(today)
    val shownDays = s.days.take(elapsed.coerceAtLeast(1))
    Column(
        Modifier.fillMaxWidth().background(c.inverseSurface, TallyShapes.Hero).padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Spent in ${s.period.label.format(monthFormat)}", style = t.captionStrong, color = on.copy(alpha = 0.6f), modifier = Modifier.weight(1f))
            TallyPill("$elapsed of ${s.period.days} days", c.inverseSurfaceRaised, on, icon = TallyIcons.Calendar)
        }
        AmountText(s.spent, t.amountHero, color = on, moneyStyle = MoneyStyle.Auto, rolling = true)
        s.projectedSpend(today)?.let { p ->
            Text("On pace for ${fmt.format(p, MoneyStyle.Compact)} this month", style = t.caption, color = on.copy(alpha = 0.7f))
        }
        TallyBarChart(shownDays.map { DayBar(it.spent.minor.toFloat(), it.fronted.minor.toFloat()) }, daysInPeriod = s.period.days)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend(on, "Your share")
            if (s.fronted.isPositive) Legend(c.split, "Fronted for friends")
            Spacer(Modifier.weight(1f))
            Text("Today", style = t.captionStrong, color = c.accentOnInverse)
        }
        androidx.compose.material3.HorizontalDivider(thickness = 1.dp, color = on.copy(alpha = 0.12f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Income", s.income, c.onInverseSurface, Modifier.weight(1f))
            if (net != null && (net.owedToYou.isPositive || net.youOwe.isPositive)) {
                Stat("Owed to you", net.owedToYou, c.split, Modifier.weight(1f))
            } else {
                Stat("Spent", s.spent, c.onInverseSurface, Modifier.weight(1f))
            }
            Stat("Net", s.net, c.accentOnInverse, Modifier.weight(1f), signed = true)
        }
    }
}

@Composable
private fun Stat(label: String, value: Money, color: androidx.compose.ui.graphics.Color, modifier: Modifier, signed: Boolean = false) {
    val t = TallyTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = t.caption, color = TallyTheme.colors.onInverseSurface.copy(alpha = 0.55f))
        AmountText(value, t.label, color = color, sign = if (signed) SignStyle.Always else SignStyle.Auto, rolling = true)
    }
}

@Composable
private fun Legend(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(Modifier.size(8.dp).background(color, androidx.compose.foundation.shape.CircleShape))
        Text(label, style = TallyTheme.typography.caption, color = TallyTheme.colors.onInverseSurface.copy(alpha = 0.7f))
    }
}

/** Lime card from mockup 01: money from someone who owes you. Nothing is matched until you pick. */
@Composable
private fun RepaymentNudge(item: com.notjedi.tally.core.model.split.QueueItem, onAttribute: (TxnId) -> Unit, onDismiss: (TxnId) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val first = item.person.name.substringBefore(' ')
    Column(
        Modifier.fillMaxWidth().background(c.accent, TallyShapes.Card).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            com.notjedi.tally.core.ui.CounterpartyAvatar(item.person.name, item.person.kind, item.person.tone, item.person.photoPath, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    if (item.incoming) "$first sent ${fmt.format(item.amount)}" else "You paid $first ${fmt.format(item.amount)}",
                    style = t.label, color = c.onAccent,
                )
                Text(
                    if (item.incoming) "Paying back splits? Pick which ones." else "Paying back what you owe? Pick which ones.",
                    style = t.caption, color = c.onAccent.copy(alpha = 0.75f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.notjedi.tally.core.designsystem.component.TallyButton(
                "Settle splits", { onAttribute(item.txnId) }, icon = TallyIcons.Split, modifier = Modifier.weight(1.3f),
            )
            androidx.compose.foundation.layout.Box(
                Modifier.weight(1f).height(48.dp).clip(TallyShapes.Control).background(c.onAccent.copy(alpha = 0.08f))
                    .clickable {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                        onDismiss(item.txnId)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (item.incoming) "It's income" else "Just spend", style = t.labelSmall, color = c.onAccent)
            }
        }
    }
}
