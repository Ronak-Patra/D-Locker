package com.dlocker.app.data.storage

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.dlocker.app.security.DlocCryptoEngine
import com.dlocker.app.security.EncryptionPolicy
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Manages local SAF (`ACTION_OPEN_DOCUMENT_TREE`) mirror files and app-private encrypted vault
 * storage/staging.
 *
 * Key guarantees:
 * - Always preserves exact original filename & extension before `.dloc` (e.g. `Statement.xlsx.dloc`).
 * - Cloud-synced offline files ALWAYS use `.dloc` encryption.
 * - Reading a `.dloc` file decrypts strictly in-memory so plaintext never touches external disk.
 * - Turning Offline Mode OFF deletes ONLY the local `.dloc` file; Google Drive master stays untouched.
 */
class SafStorageManager(
    private val context: Context,
    private val cryptoEngine: DlocCryptoEngine
) {

    private val internalVaultRoot: File
        get() = File(context.filesDir, "vault_storage").apply { mkdirs() }

    private val pendingStagingRoot: File
        get() = File(context.filesDir, "pending_upload_staging").apply { mkdirs() }

    /**
     * Writes an incoming file stream into the user's selected SAF folder (or private app vault
     * fallback if SAF hasn't been configured yet), encrypting to `.dloc` when [encrypt] is true.
     *
     * Original format & extension are always preserved.
     */
    fun writeDocumentFile(
        safTreeUriString: String?,
        folderPathSegments: List<String>,
        originalFileName: String,
        mimeType: String,
        sourceStream: InputStream,
        encrypt: Boolean
    ): StoredFileResult {
        val storedName = EncryptionPolicy.toStoredFileName(originalFileName, encrypt)
        val storedMime = if (encrypt) "application/octet-stream" else mimeType

        if (!safTreeUriString.isNullOrBlank()) {
            val treeUri = Uri.parse(safTreeUriString)
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            if (rootDoc != null && rootDoc.canWrite()) {
                val targetDir = resolveOrCreateSafDir(rootDoc, folderPathSegments)
                targetDir.findFile(storedName)?.delete()
                val created = targetDir.createFile(storedMime, storedName)
                    ?: throw IllegalStateException("Unable to create SAF file: $storedName")

                val result = context.contentResolver.openOutputStream(created.uri, "w")?.use { out ->
                    writeMaybeEncrypted(sourceStream, out, encrypt)
                } ?: throw IllegalStateException("Cannot open SAF output stream for $storedName")

                return StoredFileResult(
                    uriString = created.uri.toString(),
                    storedFileName = storedName,
                    sizeBytes = result.sizeBytes,
                    md5Hex = result.md5Hex
                )
            }
        }

        // Private app-sandbox vault fallback (used before user selects a custom SAF folder)
        val dir = resolveOrCreateInternalDir(internalVaultRoot, folderPathSegments)
        val outFile = File(dir, storedName)
        val result = FileOutputStream(outFile).use { out ->
            writeMaybeEncrypted(sourceStream, out, encrypt)
        }
        return StoredFileResult(
            uriString = Uri.fromFile(outFile).toString(),
            storedFileName = storedName,
            sizeBytes = result.sizeBytes,
            md5Hex = result.md5Hex
        )
    }

    /**
     * Writes an encrypted `.dloc` file into the temporary Pending Upload Staging area
     * when uploading directly to Google Drive (so Server-Only folders keep zero permanent local copy).
     */
    fun writePendingUploadStaging(
        originalFileName: String,
        sourceStream: InputStream
    ): StoredFileResult {
        val storedName = "${System.currentTimeMillis()}_${EncryptionPolicy.toStoredFileName(originalFileName, true)}"
        val outFile = File(pendingStagingRoot, storedName)
        val result = FileOutputStream(outFile).use { out ->
            writeMaybeEncrypted(sourceStream, out, encrypt = true)
        }
        return StoredFileResult(
            uriString = Uri.fromFile(outFile).toString(),
            storedFileName = storedName,
            sizeBytes = result.sizeBytes,
            md5Hex = result.md5Hex
        )
    }

    /**
     * Reads raw bytes of a stored document (encrypted `.dloc` or plain local-only file)
     * and decrypts strictly in-memory when encrypted.
     * Zero plaintext bytes are ever written to disk.
     */
    fun readDecryptedInMemory(uriString: String, isEncrypted: Boolean): ByteArray {
        val inputStream = openInputStream(uriString)
            ?: throw IllegalStateException("Local file not found: $uriString")
        return inputStream.use { rawIn ->
            if (isEncrypted) {
                val out = ByteArrayOutputStream()
                cryptoEngine.decryptStream(rawIn, out)
                out.toByteArray()
            } else {
                rawIn.readBytes()
            }
        }
    }

    fun openRawInputStream(uriString: String): InputStream? = openInputStream(uriString)

    /**
     * Archives an existing version into the folder's `.archive/` directory before replacing/renewing.
     */
    fun archiveExistingFile(
        safTreeUriString: String?,
        folderPathSegments: List<String>,
        existingUriString: String,
        archivedFileName: String
    ): String? {
        val input = openInputStream(existingUriString) ?: return null
        val archiveSegments = folderPathSegments + ".archive"
        return input.use { src ->
            if (!safTreeUriString.isNullOrBlank()) {
                val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(safTreeUriString))
                if (rootDoc != null && rootDoc.canWrite()) {
                    val archiveDir = resolveOrCreateSafDir(rootDoc, archiveSegments)
                    val target = archiveDir.createFile("application/octet-stream", archivedFileName)
                    if (target != null) {
                        context.contentResolver.openOutputStream(target.uri, "w")?.use { out ->
                            src.copyTo(out)
                        }
                        return@use target.uri.toString()
                    }
                }
            }
            val dir = resolveOrCreateInternalDir(internalVaultRoot, archiveSegments)
            val file = File(dir, archivedFileName)
            FileOutputStream(file).use { out -> src.copyTo(out) }
            Uri.fromFile(file).toString()
        }
    }

    /**
     * Ensures a matching local directory exists in the selected SAF folder (and internal fallback).
     */
    fun ensureLocalFolder(
        safTreeUriString: String?,
        folderPathSegments: List<String>
    ) {
        if (folderPathSegments.isEmpty()) return
        runCatching {
            if (!safTreeUriString.isNullOrBlank()) {
                val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(safTreeUriString))
                if (rootDoc != null && rootDoc.canWrite()) {
                    resolveOrCreateSafDir(rootDoc, folderPathSegments)
                    return
                }
            }
            resolveOrCreateInternalDir(internalVaultRoot, folderPathSegments)
        }
    }

    /**
     * Renames a local directory in SAF and/or app-private vault storage so local folders
     * stay strictly mirrored with Drive/app folder renames.
     */
    fun renameLocalFolder(
        safTreeUriString: String?,
        oldPathSegments: List<String>,
        newFolderName: String
    ): Boolean {
        if (oldPathSegments.isEmpty()) return false
        val cleanNew = sanitizeSegment(newFolderName)
        var changed = false

        if (!safTreeUriString.isNullOrBlank()) {
            runCatching {
                val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(safTreeUriString))
                val targetDir = rootDoc?.let { findExistingSafDir(it, oldPathSegments) }
                if (targetDir != null && targetDir.isDirectory) {
                    if (targetDir.renameTo(cleanNew)) changed = true
                }
            }
        }

        runCatching {
            val oldInternal = findExistingInternalDir(internalVaultRoot, oldPathSegments)
            if (oldInternal != null && oldInternal.exists() && oldInternal.isDirectory) {
                val renamedInternal = File(oldInternal.parentFile, cleanNew)
                if (oldInternal.absolutePath != renamedInternal.absolutePath) {
                    if (oldInternal.renameTo(renamedInternal)) changed = true
                }
            }
        }
        return changed
    }

    /**
     * Deletes a local folder and all its nested files/subfolders from BOTH the selected SAF
     * directory and app-private vault storage.
     */
    fun deleteLocalFolder(
        safTreeUriString: String?,
        folderPathSegments: List<String>
    ): Boolean {
        if (folderPathSegments.isEmpty()) return false
        var deleted = false

        if (!safTreeUriString.isNullOrBlank()) {
            runCatching {
                val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(safTreeUriString))
                val targetDir = rootDoc?.let { findExistingSafDir(it, folderPathSegments) }
                if (targetDir != null && targetDir.exists()) {
                    if (targetDir.delete()) deleted = true
                }
            }
        }

        runCatching {
            val internalDir = findExistingInternalDir(internalVaultRoot, folderPathSegments)
            if (internalDir != null && internalDir.exists()) {
                if (internalDir.deleteRecursively()) deleted = true
            }
        }
        return deleted
    }

    /**
     * Renames an individual local file on disk / SAF when a document filename changes.
     */
    fun renameLocalFile(uriString: String?, newStoredFileName: String): String? {
        if (uriString.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val oldFile = File(uri.path ?: return null)
                if (!oldFile.exists()) return null
                val newFile = File(oldFile.parentFile, newStoredFileName)
                if (oldFile.renameTo(newFile)) Uri.fromFile(newFile).toString() else uriString
            } else {
                val docFile = DocumentFile.fromSingleUri(context, uri) ?: return null
                if (docFile.renameTo(newStoredFileName)) docFile.uri.toString() else uriString
            }
        }.getOrDefault(uriString)
    }

    /**
     * Recomputes the internal `file://` URI if a file sits inside a renamed internal directory.
     */
    fun remapInternalUriAfterFolderRename(
        uriString: String?,
        oldPathSegments: List<String>,
        newFolderName: String
    ): String? {
        if (uriString.isNullOrBlank() || oldPathSegments.isEmpty()) return uriString
        val uri = Uri.parse(uriString)
        if (uri.scheme != "file") return uriString
        val oldDir = oldPathSegments.fold(internalVaultRoot) { acc, seg -> File(acc, sanitizeSegment(seg)) }
        val newSegments = oldPathSegments.dropLast(1) + sanitizeSegment(newFolderName)
        val newDir = newSegments.fold(internalVaultRoot) { acc, seg -> File(acc, sanitizeSegment(seg)) }
        val oldPath = uri.path ?: return uriString
        val oldPrefix = oldDir.absolutePath
        return if (oldPath == oldPrefix || oldPath.startsWith(oldPrefix + File.separator)) {
            val updatedPath = newDir.absolutePath + oldPath.removePrefix(oldPrefix)
            Uri.fromFile(File(updatedPath)).toString()
        } else {
            uriString
        }
    }

    /**
     * Deletes a local SAF or private file (used when toggling Offline Mode OFF or purging trash).
     */
    fun deleteLocalFile(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                File(uri.path ?: return false).delete()
            } else {
                DocumentFile.fromSingleUri(context, uri)?.delete() ?: false
            }
        }.getOrDefault(false)
    }

    fun exists(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                File(uri.path ?: return false).exists()
            } else {
                DocumentFile.fromSingleUri(context, uri)?.exists() ?: false
            }
        }.getOrDefault(false)
    }

    private fun openInputStream(uriString: String): InputStream? {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == "file") {
            val f = File(uri.path ?: return null)
            if (f.exists()) FileInputStream(f) else null
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }

    private fun writeMaybeEncrypted(
        input: InputStream,
        output: OutputStream,
        encrypt: Boolean
    ): WriteMetrics {
        return if (encrypt) {
            val res = cryptoEngine.encryptStream(input, output)
            WriteMetrics(res.encryptedSizeBytes, res.encryptedMd5Hex)
        } else {
            val md5 = java.security.MessageDigest.getInstance("MD5")
            val buf = ByteArray(64 * 1024)
            var total = 0L
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                output.write(buf, 0, read)
                md5.update(buf, 0, read)
                total += read
            }
            output.flush()
            WriteMetrics(total, md5.digest().joinToString("") { "%02x".format(it) })
        }
    }

    private fun resolveOrCreateSafDir(root: DocumentFile, segments: List<String>): DocumentFile {
        var current = root
        for (rawSegment in segments) {
            val clean = sanitizeSegment(rawSegment)
            val existing = current.findFile(clean)
            current = if (existing != null && existing.isDirectory) {
                existing
            } else {
                current.createDirectory(clean)
                    ?: throw IllegalStateException("Cannot create SAF subdirectory: $clean")
            }
        }
        return current
    }

    private fun findExistingSafDir(root: DocumentFile, segments: List<String>): DocumentFile? {
        var current: DocumentFile = root
        for (rawSegment in segments) {
            val clean = sanitizeSegment(rawSegment)
            val next = current.findFile(clean) ?: return null
            if (!next.isDirectory) return null
            current = next
        }
        return current
    }

    private fun findExistingInternalDir(root: File, segments: List<String>): File? {
        var current = root
        for (rawSegment in segments) {
            val next = File(current, sanitizeSegment(rawSegment))
            if (!next.exists() || !next.isDirectory) return null
            current = next
        }
        return current
    }

    private fun resolveOrCreateInternalDir(root: File, segments: List<String>): File {
        var current = root
        for (rawSegment in segments) {
            current = File(current, sanitizeSegment(rawSegment)).apply { mkdirs() }
        }
        return current
    }

    private fun sanitizeSegment(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "Vault" }

    private data class WriteMetrics(val sizeBytes: Long, val md5Hex: String)

    data class StoredFileResult(
        val uriString: String,
        val storedFileName: String,
        val sizeBytes: Long,
        val md5Hex: String
    )
}
