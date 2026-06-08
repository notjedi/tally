package com.notjedi.tally.ui.budgets

import androidx.compose.runtime.Immutable

@Immutable
data class BudgetsUiState(
    val items: List<BudgetRowUi> = emptyList(),
    val loading: Boolean = true,
)

@Immutable
data class BudgetRowUi(
    val id: Long,
    val name: String,
    val amountText: String,
    val subtitle: String,   // "$kind · $period · $scope"
)
