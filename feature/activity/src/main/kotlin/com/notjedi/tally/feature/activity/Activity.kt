package com.notjedi.tally.feature.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.insertSeparators
import androidx.paging.map
import com.notjedi.tally.core.data.format.SignStyle
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import com.notjedi.tally.core.data.repository.UndoCenter
import com.notjedi.tally.core.designsystem.component.EmptyState
import com.notjedi.tally.core.designsystem.component.GroupLabel
import com.notjedi.tally.core.designsystem.component.TallyFilterChip
import com.notjedi.tally.core.designsystem.component.TallySearchField
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.ProvideNavAnimation
import com.notjedi.tally.core.designsystem.motion.SharedKeys
import com.notjedi.tally.core.designsystem.motion.containerTransform
import com.notjedi.tally.core.designsystem.motion.sharedRow
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.ledger.ActivityFilter
import com.notjedi.tally.core.model.ledger.MonthSummary
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.period.Period
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.TransactionItemRow
import com.notjedi.tally.core.ui.dayLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@Serializable
data object ActivityRoute

// ---------------------------------------------------------------- state

enum class TypeChip(val label: String, val types: Set<TransactionType>, val onlySplits: Boolean = false) {
    All("All", emptySet()),
    Splits("Splits", emptySet(), onlySplits = true),
    Expenses("Expenses", setOf(TransactionType.EXPENSE)),
    Income("Income", setOf(TransactionType.INCOME)),
    Transfers("Transfers", setOf(TransactionType.TRANSFER)),
}

sealed interface ActivityRow {
    data class Header(val date: LocalDate, val label: String) : ActivityRow
    data class Txn(val item: TransactionItem) : ActivityRow
}

data class ActivityUiState(
    val search: String = "",
    val chip: TypeChip = TypeChip.All,
    val period: Period? = null,
    val summary: MonthSummary? = null,
    val today: LocalDate = LocalDate.MIN,
)

sealed interface ActivityAction {
    data class Search(val text: String) : ActivityAction
    data class Chip(val chip: TypeChip) : ActivityAction
    data object PreviousMonth : ActivityAction
    data object NextMonth : ActivityAction
    data class Delete(val id: TxnId) : ActivityAction

    /** The search field took the focus [ActivityViewModel.searchRequested] asked for. */
    data object SearchFocused : ActivityAction
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val transactions: TransactionRepository,
    settings: SettingsRepository,
    private val undo: UndoCenter,
    private val clock: Clock,
) : ViewModel() {

    private val search = MutableStateFlow("")
    private val chip = MutableStateFlow(TypeChip.All)
    private val period = MutableStateFlow<Period?>(null)
    private val _searchRequested = MutableStateFlow(false)

    /** Home's search button: open Activity with the search field focused and the keyboard up. */
    val searchRequested: StateFlow<Boolean> = _searchRequested

    fun requestSearch() {
        _searchRequested.value = true
    }

    init {
        viewModelScope.launch {
            settings.settings.collect { s ->
                period.update { current ->
                    // Re-anchor when the month start setting changes; otherwise keep the month you're browsing.
                    if (current == null || current.startDay != s.monthStartDay) Period.containing(LocalDate.now(clock), s.monthStartDay) else current
                }
            }
        }
    }

    private val summary = period.filterNotNull().flatMapLatest { transactions.summary(it) }

    val state: StateFlow<ActivityUiState> = combine(search, chip, period, summary) { q, c, p, s ->
        ActivityUiState(q, c, p, s, LocalDate.now(clock))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActivityUiState())

    val rows: Flow<PagingData<ActivityRow>> =
        // Wait for typing to pause, but not for an empty search: the first page must not lag the screen.
        combine(search.debounce { q -> if (q.isBlank()) 0L else 250L }, chip, period.filterNotNull()) { q, c, p ->
            ActivityFilter(types = c.types, from = p.start, to = p.endInclusive, search = q, onlySplits = c.onlySplits)
        }.flatMapLatest { filter ->
            val today = LocalDate.now(clock)
            transactions.activity(filter).map { page ->
                page.map<TransactionItem, ActivityRow> { ActivityRow.Txn(it) }
                    .insertSeparators { before, after ->
                        val a = (after as? ActivityRow.Txn)?.item?.transaction?.localDate ?: return@insertSeparators null
                        val b = (before as? ActivityRow.Txn)?.item?.transaction?.localDate
                        if (a != b) ActivityRow.Header(a, dayLabel(a, today)) else null
                    }
            }
        }.cachedIn(viewModelScope)

    fun onAction(action: ActivityAction) {
        when (action) {
            is ActivityAction.Search -> search.value = action.text
            is ActivityAction.Chip -> chip.value = action.chip
            ActivityAction.PreviousMonth -> period.update { it?.previous() }
            ActivityAction.NextMonth -> period.update { it?.next() }
            ActivityAction.SearchFocused -> _searchRequested.value = false
            is ActivityAction.Delete -> viewModelScope.launch {
                transactions.delete(action.id)?.let { undo.deleted("Transaction deleted", it) }
            }
        }
    }
}

// ---------------------------------------------------------------- navigation

/** [owner]: the app's Android activity; see [PreloadActivity]. */
fun NavGraphBuilder.activityScreen(owner: ViewModelStoreOwner, onOpen: (TxnId) -> Unit, onSplit: (TxnId) -> Unit = {}) {
    composable<ActivityRoute> {
        val vm = activityViewModel(owner)
        val state by vm.state.collectAsStateWithLifecycle()
        val focusSearch by vm.searchRequested.collectAsStateWithLifecycle()
        ProvideNavAnimation {
            ActivityScreen(state, vm.rows.collectAsLazyPagingItems(), vm::onAction, onOpen, onSplit, focusSearch = focusSearch)
        }
    }
}

/**
 * One Activity view model for the whole app (scoped to the Android activity, not the tab), so
 * [PreloadActivity] can load the list before the tab is first opened.
 */
@Composable
private fun activityViewModel(owner: ViewModelStoreOwner): ActivityViewModel = hiltViewModel(viewModelStoreOwner = owner)

/**
 * Call once from the app shell. Loads Activity's first page and month totals at launch, so on
 * the first switch to the tab its rows are already there to slide in from Home.
 */
@Composable
fun PreloadActivity(owner: ViewModelStoreOwner) {
    val vm = activityViewModel(owner)
    vm.rows.collectAsLazyPagingItems()
    vm.state.collectAsStateWithLifecycle()
}

/** Call from the app shell. The returned function makes Activity's search field take focus when the tab opens. */
@Composable
fun rememberSearchActivity(owner: ViewModelStoreOwner): () -> Unit {
    val vm = activityViewModel(owner)
    return remember(vm) { vm::requestSearch }
}

// ---------------------------------------------------------------- UI

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

@Composable
fun ActivityScreen(
    state: ActivityUiState,
    rows: LazyPagingItems<ActivityRow>,
    onAction: (ActivityAction) -> Unit,
    onOpen: (TxnId) -> Unit,
    onSplit: (TxnId) -> Unit = {},
    focusSearch: Boolean = false,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val byDate = state.summary?.days?.associateBy { it.date }.orEmpty()
    val list = rememberLazyListState()
    val searchFocus = remember { FocusRequester() }

    // From Home's search button: bring the field into view, then focus it (this opens the keyboard).
    LaunchedEffect(focusSearch) {
        if (!focusSearch) return@LaunchedEffect
        list.scrollToItem(0)
        withFrameNanos {}
        runCatching { searchFocus.requestFocus() }
        onAction(ActivityAction.SearchFocused)
    }

    LazyColumn(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding(),
        state = list,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 140.dp),
    ) {
        item { TallyTopBar("Activity", large = true) }
        item {
            TallySearchField(
                state.search,
                { onAction(ActivityAction.Search(it)) },
                "Search merchant, note or ₹ amount",
                focusRequester = searchFocus,
            )
            Spacer(Modifier.height(12.dp))
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TypeChip.entries) { chip ->
                    TallyFilterChip(chip.label, chip == state.chip, { onAction(ActivityAction.Chip(chip)) })
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        item { MonthHeader(state, onAction) }

        // Only once paging has finished: before the first page lands the list is briefly empty too.
        if (rows.itemCount == 0 && rows.loadState.append.endOfPaginationReached) {
            item {
                Spacer(Modifier.height(12.dp))
                EmptyState(
                    title = if (state.search.isNotBlank() || state.chip != TypeChip.All) "Nothing matches" else "Nothing this month",
                    body = if (state.search.isNotBlank() || state.chip != TypeChip.All) "Try a different search or filter." else "Tap + to log an expense.",
                    icon = TallyIcons.Search,
                )
            }
        }

        // Day groups: header, then rows on one card per day.
        for (i in 0 until rows.itemCount) {
            when (val row = rows.peek(i)) {
                is ActivityRow.Header -> item(key = "h-${row.date}") {
                    val day = byDate[row.date]
                    val net = day?.let { it.income - it.spent }
                    Column(Modifier.animateItem()) {
                        Spacer(Modifier.height(14.dp))
                        GroupLabel(row.label, trailing = net?.takeIf { !it.isZero }?.let { LocalMoneyFormatter.current.format(it, sign = SignStyle.Always) })
                        Spacer(Modifier.height(8.dp))
                    }
                }
                is ActivityRow.Txn -> item(key = row.item.id.value) {
                    val current = rows[i] as? ActivityRow.Txn ?: return@item
                    val first = rows.peek(i - 1) !is ActivityRow.Txn
                    val last = i + 1 >= rows.itemCount || rows.peek(i + 1) !is ActivityRow.Txn
                    SwipeRow(current.item, first, last, onOpen = { onOpen(current.item.id) }, onDelete = { onAction(ActivityAction.Delete(current.item.id)) }, onSplit = { onSplit(current.item.id) }, modifier = Modifier.animateItem())
                }
                null -> Unit
            }
        }
    }
}

@Composable
private fun MonthHeader(state: ActivityUiState, onAction: (ActivityAction) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val p = state.period ?: return
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(TallyIcons.Back, "Previous month", Modifier.size(28.dp).clip(CircleShape).clickable { onAction(ActivityAction.PreviousMonth) }.padding(5.dp), tint = c.contentSecondary)
        Text(p.label.format(monthFormat), style = t.titleMedium, color = c.content, modifier = Modifier.padding(horizontal = 6.dp))
        Icon(
            TallyIcons.ChevronRight,
            "Next month",
            Modifier.size(28.dp).clip(CircleShape).clickable(enabled = state.today !in p) { onAction(ActivityAction.NextMonth) }.padding(5.dp),
            tint = if (state.today in p) c.border else c.contentSecondary,
        )
        Spacer(Modifier.weight(1f))
        state.summary?.let { s ->
            AmountText(-s.spent, t.labelSmall, rolling = true)
            Text("  ·  ", style = t.labelSmall, color = c.contentTertiary)
            AmountText(s.income, t.labelSmall, color = c.income, sign = SignStyle.Always, rolling = true)
        }
    }
}

/** A row inside the day's card. Swipe left to delete (undo comes from the snackbar). */
@Composable
private fun SwipeRow(
    item: TransactionItem,
    first: Boolean,
    last: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onSplit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = TallyTheme.colors
    val canSplit = item.type == TransactionType.EXPENSE
    // Plain remember, not the saveable default: the list keeps saved state per row id, so after
    // Undo a restored row would come back still swiped away (all red).
    val delete by rememberUpdatedState(onDelete)
    val split by rememberUpdatedState(onSplit)
    val density = LocalDensity.current
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipe = remember {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            density = density,
            confirmValueChange = { v ->
                when (v) {
                    SwipeToDismissBoxValue.EndToStart -> { delete(); true }
                    // Swipe right opens the split editor; the row springs back.
                    SwipeToDismissBoxValue.StartToEnd -> { split(); false }
                    else -> false
                }
            },
            positionalThreshold = threshold,
        )
    }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = if (first) 24.dp else 0.dp, topEnd = if (first) 24.dp else 0.dp,
        bottomStart = if (last) 24.dp else 0.dp, bottomEnd = if (last) 24.dp else 0.dp,
    )
    Column(modifier) {
    Box(Modifier.sharedRow(SharedKeys.row(item.id.value)).containerTransform(SharedKeys.txn(item.id.value, SharedKeys.FROM_ACTIVITY), shape).fillMaxWidth().clip(shape).background(c.surface)) {
        SwipeToDismissBox(
            state = swipe,
            enableDismissFromStartToEnd = canSplit,
            backgroundContent = {
                val toSplit = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                Box(
                    Modifier.fillMaxSize().background(if (toSplit) c.split else c.expense).padding(horizontal = 24.dp),
                    contentAlignment = if (toSplit) Alignment.CenterStart else Alignment.CenterEnd,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(if (toSplit) TallyIcons.Split else TallyIcons.Trash, null, Modifier.size(18.dp), tint = Color.White)
                        Text(if (toSplit) "Split" else "Delete", style = TallyTheme.typography.micro, color = Color.White)
                    }
                }
            },
        ) {
            Column(Modifier.background(c.surface).padding(horizontal = 16.dp)) {
                TransactionItemRow(item, onClick = onOpen)
                if (!last) androidx.compose.material3.HorizontalDivider(thickness = 1.dp, color = c.border)
            }
        }
    }
    if (last) Spacer(Modifier.height(2.dp))
    }
}

