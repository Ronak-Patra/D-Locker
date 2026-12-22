package com.dlocker.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class QuickMetadataField(
    val key: String,
    val value: String
)

@Serializable
data class DocumentQuickViewCard(
    val title: String,
    val subtitle: String = "",
    val fields: List<QuickMetadataField> = emptyList(),
    val summaryNote: String = "",
    val autoScanned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class LinkedContact(
    val name: String,
    val role: String,
    val phone: String
)

@Serializable
data class ContactsAndNotes(
    val contacts: List<LinkedContact> = emptyList(),
    val notes: String = ""
)

@Serializable
data class FolderMetaPayload(
    val folderName: String,
    val categoryType: String,
    val iconName: String,
    val accentColorHex: String,
    val quickMetadata: List<QuickMetadataField> = emptyList(),
    val contactsAndNotes: ContactsAndNotes = ContactsAndNotes(),
    val expectedSlots: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class CustomField(
    val key: String,
    val value: String
)

@Serializable
data class CustomTemplateDef(
    val id: String,
    val name: String,
    val iconName: String,
    val accentColorHex: String,
    val slots: List<String>
)

@Serializable
data class VaultIndexBackup(
    val schemaVersion: Int = 1,
    val autoNamingPattern: String = "{FOLDER}_{SLOT}_{YEAR}",
    val customTemplates: List<CustomTemplateDef> = emptyList(),
    val tags: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class AppUpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val changelog: String = "",
    val apkUrl: String = ""
)

@Serializable
data class OcrStructuredResult(
    val markdownText: String,
    val detectedFields: Map<String, String> = emptyMap(),
    val detectedExpiryEpochMs: Long? = null,
    val engineUsed: String = "OCRia-nano-1.5"
)
