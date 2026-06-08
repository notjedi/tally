package com.notjedi.tally.ui.accounts

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork

@Immutable
data class AccountFormUiState(
    val id: Long = 0L,
    val name: String = "",
    val type: AccountType = AccountType.BANK,
    /** Raw user input in major units, e.g. "1000.00". */
    val openingBalanceText: String = "",
    val color: Int = 0xFF6750A4.toInt(),
    // Credit-card-only fields
    val creditLimitText: String = "",
    val statementDay: Int? = null,
    val dueDay: Int? = null,
    val last4: String = "",
    val network: CardNetwork = CardNetwork.OTHER,
    val issuerBank: String = "",
    val errors: List<String> = emptyList(),
    val saved: Boolean = false,
)

sealed interface AccountFormEvent {
    data class SetName(val v: String) : AccountFormEvent
    data class SetType(val v: AccountType) : AccountFormEvent
    data class SetOpeningBalance(val v: String) : AccountFormEvent
    data class SetColor(val v: Int) : AccountFormEvent
    data class SetCreditLimit(val v: String) : AccountFormEvent
    data class SetStatementDay(val v: Int?) : AccountFormEvent
    data class SetDueDay(val v: Int?) : AccountFormEvent
    data class SetLast4(val v: String) : AccountFormEvent
    data class SetNetwork(val v: CardNetwork) : AccountFormEvent
    data class SetIssuerBank(val v: String) : AccountFormEvent
    data object Save : AccountFormEvent
}
