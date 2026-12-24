package com.dlocker.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.dlocker.app.data.model.DocumentStatusBadge
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.data.model.SyncState

@Entity(
    tableName = "folders",
    indices = [
        Index(value = ["parent_id"]),
        Index(value = ["drive_folder_id"]),
        Index(value = ["is_deleted"])
    ]
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "parent_id")
    val parentId: Long? = null,
    @ColumnInfo(name = "drive_folder_id")
    val driveFolderId: String? = null,
    val name: String,
    @ColumnInfo(name = "category_type")
    val categoryType: String = "BLANK",
    @ColumnInfo(name = "icon_name")
    val iconName: String = "folder",
    @ColumnInfo(name = "accent_color_hex")
    val accentColorHex: String = "#00E5FF",
    @ColumnInfo(name = "storage_mode")
    val storageMode: String = StorageMode.SERVER_ONLY.name,
    @ColumnInfo(name = "local_encryption_enabled", defaultValue = "1")
    val localEncryptionEnabled: Boolean = true,
    @ColumnInfo(name = "is_quick_show")
    val isQuickShow: Boolean = false,
    @ColumnInfo(name = "quick_metadata_json")
    val quickMetadataJson: String = "[]",
    @ColumnInfo(name = "contacts_notes_json")
    val contactsNotesJson: String = "{}",
    @ColumnInfo(name = "expected_slots_json")
    val expectedSlotsJson: String = "[]",
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,
    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "is_tag_folder", defaultValue = "0")
    val isTagFolder: Boolean = false,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["folder_id"]),
        Index(value = ["drive_file_id"]),
        Index(value = ["is_favorite"]),
        Index(value = ["expiry_date"]),
        Index(value = ["is_deleted"])
    ]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "folder_id")
    val folderId: Long,
    @ColumnInfo(name = "drive_file_id")
    val driveFileId: String? = null,
    /**
     * Exact original file name including original extension (e.g., `RC_Book.pdf`, `Bank_Statement.xlsx`).
     * The stored Drive / SAF container adds `.dloc` when encrypted (`RC_Book.pdf.dloc`).
     */
    @ColumnInfo(name = "file_name")
    val fileName: String,
    /**
     * Optional user-personalized display label (e.g. "Papa Bike RC") shown across the UI
     * while the backend/storage filename (`fileName`, e.g. `ID_Card_A4.pdf` / `.dloc`) stays untouched.
     */
    @ColumnInfo(name = "display_name")
    val displayName: String? = null,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,
    @ColumnInfo(name = "md5_checksum")
    val md5Checksum: String = "",
    @ColumnInfo(name = "local_saf_uri")
    val localSafUri: String? = null,
    @ColumnInfo(name = "is_offline_pinned")
    val isOfflinePinned: Boolean = false,
    @ColumnInfo(name = "is_local_encrypted", defaultValue = "1")
    val isLocalEncrypted: Boolean = true,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "status_badge")
    val statusBadge: String = DocumentStatusBadge.VALID.name,
    @ColumnInfo(name = "expiry_date")
    val expiryDate: Long? = null,
    @ColumnInfo(name = "ocr_markdown_text")
    val ocrMarkdownText: String = "",
    @ColumnInfo(name = "custom_fields_json")
    val customFieldsJson: String = "[]",
    @ColumnInfo(name = "quick_view_json")
    val quickViewJson: String? = null,
    @ColumnInfo(name = "slot_name")
    val slotName: String? = null,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.SYNCED.name,
    @ColumnInfo(name = "conflict_remote_drive_id")
    val conflictRemoteDriveId: String? = null,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,
    @ColumnInfo(name = "modified_at")
    val modifiedAt: Long = System.currentTimeMillis()
) {
    /**
     * Returns the personalized display name if set, falling back to the backend filename.
     */
    val effectiveDisplayName: String
        get() = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: fileName
}

@Fts4(contentEntity = DocumentEntity::class)
@Entity(tableName = "documents_fts")
data class DocumentFtsEntity(
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "ocr_markdown_text")
    val ocrMarkdownText: String,
    @ColumnInfo(name = "custom_fields_json")
    val customFieldsJson: String
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#00E5FF",
    @ColumnInfo(name = "icon_name", defaultValue = "'label'")
    val iconName: String = "label",
    @ColumnInfo(name = "folder_id")
    val folderId: Long? = null
)

@Entity(
    tableName = "document_tags",
    primaryKeys = ["document_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["document_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["tag_id"])]
)
data class DocumentTagCrossRef(
    @ColumnInfo(name = "document_id")
    val documentId: Long,
    @ColumnInfo(name = "tag_id")
    val tagId: Long
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "queue_id")
    val queueId: Long = 0,
    @ColumnInfo(name = "entity_type")
    val entityType: String, // "FOLDER" | "DOCUMENT" | "FOLDER_META"
    @ColumnInfo(name = "entity_id")
    val entityId: Long,
    val operation: String, // "UPLOAD" | "DELETE_REMOTE" | "DOWNLOAD_OFFLINE" | "META_PUSH"
    @ColumnInfo(name = "staging_uri")
    val stagingUri: String? = null,
    @ColumnInfo(name = "retry_count")
    val retryCount: Int = 0,
    @ColumnInfo(name = "last_error")
    val lastError: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "document_versions",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["document_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["document_id"])]
)
data class DocumentVersionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "document_id")
    val documentId: Long,
    @ColumnInfo(name = "version_number")
    val versionNumber: Int,
    @ColumnInfo(name = "archived_file_name")
    val archivedFileName: String,
    @ColumnInfo(name = "archive_local_uri")
    val archiveLocalUri: String? = null,
    @ColumnInfo(name = "archive_drive_file_id")
    val archiveDriveFileId: String? = null,
    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,
    @ColumnInfo(name = "archived_at")
    val archivedAt: Long = System.currentTimeMillis()
)

data class FolderWithCount(
    val id: Long,
    @ColumnInfo(name = "parent_id") val parentId: Long?,
    @ColumnInfo(name = "drive_folder_id") val driveFolderId: String?,
    val name: String,
    @ColumnInfo(name = "category_type") val categoryType: String,
    @ColumnInfo(name = "icon_name") val iconName: String,
    @ColumnInfo(name = "accent_color_hex") val accentColorHex: String,
    @ColumnInfo(name = "storage_mode") val storageMode: String,
    @ColumnInfo(name = "local_encryption_enabled") val localEncryptionEnabled: Boolean,
    @ColumnInfo(name = "is_quick_show") val isQuickShow: Boolean,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "is_tag_folder") val isTagFolder: Boolean = false,
    @ColumnInfo(name = "document_count") val documentCount: Int
)

data class TagWithCount(
    val id: Long,
    val name: String,
    @ColumnInfo(name = "color_hex") val colorHex: String,
    @ColumnInfo(name = "icon_name") val iconName: String,
    @ColumnInfo(name = "folder_id") val folderId: Long?,
    @ColumnInfo(name = "document_count") val documentCount: Int
)
