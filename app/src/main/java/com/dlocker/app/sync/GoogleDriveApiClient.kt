package com.dlocker.app.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@Serializable
data class DriveFileMetadata(
    val id: String,
    val name: String,
    val mimeType: String = "",
    val size: String? = null,
    val md5Checksum: String? = null,
    val createdTime: String? = null,
    val modifiedTime: String? = null,
    val parents: List<String> = emptyList(),
    val trashed: Boolean = false
)

@Serializable
data class DriveFileListResponse(
    val files: List<DriveFileMetadata> = emptyList(),
    val nextPageToken: String? = null
)

@Serializable
data class DriveChangeItem(
    val fileId: String? = null,
    val removed: Boolean = false,
    val file: DriveFileMetadata? = null
)

@Serializable
data class DriveChangesResponse(
    val changes: List<DriveChangeItem> = emptyList(),
    val nextPageToken: String? = null,
    val newStartPageToken: String? = null
)

/**
 * Direct Google Drive REST API v3 client built on OkHttp + OAuth2 Bearer Token.
 *
 * Single-Folder Architecture Guarantee:
 * - Uses strictly ONE canonical folder named `D-Locker` in Google Drive.
 * - Regardless of how many phones or users log into the same Google account, every device
 *   deterministically resolves the exact same oldest `D-Locker` folder (`orderBy=createdTime asc`),
 *   creating it ONLY if no `D-Locker` folder exists yet.
 * - ALL encrypted `.dloc` files are saved directly inside that ONE `D-Locker` folder.
 */
class GoogleDriveApiClient {

    companion object {
        private const val DRIVE_BASE = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private const val USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo"
        const val ROOT_FOLDER_NAME = "D-Locker"
        const val FOLDER_MIME = "application/vnd.google-apps.folder"
        const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val OCTET_MEDIA = "application/octet-stream".toMediaType()
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    /**
     * Fetches the verified Google account email using the OAuth2 access token.
     */
    suspend fun fetchSignedInUserEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(USERINFO_URL)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val obj = json.decodeFromString<JsonObject>(resp.body?.string().orEmpty())
                obj["email"]?.jsonPrimitive?.content
            }
        }.getOrNull()
    }

    /**
     * Finds or creates the SINGLE canonical `D-Locker` folder in Google Drive.
     *
     * Multi-device race protection:
     * 1. Queries all non-trashed folders named `D-Locker` ordered by `createdTime asc`.
     * 2. Always returns the earliest canonical folder so every device logged into this account
     *    (or sharing this folder) uses the exact same single `D-Locker` folder.
     * 3. Creates `D-Locker` in My Drive root ONLY when none exists, then re-verifies with
     *    `createdTime asc` so simultaneous logins across multiple phones still converge on ONE folder.
     */
    suspend fun findOrCreateCanonicalDLockerFolder(accessToken: String): DriveFileMetadata =
        withContext(Dispatchers.IO) {
            val query = "name = '$ROOT_FOLDER_NAME' and mimeType = '$FOLDER_MIME' and trashed = false"
            val existing = searchFiles(accessToken, query, orderBy = "createdTime asc")
            if (existing.isNotEmpty()) {
                return@withContext pickCanonicalDLockerFolder(existing)
            }

            val created = createRootFolder(accessToken, ROOT_FOLDER_NAME)
            // Post-create convergence check against simultaneous multi-phone creation
            val verified = searchFiles(accessToken, query, orderBy = "createdTime asc")
            if (verified.isNotEmpty()) pickCanonicalDLockerFolder(verified) else created
        }

    /**
     * Pure deterministic selector choosing the single canonical `D-Locker` folder across devices.
     */
    fun pickCanonicalDLockerFolder(candidates: List<DriveFileMetadata>): DriveFileMetadata {
        require(candidates.isNotEmpty()) { "Candidates list must not be empty" }
        return candidates
            .sortedWith(compareBy<DriveFileMetadata> { it.createdTime ?: "9999" }.thenBy { it.id })
            .first()
    }

    /**
     * Lists all non-trashed files stored directly inside the single `D-Locker` folder.
     */
    suspend fun listFilesInCanonicalFolder(
        accessToken: String,
        dLockerFolderId: String
    ): List<DriveFileMetadata> = withContext(Dispatchers.IO) {
        val query = "'$dLockerFolderId' in parents and mimeType != '$FOLDER_MIME' and trashed = false"
        searchFiles(accessToken, query, orderBy = "modifiedTime desc")
    }

    /**
     * Grants editor access on the canonical `D-Locker` folder to another Gmail account.
     */
    suspend fun shareFolderWithEmail(
        accessToken: String,
        folderId: String,
        targetEmail: String
    ): Boolean = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("type", "user")
            put("role", "writer")
            put("emailAddress", targetEmail.trim())
        }.toString().toRequestBody(JSON_MEDIA)

        val request = Request.Builder()
            .url("$DRIVE_BASE/files/$folderId/permissions")
            .header("Authorization", "Bearer $accessToken")
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { it.isSuccessful }
    }

    /**
     * Finds or creates a deterministic subfolder inside [parentDriveFolderId] (e.g., `D-Locker/vijay`).
     * Uses `orderBy=createdTime asc` so multiple devices always converge onto the single canonical subfolder.
     */
    suspend fun findOrCreateSubfolder(
        accessToken: String,
        folderName: String,
        parentDriveFolderId: String
    ): DriveFileMetadata = withContext(Dispatchers.IO) {
        val cleanName = folderName.trim().ifBlank { "Vault" }
        val escaped = cleanName.replace("\\", "\\\\").replace("'", "\\'")
        val query = "name = '$escaped' and '$parentDriveFolderId' in parents and mimeType = '$FOLDER_MIME' and trashed = false"
        val existing = searchFiles(accessToken, query, orderBy = "createdTime asc")
        if (existing.isNotEmpty()) {
            return@withContext pickCanonicalDLockerFolder(existing)
        }
        val created = createFolderInParent(accessToken, cleanName, parentDriveFolderId)
        val verified = searchFiles(accessToken, query, orderBy = "createdTime asc")
        if (verified.isNotEmpty()) pickCanonicalDLockerFolder(verified) else created
    }

    /**
     * Lists all non-trashed children (both subfolders and files) directly inside [folderId].
     */
    suspend fun listChildrenInFolder(
        accessToken: String,
        folderId: String
    ): List<DriveFileMetadata> = withContext(Dispatchers.IO) {
        val query = "'$folderId' in parents and trashed = false"
        searchFiles(accessToken, query, orderBy = "modifiedTime desc")
    }

    /**
     * Renames a folder or file in Google Drive.
     */
    suspend fun renameFileOrFolder(
        accessToken: String,
        driveFileId: String,
        newName: String
    ): Boolean = withContext(Dispatchers.IO) {
        val body = buildJsonObject { put("name", newName.trim()) }
            .toString()
            .toRequestBody(JSON_MEDIA)
        val request = Request.Builder()
            .url("$DRIVE_BASE/files/$driveFileId")
            .header("Authorization", "Bearer $accessToken")
            .patch(body)
            .build()
        httpClient.newCall(request).execute().use { it.isSuccessful }
    }

    /**
     * Moves an existing Google Drive file into [newParentFolderId], removing its old parent(s).
     */
    suspend fun moveFileToFolder(
        accessToken: String,
        driveFileId: String,
        newParentFolderId: String
    ): Boolean = withContext(Dispatchers.IO) {
        val meta = runCatching { getFileMetadata(accessToken, driveFileId) }.getOrNull()
        val oldParents = meta?.parents.orEmpty().filter { it != newParentFolderId }.joinToString(",")
        val removePart = if (oldParents.isNotBlank()) "&removeParents=${URLEncoder.encode(oldParents, "UTF-8")}" else ""
        val url = "$DRIVE_BASE/files/$driveFileId?addParents=${URLEncoder.encode(newParentFolderId, "UTF-8")}$removePart"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .patch("{}".toRequestBody(JSON_MEDIA))
            .build()
        httpClient.newCall(request).execute().use { it.isSuccessful }
    }

    /**
     * Moves a file or folder (including all nested contents) to Google Drive Trash so it
     * immediately disappears from `My Drive / D-Locker/...` while remaining recoverable for 30 days.
     * Treats HTTP 404 (already deleted) as success.
     */
    suspend fun trashFileOrFolder(
        accessToken: String,
        driveFileId: String
    ): Boolean = setTrashedState(accessToken, driveFileId, trashed = true)

    /**
     * Restores a previously trashed file or folder from Google Drive Trash back into `D-Locker`.
     */
    suspend fun untrashFileOrFolder(
        accessToken: String,
        driveFileId: String
    ): Boolean = setTrashedState(accessToken, driveFileId, trashed = false)

    private suspend fun setTrashedState(
        accessToken: String,
        driveFileId: String,
        trashed: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val body = buildJsonObject { put("trashed", trashed) }
            .toString()
            .toRequestBody(JSON_MEDIA)
        val request = Request.Builder()
            .url("$DRIVE_BASE/files/$driveFileId")
            .header("Authorization", "Bearer $accessToken")
            .patch(body)
            .build()
        httpClient.newCall(request).execute().use { resp ->
            if (resp.isSuccessful || (trashed && resp.code == 404)) true
            else throw IOException("Drive setTrashed($trashed) failed: HTTP ${resp.code}")
        }
    }

    /**
     * Permanently deletes a file or folder (and all its contents) from Google Drive.
     * Treats HTTP 404 (already deleted) as success.
     */
    suspend fun deleteFileOrFolderPermanently(
        accessToken: String,
        driveFileId: String
    ): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$DRIVE_BASE/files/$driveFileId")
            .header("Authorization", "Bearer $accessToken")
            .delete()
            .build()
        httpClient.newCall(request).execute().use { resp ->
            if (resp.isSuccessful || resp.code == 404) true
            else throw IOException("Drive permanent delete failed: HTTP ${resp.code}")
        }
    }

    private suspend fun createRootFolder(
        accessToken: String,
        name: String
    ): DriveFileMetadata = createFolderInParent(accessToken, name, "root")

    private suspend fun createFolderInParent(
        accessToken: String,
        name: String,
        parentId: String
    ): DriveFileMetadata = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("name", name)
            put("mimeType", FOLDER_MIME)
            put("parents", buildJsonArray { add(JsonPrimitive(parentId)) })
        }
        val request = Request.Builder()
            .url("$DRIVE_BASE/files?fields=id,name,mimeType,parents,createdTime,modifiedTime")
            .header("Authorization", "Bearer $accessToken")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Drive createFolder failed: HTTP ${resp.code}")
            json.decodeFromString(resp.body?.string().orEmpty())
        }
    }

    /**
     * Uploads an encrypted `.dloc` file directly inside the single canonical `D-Locker` folder.
     */
    suspend fun uploadEncryptedDlocFile(
        accessToken: String,
        dlocFileName: String,
        canonicalDLockerFolderId: String,
        encryptedDlocBytes: ByteArray,
        existingDriveFileId: String? = null
    ): DriveFileMetadata = withContext(Dispatchers.IO) {
        val metadataJson = buildJsonObject {
            put("name", dlocFileName)
            if (existingDriveFileId == null) {
                put("parents", buildJsonArray {
                    add(JsonPrimitive(canonicalDLockerFolderId))
                })
            }
        }.toString()

        val multipart = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadataJson.toRequestBody(JSON_MEDIA))
            .addPart(encryptedDlocBytes.toRequestBody(OCTET_MEDIA))
            .build()

        val url = if (existingDriveFileId != null) {
            "$UPLOAD_BASE/files/$existingDriveFileId?uploadType=multipart&fields=id,name,mimeType,size,md5Checksum,createdTime,modifiedTime,parents"
        } else {
            "$UPLOAD_BASE/files?uploadType=multipart&fields=id,name,mimeType,size,md5Checksum,createdTime,modifiedTime,parents"
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")

        val request = if (existingDriveFileId != null) {
            reqBuilder.patch(multipart).build()
        } else {
            reqBuilder.post(multipart).build()
        }

        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Drive upload failed: HTTP ${resp.code}")
            json.decodeFromString(resp.body?.string().orEmpty())
        }
    }

    suspend fun downloadFileBytes(accessToken: String, driveFileId: String): ByteArray =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$DRIVE_BASE/files/$driveFileId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Drive download failed: HTTP ${resp.code}")
                resp.body?.bytes() ?: ByteArray(0)
            }
        }

    suspend fun getFileMetadata(accessToken: String, driveFileId: String): DriveFileMetadata =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$DRIVE_BASE/files/$driveFileId?fields=id,name,mimeType,size,md5Checksum,createdTime,modifiedTime,parents,trashed")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Drive metadata fetch failed: HTTP ${resp.code}")
                json.decodeFromString(resp.body?.string().orEmpty())
            }
        }

    suspend fun getStartPageToken(accessToken: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$DRIVE_BASE/changes/startPageToken")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Drive startPageToken failed: HTTP ${resp.code}")
            val obj = json.decodeFromString<JsonObject>(resp.body?.string().orEmpty())
            obj["startPageToken"]?.jsonPrimitive?.content ?: "1"
        }
    }

    suspend fun listChanges(accessToken: String, pageToken: String): DriveChangesResponse =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(pageToken, "UTF-8")
            val fields = URLEncoder.encode(
                "nextPageToken,newStartPageToken,changes(fileId,removed,file(id,name,mimeType,size,md5Checksum,createdTime,modifiedTime,parents,trashed))",
                "UTF-8"
            )
            val request = Request.Builder()
                .url("$DRIVE_BASE/changes?pageToken=$encoded&fields=$fields&includeRemoved=true")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Drive changes.list failed: HTTP ${resp.code}")
                json.decodeFromString(resp.body?.string().orEmpty())
            }
        }

    suspend fun searchFiles(
        accessToken: String,
        query: String,
        orderBy: String? = null
    ): List<DriveFileMetadata> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query, "UTF-8")
        val fields = URLEncoder.encode(
            "files(id,name,mimeType,size,md5Checksum,createdTime,modifiedTime,parents,trashed)",
            "UTF-8"
        )
        val orderParam = if (!orderBy.isNullOrBlank()) {
            "&orderBy=${URLEncoder.encode(orderBy, "UTF-8")}"
        } else {
            ""
        }
        val request = Request.Builder()
            .url("$DRIVE_BASE/files?q=$q&fields=$fields$orderParam")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Drive search failed: HTTP ${resp.code}")
            val parsed = json.decodeFromString<DriveFileListResponse>(resp.body?.string().orEmpty())
            parsed.files
        }
    }
}
