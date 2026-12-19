package com.example.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameHudState
import com.example.game.VehicleType
import com.example.ui.theme.ActionCrimson
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.DeepNight
import com.example.ui.theme.HeroOneAccent
import com.example.ui.theme.HeroThreeAccent
import com.example.ui.theme.HeroTwoAccent
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextMuted

@Composable
fun TitleScreenOverlay(
    hud: GameHudState,
    onSelectHero: (Int) -> Unit,
    onRenameHero: (Int, String) -> Unit,
    onPlay: () -> Unit,
    onLoadGame: () -> Unit,
    onCheckNickname: (String) -> Boolean,
) {
    var editingHeroId by remember { mutableStateOf<Int?>(null) }
    var draftName by remember { mutableStateOf("") }
    var showOnlineDialog by remember { mutableStateOf(false) }
    var nickInput by remember { mutableStateOf(hud.playerNickname) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xBB0C1220),
                        Color(0x280C1220),
                        Color(0xB80C1220),
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Column: Bold GTA Velyka Dymerka Title + Play CTA
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .padding(end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = SkyBlue,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = "30×30 КМ • 3 ГЕРОЇ • ОНЛАЙН СІТЬ • 6★",
                        color = DeepNight,
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp, fontSize = 11.sp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = "ВЕЛИКА ДИМЕРКА",
                    color = SunsetGold,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp, lineHeight = 40.sp),
                )
                Text(
                    text = "МАГАЗИНИ • ЛІЦЕЙ • ТЕЛЕФОН 911/112 • ТАНКИ І АВІАЦІЯ",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onPlay,
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = DeepNight),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .width(152.dp)
                            .height(54.dp)
                            .testTag("play_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ГРАТИ",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                        )
                    }
                    OutlinedButton(
                        onClick = { showOnlineDialog = true },
                        border = BorderStroke(1.8.dp, SkyBlue),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("online_lobby_button"),
                    ) {
                        Text(
                            text = "ОНЛАЙН СІТЬ",
                            color = SkyBlue,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        )
                    }
                    if (hud.hasSavedGame) {
                        OutlinedButton(
                            onClick = onLoadGame,
                            border = BorderStroke(1.8.dp, RadarMint),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("title_load_button"),
                        ) {
                            Text(
                                text = "ЗАТЯГТИ",
                                color = RadarMint,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            )
                        }
                    }
                }
            }

            // Right Column: Three Real Hero Portrait Cards side-by-side (Діма, Артем, Каріна)
            Column(
                modifier = Modifier.widthIn(max = 390.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "ГОЛОВНІ ГЕРОЇ",
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroCard(
                        name = hud.hero1Name,
                        badge = "ГЕРОЙ 1",
                        petLabel = "Мажор • рижий",
                        petDotColor = Color(0xFFEC7C22),
                        resId = R.drawable.hero_1_portrait,
                        accent = HeroOneAccent,
                        selected = hud.activeHeroId == 0,
                        onClick = { onSelectHero(0) },
                        onEdit = {
                            editingHeroId = 0
                            draftName = hud.hero1Name
                        },
                        modifier = Modifier.width(122.dp).testTag("select_hero_1_card"),
                    )
                    HeroCard(
                        name = hud.hero2Name,
                        badge = "ГЕРОЙ 2",
                        petLabel = "Фелікс • чорний",
                        petDotColor = Color(0xFF1A1D24),
                        resId = R.drawable.hero_2_portrait,
                        accent = HeroTwoAccent,
                        selected = hud.activeHeroId == 1,
                        onClick = { onSelectHero(1) },
                        onEdit = {
                            editingHeroId = 1
                            draftName = hud.hero2Name
                        },
                        modifier = Modifier.width(122.dp).testTag("select_hero_2_card"),
                    )
                    HeroCard(
                        name = hud.hero3Name,
                        badge = "ГЕРОЙ 3",
                        petLabel = "Фелікс • чорний",
                        petDotColor = Color(0xFF1A1D24),
                        resId = R.drawable.hero_3_portrait,
                        accent = HeroThreeAccent,
                        selected = hud.activeHeroId == 2,
                        onClick = { onSelectHero(2) },
                        onEdit = {
                            editingHeroId = 2
                            draftName = hud.hero3Name
                        },
                        modifier = Modifier.width(122.dp).testTag("select_hero_3_card"),
                    )
                }
            }
        }
    }

    editingHeroId?.let { id ->
        AlertDialog(
            onDismissRequest = { editingHeroId = null },
            containerColor = AsphaltDark,
            title = { Text("Ім'я героя ${id + 1}", color = SunsetGold) },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it.take(16) },
                    singleLine = true,
                    label = { Text("Введіть ім'я") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameHero(id, draftName)
                        editingHeroId = null
                    },
                ) {
                    Text("ЗБЕРЕГТИ", color = RadarMint)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingHeroId = null }) {
                    Text("СКАСУВАТИ", color = TextMuted)
                }
            },
        )
    }

    if (showOnlineDialog) {
        AlertDialog(
            onDismissRequest = { showOnlineDialog = false },
            containerColor = AsphaltDark,
            title = { Text("ОНЛАЙН СІТЬ • Вибір ніку", color = SunsetGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Введіть свій унікальний нік для гри онлайн в Димерці:", color = Color.White)
                    OutlinedTextField(
                        value = nickInput,
                        onValueChange = { nickInput = it.take(16); errorMessage = null },
                        label = { Text("Ваш нікнейм") },
                        singleLine = true,
                    )
                    if (errorMessage != null) {
                        Text(text = errorMessage ?: "", color = ActionCrimson, style = MaterialTheme.typography.labelMedium)
                    }
                    Text("Активні гравці в мережі: Артем99, Каріна_Про, Богдан_Укр, Тарас_Бровари", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ok = onCheckNickname(nickInput)
                        if (ok) {
                            showOnlineDialog = false
                            onPlay()
                        } else {
                            errorMessage = "Такий нік уже зайнятий! Оберіть інший."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = DeepNight),
                ) {
                    Text("Увійти в мережу")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOnlineDialog = false }) {
                    Text("Скасувати", color = Color.White)
                }
            },
        )
    }
}

@Composable
private fun HeroCard(
    name: String,
    badge: String,
    petLabel: String,
    petDotColor: Color,
    resId: Int,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) Color(0xEE18243A) else Color(0xCC111827),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) accent else Color.White.copy(alpha = 0.25f)),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Box {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, accent, CircleShape),
                )
                Text(badge, color = accent, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
                Text(
                    text = name,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    maxLines = 1,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0C1220))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(petDotColor)
                            .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                    )
                    Icon(Icons.Filled.Pets, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(11.dp))
                    Text(
                        text = petLabel,
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        maxLines = 1,
                    )
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Змінити ім'я",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun PauseMenuOverlay(
    hud: GameHudState,
    onResume: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenMap: () -> Unit,
    onSaveGame: () -> Unit,
    onTriggerWanted: () -> Unit,
    onClearWanted: () -> Unit,
    onReturnToTitle: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB0C1220)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = AsphaltDark,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(2.dp, SunsetGold),
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(20.dp),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("ПАУЗА", color = SunsetGold, style = MaterialTheme.typography.displaySmall)
                Text(
                    text = "Баланс: ${hud.cash} ₴  •  Очки: ${hud.score}",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = DeepNight),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("resume_button"),
                    ) {
                        Text("ПРОДОВЖИТИ", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onOpenGarage,
                        border = BorderStroke(1.5.dp, SkyBlue),
                        modifier = Modifier.weight(1f).height(50.dp),
                    ) {
                        Text("ГАРАЖ", color = SkyBlue, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenMap,
                        border = BorderStroke(1.5.dp, SunsetGold),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_map_button"),
                    ) {
                        Text("КАРТА", color = SunsetGold, style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onSaveGame,
                        border = BorderStroke(1.5.dp, RadarMint),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_save_button"),
                    ) {
                        Text("ЗБЕРЕГТИ", color = RadarMint, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onTriggerWanted,
                        border = BorderStroke(1.5.dp, SunsetGold),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("trigger_wanted_button"),
                    ) {
                        Text("+1★ ПОГОНЯ (${hud.wantedStars}/6)", color = SunsetGold, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                    }
                    OutlinedButton(
                        onClick = onClearWanted,
                        enabled = hud.wantedStars > 0,
                        border = BorderStroke(1.5.dp, if (hud.wantedStars > 0) RadarMint else Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.weight(0.72f).height(48.dp).testTag("clear_wanted_button"),
                    ) {
                        Text(
                            "ЗНЯТИ ★",
                            color = if (hud.wantedStars > 0) RadarMint else TextMuted,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        )
                    }
                }
                OutlinedButton(
                    onClick = onReturnToTitle,
                    border = BorderStroke(1.5.dp, ActionCrimson),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("ГОЛОВНЕ МЕНЮ", color = ActionCrimson, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun GarageOverlay(
    hud: GameHudState,
    onDismiss: () -> Unit,
    onSpawnVehicle: (VehicleType, Int) -> Unit,
    onRepaint: (Int) -> Unit,
    onUpgradeSpeed: () -> Unit,
    onUpgradeNitro: () -> Unit,
) {
    val paintColors = listOf(
        AndroidColor.rgb(224, 52, 56),
        AndroidColor.rgb(255, 184, 0),
        AndroidColor.rgb(42, 168, 255),
        AndroidColor.rgb(34, 200, 122),
        AndroidColor.rgb(245, 245, 250),
        AndroidColor.rgb(168, 72, 245),
    )
    var selectedPaint by remember { mutableStateOf(paintColors.first()) }

    val availableCars = listOf(
        VehicleType.BICYCLE,
        VehicleType.CLASSIC,
        VehicleType.SCOOTER,
        VehicleType.MINIBUS,
        VehicleType.SUV,
        VehicleType.SPORT,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC0A101E))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = AsphaltDark,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(2.dp, SunsetGold),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Left column: Title + Paint + Tuning
                Column(
                    modifier = Modifier.weight(0.9f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("ГАРАЖ ДИМЕРКИ", color = SunsetGold, style = MaterialTheme.typography.titleLarge)
                            Text("Баланс: ${hud.cash} ₴", color = RadarMint, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Закрити", tint = Color.White)
                        }
                    }

                    Text("КОЛІР КУЗОВА", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (col in paintColors) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(col))
                                    .border(
                                        if (selectedPaint == col) 3.dp else 1.dp,
                                        if (selectedPaint == col) Color.White else Color.White.copy(alpha = 0.2f),
                                        CircleShape,
                                    )
                                    .clickable {
                                        selectedPaint = col
                                        if (hud.inVehicle) onRepaint(col)
                                    },
                            )
                        }
                    }

                    Text("ТЮНІНГ АВТО", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    Button(
                        onClick = onUpgradeSpeed,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2B42)),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = SunsetGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Двигун ${hud.speedUpgradeLevel}/5  (${hud.speedUpgradeLevel * 300} ₴)", color = Color.White, fontSize = 13.sp)
                    }
                    Button(
                        onClick = onUpgradeNitro,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2B42)),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Нітро ${hud.nitroUpgradeLevel}/5  (${hud.nitroUpgradeLevel * 250} ₴)", color = Color.White, fontSize = 13.sp)
                    }
                }

                // Right column: Scrollable Vehicles list
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1.1f).height(250.dp),
                ) {
                    items(availableCars) { type ->
                        val unlocked = type in hud.unlockedVehicles
                        Surface(
                            color = Color(0xFF1B2438),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (unlocked) RadarMint.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSpawnVehicle(type, selectedPaint) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = SunsetGold)
                                    Column {
                                        Text(type.displayName, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                        Text("Макс. ${(type.maxSpeed * 3.8f).toInt()} км/год", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Text(
                                    text = if (unlocked) "ВИКЛИКАТИ" else "${type.price} ₴",
                                    color = if (unlocked) RadarMint else SunsetGold,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
