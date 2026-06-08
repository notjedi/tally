package com.notjedi.tally.ui.accounts

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.TxnType

@Immutable
data class AccountDetailUiState(
    val id: Long = 0L,
    val name: String = "",
    val type: AccountType = AccountType.BANK,
    val balanceText: String = "",
    val accentColor: Int = 0,
    val transactions: List<AccountTxnRowUi> = emptyList(),
    val cards: List<CardRowUi> = emptyList(),
    /** True when the account can have debit cards attached (BANK only). */
    val canAddCard: Boolean = false,
    val loading: Boolean = true,
    /** Non-empty when [addCard] encounters an error from the repository. */
    val cardErrors: List<String> = emptyList(),
    /** True when the account id no longer resolves (stale route arg) — the screen should pop. */
    val notFound: Boolean = false,
)

@Immutable
data class AccountTxnRowUi(
    val id: Long,
    val merchant: String,
    val subtitle: String,
    val amountText: String,
    val type: TxnType,
    val leadingColor: Int,
)

@Immutable
data class CardRowUi(
    val id: Long,
    val last4: String,
    val network: CardNetwork,
    val label: String?,
)
