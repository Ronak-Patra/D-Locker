package com.dlocker.app.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderWithCount
import com.dlocker.app.data.model.AppUpdateManifest
import com.dlocker.app.data.model.DocumentCategoryTemplate
import com.dlocker.app.data.model.DocumentQuickViewCard
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.ui.theme.MonoTextStyle
import kotlinx.serialization.json.Json
import com.dlocker.app.ui.components.DLockerBrandHeader
import com.dlocker.app.ui.components.FileTypeBadge
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.StatusPill
import com.dlocker.app.ui.components.iconForFolderName
import com.dlocker.app.ui.components.parseHexColor
import com.dlocker.app.ui.components.statusColorFor
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.SemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun VaultHomeScreen(
    rootFolders: List<FolderWithCount>,
    favoriteDocs: List<DocumentEntity>,
    recentDocs: List<DocumentEntity>,
    offlineCount: Int,
    searchQuery: String,
    searchResults: List<DocumentEntity>,
    lastSyncTimeMillis: Long,
    isSyncing: Boolean,
    driveConnected: Boolean,
    availableUpdate: AppUpdateManifest?,
    updateDownloadProgress: Int?,
    batchScanStatus: String?,
    showSyncBanner: Boolean,
    showOfflineTile: Boolean,
    showFavorites: Boolean,
    showRecentDocs: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onQuickScanClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onQuickLockClick: () -> Unit,
    onCustomizeHomeClick: () -> Unit,
    onDownloadUpdateClick: () -> Unit,
    onOpenFolder: (Long) -> Unit,
    onOpenOfflineCollection: () -> Unit,
    onDocumentTap: (DocumentEntity) -> Unit,
    onViewFullDocument: (Long) -> Unit,
    onPersonalizeName: (DocumentEntity) -> Unit,
    onMoveDocument: (DocumentEntity) -> Unit,
    onToggleDocumentOffline: (DocumentEntity, Boolean) -> Unit,
    onOpenOrAddQuickView: (DocumentEntity) -> Unit,
    onEditQuickView: (DocumentEntity) -> Unit,
    onScanDocWithOcria: (Long) -> Unit,
    onDeleteQuickView: (Long) -> Unit,
    onBatchScanAllDocs: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onDeleteDocument: (Long) -> Unit,
    onOpenTrash: () -> Unit,
    onCreateFolder: (
        name: String,
        storageMode: StorageMode,
        localEncrypt: Boolean,
        template: DocumentCategoryTemplate,
        quickShow: Boolean
    ) -> Unit
) {
    val colors = LocalDLockerColors.current
    val context = LocalContext.current
    var overflowExpanded by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Bar: Official Mini Logo + Wordmark, Biometric Quick-Lock, Overflow Menu
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DLockerBrandHeader()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCustomizeHomeClick) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Customize Home Page",
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = onQuickLockClick) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Quick Lock Vault",
                            tint = colors.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { overflowExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More Options",
                                tint = colors.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Customize Home Page") },
                                leadingIcon = { Icon(Icons.Rounded.Tune, null) },
                                onClick = {
                                    overflowExpanded = false
                                    onCustomizeHomeClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New Custom Folder") },
                                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                                onClick = {
                                    overflowExpanded = false
                                    showCreateFolderDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Scan All Docs (OCRia-nano)") },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null) },
                                onClick = {
                                    overflowExpanded = false
                                    onBatchScanAllDocs()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("30-Day Trash Bin") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenTrash()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Live Inbuilt OCRia-nano Batch Scan Progress Banner
        if (!batchScanStatus.isNullOrBlank()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = colors.accent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = batchScanStatus,
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Optional In-App GitHub Update Available Banner (downloads & installs directly from Ronak-Patra/D-Locker)
        if (availableUpdate != null) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = SemanticColors.ExpiringAmber,
                    onClick = {
                        if (updateDownloadProgress == null) onDownloadUpdateClick()
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = SemanticColors.ExpiringAmber
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (updateDownloadProgress != null) {
                                    "Downloading v${availableUpdate.versionName} ($updateDownloadProgress%)..."
                                } else {
                                    "Update Available: v${availableUpdate.versionName}"
                                },
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = availableUpdate.changelog.ifBlank { "Tap to download & install from GitHub" },
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (updateDownloadProgress == null) {
                            StatusPill(label = "Install", color = SemanticColors.ExpiringAmber)
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = SemanticColors.ExpiringAmber
                            )
                        }
                    }
                }
            }
        }

        // 2. Global Search Bar + Quick Document Scanner Button on right edge
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search documents, OCR text, reg nos...",
                                color = colors.textSecondary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    IconButton(
                        onClick = onQuickScanClick,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = "Quick Document Scanner",
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Live FTS / Search Results when user types
        if (searchQuery.isNotBlank()) {
            item {
                Text(
                    text = "Search Results (${searchResults.size})",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            if (searchResults.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No matching documents found in vault or OCR index.",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(searchResults, key = { "search_${it.id}" }) { doc ->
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
            return@LazyColumn
        }

        // 3. Google Drive Sync Banner Card (customizable visibility)
        if (showSyncBanner) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = colors.accent.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF4285F4), Color(0xFF34A853), Color(0xFFFBBC05))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "Google Drive",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Drive Sync",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = when {
                                    isSyncing -> "Syncing D-Locker..."
                                    !driveConnected -> "Tap Sync to Sign in with Google"
                                    lastSyncTimeMillis == 0L -> "My Drive / D-Locker • Ready"
                                    else -> "D-Locker • ${formatRelativeTime(lastSyncTimeMillis)}"
                                },
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Sync Healthy",
                            tint = SemanticColors.ValidEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.syncButtonBg)
                                .clickable(onClick = onSyncNowClick)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = colors.syncButtonText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Sync",
                                    color = colors.syncButtonText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Uniform 2-Column Bento Category Grid (ALL default & newly created folders share the exact same Bento Card format!)
        item {
            val bentoPalette = listOf(
                colors.bentoVehicleBg,
                colors.bentoIdBg,
                colors.bentoCustomBg,
                colors.bentoOfflineBg
            )
            data class HomeTileSpec(
                val key: String,
                val title: String,
                val countText: String,
                val iconName: String,
                val accent: Color,
                val bg: Color,
                val isAddButton: Boolean = false,
                val onClick: () -> Unit
            )

            val tiles = mutableListOf<HomeTileSpec>()
            rootFolders.forEachIndexed { idx, folder ->
                val accent = parseHexColor(folder.accentColorHex, colors.accent)
                val bg = if (idx < 3) bentoPalette[idx] else accent.copy(alpha = if (colors.isLight) 0.16f else 0.22f)
                tiles.add(
                    HomeTileSpec(
                        key = "folder_${folder.id}",
                        title = folder.name,
                        countText = "(${folder.documentCount})",
                        iconName = folder.iconName,
                        accent = accent,
                        bg = bg,
                        onClick = { onOpenFolder(folder.id) }
                    )
                )
            }
            if (showOfflineTile) {
                tiles.add(
                    HomeTileSpec(
                        key = "offline_tile",
                        title = "Offline Available",
                        countText = "($offlineCount)",
                        iconName = "cloud_done",
                        accent = SemanticColors.ExpiringAmber,
                        bg = colors.bentoOfflineBg,
                        onClick = onOpenOfflineCollection
                    )
                )
            }
            tiles.add(
                HomeTileSpec(
                    key = "new_folder_tile",
                    title = "New Folder",
                    countText = "Tap to add",
                    iconName = "add_folder",
                    accent = colors.accent,
                    bg = colors.glassCard,
                    isAddButton = true,
                    onClick = { showCreateFolderDialog = true }
                )
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(2).forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTiles.forEach { tile ->
                            BentoCategoryCard(
                                title = tile.title,
                                countText = tile.countText,
                                iconName = tile.iconName,
                                accentColor = tile.accent,
                                backgroundColor = tile.bg,
                                isAddCard = tile.isAddButton,
                                modifier = Modifier.weight(1f),
                                onClick = tile.onClick
                            )
                        }
                        if (rowTiles.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 5. Pinned Favorites Strip (customizable visibility)
        if (showFavorites) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pinned Favorites",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "${favoriteDocs.size} pinned",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (favoriteDocs.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                        Text(
                            text = "Star any document to pin it here for instant 1-tap offline access.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(favoriteDocs, key = { "fav_${it.id}" }) { doc ->
                            GlassCard(
                                modifier = Modifier.width(126.dp),
                                cornerRadius = 14.dp,
                                onClick = { onDocumentTap(doc) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        FileTypeBadge(doc.fileName)
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Favorite",
                                            tint = SemanticColors.GoldStar,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = doc.effectiveDisplayName,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Recent Documents List (customizable visibility)
        if (showRecentDocs) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Documents",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "${recentDocs.size} items",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (recentDocs.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Your Vault is Ready",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Open any folder above to upload PDFs, Word, Excel, or Images in original format and view them directly inside D Locker.",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(recentDocs, key = { "recent_${it.id}" }) { doc ->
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
        }
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            title = "Create Custom Folder",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, mode, localEncrypt, template, quickShow ->
                onCreateFolder(name, mode, localEncrypt, template, quickShow)
                showCreateFolderDialog = false
            }
        )
    }
}

@Composable
private fun BentoCategoryCard(
    title: String,
    countText: String,
    iconName: String,
    accentColor: Color,
    backgroundColor: Color,
    isAddCard: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    GlassCard(
        modifier = modifier.height(106.dp),
        cornerRadius = 18.dp,
        backgroundColor = backgroundColor,
        borderColor = accentColor.copy(alpha = if (isAddCard) 0.5f else 0.35f),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isAddCard) Icons.Rounded.CreateNewFolder else iconForFolderName(iconName),
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = countText,
                color = colors.textSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun RecentDocumentRow(
    doc: DocumentEntity,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onViewFull: (() -> Unit)? = null,
    onPersonalizeName: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null,
    onToggleOffline: (() -> Unit)? = null,
    onOpenOrAddQuickView: (() -> Unit)? = null,
    onEditQuickView: (() -> Unit)? = null,
    onScanWithOcria: (() -> Unit)? = null,
    onDeleteQuickView: (() -> Unit)? = null
) {
    val colors = LocalDLockerColors.current
    var menuExpanded by remember { mutableStateOf(false) }
    val isCloudOnly = !doc.isOfflinePinned && doc.localSafUri == null
    val parsedQuickView = remember(doc.quickViewJson) {
        doc.quickViewJson?.let { raw ->
            runCatching { quickViewJsonParser.decodeFromString<DocumentQuickViewCard>(raw) }.getOrNull()
        }
    }
    val hasQuickView = parsedQuickView != null
    val (statusLabel, statusColor) = statusColorFor(doc.statusBadge, isCloudOnly)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        borderColor = if (hasQuickView) colors.accent.copy(alpha = 0.45f) else colors.glassBorder,
        onClick = onOpen
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FileTypeBadge(doc.fileName)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.effectiveDisplayName,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!doc.displayName.isNullOrBlank()) {
                        Text(
                            text = doc.fileName,
                            color = colors.textSecondary.copy(alpha = 0.8f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Modified • ${formatRelativeTime(doc.modifiedAt)}",
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                        if (doc.isOfflinePinned) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Offline",
                                color = SemanticColors.ValidEmerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (hasQuickView) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "✦ Quick View",
                                color = colors.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
                StatusPill(label = statusLabel, color = statusColor)
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Document actions",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (onPersonalizeName != null) {
                            DropdownMenuItem(
                                text = { Text("Personalize / Rename") },
                                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                                onClick = {
                                    menuExpanded = false
                                    onPersonalizeName()
                                }
                            )
                        }
                        if (onMoveToFolder != null) {
                            DropdownMenuItem(
                                text = { Text("Move to Folder") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) },
                                onClick = {
                                    menuExpanded = false
                                    onMoveToFolder()
                                }
                            )
                        }
                        if (onToggleOffline != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (doc.isOfflinePinned) "Turn OFF Offline Available"
                                        else "Turn ON Offline Available"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (doc.isOfflinePinned) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                                        null
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleOffline()
                                }
                            )
                        }
                        if (onOpenOrAddQuickView != null) {
                            DropdownMenuItem(
                                text = { Text(if (hasQuickView) "Open Quick View Card" else "Add Quick View Card") },
                                leadingIcon = { Icon(Icons.Rounded.ViewAgenda, null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenOrAddQuickView()
                                }
                            )
                        }
                        if (hasQuickView && onEditQuickView != null) {
                            DropdownMenuItem(
                                text = { Text("Edit Quick View Card") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = {
                                    menuExpanded = false
                                    onEditQuickView()
                                }
                            )
                        }
                        if (onScanWithOcria != null) {
                            DropdownMenuItem(
                                text = { Text("Scan with OCRia-nano") },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null) },
                                onClick = {
                                    menuExpanded = false
                                    onScanWithOcria()
                                }
                            )
                        }
                        if (hasQuickView && onDeleteQuickView != null) {
                            DropdownMenuItem(
                                text = { Text("Delete Quick View Card") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteQuickView()
                                }
                            )
                        }
                        if (onViewFull != null) {
                            DropdownMenuItem(
                                text = { Text("View Full Document") },
                                leadingIcon = { Icon(Icons.Rounded.Description, null) },
                                onClick = {
                                    menuExpanded = false
                                    onViewFull()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (doc.isFavorite) "Unpin Favorite" else "Pin to Favorites") },
                            leadingIcon = {
                                Icon(
                                    if (doc.isFavorite) Icons.Rounded.StarOutline else Icons.Rounded.Star,
                                    null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Move Document to Trash") },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            // Stylish Inline Quick View Preview Strip (shows top 2 key-value highlights right on the card!)
            val previewFields = parsedQuickView?.fields?.take(2).orEmpty()
            if (previewFields.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.7f else 0.55f))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    previewFields.forEach { field ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accent.copy(alpha = 0.09f))
                                .border(0.75.dp, colors.accent.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = field.key.uppercase(),
                                    color = colors.textSecondary,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = field.value,
                                    style = MonoTextStyle,
                                    color = colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateFolderDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        storageMode: StorageMode,
        localEncrypt: Boolean,
        template: DocumentCategoryTemplate,
        quickShow: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var storageMode by remember { mutableStateOf(StorageMode.SERVER_ONLY) }
    var localEncrypt by remember { mutableStateOf(true) }
    var template by remember { mutableStateOf(DocumentCategoryTemplate.BLANK) }
    var quickShow by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder Name (e.g. Bike 1, Tax 2026)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Storage Mode", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StorageMode.entries.forEach { mode ->
                        FilterChip(
                            selected = storageMode == mode,
                            onClick = {
                                storageMode = mode
                                if (mode != StorageMode.LOCAL_ONLY) localEncrypt = true
                            },
                            label = { Text(mode.label, fontSize = 11.sp) }
                        )
                    }
                }
                if (storageMode == StorageMode.LOCAL_ONLY) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Private Local Protection", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("Optional only for Local-Only folders", fontSize = 11.sp)
                        }
                        Switch(checked = localEncrypt, onCheckedChange = { localEncrypt = it })
                    }
                } else {
                    Text(
                        text = "Private vault protection is always ON for synced folders.",
                        color = SemanticColors.EncryptedViolet,
                        fontSize = 11.sp
                    )
                }

                Text("Template", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DocumentCategoryTemplate.entries) { tpl ->
                        FilterChip(
                            selected = template == tpl,
                            onClick = { template = tpl },
                            label = { Text(tpl.displayName, fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Glovebox Quick-Show Mode", fontSize = 13.sp)
                    Switch(checked = quickShow, onCheckedChange = { quickShow = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), storageMode, localEncrypt, template, quickShow)
                    }
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private val quickViewJsonParser = Json { ignoreUnknownKeys = true }

fun formatRelativeTime(timestampMillis: Long): String {
    val diff = System.currentTimeMillis() - timestampMillis
    val mins = TimeUnit.MILLISECONDS.toMinutes(diff)
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "$mins min ago"
        mins < 24 * 60 -> "Today"
        mins < 48 * 60 -> "Yesterday"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(timestampMillis))
    }
}
