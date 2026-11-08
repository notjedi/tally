package com.notjedi.tally.feature.settings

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.usecase.ChangeBaseCurrency
import com.notjedi.tally.core.data.usecase.CurrencyChangePreview
import com.notjedi.tally.core.designsystem.component.GroupLabel
import com.notjedi.tally.core.designsystem.component.TallyBottomSheet
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyButtonStyle
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallySearchField
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.money.CurrencyUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Currency
import java.util.Locale
import javax.inject.Inject

data class CurrencyOption(val code: String, val name: String, val symbol: String)

data class CurrencyUiState(
    val current: String = "",
    val query: String = "",
    val common: List<CurrencyOption> = emptyList(),
    val all: List<CurrencyOption> = emptyList(),
    val pending: CurrencyChangePreview? = null,
    val done: Boolean = false,
)

@HiltViewModel
class CurrencyViewModel @Inject constructor(
    settings: SettingsRepository,
    private val change: ChangeBaseCurrency,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val pending = MutableStateFlow<CurrencyChangePreview?>(null)
    private val done = MutableStateFlow(false)

    private val options: List<CurrencyOption> = Currency.getAvailableCurrencies()
        .map { CurrencyOption(it.currencyCode, it.getDisplayName(Locale.ENGLISH), it.getSymbol(Locale.ENGLISH)) }
        .sortedBy { it.name }

    val state: StateFlow<CurrencyUiState> = combine(settings.settings, query, pending, done) { s, q, p, d ->
        val match = { o: CurrencyOption -> q.isBlank() || o.code.contains(q, true) || o.name.contains(q, true) }
        CurrencyUiState(
            current = s.baseCurrency.code.value,
            query = q,
            common = COMMON.mapNotNull { code -> options.firstOrNull { it.code == code } }.filter(match),
            all = options.filter { it.code !in COMMON && match(it) },
            pending = p,
            done = d,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CurrencyUiState())

    fun search(q: String) { query.value = q }

    fun pick(code: String) = viewModelScope.launch {
        if (code == state.value.current) return@launch
        val preview = change.preview(CurrencyUnit.of(code))
        if (preview.hasData) pending.value = preview else apply(code)
    }

    fun confirm() = viewModelScope.launch { pending.value?.let { apply(it.to.code.value) } }

    fun cancel() { pending.value = null }

    private suspend fun apply(code: String) {
        change(CurrencyUnit.of(code))
        pending.value = null
        done.value = true
    }

    private companion object {
        val COMMON = listOf("INR", "USD", "EUR", "GBP", "AED", "SGD", "JPY")
    }
}

@Composable
fun CurrencyScreen(state: CurrencyUiState, vm: CurrencyViewModel, onBack: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    LazyColumn(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
    ) {
        item { TallyTopBar("Base currency", onBack = onBack) }
        item {
            Text(
                "Tally is single-currency for now. Changing it relabels your amounts — it doesn't convert them.",
                style = t.bodySmall,
                color = c.contentSecondary,
            )
            Spacer(Modifier.height(12.dp))
            TallySearchField(state.query, vm::search, "Search currency")
            Spacer(Modifier.height(12.dp))
        }
        if (state.common.isNotEmpty()) item { GroupLabel("Common") }
        items(state.common, key = { "c-" + it.code }) { CurrencyRow(it, it.code == state.current) { vm.pick(it.code) } }
        item { Spacer(Modifier.height(12.dp)); GroupLabel("All currencies") }
        items(state.all, key = { it.code }) { CurrencyRow(it, it.code == state.current) { vm.pick(it.code) } }
    }

    state.pending?.let { p ->
        TallyBottomSheet(vm::cancel, title = "Switch to ${p.to.code}?") {
            Text(
                "Relabel ${p.accounts} accounts and ${p.transactions} transactions from ${p.from.code} to ${p.to.code}. " +
                    "Amounts stay the same numbers — no conversion.",
                style = t.bodySmall,
                color = c.contentSecondary,
            )
            if (p.roundsAmounts) {
                Text(
                    "${p.to.code} has fewer decimal places, so amounts will be rounded.",
                    style = t.captionStrong,
                    color = c.warningStrong,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TallyButton("Cancel", vm::cancel, style = TallyButtonStyle.Secondary)
                TallyButton("Relabel", { vm.confirm() }, icon = TallyIcons.Check, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CurrencyRow(o: CurrencyOption, selected: Boolean, onClick: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Column {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(o.symbol, style = t.labelSmall, color = c.contentSecondary, modifier = Modifier.width(48.dp))
            Column(Modifier.weight(1f)) {
                Text(o.name, style = t.bodyStrong, color = c.content)
                Text(o.code, style = t.caption, color = c.contentTertiary)
            }
            if (selected) Icon(TallyIcons.Check, null, Modifier.size(18.dp), tint = c.content)
        }
        TallyDivider()
    }
}
