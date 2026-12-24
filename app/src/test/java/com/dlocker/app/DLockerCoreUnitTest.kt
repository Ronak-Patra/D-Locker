package com.dlocker.app

import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderEntity
import com.dlocker.app.data.db.TagEntity
import com.dlocker.app.data.model.DocumentQuickViewCard
import com.dlocker.app.data.model.QuickMetadataField
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.security.DlocCryptoEngine
import com.dlocker.app.security.EncryptionPolicy
import com.dlocker.app.sync.DriveFileMetadata
import com.dlocker.app.sync.GoogleDriveApiClient
import com.dlocker.app.viewer.InAppDocumentRouter
import com.dlocker.app.viewer.InAppViewerKind
import com.dlocker.app.viewer.OfficeDocumentParser
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DLockerCoreUnitTest {

    @Test
    fun encryptionPolicy_enforcesMandatoryDlocForDriveAndSyncedOffline() {
        assertTrue(EncryptionPolicy.isEncryptionMandatory(StorageMode.SERVER_ONLY))
        assertTrue(EncryptionPolicy.isEncryptionMandatory(StorageMode.OFFLINE_PINNED))
        assertFalse(EncryptionPolicy.isEncryptionMandatory(StorageMode.LOCAL_ONLY))

        // Cloud and Synced-Offline cannot be disabled even if flag is false
        assertTrue(EncryptionPolicy.shouldEncrypt(StorageMode.SERVER_ONLY, localOnlyToggleEnabled = false))
        assertTrue(EncryptionPolicy.shouldEncrypt(StorageMode.OFFLINE_PINNED, localOnlyToggleEnabled = false))

        // Local-Only defaults ON and supports optional OFF
        assertTrue(EncryptionPolicy.shouldEncrypt(StorageMode.LOCAL_ONLY, localOnlyToggleEnabled = true))
        assertFalse(EncryptionPolicy.shouldEncrypt(StorageMode.LOCAL_ONLY, localOnlyToggleEnabled = false))
    }

    @Test
    fun encryptionPolicy_preservesOriginalFormatAndExtension() {
        assertEquals("Bank_Statement.xlsx.dloc", EncryptionPolicy.toStoredFileName("Bank_Statement.xlsx", true))
        assertEquals("Contract.docx.dloc", EncryptionPolicy.toStoredFileName("Contract.docx", true))
        assertEquals("RC_Book.pdf.dloc", EncryptionPolicy.toStoredFileName("RC_Book.pdf", true))
        assertEquals("RC_Book.pdf", EncryptionPolicy.stripDlocSuffix("RC_Book.pdf.dloc"))
        assertEquals("xlsx", EncryptionPolicy.extractOriginalExtension("Bank_Statement.xlsx.dloc"))
        assertEquals("docx", EncryptionPolicy.extractOriginalExtension("Contract.docx.dloc"))
    }

    @Test
    fun tinkDlocCrypto_encryptsDecryptsAndDetectsTampering() {
        val engine = DlocCryptoEngine()
        val salt = engine.generateSalt()
        val key = engine.deriveMasterKeyFromPassphrase("StrongVaultPass!2026".toCharArray(), salt)
        engine.activateMasterKey(key)

        val originalPdfBytes = "%PDF-1.7\n1 0 obj\n<< /Title (Bike RC Book) >>\nendobj\n".toByteArray()
        val encrypted = engine.encryptBytes(originalPdfBytes)

        // Ciphertext starts with DLOC01 header and does NOT contain readable PDF magic header
        assertTrue(engine.hasDlocMagicHeader(encrypted))
        assertFalse(encrypted.decodeToString().contains("%PDF-1.7"))

        // Exact round-trip decryption in memory
        val decrypted = engine.decryptBytes(encrypted)
        assertArrayEquals(originalPdfBytes, decrypted)

        // Tampering a single byte must fail AEAD authentication
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        try {
            engine.decryptBytes(tampered)
            fail("Expected AEAD decryption failure on tampered .dloc ciphertext")
        } catch (_: Exception) {
            // Expected
        }
    }

    @Test
    fun inAppRouter_routesAllFormatsStrictlyInsideApp() {
        assertEquals(InAppViewerKind.PDF, InAppDocumentRouter.resolveViewerKind("RC_Book.pdf.dloc", "application/pdf"))
        assertEquals(InAppViewerKind.WORD_DOCX, InAppDocumentRouter.resolveViewerKind("Agreement.docx", "application/octet-stream"))
        assertEquals(InAppViewerKind.WORD_DOC, InAppDocumentRouter.resolveViewerKind("Legacy.doc", "application/msword"))
        assertEquals(InAppViewerKind.SPREADSHEET_XLSX, InAppDocumentRouter.resolveViewerKind("Statement.xlsx.dloc", "application/octet-stream"))
        assertEquals(InAppViewerKind.SPREADSHEET_XLS, InAppDocumentRouter.resolveViewerKind("Ledger.xls", "application/vnd.ms-excel"))
        assertEquals(InAppViewerKind.SPREADSHEET_CSV, InAppDocumentRouter.resolveViewerKind("Expenses.csv", "text/csv"))
        assertEquals(InAppViewerKind.PRESENTATION_PPTX, InAppDocumentRouter.resolveViewerKind("Deck.pptx", "application/octet-stream"))
        assertEquals(InAppViewerKind.IMAGE, InAppDocumentRouter.resolveViewerKind("Passport.jpg.dloc", "image/jpeg"))
        assertEquals(InAppViewerKind.TEXT_OR_CODE, InAppDocumentRouter.resolveViewerKind("Notes.txt", "text/plain"))
        assertEquals(InAppViewerKind.BINARY_INSPECTOR, InAppDocumentRouter.resolveViewerKind("Archive.bin", "application/octet-stream"))
    }

    @Test
    fun csvParser_parsesQuotedRowsOfflineInMemory() {
        val csv = "Date,Description,Amount\n2026-01-10,\"Insurance, Bike 1\",2450\n2026-02-15,Service,1200\n"
        val wb = OfficeDocumentParser.parseCsvOrTsv(csv.toByteArray())
        assertEquals(1, wb.sheets.size)
        assertEquals(3, wb.sheets[0].rows.size)
        assertEquals("Insurance, Bike 1", wb.sheets[0].rows[1][1])
        assertEquals("2450", wb.sheets[0].rows[1][2])
    }

    @Test
    fun quickViewCard_serializesAndPreservesScannedAndManualFields() {
        val card = DocumentQuickViewCard(
            title = "Bike 1 RC Book",
            subtitle = "PDF • OCRia-nano-1.5",
            fields = listOf(
                QuickMetadataField("Vehicle Reg No", "MH-46-AB-1234"),
                QuickMetadataField("Policy No", "POL-2026-88991"),
                QuickMetadataField("Valid Upto / Expiry", "31/12/2026"),
                QuickMetadataField("Manual Note", "Kept in glovebox")
            ),
            summaryNote = "Comprehensive vehicle insurance",
            autoScanned = true
        )
        val encoded = Json.encodeToString(card)
        val decoded = Json.decodeFromString<DocumentQuickViewCard>(encoded)
        assertEquals("Bike 1 RC Book", decoded.title)
        assertEquals(4, decoded.fields.size)
        assertEquals("MH-46-AB-1234", decoded.fields[0].value)
        assertTrue(decoded.autoScanned)
    }

    @Test
    fun googleDrive_alwaysSelectsSingleCanonicalDLockerFolder() {
        assertEquals("D-Locker", GoogleDriveApiClient.ROOT_FOLDER_NAME)
        assertEquals("https://www.googleapis.com/auth/drive.file", GoogleDriveApiClient.DRIVE_SCOPE)
        val client = GoogleDriveApiClient()
        val candidates = listOf(
            DriveFileMetadata(id = "folder_phone_2", name = "D-Locker", createdTime = "2026-12-21T10:05:00Z"),
            DriveFileMetadata(id = "folder_phone_1", name = "D-Locker", createdTime = "2026-12-20T08:00:00Z"),
            DriveFileMetadata(id = "folder_phone_3", name = "D-Locker", createdTime = "2026-12-21T12:30:00Z")
        )
        val canonical = client.pickCanonicalDLockerFolder(candidates)
        assertEquals("folder_phone_1", canonical.id)
    }

    @Test
    fun documentEntity_personalizedDisplayNamePreservesBackendFilename() {
        val doc = DocumentEntity(
            folderId = 1L,
            fileName = "Bike1_RC_Book.pdf",
            displayName = "Papa Bike RC",
            mimeType = "application/pdf",
            fileSizeBytes = 1024L
        )
        assertEquals("Papa Bike RC", doc.effectiveDisplayName)
        assertEquals("Bike1_RC_Book.pdf", doc.fileName)
        assertEquals("Bike1_RC_Book.pdf.dloc", EncryptionPolicy.toStoredFileName(doc.fileName, true))

        val resetDoc = doc.copy(displayName = null)
        assertEquals("Bike1_RC_Book.pdf", resetDoc.effectiveDisplayName)
    }

    @Test
    fun tagAndFolderEntities_eachTagLinksToIndividualTagFolder() {
        val tagFolder = FolderEntity(
            id = 10L,
            name = "Vehicles",
            categoryType = "VEHICLE",
            iconName = "directions_car",
            accentColorHex = "#0EA5E9",
            isTagFolder = true
        )
        val tag = TagEntity(
            id = 1L,
            name = "Vehicles",
            colorHex = "#0EA5E9",
            iconName = "directions_car",
            folderId = tagFolder.id
        )
        assertTrue(tagFolder.isTagFolder)
        assertEquals(tagFolder.id, tag.folderId)
        assertEquals(tagFolder.name, tag.name)

        val userFolder = FolderEntity(
            id = 20L,
            name = "vijay",
            isTagFolder = false
        )
        assertFalse(userFolder.isTagFolder)
    }
}
