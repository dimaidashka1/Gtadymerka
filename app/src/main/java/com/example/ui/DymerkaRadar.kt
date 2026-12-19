package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BlipKind
import com.example.game.DymerkaWorldData
import com.example.game.GameHudState
import com.example.ui.theme.ActionCrimson
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold

@Composable
fun DymerkaRadar(
    hud: GameHudState,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xD9101828))
            .border(2.dp, SunsetGold.copy(alpha = 0.85f), shape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val scale = this.size.width / 150f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            fun mapX(wx: Float): Float = cx + (wx - hud.playerX) * scale
            fun mapY(wz: Float): Float = cy + (wz - hud.playerZ) * scale

            // Roads
            for (r in DymerkaWorldData.roads) {
                if (r.isSidewalk) {
                    drawRect(
                        color = Color(0x55C8C0B0),
                        topLeft = Offset(mapX(r.x - r.halfW), mapY(r.z - r.halfD)),
                        size = Size(r.halfW * 2f * scale, r.halfD * 2f * scale),
                    )
                } else {
                    drawRect(
                        color = Color(0xFF475062),
                        topLeft = Offset(mapX(r.x - r.halfW), mapY(r.z - r.halfD)),
                        size = Size(r.halfW * 2f * scale, r.halfD * 2f * scale),
                    )
                }
            }

            // Lake
            drawRect(
                color = SkyBlue.copy(alpha = 0.72f),
                topLeft = Offset(
                    mapX(DymerkaWorldData.LAKE_X - DymerkaWorldData.LAKE_HALF_W),
                    mapY(DymerkaWorldData.LAKE_Z - DymerkaWorldData.LAKE_HALF_D),
                ),
                size = Size(
                    DymerkaWorldData.LAKE_HALF_W * 2f * scale,
                    DymerkaWorldData.LAKE_HALF_D * 2f * scale,
                ),
            )

            // Railway
            drawLine(
                color = Color(0xFF8A94A6),
                start = Offset(0f, mapY(DymerkaWorldData.RAIL_Z)),
                end = Offset(this.size.width, mapY(DymerkaWorldData.RAIL_Z)),
                strokeWidth = 2f,
            )

            // Buildings
            for (b in DymerkaWorldData.buildings) {
                drawRect(
                    color = Color(0xAA2B364B),
                    topLeft = Offset(mapX(b.x - b.halfW), mapY(b.z - b.halfD)),
                    size = Size(b.halfW * 2f * scale, b.halfD * 2f * scale),
                )
            }

            // Blips
            for (blip in hud.radarBlips) {
                val bx = mapX(blip.x).coerceIn(5f, this.size.width - 5f)
                val by = mapY(blip.z).coerceIn(5f, this.size.height - 5f)
                val col = Color(blip.color)
                when (blip.kind) {
                    BlipKind.COIN -> drawCircle(SunsetGold, radius = 2.6f, center = Offset(bx, by))
                    BlipKind.VEHICLE -> drawCircle(Color.White.copy(alpha = 0.78f), radius = 3f, center = Offset(bx, by))
                    BlipKind.BUDDY -> drawCircle(RadarMint, radius = 4.6f, center = Offset(bx, by))
                    BlipKind.POLICE -> drawCircle(ActionCrimson, radius = 4.4f, center = Offset(bx, by))
                    BlipKind.GAS -> drawCircle(SkyBlue, radius = 4.8f, center = Offset(bx, by))
                    BlipKind.MISSION_START -> drawCircle(SunsetGold, radius = 5.4f, center = Offset(bx, by))
                    BlipKind.MISSION -> {
                        drawCircle(SunsetGold.copy(alpha = 0.45f), radius = 8.5f, center = Offset(bx, by))
                        drawCircle(SunsetGold, radius = 5f, center = Offset(bx, by))
                    }
                }
            }

            // Player directional arrow
            rotate(degrees = 180f - hud.playerYaw, pivot = Offset(cx, cy)) {
                val arrow = Path().apply {
                    moveTo(cx, cy - 8f)
                    lineTo(cx + 6f, cy + 7f)
                    lineTo(cx, cy + 4f)
                    lineTo(cx - 6f, cy + 7f)
                    close()
                }
                drawPath(arrow, color = Color.White)
            }
        }

        // Compass N badge
        Text(
            text = "Пн",
            color = SunsetGold,
            fontSize = 9.sp,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp),
        )
    }
}
