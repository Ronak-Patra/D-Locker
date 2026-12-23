package com.dlocker.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dlocker.app.data.model.AppThemeId
import com.dlocker.app.data.model.AppUpdateManifest
import com.dlocker.app.data.model.AutoLockDuration
import com.dlocker.app.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dlockerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dlocker_preferences"
)

data class UserPreferences(
    val themeId: AppThemeId = AppThemeId.CYBER_VAULT_BLUE,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val highContrast: Boolean = false,
    val encryptedBlurFx: Boolean = true,
    val flagSecureEnabled: Boolean = true,
    val biometricEnabled: Boolean = true,
    val pinLoginEnabled: Boolean = true,
    val autoLockDuration: AutoLockDuration = AutoLockDuration.ONE_MINUTE,
    val safTreeUri: String? = null,
    val driveAccountEmail: String? = null,
    val driveRootFolderId: String? = null,
    val driveSavedPageToken: String? = null,
    val lastSyncTimeMillis: Long = 0L,
    val wifiOnlySync: Boolean = false,
    val syncPaused: Boolean = false,
    val autoNamingEnabled: Boolean = true,
    val quickViewEnabled: Boolean = true,
    val showHomeSyncBanner: Boolean = true,
    val showHomeOfflineTile: Boolean = true,
    val showHomeFavorites: Boolean = true,
    val showHomeRecentDocs: Boolean = true,
    val autoUpdateDailyEnabled: Boolean = true,
    val lastUpdateCheckMillis: Long = 0L,
    val availableUpdate: AppUpdateManifest? = null,
    val vaultSetupComplete: Boolean = false,
    val wrappedMasterKey: String? = null,
    val passphraseSaltBase64: String? = null,
    val pinHash: String? = null
)

class UserPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val ENCRYPTED_BLUR_FX = booleanPreferencesKey("encrypted_blur_fx")
        val FLAG_SECURE = booleanPreferencesKey("flag_secure")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_LOGIN_ENABLED = booleanPreferencesKey("pin_login_enabled")
        val AUTO_LOCK_DURATION = stringPreferencesKey("auto_lock_duration")
        val SAF_TREE_URI = stringPreferencesKey("saf_tree_uri")
        val DRIVE_ACCOUNT_EMAIL = stringPreferencesKey("drive_account_email")
        val DRIVE_ROOT_FOLDER_ID = stringPreferencesKey("drive_root_folder_id")
        val DRIVE_PAGE_TOKEN = stringPreferencesKey("drive_page_token")
        val LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
        val WIFI_ONLY_SYNC = booleanPreferencesKey("wifi_only_sync")
        val SYNC_PAUSED = booleanPreferencesKey("sync_paused")
        val AUTO_NAMING = booleanPreferencesKey("auto_naming")
        val QUICK_VIEW_ENABLED = booleanPreferencesKey("quick_view_enabled")
        val SHOW_HOME_SYNC_BANNER = booleanPreferencesKey("show_home_sync_banner")
        val SHOW_HOME_OFFLINE_TILE = booleanPreferencesKey("show_home_offline_tile")
        val SHOW_HOME_FAVORITES = booleanPreferencesKey("show_home_favorites")
        val SHOW_HOME_RECENT_DOCS = booleanPreferencesKey("show_home_recent_docs")
        val AUTO_UPDATE_DAILY = booleanPreferencesKey("auto_update_daily")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val AVAILABLE_UPDATE_JSON = stringPreferencesKey("available_update_json")
        val VAULT_SETUP_COMPLETE = booleanPreferencesKey("vault_setup_complete")
        val WRAPPED_MASTER_KEY = stringPreferencesKey("wrapped_master_key")
        val PASSPHRASE_SALT = stringPreferencesKey("passphrase_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dlockerDataStore.data.map { p ->
        val updateObj = p[Keys.AVAILABLE_UPDATE_JSON]?.let { raw ->
            runCatching { json.decodeFromString<AppUpdateManifest>(raw) }.getOrNull()
        }
        UserPreferences(
            themeId = p[Keys.THEME_ID]?.let { runCatching { AppThemeId.valueOf(it) }.getOrNull() }
                ?: AppThemeId.CYBER_VAULT_BLUE,
            themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            highContrast = p[Keys.HIGH_CONTRAST] ?: false,
            encryptedBlurFx = p[Keys.ENCRYPTED_BLUR_FX] ?: true,
            flagSecureEnabled = p[Keys.FLAG_SECURE] ?: true,
            biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: true,
            pinLoginEnabled = p[Keys.PIN_LOGIN_ENABLED] ?: true,
            autoLockDuration = p[Keys.AUTO_LOCK_DURATION]?.let {
                runCatching { AutoLockDuration.valueOf(it) }.getOrNull()
            } ?: AutoLockDuration.ONE_MINUTE,
            safTreeUri = p[Keys.SAF_TREE_URI],
            driveAccountEmail = p[Keys.DRIVE_ACCOUNT_EMAIL],
            driveRootFolderId = p[Keys.DRIVE_ROOT_FOLDER_ID],
            driveSavedPageToken = p[Keys.DRIVE_PAGE_TOKEN],
            lastSyncTimeMillis = p[Keys.LAST_SYNC_TIME] ?: 0L,
            wifiOnlySync = p[Keys.WIFI_ONLY_SYNC] ?: false,
            syncPaused = p[Keys.SYNC_PAUSED] ?: false,
            autoNamingEnabled = p[Keys.AUTO_NAMING] ?: true,
            quickViewEnabled = p[Keys.QUICK_VIEW_ENABLED] ?: true,
            showHomeSyncBanner = p[Keys.SHOW_HOME_SYNC_BANNER] ?: true,
            showHomeOfflineTile = p[Keys.SHOW_HOME_OFFLINE_TILE] ?: true,
            showHomeFavorites = p[Keys.SHOW_HOME_FAVORITES] ?: true,
            showHomeRecentDocs = p[Keys.SHOW_HOME_RECENT_DOCS] ?: true,
            autoUpdateDailyEnabled = p[Keys.AUTO_UPDATE_DAILY] ?: true,
            lastUpdateCheckMillis = p[Keys.LAST_UPDATE_CHECK] ?: 0L,
            availableUpdate = updateObj,
            vaultSetupComplete = p[Keys.VAULT_SETUP_COMPLETE] ?: false,
            wrappedMasterKey = p[Keys.WRAPPED_MASTER_KEY],
            passphraseSaltBase64 = p[Keys.PASSPHRASE_SALT],
            pinHash = p[Keys.PIN_HASH]
        )
    }

    suspend fun setTheme(themeId: AppThemeId) {
        context.dlockerDataStore.edit { it[Keys.THEME_ID] = themeId.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dlockerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setHighContrast(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.HIGH_CONTRAST] = enabled }
    }

    suspend fun setEncryptedBlurFx(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.ENCRYPTED_BLUR_FX] = enabled }
    }

    suspend fun setFlagSecure(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.FLAG_SECURE] = enabled }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setPinLoginEnabled(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.PIN_LOGIN_ENABLED] = enabled }
    }

    suspend fun setAutoLockDuration(duration: AutoLockDuration) {
        context.dlockerDataStore.edit { it[Keys.AUTO_LOCK_DURATION] = duration.name }
    }

    suspend fun setSafTreeUri(uri: String?) {
        context.dlockerDataStore.edit {
            if (uri == null) it.remove(Keys.SAF_TREE_URI) else it[Keys.SAF_TREE_URI] = uri
        }
    }

    suspend fun setDriveAccount(email: String?, rootFolderId: String?) {
        context.dlockerDataStore.edit {
            if (email == null) it.remove(Keys.DRIVE_ACCOUNT_EMAIL) else it[Keys.DRIVE_ACCOUNT_EMAIL] = email
            if (rootFolderId == null) it.remove(Keys.DRIVE_ROOT_FOLDER_ID) else it[Keys.DRIVE_ROOT_FOLDER_ID] = rootFolderId
        }
    }

    suspend fun setDriveRootFolderId(rootFolderId: String) {
        context.dlockerDataStore.edit { it[Keys.DRIVE_ROOT_FOLDER_ID] = rootFolderId }
    }

    suspend fun setDrivePageToken(token: String) {
        context.dlockerDataStore.edit { it[Keys.DRIVE_PAGE_TOKEN] = token }
    }

    suspend fun setLastSyncTime(millis: Long) {
        context.dlockerDataStore.edit { it[Keys.LAST_SYNC_TIME] = millis }
    }

    suspend fun setWifiOnlySync(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.WIFI_ONLY_SYNC] = enabled }
    }

    suspend fun setSyncPaused(paused: Boolean) {
        context.dlockerDataStore.edit { it[Keys.SYNC_PAUSED] = paused }
    }

    suspend fun setAutoNaming(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.AUTO_NAMING] = enabled }
    }

    suspend fun setQuickViewEnabled(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.QUICK_VIEW_ENABLED] = enabled }
    }

    suspend fun updateHomeLayout(
        showSyncBanner: Boolean? = null,
        showOfflineTile: Boolean? = null,
        showFavorites: Boolean? = null,
        showRecentDocs: Boolean? = null
    ) {
        context.dlockerDataStore.edit {
            showSyncBanner?.let { v -> it[Keys.SHOW_HOME_SYNC_BANNER] = v }
            showOfflineTile?.let { v -> it[Keys.SHOW_HOME_OFFLINE_TILE] = v }
            showFavorites?.let { v -> it[Keys.SHOW_HOME_FAVORITES] = v }
            showRecentDocs?.let { v -> it[Keys.SHOW_HOME_RECENT_DOCS] = v }
        }
    }

    suspend fun setAutoUpdateDailyEnabled(enabled: Boolean) {
        context.dlockerDataStore.edit { it[Keys.AUTO_UPDATE_DAILY] = enabled }
    }

    suspend fun recordUpdateCheck(timestampMillis: Long, update: AppUpdateManifest?) {
        context.dlockerDataStore.edit {
            it[Keys.LAST_UPDATE_CHECK] = timestampMillis
            if (update == null) {
                it.remove(Keys.AVAILABLE_UPDATE_JSON)
            } else {
                it[Keys.AVAILABLE_UPDATE_JSON] = json.encodeToString(update)
            }
        }
    }

    suspend fun saveVaultSetup(
        wrappedMasterKey: String,
        saltBase64: String,
        pinHash: String?
    ) {
        context.dlockerDataStore.edit {
            it[Keys.WRAPPED_MASTER_KEY] = wrappedMasterKey
            it[Keys.PASSPHRASE_SALT] = saltBase64
            if (pinHash != null) it[Keys.PIN_HASH] = pinHash
            it[Keys.VAULT_SETUP_COMPLETE] = true
        }
    }

    suspend fun updatePinHash(pinHash: String) {
        context.dlockerDataStore.edit {
            it[Keys.PIN_HASH] = pinHash
            it[Keys.PIN_LOGIN_ENABLED] = true
        }
    }

    suspend fun clearPinHash() {
        context.dlockerDataStore.edit {
            it.remove(Keys.PIN_HASH)
            it[Keys.PIN_LOGIN_ENABLED] = false
        }
    }
}
