package com.notjedi.tally.core.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.BudgetSide
import com.notjedi.tally.core.model.Money

@Entity(tableName = "budget")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: BudgetKind,
    val scope: BudgetScope,
    val side: BudgetSide = BudgetSide.EXPENSE,
    val amountMinor: Money,
    val period: BudgetPeriod,
    val rollingMonths: Int? = null,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val archived: Boolean = false,
)
