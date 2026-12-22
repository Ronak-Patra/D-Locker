package com.dlocker.app.updater

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dlocker.app.DLockerApplication
import com.dlocker.app.R
import java.util.concurrent.TimeUnit

/**
 * Daily background worker checking document expiry dates and firing local renewal alerts
 * at 30 days, 7 days, and 1 day before expiry (and on expiration day).
 */
class ExpiryAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DLockerApplication).container
        val docsWithExpiry = container.database.documentDao().getAllWithExpiry()
        val now = System.currentTimeMillis()
        val dayMs = TimeUnit.DAYS.toMillis(1)

        if (ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        docsWithExpiry.forEach { doc ->
            val expiry = doc.expiryDate ?: return@forEach
            val daysRemaining = ((expiry - now) / dayMs).toInt()
            val alertMessage = when (daysRemaining) {
                30 -> "${doc.fileName} expires in 30 days. Plan renewal."
                7 -> "${doc.fileName} expires in 7 days!"
                1 -> "${doc.fileName} expires tomorrow!"
                0 -> "${doc.fileName} expires today!"
                else -> null
            }

            if (alertMessage != null) {
                val notification = NotificationCompat.Builder(
                    applicationContext,
                    DLockerApplication.CHANNEL_EXPIRY
                )
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("Document Renewal Alert")
                    .setContentText(alertMessage)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .build()

                NotificationManagerCompat.from(applicationContext)
                    .notify((3000 + doc.id).toInt(), notification)
            }
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "dlocker_daily_expiry_alerts"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ExpiryAlertWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
