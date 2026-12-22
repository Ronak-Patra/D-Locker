package com.dlocker.app.security

import com.dlocker.app.data.model.StorageMode

/**
 * Enforces D Locker v1.5.1 Strict Encryption & Original Format Preservation Policy:
 *
 * 1. Google Drive (Server-Master): ALWAYS encrypted as `.dloc` (cannot be turned off).
 * 2. Synced Offline Copies (SAF Mirror): ALWAYS encrypted as `.dloc` (cannot be turned off).
 * 3. Local-Only Folders: Encrypted as `.dloc` by default; optional toggle OFF restricted
 *    strictly to LOCAL_ONLY folders.
 * 4. Original Format Preservation: Every uploaded/imported file retains its exact original
 *    extension before `.dloc` (e.g., `Statement.xlsx` -> `Statement.xlsx.dloc`).
 */
object EncryptionPolicy {

    const val DLOC_EXTENSION = ".dloc"

    /**
     * Resolves whether encryption MUST be active for a given folder's storage mode.
     */
    fun isEncryptionMandatory(storageMode: StorageMode): Boolean = when (storageMode) {
        StorageMode.SERVER_ONLY,
        StorageMode.OFFLINE_PINNED -> true
        StorageMode.LOCAL_ONLY -> false
    }

    /**
     * Resolves the effective encryption state for a folder/file.
     * Cloud and Synced-Offline copies ALWAYS return true regardless of user flag.
     */
    fun shouldEncrypt(storageMode: StorageMode, localOnlyToggleEnabled: Boolean): Boolean {
        return if (isEncryptionMandatory(storageMode)) {
            true
        } else {
            localOnlyToggleEnabled
        }
    }

    /**
     * Returns the on-disk / Drive filename preserving the exact original extension.
     * Example: `RC_Book.pdf` -> `RC_Book.pdf.dloc` when encrypted, `RC_Book.pdf` when plain.
     */
    fun toStoredFileName(originalFileName: String, encrypted: Boolean): String {
        val cleanOriginal = stripDlocSuffix(originalFileName)
        return if (encrypted) "$cleanOriginal$DLOC_EXTENSION" else cleanOriginal
    }

    /**
     * Restores the exact original filename and extension from a `.dloc` container name.
     */
    fun stripDlocSuffix(fileName: String): String {
        return if (fileName.endsWith(DLOC_EXTENSION, ignoreCase = true)) {
            fileName.dropLast(DLOC_EXTENSION.length)
        } else {
            fileName
        }
    }

    /**
     * Extracts the original lowercase file extension (e.g., "pdf", "xlsx", "docx", "jpg")
     * even if the filename ends with `.dloc`.
     */
    fun extractOriginalExtension(fileName: String): String {
        val original = stripDlocSuffix(fileName)
        val dotIdx = original.lastIndexOf('.')
        return if (dotIdx in 1 until original.lastIndex) {
            original.substring(dotIdx + 1).lowercase()
        } else {
            ""
        }
    }

    fun isDlocFileName(fileName: String): Boolean =
        fileName.endsWith(DLOC_EXTENSION, ignoreCase = true)
}
