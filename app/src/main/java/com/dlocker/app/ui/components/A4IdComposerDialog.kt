package com.dlocker.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dlocker.app.R
import com.dlocker.app.ui.theme.LocalDLockerColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Interactive ID Card A4 Composer dialog:
 * - Live crisp white A4 sheet preview with FRONT & BACK ID card slots
 * - Supports BOTH **Capture by Camera** AND **Upload from Files / Gallery** for Front & Back
 * - 3-segment output preset selector (Low | Balanced | High)
 * - Luminous cyan-to-blue gradient "Generate A4 PDF" CTA button
 */
@Composable
fun A4IdComposerDialog(
    frontUri: Uri?,
    backUri: Uri?,
    onPickFrontFile: () -> Unit,
    onCaptureFrontCamera: () -> Unit,
    onEditFrontPhoto: () -> Unit,
    onPickBackFile: () -> Unit,
    onCaptureBackCamera: () -> Unit,
    onEditBackPhoto: () -> Unit,
    onDismiss: () -> Unit,
    onGenerate: (title: String) -> Unit
) {
    val colors = LocalDLockerColors.current
    val context = LocalContext.current
    var cardTitle by remember { mutableStateOf("ID_Card") }
    var qualityIndex by remember { mutableIntStateOf(1) } // 0 = Low, 1 = Balanced, 2 = High
    var frontBmp by remember(frontUri) { mutableStateOf<Bitmap?>(null) }
    var backBmp by remember(backUri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(frontUri) {
        frontBmp = frontUri?.let { uri ->
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull()
            }
        }
    }

    LaunchedEffect(backUri) {
        backBmp = backUri?.let { uri ->
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull()
            }
        }
    }

    val qualityOptions = listOf("Low", "Balanced", "High")
    val sizeHint = when (qualityIndex) {
        0 -> "Compact PDF • Standard Print Size"
        1 -> "Balanced PDF • Standard Print Size"
        else -> "High Clarity PDF • Standard Print Size"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            shape = RoundedCornerShape(26.dp),
            color = colors.canvas,
            border = BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.55f)),
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(colors.surface, colors.canvas)))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Image(
                        painter = painterResource(id = R.drawable.dlocker_emblem),
                        contentDescription = "D Locker",
                        modifier = Modifier.size(28.dp),
                        contentScale = ContentScale.Fit
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "ID Card A4 Composer",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    Text(
                        text = "Capture by Camera or Upload from Files for Front & Back",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }

                // Crisp White A4 Sheet Live Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .aspectRatio(0.76f)
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        A4CardPreviewSlot(
                            label = "ID CARD - FRONT",
                            bitmap = frontBmp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            onClick = onPickFrontFile
                        )
                        A4CardPreviewSlot(
                            label = "ID CARD - BACK",
                            bitmap = backBmp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            onClick = onPickBackFile
                        )
                    }
                }

                // Direct Camera, Files & Edit buttons for FRONT and BACK
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    A4SourceButtonRow(
                        sideLabel = "Front",
                        hasPhoto = frontUri != null,
                        onCameraClick = onCaptureFrontCamera,
                        onFilesClick = onPickFrontFile,
                        onEditClick = if (frontUri != null) onEditFrontPhoto else null
                    )
                    A4SourceButtonRow(
                        sideLabel = "Back",
                        hasPhoto = backUri != null,
                        onCameraClick = onCaptureBackCamera,
                        onFilesClick = onPickBackFile,
                        onEditClick = if (backUri != null) onEditBackPhoto else null
                    )
                }

                OutlinedTextField(
                    value = cardTitle,
                    onValueChange = { cardTitle = it },
                    label = { Text("Document Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // 3-Segment Quality Preset Bar (Low | Balanced | High)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.glassBorder.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    qualityOptions.forEachIndexed { idx, label ->
                        val selected = idx == qualityIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (selected) Brush.horizontalGradient(listOf(colors.accent, colors.accentSecondary))
                                    else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                )
                                .clickable { qualityIndex = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Text(
                    text = sizeHint,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                HeroGradientButton(
                    text = "Generate A4 PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    enabled = frontUri != null && backUri != null,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onGenerate(cardTitle.trim().ifBlank { "ID_Card" }) }
                )
            }
        }
    }
}

@Composable
private fun A4SourceButtonRow(
    sideLabel: String,
    hasPhoto: Boolean,
    onCameraClick: () -> Unit,
    onFilesClick: () -> Unit,
    onEditClick: (() -> Unit)? = null
) {
    val colors = LocalDLockerColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.72f))
            .border(1.dp, colors.glassBorder.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (hasPhoto) "$sideLabel ✓" else sideLabel,
            color = if (hasPhoto) colors.accent else colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        if (onEditClick != null) {
            SourcePillMini(
                icon = Icons.Rounded.Crop,
                label = "Edit",
                onClick = onEditClick
            )
        }
        SourcePillMini(
            icon = Icons.Rounded.CameraAlt,
            label = "Camera",
            onClick = onCameraClick
        )
        SourcePillMini(
            icon = Icons.Rounded.FolderOpen,
            label = "Files",
            onClick = onFilesClick
        )
    }
}

@Composable
private fun SourcePillMini(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(colors.accent.copy(alpha = 0.14f))
            .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = colors.accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun A4CardPreviewSlot(
    label: String,
    bitmap: Bitmap?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = Color(0xFF334155),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF1F5F9))
                .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = label,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Use Camera or Files below",
                        color = Color(0xFF475569),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
