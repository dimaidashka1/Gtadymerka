package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.AirAlertLevel
import com.example.game.EmergencyService
import com.example.game.GameHudState
import com.example.game.RadioStation
import com.example.ui.theme.ActionCrimson
import com.example.ui.theme.DeepNight
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextMuted

private enum class PhoneAppScreen {
    HOME,
    ALERTS_MAP,
    DIALER,
    RADIO,
    CITY_STATUS,
}

@Composable
fun PhoneOverlay(
    hud: GameHudState,
    onDialBeep: () -> Unit,
    onDialEmergency: (String, EmergencyService) -> Unit,
    onOpenMap: () -> Unit = {},
    onOpenGarage: () -> Unit = {},
    onNextRadio: () -> Unit = {},
    onSelectRadio: (RadioStation) -> Unit = {},
    onToggleRadioEverywhere: () -> Unit = {},
    onClose: () -> Unit,
) {
    var activeApp by remember { mutableStateOf(PhoneAppScreen.HOME) }
    var dialed by remember { mutableStateOf("") }
    var localHint by remember { mutableStateOf<String?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "alert_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse),
        label = "pulse_val",
    )

    val alertAccent = when (hud.airAlertLevel) {
        AirAlertLevel.NONE -> RadarMint
        AirAlertLevel.YELLOW_SHAHED -> Color(0xFFFACC15)
        AirAlertLevel.RED_MISSILE -> ActionCrimson
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99060A14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color(0xFF0C1322),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                2.5.dp,
                if (hud.airAlertLevel == AirAlertLevel.NONE) SkyBlue.copy(alpha = 0.8f) else alertAccent,
            ),
            modifier = Modifier
                .widthIn(max = 650.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Modern smartphone status bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (activeApp != PhoneAppScreen.HOME) {
                            IconButton(
                                onClick = { activeApp = PhoneAppScreen.HOME; onDialBeep() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("phone_back_home_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = Color.White)
                            }
                        }
                        Text(
                            text = hud.timeFormatted,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                        Surface(
                            color = alertAccent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, alertAccent.copy(alpha = 0.7f)),
                            modifier = Modifier.clickable { activeApp = PhoneAppScreen.ALERTS_MAP },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(alertAccent.copy(alpha = if (hud.airAlertLevel == AirAlertLevel.NONE) 1f else 0.45f + pulse * 0.55f)),
                                )
                                Text(
                                    text = hud.airAlertLevel.titleUk,
                                    color = alertAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Wifi, contentDescription = "Мережа", tint = SkyBlue, modifier = Modifier.size(16.dp))
                        Icon(Icons.Filled.BatteryFull, contentDescription = "Батарея", tint = RadarMint, modifier = Modifier.size(18.dp))
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A243B))
                                .testTag("close_phone_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Сховати телефон", tint = Color.White)
                        }
                    }
                }

                when (activeApp) {
                    PhoneAppScreen.HOME -> PhoneHomeAppsView(
                        hud = hud,
                        alertAccent = alertAccent,
                        pulse = pulse,
                        onOpenAlerts = { activeApp = PhoneAppScreen.ALERTS_MAP; onDialBeep() },
                        onOpenDialer = { activeApp = PhoneAppScreen.DIALER; onDialBeep() },
                        onOpenMap = { onClose(); onOpenMap() },
                        onOpenGarage = { onClose(); onOpenGarage() },
                        onOpenRadio = { activeApp = PhoneAppScreen.RADIO; onDialBeep() },
                        onOpenStatus = { activeApp = PhoneAppScreen.CITY_STATUS; onDialBeep() },
                    )
                    PhoneAppScreen.ALERTS_MAP -> PhoneAlertsMapView(
                        hud = hud,
                        alertAccent = alertAccent,
                        pulse = pulse,
                    )
                    PhoneAppScreen.DIALER -> PhoneDialerView(
                        hud = hud,
                        dialed = dialed,
                        localHint = localHint,
                        onDialedChange = { dialed = it; localHint = null },
                        onClearHint = { localHint = null },
                        onDialBeep = onDialBeep,
                        onDialEmergency = onDialEmergency,
                    )
                    PhoneAppScreen.RADIO -> PhoneRadioAppView(
                        hud = hud,
                        pulse = pulse,
                        onDialBeep = onDialBeep,
                        onSelectRadio = onSelectRadio,
                        onNextRadio = onNextRadio,
                        onToggleRadioEverywhere = onToggleRadioEverywhere,
                    )
                    PhoneAppScreen.CITY_STATUS -> PhoneCityStatusView(
                        hud = hud,
                        alertAccent = alertAccent,
                        onOpenAlerts = { activeApp = PhoneAppScreen.ALERTS_MAP },
                    )
                }

                // Bottom home indicator pill
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.28f))
                            .clickable {
                                if (activeApp != PhoneAppScreen.HOME) {
                                    activeApp = PhoneAppScreen.HOME
                                } else {
                                    onClose()
                                }
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneHomeAppsView(
    hud: GameHudState,
    alertAccent: Color,
    pulse: Float,
    onOpenAlerts: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenRadio: () -> Unit,
    onOpenStatus: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Featured top alert widget on the phone home screen
        Surface(
            color = alertAccent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.4.dp, alertAccent.copy(alpha = 0.65f + pulse * 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenAlerts)
                .testTag("phone_alert_widget"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(alertAccent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = alertAccent, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text(
                            text = hud.airAlertLevel.titleUk,
                            color = alertAccent,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = "${hud.airAlertLevel.detailUk} • Київщина",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 11.sp,
                        )
                    }
                }
                Text("МАПА →", color = alertAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 2x3 App Icon Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppTile("Карта тривог", "Шахеди / Ракети", Icons.Filled.Warning, alertAccent, "app_alerts_map", Modifier.weight(1f), onOpenAlerts)
            AppTile("Екстрений 112", "101 / 102 / 103", Icons.Filled.Call, RadarMint, "app_dialer", Modifier.weight(1f), onOpenDialer)
            AppTile("Карта міста", "20×20 км", Icons.Filled.Map, SkyBlue, "app_city_map", Modifier.weight(1f), onOpenMap)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppTile("Гараж", "Авто та тюнінг", Icons.Filled.DirectionsCar, SunsetGold, "app_garage", Modifier.weight(1f), onOpenGarage)
            val radioPlayingNow = hud.radioStation != RadioStation.OFF && hud.soundEnabled && (hud.inVehicle || hud.radioEverywhere)
            val radioSub = when {
                hud.radioStation == RadioStation.OFF -> "Вимкнено"
                radioPlayingNow -> "▶ ${hud.radioFreq} • ${hud.radioTitle}"
                else -> "${hud.radioFreq} • Обрати"
            }
            AppTile("Радіо FM", radioSub, Icons.Filled.Radio, Color(0xFFC084FC), "app_radio", Modifier.weight(1f), onOpenRadio)
            AppTile("Стан міста", "Світло • Баланс", Icons.Filled.Info, Color(0xFF38BDF8), "app_status", Modifier.weight(1f), onOpenStatus)
        }
    }
}

@Composable
private fun AppTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        color = Color(0xFF152036),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .height(84.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
            Text(subtitle, color = TextMuted, fontSize = 9.sp, maxLines = 1, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PhoneAlertsMapView(
    hud: GameHudState,
    alertAccent: Color,
    pulse: Float,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Stylized live Air Raid Alert Map Canvas
        Box(
            modifier = Modifier
                .weight(1.25f)
                .height(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0A1220))
                .border(1.5.dp, alertAccent.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val w = size.width
                val h = size.height
                // Stylized Ukraine outline polygon
                val ukraine = Path().apply {
                    moveTo(w * 0.14f, h * 0.34f)
                    lineTo(w * 0.36f, h * 0.14f)
                    lineTo(w * 0.62f, h * 0.16f)
                    lineTo(w * 0.88f, h * 0.34f)
                    lineTo(w * 0.90f, h * 0.64f)
                    lineTo(w * 0.70f, h * 0.84f)
                    lineTo(w * 0.44f, h * 0.76f)
                    lineTo(w * 0.22f, h * 0.86f)
                    lineTo(w * 0.08f, h * 0.56f)
                    close()
                }
                val baseFill = when (hud.airAlertLevel) {
                    AirAlertLevel.NONE -> Color(0xFF163229)
                    AirAlertLevel.YELLOW_SHAHED -> Color(0xFF3E3512)
                    AirAlertLevel.RED_MISSILE -> Color(0xFF42151B)
                }
                drawPath(ukraine, color = baseFill)
                drawPath(ukraine, color = Color.White.copy(alpha = 0.25f), style = Stroke(width = 2.5f))

                // Kyiv region center highlight (Dymerka / Brovary / Boryspil / Kyiv)
                val kyivPt = Offset(w * 0.48f, h * 0.36f)
                val dymerkaPt = Offset(w * 0.53f, h * 0.33f)
                drawCircle(
                    color = alertAccent.copy(alpha = 0.22f + pulse * 0.28f),
                    radius = (34f + pulse * 22f),
                    center = kyivPt,
                )
                drawCircle(
                    color = alertAccent.copy(alpha = 0.75f),
                    radius = 18f,
                    center = kyivPt,
                    style = Stroke(width = 2.2f),
                )

                // Trajectory indicator for active threat
                if (hud.airAlertLevel == AirAlertLevel.YELLOW_SHAHED) {
                    val tX = w * (0.76f - pulse * 0.19f)
                    val tY = h * (0.48f - pulse * 0.12f)
                    drawLine(
                        color = Color(0xFFFACC15).copy(alpha = 0.65f),
                        start = Offset(w * 0.82f, h * 0.52f),
                        end = Offset(tX, tY),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(Color(0xFFFACC15), radius = 6f, center = Offset(tX, tY))
                } else if (hud.airAlertLevel == AirAlertLevel.RED_MISSILE) {
                    val tX = w * (0.82f - pulse * 0.32f)
                    val tY = h * (0.24f + pulse * 0.11f)
                    drawLine(
                        color = ActionCrimson.copy(alpha = 0.85f),
                        start = Offset(w * 0.88f, h * 0.20f),
                        end = Offset(tX, tY),
                        strokeWidth = 4f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(Color.White, radius = 6f, center = Offset(tX, tY))
                    drawCircle(ActionCrimson, radius = 10f, center = Offset(tX, tY), style = Stroke(width = 2.5f))
                }

                // City marker dots
                drawCircle(Color.White, radius = 5f, center = kyivPt)
                drawCircle(SunsetGold, radius = 4.5f, center = dymerkaPt)
            }
            Text(
                text = "КИЇВЩИНА • ВЕЛИКА ДИМЕРКА",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            )
            Text(
                text = "З ${hud.airAlertSinceLabel}",
                color = alertAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
            )
        }

        // Status panel & threat legend
        Column(
            modifier = Modifier.weight(0.95f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = alertAccent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, alertAccent),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(hud.airAlertLevel.titleUk, color = alertAccent, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Text(hud.airAlertLevel.detailUk, color = Color.White, fontSize = 11.sp)
                    Text(
                        text = "Район: Київ • Бровари • В. Димерка • Бориспіль",
                        color = TextMuted,
                        fontSize = 10.sp,
                    )
                }
            }

            Surface(
                color = Color(0xFF141D32),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ПОЗНАЧЕННЯ ТРИВОГ", color = SunsetGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    LegendRow(RadarMint, "Зелений — відбій, небо чисте")
                    LegendRow(Color(0xFFFACC15), "Жовта — загроза Шахедів (БпЛА)")
                    LegendRow(ActionCrimson, "Червона — ракетна / балістична загроза")
                }
            }
        }
    }
}

@Composable
private fun LegendRow(dot: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dot))
        Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 10.sp)
    }
}

@Composable
private fun PhoneRadioAppView(
    hud: GameHudState,
    pulse: Float,
    onDialBeep: () -> Unit,
    onSelectRadio: (RadioStation) -> Unit,
    onNextRadio: () -> Unit,
    onToggleRadioEverywhere: () -> Unit,
) {
    val radioPurple = Color(0xFFC084FC)
    val isPlaying = hud.radioStation != RadioStation.OFF && hud.soundEnabled && (hud.inVehicle || hud.radioEverywhere)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Now Playing banner with live animated FM equalizer
        Surface(
            color = Color(0xFF171E35),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, if (isPlaying) radioPurple else Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(radioPurple.copy(alpha = if (isPlaying) 0.24f else 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Radio, contentDescription = "Радіо", tint = if (isPlaying) radioPurple else TextMuted, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (hud.radioStation == RadioStation.OFF) "РАДІО ВИМКНЕНО" else hud.radioTitle,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                            )
                            if (hud.radioStation != RadioStation.OFF) {
                                Surface(color = radioPurple.copy(alpha = 0.22f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "${hud.radioFreq} FM",
                                        color = radioPurple,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = when {
                                !hud.soundEnabled -> "Звук вимкнено в грі"
                                isPlaying -> "${hud.radioStatus} • Грає навіть без телефона"
                                else -> "Оберіть хвилю — гратиме і після закриття телефона"
                            },
                            color = if (isPlaying) RadarMint else TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                // Equalizer bars
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.height(22.dp),
                ) {
                    val heights = if (isPlaying) {
                        listOf(0.45f + pulse * 0.55f, 0.95f - pulse * 0.45f, 0.35f + pulse * 0.65f, 0.85f - pulse * 0.35f)
                    } else {
                        listOf(0.22f, 0.22f, 0.22f, 0.22f)
                    }
                    for (barH in heights) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height((20f * barH).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (isPlaying) radioPurple else TextMuted.copy(alpha = 0.4f)),
                        )
                    }
                }
            }
        }

        // Background listening mode & quick stop/start buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onToggleRadioEverywhere(); onDialBeep() },
                border = BorderStroke(1.2.dp, if (hud.radioEverywhere) RadarMint else Color.White.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.35f).height(48.dp).testTag("phone_radio_everywhere_button"),
            ) {
                Icon(
                    Icons.Filled.Headphones,
                    contentDescription = "Фонове радіо",
                    tint = if (hud.radioEverywhere) RadarMint else TextMuted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (hud.radioEverywhere) "У НАВУШНИКАХ: УВІМК." else "ЛИШЕ В ТРАНСПОРТІ",
                    color = if (hud.radioEverywhere) RadarMint else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Button(
                onClick = {
                    if (isPlaying) {
                        onSelectRadio(RadioStation.OFF)
                    } else {
                        val target = if (hud.radioStation == RadioStation.OFF) RadioStation.HIT_FM_UKR else hud.radioStation
                        onSelectRadio(target)
                    }
                    onDialBeep()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlaying) Color(0xFF3A1A26) else radioPurple,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.75f).height(48.dp).testTag("phone_radio_power_button"),
            ) {
                if (isPlaying) {
                    Icon(Icons.Filled.Stop, contentDescription = "Вимкнути", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("СТОП", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text("УВІМК.", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DeepNight)
                }
            }
        }

        // Station selector grid (2 columns)
        val stations = listOf(
            RadioStation.HIT_FM_UKR,
            RadioStation.LUX_FM,
            RadioStation.RADIO_ROKS,
            RadioStation.KISS_FM,
            RadioStation.MELODIA_FM,
            RadioStation.OFF,
        )
        for (rowIdx in stations.indices step 2) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0..1) {
                    val st = stations[rowIdx + col]
                    val selected = hud.radioStation == st
                    val accent = if (st == RadioStation.OFF) ActionCrimson else radioPurple
                    Surface(
                        color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF141D32),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) accent else Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable {
                                onSelectRadio(st)
                                onDialBeep()
                            }
                            .testTag("phone_radio_station_${st.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (st == RadioStation.OFF) "Вимкнути радіо" else st.titleUk,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (st == RadioStation.OFF) "Тиша" else "${st.freqLabel} FM",
                                    color = if (selected) accent else TextMuted,
                                    fontSize = 9.sp,
                                )
                            }
                            if (selected) {
                                Text("●", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneCityStatusView(
    hud: GameHudState,
    alertAccent: Color,
    onOpenAlerts: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = Color(0xFF141D32),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ВЕЛИКА ДИМЕРКА • ЗИМОВИЙ СТАТУС", color = SunsetGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Місто: ${hud.currentCityName} • ${hud.districtLabel}", color = Color.White, fontSize = 12.sp)
                Text("Баланс: ${hud.cash} ₴  •  Очки: ${hud.score}", color = RadarMint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Електростанція (схід): ОНЛАЙН • ЛЕП стабільні", color = SkyBlue, fontSize = 11.sp)
                Text(
                    text = "Повітряний стан: ${hud.airAlertLevel.titleUk}",
                    color = alertAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                val curfewStatusText = when {
                    !hud.isCurfew -> "Комендантська година (01:00–05:00): Не активна"
                    hud.curfewSafeAtHome -> "Комендантська година: Вдома (безпечно)"
                    hud.curfewGraceSec > 0 -> "Комендантська година! Йди додому (${hud.curfewGraceSec}с)"
                    else -> "Комендантська година: Порушення! Поліція шукає"
                }
                val curfewColor = when {
                    !hud.isCurfew || hud.curfewSafeAtHome -> RadarMint
                    hud.curfewGraceSec > 0 -> SunsetGold
                    else -> ActionCrimson
                }
                Text(
                    text = curfewStatusText,
                    color = curfewColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Button(
            onClick = onOpenAlerts,
            colors = ButtonDefaults.buttonColors(containerColor = alertAccent, contentColor = DeepNight),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("ВІДКРИТИ КАРТУ ТРИВОГ", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PhoneDialerView(
    hud: GameHudState,
    dialed: String,
    localHint: String?,
    onDialedChange: (String) -> Unit,
    onClearHint: () -> Unit,
    onDialBeep: () -> Unit,
    onDialEmergency: (String, EmergencyService) -> Unit,
) {
    val isEmergencyNumber = dialed == "911" || dialed == "112"
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val activeStatus = hud.phoneCallStatus ?: localHint
        if (activeStatus != null) {
            Surface(
                color = if (hud.phoneCallStatus != null) Color(0xFF132D24) else Color(0xFF2B1820),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (hud.phoneCallStatus != null) RadarMint else SunsetGold),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = activeStatus,
                    color = if (hud.phoneCallStatus != null) RadarMint else SunsetGold,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141D32))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0A101D))
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (dialed.isEmpty()) "911 / 112" else dialed,
                        color = if (isEmergencyNumber) RadarMint else if (dialed.isEmpty()) TextMuted else Color.White,
                        fontSize = if (dialed.isEmpty()) 14.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = {
                            if (dialed.isNotEmpty()) {
                                onDialedChange(dialed.dropLast(1))
                                onDialBeep()
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("phone_backspace_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Стерти", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { onDialedChange("911"); onDialBeep() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dialed == "911") SunsetGold else Color(0xFF1F2D49),
                            contentColor = if (dialed == "911") DeepNight else SunsetGold,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("phone_quick_911"),
                    ) {
                        Text("911", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Button(
                        onClick = { onDialedChange("112"); onDialBeep() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dialed == "112") SkyBlue else Color(0xFF1F2D49),
                            contentColor = if (dialed == "112") DeepNight else SkyBlue,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("phone_quick_112"),
                    ) {
                        Text("112", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("*", "0", "C"))
                for (row in rows) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (key in row) {
                            DialKeyButton(
                                label = key,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onDialBeep()
                                    onClearHint()
                                    if (key == "C") onDialedChange("") else if (dialed.length < 6) onDialedChange(dialed + key)
                                },
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141D32))
                    .border(1.5.dp, if (isEmergencyNumber) RadarMint else Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isEmergencyNumber) "З'ЄДНАНО ($dialed) — СЛУЖБА?" else "ЕКСТРЕНІ СЛУЖБИ",
                    color = if (isEmergencyNumber) RadarMint else SunsetGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                EmergencyServiceCard("ПОЛІЦІЯ (102)", "Патруль з мигалками", Icons.Filled.LocalPolice, SkyBlue, isEmergencyNumber, "call_police_button") {
                    val num = if (isEmergencyNumber) dialed else "112"
                    onDialedChange(num)
                    onDialEmergency(num, EmergencyService.POLICE)
                }
                EmergencyServiceCard("ПОЖЕЖНИКИ ДСНС (101)", "Червона пожежна машина", Icons.Filled.LocalFireDepartment, SunsetGold, isEmergencyNumber, "call_fire_button") {
                    val num = if (isEmergencyNumber) dialed else "112"
                    onDialedChange(num)
                    onDialEmergency(num, EmergencyService.FIRE)
                }
                EmergencyServiceCard("ШВИДКА (103)", "Карета 103 лікує здоров'я", Icons.Filled.LocalHospital, ActionCrimson, isEmergencyNumber, "call_ambulance_button") {
                    val num = if (isEmergencyNumber) dialed else "911"
                    onDialedChange(num)
                    onDialEmergency(num, EmergencyService.AMBULANCE)
                }
            }
        }
    }
}

@Composable
private fun DialKeyButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        color = Color(0xFF1D2840),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag("phone_key_$label"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = if (label == "C") ActionCrimson else Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun EmergencyServiceCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    highlighted: Boolean,
    testTagName: String,
    onClick: () -> Unit,
) {
    Surface(
        color = if (highlighted) Color(0xFF1B2942) else Color(0xFF182033),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (highlighted) 1.8.dp else 1.dp, accent.copy(alpha = if (highlighted) 0.95f else 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick)
            .testTag(testTagName),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(subtitle, color = TextMuted, fontSize = 9.sp, maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.Filled.Call, contentDescription = "Виклик", tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}
