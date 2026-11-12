package com.notjedi.tally.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.notjedi.tally.core.data.repository.AccountRepository
import com.notjedi.tally.core.data.repository.CategoryRepository
import com.notjedi.tally.core.data.repository.CounterpartyRepository
import com.notjedi.tally.core.data.repository.DefaultAccountRepository
import com.notjedi.tally.core.data.repository.DefaultCategoryRepository
import com.notjedi.tally.core.data.repository.DefaultCounterpartyRepository
import com.notjedi.tally.core.data.repository.DefaultSettingsRepository
import com.notjedi.tally.core.data.repository.DefaultTransactionRepository
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.data.repository.TransactionRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class UiPrefsStore

@Module
@InstallIn(SingletonComponent::class)
object CoreProvidesModule {
    @Provides
    fun merchantCatalogText(@ApplicationContext context: Context): com.notjedi.tally.core.data.merchant.MerchantCatalogText =
        com.notjedi.tally.core.data.merchant.MerchantCatalogSource.fromAssets(context)

    @Provides
    @IoDispatcher
    fun io(): CoroutineDispatcher = Dispatchers.IO

    /** System clock in the device zone. Tests inject a fixed clock. */
    @Provides
    fun clock(): Clock = Clock.systemDefaultZone()

    @Provides
    @Singleton
    @UiPrefsStore
    fun uiPrefs(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("ui_prefs") }
}

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {
    @Binds fun settings(impl: DefaultSettingsRepository): SettingsRepository
    @Binds fun accounts(impl: DefaultAccountRepository): AccountRepository
    @Binds fun categories(impl: DefaultCategoryRepository): CategoryRepository
    @Binds fun counterparties(impl: DefaultCounterpartyRepository): CounterpartyRepository
    @Binds fun transactions(impl: DefaultTransactionRepository): TransactionRepository
    @Binds fun splits(impl: com.notjedi.tally.core.data.split.DefaultSplitRepository): com.notjedi.tally.core.data.split.SplitRepository
    @Binds fun attribution(impl: com.notjedi.tally.core.data.split.DefaultAttributionRepository): com.notjedi.tally.core.data.split.AttributionRepository
    @Binds fun groups(impl: com.notjedi.tally.core.data.split.DefaultGroupRepository): com.notjedi.tally.core.data.split.GroupRepository
}
