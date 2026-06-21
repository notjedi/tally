package com.notjedi.tally.ui.edittxn

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.TxnType

@Immutable
data class AddEditTxnUiState(
    val id: Long = 0L,
    val type: TxnType = TxnType.EXPENSE,
    val amount: AmountInput = AmountInput(),
    /** Pre-formatted amount string (symbol + value), produced by the ViewModel. */
    val amountText: String = "",
    val accountId: Long? = null,
    val accountName: String = "",
    val toAccountId: Long? = null,
    val toAccountName: String = "",
    val cardId: Long? = null,
    val categoryId: Long? = null,
    val categoryName: String = "Uncategorized",
    /** Category accent color (ARGB) + emoji, for the selected-category disc. 0 = none. */
    val categoryColor: Int = 0,
    val categoryIcon: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    /** Original creation time; preserved across edits. */
    val createdAt: Long = System.currentTimeMillis(),
    val note: String = "",
    /** Merchant/payee name — preserved from imported transactions. */
    val merchant: String? = null,
    /** Full account list for pickers. */
    val accounts: List<AccountEntity> = emptyList(),
    /** Top-level categories for pickers. */
    val topLevelCategories: List<CategoryEntity> = emptyList(),
    /** Children keyed by parent id — populated from repository for the category picker. */
    val childrenByParent: Map<Long, List<CategoryEntity>> = emptyMap(),
    /** Validation / save error messages to show in a snackbar. */
    val errors: List<String> = emptyList(),
    /** Flips to true on a successful save — the screen should navigate back. */
    val saved: Boolean = false,
)

sealed interface AddEditTxnEvent {
    data class Digit(val d: Char) : AddEditTxnEvent
    data object Backspace : AddEditTxnEvent
    data class SetType(val type: TxnType) : AddEditTxnEvent
    data class SetAccount(val id: Long) : AddEditTxnEvent
    data class SetToAccount(val id: Long) : AddEditTxnEvent
    data class SetCategory(val id: Long?) : AddEditTxnEvent
    data class SetDate(val ts: Long) : AddEditTxnEvent
    data class SetNote(val text: String) : AddEditTxnEvent
    data object Save : AddEditTxnEvent
}
