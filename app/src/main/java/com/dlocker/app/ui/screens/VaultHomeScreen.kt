package com.dlocker.app.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderWithCount
import com.dlocker.app.data.db.TagWithCount
import com.dlocker.app.data.model.DocumentCategoryTemplate
import com.dlocker.app.data.model.DocumentQuickViewCard
import com.dlocker.app.data.model.StorageMode
import com.dlocker.app.ui.components.DLockerBrandHeader
import com.dlocker.app.ui.components.DLockerSwitch
import com.dlocker.app.ui.components.FileTypeBadge
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.GlassIconButton
import com.dlocker.app.ui.components.HeroGradientButton
import com.dlocker.app.ui.components.StatusPill
import com.dlocker.app.ui.components.formatFileSize
import com.dlocker.app.ui.components.iconForFolderName
import com.dlocker.app.ui.components.parseHexColor
import com.dlocker.app.ui.components.statusColorFor
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.MonoTextStyle
import com.dlocker.app.ui.theme.SemanticColors
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun VaultHomeScreen(
    tagsWithCounts: List<TagWithCount>,
    rootFolders: List<FolderWithCount>,
    favoriteDocs: List<DocumentEntity>,
    recentDocs: List<DocumentEntity>,
    offlineCount: Int,
    searchQuery: String,
    searchResults: List<DocumentEntity>,
    lastSyncTimeMillis: Long,
    isSyncing: Boolean,
    driveConnected: Boolean,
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
    onOpenTagFolder: (Long) -> Unit,
    onCreateTagClick: () -> Unit,
    onEditTag: (TagWithCount) -> Unit,
    onDeleteTag: (TagWithCount) -> Unit,
    onOpenFolder: (Long) -> Unit,
    onEditFolder: (FolderWithCount) -> Unit,
    onDeleteFolder: (FolderWithCount) -> Unit,
    onOpenOfflineCollection: () -> Unit,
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
    onBatchScanAllDocs: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onDeleteDocument: (Long) -> Unit,
    onOpenTrash: () -> Unit,
    onCreateFolder: (
        name: String,
        storageMode: StorageMode,
        localEncrypt: Boolean,
        iconName: String,
        accentColorHex: String,
        template: DocumentCategoryTemplate,
        quickShow: Boolean
    ) -> Unit
) {
    val colors = LocalDLockerColors.current
    var overflowExpanded by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Bar: Official Emblem + Wordmark on left; Glass Lock Button + Overflow Menu on right
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DLockerBrandHeader()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.Lock,
                        contentDescription = "Quick Lock Vault",
                        tint = colors.accent,
                        borderColor = colors.accent.copy(alpha = 0.55f),
                        onClick = onQuickLockClick
                    )
                    Box {
                        GlassIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "Vault Options",
                            tint = colors.textPrimary,
                            onClick = { overflowExpanded = true }
                        )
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
                                text = { Text("New Tag & Folder") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Label, null) },
                                onClick = {
                                    overflowExpanded = false
                                    onCreateTagClick()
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
                    cornerRadius = 14.dp,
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

        // 2. Pill Glass Search Bar + Quick Document Scanner Button on right edge
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                backgroundColor = colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.92f else 0.72f),
                borderColor = colors.glassBorder.copy(alpha = 0.45f)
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
                                text = "Search documents...",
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
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = "Quick Document Scanner",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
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
            return@LazyColumn
        }

        // 3. Google Drive Sync Status Bar matching Sheet 2 Phone 1
        if (showSyncBanner) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    borderColor = colors.glassBorder.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudQueue,
                            contentDescription = "Google Drive",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isSyncing -> "Google Drive • Syncing..."
                                    driveConnected -> "Google Drive • Up to date"
                                    else -> "Google Drive • Connect"
                                },
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isSyncing -> "Auto-syncing D-Locker folders..."
                                    !driveConnected -> "Tap Sync to Sign in with Google"
                                    lastSyncTimeMillis == 0L -> "Auto-sync active • My Drive / D-Locker"
                                    else -> "Synced ${formatRelativeTime(lastSyncTimeMillis)}"
                                },
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(colors.accent, colors.accentSecondary)
                                    )
                                )
                                .clickable(onClick = onSyncNowClick)
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sync",
                                color = if (colors.isLight) Color.White else colors.syncButtonText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // 4A. Bento Tag Folders (Sleek Horizontal 2x2 Bento Glass Tiles matching Sheet 2 Phone 1!)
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
                val isTagTile: Boolean = false,
                val onEdit: (() -> Unit)? = null,
                val onDelete: (() -> Unit)? = null,
                val onClick: () -> Unit
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bento Tag Folders",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "+ New Tag",
                    color = colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCreateTagClick)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(8.dp))

            val tagTiles = mutableListOf<HomeTileSpec>()
            tagsWithCounts.forEachIndexed { idx, tag ->
                val accent = parseHexColor(tag.colorHex, colors.accent)
                val bg = if (idx < 3) bentoPalette[idx] else accent.copy(alpha = if (colors.isLight) 0.14f else 0.20f)
                tagTiles.add(
                    HomeTileSpec(
                        key = "tag_${tag.id}",
                        title = tag.name,
                        countText = "${tag.documentCount} items",
                        iconName = tag.iconName,
                        accent = accent,
                        bg = bg,
                        isTagTile = true,
                        onEdit = { onEditTag(tag) },
                        onDelete = { onDeleteTag(tag) },
                        onClick = { tag.folderId?.let(onOpenTagFolder) }
                    )
                )
            }
            if (showOfflineTile) {
                tagTiles.add(
                    HomeTileSpec(
                        key = "offline_tile",
                        title = "Offline Available",
                        countText = "$offlineCount items",
                        iconName = "cloud_done",
                        accent = SemanticColors.EncryptedViolet,
                        bg = colors.bentoOfflineBg,
                        onClick = onOpenOfflineCollection
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tagTiles.chunked(2).forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTiles.forEach { tile ->
                            HorizontalBentoCard(
                                title = tile.title,
                                countText = tile.countText,
                                iconName = tile.iconName,
                                accentColor = tile.accent,
                                backgroundColor = tile.bg,
                                isAddCard = tile.isAddButton,
                                isTagCard = tile.isTagTile,
                                onEdit = tile.onEdit,
                                onDelete = tile.onDelete,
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

            Spacer(Modifier.height(14.dp))

            // 4B. My Folders (Custom User Folders + New Folder Bento Tile)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "My Folders",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "${rootFolders.size} folders",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(8.dp))

            val folderTiles = mutableListOf<HomeTileSpec>()
            rootFolders.forEach { folder ->
                val accent = parseHexColor(folder.accentColorHex, colors.accent)
                val bg = accent.copy(alpha = if (colors.isLight) 0.14f else 0.18f)
                folderTiles.add(
                    HomeTileSpec(
                        key = "folder_${folder.id}",
                        title = folder.name,
                        countText = "${folder.documentCount} items",
                        iconName = folder.iconName,
                        accent = accent,
                        bg = bg,
                        onEdit = { onEditFolder(folder) },
                        onDelete = { onDeleteFolder(folder) },
                        onClick = { onOpenFolder(folder.id) }
                    )
                )
            }
            folderTiles.add(
                HomeTileSpec(
                    key = "new_folder_tile",
                    title = "New Folder",
                    countText = "Tap to create",
                    iconName = "add_folder",
                    accent = colors.accent,
                    bg = colors.glassCard,
                    isAddButton = true,
                    onClick = { showCreateFolderDialog = true }
                )
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                folderTiles.chunked(2).forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTiles.forEach { tile ->
                            HorizontalBentoCard(
                                title = tile.title,
                                countText = tile.countText,
                                iconName = tile.iconName,
                                accentColor = tile.accent,
                                backgroundColor = tile.bg,
                                isAddCard = tile.isAddButton,
                                isTagCard = false,
                                onEdit = tile.onEdit,
                                onDelete = tile.onDelete,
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

        // 5. Pinned Favorites Compact Horizontal Strip matching Sheet 2 Phone 1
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
                        fontSize = 15.sp
                    )
                    Text(
                        text = "${favoriteDocs.size} pinned",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (favoriteDocs.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                        Text(
                            text = "Star any document to pin it here for instant 1-tap access.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(favoriteDocs, key = { "fav_${it.id}" }) { doc ->
                            GlassCard(
                                modifier = Modifier
                                    .width(108.dp)
                                    .height(74.dp),
                                cornerRadius = 14.dp,
                                backgroundColor = colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.94f else 0.78f),
                                borderColor = colors.glassBorder.copy(alpha = 0.4f),
                                onClick = { onDocumentTap(doc) }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Favorite",
                                            tint = SemanticColors.GoldStar,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = doc.effectiveDisplayName,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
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

        // 6. Recent Documents Clean Structured List matching Sheet 2 Phone 1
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
                        fontSize = 15.sp
                    )
                    Text(
                        text = "${recentDocs.size} files",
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
                                text = "Open any tag or folder above to upload PDFs, Word, Excel, or Images in original format and view them strictly inside D Locker.",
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

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            title = "Create New Folder",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, mode, localEncrypt, iconName, colorHex, template, quickShow ->
                onCreateFolder(name, mode, localEncrypt, iconName, colorHex, template, quickShow)
                showCreateFolderDialog = false
            }
        )
    }
}

/**
 * Horizontal Bento Tag/Folder Glass Tile matching Sheet 2 Phone 1:
 * vibrant left icon + crisp title & item count + compact corner 3-dot menu for Edit/Delete.
 */
@Composable
private fun HorizontalBentoCard(
    title: String,
    countText: String,
    iconName: String,
    accentColor: Color,
    backgroundColor: Color,
    isAddCard: Boolean = false,
    isTagCard: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    GlassCard(
        modifier = modifier.heightIn(min = 76.dp),
        cornerRadius = 16.dp,
        backgroundColor = backgroundColor,
        borderColor = accentColor.copy(alpha = if (isAddCard) 0.55f else 0.42f),
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp,
                        end = if (onEdit != null || onDelete != null) 28.dp else 12.dp,
                        top = 14.dp,
                        bottom = 14.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isAddCard) Icons.Rounded.CreateNewFolder else iconForFolderName(iconName),
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = countText,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onEdit != null || onDelete != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                ) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options",
                            tint = colors.textSecondary.copy(alpha = 0.85f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (onEdit != null) {
                            DropdownMenuItem(
                                text = { Text(if (isTagCard) "Edit Tag" else "Edit Folder") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                }
                            )
                        }
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = { Text(if (isTagCard) "Delete Tag" else "Delete Folder") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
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
    onManageTags: (() -> Unit)? = null,
    onToggleOffline: (() -> Unit)? = null,
    onOpenOrAddQuickView: (() -> Unit)? = null,
    onEditQuickView: (() -> Unit)? = null,
    onScanWithOcria: (() -> Unit)? = null,
    onDeleteQuickView: (() -> Unit)? = null,
    viaTagLabel: String? = null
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
        cornerRadius = 15.dp,
        backgroundColor = colors.surface.copy(alpha = if (colors.isLight) 0.96f else 0.82f),
        borderColor = if (hasQuickView) colors.accent.copy(alpha = 0.38f) else colors.glassBorder.copy(alpha = 0.30f),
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
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${formatFileSize(doc.fileSizeBytes)} • ${formatRelativeTime(doc.modifiedAt)}",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (doc.isOfflinePinned) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "• Offline",
                                color = SemanticColors.ValidEmerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!viaTagLabel.isNullOrBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = viaTagLabel,
                                color = SemanticColors.EncryptedViolet,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                StatusPill(label = statusLabel, color = statusColor)
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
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
                        if (onManageTags != null) {
                            DropdownMenuItem(
                                text = { Text("Manage Tags") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Label, null) },
                                onClick = {
                                    menuExpanded = false
                                    onManageTags()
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

            // Compact Inline Quick View Preview Strip
            val previewFields = parsedQuickView?.fields?.take(2).orEmpty()
            if (previewFields.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.65f else 0.55f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    previewFields.forEach { field ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accent.copy(alpha = 0.08f))
                                .border(0.75.dp, colors.accent.copy(alpha = 0.24f), RoundedCornerShape(8.dp))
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

/**
 * Sleek bottom-anchored glassmorphic "Create New Folder" sheet matching Sheet 2 Phone 3:
 * - Folder Name glowing field
 * - 2-segment Storage Mode toggle (Server Synced | Local-Only) + offline/local-protection options
 * - Visual Icon Picker boxes + circular Accent Color swatches with checkmark
 * - Template pill selector row
 * - Luminous cyan-to-blue gradient "Create Folder" CTA button
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateFolderDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        storageMode: StorageMode,
        localEncrypt: Boolean,
        iconName: String,
        accentColorHex: String,
        template: DocumentCategoryTemplate,
        quickShow: Boolean
    ) -> Unit
) {
    val colors = LocalDLockerColors.current
    var name by remember { mutableStateOf("") }
    var isLocalOnly by remember { mutableStateOf(false) }
    var pinOffline by remember { mutableStateOf(false) }
    var localEncrypt by remember { mutableStateOf(true) }
    var selectedIcon by remember { mutableStateOf("folder") }
    var selectedColorHex by remember { mutableStateOf("#38E8FF") }
    var template by remember { mutableStateOf(DocumentCategoryTemplate.BLANK) }
    var quickShow by remember { mutableStateOf(false) }

    val iconChoices = listOf(
        "folder",
        "directions_car",
        "badge",
        "account_balance",
        "home",
        "medical_services"
    )
    val colorChoices = listOf("#38E8FF", "#10B981", "#F59E0B", "#A855F7", "#EF4444", "#3B82F6")

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surface,
        scrimColor = Color.Black.copy(alpha = 0.60f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.textSecondary.copy(alpha = 0.4f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary)
                }
            }

            // Scrollable Form Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Folder Name
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Folder Name", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text("e.g. Bike 2 (MH-14-YY-5678)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Storage Mode Segmented Control (Server Synced | Local-Only)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Storage Mode", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.glassBorder.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SegmentPill(
                            label = "Server Synced",
                            icon = Icons.Rounded.CloudQueue,
                            selected = !isLocalOnly,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                isLocalOnly = false
                                localEncrypt = true
                            }
                        )
                        SegmentPill(
                            label = "Local-Only",
                            icon = Icons.Rounded.PhoneAndroid,
                            selected = isLocalOnly,
                            modifier = Modifier.weight(1f),
                            onClick = { isLocalOnly = true }
                        )
                    }

                    if (!isLocalOnly) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Keep Offline Available on Phone",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            )
                            DLockerSwitch(checked = pinOffline, onCheckedChange = { pinOffline = it })
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Private Local Protection",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            )
                            DLockerSwitch(checked = localEncrypt, onCheckedChange = { localEncrypt = it })
                        }
                    }
                }

                // Icon & Accent Color Picker matching Sheet 2 Phone 3
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Icon & Accent Color", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        iconChoices.forEach { key ->
                            val selected = selectedIcon == key
                            val activeColor = parseHexColor(selectedColorHex, colors.accent)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) activeColor.copy(alpha = 0.2f) else colors.surfaceElevated
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) activeColor else colors.glassBorder.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedIcon = key },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = iconForFolderName(key),
                                    contentDescription = key,
                                    tint = if (selected) activeColor else colors.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        colorChoices.forEach { hex ->
                            val swatch = parseHexColor(hex)
                            val selected = selectedColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Template Pill Selector Row
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Template", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DocumentCategoryTemplate.entries) { tpl ->
                            val selected = template == tpl
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (selected) colors.accent.copy(alpha = 0.18f) else colors.surfaceElevated
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) colors.accent else colors.glassBorder.copy(alpha = 0.35f),
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable {
                                        template = tpl
                                        selectedIcon = tpl.defaultIcon
                                        selectedColorHex = tpl.defaultAccentHex
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = tpl.displayName,
                                    color = if (selected) colors.textPrimary else colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }

            // Pinned Bottom Action Footer with generous safe margin above Android navigation bar
            HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.25f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp)
            ) {
                HeroGradientButton(
                    text = "Create Folder",
                    icon = Icons.Rounded.CreateNewFolder,
                    enabled = name.isNotBlank(),
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (name.isNotBlank()) {
                            val resolvedMode = when {
                                isLocalOnly -> StorageMode.LOCAL_ONLY
                                pinOffline -> StorageMode.OFFLINE_PINNED
                                else -> StorageMode.SERVER_ONLY
                            }
                            onConfirm(
                                name.trim(),
                                resolvedMode,
                                localEncrypt,
                                selectedIcon,
                                selectedColorHex,
                                template,
                                quickShow
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SegmentPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.22f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent.copy(alpha = 0.65f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.textSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

private val quickViewJsonParser = Json { ignoreUnknownKeys = true }

fun formatRelativeTime(timestampMillis: Long): String {
    val diff = System.currentTimeMillis() - timestampMillis
    val mins = TimeUnit.MILLISECONDS.toMinutes(diff)
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 24 * 60 -> "Today, ${SimpleDateFormat("HH:mm", Locale.US).format(Date(timestampMillis))}"
        mins < 48 * 60 -> "Yesterday"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(timestampMillis))
    }
}
