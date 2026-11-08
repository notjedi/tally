package com.notjedi.tally.core.data.usecase

import com.notjedi.tally.core.data.mapper.currency
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.AccountDao
import com.notjedi.tally.core.database.dao.SettingsDao
import com.notjedi.tally.core.database.dao.TxnDao
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.rescaleMinor
import java.time.Clock
import javax.inject.Inject

data class CurrencyChangePreview(
    val from: CurrencyUnit,
    val to: CurrencyUnit,
    val accounts: Int,
    val transactions: Int,
) {
    val hasData get() = accounts > 0 || transactions > 0

    /** True when going to fewer decimal places, so paise get rounded. */
    val roundsAmounts get() = to.fractionDigits < from.fractionDigits && transactions + accounts > 0
}

/**
 * Phase 1 base-currency change: relabel, never convert. Every account moves to the new currency and
 * amounts keep the same displayed number, rescaled if the currencies have different decimal places.
 */
class ChangeBaseCurrency @Inject constructor(
    private val settingsDao: SettingsDao,
    private val accountDao: AccountDao,
    private val txnDao: TxnDao,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) {
    suspend fun preview(to: CurrencyUnit): CurrencyChangePreview {
        val from = currency(settingsDao.get()?.baseCurrency, CurrencyUnit.INR)
        return CurrencyChangePreview(from, to, accountDao.count(), txnDao.count())
    }

    suspend operator fun invoke(to: CurrencyUnit) = tx {
        val settings = settingsDao.get() ?: error("Settings row missing")
        val from = currency(settings.baseCurrency, CurrencyUnit.INR)
        if (from != to) relabel(settings, from, to)
    }

    private suspend fun relabel(settings: com.notjedi.tally.core.database.entity.SettingsEntity, from: CurrencyUnit, to: CurrencyUnit) {
        val now = clock.millis()
        accountDao.all().forEach { a ->
            accountDao.relabel(a.id, to.code.value, rescaleMinor(a.openingBalanceMinor, from.fractionDigits, to.fractionDigits), now)
        }
        if (from.fractionDigits != to.fractionDigits) {
            txnDao.allAmounts().forEach { row ->
                // Never let rounding turn a real amount into zero: amounts must stay positive.
                val scaled = rescaleMinor(row.amountMinor, from.fractionDigits, to.fractionDigits).coerceAtLeast(1)
                txnDao.setAmount(row.id, scaled)
            }
        }
        settingsDao.upsert(settings.copy(baseCurrency = to.code.value, updatedAt = now))
    }
}
