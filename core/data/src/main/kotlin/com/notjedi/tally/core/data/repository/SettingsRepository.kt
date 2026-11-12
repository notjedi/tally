package com.notjedi.tally.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.notjedi.tally.core.data.di.UiPrefsStore
import com.notjedi.tally.core.data.mapper.toModel
import com.notjedi.tally.core.database.dao.SettingsDao
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.period.Period
import com.notjedi.tally.core.model.settings.Settings
import com.notjedi.tally.core.model.settings.ThemeMode
import com.notjedi.tally.core.model.settings.UiPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.DayOfWeek
import javax.inject.Inject

interface SettingsRepository {
    /** Data preferences (in the DB). Emits defaults until first-run seeding has happened. */
    val settings: Flow<Settings>

    /** Device/UI preferences (DataStore). */
    val uiPrefs: Flow<UiPrefs>

    suspend fun current(): Settings

    suspend fun setMonthStartDay(day: Int)
    suspend fun setDefaultAccount(id: AccountId?)
    suspend fun setDisplayName(name: String?)

    suspend fun setTheme(mode: ThemeMode)
    suspend fun setShowPersonPhotos(show: Boolean)
    suspend fun setContactsSyncEnabled(enabled: Boolean)
    suspend fun setContactsWeeklySync(enabled: Boolean)
    suspend fun setContactsLastSynced(atMillis: Long)
    suspend fun setAppLock(enabled: Boolean)

    /** Version of the merchant catalog whose logos were last matched to your merchants. */
    suspend fun merchantMatchVersion(): Int
    suspend fun setMerchantMatchVersion(version: Int)
}

/** Period containing [Clock]'s today for the current settings. */
suspend fun SettingsRepository.currentPeriod(clock: Clock): Period =
    Period.containing(java.time.LocalDate.now(clock), current().monthStartDay)

class DefaultSettingsRepository @Inject constructor(
    private val dao: SettingsDao,
    @param:UiPrefsStore private val store: DataStore<Preferences>,
    private val clock: Clock,
) : SettingsRepository {

    override val settings: Flow<Settings> = dao.observe().map { it?.toModel() ?: DEFAULTS }.distinctUntilChanged()

    override val uiPrefs: Flow<UiPrefs> = store.data.map { p ->
        UiPrefs(
            theme = p[THEME]?.let { t -> ThemeMode.entries.firstOrNull { it.name == t } } ?: ThemeMode.SYSTEM,
            showPersonPhotos = p[SHOW_PHOTOS] ?: true,
            contactsSyncEnabled = p[CONTACTS_SYNC] ?: false,
            contactsWeeklySync = p[CONTACTS_WEEKLY] ?: true,
            contactsLastSyncedAtMillis = p[CONTACTS_LAST],
            appLock = p[APP_LOCK] ?: false,
        )
    }.distinctUntilChanged()

    override suspend fun current(): Settings = settings.first()

    private suspend fun updateRow(block: (com.notjedi.tally.core.database.entity.SettingsEntity) -> com.notjedi.tally.core.database.entity.SettingsEntity) {
        val row = dao.get() ?: error("Settings row missing: SeedDefaults must run first")
        dao.upsert(block(row).copy(updatedAt = clock.millis()))
    }

    override suspend fun setMonthStartDay(day: Int) {
        require(day in 1..Period.MAX_START_DAY)
        updateRow { it.copy(monthStartDay = day) }
    }

    override suspend fun setDefaultAccount(id: AccountId?) = updateRow { it.copy(defaultAccountId = id?.value) }

    override suspend fun setDisplayName(name: String?) = updateRow { it.copy(displayName = name?.trim()?.ifEmpty { null }) }

    override suspend fun setTheme(mode: ThemeMode) { store.edit { it[THEME] = mode.name } }
    override suspend fun setShowPersonPhotos(show: Boolean) { store.edit { it[SHOW_PHOTOS] = show } }
    override suspend fun setContactsSyncEnabled(enabled: Boolean) { store.edit { it[CONTACTS_SYNC] = enabled } }
    override suspend fun setContactsWeeklySync(enabled: Boolean) { store.edit { it[CONTACTS_WEEKLY] = enabled } }
    override suspend fun setContactsLastSynced(atMillis: Long) { store.edit { it[CONTACTS_LAST] = atMillis } }
    override suspend fun setAppLock(enabled: Boolean) { store.edit { it[APP_LOCK] = enabled } }
    override suspend fun merchantMatchVersion(): Int = store.data.first()[MERCHANT_MATCH] ?: 0
    override suspend fun setMerchantMatchVersion(version: Int) { store.edit { it[MERCHANT_MATCH] = version } }

    companion object {
        val DEFAULTS = Settings(CurrencyUnit.INR, 1, DayOfWeek.MONDAY, null, null, null)

        private val THEME = stringPreferencesKey("theme")
        private val MERCHANT_MATCH = androidx.datastore.preferences.core.intPreferencesKey("merchant_match_version")
        private val SHOW_PHOTOS = booleanPreferencesKey("show_person_photos")
        private val CONTACTS_SYNC = booleanPreferencesKey("contacts_sync_enabled")
        private val CONTACTS_WEEKLY = booleanPreferencesKey("contacts_weekly_sync")
        private val CONTACTS_LAST = longPreferencesKey("contacts_last_synced_at")
        private val APP_LOCK = booleanPreferencesKey("app_lock")
    }
}
