package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FullMapOverlay(
    hud: GameHudState,
    onClose: () -> Unit,
    onSaveGame: () -> Unit,
    onLoadGame: () -> Unit,
    onTeleportTo: (Float, Float, String) -> Unit,
) {
    // GTA San Andreas-style interactive camera: continuous zoom, pan & rotation
    var mapHalfRange by remember { mutableFloatStateOf(260f) }
    var mapCenterX by remember { mutableFloatStateOf(hud.playerX) }
    var mapCenterZ by remember { mutableFloatStateOf(hud.playerZ) }
    var mapRotationDeg by remember { mutableFloatStateOf(0f) }

    val isOverview = mapHalfRange >= 3200f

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
                                text = "${hud.districtLabel} • Тягніть, масштабуйте і крутіть двома пальцями",
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isOverview) {
                                    mapHalfRange = 260f
                                    mapCenterX = hud.playerX
                                    mapCenterZ = hud.playerZ
                                } else {
                                    mapHalfRange = DymerkaWorldData.WORLD_HALF
                                    mapCenterX = 0f
                                    mapCenterZ = 0f
                                }
                            },
                            border = BorderStroke(1.5.dp, SkyBlue),
                            modifier = Modifier.height(48.dp).testTag("map_zoom_toggle"),
                        ) {
                            Icon(
                                imageVector = if (isOverview) Icons.Filled.ZoomIn else Icons.Filled.ZoomOut,
                                contentDescription = null,
                                tint = SkyBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isOverview) "МІСТО" else "20×20 КМ",
                                color = SkyBlue,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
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

                // Main Content: Interactive Map Canvas (Left) + Legend & Teleport Panel (Right)
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Interactive map canvas with pan, pinch-zoom & two-finger rotation
                    Box(
                        modifier = Modifier
                            .weight(1.38f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .clipToBounds()
                            .background(Color(0xFF10201C))
                            .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    if (zoom != 1f) {
                                        mapHalfRange = (mapHalfRange / zoom).coerceIn(110f, DymerkaWorldData.WORLD_HALF * 1.05f)
                                    }
                                    if (rotation != 0f) {
                                        mapRotationDeg = (mapRotationDeg + rotation) % 360f
                                    }
                                    val minDim = minOf(size.width, size.height).coerceAtLeast(1).toFloat()
                                    val worldPerPx = (mapHalfRange * 2f) / minDim
                                    val rad = Math.toRadians((-mapRotationDeg).toDouble())
                                    val c = cos(rad).toFloat()
                                    val s = sin(rad).toFloat()
                                    val dx = -pan.x * worldPerPx
                                    val dz = -pan.y * worldPerPx
                                    mapCenterX = (mapCenterX + dx * c - dz * s).coerceIn(-DymerkaWorldData.WORLD_HALF, DymerkaWorldData.WORLD_HALF)
                                    mapCenterZ = (mapCenterZ + dx * s + dz * c).coerceIn(-DymerkaWorldData.WORLD_HALF, DymerkaWorldData.WORLD_HALF)
                                }
                            },
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                            if (size.width <= 20f || size.height <= 20f) return@Canvas
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val scale = minOf(size.width, size.height) / (mapHalfRange * 2f)

                            val rad = Math.toRadians(mapRotationDeg.toDouble())
                            val cosR = cos(rad).toFloat()
                            val sinR = sin(rad).toFloat()

                            fun project(wx: Float, wz: Float): Offset {
                                val lx = (wx - mapCenterX) * scale
                                val lz = (wz - mapCenterZ) * scale
                                return Offset(
                                    x = cx + lx * cosR - lz * sinR,
                                    y = cy + lx * sinR + lz * cosR,
                                )
                            }

                            fun drawWorldRect(wx: Float, wz: Float, hw: Float, hd: Float, color: Color, style: Stroke? = null) {
                                val p1 = project(wx - hw, wz - hd)
                                val p2 = project(wx + hw, wz - hd)
                                val p3 = project(wx + hw, wz + hd)
                                val p4 = project(wx - hw, wz + hd)
                                val minX = minOf(p1.x, p2.x, p3.x, p4.x)
                                val maxX = maxOf(p1.x, p2.x, p3.x, p4.x)
                                val minY = minOf(p1.y, p2.y, p3.y, p4.y)
                                val maxY = maxOf(p1.y, p2.y, p3.y, p4.y)
                                if (maxX < -4f || minX > size.width + 4f || maxY < -4f || minY > size.height + 4f) return
                                val path = Path().apply {
                                    moveTo(p1.x, p1.y)
                                    lineTo(p2.x, p2.y)
                                    lineTo(p3.x, p3.y)
                                    lineTo(p4.x, p4.y)
                                    close()
                                }
                                if (style != null) {
                                    drawPath(path, color = color, style = style)
                                } else {
                                    drawPath(path, color = color)
                                }
                            }

                            // Subtle world coordinate grid
                            val gridStep = when {
                                mapHalfRange > 10000f -> 5000f
                                mapHalfRange > 2500f -> 1000f
                                mapHalfRange > 700f -> 250f
                                else -> 50f
                            }
                            val startG = (((mapCenterX - mapHalfRange * 1.5f) / gridStep).toInt()) * gridStep
                            val endG = (((mapCenterX + mapHalfRange * 1.5f) / gridStep).toInt()) * gridStep
                            var gx = startG
                            while (gx <= endG) {
                                drawLine(
                                    Color(0x16FFFFFF),
                                    project(gx, mapCenterZ - mapHalfRange * 1.5f),
                                    project(gx, mapCenterZ + mapHalfRange * 1.5f),
                                    strokeWidth = 1f,
                                )
                                gx += gridStep
                            }
                            val startGz = (((mapCenterZ - mapHalfRange * 1.5f) / gridStep).toInt()) * gridStep
                            val endGz = (((mapCenterZ + mapHalfRange * 1.5f) / gridStep).toInt()) * gridStep
                            var gz = startGz
                            while (gz <= endGz) {
                                drawLine(
                                    Color(0x16FFFFFF),
                                    project(mapCenterX - mapHalfRange * 1.5f, gz),
                                    project(mapCenterX + mapHalfRange * 1.5f, gz),
                                    strokeWidth = 1f,
                                )
                                gz += gridStep
                            }

                            // Dry land boundary frame (20×20 km)
                            drawWorldRect(
                                0f, 0f,
                                DymerkaWorldData.WORLD_HALF,
                                DymerkaWorldData.WORLD_HALF,
                                SunsetGold.copy(alpha = 0.7f),
                                style = Stroke(width = 3f),
                            )

                            // Golden wheat fields
                            for (wf in DymerkaWorldData.wheatFields) {
                                drawWorldRect(wf.x, wf.z, wf.halfW, wf.halfD, Color(0x55C89E28))
                            }

                            // Roads (zero water!)
                            for (r in DymerkaWorldData.roads) {
                                val col = if (r.isSidewalk) Color(0x66C8C0B0) else Color(0xFF56627A)
                                val minHalf = (1.1f / scale).coerceAtLeast(0f)
                                drawWorldRect(
                                    r.x, r.z,
                                    maxOf(r.halfW, minHalf),
                                    maxOf(r.halfD, minHalf),
                                    col,
                                )
                            }

                            // Railway line spanning the map
                            drawLine(
                                color = Color(0xFFB4C0D4),
                                start = project(-DymerkaWorldData.WORLD_HALF, DymerkaWorldData.RAIL_Z),
                                end = project(DymerkaWorldData.WORLD_HALF, DymerkaWorldData.RAIL_Z),
                                strokeWidth = 2.8f,
                            )

                            // Buildings when zoomed in close
                            if (mapHalfRange < 1400f) {
                                for (b in DymerkaWorldData.buildings) {
                                    drawWorldRect(b.x, b.z, b.halfW, b.halfD, Color(0xCC2C3950))
                                }
                            }

                            // Major city hubs visible from any zoom
                            val cityHubs = listOf(
                                Triple(0f, 0f, RadarMint),
                                Triple(-4800f, 40f, SkyBlue),
                                Triple(6400f, 20f, SkyBlue),
                                Triple(-8400f, -40f, SunsetGold),
                                Triple(DymerkaWorldData.MILITARY_BASE_X, DymerkaWorldData.MILITARY_BASE_Z, Color(0xFF7EC84E)),
                            )
                            for ((hx, hz, hCol) in cityHubs) {
                                val pt = project(hx, hz)
                                if (pt.x in -12f..(size.width + 12f) && pt.y in -12f..(size.height + 12f)) {
                                    drawCircle(hCol.copy(alpha = 0.28f), radius = if (isOverview) 13f else 8f, center = pt)
                                    drawCircle(hCol, radius = if (isOverview) 5.5f else 3.5f, center = pt)
                                }
                            }

                            // Blips & Key Landmarks
                            for (blip in hud.radarBlips) {
                                val pt = project(blip.x, blip.z)
                                val bx = pt.x
                                val by = pt.y
                                if (bx !in 4f..(size.width - 4f) || by !in 4f..(size.height - 4f)) continue
                                when (blip.kind) {
                                    BlipKind.HOME -> {
                                        drawCircle(RadarMint, radius = 9.0f, center = pt)
                                        drawCircle(DeepNight, radius = 4.5f, center = pt)
                                    }
                                    BlipKind.SAVE -> {
                                        drawRect(Color(0xFF34E0FF), Offset(bx - 6f, by - 6f), Size(12f, 12f))
                                    }
                                    BlipKind.POLICE_STATION -> {
                                        drawCircle(Color(0xFF3A8BFF), radius = 8.5f, center = pt)
                                        drawCircle(Color.White, radius = 3.2f, center = pt)
                                    }
                                    BlipKind.BANK -> {
                                        drawCircle(SunsetGold, radius = 9.5f, center = pt)
                                        drawCircle(Color(0xFF186034), radius = 4.8f, center = pt)
                                    }
                                    BlipKind.HOSPITAL -> drawCircle(ActionCrimson, radius = 8.0f, center = pt)
                                    BlipKind.TRAIN -> drawRect(Color(0xFFB4E4FF), Offset(bx - 9f, by - 3.5f), Size(18f, 7f))
                                    BlipKind.POLICE -> drawCircle(ActionCrimson, radius = 5.2f, center = pt)
                                    BlipKind.BUDDY -> drawCircle(Color(blip.color), radius = 5.5f, center = pt)
                                    BlipKind.COIN -> if (!isOverview) drawCircle(SunsetGold, radius = 3.2f, center = pt)
                                    BlipKind.GAS -> drawCircle(SkyBlue, radius = 5.2f, center = pt)
                                    BlipKind.MISSION -> {
                                        drawCircle(SunsetGold.copy(alpha = 0.4f), radius = 14f, center = pt)
                                        drawCircle(SunsetGold, radius = 7f, center = pt)
                                    }
                                    BlipKind.MISSION_START -> drawCircle(SunsetGold, radius = 5.2f, center = pt)
                                    BlipKind.HEALTH -> if (!isOverview) drawCircle(RadarMint, radius = 4.2f, center = pt)
                                    BlipKind.ARMOR -> if (!isOverview) drawCircle(SkyBlue, radius = 4.2f, center = pt)
                                    BlipKind.VEHICLE -> if (!isOverview) drawCircle(Color.White.copy(alpha = 0.7f), radius = 3.0f, center = pt)
                                    BlipKind.SHOP -> if (!isOverview) drawCircle(Color(blip.color), radius = 6.2f, center = pt)
                                    BlipKind.MILITARY_BASE -> {
                                        drawCircle(Color(0xFF7EC84E), radius = 10.5f, center = pt)
                                        drawCircle(Color(0xFF182A12), radius = 5.0f, center = pt)
                                    }
                                    BlipKind.CAT -> if (!isOverview) drawCircle(Color(0xFFFFB448), radius = 4.0f, center = pt)
                                    BlipKind.BRIBE_STAR -> {
                                        drawCircle(SunsetGold, radius = if (isOverview) 6.0f else 7.6f, center = pt)
                                        drawCircle(SkyBlue, radius = if (isOverview) 2.8f else 3.6f, center = pt)
                                    }
                                    BlipKind.GIFT -> {
                                        drawCircle(Color(0xFF34E8A2), radius = if (isOverview) 4.8f else 6.0f, center = pt)
                                        drawCircle(SunsetGold, radius = if (isOverview) 2.2f else 2.8f, center = pt)
                                    }
                                    BlipKind.AIRDROP -> {
                                        drawCircle(SunsetGold.copy(alpha = 0.36f), radius = if (isOverview) 11f else 15f, center = pt)
                                        drawCircle(SunsetGold, radius = if (isOverview) 6.5f else 8.2f, center = pt)
                                        drawCircle(Color(0xFF2ED573), radius = if (isOverview) 3.0f else 3.8f, center = pt)
                                    }
                                    BlipKind.BANDIT -> {
                                        drawCircle(ActionCrimson.copy(alpha = 0.42f), radius = if (isOverview) 12f else 16f, center = pt)
                                        drawCircle(ActionCrimson, radius = if (isOverview) 6.8f else 8.6f, center = pt)
                                        drawCircle(SunsetGold, radius = if (isOverview) 3.0f else 4.0f, center = pt)
                                    }
                                    BlipKind.NPC -> {}
                                }
                            }

                            // Player directional arrow rotated with map + camera yaw
                            val playerPt = project(hud.playerX, hud.playerZ)
                            val px = playerPt.x.coerceIn(10f, size.width - 10f)
                            val py = playerPt.y.coerceIn(10f, size.height - 10f)
                            rotate(degrees = 180f - hud.camYaw + mapRotationDeg, pivot = Offset(px, py)) {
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

                        // Scale & compass indicator pill
                        val rangeText = if (mapHalfRange >= 1000f) {
                            "${(mapHalfRange * 2f / 1000f).roundToInt()}×${(mapHalfRange * 2f / 1000f).roundToInt()} км"
                        } else {
                            "${(mapHalfRange * 2f).roundToInt()} м"
                        }
                        Surface(
                            color = Color(0xCC0C1422),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                        ) {
                            Text(
                                text = "Огляд: $rangeText • Кут: ${mapRotationDeg.roundToInt()}°",
                                color = SunsetGold,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }

                        // Accessible map transform toolbar (Rotate L/R, North, Zoom +/-, Center on player)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                MapControlButton(Icons.Filled.RotateLeft, "Повернути ліворуч", "map_rotate_left") {
                                    mapRotationDeg = (mapRotationDeg - 22.5f) % 360f
                                }
                                MapControlButton(Icons.Filled.Explore, "Скинути на північ", "map_reset_north") {
                                    mapRotationDeg = 0f
                                }
                                MapControlButton(Icons.Filled.RotateRight, "Повернути праворуч", "map_rotate_right") {
                                    mapRotationDeg = (mapRotationDeg + 22.5f) % 360f
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                MapControlButton(Icons.Filled.ZoomIn, "Наблизити", "map_zoom_in") {
                                    mapHalfRange = (mapHalfRange * 0.62f).coerceAtLeast(110f)
                                }
                                MapControlButton(Icons.Filled.ZoomOut, "Віддалити", "map_zoom_out") {
                                    mapHalfRange = (mapHalfRange * 1.6f).coerceAtMost(DymerkaWorldData.WORLD_HALF * 1.05f)
                                }
                                MapControlButton(Icons.Filled.MyLocation, "До гравця", "map_center_player") {
                                    mapCenterX = hud.playerX
                                    mapCenterZ = hud.playerZ
                                    mapHalfRange = 260f
                                }
                            }
                        }
                    }

                    // Legend + Save + Quick Travel Panel
                    Column(
                        modifier = Modifier
                            .weight(0.92f)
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
                        LegendRow(Icons.Filled.Home, RadarMint, "Дім", "База всіх 4 героїв")
                        LegendRow(Icons.Filled.Save, Color(0xFF34E0FF), "Збереження", "10 слотів запису")
                        LegendRow(Icons.Filled.LocalHospital, ActionCrimson, "Лікарня", "Аптечки та респавн")
                        LegendRow(Icons.Filled.Train, Color(0xFFB4E4FF), "Електричка УЗ", "Платформи, пасажири, рейс у Київ")
                        LegendRow(Icons.Filled.Storefront, SunsetGold, "Магазини і Ліцей", "Sensei, Тир, Копієчка, Аврора")
                        LegendRow(Icons.Filled.Security, Color(0xFF7EC84E), "Військова база", "Танк, вертоліт, літак")
                        LegendRow(Icons.Filled.Pets, Color(0xFFFFB448), "Коти", "Мажор, Фелікс та дворові")
                        LegendRow(Icons.Filled.Star, SunsetGold, "Зірки хабара (6)", "Мінус 1 ★ розшуку")
                        LegendRow(Icons.Filled.Star, Color(0xFF2ED573), "Золотий айрдроп", "Парашут зі скарбом • для 4 гравців")
                        LegendRow(Icons.Filled.Star, ActionCrimson, "Бандит-таксист", "Бос із ключкою для гольфа")
                        LegendRow(Icons.Filled.Star, Color(0xFF34E8A2), "Подарунки", "Бонусні коробки по місту")

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "ШВИДКИЙ ПЕРЕХІД",
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickJumpChip("КИЇВ • МАЙДАН", SunsetGold, Modifier.weight(1f).testTag("map_tp_maidan")) {
                                onTeleportTo(-8400f, -18f, "Київ • Майдан Незалежності")
                            }
                            QuickJumpChip("КИЇВ • ВОКЗАЛ", SkyBlue, Modifier.weight(1f).testTag("map_tp_kyiv")) {
                                onTeleportTo(-8400f, 82f, "Київ • Вокзал")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickJumpChip("БРОВАРИ", SkyBlue, Modifier.weight(1f).testTag("map_tp_brovary")) {
                                onTeleportTo(-4800f, 82f, "Бровари")
                            }
                            QuickJumpChip("БОРИСПІЛЬ", RadarMint, Modifier.weight(1f).testTag("map_tp_boryspil")) {
                                onTeleportTo(6400f, 82f, "Бориспіль • Аеропорт")
                            }
                        }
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
private fun MapControlButton(
    icon: ImageVector,
    description: String,
    tag: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xDD101A2C))
            .border(1.dp, SunsetGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .testTag(tag),
    ) {
        Icon(icon, contentDescription = description, tint = SunsetGold, modifier = Modifier.size(20.dp))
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
            Text(label, color = accent, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp))
        }
    }
}
