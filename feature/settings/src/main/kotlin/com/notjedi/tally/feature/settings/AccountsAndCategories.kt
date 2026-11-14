package com.notjedi.tally.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.data.repository.AccountRepository
import com.notjedi.tally.core.data.repository.CategoryRepository
import com.notjedi.tally.core.data.repository.CategoryRuleException
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.designsystem.component.EmptyState
import com.notjedi.tally.core.designsystem.component.IconPickerGrid
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.SegmentedControl
import com.notjedi.tally.core.designsystem.component.TallyBottomSheet
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyButtonStyle
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyFilterChip
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyTextField
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.component.TonePicker
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.ledger.Account
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountType
import com.notjedi.tally.core.model.ledger.AccountWithBalance
import com.notjedi.tally.core.model.ledger.Category
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.CategoryKind
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CategoryIcons
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.FlowRow
import com.notjedi.tally.core.ui.accountIcon
import com.notjedi.tally.core.ui.CategoryTile
import com.notjedi.tally.core.ui.categoryIcon
import com.notjedi.tally.core.ui.toKey
import com.notjedi.tally.core.ui.toTone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject

// ================================================================ Accounts

data class AccountsUiState(
    val active: List<AccountWithBalance> = emptyList(),
    val archived: List<AccountWithBalance> = emptyList(),
    val currency: CurrencyUnit = CurrencyUnit.INR,
)

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val repo: AccountRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val state: StateFlow<AccountsUiState> = combine(repo.observeAll(includeArchived = true), settings.settings) { all, s ->
        AccountsUiState(all.filter { !it.account.archived }, all.filter { it.account.archived }, s.baseCurrency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())

    fun save(account: Account) = viewModelScope.launch { repo.save(account) }
    fun setArchived(id: AccountId, archived: Boolean) = viewModelScope.launch { repo.setArchived(id, archived) }
    fun move(id: AccountId, up: Boolean) = viewModelScope.launch {
        val ids = state.value.active.map { it.account.id }.toMutableList()
        val i = ids.indexOf(id)
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in ids.indices) return@launch
        ids[i] = ids[j].also { ids[j] = ids[i] }
        repo.reorder(ids)
    }
}

@Composable
fun AccountsScreen(state: AccountsUiState, vm: AccountsViewModel, onBack: () -> Unit) {
    val c = TallyTheme.colors
    var editing by remember { mutableStateOf<Account?>(null) }
    var creating by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TallyTopBar("Accounts", onBack = onBack) { TallyIconButton(TallyIcons.Plus, "Add account", { creating = true }) }
        TallyCard {
            state.active.forEachIndexed { i, a ->
                if (i > 0) TallyDivider()
                AccountRow(a, onClick = { editing = a.account }, onUp = if (i > 0) { { vm.move(a.account.id, true) } } else null)
            }
        }
        if (state.archived.isNotEmpty()) {
            Text("ARCHIVED", style = TallyTheme.typography.overline, color = c.contentTertiary)
            TallyCard {
                state.archived.forEachIndexed { i, a ->
                    if (i > 0) TallyDivider()
                    AccountRow(a, onClick = { editing = a.account }, onUp = null)
                }
            }
        }
    }
    val target = editing ?: if (creating) Account(AccountId.new(), "", AccountType.BANK, state.currency, Money.zero(state.currency)) else null
    if (target != null) {
        AccountSheet(
            account = target,
            isNew = creating,
            onSave = { vm.save(it); editing = null; creating = false },
            onArchive = { vm.setArchived(target.id, !target.archived); editing = null },
            onDismiss = { editing = null; creating = false },
        )
    }
}

@Composable
private fun AccountRow(a: AccountWithBalance, onClick: () -> Unit, onUp: (() -> Unit)?) {
    val c = TallyTheme.colors
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(accountIcon(a.account.type), a.account.tone.toTone())
        Column(Modifier.weight(1f)) {
            Text(a.account.name, style = TallyTheme.typography.bodyStrong, color = c.content)
            Text(listOfNotNull(a.account.type.label(), a.account.last4?.let { "••$it" }).joinToString(" · "), style = TallyTheme.typography.caption, color = c.contentTertiary)
        }
        AmountText(a.balance, TallyTheme.typography.label, color = if (a.balance.isNegative) c.expense else c.content)
        if (onUp != null) {
            androidx.compose.material3.Icon(
                TallyIcons.ArrowDown, "Move up",
                Modifier.padding(start = 4.dp).clickable(onClick = onUp).padding(4.dp).width(16.dp).height(16.dp).rotate(180f),
                tint = c.contentTertiary,
            )
        }
    }
}

private fun AccountType.label() = when (this) {
    AccountType.BANK -> "Bank"
    AccountType.CARD -> "Card"
    AccountType.CASH -> "Cash"
    AccountType.WALLET -> "Wallet"
}

@Composable
private fun AccountSheet(account: Account, isNew: Boolean, onSave: (Account) -> Unit, onArchive: () -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(account.name) }
    var type by remember { mutableStateOf(account.type) }
    var last4 by remember { mutableStateOf(account.last4.orEmpty()) }
    var opening by remember { mutableStateOf(if (account.openingBalance.isZero) "" else account.openingBalance.toBigDecimal().stripTrailingZeros().toPlainString()) }
    var tone by remember { mutableStateOf(account.tone.toTone()) }
    val openingValue = opening.replace(",", "").toBigDecimalOrNull() ?: if (opening.isBlank()) BigDecimal.ZERO else null
    TallyBottomSheet(onDismiss, title = if (isNew) "New account" else "Edit account") {
        TallyTextField(name, { name = it }, "Name", placeholder = "HDFC Savings")
        SegmentedControl(AccountType.entries.map { it.label() }, AccountType.entries.indexOf(type), { type = AccountType.entries[it] }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TallyTextField(last4, { last4 = it.filter(Char::isDigit).take(4) }, "Last 4 digits", Modifier.weight(1f), "4521", KeyboardOptions(keyboardType = KeyboardType.Number))
            TallyTextField(
                opening, { opening = it }, "Opening balance", Modifier.weight(1.3f), "0",
                KeyboardOptions(keyboardType = KeyboardType.Decimal), prefix = account.currency.code.value, isError = openingValue == null,
            )
        }
        Text("Negative opening balance = money owed (e.g. a credit card).", style = TallyTheme.typography.caption, color = TallyTheme.colors.contentTertiary)
        TonePicker(tone, { tone = it })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isNew) TallyButton(if (account.archived) "Unarchive" else "Archive", onArchive, style = TallyButtonStyle.Secondary)
            TallyButton(
                "Save",
                {
                    if (name.isNotBlank() && openingValue != null) {
                        onSave(
                            account.copy(
                                name = name.trim(), type = type, last4 = last4.ifBlank { null },
                                openingBalance = Money.of(openingValue, account.currency), tone = tone.toKey(),
                            ),
                        )
                    }
                },
                icon = TallyIcons.Check,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// ================================================================ Categories

data class CategoriesUiState(
    val kind: CategoryKind = CategoryKind.EXPENSE,
    val categories: List<Category> = emptyList(),
    val error: String? = null,
    /** For the category being edited: what uses it. */
    val usage: com.notjedi.tally.core.data.repository.CategoryUsage? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoriesViewModel @Inject constructor(private val repo: CategoryRepository) : ViewModel() {
    private val kind = MutableStateFlow(CategoryKind.EXPENSE)
    private val error = MutableStateFlow<String?>(null)
    private val usage = MutableStateFlow<com.notjedi.tally.core.data.repository.CategoryUsage?>(null)

    val state: StateFlow<CategoriesUiState> = combine(kind, kind.flatMapLatest { repo.observe(it, includeArchived = true) }, error, usage) { k, list, e, u ->
        CategoriesUiState(k, list, e, u)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun setKind(k: CategoryKind) { kind.value = k }

    private fun run(block: suspend () -> Unit) = viewModelScope.launch {
        error.value = try {
            block(); null
        } catch (e: CategoryRuleException) {
            e.message
        }
    }

    fun save(category: Category) = run { repo.save(category) }
    fun setArchived(id: CategoryId, archived: Boolean) = run { repo.setArchived(id, archived) }
    fun reorder(ids: List<CategoryId>) = run { repo.reorder(ids) }
    fun merge(from: CategoryId, into: CategoryId) = run { repo.merge(from, into) }
    fun delete(id: CategoryId) = run { if (!repo.delete(id)) throw CategoryRuleException("It's still used. Merge it instead") }
    fun loadUsage(id: CategoryId?) = viewModelScope.launch { usage.value = id?.let { repo.usage(it) } }
    fun clearError() { error.value = null }
}

@Composable
fun CategoriesScreen(state: CategoriesUiState, vm: CategoriesViewModel, onBack: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    var editing by remember { mutableStateOf<Category?>(null) }
    var reordering by remember { mutableStateOf(false) }
    val mains = state.categories.filter { it.parentId == null }
    val subsOf = state.categories.filter { it.parentId != null }.groupBy { it.parentId!! }
    fun newCategory(parent: Category? = null) = Category(
        CategoryId.new(), "", state.kind, parent?.icon ?: "grid-3x3", parent?.tone ?: ToneKey.Sky, parentId = parent?.id,
        sortOrder = Int.MAX_VALUE / 2,
    )

    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TallyTopBar("Categories", onBack = onBack) {
            if (mains.size > 1) {
                Text(
                    if (reordering) "Done" else "Reorder", style = t.labelSmall, color = c.content,
                    modifier = Modifier.clip(TallyShapes.ControlInner).clickable { reordering = !reordering }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            TallyIconButton(TallyIcons.Plus, "Add category", { editing = newCategory() })
        }
        SegmentedControl(listOf("Expense", "Income"), CategoryKind.entries.indexOf(state.kind), { vm.setKind(CategoryKind.entries[it]); reordering = false }, Modifier.fillMaxWidth())
        state.error?.let { Text(it, style = t.captionStrong, color = c.expense) }
        if (mains.isEmpty()) EmptyState("No categories", "Tap + to add one.", icon = TallyIcons.Tag)
        TallyCard {
            mains.forEachIndexed { i, main ->
                if (i > 0) TallyDivider()
                MainCategoryRow(
                    main, subsOf[main.id].orEmpty(), reordering,
                    onEdit = { editing = it },
                    onAddSub = { editing = newCategory(main) },
                    onMove = { delta ->
                        val ids = mains.map { it.id }.toMutableList()
                        val j = (i + delta).coerceIn(0, ids.lastIndex)
                        if (j != i) { ids.add(j, ids.removeAt(i)); vm.reorder(ids) }
                    },
                    canUp = i > 0, canDown = i < mains.lastIndex,
                )
            }
        }
        if (!reordering) Text("Tap a sub-category to edit it, or + to add one.", style = t.caption, color = c.contentTertiary)
    }
    editing?.let { cat ->
        LaunchedEffect(cat.id) { vm.clearError(); vm.loadUsage(cat.id.takeIf { id -> state.categories.any { it.id == id } }) }
        CategorySheet(
            category = cat,
            isNew = state.categories.none { it.id == cat.id },
            hasSubs = subsOf[cat.id].orEmpty().isNotEmpty(),
            mains = mains.filter { it.id != cat.id && !it.archived },
            everything = state.categories.filter { it.id != cat.id && !it.archived && it.parentId != cat.id },
            usage = state.usage,
            onSave = { vm.save(it); editing = null },
            onArchive = { vm.setArchived(cat.id, !cat.archived); editing = null },
            onMerge = { into -> vm.merge(cat.id, into); editing = null },
            onDelete = { vm.delete(cat.id); editing = null },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun MainCategoryRow(
    main: Category,
    subs: List<Category>,
    reordering: Boolean,
    onEdit: (Category) -> Unit,
    onAddSub: () -> Unit,
    onMove: (Int) -> Unit,
    canUp: Boolean,
    canDown: Boolean,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(TallyShapes.ControlInner).clickable(enabled = !reordering) { onEdit(main) },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryTile(main.icon, main.tone.toTone(), size = 40.dp, iconSize = 18.dp)
            Column(Modifier.weight(1f)) {
                Text(main.name, style = t.bodyStrong, color = if (main.archived) c.contentTertiary else c.content)
                val meta = listOfNotNull(
                    "Archived".takeIf { main.archived },
                    subs.size.takeIf { it > 0 }?.let { "$it sub-${if (it == 1) "category" else "categories"}" },
                )
                if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = t.caption, color = c.contentTertiary)
            }
            if (reordering) {
                TallyIconButton(TallyIcons.ChevronDown, "Move up", { if (canUp) onMove(-1) }, modifier = Modifier.graphicsLayer { rotationZ = 180f; alpha = if (canUp) 1f else 0.3f })
                TallyIconButton(TallyIcons.ChevronDown, "Move down", { if (canDown) onMove(1) }, modifier = Modifier.graphicsLayer { alpha = if (canDown) 1f else 0.3f })
            }
        }
        if (!reordering) {
            // Sub-categories as chips under their main category; + makes a new one here.
            FlowRow(Modifier.padding(start = 52.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                subs.forEach { sub -> TallyFilterChip(sub.name + if (sub.archived) " · archived" else "", false, { onEdit(sub) }) }
                TallyFilterChip(if (subs.isEmpty()) "Add sub-category" else "Add", false, onAddSub, icon = TallyIcons.Plus)
            }
        }
    }
}

private enum class CategoryPane { Main, Merge }

@Composable
private fun CategorySheet(
    category: Category,
    isNew: Boolean,
    hasSubs: Boolean,
    mains: List<Category>,
    everything: List<Category>,
    usage: com.notjedi.tally.core.data.repository.CategoryUsage?,
    onSave: (Category) -> Unit,
    onArchive: () -> Unit,
    onMerge: (CategoryId) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    var name by remember { mutableStateOf(category.name) }
    var icon by remember { mutableStateOf(category.icon) }
    var tone by remember { mutableStateOf(category.tone.toTone()) }
    var parent by remember { mutableStateOf(category.parentId) }
    var query by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(com.notjedi.tally.core.ui.emojiOf(category.icon).orEmpty()) }
    var pane by remember { mutableStateOf(CategoryPane.Main) }
    var confirmDelete by remember { mutableStateOf(false) }
    val parentName = mains.firstOrNull { it.id == parent }?.name

    if (pane == CategoryPane.Merge) {
        TallyBottomSheet(onDismiss, title = "Merge “${category.name}” into…", scrollable = true) {
            Text(
                "Its transactions" + (if (hasSubs) " and sub-categories" else "") + " move to the one you pick, then “${category.name}” is removed. No transaction is deleted.",
                style = t.bodySmall, color = c.contentSecondary,
            )
            everything.forEach { target ->
                val label = target.parentId?.let { pid -> mains.firstOrNull { it.id == pid }?.name }?.let { "$it › ${target.name}" } ?: target.name
                Row(
                    Modifier.fillMaxWidth().clip(TallyShapes.ControlInner).clickable { onMerge(target.id) }.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryTile(target.icon, target.tone.toTone(), size = 34.dp, iconSize = 16.dp)
                    Text(label, style = t.bodyStrong, color = c.content, modifier = Modifier.weight(1f))
                }
            }
        }
        return
    }

    TallyBottomSheet(
        onDismiss,
        title = if (isNew) (if (parentName != null) "New in $parentName" else "New category") else "Edit category",
        scrollable = true,
        footer = {
            TallyButton(
                if (isNew) "Add" else "Save",
                {
                    if (name.isNotBlank()) {
                        val key = emoji.trim().takeIf { it.isNotEmpty() }?.let { com.notjedi.tally.core.ui.EMOJI_PREFIX + it } ?: icon
                        onSave(category.copy(name = name.trim(), icon = key, tone = tone.toKey(), parentId = parent))
                    }
                },
                icon = TallyIcons.Check,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryTile(emoji.trim().takeIf { it.isNotEmpty() }?.let { com.notjedi.tally.core.ui.EMOJI_PREFIX + it } ?: icon, tone, size = 56.dp, iconSize = 24.dp)
            TallyTextField(name, { name = it }, "Name", placeholder = if (parent != null) "Coffee" else "Pets", modifier = Modifier.weight(1f))
        }
        // Coming from a category's "+ Add", it's already decided: no placement to show.
        // Otherwise one row says where it sits; tap it to move it. It sits right under the name so
        // its options open in view, not below the icon grid.
        val fromParent = isNew && category.parentId != null
        if (!hasSubs && mains.isNotEmpty() && !fromParent) {
            var choosing by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().clip(TallyShapes.Control).background(c.surface).clickable { choosing = !choosing }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Sits under", style = t.body, color = c.contentSecondary, modifier = Modifier.weight(1f))
                Text(parentName ?: "Nothing · main category", style = t.label, color = c.content)
                Icon(TallyIcons.ChevronDown, null, Modifier.size(16.dp).graphicsLayer { rotationZ = if (choosing) 180f else 0f }, tint = c.contentTertiary)
            }
            androidx.compose.animation.AnimatedVisibility(
                choosing,
                enter = androidx.compose.animation.expandVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                    androidx.compose.animation.fadeIn(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()),
                exit = androidx.compose.animation.shrinkVertically(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard()) +
                    androidx.compose.animation.fadeOut(com.notjedi.tally.core.designsystem.motion.TallyMotion.standard(com.notjedi.tally.core.designsystem.motion.TallyMotion.FADE_OUT)),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TallyFilterChip("Nothing", parent == null, { parent = null; choosing = false })
                    mains.forEach { p -> TallyFilterChip(p.name, parent == p.id, { parent = p.id; choosing = false }) }
                }
            }
        }

        TonePicker(tone, { tone = it })

        Text("ICON", style = t.overline, color = c.contentTertiary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            com.notjedi.tally.core.designsystem.component.TallySearchField(query, { query = it }, "Search icons", modifier = Modifier.weight(1f))
            TallyTextField(
                emoji, { v -> emoji = v.trim().let { e -> if (e.isEmpty()) "" else e.substring(0, e.offsetByCodePoints(0, minOf(2, e.codePointCount(0, e.length)))) } },
                "Emoji", placeholder = "☕", modifier = Modifier.width(96.dp),
            )
        }
        val glyphs = com.notjedi.tally.core.designsystem.icon.CategoryGlyphs.search(query)
        val shown = (if (query.isBlank()) CategoryIcons.filter { it.first == icon } else emptyList()) + glyphs.map { it.key to it.vector }
        if (shown.isEmpty()) Text("No icon for “${query.trim()}”.", style = t.bodySmall, color = c.contentSecondary)
        IconPickerGrid(shown.distinctBy { it.first }, icon.takeIf { emoji.isBlank() }, tone, { icon = it; emoji = "" })

        if (!isNew) {
            TallyDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TallyButton(if (category.archived) "Unarchive" else "Archive", onArchive, style = TallyButtonStyle.Secondary, modifier = Modifier.weight(1f))
                TallyButton("Merge into…", { pane = CategoryPane.Merge }, style = TallyButtonStyle.Secondary, modifier = Modifier.weight(1f))
            }
            val used = usage?.let { u ->
                listOfNotNull(
                    u.transactions.takeIf { it > 0 }?.let { "$it ${if (it == 1) "transaction" else "transactions"}" },
                    u.subCategories.takeIf { it > 0 }?.let { "$it sub-${if (it == 1) "category" else "categories"}" },
                ).joinToString(" and ")
            }.orEmpty()
            if (used.isNotEmpty()) {
                Text("Used by $used. To remove it, merge it into another category.", style = t.caption, color = c.contentTertiary)
            } else if (usage != null) {
                TallyButton(
                    if (confirmDelete) "Tap again to delete" else "Delete",
                    { if (confirmDelete) onDelete() else confirmDelete = true },
                    style = TallyButtonStyle.Secondary, icon = TallyIcons.Trash, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
