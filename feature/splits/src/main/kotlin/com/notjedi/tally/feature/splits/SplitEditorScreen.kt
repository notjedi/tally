package com.notjedi.tally.feature.splits

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.LoadingScreen
import com.notjedi.tally.core.designsystem.component.MeterSegment
import com.notjedi.tally.core.designsystem.component.SegmentedControl
import com.notjedi.tally.core.designsystem.component.SegmentedMeter
import com.notjedi.tally.core.designsystem.component.TallyBottomSheet
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyFilterChip
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyPill
import com.notjedi.tally.core.designsystem.component.TallySearchField
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.split.SplitMethod
import com.notjedi.tally.core.model.split.SplitResolution
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.categoryIcon
import com.notjedi.tally.core.ui.toTone

private val methods = listOf(SplitMethod.EQUAL, SplitMethod.EXACT, SplitMethod.PERCENT, SplitMethod.SHARES)

private enum class EditorSheet { People, PaidBy, Group, NewGroup }

@Composable
fun SplitEditorScreen(state: SplitEditorUiState, onAction: (SplitAction) -> Unit, onClose: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val txn = state.txn ?: return LoadingScreen()
    val f = state.form
    var sheet by remember { mutableStateOf<EditorSheet?>(null) }
    var menu by remember { mutableStateOf(false) }
    val group = state.groups.firstOrNull { it.id == f.groupId }
    val payer = f.people.firstOrNull { it.id == f.paidBy } ?: state.searchResults.firstOrNull { it.id == f.paidBy }

    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TallyIconButton(TallyIcons.Close, "Close", onClose)
                Text("Split expense", style = t.titleSmall, color = c.content, modifier = Modifier.weight(1f))
                Box(Modifier.clip(CircleShape).clickable { sheet = EditorSheet.Group }) {
                    TallyPill(group?.let { "Group · ${it.name}" } ?: "No group", c.splitContainer, c.splitStrong, icon = TallyIcons.Users, padding = PaddingValues(horizontal = 11.dp, vertical = 7.dp))
                }
                if (f.existing) {
                    Box {
                        TallyIconButton(TallyIcons.More, "More", { menu = true })
                        DropdownMenu(menu, { menu = false }, containerColor = c.surface) {
                            DropdownMenuItem(text = { Text("Remove split", color = c.expense) }, onClick = { menu = false; onAction(SplitAction.Remove) })
                        }
                    }
                }
            }

            // Source transaction
            TallyCard(contentPadding = PaddingValues(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val cat = txn.category
                    IconTile(categoryIcon(cat?.icon), cat?.tone?.toTone() ?: com.notjedi.tally.core.designsystem.theme.Tone.Neutral, size = 46.dp, shape = TallyShapes.Card)
                    Column(Modifier.weight(1f)) {
                        Text(txn.title, style = t.bodyStrong, color = c.content)
                        Text(
                            "Paid by ${if (state.paidByMe) "you" else payer?.name ?: "someone"}" + (txn.accountName?.let { " · $it" } ?: ""),
                            style = t.caption, color = c.contentTertiary,
                        )
                    }
                    AmountText(txn.transaction.amount, t.amountSmall)
                }
            }

            // Paid by
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PAID BY", style = t.overline, color = c.contentTertiary, modifier = Modifier.weight(1f))
                TallyFilterChip(if (state.paidByMe) "You" else payer?.name ?: "—", selected = false, onClick = { sheet = EditorSheet.PaidBy }, icon = TallyIcons.ChevronDown)
            }
            if (state.willLeaveAccount) {
                Text("Saving removes this from ${txn.accountName}'s balance — ${payer?.name ?: "they"} paid, not you.", style = t.captionStrong, color = c.warningStrong)
            }

            // People
            Text("SPLIT WITH", style = t.overline, color = c.contentTertiary)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                f.people.forEach { p -> PersonToggle(p, selected = true, isYou = p.id == state.selfId) { onAction(SplitAction.TogglePerson(p)) } }
                Column(Modifier.width(58.dp).clickable { sheet = EditorSheet.People }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(52.dp).clip(CircleShape).border(1.5.dp, c.contentTertiary, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(TallyIcons.Plus, "Add person", Modifier.size(20.dp), tint = c.contentSecondary)
                    }
                    Text("Add", style = t.caption, color = c.contentSecondary)
                }
            }

            // Method
            SegmentedControl(
                listOf("Equal", "Exact", "%", "Shares"),
                methods.indexOf(f.method),
                { onAction(SplitAction.SetMethod(methods[it])) },
                Modifier.fillMaxWidth(),
            )

            // Shares
            TallyCard {
                f.people.forEachIndexed { i, p ->
                    if (i > 0) TallyDivider()
                    ShareRow(state, p, onAction)
                }
            }

            // Meter
            Meter(state)
        }

        // CTA
        val haptic = LocalHapticFeedback.current
        val canSave = state.resolution is SplitResolution.Ok && !f.saving
        val owed = state.owed.takeIf { state.resolution is SplitResolution.Ok }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(c.background).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().alpha(if (canSave) 1f else 0.5f).clip(TallyShapes.Control).background(c.inverseSurface)
                    .clickable(enabled = canSave) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onAction(SplitAction.Save)
                    }.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(TallyIcons.Split, null, Modifier.size(20.dp), tint = c.accentOnInverse)
                Text(if (f.existing) "Save split" else "Mark as split", style = t.label, color = c.onInverseSurface, modifier = Modifier.weight(1f))
                if (owed != null) {
                    Text(
                        if (state.paidByMe) "${fmt.format(owed)} owed" else "You owe ${fmt.format(owed)}",
                        style = t.labelSmall,
                        color = c.accentOnInverse,
                    )
                }
            }
        }
    }

    when (sheet) {
        EditorSheet.People -> TallyBottomSheet({ sheet = null; onAction(SplitAction.Search("")) }, title = "Add people") {
            TallySearchField(state.query, { onAction(SplitAction.Search(it)) }, "Search people")
            val name = state.query.trim()
            if (name.isNotEmpty() && state.searchResults.none { it.name.equals(name, true) }) {
                TallyFilterChip("Add “$name”", selected = false, onClick = { onAction(SplitAction.CreatePerson(name)) }, icon = TallyIcons.Plus)
            }
            LazyColumn(Modifier.heightIn(max = 380.dp)) {
                items(state.searchResults, key = { it.id.value }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onAction(SplitAction.TogglePerson(p)) }.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CounterpartyAvatar(p.name, p.kind, p.tone, p.photoPath, size = 40.dp)
                        Text(p.name, style = t.bodyStrong, color = c.content, modifier = Modifier.weight(1f))
                        Icon(TallyIcons.Plus, null, Modifier.size(18.dp), tint = c.contentTertiary)
                    }
                }
            }
        }
        EditorSheet.PaidBy -> TallyBottomSheet({ sheet = null }, title = "Who paid?") {
            Column {
                f.people.forEachIndexed { i, p ->
                    if (i > 0) TallyDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable { onAction(SplitAction.SetPaidBy(p.id)); sheet = null }.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CounterpartyAvatar(p.name, p.kind, p.tone, p.photoPath, size = 36.dp)
                        Text(if (p.id == state.selfId) "You" else p.name, style = t.bodyStrong, color = c.content, modifier = Modifier.weight(1f))
                        if (p.id == f.paidBy) Icon(TallyIcons.Check, null, Modifier.size(18.dp), tint = c.content)
                    }
                }
            }
        }
        EditorSheet.Group -> TallyBottomSheet({ sheet = null }, title = "Group") {
            Text("Picking a group fills in its members and default method.", style = t.bodySmall, color = c.contentSecondary)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TallyFilterChip("None", f.groupId == null, { onAction(SplitAction.SetGroup(null)); sheet = null })
                state.groups.forEach { g -> TallyFilterChip(g.name, g.id == f.groupId, { onAction(SplitAction.SetGroup(g)); sheet = null }) }
                TallyFilterChip("New group", false, { sheet = EditorSheet.NewGroup }, icon = TallyIcons.Plus)
            }
        }
        EditorSheet.NewGroup -> GroupEditSheet(
            com.notjedi.tally.core.model.split.Group(
                com.notjedi.tally.core.model.split.GroupId.new(), "", "travel", com.notjedi.tally.core.model.ledger.ToneKey.Sky,
                defaultMethod = f.method, members = f.people.map { it.id },
            ),
            state.allPeople + f.people.filter { p -> state.allPeople.none { it.id == p.id } },
            onSave = { onAction(SplitAction.CreateGroup(it)); sheet = null },
            onDismiss = { sheet = null },
        )
        null -> Unit
    }
}

@Composable
private fun PersonToggle(p: Counterparty, selected: Boolean, isYou: Boolean, onClick: () -> Unit) {
    val c = TallyTheme.colors
    Column(Modifier.width(58.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(52.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).border(if (selected) 2.5.dp else 0.dp, c.content, CircleShape)) {
                CounterpartyAvatar(p.name, p.kind, p.tone, p.photoPath, size = 52.dp)
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).size(20.dp).clip(CircleShape).background(c.accent).border(2.dp, c.background, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(TallyIcons.Check, null, Modifier.size(12.dp), tint = c.onAccent) }
            }
        }
        Text(if (isYou) "You" else p.name.substringBefore(' '), style = TallyTheme.typography.caption, color = c.content, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ShareRow(state: SplitEditorUiState, p: Counterparty, onAction: (SplitAction) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val f = state.form
    val isYou = p.id == state.selfId
    val resolved = state.resolved[p.id]
    val caption = when {
        isYou -> "Your share · counts to ${state.txn?.category?.name ?: "spend"}"
        state.paidByMe -> "Owes you"
        p.id == f.paidBy -> "Paid the bill"
        else -> "Not tracked (between them)"
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CounterpartyAvatar(p.name, p.kind, p.tone, p.photoPath, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Text(if (isYou) "You" else p.name, style = t.bodyStrong, color = c.content)
            Text(caption, style = t.caption, color = if (!isYou && state.paidByMe) c.splitStrong else c.contentTertiary)
        }
        when (f.method) {
            SplitMethod.EQUAL -> AmountBox { resolved?.let { AmountText(it, t.label) } ?: Text("—", style = t.label, color = c.contentTertiary) }
            SplitMethod.EXACT -> InputBox(f.exact[p.id].orEmpty(), { onAction(SplitAction.SetExact(p.id, it)) }, prefix = LocalMoneyFormatter.current.symbol(state.total?.currency?.code?.value ?: "INR"))
            SplitMethod.PERCENT -> InputBox(f.percent[p.id].orEmpty(), { onAction(SplitAction.SetPercent(p.id, it)) }, suffix = "%", hint = resolved)
            SplitMethod.SHARES -> Stepper(f.shares[p.id] ?: 1, { onAction(SplitAction.StepShares(p.id, it)) }, hint = resolved)
        }
    }
}

@Composable
private fun AmountBox(content: @Composable () -> Unit) {
    Box(Modifier.width(104.dp).clip(TallyShapes.ControlInner).background(TallyTheme.colors.background).padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.CenterEnd) {
        content()
    }
}

@Composable
private fun InputBox(value: String, onChange: (String) -> Unit, prefix: String? = null, suffix: String? = null, hint: com.notjedi.tally.core.model.money.Money? = null) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Column(horizontalAlignment = Alignment.End) {
        Row(
            Modifier.width(104.dp).clip(TallyShapes.ControlInner).background(c.background).border(1.5.dp, c.border, TallyShapes.ControlInner).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prefix != null) Text(prefix, style = t.label, color = c.contentTertiary)
            BasicTextField(
                value, onChange,
                singleLine = true,
                textStyle = t.label.copy(color = c.content, textAlign = TextAlign.End),
                cursorBrush = SolidColor(c.content),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            if (suffix != null) Text(suffix, style = t.label, color = c.contentTertiary)
        }
        if (hint != null) AmountText(hint, t.caption, color = c.contentTertiary)
    }
}

@Composable
private fun Stepper(value: Int, onStep: (Int) -> Unit, hint: com.notjedi.tally.core.model.money.Money?) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Column(horizontalAlignment = Alignment.End) {
        Row(Modifier.clip(TallyShapes.ControlInner).background(c.background), verticalAlignment = Alignment.CenterVertically) {
            Text("−", style = t.label, color = c.content, modifier = Modifier.clickable { onStep(-1) }.padding(horizontal = 12.dp, vertical = 8.dp))
            Text("$value", style = t.label, color = c.content)
            Text("+", style = t.label, color = c.content, modifier = Modifier.clickable { onStep(1) }.padding(horizontal = 12.dp, vertical = 8.dp))
        }
        if (hint != null) AmountText(hint, t.caption, color = c.contentTertiary)
    }
}

@Composable
private fun Meter(state: SplitEditorUiState) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val total = state.total ?: return
    val ok = state.resolution is SplitResolution.Ok
    val zero = com.notjedi.tally.core.model.money.Money.zero(total.currency)
    val err = (state.resolution as? SplitResolution.Invalid)?.error
    // Exact: show what's typed so far, even while it doesn't add up yet.
    val assigned = if (err is com.notjedi.tally.core.model.split.SplitError.ExactMismatch) total - err.left
    else state.resolved.values.fold(zero) { a, m -> a + m }
    val error = when (err) {
        is com.notjedi.tally.core.model.split.SplitError.ExactMismatch ->
            if (err.left.isNegative) "Over by ${fmt.format(err.left.abs())}" else "${fmt.format(err.left)} left"
        null -> state.form.notice
        else -> err.message()
    }
    val tones = listOf(c.accent, c.info, c.warning, c.income, c.split, c.rose, c.expense)
    Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (ok) IconTile(TallyIcons.Check, c.income, c.onInverseSurface.takeIf { !c.isDark } ?: c.background, size = 18.dp, iconSize = 11.dp, shape = CircleShape)
            Text("${fmt.format(assigned)} of ${fmt.format(total)} assigned", style = t.labelSmall, color = c.content, modifier = Modifier.weight(1f))
            Text(if (ok) "Balanced" else error.orEmpty(), style = t.captionStrong, color = if (ok) c.income else c.expense)
        }
        if (state.resolved.isNotEmpty()) {
            SegmentedMeter(state.form.people.mapIndexedNotNull { i, p -> state.resolved[p.id]?.let { MeterSegment(it.minor.toFloat(), tones[i % tones.size]) } })
        }
    }
}

