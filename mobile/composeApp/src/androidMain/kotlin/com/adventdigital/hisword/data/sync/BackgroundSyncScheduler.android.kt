package com.adventdigital.hisword.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.aakira.napier.Napier
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

private const val SYNC_WORK_NAME = "hisword_periodic_sync"

/**
 * WorkManager worker that runs an authenticated full sync in the background.
 */
class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams), KoinComponent {

    private val syncManager: SyncManager by inject()

    override suspend fun doWork(): Result {
        return try {
            Napier.d("BackgroundSync: SyncWorker starting fullSync", tag = "Sync")
            syncManager.fullSync()
            Napier.d("BackgroundSync: SyncWorker completed", tag = "Sync")
            Result.success()
        } catch (e: Exception) {
            Napier.e("BackgroundSync: SyncWorker failed — will retry", e, tag = "Sync")
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

/**
 * Android BackgroundSyncScheduler backed by WorkManager.
 */
actual class BackgroundSyncScheduler(
    private val context: Context,
) {
    actual fun schedulePeriodicSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest,
        )
        Napier.i("BackgroundSync: WorkManager periodic sync scheduled (15m)", tag = "Sync")
    }

    actual fun cancelAll() {
        WorkManager.getInstance(context).cancelUniqueWork(SYNC_WORK_NAME)
        Napier.d("BackgroundSync: WorkManager periodic sync cancelled", tag = "Sync")
    }
}
