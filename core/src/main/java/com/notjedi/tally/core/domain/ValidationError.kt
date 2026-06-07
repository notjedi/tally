package com.notjedi.tally.core.domain

sealed interface ValidationError {
    data object NonPositiveAmount : ValidationError
    data object UnexpectedToAccount : ValidationError       // expense/income with a toAccount
    data object TransferMissingToAccount : ValidationError
    data object TransferToSameAccount : ValidationError
    data object TransferHasCategory : ValidationError
    data object CardAccountMismatch : ValidationError       // card.accountId != txn.accountId
    data object CardRequiresBankAccount : ValidationError   // card added to non-BANK account
    data object CategoryTooDeep : ValidationError           // category > 2 levels deep
    data object UnknownAccount : ValidationError            // accountId not found in DB
}

sealed interface SaveResult {
    data class Ok(val id: Long) : SaveResult
    data class Invalid(val errors: List<ValidationError>) : SaveResult
}
