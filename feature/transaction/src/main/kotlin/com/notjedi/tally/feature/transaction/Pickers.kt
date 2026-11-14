package com.notjedi.tally.feature.transaction

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import com.notjedi.tally.core.designsystem.theme.tone
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.TallyBottomSheet
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.rememberSheetClose
import com.notjedi.tally.core.designsystem.component.TallyButtonStyle
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyFilterChip
import com.notjedi.tally.core.designsystem.component.TallySearchField
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountWithBalance
import com.notjedi.tally.core.model.ledger.Category
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.model.counterparty.toneFor
import com.notjedi.tally.core.ui.accountIcon
import com.notjedi.tally.core.ui.CategoryTile
import com.notjedi.tally.core.ui.categoryIcon
import com.notjedi.tally.core.ui.toTone
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryPickerSheet(
    categories: List<Category>,
    selected: CategoryId?,
    onPick: (CategoryId) -> Unit,
    onDismiss: () -> Unit,
    onCreateSub: (parent: CategoryId, name: String) -> Unit = { _, _ -> },
    /** Picks without closing: a main category with sub-categories, so you can still add one. */
    onSelect: (CategoryId) -> Unit = onPick,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val mains = categories.filter { it.parentId == null }
    val subsOf = categories.filter { it.parentId != null }.groupBy { it.parentId!! }
    val selectedCat = categories.firstOrNull { it.id == selected }
    // The main category whose subs are showing: the one you picked, or the parent of the sub you picked.
    var open by remember { mutableStateOf(selectedCat?.parentId ?: selectedCat?.id?.takeIf { subsOf.containsKey(it) }) }
    var adding by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    TallyBottomSheet(
        onDismiss, title = "Category", scrollable = true,
        // A main category with sub-categories stays open for an optional sub; Done closes it.
        // Done grows in with the sub-categories, so the sheet rises in one smooth motion (not a jump).
        footer = {
            val closeSheet = rememberSheetClose()
            androidx.compose.animation.AnimatedVisibility(
                open != null,
                enter = androidx.compose.animation.expandVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(), expandFrom = Alignment.Top) +
                    androidx.compose.animation.fadeIn(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
                exit = androidx.compose.animation.shrinkVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(), shrinkTowards = Alignment.Top) +
                    androidx.compose.animation.fadeOut(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(com.notjedi.tally.core.designsystem.motion.TallyMotion.FADE_OUT)),
            ) {
                TallyButton("Done", { closeSheet { onDismiss() } }, icon = TallyIcons.Check, modifier = Modifier.fillMaxWidth())
            }
        },
    ) {
        val closeSheet = rememberSheetClose()
        mains.chunked(4).forEach { row ->
          // A row and its sub-category panel share one slot, so the panel's gap animates with it.
          Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { cat ->
                    val subs = subsOf[cat.id].orEmpty()
                    val isOn = cat.id == selected || cat.id == selectedCat?.parentId || cat.id == open
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(TallyShapes.Tile)
                            .clickable {
                                // Tapping picks it. With sub-categories it stays open so you can add one (optional).
                                if (subs.isEmpty()) closeSheet { onPick(cat.id) } else { onSelect(cat.id); open = cat.id; adding = false }
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box {
                            // Picked: the tile fills with its own colour (design A), no outline box.
                            val tc = c.tone(cat.tone.toTone())
                            val fill by androidx.compose.animation.animateColorAsState(if (isOn) tc.content else tc.container, com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(), label = "tile")
                            val ink by androidx.compose.animation.animateColorAsState(if (isOn) c.background else tc.content, com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(), label = "ink")
                            val emoji = com.notjedi.tally.core.ui.emojiOf(cat.icon)
                            if (emoji == null) com.notjedi.tally.core.designsystem.component.IconTile(com.notjedi.tally.core.ui.categoryIcon(cat.icon), fill, ink)
                            else CategoryTile(cat.icon, cat.tone.toTone())
                            if (subs.isNotEmpty()) {
                                Text(
                                    subs.size.toString(), style = t.micro, color = c.onInverseSurface,
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp)
                                        .background(c.inverseSurface, CircleShape).padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        Text(
                            cat.name, style = if (isOn) t.captionStrong else t.caption, color = c.content,
                            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
            // The open main category's subs slide in right under its row.
            val openCat = row.firstOrNull { it.id == open }
            androidx.compose.animation.AnimatedVisibility(
                openCat != null,
                // Reveal top-down, so the chips read in order as they appear.
                enter = androidx.compose.animation.expandVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(), expandFrom = Alignment.Top) +
                    androidx.compose.animation.fadeIn(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
                exit = androidx.compose.animation.shrinkVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(), shrinkTowards = Alignment.Top) +
                    androidx.compose.animation.fadeOut(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(com.notjedi.tally.core.designsystem.motion.TallyMotion.FADE_OUT)),
            ) {
                var shown by remember { mutableStateOf(openCat) }
                if (openCat != null) shown = openCat
                val main = shown ?: return@AnimatedVisibility
                val tc = c.tone(main.tone.toTone())
                val col = row.indexOf(main).coerceAtLeast(0)
                Column(Modifier.padding(top = 6.dp).fillMaxWidth()) {
                    // A small notch under the picked tile ties the strip to it.
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(8.dp)) {
                        val cell = (maxWidth - 8.dp * 3) / 4
                        val centre = (cell + 8.dp) * col + cell / 2
                        androidx.compose.foundation.Canvas(Modifier.offset(x = centre - 8.dp).size(16.dp, 8.dp)) {
                            drawPath(
                                androidx.compose.ui.graphics.Path().apply { moveTo(size.width / 2, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() },
                                tc.container,
                            )
                        }
                    }
                Column(
                    Modifier.fillMaxWidth().clip(TallyShapes.Control).background(tc.container).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Tap a sub to pick it; tap it again to go back to just the main category.
                        subsOf[main.id].orEmpty().forEach { sub ->
                            SubChip(sub.name, selected == sub.id, tc.content) {
                                if (selected == sub.id) onSelect(main.id) else closeSheet { onPick(sub.id) }
                            }
                        }
                        if (!adding) SubChip("+ Add", false, tc.content, plain = true) { adding = true; newName = "" }
                    }
                    if (adding) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TallyTextField(newName, { newName = it }, "New in ${main.name}", placeholder = "Coffee", modifier = Modifier.weight(1f))
                            TallyIconButton(TallyIcons.Check, "Add", { if (newName.isNotBlank()) onCreateSub(main.id, newName.trim()) })
                        }
                    }
                }
                }
            }
          }
        }
    }
}

/** "Food › Coffee" for a sub-category, "Food" for a main one. */
internal fun categoryLabel(cat: Category?, all: List<Category>): String? =
    cat?.let { k -> k.parentId?.let { pid -> all.firstOrNull { it.id == pid }?.name }?.let { "$it › ${k.name}" } ?: k.name }

@Composable
internal fun AccountPickerSheet(
    title: String,
    accounts: List<AccountWithBalance>,
    selected: AccountId?,
    onPick: (AccountId) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = TallyTheme.colors
    TallyBottomSheet(onDismiss, title = title) {
        val closeSheet = rememberSheetClose()
        Column {
            accounts.forEachIndexed { i, a ->
                if (i > 0) TallyDivider()
                Row(
                    Modifier.fillMaxWidth().clickable { closeSheet { onPick(a.account.id) } }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(accountIcon(a.account.type), a.account.tone.toTone())
                    Column(Modifier.weight(1f)) {
                        Text(a.account.name, style = TallyTheme.typography.bodyStrong, color = c.content)
                        a.account.last4?.let { Text("••$it", style = TallyTheme.typography.caption, color = c.contentTertiary) }
                    }
                    AmountText(a.balance, TallyTheme.typography.labelSmall, color = c.contentSecondary)
                    if (a.account.id == selected) Icon(TallyIcons.Check, null, Modifier.size(18.dp), tint = c.content)
                }
            }
        }
    }
}

@Composable
internal fun CounterpartyPickerSheet(
    title: String,
    query: String,
    results: List<Counterparty>,
    selected: CounterpartyId?,
    catalog: List<com.notjedi.tally.core.model.counterparty.CatalogMerchant> = emptyList(),
    onPickCatalog: (com.notjedi.tally.core.model.counterparty.CatalogMerchant) -> Unit = {},
    onQuery: (String) -> Unit,
    onPick: (Counterparty?) -> Unit,
    onCreate: (String, CounterpartyKind) -> Unit,
    onPickContact: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    TallyBottomSheet(onDismiss, title = title) {
        val closeSheet = rememberSheetClose()
        TallySearchField(query, onQuery, "Search people, shops or UPI ID")
        TallyFilterChip("Pick from contacts", selected = false, onClick = onPickContact, icon = TallyIcons.Users)
        val name = query.trim()
        if (name.isNotEmpty() && results.none { it.name.equals(name, ignoreCase = true) } &&
            catalog.none { it.name.equals(name, ignoreCase = true) }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TallyFilterChip("Add “$name” as shop", selected = false, onClick = { closeSheet { onCreate(name, CounterpartyKind.MERCHANT) } }, icon = TallyIcons.Store)
                TallyFilterChip("as person", selected = false, onClick = { closeSheet { onCreate(name, CounterpartyKind.PERSON) } }, icon = TallyIcons.Person)
            }
        }
        if (query.isEmpty()) Text("RECENT", style = t.overline, color = c.contentTertiary)
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            items(results, key = { it.id.value }) { cp ->
                Row(
                    Modifier.fillMaxWidth().clickable { closeSheet { onPick(cp) } }.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CounterpartyAvatar(cp, size = 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text(cp.name, style = t.bodyStrong, color = c.content)
                        Text(if (cp.kind == CounterpartyKind.PERSON) "Person" else "Shop", style = t.caption, color = c.contentTertiary)
                    }
                    if (cp.id == selected) Icon(TallyIcons.Check, null, Modifier.size(18.dp), tint = c.content)
                }
            }
            // Popular merchants you haven't used yet. Picking one adds it, with its logo and category.
            if (catalog.isNotEmpty()) {
                item(key = "catalog-header") {
                    Text("POPULAR", style = t.overline, color = c.contentTertiary, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp).animateItem())
                }
            }
            items(catalog, key = { "catalog-" + it.key }) { m ->
                Row(
                    Modifier.fillMaxWidth().animateItem().clickable { closeSheet { onPickCatalog(m) } }.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CounterpartyAvatar(m.name, CounterpartyKind.MERCHANT, toneFor(m.name), null, size = 40.dp, logoKey = m.key)
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = t.bodyStrong, color = c.content)
                        Text(m.domain, style = t.caption, color = c.contentTertiary)
                    }
                    Icon(TallyIcons.Plus, null, Modifier.size(18.dp), tint = c.contentTertiary)
                }
            }
        }
        if (selected != null) {
            TallyButton("Clear", onClick = { closeSheet { onPick(null) } }, style = TallyButtonStyle.Secondary, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatePickerSheet(
    date: LocalDate,
    time: LocalTime,
    onPick: (LocalDate, LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = TallyTheme.colors
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    )
    val timeState = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute)
    val today = LocalDate.now()
    fun picked(): LocalDate = dateState.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() } ?: date
    fun timeNow() = LocalTime.of(timeState.hour, timeState.minute)

    // The time field (and the keyboard) only appear when you tap the time.
    var editingTime by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val t = TallyTheme.typography
    TallyBottomSheet(
        onDismiss, title = "When", scrollable = true,
        footer = { val closeSheet = rememberSheetClose(); TallyButton("Done", onClick = { closeSheet { onPick(picked(), timeNow()) } }, icon = TallyIcons.Check, modifier = Modifier.fillMaxWidth()) },
    ) {
        val closeSheet = rememberSheetClose()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TallyFilterChip("Today", date == today, { closeSheet { onPick(today, timeNow()) } })
            TallyFilterChip("Yesterday", date == today.minusDays(1), { closeSheet { onPick(today.minusDays(1), timeNow()) } })
        }
        DatePicker(
            state = dateState,
            title = null,
            headline = null,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = c.background,
                selectedDayContainerColor = c.inverseSurface,
                selectedDayContentColor = c.onInverseSurface,
                todayDateBorderColor = c.content,
                todayContentColor = c.content,
            ),
        )
        if (editingTime) {
            val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
            // Once the keyboard is up, scroll the field into view above it.
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(350); bring.bringIntoView() }
            Box(Modifier.fillMaxWidth().bringIntoViewRequester(bring), contentAlignment = Alignment.Center) { TimeInput(timeState) }
        } else {
            Row(
                Modifier.fillMaxWidth().clip(TallyShapes.Control).background(c.surface).clickable { editingTime = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(TallyIcons.Clock, null, Modifier.size(18.dp), tint = c.contentSecondary)
                Text("Time", style = t.body, color = c.contentSecondary, modifier = Modifier.weight(1f))
                Text(timeNow().format(timeFormat), style = t.label, color = c.content)
                Icon(TallyIcons.Edit, null, Modifier.size(16.dp), tint = c.contentTertiary)
            }
        }
    }
}

private val timeFormat = java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH)

/** A sub-category chip on its category's tinted strip: white, or filled with the category colour when picked. */
@Composable
private fun SubChip(text: String, selected: Boolean, accent: androidx.compose.ui.graphics.Color, plain: Boolean = false, onClick: () -> Unit) {
    val c = TallyTheme.colors
    val bg by androidx.compose.animation.animateColorAsState(
        when { selected -> accent; plain -> androidx.compose.ui.graphics.Color.Transparent; else -> c.surface },
        com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(), label = "chip",
    )
    Text(
        text,
        style = TallyTheme.typography.labelSmall,
        color = when { selected -> c.background; plain -> accent; else -> c.content },
        modifier = Modifier.clip(CircleShape).background(bg).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
    )
}
