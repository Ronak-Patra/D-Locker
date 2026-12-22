package com.dlocker.app.sync

import android.os.Build
import com.dlocker.app.data.db.DLockerDatabase
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.data.model.SyncState
import com.dlocker.app.data.prefs.UserPreferencesRepository
import com.dlocker.app.data.storage.SafStorageManager
import com.dlocker.app.security.DlocCryptoEngine
import com.dlocker.app.security.EncryptionPolicy
import kotlinx.coroutines.flow.first
import java.io.ByteArrayInputStream

data class SyncSummary(
    val uploadedCount: Int = 0,
    val pulledChangesCount: Int = 0,
    val conflictsDetected: Int = 0,
    val canonicalFolderId: String? = null,
    val errorMessage: String? = null
)

/**
 * Server-Master One-Sided Sync Engine strictly using ONE canonical `D-Locker` folder on Google Drive:
 *
 * 1. Resolves the single canonical `D-Locker` folder via [GoogleDriveApiClient.findOrCreateCanonicalDLockerFolder].
 *    No matter how many devices or users sign into the same Google account, ONLY that ONE
 *    `D-Locker` folder is ever created or used, and ALL `.dloc` files are saved directly inside it.
 * 2. Pending Upload Queue: uploads mandatory encrypted `.dloc` files directly into `D-Locker`;
 *    protects against overwrites with `(Conflict - <Device>).ext.dloc`.
 * 3. Initial/Full Sync + One-Way Delta Pull (`changes.list`): discovers any `.dloc` files
 *    uploaded from other phones inside that single `D-Locker` folder and mirrors updates down.
 * 4. Local-Only folders are strictly excluded and never uploaded to Drive.
 */
class OneSidedSyncEngine(
    private val db: DLockerDatabase,
    private val prefsRepo: UserPreferencesRepository,
    private val driveClient: GoogleDriveApiClient,
    private val safStorage: SafStorageManager,
    private val cryptoEngine: DlocCryptoEngine
) {

    suspend fun runFullOneSidedSync(accessToken: String): SyncSummary {
        val prefs = prefsRepo.preferencesFlow.first()
        if (prefs.syncPaused) {
            return SyncSummary(errorMessage = "Sync is paused in Settings.")
        }

        // Always resolve the SINGLE canonical `D-Locker` folder (never creates duplicates)
        val canonicalFolder = driveClient.findOrCreateCanonicalDLockerFolder(accessToken)
        val canonicalFolderId = canonicalFolder.id
        if (prefs.driveRootFolderId != canonicalFolderId) {
            prefsRepo.setDriveRootFolderId(canonicalFolderId)
        }

        var uploaded = 0
        var conflicts = 0

        // Phase 1: Drain Pending Upload Queue -> ALL files saved directly in single `D-Locker` folder
        val pending = db.syncQueueDao().getAllPending()
        for (item in pending) {
            if (item.entityType == "DOCUMENT" && item.operation == "UPLOAD") {
                val doc = db.documentDao().getById(item.entityId)
                if (doc == null) {
                    db.syncQueueDao().deleteById(item.queueId)
                    continue
                }
                val folder = db.folderDao().getFolderById(doc.folderId) ?: continue
                if (folder.storageMode == StorageMode.LOCAL_ONLY.name) {
                    db.syncQueueDao().deleteById(item.queueId)
                    continue
                }

                try {
                    val sourceUri = item.stagingUri ?: doc.localSafUri
                    val rawDlocBytes = sourceUri?.let { uri ->
                        safStorage.openRawInputStream(uri)?.use { it.readBytes() }
                    } ?: continue

                    // Mandatory `.dloc` encryption before leaving device
                    val uploadBytes = if (cryptoEngine.hasDlocMagicHeader(rawDlocBytes)) {
                        rawDlocBytes
                    } else {
                        cryptoEngine.encryptBytes(rawDlocBytes)
                    }

                    var targetName = EncryptionPolicy.toStoredFileName(doc.fileName, encrypted = true)
                    var targetExistingId = doc.driveFileId
                    var isConflict = false

                    if (!doc.driveFileId.isNullOrBlank() && doc.md5Checksum.isNotBlank()) {
                        val remoteMeta = runCatching {
                            driveClient.getFileMetadata(accessToken, doc.driveFileId)
                        }.getOrNull()
                        if (remoteMeta != null &&
                            !remoteMeta.md5Checksum.isNullOrBlank() &&
                            remoteMeta.md5Checksum != doc.md5Checksum
                        ) {
                            isConflict = true
                            conflicts++
                            targetExistingId = null
                            val base = doc.fileName.substringBeforeLast('.', doc.fileName)
                            val ext = EncryptionPolicy.extractOriginalExtension(doc.fileName)
                            val device = Build.MODEL.replace(Regex("[^A-Za-z0-9]"), "").take(12)
                            val conflictOriginal = if (ext.isNotEmpty()) {
                                "$base (Conflict - $device).$ext"
                            } else {
                                "$base (Conflict - $device)"
                            }
                            targetName = EncryptionPolicy.toStoredFileName(conflictOriginal, encrypted = true)
                        }
                    }

                    // Upload directly into the SINGLE `D-Locker` Drive folder
                    val remote = driveClient.uploadEncryptedDlocFile(
                        accessToken = accessToken,
                        dlocFileName = targetName,
                        canonicalDLockerFolderId = canonicalFolderId,
                        encryptedDlocBytes = uploadBytes,
                        existingDriveFileId = targetExistingId
                    )

                    if (!doc.isOfflinePinned && item.stagingUri != null) {
                        safStorage.deleteLocalFile(item.stagingUri)
                    }

                    db.documentDao().update(
                        doc.copy(
                            driveFileId = if (isConflict) doc.driveFileId else remote.id,
                            conflictRemoteDriveId = if (isConflict) remote.id else null,
                            md5Checksum = remote.md5Checksum ?: doc.md5Checksum,
                            syncState = if (isConflict) SyncState.CONFLICT.name else SyncState.SYNCED.name,
                            localSafUri = if (doc.isOfflinePinned) doc.localSafUri else null,
                            modifiedAt = System.currentTimeMillis()
                        )
                    )
                    db.syncQueueDao().deleteById(item.queueId)
                    uploaded++
                } catch (e: Exception) {
                    db.syncQueueDao().update(
                        item.copy(retryCount = item.retryCount + 1, lastError = e.message)
                    )
                }
            }
        }

        // Phase 2: One-Way Mirror Pull from the SINGLE `D-Locker` folder (captures multi-device uploads)
        var pulled = 0
        val remoteFilesInDLocker = driveClient.listFilesInCanonicalFolder(accessToken, canonicalFolderId)
        val defaultFolderId = db.folderDao().observeAllActiveFolders().first().firstOrNull()?.id

        for (remoteFile in remoteFilesInDLocker) {
            if (!EncryptionPolicy.isDlocFileName(remoteFile.name)) continue
            if (remoteFile.name.startsWith(".")) continue // skip hidden metadata blobs

            val existingDoc = db.documentDao().getByDriveFileId(remoteFile.id)
            val cleanName = EncryptionPolicy.stripDlocSuffix(remoteFile.name)

            if (existingDoc == null && defaultFolderId != null) {
                // New file uploaded by another phone into `D-Locker` -> register in local index (Server-Only by default)
                db.documentDao().insert(
                    DocumentEntity(
                        folderId = defaultFolderId,
                        driveFileId = remoteFile.id,
                        fileName = cleanName,
                        mimeType = guessMimeFromFileName(cleanName),
                        fileSizeBytes = remoteFile.size?.toLongOrNull() ?: 0L,
                        md5Checksum = remoteFile.md5Checksum.orEmpty(),
                        localSafUri = null,
                        isOfflinePinned = false,
                        isLocalEncrypted = true,
                        syncState = SyncState.SYNCED.name,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
                pulled++
            } else if (existingDoc != null) {
                val md5Changed = !remoteFile.md5Checksum.isNullOrBlank() &&
                    remoteFile.md5Checksum != existingDoc.md5Checksum
                val nameChanged = cleanName != existingDoc.fileName

                if (md5Changed || nameChanged) {
                    val updated = existingDoc.copy(
                        fileName = cleanName,
                        md5Checksum = remoteFile.md5Checksum ?: existingDoc.md5Checksum,
                        fileSizeBytes = remoteFile.size?.toLongOrNull() ?: existingDoc.fileSizeBytes,
                        syncState = SyncState.SYNCED.name,
                        modifiedAt = System.currentTimeMillis()
                    )
                    if (existingDoc.isOfflinePinned && md5Changed) {
                        val dlocBytes = driveClient.downloadFileBytes(accessToken, remoteFile.id)
                        val folder = db.folderDao().getFolderById(existingDoc.folderId)
                        if (folder != null) {
                            val stored = safStorage.writeDocumentFile(
                                safTreeUriString = prefs.safTreeUri,
                                folderPathSegments = listOf(GoogleDriveApiClient.ROOT_FOLDER_NAME),
                                originalFileName = cleanName,
                                mimeType = existingDoc.mimeType,
                                sourceStream = ByteArrayInputStream(dlocBytes),
                                encrypt = false
                            )
                            db.documentDao().update(updated.copy(localSafUri = stored.uriString))
                        } else {
                            db.documentDao().update(updated)
                        }
                    } else {
                        db.documentDao().update(updated)
                    }
                    pulled++
                }
            }
        }

        // Phase 3: Advance Drive `changes.list` pageToken for deletions / incremental sync
        val pageToken = prefs.driveSavedPageToken
        if (pageToken.isNullOrBlank()) {
            val startToken = driveClient.getStartPageToken(accessToken)
            prefsRepo.setDrivePageToken(startToken)
        } else {
            var currentToken: String? = pageToken
            while (currentToken != null) {
                val response = driveClient.listChanges(accessToken, currentToken)
                for (change in response.changes) {
                    val fid = change.fileId ?: change.file?.id ?: continue
                    if (change.removed || change.file?.trashed == true) {
                        val existingDoc = db.documentDao().getByDriveFileId(fid)
                        if (existingDoc != null) {
                            safStorage.deleteLocalFile(existingDoc.localSafUri)
                            db.documentDao().softDelete(existingDoc.id)
                            pulled++
                        }
                    }
                }
                if (response.newStartPageToken != null) {
                    prefsRepo.setDrivePageToken(response.newStartPageToken)
                }
                currentToken = response.nextPageToken
            }
        }

        prefsRepo.setLastSyncTime(System.currentTimeMillis())
        return SyncSummary(
            uploadedCount = uploaded,
            pulledChangesCount = pulled,
            conflictsDetected = conflicts,
            canonicalFolderId = canonicalFolderId
        )
    }

    private fun guessMimeFromFileName(fileName: String): String {
        return when (EncryptionPolicy.extractOriginalExtension(fileName)) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "csv" -> "text/csv"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }
    }
}
