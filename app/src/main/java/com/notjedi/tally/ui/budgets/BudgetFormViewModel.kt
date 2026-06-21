package com.notjedi.tally.ui.budgets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.db.entity.BudgetEntity
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.CurrencyFormatter
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.repository.BudgetRepository
import com.notjedi.tally.core.repository.CategoryRepository
import com.notjedi.tally.core.settings.SettingsRepository
import com.notjedi.tally.nav.BudgetForm
import com.notjedi.tally.ui.edittxn.AmountInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class BudgetFormViewModel @Inject constructor(
    private val budgetRepo: BudgetRepository,
    private val categoryRepo: CategoryRepository,
    private val settingsRepo: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val editId: Long = savedStateHandle.toRoute<BudgetForm>().id

    private val _state = MutableStateFlow(BudgetFormUiState(id = editId))
    val state: StateFlow<BudgetFormUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Load all top-level categories for the picker
            val categories = categoryRepo.observeTopLevel().first()
            _state.update { it.copy(allCategories = categories) }
        }

        if (editId != 0L) {
            viewModelScope.launch {
                // Load the budget entity for prefill
                val all = budgetRepo.observeAll().first()
                val budget = all.firstOrNull { it.id == editId } ?: return@launch

                val settings = settingsRepo.settings.first()
                val fmt = CurrencyFormatter(
                    currencyCode = settings.currencyCode,
                    locale = Locale.forLanguageTag(settings.localeTag),
                )

                // Bug #6 fix: prefill the budget's saved categories so editing + saving doesn't wipe them
                val savedCategoryIds = budgetRepo.categoryIdsFor(editId).toSet()

                _state.update { s ->
                    s.copy(
                        id = budget.id,
                        name = budget.name,
                        kind = budget.kind,
                        scope = budget.scope,
                        side = budget.side,
                        amount = AmountInput(budget.amountMinor.minor),
                        amountText = fmt.format(budget.amountMinor),
                        period = budget.period,
                        rollingMonths = budget.rollingMonths ?: 3,
                        startDate = budget.startDate,
                        endDate = budget.endDate,
                        selectedCategoryIds = savedCategoryIds,
                    )
                }
            }
        }
    }

    fun onEvent(event: BudgetFormEvent) {
        when (event) {
            is BudgetFormEvent.SetName -> _state.update { it.copy(name = event.v, errors = emptyList()) }
            is BudgetFormEvent.SetKind -> _state.update { it.copy(kind = event.v) }
            is BudgetFormEvent.SetScope -> _state.update { it.copy(scope = event.v) }
            is BudgetFormEvent.SetSide -> _state.update { it.copy(side = event.v) }
            is BudgetFormEvent.Digit -> updateAmount(_state.value.amount.appendDigit(event.d))
            BudgetFormEvent.Backspace -> updateAmount(_state.value.amount.backspace())
            is BudgetFormEvent.SetPeriod -> _state.update { it.copy(period = event.v) }
            is BudgetFormEvent.SetRollingMonths -> _state.update { it.copy(rollingMonths = event.v) }
            is BudgetFormEvent.SetStart -> _state.update { it.copy(startDate = event.v) }
            is BudgetFormEvent.SetEnd -> _state.update { it.copy(endDate = event.v) }
            is BudgetFormEvent.ToggleCategory -> {
                _state.update { s ->
                    val updated = if (event.id in s.selectedCategoryIds)
                        s.selectedCategoryIds - event.id
                    else
                        s.selectedCategoryIds + event.id
                    s.copy(selectedCategoryIds = updated)
                }
            }
            BudgetFormEvent.Save -> save()
        }
    }

    /** Update the minor-unit amount and re-format its display string (mirrors the txn screen). */
    private fun updateAmount(newAmount: AmountInput) {
        _state.update { it.copy(amount = newAmount) }
        viewModelScope.launch {
            val settings = settingsRepo.settings.first()
            val fmt = CurrencyFormatter(
                currencyCode = settings.currencyCode,
                locale = Locale.forLanguageTag(settings.localeTag),
            )
            _state.update { it.copy(amountText = fmt.format(Money(it.amount.minor))) }
        }
    }

    private fun save() {
        val s = _state.value
        if (s.name.isBlank()) {
            _state.update { it.copy(errors = listOf("Name required")) }
            return
        }

        viewModelScope.launch {
            val entity = BudgetEntity(
                id = s.id,
                name = s.name.trim(),
                kind = s.kind,
                scope = s.scope,
                side = s.side,
                amountMinor = Money(s.amount.minor),
                period = s.period,
                rollingMonths = if (s.period == BudgetPeriod.ROLLING) s.rollingMonths else null,
                startDate = if (s.period == BudgetPeriod.CUSTOM) s.startDate else null,
                endDate = if (s.period == BudgetPeriod.CUSTOM) s.endDate else null,
            )

            val newId = budgetRepo.upsert(entity)

            if (s.scope == BudgetScope.CATEGORIES) {
                budgetRepo.setCategories(newId, s.selectedCategoryIds.toList())
            }

            _state.update { it.copy(saved = true, errors = emptyList()) }
        }
    }

    /** Call from the screen after consuming the saved=true signal to prevent re-navigation. */
    fun onSavedConsumed() {
        _state.update { it.copy(saved = false) }
    }
}
