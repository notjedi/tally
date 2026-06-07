package com.notjedi.tally.core.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.Money

@Entity(tableName = "account")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    val openingBalanceMinor: Money,
    val icon: String? = null,
    val color: Int = 0,
    val archived: Boolean = false,
    // Credit-card-only fields (null for non-credit-card accounts)
    val creditLimitMinor: Money? = null,
    val statementDay: Int? = null,
    val dueDay: Int? = null,
    val last4: String? = null,
    val network: CardNetwork? = null,
    val issuerBank: String? = null,
)
