package com.dlocker.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.R
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderEntity
import com.dlocker.app.data.db.FolderWithCount
import com.dlocker.app.data.model.ContactsAndNotes
import com.dlocker.app.data.model.DocumentCategoryTemplate
import com.dlocker.app.data.model.LinkedContact
import com.dlocker.app.data.model.QuickMetadataField
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.ui.components.DLockerSwitch
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.GlassIconButton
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
    onEditCurrentFolder: () -> Unit,
    onDeleteCurrentFolder: () -> Unit,
    onOpenSubfolder: (Long) -> Unit,
    onEditSubfolder: (FolderWithCount) -> Unit,
    onDeleteSubfolder: (FolderWithCount) -> Unit,
    onDocumentTap: (DocumentEntity) -> Unit,
    onViewFullDocument: (Long) -> Unit,
    onPersonalizeName: (DocumentEntity) -> Unit,
    onMoveDocument: (DocumentEntity) -> Unit,
    onManageDocumentTags: (DocumentEntity) -> Unit,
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
        iconName: String,
        accentColorHex: String,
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

    var showSearchField by remember { mutableStateOf(false) }
    var folderQuery by remember { mutableStateOf("") }
    var showOfflineOffConfirm by remember { mutableStateOf(false) }
    var showCreateSubfolder by remember { mutableStateOf(false) }
    var showEditMetaDialog by remember { mutableStateOf(false) }
    var folderMenuExpanded by remember { mutableStateOf(false) }
    var showDeleteCurrentConfirm by remember { mutableStateOf(false) }
    var deletingSubfolder by remember { mutableStateOf<FolderWithCount?>(null) }

    val filteredDocs = remember(documents, folderQuery) {
        if (folderQuery.isBlank()) documents
        else documents.filter {
            it.effectiveDisplayName.contains(folderQuery, ignoreCase = true) ||
                it.fileName.contains(folderQuery, ignoreCase = true) ||
                it.ocrMarkdownText.contains(folderQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Sleek Top Navigation Row matching Sheet 2 Phone 2: < + Mini Emblem ... [Search] [...]
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Image(
                        painter = painterResource(id = R.drawable.dlocker_emblem),
                        contentDescription = "D Locker",
                        modifier = Modifier.size(30.dp),
                        contentScale = ContentScale.Fit
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassIconButton(
                        icon = if (showSearchField) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search in Folder",
                        tint = colors.textPrimary,
                        size = 36.dp,
                        cornerRadius = 999.dp,
                        onClick = {
                            showSearchField = !showSearchField
                            if (!showSearchField) folderQuery = ""
                        }
                    )
                    Box {
                        GlassIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "Folder Options",
                            tint = colors.textPrimary,
                            size = 36.dp,
                            cornerRadius = 999.dp,
                            onClick = { folderMenuExpanded = true }
                        )
                        DropdownMenu(
                            expanded = folderMenuExpanded,
                            onDismissRequest = { folderMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("New Subfolder") },
                                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                                onClick = {
                                    folderMenuExpanded = false
                                    showCreateSubfolder = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (folder.isTagFolder) "Edit Tag & Folder" else "Edit Folder") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = {
                                    folderMenuExpanded = false
                                    onEditCurrentFolder()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (folder.isTagFolder) "Delete Tag & Folder" else "Delete Folder") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                onClick = {
                                    folderMenuExpanded = false
                                    showDeleteCurrentConfirm = true
                                }
                            )
                        }
                    }
                }
            }
        }

        // 2. Clean Folder Title / Breadcrumb Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (folder.isTagFolder) "#${folder.name}" else folder.name,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )
                Text(
                    text = buildString {
                        if (folder.isTagFolder) append("Tag Folder • ")
                        append("${documents.size} Files • ${storageMode.label}")
                    },
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        if (showSearchField) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (folderQuery.isEmpty()) {
                                Text("Filter files in ${folder.name}...", color = colors.textSecondary, fontSize = 13.sp)
                            }
                            BasicTextField(
                                value = folderQuery,
                                onValueChange = { folderQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // 3. Sleek Offline Available / Local Protection Toggle Bar matching Sheet 2 Phone 2
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderColor = colors.glassBorder.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (!isLocalOnly) Icons.Rounded.CloudQueue else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (!isLocalOnly) colors.accent else SemanticColors.EncryptedViolet,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (!isLocalOnly) "Offline Available" else "Local Vault Protection",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (!isLocalOnly) "Keep private offline mirror on this device"
                                else if (folder.localEncryptionEnabled) "Protected locally on this device"
                                else "Standard local files (not synced)",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    if (!isLocalOnly) {
                        DLockerSwitch(
                            checked = isOfflineEnabled,
                            onCheckedChange = { enable ->
                                if (!enable) showOfflineOffConfirm = true
                                else onToggleOfflineMode(true)
                            }
                        )
                    } else {
                        DLockerSwitch(
                            checked = folder.localEncryptionEnabled,
                            onCheckedChange = onToggleLocalOnlyEncryption
                        )
                    }
                }
            }
        }

        // 4. Compact Glass Action Bar (Upload | Scan | A4 ID | OCRia All)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FolderActionChip(
                    icon = Icons.Rounded.UploadFile,
                    label = "Upload",
                    modifier = Modifier.weight(1f),
                    onClick = { onImportFileClick(null) }
                )
                FolderActionChip(
                    icon = Icons.Rounded.DocumentScanner,
                    label = "Scan",
                    modifier = Modifier.weight(1f),
                    onClick = onScanDocumentClick
                )
                FolderActionChip(
                    icon = Icons.Rounded.CreditCard,
                    label = "A4 ID",
                    modifier = Modifier.weight(1f),
                    onClick = onComposeA4IdCardClick
                )
                FolderActionChip(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "OCRia",
                    modifier = Modifier.weight(1f),
                    onClick = onBatchScanFolderWithOcria
                )
            }
        }

        // 5. Folder Metadata Card matching Sheet 2 Phone 2 (Hairline Dividers + [Copy] Pills)
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderColor = colors.glassBorder.copy(alpha = 0.4f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${folder.name} Metadata",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        IconButton(onClick = { showEditMetaDialog = true }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Metadata",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (quickFields.isEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pin Registration No, Policy No, or Account IDs here for 1-tap copy.",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        Spacer(Modifier.height(4.dp))
                        quickFields.forEachIndexed { idx, field ->
                            QuickCopyMetadataRow(
                                label = field.key,
                                value = field.value,
                                onCopy = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText(field.key, field.value))
                                    onShowMessage("Copied ${field.key}")
                                }
                            )
                            if (idx < quickFields.lastIndex) {
                                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.22f))
                            }
                        }
                    }
                }
            }
        }

        // 6. Subfolders Strip (with Edit & Delete per Subfolder!)
        if (subfolders.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Subfolders",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "+ Add",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showCreateSubfolder = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subfolders, key = { it.id }) { sub ->
                        var subMenuExpanded by remember(sub.id) { mutableStateOf(false) }
                        GlassCard(
                            cornerRadius = 14.dp,
                            onClick = { onOpenSubfolder(sub.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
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
                                Spacer(Modifier.width(4.dp))
                                Box {
                                    IconButton(
                                        onClick = { subMenuExpanded = true },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Subfolder options",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = subMenuExpanded,
                                        onDismissRequest = { subMenuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Edit Subfolder") },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                            onClick = {
                                                subMenuExpanded = false
                                                onEditSubfolder(sub)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete Subfolder") },
                                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                            onClick = {
                                                subMenuExpanded = false
                                                deletingSubfolder = sub
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Documents • N Files
        item {
            Text(
                text = "Documents • ${filteredDocs.size} Files",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
        if (filteredDocs.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (folderQuery.isNotBlank()) "No matching documents in this folder."
                        else "No documents yet. Tap Upload or Scan — original format is preserved and opened strictly inside D Locker.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredDocs, key = { it.id }) { doc ->
                RecentDocumentRow(
                    doc = doc,
                    onOpen = { onDocumentTap(doc) },
                    onViewFull = { onViewFullDocument(doc.id) },
                    onPersonalizeName = { onPersonalizeName(doc) },
                    onMoveToFolder = { onMoveDocument(doc) },
                    onManageTags = { onManageDocumentTags(doc) },
                    onToggleOffline = { onToggleDocumentOffline(doc, !doc.isOfflinePinned) },
                    onOpenOrAddQuickView = { onOpenOrAddQuickView(doc) },
                    onEditQuickView = { onEditQuickView(doc) },
                    onScanWithOcria = { onScanDocWithOcria(doc.id) },
                    onDeleteQuickView = { onDeleteQuickView(doc.id) },
                    onToggleFavorite = { onToggleFavorite(doc.id) },
                    onDelete = { onDeleteDocument(doc.id) },
                    viaTagLabel = if (folder.isTagFolder && doc.folderId != folder.id) "#${folder.name}" else null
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

        // 8. Linked Contacts Pill Strip & Quick Notes matching Sheet 2 Phone 2
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Linked Contacts",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Edit",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showEditMetaDialog = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (contactsAndNotes.contacts.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(contactsAndNotes.contacts) { contact ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.surfaceElevated.copy(alpha = 0.85f))
                                    .border(1.dp, colors.glassBorder.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                    .clickable {
                                        context.startActivity(
                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}"))
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Call",
                                    tint = colors.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = contact.name,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        onClick = { showEditMetaDialog = true }
                    ) {
                        Text(
                            text = "Tap to add insurance agents, emergency contacts, or quick notes.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                if (contactsAndNotes.notes.isNotBlank()) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                        Text(
                            text = contactsAndNotes.notes,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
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
            onConfirm = { name, mode, localEncrypt, iconName, colorHex, template, quickShow ->
                onCreateSubfolder(name, mode, localEncrypt, iconName, colorHex, template, quickShow)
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

    if (showDeleteCurrentConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteCurrentConfirm = false },
            title = { Text(if (folder.isTagFolder) "Delete Tag \"#${folder.name}\"?" else "Delete Folder \"${folder.name}\"?") },
            text = {
                Text(
                    if (folder.isTagFolder) {
                        "This removes tag #${folder.name} and moves its tag folder to Trash. Files stored in other folders stay untouched."
                    } else {
                        "Move \"${folder.name}\" and its subfolders to the 30-day Trash Bin?"
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    showDeleteCurrentConfirm = false
                    onDeleteCurrentFolder()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCurrentConfirm = false }) { Text("Cancel") }
            }
        )
    }

    deletingSubfolder?.let { sub ->
        AlertDialog(
            onDismissRequest = { deletingSubfolder = null },
            title = { Text("Delete Subfolder \"${sub.name}\"?") },
            text = {
                Text("Move subfolder \"${sub.name}\" and its nested subfolders to the 30-day Trash Bin?")
            },
            confirmButton = {
                Button(onClick = {
                    val target = sub
                    deletingSubfolder = null
                    onDeleteSubfolder(target)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingSubfolder = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FolderActionChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.92f else 0.78f))
            .border(1.dp, colors.glassBorder.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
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
