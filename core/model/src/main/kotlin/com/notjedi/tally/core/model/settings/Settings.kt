package com.notjedi.tally.core.model.settings

import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.money.CurrencyUnit
import java.time.DayOfWeek

/** Data preferences. Stored in the database so they travel with backups. */
data class Settings(
    val baseCurrency: CurrencyUnit,
    val monthStartDay: Int,
    val weekStart: DayOfWeek,
    val defaultAccountId: AccountId?,
    val selfCounterpartyId: CounterpartyId?,
    val displayName: String?,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Device/UI preferences. Stored in DataStore. */
data class UiPrefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val showPersonPhotos: Boolean = true,
    val contactsSyncEnabled: Boolean = false,
    val contactsWeeklySync: Boolean = true,
    val contactsLastSyncedAtMillis: Long? = null,
    /** Ask for fingerprint, face or the phone's screen lock before showing Tally. */
    val appLock: Boolean = false,
)
