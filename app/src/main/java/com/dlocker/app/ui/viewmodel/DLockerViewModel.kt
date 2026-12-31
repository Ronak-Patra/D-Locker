package com.dlocker.app.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dlocker.app.DLockerApplication
import com.dlocker.app.sync.GoogleDriveApiClient
import com.dlocker.app.sync.GoogleDriveAuthOutcome
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderEntity
import com.dlocker.app.data.db.FolderWithCount
import com.dlocker.app.data.db.SyncQueueEntity
import com.dlocker.app.data.db.TagEntity
import com.dlocker.app.data.db.TagWithCount
import com.dlocker.app.data.model.AppThemeId
import com.dlocker.app.data.model.AutoLockDuration
import com.dlocker.app.data.model.ContactsAndNotes
import com.dlocker.app.data.model.DocumentCategoryTemplate
import com.dlocker.app.data.model.DocumentQuickViewCard
import com.dlocker.app.data.model.DocumentStatusBadge
import com.dlocker.app.data.model.QuickMetadataField
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.data.model.ThemeMode
import com.dlocker.app.data.prefs.UserPreferences
import com.dlocker.app.security.BiometricLockManager
import com.dlocker.app.sync.DriveSyncWorker
import com.dlocker.app.viewer.ShareExportOptions
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DLockerViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as DLockerApplication).container
    val repo = container.vaultRepository
    val prefsRepo = container.preferencesRepository
    val cryptoEngine = container.cryptoEngine
    val biometricManager = container.biometricLockManager
    val exportManager = container.exportManager

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val rootFolders: StateFlow<List<FolderWithCount>> = repo.folderDao.observeRootFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFolders: StateFlow<List<FolderEntity>> = repo.folderDao.observeAllActiveFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteDocs: StateFlow<List<DocumentEntity>> = repo.documentDao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentDocs: StateFlow<List<DocumentEntity>> = repo.documentDao.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineDocs: StateFlow<List<DocumentEntity>> = repo.documentDao.observeOfflineAvailable()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineCount: StateFlow<Int> = repo.documentDao.observeOfflineCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val syncQueue: StateFlow<List<SyncQueueEntity>> = repo.syncQueueDao.observeQueue()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conflicts: StateFlow<List<DocumentEntity>> = repo.documentDao.observeConflicts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val largestFiles: StateFlow<List<DocumentEntity>> = repo.documentDao.observeLargestFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashDocs: StateFlow<List<DocumentEntity>> = repo.documentDao.observeTrashDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashFolders: StateFlow<List<FolderEntity>> = repo.folderDao.observeTrashFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTags: StateFlow<List<TagEntity>> = repo.tagDao.observeAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tagsWithCounts: StateFlow<List<TagWithCount>> = repo.tagDao.observeTagsWithCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val driveTotalBytes: StateFlow<Long> = repo.documentDao.observeDriveTotalBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val offlineMirrorBytes: StateFlow<Long> = repo.documentDao.observeOfflineMirrorBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val localOnlyBytes: StateFlow<Long> = repo.documentDao.observeLocalOnlyBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    // Vault Lock & Security State
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _failedPinAttempts = MutableStateFlow(0)
    val failedPinAttempts: StateFlow<Int> = _failedPinAttempts.asStateFlow()

    private val _lockoutUntilMillis = MutableStateFlow(0L)
    val lockoutUntilMillis: StateFlow<Long> = _lockoutUntilMillis.asStateFlow()

    // Search State (uses Room FTS4 + LIKE fallback)
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<DocumentEntity>> = _searchQuery
        .flatMapLatest { q ->
            val trimmed = q.trim()
            if (trimmed.isEmpty()) flowOf(emptyList())
            else repo.documentDao.searchLike(trimmed)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Status Banner / Toast Messaging
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isSigningInGoogle = MutableStateFlow(false)
    val isSigningInGoogle: StateFlow<Boolean> = _isSigningInGoogle.asStateFlow()

    // Live progress for batch OCRia-nano scanning of already-uploaded documents
    private val _batchScanStatus = MutableStateFlow<String?>(null)
    val batchScanStatus: StateFlow<String?> = _batchScanStatus.asStateFlow()

    fun isInbuiltOcriaReady(): Boolean = repo.isInbuiltOcriaReady()

    // Pending incoming Android Share-Sheet URIs ("Save to D Locker")
    private val _incomingSharedUris = MutableStateFlow<List<Uri>>(emptyList())
    val incomingSharedUris: StateFlow<List<Uri>> = _incomingSharedUris.asStateFlow()

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun enqueueIncomingSharedUris(uris: List<Uri>) {
        if (uris.isNotEmpty()) {
            _incomingSharedUris.value = uris
        }
    }

    fun clearIncomingSharedUris() {
        _incomingSharedUris.value = emptyList()
    }

    // =========================================================================
    // Vault Setup & Unlock / Lock Lifecycle
    // =========================================================================

    fun setupNewVault(passphrase: String, pin: String, enableBiometric: Boolean = true) {
        viewModelScope.launch {
            runCatching {
                val salt = cryptoEngine.generateSalt()
                val key = cryptoEngine.deriveMasterKeyFromPassphrase(passphrase.toCharArray(), salt)
                cryptoEngine.activateMasterKey(key)
                val wrapped = cryptoEngine.wrapMasterKeyWithKeystore(key)
                val pinHash = if (pin.length >= 4) biometricManager.hashPin(pin) else null
                prefsRepo.saveVaultSetup(
                    wrappedMasterKey = wrapped,
                    saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                    pinHash = pinHash
                )
                prefsRepo.setBiometricEnabled(enableBiometric)
                key.fill(0)
                _isUnlocked.value = true
                showMessage("Your private vault is ready")
            }.onFailure {
                showMessage("Vault setup error: ${it.message}")
            }
        }
    }

    fun importVaultKeyFromQrPayload(qrPayload: String, pin: String, enableBiometric: Boolean = true) {
        viewModelScope.launch {
            runCatching {
                val key = cryptoEngine.parseQrTransferPayload(qrPayload)
                cryptoEngine.activateMasterKey(key)
                val wrapped = cryptoEngine.wrapMasterKeyWithKeystore(key)
                val pinHash = if (pin.length >= 4) biometricManager.hashPin(pin) else null
                prefsRepo.saveVaultSetup(
                    wrappedMasterKey = wrapped,
                    saltBase64 = Base64.encodeToString(cryptoEngine.generateSalt(), Base64.NO_WRAP),
                    pinHash = pinHash
                )
                prefsRepo.setBiometricEnabled(enableBiometric)
                key.fill(0)
                _isUnlocked.value = true
                showMessage("Master Vault Key imported from QR!")
            }.onFailure {
                showMessage("Invalid Vault Key QR: ${it.message}")
            }
        }
    }

    fun unlockAfterBiometricSuccess() {
        viewModelScope.launch {
            val wrapped = preferences.value.wrappedMasterKey
            if (wrapped.isNullOrBlank()) {
                showMessage("Vault key not initialized.")
                return@launch
            }
            runCatching {
                val rawKey = cryptoEngine.unwrapMasterKeyFromKeystore(wrapped)
                cryptoEngine.activateMasterKey(rawKey)
                rawKey.fill(0)
                _failedPinAttempts.value = 0
                _isUnlocked.value = true
                triggerAutoSyncInBackground()
            }.onFailure {
                showMessage("Keystore unlock failed: ${it.message}")
            }
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < _lockoutUntilMillis.value) {
            val secs = ((_lockoutUntilMillis.value - now) / 1000L).coerceAtLeast(1)
            showMessage("Too many attempts. Try again in ${secs}s.")
            return false
        }
        val storedHash = preferences.value.pinHash
        return if (biometricManager.verifyPin(pin, storedHash)) {
            unlockAfterBiometricSuccess()
            true
        } else {
            val next = _failedPinAttempts.value + 1
            _failedPinAttempts.value = next
            if (next >= BiometricLockManager.MAX_FAILED_ATTEMPTS) {
                _lockoutUntilMillis.value = now + BiometricLockManager.LOCKOUT_DURATION_MS
                _failedPinAttempts.value = 0
                showMessage("Locked for 30s after 5 failed PIN attempts.")
            } else {
                showMessage("Incorrect PIN ($next/${BiometricLockManager.MAX_FAILED_ATTEMPTS})")
            }
            false
        }
    }

    fun unlockWithMasterPassphrase(passphrase: String) {
        viewModelScope.launch {
            val saltB64 = preferences.value.passphraseSaltBase64
            val wrapped = preferences.value.wrappedMasterKey
            if (saltB64.isNullOrBlank() || wrapped.isNullOrBlank()) {
                showMessage("Vault passphrase not initialized.")
                return@launch
            }
            runCatching {
                val salt = Base64.decode(saltB64, Base64.NO_WRAP)
                val derived = cryptoEngine.deriveMasterKeyFromPassphrase(passphrase.toCharArray(), salt)
                val expected = cryptoEngine.unwrapMasterKeyFromKeystore(wrapped)
                val matches = derived.contentEquals(expected)
                expected.fill(0)
                if (matches) {
                    cryptoEngine.activateMasterKey(derived)
                    derived.fill(0)
                    _failedPinAttempts.value = 0
                    _isUnlocked.value = true
                    triggerAutoSyncInBackground()
                } else {
                    derived.fill(0)
                    showMessage("Incorrect Master Passphrase.")
                }
            }.onFailure {
                showMessage("Passphrase unlock failed: ${it.message}")
            }
        }
    }

    fun addOrUpdatePin(newPin: String) {
        if (newPin.length < 4) {
            showMessage("PIN must be 4–8 digits.")
            return
        }
        viewModelScope.launch {
            prefsRepo.updatePinHash(biometricManager.hashPin(newPin))
            showMessage("Vault PIN saved and enabled")
        }
    }

    fun removePin() {
        viewModelScope.launch {
            prefsRepo.clearPinHash()
            showMessage("Vault PIN removed (use Biometrics or Master Passphrase to unlock)")
        }
    }

    fun setPinLoginEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && preferences.value.pinHash.isNullOrBlank()) {
                showMessage("Add a 4–8 digit PIN first to turn ON PIN Login")
                return@launch
            }
            prefsRepo.setPinLoginEnabled(enabled)
            showMessage(if (enabled) "PIN Login turned ON" else "PIN Login turned OFF")
        }
    }

    fun removeBiometricLogin() {
        viewModelScope.launch {
            prefsRepo.setBiometricEnabled(false)
            showMessage("Biometric Login removed from D Locker")
        }
    }

    /**
     * Ensures the in-memory Master Vault Key is active before any encrypt/decrypt operation
     * while the user is unlocked (recovers cleanly if returning from Camera / ML Kit Scanner
     * or after an OS background memory trim).
     */
    fun ensureMasterKeyLoadedIfUnlocked(): Boolean {
        if (cryptoEngine.isUnlocked()) return true
        val wrapped = preferences.value.wrappedMasterKey
        if (wrapped.isNullOrBlank()) return false
        return runCatching {
            val rawKey = cryptoEngine.unwrapMasterKeyFromKeystore(wrapped)
            cryptoEngine.activateMasterKey(rawKey)
            rawKey.fill(0)
            true
        }.getOrDefault(false)
    }

    private suspend fun ensureMasterKeyReadyForOperation(): Boolean {
        if (ensureMasterKeyLoadedIfUnlocked()) return true
        val wrapped = prefsRepo.preferencesFlow.first().wrappedMasterKey
        if (wrapped.isNullOrBlank()) return false
        return runCatching {
            val rawKey = cryptoEngine.unwrapMasterKeyFromKeystore(wrapped)
            cryptoEngine.activateMasterKey(rawKey)
            rawKey.fill(0)
            true
        }.getOrDefault(false)
    }

    fun lockVault() {
        cryptoEngine.lockInMemoryKey()
        exportManager.clearEphemeralShareCache()
        runCatching {
            java.io.File(getApplication<Application>().cacheDir, "camera_captures").deleteRecursively()
        }
        _isUnlocked.value = false
    }

    // =========================================================================
    // Folder & Document Operations
    // =========================================================================

    fun observeFolder(folderId: Long) = repo.folderDao.observeFolder(folderId)
    fun observeChildFolders(parentId: Long) = repo.folderDao.observeChildFolders(parentId)
    fun observeFolderDocuments(folderId: Long) = repo.documentDao.observeByFolderOrLinkedTag(folderId)
    fun observeDocument(docId: Long) = repo.documentDao.observeById(docId)
    fun observeDocumentTags(docId: Long) = repo.tagDao.observeTagsForDocument(docId)
    fun observeDocumentVersions(docId: Long) = repo.versionDao.observeVersions(docId)

    fun createFolder(
        name: String,
        parentId: Long?,
        storageMode: StorageMode,
        localEncryptionEnabled: Boolean,
        iconName: String,
        accentColorHex: String,
        template: DocumentCategoryTemplate,
        isQuickShow: Boolean
    ) {
        viewModelScope.launch {
            repo.createFolder(
                name, parentId, storageMode, localEncryptionEnabled,
                iconName, accentColorHex, template, isQuickShow
            )
            showMessage("Created folder \"$name\"")
            triggerAutoSyncInBackground()
        }
    }

    fun updateFolderAppearance(folderId: Long, newName: String, iconName: String, accentColorHex: String) {
        viewModelScope.launch {
            repo.updateFolderAppearance(folderId, newName, iconName, accentColorHex)
            showMessage("Updated folder \"$newName\"")
            triggerAutoSyncInBackground()
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            repo.deleteFolder(folderId)
            showMessage("Folder moved to Trash")
            triggerAutoSyncInBackground()
        }
    }

    fun restoreFolder(folderId: Long) {
        viewModelScope.launch {
            repo.restoreFolder(folderId)
            showMessage("Folder restored from Trash")
            triggerAutoSyncInBackground()
        }
    }

    fun permanentlyDeleteFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repo.permanentlyDeleteFolder(folder)
            showMessage("Permanently deleted folder \"${folder.name}\"")
            triggerAutoSyncInBackground()
        }
    }

    fun createTagWithFolder(
        name: String,
        iconName: String = "label",
        colorHex: String = "#00E5FF",
        storageMode: StorageMode = StorageMode.SERVER_ONLY
    ) {
        viewModelScope.launch {
            runCatching {
                repo.createTagWithIndividualFolder(name, iconName, colorHex, storageMode)
                showMessage("Created Tag #$name with its own folder")
                triggerAutoSyncInBackground()
            }.onFailure {
                showMessage("Could not create tag: ${it.message}")
            }
        }
    }

    fun updateTag(tagId: Long, newName: String, iconName: String, colorHex: String) {
        viewModelScope.launch {
            repo.updateTagAndFolder(tagId, newName, iconName, colorHex)
            showMessage("Updated Tag #$newName")
            triggerAutoSyncInBackground()
        }
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            repo.deleteTagAndFolder(tagId)
            showMessage("Tag removed")
            triggerAutoSyncInBackground()
        }
    }

    suspend fun getDocumentTagIds(docId: Long): Set<Long> = repo.getDocumentTagIds(docId)

    fun setDocumentTags(docId: Long, tagIds: Set<Long>) {
        viewModelScope.launch {
            repo.setDocumentTags(docId, tagIds)
            showMessage("Updated document tags (${tagIds.size})")
        }
    }

    fun reorderRootFolder(folderId: Long, moveUp: Boolean) {
        viewModelScope.launch {
            repo.reorderRootFolder(folderId, moveUp)
        }
    }

    fun moveDocumentToFolder(docId: Long, targetFolderId: Long, targetFolderName: String) {
        viewModelScope.launch {
            runCatching {
                val moved = repo.moveDocumentToFolder(docId, targetFolderId)
                if (moved) {
                    showMessage("Moved to \"$targetFolderName\"")
                    triggerAutoSyncInBackground()
                }
            }.onFailure {
                showMessage("Move failed: ${it.message}")
            }
        }
    }

    /**
     * Fetches encrypted document bytes directly from Google Drive in-memory so Cloud-Only
     * files are 100% readable, shareable, printable, and scannable whenever internet is available
     * (without needing a permanent local copy; enabling Offline Available keeps a local copy so
     * files remain readable WITHOUT internet).
     */
    private suspend fun fetchDriveBytesForDocument(driveFileId: String): ByteArray {
        val token = container.googleAuthManager.getCachedAccessToken()
            ?: container.googleAuthManager.tryGetSilentAccessToken()
            ?: throw IllegalStateException("Internet or Google Sign-In required for cloud-only files")
        return container.driveApiClient.downloadFileBytes(token, driveFileId)
    }

    fun toggleDocumentOfflineAvailable(docId: Long, enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                ensureMasterKeyReadyForOperation()
                val msg = repo.setDocumentOfflineAvailable(
                    docId = docId,
                    enabled = enabled,
                    driveDownloadBytes = { driveId -> fetchDriveBytesForDocument(driveId) }
                )
                showMessage(msg)
            }.onFailure {
                showMessage("Offline toggle failed: ${it.message}")
            }
        }
    }

    fun updateHomeLayout(
        showSyncBanner: Boolean? = null,
        showOfflineTile: Boolean? = null,
        showFavorites: Boolean? = null,
        showRecentDocs: Boolean? = null
    ) {
        viewModelScope.launch {
            prefsRepo.updateHomeLayout(showSyncBanner, showOfflineTile, showFavorites, showRecentDocs)
        }
    }

    fun importUriToFolder(
        folderId: Long,
        uri: Uri,
        slotName: String? = null,
        displayName: String? = null,
        quickViewCard: DocumentQuickViewCard? = null,
        tagIds: Set<Long> = emptySet()
    ) {
        viewModelScope.launch {
            runCatching {
                ensureMasterKeyReadyForOperation()
                val doc = repo.importDocumentFromUri(
                    folderId = folderId,
                    sourceUri = uri,
                    slotName = slotName,
                    displayName = displayName,
                    quickViewCard = quickViewCard,
                    tagIds = tagIds
                )
                val shownName = doc.effectiveDisplayName
                val qvNote = if (quickViewCard != null) " + Quick View Card" else ""
                showMessage("Saved \"$shownName\"$qvNote")
                triggerAutoSyncInBackground()
            }.onFailure {
                showMessage("Import failed: ${it.message}")
            }
        }
    }

    fun updateDocumentDisplayName(
        docId: Long,
        newDisplayName: String?,
        syncQuickViewTitle: Boolean = true
    ) {
        viewModelScope.launch {
            repo.updateDocumentDisplayName(docId, newDisplayName, syncQuickViewTitle)
            showMessage(
                if (newDisplayName.isNullOrBlank()) "Reset to original filename"
                else "Display name set to \"${newDisplayName.trim()}\""
            )
        }
    }

    suspend fun previewScanUriForQuickView(uri: Uri): Result<Triple<String, Long, DocumentQuickViewCard>> {
        return runCatching { repo.previewScanUriForQuickView(uri) }
    }

    suspend fun scanExistingDocumentForQuickView(docId: Long): Result<DocumentQuickViewCard> {
        return runCatching {
            ensureMasterKeyReadyForOperation()
            repo.scanExistingDocumentForQuickView(
                docId = docId,
                fetchFromDriveBytes = ::fetchDriveBytesForDocument
            )
        }
    }

    fun saveDocumentQuickView(docId: Long, card: DocumentQuickViewCard) {
        viewModelScope.launch {
            repo.saveDocumentQuickView(docId, card)
            showMessage("Quick View Card saved")
        }
    }

    fun deleteDocumentQuickView(docId: Long) {
        viewModelScope.launch {
            repo.saveDocumentQuickView(docId, null)
            showMessage("Quick View Card deleted (document kept safely)")
        }
    }

    fun scanSingleDocumentWithOcria(docId: Long) {
        viewModelScope.launch {
            _batchScanStatus.value = "Scanning document with inbuilt OCRia-nano..."
            try {
                ensureMasterKeyReadyForOperation()
                repo.scanExistingDocumentForQuickView(
                    docId = docId,
                    fetchFromDriveBytes = ::fetchDriveBytesForDocument
                )
                showMessage("OCRia-nano scan complete — Quick View Card updated!")
            } catch (e: Exception) {
                showMessage("OCRia-nano scan failed: ${e.message}")
            } finally {
                _batchScanStatus.value = null
            }
        }
    }

    fun scanAllUploadedDocumentsWithOcria(
        folderId: Long? = null,
        onlyMissingQuickView: Boolean = false
    ) {
        viewModelScope.launch {
            if (_batchScanStatus.value != null) return@launch
            _batchScanStatus.value = "Starting inbuilt OCRia-nano scan..."
            try {
                ensureMasterKeyReadyForOperation()
                val (scanned, skipped) = repo.batchScanDocumentsWithOcria(
                    folderId = folderId,
                    onlyMissingQuickView = onlyMissingQuickView,
                    fetchFromDriveBytes = ::fetchDriveBytesForDocument
                ) { current, total, fileName ->
                    _batchScanStatus.value = "OCRia-nano scanning $current/$total: $fileName"
                }
                showMessage(
                    if (scanned == 0 && skipped == 0) {
                        "No matching uploaded documents to scan."
                    } else {
                        "OCRia-nano updated $scanned document Quick View Card(s)" +
                            if (skipped > 0) " ($skipped cloud-only/skipped)" else ""
                    }
                )
            } catch (e: Exception) {
                showMessage("Batch scan failed: ${e.message}")
            } finally {
                _batchScanStatus.value = null
            }
        }
    }

    fun parseQuickView(json: String?): DocumentQuickViewCard? = repo.parseQuickViewCard(json)

    fun importScannedPdfToFolder(folderId: Long, pdfUri: Uri, label: String = "Scan") {
        val fileName = "${label}_${System.currentTimeMillis()}.pdf"
        viewModelScope.launch {
            runCatching {
                ensureMasterKeyReadyForOperation()
                repo.importDocumentFromUri(folderId, pdfUri, customFileName = fileName)
                showMessage("Scanned & saved $fileName")
                triggerAutoSyncInBackground()
            }.onFailure {
                showMessage("Scan save failed: ${it.message}")
            }
        }
    }

    fun saveA4IdCardPdf(folderId: Long, frontUri: Uri, backUri: Uri, title: String) {
        viewModelScope.launch {
            runCatching {
                ensureMasterKeyReadyForOperation()
                val resolver = getApplication<Application>().contentResolver
                val frontBytes = resolver.openInputStream(frontUri)?.use { it.readBytes() }
                    ?: error("Cannot read front ID image")
                val backBytes = resolver.openInputStream(backUri)?.use { it.readBytes() }
                    ?: error("Cannot read back ID image")
                val a4Bytes = exportManager.composeIdCardA4Pdf(frontBytes, backBytes, title)
                val folder = repo.folderDao.getFolderById(folderId) ?: error("Folder missing")
                val safeTitle = title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "ID_Card" }
                repo.importRawDocumentBytes(
                    folder = folder,
                    originalFileName = "${safeTitle}_A4.pdf",
                    mimeType = "application/pdf",
                    plaintextBytes = a4Bytes
                )
                showMessage("Created A4 ID Card PDF (${safeTitle}_A4.pdf)")
                triggerAutoSyncInBackground()
            }.onFailure {
                showMessage("A4 ID Card failed: ${it.message}")
            }
        }
    }

    fun toggleFolderOffline(folderId: Long, enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                ensureMasterKeyReadyForOperation()
                repo.setFolderOfflineMode(
                    folderId = folderId,
                    offlineEnabled = enabled,
                    driveDownloadBytes = { driveId -> fetchDriveBytesForDocument(driveId) }
                )
                showMessage(
                    if (enabled) "Folder Offline Access enabled (readable without internet)"
                    else "Local offline copies removed (still readable online from Drive)"
                )
            }.onFailure {
                showMessage("Folder offline toggle failed: ${it.message}")
            }
        }
    }

    fun toggleLocalOnlyEncryption(folderId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repo.setLocalOnlyFolderEncryption(folderId, enabled)
            showMessage(
                if (enabled) "Local folder protection turned ON"
                else "Local folder switched to standard files"
            )
        }
    }

    fun saveFolderMetadata(
        folderId: Long,
        fields: List<QuickMetadataField>,
        contactsAndNotes: ContactsAndNotes
    ) {
        viewModelScope.launch {
            repo.updateFolderMetadata(folderId, fields, contactsAndNotes)
            showMessage("Folder metadata saved")
        }
    }

    fun toggleFavorite(docId: Long) {
        viewModelScope.launch { repo.toggleFavorite(docId) }
    }

    fun updateDocumentMeta(
        docId: Long,
        newName: String?,
        expiryMillis: Long?,
        badge: DocumentStatusBadge?
    ) {
        viewModelScope.launch {
            repo.updateDocumentDetails(docId, newName, expiryMillis, badge)
            showMessage("Document details updated")
        }
    }

    fun attachTag(docId: Long, tagName: String) {
        viewModelScope.launch {
            repo.attachTag(docId, tagName)
            showMessage("Added tag #$tagName")
        }
    }

    fun replaceDocument(docId: Long, newUri: Uri) {
        viewModelScope.launch {
            runCatching {
                ensureMasterKeyReadyForOperation()
                repo.replaceDocumentWithVersionHistory(docId, newUri)
                showMessage("Document renewed — previous version archived in .archive/")
                triggerAutoSyncInBackground()
            }.onFailure {
                showMessage("Replace failed: ${it.message}")
            }
        }
    }

    fun softDeleteDocument(docId: Long) {
        viewModelScope.launch {
            repo.softDeleteDocument(docId)
            showMessage("Moved to 30-day Trash Bin")
            triggerAutoSyncInBackground()
        }
    }

    fun restoreDocument(docId: Long) {
        viewModelScope.launch {
            repo.restoreDocument(docId)
            showMessage("Document restored from Trash")
            triggerAutoSyncInBackground()
        }
    }

    fun permanentlyDeleteDocument(doc: DocumentEntity) {
        viewModelScope.launch {
            repo.permanentlyDeleteDocument(doc)
            showMessage("Permanently deleted ${doc.fileName}")
            triggerAutoSyncInBackground()
        }
    }

    suspend fun loadDecryptedDocumentBytes(doc: DocumentEntity): Result<ByteArray> {
        return runCatching {
            ensureMasterKeyReadyForOperation()
            repo.loadDocumentBytesInMemory(
                doc = doc,
                fetchFromDriveBytes = ::fetchDriveBytesForDocument
            )
        }
    }

    suspend fun prepareShareIntent(
        doc: DocumentEntity,
        options: ShareExportOptions
    ): Result<Intent> {
        return runCatching {
            ensureMasterKeyReadyForOperation()
            val decrypted = repo.loadDocumentBytesInMemory(
                doc = doc,
                fetchFromDriveBytes = ::fetchDriveBytesForDocument
            )
            exportManager.buildShareIntent(
                originalFileName = doc.fileName,
                mimeType = doc.mimeType,
                decryptedBytes = decrypted,
                options = options
            )
        }
    }

    // =========================================================================
    // Native Google Sign-In, Single `D-Locker` Drive Folder & Sync
    // =========================================================================

    /**
     * Initiates real native Google Sign-In + Google Drive OAuth2 authorization.
     * If Play Services requires interactive account selection/consent, invokes [onNeedsConsent].
     * Once authorized, resolves the SINGLE canonical `D-Locker` folder on Google Drive
     * and runs a full one-sided encrypted `.dloc` sync automatically.
     */
    fun getRuntimeOAuthSignatureInfo(): Pair<String, String> =
        container.googleAuthManager.getRuntimeAppSignatureInfo()

    /**
     * Automatically syncs all newly uploaded/moved files & folders to Google Drive in the background
     * without requiring the user to tap Sync! Also schedules an immediate network-constrained
     * WorkManager job so offline uploads sync automatically the moment connectivity returns.
     */
    fun triggerAutoSyncInBackground() {
        viewModelScope.launch {
            val prefs = preferences.value
            if (prefs.syncPaused || prefs.driveAccountEmail.isNullOrBlank()) return@launch

            // Always schedule an offline-resilient WorkManager backup job
            DriveSyncWorker.enqueueImmediateSync(getApplication(), prefs.wifiOnlySync)

            if (_isSyncing.value) return@launch
            val token = container.googleAuthManager.tryGetSilentAccessToken() ?: return@launch
            _isSyncing.value = true
            try {
                val summary = container.oneSidedSyncEngine.runFullOneSidedSync(token)
                if (summary.errorMessage == null && (summary.uploadedCount > 0 || summary.deletedCount > 0 || summary.pulledChangesCount > 0)) {
                    val parts = buildList {
                        if (summary.uploadedCount > 0) add("${summary.uploadedCount} synced")
                        if (summary.deletedCount > 0) add("${summary.deletedCount} deleted in Drive")
                    }
                    if (parts.isNotEmpty()) {
                        showMessage("Auto-synced: ${parts.joinToString(", ")}")
                    }
                }
            } catch (_: Exception) {
                // WorkManager immediate job will automatically retry once network/token settles
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun initiateGoogleSignInAndSync(
        activity: Activity,
        onNeedsConsent: (IntentSenderRequest) -> Unit
    ) {
        viewModelScope.launch {
            if (_isSigningInGoogle.value || _isSyncing.value) return@launch
            _isSigningInGoogle.value = true
            try {
                when (val outcome = container.googleAuthManager.requestDriveAuthorization(activity)) {
                    is GoogleDriveAuthOutcome.Authorized -> {
                        completeGoogleAuthorizationAndSync(
                            accessToken = outcome.accessToken,
                            accountEmail = outcome.accountEmail
                        )
                    }
                    is GoogleDriveAuthOutcome.NeedsConsent -> {
                        _isSigningInGoogle.value = false
                        onNeedsConsent(outcome.intentSenderRequest)
                    }
                    is GoogleDriveAuthOutcome.Error -> {
                        showMessage(outcome.message)
                    }
                }
            } finally {
                _isSigningInGoogle.value = false
            }
        }
    }

    /**
     * Called by MainActivity when the native Google Sign-In / Drive consent Activity returns.
     */
    fun handleGoogleAuthResult(activity: Activity, resultCode: Int, data: Intent?) {
        viewModelScope.launch {
            _isSigningInGoogle.value = true
            try {
                when (val outcome = container.googleAuthManager.handleAuthorizationActivityResult(activity, resultCode, data)) {
                    is GoogleDriveAuthOutcome.Authorized -> {
                        completeGoogleAuthorizationAndSync(
                            accessToken = outcome.accessToken,
                            accountEmail = outcome.accountEmail
                        )
                    }
                    is GoogleDriveAuthOutcome.Error -> showMessage(outcome.message)
                    is GoogleDriveAuthOutcome.NeedsConsent -> showMessage("Additional Google consent required.")
                }
            } finally {
                _isSigningInGoogle.value = false
            }
        }
    }

    private suspend fun completeGoogleAuthorizationAndSync(
        accessToken: String,
        accountEmail: String?
    ) {
        _isSyncing.value = true
        try {
            val resolvedEmail = accountEmail
                ?: container.driveApiClient.fetchSignedInUserEmail(accessToken)
                ?: preferences.value.driveAccountEmail
                ?: "Google Drive Account"

            // Strictly find or create ONE canonical `D-Locker` folder across all devices
            val canonicalFolder = container.driveApiClient.findOrCreateCanonicalDLockerFolder(accessToken)
            prefsRepo.setDriveAccount(resolvedEmail, canonicalFolder.id)
            DriveSyncWorker.schedule(getApplication(), preferences.value.wifiOnlySync)

            val summary = container.oneSidedSyncEngine.runFullOneSidedSync(accessToken)
            showMessage(
                summary.errorMessage
                    ?: "Connected ($resolvedEmail) -> My Drive/${GoogleDriveApiClient.ROOT_FOLDER_NAME} • ${summary.uploadedCount} uploaded, ${summary.pulledChangesCount} synced"
            )
        } catch (e: Exception) {
            showMessage("Google Drive sync error: ${e.message}")
        } finally {
            _isSyncing.value = false
        }
    }

    fun signOutGoogleAccount() {
        viewModelScope.launch {
            container.googleAuthManager.signOut()
            prefsRepo.setDriveAccount(null, null)
            DriveSyncWorker.cancel(getApplication())
            showMessage("Signed out of Google Drive")
        }
    }

    fun cancelSyncQueueItem(queueId: Long) {
        viewModelScope.launch {
            repo.syncQueueDao.deleteById(queueId)
            showMessage("Removed item from Pending Sync Queue")
        }
    }

    fun resolveConflictKeepLocal(docId: Long) {
        viewModelScope.launch {
            repo.resolveConflictKeepLocal(docId)
            showMessage("Queued local version for upload")
        }
    }

    fun resolveConflictKeepServer(docId: Long) {
        viewModelScope.launch {
            repo.resolveConflictKeepServer(docId)
            showMessage("Kept server master version")
        }
    }

    fun resolveConflictKeepBoth(docId: Long) {
        viewModelScope.launch {
            repo.resolveConflictKeepBoth(docId)
            showMessage("Kept both versions")
        }
    }

    fun setTheme(themeId: AppThemeId) = viewModelScope.launch { prefsRepo.setTheme(themeId) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setHighContrast(v: Boolean) = viewModelScope.launch { prefsRepo.setHighContrast(v) }
    fun setEncryptedBlurFx(v: Boolean) = viewModelScope.launch { prefsRepo.setEncryptedBlurFx(v) }
    fun setFlagSecure(v: Boolean) = viewModelScope.launch { prefsRepo.setFlagSecure(v) }
    fun setBiometricEnabled(v: Boolean) = viewModelScope.launch { prefsRepo.setBiometricEnabled(v) }
    fun setAutoLockDuration(d: AutoLockDuration) = viewModelScope.launch { prefsRepo.setAutoLockDuration(d) }
    fun setAutoNaming(v: Boolean) = viewModelScope.launch { prefsRepo.setAutoNaming(v) }
    fun setQuickViewEnabled(v: Boolean) = viewModelScope.launch {
        prefsRepo.setQuickViewEnabled(v)
        showMessage(
            if (v) "Document Quick View Cards enabled"
            else "Document Quick View Cards turned OFF (tapping opens full document directly)"
        )
    }
    fun setSafTreeUri(uri: String?) = viewModelScope.launch {
        prefsRepo.setSafTreeUri(uri)
        showMessage(if (uri != null) "Local SAF vault folder linked" else "SAF folder cleared")
    }

    fun setWifiOnlySync(v: Boolean) = viewModelScope.launch {
        prefsRepo.setWifiOnlySync(v)
        if (!preferences.value.syncPaused && !preferences.value.driveAccountEmail.isNullOrBlank()) {
            DriveSyncWorker.schedule(getApplication(), v)
        }
    }

    fun setSyncPaused(paused: Boolean) = viewModelScope.launch {
        prefsRepo.setSyncPaused(paused)
        if (paused) DriveSyncWorker.cancel(getApplication())
        else DriveSyncWorker.schedule(getApplication(), preferences.value.wifiOnlySync)
    }
}
