package com.dlocker.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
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
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.dlocker.app.security.BiometricStatus
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.BuildConfig
import com.dlocker.app.data.model.AppThemeId
import com.dlocker.app.data.model.AutoLockDuration
import com.dlocker.app.data.model.ThemeMode
import com.dlocker.app.data.prefs.UserPreferences
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.StatusPill
import com.dlocker.app.ui.theme.CyberVaultBluePalette
import com.dlocker.app.ui.theme.DaylightEmeraldPalette
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.MonoTextStyle
import com.dlocker.app.ui.theme.NordicForestPalette
import com.dlocker.app.ui.theme.SemanticColors
import com.dlocker.app.ui.theme.SunsetAmberPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    keyFingerprint: String,
    runtimeOAuthInfo: Pair<String, String>,
    biometricStatus: BiometricStatus,
    isCheckingUpdate: Boolean,
    updateDownloadProgress: Int?,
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
    onToggleDailyAutoUpdate: (Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onOpenTrashBin: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val colors = LocalDLockerColors.current
    val context = LocalContext.current
    var showQrDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showRemovePinConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Settings & Appearance",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp
            )
        }

        // 1. Account & Linked Devices (Native Google Sign-In + Single Canonical `D-Locker` Drive Folder)
        item {
            SectionTitle("Google Account & Drive Vault")
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val isSignedIn = !prefs.driveAccountEmail.isNullOrBlank()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = if (isSignedIn) SemanticColors.ValidEmerald else colors.accent,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prefs.driveAccountEmail ?: "Sign in with Google",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (isSignedIn) {
                                    "Single Vault Folder: My Drive / D-Locker"
                                } else {
                                    "Uses one single 'D-Locker' folder across all your devices"
                                },
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        if (isSignedIn) {
                            StatusPill(label = "D-Locker", color = SemanticColors.ValidEmerald)
                        }
                    }

                    if (!isSignedIn) {
                        Button(
                            onClick = onGoogleSignInAndSync,
                            enabled = !isSigningInGoogle,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.syncButtonBg,
                                contentColor = colors.syncButtonText
                            )
                        ) {
                            if (isSigningInGoogle) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.syncButtonText
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Connecting to Google...")
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Login, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign in with Google")
                            }
                        }

                        // Compact 1-tap copy runtime Package + SHA-1 helper for Google Cloud OAuth setup
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "D Locker OAuth SHA-1",
                                            runtimeOAuthInfo.second
                                        )
                                    )
                                    onShowMessage("Copied SHA-1 for ${runtimeOAuthInfo.first}")
                                }
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "OAuth ID: ${runtimeOAuthInfo.first} • SHA-1: ${runtimeOAuthInfo.second.take(20)}… (tap to copy)",
                                style = MonoTextStyle,
                                color = colors.textSecondary,
                                fontSize = 10.sp
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onGoogleSignInAndSync,
                                enabled = !isSigningInGoogle,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.syncButtonBg,
                                    contentColor = colors.syncButtonText
                                )
                            ) {
                                Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync D-Locker", fontSize = 12.sp)
                            }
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Master Vault Key (Multi-Device)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Key ID: $keyFingerprint", style = MonoTextStyle, color = SemanticColors.EncryptedViolet, fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { showQrDialog = true }) {
                            Icon(Icons.Rounded.QrCode2, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("QR Transfer", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 2. Security & Strict .dloc E2EE Policy
        item {
            SectionTitle("Security & Strict .dloc E2EE")
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = SemanticColors.EncryptedViolet, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cloud & Synced-Offline .dloc E2EE", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("AES-256-GCM Tink Streaming — Mandatory & Locked ON", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        StatusPill(label = "LOCKED ON", color = SemanticColors.EncryptedViolet)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, null, tint = SemanticColors.ValidEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Strictly In-App Viewing Only", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("All formats open in-memory inside D Locker (no external apps)", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        StatusPill(label = "ACTIVE", color = SemanticColors.ValidEmerald)
                    }

                    HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.25f))

                    // Biometric Login: Turn ON/OFF + Add/Enroll + Remove
                    ToggleSettingRow(
                        title = "Biometric Login (Fingerprint / Face)",
                        subtitle = when {
                            biometricStatus == BiometricStatus.UNAVAILABLE -> "Biometric sensor unavailable on this device"
                            biometricStatus == BiometricStatus.NOT_ENROLLED -> "No fingerprint/face enrolled yet — tap Add Biometric"
                            prefs.biometricEnabled -> "Active — prompts automatically on unlock"
                            else -> "Turned OFF (re-enable anytime)"
                        },
                        checked = prefs.biometricEnabled && biometricStatus != BiometricStatus.UNAVAILABLE,
                        onCheckedChange = { enable ->
                            if (enable && biometricStatus == BiometricStatus.NOT_ENROLLED) {
                                onEnrollOrAddBiometric()
                            } else {
                                onToggleBiometric(enable)
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onEnrollOrAddBiometric,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(16.dp), tint = colors.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Add / Manage", fontSize = 11.sp)
                        }
                        if (prefs.biometricEnabled) {
                            OutlinedButton(
                                onClick = onRemoveBiometric,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(16.dp), tint = SemanticColors.ConflictCoral)
                                Spacer(Modifier.width(4.dp))
                                Text("Remove Bio", fontSize = 11.sp, color = SemanticColors.ConflictCoral)
                            }
                        }
                    }

                    HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.25f))

                    // PIN Login: Turn ON/OFF + Add/Change PIN + Remove PIN
                    val hasPinSet = !prefs.pinHash.isNullOrBlank()
                    ToggleSettingRow(
                        title = "PIN Login",
                        subtitle = when {
                            !hasPinSet -> "No PIN set — tap Add PIN to create one"
                            prefs.pinLoginEnabled -> "Active (4–8 digit Vault PIN enabled)"
                            else -> "PIN saved but turned OFF"
                        },
                        checked = hasPinSet && prefs.pinLoginEnabled,
                        onCheckedChange = { enable ->
                            if (enable && !hasPinSet) {
                                showSetPinDialog = true
                            } else {
                                onTogglePinLogin(enable)
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSetPinDialog = true },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Pin, null, modifier = Modifier.size(16.dp), tint = colors.accent)
                            Spacer(Modifier.width(4.dp))
                            Text(if (hasPinSet) "Change PIN" else "Add PIN", fontSize = 11.sp)
                        }
                        if (hasPinSet) {
                            OutlinedButton(
                                onClick = { showRemovePinConfirm = true },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(16.dp), tint = SemanticColors.ConflictCoral)
                                Spacer(Modifier.width(4.dp))
                                Text("Remove PIN", fontSize = 11.sp, color = SemanticColors.ConflictCoral)
                            }
                        }
                    }

                    HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.25f))

                    ToggleSettingRow(
                        title = "Screenshot & Recording Protection",
                        subtitle = "Enforce Android FLAG_SECURE across all screens & viewers",
                        checked = prefs.flagSecureEnabled,
                        onCheckedChange = onToggleFlagSecure
                    )

                    Text("Auto-Lock Timer", color = colors.textPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutoLockDuration.entries.forEach { dur ->
                            FilterChip(
                                selected = prefs.autoLockDuration == dur,
                                onClick = { onSelectAutoLock(dur) },
                                label = { Text(dur.label, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Storage & Sync Rules
        item {
            SectionTitle("Storage & Sync Rules")
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Local SAF Offline Mirror Folder", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                text = prefs.safTreeUri ?: "Using app-private encrypted vault (tap to pick SAF folder)",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 2
                            )
                        }
                        OutlinedButton(onClick = onPickSafFolder) {
                            Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pick", fontSize = 12.sp)
                        }
                    }

                    ToggleSettingRow(
                        title = "Wi-Fi-Only Sync",
                        subtitle = "Restrict Google Drive .dloc transfers to unmetered networks",
                        checked = prefs.wifiOnlySync,
                        onCheckedChange = onToggleWifiOnly
                    )
                    ToggleSettingRow(
                        title = "Pause Cloud Sync",
                        subtitle = "Temporarily hold pending uploads & delta pulls",
                        checked = prefs.syncPaused,
                        onCheckedChange = onTogglePauseSync
                    )
                    ToggleSettingRow(
                        title = "Auto-Naming Formatter",
                        subtitle = "Rename template imports as {Folder}_{Slot}_{Year}.ext",
                        checked = prefs.autoNamingEnabled,
                        onCheckedChange = onToggleAutoNaming
                    )

                    OutlinedButton(
                        onClick = onOpenTrashBin,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open 30-Day Soft-Delete Trash Bin")
                    }
                }
            }
        }

        // 3B. Document Quick View Cards & Inbuilt OCRia-nano Scanner
        item {
            SectionTitle("Quick View Cards & Inbuilt OCRia-nano")
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleSettingRow(
                        title = "Enable Quick View Cards for All Documents",
                        subtitle = "Show scanned summary cards on tap (turn OFF to open full documents directly)",
                        checked = prefs.quickViewEnabled,
                        onCheckedChange = onToggleQuickViewAllDocs
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Inbuilt OCR Engine", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("llamaindex/OCRia-nano v1.5.1 (100% offline CPU ONNX)", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        StatusPill(
                            label = if (isOcriaBundled) "INBUILT READY" else "READY",
                            color = SemanticColors.ValidEmerald
                        )
                    }
                    Button(
                        onClick = onOpenBatchOcriaScan,
                        enabled = batchScanStatus == null,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.syncButtonBg,
                            contentColor = colors.syncButtonText
                        )
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(batchScanStatus ?: "Scan All Uploaded Docs with OCRia-nano")
                    }
                }
            }
        }

        // 4. Built-in 4-Theme Engine & Accessibility
        item {
            SectionTitle("4-Theme Design Engine")
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(mode.displayName, fontSize = 12.sp) }
                            )
                        }
                    }

                    val themeSwatches = listOf(
                        Triple(AppThemeId.CYBER_VAULT_BLUE, CyberVaultBluePalette.canvas, CyberVaultBluePalette.accent),
                        Triple(AppThemeId.DAYLIGHT_EMERALD, DaylightEmeraldPalette.canvas, DaylightEmeraldPalette.accent),
                        Triple(AppThemeId.SUNSET_AMBER, SunsetAmberPalette.canvas, SunsetAmberPalette.accent),
                        Triple(AppThemeId.NORDIC_FOREST, NordicForestPalette.canvas, NordicForestPalette.accent)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        themeSwatches.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { (themeId, bg, accent) ->
                                    val selected = prefs.themeId == themeId
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(bg)
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) accent else accent.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable {
                                                onSelectTheme(themeId)
                                                if (themeId.isLight) onSelectThemeMode(ThemeMode.LIGHT)
                                                else onSelectThemeMode(ThemeMode.DARK)
                                            }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(accent)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = themeId.displayName,
                                            color = if (themeId.isLight) Color(0xFF0F172A) else Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ToggleSettingRow(
                        title = "High-Contrast Accessibility",
                        subtitle = "Boost card borders and text contrast",
                        checked = prefs.highContrast,
                        onCheckedChange = onToggleHighContrast
                    )
                    ToggleSettingRow(
                        title = "Encrypted Blur FX",
                        subtitle = "Soft ambient blur styling on glass surfaces",
                        checked = prefs.encryptedBlurFx,
                        onCheckedChange = onToggleBlurFx
                    )
                }
            }
        }

        // 5. Automated GitHub App Update Checker (Daily 12:00 AM + Manual Check Now)
        item {
            SectionTitle("App Updates (GitHub Auto-Checker)")
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleSettingRow(
                        title = "Check for Updates Daily at 12:00 AM",
                        subtitle = "WorkManager periodic check against GitHub version.json",
                        checked = prefs.autoUpdateDailyEnabled,
                        onCheckedChange = onToggleDailyAutoUpdate
                    )

                    val lastCheckedLabel = if (prefs.lastUpdateCheckMillis == 0L) {
                        "Never checked"
                    } else {
                        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
                            .format(Date(prefs.lastUpdateCheckMillis))
                    }

                    Text(
                        text = "Current Version: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})",
                        style = MonoTextStyle,
                        color = colors.textPrimary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Source: github.com/Ronak-Patra/D-Locker",
                        style = MonoTextStyle,
                        color = colors.accent,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Last Checked: $lastCheckedLabel",
                        style = MonoTextStyle,
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )

                    prefs.availableUpdate?.let { update ->
                        Button(
                            onClick = onDownloadAndInstallUpdate,
                            enabled = updateDownloadProgress == null,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SemanticColors.ExpiringAmber,
                                contentColor = Color(0xFF1A1108)
                            )
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (updateDownloadProgress != null) {
                                    "Downloading v${update.versionName} ($updateDownloadProgress%)..."
                                } else {
                                    "Download & Install v${update.versionName}"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = onCheckUpdatesNow,
                        enabled = !isCheckingUpdate && updateDownloadProgress == null,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.syncButtonBg,
                            contentColor = colors.syncButtonText
                        )
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isCheckingUpdate) "Checking GitHub..." else "Check for Updates Now")
                    }
                }
            }
        }
    }

    if (showQrDialog) {
        val qrBmp = remember { generateQrBitmap() }
        val payload = remember { exportQrPayload() }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("Master Vault Key QR Transfer") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Scan or copy this key on your secondary device to decrypt shared Google Drive .dloc files.",
                        fontSize = 12.sp
                    )
                    if (qrBmp != null) {
                        Image(
                            bitmap = qrBmp.asImageBitmap(),
                            contentDescription = "Vault Key QR Code",
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    }
                    if (!payload.isNullOrBlank()) {
                        OutlinedButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("D Locker Key", payload))
                            onShowMessage("Vault Key payload copied (handle securely!)")
                        }) {
                            Text("Copy QR Key Payload")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrDialog = false }) { Text("Done") }
            }
        )
    }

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
                Text("Your PIN will be removed. You can still unlock D Locker using Biometric Login or your Master Passphrase, and you can add a new PIN anytime.")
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

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = LocalDLockerColors.current.accent,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier.padding(bottom = 6.dp)
    )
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
            Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = colors.textSecondary, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
