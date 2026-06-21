package com.notjedi.tally.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface SettingsRepository {
    val settings: Flow<Settings>
    suspend fun setCurrency(code: String)
    suspend fun setLocale(tag: String)
    suspend fun setThemeMode(mode: String)
    suspend fun setUseDynamic(value: Boolean)
    suspend fun setPreset(id: String)
    suspend fun setCustomSeed(argb: Int?)
    suspend fun setAmoled(value: Boolean)
    suspend fun setContrast(value: String)
    suspend fun setPaletteStyle(value: String)
    suspend fun setAnimations(value: Boolean)
    suspend fun setUseGroupingSeparator(value: Boolean)
    suspend fun setCategorySeedVersion(value: Int)
}

class SettingsRepositoryImpl(private val dataStore: DataStore<Preferences>) : SettingsRepository {

    private object Keys {
        val CURRENCY = stringPreferencesKey("currency")
        val LOCALE = stringPreferencesKey("locale")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC = booleanPreferencesKey("use_dynamic")
        val PRESET_ID = stringPreferencesKey("preset_id")
        val CUSTOM_SEED_ARGB = intPreferencesKey("custom_seed_argb")
        val AMOLED = booleanPreferencesKey("amoled")
        val CONTRAST = stringPreferencesKey("contrast")
        val PALETTE_STYLE = stringPreferencesKey("palette_style")
        val ANIMATIONS = booleanPreferencesKey("animations")
        val USE_GROUPING_SEPARATOR = booleanPreferencesKey("use_grouping_separator")
        val CATEGORY_SEED_VERSION = intPreferencesKey("category_seed_version")
    }

    override val settings: Flow<Settings> = dataStore.data.map { p ->
        Settings(
            currencyCode = p[Keys.CURRENCY] ?: "INR",
            localeTag = p[Keys.LOCALE] ?: "en-IN",
            themeMode = p[Keys.THEME_MODE] ?: "SYSTEM",
            useDynamic = p[Keys.USE_DYNAMIC] ?: true,
            presetId = p[Keys.PRESET_ID] ?: "grape",
            customSeedArgb = p[Keys.CUSTOM_SEED_ARGB],
            amoled = p[Keys.AMOLED] ?: false,
            contrast = p[Keys.CONTRAST] ?: "STANDARD",
            paletteStyle = p[Keys.PALETTE_STYLE] ?: "VIBRANT",
            animations = p[Keys.ANIMATIONS] ?: true,
            useGroupingSeparator = p[Keys.USE_GROUPING_SEPARATOR] ?: true,
            categorySeedVersion = p[Keys.CATEGORY_SEED_VERSION] ?: 0,
        )
    }

    override suspend fun setCurrency(code: String) {
        dataStore.edit { it[Keys.CURRENCY] = code }
    }

    override suspend fun setLocale(tag: String) {
        dataStore.edit { it[Keys.LOCALE] = tag }
    }

    override suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    override suspend fun setUseDynamic(value: Boolean) {
        dataStore.edit { it[Keys.USE_DYNAMIC] = value }
    }

    override suspend fun setPreset(id: String) {
        dataStore.edit { it[Keys.PRESET_ID] = id }
    }

    override suspend fun setCustomSeed(argb: Int?) {
        dataStore.edit { prefs ->
            if (argb != null) prefs[Keys.CUSTOM_SEED_ARGB] = argb
            else prefs.remove(Keys.CUSTOM_SEED_ARGB)
        }
    }

    override suspend fun setAmoled(value: Boolean) {
        dataStore.edit { it[Keys.AMOLED] = value }
    }

    override suspend fun setContrast(value: String) {
        dataStore.edit { it[Keys.CONTRAST] = value }
    }

    override suspend fun setPaletteStyle(value: String) {
        dataStore.edit { it[Keys.PALETTE_STYLE] = value }
    }

    override suspend fun setAnimations(value: Boolean) {
        dataStore.edit { it[Keys.ANIMATIONS] = value }
    }

    override suspend fun setUseGroupingSeparator(value: Boolean) {
        dataStore.edit { it[Keys.USE_GROUPING_SEPARATOR] = value }
    }

    override suspend fun setCategorySeedVersion(value: Int) {
        dataStore.edit { it[Keys.CATEGORY_SEED_VERSION] = value }
    }
}
