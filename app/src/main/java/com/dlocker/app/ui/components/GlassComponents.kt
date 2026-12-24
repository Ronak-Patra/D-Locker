package com.dlocker.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.R
import com.dlocker.app.data.model.DocumentStatusBadge
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.MonoTextStyle
import com.dlocker.app.ui.theme.SemanticColors
import com.dlocker.app.viewer.InAppDocumentRouter

/**
 * Deep midnight-obsidian themed backdrop with soft radial atmospheric top/bottom light washes.
 */
@Composable
fun AmbientVaultBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalDLockerColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .background(
                Brush.radialGradient(
                    colors = listOf(colors.ambientGlowTop, Color.Transparent),
                    center = Offset(300f, 60f),
                    radius = 960f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(colors.ambientGlowBottom, Color.Transparent),
                    center = Offset(760f, 2100f),
                    radius = 920f
                )
            ),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    backgroundColor: Color = LocalDLockerColors.current.glassCard,
    borderColor: Color = LocalDLockerColors.current.glassBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (LocalDLockerColors.current.isLight) 2.dp else 0.dp
    ) {
        content()
    }
}

/**
 * Signature luminous cyan-to-royal-blue gradient CTA button used across Vault,
 * Quick View, Scanner, A4 Composer, Create Folder, and Sync Hub.
 */
@Composable
fun HeroGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    cornerRadius: Dp = 14.dp
) {
    val colors = LocalDLockerColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val startColor = if (colors.isLight) colors.accent else colors.accent
    val endColor = if (colors.isLight) colors.accentSecondary else colors.accentSecondary
    val gradient = Brush.horizontalGradient(
        colors = if (enabled) listOf(startColor, endColor) else listOf(Color(0xFF283548), Color(0xFF1F2B3D))
    )
    val contentColor = if (colors.isLight) Color.White else if (colors.accent == Color(0xFFF59E0B) || colors.accent == Color(0xFF34D399)) {
        colors.syncButtonText
    } else {
        Color.White
    }

    Box(
        modifier = modifier
            .heightIn(min = height)
            .shadow(
                elevation = if (enabled && !colors.isLight) 10.dp else 0.dp,
                shape = shape,
                ambientColor = colors.accent.copy(alpha = 0.45f),
                spotColor = colors.accent.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(gradient)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (enabled) 0.42f else 0.1f), Color.Transparent)
                ),
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) contentColor else colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = if (enabled) contentColor else colors.textSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact circular or rounded-square frosted glass icon button for headers.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalDLockerColors.current.accent,
    size: Dp = 38.dp,
    cornerRadius: Dp = 12.dp,
    borderColor: Color = LocalDLockerColors.current.glassBorder
) {
    val colors = LocalDLockerColors.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.92f else 0.78f))
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Clean theme-matched pill toggle switch (bright cyan track with crisp white thumb).
 */
@Composable
fun DLockerSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalDLockerColors.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = colors.accent,
            checkedBorderColor = colors.accent.copy(alpha = 0.6f),
            uncheckedThumbColor = Color(0xFFCBD5E1),
            uncheckedTrackColor = colors.surfaceElevated,
            uncheckedBorderColor = colors.glassBorder.copy(alpha = 0.6f)
        )
    )
}

/**
 * Crisp stylized Google Drive triangle glyph for Sync Banner, Sync Hub gauge, and Settings Account card.
 */
@Composable
fun GoogleDriveGlyph(modifier: Modifier = Modifier.size(26.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.22f
        val top = Offset(w * 0.50f, h * 0.14f)
        val bl = Offset(w * 0.14f, h * 0.80f)
        val br = Offset(w * 0.86f, h * 0.80f)

        // Left green edge
        drawLine(
            color = Color(0xFF34A853),
            start = top,
            end = bl,
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        // Right yellow/amber edge
        drawLine(
            color = Color(0xFFFBBC05),
            start = top,
            end = br,
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        // Bottom blue edge
        drawLine(
            color = Color(0xFF4285F4),
            start = bl,
            end = br,
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        // Subtle inner triangle cut to keep clean Drive geometry
        val inner = Path().apply {
            moveTo(w * 0.50f, h * 0.42f)
            lineTo(w * 0.34f, h * 0.68f)
            lineTo(w * 0.66f, h * 0.68f)
            close()
        }
        drawPath(
            path = inner,
            color = Color.Transparent,
            style = Stroke(width = 1f, join = StrokeJoin.Round)
        )
    }
}

/**
 * Official D Locker mini emblem + styled wordmark ("D" + "Locker").
 */
@Composable
fun DLockerBrandHeader(modifier: Modifier = Modifier) {
    val colors = LocalDLockerColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.dlocker_emblem),
            contentDescription = "D Locker Logo",
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.wordmarkD, fontWeight = FontWeight.ExtraBold)) {
                    append("D ")
                }
                withStyle(SpanStyle(color = colors.wordmarkLocker, fontWeight = FontWeight.Bold)) {
                    append("Locker")
                }
            },
            fontSize = 20.sp,
            letterSpacing = (-0.3).sp
        )
    }
}

@Composable
fun FileTypeBadge(fileName: String, modifier: Modifier = Modifier) {
    val label = InAppDocumentRouter.badgeLabelForFile(fileName)
    val badgeColor = when (label) {
        "PDF" -> SemanticColors.PdfRed
        "JPG", "PNG", "WEBP", "HEIC", "GIF" -> SemanticColors.ImageBlue
        "XLSX", "XLS", "CSV", "TSV" -> SemanticColors.SheetGreen
        "DOCX", "DOC" -> SemanticColors.WordIndigo
        "PPTX", "PPT" -> SemanticColors.PptOrange
        else -> SemanticColors.EncryptedViolet
    }
    Box(
        modifier = modifier
            .size(width = 40.dp, height = 42.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(badgeColor.copy(alpha = 0.16f))
            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = badgeColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.20f))
            .border(1.dp, color.copy(alpha = 0.48f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

fun statusColorFor(badge: String, isCloudOnly: Boolean): Pair<String, Color> {
    if (isCloudOnly) return "Cloud" to SemanticColors.CloudSkyBlue
    return when (runCatching { DocumentStatusBadge.valueOf(badge) }.getOrDefault(DocumentStatusBadge.VALID)) {
        DocumentStatusBadge.VALID -> "Valid" to SemanticColors.ValidEmerald
        DocumentStatusBadge.VERIFIED -> "Verified" to SemanticColors.ValidEmerald
        DocumentStatusBadge.PROVISIONAL -> "Provisional" to SemanticColors.CloudSkyBlue
        DocumentStatusBadge.PENDING_RENEWAL -> "Renew" to SemanticColors.ExpiringAmber
        DocumentStatusBadge.EXPIRES_SOON -> "Expires Soon" to SemanticColors.ExpiringAmber
        DocumentStatusBadge.EXPIRED -> "Expired" to SemanticColors.ConflictCoral
    }
}

fun iconForFolderName(iconName: String): ImageVector = when (iconName) {
    "directions_car" -> Icons.Rounded.DirectionsCar
    "badge" -> Icons.Rounded.Badge
    "account_balance" -> Icons.Rounded.AccountBalance
    "home" -> Icons.Rounded.Home
    "medical_services" -> Icons.Rounded.MedicalServices
    "cloud_done" -> Icons.Rounded.CloudDone
    "cloud_off" -> Icons.Rounded.CloudOff
    "lock" -> Icons.Rounded.Lock
    "label", "tag" -> Icons.AutoMirrored.Rounded.Label
    else -> Icons.Rounded.Folder
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF38E8FF)): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

@Composable
fun QuickCopyMetadataRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label: ",
                color = colors.textSecondary,
                fontSize = 12.sp
            )
            Text(
                text = value,
                style = MonoTextStyle,
                color = colors.textPrimary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(colors.accent.copy(alpha = 0.12f))
                .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .clickable(onClick = onCopy)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy $label",
                tint = colors.accent,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Copy",
                color = colors.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Floating pill glassmorphic 3-tab bottom navigation bar matching the D Locker UI redesign:
 * [ Vault ]  [ Sync ]  [ Settings ] with a glowing active capsule highlight.
 */
@Composable
fun DLockerBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val colors = LocalDLockerColors.current
    val items = listOf(
        Triple(0, "Vault", Icons.Rounded.Home),
        Triple(1, "Sync", Icons.Rounded.Sync),
        Triple(2, "Settings", Icons.Rounded.Settings)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (colors.isLight) 8.dp else 14.dp,
                    shape = RoundedCornerShape(32.dp),
                    ambientColor = colors.accent.copy(alpha = 0.25f),
                    spotColor = colors.accent.copy(alpha = 0.25f)
                ),
            shape = RoundedCornerShape(32.dp),
            color = colors.navBarBg,
            border = BorderStroke(
                1.dp,
                Brush.horizontalGradient(
                    listOf(
                        colors.glassBorder.copy(alpha = 0.45f),
                        colors.accent.copy(alpha = 0.45f),
                        colors.glassBorder.copy(alpha = 0.45f)
                    )
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (index, label, icon) ->
                    val selected = selectedTab == index
                    val activeShape = RoundedCornerShape(26.dp)
                    val tint = if (selected) colors.accent else colors.textSecondary
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(activeShape)
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    colors.accent.copy(alpha = 0.28f),
                                                    colors.accentSecondary.copy(alpha = 0.16f)
                                                )
                                            )
                                        )
                                        .border(1.dp, colors.accent.copy(alpha = 0.55f), activeShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectTab(index) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = label,
                                color = if (selected) colors.textPrimary else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.2f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}
