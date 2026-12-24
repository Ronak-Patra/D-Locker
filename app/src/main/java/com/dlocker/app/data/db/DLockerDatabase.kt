package com.dlocker.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dlocker.app.data.model.DocumentCategoryTemplate
import com.dlocker.app.data.model.StorageMode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Database(
    entities = [
        FolderEntity::class,
        DocumentEntity::class,
        DocumentFtsEntity::class,
        TagEntity::class,
        DocumentTagCrossRef::class,
        SyncQueueEntity::class,
        DocumentVersionEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class DLockerDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun documentDao(): DocumentDao
    abstract fun tagDao(): TagDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun documentVersionDao(): DocumentVersionDao

    companion object {
        @Volatile
        private var INSTANCE: DLockerDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN quick_view_json TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN display_name TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE folders ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE folders ADD COLUMN is_tag_folder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tags ADD COLUMN icon_name TEXT NOT NULL DEFAULT 'label'")
                db.execSQL("ALTER TABLE tags ADD COLUMN folder_id INTEGER")
            }
        }

        fun getInstance(context: Context): DLockerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DLockerDatabase::class.java,
                    "dlocker_vault.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /**
         * Seeds default Tags (`Vehicles`, `Personal IDs`, `Finance & Tax`), each backed by its own
         * individual Tag Folder (`isTagFolder = true`) so:
         * - Default categories live as Tags (not plain standalone folders).
         * - Every Tag (default or custom) has its own individual folder & Google Drive subfolder.
         * - Existing starter folders from earlier versions are smoothly converted to Tag Folders
         *   without losing any documents.
         */
        suspend fun seedStarterCategoriesIfEmpty(db: DLockerDatabase) {
            val json = Json
            val folderDao = db.folderDao()
            val tagDao = db.tagDao()

            data class StarterTagSpec(
                val name: String,
                val template: DocumentCategoryTemplate,
                val icon: String,
                val colorHex: String,
                val defaultMode: StorageMode
            )

            val starterTags = listOf(
                StarterTagSpec(
                    name = "Vehicles",
                    template = DocumentCategoryTemplate.VEHICLE,
                    icon = "directions_car",
                    colorHex = "#0EA5E9",
                    defaultMode = StorageMode.SERVER_ONLY
                ),
                StarterTagSpec(
                    name = "Personal IDs",
                    template = DocumentCategoryTemplate.PERSONAL_IDS,
                    icon = "badge",
                    colorHex = "#6366F1",
                    defaultMode = StorageMode.OFFLINE_PINNED
                ),
                StarterTagSpec(
                    name = "Finance & Tax",
                    template = DocumentCategoryTemplate.FINANCE_TAX,
                    icon = "account_balance",
                    colorHex = "#10B981",
                    defaultMode = StorageMode.SERVER_ONLY
                )
            )

            val isFreshInstall = folderDao.countAll() == 0 && tagDao.getAllTagsOnce().isEmpty()

            if (isFreshInstall) {
                starterTags.forEachIndexed { idx, spec ->
                    val folderId = folderDao.insert(
                        FolderEntity(
                            name = spec.name,
                            categoryType = spec.template.name,
                            iconName = spec.icon,
                            accentColorHex = spec.colorHex,
                            storageMode = spec.defaultMode.name,
                            localEncryptionEnabled = true,
                            isQuickShow = true,
                            expectedSlotsJson = json.encodeToString(spec.template.expectedSlots),
                            sortOrder = idx,
                            isTagFolder = true
                        )
                    )
                    tagDao.insertTag(
                        TagEntity(
                            name = spec.name,
                            colorHex = spec.colorHex,
                            iconName = spec.icon,
                            folderId = folderId
                        )
                    )
                }
            } else {
                // Upgrade path for existing databases: convert legacy starter folders into Tag Folders
                // and ensure EVERY tag has its own individual backing folder!
                starterTags.forEach { spec ->
                    val legacyFolder = folderDao.findRootFolderByName(spec.name)
                    if (legacyFolder != null && !legacyFolder.isTagFolder) {
                        folderDao.update(legacyFolder.copy(isTagFolder = true))
                        val existingTag = tagDao.findByName(spec.name)
                        if (existingTag == null) {
                            tagDao.insertTag(
                                TagEntity(
                                    name = spec.name,
                                    colorHex = legacyFolder.accentColorHex,
                                    iconName = legacyFolder.iconName,
                                    folderId = legacyFolder.id
                                )
                            )
                        } else if (existingTag.folderId == null) {
                            tagDao.updateTag(
                                existingTag.copy(
                                    colorHex = legacyFolder.accentColorHex,
                                    iconName = legacyFolder.iconName,
                                    folderId = legacyFolder.id
                                )
                            )
                        }
                    }
                }

                // Guarantee every existing Tag has its own individual backing folder
                val existingTags = tagDao.getAllTagsOnce()
                for (tag in existingTags) {
                    if (tag.folderId == null) {
                        val existingMatch = folderDao.findRootFolderByName(tag.name)
                        val linkedFolderId = if (existingMatch != null) {
                            if (!existingMatch.isTagFolder) {
                                folderDao.update(existingMatch.copy(isTagFolder = true))
                            }
                            existingMatch.id
                        } else {
                            folderDao.insert(
                                FolderEntity(
                                    name = tag.name,
                                    categoryType = DocumentCategoryTemplate.BLANK.name,
                                    iconName = tag.iconName,
                                    accentColorHex = tag.colorHex,
                                    storageMode = StorageMode.SERVER_ONLY.name,
                                    localEncryptionEnabled = true,
                                    isTagFolder = true
                                )
                            )
                        }
                        tagDao.updateTag(tag.copy(folderId = linkedFolderId))
                    }
                }
            }
        }
    }
}
