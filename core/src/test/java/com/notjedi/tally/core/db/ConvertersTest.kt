package com.notjedi.tally.core.db

import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.model.*
import org.junit.Test

class ConvertersTest {
    private val c = Converters()

    @Test fun moneyRoundTrip() {
        assertThat(c.toMoney(c.fromMoney(Money(99)))).isEqualTo(Money(99))
        assertThat(c.toMoney(c.fromMoney(Money.ZERO))).isEqualTo(Money.ZERO)
        assertThat(c.toMoney(c.fromMoney(Money(-500)))).isEqualTo(Money(-500))
    }

    @Test fun txnTypeRoundTrip() {
        for (v in TxnType.entries) {
            assertThat(c.toTxnType(c.fromTxnType(v))).isEqualTo(v)
        }
    }

    @Test fun accountTypeRoundTrip() {
        for (v in AccountType.entries) {
            assertThat(c.toAccountType(c.fromAccountType(v))).isEqualTo(v)
        }
    }

    @Test fun cardNetworkRoundTrip() {
        for (v in CardNetwork.entries) {
            assertThat(c.toCardNetwork(c.fromCardNetwork(v))).isEqualTo(v)
        }
    }

    @Test fun categoryKindRoundTrip() {
        for (v in CategoryKind.entries) {
            assertThat(c.toCategoryKind(c.fromCategoryKind(v))).isEqualTo(v)
        }
    }

    @Test fun budgetKindRoundTrip() {
        for (v in BudgetKind.entries) {
            assertThat(c.toBudgetKind(c.fromBudgetKind(v))).isEqualTo(v)
        }
    }

    @Test fun budgetScopeRoundTrip() {
        for (v in BudgetScope.entries) {
            assertThat(c.toBudgetScope(c.fromBudgetScope(v))).isEqualTo(v)
        }
    }

    @Test fun budgetSideRoundTrip() {
        for (v in BudgetSide.entries) {
            assertThat(c.toBudgetSide(c.fromBudgetSide(v))).isEqualTo(v)
        }
    }

    @Test fun budgetPeriodRoundTrip() {
        for (v in BudgetPeriod.entries) {
            assertThat(c.toBudgetPeriod(c.fromBudgetPeriod(v))).isEqualTo(v)
        }
    }

    @Test fun txnSourceRoundTrip() {
        for (v in TxnSource.entries) {
            assertThat(c.toTxnSource(c.fromTxnSource(v))).isEqualTo(v)
        }
    }

    @Test fun enumsPersistedAsName() {
        assertThat(c.fromTxnType(TxnType.TRANSFER)).isEqualTo("TRANSFER")
        assertThat(c.fromAccountType(AccountType.CREDIT_CARD)).isEqualTo("CREDIT_CARD")
    }
}
