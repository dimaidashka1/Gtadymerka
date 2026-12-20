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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
    // Stage 1: progressive hand-drawn ink paths (border -> letter D -> star -> wings)
    val frameDraw = remember { Animatable(0f) }
    val letterDraw = remember { Animatable(0f) }
    val starDraw = remember { Animatable(0f) }
    val wingsDraw = remember { Animatable(0f) }

    // Stage 2: real logo paint-in reveal & sheen sweep
    val logoFillAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.92f) }
    val sketchAlpha = remember { Animatable(1f) }
    val sheenOffset = remember { Animatable(-0.6f) }

    // Stage 3: typewriter company title below ("dymerka games")
    val titleChars = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }

    val inf = rememberInfiniteTransition(label = "intro_snow")
    val snowPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "snow_phase",
    )
    val glowPulse by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_pulse",
    )

    val brandTitle = "DYMERKA GAMES"

    LaunchedEffect(Unit) {
        onPlayIntroSound()
        // Draw frame stroke smoothly
        frameDraw.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        // Draw bold 'D' and star together slightly staggered
        launch { letterDraw.animateTo(1f, tween(580, easing = FastOutSlowInEasing)) }
        delay(220L)
        launch { starDraw.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        delay(180L)
        launch { wingsDraw.animateTo(1f, tween(460, easing = FastOutSlowInEasing)) }
        delay(340L)

        // Reveal full-color company logo & fade out guide sketch lines
        launch { logoFillAlpha.animateTo(1f, tween(460, easing = FastOutSlowInEasing)) }
        launch { sketchAlpha.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }
        launch {
            logoScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        launch { titleChars.animateTo(brandTitle.length.toFloat(), tween(680, easing = LinearEasing)) }
        launch { sheenOffset.animateTo(1.65f, tween(1050, easing = FastOutSlowInEasing)) }
        delay(450L)
        launch { subtitleAlpha.animateTo(1f, tween(420)) }
        delay(1400L)
        overlayAlpha.animateTo(0f, tween(460, easing = FastOutSlowInEasing))
        onFinished()
    }

    val pathMeasure = remember { PathMeasure() }
    val segmentPath = remember { Path() }
    val framePath = remember { Path() }
    val letterPath = remember { Path() }
    val starPath = remember { Path() }
    val wingLeftPath = remember { Path() }
    val wingRightPath = remember { Path() }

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
        // Warm golden halo + drifting winter snowflakes + subtle shimmer sweep
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.44f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x48FFB800),
                        Color(0x14FFA000),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = (minOf(w, h) * 0.5f) * glowPulse,
                ),
                radius = (minOf(w, h) * 0.5f) * glowPulse,
                center = Offset(cx, cy),
            )
            val sx = w * sheenOffset.value
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x36FFFFFF),
                        Color(0x40FFD65C),
                        Color.Transparent,
                    ),
                    start = Offset(sx - 180f, 0f),
                    end = Offset(sx + 180f, h),
                ),
            )
            // Soft icy-blue winter snowflakes
            for (i in 0 until 30) {
                val seed = i * 1.41f
                val fx = (((i * 73f) % 100f) / 100f + sin(snowPhase * 6.283f + seed) * 0.025f) * w
                val fy = (((i * 41f) / 100f + snowPhase * (0.58f + (i % 4) * 0.14f)) % 1f) * h
                val radius = 2.4f + (i % 3) * 1.6f
                drawCircle(
                    color = Color(0x55AFCDE8),
                    radius = radius,
                    center = Offset(fx, fy),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(0.76f)
                    .height(210.dp),
            ) {
                // Full color actual company logo fading in right after drawing completes
                Image(
                    painter = painterResource(id = R.drawable.company_logo),
                    contentDescription = "Логотип компанії Dymerka Games",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = logoFillAlpha.value
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                        },
                )

                // Hand-drawn vector sketch overlay animating stroke-by-stroke with a glowing pen tip
                if (sketchAlpha.value > 0.01f) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = sketchAlpha.value },
                    ) {
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val boxSize = minOf(size.width * 0.54f, size.height * 0.86f)
                        val left = cx - boxSize * 0.5f
                        val top = cy - boxSize * 0.5f
                        val cr = boxSize * 0.2f

                        // 1. Rounded square border path
                        framePath.reset()
                        framePath.addRoundRect(
                            RoundRect(
                                rect = Rect(left, top, left + boxSize, top + boxSize),
                                cornerRadius = CornerRadius(cr, cr),
                            ),
                        )

                        // 2. Stylized slanted bold 'D' path
                        letterPath.reset()
                        letterPath.moveTo(cx - boxSize * 0.14f, cy - boxSize * 0.27f)
                        letterPath.lineTo(cx + boxSize * 0.05f, cy - boxSize * 0.27f)
                        letterPath.cubicTo(
                            cx + boxSize * 0.26f, cy - boxSize * 0.27f,
                            cx + boxSize * 0.24f, cy + boxSize * 0.20f,
                            cx - boxSize * 0.04f, cy + boxSize * 0.22f,
                        )
                        letterPath.lineTo(cx - boxSize * 0.22f, cy + boxSize * 0.22f)
                        letterPath.close()

                        // 3. 5-pointed star path at bottom-right of D
                        starPath.reset()
                        val sx = cx + boxSize * 0.20f
                        val sy = cy + boxSize * 0.22f
                        val outerR = boxSize * 0.19f
                        val innerR = boxSize * 0.08f
                        for (i in 0 until 10) {
                            val angle = -Math.PI / 2.0 + i * Math.PI / 5.0
                            val rad = if (i % 2 == 0) outerR else innerR
                            val px = sx + (cos(angle) * rad).toFloat()
                            val py = sy + (sin(angle) * rad).toFloat()
                            if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                        }
                        starPath.close()

                        // 4. Left & right speed-wing flourishes
                        wingLeftPath.reset()
                        wingLeftPath.moveTo(left - boxSize * 0.08f, cy)
                        wingLeftPath.lineTo(left - boxSize * 0.42f, cy)
                        wingLeftPath.moveTo(left - boxSize * 0.12f, cy - boxSize * 0.08f)
                        wingLeftPath.lineTo(left - boxSize * 0.34f, cy - boxSize * 0.08f)
                        wingLeftPath.moveTo(left - boxSize * 0.12f, cy + boxSize * 0.08f)
                        wingLeftPath.lineTo(left - boxSize * 0.34f, cy + boxSize * 0.08f)

                        wingRightPath.reset()
                        wingRightPath.moveTo(left + boxSize + boxSize * 0.08f, cy)
                        wingRightPath.lineTo(left + boxSize + boxSize * 0.42f, cy)
                        wingRightPath.moveTo(left + boxSize + boxSize * 0.12f, cy - boxSize * 0.08f)
                        wingRightPath.lineTo(left + boxSize + boxSize * 0.34f, cy - boxSize * 0.08f)
                        wingRightPath.moveTo(left + boxSize + boxSize * 0.12f, cy + boxSize * 0.08f)
                        wingRightPath.lineTo(left + boxSize + boxSize * 0.34f, cy + boxSize * 0.08f)

                        var penTip: Offset? = null
                        val ink = Color(0xFF141820)
                        val gold = Color(0xFFFFA800)

                        fun drawProgress(path: Path, progress: Float, color: Color, width: Float) {
                            if (progress <= 0.001f) return
                            pathMeasure.setPath(path, false)
                            val len = pathMeasure.length
                            if (len <= 0f) return
                            segmentPath.reset()
                            pathMeasure.getSegment(0f, len * progress.coerceIn(0f, 1f), segmentPath, true)
                            drawPath(
                                path = segmentPath,
                                color = color,
                                style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                            if (progress < 0.99f) {
                                penTip = pathMeasure.getPosition(len * progress)
                            }
                        }

                        // Golden glow fill preview inside frame as it draws
                        if (frameDraw.value > 0.35f) {
                            val fillAlpha = ((frameDraw.value - 0.35f) / 0.65f).coerceIn(0f, 1f) * 0.32f
                            drawRoundRect(
                                color = Color(0xFFFFB800).copy(alpha = fillAlpha),
                                topLeft = Offset(left, top),
                                size = androidx.compose.ui.geometry.Size(boxSize, boxSize),
                                cornerRadius = CornerRadius(cr, cr),
                            )
                        }

                        drawProgress(framePath, frameDraw.value, ink, 11f)
                        drawProgress(letterPath, letterDraw.value, ink, 12f)
                        drawProgress(starPath, starDraw.value, gold, 8f)
                        drawProgress(wingLeftPath, wingsDraw.value, ink, 6f)
                        drawProgress(wingRightPath, wingsDraw.value, ink, 6f)

                        // Glowing pen/stylus spark following the currently drawn stroke
                        penTip?.let { tip ->
                            drawCircle(
                                color = Color(0x55FFB800),
                                radius = 24f,
                                center = tip,
                            )
                            drawCircle(
                                color = Color(0xFFFFD84A),
                                radius = 9f,
                                center = tip,
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 4f,
                                center = tip,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            val shownLen = titleChars.value.toInt().coerceIn(0, brandTitle.length)
            val typed = brandTitle.substring(0, shownLen)
            Text(
                text = if (shownLen > 0 && shownLen < brandTitle.length) "$typed|" else typed,
                color = Color(0xFF141820),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.5.sp,
            )
            Text(
                text = "ЗИМОВЕ ВИДАННЯ • ВЕЛИКА ДИМЕРКА",
                color = Color(0xFFCC7A00),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .graphicsLayer { alpha = subtitleAlpha.value },
            )
        }

        Text(
            text = "Торкніться екрана, щоб пропустити",
            color = Color(0x88424A58),
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
                .graphicsLayer { alpha = subtitleAlpha.value },
        )
    }
}
