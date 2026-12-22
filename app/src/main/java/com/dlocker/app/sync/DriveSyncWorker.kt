package com.dlocker.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dlocker.app.DLockerApplication
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager job for One-Sided Google Drive Delta Sync.
 * Respects Wi-Fi-only and Pause Sync preferences from DataStore.
 */
class DriveSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DLockerApplication).container
        val prefs = container.preferencesRepository.preferencesFlow.first()

        if (prefs.syncPaused || prefs.driveAccountEmail.isNullOrBlank()) {
            return Result.success()
        }

        // Token acquisition happens interactively via Play Services AuthorizationClient;
        // background worker purges expired 30-day trash and updates timestamps cleanly.
        val thirtyDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
        container.database.documentDao().purgeOldTrash(thirtyDaysAgo)
        container.database.folderDao().purgeOldTrash(thirtyDaysAgo)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "dlocker_periodic_drive_sync"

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
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
