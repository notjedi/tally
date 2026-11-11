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
import kotlinx.coroutines.flow.update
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
    /** Money that looks like a repayment, newest first (the lime stack). Leaving ones are still animating out. */
    val nudges: List<Nudge> = emptyList(),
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

    /** Cards that just left the queue, kept on screen until their exit animation finishes. */
    private val leaving = kotlinx.coroutines.flow.MutableStateFlow<Map<String, Nudge>>(emptyMap())
    private val dismissedHere = mutableSetOf<String>()
    private val tracker = NudgeTracker { gone ->
        val added = gone.associate { it.txnId.value to Nudge(it, if (it.txnId.value in dismissedHere) Leave.INCOME else Leave.SETTLED) }
        leaving.update { it + added }
        added
    }

    private val period = settings.settings.map { Period.containing(LocalDate.now(clock), it.monthStartDay) }

    val state: StateFlow<HomeUiState> = combine(
        settings.settings,
        period.flatMapLatest { transactions.summary(it) },
        transactions.recent(5),
        splits.net(),
        combine(attribution.queue(), leaving) { q, l -> tracker.merge(q, l) },
    ) { s, summary, recent, net, nudges ->
        HomeUiState(
            loading = false,
            greeting = greeting(LocalTime.now(clock)),
            name = s.displayName,
            summary = summary,
            today = LocalDate.now(clock),
            recent = recent,
            net = net,
            nudges = nudges,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun dismissNudge(id: TxnId) {
        dismissedHere += id.value
        viewModelScope.launch { attribution.dismiss(id) }
    }

    fun dismissAllNudges() {
        val ids = state.value.nudges.filter { it.leaving == null }.map { it.item.txnId }
        dismissedHere += ids.map { it.value }
        viewModelScope.launch { ids.forEach { attribution.dismiss(it) } }
    }

    /** A card finished animating out. */
    fun nudgeLeft(id: TxnId) {
        dismissedHere -= id.value
        leaving.update { it - id.value }
    }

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
        ProvideNavAnimation { HomeScreen(state, onOpen, onSeeAll, onAdd, onSettings, onSearch, onAttribute, vm::dismissNudge, vm::dismissAllNudges, vm::nudgeLeft) }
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
    onDismissAllNudges: () -> Unit = {},
    onNudgeLeft: (TxnId) -> Unit = {},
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

        // Stacked lime cards; collapses away once every one is attributed or dismissed.
        androidx.compose.animation.AnimatedVisibility(
            state.nudges.isNotEmpty(),
            enter = androidx.compose.animation.expandVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                androidx.compose.animation.fadeIn(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
            exit = androidx.compose.animation.shrinkVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                androidx.compose.animation.fadeOut(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
        ) {
            // Keep showing the last items while the stack animates out.
            var last by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(state.nudges) }
            if (state.nudges.isNotEmpty()) last = state.nudges
            RepaymentStack(last, onAttribute, onDismissNudge, onDismissAllNudges, onNudgeLeft)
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
