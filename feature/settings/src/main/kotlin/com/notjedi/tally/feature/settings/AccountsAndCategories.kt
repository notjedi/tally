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

data class CategoriesUiState(val kind: CategoryKind = CategoryKind.EXPENSE, val categories: List<Category> = emptyList(), val error: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoriesViewModel @Inject constructor(private val repo: CategoryRepository) : ViewModel() {
    private val kind = MutableStateFlow(CategoryKind.EXPENSE)
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<CategoriesUiState> = combine(kind, kind.flatMapLatest { repo.observe(it, includeArchived = true) }, error) { k, list, e ->
        CategoriesUiState(k, list, e)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun setKind(k: CategoryKind) { kind.value = k }

    fun save(category: Category) = viewModelScope.launch {
        error.value = try {
            repo.save(category); null
        } catch (e: CategoryRuleException) {
            e.message
        }
    }

    fun setArchived(id: CategoryId, archived: Boolean) = viewModelScope.launch { repo.setArchived(id, archived) }
}

@Composable
fun CategoriesScreen(state: CategoriesUiState, vm: CategoriesViewModel, onBack: () -> Unit) {
    val c = TallyTheme.colors
    var editing by remember { mutableStateOf<Category?>(null) }
    val parents = state.categories.filter { it.parentId == null }
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TallyTopBar("Categories", onBack = onBack) {
            TallyIconButton(TallyIcons.Plus, "Add category", {
                editing = Category(CategoryId.new(), "", state.kind, "other", ToneKey.Sky)
            })
        }
        SegmentedControl(listOf("Expense", "Income"), CategoryKind.entries.indexOf(state.kind), { vm.setKind(CategoryKind.entries[it]) }, Modifier.fillMaxWidth())
        state.error?.let { Text(it, style = TallyTheme.typography.captionStrong, color = c.expense) }
        if (parents.isEmpty()) EmptyState("No categories", "Tap + to add one.", icon = TallyIcons.Tag)
        TallyCard {
            parents.forEachIndexed { i, p ->
                if (i > 0) TallyDivider()
                CategoryRow(p, indent = false) { editing = p }
                state.categories.filter { it.parentId == p.id }.forEach { child ->
                    TallyDivider()
                    CategoryRow(child, indent = true) { editing = child }
                }
            }
        }
    }
    editing?.let { cat ->
        CategorySheet(
            category = cat,
            isNew = state.categories.none { it.id == cat.id },
            parents = parents.filter { it.id != cat.id && !it.archived },
            onSave = { vm.save(it); editing = null },
            onArchive = { vm.setArchived(cat.id, !cat.archived); editing = null },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun CategoryRow(cat: Category, indent: Boolean, onClick: () -> Unit) {
    val c = TallyTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = if (indent) 28.dp else 0.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryTile(cat.icon, cat.tone.toTone(), size = if (indent) 34.dp else 40.dp, iconSize = 18.dp)
        Text(cat.name, style = TallyTheme.typography.bodyStrong, color = if (cat.archived) c.contentTertiary else c.content, modifier = Modifier.weight(1f))
        if (cat.archived) Text("Archived", style = TallyTheme.typography.caption, color = c.contentTertiary)
    }
}

@Composable
private fun CategorySheet(
    category: Category,
    isNew: Boolean,
    parents: List<Category>,
    onSave: (Category) -> Unit,
    onArchive: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(category.name) }
    var icon by remember { mutableStateOf(category.icon) }
    var tone by remember { mutableStateOf(category.tone.toTone()) }
    var parent by remember { mutableStateOf(category.parentId) }
    TallyBottomSheet(onDismiss, title = if (isNew) "New category" else "Edit category") {
        TallyTextField(name, { name = it }, "Name", placeholder = "Coffee")
        TonePicker(tone, { tone = it })
        IconPickerGrid(CategoryIcons, icon, tone, { icon = it })
        if (parents.isNotEmpty()) {
            Text("SUB-CATEGORY OF", style = TallyTheme.typography.overline, color = TallyTheme.colors.contentTertiary)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TallyFilterChip("None", parent == null, { parent = null })
                parents.forEach { p -> TallyFilterChip(p.name, parent == p.id, { parent = p.id }) }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isNew) TallyButton(if (category.archived) "Unarchive" else "Archive", onArchive, style = TallyButtonStyle.Secondary)
            TallyButton(
                "Save",
                { if (name.isNotBlank()) onSave(category.copy(name = name.trim(), icon = icon, tone = tone.toKey(), parentId = parent)) },
                icon = TallyIcons.Check,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
