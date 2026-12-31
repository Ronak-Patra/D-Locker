package com.dlocker.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.dlocker.app.BuildConfig
import com.dlocker.app.ui.theme.LocalDLockerColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorToolTab(val label: String, val icon: ImageVector) {
    CROP("Crop", Icons.Rounded.Crop),
    TRANSFORM("Rotate", Icons.AutoMirrored.Rounded.RotateRight),
    FILTERS("Filters", Icons.Rounded.AutoFixHigh),
    ADJUST("Adjust", Icons.Rounded.Tune)
}

private enum class PhotoFilterPreset(val label: String) {
    ORIGINAL("Original"),
    DOC_SCAN("Doc Scan"),
    MAGIC_ENHANCE("Enhance"),
    GRAYSCALE("Grayscale"),
    BW_HIGH("B&W Copy"),
    WARM("Warm")
}

private enum class CropDragHandle {
    NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE
}

/**
 * Full-screen 100% offline Photo & Document Editor shown automatically after capturing a photo
 * (and accessible on A4 ID photos):
 * - Interactive drag-to-crop frame with corner handles + aspect presets (Free, A4 Doc, ID Card, Square, 4:3)
 * - Rotate Left/Right 90° and Flip Horizontal/Vertical (with automatic EXIF orientation correction)
 * - 1-tap Document Scan, Magic Enhance, Grayscale, High-Contrast B&W, and Warm filters
 * - Brightness, Contrast, and Saturation fine-tune sliders
 * - Retake, Use Original, and Apply & Continue actions
 */
@Composable
fun PhotoEditorDialog(
    sourceUri: Uri,
    title: String = "Edit Captured Photo",
    defaultAspectRatio: Float? = null, // e.g., 1.586f for ID Card, null for Free
    onRetake: (() -> Unit)? = null,
    onUseOriginal: () -> Unit,
    onDismiss: () -> Unit,
    onApplyEditedUri: (Uri) -> Unit
) {
    val colors = LocalDLockerColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var basePreviewBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var activeTab by remember { mutableStateOf(EditorToolTab.CROP) }
    var rotationDegrees by remember(sourceUri) { mutableIntStateOf(0) }
    var flipHorizontal by remember(sourceUri) { mutableStateOf(false) }
    var flipVertical by remember(sourceUri) { mutableStateOf(false) }

    // Normalized crop bounds in [0f..1f] relative to the rotated/flipped preview bitmap
    var cropLeft by remember(sourceUri) { mutableFloatStateOf(0f) }
    var cropTop by remember(sourceUri) { mutableFloatStateOf(0f) }
    var cropRight by remember(sourceUri) { mutableFloatStateOf(1f) }
    var cropBottom by remember(sourceUri) { mutableFloatStateOf(1f) }

    var selectedFilter by remember(sourceUri) { mutableStateOf(PhotoFilterPreset.ORIGINAL) }
    var brightness by remember(sourceUri) { mutableFloatStateOf(0f) } // -60..+60
    var contrast by remember(sourceUri) { mutableFloatStateOf(1f) }   // 0.5..2.0
    var saturation by remember(sourceUri) { mutableFloatStateOf(1f) } // 0.0..2.0

    var previewContainerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(sourceUri) {
        isLoading = true
        basePreviewBitmap = withContext(Dispatchers.IO) {
            decodeUprightBitmap(context, sourceUri, maxDimension = 1400)
        }
        isLoading = false
    }

    // Apply rotation + flip to the preview bitmap whenever transform changes
    val transformedPreview = remember(basePreviewBitmap, rotationDegrees, flipHorizontal, flipVertical) {
        val src = basePreviewBitmap ?: return@remember null
        if (rotationDegrees == 0 && !flipHorizontal && !flipVertical) {
            src
        } else {
            applyTransform(src, rotationDegrees, flipHorizontal, flipVertical)
        }
    }

    // Apply default aspect ratio (e.g., ID Card) once preview loads
    LaunchedEffect(transformedPreview?.width, transformedPreview?.height, defaultAspectRatio) {
        val bmp = transformedPreview ?: return@LaunchedEffect
        val targetRatio = defaultAspectRatio ?: return@LaunchedEffect
        if (cropLeft == 0f && cropTop == 0f && cropRight == 1f && cropBottom == 1f) {
            val (l, t, r, b) = computeCenteredAspectCrop(bmp.width, bmp.height, targetRatio)
            cropLeft = l; cropTop = t; cropRight = r; cropBottom = b
        }
    }

    val colorMatrixValues = remember(selectedFilter, brightness, contrast, saturation) {
        buildCombinedColorMatrixValues(selectedFilter, brightness, contrast, saturation)
    }
    val composeColorFilter = remember(colorMatrixValues) {
        ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(colorMatrixValues))
    }

    fun resetAllEdits() {
        rotationDegrees = 0
        flipHorizontal = false
        flipVertical = false
        cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f
        selectedFilter = PhotoFilterPreset.ORIGINAL
        brightness = 0f; contrast = 1f; saturation = 1f
    }

    fun applyAspectPreset(targetRatio: Float?) {
        val bmp = transformedPreview ?: return
        if (targetRatio == null) {
            cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f
        } else {
            val (l, t, r, b) = computeCenteredAspectCrop(bmp.width, bmp.height, targetRatio)
            cropLeft = l; cropTop = t; cropRight = r; cropBottom = b
        }
    }

    BackHandler(enabled = !isSaving) {
        onDismiss()
    }

    // Rendered directly inside the Activity window (instead of a nested Android Dialog window)
    // so WindowInsets (status bar + 3-button / gesture navigation bar) are 100% accurate on Android 8–15
    // and the bottom action buttons are NEVER clipped or hidden behind the system navigation bar!
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.canvas
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(colors.surface, colors.canvas)))
                .statusBarsPadding()
        ) {
                // 1. Top Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (!isSaving) onDismiss() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textPrimary)
                        }
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(
                                text = title,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Crop, rotate & enhance before saving",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onRetake != null) {
                            IconButton(onClick = { if (!isSaving) onRetake() }) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = "Retake Photo",
                                    tint = colors.accent
                                )
                            }
                        }
                        IconButton(onClick = { if (!isSaving) resetAllEdits() }) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Reset Edits",
                                tint = colors.textSecondary
                            )
                        }
                    }
                }

                // 2. Live Image Preview + Interactive Visual Crop Overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.85f))
                        .border(1.dp, colors.glassBorder.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .onSizeChanged { previewContainerSize = it },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = transformedPreview
                    if (isLoading || bmp == null) {
                        CircularProgressIndicator(color = colors.accent)
                    } else {
                        val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                        val imageRect = remember(previewContainerSize, bmp.width, bmp.height) {
                            computeFittedImageRect(
                                containerW = previewContainerSize.width.toFloat(),
                                containerH = previewContainerSize.height.toFloat(),
                                imageW = bmp.width.toFloat(),
                                imageH = bmp.height.toFloat()
                            )
                        }

                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Photo preview",
                            contentScale = ContentScale.Fit,
                            colorFilter = composeColorFilter,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Interactive Crop Frame Overlay (always visible as subtle frame; draggable when on Crop tab or always draggable!)
                        if (imageRect.width > 10f && imageRect.height > 10f) {
                            var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
                            val accentColor = colors.accent

                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(imageRect, activeTab) {
                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                val l = imageRect.left + cropLeft * imageRect.width
                                                val t = imageRect.top + cropTop * imageRect.height
                                                val r = imageRect.left + cropRight * imageRect.width
                                                val b = imageRect.top + cropBottom * imageRect.height
                                                val touchSlop = 56f
                                                activeHandle = when {
                                                    (startOffset - Offset(l, t)).getDistance() <= touchSlop -> CropDragHandle.TOP_LEFT
                                                    (startOffset - Offset(r, t)).getDistance() <= touchSlop -> CropDragHandle.TOP_RIGHT
                                                    (startOffset - Offset(l, b)).getDistance() <= touchSlop -> CropDragHandle.BOTTOM_LEFT
                                                    (startOffset - Offset(r, b)).getDistance() <= touchSlop -> CropDragHandle.BOTTOM_RIGHT
                                                    startOffset.x in l..r && startOffset.y in t..b -> CropDragHandle.MOVE
                                                    else -> CropDragHandle.NONE
                                                }
                                            },
                                            onDragEnd = { activeHandle = CropDragHandle.NONE },
                                            onDragCancel = { activeHandle = CropDragHandle.NONE },
                                            onDrag = { change, dragAmount ->
                                                if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                                                change.consume()
                                                val dx = dragAmount.x / imageRect.width
                                                val dy = dragAmount.y / imageRect.height
                                                val minSize = 0.10f
                                                when (activeHandle) {
                                                    CropDragHandle.TOP_LEFT -> {
                                                        cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSize)
                                                        cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSize)
                                                    }
                                                    CropDragHandle.TOP_RIGHT -> {
                                                        cropRight = (cropRight + dx).coerceIn(cropLeft + minSize, 1f)
                                                        cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSize)
                                                    }
                                                    CropDragHandle.BOTTOM_LEFT -> {
                                                        cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSize)
                                                        cropBottom = (cropBottom + dy).coerceIn(cropTop + minSize, 1f)
                                                    }
                                                    CropDragHandle.BOTTOM_RIGHT -> {
                                                        cropRight = (cropRight + dx).coerceIn(cropLeft + minSize, 1f)
                                                        cropBottom = (cropBottom + dy).coerceIn(cropTop + minSize, 1f)
                                                    }
                                                    CropDragHandle.MOVE -> {
                                                        val w = cropRight - cropLeft
                                                        val h = cropBottom - cropTop
                                                        val newL = (cropLeft + dx).coerceIn(0f, 1f - w)
                                                        val newT = (cropTop + dy).coerceIn(0f, 1f - h)
                                                        cropLeft = newL
                                                        cropTop = newT
                                                        cropRight = newL + w
                                                        cropBottom = newT + h
                                                    }
                                                    CropDragHandle.NONE -> Unit
                                                }
                                            }
                                        )
                                    }
                            ) {
                                val l = imageRect.left + cropLeft * imageRect.width
                                val t = imageRect.top + cropTop * imageRect.height
                                val r = imageRect.left + cropRight * imageRect.width
                                val b = imageRect.top + cropBottom * imageRect.height
                                val cw = r - l
                                val ch = b - t

                                // Dimmed scrim outside the selected crop region
                                val scrim = Color.Black.copy(alpha = 0.56f)
                                drawRect(scrim, topLeft = Offset(imageRect.left, imageRect.top), size = Size(imageRect.width, (t - imageRect.top).coerceAtLeast(0f)))
                                drawRect(scrim, topLeft = Offset(imageRect.left, b), size = Size(imageRect.width, (imageRect.bottom - b).coerceAtLeast(0f)))
                                drawRect(scrim, topLeft = Offset(imageRect.left, t), size = Size((l - imageRect.left).coerceAtLeast(0f), ch))
                                drawRect(scrim, topLeft = Offset(r, t), size = Size((imageRect.right - r).coerceAtLeast(0f), ch))

                                // Rule-of-thirds grid lines
                                val gridColor = Color.White.copy(alpha = if (activeTab == EditorToolTab.CROP) 0.40f else 0.16f)
                                for (i in 1..2) {
                                    val gx = l + cw * (i / 3f)
                                    val gy = t + ch * (i / 3f)
                                    drawLine(gridColor, Offset(gx, t), Offset(gx, b), strokeWidth = 1.2f)
                                    drawLine(gridColor, Offset(l, gy), Offset(r, gy), strokeWidth = 1.2f)
                                }

                                // Outer border
                                drawRect(
                                    color = accentColor,
                                    topLeft = Offset(l, t),
                                    size = Size(cw, ch),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4f)
                                )

                                // Glowing L-corner handles
                                val cornerLen = min(28f, min(cw, ch) * 0.35f)
                                val handleStroke = 6f
                                // Top-Left
                                drawLine(accentColor, Offset(l, t), Offset(l + cornerLen, t), handleStroke)
                                drawLine(accentColor, Offset(l, t), Offset(l, t + cornerLen), handleStroke)
                                // Top-Right
                                drawLine(accentColor, Offset(r, t), Offset(r - cornerLen, t), handleStroke)
                                drawLine(accentColor, Offset(r, t), Offset(r, t + cornerLen), handleStroke)
                                // Bottom-Left
                                drawLine(accentColor, Offset(l, b), Offset(l + cornerLen, b), handleStroke)
                                drawLine(accentColor, Offset(l, b), Offset(l, b - cornerLen), handleStroke)
                                // Bottom-Right
                                drawLine(accentColor, Offset(r, b), Offset(r - cornerLen, b), handleStroke)
                                drawLine(accentColor, Offset(r, b), Offset(r, b - cornerLen), handleStroke)
                            }
                        }
                    }
                }

                // 3. Tool Panel (Contextual controls for active tab)
                Surface(
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    color = colors.surface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Active Tab Controls
                        when (activeTab) {
                            EditorToolTab.CROP -> {
                                Text(
                                    text = "Drag corners to crop or pick an aspect ratio",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EditorChip("Full / Free", false) { applyAspectPreset(null) }
                                    EditorChip("A4 Doc", false) { applyAspectPreset(210f / 297f) }
                                    EditorChip("ID Card", false) { applyAspectPreset(85.6f / 53.98f) }
                                    EditorChip("Square 1:1", false) { applyAspectPreset(1f) }
                                    EditorChip("4:3", false) { applyAspectPreset(4f / 3f) }
                                    EditorChip("3:4", false) { applyAspectPreset(3f / 4f) }
                                }
                            }

                            EditorToolTab.TRANSFORM -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TransformActionTile(
                                        icon = Icons.AutoMirrored.Rounded.RotateLeft,
                                        label = "Rotate -90°",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            rotationDegrees = (rotationDegrees + 270) % 360
                                            cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f
                                        }
                                    )
                                    TransformActionTile(
                                        icon = Icons.AutoMirrored.Rounded.RotateRight,
                                        label = "Rotate +90°",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            rotationDegrees = (rotationDegrees + 90) % 360
                                            cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f
                                        }
                                    )
                                    TransformActionTile(
                                        icon = Icons.Rounded.Flip,
                                        label = "Flip H",
                                        active = flipHorizontal,
                                        modifier = Modifier.weight(1f),
                                        onClick = { flipHorizontal = !flipHorizontal }
                                    )
                                    TransformActionTile(
                                        icon = Icons.Rounded.Flip,
                                        label = "Flip V",
                                        active = flipVertical,
                                        modifier = Modifier.weight(1f),
                                        onClick = { flipVertical = !flipVertical }
                                    )
                                }
                            }

                            EditorToolTab.FILTERS -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PhotoFilterPreset.entries.forEach { preset ->
                                        EditorChip(
                                            label = preset.label,
                                            selected = selectedFilter == preset,
                                            onClick = { selectedFilter = preset }
                                        )
                                    }
                                }
                            }

                            EditorToolTab.ADJUST -> {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    AdjustmentSliderRow(
                                        label = "Brightness",
                                        valueText = "${brightness.roundToInt()}",
                                        value = brightness,
                                        range = -60f..60f,
                                        onValueChange = { brightness = it }
                                    )
                                    AdjustmentSliderRow(
                                        label = "Contrast",
                                        valueText = "${(contrast * 100).roundToInt()}%",
                                        value = contrast,
                                        range = 0.5f..2.0f,
                                        onValueChange = { contrast = it }
                                    )
                                    AdjustmentSliderRow(
                                        label = "Saturation",
                                        valueText = "${(saturation * 100).roundToInt()}%",
                                        value = saturation,
                                        range = 0f..2.0f,
                                        onValueChange = { saturation = it }
                                    )
                                }
                            }
                        }

                        // 4-Tab Tool Selector Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceElevated)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EditorToolTab.entries.forEach { tab ->
                                val selected = tab == activeTab
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) colors.accent.copy(alpha = 0.22f)
                                            else Color.Transparent
                                        )
                                        .clickable { activeTab = tab }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) colors.accent else colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = tab.label,
                                        color = if (selected) colors.accent else colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Primary Bottom Action Row: Use Original + Apply & Save (always 100% visible above nav bar)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { if (!isSaving) onUseOriginal() },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(0.38f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "Original",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            HeroGradientButton(
                                text = if (isSaving) "Applying..." else "Apply & Save",
                                icon = Icons.Rounded.Check,
                                enabled = !isSaving && !isLoading && transformedPreview != null,
                                height = 48.dp,
                                modifier = Modifier.weight(0.62f),
                                onClick = {
                                    if (isSaving) return@HeroGradientButton
                                    isSaving = true
                                    scope.launch {
                                        val editedUri = withContext(Dispatchers.IO) {
                                            renderAndSaveEditedPhoto(
                                                context = context,
                                                sourceUri = sourceUri,
                                                rotationDegrees = rotationDegrees,
                                                flipHorizontal = flipHorizontal,
                                                flipVertical = flipVertical,
                                                cropLeft = cropLeft,
                                                cropTop = cropTop,
                                                cropRight = cropRight,
                                                cropBottom = cropBottom,
                                                colorMatrixValues = colorMatrixValues
                                            )
                                        }
                                        isSaving = false
                                        if (editedUri != null) {
                                            onApplyEditedUri(editedUri)
                                        } else {
                                            onUseOriginal()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
}

@Composable
private fun EditorChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (selected) colors.accent.copy(alpha = 0.22f) else colors.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (selected) colors.accent else colors.glassBorder.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) colors.accent else colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun TransformActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) colors.accent.copy(alpha = 0.20f) else colors.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (active) colors.accent else colors.glassBorder.copy(alpha = 0.35f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) colors.accent else colors.textPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = if (active) colors.accent else colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AdjustmentSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val colors = LocalDLockerColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(68.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.glassBorder.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
        )
        Text(
            text = valueText,
            color = colors.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(38.dp)
        )
    }
}

// =========================================================================
// Geometry, ColorMatrix & Full-Resolution Bitmap Rendering Helpers
// =========================================================================

private fun computeFittedImageRect(
    containerW: Float,
    containerH: Float,
    imageW: Float,
    imageH: Float
): Rect {
    if (containerW <= 0f || containerH <= 0f || imageW <= 0f || imageH <= 0f) {
        return Rect.Zero
    }
    val scale = min(containerW / imageW, containerH / imageH)
    val fittedW = imageW * scale
    val fittedH = imageH * scale
    val left = (containerW - fittedW) / 2f
    val top = (containerH - fittedH) / 2f
    return Rect(left, top, left + fittedW, top + fittedH)
}

private data class Quad(val l: Float, val t: Float, val r: Float, val b: Float)

private fun computeCenteredAspectCrop(imgW: Int, imgH: Int, targetAspect: Float): Quad {
    val currentAspect = imgW.toFloat() / imgH.toFloat().coerceAtLeast(1f)
    return if (currentAspect > targetAspect) {
        // Image is wider -> crop width
        val fracW = (targetAspect / currentAspect).coerceIn(0.15f, 1f)
        val margin = (1f - fracW) / 2f
        Quad(margin, 0.04f, 1f - margin, 0.96f)
    } else {
        // Image is taller -> crop height
        val fracH = (currentAspect / targetAspect).coerceIn(0.15f, 1f)
        val margin = (1f - fracH) / 2f
        Quad(0.04f, margin, 0.96f, 1f - margin)
    }
}

private fun buildCombinedColorMatrixValues(
    filter: PhotoFilterPreset,
    brightness: Float,
    contrast: Float,
    saturation: Float
): FloatArray {
    val cm = ColorMatrix()

    // 1. Filter preset
    when (filter) {
        PhotoFilterPreset.ORIGINAL -> Unit
        PhotoFilterPreset.DOC_SCAN -> {
            // Boost contrast + brighten paper + subtly desaturate colored shadows for crisp document look
            val sat = ColorMatrix().apply { setSaturation(0.35f) }
            val c = 1.48f
            val t = (-0.5f * c + 0.5f) * 255f + 22f
            val boost = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(sat)
            cm.postConcat(boost)
        }
        PhotoFilterPreset.MAGIC_ENHANCE -> {
            val sat = ColorMatrix().apply { setSaturation(1.18f) }
            val c = 1.22f
            val t = (-0.5f * c + 0.5f) * 255f + 8f
            val boost = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(sat)
            cm.postConcat(boost)
        }
        PhotoFilterPreset.GRAYSCALE -> {
            val sat = ColorMatrix().apply { setSaturation(0f) }
            cm.postConcat(sat)
        }
        PhotoFilterPreset.BW_HIGH -> {
            val sat = ColorMatrix().apply { setSaturation(0f) }
            val c = 2.1f
            val t = (-0.5f * c + 0.5f) * 255f + 16f
            val boost = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(sat)
            cm.postConcat(boost)
        }
        PhotoFilterPreset.WARM -> {
            val warm = ColorMatrix(
                floatArrayOf(
                    1.08f, 0f, 0f, 0f, 8f,
                    0f, 1.02f, 0f, 0f, 2f,
                    0f, 0f, 0.90f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(warm)
        }
    }

    // 2. User fine-tune saturation
    if (abs(saturation - 1f) > 0.01f) {
        val sat = ColorMatrix().apply { setSaturation(saturation) }
        cm.postConcat(sat)
    }

    // 3. User fine-tune contrast & brightness
    if (abs(contrast - 1f) > 0.01f || abs(brightness) > 0.5f) {
        val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
        val cb = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(cb)
    }

    return cm.array
}

private fun decodeUprightBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
    return runCatching {
        val exifOrientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawMax = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sample = 1
        while (rawMax / sample > maxDimension * 2) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBmp = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val upright = applyExifOrientation(rawBmp, exifOrientation)
        if (upright !== rawBmp) rawBmp.recycle()

        val curMax = max(upright.width, upright.height)
        if (curMax > maxDimension) {
            val scale = maxDimension.toFloat() / curMax.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                upright,
                (upright.width * scale).roundToInt().coerceAtLeast(1),
                (upright.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
            if (scaled !== upright) upright.recycle()
            scaled
        } else {
            upright
        }
    }.getOrNull()
}

private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f); matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f); matrix.postScale(-1f, 1f)
        }
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

private fun applyTransform(
    src: Bitmap,
    rotationDegrees: Int,
    flipHorizontal: Boolean,
    flipVertical: Boolean
): Bitmap {
    val matrix = Matrix()
    if (rotationDegrees != 0) matrix.postRotate(rotationDegrees.toFloat())
    if (flipHorizontal || flipVertical) {
        matrix.postScale(if (flipHorizontal) -1f else 1f, if (flipVertical) -1f else 1f)
    }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
}

private fun renderAndSaveEditedPhoto(
    context: Context,
    sourceUri: Uri,
    rotationDegrees: Int,
    flipHorizontal: Boolean,
    flipVertical: Boolean,
    cropLeft: Float,
    cropTop: Float,
    cropRight: Float,
    cropBottom: Float,
    colorMatrixValues: FloatArray
): Uri? {
    return runCatching {
        val upright = decodeUprightBitmap(context, sourceUri, maxDimension = 2400) ?: return null
        val transformed = if (rotationDegrees != 0 || flipHorizontal || flipVertical) {
            applyTransform(upright, rotationDegrees, flipHorizontal, flipVertical).also {
                if (it !== upright) upright.recycle()
            }
        } else {
            upright
        }

        val x = (cropLeft * transformed.width).roundToInt().coerceIn(0, transformed.width - 1)
        val y = (cropTop * transformed.height).roundToInt().coerceIn(0, transformed.height - 1)
        val w = ((cropRight - cropLeft) * transformed.width).roundToInt().coerceIn(1, transformed.width - x)
        val h = ((cropBottom - cropTop) * transformed.height).roundToInt().coerceIn(1, transformed.height - y)

        val cropped = Bitmap.createBitmap(transformed, x, y, w, h)
        if (cropped !== transformed) transformed.recycle()

        val filtered = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(filtered)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(colorMatrixValues))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)
        cropped.recycle()

        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        val outFile = File(dir, "Edited_Photo_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            filtered.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        filtered.recycle()

        FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            outFile
        )
    }.getOrNull()
}
