package com.notjedi.tally.feature.counterparty

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.contacts.ImportContact
import com.notjedi.tally.core.data.format.SignStyle
import com.notjedi.tally.core.data.repository.AliasResult
import com.notjedi.tally.core.data.repository.CategoryRepository
import com.notjedi.tally.core.data.repository.CounterpartyRepository
import com.notjedi.tally.core.data.repository.CounterpartyTotals
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.usecase.MergeCounterparties
import com.notjedi.tally.core.data.usecase.MergePreview
import com.notjedi.tally.core.designsystem.component.AliasRow
import com.notjedi.tally.core.designsystem.component.GroupLabel
import com.notjedi.tally.core.designsystem.component.LoadingScreen
import com.notjedi.tally.core.designsystem.component.SegmentedControl
import com.notjedi.tally.core.designsystem.component.SettingsRow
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
import com.notjedi.tally.core.model.counterparty.Alias
import com.notjedi.tally.core.model.counterparty.AliasKind
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.counterparty.CounterpartyWithAliases
import com.notjedi.tally.core.model.counterparty.FieldSource
import com.notjedi.tally.core.model.ledger.ActivityFilter
import com.notjedi.tally.core.model.ledger.Category
import com.notjedi.tally.core.model.ledger.CategoryKind
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.period.Period
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.TransactionItemRow
import com.notjedi.tally.core.ui.toKey
import com.notjedi.tally.core.ui.toTone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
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
import javax.inject.Inject

@Serializable data object CounterpartyListRoute

@Serializable data class CounterpartyDetailRoute(val id: String)

/** Something the screen must ask about before it can finish an action. */
sealed interface Prompt {
    data class AliasTaken(val result: AliasResult.BelongsToOther) : Prompt
    data class ConfirmMerge(val keep: Counterparty, val remove: Counterparty, val preview: MergePreview) : Prompt
}

data class CounterpartyDetailUiState(
    val detail: CounterpartyWithAliases? = null,
    val month: CounterpartyTotals? = null,
    val allTime: CounterpartyTotals? = null,
    val recent: List<TransactionItem> = emptyList(),
    val sameKind: List<Counterparty> = emptyList(),
    val categories: List<Category> = emptyList(),
    val prompt: Prompt? = null,
    val message: String? = null,
    val gone: Boolean = false,
    /** Net with this person across splits: positive = they owe you. */
    val balance: Money? = null,
)

private data class Extras(val prompt: Prompt?, val message: String?, val gone: Boolean, val balance: Money?)

/** Implemented by [CounterpartyDetailViewModel]; return values are ignored by the UI. */
interface CounterpartyDetailActions {
    fun save(updated: Counterparty): Any?
    fun archive(): Any?
    fun addAlias(kind: AliasKind, raw: String): Any?
    fun removeAlias(alias: Alias): Any?
    fun moveTakenAlias(p: Prompt.AliasTaken): Any?
    fun askMerge(otherId: CounterpartyId): Any?
    fun confirmMerge(p: Prompt.ConfirmMerge): Any?
    fun dismissPrompt()
    fun clearPhoto(): Any?
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CounterpartyDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: CounterpartyRepository,
    transactions: TransactionRepository,
    categories: CategoryRepository,
    settings: SettingsRepository,
    private val merge: MergeCounterparties,
    private val importContact: ImportContact,
    splits: com.notjedi.tally.core.data.split.SplitRepository,
    clock: Clock,
) : ViewModel(), CounterpartyDetailActions {
    val id = CounterpartyId(savedStateHandle.toRoute<CounterpartyDetailRoute>().id)
    private val prompt = MutableStateFlow<Prompt?>(null)
    private val message = MutableStateFlow<String?>(null)
    private val gone = MutableStateFlow(false)

    private val detail = repo.observe(id)
    private val period = settings.settings.map { Period.containing(LocalDate.now(clock), it.monthStartDay) }
    private val monthTotals = period.flatMapLatest { transactions.counterpartyTotals(id, it) }
    private val recent = transactions.list(ActivityFilter(counterpartyId = id), limit = 20)
    private val sameKind = detail.flatMapLatest { d -> d?.let { repo.observeAll(it.counterparty.kind) } ?: kotlinx.coroutines.flow.flowOf(emptyList()) }

    val state: StateFlow<CounterpartyDetailUiState> = combine(
        combine(detail, monthTotals, transactions.counterpartyTotals(id, null)) { d, m, a -> Triple(d, m, a) },
        recent,
        combine(sameKind, categories.observe(CategoryKind.EXPENSE)) { s, cats -> s to cats },
        combine(prompt, message, gone, splits.balances()) { p, m, g, b -> Extras(p, m, g, b.firstOrNull { it.person.id == id }?.balance) },
    ) { (d, m, a), r, (s, cats), x ->
        CounterpartyDetailUiState(d, m, a, r, s.filter { it.id != id }, cats, x.prompt, x.message, x.gone, x.balance)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CounterpartyDetailUiState())

    override fun save(updated: Counterparty): Job = viewModelScope.launch { repo.update(updated) }

    override fun archive(): Job = viewModelScope.launch {
        val cp = repo.get(id) ?: return@launch
        repo.setArchived(id, !cp.archived)
    }

    override fun addAlias(kind: AliasKind, raw: String): Job = viewModelScope.launch {
        when (val r = repo.addAlias(id, kind, raw)) {
            is AliasResult.Added -> message.value = null
            AliasResult.AlreadyTheirs -> message.value = "Already added"
            AliasResult.Invalid -> message.value = "That doesn't look like a valid ${kind.label().lowercase()}"
            is AliasResult.BelongsToOther -> prompt.value = Prompt.AliasTaken(r)
        }
    }

    override fun removeAlias(alias: Alias): Job = viewModelScope.launch { repo.removeAlias(alias.id) }

    override fun moveTakenAlias(p: Prompt.AliasTaken): Job = viewModelScope.launch {
        repo.moveAlias(p.result.aliasId, id)
        prompt.value = null
    }

    override fun askMerge(otherId: CounterpartyId): Job = viewModelScope.launch {
        val keep = repo.get(id) ?: return@launch
        val remove = repo.get(otherId) ?: return@launch
        prompt.value = Prompt.ConfirmMerge(keep, remove, merge.preview(otherId))
    }

    override fun confirmMerge(p: Prompt.ConfirmMerge): Job = viewModelScope.launch {
        merge(keep = p.keep.id, remove = p.remove.id)
        prompt.value = null
        message.value = "Merged ${p.remove.name} into ${p.keep.name}"
    }

    override fun dismissPrompt() { prompt.value = null }

    fun linkContact(uri: String) = viewModelScope.launch {
        val result = importContact(uri, linkTo = id)
        if (result != null && result != id) {
            // That contact already belongs to someone else: offer to merge them.
            askMerge(result)
        }
    }

    override fun clearPhoto(): Job = viewModelScope.launch {
        val cp = repo.get(id) ?: return@launch
        repo.update(cp.copy(photoPath = null, photoHash = null, photoSource = null))
    }
}

fun AliasKind.label() = when (this) {
    AliasKind.UPI -> "UPI ID"
    AliasKind.PHONE -> "Phone"
    AliasKind.BANK_ACCOUNT -> "Bank account"
    AliasKind.EMAIL -> "Email"
    AliasKind.SMS_NAME -> "SMS name"
}

private fun AliasKind.icon() = when (this) {
    AliasKind.UPI -> TallyIcons.Link
    AliasKind.PHONE -> TallyIcons.Sms
    AliasKind.BANK_ACCOUNT -> TallyIcons.Bank
    AliasKind.EMAIL -> TallyIcons.Send
    AliasKind.SMS_NAME -> TallyIcons.Tag
}

private fun FieldSource.label() = when (this) {
    FieldSource.USER -> "You"
    FieldSource.CONTACT -> "Contact"
    FieldSource.SMS -> "SMS"
    FieldSource.BUILTIN -> "Tally"
}

private enum class DetailSheet { Edit, AddAlias, Merge }

@Composable
fun CounterpartyDetailScreen(
    state: CounterpartyDetailUiState,
    vm: CounterpartyDetailActions,
    onBack: () -> Unit,
    onOpenTxn: (TxnId) -> Unit,
    onPickContact: () -> Unit,
    onSettle: () -> Unit = {},
    onPending: () -> Unit = {},
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val d = state.detail ?: return LoadingScreen()
    val cp = d.counterparty
    var sheet by remember { mutableStateOf<DetailSheet?>(null) }
    var menu by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            TallyTopBar("", onBack = onBack) {
                TallyIconButton(TallyIcons.Edit, "Edit", { sheet = DetailSheet.Edit })
                androidx.compose.foundation.layout.Box {
                    TallyIconButton(TallyIcons.More, "More", { menu = true })
                    DropdownMenu(menu, { menu = false }, containerColor = c.surface) {
                        DropdownMenuItem(text = { Text("Merge a duplicate into this") }, onClick = { menu = false; sheet = DetailSheet.Merge })
                        DropdownMenuItem(text = { Text(if (cp.archived) "Unarchive" else "Archive") }, onClick = { menu = false; vm.archive() })
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CounterpartyAvatar(cp.name, cp.kind, cp.tone, cp.photoPath, size = 72.dp)
                Text(cp.name, style = t.titleLarge, color = c.content)
                Text(if (cp.kind == CounterpartyKind.PERSON) "Person" else "Shop", style = t.caption, color = c.contentTertiary)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TotalTile("This month", state.month, Modifier.weight(1f))
                TotalTile("All time", state.allTime, Modifier.weight(1f))
            }
        }
        state.balance?.takeIf { !it.isZero }?.let { bal ->
            item {
                TallyCard(contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable(onClick = onPending)) {
                            Text(if (bal.isPositive) "${cp.name} owes you" else "You owe ${cp.name}", style = t.caption, color = c.contentTertiary)
                            AmountText(bal.abs(), t.amountMedium, color = if (bal.isPositive) c.splitStrong else c.expense, rolling = true)
                            Text("See what's pending ›", style = t.captionStrong, color = c.splitStrong)
                        }
                        TallyButton("Settle up", onSettle, icon = TallyIcons.Link)
                    }
                }
            }
        }
        state.message?.let { msg -> item { Text(msg, style = t.captionStrong, color = c.warningStrong) } }

        item {
            GroupLabel("Identifiers", trailing = null)
            Spacer(Modifier.height(8.dp))
            TallyCard {
                d.aliases.forEachIndexed { i, a ->
                    if (i > 0) TallyDivider()
                    AliasRow(a.kind.icon(), a.displayValue, a.source.label(), onRemove = { vm.removeAlias(a) })
                }
                if (d.aliases.isNotEmpty()) TallyDivider()
                SettingsRow("Add UPI ID, phone or account", icon = TallyIcons.Plus, onClick = { sheet = DetailSheet.AddAlias })
            }
        }
        if (cp.kind == CounterpartyKind.PERSON) {
            item {
                TallyCard {
                    val contact = cp.contact
                    SettingsRow(
                        when {
                            contact == null -> "Link to a contact"
                            contact.linked -> "Linked to a contact"
                            else -> "Contact was removed"
                        },
                        icon = TallyIcons.Person,
                        subtitle = if (contact == null) "Keeps name, numbers and photo up to date" else "Pick again to relink",
                        onClick = onPickContact,
                    )
                    if (cp.photoPath != null) {
                        TallyDivider()
                        SettingsRow("Remove photo", icon = TallyIcons.Image, onClick = vm::clearPhoto)
                    }
                }
            }
        }
        if (state.recent.isNotEmpty()) {
            item { GroupLabel("Recent") }
            item {
                TallyCard {
                    state.recent.forEachIndexed { i, item ->
                        if (i > 0) TallyDivider()
                        TransactionItemRow(item, onClick = { onOpenTxn(item.id) })
                    }
                }
            }
        }
    }

    when (sheet) {
        DetailSheet.Edit -> EditSheet(cp, state.categories, onSave = { vm.save(it); sheet = null }, onDismiss = { sheet = null })
        DetailSheet.AddAlias -> AddAliasSheet(onAdd = { k, v -> vm.addAlias(k, v); sheet = null }, onDismiss = { sheet = null })
        DetailSheet.Merge -> TallyBottomSheet({ sheet = null }, title = "Merge into ${cp.name}") {
            Text("Pick the duplicate. Its transactions and identifiers move here, then it's removed.", style = t.bodySmall, color = c.contentSecondary)
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(state.sameKind, key = { it.id.value }) { other ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.askMerge(other.id); sheet = null }.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CounterpartyAvatar(other.name, other.kind, other.tone, other.photoPath, size = 36.dp)
                        Text(other.name, style = t.bodyStrong, color = c.content)
                    }
                }
            }
        }
        null -> Unit
    }

    when (val p = state.prompt) {
        is Prompt.AliasTaken -> TallyBottomSheet(vm::dismissPrompt, title = "Already in use") {
            Text("This identifier belongs to ${p.result.owner.name}.", style = t.bodySmall, color = c.contentSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TallyButton("Move it here", { vm.moveTakenAlias(p) }, style = TallyButtonStyle.Secondary, modifier = Modifier.weight(1f))
                TallyButton("Merge", { vm.askMerge(p.result.owner.id) }, icon = TallyIcons.Users, modifier = Modifier.weight(1f))
            }
        }
        is Prompt.ConfirmMerge -> TallyBottomSheet(vm::dismissPrompt, title = "Merge ${p.remove.name}?") {
            Text(
                "Moves ${p.preview.transactions} transactions and ${p.preview.aliases} identifiers into ${p.keep.name}, then removes ${p.remove.name}.",
                style = t.bodySmall,
                color = c.contentSecondary,
            )
            TallyButton("Merge", { vm.confirmMerge(p) }, icon = TallyIcons.Check, modifier = Modifier.fillMaxWidth())
        }
        null -> Unit
    }
}

@Composable
private fun TotalTile(label: String, totals: CounterpartyTotals?, modifier: Modifier) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    TallyCard(modifier, contentPadding = PaddingValues(14.dp)) {
        Text(label, style = t.caption, color = c.contentTertiary)
        Spacer(Modifier.height(6.dp))
        if (totals == null) return@TallyCard
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Paid ", style = t.caption, color = c.contentSecondary)
            AmountText(totals.paid, t.labelSmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Got ", style = t.caption, color = c.contentSecondary)
            AmountText(totals.received, t.labelSmall, color = c.income, sign = SignStyle.Auto)
        }
        Text("${totals.count} transactions", style = t.caption, color = c.contentTertiary)
    }
}

@Composable
private fun EditSheet(cp: Counterparty, categories: List<Category>, onSave: (Counterparty) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(cp.name) }
    var tone by remember { mutableStateOf(cp.tone.toTone()) }
    var category by remember { mutableStateOf(cp.defaultCategoryId) }
    TallyBottomSheet(onDismiss, title = "Edit") {
        TallyTextField(name, { name = it }, "Name")
        TonePicker(tone, { tone = it })
        if (cp.kind == CounterpartyKind.MERCHANT) {
            Text("DEFAULT CATEGORY", style = TallyTheme.typography.overline, color = TallyTheme.colors.contentTertiary)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TallyFilterChip("None", category == null, { category = null })
                categories.forEach { cat -> TallyFilterChip(cat.name, category == cat.id, { category = cat.id }) }
            }
        }
        TallyButton(
            "Save",
            { if (name.isNotBlank()) onSave(cp.copy(name = name.trim(), tone = tone.toKey(), defaultCategoryId = category)) },
            icon = TallyIcons.Check,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AddAliasSheet(onAdd: (AliasKind, String) -> Unit, onDismiss: () -> Unit) {
    val kinds = listOf(AliasKind.UPI, AliasKind.PHONE, AliasKind.BANK_ACCOUNT, AliasKind.EMAIL)
    var kind by remember { mutableStateOf(AliasKind.UPI) }
    var value by remember { mutableStateOf("") }
    TallyBottomSheet(onDismiss, title = "Add identifier") {
        SegmentedControl(listOf("UPI", "Phone", "Account", "Email"), kinds.indexOf(kind), { kind = kinds[it] }, Modifier.fillMaxWidth())
        TallyTextField(
            value, { value = it }, kind.label(),
            placeholder = when (kind) {
                AliasKind.UPI -> "name@okhdfc"
                AliasKind.PHONE -> "98450 12345"
                AliasKind.BANK_ACCOUNT -> "HDFC0001234 4521"
                else -> "name@example.com"
            },
            keyboardOptions = KeyboardOptions(keyboardType = if (kind == AliasKind.PHONE) KeyboardType.Phone else KeyboardType.Text),
        )
        if (kind == AliasKind.BANK_ACCOUNT) {
            Text("Only the IFSC and last 4 digits are kept.", style = TallyTheme.typography.caption, color = TallyTheme.colors.contentTertiary)
        }
        TallyButton("Add", { if (value.isNotBlank()) onAdd(kind, value) }, icon = TallyIcons.Plus, modifier = Modifier.fillMaxWidth())
    }
}

