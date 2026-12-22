package com.dlocker.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlocker.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animated cinematic splash screen for D Locker.
 *
 * Designed on a pure obsidian `#000000` -> deep midnight `#050A14` canvas matching the
 * Android 12+ system splash window so there is zero color-contrast flash and maximum
 * visibility for the glowing neon-cyan D Locker emblem.
 */
@Composable
fun AnimatedSplashScreen(
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.68f) }
    val logoAlpha = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkOffsetY = remember { Animatable(26f) }
    val beamProgress = remember { Animatable(0f) }
    val taglineAlpha = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_orbit")
    val outerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit"
    )
    val innerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_orbit"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    LaunchedEffect(Unit) {
        // Stage 1: Emblem spring pop-in
        launch {
            logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }

        // Stage 2: Wordmark glides in
        delay(260)
        launch { wordmarkAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        launch { wordmarkOffsetY.animateTo(0f, tween(450, easing = FastOutSlowInEasing)) }

        // Stage 3: Signature neon-cyan horizontal light beam expands outward
        delay(220)
        launch { beamProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }

        // Stage 4: Tagline & security pill appear
        delay(220)
        taglineAlpha.animateTo(1f, tween(380))

        // Hold briefly so user sees the full brand lockup cleanly, then smooth fade out
        delay(780)
        exitAlpha.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        onFinished()
    }

    val neonCyan = Color(0xFF00E5FF)
    val electricBlue = Color(0xFF1D4ED8)
    val vaultViolet = Color(0xFFA855F7)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF000000), Color(0xFF050B16), Color(0xFF000000))
                )
            )
            .alpha(exitAlpha.value),
        contentAlignment = Alignment.Center
    ) {
        // Ambient pulsing aura behind the emblem
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.43f)
            val baseRadius = size.minDimension * 0.44f * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        neonCyan.copy(alpha = 0.24f * logoAlpha.value),
                        electricBlue.copy(alpha = 0.14f * logoAlpha.value),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = center
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated Orbital Rings + Crisp Official D Locker Emblem
            Box(
                modifier = Modifier.size(216.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(logoAlpha.value)
                ) {
                    val ringPad = 14.dp.toPx()
                    val outerSize = Size(size.width - ringPad * 2, size.height - ringPad * 2)
                    val outerTopLeft = Offset(ringPad, ringPad)

                    // Subtle static outer halo track
                    drawArc(
                        color = neonCyan.copy(alpha = 0.14f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerSize,
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    // Sweeping neon-cyan primary orbital arc
                    rotate(outerOrbitAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    neonCyan.copy(alpha = 0.9f),
                                    electricBlue.copy(alpha = 0.7f),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 0f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Counter-rotating inner violet/blue accent arc
                    val innerPad = 26.dp.toPx()
                    val innerSize = Size(size.width - innerPad * 2, size.height - innerPad * 2)
                    val innerTopLeft = Offset(innerPad, innerPad)
                    rotate(innerOrbitAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    vaultViolet.copy(alpha = 0.75f),
                                    neonCyan.copy(alpha = 0.65f),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 180f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = innerTopLeft,
                            size = innerSize,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Official Glowing D Locker Emblem on pure dark backdrop (100% vivid & crisp)
                Image(
                    painter = painterResource(id = R.drawable.dlocker_emblem),
                    contentDescription = "D Locker Logo",
                    modifier = Modifier
                        .size(146.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        },
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(Modifier.height(14.dp))

            // Wordmark: Glowing Cyan "D" + Crisp Pure White "Locker"
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            brush = Brush.verticalGradient(listOf(Color(0xFF38F9FF), Color(0xFF0095FF))),
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append("D ")
                    }
                    withStyle(
                        SpanStyle(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append("Locker")
                    }
                },
                fontSize = 36.sp,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkAlpha.value
                    translationY = wordmarkOffsetY.value
                }
            )

            Spacer(Modifier.height(10.dp))

            // Signature Expanding Horizontal Neon-Cyan Light Beam
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.68f * beamProgress.value.coerceAtLeast(0.01f))
                    .height(2.5.dp)
                    .alpha(beamProgress.value)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                neonCyan.copy(alpha = 0.85f),
                                Color.White,
                                neonCyan.copy(alpha = 0.85f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Spacer(Modifier.height(14.dp))

            // Tagline + Zero-Knowledge Security Badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(taglineAlpha.value)
            ) {
                Text(
                    text = "Your Personal Document Vault",
                    color = Color(0xFFCBD5E1),
                    fontSize = 14.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF0F172A).copy(alpha = 0.85f))
                        .border(1.dp, neonCyan.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = neonCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AES-256-GCM • .dloc Encrypted",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
