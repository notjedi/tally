package com.notjedi.tally.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.component.AmountCaret
import com.notjedi.tally.core.designsystem.component.AskTallyCard
import com.notjedi.tally.core.designsystem.component.AskTallyHeader
import com.notjedi.tally.core.designsystem.component.AssistantMessage
import com.notjedi.tally.core.designsystem.component.ChatInputBar
import com.notjedi.tally.core.designsystem.component.ChatSuggestion
import com.notjedi.tally.core.designsystem.component.ChatSurface
import com.notjedi.tally.core.designsystem.component.ThinkingIndicator
import com.notjedi.tally.core.designsystem.component.UserMessage
import com.notjedi.tally.core.designsystem.component.AvatarSpec
import com.notjedi.tally.core.designsystem.component.AvatarStack
import com.notjedi.tally.core.designsystem.component.BudgetRing
import com.notjedi.tally.core.designsystem.component.DayBar
import com.notjedi.tally.core.designsystem.component.DefaultNavItems
import com.notjedi.tally.core.designsystem.component.GroupLabel
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.MeterSegment
import com.notjedi.tally.core.designsystem.component.MetaPill
import com.notjedi.tally.core.designsystem.component.ProgressTrack
import com.notjedi.tally.core.designsystem.component.SectionHeader
import com.notjedi.tally.core.designsystem.component.SegmentedControl
import com.notjedi.tally.core.designsystem.component.SegmentedMeter
import com.notjedi.tally.core.designsystem.component.SegmentedStyle
import com.notjedi.tally.core.designsystem.component.SplitPill
import com.notjedi.tally.core.designsystem.component.TallyAvatar
import com.notjedi.tally.core.designsystem.component.TallyBarChart
import com.notjedi.tally.core.designsystem.component.TallyBottomBar
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyButtonStyle
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyFilterChip
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyKeypad
import com.notjedi.tally.core.designsystem.component.TallyPill
import com.notjedi.tally.core.designsystem.component.TallySearchField
import com.notjedi.tally.core.designsystem.component.TallySwitch
import com.notjedi.tally.core.designsystem.component.TickProgress
import com.notjedi.tally.core.designsystem.component.TransactionRow
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.designsystem.theme.Tone

/**
 * Living style guide for Phase 0. Every token and component in :core:designsystem,
 * rendered with sample data from the Figma mockups. No app logic.
 */
@Composable
fun DesignSystemGallery(dark: Boolean, onToggleTheme: () -> Unit) {
    val c = TallyTheme.colors
    var nav by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().background(c.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        ) {
            item { Header(dark, onToggleTheme) }
            colors()
            typography()
            icons()
            badges()
            buttons()
            rows()
            inputs()
            charts()
            askTally()
            keypad()
        }
        TallyBottomBar(
            items = DefaultNavItems,
            selectedIndex = nav,
            onSelect = { nav = it },
            onAdd = {},
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun Header(dark: Boolean, onToggleTheme: () -> Unit) {
    val c = TallyTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Design system,", style = TallyTheme.typography.greeting, color = c.contentSecondary)
            Text("Tally", style = TallyTheme.typography.titleLarge, color = c.content)
        }
        TallyIconButton(TallyIcons.Search, "Search", onClick = {})
        TallyIconButton(TallyIcons.Bell, "Notifications", onClick = {}, showDot = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TallySwitch(checked = dark, onCheckedChange = { onToggleTheme() })
        }
    }
}

private fun LazyListScope.section(title: String, content: @Composable () -> Unit) {
    item(key = title) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(title)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.colors() = section("Colour") {
    val c = TallyTheme.colors
    val swatches = listOf(
        "Paper" to c.background, "Card" to c.surface, "Ink" to c.content,
        "Inverse" to c.inverseSurface, "Lime" to c.accent, "Lilac" to c.split,
        "Mint" to c.income, "Tomato" to c.expense, "Sun" to c.warning, "Sky" to c.info,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        swatches.forEach { (name, color) ->
            Column(Modifier.width(62.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(62.dp).clip(TallyShapes.Tile).background(color).border(1.dp, c.border, TallyShapes.Tile))
                Text(name, style = TallyTheme.typography.micro, color = c.contentSecondary)
            }
        }
    }
}

private fun LazyListScope.typography() = section("Type") {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("₹38,420", style = t.amountHero, color = c.content)
        Text("Activity", style = t.titleLarge, color = c.content)
        Text("Budgets", style = t.titleMedium, color = c.content)
        Text("Good evening, Krithic", style = t.greeting, color = c.contentSecondary)
        Text("Toit Brewpub", style = t.bodyStrong, color = c.content)
        Text("Food & drink · HDFC ••4521", style = t.caption, color = c.contentTertiary)
        Text("Today · Tue 24".uppercase(), style = t.overline, color = c.contentTertiary)
        Text("#D4F25A", style = t.mono, color = c.contentSecondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.icons() = section("Icons") {
    val all: List<ImageVector> = with(TallyIcons) {
        listOf(
            Home, Activity, Users, Insights, Plus, Search, Filters, Bell, More, ChevronRight, ChevronDown, Back,
            Close, Check, Incoming, Outgoing, ArrowDown, Split, Link, Sparkle, Tag, Bank, Sms, Mic, Send, Repeat,
            Target, Receipt, Calendar, Edit, Lock, Clock, EyeOff, Undo, Scan, Backspace,
        )
    }
    val tones = Tone.entries
    val categories = with(TallyIcons) { listOf(Food, Car, Shopping, Groceries, Bills, Tv, Music, Cloud, Travel, House) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            all.forEach { Icon(it, null, Modifier.size(22.dp), tint = TallyTheme.colors.content) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            categories.forEachIndexed { i, icon -> IconTile(icon, tones[i % (tones.size - 1)]) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.badges() = section("Pills & avatars") {
    val c = TallyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SplitPill("Split · 4")
            TallyPill("Your share ₹960", c.background, c.contentSecondary)
            TallyPill("Attribute", Tone.Sun, icon = TallyIcons.Tag)
            TallyPill("Settled", Tone.Mint, icon = TallyIcons.Check)
            TallyPill("Over", Tone.Tomato)
            TallyPill("Recurring", c.background, c.contentSecondary, icon = TallyIcons.Repeat)
            MetaPill("HDFC ••4521", icon = TallyIcons.Bank)
            MetaPill("via SMS", icon = TallyIcons.Sms)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TallyAvatar("KK", c.accent, size = 52.dp, selected = true)
            TallyAvatar("AK", c.infoContainer, size = 52.dp, selected = true)
            TallyAvatar("PN", c.roseContainer, size = 52.dp)
            Spacer(Modifier.width(8.dp))
            AvatarStack(
                listOf(
                    AvatarSpec("AK", c.infoContainer), AvatarSpec("MS", c.warningContainer),
                    AvatarSpec("RV", c.incomeContainer), AvatarSpec("PN", c.roseContainer),
                ),
                ring = c.background,
            )
        }
    }
}

private fun LazyListScope.buttons() = section("Buttons") {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TallyButton("Mark as split", onClick = {}, icon = TallyIcons.Split, trailing = "₹2,880 owed", modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TallyButton("Later", onClick = {}, style = TallyButtonStyle.Secondary)
            TallyButton("Attribute ₹2,400", onClick = {}, icon = TallyIcons.Check, modifier = Modifier.weight(1f))
        }
        TallyButton("Settle up", onClick = {}, style = TallyButtonStyle.Accent, icon = TallyIcons.Link, modifier = Modifier.fillMaxWidth())
    }
}

private fun LazyListScope.rows() = section("Transactions") {
    val c = TallyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GroupLabel("Today · Tue 24", trailing = "−₹4,078")
        TallyCard {
            TransactionRow(
                title = "Toit Brewpub", subtitle = "Food & drink · HDFC ••4521", amount = "−₹3,840",
                icon = TallyIcons.Food, tone = Tone.Sun, meta = "₹2,880 owed", metaColor = c.splitStrong,
            ) {
                SplitPill("Split · 4")
                TallyPill("Your share ₹960", c.background, c.contentSecondary)
            }
            TallyDivider()
            TransactionRow(
                title = "Arjun K", subtitle = "UPI credit · 2 min ago", amount = "+₹2,400",
                icon = TallyIcons.Incoming, tone = Tone.Mint, amountColor = c.income,
            ) { TallyPill("Attribute", Tone.Sun, icon = TallyIcons.Tag) }
            TallyDivider()
            TransactionRow(
                title = "BESCOM", subtitle = "Bills · Autopay", amount = "−₹1,420",
                icon = TallyIcons.Bills, tone = Tone.Sun,
            ) { TallyPill("Recurring", c.background, c.contentSecondary, icon = TallyIcons.Repeat) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.inputs() = section("Inputs") {
    var query by remember { mutableStateOf("") }
    var method by remember { mutableIntStateOf(1) }
    var type by remember { mutableIntStateOf(0) }
    var filter by remember { mutableIntStateOf(0) }
    var on by remember { mutableStateOf(true) }
    val c = TallyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TallySearchField(query, { query = it }, "Search merchant, note or ₹ amount", onMic = {})
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TallyFilterChip("All", filter == 0, { filter = 0 })
            TallyFilterChip("Splits", filter == 1, { filter = 1 }, count = 6)
            TallyFilterChip(
                "Unreviewed", filter == 2, { filter = 2 }, count = 3,
                countContainer = c.warningContainer, countContent = c.warningStrong,
            )
            TallyFilterChip("From SMS", filter == 3, { filter = 3 })
        }
        SegmentedControl(listOf("Equal", "Exact", "%", "Shares"), method, { method = it }, Modifier.fillMaxWidth())
        SegmentedControl(listOf("Expense", "Income", "Transfer"), type, { type = it }, style = SegmentedStyle.Inverse, fill = false)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Keep friends’ shares out of budgets", style = TallyTheme.typography.bodyStrong, color = c.content)
                Text("Only ₹960 counts toward Food", style = TallyTheme.typography.caption, color = c.contentTertiary)
            }
            TallySwitch(on, { on = it })
        }
    }
}

private fun LazyListScope.charts() = section("Data") {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val days = listOf(22, 40, 18, 30, 58, 12, 26, 34, 20, 46, 14, 38, 24, 52, 30, 16, 28, 44, 20, 36, 62, 26, 18, 48)
    val fronted = listOf(0, 14, 0, 0, 22, 0, 0, 10, 0, 0, 0, 18, 0, 0, 0, 0, 8, 0, 0, 16, 26, 0, 0, 30)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(TallyShapes.Hero).background(c.inverseSurface).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Spent in November", style = t.captionStrong, color = c.onInverseSurface.copy(alpha = 0.6f))
            Text("₹38,420", style = t.amountHero, color = c.onInverseSurface)
            TallyBarChart(days.zip(fronted) { a, b -> DayBar(a.toFloat(), b.toFloat()) }, daysInPeriod = 30)
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                BudgetRing(0.70f, size = 72.dp, strokeWidth = 8.dp) {
                    Text("70%", style = t.labelSmall, color = c.onInverseSurface)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Safe to spend", style = t.caption, color = c.onInverseSurface.copy(alpha = 0.6f))
                    Text("₹2,763 / day", style = t.amountMedium, color = c.accentOnInverse)
                }
            }
        }
        TallyCard(contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("₹3,840 of ₹3,840 assigned", style = t.labelSmall, color = c.content)
                SegmentedMeter(
                    listOf(
                        MeterSegment(960f, c.accent), MeterSegment(1140f, c.info),
                        MeterSegment(960f, c.warning), MeterSegment(780f, c.income),
                    ),
                )
                TickProgress(0.72f, c.warning)
                TickProgress(1f, c.expense)
                ProgressTrack(0.41f, c.info)
            }
        }
    }
}

private fun LazyListScope.askTally() = section("Ask Tally") {
    var cardInput by remember { mutableStateOf("") }
    var screenInput by remember { mutableStateOf("") }
    val c = TallyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Inline card, as on the Insights screen.
        AskTallyCard(cardInput, { cardInput = it }, onSend = {}) {
            UserMessage("What did food delivery really cost me?")
            AssistantMessage(
                headline = "₹6,240",
                headlineCaption = "your share · 18 orders",
                body = "Swiggy and Zomato came to ₹9,420 gross — friends covered ₹3,180 through 5 splits. That’s up 22% on October.",
                suggestions = listOf(ChatSuggestion("Show orders"), ChatSuggestion("Cap at ₹5k/mo", action = true)),
            )
        }
        // Full-screen chat variant on the page background.
        Text("Full-screen chat", style = TallyTheme.typography.overline, color = c.contentTertiary)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(TallyShapes.Card)
                .border(1.dp, c.border, TallyShapes.Card)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AskTallyHeader(surface = ChatSurface.Default)
            UserMessage("Who still owes me for Goa?", surface = ChatSurface.Default)
            AssistantMessage(
                surface = ChatSurface.Default,
                headline = "₹2,220",
                headlineCaption = "from 2 people",
                body = "Meera owes ₹1,800 for the villa and Rahul owes ₹420 for the airport cab. Arjun is settled.",
                suggestions = listOf(ChatSuggestion("Remind both", action = true, icon = TallyIcons.Bell), ChatSuggestion("Open Goa trip")),
            )
            UserMessage("How much did I spend on cabs this month?", surface = ChatSurface.Default)
            ThinkingIndicator(surface = ChatSurface.Default)
            ChatInputBar(screenInput, { screenInput = it }, onSend = {}, surface = ChatSurface.Default)
        }
    }
}

private fun LazyListScope.keypad() = section("Keypad") {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("₹", style = TallyTheme.typography.amountLarge, color = TallyTheme.colors.contentTertiary)
            Text("3,840", style = TallyTheme.typography.amountEntry, color = TallyTheme.colors.content)
            Spacer(Modifier.width(4.dp))
            AmountCaret()
        }
        TallyKeypad(onKey = {})
        Spacer(Modifier.height(4.dp))
    }
}

@Preview(widthDp = 412, heightDp = 915)
@Composable
private fun GalleryLightPreview() = TallyTheme(darkTheme = false) { DesignSystemGallery(false) {} }

@Preview(widthDp = 412, heightDp = 915)
@Composable
private fun GalleryDarkPreview() = TallyTheme(darkTheme = true) { DesignSystemGallery(true) {} }

