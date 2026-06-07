package com.notjedi.tally.ui.edittxn

import com.notjedi.tally.core.domain.ValidationError

/**
 * Maps a [ValidationError] to a user-facing string.
 * Exhaustive over all known variants; compilation fails if a new variant is added to `:core`.
 */
fun ValidationError.message(): String = when (this) {
    ValidationError.NonPositiveAmount -> "Amount must be greater than zero"
    ValidationError.UnexpectedToAccount -> "Only transfers have a destination account"
    ValidationError.TransferMissingToAccount -> "Pick a destination account"
    ValidationError.TransferToSameAccount -> "Destination must differ from source"
    ValidationError.TransferHasCategory -> "Transfers don't take a category"
    ValidationError.CardAccountMismatch -> "That card belongs to a different account"
    ValidationError.CardRequiresBankAccount -> "Cards must be linked to a bank account"
    ValidationError.CategoryTooDeep -> "Category nesting is limited to 2 levels"
    ValidationError.UnknownAccount -> "Pick an account"
}
