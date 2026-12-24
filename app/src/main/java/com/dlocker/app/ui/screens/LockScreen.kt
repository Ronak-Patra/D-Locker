package com.dlocker.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.dlocker.app.ui.components.DLockerSwitch
import com.dlocker.app.ui.components.GlassCard
import com.dlocker.app.ui.components.HeroGradientButton
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.theme.SemanticColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class UnlockViewMode {
    BIOMETRIC,
    PIN,
    PASSPHRASE
}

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
    val canUseBiometric = biometricEnabled && biometricStatus == BiometricStatus.READY
    val canUsePin = pinLoginEnabled && hasPinSet

    var unlockMode by remember(isSetupComplete, canUseBiometric, canUsePin) {
        mutableStateOf(
            when {
                canUseBiometric -> UnlockViewMode.BIOMETRIC
                canUsePin -> UnlockViewMode.PIN
                else -> UnlockViewMode.PASSPHRASE
            }
        )
    }

    // Setup state
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var setupPin by remember { mutableStateOf("") }
    var qrPayload by remember { mutableStateOf("") }
    var showQrImport by remember { mutableStateOf(false) }
    var enableBiometricOnSetup by remember { mutableStateOf(biometricStatus != BiometricStatus.UNAVAILABLE) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Unlock state
    var enteredPin by remember { mutableStateOf("") }
    var unlockPassphrase by remember { mutableStateOf("") }

    // Auto-launch Fingerprint / Face prompt when opening locked vault in Biometric mode
    LaunchedEffect(isSetupComplete, canUseBiometric) {
        if (isSetupComplete && canUseBiometric) {
            onBiometricUnlock()
        }
    }

    AmbientVaultBackground {
        if (!isSetupComplete) {
            // First-Time Vault Setup Screen
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.dlocker_emblem),
                    contentDescription = "D Locker Logo",
                    modifier = Modifier.size(92.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (showQrImport) "Import Vault Key" else "Set Up Your Vault",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Your Personal Document Vault",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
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
                            value = setupPin,
                            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) setupPin = it },
                            label = { Text("Quick Unlock PIN (4-8 digits)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(Modifier.height(14.dp))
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
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Enable Biometric Login",
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = when (biometricStatus) {
                                            BiometricStatus.READY -> "Fingerprint / Face Unlock ready"
                                            BiometricStatus.NOT_ENROLLED -> "Enroll in Android Settings"
                                            BiometricStatus.UNAVAILABLE -> "Biometric hardware not detected"
                                        },
                                        color = colors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            DLockerSwitch(
                                checked = enableBiometricOnSetup,
                                enabled = biometricStatus != BiometricStatus.UNAVAILABLE,
                                onCheckedChange = { enableBiometricOnSetup = it }
                            )
                        }

                        val errText = validationError ?: statusMessage
                        if (!errText.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = errText,
                                color = SemanticColors.ConflictCoral,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(Modifier.height(18.dp))
                        HeroGradientButton(
                            text = if (showQrImport) "Import & Unlock Vault" else "Create Private Vault",
                            icon = Icons.Rounded.Key,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (setupPin.length < 4) {
                                    validationError = "Please enter at least a 4-digit PIN."
                                    return@HeroGradientButton
                                }
                                if (showQrImport) {
                                    if (!qrPayload.startsWith("dlocker-key://v1/")) {
                                        validationError = "Paste a valid dlocker-key://v1/... payload."
                                        return@HeroGradientButton
                                    }
                                    onImportQrKey(qrPayload.trim(), setupPin, enableBiometricOnSetup)
                                } else {
                                    if (passphrase.length < 6) {
                                        validationError = "Passphrase must be at least 6 characters."
                                        return@HeroGradientButton
                                    }
                                    if (passphrase != confirmPassphrase) {
                                        validationError = "Passphrases do not match."
                                        return@HeroGradientButton
                                    }
                                    onSetupVault(passphrase, setupPin, enableBiometricOnSetup)
                                }
                            }
                        )

                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { showQrImport = !showQrImport }) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (showQrImport) "Create New Master Passphrase Instead"
                                else "Secondary Device? Import Key via QR",
                                color = colors.accent,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        } else {
            // Locked Vault Experience (3 Distinct Modes matching Mockup Sheet 1)
            when (unlockMode) {
                UnlockViewMode.BIOMETRIC -> BiometricHudUnlockView(
                    biometricStatus = biometricStatus,
                    canUsePin = canUsePin,
                    statusMessage = statusMessage,
                    onScanFingerprint = {
                        if (biometricStatus == BiometricStatus.NOT_ENROLLED) onEnrollBiometric()
                        else onBiometricUnlock()
                    },
                    onUsePin = { unlockMode = UnlockViewMode.PIN },
                    onUsePassphrase = { unlockMode = UnlockViewMode.PASSPHRASE }
                )

                UnlockViewMode.PIN -> GlassPinKeypadUnlockView(
                    enteredPin = enteredPin,
                    canUseBiometric = canUseBiometric,
                    statusMessage = statusMessage,
                    onDigitTap = { digit ->
                        if (enteredPin.length < 8) {
                            enteredPin += digit
                        }
                    },
                    onBackspace = {
                        if (enteredPin.isNotEmpty()) {
                            enteredPin = enteredPin.dropLast(1)
                        }
                    },
                    onSubmitPin = {
                        if (enteredPin.length >= 4) {
                            val attempt = enteredPin
                            enteredPin = ""
                            onPinUnlock(attempt)
                        }
                    },
                    onBackToBiometric = {
                        unlockMode = UnlockViewMode.BIOMETRIC
                        if (canUseBiometric) onBiometricUnlock()
                    },
                    onSwitchToPassphrase = { unlockMode = UnlockViewMode.PASSPHRASE }
                )

                UnlockViewMode.PASSPHRASE -> PassphraseUnlockView(
                    passphrase = unlockPassphrase,
                    canUsePin = canUsePin,
                    canUseBiometric = canUseBiometric,
                    statusMessage = statusMessage,
                    onPassphraseChange = { unlockPassphrase = it },
                    onUnlock = {
                        val attempt = unlockPassphrase
                        unlockPassphrase = ""
                        onPassphraseUnlock(attempt)
                    },
                    onBack = {
                        unlockMode = when {
                            canUsePin -> UnlockViewMode.PIN
                            canUseBiometric -> UnlockViewMode.BIOMETRIC
                            else -> UnlockViewMode.PASSPHRASE
                        }
                    }
                )
            }
        }
    }
}

/**
 * Futuristic Concentric Biometric HUD Unlock Screen matching Sheet 1 Phone 2.
 */
@Composable
private fun BiometricHudUnlockView(
    biometricStatus: BiometricStatus,
    canUsePin: Boolean,
    statusMessage: String?,
    onScanFingerprint: () -> Unit,
    onUsePin: () -> Unit,
    onUsePassphrase: () -> Unit
) {
    val colors = LocalDLockerColors.current
    val infinite = rememberInfiniteTransition(label = "bio_hud")
    val sweepAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hud_sweep"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hud_pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 26.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(14.dp))
        Image(
            painter = painterResource(id = R.drawable.dlocker_emblem),
            contentDescription = "D Locker Emblem",
            modifier = Modifier.size(64.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Unlock Vault",
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (biometricStatus == BiometricStatus.NOT_ENROLLED) {
                "Tap ring to set up Fingerprint / Face"
            } else {
                "Scan fingerprint to unlock"
            },
            color = colors.textSecondary,
            fontSize = 13.sp
        )

        Spacer(Modifier.weight(1f))

        // Concentric Cyber-HUD Fingerprint Scanner Ring
        Box(
            modifier = Modifier
                .size(236.dp)
                .clip(CircleShape)
                .clickable(onClick = onScanFingerprint),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f

                // Outer ambient glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = 0.30f),
                            colors.accentSecondary.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxR * pulse
                    ),
                    radius = maxR * pulse,
                    center = center
                )

                // Radar compass tick marks around perimeter
                val tickOuter = maxR * 0.88f
                val tickInner = maxR * 0.78f
                val tickCount = 60
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360.0 / tickCount)) * PI / 180.0
                    val isMajor = i % 5 == 0
                    val innerR = if (isMajor) tickInner - 4.dp.toPx() else tickInner
                    val start = Offset(
                        x = center.x + (cos(angleRad) * innerR).toFloat(),
                        y = center.y + (sin(angleRad) * innerR).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (cos(angleRad) * tickOuter).toFloat(),
                        y = center.y + (sin(angleRad) * tickOuter).toFloat()
                    )
                    drawLine(
                        color = colors.accent.copy(alpha = if (isMajor) 0.55f else 0.22f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }

                // Rotating sweeping cyan radar arc
                val ringPad = maxR * 0.06f
                val arcSize = Size(size.width - ringPad * 2, size.height - ringPad * 2)
                rotate(sweepAngle, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                colors.accent.copy(alpha = 0.95f),
                                Color.White.copy(alpha = 0.8f),
                                colors.accentSecondary.copy(alpha = 0.65f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 125f,
                        useCenter = false,
                        topLeft = Offset(ringPad, ringPad),
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Inner glowing glass orb ring
                val innerR = maxR * 0.64f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = 0.24f),
                            colors.surfaceElevated.copy(alpha = 0.78f)
                        ),
                        center = center,
                        radius = innerR
                    ),
                    radius = innerR,
                    center = center
                )
                drawCircle(
                    color = colors.accent.copy(alpha = 0.72f),
                    radius = innerR,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            Icon(
                imageVector = Icons.Rounded.Fingerprint,
                contentDescription = "Scan Fingerprint",
                tint = colors.accent,
                modifier = Modifier.size(86.dp)
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = statusMessage ?: "Biometric sensor active",
            color = if (statusMessage != null) SemanticColors.ConflictCoral else colors.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.weight(1f))

        // Translucent Horizontal Sheen "Use PIN" Button
        if (canUsePin) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                colors.surfaceElevated.copy(alpha = 0.9f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                colors.accent.copy(alpha = 0.55f),
                                Color.Transparent
                            )
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(onClick = onUsePin),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Use PIN",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        TextButton(onClick = onUsePassphrase) {
            Text(
                text = "Master Passphrase",
                color = colors.accent,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * Circular Frosted-Glass Numeric Keypad PIN Unlock Screen matching Sheet 1 Phone 3.
 */
@Composable
private fun GlassPinKeypadUnlockView(
    enteredPin: String,
    canUseBiometric: Boolean,
    statusMessage: String?,
    onDigitTap: (String) -> Unit,
    onBackspace: () -> Unit,
    onSubmitPin: () -> Unit,
    onBackToBiometric: () -> Unit,
    onSwitchToPassphrase: () -> Unit
) {
    val colors = LocalDLockerColors.current
    val totalDots = maxOf(6, enteredPin.length).coerceAtMost(8)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Navigation Row: Back Arrow + Centered Mini Emblem
        Box(modifier = Modifier.fillMaxWidth()) {
            if (canUseBiometric) {
                IconButton(
                    onClick = onBackToBiometric,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Biometric",
                        tint = colors.textSecondary
                    )
                }
            }
            Image(
                painter = painterResource(id = R.drawable.dlocker_emblem),
                contentDescription = "D Locker Logo",
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.Center),
                contentScale = ContentScale.Fit
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "Enter Vault PIN",
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Enter your passcode to unlock vault",
            color = colors.textSecondary,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(22.dp))

        // Glowing Cyan PIN Indicator Dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(totalDots) { idx ->
                val filled = idx < enteredPin.length
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(if (filled) colors.accent else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (filled) colors.accent else colors.accent.copy(alpha = 0.55f),
                            shape = CircleShape
                        )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Error or Ready-to-Unlock CTA Pill (works cleanly for 4-, 6-, or 8-digit PINs!)
        Box(
            modifier = Modifier.height(40.dp),
            contentAlignment = Alignment.Center
        ) {
            if (enteredPin.length >= 4) {
                HeroGradientButton(
                    text = "Unlock Vault",
                    icon = Icons.Rounded.LockOpen,
                    height = 36.dp,
                    cornerRadius = 999.dp,
                    onClick = onSubmitPin
                )
            } else if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    color = SemanticColors.ConflictCoral,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.weight(1f))

        // 3x4 Circular Glass Numeric Keypad
        val keypadRows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            keypadRows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { digit ->
                        GlassKeypadCircle(
                            label = digit,
                            onClick = { onDigitTap(digit) }
                        )
                    }
                }
            }
            // Bottom Row: [Fingerprint] [0] [Backspace]
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canUseBiometric, onClick = onBackToBiometric),
                    contentAlignment = Alignment.Center
                ) {
                    if (canUseBiometric) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Use Fingerprint",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                GlassKeypadCircle(
                    label = "0",
                    onClick = { onDigitTap("0") }
                )

                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBackspace),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Bottom Footer Link matching Sheet 1 Phone 3
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onSwitchToPassphrase)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Forgot PIN? ",
                color = colors.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "or  ",
                color = colors.textSecondary,
                fontSize = 12.sp
            )
            Text(
                text = "Unlock with Password",
                color = colors.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun GlassKeypadCircle(
    label: String,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Box(
        modifier = Modifier
            .size(70.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.95f else 0.85f),
                        colors.surface.copy(alpha = if (colors.isLight) 0.85f else 0.72f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        colors.accent.copy(alpha = 0.55f),
                        colors.glassBorder.copy(alpha = 0.25f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
private fun PassphraseUnlockView(
    passphrase: String,
    canUsePin: Boolean,
    canUseBiometric: Boolean,
    statusMessage: String?,
    onPassphraseChange: (String) -> Unit,
    onUnlock: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (canUsePin || canUseBiometric) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textSecondary
                    )
                }
            }
            Image(
                painter = painterResource(id = R.drawable.dlocker_emblem),
                contentDescription = "D Locker Logo",
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.Center),
                contentScale = ContentScale.Fit
            )
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = "Master Passphrase",
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Enter your master vault password to unlock",
            color = colors.textSecondary,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(28.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = onPassphraseChange,
                    label = { Text("Master Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        color = SemanticColors.ConflictCoral,
                        fontSize = 12.sp
                    )
                }

                HeroGradientButton(
                    text = "Unlock Vault",
                    icon = Icons.Rounded.Key,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = passphrase.isNotBlank(),
                    onClick = onUnlock
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        if (canUsePin || canUseBiometric) {
            OutlinedButton(onClick = onBack) {
                Text(
                    text = if (canUsePin) "Back to Vault PIN" else "Back to Biometric Unlock",
                    color = colors.accent,
                    fontSize = 13.sp
                )
            }
        }
    }
}
