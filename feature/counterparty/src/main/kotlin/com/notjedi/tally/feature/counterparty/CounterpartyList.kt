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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.data.repository.CounterpartyRepository
import com.notjedi.tally.core.designsystem.component.EmptyState
import com.notjedi.tally.core.designsystem.component.SegmentedControl
import com.notjedi.tally.core.designsystem.component.TallyBottomSheet
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallySearchField
import com.notjedi.tally.core.designsystem.component.TallyTextField
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.ui.CounterpartyAvatar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CounterpartyListUiState(
    val kind: CounterpartyKind = CounterpartyKind.PERSON,
    val query: String = "",
    val items: List<Counterparty> = emptyList(),
    val createdId: CounterpartyId? = null,
)

interface CounterpartyListActions {
    fun setKind(k: CounterpartyKind)
    fun search(q: String)
    fun create(name: String)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CounterpartyListViewModel @Inject constructor(private val repo: CounterpartyRepository) : ViewModel(), CounterpartyListActions {
    private val kind = MutableStateFlow(CounterpartyKind.PERSON)
    private val query = MutableStateFlow("")
    private val created = MutableStateFlow<CounterpartyId?>(null)

    private val items = combine(kind, query) { k, q -> k to q }.flatMapLatest { (k, q) ->
        if (q.isBlank()) repo.observeAll(k) else repo.search(q, k, limit = 200).map { list -> list.filter { it.kind == k } }
    }

    val state: StateFlow<CounterpartyListUiState> = combine(kind, query, items, created) { k, q, list, c ->
        CounterpartyListUiState(k, q, list, c)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CounterpartyListUiState())

    override fun setKind(k: CounterpartyKind) { kind.value = k }
    override fun search(q: String) { query.value = q }
    override fun create(name: String) { viewModelScope.launch { created.value = repo.create(name, kind.value) } }
    fun consumeCreated() { created.value = null }
}

@Composable
fun CounterpartyListScreen(state: CounterpartyListUiState, vm: CounterpartyListActions, onBack: () -> Unit, onOpen: (CounterpartyId) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    var creating by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
    ) {
        item {
            TallyTopBar("People & shops", onBack = onBack) { TallyIconButton(TallyIcons.Plus, "Add", { creating = true }) }
            SegmentedControl(listOf("People", "Shops"), CounterpartyKind.entries.indexOf(state.kind), { vm.setKind(CounterpartyKind.entries[it]) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            TallySearchField(state.query, vm::search, if (state.kind == CounterpartyKind.PERSON) "Search name, phone or UPI ID" else "Search shops")
            Spacer(Modifier.height(12.dp))
        }
        if (state.items.isEmpty()) {
            item {
                EmptyState(
                    title = if (state.query.isBlank()) "No ${if (state.kind == CounterpartyKind.PERSON) "people" else "shops"} yet" else "No matches",
                    body = "They're added when you pick “Paid to” on a transaction, or tap + here.",
                    icon = if (state.kind == CounterpartyKind.PERSON) TallyIcons.Person else TallyIcons.Store,
                )
            }
        }
        itemsIndexed(state.items, key = { _, it -> it.id.value }) { i, cp ->
            val first = i == 0
            val last = i == state.items.lastIndex
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = if (first) 24.dp else 0.dp, topEnd = if (first) 24.dp else 0.dp,
                bottomStart = if (last) 24.dp else 0.dp, bottomEnd = if (last) 24.dp else 0.dp,
            )
            Column(Modifier.background(c.surface, shape).padding(horizontal = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(cp.id) }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CounterpartyAvatar(cp.name, cp.kind, cp.tone, cp.photoPath, size = 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text(cp.name, style = t.bodyStrong, color = c.content)
                        if (cp.contact != null) Text(if (cp.contact!!.linked) "Linked to contact" else "Contact removed", style = t.caption, color = c.contentTertiary)
                    }
                }
                if (!last) TallyDivider()
            }
        }
    }
    if (creating) {
        var name by remember { mutableStateOf(state.query) }
        TallyBottomSheet({ creating = false }, title = if (state.kind == CounterpartyKind.PERSON) "New person" else "New shop") {
            TallyTextField(name, { name = it }, "Name")
            TallyButton("Add", { if (name.isNotBlank()) { vm.create(name); creating = false } }, icon = TallyIcons.Check, modifier = Modifier.fillMaxWidth())
        }
    }
}

