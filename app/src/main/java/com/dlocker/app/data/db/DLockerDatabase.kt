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
    version = 4,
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

        fun getInstance(context: Context): DLockerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DLockerDatabase::class.java,
                    "dlocker_vault.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        suspend fun seedStarterCategoriesIfEmpty(db: DLockerDatabase) {
            if (db.folderDao().countAll() > 0) return

            val json = Json
            val starterFolders = listOf(
                FolderEntity(
                    name = "Vehicles",
                    categoryType = DocumentCategoryTemplate.VEHICLE.name,
                    iconName = "directions_car",
                    accentColorHex = "#0EA5E9",
                    storageMode = StorageMode.SERVER_ONLY.name,
                    localEncryptionEnabled = true,
                    isQuickShow = true,
                    expectedSlotsJson = json.encodeToString(DocumentCategoryTemplate.VEHICLE.expectedSlots)
                ),
                FolderEntity(
                    name = "Personal IDs",
                    categoryType = DocumentCategoryTemplate.PERSONAL_IDS.name,
                    iconName = "badge",
                    accentColorHex = "#6366F1",
                    storageMode = StorageMode.OFFLINE_PINNED.name,
                    localEncryptionEnabled = true,
                    isQuickShow = true,
                    expectedSlotsJson = json.encodeToString(DocumentCategoryTemplate.PERSONAL_IDS.expectedSlots)
                ),
                FolderEntity(
                    name = "Finance & Tax",
                    categoryType = DocumentCategoryTemplate.FINANCE_TAX.name,
                    iconName = "account_balance",
                    accentColorHex = "#10B981",
                    storageMode = StorageMode.SERVER_ONLY.name,
                    localEncryptionEnabled = true,
                    expectedSlotsJson = json.encodeToString(DocumentCategoryTemplate.FINANCE_TAX.expectedSlots)
                )
            )
            starterFolders.forEach { db.folderDao().insert(it) }

            listOf(
                TagEntity(name = "Tax2026", colorHex = "#10B981"),
                TagEntity(name = "KYC", colorHex = "#00E5FF"),
                TagEntity(name = "Warranty", colorHex = "#F59E0B"),
                TagEntity(name = "Insurance", colorHex = "#A855F7")
            ).forEach { db.tagDao().insertTag(it) }
        }
    }
}
