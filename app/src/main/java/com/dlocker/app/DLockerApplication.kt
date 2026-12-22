package com.dlocker.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.dlocker.app.data.db.DLockerDatabase
import com.dlocker.app.data.prefs.UserPreferencesRepository
import com.dlocker.app.data.repository.VaultRepository
import com.dlocker.app.data.storage.SafStorageManager
import com.dlocker.app.ocr.OcriaNanoEngine
import com.dlocker.app.security.BiometricLockManager
import com.dlocker.app.security.DlocCryptoEngine
import com.dlocker.app.sync.DriveSyncWorker
import com.dlocker.app.sync.GoogleAuthManager
import com.dlocker.app.sync.GoogleDriveApiClient
import com.dlocker.app.sync.OneSidedSyncEngine
import com.dlocker.app.updater.DailyUpdateWorker
import com.dlocker.app.updater.ExpiryAlertWorker
import com.dlocker.app.updater.GitHubUpdateChecker
import com.dlocker.app.viewer.DocumentExportManager
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: DLockerDatabase = DLockerDatabase.getInstance(application)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(application)
    val cryptoEngine: DlocCryptoEngine = DlocCryptoEngine()
    val biometricLockManager: BiometricLockManager = BiometricLockManager(application)
    val safStorageManager: SafStorageManager = SafStorageManager(application, cryptoEngine)
    val ocrEngine: OcriaNanoEngine = OcriaNanoEngine(application)
    val exportManager: DocumentExportManager = DocumentExportManager(application)
    val googleAuthManager: GoogleAuthManager = GoogleAuthManager(application)
    val driveApiClient: GoogleDriveApiClient = GoogleDriveApiClient()
    val oneSidedSyncEngine: OneSidedSyncEngine = OneSidedSyncEngine(
        db = database,
        prefsRepo = preferencesRepository,
        driveClient = driveApiClient,
        safStorage = safStorageManager,
        cryptoEngine = cryptoEngine
    )
    val vaultRepository: VaultRepository = VaultRepository(
        context = application,
        db = database,
        prefsRepo = preferencesRepository,
        safStorage = safStorageManager,
        cryptoEngine = cryptoEngine,
        ocrEngine = ocrEngine
    )
    val githubUpdateChecker: GitHubUpdateChecker = GitHubUpdateChecker(
        context = application,
        prefsRepo = preferencesRepository
    )
}

class DLockerApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        container = AppContainer(this)
        createNotificationChannels()

        appScope.launch {
            DLockerDatabase.seedStarterCategoriesIfEmpty(container.database)
            val prefs = container.preferencesRepository.preferencesFlow.first()
            if (prefs.autoUpdateDailyEnabled) {
                DailyUpdateWorker.scheduleDailyMidnightCheck(applicationContext)
            }
            ExpiryAlertWorker.schedule(applicationContext)
            if (!prefs.syncPaused && !prefs.driveAccountEmail.isNullOrBlank()) {
                DriveSyncWorker.schedule(applicationContext, prefs.wifiOnlySync)
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_UPDATES,
                    "App Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Daily 12:00 AM GitHub update notifications for D Locker" }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_EXPIRY,
                    "Document Expiry Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Renewal reminders 30, 7, and 1 day before document expiry" }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SYNC,
                    "Vault Sync",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Google Drive one-sided encrypted sync status" }
            )
        }
    }

    companion object {
        const val CHANNEL_UPDATES = "dlocker_updates"
        const val CHANNEL_EXPIRY = "dlocker_expiry"
        const val CHANNEL_SYNC = "dlocker_sync"
    }
}
