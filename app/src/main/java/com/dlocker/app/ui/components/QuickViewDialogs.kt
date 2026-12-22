package com.dlocker.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.model.DocumentQuickViewCard
import com.dlocker.app.data.model.QuickMetadataField
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.MonoTextStyle
import com.dlocker.app.ui.theme.SemanticColors
import kotlinx.coroutines.launch

/**
 * Modern, stylish glassmorphic Quick View Card presented as a sleek floating digital vault pass:
 * - Gradient glowing rim + ambient header light wash
 * - Bento 2-column & full-width mini detail tiles with left accent bar & 1-tap copy
 * - Hero gradient "View Full Document" CTA button
 * - Compact glass action dock for OCRia Scan, Edit Card, and Delete Quick View
 */
@Composable
fun DocumentQuickViewDialog(
    document: DocumentEntity,
    card: DocumentQuickViewCard,
    onDismiss: () -> Unit,
    onViewFullDocument: () -> Unit,
    onEditQuickView: () -> Unit,
    onRescanWithOcria: () -> Unit,
    onDeleteQuickView: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val colors = LocalDLockerColors.current
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    val cardShape = RoundedCornerShape(26.dp)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            colors.accent.copy(alpha = 0.85f),
            SemanticColors.EncryptedViolet.copy(alpha = 0.65f),
            colors.accentSecondary.copy(alpha = 0.75f)
        )
    )
    val headerGlowBrush = Brush.radialGradient(
        colors = listOf(
            colors.accent.copy(alpha = if (colors.isLight) 0.18f else 0.28f),
            SemanticColors.EncryptedViolet.copy(alpha = if (colors.isLight) 0.06f else 0.12f),
            Color.Transparent
        ),
        center = Offset(120f, 40f),
        radius = 520f
    )
    val ctaGradient = Brush.horizontalGradient(
        colors = listOf(colors.syncButtonBg, colors.accentSecondary)
    )

    fun copyField(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        onShowMessage("Copied $label")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp),
            shape = cardShape,
            color = colors.surface,
            border = BorderStroke(1.5.dp, rimBrush),
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerGlowBrush)
            ) {
                // 1. Sleek Top Accent Header Strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        FileTypeBadge(
                            fileName = document.fileName,
                            modifier = Modifier.size(width = 46.dp, height = 48.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "QUICK VIEW CARD",
                                    color = colors.accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.2.sp
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = card.title.ifBlank { document.effectiveDisplayName },
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 22.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "File: ${document.fileName}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceElevated.copy(alpha = 0.85f))
                                .border(1.dp, colors.glassBorder.copy(alpha = 0.5f), CircleShape)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // 2. Security & Metadata Badge Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (document.isLocalEncrypted) {
                        MiniCardChip(
                            icon = Icons.Rounded.Lock,
                            label = ".dloc E2EE",
                            tint = SemanticColors.EncryptedViolet
                        )
                    }
                    MiniCardChip(
                        icon = Icons.Rounded.Shield,
                        label = formatFileSize(document.fileSizeBytes),
                        tint = colors.accent
                    )
                    if (card.autoScanned) {
                        MiniCardChip(
                            icon = Icons.Rounded.AutoAwesome,
                            label = "OCRia-nano",
                            tint = SemanticColors.ValidEmerald
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Subtle Neon Accent Hairline Divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    colors.accent.copy(alpha = 0.55f),
                                    SemanticColors.EncryptedViolet.copy(alpha = 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // 3. Scrollable Bento Card-Format Fields Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (card.fields.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceElevated.copy(alpha = 0.7f))
                                .border(1.dp, colors.glassBorder.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No detail fields yet. Tap OCRia Scan or Edit Card below to populate fields.",
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        // Pair compact fields into a sleek 2-column Bento grid; wide fields span full width
                        val shortFields = mutableListOf<QuickMetadataField>()
                        val wideFields = mutableListOf<QuickMetadataField>()
                        card.fields.forEach { f ->
                            if (f.value.length <= 20 && f.key.length <= 18) shortFields.add(f)
                            else wideFields.add(f)
                        }

                        shortFields.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                pair.forEachIndexed { idx, field ->
                                    val barColor = if (idx == 0) colors.accent else SemanticColors.EncryptedViolet
                                    QuickViewFieldTile(
                                        label = field.key,
                                        value = field.value,
                                        accentBarColor = barColor,
                                        modifier = Modifier.weight(1f),
                                        onCopy = { copyField(field.key, field.value) }
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        wideFields.forEachIndexed { idx, field ->
                            val barColor = when (idx % 3) {
                                0 -> colors.accent
                                1 -> SemanticColors.ValidEmerald
                                else -> SemanticColors.ExpiringAmber
                            }
                            QuickViewFieldTile(
                                label = field.key,
                                value = field.value,
                                accentBarColor = barColor,
                                modifier = Modifier.fillMaxWidth(),
                                onCopy = { copyField(field.key, field.value) }
                            )
                        }
                    }

                    // Stylish Summary Note Callout
                    if (card.summaryNote.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.accent.copy(alpha = if (colors.isLight) 0.08f else 0.10f))
                                .border(1.dp, colors.accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Notes,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(15.dp).padding(top = 2.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "SUMMARY",
                                        color = colors.accent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = card.summaryNote,
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Modern Action Dock Footer (Hero "View Full Document" CTA + 3 Glass Pill Actions)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg.copy(alpha = 0.72f))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Hero Gradient Button: View Full Document
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ctaGradient)
                            .clickable(onClick = onViewFullDocument)
                            .padding(vertical = 13.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = colors.syncButtonText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "View Full Document",
                                color = colors.syncButtonText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = colors.syncButtonText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Secondary Stylish Action Pills: OCRia Scan | Edit Card | Delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CardActionPill(
                            icon = Icons.Rounded.Refresh,
                            label = "OCRia Scan",
                            tint = SemanticColors.ValidEmerald,
                            modifier = Modifier.weight(1f),
                            onClick = onRescanWithOcria
                        )
                        CardActionPill(
                            icon = Icons.Rounded.Edit,
                            label = "Edit Card",
                            tint = colors.accent,
                            modifier = Modifier.weight(1f),
                            onClick = onEditQuickView
                        )
                        CardActionPill(
                            icon = Icons.Rounded.DeleteOutline,
                            label = "Delete",
                            tint = SemanticColors.ConflictCoral,
                            modifier = Modifier.weight(0.9f),
                            onClick = { confirmDelete = true }
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Quick View Card?") },
            text = {
                Text("This removes only the Quick View Card for ${document.fileName}. Your encrypted .dloc document stays safely stored.")
            },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    onDeleteQuickView()
                }) { Text("Delete Quick View") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickViewFieldTile(
    label: String,
    value: String,
    accentBarColor: Color,
    modifier: Modifier = Modifier,
    onCopy: () -> Unit
) {
    val colors = LocalDLockerColors.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.92f else 0.78f))
            .border(1.dp, colors.glassBorder.copy(alpha = 0.35f), shape)
            .clickable(onClick = onCopy)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentBarColor)
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label.uppercase(),
                    color = colors.textSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MonoTextStyle,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy $label",
                tint = accentBarColor.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun MiniCardChip(
    icon: ImageVector,
    label: String,
    tint: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun CardActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Displayed while uploading a document in a sleek modern glass card:
 * - Toggle to create a Quick View Card for this upload (ON by default when Quick View is enabled).
 * - Automatically scans the file offline with inbuilt `llamaindex/OCRia-nano` to extract all details.
 * - Full manual field creation, editing, and removal before encrypting & saving in original format.
 */
@Composable
fun UploadWithQuickViewDialog(
    uri: Uri,
    defaultCreateQuickView: Boolean,
    previewScan: suspend (Uri) -> Result<Triple<String, Long, DocumentQuickViewCard>>,
    onDismiss: () -> Unit,
    onConfirmUpload: (displayName: String?, quickViewCard: DocumentQuickViewCard?) -> Unit
) {
    val colors = LocalDLockerColors.current
    val scope = rememberCoroutineScope()

    var createQuickView by remember { mutableStateOf(defaultCreateQuickView) }
    var isScanning by remember { mutableStateOf(true) }
    var fileName by remember { mutableStateOf("Selected Document") }
    var customDisplayName by remember { mutableStateOf("") }
    var fileSizeBytes by remember { mutableStateOf(0L) }
    var cardTitle by remember { mutableStateOf("") }
    var cardSubtitle by remember { mutableStateOf("Scanned by OCRia-nano-1.5") }
    var summaryNote by remember { mutableStateOf("") }
    var fields by remember { mutableStateOf<List<QuickMetadataField>>(emptyList()) }
    var newKey by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf<String?>(null) }

    fun runScan() {
        scope.launch {
            isScanning = true
            scanError = null
            previewScan(uri)
                .onSuccess { (name, size, card) ->
                    fileName = name
                    fileSizeBytes = size
                    cardTitle = card.title
                    cardSubtitle = card.subtitle
                    summaryNote = card.summaryNote
                    fields = card.fields
                }
                .onFailure {
                    scanError = it.message ?: "Scan failed"
                }
            isScanning = false
        }
    }

    LaunchedEffect(uri) { runScan() }

    val cardShape = RoundedCornerShape(24.dp)
    val rimBrush = Brush.linearGradient(
        listOf(colors.accent.copy(alpha = 0.75f), SemanticColors.EncryptedViolet.copy(alpha = 0.55f))
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = cardShape,
            color = colors.surface,
            border = BorderStroke(1.2.dp, rimBrush),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FileTypeBadge(fileName)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Upload & Quick View Card",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "$fileName • ${formatFileSize(fileSizeBytes)}",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary)
                    }
                }

                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.3f))

                // Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Personalized Display Name (keeps backend filename untouched!)
                    OutlinedTextField(
                        value = customDisplayName,
                        onValueChange = {
                            customDisplayName = it
                            if (it.isNotBlank()) cardTitle = it
                        },
                        label = { Text("Display Name (Personalize Label)") },
                        placeholder = { Text("e.g. Papa Bike RC (optional)") },
                        supportingText = {
                            Text(
                                text = "Backend file stays $fileName (.dloc)",
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceElevated.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Create Quick View Card", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                "Auto-scan with inbuilt OCRia-nano + manual fields",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(checked = createQuickView, onCheckedChange = { createQuickView = it })
                    }

                    if (createQuickView) {
                        if (isScanning) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.accent)
                                Spacer(Modifier.width(10.dp))
                                Text("Scanning with inbuilt OCRia-nano...", color = colors.textPrimary, fontSize = 12.sp)
                            }
                        } else {
                            if (scanError != null) {
                                Text(scanError!!, color = SemanticColors.ConflictCoral, fontSize = 11.sp)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CARD FIELDS (${fields.size})",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp,
                                    color = colors.accent
                                )
                                TextButton(
                                    onClick = { runScan() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Re-Scan", fontSize = 11.sp)
                                }
                            }

                            OutlinedTextField(
                                value = cardTitle,
                                onValueChange = { cardTitle = it },
                                label = { Text("Quick View Card Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            fields.forEachIndexed { idx, field ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = field.key,
                                        onValueChange = { updatedKey ->
                                            fields = fields.toMutableList().apply {
                                                this[idx] = field.copy(key = updatedKey)
                                            }
                                        },
                                        label = { Text("Field") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.44f)
                                    )
                                    OutlinedTextField(
                                        value = field.value,
                                        onValueChange = { updatedVal ->
                                            fields = fields.toMutableList().apply {
                                                this[idx] = field.copy(value = updatedVal)
                                            }
                                        },
                                        label = { Text("Value") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.56f)
                                    )
                                    IconButton(
                                        onClick = { fields = fields.toMutableList().apply { removeAt(idx) } },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove field", tint = SemanticColors.ConflictCoral, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Text("Add Manual Field", color = colors.textSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = newKey,
                                    onValueChange = { newKey = it },
                                    label = { Text("Label") },
                                    placeholder = { Text("e.g. Policy No") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.45f)
                                )
                                OutlinedTextField(
                                    value = newValue,
                                    onValueChange = { newValue = it },
                                    label = { Text("Value") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.55f)
                                )
                                IconButton(
                                    onClick = {
                                        if (newKey.isNotBlank() && newValue.isNotBlank()) {
                                            fields = fields + QuickMetadataField(newKey.trim(), newValue.trim())
                                            newKey = ""
                                            newValue = ""
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add Field", tint = colors.accent)
                                }
                            }

                            OutlinedTextField(
                                value = summaryNote,
                                onValueChange = { summaryNote = it },
                                label = { Text("Summary Note (Optional)") },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Footer Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg.copy(alpha = 0.7f))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !isScanning || !createQuickView,
                        onClick = {
                            val cleanAlias = customDisplayName.trim().takeIf { it.isNotEmpty() }
                            val card = if (createQuickView) {
                                val cleanedFields = fields
                                    .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                                    .toMutableList()
                                if (newKey.isNotBlank() && newValue.isNotBlank()) {
                                    cleanedFields.add(QuickMetadataField(newKey.trim(), newValue.trim()))
                                }
                                DocumentQuickViewCard(
                                    title = cleanAlias ?: cardTitle.trim().ifBlank { fileName },
                                    subtitle = cardSubtitle,
                                    fields = cleanedFields,
                                    summaryNote = summaryNote.trim(),
                                    autoScanned = true
                                )
                            } else {
                                null
                            }
                            onConfirmUpload(cleanAlias, card)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.syncButtonBg,
                            contentColor = colors.syncButtonText
                        )
                    ) {
                        Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Encrypt & Save")
                    }
                }
            }
        }
    }
}

/**
 * Stylish floating card editor for Adding or Editing a Quick View Card on ANY existing document,
 * with 1-tap "Auto-Scan Details (Inbuilt OCRia-nano)" and full manual field management.
 */
@Composable
fun QuickViewEditorDialog(
    document: DocumentEntity,
    initialCard: DocumentQuickViewCard?,
    onAutoScanExisting: suspend (Long) -> Result<DocumentQuickViewCard>,
    onDismiss: () -> Unit,
    onSave: (DocumentQuickViewCard) -> Unit,
    onDeleteQuickView: (() -> Unit)? = null
) {
    val colors = LocalDLockerColors.current
    val scope = rememberCoroutineScope()

    var title by remember(document.id, initialCard) {
        mutableStateOf(
            initialCard?.title ?: document.fileName.substringBeforeLast('.', document.fileName).replace('_', ' ')
        )
    }
    var subtitle by remember(document.id, initialCard) {
        mutableStateOf(initialCard?.subtitle ?: document.fileName)
    }
    var summaryNote by remember(document.id, initialCard) {
        mutableStateOf(initialCard?.summaryNote ?: "")
    }
    var fields by remember(document.id, initialCard) {
        mutableStateOf(initialCard?.fields ?: emptyList())
    }
    var newKey by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }
    var isScanning by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf<String?>(null) }

    val cardShape = RoundedCornerShape(24.dp)
    val rimBrush = Brush.linearGradient(
        listOf(colors.accent.copy(alpha = 0.75f), SemanticColors.EncryptedViolet.copy(alpha = 0.55f))
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = cardShape,
            color = colors.surface,
            border = BorderStroke(1.2.dp, rimBrush),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FileTypeBadge(document.fileName)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initialCard == null) "Create Quick View Card" else "Edit Quick View Card",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = document.fileName,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary)
                    }
                }

                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.3f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isScanning = true
                                scanMessage = null
                                onAutoScanExisting(document.id)
                                    .onSuccess { scanned ->
                                        title = scanned.title
                                        subtitle = scanned.subtitle
                                        summaryNote = scanned.summaryNote
                                        fields = scanned.fields
                                        scanMessage = "Scanned ${scanned.fields.size} details with inbuilt OCRia-nano"
                                    }
                                    .onFailure {
                                        scanMessage = "Scan error: ${it.message}"
                                    }
                                isScanning = false
                            }
                        },
                        enabled = !isScanning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Scanning with OCRia-nano...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp), tint = colors.accent)
                            Spacer(Modifier.width(6.dp))
                            Text("Auto-Scan Details (Inbuilt OCRia-nano)")
                        }
                    }

                    if (scanMessage != null) {
                        Text(scanMessage!!, color = colors.accent, fontSize = 11.sp)
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Card Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    fields.forEachIndexed { idx, field ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = field.key,
                                onValueChange = { k ->
                                    fields = fields.toMutableList().apply { this[idx] = field.copy(key = k) }
                                },
                                label = { Text("Field") },
                                singleLine = true,
                                modifier = Modifier.weight(0.44f)
                            )
                            OutlinedTextField(
                                value = field.value,
                                onValueChange = { v ->
                                    fields = fields.toMutableList().apply { this[idx] = field.copy(value = v) }
                                },
                                label = { Text("Value") },
                                singleLine = true,
                                modifier = Modifier.weight(0.56f)
                            )
                            IconButton(
                                onClick = { fields = fields.toMutableList().apply { removeAt(idx) } },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = SemanticColors.ConflictCoral, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Text("Add Manual Field", color = colors.textSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newKey,
                            onValueChange = { newKey = it },
                            label = { Text("Label") },
                            singleLine = true,
                            modifier = Modifier.weight(0.45f)
                        )
                        OutlinedTextField(
                            value = newValue,
                            onValueChange = { newValue = it },
                            label = { Text("Value") },
                            singleLine = true,
                            modifier = Modifier.weight(0.55f)
                        )
                        IconButton(
                            onClick = {
                                if (newKey.isNotBlank() && newValue.isNotBlank()) {
                                    fields = fields + QuickMetadataField(newKey.trim(), newValue.trim())
                                    newKey = ""
                                    newValue = ""
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add", tint = colors.accent)
                        }
                    }

                    OutlinedTextField(
                        value = summaryNote,
                        onValueChange = { summaryNote = it },
                        label = { Text("Summary Note (Optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (initialCard != null && onDeleteQuickView != null) {
                        TextButton(onClick = onDeleteQuickView) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = SemanticColors.ConflictCoral, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete Quick View Card", color = SemanticColors.ConflictCoral, fontSize = 12.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg.copy(alpha = 0.7f))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val cleaned = fields.filter { it.key.isNotBlank() && it.value.isNotBlank() }.toMutableList()
                            if (newKey.isNotBlank() && newValue.isNotBlank()) {
                                cleaned.add(QuickMetadataField(newKey.trim(), newValue.trim()))
                            }
                            onSave(
                                DocumentQuickViewCard(
                                    title = title.trim().ifBlank { document.fileName },
                                    subtitle = subtitle,
                                    fields = cleaned,
                                    summaryNote = summaryNote.trim(),
                                    autoScanned = initialCard?.autoScanned ?: false
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.syncButtonBg,
                            contentColor = colors.syncButtonText
                        )
                    ) { Text("Save Quick View") }
                }
            }
        }
    }
}

/**
 * Sleek floating card dialog letting the user personalize how a document is named in the app
 * (e.g., "Papa Bike RC") while keeping the backend/storage filename (`ID_Card_A4.pdf` / `.dloc`)
 * completely untouched.
 */
@Composable
fun PersonalizeDisplayNameDialog(
    document: DocumentEntity,
    onDismiss: () -> Unit,
    onSave: (newDisplayName: String?, syncQuickViewTitle: Boolean) -> Unit
) {
    val colors = LocalDLockerColors.current
    var displayName by remember(document.id) {
        mutableStateOf(document.displayName.orEmpty())
    }
    var syncQuickViewTitle by remember(document.id) { mutableStateOf(true) }

    val cardShape = RoundedCornerShape(24.dp)
    val rimBrush = Brush.linearGradient(
        listOf(colors.accent.copy(alpha = 0.75f), SemanticColors.EncryptedViolet.copy(alpha = 0.55f))
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = cardShape,
            color = colors.surface,
            border = BorderStroke(1.2.dp, rimBrush),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FileTypeBadge(document.fileName)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Personalize Document Name",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Backend file: ${document.fileName}",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary)
                    }
                }

                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.3f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Choose a friendly name to view in D Locker (for example: \"Papa Bike RC\"). Your actual encrypted backend file (${document.fileName}) stays unchanged.",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        placeholder = { Text("e.g. Papa Bike RC") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!document.quickViewJson.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Also update Quick View Card title",
                                color = colors.textPrimary,
                                fontSize = 12.sp
                            )
                            Switch(
                                checked = syncQuickViewTitle,
                                onCheckedChange = { syncQuickViewTitle = it }
                            )
                        }
                    }
                    if (!document.displayName.isNullOrBlank()) {
                        TextButton(
                            onClick = { onSave(null, syncQuickViewTitle) },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = "Reset to original filename (${document.fileName})",
                                color = colors.accent,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg.copy(alpha = 0.7f))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(displayName.trim().takeIf { it.isNotEmpty() }, syncQuickViewTitle) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.syncButtonBg,
                            contentColor = colors.syncButtonText
                        )
                    ) { Text("Save Name") }
                }
            }
        }
    }
}

/**
 * Modal allowing users to manually scan ALREADY-UPLOADED documents using the inbuilt
 * `llamaindex/OCRia-nano` ONNX engine to create or update their Quick View Cards.
 */
@Composable
fun BatchOcriaScanDialog(
    scopeLabel: String,
    isOcriaBundled: Boolean,
    onDismiss: () -> Unit,
    onScanAll: (onlyMissingQuickView: Boolean) -> Unit
) {
    val colors = LocalDLockerColors.current
    var onlyMissing by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Inbuilt OCRia-nano Document Scanner", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusPill(
                    label = if (isOcriaBundled) "llamaindex/OCRia-nano v1.5.1 Inbuilt Ready" else "OCRia-nano Fallback Mode",
                    color = SemanticColors.ValidEmerald
                )
                Text(
                    text = "Scan already-uploaded documents in $scopeLabel strictly offline in-memory using the inbuilt OCRia-nano ONNX engine. Extracted details will automatically create or update each document's Quick View Card (preserving manual fields).",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Only documents missing Quick View", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("Turn OFF to re-scan & refresh ALL uploaded documents", fontSize = 11.sp, color = colors.textSecondary)
                    }
                    Switch(checked = onlyMissing, onCheckedChange = { onlyMissing = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onScanAll(onlyMissing) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.syncButtonBg,
                    contentColor = colors.syncButtonText
                )
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (onlyMissing) "Scan Missing Docs" else "Scan All Docs")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
