package com.dlocker.app.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.dlocker.app.data.db.DLockerDatabase
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.DocumentTagCrossRef
import com.dlocker.app.data.db.DocumentVersionEntity
import com.dlocker.app.data.db.FolderEntity
import com.dlocker.app.data.db.SyncQueueEntity
import com.dlocker.app.data.db.TagEntity
import com.dlocker.app.data.model.ContactsAndNotes
import com.dlocker.app.data.model.CustomField
import com.dlocker.app.data.model.DocumentCategoryTemplate
import com.dlocker.app.data.model.DocumentQuickViewCard
import com.dlocker.app.data.model.DocumentStatusBadge
import com.dlocker.app.data.model.QuickMetadataField
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.data.model.SyncState
import com.dlocker.app.data.prefs.UserPreferencesRepository
import com.dlocker.app.data.storage.SafStorageManager
import com.dlocker.app.ocr.OcriaNanoEngine
import com.dlocker.app.security.DlocCryptoEngine
import com.dlocker.app.security.EncryptionPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.concurrent.TimeUnit

class VaultRepository(
    private val context: Context,
    private val db: DLockerDatabase,
    private val prefsRepo: UserPreferencesRepository,
    private val safStorage: SafStorageManager,
    private val cryptoEngine: DlocCryptoEngine,
    private val ocrEngine: OcriaNanoEngine
) {
    private val json = Json { ignoreUnknownKeys = true }

    val folderDao = db.folderDao()
    val documentDao = db.documentDao()
    val tagDao = db.tagDao()
    val syncQueueDao = db.syncQueueDao()
    val versionDao = db.documentVersionDao()

    suspend fun createFolder(
        name: String,
        parentId: Long?,
        storageMode: StorageMode,
        localEncryptionEnabled: Boolean,
        iconName: String,
        accentColorHex: String,
        template: DocumentCategoryTemplate,
        isQuickShow: Boolean
    ): Long {
        val effectiveEncryption = EncryptionPolicy.shouldEncrypt(storageMode, localEncryptionEnabled)
        val nextSortOrder = if (parentId == null) {
            (folderDao.getRootFoldersOnce().maxOfOrNull { it.sortOrder } ?: -1) + 1
        } else {
            0
        }
        val folder = FolderEntity(
            parentId = parentId,
            name = name.trim(),
            categoryType = template.name,
            iconName = iconName,
            accentColorHex = accentColorHex,
            storageMode = storageMode.name,
            localEncryptionEnabled = effectiveEncryption,
            isQuickShow = isQuickShow,
            expectedSlotsJson = json.encodeToString(template.expectedSlots),
            sortOrder = nextSortOrder
        )
        val newId = folderDao.insert(folder)
        val prefs = prefsRepo.preferencesFlow.first()
        if (storageMode == StorageMode.OFFLINE_PINNED || storageMode == StorageMode.LOCAL_ONLY) {
            safStorage.ensureLocalFolder(prefs.safTreeUri, buildFolderPathSegments(folder.copy(id = newId)))
        }
        return newId
    }

    suspend fun updateFolderAppearance(
        folderId: Long,
        newName: String,
        iconName: String,
        accentColorHex: String
    ) {
        val folder = folderDao.getFolderById(folderId) ?: return
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val renamed = folder.name != clean
        val oldSegments = if (renamed) buildFolderPathSegments(folder) else emptyList()
        val prefs = prefsRepo.preferencesFlow.first()

        folderDao.update(
            folder.copy(
                name = clean,
                iconName = iconName,
                accentColorHex = accentColorHex,
                updatedAt = System.currentTimeMillis()
            )
        )
        // Mirror folder rename in local SAF / internal storage too
        if (renamed) {
            safStorage.renameLocalFolder(prefs.safTreeUri, oldSegments, clean)
            // Keep internal file:// URIs inside this renamed folder subtree pointing at the new path
            val subtree = collectFolderSubtree(folderId, folderDao.getAllFoldersOnce())
            subtree.forEach { f ->
                documentDao.getAllByFolderIncludingDeleted(f.id).forEach { doc ->
                    val remapped = safStorage.remapInternalUriAfterFolderRename(doc.localSafUri, oldSegments, clean)
                    if (remapped != doc.localSafUri) {
                        documentDao.update(doc.copy(localSafUri = remapped))
                    }
                }
            }
        }
        // If this folder backs a Tag, keep Tag metadata in sync too
        tagDao.findByFolderId(folderId)?.let { tag ->
            tagDao.updateTag(
                tag.copy(
                    name = clean,
                    iconName = iconName,
                    colorHex = accentColorHex
                )
            )
        }
        if (renamed && !folder.driveFolderId.isNullOrBlank()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "FOLDER",
                    entityId = folderId,
                    operation = "RENAME_FOLDER"
                )
            )
        }
    }

    suspend fun deleteFolder(folderId: Long) {
        val allFolders = folderDao.getAllFoldersOnce()
        val targetTree = collectFolderSubtree(folderId, allFolders)
        if (targetTree.isEmpty()) return

        val prefs = prefsRepo.preferencesFlow.first()
        val rootFolder = targetTree.first()
        val rootSegments = buildFolderPathSegments(rootFolder)

        val now = System.currentTimeMillis()
        targetTree.forEach { f ->
            folderDao.softDelete(f.id, now)
            // Soft-delete all documents inside this folder AND remove their local storage files
            val docs = documentDao.getByFolderOnce(f.id)
            docs.forEach { doc ->
                if (!doc.localSafUri.isNullOrBlank()) {
                    safStorage.deleteLocalFile(doc.localSafUri)
                    documentDao.update(doc.copy(localSafUri = null, isOfflinePinned = false))
                }
                documentDao.softDelete(doc.id, now)
                // If parent folder doesn't have a Drive ID yet, trash each synced document individually
                if (f.driveFolderId.isNullOrBlank() && !doc.driveFileId.isNullOrBlank()) {
                    syncQueueDao.enqueue(
                        SyncQueueEntity(
                            entityType = "DOCUMENT",
                            entityId = doc.id,
                            operation = "TRASH_DRIVE",
                            stagingUri = doc.driveFileId
                        )
                    )
                }
            }
        }

        // Delete the matching folder directory from local storage (SAF + internal vault) too!
        safStorage.deleteLocalFolder(prefs.safTreeUri, rootSegments)

        // Enqueue Drive trash for the root deleted folder (trashes the folder & its entire Drive contents),
        // or for any descendant folders that have Drive IDs if the root was never synced yet
        if (!rootFolder.driveFolderId.isNullOrBlank()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "FOLDER",
                    entityId = rootFolder.id,
                    operation = "TRASH_DRIVE",
                    stagingUri = rootFolder.driveFolderId
                )
            )
        } else {
            targetTree.drop(1).filter { !it.driveFolderId.isNullOrBlank() }.forEach { sub ->
                syncQueueDao.enqueue(
                    SyncQueueEntity(
                        entityType = "FOLDER",
                        entityId = sub.id,
                        operation = "TRASH_DRIVE",
                        stagingUri = sub.driveFolderId
                    )
                )
            }
        }
    }

    suspend fun restoreFolder(folderId: Long) {
        val allFolders = folderDao.getAllFoldersOnce()
        val targetTree = collectFolderSubtree(folderId, allFolders)
        if (targetTree.isEmpty()) return

        targetTree.forEach { f ->
            folderDao.restore(f.id)
            val docs = documentDao.getAllByFolderIncludingDeleted(f.id)
            docs.filter { it.isDeleted }.forEach { doc ->
                documentDao.restore(doc.id)
                if (f.driveFolderId.isNullOrBlank() && !doc.driveFileId.isNullOrBlank()) {
                    syncQueueDao.enqueue(
                        SyncQueueEntity(
                            entityType = "DOCUMENT",
                            entityId = doc.id,
                            operation = "RESTORE_DRIVE",
                            stagingUri = doc.driveFileId
                        )
                    )
                }
            }
        }

        val rootFolder = targetTree.first()
        if (!rootFolder.driveFolderId.isNullOrBlank()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "FOLDER",
                    entityId = rootFolder.id,
                    operation = "RESTORE_DRIVE",
                    stagingUri = rootFolder.driveFolderId
                )
            )
        } else {
            targetTree.drop(1).filter { !it.driveFolderId.isNullOrBlank() }.forEach { sub ->
                syncQueueDao.enqueue(
                    SyncQueueEntity(
                        entityType = "FOLDER",
                        entityId = sub.id,
                        operation = "RESTORE_DRIVE",
                        stagingUri = sub.driveFolderId
                    )
                )
            }
        }
    }

    suspend fun permanentlyDeleteFolder(folder: FolderEntity) {
        val allFolders = folderDao.getAllFoldersOnce()
        val targetTree = collectFolderSubtree(folder.id, allFolders).ifEmpty { listOf(folder) }
        val prefs = prefsRepo.preferencesFlow.first()

        // Enqueue permanent Drive deletion BEFORE deleting local Room rows
        val rootFolder = targetTree.first()
        val rootSegments = buildFolderPathSegments(rootFolder)
        if (!rootFolder.driveFolderId.isNullOrBlank()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "FOLDER",
                    entityId = rootFolder.id,
                    operation = "DELETE_DRIVE_PERMANENT",
                    stagingUri = rootFolder.driveFolderId
                )
            )
        } else {
            targetTree.drop(1).filter { !it.driveFolderId.isNullOrBlank() }.forEach { sub ->
                syncQueueDao.enqueue(
                    SyncQueueEntity(
                        entityType = "FOLDER",
                        entityId = sub.id,
                        operation = "DELETE_DRIVE_PERMANENT",
                        stagingUri = sub.driveFolderId
                    )
                )
            }
        }

        // Delete local files + DB rows from leaves up to root
        targetTree.asReversed().forEach { f ->
            val docs = documentDao.getAllByFolderIncludingDeleted(f.id)
            docs.forEach { doc ->
                if (rootFolder.driveFolderId.isNullOrBlank() && f.driveFolderId.isNullOrBlank() && !doc.driveFileId.isNullOrBlank()) {
                    syncQueueDao.enqueue(
                        SyncQueueEntity(
                            entityType = "DOCUMENT",
                            entityId = doc.id,
                            operation = "DELETE_DRIVE_PERMANENT",
                            stagingUri = doc.driveFileId
                        )
                    )
                }
                safStorage.deleteLocalFile(doc.localSafUri)
                documentDao.deletePermanent(doc)
            }
            tagDao.findByFolderId(f.id)?.let { tagDao.deleteTag(it) }
            folderDao.deletePermanent(f)
        }
        // Also ensure the local folder directory itself is removed from SAF / internal storage
        safStorage.deleteLocalFolder(prefs.safTreeUri, rootSegments)
    }

    private fun collectFolderSubtree(rootId: Long, allFolders: List<FolderEntity>): List<FolderEntity> {
        val byId = allFolders.associateBy { it.id }
        val root = byId[rootId] ?: return emptyList()
        val result = mutableListOf(root)
        val queue = ArrayDeque<Long>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val children = allFolders.filter { it.parentId == current }
            for (child in children) {
                if (result.none { it.id == child.id }) {
                    result.add(child)
                    queue.add(child.id)
                }
            }
        }
        return result
    }

    /**
     * Creates a new Tag along with its own dedicated individual Tag Folder (`isTagFolder = true`).
     */
    suspend fun createTagWithIndividualFolder(
        name: String,
        iconName: String,
        colorHex: String,
        storageMode: StorageMode = StorageMode.SERVER_ONLY
    ): Long {
        val clean = name.trim().removePrefix("#")
        require(clean.isNotEmpty()) { "Tag name cannot be empty" }
        val existing = tagDao.findByName(clean)
        if (existing != null && existing.folderId != null) {
            folderDao.restore(existing.folderId)
            return existing.folderId
        }
        val folderId = folderDao.insert(
            FolderEntity(
                parentId = null,
                name = clean,
                categoryType = DocumentCategoryTemplate.BLANK.name,
                iconName = iconName,
                accentColorHex = colorHex,
                storageMode = storageMode.name,
                localEncryptionEnabled = true,
                isTagFolder = true
            )
        )
        if (existing != null) {
            tagDao.updateTag(existing.copy(iconName = iconName, colorHex = colorHex, folderId = folderId))
        } else {
            tagDao.insertTag(
                TagEntity(
                    name = clean,
                    colorHex = colorHex,
                    iconName = iconName,
                    folderId = folderId
                )
            )
        }
        return folderId
    }

    suspend fun updateTagAndFolder(
        tagId: Long,
        newName: String,
        iconName: String,
        colorHex: String
    ) {
        val tag = tagDao.findById(tagId) ?: return
        val clean = newName.trim().removePrefix("#")
        if (clean.isEmpty()) return
        tagDao.updateTag(tag.copy(name = clean, iconName = iconName, colorHex = colorHex))
        tag.folderId?.let { fid ->
            updateFolderAppearance(fid, clean, iconName, colorHex)
        }
    }

    suspend fun deleteTagAndFolder(tagId: Long) {
        val tag = tagDao.findById(tagId) ?: return
        tag.folderId?.let { deleteFolder(it) }
        tagDao.deleteTag(tag)
    }

    suspend fun setDocumentTags(docId: Long, tagIds: Set<Long>) {
        tagDao.clearTagsForDocument(docId)
        tagIds.forEach { tid ->
            tagDao.attachTag(DocumentTagCrossRef(docId, tid))
        }
    }

    suspend fun getDocumentTagIds(docId: Long): Set<Long> =
        tagDao.getTagIdsForDocumentOnce(docId).toSet()

    suspend fun reorderRootFolder(folderId: Long, moveUp: Boolean) {
        val roots = folderDao.getRootFoldersOnce().toMutableList()
        val index = roots.indexOfFirst { it.id == folderId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in roots.indices) return
        val item = roots.removeAt(index)
        roots.add(targetIndex, item)
        roots.forEachIndexed { idx, folder ->
            if (folder.sortOrder != idx) {
                folderDao.update(folder.copy(sortOrder = idx))
            }
        }
    }

    /**
     * Moves a document cleanly into another folder, preserving its original format,
     * Quick View Card, personalized display name, and enforcing the destination folder's
     * storage & protection policy.
     */
    suspend fun moveDocumentToFolder(docId: Long, targetFolderId: Long): Boolean =
        withContext(Dispatchers.IO) {
            val doc = documentDao.getById(docId) ?: return@withContext false
            if (doc.folderId == targetFolderId) return@withContext false
            val targetFolder = folderDao.getFolderById(targetFolderId) ?: return@withContext false
            val prefs = prefsRepo.preferencesFlow.first()

            val targetMode = runCatching { StorageMode.valueOf(targetFolder.storageMode) }
                .getOrDefault(StorageMode.SERVER_ONLY)
            val targetEncrypt = EncryptionPolicy.shouldEncrypt(targetMode, targetFolder.localEncryptionEnabled)
            val targetSegments = buildFolderPathSegments(targetFolder)

            var newLocalUri = doc.localSafUri
            var newMd5 = doc.md5Checksum

            // Relocate local file if present locally
            if (!doc.localSafUri.isNullOrBlank() && safStorage.exists(doc.localSafUri)) {
                val plaintext = safStorage.readDecryptedInMemory(doc.localSafUri, isEncrypted = doc.isLocalEncrypted)
                try {
                    val rewritten = safStorage.writeDocumentFile(
                        safTreeUriString = prefs.safTreeUri,
                        folderPathSegments = targetSegments,
                        originalFileName = doc.fileName,
                        mimeType = doc.mimeType,
                        sourceStream = ByteArrayInputStream(plaintext),
                        encrypt = targetEncrypt
                    )
                    safStorage.deleteLocalFile(doc.localSafUri)
                    newLocalUri = rewritten.uriString
                    newMd5 = rewritten.md5Hex
                } finally {
                    plaintext.fill(0)
                }
            }

            val isTargetLocalOnly = targetMode == StorageMode.LOCAL_ONLY
            val updatedSyncState = when {
                isTargetLocalOnly -> SyncState.LOCAL_ONLY.name
                doc.driveFileId == null -> SyncState.PENDING_UPLOAD.name
                else -> doc.syncState
            }

            documentDao.update(
                doc.copy(
                    folderId = targetFolderId,
                    localSafUri = newLocalUri,
                    md5Checksum = newMd5,
                    isLocalEncrypted = targetEncrypt,
                    syncState = updatedSyncState,
                    modifiedAt = System.currentTimeMillis()
                )
            )

            if (!isTargetLocalOnly && doc.driveFileId == null && newLocalUri != null) {
                syncQueueDao.enqueue(
                    SyncQueueEntity(
                        entityType = "DOCUMENT",
                        entityId = doc.id,
                        operation = "UPLOAD",
                        stagingUri = newLocalUri
                    )
                )
            } else if (!isTargetLocalOnly && !doc.driveFileId.isNullOrBlank()) {
                syncQueueDao.enqueue(
                    SyncQueueEntity(
                        entityType = "DOCUMENT",
                        entityId = doc.id,
                        operation = "MOVE"
                    )
                )
            }
            true
        }

    /**
     * Turns Offline Availability ON or OFF for a single individual document.
     * - ON: pins the document as Offline Available (fetching from Drive if currently cloud-only
     *   and an access token is provided, or pinning its existing local copy).
     * - OFF: unpins from Offline Available; if safely backed up in Google Drive, deletes ONLY
     *   the local copy to save phone storage while keeping the cloud copy untouched.
     */
    suspend fun setDocumentOfflineAvailable(
        docId: Long,
        enabled: Boolean,
        driveDownloadBytes: (suspend (driveFileId: String) -> ByteArray)? = null
    ): String = withContext(Dispatchers.IO) {
        val doc = documentDao.getById(docId) ?: return@withContext "Document not found"
        val folder = folderDao.getFolderById(doc.folderId)
        val prefs = prefsRepo.preferencesFlow.first()

        if (enabled) {
            if (!doc.localSafUri.isNullOrBlank() && safStorage.exists(doc.localSafUri)) {
                documentDao.update(
                    doc.copy(
                        isOfflinePinned = true,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
                return@withContext "\"${doc.effectiveDisplayName}\" is now Offline Available"
            }

            val driveId = doc.driveFileId
            if (!driveId.isNullOrBlank() && driveDownloadBytes != null) {
                val remoteBytes = driveDownloadBytes(driveId)
                val segments = folder?.let { buildFolderPathSegments(it) } ?: listOf("D-Locker")
                val stored = safStorage.writeDocumentFile(
                    safTreeUriString = prefs.safTreeUri,
                    folderPathSegments = segments,
                    originalFileName = doc.fileName,
                    mimeType = doc.mimeType,
                    sourceStream = ByteArrayInputStream(remoteBytes),
                    encrypt = !cryptoEngine.hasDlocMagicHeader(remoteBytes)
                )
                documentDao.update(
                    doc.copy(
                        localSafUri = stored.uriString,
                        isOfflinePinned = true,
                        isLocalEncrypted = true,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
                return@withContext "Downloaded \"${doc.effectiveDisplayName}\" for Offline Access"
            }

            documentDao.update(doc.copy(isOfflinePinned = true, modifiedAt = System.currentTimeMillis()))
            "\"${doc.effectiveDisplayName}\" marked Offline Available"
        } else {
            val isBackedUpInDrive = !doc.driveFileId.isNullOrBlank()
            if (isBackedUpInDrive && !doc.localSafUri.isNullOrBlank()) {
                safStorage.deleteLocalFile(doc.localSafUri)
                documentDao.update(
                    doc.copy(
                        isOfflinePinned = false,
                        localSafUri = null,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
                "Removed local offline copy of \"${doc.effectiveDisplayName}\" (Drive copy kept)"
            } else {
                documentDao.update(
                    doc.copy(
                        isOfflinePinned = false,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
                "Offline Available turned OFF for \"${doc.effectiveDisplayName}\""
            }
        }
    }

    /**
     * Imports any file URI into the chosen folder while:
     * 1. Preserving the exact original format & extension inside `.dloc` (never auto-converted).
     * 2. Enforcing mandatory `.dloc` encryption for synced & offline-pinned folders.
     * 3. Running on-demand offline OCRia-nano / structured text extraction into Room FTS.
     * 4. Queueing direct-to-server upload for non-Local-Only folders.
     */
    suspend fun importDocumentFromUri(
        folderId: Long,
        sourceUri: Uri,
        slotName: String? = null,
        customFileName: String? = null,
        displayName: String? = null,
        quickViewCard: DocumentQuickViewCard? = null,
        tagIds: Set<Long> = emptySet()
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val folder = folderDao.getFolderById(folderId)
            ?: throw IllegalArgumentException("Folder $folderId not found")
        val prefs = prefsRepo.preferencesFlow.first()

        val rawFileName = customFileName?.takeIf { it.isNotBlank() }
            ?: resolveDisplayName(sourceUri)
            ?: "Document_${System.currentTimeMillis()}.bin"
        val mimeType = context.contentResolver.getType(sourceUri) ?: "application/octet-stream"

        val finalOriginalName = if (prefs.autoNamingEnabled && !slotName.isNullOrBlank()) {
            applyAutoNaming(folder.name, slotName, rawFileName)
        } else {
            EncryptionPolicy.stripDlocSuffix(rawFileName)
        }

        val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Cannot read selected file URI")

        importRawDocumentBytes(
            folder = folder,
            originalFileName = finalOriginalName,
            mimeType = mimeType,
            plaintextBytes = rawBytes,
            slotName = slotName,
            displayName = displayName,
            quickViewCard = quickViewCard,
            tagIds = tagIds
        )
    }

    /**
     * Reads a picked URI in memory BEFORE saving and runs the inbuilt OCRia-nano-1.5 scanner
     * to preview a ready-to-edit Quick View Card during the upload flow.
     */
    suspend fun previewScanUriForQuickView(sourceUri: Uri): Triple<String, Long, DocumentQuickViewCard> =
        withContext(Dispatchers.IO) {
            val fileName = resolveDisplayName(sourceUri) ?: "Document_${System.currentTimeMillis()}.bin"
            val mimeType = context.contentResolver.getType(sourceUri) ?: "application/octet-stream"
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Cannot read selected file URI")
            val (_, card) = ocrEngine.scanAndBuildQuickViewCard(fileName, mimeType, bytes)
            Triple(EncryptionPolicy.stripDlocSuffix(fileName), bytes.size.toLong(), card)
        }

    /**
     * Decrypts an already-saved document strictly in-memory, scans it with inbuilt
     * `llamaindex/OCRia-nano` (v1.5.1), and returns a fresh/merged [DocumentQuickViewCard].
     * Works for both offline local copies AND cloud-only Drive files (streams in-memory when online).
     */
    suspend fun scanExistingDocumentForQuickView(
        docId: Long,
        fetchFromDriveBytes: (suspend (driveFileId: String) -> ByteArray)? = null
    ): DocumentQuickViewCard =
        withContext(Dispatchers.IO) {
            val doc = documentDao.getById(docId)
                ?: throw IllegalArgumentException("Document not found")
            val existingCard = parseQuickViewCard(doc.quickViewJson)
            val bytes = loadDocumentBytesInMemory(doc, fetchFromDriveBytes)
            try {
                val (ocr, card) = ocrEngine.scanAndBuildQuickViewCard(
                    originalFileName = doc.fileName,
                    mimeType = doc.mimeType,
                    decryptedBytes = bytes,
                    existingCard = existingCard
                )
                // Also persist refreshed OCR FTS text & expiry into Room
                val autoFields = ocr.detectedFields.map { (k, v) -> CustomField(k, v) }
                documentDao.update(
                    doc.copy(
                        ocrMarkdownText = ocr.markdownText.ifBlank { doc.ocrMarkdownText },
                        expiryDate = ocr.detectedExpiryEpochMs ?: doc.expiryDate,
                        statusBadge = computeStatusBadge(ocr.detectedExpiryEpochMs ?: doc.expiryDate).name,
                        customFieldsJson = if (autoFields.isNotEmpty()) json.encodeToString(autoFields) else doc.customFieldsJson,
                        quickViewJson = json.encodeToString(card),
                        modifiedAt = System.currentTimeMillis()
                    )
                )
                card
            } finally {
                bytes.fill(0)
            }
        }

    /**
     * Batch-scans ALREADY-UPLOADED documents (all vault documents or a single folder) using
     * the inbuilt `llamaindex/OCRia-nano` engine, updating each document's OCR FTS index
     * and creating/updating its Quick View Card (preserving any manually added fields).
     */
    suspend fun batchScanDocumentsWithOcria(
        folderId: Long? = null,
        onlyMissingQuickView: Boolean = false,
        fetchFromDriveBytes: (suspend (driveFileId: String) -> ByteArray)? = null,
        onProgress: (current: Int, total: Int, fileName: String) -> Unit = { _, _, _ -> }
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val allDocs = if (folderId != null) {
            documentDao.getByFolderOnce(folderId)
        } else {
            documentDao.getAllActiveOnce()
        }
        val targets = if (onlyMissingQuickView) {
            allDocs.filter { it.quickViewJson.isNullOrBlank() }
        } else {
            allDocs
        }
        var scannedOk = 0
        var skipped = 0
        targets.forEachIndexed { idx, doc ->
            onProgress(idx + 1, targets.size, doc.fileName)
            val hasLocal = !doc.localSafUri.isNullOrBlank() && safStorage.exists(doc.localSafUri)
            if (!hasLocal && (doc.driveFileId.isNullOrBlank() || fetchFromDriveBytes == null)) {
                skipped++
                return@forEachIndexed
            }
            runCatching {
                scanExistingDocumentForQuickView(doc.id, fetchFromDriveBytes)
                scannedOk++
            }.onFailure {
                skipped++
            }
        }
        scannedOk to skipped
    }

    fun isInbuiltOcriaReady(): Boolean = ocrEngine.isInbuiltOcriaReady()

    suspend fun saveDocumentQuickView(docId: Long, card: DocumentQuickViewCard?) {
        val doc = documentDao.getById(docId) ?: return
        val encoded = card?.let { json.encodeToString(it.copy(updatedAt = System.currentTimeMillis())) }
        documentDao.update(doc.copy(quickViewJson = encoded, modifiedAt = System.currentTimeMillis()))
    }

    /**
     * Updates ONLY the user-facing personalized display label (`displayName`) while keeping the
     * backend/storage filename (`fileName` & `.dloc` container) completely untouched.
     * Optionally syncs the Quick View Card title if [syncQuickViewTitle] is true.
     */
    suspend fun updateDocumentDisplayName(
        docId: Long,
        newDisplayName: String?,
        syncQuickViewTitle: Boolean = true
    ) {
        val doc = documentDao.getById(docId) ?: return
        val cleanDisplay = newDisplayName?.trim()?.takeIf { it.isNotEmpty() }
        var updatedQvJson = doc.quickViewJson
        if (syncQuickViewTitle && !updatedQvJson.isNullOrBlank()) {
            parseQuickViewCard(updatedQvJson)?.let { card ->
                val targetTitle = cleanDisplay
                    ?: doc.fileName.substringBeforeLast('.', doc.fileName).replace('_', ' ')
                updatedQvJson = json.encodeToString(
                    card.copy(title = targetTitle, updatedAt = System.currentTimeMillis())
                )
            }
        }
        documentDao.update(
            doc.copy(
                displayName = cleanDisplay,
                quickViewJson = updatedQvJson,
                modifiedAt = System.currentTimeMillis()
            )
        )
    }

    fun parseQuickViewCard(quickViewJson: String?): DocumentQuickViewCard? {
        if (quickViewJson.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<DocumentQuickViewCard>(quickViewJson) }.getOrNull()
    }

    suspend fun importRawDocumentBytes(
        folder: FolderEntity,
        originalFileName: String,
        mimeType: String,
        plaintextBytes: ByteArray,
        slotName: String? = null,
        displayName: String? = null,
        quickViewCard: DocumentQuickViewCard? = null,
        tagIds: Set<Long> = emptySet()
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.preferencesFlow.first()
        val storageMode = runCatching { StorageMode.valueOf(folder.storageMode) }
            .getOrDefault(StorageMode.SERVER_ONLY)
        val shouldEncrypt = EncryptionPolicy.shouldEncrypt(storageMode, folder.localEncryptionEnabled)
        val folderSegments = buildFolderPathSegments(folder)

        val stored = safStorage.writeDocumentFile(
            safTreeUriString = prefs.safTreeUri,
            folderPathSegments = folderSegments,
            originalFileName = originalFileName,
            mimeType = mimeType,
            sourceStream = ByteArrayInputStream(plaintextBytes),
            encrypt = shouldEncrypt
        )

        // On-demand offline OCR & structured extraction (immediately releases ONNX memory)
        val ocrResult = ocrEngine.extractDocumentText(originalFileName, mimeType, plaintextBytes)
        val autoFields = ocrResult.detectedFields.map { (k, v) -> CustomField(k, v) }

        // If caller didn't supply a custom Quick View Card (e.g., ML Kit Scanner, A4 ID Card, Share Sheet)
        // and Quick View is enabled globally, build one automatically from the scanned document content!
        val effectiveQuickViewCard = quickViewCard ?: if (prefs.quickViewEnabled) {
            ocrEngine.buildQuickViewCardFromOcr(
                originalFileName = originalFileName,
                ocr = ocrResult,
                existingCard = null
            )
        } else {
            null
        }

        val status = computeStatusBadge(ocrResult.detectedExpiryEpochMs)
        val isLocalOnly = storageMode == StorageMode.LOCAL_ONLY
        val isOfflinePinned = storageMode == StorageMode.OFFLINE_PINNED || isLocalOnly

        val docEntity = DocumentEntity(
            folderId = folder.id,
            fileName = EncryptionPolicy.stripDlocSuffix(originalFileName),
            displayName = displayName?.trim()?.takeIf { it.isNotEmpty() },
            mimeType = mimeType,
            fileSizeBytes = plaintextBytes.size.toLong(),
            md5Checksum = stored.md5Hex,
            localSafUri = stored.uriString,
            isOfflinePinned = isOfflinePinned,
            isLocalEncrypted = shouldEncrypt,
            statusBadge = status.name,
            expiryDate = ocrResult.detectedExpiryEpochMs,
            ocrMarkdownText = ocrResult.markdownText,
            customFieldsJson = json.encodeToString(autoFields),
            quickViewJson = effectiveQuickViewCard?.let { json.encodeToString(it) },
            slotName = slotName,
            syncState = if (isLocalOnly) SyncState.LOCAL_ONLY.name else SyncState.PENDING_UPLOAD.name,
            modifiedAt = System.currentTimeMillis()
        )
        val newId = documentDao.insert(docEntity)

        // Attach explicitly chosen tags + auto-attach owning Tag if uploaded directly into a Tag Folder
        val effectiveTags = tagIds.toMutableSet()
        tagDao.findByFolderId(folder.id)?.let { owningTag -> effectiveTags.add(owningTag.id) }
        effectiveTags.forEach { tid ->
            tagDao.attachTag(DocumentTagCrossRef(newId, tid))
        }

        if (!isLocalOnly) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "DOCUMENT",
                    entityId = newId,
                    operation = "UPLOAD",
                    stagingUri = stored.uriString
                )
            )
        }

        docEntity.copy(id = newId)
    }

    /**
     * Replaces/Renews an existing document, automatically archiving the old `.dloc` version
     * into `.archive/` and recording a `DocumentVersionEntity`.
     */
    suspend fun replaceDocumentWithVersionHistory(
        existingDocId: Long,
        newUri: Uri
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val existing = documentDao.getById(existingDocId)
            ?: throw IllegalArgumentException("Document not found")
        val folder = folderDao.getFolderById(existing.folderId)
            ?: throw IllegalArgumentException("Folder not found")
        val prefs = prefsRepo.preferencesFlow.first()
        val folderSegments = buildFolderPathSegments(folder)

        val nextVersionNum = versionDao.getLatestVersionNumber(existing.id) + 1
        val archivedName = "v${nextVersionNum}_${EncryptionPolicy.toStoredFileName(existing.fileName, existing.isLocalEncrypted)}"
        val archiveUri = existing.localSafUri?.let { oldUri ->
            safStorage.archiveExistingFile(prefs.safTreeUri, folderSegments, oldUri, archivedName)
        }
        versionDao.insert(
            DocumentVersionEntity(
                documentId = existing.id,
                versionNumber = nextVersionNum,
                archivedFileName = archivedName,
                archiveLocalUri = archiveUri,
                archiveDriveFileId = existing.driveFileId,
                fileSizeBytes = existing.fileSizeBytes
            )
        )

        val newBytes = context.contentResolver.openInputStream(newUri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Cannot read replacement file")
        val newName = resolveDisplayName(newUri) ?: existing.fileName
        val newMime = context.contentResolver.getType(newUri) ?: existing.mimeType
        val storageMode = runCatching { StorageMode.valueOf(folder.storageMode) }
            .getOrDefault(StorageMode.SERVER_ONLY)
        val encrypt = EncryptionPolicy.shouldEncrypt(storageMode, folder.localEncryptionEnabled)

        val stored = safStorage.writeDocumentFile(
            safTreeUriString = prefs.safTreeUri,
            folderPathSegments = folderSegments,
            originalFileName = newName,
            mimeType = newMime,
            sourceStream = ByteArrayInputStream(newBytes),
            encrypt = encrypt
        )

        val ocr = ocrEngine.extractDocumentText(newName, newMime, newBytes)
        val updated = existing.copy(
            fileName = EncryptionPolicy.stripDlocSuffix(newName),
            mimeType = newMime,
            fileSizeBytes = newBytes.size.toLong(),
            md5Checksum = stored.md5Hex,
            localSafUri = stored.uriString,
            isLocalEncrypted = encrypt,
            expiryDate = ocr.detectedExpiryEpochMs ?: existing.expiryDate,
            ocrMarkdownText = ocr.markdownText.ifBlank { existing.ocrMarkdownText },
            syncState = if (storageMode == StorageMode.LOCAL_ONLY) SyncState.LOCAL_ONLY.name else SyncState.PENDING_UPLOAD.name,
            modifiedAt = System.currentTimeMillis()
        )
        documentDao.update(updated)
        if (storageMode != StorageMode.LOCAL_ONLY) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "DOCUMENT",
                    entityId = existing.id,
                    operation = "UPLOAD",
                    stagingUri = stored.uriString
                )
            )
        }
        updated
    }

    /**
     * Reads and decrypts a document strictly in-memory for the built-in in-app viewers, share,
     * print, and OCR:
     * 1. If a local offline copy exists on device -> reads & decrypts directly (100% WITHOUT internet).
     * 2. If Cloud-Only (no local copy available) -> streams from Google Drive strictly in-memory
     *    via [fetchFromDriveBytes] and decrypts in RAM without leaving a permanent local copy behind!
     */
    suspend fun loadDocumentBytesInMemory(
        doc: DocumentEntity,
        fetchFromDriveBytes: (suspend (driveFileId: String) -> ByteArray)? = null
    ): ByteArray = withContext(Dispatchers.IO) {
        val localUri = doc.localSafUri
        if (!localUri.isNullOrBlank() && safStorage.exists(localUri)) {
            return@withContext safStorage.readDecryptedInMemory(localUri, isEncrypted = doc.isLocalEncrypted)
        }

        val driveId = doc.driveFileId
        if (!driveId.isNullOrBlank() && fetchFromDriveBytes != null) {
            val remoteBytes = try {
                fetchFromDriveBytes(driveId)
            } catch (e: Exception) {
                throw IllegalStateException(
                    "Unable to fetch from Google Drive (${e.message ?: "offline"}). Turn ON 'Offline Available' to read without internet."
                )
            }
            return@withContext try {
                if (cryptoEngine.hasDlocMagicHeader(remoteBytes)) {
                    cryptoEngine.decryptBytes(remoteBytes)
                } else {
                    remoteBytes.copyOf()
                }
            } finally {
                remoteBytes.fill(0)
            }
        }

        throw IllegalStateException(
            "No internet connection or local copy found. Turn ON 'Offline Available' when online to read this file without internet."
        )
    }

    /**
     * Toggles Offline Availability on a synced folder:
     * - Turning ON downloads any cloud-only files into the local SAF folder so they work without internet.
     * - Turning OFF deletes ONLY local SAF copies; Google Drive master remains untouched and files
     *   remain readable online by streaming directly in-memory from Drive.
     */
    suspend fun setFolderOfflineMode(
        folderId: Long,
        offlineEnabled: Boolean,
        driveDownloadBytes: (suspend (driveFileId: String) -> ByteArray)? = null
    ) = withContext(Dispatchers.IO) {
        val folder = folderDao.getFolderById(folderId) ?: return@withContext
        if (folder.storageMode == StorageMode.LOCAL_ONLY.name) return@withContext

        val prefs = prefsRepo.preferencesFlow.first()
        val segments = buildFolderPathSegments(folder)
        val newMode = if (offlineEnabled) StorageMode.OFFLINE_PINNED else StorageMode.SERVER_ONLY
        folderDao.update(
            folder.copy(
                storageMode = newMode.name,
                localEncryptionEnabled = true, // ALWAYS locked ON for synced folders
                updatedAt = System.currentTimeMillis()
            )
        )

        if (offlineEnabled) {
            safStorage.ensureLocalFolder(prefs.safTreeUri, segments)
        }

        val docs = documentDao.getByFolderOnce(folderId)
        for (doc in docs) {
            if (!offlineEnabled) {
                // Only remove local SAF copy if safely backed up on Drive
                if (!doc.driveFileId.isNullOrBlank()) {
                    safStorage.deleteLocalFile(doc.localSafUri)
                    documentDao.update(doc.copy(isOfflinePinned = false, localSafUri = null))
                } else {
                    documentDao.update(doc.copy(isOfflinePinned = false))
                }
            } else {
                val hasLocal = !doc.localSafUri.isNullOrBlank() && safStorage.exists(doc.localSafUri)
                if (!hasLocal && !doc.driveFileId.isNullOrBlank() && driveDownloadBytes != null) {
                    runCatching {
                        val remoteBytes = driveDownloadBytes(doc.driveFileId)
                        val stored = safStorage.writeDocumentFile(
                            safTreeUriString = prefs.safTreeUri,
                            folderPathSegments = segments,
                            originalFileName = doc.fileName,
                            mimeType = doc.mimeType,
                            sourceStream = ByteArrayInputStream(remoteBytes),
                            encrypt = !cryptoEngine.hasDlocMagicHeader(remoteBytes)
                        )
                        documentDao.update(
                            doc.copy(
                                localSafUri = stored.uriString,
                                isOfflinePinned = true,
                                isLocalEncrypted = true
                            )
                        )
                    }.onFailure {
                        documentDao.update(doc.copy(isOfflinePinned = true, isLocalEncrypted = true))
                    }
                } else {
                    documentDao.update(doc.copy(isOfflinePinned = true, isLocalEncrypted = true))
                }
            }
        }
        if (!offlineEnabled) {
            safStorage.deleteLocalFolder(prefs.safTreeUri, segments)
        }
    }

    /**
     * Toggles `.dloc` encryption strictly on a Local-Only folder, re-writing existing files
     * between `.dloc` and plain local files safely.
     */
    suspend fun setLocalOnlyFolderEncryption(folderId: Long, encryptEnabled: Boolean) =
        withContext(Dispatchers.IO) {
            val folder = folderDao.getFolderById(folderId) ?: return@withContext
            // Strictly forbidden on Google Drive / synced folders
            if (folder.storageMode != StorageMode.LOCAL_ONLY.name) return@withContext

            val prefs = prefsRepo.preferencesFlow.first()
            val segments = buildFolderPathSegments(folder)
            folderDao.update(
                folder.copy(
                    localEncryptionEnabled = encryptEnabled,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val docs = documentDao.getByFolderOnce(folderId)
            for (doc in docs) {
                val uri = doc.localSafUri ?: continue
                if (doc.isLocalEncrypted == encryptEnabled) continue
                val plaintext = safStorage.readDecryptedInMemory(uri, isEncrypted = doc.isLocalEncrypted)
                val rewritten = safStorage.writeDocumentFile(
                    safTreeUriString = prefs.safTreeUri,
                    folderPathSegments = segments,
                    originalFileName = doc.fileName,
                    mimeType = doc.mimeType,
                    sourceStream = ByteArrayInputStream(plaintext),
                    encrypt = encryptEnabled
                )
                safStorage.deleteLocalFile(uri)
                documentDao.update(
                    doc.copy(
                        localSafUri = rewritten.uriString,
                        isLocalEncrypted = encryptEnabled,
                        md5Checksum = rewritten.md5Hex
                    )
                )
            }
        }

    suspend fun updateFolderMetadata(
        folderId: Long,
        quickFields: List<QuickMetadataField>,
        contactsAndNotes: ContactsAndNotes
    ) {
        val folder = folderDao.getFolderById(folderId) ?: return
        folderDao.update(
            folder.copy(
                quickMetadataJson = json.encodeToString(quickFields),
                contactsNotesJson = json.encodeToString(contactsAndNotes),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleFavorite(docId: Long) {
        val doc = documentDao.getById(docId) ?: return
        documentDao.update(doc.copy(isFavorite = !doc.isFavorite))
    }

    suspend fun updateDocumentDetails(
        docId: Long,
        newName: String? = null,
        expiryDate: Long? = null,
        statusBadge: DocumentStatusBadge? = null,
        customFields: List<CustomField>? = null
    ) {
        val doc = documentDao.getById(docId) ?: return
        val resolvedExpiry = expiryDate ?: doc.expiryDate
        val resolvedName = newName?.takeIf { it.isNotBlank() }?.let { EncryptionPolicy.stripDlocSuffix(it) }
            ?: doc.fileName
        val updatedLocalUri = if (resolvedName != doc.fileName && !doc.localSafUri.isNullOrBlank()) {
            val newStored = EncryptionPolicy.toStoredFileName(resolvedName, doc.isLocalEncrypted)
            safStorage.renameLocalFile(doc.localSafUri, newStored)
        } else {
            doc.localSafUri
        }
        documentDao.update(
            doc.copy(
                fileName = resolvedName,
                localSafUri = updatedLocalUri,
                expiryDate = resolvedExpiry,
                statusBadge = (statusBadge ?: computeStatusBadge(resolvedExpiry)).name,
                customFieldsJson = customFields?.let { json.encodeToString(it) } ?: doc.customFieldsJson,
                modifiedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun attachTag(docId: Long, tagName: String) {
        val clean = tagName.trim().removePrefix("#")
        if (clean.isBlank()) return
        val existing = tagDao.findByName(clean)
        val tagId = existing?.id ?: tagDao.insertTag(TagEntity(name = clean))
        tagDao.attachTag(DocumentTagCrossRef(docId, tagId))
    }

    suspend fun softDeleteDocument(docId: Long) {
        val doc = documentDao.getById(docId)
        if (doc != null && !doc.localSafUri.isNullOrBlank()) {
            // Also delete the local storage copy immediately so local storage mirrors deletions
            safStorage.deleteLocalFile(doc.localSafUri)
            documentDao.update(doc.copy(localSafUri = null, isOfflinePinned = false))
        }
        documentDao.softDelete(docId)
        if (doc != null && !doc.driveFileId.isNullOrBlank()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "DOCUMENT",
                    entityId = doc.id,
                    operation = "TRASH_DRIVE",
                    stagingUri = doc.driveFileId
                )
            )
        }
    }

    suspend fun restoreDocument(docId: Long) {
        val doc = documentDao.getById(docId)
        documentDao.restore(docId)
        if (doc != null && !doc.driveFileId.isNullOrBlank()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "DOCUMENT",
                    entityId = doc.id,
                    operation = "RESTORE_DRIVE",
                    stagingUri = doc.driveFileId
                )
            )
        }
    }

    suspend fun permanentlyDeleteDocument(doc: DocumentEntity) {
        if (!doc.driveFileId.isNullOrBlank()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "DOCUMENT",
                    entityId = doc.id,
                    operation = "DELETE_DRIVE_PERMANENT",
                    stagingUri = doc.driveFileId
                )
            )
        }
        safStorage.deleteLocalFile(doc.localSafUri)
        documentDao.deletePermanent(doc)
    }

    suspend fun resolveConflictKeepLocal(docId: Long) {
        val doc = documentDao.getById(docId) ?: return
        documentDao.update(doc.copy(syncState = SyncState.PENDING_UPLOAD.name, conflictRemoteDriveId = null))
        syncQueueDao.enqueue(
            SyncQueueEntity(
                entityType = "DOCUMENT",
                entityId = docId,
                operation = "UPLOAD",
                stagingUri = doc.localSafUri
            )
        )
    }

    suspend fun resolveConflictKeepServer(docId: Long) {
        val doc = documentDao.getById(docId) ?: return
        documentDao.update(doc.copy(syncState = SyncState.SYNCED.name, conflictRemoteDriveId = null))
    }

    suspend fun resolveConflictKeepBoth(docId: Long) {
        val doc = documentDao.getById(docId) ?: return
        documentDao.update(doc.copy(syncState = SyncState.SYNCED.name, conflictRemoteDriveId = null))
    }

    private suspend fun buildFolderPathSegments(folder: FolderEntity): List<String> {
        val path = mutableListOf(folder.name)
        var parentId = folder.parentId
        var guard = 0
        while (parentId != null && guard++ < 16) {
            val parent = folderDao.getFolderById(parentId) ?: break
            path.add(0, parent.name)
            parentId = parent.parentId
        }
        return path
    }

    private fun applyAutoNaming(folderName: String, slotName: String, rawFileName: String): String {
        val ext = EncryptionPolicy.extractOriginalExtension(rawFileName)
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val cleanFolder = folderName.replace(Regex("[^A-Za-z0-9]"), "")
        val cleanSlot = slotName.replace(Regex("[^A-Za-z0-9]"), "_")
        return if (ext.isNotEmpty()) "${cleanFolder}_${cleanSlot}_${year}.$ext"
        else "${cleanFolder}_${cleanSlot}_${year}"
    }

    private fun computeStatusBadge(expiryMillis: Long?): DocumentStatusBadge {
        if (expiryMillis == null) return DocumentStatusBadge.VALID
        val daysLeft = TimeUnit.MILLISECONDS.toDays(expiryMillis - System.currentTimeMillis())
        return when {
            daysLeft < 0 -> DocumentStatusBadge.EXPIRED
            daysLeft <= 30 -> DocumentStatusBadge.EXPIRES_SOON
            else -> DocumentStatusBadge.VALID
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }
}
