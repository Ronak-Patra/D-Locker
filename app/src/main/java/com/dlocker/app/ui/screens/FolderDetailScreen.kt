package com.dlocker.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderEntity
import com.dlocker.app.data.db.FolderWithCount
import com.dlocker.app.data.model.ContactsAndNotes
import com.dlocker.app.data.model.DocumentCategoryTemplate
import com.dlocker.app.data.model.LinkedContact
import com.dlocker.app.data.model.QuickMetadataField
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.QuickCopyMetadataRow
import com.dlocker.app.ui.components.StatusPill
import com.dlocker.app.ui.components.iconForFolderName
import com.dlocker.app.ui.components.parseHexColor
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.SemanticColors
import kotlinx.serialization.json.Json

@Composable
fun FolderDetailScreen(
    folder: FolderEntity,
    subfolders: List<FolderWithCount>,
    documents: List<DocumentEntity>,
    onBack: () -> Unit,
    onOpenSubfolder: (Long) -> Unit,
    onDocumentTap: (DocumentEntity) -> Unit,
    onViewFullDocument: (Long) -> Unit,
    onPersonalizeName: (DocumentEntity) -> Unit,
    onMoveDocument: (DocumentEntity) -> Unit,
    onToggleDocumentOffline: (DocumentEntity, Boolean) -> Unit,
    onOpenOrAddQuickView: (DocumentEntity) -> Unit,
    onEditQuickView: (DocumentEntity) -> Unit,
    onScanDocWithOcria: (Long) -> Unit,
    onDeleteQuickView: (Long) -> Unit,
    onBatchScanFolderWithOcria: () -> Unit,
    onImportFileClick: (slotName: String?) -> Unit,
    onScanDocumentClick: () -> Unit,
    onComposeA4IdCardClick: () -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onToggleLocalOnlyEncryption: (Boolean) -> Unit,
    onCreateSubfolder: (
        name: String,
        storageMode: StorageMode,
        localEncrypt: Boolean,
        template: DocumentCategoryTemplate,
        quickShow: Boolean
    ) -> Unit,
    onSaveMetadata: (List<QuickMetadataField>, ContactsAndNotes) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onDeleteDocument: (Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val colors = LocalDLockerColors.current
    val context = LocalContext.current
    val json = remember { Json { ignoreUnknownKeys = true } }

    val storageMode = runCatching { StorageMode.valueOf(folder.storageMode) }
        .getOrDefault(StorageMode.SERVER_ONLY)
    val isLocalOnly = storageMode == StorageMode.LOCAL_ONLY
    val isOfflineEnabled = storageMode == StorageMode.OFFLINE_PINNED

    val quickFields = remember(folder.quickMetadataJson) {
        runCatching { json.decodeFromString<List<QuickMetadataField>>(folder.quickMetadataJson) }
            .getOrDefault(emptyList())
    }
    val contactsAndNotes = remember(folder.contactsNotesJson) {
        runCatching { json.decodeFromString<ContactsAndNotes>(folder.contactsNotesJson) }
            .getOrDefault(ContactsAndNotes())
    }
    val expectedSlots = remember(folder.expectedSlotsJson) {
        runCatching { json.decodeFromString<List<String>>(folder.expectedSlotsJson) }
            .getOrDefault(emptyList())
    }
    val filledSlots = remember(documents) {
        documents.mapNotNull { it.slotName?.lowercase() }.toSet()
    }
    val missingSlots = expectedSlots.filter { slot ->
        slot.lowercase() !in filledSlots &&
            documents.none { it.fileName.contains(slot.split(" ").first(), ignoreCase = true) }
    }

    var showOfflineOffConfirm by remember { mutableStateOf(false) }
    var showCreateSubfolder by remember { mutableStateOf(false) }
    var showEditMetaDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    Text(
                        text = "${documents.size} documents • ${storageMode.label}",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = { showCreateSubfolder = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New Subfolder", tint = colors.accent)
                }
                IconButton(onClick = onScanDocumentClick) {
                    Icon(Icons.Rounded.DocumentScanner, contentDescription = "Scan Document", tint = colors.accent)
                }
                IconButton(onClick = { onImportFileClick(null) }) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "Import Document", tint = colors.accent)
                }
            }
        }

        // Encryption & Offline Availability Controls
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!isLocalOnly) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Offline Availability",
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Keep private offline copies on this device",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = isOfflineEnabled,
                                onCheckedChange = { enable ->
                                    if (!enable) showOfflineOffConfirm = true
                                    else onToggleOfflineMode(true)
                                }
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = SemanticColors.EncryptedViolet,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Private Vault Protection Active",
                                color = SemanticColors.EncryptedViolet,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Local-Only Vault Protection",
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (folder.localEncryptionEnabled) "Protected locally on this device"
                                    else "Standard local files (not synced)",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = folder.localEncryptionEnabled,
                                onCheckedChange = onToggleLocalOnlyEncryption
                            )
                        }
                    }

                    // Quick Action Buttons (Upload Any Format, A4 ID Composer, Scan All Existing with OCRia-nano)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onImportFileClick(null) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Upload", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = onComposeA4IdCardClick,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.CreditCard, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("A4 ID", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = onBatchScanFolderWithOcria,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("OCRia All", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Quick Metadata Card (Pinned Monospace Fields with 1-Tap Copy)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Quick Metadata Card",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        IconButton(onClick = { showEditMetaDialog = true }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Metadata", tint = colors.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (quickFields.isEmpty()) {
                        Text(
                            text = "Pin Reg No, Policy No, Chassis No, or Account IDs here for 1-tap copy.",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        quickFields.forEach { field ->
                            QuickCopyMetadataRow(
                                label = field.key,
                                value = field.value,
                                onCopy = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText(field.key, field.value))
                                    onShowMessage("Copied ${field.key}")
                                }
                            )
                        }
                    }
                }
            }
        }

        // Subfolders (Unlimited Hierarchy)
        if (subfolders.isNotEmpty()) {
            item {
                Text(
                    text = "Subfolders",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subfolders, key = { it.id }) { sub ->
                        GlassCard(
                            cornerRadius = 14.dp,
                            onClick = { onOpenSubfolder(sub.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = iconForFolderName(sub.iconName),
                                    contentDescription = null,
                                    tint = parseHexColor(sub.accentColorHex, colors.accent),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${sub.name} (${sub.documentCount})",
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Documents List (All Opened Strictly In-App!)
        item {
            Text(
                text = "Documents (${documents.size})",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
        if (documents.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No documents yet. Tap Upload File or Scan — original format is always preserved and viewed strictly inside D Locker.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(documents, key = { it.id }) { doc ->
                RecentDocumentRow(
                    doc = doc,
                    onOpen = { onDocumentTap(doc) },
                    onViewFull = { onViewFullDocument(doc.id) },
                    onPersonalizeName = { onPersonalizeName(doc) },
                    onMoveToFolder = { onMoveDocument(doc) },
                    onToggleOffline = { onToggleDocumentOffline(doc, !doc.isOfflinePinned) },
                    onOpenOrAddQuickView = { onOpenOrAddQuickView(doc) },
                    onEditQuickView = { onEditQuickView(doc) },
                    onScanWithOcria = { onScanDocWithOcria(doc.id) },
                    onDeleteQuickView = { onDeleteQuickView(doc.id) },
                    onToggleFavorite = { onToggleFavorite(doc.id) },
                    onDelete = { onDeleteDocument(doc.id) }
                )
            }
        }

        // Missing-Slot Template Prompts
        if (missingSlots.isNotEmpty()) {
            item {
                Text(
                    text = "Missing Template Slots",
                    color = colors.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
            items(missingSlots) { slot ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 12.dp,
                    borderColor = colors.textSecondary.copy(alpha = 0.25f),
                    onClick = { onImportFileClick(slot) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(slot, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("Tap to add document", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        StatusPill(label = "+ Add", color = colors.accent)
                    }
                }
            }
        }

        // Folder Footer: Linked Contacts (1-tap Call) & Quick Notes
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Linked Contacts & Quick Notes",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        TextButton(onClick = { showEditMetaDialog = true }) {
                            Text("Edit", color = colors.accent, fontSize = 12.sp)
                        }
                    }
                    contactsAndNotes.contacts.forEach { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}"))
                                    )
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${contact.name} (${contact.role})", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(contact.phone, color = colors.accent, fontSize = 12.sp)
                            }
                            Icon(Icons.Rounded.Call, contentDescription = "Call", tint = SemanticColors.ValidEmerald)
                        }
                    }
                    if (contactsAndNotes.notes.isNotBlank()) {
                        Text(
                            text = contactsAndNotes.notes,
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    } else if (contactsAndNotes.contacts.isEmpty()) {
                        Text(
                            text = "Add insurance agent phone numbers or renewal notes here.",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    if (showOfflineOffConfirm) {
        AlertDialog(
            onDismissRequest = { showOfflineOffConfirm = false },
            title = { Text("Remove Local Offline Copies?") },
            text = {
                Text(
                    "Turning Offline Mode OFF removes ONLY the local offline copies on this phone to free storage. Your copies in Google Drive remain completely untouched."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showOfflineOffConfirm = false
                    onToggleOfflineMode(false)
                }) { Text("Delete Local Only") }
            },
            dismissButton = {
                TextButton(onClick = { showOfflineOffConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreateSubfolder) {
        CreateFolderDialog(
            title = "Create Subfolder in ${folder.name}",
            onDismiss = { showCreateSubfolder = false },
            onConfirm = { name, mode, localEncrypt, template, quickShow ->
                onCreateSubfolder(name, mode, localEncrypt, template, quickShow)
                showCreateSubfolder = false
            }
        )
    }

    if (showEditMetaDialog) {
        EditFolderMetadataDialog(
            initialFields = quickFields,
            initialContactsAndNotes = contactsAndNotes,
            onDismiss = { showEditMetaDialog = false },
            onSave = { fields, cn ->
                onSaveMetadata(fields, cn)
                showEditMetaDialog = false
            }
        )
    }
}

@Composable
private fun EditFolderMetadataDialog(
    initialFields: List<QuickMetadataField>,
    initialContactsAndNotes: ContactsAndNotes,
    onDismiss: () -> Unit,
    onSave: (List<QuickMetadataField>, ContactsAndNotes) -> Unit
) {
    var fieldKey by remember { mutableStateOf("") }
    var fieldValue by remember { mutableStateOf("") }
    var fields by remember { mutableStateOf(initialFields) }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf(initialContactsAndNotes.contacts) }
    var notes by remember { mutableStateOf(initialContactsAndNotes.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Folder Metadata & Contacts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Quick-Copy Field", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = fieldKey,
                        onValueChange = { fieldKey = it },
                        label = { Text("Label") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fieldValue,
                        onValueChange = { fieldValue = it },
                        label = { Text("Value") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                TextButton(onClick = {
                    if (fieldKey.isNotBlank() && fieldValue.isNotBlank()) {
                        fields = fields + QuickMetadataField(fieldKey.trim(), fieldValue.trim())
                        fieldKey = ""
                        fieldValue = ""
                    }
                }) { Text("+ Add Field (${fields.size} saved)") }

                Text("Add Linked Contact", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                TextButton(onClick = {
                    if (contactName.isNotBlank() && contactPhone.isNotBlank()) {
                        contacts = contacts + LinkedContact(contactName.trim(), "Contact", contactPhone.trim())
                        contactName = ""
                        contactPhone = ""
                    }
                }) { Text("+ Add Contact (${contacts.size} saved)") }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Quick Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(fields, ContactsAndNotes(contacts, notes.trim())) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
