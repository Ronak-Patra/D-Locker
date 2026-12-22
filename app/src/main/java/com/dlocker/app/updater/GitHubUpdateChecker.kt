package com.dlocker.app.updater

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.dlocker.app.BuildConfig
import com.dlocker.app.DLockerApplication
import com.dlocker.app.R
import com.dlocker.app.data.model.AppUpdateManifest
import com.dlocker.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class UpdateCheckOutcome {
    data class UpdateAvailable(val manifest: AppUpdateManifest) : UpdateCheckOutcome()
    data class UpToDate(val currentVersionName: String) : UpdateCheckOutcome()
    data class Error(val message: String) : UpdateCheckOutcome()
}

/**
 * Fetches `version.json` from `https://github.com/Ronak-Patra/D-Locker`, compares remote
 * `versionCode` against `BuildConfig.VERSION_CODE`, notifies the user, and downloads +
 * launches the native Android APK installer directly from GitHub Releases.
 */
class GitHubUpdateChecker(
    private val context: Context,
    private val prefsRepo: UserPreferencesRepository
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val updateCacheDir: File
        get() = File(context.cacheDir, "apk_updates").apply { mkdirs() }

    suspend fun checkForUpdates(
        manifestUrl: String = BuildConfig.UPDATE_MANIFEST_URL,
        notifyIfAvailable: Boolean = true
    ): UpdateCheckOutcome = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            val request = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    prefsRepo.recordUpdateCheck(now, null)
                    return@withContext UpdateCheckOutcome.Error("GitHub returned HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val manifest = json.decodeFromString<AppUpdateManifest>(body)

                if (manifest.versionCode > BuildConfig.VERSION_CODE) {
                    prefsRepo.recordUpdateCheck(now, manifest)
                    if (notifyIfAvailable) postUpdateNotification(manifest)
                    UpdateCheckOutcome.UpdateAvailable(manifest)
                } else {
                    prefsRepo.recordUpdateCheck(now, null)
                    UpdateCheckOutcome.UpToDate(BuildConfig.VERSION_NAME)
                }
            }
        } catch (e: Exception) {
            UpdateCheckOutcome.Error(e.message ?: "Unable to reach GitHub update server")
        }
    }

    /**
     * Streams the latest release APK from `https://github.com/Ronak-Patra/D-Locker/releases/...`
     * into app cache with live download percentage updates.
     */
    suspend fun downloadUpdateApk(
        apkUrl: String,
        versionName: String,
        onProgress: (percent: Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        require(apkUrl.startsWith("https://github.com/Ronak-Patra/D-Locker/") ||
            apkUrl.startsWith("https://objects.githubusercontent.com/") ||
            apkUrl.startsWith("https://raw.githubusercontent.com/Ronak-Patra/D-Locker/")
        ) {
            "Refusing to download APK from untrusted host: $apkUrl"
        }

        // Clean previous cached update APKs
        updateCacheDir.listFiles()?.forEach { runCatching { it.delete() } }

        val safeVer = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(updateCacheDir, "D-Locker-v$safeVer.apk")

        val request = Request.Builder()
            .url(apkUrl)
            .header("Accept", "application/octet-stream")
            .get()
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("APK download failed: HTTP ${resp.code}")
            }
            val body = resp.body ?: throw IOException("Empty response body from GitHub")
            val totalBytes = body.contentLength()
            var downloaded = 0L
            var lastReportedPct = -1

            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }
            onProgress(100)
        }
        outFile
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun buildInstallApkIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun postUpdateNotification(manifest: AppUpdateManifest) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: if (manifest.apkUrl.isNotBlank()) Intent(Intent.ACTION_VIEW, Uri.parse(manifest.apkUrl)) else null

        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                1001,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = NotificationCompat.Builder(
            context,
            DLockerApplication.CHANNEL_UPDATES
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("D Locker v${manifest.versionName} Available")
            .setContentText(manifest.changelog.ifBlank { "Open D Locker to download & install the update from GitHub." })
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .apply { if (pendingIntent != null) setContentIntent(pendingIntent) }
            .build()

        NotificationManagerCompat.from(context).notify(2001, notification)
    }
}
