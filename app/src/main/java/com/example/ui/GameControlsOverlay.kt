package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BuildingKind
import com.example.game.CameraMode
import com.example.game.ControlInput
import com.example.game.EndState
import com.example.game.GameHudState
import com.example.game.RadioStation
import com.example.game.WeaponType
import com.example.ui.theme.ActionCrimson
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.DeepNight
import com.example.ui.theme.HeroOneAccent
import com.example.ui.theme.HeroThreeAccent
import com.example.ui.theme.HeroFourAccent
import com.example.ui.theme.HeroTwoAccent
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold
import kotlin.math.hypot

@Composable
fun GameControlsOverlay(
    hud: GameHudState,
    input: ControlInput,
    onSwitchHero: () -> Unit,
    onEnterExitVehicle: () -> Unit,
    onToggleMission: () -> Unit,
    onToggleCamera: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenMap: () -> Unit,
    onSaveGame: () -> Unit,
    onCycleTime: () -> Unit,
    onToggleSound: () -> Unit,
    onPause: () -> Unit,
    onNextRadio: () -> Unit,
    onRobBank: () -> Unit,
    onOpenPhone: () -> Unit,
    onEnterBuilding: () -> Unit,
    onExitBuilding: () -> Unit,
    onOpenShop: () -> Unit,
    onCycleWeapon: () -> Unit,
    onPetCat: () -> Unit,
    onBoardTrain: () -> Unit,
    onExitTrain: () -> Unit,
    onSwitchTrainCompartment: () -> Unit,
    onOpenTrainDestinations: () -> Unit,
    onToggleUltraGraphics: () -> Unit = {},
) {
    // Track steering buttons independently so releasing one never sticks the other
    var leftSteerHeld by remember { mutableStateOf(false) }
    var rightSteerHeld by remember { mutableStateOf(false) }

    fun syncSteer() {
        input.steer = (if (rightSteerHeld) 1f else 0f) - (if (leftSteerHeld) 1f else 0f)
    }

    val sirenTransition = rememberInfiniteTransition(label = "wanted_siren")
    val sirenPulse by sirenTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "siren_pulse",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    // Right drag (+x) -> positive cameraYawDelta -> looks RIGHT
                    // Up drag (-y) -> negative cameraPitchDelta -> looks UP
                    input.cameraYawDelta += dragAmount.x * 0.72f
                    input.cameraPitchDelta += dragAmount.y * 0.45f
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        // Subtle first-person crosshair dot when walking on foot (turns crimson in punch/aim range!)
        if (hud.cameraMode == CameraMode.FIRST_PERSON && !hud.inVehicle) {
            val isSnowball = hud.activeWeapon == WeaponType.SNOWBALL
            val isGun = hud.activeWeapon != WeaponType.FIST && !isSnowball
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (isGun || isSnowball) 12.dp else if (hud.nearbyNpcInPunchRange) 10.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSnowball -> SkyBlue.copy(alpha = 0.90f)
                            isGun -> SunsetGold.copy(alpha = 0.85f)
                            hud.nearbyNpcInPunchRange -> ActionCrimson
                            else -> Color.White.copy(alpha = 0.72f)
                        },
                    )
                    .border(1.dp, Color(0x99000000), CircleShape),
            )
        }

        // TOP ROW: Compact Radar+Cash (Left), Mission Pill (Center), Hero Switcher+Actions (Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            // Left Column: Radar + Status Info + Balanced Left-Side Utility Bar (Карта, Гараж, Телефон, Час)
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    DymerkaRadar(
                        hud = hud,
                        size = 98.dp,
                        onClick = onOpenMap,
                        modifier = Modifier.testTag("radar_map_button"),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Surface(
                            color = AsphaltCard,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RadarMint.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = "${hud.cash} ₴",
                                color = RadarMint,
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                            )
                        }
                        // Health & Armor bars
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xBB101828))
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        ) {
                            Icon(Icons.Filled.LocalHospital, contentDescription = "Здоров'я", tint = if (hud.health < 35) ActionCrimson else RadarMint, modifier = Modifier.size(12.dp))
                            LinearProgressIndicator(
                                progress = { (hud.health / 100f).coerceIn(0f, 1f) },
                                color = if (hud.health < 35) ActionCrimson else RadarMint,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.width(42.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                            Icon(Icons.Filled.Shield, contentDescription = "Броня", tint = SkyBlue, modifier = Modifier.size(12.dp))
                            LinearProgressIndicator(
                                progress = { (hud.armor / 100f).coerceIn(0f, 1f) },
                                color = SkyBlue,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.width(32.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                        }
                        Surface(
                            color = AsphaltCard,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                                Text(
                                    text = hud.nearestLandmark,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                                Text(
                                    text = hud.districtLabel,
                                    color = SunsetGold.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    maxLines = 1,
                                )
                                if (hud.multiplayerRoomCode != null) {
                                    Text(
                                        text = "LAN #${hud.multiplayerRoomCode} • ${hud.multiplayerMembers.size}/4",
                                        color = RadarMint,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    )
                                }
                                if (hud.airAlertLevel != com.example.game.AirAlertLevel.NONE) {
                                    val aCol = if (hud.airAlertLevel == com.example.game.AirAlertLevel.RED_MISSILE) ActionCrimson else Color(0xFFFACC15)
                                    Text(
                                        text = hud.airAlertLevel.titleUk,
                                        color = aCol.copy(alpha = 0.65f + sirenPulse * 0.35f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    )
                                }
                                if (hud.isCurfew) {
                                    val curfewText = when {
                                        hud.curfewSafeAtHome -> if (hud.allHeroesHome) "01:00–05:00 • ВСІ 4 ГЕРОЇ ВДОМА" else "01:00–05:00 • ВДОМА (БЕЗПЕЧНО)"
                                        hud.curfewGraceSec > 0 -> "КОМЕНДАНТСЬКА • ДОДОМУ (${hud.curfewGraceSec}с)"
                                        else -> "ПОРУШЕННЯ КОМЕНДАНТСЬКОЇ!"
                                    }
                                    val curfewCol = when {
                                        hud.curfewSafeAtHome -> RadarMint
                                        hud.curfewGraceSec > 0 -> SunsetGold
                                        else -> ActionCrimson
                                    }
                                    Text(
                                        text = curfewText,
                                        color = if (hud.curfewSafeAtHome) curfewCol else curfewCol.copy(alpha = 0.7f + sirenPulse * 0.3f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }

                        // GTA III / V style 6-star wanted system indicator
                        val wantedActive = hud.wantedStars > 0
                    val borderCol = if (wantedActive) {
                        if (sirenPulse > 0.5f) ActionCrimson else SkyBlue
                    } else {
                        Color.White.copy(alpha = 0.16f)
                    }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (wantedActive) Color(0xD91A101C) else Color(0x88101828))
                            .border(1.2.dp, borderCol, RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                            for (starIdx in 1..6) {
                                val filled = starIdx <= hud.wantedStars
                                Icon(
                                    imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = if (filled) "Зірка розшуку $starIdx" else "Неактивна зірка $starIdx",
                                    tint = if (filled) {
                                        if (hud.wantedStars >= 4 && sirenPulse > 0.5f) ActionCrimson else SunsetGold
                                    } else {
                                        Color.White.copy(alpha = 0.30f)
                                    },
                                    modifier = Modifier
                                        .size(13.dp)
                                        .alpha(if (filled) 0.78f + sirenPulse * 0.22f else 1f),
                                )
                            }
                        }
                        if (wantedActive) {
                            LinearProgressIndicator(
                                progress = { hud.wantedCooldownProgress.coerceIn(0f, 1f) },
                                color = if (hud.wantedStars >= 6) ActionCrimson else SunsetGold,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .width(82.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = if (hud.policeCanSeePlayer) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    tint = if (hud.policeCanSeePlayer) ActionCrimson else RadarMint,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = if (hud.policeCanSeePlayer) "ПОЛІЦІЯ БАЧИТЬ" else "ПОЗА ПОЛЕМ ЗОРУ",
                                    color = if (hud.policeCanSeePlayer) ActionCrimson else RadarMint,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }
                }

                // Clean Left-Side Utility Bar placed directly below the radar/stats row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xD20F1728))
                        .border(1.dp, SunsetGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 3.dp, vertical = 1.dp),
                ) {
                    IconButton(onClick = onOpenMap, modifier = Modifier.testTag("map_button")) {
                        Icon(Icons.Filled.Map, contentDescription = "Карта", tint = SunsetGold)
                    }
                    IconButton(onClick = onOpenGarage, modifier = Modifier.testTag("garage_button")) {
                        Icon(Icons.Filled.Garage, contentDescription = "Гараж", tint = SkyBlue)
                    }
                    val phoneTint = when {
                        hud.isPhoneCharging -> RadarMint
                        hud.phoneDead -> ActionCrimson
                        hud.phoneBattery <= 20 -> SunsetGold
                        hud.showPhone -> RadarMint
                        else -> SkyBlue
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .testTag("phone_button")
                            .height(48.dp)
                            .clickable(onClick = onOpenPhone)
                            .padding(horizontal = 6.dp),
                    ) {
                        Icon(
                            Icons.Filled.PhoneAndroid,
                            contentDescription = "Телефон ${hud.phoneBattery}%",
                            tint = phoneTint,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (hud.isPhoneCharging) "⚡${hud.phoneBattery}%" else "${hud.phoneBattery}%",
                            color = phoneTint,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .testTag("time_toggle_button")
                            .height(48.dp)
                            .clickable(onClick = onCycleTime)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Filled.WbSunny, contentDescription = "Час доби", tint = SunsetGold, modifier = Modifier.size(16.dp))
                        val speedSuffix = if (hud.isCurfew && hud.curfewSpeedScale > 1.1f) {
                            val label = if (hud.curfewSpeedScale >= 7.5f) "8×" else "4.5×"
                            " $label"
                        } else ""
                        Text(
                            text = "${hud.timeFormatted}$speedSuffix",
                            color = SunsetGold,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }

            // Center: Mission pill + Airdrop / Drift Combo + Toast banner
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            ) {
                if (hud.activeMissionTitle != null) {
                    Surface(
                        color = AsphaltCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, SunsetGold),
                        modifier = Modifier.clickable(onClick = onToggleMission),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = SunsetGold, modifier = Modifier.size(16.dp))
                            Column {
                                Text(hud.activeMissionTitle, color = SunsetGold, style = MaterialTheme.typography.labelMedium)
                                Text(hud.activeMissionStep ?: "", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = "${hud.activeMissionTimeLeft}с",
                                color = if (hud.activeMissionTimeLeft < 15) ActionCrimson else RadarMint,
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                            )
                        }
                    }
                } else {
                    Surface(
                        color = SunsetGold.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .testTag("mission_start_button")
                            .clickable(onClick = onToggleMission),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = DeepNight, modifier = Modifier.size(15.dp))
                            val progressTag = if (hud.totalMissionsCount > 0) {
                                " (${hud.completedMissionsCount}/${hud.totalMissionsCount})"
                            } else ""
                            Text(
                                text = when {
                                    hud.canStartMissionLabel != null -> "МІСІЯ: ${hud.canStartMissionLabel} (+${hud.canStartMissionReward} ₴)"
                                    hud.campaignCompleted -> "КАМПАНІЯ ПРОЙДЕНА • БОГДАНІВКА$progressTag"
                                    else -> "ПОЧАТИ МІСІЮ$progressTag"
                                },
                                color = DeepNight,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Bandit Taxi Driver Boss HP Bar with real photo portrait
                val bossHp = hud.banditBossHpPercent
                AnimatedVisibility(visible = bossHp != null, enter = fadeIn(), exit = fadeOut()) {
                    if (bossHp != null) {
                        val hpPct = (bossHp * 100f).toInt().coerceIn(0, 100)
                        Surface(
                            color = Color(0xEE1A0E14),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.8.dp,
                                if (hud.banditBossFleeing) {
                                    SunsetGold.copy(alpha = 0.72f + sirenPulse * 0.28f)
                                } else {
                                    ActionCrimson
                                },
                            ),
                            modifier = Modifier.testTag("bandit_boss_hp_bar"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.bandit_taxi_portrait),
                                    contentDescription = "Бандит-таксист",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(1.8.dp, ActionCrimson, CircleShape),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "БАНДИТ-ТАКСИСТ",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 11.sp,
                                            ),
                                        )
                                        if (hud.banditBossFleeing) {
                                            Surface(
                                                color = SunsetGold,
                                                shape = RoundedCornerShape(6.dp),
                                            ) {
                                                Text(
                                                    text = "ТІКАЄ!",
                                                    color = DeepNight,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 9.sp,
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "$hpPct%",
                                            color = if (hud.banditBossFleeing) SunsetGold else ActionCrimson,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { bossHp.coerceIn(0f, 1f) },
                                        color = if (hud.banditBossFleeing) SunsetGold else ActionCrimson,
                                        trackColor = Color.White.copy(alpha = 0.2f),
                                        modifier = Modifier
                                            .width(168.dp)
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = hud.bankRobbing, enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        color = Color(0xEE181410),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, SunsetGold),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "ПОГРАБУВАННЯ БАНКУ... ${(hud.bankRobProgress * 100).toInt()}%",
                                color = SunsetGold,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            LinearProgressIndicator(
                                progress = { hud.bankRobProgress.coerceIn(0f, 1f) },
                                color = SunsetGold,
                                trackColor = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.width(150.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = hud.isBeingArrested, enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        color = Color(0xEE1C0F14),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, if (sirenPulse > 0.5f) ActionCrimson else SkyBlue),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "АРЕШТ! ВТІКАЙ!",
                                color = if (sirenPulse > 0.5f) ActionCrimson else SkyBlue,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            LinearProgressIndicator(
                                progress = { hud.arrestProgress.coerceIn(0f, 1f) },
                                color = ActionCrimson,
                                trackColor = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.width(140.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = hud.inInteriorName != null, enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        color = Color(0xDC101B2E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, SkyBlue.copy(alpha = 0.7f)),
                    ) {
                        val txt = if (hud.inInteriorKind == BuildingKind.WEAPON_SHOP) {
                            "${hud.inInteriorName} • Навичка тиру: ${hud.weaponSkill}%"
                        } else {
                            "Всередині: ${hud.inInteriorName}"
                        }
                        Text(
                            text = txt,
                            color = SkyBlue,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = hud.lockedBuildingHint != null && hud.inInteriorName == null, enter = fadeIn(), exit = fadeOut()) {
                    hud.lockedBuildingHint?.let { hint ->
                        Surface(
                            color = Color(0xD81D131A),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ActionCrimson.copy(alpha = 0.75f)),
                        ) {
                            Text(
                                text = hint,
                                color = Color(0xFFFFA8B0),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = hud.phoneCallStatus != null, enter = fadeIn(), exit = fadeOut()) {
                    hud.phoneCallStatus?.let { status ->
                        Surface(
                            color = Color(0xE00F231E),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.2.dp, RadarMint),
                        ) {
                            Text(
                                text = status,
                                color = RadarMint,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = hud.airdropActive, enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        color = Color(0xDD221B0A),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, SunsetGold),
                    ) {
                        Text(
                            text = "ЗОЛОТИЙ АЙРДРОП • ${hud.airdropDistanceM} м",
                            color = SunsetGold,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = hud.driftComboCash > 0, enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        color = Color(0xE0161028),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, HeroFourAccent),
                    ) {
                        Text(
                            text = "ДРИФТ x${hud.driftComboMultiplier} • +${hud.driftComboCash} ₴",
                            color = HeroFourAccent,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = hud.bannerText != null, enter = fadeIn(), exit = fadeOut()) {
                    hud.bannerText?.let { msg ->
                        Surface(
                            color = Color(0xEE101624),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, Color(hud.bannerColorHex)),
                        ) {
                            Text(
                                text = msg,
                                color = Color(hud.bannerColorHex),
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            // Right Column: Companion Cat + 4-Hero Switcher, and clean minimal Camera/Sound/Pause strip
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val catBorder = if (hud.activePetIsBlack) Color(0xFF94A3B8) else Color(0xFFEC7C22)
                    val catDot = if (hud.activePetIsBlack) Color(0xFF16181E) else Color(0xFFEC7C22)
                    Surface(
                        color = AsphaltCard,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.5.dp, catBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pet_cat_button")
                            .clickable(onClick = onPetCat),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(catDot)
                                    .border(1.2.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                            )
                            Icon(
                                imageVector = Icons.Filled.Pets,
                                contentDescription = "Погладити кота ${hud.activePetName}",
                                tint = if (hud.activePetIsBlack) Color.White else Color(0xFFFF9F43),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = hud.activePetName,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            )
                        }
                    }
                    HeroSwitcherPill(hud = hud, onSwitch = onSwitchHero)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val ultraOn = hud.ultraGraphicsEnabled
                    Surface(
                        color = if (ultraOn) Color(0xE6221C0C) else AsphaltCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.2.dp,
                            if (ultraOn) SunsetGold else Color.White.copy(alpha = 0.28f),
                        ),
                        modifier = Modifier
                            .testTag("toggle_ultra_graphics_button")
                            .height(48.dp)
                            .clickable(onClick = onToggleUltraGraphics),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 9.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = if (ultraOn) "Вимкнути ультра-графіку" else "Увімкнути ультра-графіку",
                                tint = if (ultraOn) SunsetGold else Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (ultraOn) "УЛЬТРА" else "СТАНД",
                                color = if (ultraOn) SunsetGold else Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            )
                        }
                    }
                    Surface(
                        color = AsphaltCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RadarMint.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .testTag("camera_toggle_button")
                            .height(48.dp)
                            .clickable(onClick = onToggleCamera),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Перемкнути камеру",
                                tint = RadarMint,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (hud.cameraMode == CameraMode.FIRST_PERSON) "1-ША" else "3-ТЯ",
                                color = RadarMint,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                    Surface(
                        color = AsphaltCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleSound, modifier = Modifier.testTag("sound_toggle_button")) {
                                Icon(
                                    if (hud.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = "Звук",
                                    tint = Color.White,
                                )
                            }
                            IconButton(onClick = onPause, modifier = Modifier.testTag("pause_button")) {
                                Icon(Icons.Filled.Pause, contentDescription = "Пауза", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // GTA-style Hero-to-Hero & Story Mission Dialogue Subtitles
        AnimatedVisibility(
            visible = hud.subtitleText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (hud.inVehicle || hud.isOnTrain) 118.dp else 16.dp),
        ) {
            hud.subtitleText?.let { line ->
                val accent = Color(hud.subtitleAccentHex)
                val who = if (!hud.subtitleTo.isNullOrBlank()) {
                    "${hud.subtitleSpeaker} → ${hud.subtitleTo}"
                } else {
                    hud.subtitleSpeaker ?: ""
                }
                Surface(
                    color = Color(0xDF0B1220),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.85f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (who.isNotBlank()) {
                            Text(
                                text = who.uppercase(),
                                color = accent,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            )
                        }
                        Text(
                            text = "«$line»",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        )
                    }
                }
            }
        }

        // BOTTOM CONTROLS: Wide ergonomic landscape layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (hud.inVehicle) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldActionButton(
                        label = "ЛІВО",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        accent = SkyBlue,
                        modifier = Modifier.size(width = 76.dp, height = 66.dp).testTag("steer_left_button"),
                        onPressedChange = {
                            leftSteerHeld = it
                            syncSteer()
                        },
                    )
                    HoldActionButton(
                        label = "ПРАВО",
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        accent = SkyBlue,
                        modifier = Modifier.size(width = 76.dp, height = 66.dp).testTag("steer_right_button"),
                        onPressedChange = {
                            rightSteerHeld = it
                            syncSteer()
                        },
                    )
                }
            } else {
                VirtualJoystick(
                    onChange = { x, y ->
                        input.moveX = x
                        input.moveY = y
                    },
                )
            }

            // Center compact Speedometer + Ukrainian Radio Switcher + Wheelie / Train gauge
            if (hud.inVehicle || hud.isOnTrain || hud.trainMode != com.example.game.TrainCarMode.NONE) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (hud.inVehicle && hud.canRobBank) {
                        Surface(
                            color = SunsetGold,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .testTag("rob_bank_car_button")
                                .height(48.dp)
                                .clickable(onClick = onRobBank),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Filled.Storefront, contentDescription = null, tint = DeepNight, modifier = Modifier.size(18.dp))
                                Text("ПОГРАБУВАТИ БАНК!", color = DeepNight, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    if (hud.inVehicle) {
                        Surface(
                            color = Color(0xE0101828),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (hud.radioStation == RadioStation.OFF) Color.White.copy(alpha = 0.25f) else SkyBlue,
                            ),
                            modifier = Modifier
                                .testTag("radio_switch_button")
                                .height(48.dp)
                                .clickable(onClick = onNextRadio),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (hud.radioStation == RadioStation.OFF) Icons.Filled.Radio else Icons.Filled.MusicNote,
                                    contentDescription = "Перемкнути радіо",
                                    tint = if (hud.radioStation == RadioStation.OFF) Color.White.copy(alpha = 0.6f) else SunsetGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column {
                                    Text(
                                        text = "${hud.radioFreq} • ${hud.radioTitle}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = if (hud.radioStation == RadioStation.OFF) "РАДІО ВИМК." else "${hud.radioStatus} • НАТИСНИ",
                                        color = SkyBlue.copy(alpha = 0.85f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    )
                                }
                            }
                        }
                    }
                    if (hud.isWheelieActive) {
                        Surface(
                            color = SunsetGold,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = if (hud.wheelieComboCash > 0) "СТАНТ! +${hud.wheelieComboCash} ₴" else "СТАНТ НА ЗАДНЬОМУ!",
                                color = DeepNight,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            )
                        }
                    } else if (hud.isOnTrain) {
                        Surface(
                            color = RadarMint,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "ЗАЧЕП НА ЕЛЕКТРИЧЦІ • +${hud.trainBonusCash} ₴",
                                color = DeepNight,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            )
                        }
                    } else if (hud.trainMode != com.example.game.TrainCarMode.NONE) {
                        val cabActive = hud.trainMode == com.example.game.TrainCarMode.DRIVER_CAB
                        Surface(
                            color = if (cabActive) SunsetGold else SkyBlue,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = hud.trainTravelBanner
                                    ?: hud.trainAtStationName?.let { "$it • Двері відчинено" }
                                    ?: if (cabActive) "КАБІНА МАШИНІСТА • ${hud.currentCityName}" else "У ВАГОНІ ПОТЯГА • ${hud.currentCityName}",
                                color = DeepNight,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Surface(
                        color = AsphaltCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val shownSpeed = if (hud.trainMode != com.example.game.TrainCarMode.NONE) hud.trainSpeedKmh else hud.speedKmh
                                Text(
                                    text = "$shownSpeed",
                                    color = Color.White,
                                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp, lineHeight = 26.sp),
                                )
                                Text("КМ/ГОД", color = SunsetGold, style = MaterialTheme.typography.labelSmall)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    when {
                                        hud.trainMode == com.example.game.TrainCarMode.DRIVER_CAB -> "Кабіна машиніста"
                                        hud.trainMode == com.example.game.TrainCarMode.PASSENGER -> "Електричка (Вагон)"
                                        hud.isOnTrain -> "Електричка"
                                        else -> hud.currentVehicleName
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                if (hud.isAircraft) {
                                    Text(
                                        text = "Висота: ${hud.altitudeMeters} м",
                                        color = RadarMint,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                    )
                                } else if (hud.inVehicle) {
                                    LinearProgressIndicator(
                                        progress = { hud.nitroPercent.coerceIn(0f, 1f) },
                                        color = if (hud.isWheelieActive) SunsetGold else SkyBlue,
                                        trackColor = Color.White.copy(alpha = 0.16f),
                                        modifier = Modifier.width(74.dp).height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Right side controls
            if (hud.inVehicle) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hud.isAircraft) {
                            HoldActionButton(
                                label = "ВГОРУ",
                                icon = Icons.Filled.ArrowUpward,
                                accent = RadarMint,
                                modifier = Modifier.size(width = 72.dp, height = 54.dp).testTag("ascend_button"),
                                onPressedChange = { input.ascendHeld = it },
                            )
                            HoldActionButton(
                                label = "ВНИЗ",
                                icon = Icons.Filled.ArrowDownward,
                                accent = SunsetGold,
                                modifier = Modifier.size(width = 72.dp, height = 54.dp).testTag("descend_button"),
                                onPressedChange = { input.descendHeld = it },
                            )
                        } else if (hud.isTank) {
                            TapActionButton(
                                label = "ГАРМАТА",
                                icon = Icons.Filled.GpsFixed,
                                accent = ActionCrimson,
                                onClick = { input.punchPressed = true },
                                modifier = Modifier.size(width = 78.dp, height = 54.dp).testTag("tank_cannon_button"),
                            )
                            TapActionButton(
                                label = "СИГНАЛ",
                                icon = Icons.Filled.NotificationsActive,
                                accent = SunsetGold,
                                onClick = { input.hornPressed = true },
                                modifier = Modifier.testTag("horn_button"),
                            )
                        } else if (hud.isBicycleOrScooter) {
                            HoldActionButton(
                                label = "СТАНТ",
                                icon = Icons.Filled.TwoWheeler,
                                accent = SunsetGold,
                                modifier = Modifier.size(width = 72.dp, height = 54.dp).testTag("wheelie_button"),
                                onPressedChange = { input.wheelieHeld = it },
                            )
                            TapActionButton(
                                label = "СТРИБ",
                                icon = Icons.Filled.ArrowUpward,
                                accent = SkyBlue,
                                onClick = { input.jumpPressed = true },
                                modifier = Modifier.testTag("bike_jump_button"),
                            )
                        } else {
                            TapActionButton(
                                label = "СИГНАЛ",
                                icon = Icons.Filled.NotificationsActive,
                                accent = SunsetGold,
                                onClick = { input.hornPressed = true },
                                modifier = Modifier.testTag("horn_button"),
                            )
                            HoldActionButton(
                                label = "НІТРО",
                                icon = Icons.Filled.Bolt,
                                accent = SkyBlue,
                                modifier = Modifier.size(width = 68.dp, height = 54.dp).testTag("nitro_button"),
                                onPressedChange = { input.nitro = it },
                            )
                        }
                        TapActionButton(
                            label = "ВИЙТИ",
                            icon = Icons.AutoMirrored.Filled.ExitToApp,
                            accent = ActionCrimson,
                            onClick = onEnterExitVehicle,
                            modifier = Modifier.testTag("exit_car_button"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldActionButton(
                            label = "ГАЛЬМО",
                            icon = null,
                            accent = ActionCrimson,
                            modifier = Modifier.size(width = 76.dp, height = 64.dp).testTag("brake_button"),
                            onPressedChange = {
                                input.brake = if (it) 1f else 0f
                                input.handbrake = it
                            },
                        )
                        HoldActionButton(
                            label = "ГАЗ",
                            icon = null,
                            accent = RadarMint,
                            modifier = Modifier.width(102.dp).height(64.dp).testTag("gas_button"),
                            onPressedChange = { input.throttle = if (it) 1f else 0f },
                        )
                    }
                }
            } else if (hud.trainMode != com.example.game.TrainCarMode.NONE) {
                val inCab = hud.trainMode == com.example.game.TrainCarMode.DRIVER_CAB
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = SkyBlue,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("switch_train_compartment_button")
                                .clickable(onClick = onSwitchTrainCompartment),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Filled.Train, contentDescription = null, tint = DeepNight, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (inCab) "У ВАГОН" else "КАБІНА МАШИНІСТА",
                                    color = DeepNight,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                )
                            }
                        }
                        Surface(
                            color = SunsetGold,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("train_destinations_button")
                                .clickable(onClick = onOpenTrainDestinations),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Filled.Map, contentDescription = null, tint = DeepNight, modifier = Modifier.size(18.dp))
                                Text("КУДИ ЇХАТИ (КИЇВ)", color = DeepNight, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                            }
                        }
                        Surface(
                            color = ActionCrimson,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("exit_train_button")
                                .clickable(onClick = onExitTrain),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text("ВИЙТИ", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                            }
                        }
                    }
                    if (inCab) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TapActionButton(
                                label = "ГУДОК",
                                icon = Icons.Filled.NotificationsActive,
                                accent = SunsetGold,
                                onClick = { input.hornPressed = true },
                                modifier = Modifier.testTag("train_horn_button"),
                            )
                            HoldActionButton(
                                label = "ГАЛЬМО",
                                icon = null,
                                accent = ActionCrimson,
                                modifier = Modifier.size(width = 76.dp, height = 60.dp).testTag("train_brake_button"),
                                onPressedChange = { input.brake = if (it) 1f else 0f },
                            )
                            HoldActionButton(
                                label = "ГАЗ",
                                icon = null,
                                accent = RadarMint,
                                modifier = Modifier.width(96.dp).height(60.dp).testTag("train_gas_button"),
                                onPressedChange = { input.throttle = if (it) 1f else 0f },
                            )
                        }
                    }
                }
            } else if (hud.isOnTrain) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = ActionCrimson,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .testTag("train_grab_button")
                            .clickable { input.trainGrabPressed = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Train, contentDescription = null, tint = Color.White)
                            Text("ЗІСКОЧИТИ", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Contextual building / interior / shop action row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hud.canOpenShopKind != null) {
                            Surface(
                                color = SunsetGold,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_shop_button")
                                    .clickable(onClick = onOpenShop),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.ShoppingBag, contentDescription = "Відкрити магазин", tint = DeepNight, modifier = Modifier.size(18.dp))
                                    Text("МАГАЗИН", color = DeepNight, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        if (hud.inInteriorName != null) {
                            Surface(
                                color = if (hud.nearExitDoor) RadarMint else Color(0xEE18263C),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, RadarMint),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("exit_building_button")
                                    .clickable(onClick = onExitBuilding),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ExitToApp,
                                        contentDescription = "Вийти з будівлі",
                                        tint = if (hud.nearExitDoor) DeepNight else RadarMint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (hud.nearExitDoor) "НА ВУЛИЦЮ" else "ВИЙТИ",
                                        color = if (hud.nearExitDoor) DeepNight else RadarMint,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        } else if (hud.canEnterBuildingLabel != null) {
                            Surface(
                                color = SkyBlue,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("enter_building_button")
                                    .clickable(onClick = onEnterBuilding),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.MeetingRoom, contentDescription = "Увійти в будівлю", tint = DeepNight, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "УВІЙТИ: ${hud.canEnterBuildingLabel}",
                                        color = DeepNight,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    )
                                }
                            }
                        }
                        if (hud.canSaveAtPoint) {
                            Surface(
                                color = Color(0xFF34E0FF),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("save_point_button")
                                    .clickable(onClick = onSaveGame),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, tint = DeepNight, modifier = Modifier.size(18.dp))
                                    Text("ЗБЕРЕГТИ", color = DeepNight, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        if (hud.canRobBank) {
                            Surface(
                                color = SunsetGold,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("rob_bank_button")
                                    .clickable(onClick = onRobBank),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = DeepNight, modifier = Modifier.size(18.dp))
                                    Text("ПОГРАБУВАТИ!", color = DeepNight, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        if (hud.canBoardTrain) {
                            Surface(
                                color = SkyBlue,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("board_train_button")
                                    .clickable(onClick = onBoardTrain),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.Train, contentDescription = null, tint = DeepNight, modifier = Modifier.size(18.dp))
                                    Text("УВІЙТИ В ПОТЯГ", color = DeepNight, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                                }
                            }
                        }
                        if (hud.canGrabTrain) {
                            Surface(
                                color = SunsetGold,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("train_grab_button")
                                    .clickable { input.trainGrabPressed = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.Train, contentDescription = null, tint = DeepNight, modifier = Modifier.size(18.dp))
                                    Text("ЗАЧЕП!", color = DeepNight, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        if (hud.canEnterVehicle) {
                            Surface(
                                color = RadarMint,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("enter_car_button")
                                    .clickable(onClick = onEnterExitVehicle),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = DeepNight, modifier = Modifier.size(18.dp))
                                    Text("СІСТИ: ${hud.nearbyVehicleName}", color = DeepNight, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                                }
                            }
                        }
                    }

                    // Primary Foot Controls Row: Weapon Switcher + Fire/Punch + Sprint + Jump
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val isSnowball = hud.activeWeapon == WeaponType.SNOWBALL
                        val hasGun = hud.activeWeapon != WeaponType.FIST && !isSnowball
                        val weaponBorder = when {
                            isSnowball -> SkyBlue
                            hasGun -> SunsetGold
                            else -> Color.White.copy(alpha = 0.25f)
                        }
                        Surface(
                            color = Color(0xDC121A2C),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, weaponBorder),
                            modifier = Modifier
                                .height(66.dp)
                                .testTag("switch_weapon_button")
                                .clickable(onClick = onCycleWeapon),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = when {
                                        isSnowball -> Icons.Filled.AcUnit
                                        hasGun -> Icons.Filled.GpsFixed
                                        else -> Icons.Filled.Security
                                    },
                                    contentDescription = "Змінити зброю",
                                    tint = when {
                                        isSnowball -> SkyBlue
                                        hasGun -> SunsetGold
                                        else -> Color.White.copy(alpha = 0.7f)
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = hud.activeWeapon.titleUk,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                )
                                if (isSnowball || hasGun) {
                                    Text(
                                        text = when {
                                            isSnowball -> "∞ сніжок"
                                            hud.inInteriorKind == BuildingKind.WEAPON_SHOP -> "ТИР ∞"
                                            else -> "${hud.ammo} патр."
                                        },
                                        color = if (isSnowball) SkyBlue else SunsetGold,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    )
                                }
                            }
                        }
                        TapActionButton(
                            label = when {
                                isSnowball -> "КИДОК"
                                hasGun -> "ВОГОНЬ"
                                else -> "УДАР"
                            },
                            icon = when {
                                isSnowball -> Icons.Filled.AcUnit
                                hasGun -> Icons.Filled.GpsFixed
                                else -> Icons.Filled.SportsMma
                            },
                            accent = when {
                                isSnowball -> SkyBlue
                                hasGun || hud.nearbyNpcInPunchRange -> ActionCrimson
                                else -> SunsetGold
                            },
                            onClick = { input.punchPressed = true },
                            modifier = Modifier.size(66.dp).testTag("punch_button"),
                        )
                        HoldActionButton(
                            label = "БІГ",
                            icon = Icons.Filled.DirectionsRun,
                            accent = SkyBlue,
                            modifier = Modifier.size(66.dp).testTag("sprint_button"),
                            onPressedChange = { input.sprint = it },
                        )
                        TapActionButton(
                            label = "СТРИБ",
                            icon = null,
                            accent = SunsetGold,
                            onClick = { input.jumpPressed = true },
                            modifier = Modifier.size(66.dp).testTag("jump_button"),
                        )
                    }
                }
            }
        }

        // Dramatic Wasted / Busted overlay with Hospital / Police Station respawn indicator
        if (hud.endState != EndState.NONE) {
            val isBusted = hud.endState == EndState.BUSTED
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isBusted) Color(0xAA0C1D3A) else Color(0xAA2E0B10)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = Color(0xEE101624),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(2.dp, if (isBusted) SkyBlue else ActionCrimson),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isBusted) "ЗААРЕШТОВАНО!" else "ВИ ЗАГИНУЛИ!",
                            color = if (isBusted) SkyBlue else ActionCrimson,
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp),
                        )
                        Text(
                            text = if (isBusted) "Доставка у відділок поліції..." else "Доставка до лікарні...",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSwitcherPill(hud: GameHudState, onSwitch: () -> Unit) {
    val activeAccent = when (hud.activeHeroId) {
        0 -> HeroOneAccent
        1 -> HeroTwoAccent
        2 -> HeroThreeAccent
        else -> HeroFourAccent
    }
    val activeName = when (hud.activeHeroId) {
        0 -> hud.hero1Name
        1 -> hud.hero2Name
        2 -> hud.hero3Name
        else -> hud.hero4Name
    }
    Surface(
        color = AsphaltCard,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, activeAccent),
        modifier = Modifier
            .testTag("switch_hero_button")
            .height(48.dp)
            .clickable(onClick = onSwitch),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            HeroAvatarThumb(resId = R.drawable.hero_1_portrait, selected = hud.activeHeroId == 0, accent = HeroOneAccent)
            HeroAvatarThumb(resId = R.drawable.hero_2_portrait, selected = hud.activeHeroId == 1, accent = HeroTwoAccent)
            HeroAvatarThumb(resId = R.drawable.hero_3_portrait, selected = hud.activeHeroId == 2, accent = HeroThreeAccent)
            HeroAvatarThumb(resId = R.drawable.hero_4_portrait, selected = hud.activeHeroId == 3, accent = HeroFourAccent)
            Column(modifier = Modifier.padding(start = 3.dp, end = 2.dp)) {
                Text(
                    text = activeName,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = "ЗМІНИТИ",
                    color = activeAccent,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                )
            }
        }
    }
}

@Composable
private fun HeroAvatarThumb(resId: Int, selected: Boolean, accent: Color) {
    Image(
        painter = painterResource(id = resId),
        contentDescription = "Портрет героя",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(if (selected) 38.dp else 30.dp)
            .clip(CircleShape)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) accent else Color.White.copy(alpha = 0.4f), CircleShape),
    )
}

@Composable
private fun VirtualJoystick(
    onChange: (Float, Float) -> Unit,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadius = 56f

    Box(
        modifier = Modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(Color(0x66101828))
            .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onChange(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onChange(0f, 0f)
                    },
                ) { change, dragAmount ->
                    change.consume()
                    val next = knobOffset + dragAmount
                    val len = hypot(next.x, next.y)
                    val clamped = if (len > maxRadius) next * (maxRadius / len) else next
                    knobOffset = clamped
                    onChange(clamped.x / maxRadius, -clamped.y / maxRadius)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(SunsetGold.copy(alpha = 0.95f), SunsetGold.copy(alpha = 0.6f)),
                    center = center + knobOffset,
                    radius = 44f,
                ),
                radius = 38f,
                center = center + knobOffset,
            )
        }
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    icon: ImageVector?,
    accent: Color,
    modifier: Modifier = Modifier,
    onPressedChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val currentCallback by rememberUpdatedState(onPressedChange)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (pressed) accent.copy(alpha = 0.9f) else Color(0xCC121A2A))
            .border(2.dp, accent, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    currentCallback(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        pressed = false
                        currentCallback(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (pressed) DeepNight else accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                color = if (pressed) DeepNight else Color.White,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun TapActionButton(
    label: String,
    icon: ImageVector?,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(width = 66.dp, height = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xCC121A2A))
            .border(2.dp, accent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}
