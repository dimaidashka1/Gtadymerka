package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BlipKind
import com.example.game.DymerkaWorldData
import com.example.game.GameHudState
import com.example.ui.theme.ActionCrimson
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.DeepNight
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextMuted

@Composable
fun FullMapOverlay(
    hud: GameHudState,
    onClose: () -> Unit,
    onSaveGame: () -> Unit,
    onLoadGame: () -> Unit,
    onTeleportTo: (Float, Float, String) -> Unit,
) {
    var worldZoomOut by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE80A101E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Surface(
            color = AsphaltDark,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, SunsetGold.copy(alpha = 0.85f)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Map, contentDescription = null, tint = SunsetGold, modifier = Modifier.size(22.dp))
                        Column {
                            Text(
                                text = "КАРТА • ВЕЛИКА ДИМЕРКА (${DymerkaWorldData.AREA_LABEL})",
                                color = SunsetGold,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = hud.districtLabel,
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { worldZoomOut = !worldZoomOut },
                            border = BorderStroke(1.5.dp, SkyBlue),
                            modifier = Modifier.height(48.dp).testTag("map_zoom_toggle"),
                        ) {
                            Icon(
                                imageVector = if (worldZoomOut) Icons.Filled.ZoomIn else Icons.Filled.ZoomOut,
                                contentDescription = null,
                                tint = SkyBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (worldZoomOut) "МІСТО" else "30×30 КМ",
                                color = SkyBlue,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E2940))
                                .testTag("close_map_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Закрити карту", tint = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Main Content: Map Canvas (Left) + Legend & Save/Teleport Panel (Right)
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Interactive map canvas
                    Box(
                        modifier = Modifier
                            .weight(1.35f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF102022))
                            .border(1.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp)),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                            if (size.width <= 20f || size.height <= 20f) return@Canvas
                            val halfRange = if (worldZoomOut) DymerkaWorldData.WORLD_HALF else 210f
                            val centerWorldX = if (worldZoomOut) 0f else hud.playerX
                            val centerWorldZ = if (worldZoomOut) 0f else hud.playerZ
                            val scale = minOf(size.width, size.height) / (halfRange * 2f)
                            val cx = size.width / 2f
                            val cy = size.height / 2f

                            fun mx(wx: Float): Float = cx + (wx - centerWorldX) * scale
                            fun my(wz: Float): Float = cy + (wz - centerWorldZ) * scale

                            // Background grid
                            val gridStep = if (worldZoomOut) 5000f else 50f
                            var g = -halfRange
                            while (g <= halfRange) {
                                val gx = mx(if (worldZoomOut) g else centerWorldX + g)
                                val gy = my(if (worldZoomOut) g else centerWorldZ + g)
                                drawLine(Color(0x18FFFFFF), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                                drawLine(Color(0x18FFFFFF), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                                g += gridStep
                            }

                            // Wheat fields
                            for (wf in DymerkaWorldData.wheatFields) {
                                val tx = mx(wf.x - wf.halfW)
                                val ty = my(wf.z - wf.halfD)
                                val rw = (wf.halfW * 2f * scale).coerceAtLeast(2f)
                                val rh = (wf.halfD * 2f * scale).coerceAtLeast(2f)
                                if (tx > size.width || ty > size.height || tx + rw < 0f || ty + rh < 0f) continue
                                drawRect(Color(0x55C89E28), Offset(tx, ty), Size(rw, rh))
                            }

                            // Roads
                            for (r in DymerkaWorldData.roads) {
                                val tx = mx(r.x - r.halfW)
                                val ty = my(r.z - r.halfD)
                                val rw = (r.halfW * 2f * scale).coerceAtLeast(if (worldZoomOut) 2f else 1.5f)
                                val rh = (r.halfD * 2f * scale).coerceAtLeast(if (worldZoomOut) 2f else 1.5f)
                                if (tx > size.width || ty > size.height || tx + rw < 0f || ty + rh < 0f) continue
                                val col = if (r.isSidewalk) Color(0x66C8C0B0) else Color(0xFF56627A)
                                drawRect(col, Offset(tx, ty), Size(rw, rh))
                            }

                            // Lake
                            val lx = mx(DymerkaWorldData.LAKE_X - DymerkaWorldData.LAKE_HALF_W)
                            val ly = my(DymerkaWorldData.LAKE_Z - DymerkaWorldData.LAKE_HALF_D)
                            val lw = (DymerkaWorldData.LAKE_HALF_W * 2f * scale).coerceAtLeast(4f)
                            val lh = (DymerkaWorldData.LAKE_HALF_D * 2f * scale).coerceAtLeast(4f)
                            drawRect(SkyBlue.copy(alpha = 0.8f), Offset(lx, ly), Size(lw, lh))

                            // Railway
                            val ry = my(DymerkaWorldData.RAIL_Z)
                            if (ry in 0f..size.height) {
                                drawLine(Color(0xFFB4C0D4), Offset(0f, ry), Offset(size.width, ry), strokeWidth = 2.5f)
                            }

                            // Buildings (when zoomed in)
                            if (!worldZoomOut) {
                                for (b in DymerkaWorldData.buildings) {
                                    val bx = mx(b.x - b.halfW)
                                    val by = my(b.z - b.halfD)
                                    val bw = (b.halfW * 2f * scale).coerceAtLeast(2f)
                                    val bh = (b.halfD * 2f * scale).coerceAtLeast(2f)
                                    if (bx > size.width || by > size.height || bx + bw < 0f || by + bh < 0f) continue
                                    drawRect(Color(0xBB2C3950), Offset(bx, by), Size(bw, bh))
                                }
                            } else {
                                // 30×30 km border frame
                                val x0 = mx(-DymerkaWorldData.WORLD_HALF)
                                val y0 = my(-DymerkaWorldData.WORLD_HALF)
                                val wFull = DymerkaWorldData.WORLD_HALF * 2f * scale
                                drawRect(
                                    color = SunsetGold.copy(alpha = 0.7f),
                                    topLeft = Offset(x0, y0),
                                    size = Size(wFull, wFull),
                                    style = Stroke(width = 3f),
                                )
                            }

                            // Blips & Key Landmarks
                            for (blip in hud.radarBlips) {
                                val bx = mx(blip.x)
                                val by = my(blip.z)
                                if (bx !in 4f..(size.width - 4f) || by !in 4f..(size.height - 4f)) continue
                                when (blip.kind) {
                                    BlipKind.HOME -> {
                                        drawCircle(RadarMint, radius = 9.5f, center = Offset(bx, by))
                                        drawCircle(DeepNight, radius = 5.0f, center = Offset(bx, by))
                                    }
                                    BlipKind.SAVE -> {
                                        drawRect(Color(0xFF34E0FF), Offset(bx - 6.5f, by - 6.5f), Size(13f, 13f))
                                    }
                                    BlipKind.POLICE_STATION -> {
                                        drawCircle(Color(0xFF3A8BFF), radius = 9.5f, center = Offset(bx, by))
                                        drawCircle(Color.White, radius = 3.6f, center = Offset(bx, by))
                                    }
                                    BlipKind.BANK -> {
                                        drawCircle(SunsetGold, radius = 10f, center = Offset(bx, by))
                                        drawCircle(Color(0xFF186034), radius = 5.2f, center = Offset(bx, by))
                                    }
                                    BlipKind.HOSPITAL -> {
                                        drawCircle(ActionCrimson, radius = 8.5f, center = Offset(bx, by))
                                    }
                                    BlipKind.TRAIN -> {
                                        drawRect(Color(0xFFB4E4FF), Offset(bx - 9f, by - 3.5f), Size(18f, 7f))
                                    }
                                    BlipKind.POLICE -> {
                                        drawCircle(ActionCrimson, radius = 5.5f, center = Offset(bx, by))
                                    }
                                    BlipKind.BUDDY -> {
                                        drawCircle(Color(blip.color), radius = 5.5f, center = Offset(bx, by))
                                    }
                                    BlipKind.COIN -> {
                                        if (!worldZoomOut) drawCircle(SunsetGold, radius = 3.5f, center = Offset(bx, by))
                                    }
                                    BlipKind.GAS -> drawCircle(SkyBlue, radius = 5.5f, center = Offset(bx, by))
                                    BlipKind.MISSION -> {
                                        drawCircle(SunsetGold.copy(alpha = 0.4f), radius = 14f, center = Offset(bx, by))
                                        drawCircle(SunsetGold, radius = 7f, center = Offset(bx, by))
                                    }
                                    BlipKind.MISSION_START -> drawCircle(SunsetGold, radius = 5.5f, center = Offset(bx, by))
                                    BlipKind.HEALTH -> if (!worldZoomOut) drawCircle(RadarMint, radius = 4.5f, center = Offset(bx, by))
                                    BlipKind.ARMOR -> if (!worldZoomOut) drawCircle(SkyBlue, radius = 4.5f, center = Offset(bx, by))
                                    BlipKind.VEHICLE -> if (!worldZoomOut) drawCircle(Color.White.copy(alpha = 0.7f), radius = 3.2f, center = Offset(bx, by))
                                    BlipKind.SHOP -> drawCircle(Color(blip.color), radius = if (worldZoomOut) 4.2f else 6.8f, center = Offset(bx, by))
                                    BlipKind.MILITARY_BASE -> {
                                        drawCircle(Color(0xFF7EC84E), radius = 11f, center = Offset(bx, by))
                                        drawCircle(Color(0xFF182A12), radius = 5.2f, center = Offset(bx, by))
                                    }
                                    BlipKind.CAT -> if (!worldZoomOut) drawCircle(Color(0xFFFFB448), radius = 4.2f, center = Offset(bx, by))
                                    BlipKind.BRIBE_STAR -> {
                                        drawCircle(SunsetGold, radius = if (worldZoomOut) 6.5f else 8.0f, center = Offset(bx, by))
                                        drawCircle(SkyBlue, radius = if (worldZoomOut) 3.0f else 3.8f, center = Offset(bx, by))
                                    }
                                    BlipKind.NPC -> {}
                                }
                            }

                            // Player arrow
                            val px = mx(hud.playerX).coerceIn(8f, size.width - 8f)
                            val py = my(hud.playerZ).coerceIn(8f, size.height - 8f)
                            rotate(degrees = 180f - hud.camYaw, pivot = Offset(px, py)) {
                                val arrow = Path().apply {
                                    moveTo(px, py - 11f)
                                    lineTo(px + 8f, py + 9f)
                                    lineTo(px, py + 5f)
                                    lineTo(px - 8f, py + 9f)
                                    close()
                                }
                                drawPath(arrow, color = Color.White)
                                drawPath(arrow, color = DeepNight, style = Stroke(width = 1.6f))
                            }
                        }

                        // Corner compass & scale pill
                        Surface(
                            color = Color(0xCC0C1422),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                        ) {
                            Text(
                                text = if (worldZoomOut) "Огляд: 30×30 км" else "Масштаб: 420 м • Пн ↑",
                                color = SunsetGold,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    // Legend + Save + Quick Travel Panel
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "ПОЗНАЧЕННЯ НА КАРТІ",
                            color = SunsetGold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        LegendRow(Icons.Filled.LocalPolice, Color(0xFF3A8BFF), "Поліція", "Відділок і патрулі")
                        LegendRow(Icons.Filled.AttachMoney, SunsetGold, "Гроші", "БАНК (сейф) і монети")
                        LegendRow(Icons.Filled.Home, RadarMint, "Дім", "База всіх 3 героїв")
                        LegendRow(Icons.Filled.Save, Color(0xFF34E0FF), "Збереження", "Точка запису прогресу")
                        LegendRow(Icons.Filled.LocalHospital, ActionCrimson, "Лікарня", "Аптечки та респавн")
                        LegendRow(Icons.Filled.Train, Color(0xFFB4E4FF), "Електричка і Платформи", "Вхід у вагон, кабіна, рейс у Київ")
                        LegendRow(Icons.Filled.Storefront, SunsetGold, "Магазини і Ліцей", "Sensei, Тир, Копієчка, Аврора")
                        LegendRow(Icons.Filled.Security, Color(0xFF7EC84E), "Військова база", "Танк, вертоліт, літак (північ)")
                        LegendRow(Icons.Filled.Pets, Color(0xFFFFB448), "Коти", "Рідко з'являються у дворах")
                        LegendRow(Icons.Filled.Star, SunsetGold, "Зірки хабара (6)", "Мінус 1 ★ розшуку як у GTA SA")

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "ШВИДКИЙ ПЕРЕХІД",
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickJumpChip("ДІМ", RadarMint, Modifier.weight(1f).testTag("map_tp_home")) {
                                onTeleportTo(DymerkaWorldData.HOME_SPAWN_X, DymerkaWorldData.HOME_SPAWN_Z, "Дім героїв")
                            }
                            QuickJumpChip("БАНК", SunsetGold, Modifier.weight(1f).testTag("map_tp_bank")) {
                                onTeleportTo(DymerkaWorldData.BANK_ROB_X, DymerkaWorldData.BANK_ROB_Z + 4f, "БАНК")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickJumpChip("ПОЛІЦІЯ", Color(0xFF3A8BFF), Modifier.weight(1f).testTag("map_tp_police")) {
                                onTeleportTo(DymerkaWorldData.POLICE_SPAWN_X, DymerkaWorldData.POLICE_SPAWN_Z, "Відділок поліції")
                            }
                            QuickJumpChip("ЛІКАРНЯ", ActionCrimson, Modifier.weight(1f).testTag("map_tp_hospital")) {
                                onTeleportTo(DymerkaWorldData.HOSPITAL_SPAWN_X, DymerkaWorldData.HOSPITAL_SPAWN_Z, "Лікарня")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickJumpChip("SENSEI / ТИР", Color(0xFFFF9F43), Modifier.weight(1f).testTag("map_tp_shops")) {
                                onTeleportTo(-24f, -64f, "Sensei • Зброя")
                            }
                            QuickJumpChip("ЛІЦЕЙ", SkyBlue, Modifier.weight(1f).testTag("map_tp_school")) {
                                onTeleportTo(36f, -13f, "Димерський Ліцей")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickJumpChip("КИЇВ (ВОКЗАЛ)", SunsetGold, Modifier.weight(1f).testTag("map_tp_kyiv")) {
                                onTeleportTo(-12800f, 82f, "Київ • Вокзал")
                            }
                            QuickJumpChip("БРОВАРИ", SkyBlue, Modifier.weight(1f).testTag("map_tp_brovary")) {
                                onTeleportTo(-4800f, 82f, "Бровари")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickJumpChip("БОРИСПІЛЬ", RadarMint, Modifier.weight(1f).testTag("map_tp_boryspil")) {
                                onTeleportTo(6400f, 82f, "Бориспіль")
                            }
                            QuickJumpChip("СТАНЦІЯ ДИМЕРКА", Color(0xFFB4E4FF), Modifier.weight(1f).testTag("map_tp_station")) {
                                onTeleportTo(-24f, 86f, "Станція Велика Димерка")
                            }
                        }
                        QuickJumpChip("ВІЙСЬКОВА БАЗА (ТАНК / ЛІТАК)", Color(0xFF7EC84E), Modifier.fillMaxWidth().testTag("map_tp_military")) {
                            onTeleportTo(DymerkaWorldData.MILITARY_SPAWN_X, DymerkaWorldData.MILITARY_SPAWN_Z, "Військова база")
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Button(
                            onClick = onSaveGame,
                            colors = ButtonDefaults.buttonColors(containerColor = RadarMint, contentColor = DeepNight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("map_save_game_button"),
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ЗБЕРЕГТИ ГРУ", style = MaterialTheme.typography.labelLarge)
                        }
                        if (hud.hasSavedGame) {
                            OutlinedButton(
                                onClick = onLoadGame,
                                border = BorderStroke(1.5.dp, SkyBlue),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("map_load_game_button"),
                            ) {
                                Icon(Icons.Filled.Upload, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ЗАВАНТАЖИТИ", color = SkyBlue, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendRow(icon: ImageVector, color: Color, title: String, subtitle: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF151E30))
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.22f))
                .border(1.2.dp, color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(16.dp))
        }
        Column {
            Text(title, color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            Text(subtitle, color = TextMuted, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
        }
    }
}

@Composable
private fun QuickJumpChip(label: String, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        color = Color(0xFF182236),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, accent),
        modifier = modifier.height(48.dp).clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = accent, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp))
        }
    }
}
