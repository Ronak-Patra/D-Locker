package com.dlocker.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderEntity
import com.dlocker.app.ui.components.FileTypeBadge
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.iconForFolderName
import com.dlocker.app.ui.components.parseHexColor
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.SemanticColors

@Composable
fun TrashBinScreen(
    trashDocs: List<DocumentEntity>,
    trashFolders: List<FolderEntity>,
    onBack: () -> Unit,
    onRestore: (Long) -> Unit,
    onDeleteForever: (DocumentEntity) -> Unit,
    onRestoreFolder: (Long) -> Unit,
    onDeleteFolderForever: (FolderEntity) -> Unit
) {
    val colors = LocalDLockerColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Column {
                    Text("30-Day Trash Bin", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("Deleted folders & documents recover cleanly within 30 days", color = colors.textSecondary, fontSize = 12.sp)
                }
            }
        }
        if (trashDocs.isEmpty() && trashFolders.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Trash Bin is empty.",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            if (trashFolders.isNotEmpty()) {
                item {
                    Text(
                        text = "Deleted Folders (${trashFolders.size})",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                items(trashFolders, key = { "folder_${it.id}" }) { folder ->
                    val accent = parseHexColor(folder.accentColorHex, colors.accent)
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = iconForFolderName(folder.iconName),
                                contentDescription = null,
                                tint = accent
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (folder.isTagFolder) "#${folder.name} (Tag Folder)" else folder.name,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Deleted • ${formatRelativeTime(folder.deletedAt ?: folder.updatedAt)}",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { onRestoreFolder(folder.id) }) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore Folder", tint = SemanticColors.ValidEmerald)
                            }
                            IconButton(onClick = { onDeleteFolderForever(folder) }) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete Folder Forever", tint = SemanticColors.ConflictCoral)
                            }
                        }
                    }
                }
            }
            if (trashDocs.isNotEmpty()) {
                item {
                    Text(
                        text = "Deleted Documents (${trashDocs.size})",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                items(trashDocs, key = { "doc_${it.id}" }) { doc ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FileTypeBadge(doc.fileName)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.effectiveDisplayName,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Deleted • ${formatRelativeTime(doc.deletedAt ?: doc.modifiedAt)}",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { onRestore(doc.id) }) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = SemanticColors.ValidEmerald)
                            }
                            IconButton(onClick = { onDeleteForever(doc) }) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete Forever", tint = SemanticColors.ConflictCoral)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineAvailableScreen(
    offlineDocs: List<DocumentEntity>,
    onBack: () -> Unit,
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
    onToggleFavorite: (Long) -> Unit,
    onDeleteDocument: (Long) -> Unit
) {
    val colors = LocalDLockerColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Column {
                    Text("Offline Available (${offlineDocs.size})", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("Documents available 100% offline inside D Locker", color = colors.textSecondary, fontSize = 12.sp)
                }
            }
        }
        if (offlineDocs.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No offline-pinned documents yet. Enable Offline Mode inside any folder or add Local-Only documents.",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(offlineDocs, key = { it.id }) { doc ->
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
                    onDelete = { onDeleteDocument(doc.id) }
                )
            }
        }
    }
}
