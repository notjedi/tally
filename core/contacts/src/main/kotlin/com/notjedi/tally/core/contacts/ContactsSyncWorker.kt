package com.notjedi.tally.core.contacts

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.notjedi.tally.core.data.contacts.ContactsSource
import com.notjedi.tally.core.data.contacts.SyncContacts
import com.notjedi.tally.core.data.repository.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Weekly refresh of linked contacts. Turns sync off if the permission was revoked. */
@HiltWorker
class ContactsSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sync: SyncContacts,
    private val source: ContactsSource,
    private val settings: SettingsRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!source.hasPermission()) {
            settings.setContactsSyncEnabled(false)
            return Result.success()
        }
        sync()
        return Result.success()
    }
}

class ContactsSyncScheduler @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val work get() = WorkManager.getInstance(context)

    fun scheduleWeekly() {
        work.enqueueUniquePeriodicWork(
            WEEKLY,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ContactsSyncWorker>(7, TimeUnit.DAYS).build(),
        )
    }

    fun cancelWeekly() {
        work.cancelUniqueWork(WEEKLY)
    }

    fun runNow() {
        work.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<ContactsSyncWorker>().build())
    }

    private companion object {
        const val WEEKLY = "contacts-sync-weekly"
        const val NOW = "contacts-sync-now"
    }
}
