package com.dlocker.app.updater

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
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Scheduled Daily GitHub Update Checker (12:00 AM Local Time):
 * - Uses `enqueueUniquePeriodicWork` with a 24-hour interval and `initialDelay` aligned to
 *   the next local 12:00 AM midnight.
 * - Requires `NetworkType.CONNECTED`, survives reboots, and respects Doze windows.
 * - Toggling OFF in Settings -> App Updates cancels this unique work immediately.
 */
class DailyUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DLockerApplication).container
        val prefs = container.preferencesRepository.preferencesFlow.first()
        if (!prefs.autoUpdateDailyEnabled) {
            return Result.success()
        }
        container.githubUpdateChecker.checkForUpdates(notifyIfAvailable = true)
        return Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "dlocker_daily_midnight_github_update"

        /**
         * Computes milliseconds from [nowMillis] until the next local 12:00:00.000 AM.
         */
        fun computeDelayUntilNextMidnightMs(nowMillis: Long = System.currentTimeMillis()): Long {
            val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val nextMidnight = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        }

        fun scheduleDailyMidnightCheck(context: Context) {
            val delayMs = computeDelayUntilNextMidnightMs()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<DailyUpdateWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancelDailyCheck(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
