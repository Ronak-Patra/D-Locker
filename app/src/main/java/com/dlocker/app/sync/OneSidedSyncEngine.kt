package com.dlocker.app.sync

import android.os.Build
import com.dlocker.app.data.db.DLockerDatabase
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderEntity
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.data.model.SyncState
import com.dlocker.app.data.prefs.UserPreferencesRepository
import com.dlocker.app.data.storage.SafStorageManager
import com.dlocker.app.security.DlocCryptoEngine
import com.dlocker.app.security.EncryptionPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.ByteArrayInputStream

data class SyncSummary(
    val uploadedCount: Int = 0,
    val deletedCount: Int = 0,
    val pulledChangesCount: Int = 0,
    val conflictsDetected: Int = 0,
    val canonicalFolderId: String? = null,
    val errorMessage: String? = null
)

/**
 * Automatic Server-Master One-Sided Sync Engine mirroring your exact folder & tag-folder
 * hierarchy inside ONE single canonical `My Drive / D-Locker/` root folder:
 *
 * - Saving a PDF in folder `vijay` automatically uploads it into `My Drive / D-Locker / vijay/`.
 * - Nested subfolders (e.g. `vijay / bike1`) mirror as `My Drive / D-Locker / vijay / bike1/`.
 * - Saving a file in a Tag folder (e.g. `Vehicles`) mirrors into `My Drive / D-Locker / Vehicles/`.
 * - Moving a document or renaming a folder mirrors cleanly to Google Drive too.
 * - Protected by a coroutine Mutex so concurrent automatic uploads never collide or duplicate folders.
 */
class OneSidedSyncEngine(
    private val db: DLockerDatabase,
    private val prefsRepo: UserPreferencesRepository,
    private val driveClient: GoogleDriveApiClient,
    private val safStorage: SafStorageManager,
    private val cryptoEngine: DlocCryptoEngine
) {
    private val syncMutex = Mutex()

    suspend fun runFullOneSidedSync(accessToken: String): SyncSummary = syncMutex.withLock {
        val prefs = prefsRepo.preferencesFlow.first()
        if (prefs.syncPaused) {
            return@withLock SyncSummary(errorMessage = "Sync is paused in Settings.")
        }

        // 1. Always resolve the SINGLE canonical root `My Drive / D-Locker` folder
        val canonicalFolder = driveClient.findOrCreateCanonicalDLockerFolder(accessToken)
        val canonicalRootId = canonicalFolder.id
        if (prefs.driveRootFolderId != canonicalRootId) {
            prefsRepo.setDriveRootFolderId(canonicalRootId)
        }

        var uploaded = 0
        var deleted = 0
        var conflicts = 0

        // 2. Drain Pending Sync Queue (UPLOAD, MOVE, RENAME_FOLDER, TRASH_DRIVE, RESTORE_DRIVE, DELETE_DRIVE_PERMANENT)
        val pending = db.syncQueueDao().getAllPending()
        for (item in pending) {
            when {
                item.entityType == "DOCUMENT" && item.operation == "UPLOAD" -> {
                    val doc = db.documentDao().getById(item.entityId)
                    if (doc == null || doc.isDeleted) {
                        db.syncQueueDao().deleteById(item.queueId)
                        continue
                    }
                    val folder = db.folderDao().getFolderById(doc.folderId) ?: continue
                    if (folder.storageMode == StorageMode.LOCAL_ONLY.name) {
                        db.syncQueueDao().deleteById(item.queueId)
                        continue
                    }

                    try {
                        // Mirror exact folder/subfolder hierarchy inside `My Drive / D-Locker / ...`
                        val targetDriveFolderId = ensureDriveFolderHierarchy(
                            accessToken = accessToken,
                            canonicalRootId = canonicalRootId,
                            folder = folder
                        )

                        val sourceUri = item.stagingUri ?: doc.localSafUri
                        val rawDlocBytes = sourceUri?.let { uri ->
                            safStorage.openRawInputStream(uri)?.use { it.readBytes() }
                        } ?: continue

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

                        val remote = driveClient.uploadEncryptedDlocFile(
                            accessToken = accessToken,
                            dlocFileName = targetName,
                            canonicalDLockerFolderId = targetDriveFolderId,
                            encryptedDlocBytes = uploadBytes,
                            existingDriveFileId = targetExistingId
                        )

                        if (!doc.isOfflinePinned && item.stagingUri != null) {
                            safStorage.deleteLocalFile(item.stagingUri)
                        }
                        if (!doc.isOfflinePinned && !doc.localSafUri.isNullOrBlank() && doc.localSafUri != item.stagingUri) {
                            safStorage.deleteLocalFile(doc.localSafUri)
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

                item.entityType == "DOCUMENT" && item.operation == "MOVE" -> {
                    val doc = db.documentDao().getById(item.entityId)
                    if (doc == null || doc.driveFileId.isNullOrBlank()) {
                        db.syncQueueDao().deleteById(item.queueId)
                        continue
                    }
                    val folder = db.folderDao().getFolderById(doc.folderId)
                    if (folder == null || folder.storageMode == StorageMode.LOCAL_ONLY.name) {
                        db.syncQueueDao().deleteById(item.queueId)
                        continue
                    }
                    try {
                        val targetDriveFolderId = ensureDriveFolderHierarchy(accessToken, canonicalRootId, folder)
                        driveClient.moveFileToFolder(accessToken, doc.driveFileId, targetDriveFolderId)
                        db.syncQueueDao().deleteById(item.queueId)
                        uploaded++
                    } catch (e: Exception) {
                        db.syncQueueDao().update(item.copy(retryCount = item.retryCount + 1, lastError = e.message))
                    }
                }

                item.entityType == "FOLDER" && item.operation == "RENAME_FOLDER" -> {
                    val folder = db.folderDao().getFolderById(item.entityId)
                    if (folder == null || folder.driveFolderId.isNullOrBlank()) {
                        db.syncQueueDao().deleteById(item.queueId)
                        continue
                    }
                    try {
                        driveClient.renameFileOrFolder(accessToken, folder.driveFolderId, folder.name)
                        db.syncQueueDao().deleteById(item.queueId)
                    } catch (e: Exception) {
                        db.syncQueueDao().update(item.copy(retryCount = item.retryCount + 1, lastError = e.message))
                    }
                }

                item.operation == "TRASH_DRIVE" -> {
                    val targetDriveId = item.stagingUri?.takeIf { it.isNotBlank() }
                        ?: if (item.entityType == "FOLDER") {
                            db.folderDao().getFolderById(item.entityId)?.driveFolderId
                        } else {
                            db.documentDao().getById(item.entityId)?.driveFileId
                        }
                    if (targetDriveId.isNullOrBlank()) {
                        db.syncQueueDao().deleteById(item.queueId)
                        continue
                    }
                    try {
                        driveClient.trashFileOrFolder(accessToken, targetDriveId)
                        db.syncQueueDao().deleteById(item.queueId)
                        deleted++
                    } catch (e: Exception) {
                        db.syncQueueDao().update(item.copy(retryCount = item.retryCount + 1, lastError = e.message))
                    }
                }

                item.operation == "RESTORE_DRIVE" -> {
                    val targetDriveId = item.stagingUri?.takeIf { it.isNotBlank() }
                        ?: if (item.entityType == "FOLDER") {
                            db.folderDao().getFolderById(item.entityId)?.driveFolderId
                        } else {
                            db.documentDao().getById(item.entityId)?.driveFileId
                        }
                    if (targetDriveId.isNullOrBlank()) {
                        db.syncQueueDao().deleteById(item.queueId)
                        continue
                    }
                    try {
                        driveClient.untrashFileOrFolder(accessToken, targetDriveId)
                        db.syncQueueDao().deleteById(item.queueId)
                        uploaded++
                    } catch (e: Exception) {
                        db.syncQueueDao().update(item.copy(retryCount = item.retryCount + 1, lastError = e.message))
                    }
                }

                item.operation == "DELETE_DRIVE_PERMANENT" -> {
                    val targetDriveId = item.stagingUri?.takeIf { it.isNotBlank() }
                    if (targetDriveId.isNullOrBlank()) {
                        db.syncQueueDao().deleteById(item.queueId)
                        continue
                    }
                    try {
                        driveClient.deleteFileOrFolderPermanently(accessToken, targetDriveId)
                        db.syncQueueDao().deleteById(item.queueId)
                        deleted++
                    } catch (e: Exception) {
                        db.syncQueueDao().update(item.copy(retryCount = item.retryCount + 1, lastError = e.message))
                    }
                }

                else -> db.syncQueueDao().deleteById(item.queueId)
            }
        }

        // 3. Recursive One-Way Mirror Pull from `My Drive / D-Locker / ...`
        var pulled = pullFolderTreeRecursively(
            accessToken = accessToken,
            driveFolderId = canonicalRootId,
            localParentFolderId = null,
            safTreeUri = prefs.safTreeUri,
            depth = 0
        )

        // 4. Advance Drive `changes.list` pageToken for deletions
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
                        if (existingDoc != null && !existingDoc.isDeleted) {
                            safStorage.deleteLocalFile(existingDoc.localSafUri)
                            db.documentDao().update(existingDoc.copy(localSafUri = null, isOfflinePinned = false))
                            db.documentDao().softDelete(existingDoc.id)
                            pulled++
                        } else {
                            val existingFolder = db.folderDao().getFolderByDriveId(fid)
                            if (existingFolder != null && !existingFolder.isDeleted) {
                                // Delete matching local folder + all its local document copies too!
                                val segments = buildLocalFolderSegments(existingFolder)
                                db.documentDao().getAllByFolderIncludingDeleted(existingFolder.id).forEach { childDoc ->
                                    safStorage.deleteLocalFile(childDoc.localSafUri)
                                    db.documentDao().update(childDoc.copy(localSafUri = null, isOfflinePinned = false))
                                    db.documentDao().softDelete(childDoc.id)
                                }
                                safStorage.deleteLocalFolder(prefs.safTreeUri, segments)
                                db.folderDao().softDelete(existingFolder.id)
                                pulled++
                            }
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
        SyncSummary(
            uploadedCount = uploaded,
            deletedCount = deleted,
            pulledChangesCount = pulled,
            conflictsDetected = conflicts,
            canonicalFolderId = canonicalRootId
        )
    }

    /**
     * Resolves or creates the exact matching Drive folder path inside `My Drive / D-Locker / ...`
     * (e.g., `My Drive / D-Locker / vijay / bike1`), caching `driveFolderId` on each FolderEntity.
     */
    private suspend fun ensureDriveFolderHierarchy(
        accessToken: String,
        canonicalRootId: String,
        folder: FolderEntity
    ): String {
        if (!folder.driveFolderId.isNullOrBlank()) {
            return folder.driveFolderId
        }
        val parentDriveId = if (folder.parentId != null) {
            val parent = db.folderDao().getFolderById(folder.parentId)
            if (parent != null) {
                ensureDriveFolderHierarchy(accessToken, canonicalRootId, parent)
            } else {
                canonicalRootId
            }
        } else {
            canonicalRootId
        }
        val remoteFolder = driveClient.findOrCreateSubfolder(
            accessToken = accessToken,
            folderName = folder.name,
            parentDriveFolderId = parentDriveId
        )
        db.folderDao().update(folder.copy(driveFolderId = remoteFolder.id))
        return remoteFolder.id
    }

    private suspend fun pullFolderTreeRecursively(
        accessToken: String,
        driveFolderId: String,
        localParentFolderId: Long?,
        safTreeUri: String?,
        depth: Int
    ): Int {
        if (depth > 8) return 0
        var pulled = 0
        val children = driveClient.listChildrenInFolder(accessToken, driveFolderId)
        val fallbackFolderId = localParentFolderId
            ?: db.folderDao().observeAllActiveFolders().first().firstOrNull()?.id

        for (child in children) {
            if (child.mimeType == GoogleDriveApiClient.FOLDER_MIME) {
                if (child.name.startsWith(".")) continue
                val existingLocal = db.folderDao().getFolderByDriveId(child.id)
                    ?: if (localParentFolderId == null) {
                        db.folderDao().findRootFolderByName(child.name)
                    } else {
                        db.folderDao().findChildFolderByName(child.name, localParentFolderId)
                    }

                if (existingLocal != null && existingLocal.isDeleted) {
                    // Folder is locally trashed; never resurrect it during pull
                    continue
                }

                val localFolderId = if (existingLocal != null) {
                    if (existingLocal.driveFolderId != child.id || existingLocal.name != child.name) {
                        val renamedOnDrive = existingLocal.name != child.name
                        val oldSegments = if (renamedOnDrive) buildLocalFolderSegments(existingLocal) else emptyList()
                        db.folderDao().update(
                            existingLocal.copy(
                                driveFolderId = child.id,
                                name = child.name,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        if (renamedOnDrive) {
                            safStorage.renameLocalFolder(safTreeUri, oldSegments, child.name)
                            db.documentDao().getAllByFolderIncludingDeleted(existingLocal.id).forEach { doc ->
                                val remapped = safStorage.remapInternalUriAfterFolderRename(doc.localSafUri, oldSegments, child.name)
                                if (remapped != doc.localSafUri) {
                                    db.documentDao().update(doc.copy(localSafUri = remapped))
                                }
                            }
                        }
                    }
                    existingLocal.id
                } else {
                    val parentFolder = localParentFolderId?.let { db.folderDao().getFolderById(it) }
                    val inheritOffline = parentFolder?.storageMode == StorageMode.OFFLINE_PINNED.name
                    val newFolder = FolderEntity(
                        parentId = localParentFolderId,
                        driveFolderId = child.id,
                        name = child.name,
                        storageMode = if (inheritOffline) StorageMode.OFFLINE_PINNED.name else StorageMode.SERVER_ONLY.name,
                        localEncryptionEnabled = true,
                        isTagFolder = false
                    )
                    val insertedId = db.folderDao().insert(newFolder)
                    if (inheritOffline) {
                        safStorage.ensureLocalFolder(safTreeUri, buildLocalFolderSegments(newFolder.copy(id = insertedId)))
                    }
                    insertedId
                }

                pulled += pullFolderTreeRecursively(
                    accessToken = accessToken,
                    driveFolderId = child.id,
                    localParentFolderId = localFolderId,
                    safTreeUri = safTreeUri,
                    depth = depth + 1
                )
            } else {
                if (!EncryptionPolicy.isDlocFileName(child.name) || child.name.startsWith(".")) continue
                val existingDoc = db.documentDao().getByDriveFileId(child.id)
                val cleanName = EncryptionPolicy.stripDlocSuffix(child.name)
                val targetFolderId = localParentFolderId ?: fallbackFolderId ?: continue

                if (existingDoc != null && existingDoc.isDeleted) {
                    // Document is locally trashed; never resurrect it during pull
                    continue
                }

                if (existingDoc == null) {
                    val targetFolder = db.folderDao().getFolderById(targetFolderId)
                    val shouldPinOffline = targetFolder?.storageMode == StorageMode.OFFLINE_PINNED.name
                    var mirroredLocalUri: String? = null
                    if (shouldPinOffline && targetFolder != null) {
                        runCatching {
                            val dlocBytes = driveClient.downloadFileBytes(accessToken, child.id)
                            val segments = buildLocalFolderSegments(targetFolder)
                            val stored = safStorage.writeDocumentFile(
                                safTreeUriString = safTreeUri,
                                folderPathSegments = segments,
                                originalFileName = cleanName,
                                mimeType = guessMimeFromFileName(cleanName),
                                sourceStream = ByteArrayInputStream(dlocBytes),
                                encrypt = !cryptoEngine.hasDlocMagicHeader(dlocBytes)
                            )
                            mirroredLocalUri = stored.uriString
                        }
                    }
                    db.documentDao().insert(
                        DocumentEntity(
                            folderId = targetFolderId,
                            driveFileId = child.id,
                            fileName = cleanName,
                            mimeType = guessMimeFromFileName(cleanName),
                            fileSizeBytes = child.size?.toLongOrNull() ?: 0L,
                            md5Checksum = child.md5Checksum.orEmpty(),
                            localSafUri = mirroredLocalUri,
                            isOfflinePinned = mirroredLocalUri != null,
                            isLocalEncrypted = true,
                            syncState = SyncState.SYNCED.name,
                            modifiedAt = System.currentTimeMillis()
                        )
                    )
                    pulled++
                } else {
                    val md5Changed = !child.md5Checksum.isNullOrBlank() &&
                        child.md5Checksum != existingDoc.md5Checksum
                    val nameChanged = cleanName != existingDoc.fileName
                    val folderChanged = localParentFolderId != null && existingDoc.folderId != localParentFolderId

                    if (md5Changed || nameChanged || folderChanged) {
                        val updated = existingDoc.copy(
                            folderId = localParentFolderId ?: existingDoc.folderId,
                            fileName = cleanName,
                            md5Checksum = child.md5Checksum ?: existingDoc.md5Checksum,
                            fileSizeBytes = child.size?.toLongOrNull() ?: existingDoc.fileSizeBytes,
                            syncState = SyncState.SYNCED.name,
                            modifiedAt = System.currentTimeMillis()
                        )
                        if (existingDoc.isOfflinePinned && (md5Changed || folderChanged)) {
                            safStorage.deleteLocalFile(existingDoc.localSafUri)
                            val dlocBytes = driveClient.downloadFileBytes(accessToken, child.id)
                            val folder = db.folderDao().getFolderById(updated.folderId)
                            val segments = if (folder != null) {
                                buildLocalFolderSegments(folder)
                            } else {
                                listOf(GoogleDriveApiClient.ROOT_FOLDER_NAME)
                            }
                            val stored = safStorage.writeDocumentFile(
                                safTreeUriString = safTreeUri,
                                folderPathSegments = segments,
                                originalFileName = cleanName,
                                mimeType = existingDoc.mimeType,
                                sourceStream = ByteArrayInputStream(dlocBytes),
                                encrypt = !cryptoEngine.hasDlocMagicHeader(dlocBytes)
                            )
                            db.documentDao().update(updated.copy(localSafUri = stored.uriString))
                        } else if (existingDoc.isOfflinePinned && nameChanged && !existingDoc.localSafUri.isNullOrBlank()) {
                            val newStoredName = EncryptionPolicy.toStoredFileName(cleanName, existingDoc.isLocalEncrypted)
                            val renamedUri = safStorage.renameLocalFile(existingDoc.localSafUri, newStoredName)
                            db.documentDao().update(updated.copy(localSafUri = renamedUri))
                        } else {
                            db.documentDao().update(updated)
                        }
                        pulled++
                    }
                }
            }
        }
        return pulled
    }

    private suspend fun buildLocalFolderSegments(folder: FolderEntity): List<String> {
        val path = mutableListOf(folder.name)
        var parentId = folder.parentId
        var guard = 0
        while (parentId != null && guard++ < 16) {
            val parent = db.folderDao().getFolderById(parentId) ?: break
            path.add(0, parent.name)
            parentId = parent.parentId
        }
        return path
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
