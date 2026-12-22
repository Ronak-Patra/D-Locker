package com.dlocker.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.R
import com.dlocker.app.security.BiometricStatus
import com.dlocker.app.ui.components.AmbientVaultBackground
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.SemanticColors

@Composable
fun LockScreen(
    isSetupComplete: Boolean,
    biometricStatus: BiometricStatus,
    biometricEnabled: Boolean,
    pinLoginEnabled: Boolean,
    hasPinSet: Boolean,
    statusMessage: String?,
    onSetupVault: (passphrase: String, pin: String, enableBiometric: Boolean) -> Unit,
    onImportQrKey: (qrPayload: String, pin: String, enableBiometric: Boolean) -> Unit,
    onBiometricUnlock: () -> Unit,
    onEnrollBiometric: () -> Unit,
    onPinUnlock: (pin: String) -> Unit,
    onPassphraseUnlock: (passphrase: String) -> Unit
) {
    val colors = LocalDLockerColors.current
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var unlockPassphrase by remember { mutableStateOf("") }
    var showPassphraseMode by remember { mutableStateOf(false) }
    var qrPayload by remember { mutableStateOf("") }
    var showQrImport by remember { mutableStateOf(false) }
    var enableBiometricOnSetup by remember { mutableStateOf(biometricStatus != BiometricStatus.UNAVAILABLE) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Automatically launch Fingerprint / Face prompt when opening locked vault
    LaunchedEffect(isSetupComplete, biometricStatus, biometricEnabled) {
        if (isSetupComplete && biometricEnabled && biometricStatus == BiometricStatus.READY) {
            onBiometricUnlock()
        }
    }

    AmbientVaultBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier.size(172.dp),
                shape = RoundedCornerShape(30.dp),
                color = Color(0xFF000000),
                border = BorderStroke(
                    1.5.dp,
                    Brush.linearGradient(
                        listOf(colors.accent.copy(alpha = 0.85f), SemanticColors.EncryptedViolet.copy(alpha = 0.65f))
                    )
                ),
                shadowElevation = 14.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF000000))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.dlocker_logo_full),
                        contentDescription = "D Locker Official Logo",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp)),
                        contentScale = ContentScale.Fit
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Your Personal Document Vault",
                color = colors.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isSetupComplete) {
                        Text(
                            text = if (showQrImport) "Import Master Vault Key" else "Initialize Zero-Knowledge Vault",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "All Google Drive and Synced-Offline files are strictly encrypted as .dloc (AES-256-GCM).",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))

                        if (showQrImport) {
                            OutlinedTextField(
                                value = qrPayload,
                                onValueChange = { qrPayload = it; validationError = null },
                                label = { Text("Vault Key QR Payload (dlocker-key://v1/...)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        } else {
                            OutlinedTextField(
                                value = passphrase,
                                onValueChange = { passphrase = it; validationError = null },
                                label = { Text("Master Vault Passphrase (min 6 chars)") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = confirmPassphrase,
                                onValueChange = { confirmPassphrase = it; validationError = null },
                                label = { Text("Confirm Master Passphrase") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                            label = { Text("Quick Unlock PIN (4-8 digits)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Enable Biometric Login", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = when (biometricStatus) {
                                            BiometricStatus.READY -> "Fingerprint / Face Unlock ready"
                                            BiometricStatus.NOT_ENROLLED -> "Enroll fingerprint/face in Android Settings"
                                            BiometricStatus.UNAVAILABLE -> "Biometric hardware not detected"
                                        },
                                        color = colors.textSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Switch(
                                checked = enableBiometricOnSetup,
                                enabled = biometricStatus != BiometricStatus.UNAVAILABLE,
                                onCheckedChange = { enableBiometricOnSetup = it }
                            )
                        }

                        val errText = validationError ?: statusMessage
                        if (!errText.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = errText,
                                color = SemanticColors.ConflictCoral,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (pin.length < 4) {
                                    validationError = "Please enter at least a 4-digit PIN."
                                    return@Button
                                }
                                if (showQrImport) {
                                    if (!qrPayload.startsWith("dlocker-key://v1/")) {
                                        validationError = "Paste a valid dlocker-key://v1/... payload."
                                        return@Button
                                    }
                                    onImportQrKey(qrPayload.trim(), pin, enableBiometricOnSetup)
                                } else {
                                    if (passphrase.length < 6) {
                                        validationError = "Passphrase must be at least 6 characters."
                                        return@Button
                                    }
                                    if (passphrase != confirmPassphrase) {
                                        validationError = "Passphrases do not match."
                                        return@Button
                                    }
                                    onSetupVault(passphrase, pin, enableBiometricOnSetup)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.syncButtonBg,
                                contentColor = colors.syncButtonText
                            )
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text(if (showQrImport) "Import & Unlock Vault" else "Create Encrypted Vault")
                        }

                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { showQrImport = !showQrImport }) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = colors.accent)
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = if (showQrImport) "Create New Master Passphrase Instead"
                                else "Secondary Device? Import Key via QR Payload",
                                color = colors.accent,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Text(
                            text = "Vault Locked",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Unlock with Biometrics (Fingerprint / Face) or Vault PIN",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))

                        if (biometricEnabled && biometricStatus == BiometricStatus.READY) {
                            Button(
                                onClick = onBiometricUnlock,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.syncButtonBg,
                                    contentColor = colors.syncButtonText
                                )
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Unlock with Fingerprint / Face", fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = colors.glassBorder.copy(alpha = 0.35f))
                                Text(
                                    text = "  OR USE PIN  ",
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), color = colors.glassBorder.copy(alpha = 0.35f))
                            }
                            Spacer(Modifier.height(12.dp))
                        } else if (biometricEnabled && biometricStatus == BiometricStatus.NOT_ENROLLED) {
                            OutlinedButton(
                                onClick = onEnrollBiometric,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = colors.accent)
                                Spacer(Modifier.size(8.dp))
                                Text("Set up Fingerprint / Face Unlock", color = colors.accent, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(12.dp))
                        }

                        val showPinInput = pinLoginEnabled && hasPinSet && !showPassphraseMode

                        if (showPinInput) {
                            OutlinedTextField(
                                value = pin,
                                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                                label = { Text("Enter Vault PIN") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    onPinUnlock(pin)
                                    pin = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = colors.accent)
                                Spacer(Modifier.size(6.dp))
                                Text("Unlock with PIN", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { showPassphraseMode = true }) {
                                Text("Use Master Passphrase instead", color = colors.textSecondary, fontSize = 11.sp)
                            }
                        } else {
                            OutlinedTextField(
                                value = unlockPassphrase,
                                onValueChange = { unlockPassphrase = it },
                                label = { Text("Enter Master Passphrase") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    onPassphraseUnlock(unlockPassphrase)
                                    unlockPassphrase = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = colors.accent)
                                Spacer(Modifier.size(6.dp))
                                Text("Unlock with Master Passphrase", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                            }
                            if (pinLoginEnabled && hasPinSet) {
                                TextButton(onClick = { showPassphraseMode = false }) {
                                    Text("Back to PIN Login", color = colors.accent, fontSize = 11.sp)
                                }
                            }
                        }

                        if (!statusMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = statusMessage,
                                color = SemanticColors.ConflictCoral,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
