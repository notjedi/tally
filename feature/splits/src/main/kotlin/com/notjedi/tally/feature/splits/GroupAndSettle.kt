package com.notjedi.tally.feature.splits

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.data.repository.AccountRepository
import com.notjedi.tally.core.data.repository.CounterpartyRepository
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.split.GroupRepository
import com.notjedi.tally.core.data.split.SettleResult
import com.notjedi.tally.core.data.split.SettleUp
import com.notjedi.tally.core.data.split.SplitRepository
import com.notjedi.tally.core.designsystem.component.GroupLabel
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.LoadingScreen
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyButtonStyle
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyFilterChip
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyTextField
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountWithBalance
import com.notjedi.tally.core.model.ledger.ActivityFilter
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.split.Group
import com.notjedi.tally.core.model.split.GroupId
import com.notjedi.tally.core.model.split.PersonBalance
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.TransactionItemRow
import com.notjedi.tally.core.ui.CategoryTile
import com.notjedi.tally.core.ui.categoryIcon
import com.notjedi.tally.core.ui.toTone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

@Serializable data object SplitsHubRoute
@Serializable data class GroupRoute(val id: String)
@Serializable data class SettleUpRoute(val personId: String)

// ================================================================ Group page

data class GroupUiState(
    val group: Group? = null,
    val spent: Money? = null,
    val balances: List<PersonBalance> = emptyList(),
    val txns: List<TransactionItem> = emptyList(),
    val everyone: List<Counterparty> = emptyList(),
)

@HiltViewModel
class GroupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val groups: GroupRepository,
    splits: SplitRepository,
    transactions: TransactionRepository,
    people: CounterpartyRepository,
) : ViewModel() {
    private val id = GroupId(savedStateHandle.toRoute<GroupRoute>().id)

    val state: StateFlow<GroupUiState> = combine(
        groups.observe(id),
        groups.spent(id),
        splits.groupBalances(id),
        transactions.list(ActivityFilter(groupId = id.value), limit = 50),
        people.observeAll(CounterpartyKind.PERSON),
    ) { g, spent, balances, txns, everyone -> GroupUiState(g, spent, balances, txns, everyone) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroupUiState())

    fun save(group: Group) { viewModelScope.launch { groups.save(group) } }
    fun toggleArchived() { viewModelScope.launch { state.value.group?.let { groups.setArchived(it.id, !it.archived) } } }
}

@Composable
fun GroupScreen(
    state: GroupUiState,
    vm: GroupViewModel,
    onBack: () -> Unit,
    onOpenTxn: (TxnId) -> Unit,
    onOpenPerson: (CounterpartyId) -> Unit,
    onSettle: (CounterpartyId) -> Unit,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val g = state.group ?: return LoadingScreen()
    var editing by remember { mutableStateOf(false) }
    val net = state.balances.fold(Money.zero(state.spent?.currency ?: com.notjedi.tally.core.model.money.CurrencyUnit.INR)) { a, b -> a + b.balance }
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TallyTopBar("", onBack = onBack) { TallyIconButton(TallyIcons.Edit, "Edit group", { editing = true }) }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryTile(g.icon, g.tone.toTone(), size = 56.dp, iconSize = 26.dp)
            Column(Modifier.weight(1f)) {
                Text(g.name, style = t.titleLarge, color = c.content)
                Text("${g.members.size} people" + (state.spent?.let { " · ${LocalMoneyFormatter.current.format(it)} spent" } ?: ""), style = t.caption, color = c.contentTertiary)
            }
        }
        TallyCard(contentPadding = PaddingValues(16.dp)) {
            Text("Your balance in this group", style = t.caption, color = c.contentTertiary)
            AmountText(net.abs(), t.amountMedium, color = if (net.isNegative) c.expense else c.splitStrong)
            Text(if (net.isZero) "All settled" else if (net.isPositive) "owed to you" else "you owe", style = t.caption, color = c.contentSecondary)
        }
        if (state.balances.any { !it.balance.isZero }) {
            GroupLabel("Members")
            TallyCard {
                state.balances.filter { !it.balance.isZero }.forEachIndexed { i, b ->
                    if (i > 0) TallyDivider()
                    PersonRow(b, onClick = { onOpenPerson(b.person.id) }, onSettle = { onSettle(b.person.id) })
                }
            }
        }
        if (state.txns.isNotEmpty()) {
            GroupLabel("Expenses")
            TallyCard {
                state.txns.forEachIndexed { i, item ->
                    if (i > 0) TallyDivider()
                    TransactionItemRow(item, onClick = { onOpenTxn(item.id) })
                }
            }
        }
        TallyButton(if (g.archived) "Unarchive group" else "Archive group", vm::toggleArchived, style = TallyButtonStyle.Secondary, modifier = Modifier.fillMaxWidth())
    }
    if (editing) GroupEditSheet(g, state.everyone, onSave = { vm.save(it); editing = false }, onDismiss = { editing = false })
}

// ================================================================ Settle up

data class SettleUiState(
    val person: Counterparty? = null,
    val balance: Money? = null,
    val accounts: List<AccountWithBalance> = emptyList(),
    val accountId: AccountId? = null,
    val amountText: String = "",
    val done: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class SettleUpViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    people: CounterpartyRepository,
    splits: SplitRepository,
    accounts: AccountRepository,
    settings: SettingsRepository,
    private val settle: SettleUp,
    private val clock: Clock,
) : ViewModel() {
    private val personId = CounterpartyId(savedStateHandle.toRoute<SettleUpRoute>().personId)
    private val form = MutableStateFlow(SettleUiState())

    val state: StateFlow<SettleUiState> = combine(
        form,
        splits.balances(),
        accounts.observeAll(),
        settings.settings,
        kotlinx.coroutines.flow.flow { emit(people.get(personId)) },
    ) { f, balances, accs, s, person ->
        val bal = balances.firstOrNull { it.person.id == personId }?.balance
        f.copy(
            person = person,
            balance = bal,
            accounts = accs,
            accountId = f.accountId ?: s.defaultAccountId,
            amountText = f.amountText.ifEmpty { bal?.abs()?.toBigDecimal()?.stripTrailingZeros()?.toPlainString().orEmpty() },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettleUiState())

    fun setAmount(text: String) { form.value = form.value.copy(amountText = text.filter { it.isDigit() || it == '.' }, error = null) }
    fun setAccount(id: AccountId) { form.value = form.value.copy(accountId = id) }

    fun record() {
        val s = state.value
        val bal = s.balance ?: return
        val amount = s.amountText.toBigDecimalOrNull()?.let { Money.of(it, bal.currency) }
        if (amount == null || !amount.isPositive) {
            form.value = form.value.copy(error = "Enter an amount")
            return
        }
        viewModelScope.launch {
            when (settle(personId, amount, theyPay = bal.isPositive, account = s.accountId, date = LocalDate.now(clock))) {
                is SettleResult.Settled -> form.value = form.value.copy(done = true)
                SettleResult.NothingOpen -> form.value = form.value.copy(error = "Nothing open with them")
                SettleResult.NeedsAccount -> form.value = form.value.copy(error = "Pick an account")
            }
        }
    }

    fun forget() {
        val bal = state.value.balance ?: return
        viewModelScope.launch {
            settle.writeOff(personId, theyOwe = bal.isPositive, currency = bal.currency)
            form.value = form.value.copy(done = true)
        }
    }
}

@Composable
fun SettleUpScreen(state: SettleUiState, vm: SettleUpViewModel, onBack: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val p = state.person ?: return LoadingScreen()
    val bal = state.balance
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TallyTopBar("Settle up", onBack = onBack)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CounterpartyAvatar(p, size = 64.dp)
            Text(
                when {
                    bal == null || bal.isZero -> "You and ${p.name} are square"
                    bal.isPositive -> "${p.name} owes you ${fmt.format(bal)}"
                    else -> "You owe ${p.name} ${fmt.format(bal.abs())}"
                },
                style = t.titleSmall,
                color = c.content,
            )
        }
        if (bal != null && !bal.isZero) {
            TallyTextField(
                state.amountText, vm::setAmount, if (bal.isPositive) "Amount received" else "Amount paid",
                prefix = fmt.symbol(bal.currency.code.value),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = state.error != null,
            )
            Text(if (bal.isPositive) "INTO" else "FROM", style = t.overline, color = c.contentTertiary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.accounts.take(4).forEach { a -> TallyFilterChip(a.account.name, a.account.id == state.accountId, { vm.setAccount(a.account.id) }) }
            }
            Text("Pays off the oldest open splits first. Settlements never count as spending or income.", style = t.caption, color = c.contentTertiary)
            state.error?.let { Text(it, style = t.captionStrong, color = c.expense) }
            val haptic = LocalHapticFeedback.current
            TallyButton(
                "Record payment",
                { haptic.performHapticFeedback(HapticFeedbackType.Confirm); vm.record() },
                icon = TallyIcons.Check,
                modifier = Modifier.fillMaxWidth(),
            )
            TallyButton("Forget it", vm::forget, style = TallyButtonStyle.Secondary, modifier = Modifier.fillMaxWidth())
        }
    }
}
