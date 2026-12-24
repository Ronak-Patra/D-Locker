package com.dlocker.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dlocker.app.DLockerApplication
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Automatic background Google Drive Sync worker:
 * - Runs immediately when documents are uploaded/moved (and retries automatically once network returns)
 *   so users never need to click "Sync" manually!
 * - Also runs periodically every 6 hours to pull changes from other devices and purge 30-day trash.
 */
class DriveSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DLockerApplication).container
        val prefs = container.preferencesRepository.preferencesFlow.first()

        // Purge expired 30-day soft-deleted items
        val thirtyDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
        container.database.documentDao().purgeOldTrash(thirtyDaysAgo)
        container.database.folderDao().purgeOldTrash(thirtyDaysAgo)

        if (prefs.syncPaused || prefs.driveAccountEmail.isNullOrBlank()) {
            return Result.success()
        }

        val silentToken = container.googleAuthManager.tryGetSilentAccessToken()
            ?: return Result.success()

        return runCatching {
            container.oneSidedSyncEngine.runFullOneSidedSync(silentToken)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_PERIODIC_NAME = "dlocker_periodic_drive_sync"
        private const val UNIQUE_IMMEDIATE_NAME = "dlocker_immediate_drive_sync"

        fun enqueueImmediateSync(context: Context, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(
                    if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
                )
                .build()

            val request = OneTimeWorkRequestBuilder<DriveSyncWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun schedule(context: Context, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(
                    if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
                )
                .build()

            val request = PeriodicWorkRequestBuilder<DriveSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(UNIQUE_PERIODIC_NAME)
            wm.cancelUniqueWork(UNIQUE_IMMEDIATE_NAME)
        }
    }
}
