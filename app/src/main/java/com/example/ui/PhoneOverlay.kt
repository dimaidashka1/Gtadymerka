package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.AirAlertLevel
import com.example.game.EmergencyService
import com.example.game.GameHudState
import com.example.game.RadioStation
import com.example.game.TechPhoto
import com.example.ui.theme.ActionCrimson
import com.example.ui.theme.DeepNight
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class PhoneAppScreen {
    HOME,
    ALERTS_MAP,
    DIALER,
    RADIO,
    CAMERA,
    BATTERY,
    CITY_STATUS,
}

@Composable
fun PhoneOverlay(
    hud: GameHudState,
    photos: List<TechPhoto> = emptyList(),
    onDialBeep: () -> Unit,
    onDialEmergency: (String, EmergencyService) -> Unit,
    onOpenMap: () -> Unit = {},
    onOpenGarage: () -> Unit = {},
    onNextRadio: () -> Unit = {},
    onSelectRadio: (RadioStation) -> Unit = {},
    onToggleRadioEverywhere: () -> Unit = {},
    onUsePowerBank: () -> Unit = {},
    onTakePhoto: (Boolean) -> Unit = {},
    onDeletePhoto: (Long) -> Unit = {},
    onLaunchFireworks: () -> Unit = {},
    onLookDrag: (Float, Float) -> Unit = { _, _ -> },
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

    val batteryAccent = when {
        hud.isPhoneCharging -> RadarMint
        hud.phoneDead -> ActionCrimson
        hud.phoneBattery <= 20 -> SunsetGold
        else -> RadarMint
    }

    if (activeApp == PhoneAppScreen.CAMERA && !hud.phoneDead) {
        PhoneCameraViewfinderOverlay(
            hud = hud,
            photos = photos,
            batteryAccent = batteryAccent,
            onBackHome = { activeApp = PhoneAppScreen.HOME; onDialBeep() },
            onTakePhoto = onTakePhoto,
            onDeletePhoto = onDeletePhoto,
            onLookDrag = onLookDrag,
            onClose = onClose,
        )
        return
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
                when {
                    hud.phoneDead -> ActionCrimson
                    hud.airAlertLevel == AirAlertLevel.NONE -> SkyBlue.copy(alpha = 0.8f)
                    else -> alertAccent
                },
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
                        if (activeApp != PhoneAppScreen.HOME && !hud.phoneDead) {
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
                            modifier = Modifier.clickable {
                                if (!hud.phoneDead) activeApp = PhoneAppScreen.ALERTS_MAP
                            },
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
                        Surface(
                            color = batteryAccent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, batteryAccent.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .clickable { if (!hud.phoneDead) activeApp = PhoneAppScreen.BATTERY }
                                .testTag("phone_status_battery"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = if (hud.isPhoneCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull,
                                    contentDescription = "Батарея",
                                    tint = batteryAccent,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (hud.isPhoneCharging) "⚡${hud.phoneBattery}%" else "${hud.phoneBattery}%",
                                    color = batteryAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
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

                if (hud.phoneDead) {
                    PhoneDeadBatteryView(
                        hud = hud,
                        onUsePowerBank = onUsePowerBank,
                        onClose = onClose,
                    )
                } else {
                    when (activeApp) {
                        PhoneAppScreen.HOME -> PhoneHomeAppsView(
                            hud = hud,
                            photoCount = photos.size,
                            alertAccent = alertAccent,
                            batteryAccent = batteryAccent,
                            pulse = pulse,
                            onOpenAlerts = { activeApp = PhoneAppScreen.ALERTS_MAP; onDialBeep() },
                            onOpenCamera = { activeApp = PhoneAppScreen.CAMERA; onDialBeep() },
                            onOpenDialer = { activeApp = PhoneAppScreen.DIALER; onDialBeep() },
                            onOpenMap = { onClose(); onOpenMap() },
                            onOpenGarage = { onClose(); onOpenGarage() },
                            onOpenRadio = { activeApp = PhoneAppScreen.RADIO; onDialBeep() },
                            onOpenBattery = { activeApp = PhoneAppScreen.BATTERY; onDialBeep() },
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
                        PhoneAppScreen.BATTERY -> PhoneBatteryAppView(
                            hud = hud,
                            batteryAccent = batteryAccent,
                            onUsePowerBank = onUsePowerBank,
                        )
                        PhoneAppScreen.CITY_STATUS -> PhoneCityStatusView(
                            hud = hud,
                            alertAccent = alertAccent,
                            onOpenAlerts = { activeApp = PhoneAppScreen.ALERTS_MAP },
                            onLaunchFireworks = onLaunchFireworks,
                        )
                        PhoneAppScreen.CAMERA -> {}
                    }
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
    photoCount: Int,
    alertAccent: Color,
    batteryAccent: Color,
    pulse: Float,
    onOpenAlerts: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenRadio: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenStatus: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(alertAccent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = alertAccent, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = hud.airAlertLevel.titleUk,
                            color = alertAccent,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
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

        // 4x2 Compact Landscape App Icon Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTile("Карта тривог", "Шахеди / Ракети", Icons.Filled.Warning, alertAccent, "app_alerts_map", Modifier.weight(1f), onOpenAlerts)
            AppTile("Камера • Фото", "$photoCount фото", Icons.Filled.PhotoCamera, Color(0xFF34D399), "app_camera", Modifier.weight(1f), onOpenCamera)
            val radioPlayingNow = !hud.isCurfew && !hud.phoneDead && hud.radioStation != RadioStation.OFF && hud.soundEnabled && (hud.inVehicle || hud.radioEverywhere)
            val radioSub = when {
                hud.isCurfew -> "Коменд. тиша"
                hud.radioStation == RadioStation.OFF -> "Вимкнено"
                radioPlayingNow -> "▶ ${hud.radioFreq}"
                else -> "${hud.radioFreq} FM"
            }
            AppTile("Радіо FM", radioSub, Icons.Filled.Radio, Color(0xFFC084FC), "app_radio", Modifier.weight(1f), onOpenRadio)
            AppTile("Екстрений 112", "101 / 102 / 103", Icons.Filled.Call, RadarMint, "app_dialer", Modifier.weight(1f), onOpenDialer)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTile("Карта міста", "20×20 км", Icons.Filled.Map, SkyBlue, "app_city_map", Modifier.weight(1f), onOpenMap)
            AppTile("Гараж", "Авто та тюнінг", Icons.Filled.DirectionsCar, SunsetGold, "app_garage", Modifier.weight(1f), onOpenGarage)
            AppTile("Зарядка", "${hud.phoneBattery}% • ×${hud.powerBankCount}", Icons.Filled.BatteryChargingFull, batteryAccent, "app_battery", Modifier.weight(1f), onOpenBattery)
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
            .height(78.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center)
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
    val isPlaying = !hud.isCurfew && !hud.phoneDead && hud.radioStation != RadioStation.OFF && hud.soundEnabled && (hud.inVehicle || hud.radioEverywhere)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hud.isCurfew) {
            Surface(
                color = ActionCrimson.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, ActionCrimson),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Комендантська година (01:00–05:00): FM-радіостанції вимкнені до 05:00!",
                    color = Color(0xFFFFB4BE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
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
                                text = if (hud.isCurfew) "ЕФІР ВИМКНЕНО" else if (hud.radioStation == RadioStation.OFF) "РАДІО ВИМКНЕНО" else hud.radioTitle,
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
                                hud.isCurfew -> "Радіо запрацює о 05:00 ранку"
                                !hud.soundEnabled -> "Звук вимкнено в грі"
                                isPlaying -> "${hud.radioStatus} • Синхронізовано наживо"
                                else -> "Оберіть хвилю — гратиме і після закриття телефона"
                            },
                            color = if (hud.isCurfew) ActionCrimson else if (isPlaying) RadarMint else TextMuted,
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
    onLaunchFireworks: () -> Unit,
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
                Text("Зимові подарунки: ${hud.collectedGiftsCount}/${hud.totalGiftsCount}", color = Color(0xFF34E8A2), fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
            onClick = onLaunchFireworks,
            enabled = hud.fireworkCooldownSec <= 0,
            colors = ButtonDefaults.buttonColors(
                containerColor = SunsetGold,
                contentColor = DeepNight,
                disabledContainerColor = Color(0xFF28344B),
                disabledContentColor = TextMuted,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("launch_fireworks_button"),
        ) {
            Text(
                text = if (hud.fireworkCooldownSec > 0) "САЛЮТ (${hud.fireworkCooldownSec}с)" else "ЗАПУСТИТИ САЛЮТ!",
                fontWeight = FontWeight.Bold,
            )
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

@Composable
private fun PhoneDeadBatteryView(
    hud: GameHudState,
    onUsePowerBank: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            Icons.Filled.BatteryChargingFull,
            contentDescription = "Телефон розряджений",
            tint = ActionCrimson,
            modifier = Modifier.size(44.dp),
        )
        Text(
            text = "ТЕЛЕФОН РОЗРЯДИВСЯ (0%)",
            color = ActionCrimson,
            fontWeight = FontWeight.Black,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Зайди у «Дім героїв» для безкоштовної зарядки або підключи павербанк (${hud.powerBankCount} шт. в рюкзаку).",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onUsePowerBank,
                enabled = hud.powerBankCount > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyBlue,
                    contentColor = DeepNight,
                    disabledContainerColor = Color(0xFF1F2B42),
                    disabledContentColor = TextMuted,
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("phone_dead_powerbank_button"),
            ) {
                Text(
                    text = if (hud.powerBankCount > 0) "ПАВЕРБАНК (+55%)" else "НЕМАЄ ПАВЕРБАНКА",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
            OutlinedButton(
                onClick = onClose,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                modifier = Modifier
                    .weight(0.7f)
                    .height(48.dp),
            ) {
                Text("ЗАКРИТИ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PhoneBatteryAppView(
    hud: GameHudState,
    batteryAccent: Color,
    onUsePowerBank: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = Color(0xFF141D32),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, batteryAccent.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "БАТАРЕЯ СМАРТФОНА",
                        color = batteryAccent,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                    )
                    Text(
                        text = if (hud.isPhoneCharging) "⚡ ЗАРЯДЖАЄТЬСЯ ${hud.phoneBattery}%" else "${hud.phoneBattery}%",
                        color = batteryAccent,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                    )
                }
                LinearProgressIndicator(
                    progress = { (hud.phoneBattery / 100f).coerceIn(0f, 1f) },
                    color = batteryAccent,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp)),
                )
                Text(
                    text = if (hud.isPhoneCharging) {
                        "Телефон стоїть на зарядці у Домі героїв (${if (hud.fastChargerOwned) "Швидка 65W" else "Стандартна"})."
                    } else {
                        "Порада: заряджай вдома або купуй павербанки та 65W зарядку в магазині «ТехноМаркет»."
                    },
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                )
            }
        }
        Surface(
            color = Color(0xFF141D32),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("МОДУЛІ ТА ГАДЖЕТИ", color = SunsetGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "• Павербанки в рюкзаку: ${hud.powerBankCount} шт.\n" +
                        "• Домашня 65W зарядка: ${if (hud.fastChargerOwned) "Встановлено ✓" else "Немає (ТехноМаркет)"}\n" +
                        "• Еко-оптимізатор батареї: ${if (hud.batterySaverOwned) "Активний ✓" else "Немає (ТехноМаркет)"}\n" +
                        "• HD-об'єктив 2x для камери: ${if (hud.hdCameraLensOwned) "Встановлено ✓" else "Немає (ТехноМаркет)"}",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                )
            }
        }
        Button(
            onClick = onUsePowerBank,
            enabled = hud.powerBankCount > 0 && hud.phoneBattery < 100,
            colors = ButtonDefaults.buttonColors(
                containerColor = SkyBlue,
                contentColor = DeepNight,
                disabledContainerColor = Color(0xFF1F2B42),
                disabledContentColor = TextMuted,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("phone_use_powerbank_button"),
        ) {
            Text(
                text = when {
                    hud.phoneBattery >= 100 -> "ЗАРЯД ПОВНИЙ (100%)"
                    hud.powerBankCount > 0 -> "ПІДКЛЮЧИТИ ПАВЕРБАНК (+55%) • ×${hud.powerBankCount}"
                    else -> "НЕМАЄ ПАВЕРБАНКІВ (КУПИ У ТЕХНОМАРКЕТІ)"
                },
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PhoneCameraViewfinderOverlay(
    hud: GameHudState,
    photos: List<TechPhoto>,
    batteryAccent: Color,
    onBackHome: () -> Unit,
    onTakePhoto: (Boolean) -> Unit,
    onDeletePhoto: (Long) -> Unit,
    onLookDrag: (Float, Float) -> Unit,
    onClose: () -> Unit,
) {
    var zoom2x by remember { mutableStateOf(false) }
    var flashTick by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<TechPhoto?>(null) }

    val flashAlpha by animateFloatAsState(
        targetValue = if (flashTick) 0.78f else 0f,
        animationSpec = tween(durationMillis = if (flashTick) 60 else 220),
        label = "shutter_flash",
    )
    LaunchedEffect(flashTick) {
        if (flashTick) {
            delay(85L)
            flashTick = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp)
            .testTag("phone_camera_viewfinder"),
    ) {
        // Viewfinder frame + touch-drag to aim live 3D camera
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .border(2.dp, SkyBlue.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onLookDrag(dragAmount.x * 0.72f, dragAmount.y * 0.45f)
                    }
                },
        ) {
            // Subtle rule-of-thirds & framing corner brackets over transparent 3D GL world
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val pad = if (zoom2x) 0.25f else 0.08f
                val left = w * pad
                val right = w * (1f - pad)
                val top = h * pad
                val bottom = h * (1f - pad)
                val corner = 34f
                val lineCol = if (zoom2x) SunsetGold.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.72f)
                val stroke = 3.5f

                // Corner brackets
                drawLine(lineCol, Offset(left, top), Offset(left + corner, top), stroke)
                drawLine(lineCol, Offset(left, top), Offset(left, top + corner), stroke)
                drawLine(lineCol, Offset(right, top), Offset(right - corner, top), stroke)
                drawLine(lineCol, Offset(right, top), Offset(right, top + corner), stroke)
                drawLine(lineCol, Offset(left, bottom), Offset(left + corner, bottom), stroke)
                drawLine(lineCol, Offset(left, bottom), Offset(left, bottom - corner), stroke)
                drawLine(lineCol, Offset(right, bottom), Offset(right - corner, bottom), stroke)
                drawLine(lineCol, Offset(right, bottom), Offset(right, bottom - corner), stroke)

                // Center focus reticle
                val cx = w * 0.5f
                val cy = h * 0.5f
                drawCircle(lineCol.copy(alpha = 0.55f), radius = 18f, center = Offset(cx, cy), style = Stroke(width = 2f))
                drawCircle(SunsetGold, radius = 3f, center = Offset(cx, cy))
            }

            if (flashAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = flashAlpha)),
                )
            }

            // Top viewfinder controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0x8808101E))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBackHome,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA162034))
                            .testTag("camera_back_home_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "КАМЕРА • ${hud.currentCityName}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "${hud.nearestLandmark} • ${hud.timeFormatted}",
                            color = SkyBlue,
                            fontSize = 10.sp,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = if (zoom2x) SunsetGold else Color(0xAA162034),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (hud.hdCameraLensOwned) SunsetGold else TextMuted),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                if (hud.hdCameraLensOwned) zoom2x = !zoom2x
                            }
                            .testTag("camera_zoom_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Filled.ZoomIn,
                                contentDescription = "Зум 2x",
                                tint = if (zoom2x) DeepNight else SunsetGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = when {
                                    zoom2x -> "2x HD"
                                    hud.hdCameraLensOwned -> "1x / 2x"
                                    else -> "1x (2x Техно)"
                                },
                                color = if (zoom2x) DeepNight else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Surface(
                        color = Color(0xAA162034),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "${hud.phoneBattery}%",
                            color = batteryAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA162034))
                            .testTag("camera_close_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Закрити камеру", tint = Color.White)
                    }
                }
            }

            // Bottom shutter & thumbnail gallery dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color(0x9908101E))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (photos.isEmpty()) {
                    Text(
                        text = "Потягни екран щоб навести • Зроби перше зимове фото!",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(photos, key = { it.id }) { photo ->
                            Surface(
                                color = Color(0xFF141D32),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.2.dp, SkyBlue.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .size(width = 76.dp, height = 48.dp)
                                    .clickable { previewPhoto = photo }
                                    .testTag("camera_thumb_${photo.id}"),
                            ) {
                                DecodedPhotoImage(
                                    filePath = photo.filePath,
                                    thumbnail = true,
                                    contentDescription = "Фото ${photo.locationLabel}",
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Big tactile camera shutter button
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .border(3.dp, Color.White, CircleShape)
                        .background(Color(0x33FFFFFF))
                        .clickable {
                            flashTick = true
                            onTakePhoto(zoom2x)
                        }
                        .testTag("camera_shutter_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                    )
                }
            }

            // Full-screen photo preview overlay inside Camera app
            previewPhoto?.let { activePhoto ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xE6050912))
                        .padding(16.dp)
                        .testTag("photo_preview_overlay"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = Color(0xFF0E1728),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, SkyBlue),
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .fillMaxHeight(0.92f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(activePhoto.locationLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Знято о ${activePhoto.timestampLabel}", color = SunsetGold, fontSize = 11.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(
                                        onClick = {
                                            onDeletePhoto(activePhoto.id)
                                            previewPhoto = null
                                        },
                                        modifier = Modifier.size(48.dp).testTag("delete_photo_button"),
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Видалити фото", tint = ActionCrimson)
                                    }
                                    IconButton(
                                        onClick = { previewPhoto = null },
                                        modifier = Modifier.size(48.dp).testTag("close_photo_preview_button"),
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Закрити перегляд", tint = Color.White)
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black),
                            ) {
                                DecodedPhotoImage(
                                    filePath = activePhoto.filePath,
                                    thumbnail = false,
                                    contentDescription = activePhoto.locationLabel,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DecodedPhotoImage(
    filePath: String,
    thumbnail: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = filePath, key2 = thumbnail) {
        value = withContext(Dispatchers.IO) {
            try {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = if (thumbnail) 2 else 1
                }
                BitmapFactory.decodeFile(filePath, opts)?.asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
    }
    val img = bmp
    if (img != null) {
        Image(
            bitmap = img,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(Color(0xFF1A2438)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = SkyBlue.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
        }
    }
}
