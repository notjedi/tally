package com.notjedi.tally.ui.budgets

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.BudgetSide
import com.notjedi.tally.ui.edittxn.AmountInput

@Immutable
data class BudgetFormUiState(
    val id: Long = 0L,
    val name: String = "",
    val kind: BudgetKind = BudgetKind.SPENDING,
    val scope: BudgetScope = BudgetScope.ALL,
    val side: BudgetSide = BudgetSide.EXPENSE,
    /** Minor-unit amount entered via the keypad (mirrors the transaction screen). */
    val amount: AmountInput = AmountInput(),
    /** Pre-formatted amount string (symbol + value), produced by the ViewModel. */
    val amountText: String = "",
    val period: BudgetPeriod = BudgetPeriod.MONTHLY,
    val rollingMonths: Int = 3,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val allCategories: List<CategoryEntity> = emptyList(),
    val selectedCategoryIds: Set<Long> = emptySet(),
    val errors: List<String> = emptyList(),
    val saved: Boolean = false,
)

sealed interface BudgetFormEvent {
    data class SetName(val v: String) : BudgetFormEvent
    data class SetKind(val v: BudgetKind) : BudgetFormEvent
    data class SetScope(val v: BudgetScope) : BudgetFormEvent
    data class SetSide(val v: BudgetSide) : BudgetFormEvent
    data class Digit(val d: Char) : BudgetFormEvent
    data object Backspace : BudgetFormEvent
    data class SetPeriod(val v: BudgetPeriod) : BudgetFormEvent
    data class SetRollingMonths(val v: Int) : BudgetFormEvent
    data class SetStart(val v: Long?) : BudgetFormEvent
    data class SetEnd(val v: Long?) : BudgetFormEvent
    data class ToggleCategory(val id: Long) : BudgetFormEvent
    data object Save : BudgetFormEvent
}
