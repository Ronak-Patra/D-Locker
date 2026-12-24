package com.dlocker.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.BuildConfig
import com.dlocker.app.R
import com.dlocker.app.data.model.AppThemeId
import com.dlocker.app.data.model.AutoLockDuration
import com.dlocker.app.data.model.ThemeMode
import com.dlocker.app.data.prefs.UserPreferences
import com.dlocker.app.security.BiometricStatus
import com.dlocker.app.ui.components.DLockerSwitch
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.GoogleDriveGlyph
import com.dlocker.app.ui.components.HeroGradientButton
import com.dlocker.app.ui.components.StatusPill
import com.dlocker.app.ui.theme.CyberVaultBluePalette
import com.dlocker.app.ui.theme.DLockerColors
import com.dlocker.app.ui.theme.DaylightEmeraldPalette
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.MonoTextStyle
import com.dlocker.app.ui.theme.NordicForestPalette
import com.dlocker.app.ui.theme.SemanticColors
import com.dlocker.app.ui.theme.SunsetAmberPalette

private enum class SettingsSubPage {
    MAIN,
    APPEARANCE,
    TRANSFER
}

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    keyFingerprint: String,
    runtimeOAuthInfo: Pair<String, String>,
    biometricStatus: BiometricStatus,
    isSigningInGoogle: Boolean,
    isOcriaBundled: Boolean,
    batchScanStatus: String?,
    generateQrBitmap: () -> Bitmap?,
    exportQrPayload: () -> String?,
    onSelectTheme: (AppThemeId) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleHighContrast: (Boolean) -> Unit,
    onToggleBlurFx: (Boolean) -> Unit,
    onToggleFlagSecure: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onEnrollOrAddBiometric: () -> Unit,
    onRemoveBiometric: () -> Unit,
    onTogglePinLogin: (Boolean) -> Unit,
    onAddOrChangePin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onSelectAutoLock: (AutoLockDuration) -> Unit,
    onPickSafFolder: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onTogglePauseSync: (Boolean) -> Unit,
    onToggleAutoNaming: (Boolean) -> Unit,
    onToggleQuickViewAllDocs: (Boolean) -> Unit,
    onOpenBatchOcriaScan: () -> Unit,
    onGoogleSignInAndSync: () -> Unit,
    onGoogleSignOut: () -> Unit,
    onOpenTrashBin: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val colors = LocalDLockerColors.current
    val context = LocalContext.current

    var subPage by remember { mutableStateOf(SettingsSubPage.MAIN) }
    var storageExpanded by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showRemovePinConfirm by remember { mutableStateOf(false) }

    when (subPage) {
        SettingsSubPage.APPEARANCE -> AppearanceSubScreen(
            prefs = prefs,
            onBack = { subPage = SettingsSubPage.MAIN },
            onSelectTheme = onSelectTheme,
            onSelectThemeMode = onSelectThemeMode,
            onToggleHighContrast = onToggleHighContrast,
            onToggleBlurFx = onToggleBlurFx
        )

        SettingsSubPage.TRANSFER -> KeyTransferSubScreen(
            keyFingerprint = keyFingerprint,
            generateQrBitmap = generateQrBitmap,
            exportQrPayload = exportQrPayload,
            onBack = { subPage = SettingsSubPage.MAIN },
            onShowMessage = onShowMessage
        )

        SettingsSubPage.MAIN -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header matching Sheet 6 Phone 1: [Emblem] Settings
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.dlocker_emblem),
                        contentDescription = "D Locker",
                        modifier = Modifier.size(32.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Settings",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                }
            }

            // 1. Google Account Card matching Sheet 6 Phone 1 (with cyan bottom bar + Drive glyph)
            item {
                val isSignedIn = !prefs.driveAccountEmail.isNullOrBlank()
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = colors.glassBorder.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSignedIn) prefs.driveAccountEmail!! else "Google Account",
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "My Drive / D-Locker",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = if (isSignedIn) "Connected & Auto-Synced" else "Not connected yet",
                                    color = if (isSignedIn) colors.accent else colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            GoogleDriveGlyph(modifier = Modifier.size(30.dp))
                        }

                        // Glowing status progress bar along card bottom matching Sheet 6 Phone 1
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.surfaceElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (isSignedIn) 0.72f else 0.14f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(listOf(colors.accent, colors.accentSecondary))
                                    )
                            )
                        }

                        if (!isSignedIn) {
                            HeroGradientButton(
                                text = if (isSigningInGoogle) "Connecting to Google..." else "Sign in with Google",
                                icon = Icons.AutoMirrored.Rounded.Login,
                                enabled = !isSigningInGoogle,
                                height = 42.dp,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = onGoogleSignInAndSync
                            )
                            Text(
                                text = "OAuth ID: ${runtimeOAuthInfo.first} • SHA-1: ${runtimeOAuthInfo.second.take(20)}… (tap to copy)",
                                style = MonoTextStyle,
                                color = colors.textSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("D Locker OAuth SHA-1", runtimeOAuthInfo.second))
                                    onShowMessage("Copied SHA-1 for ${runtimeOAuthInfo.first}")
                                }
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HeroGradientButton(
                                    text = "Sync Now",
                                    icon = Icons.Rounded.Sync,
                                    enabled = !isSigningInGoogle,
                                    height = 38.dp,
                                    modifier = Modifier.weight(1f),
                                    onClick = onGoogleSignInAndSync
                                )
                                OutlinedButton(
                                    onClick = onGoogleSignOut,
                                    modifier = Modifier.weight(0.85f)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(16.dp), tint = SemanticColors.ConflictCoral)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sign Out", fontSize = 12.sp, color = SemanticColors.ConflictCoral)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Security Card matching Sheet 6 Phone 1 (Clean Grouped Rows + Cyan Switches)
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = colors.glassBorder.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Security",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )

                        // Biometric Lock
                        ToggleSettingRow(
                            title = "Biometric Lock",
                            subtitle = when {
                                biometricStatus == BiometricStatus.UNAVAILABLE -> "Sensor unavailable on this device"
                                biometricStatus == BiometricStatus.NOT_ENROLLED -> "Tap Add / Manage to enroll fingerprint"
                                prefs.biometricEnabled -> "Fingerprint / Face unlock active"
                                else -> "Turned OFF"
                            },
                            checked = prefs.biometricEnabled && biometricStatus != BiometricStatus.UNAVAILABLE,
                            onCheckedChange = { enable ->
                                if (enable && biometricStatus == BiometricStatus.NOT_ENROLLED) onEnrollOrAddBiometric()
                                else onToggleBiometric(enable)
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEnrollOrAddBiometric,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(15.dp), tint = colors.accent)
                                Spacer(Modifier.width(4.dp))
                                Text("Add / Manage", fontSize = 11.sp)
                            }
                            if (prefs.biometricEnabled) {
                                OutlinedButton(
                                    onClick = onRemoveBiometric,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(15.dp), tint = SemanticColors.ConflictCoral)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove Bio", fontSize = 11.sp, color = SemanticColors.ConflictCoral)
                                }
                            }
                        }

                        HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.22f))

                        // PIN Lock
                        val hasPinSet = !prefs.pinHash.isNullOrBlank()
                        ToggleSettingRow(
                            title = "PIN Lock",
                            subtitle = when {
                                !hasPinSet -> "No PIN set — tap Add PIN"
                                prefs.pinLoginEnabled -> "4–8 digit Vault PIN active"
                                else -> "Saved but turned OFF"
                            },
                            checked = hasPinSet && prefs.pinLoginEnabled,
                            onCheckedChange = { enable ->
                                if (enable && !hasPinSet) showSetPinDialog = true
                                else onTogglePinLogin(enable)
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showSetPinDialog = true },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Pin, null, modifier = Modifier.size(15.dp), tint = colors.accent)
                                Spacer(Modifier.width(4.dp))
                                Text(if (hasPinSet) "Change PIN" else "Add PIN", fontSize = 11.sp)
                            }
                            if (hasPinSet) {
                                OutlinedButton(
                                    onClick = { showRemovePinConfirm = true },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(15.dp), tint = SemanticColors.ConflictCoral)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove PIN", fontSize = 11.sp, color = SemanticColors.ConflictCoral)
                                }
                            }
                        }

                        HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.22f))

                        // Auto-Lock Timer
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-Lock", color = colors.textPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AutoLockDuration.entries.forEach { dur ->
                                    FilterChip(
                                        selected = prefs.autoLockDuration == dur,
                                        onClick = { onSelectAutoLock(dur) },
                                        label = { Text(dur.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.22f))

                        // Screen Security (FLAG_SECURE)
                        ToggleSettingRow(
                            title = "Screen Security (FLAG_SECURE)",
                            subtitle = "Prevent screenshots & recording",
                            checked = prefs.flagSecureEnabled,
                            onCheckedChange = onToggleFlagSecure
                        )
                    }
                }
            }

            // 3. Storage & Sync Rules Expandable Card matching Sheet 6 Phone 1
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = colors.glassBorder.copy(alpha = 0.42f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { storageExpanded = !storageExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Storage & Sync Rules", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Configure offline caching & sync limits", color = colors.textSecondary, fontSize = 11.sp)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textSecondary)
                        }

                        if (storageExpanded) {
                            HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.22f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Local SAF Offline Mirror", color = colors.textPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    Text(
                                        text = prefs.safTreeUri ?: "App-private vault (tap Pick to set SAF folder)",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 2
                                    )
                                }
                                OutlinedButton(onClick = onPickSafFolder) {
                                    Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pick", fontSize = 11.sp)
                                }
                            }
                            ToggleSettingRow(
                                title = "Wi-Fi-Only Sync",
                                subtitle = "Transfer files only on unmetered Wi-Fi",
                                checked = prefs.wifiOnlySync,
                                onCheckedChange = onToggleWifiOnly
                            )
                            ToggleSettingRow(
                                title = "Pause Cloud Sync",
                                subtitle = "Temporarily hold automatic background sync",
                                checked = prefs.syncPaused,
                                onCheckedChange = onTogglePauseSync
                            )
                            ToggleSettingRow(
                                title = "Auto-Naming Formatter",
                                subtitle = "Rename template imports cleanly",
                                checked = prefs.autoNamingEnabled,
                                onCheckedChange = onToggleAutoNaming
                            )
                            OutlinedButton(
                                onClick = onOpenTrashBin,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open 30-Day Trash Bin", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // 4. Quick View Cards & Inbuilt OCRia-nano Card matching Sheet 6 Phone 1
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = colors.glassBorder.copy(alpha = 0.42f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToggleSettingRow(
                            title = "Quick View Cards",
                            subtitle = "Global Toggle • Extract document metadata offline",
                            checked = prefs.quickViewEnabled,
                            onCheckedChange = onToggleQuickViewAllDocs
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Inbuilt OCRia-nano v1.5.1", color = colors.textSecondary, fontSize = 11.sp)
                            StatusPill(
                                label = if (isOcriaBundled) "OFFLINE READY" else "READY",
                                color = SemanticColors.ValidEmerald
                            )
                        }
                        HeroGradientButton(
                            text = batchScanStatus ?: "Scan All Uploaded Docs",
                            icon = Icons.Rounded.AutoAwesome,
                            enabled = batchScanStatus == null,
                            height = 40.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onOpenBatchOcriaScan
                        )
                    }
                }
            }

            // 5. Appearance & 4-Theme Visual Picker Row -> Opens Sheet 6 Phone 2!
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = colors.accent.copy(alpha = 0.4f),
                    onClick = { subPage = SettingsSubPage.APPEARANCE }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Palette, null, tint = colors.accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Appearance & Themes", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Active: ${prefs.themeId.displayName}", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.accent)
                    }
                }
            }

            // 6. Multi-Device Key Transfer & Version Row -> Opens Sheet 6 Phone 3!
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = colors.glassBorder.copy(alpha = 0.42f),
                    onClick = { subPage = SettingsSubPage.TRANSFER }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.QrCode2, null, tint = colors.accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Multi-Device Key Transfer", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("QR key sync • D Locker v${BuildConfig.VERSION_NAME}", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Icon(Icons.Rounded.CheckCircle, null, tint = SemanticColors.ValidEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textSecondary)
                    }
                }
            }
        }
    }

    // Add / Change PIN Dialog
    if (showSetPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            title = { Text(if (prefs.pinHash.isNullOrBlank()) "Add Vault PIN" else "Change Vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { newPin = it; err = null } },
                        label = { Text("New PIN (4–8 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { confirmPin = it; err = null } },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (err != null) {
                        Text(err!!, color = SemanticColors.ConflictCoral, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        newPin.length < 4 -> err = "PIN must be at least 4 digits."
                        newPin != confirmPin -> err = "PINs do not match."
                        else -> {
                            onAddOrChangePin(newPin)
                            showSetPinDialog = false
                        }
                    }
                }) { Text("Save PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showSetPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRemovePinConfirm) {
        AlertDialog(
            onDismissRequest = { showRemovePinConfirm = false },
            title = { Text("Remove Vault PIN?") },
            text = {
                Text("Your PIN will be removed. You can still unlock D Locker using Biometric Login or your Master Passphrase, and add a new PIN anytime.")
            },
            confirmButton = {
                Button(onClick = {
                    onRemovePin()
                    showRemovePinConfirm = false
                }) { Text("Remove PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showRemovePinConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Appearance Screen matching Sheet 6 Phone 2:
 * 2x2 Visual Mini-Phone Theme Preview Cards + High-Contrast & Glassmorphic Blur FX toggles.
 */
@Composable
private fun AppearanceSubScreen(
    prefs: UserPreferences,
    onBack: () -> Unit,
    onSelectTheme: (AppThemeId) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleHighContrast: (Boolean) -> Unit,
    onToggleBlurFx: (Boolean) -> Unit
) {
    val colors = LocalDLockerColors.current
    val themePalettes = listOf(
        AppThemeId.CYBER_VAULT_BLUE to CyberVaultBluePalette,
        AppThemeId.DAYLIGHT_EMERALD to DaylightEmeraldPalette,
        AppThemeId.SUNSET_AMBER to SunsetAmberPalette,
        AppThemeId.NORDIC_FOREST to NordicForestPalette
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Spacer(Modifier.width(4.dp))
                Image(
                    painter = painterResource(id = R.drawable.dlocker_emblem),
                    contentDescription = "D Locker",
                    modifier = Modifier.size(28.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.width(10.dp))
                Text("Appearance", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Themes", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Choose app visual style", color = colors.textSecondary, fontSize = 12.sp)
            }
        }

        // Theme Mode quick pills (Dark / Light / Auto System)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.themeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        label = { Text(mode.displayName, fontSize = 12.sp) }
                    )
                }
            }
        }

        // 2x2 Visual Mini-Phone Theme Preview Cards matching Sheet 6 Phone 2!
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                themePalettes.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { (themeId, palette) ->
                            val selected = prefs.themeId == themeId
                            MiniPhoneThemeCard(
                                title = themeId.displayName,
                                palette = palette,
                                selected = selected,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onSelectTheme(themeId)
                                    if (themeId.isLight) onSelectThemeMode(ThemeMode.LIGHT)
                                    else onSelectThemeMode(ThemeMode.DARK)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Accessibility Card: High-Contrast Mode + Glassmorphic Blur FX
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                borderColor = colors.glassBorder.copy(alpha = 0.42f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleSettingRow(
                        title = "High-Contrast Mode",
                        subtitle = "Boost card borders and text readability",
                        checked = prefs.highContrast,
                        onCheckedChange = onToggleHighContrast
                    )
                    HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.22f))
                    ToggleSettingRow(
                        title = "Glassmorphic Blur FX",
                        subtitle = "Translucent UI depth effects",
                        checked = prefs.encryptedBlurFx,
                        onCheckedChange = onToggleBlurFx
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPhoneThemeCard(
    title: String,
    palette: DLockerColors,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(176.dp)
            .clip(cardShape)
            .background(palette.canvas)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.accent else palette.glassBorder.copy(alpha = 0.45f),
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Miniature live phone UI wireframe in that exact theme palette
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface)
                    .border(0.8.dp, palette.glassBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Mini top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.accent)
                    )
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.textSecondary.copy(alpha = 0.35f))
                    )
                }
                // Mini search bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(palette.surfaceElevated)
                )
                // Mini 2x2 Bento tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.bentoVehicleBg)
                            .border(0.6.dp, palette.accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.bentoIdBg)
                    )
                }
                // Mini toggle line
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.textSecondary.copy(alpha = 0.35f))
                    )
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.accent)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = if (palette.isLight) Color.White else Color(0xFF04101B),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Multi-Device Key Transfer Screen matching Sheet 6 Phone 3's futuristic QR framing
 * (without GitHub auto-updater, honoring user preference).
 */
@Composable
private fun KeyTransferSubScreen(
    keyFingerprint: String,
    generateQrBitmap: () -> Bitmap?,
    exportQrPayload: () -> String?,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val colors = LocalDLockerColors.current
    val context = LocalContext.current
    val qrBmp = remember { generateQrBitmap() }
    val payload = remember { exportQrPayload() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Spacer(Modifier.width(4.dp))
                Image(
                    painter = painterResource(id = R.drawable.dlocker_emblem),
                    contentDescription = "D Locker",
                    modifier = Modifier.size(28.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.width(10.dp))
                Text("Key Transfer", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }

        // Version Status Pill Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                borderColor = SemanticColors.ValidEmerald.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("D Locker v${BuildConfig.VERSION_NAME}", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Your Personal Document Vault", color = colors.textSecondary, fontSize = 11.sp)
                    }
                    Icon(Icons.Rounded.CheckCircle, null, tint = SemanticColors.ValidEmerald, modifier = Modifier.size(22.dp))
                }
            }
        }

        // Futuristic Glowing QR Code Transfer Card matching Sheet 6 Phone 3
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                borderColor = colors.accent.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Multi-Device Key Transfer",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Scan to sync secure keys across your devices",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }

                    // Viewfinder QR Frame with 4 glowing cyan corner brackets
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(236.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceElevated.copy(alpha = 0.85f))
                            .border(1.dp, colors.glassBorder.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(22.dp)) {
                            val len = 24.dp.toPx()
                            val strokeW = 2.5.dp.toPx()
                            val c = colors.accent.copy(alpha = 0.85f)
                            // Top-left
                            drawLine(c, Offset(0f, 0f), Offset(len, 0f), strokeW, StrokeCap.Round)
                            drawLine(c, Offset(0f, 0f), Offset(0f, len), strokeW, StrokeCap.Round)
                            // Top-right
                            drawLine(c, Offset(size.width, 0f), Offset(size.width - len, 0f), strokeW, StrokeCap.Round)
                            drawLine(c, Offset(size.width, 0f), Offset(size.width, len), strokeW, StrokeCap.Round)
                            // Bottom-left
                            drawLine(c, Offset(0f, size.height), Offset(len, size.height), strokeW, StrokeCap.Round)
                            drawLine(c, Offset(0f, size.height), Offset(0f, size.height - len), strokeW, StrokeCap.Round)
                            // Bottom-right
                            drawLine(c, Offset(size.width, size.height), Offset(size.width - len, size.height), strokeW, StrokeCap.Round)
                            drawLine(c, Offset(size.width, size.height), Offset(size.width, size.height - len), strokeW, StrokeCap.Round)
                        }

                        if (qrBmp != null) {
                            Image(
                                bitmap = qrBmp.asImageBitmap(),
                                contentDescription = "Vault Key QR Code",
                                modifier = Modifier
                                    .size(168.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(8.dp)
                            )
                        }
                    }

                    Text(
                        text = "Key ID: $keyFingerprint",
                        style = MonoTextStyle,
                        color = colors.accent,
                        fontSize = 11.sp
                    )

                    if (!payload.isNullOrBlank()) {
                        HeroGradientButton(
                            text = "Copy Vault Key Payload",
                            icon = Icons.Rounded.ContentCopy,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("D Locker Vault Key", payload))
                                onShowMessage("Vault Key payload copied (handle securely!)")
                            }
                        )
                    }

                    Text(
                        text = "Secure peer-to-peer key backup",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalDLockerColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.textPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, color = colors.textSecondary, fontSize = 11.sp)
        }
        DLockerSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
