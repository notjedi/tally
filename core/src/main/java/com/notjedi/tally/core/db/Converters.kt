package com.notjedi.tally.core.db

import androidx.room.TypeConverter
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.BudgetSide
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.CategoryKind
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnSource
import com.notjedi.tally.core.model.TxnType

class Converters {
    // Money ↔ Long
    @TypeConverter fun fromMoney(m: Money): Long = m.minor
    @TypeConverter fun toMoney(v: Long): Money = Money(v)

    // AccountType ↔ String
    @TypeConverter fun fromAccountType(e: AccountType): String = e.name
    @TypeConverter fun toAccountType(s: String): AccountType = AccountType.valueOf(s)

    // TxnType ↔ String
    @TypeConverter fun fromTxnType(e: TxnType): String = e.name
    @TypeConverter fun toTxnType(s: String): TxnType = TxnType.valueOf(s)

    // CardNetwork ↔ String
    @TypeConverter fun fromCardNetwork(e: CardNetwork): String = e.name
    @TypeConverter fun toCardNetwork(s: String): CardNetwork = CardNetwork.valueOf(s)

    // CategoryKind ↔ String
    @TypeConverter fun fromCategoryKind(e: CategoryKind): String = e.name
    @TypeConverter fun toCategoryKind(s: String): CategoryKind = CategoryKind.valueOf(s)

    // BudgetKind ↔ String
    @TypeConverter fun fromBudgetKind(e: BudgetKind): String = e.name
    @TypeConverter fun toBudgetKind(s: String): BudgetKind = BudgetKind.valueOf(s)

    // BudgetScope ↔ String
    @TypeConverter fun fromBudgetScope(e: BudgetScope): String = e.name
    @TypeConverter fun toBudgetScope(s: String): BudgetScope = BudgetScope.valueOf(s)

    // BudgetSide ↔ String
    @TypeConverter fun fromBudgetSide(e: BudgetSide): String = e.name
    @TypeConverter fun toBudgetSide(s: String): BudgetSide = BudgetSide.valueOf(s)

    // BudgetPeriod ↔ String
    @TypeConverter fun fromBudgetPeriod(e: BudgetPeriod): String = e.name
    @TypeConverter fun toBudgetPeriod(s: String): BudgetPeriod = BudgetPeriod.valueOf(s)

    // TxnSource ↔ String
    @TypeConverter fun fromTxnSource(e: TxnSource): String = e.name
    @TypeConverter fun toTxnSource(s: String): TxnSource = TxnSource.valueOf(s)
}
