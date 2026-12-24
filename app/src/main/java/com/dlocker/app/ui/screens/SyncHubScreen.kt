package com.dlocker.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.R
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderEntity
import com.dlocker.app.data.db.SyncQueueEntity
import com.dlocker.app.ui.components.FileTypeBadge
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.GoogleDriveGlyph
import com.dlocker.app.ui.components.HeroGradientButton
import com.dlocker.app.ui.components.formatFileSize
import com.dlocker.app.ui.components.iconForFolderName
import com.dlocker.app.ui.components.parseHexColor
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.MonoTextStyle
import com.dlocker.app.ui.theme.SemanticColors
import java.util.concurrent.TimeUnit

@Composable
fun SyncHubScreen(
    driveTotalBytes: Long,
    offlineMirrorBytes: Long,
    localOnlyBytes: Long,
    syncQueue: List<SyncQueueEntity>,
    conflicts: List<DocumentEntity>,
    largestFiles: List<DocumentEntity>,
    trashDocs: List<DocumentEntity>,
    trashFolders: List<FolderEntity>,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onCancelQueueItem: (Long) -> Unit,
    onResolveKeepLocal: (Long) -> Unit,
    onResolveKeepServer: (Long) -> Unit,
    onResolveKeepBoth: (Long) -> Unit,
    onOpenDocumentInApp: (Long) -> Unit,
    onRestoreDocument: (Long) -> Unit,
    onDeleteDocumentForever: (DocumentEntity) -> Unit,
    onRestoreFolder: (Long) -> Unit,
    onDeleteFolderForever: (FolderEntity) -> Unit
) {
    val colors = LocalDLockerColors.current
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Overview, 1 = Pending & Conflicts, 2 = Cleanup & Trash

    val totalUsedBytes = driveTotalBytes + localOnlyBytes
    val quotaBytes = 15L * 1024L * 1024L * 1024L // 15 GB standard Google Drive reference
    val usedPercent = ((totalUsedBytes.toDouble() / quotaBytes.toDouble()) * 100.0).coerceIn(0.0, 100.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Centered Brand Emblem + Section Title + Status Pill matching Sheet 5
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.dlocker_emblem),
                    contentDescription = "D Locker",
                    modifier = Modifier.size(38.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when (selectedSection) {
                        0 -> "Sync Hub"
                        1 -> "Pending & Conflicts"
                        else -> "Storage Cleanup"
                    },
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceElevated.copy(alpha = 0.85f))
                        .border(1.dp, colors.glassBorder.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = when (selectedSection) {
                            0 -> if (isSyncing) "My Drive / D-Locker • Syncing..." else "My Drive / D-Locker • Synced"
                            1 -> "${syncQueue.size} Items Pending • ${conflicts.size} Conflicts"
                            else -> "Optimize Vault Storage & Trash"
                        },
                        color = if (selectedSection == 0) SemanticColors.ValidEmerald else colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 2. Sleek 3-Segment View Switcher covering all 3 screens of Sheet 5 cleanly
        item {
            val tabs = listOf(
                "Overview",
                "Queue (${syncQueue.size + conflicts.size})",
                "Cleanup"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated.copy(alpha = 0.8f))
                    .border(1.dp, colors.glassBorder.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = idx == selectedSection
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) colors.accent.copy(alpha = 0.22f) else Color.Transparent
                            )
                            .border(
                                1.dp,
                                if (selected) colors.accent.copy(alpha = 0.6f) else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedSection = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // =========================================================================
        // SECTION 0: SYNC HUB OVERVIEW (Sheet 5 Phone 1)
        // =========================================================================
        if (selectedSection == 0) {
            // Hero Glowing Circular Radial Storage Gauge Ring
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.size(204.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val sweepFraction = (usedPercent.toFloat() / 100f).coerceIn(0.06f, 1f)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 14.dp.toPx()
                            val pad = strokeW / 2f + 10.dp.toPx()
                            val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                            val topLeft = Offset(pad, pad)

                            // Outer ambient aura
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        colors.accent.copy(alpha = 0.18f),
                                        Color.Transparent
                                    )
                                ),
                                radius = size.minDimension / 2f
                            )
                            // Dark glass track ring
                            drawArc(
                                color = colors.surfaceElevated,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW)
                            )
                            // Crisp inner hairline circle
                            drawCircle(
                                color = colors.glassBorder.copy(alpha = 0.35f),
                                radius = (size.minDimension - pad * 2) / 2f - strokeW * 0.72f,
                                style = Stroke(width = 1.dp.toPx())
                            )
                            // Glowing cyan-to-royal-blue storage arc
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        colors.accent,
                                        SemanticColors.ValidEmerald,
                                        colors.accentSecondary,
                                        colors.accent
                                    )
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * sweepFraction,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GoogleDriveGlyph(modifier = Modifier.size(30.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${formatFileSize(totalUsedBytes)} / 15 GB",
                                style = MonoTextStyle,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Used (%.1f%%)".format(usedPercent),
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Storage Breakdown (3 equal glass cards matching Sheet 5 Phone 1)
            item {
                Text(
                    text = "Storage Breakdown",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StorageMetricCard(
                        icon = Icons.Rounded.CloudQueue,
                        title = "Google Drive\nMaster",
                        value = formatFileSize(driveTotalBytes),
                        subtitle = "Synced",
                        color = SemanticColors.CloudSkyBlue,
                        modifier = Modifier.weight(1f)
                    )
                    StorageMetricCard(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Offline SAF\nMirror",
                        value = formatFileSize(offlineMirrorBytes),
                        subtitle = "Up to Date",
                        color = SemanticColors.ValidEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    StorageMetricCard(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = "Local-Only\nVault",
                        value = formatFileSize(localOnlyBytes),
                        subtitle = "Secured",
                        color = SemanticColors.LocalSlate,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Full-Width Luminous Cyan-to-Blue "Sync Now" Button
            item {
                Spacer(Modifier.height(4.dp))
                HeroGradientButton(
                    text = if (isSyncing) "Syncing D-Locker..." else "Sync Now",
                    icon = Icons.Rounded.Sync,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onSyncNow
                )
            }
        }

        // =========================================================================
        // SECTION 1: PENDING UPLOAD QUEUE & CONFLICTS (Sheet 5 Phone 2)
        // =========================================================================
        if (selectedSection == 1) {
            item {
                Text(
                    text = "Pending Upload Queue",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            if (syncQueue.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CloudDone, null, tint = SemanticColors.ValidEmerald)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "All synced folders are up to date with Google Drive.",
                                color = colors.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            } else {
                items(syncQueue, key = { it.queueId }) { item ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 15.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.operation} • ${item.entityType} #${item.entityId}",
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = item.lastError ?: if (isSyncing) "Uploading to D-Locker..." else "Waiting to Sync",
                                        color = if (item.lastError != null) SemanticColors.ConflictCoral else colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onCancelQueueItem(item.queueId) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Cancel, contentDescription = "Cancel", tint = SemanticColors.ConflictCoral)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { if (isSyncing) 0.65f else 0.15f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = colors.accent,
                                trackColor = colors.surfaceElevated
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Conflict Resolution",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            if (conflicts.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No conflicts detected. Server copies are protected against silent overwrites.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(conflicts, key = { "conflict_${it.id}" }) { doc ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        backgroundColor = Color(0xCC2A1216),
                        borderColor = SemanticColors.ConflictCoral.copy(alpha = 0.75f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, null, tint = SemanticColors.ConflictCoral, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Conflict Detected",
                                    color = SemanticColors.ConflictCoral,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Column {
                                Text(
                                    text = doc.effectiveDisplayName,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Version mismatch with cloud version",
                                    color = Color(0xFFD6B8BC),
                                    fontSize = 11.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ConflictActionPill(
                                    label = "Keep Server",
                                    highlighted = false,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onResolveKeepServer(doc.id) }
                                )
                                ConflictActionPill(
                                    label = "Keep New",
                                    highlighted = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onResolveKeepLocal(doc.id) }
                                )
                                ConflictActionPill(
                                    label = "Keep Both",
                                    highlighted = false,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onResolveKeepBoth(doc.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // SECTION 2: STORAGE CLEANUP & 30-DAY TRASH (Sheet 5 Phone 3)
        // =========================================================================
        if (selectedSection == 2) {
            item {
                Text(
                    text = "Large Files",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            if (largestFiles.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No stored files to analyze yet.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(largestFiles.take(8), key = { "large_${it.id}" }) { doc ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 15.dp,
                        onClick = { onOpenDocumentInApp(doc.id) }
                    ) {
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
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatFileSize(doc.fileSizeBytes),
                                    style = MonoTextStyle,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.accent.copy(alpha = 0.14f))
                                    .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .clickable { onOpenDocumentInApp(doc.id) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Inspect", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Soft-Delete Trash (30 Days)",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Items deleted within 30 days can be recovered",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            if (trashFolders.isEmpty() && trashDocs.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Trash Bin is empty.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(trashFolders, key = { "trash_folder_${it.id}" }) { folder ->
                    val daysLeft = computeDaysLeft(folder.deletedAt ?: folder.updatedAt)
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 15.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = iconForFolderName(folder.iconName),
                                contentDescription = null,
                                tint = parseHexColor(folder.accentColorHex, colors.accent),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (folder.isTagFolder) "#${folder.name}" else folder.name,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$daysLeft days left",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { onRestoreFolder(folder.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = SemanticColors.ValidEmerald)
                            }
                            IconButton(onClick = { onDeleteFolderForever(folder) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete Forever", tint = SemanticColors.ConflictCoral)
                            }
                        }
                    }
                }

                items(trashDocs, key = { "trash_doc_${it.id}" }) { doc ->
                    val daysLeft = computeDaysLeft(doc.deletedAt ?: doc.modifiedAt)
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 15.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FileTypeBadge(doc.fileName)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.effectiveDisplayName,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatFileSize(doc.fileSizeBytes)} • $daysLeft days left",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { onRestoreDocument(doc.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = SemanticColors.ValidEmerald)
                            }
                            IconButton(onClick = { onDeleteDocumentForever(doc) }, modifier = Modifier.size(32.dp)) {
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
private fun StorageMetricCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalDLockerColors.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        backgroundColor = colors.surface.copy(alpha = if (colors.isLight) 0.96f else 0.86f),
        borderColor = colors.glassBorder.copy(alpha = 0.42f)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                color = colors.textSecondary,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 2
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MonoTextStyle,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun ConflictActionPill(
    label: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (highlighted) Brush.horizontalGradient(listOf(colors.accent, colors.accentSecondary))
                else Brush.horizontalGradient(listOf(Color(0xFF28303E), Color(0xFF28303E)))
            )
            .border(
                1.dp,
                if (highlighted) colors.accent else Color(0xFF475569),
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

private fun computeDaysLeft(deletedAtMillis: Long): Long {
    val elapsedDays = TimeUnit.MILLISECONDS.toDays((System.currentTimeMillis() - deletedAtMillis).coerceAtLeast(0L))
    return (30L - elapsedDays).coerceIn(1L, 30L)
}
