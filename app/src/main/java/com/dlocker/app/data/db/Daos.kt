package com.dlocker.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query(
        """
        SELECT f.id, f.parent_id, f.drive_folder_id, f.name, f.category_type,
               f.icon_name, f.accent_color_hex, f.storage_mode,
               f.local_encryption_enabled, f.is_quick_show, f.sort_order,
               (SELECT COUNT(*) FROM documents d WHERE d.folder_id = f.id AND d.is_deleted = 0) AS document_count
        FROM folders f
        WHERE f.parent_id IS NULL AND f.is_deleted = 0
        ORDER BY f.sort_order ASC, f.id ASC
        """
    )
    fun observeRootFolders(): Flow<List<FolderWithCount>>

    @Query(
        """
        SELECT f.id, f.parent_id, f.drive_folder_id, f.name, f.category_type,
               f.icon_name, f.accent_color_hex, f.storage_mode,
               f.local_encryption_enabled, f.is_quick_show, f.sort_order,
               (SELECT COUNT(*) FROM documents d WHERE d.folder_id = f.id AND d.is_deleted = 0) AS document_count
        FROM folders f
        WHERE f.parent_id = :parentId AND f.is_deleted = 0
        ORDER BY f.sort_order ASC, f.name ASC
        """
    )
    fun observeChildFolders(parentId: Long): Flow<List<FolderWithCount>>

    @Query("SELECT * FROM folders WHERE parent_id IS NULL AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getRootFoldersOnce(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE is_deleted = 0 ORDER BY name ASC")
    fun observeAllActiveFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    fun observeFolder(id: Long): Flow<FolderEntity?>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getFolderById(id: Long): FolderEntity?

    @Query("SELECT * FROM folders WHERE drive_folder_id = :driveFolderId LIMIT 1")
    suspend fun getFolderByDriveId(driveFolderId: String): FolderEntity?

    @Query("SELECT * FROM folders WHERE is_quick_show = 1 AND is_deleted = 0 ORDER BY name ASC")
    fun observeQuickShowFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE is_deleted = 1 ORDER BY deleted_at DESC")
    fun observeTrashFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: FolderEntity): Long

    @Update
    suspend fun update(folder: FolderEntity)

    @Query("UPDATE folders SET is_deleted = 1, deleted_at = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long = System.currentTimeMillis())

    @Query("UPDATE folders SET is_deleted = 0, deleted_at = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM folders WHERE is_deleted = 1 AND deleted_at < :cutoffMillis")
    suspend fun purgeOldTrash(cutoffMillis: Long)

    @Delete
    suspend fun deletePermanent(folder: FolderEntity)

    @Query("SELECT COUNT(*) FROM folders")
    suspend fun countAll(): Int
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE folder_id = :folderId AND is_deleted = 0 ORDER BY modified_at DESC")
    fun observeByFolder(folderId: Long): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE drive_file_id = :driveFileId LIMIT 1")
    suspend fun getByDriveFileId(driveFileId: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE is_favorite = 1 AND is_deleted = 0 ORDER BY modified_at DESC")
    fun observeFavorites(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE is_deleted = 0 ORDER BY modified_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 25): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE is_offline_pinned = 1 AND is_deleted = 0 ORDER BY modified_at DESC")
    fun observeOfflineAvailable(): Flow<List<DocumentEntity>>

    @Query("SELECT COUNT(*) FROM documents WHERE is_offline_pinned = 1 AND is_deleted = 0")
    fun observeOfflineCount(): Flow<Int>

    @Query("SELECT * FROM documents WHERE sync_state = 'CONFLICT' AND is_deleted = 0 ORDER BY modified_at DESC")
    fun observeConflicts(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE is_deleted = 0 ORDER BY file_size_bytes DESC LIMIT 30")
    fun observeLargestFiles(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE is_deleted = 1 ORDER BY deleted_at DESC")
    fun observeTrashDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE expiry_date IS NOT NULL AND is_deleted = 0 ORDER BY expiry_date ASC")
    fun observeWithExpiry(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE expiry_date IS NOT NULL AND is_deleted = 0")
    suspend fun getAllWithExpiry(): List<DocumentEntity>

    @Query(
        """
        SELECT d.* FROM documents d
        JOIN documents_fts fts ON d.id = fts.rowid
        WHERE documents_fts MATCH :ftsQuery AND d.is_deleted = 0
        ORDER BY d.modified_at DESC
        """
    )
    fun searchFts(ftsQuery: String): Flow<List<DocumentEntity>>

    @Query(
        """
        SELECT * FROM documents
        WHERE is_deleted = 0
          AND (file_name LIKE '%' || :query || '%'
               OR COALESCE(display_name, '') LIKE '%' || :query || '%'
               OR ocr_markdown_text LIKE '%' || :query || '%'
               OR custom_fields_json LIKE '%' || :query || '%')
        ORDER BY modified_at DESC
        """
    )
    fun searchLike(query: String): Flow<List<DocumentEntity>>

    @Query("SELECT COALESCE(SUM(file_size_bytes), 0) FROM documents WHERE is_deleted = 0 AND drive_file_id IS NOT NULL")
    fun observeDriveTotalBytes(): Flow<Long>

    @Query("SELECT COALESCE(SUM(file_size_bytes), 0) FROM documents WHERE is_deleted = 0 AND is_offline_pinned = 1 AND drive_file_id IS NOT NULL")
    fun observeOfflineMirrorBytes(): Flow<Long>

    @Query("SELECT COALESCE(SUM(file_size_bytes), 0) FROM documents WHERE is_deleted = 0 AND drive_file_id IS NULL")
    fun observeLocalOnlyBytes(): Flow<Long>

    @Query("SELECT * FROM documents WHERE folder_id = :folderId AND is_deleted = 0")
    suspend fun getByFolderOnce(folderId: Long): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE is_deleted = 0 ORDER BY modified_at DESC")
    suspend fun getAllActiveOnce(): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doc: DocumentEntity): Long

    @Update
    suspend fun update(doc: DocumentEntity)

    @Query("UPDATE documents SET is_deleted = 1, deleted_at = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long = System.currentTimeMillis())

    @Query("UPDATE documents SET is_deleted = 0, deleted_at = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM documents WHERE is_deleted = 1 AND deleted_at < :cutoffMillis")
    suspend fun purgeOldTrash(cutoffMillis: Long)

    @Delete
    suspend fun deletePermanent(doc: DocumentEntity)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTag(crossRef: DocumentTagCrossRef)

    @Delete
    suspend fun detachTag(crossRef: DocumentTagCrossRef)

    @Query(
        """
        SELECT t.* FROM tags t
        INNER JOIN document_tags dt ON t.id = dt.tag_id
        WHERE dt.document_id = :documentId
        ORDER BY t.name ASC
        """
    )
    fun observeTagsForDocument(documentId: Long): Flow<List<TagEntity>>

    @Query(
        """
        SELECT d.* FROM documents d
        INNER JOIN document_tags dt ON d.id = dt.document_id
        WHERE dt.tag_id = :tagId AND d.is_deleted = 0
        ORDER BY d.modified_at DESC
        """
    )
    fun observeDocumentsForTag(tagId: Long): Flow<List<DocumentEntity>>
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue ORDER BY created_at ASC")
    fun observeQueue(): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue ORDER BY created_at ASC")
    suspend fun getAllPending(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity): Long

    @Update
    suspend fun update(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE queue_id = :queueId")
    suspend fun deleteById(queueId: Long)

    @Query("DELETE FROM sync_queue")
    suspend fun clearAll()
}

@Dao
interface DocumentVersionDao {
    @Query("SELECT * FROM document_versions WHERE document_id = :documentId ORDER BY version_number DESC")
    fun observeVersions(documentId: Long): Flow<List<DocumentVersionEntity>>

    @Query("SELECT COALESCE(MAX(version_number), 0) FROM document_versions WHERE document_id = :documentId")
    suspend fun getLatestVersionNumber(documentId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(version: DocumentVersionEntity): Long
}
