package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.drawscope.Stroke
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
    onClick: (() -> Unit)? = null,
) {
    val borderColor = if (hud.wantedStars > 0) ActionCrimson.copy(alpha = 0.92f) else SunsetGold.copy(alpha = 0.85f)
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xD9101828))
            .border(2.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            if (this.size.width <= 12f || this.size.height <= 12f) return@Canvas
            val scale = this.size.width / 230f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            fun mapX(wx: Float): Float = cx + (wx - hud.playerX) * scale
            fun mapY(wz: Float): Float = cy + (wz - hud.playerZ) * scale

            // Subtle tactical radar ring & crosshairs
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = this.size.width * 0.34f,
                center = Offset(cx, cy),
                style = Stroke(width = 1f),
            )
            drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, cy), Offset(this.size.width, cy), strokeWidth = 1f)
            drawLine(Color.White.copy(alpha = 0.06f), Offset(cx, 0f), Offset(cx, this.size.height), strokeWidth = 1f)

            // Wheat fields tint on radar
            for (wf in DymerkaWorldData.wheatFields) {
                val tx = mapX(wf.x - wf.halfW)
                val ty = mapY(wf.z - wf.halfD)
                if (tx > this.size.width || ty > this.size.height || tx + wf.halfW * 2f * scale < 0f || ty + wf.halfD * 2f * scale < 0f) continue
                drawRect(
                    color = Color(0x44C89E28),
                    topLeft = Offset(tx, ty),
                    size = Size(wf.halfW * 2f * scale, wf.halfD * 2f * scale),
                )
            }

            // Roads
            for (r in DymerkaWorldData.roads) {
                val tx = mapX(r.x - r.halfW)
                val ty = mapY(r.z - r.halfD)
                val rw = r.halfW * 2f * scale
                val rh = r.halfD * 2f * scale
                if (tx > this.size.width || ty > this.size.height || tx + rw < 0f || ty + rh < 0f) continue
                if (r.isSidewalk) {
                    drawRect(
                        color = Color(0x44C8C0B0),
                        topLeft = Offset(tx, ty),
                        size = Size(rw, rh),
                    )
                } else {
                    drawRect(
                        color = Color(0xFF4C556A),
                        topLeft = Offset(tx, ty),
                        size = Size(rw, rh),
                    )
                }
            }

            // Railway
            drawLine(
                color = Color(0xFF8A94A6),
                start = Offset(0f, mapY(DymerkaWorldData.RAIL_Z)),
                end = Offset(this.size.width, mapY(DymerkaWorldData.RAIL_Z)),
                strokeWidth = 2f,
            )

            // Buildings (culled to radar rect for performance)
            for (b in DymerkaWorldData.buildings) {
                val bx = mapX(b.x - b.halfW)
                val by = mapY(b.z - b.halfD)
                val bw = b.halfW * 2f * scale
                val bh = b.halfD * 2f * scale
                if (bx > this.size.width || by > this.size.height || bx + bw < 0f || by + bh < 0f) continue
                drawRect(
                    color = Color(0xAA2B364B),
                    topLeft = Offset(bx, by),
                    size = Size(bw, bh),
                )
            }

            // Blips
            for (blip in hud.radarBlips) {
                val bx = mapX(blip.x).coerceIn(5f, this.size.width - 5f)
                val by = mapY(blip.z).coerceIn(5f, this.size.height - 5f)
                when (blip.kind) {
                    BlipKind.NPC -> drawCircle(Color(0xFFB8C6DE), radius = 2.0f, center = Offset(bx, by))
                    BlipKind.COIN -> drawCircle(SunsetGold, radius = 2.5f, center = Offset(bx, by))
                    BlipKind.VEHICLE -> drawCircle(Color.White.copy(alpha = 0.78f), radius = 2.8f, center = Offset(bx, by))
                    BlipKind.BUDDY -> drawCircle(Color(blip.color), radius = 4.2f, center = Offset(bx, by))
                    BlipKind.POLICE -> drawCircle(ActionCrimson, radius = 4.4f, center = Offset(bx, by))
                    BlipKind.GAS -> drawCircle(SkyBlue, radius = 4.4f, center = Offset(bx, by))
                    BlipKind.HEALTH -> drawCircle(RadarMint, radius = 3.8f, center = Offset(bx, by))
                    BlipKind.ARMOR -> drawCircle(SkyBlue, radius = 3.8f, center = Offset(bx, by))
                    BlipKind.BANK -> drawCircle(SunsetGold, radius = 5.4f, center = Offset(bx, by))
                    BlipKind.POLICE_STATION -> drawCircle(Color(0xFF3A8BFF), radius = 5.0f, center = Offset(bx, by))
                    BlipKind.HOSPITAL -> drawCircle(ActionCrimson, radius = 5.0f, center = Offset(bx, by))
                    BlipKind.HOME -> {
                        drawCircle(RadarMint, radius = 5.4f, center = Offset(bx, by))
                        drawCircle(Color(0xFF0C1422), radius = 2.4f, center = Offset(bx, by))
                    }
                    BlipKind.SAVE -> drawRect(Color(0xFF34E0FF), topLeft = Offset(bx - 4f, by - 4f), size = Size(8f, 8f))
                    BlipKind.TRAIN -> drawRect(Color(0xFFB4E4FF), topLeft = Offset(bx - 5f, by - 2.5f), size = Size(10f, 5f))
                    BlipKind.SHOP -> drawCircle(Color(blip.color), radius = 4.2f, center = Offset(bx, by))
                    BlipKind.MILITARY_BASE -> {
                        drawCircle(Color(0xFF7EC84E), radius = 6.2f, center = Offset(bx, by))
                        drawCircle(Color(0xFF142410), radius = 2.6f, center = Offset(bx, by))
                    }
                    BlipKind.CAT -> drawCircle(Color(0xFFFFB448), radius = 3.2f, center = Offset(bx, by))
                    BlipKind.BRIBE_STAR -> {
                        drawCircle(SunsetGold, radius = 5.4f, center = Offset(bx, by))
                        drawCircle(SkyBlue, radius = 2.4f, center = Offset(bx, by))
                    }
                    BlipKind.GIFT -> {
                        drawRect(Color(0xFF34E8A2), topLeft = Offset(bx - 4.2f, by - 4.2f), size = Size(8.4f, 8.4f))
                        drawCircle(SunsetGold, radius = 2.0f, center = Offset(bx, by))
                    }
                    BlipKind.AIRDROP -> {
                        drawCircle(SunsetGold.copy(alpha = 0.36f), radius = 9.0f, center = Offset(bx, by))
                        drawCircle(SunsetGold, radius = 5.4f, center = Offset(bx, by))
                        drawCircle(Color(0xFF2ED573), radius = 2.5f, center = Offset(bx, by))
                    }
                    BlipKind.BANDIT -> {
                        drawCircle(ActionCrimson.copy(alpha = 0.42f), radius = 9.4f, center = Offset(bx, by))
                        drawCircle(ActionCrimson, radius = 5.6f, center = Offset(bx, by))
                        drawCircle(SunsetGold, radius = 2.4f, center = Offset(bx, by))
                    }
                    BlipKind.MISSION_START -> drawCircle(SunsetGold, radius = 5.0f, center = Offset(bx, by))
                    BlipKind.MISSION -> {
                        drawCircle(SunsetGold.copy(alpha = 0.45f), radius = 8.0f, center = Offset(bx, by))
                        drawCircle(SunsetGold, radius = 4.6f, center = Offset(bx, by))
                    }
                }
            }

            // Player directional arrow rotated by actual camera forward direction
            rotate(degrees = 180f - hud.camYaw, pivot = Offset(cx, cy)) {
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
        // Map scale badge
        Text(
            text = DymerkaWorldData.AREA_LABEL,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 8.sp,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 5.dp, bottom = 2.dp),
        )
    }
}
