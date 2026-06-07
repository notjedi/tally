package com.notjedi.tally.core.model

enum class AccountClass { ASSET, LIABILITY }

enum class AccountType(val accountClass: AccountClass) {
    BANK(AccountClass.ASSET),
    CREDIT_CARD(AccountClass.LIABILITY),
    CASH(AccountClass.ASSET),
    WALLET(AccountClass.ASSET),
}

enum class TxnType { EXPENSE, INCOME, TRANSFER }

enum class CardNetwork { VISA, MASTERCARD, RUPAY, AMEX, OTHER }

enum class CategoryKind { EXPENSE, INCOME }

enum class BudgetKind { SPENDING, SAVINGS }

enum class BudgetScope { ALL, CATEGORIES, MANUAL }

enum class BudgetSide { EXPENSE, INCOME }

enum class BudgetPeriod { MONTHLY, ROLLING, CUSTOM }

enum class TxnSource { MANUAL, SMS, RCS, PDF, UPI_IMPORT }
