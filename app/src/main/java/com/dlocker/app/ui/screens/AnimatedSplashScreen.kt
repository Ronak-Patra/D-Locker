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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
 * Animated cinematic splash screen matching D Locker's signature obsidian cyber-vault aesthetic:
 * swirling cyan orbital light ribbons, glowing emblem, wordmark with neon light beam,
 * frosted "Private Document Vault" capsule, and subtle bottom security footer.
 */
@Composable
fun AnimatedSplashScreen(
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkOffsetY = remember { Animatable(22f) }
    val beamProgress = remember { Animatable(0f) }
    val taglineAlpha = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_orbit")
    val outerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit"
    )
    val innerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_orbit"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        delay(240)
        launch { wordmarkAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
        launch { wordmarkOffsetY.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }
        delay(200)
        launch { beamProgress.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        delay(180)
        taglineAlpha.animateTo(1f, tween(360))
        delay(720)
        exitAlpha.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        onFinished()
    }

    val neonCyan = Color(0xFF38E8FF)
    val electricBlue = Color(0xFF2575FC)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF04080F), Color(0xFF071322), Color(0xFF03070D))
                )
            )
            .alpha(exitAlpha.value)
    ) {
        // Swirling full-bleed luminous orbital light ribbons + radial emblem aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.43f)
            val auraRadius = size.minDimension * 0.56f * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        neonCyan.copy(alpha = 0.22f * logoAlpha.value),
                        electricBlue.copy(alpha = 0.14f * logoAlpha.value),
                        Color.Transparent
                    ),
                    center = center,
                    radius = auraRadius
                ),
                radius = auraRadius,
                center = center
            )

            // Large sweeping elliptical orbital arcs echoing the splash mockup
            val bigOvalW = size.width * 1.48f
            val bigOvalH = size.width * 1.25f
            val bigTopLeft = Offset(center.x - bigOvalW / 2f, center.y - bigOvalH / 2f + 40f)
            rotate(degrees = -22f + (outerOrbitAngle * 0.12f), pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            neonCyan.copy(alpha = 0.65f * logoAlpha.value),
                            Color.White.copy(alpha = 0.45f * logoAlpha.value),
                            electricBlue.copy(alpha = 0.4f * logoAlpha.value),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 195f,
                    sweepAngle = 155f,
                    useCenter = false,
                    topLeft = bigTopLeft,
                    size = Size(bigOvalW, bigOvalH),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            neonCyan.copy(alpha = 0.55f * logoAlpha.value),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 25f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = bigTopLeft,
                    size = Size(bigOvalW, bigOvalH),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Secondary subtle counter-tilted cyan ribbon
            val midW = size.width * 1.18f
            val midH = size.width * 1.02f
            val midTopLeft = Offset(center.x - midW / 2f, center.y - midH / 2f + 20f)
            rotate(degrees = 18f - (innerOrbitAngle * 0.1f), pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            electricBlue.copy(alpha = 0.45f * logoAlpha.value),
                            neonCyan.copy(alpha = 0.35f * logoAlpha.value),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 140f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = midTopLeft,
                    size = Size(midW, midH),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Main Center Brand Lockup
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.dlocker_emblem),
                contentDescription = "D Locker Logo",
                modifier = Modifier
                    .size(164.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    },
                contentScale = ContentScale.Fit
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFD8F7FF))),
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append("D Locker")
                    }
                },
                fontSize = 38.sp,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkAlpha.value
                    translationY = wordmarkOffsetY.value
                }
            )

            Spacer(Modifier.height(6.dp))

            // Signature Neon-Cyan Horizontal Light Beam
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f * beamProgress.value.coerceAtLeast(0.01f))
                    .height(2.5.dp)
                    .alpha(beamProgress.value)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                neonCyan.copy(alpha = 0.9f),
                                Color.White,
                                neonCyan.copy(alpha = 0.9f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Spacer(Modifier.height(12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(taglineAlpha.value)
            ) {
                Text(
                    text = "Your Personal Document Vault",
                    color = Color(0xFFB6C6DC),
                    fontSize = 15.sp,
                    letterSpacing = 0.4.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0x9912243B), Color(0xCC18324F), Color(0x9912243B))
                            )
                        )
                        .border(1.dp, neonCyan.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 22.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "Private Document Vault",
                        color = Color(0xFFEAF6FF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Bottom Discreet Security Pillars Footer
        Text(
            text = "SECURE  •  PRIVATE  •  OFFLINE",
            color = Color(0xFF7B90AC),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
                .alpha(taglineAlpha.value)
        )
    }
}
