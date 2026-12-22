package com.dlocker.app.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * Ambient themed canvas backdrop with top-edge & bottom-edge radial atmospheric lighting
 * matching all 4 D Locker mockup themes.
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
                    center = Offset(240f, 0f),
                    radius = 900f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(colors.ambientGlowBottom, Color.Transparent),
                    center = Offset(780f, 2200f),
                    radius = 950f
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
 * Official D Locker mini emblem + styled wordmark ("D" in cyan/accent + "Locker" in crisp white/dark).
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
            .clip(RoundedCornerShape(10.dp))
            .background(badgeColor.copy(alpha = 0.18f))
            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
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
            .background(color.copy(alpha = 0.22f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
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
    else -> Icons.Rounded.Folder
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF00E5FF)): Color {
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
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = colors.textSecondary, fontSize = 11.sp)
            Text(
                text = value,
                style = MonoTextStyle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy $label",
                tint = colors.accent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * 3-tab glassmorphic bottom navigation bar: [ Vault ] [ Sync ] [ Settings ]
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.navBarBg,
        border = BorderStroke(0.5.dp, colors.glassBorder.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (index, label, icon) ->
                val selected = selectedTab == index
                val tint = if (selected) colors.accent else colors.textSecondary
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(index) }
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(colors.accent.copy(alpha = 0.16f), CircleShape)
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                } else {
                                    Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                                }
                            )
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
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
