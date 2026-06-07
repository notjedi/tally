package com.notjedi.tally.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EnumsTest {
    @Test fun creditCardIsLiabilityOthersAsset() {
        assertThat(AccountType.CREDIT_CARD.accountClass).isEqualTo(AccountClass.LIABILITY)
        assertThat(AccountType.BANK.accountClass).isEqualTo(AccountClass.ASSET)
        assertThat(AccountType.CASH.accountClass).isEqualTo(AccountClass.ASSET)
        assertThat(AccountType.WALLET.accountClass).isEqualTo(AccountClass.ASSET)
    }

    @Test fun budgetSideHasTwoEntries() {
        assertThat(BudgetSide.entries).hasSize(2)
    }
}
