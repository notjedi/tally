package com.notjedi.tally.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.db.entity.BudgetEntity
import com.notjedi.tally.core.model.CurrencyFormatter
import com.notjedi.tally.core.repository.BudgetRepository
import com.notjedi.tally.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val budgetRepo: BudgetRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<BudgetsUiState> = combine(
        budgetRepo.observeAll(),
        settingsRepo.settings,
    ) { budgets, settings ->
        val fmt = CurrencyFormatter(
            currencyCode = settings.currencyCode,
            locale = Locale.forLanguageTag(settings.localeTag),
        )
        val active = budgets.filter { !it.archived }
        BudgetsUiState(
            items = active.map { it.toRowUi(fmt) },
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BudgetsUiState(),
    )
}

private fun BudgetEntity.toRowUi(fmt: CurrencyFormatter): BudgetRowUi = BudgetRowUi(
    id = id,
    name = name,
    amountText = fmt.format(amountMinor),
    subtitle = "${kind.name} · ${period.name} · ${scope.name}",
)
