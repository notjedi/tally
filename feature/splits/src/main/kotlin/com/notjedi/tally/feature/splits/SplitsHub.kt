package com.notjedi.tally.feature.splits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.data.repository.CounterpartyRepository
import com.notjedi.tally.core.data.split.GroupRepository
import com.notjedi.tally.core.data.split.SplitRepository
import com.notjedi.tally.core.designsystem.component.EmptyState
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.MeterSegment
import com.notjedi.tally.core.designsystem.component.SectionHeader
import com.notjedi.tally.core.designsystem.component.SegmentedControl
import com.notjedi.tally.core.designsystem.component.SegmentedMeter
import com.notjedi.tally.core.designsystem.component.TallyBottomSheet
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyFilterChip
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyTextField
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.component.TonePicker
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.split.Group
import com.notjedi.tally.core.model.split.GroupId
import com.notjedi.tally.core.model.split.NetBalance
import com.notjedi.tally.core.model.split.PersonBalance
import com.notjedi.tally.core.model.split.SplitMethod
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CategoryIcons
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.CategoryTile
import com.notjedi.tally.core.ui.categoryIcon
import com.notjedi.tally.core.ui.toKey
import com.notjedi.tally.core.ui.toTone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SplitsHubUiState(
    val net: NetBalance? = null,
    val people: List<PersonBalance> = emptyList(),
    val groups: List<Group> = emptyList(),
    val groupNets: Map<GroupId, Money> = emptyMap(),
    val members: Map<CounterpartyId, Counterparty> = emptyMap(),
    val allPeople: List<Counterparty> = emptyList(),
    val queue: List<com.notjedi.tally.core.model.split.QueueItem> = emptyList(),
)

@HiltViewModel
class SplitsHubViewModel @Inject constructor(
    splits: SplitRepository,
    private val groups: GroupRepository,
    people: CounterpartyRepository,
    attribution: com.notjedi.tally.core.data.split.AttributionRepository,
) : ViewModel() {
    val state: StateFlow<SplitsHubUiState> = combine(
        splits.net(),
        splits.balances(),
        combine(groups.observeAll(), splits.groupNets()) { g, n -> g to n },
        people.observeAll(CounterpartyKind.PERSON),
        attribution.queue(),
    ) { net, balances, (gs, nets), everyone, queue ->
        SplitsHubUiState(net, balances, gs, nets, everyone.associateBy { it.id }, everyone, queue)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SplitsHubUiState())

    fun saveGroup(group: Group) { viewModelScope.launch { groups.save(group) } }
}

private val groupIcons = listOf("travel", "home", "food", "entertainment", "shopping", "gifts", "education", "other")

@Composable
fun SplitsHubScreen(
    state: SplitsHubUiState,
    onSaveGroup: (Group) -> Unit,
    onOpenGroup: (GroupId) -> Unit,
    onOpenPerson: (CounterpartyId) -> Unit,
    onSettle: (CounterpartyId) -> Unit,
    onOpenQueue: () -> Unit = {},
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    var editing by remember { mutableStateOf<Group?>(null) }
    var showSettled by remember { mutableStateOf(false) }
    val open = state.people.filter { !it.balance.isZero }
    val settled = state.people.filter { it.balance.isZero }

    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TallyTopBar("Splits", large = true) {
            TallyIconButton(TallyIcons.Plus, "New group", { editing = Group(GroupId.new(), "", "travel", ToneKey.Sky) })
        }
        state.net?.let { NetCard(it, state.people) }
        androidx.compose.animation.AnimatedVisibility(
            state.queue.isNotEmpty(),
            enter = androidx.compose.animation.expandVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                androidx.compose.animation.fadeIn(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
            exit = androidx.compose.animation.shrinkVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                androidx.compose.animation.fadeOut(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
        ) { QueueBanner(state.queue, onOpenQueue) }

        SectionHeader("Groups", action = "New group", onAction = { editing = Group(GroupId.new(), "", "travel", ToneKey.Sky) })
        if (state.groups.isEmpty()) {
            Text("Make a group for a trip or your flat. Its members fill in when you split.", style = t.bodySmall, color = c.contentSecondary)
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                state.groups.forEachIndexed { i, g -> GroupCard(g, state.groupNets[g.id], state.members, dark = i == 0) { onOpenGroup(g.id) } }
            }
        }

        SectionHeader("People")
        if (open.isEmpty()) {
            EmptyState("All square", "Split an expense from Activity (swipe right) or when adding one.", icon = TallyIcons.Split)
        } else {
            TallyCard {
                open.forEachIndexed { i, b ->
                    if (i > 0) TallyDivider()
                    PersonRow(b, onClick = { onOpenPerson(b.person.id) }, onSettle = { onSettle(b.person.id) })
                }
            }
        }
        if (settled.isNotEmpty()) {
            Text(
                if (showSettled) "Hide settled" else "All settled (${settled.size})",
                style = t.captionStrong,
                color = c.contentSecondary,
                modifier = Modifier.clickable { showSettled = !showSettled }.padding(vertical = 4.dp),
            )
            if (showSettled) {
                TallyCard {
                    settled.forEachIndexed { i, b ->
                        if (i > 0) TallyDivider()
                        PersonRow(b, onClick = { onOpenPerson(b.person.id) }, onSettle = null)
                    }
                }
            }
        }
    }

    editing?.let { g ->
        GroupEditSheet(g, state.allPeople, onSave = { onSaveGroup(it); editing = null }, onDismiss = { editing = null })
    }
}

@Composable
private fun NetCard(net: NetBalance, people: List<PersonBalance>) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val owed = !net.net.isNegative
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.splitContainer).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (owed) "Net · you're owed" else "Net · you owe", style = t.captionStrong.copy(fontSize = t.bodySmall.fontSize), color = c.splitStrong, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                people.filter { !it.balance.isZero }.take(4).forEach { b ->
                    CounterpartyAvatar(b.person, size = 26.dp)
                }
            }
        }
        AmountText(net.net.abs(), t.amountHero.copy(fontSize = t.amountLarge.fontSize), color = c.splitInk)
        if (net.owedToYou.isPositive || net.youOwe.isPositive) {
            SegmentedMeter(
                listOfNotNull(
                    net.owedToYou.takeIf { it.isPositive }?.let { MeterSegment(it.minor.toFloat(), c.split) },
                    net.youOwe.takeIf { it.isPositive }?.let { MeterSegment(it.minor.toFloat(), c.expense) },
                ),
                height = 10.dp,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Owed to you", style = t.caption, color = c.splitStrong)
                Text("${fmt.format(net.owedToYou)} · ${net.owedBy} ${if (net.owedBy == 1) "person" else "people"}", style = t.labelSmall, color = c.splitInk)
            }
            Column(Modifier.weight(1f)) {
                Text("You owe", style = t.caption, color = c.expense)
                Text("${fmt.format(net.youOwe)} · ${net.oweTo} ${if (net.oweTo == 1) "person" else "people"}", style = t.labelSmall, color = c.splitInk)
            }
        }
    }
}

@Composable
private fun GroupCard(g: Group, net: Money?, members: Map<CounterpartyId, Counterparty>, dark: Boolean, onClick: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val bg = if (dark) c.inverseSurface else c.surface
    val fg = if (dark) c.onInverseSurface else c.content
    Column(
        Modifier.width(220.dp).clip(TallyShapes.Card).background(bg).clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryTile(g.icon, g.tone.toTone(), size = 40.dp, iconSize = 18.dp, shape = TallyShapes.Tile)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                g.members.mapNotNull { members[it] }.take(3).forEach { CounterpartyAvatar(it, size = 24.dp) }
            }
        }
        Column {
            Text(g.name, style = t.label, color = fg, maxLines = 1)
            Text("${g.members.size} people", style = t.caption, color = fg.copy(alpha = 0.55f))
        }
        Text(
            when {
                net == null || net.isZero -> "All settled"
                net.isPositive -> "You're owed ${fmt.format(net)}"
                else -> "You owe ${fmt.format(net.abs())}"
            },
            style = t.labelSmall,
            color = when {
                net == null || net.isZero -> fg.copy(alpha = 0.6f)
                net.isPositive -> if (dark) c.accentOnInverse else c.splitStrong
                else -> c.expense
            },
        )
    }
}

@Composable
internal fun PersonRow(b: PersonBalance, onClick: () -> Unit, onSettle: (() -> Unit)?) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CounterpartyAvatar(b.person, size = 42.dp)
        Column(Modifier.weight(1f)) {
            Text(b.person.name, style = t.bodyStrong, color = c.content)
            Text(if (b.openSplits == 0) "Settled" else "${b.openSplits} open ${if (b.openSplits == 1) "split" else "splits"}", style = t.caption, color = c.contentTertiary)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(if (b.balance.isNegative) "you owe" else "owes you", style = t.caption, color = if (b.balance.isNegative) c.expense else c.splitStrong)
            Text(fmt.format(b.balance.abs()), style = t.label, color = if (b.balance.isNegative) c.expense else c.splitStrong)
        }
        if (onSettle != null) {
            Box(Modifier.clip(TallyShapes.ControlInner).background(c.inverseSurface).clickable(onClick = onSettle).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("Settle", style = t.labelSmall, color = c.accentOnInverse)
            }
        }
    }
}

@Composable
internal fun GroupEditSheet(group: Group, everyone: List<Counterparty>, onSave: (Group) -> Unit, onDismiss: () -> Unit) {
    val t = TallyTheme.typography
    val c = TallyTheme.colors
    var name by remember { mutableStateOf(group.name) }
    var icon by remember { mutableStateOf(group.icon) }
    var toneValue by remember { mutableStateOf(group.tone.toTone()) }
    var members by remember { mutableStateOf(group.members) }
    var method by remember { mutableStateOf(group.defaultMethod) }
    var styling by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }
    val methods = listOf(SplitMethod.EQUAL, SplitMethod.EXACT, SplitMethod.PERCENT, SplitMethod.SHARES)
    val byId = everyone.associateBy { it.id }

    TallyBottomSheet(
        onDismiss,
        title = if (group.name.isEmpty()) "New group" else "Edit group",
        scrollable = true,
        // Always visible, however many people are listed or the keyboard is up.
        footer = {
            TallyButton(
                if (group.name.isEmpty()) "Create group" else "Save group",
                {
                    if (name.isBlank()) nameError = true
                    else onSave(group.copy(name = name.trim(), icon = icon, tone = toneValue.toKey(), members = members, defaultMethod = method))
                },
                icon = TallyIcons.Check,
                modifier = Modifier.fillMaxWidth(),
                trailing = members.size.takeIf { it > 0 }?.let { "$it ${if (it == 1) "person" else "people"}" },
            )
        },
    ) {
        // Name, with the group's tile beside it. Tap the tile to change its icon and colour.
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(TallyShapes.Tile).clickable { styling = !styling }) {
                IconTile(CategoryIcons.toMap()[icon] ?: TallyIcons.Grid, toneValue, size = 56.dp, iconSize = 24.dp)
                Icon(
                    TallyIcons.Edit, "Change icon and colour",
                    Modifier.align(Alignment.BottomEnd).size(18.dp).background(c.inverseSurface, CircleShape).padding(3.dp),
                    tint = c.onInverseSurface,
                )
            }
            TallyTextField(
                name, { name = it; nameError = false }, "Name", placeholder = "Goa · Dec trip",
                modifier = Modifier.weight(1f), isError = nameError,
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            styling,
            enter = androidx.compose.animation.expandVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                androidx.compose.animation.fadeIn(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
            exit = androidx.compose.animation.shrinkVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                androidx.compose.animation.fadeOut(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(com.notjedi.tally.core.designsystem.motion.TallyMotion.FADE_OUT)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    groupIcons.forEach { key ->
                        Box(Modifier.clip(TallyShapes.Tile).clickable { icon = key }.padding(2.dp)) {
                            IconTile(CategoryIcons.toMap()[key] ?: TallyIcons.Grid, toneValue, size = 40.dp, iconSize = 18.dp)
                            if (key == icon) Icon(TallyIcons.Check, null, Modifier.align(Alignment.BottomEnd).size(14.dp).background(c.accent, CircleShape), tint = c.onAccent)
                        }
                    }
                }
                TonePicker(toneValue, { toneValue = it })
            }
        }

        Text("SPLIT EXPENSES", style = t.overline, color = c.contentTertiary)
        SegmentedControl(listOf("Equal", "Exact", "%", "Shares"), methods.indexOf(method), { method = methods[it] }, Modifier.fillMaxWidth())

        Text(if (members.isEmpty()) "MEMBERS" else "MEMBERS · ${members.size}", style = t.overline, color = c.contentTertiary)
        if (members.isNotEmpty()) {
            // Who's in: tap to remove.
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                members.mapNotNull { byId[it] }.forEach { p ->
                    TallyFilterChip(p.name, true, { members = members - p.id }, icon = TallyIcons.Close)
                }
            }
        }
        com.notjedi.tally.core.designsystem.component.TallySearchField(query, { query = it }, "Add people")
        // Up to 12 people to add: matches for what you typed, else people you've split with first.
        val pool = everyone.filter { it.id !in members && !it.isSelf }
        val shown = (if (query.isBlank()) pool else pool.filter { it.name.contains(query.trim(), ignoreCase = true) }).take(12)
        if (shown.isEmpty() && query.isNotBlank()) {
            Text("No one called “${query.trim()}”.", style = t.bodySmall, color = c.contentSecondary)
        }
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.forEach { p -> TallyFilterChip(p.name, false, { members = members + p.id; query = "" }, icon = TallyIcons.Plus) }
        }
    }
}

