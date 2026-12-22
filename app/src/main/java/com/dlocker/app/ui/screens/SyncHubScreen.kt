package com.dlocker.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.SyncQueueEntity
import com.dlocker.app.ui.components.FileTypeBadge
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.StatusPill
import com.dlocker.app.ui.components.formatFileSize
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.MonoTextStyle
import com.dlocker.app.ui.theme.SemanticColors

@Composable
fun SyncHubScreen(
    driveTotalBytes: Long,
    offlineMirrorBytes: Long,
    localOnlyBytes: Long,
    syncQueue: List<SyncQueueEntity>,
    conflicts: List<DocumentEntity>,
    largestFiles: List<DocumentEntity>,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onCancelQueueItem: (Long) -> Unit,
    onResolveKeepLocal: (Long) -> Unit,
    onResolveKeepServer: (Long) -> Unit,
    onResolveKeepBoth: (Long) -> Unit,
    onOpenDocumentInApp: (Long) -> Unit
) {
    val colors = LocalDLockerColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Sync Hub",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "Server-Master One-Sided Encrypted Sync (.dloc)",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.syncButtonBg,
                        contentColor = colors.syncButtonText
                    )
                ) {
                    Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isSyncing) "Syncing..." else "Sync Now",
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 1. Storage Dashboard
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StorageMetricCard(
                    title = "Drive Master",
                    value = formatFileSize(driveTotalBytes),
                    subtitle = "Mandatory .dloc",
                    color = SemanticColors.CloudSkyBlue,
                    modifier = Modifier.weight(1f)
                )
                StorageMetricCard(
                    title = "Offline Mirror",
                    value = formatFileSize(offlineMirrorBytes),
                    subtitle = "Local SAF .dloc",
                    color = SemanticColors.ValidEmerald,
                    modifier = Modifier.weight(1f)
                )
                StorageMetricCard(
                    title = "Local-Only",
                    value = formatFileSize(localOnlyBytes),
                    subtitle = "No Cloud Sync",
                    color = SemanticColors.LocalSlate,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Offline Pending Sync Queue
        item {
            Text(
                text = "Pending Upload Queue (${syncQueue.size})",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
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
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                text = item.lastError ?: "Encrypted .dloc queued for direct Drive upload",
                                color = if (item.lastError != null) SemanticColors.ConflictCoral else colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(label = "Retry ${item.retryCount}", color = SemanticColors.ExpiringAmber)
                        IconButton(onClick = { onCancelQueueItem(item.queueId) }) {
                            Icon(Icons.Rounded.Cancel, contentDescription = "Cancel", tint = SemanticColors.ConflictCoral)
                        }
                    }
                }
            }
        }

        // 3. Conflict Resolution Center
        item {
            Text(
                text = "Conflict Resolution Center (${conflicts.size})",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }
        if (conflicts.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No checksum conflicts detected. Server copies are protected against silent overwrites.",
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
                    borderColor = SemanticColors.ConflictCoral
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = SemanticColors.ConflictCoral)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = doc.effectiveDisplayName,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Text(
                            text = "Checksum diverged from Drive master. Choose how to resolve:",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { onResolveKeepLocal(doc.id) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(4.dp)
                            ) { Text("Keep Local", fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { onResolveKeepServer(doc.id) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(4.dp)
                            ) { Text("Keep Server", fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { onResolveKeepBoth(doc.id) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(4.dp)
                            ) { Text("Keep Both", fontSize = 11.sp) }
                        }
                    }
                }
            }
        }

        // 4. Large File & Storage Cleanup Finder
        item {
            Text(
                text = "Large File & Storage Cleanup Finder",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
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
            items(largestFiles.take(10), key = { "large_${it.id}" }) { doc ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    onClick = { onOpenDocumentInApp(doc.id) }
                ) {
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
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (doc.isOfflinePinned) "Stored Offline (.dloc)" else "Cloud Only",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = formatFileSize(doc.fileSizeBytes),
                            style = MonoTextStyle,
                            color = colors.accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageMetricCard(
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
        borderColor = color.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MonoTextStyle, color = color, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = colors.textSecondary, fontSize = 10.sp, maxLines = 1)
        }
    }
}
