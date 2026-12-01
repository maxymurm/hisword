package com.adventdigital.hisword.data.sync

import io.github.aakira.napier.Napier
import kotlinx.cinterop.ExperimentalForeignApi
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSinceNow

private const val IOS_SYNC_TASK_ID = "com.adventdigital.hisword.sync.refresh"

/**
 * iOS BackgroundSyncScheduler backed by BGTaskScheduler.
 *
 * Requires Info.plist to include:
 *   BGTaskSchedulerPermittedIdentifiers = ["com.adventdigital.hisword.sync.refresh"]
 */
actual class BackgroundSyncScheduler {

    @OptIn(ExperimentalForeignApi::class)
    actual fun schedulePeriodicSync() {
        val request = BGAppRefreshTaskRequest(identifier = IOS_SYNC_TASK_ID).apply {
            earliestBeginDate = NSDate.dateWithTimeIntervalSinceNow(15.0 * 60.0)
        }
        val submitted = BGTaskScheduler.sharedScheduler.submitTaskRequest(request, error = null)
        if (submitted) {
            Napier.i("BackgroundSync: iOS BGAppRefreshTask scheduled ($IOS_SYNC_TASK_ID)", tag = "Sync")
        } else {
            Napier.w("BackgroundSync: iOS BGAppRefreshTask submit failed (check Info.plist)", tag = "Sync")
        }
    }

    actual fun cancelAll() {
        BGTaskScheduler.sharedScheduler.cancelTaskRequestWithIdentifier(IOS_SYNC_TASK_ID)
        Napier.d("BackgroundSync: iOS BGAppRefreshTask cancelled", tag = "Sync")
    }
}
