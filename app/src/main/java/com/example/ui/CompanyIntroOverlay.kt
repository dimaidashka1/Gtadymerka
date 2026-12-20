package com.example.ui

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CompanyIntroOverlay(
    onPlayIntroSound: () -> Unit,
    onFinished: () -> Unit,
) {
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.56f) }
    val logoTilt = remember { Animatable(-8f) }
    val overlayAlpha = remember { Animatable(1f) }
    val captionAlpha = remember { Animatable(0f) }
    val sheenOffset = remember { Animatable(-0.6f) }

    val inf = rememberInfiniteTransition(label = "intro_snow")
    val snowPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "snow_phase",
    )
    val glowPulse by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_pulse",
    )

    LaunchedEffect(Unit) {
        onPlayIntroSound()
        launch { logoAlpha.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        launch {
            logoScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        launch { logoTilt.animateTo(0f, tween(680, easing = FastOutSlowInEasing)) }
        delay(360L)
        launch { captionAlpha.animateTo(1f, tween(520)) }
        launch { sheenOffset.animateTo(1.6f, tween(1100, easing = FastOutSlowInEasing)) }
        delay(1900L)
        overlayAlpha.animateTo(0f, tween(450, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(Color.White)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onFinished,
            )
            .testTag("company_intro_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        // Warm golden radial studio halo + subtle drifting winter snowflakes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.46f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x55FFB800),
                        Color(0x18FFA000),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = (minOf(w, h) * 0.52f) * glowPulse,
                ),
                radius = (minOf(w, h) * 0.52f) * glowPulse,
                center = Offset(cx, cy),
            )
            // Soft diagonal shimmer sweep across the logo
            val sx = w * sheenOffset.value
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x38FFFFFF),
                        Color(0x45FFD966),
                        Color.Transparent,
                    ),
                    start = Offset(sx - 180f, 0f),
                    end = Offset(sx + 180f, h),
                ),
            )
            // Gentle icy-blue falling snowflakes for winter atmosphere
            for (i in 0 until 32) {
                val seed = i * 1.37f
                val fx = (((i * 73f) % 100f) / 100f + sin(snowPhase * 6.283f + seed) * 0.025f) * w
                val fy = (((i * 41f) / 100f + snowPhase * (0.65f + (i % 4) * 0.14f)) % 1f) * h
                val radius = 2.6f + (i % 3) * 1.8f
                drawCircle(
                    color = Color(0x66B8D4EE),
                    radius = radius,
                    center = Offset(fx, fy),
                )
            }
            // Subtle orbiting golden star dots around center
            for (s in 0 until 6) {
                val ang = snowPhase * 6.283f + s * 1.047f
                val rx = minOf(w, h) * 0.36f
                val ry = minOf(w, h) * 0.24f
                drawCircle(
                    color = Color(0x66FF9E00),
                    radius = 4f,
                    center = Offset(cx + cos(ang) * rx, cy + sin(ang) * ry),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.company_logo),
                contentDescription = "Логотип студії Димерка",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(0.76f)
                    .graphicsLayer {
                        alpha = logoAlpha.value
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        rotationZ = logoTilt.value
                    },
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "DYMERKA GAMES",
                color = Color(0xFF141820),
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                modifier = Modifier.graphicsLayer { alpha = captionAlpha.value },
            )
            Text(
                text = "ЗИМОВЕ ВИДАННЯ • ВЕЛИКА ДИМЕРКА",
                color = Color(0xFFCC7A00),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .graphicsLayer { alpha = captionAlpha.value },
            )
        }

        Text(
            text = "Торкніться екрана, щоб пропустити",
            color = Color(0x88424A58),
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
                .graphicsLayer { alpha = captionAlpha.value },
        )
    }
}
