package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private val loadingTipsUk = listOf(
    "Засипаємо вулиці Великої Димерки свіжим снігом...",
    "Аслбек уже крутить гарячу шаурму на грилі...",
    "Заливаємо лід на новій новорічній ковзанці...",
    "Заводимо електричку Укрзалізниці та перевіряємо проводи...",
    "Вмикаємо новорічні гірлянди та ярмарок у центрі...",
)

@Composable
fun LoadingScreenOverlay(
    playerNickname: String,
    heroName: String,
    onLoaded: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }
    val inf = rememberInfiniteTransition(label = "loading_anim")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "flake_spin",
    )
    val snowPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "loading_snow",
    )

    LaunchedEffect(Unit) {
        progress.animateTo(0.45f, tween(520, easing = FastOutSlowInEasing))
        progress.animateTo(0.82f, tween(560, easing = FastOutSlowInEasing))
        progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        delay(180L)
        overlayAlpha.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
        onLoaded()
    }

    val pct = (progress.value * 100f).toInt().coerceIn(0, 100)
    val tipIndex = ((progress.value * loadingTipsUk.size).toInt()).coerceIn(0, loadingTipsUk.lastIndex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0A1428),
                        Color(0xFF132646),
                        Color(0xFF1C355A),
                    ),
                ),
            )
            .testTag("loading_screen_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        // Gentle winter snowfall particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 0 until 38) {
                val fx = (((i * 67f) % 100f) / 100f + sin(snowPhase * 6.283f + i * 0.9f) * 0.028f) * w
                val fy = (((i * 31f) / 100f + snowPhase * (0.55f + (i % 4) * 0.16f)) % 1f) * h
                val r = 2.0f + (i % 3) * 1.4f
                drawCircle(
                    color = Color.White.copy(alpha = 0.25f + (i % 3) * 0.12f),
                    radius = r,
                    center = Offset(fx, fy),
                )
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Rotating crystalline snowflake emblem
            Canvas(
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer { rotationZ = spin },
            ) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val arm = size.minDimension * 0.42f
                for (i in 0 until 6) {
                    val ang = i * (Math.PI / 3.0)
                    val ex = cx + (cos(ang) * arm).toFloat()
                    val ey = cy + (sin(ang) * arm).toFloat()
                    drawLine(
                        color = Color(0xFFBDE6FF),
                        start = Offset(cx, cy),
                        end = Offset(ex, ey),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round,
                    )
                    val bx = cx + (cos(ang) * arm * 0.62f).toFloat()
                    val by = cy + (sin(ang) * arm * 0.62f).toFloat()
                    for (side in listOf(-0.62, 0.62)) {
                        val sa = ang + side
                        drawLine(
                            color = Color(0xFFFFD86A),
                            start = Offset(bx, by),
                            end = Offset(bx + (cos(sa) * arm * 0.28f).toFloat(), by + (sin(sa) * arm * 0.28f).toFloat()),
                            strokeWidth = 3.5f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                drawCircle(color = Color.White, radius = 6f, center = Offset(cx, cy))
            }

            Text(
                text = "ВЕЛИКА ДИМЕРКА • ЗИМА",
                color = Color(0xFFFFCA38),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.5.sp,
            )
            Text(
                text = "Вхід як $playerNickname  •  Герой: $heroName",
                color = Color(0xFFD2ECFF),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Frosted progress bar with glowing gradient fill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x66060D1A))
                    .border(1.dp, Color(0x668ED4FF), RoundedCornerShape(999.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.value.coerceIn(0.02f, 1f))
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF42B6FF), Color(0xFF9EE8FF), Color(0xFFFFCA38)),
                            ),
                        ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = loadingTipsUk[tipIndex],
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$pct%",
                    color = Color(0xFFFFCA38),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            text = "DYMERKA GAMES",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
        )
    }
}
