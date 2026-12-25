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
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Person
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
import com.example.game.LanUiState
import com.example.game.VehicleType
import com.example.ui.theme.ActionCrimson
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.DeepNight
import com.example.ui.theme.HeroOneAccent
import com.example.ui.theme.HeroThreeAccent
import com.example.ui.theme.HeroFourAccent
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
    onLoadSlot: (Int) -> Unit,
    onSetLocalNickname: (String) -> Unit = {},
    onOpenInventory: () -> Unit = {},
    onToggleSound: () -> Unit = {},
    lanState: LanUiState = LanUiState(),
    onLanStartDiscovery: () -> Unit = {},
    onLanRefreshRooms: () -> Unit = {},
    onLanClearMessages: () -> Unit = {},
    onLanCreateRoom: (String) -> Unit = {},
    onLanJoinRoom: (code: String, nickname: String, manualIp: String?) -> Unit = { _, _, _ -> },
    onLanAssignRole: (targetClientId: String, heroId: Int) -> Unit = { _, _ -> },
    onLanLeaveRoom: () -> Unit = {},
    onLanStartGame: () -> Unit = {},
) {
    var editingHeroId by remember { mutableStateOf<Int?>(null) }
    var draftName by remember { mutableStateOf("") }
    var showLanDialog by remember { mutableStateOf(false) }
    var showSavesDialog by remember { mutableStateOf(false) }
    var showLocalNickDialog by remember { mutableStateOf(false) }
    var localNickDraft by remember(hud.playerNickname) { mutableStateOf(hud.playerNickname) }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = SkyBlue,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "ЗИМОВИЙ СЕЗОН • 20×20 КМ • 3 ГЕРОЇ",
                            color = DeepNight,
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp, fontSize = 10.sp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                    Surface(
                        color = Color(0xCC111A2E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (hud.soundEnabled) SunsetGold.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .clickable(onClick = onToggleSound)
                            .testTag("title_music_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (hud.soundEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                                contentDescription = "Новорічна музика",
                                tint = if (hud.soundEnabled) SunsetGold else TextMuted,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = if (hud.soundEnabled) "МУЗИКА" else "ТИША",
                                color = if (hud.soundEnabled) SunsetGold else TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Text(
                    text = "ВЕЛИКА ДИМЕРКА",
                    color = SunsetGold,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 38.sp, lineHeight = 38.sp),
                )
                // Direct nickname pill (no Google registration needed!)
                Surface(
                    color = Color(0xD9101C32),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, RadarMint.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .clickable {
                            localNickDraft = hud.playerNickname
                            showLocalNickDialog = true
                        }
                        .testTag("local_nickname_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = RadarMint, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Ім'я без входу: ${hud.playerNickname}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Icon(Icons.Filled.Edit, contentDescription = "Змінити ім'я", tint = SunsetGold, modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onPlay,
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = DeepNight),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .width(132.dp)
                            .height(52.dp)
                            .testTag("play_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "ГРАТИ",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp),
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenInventory,
                        border = BorderStroke(1.8.dp, Color(0xFFFF9F2E)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("title_inventory_button"),
                    ) {
                        Icon(Icons.Filled.Backpack, contentDescription = null, tint = Color(0xFFFF9F2E), modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ІНВЕНТАР",
                            color = Color(0xFFFF9F2E),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        )
                    }
                    OutlinedButton(
                        onClick = { showSavesDialog = true },
                        border = BorderStroke(1.6.dp, RadarMint),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("title_saves_button"),
                    ) {
                        Text(
                            text = "СЛОТИ",
                            color = RadarMint,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showLanDialog = true; onLanClearMessages() },
                    border = BorderStroke(
                        1.5.dp,
                        if (lanState.isConnected) RadarMint else SkyBlue.copy(alpha = 0.85f),
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("online_lobby_button"),
                ) {
                    Text(
                        text = if (lanState.roomCode != null) {
                            "LAN КІМНАТА #${lanState.roomCode} (${lanState.members.size}/4)"
                        } else {
                            "LAN-КІМНАТА (до 4 гравців)"
                        },
                        color = if (lanState.isConnected) RadarMint else SkyBlue,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    )
                }
            }

            // Right Column: Four Real Hero Portrait Cards in a clean 2x2 grid (Діма, Артем, Каріна, Марко)
            Column(
                modifier = Modifier.widthIn(max = 310.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "ГОЛОВНІ ГЕРОЇ (4)",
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
                        modifier = Modifier.width(142.dp).testTag("select_hero_1_card"),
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
                        modifier = Modifier.width(142.dp).testTag("select_hero_2_card"),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                        modifier = Modifier.width(142.dp).testTag("select_hero_3_card"),
                    )
                    HeroCard(
                        name = hud.hero4Name,
                        badge = "ГЕРОЙ 4",
                        petLabel = "Мажор • рижий",
                        petDotColor = Color(0xFFEC7C22),
                        resId = R.drawable.hero_4_portrait,
                        accent = HeroFourAccent,
                        selected = hud.activeHeroId == 3,
                        onClick = { onSelectHero(3) },
                        onEdit = {
                            editingHeroId = 3
                            draftName = hud.hero4Name
                        },
                        modifier = Modifier.width(142.dp).testTag("select_hero_4_card"),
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

    if (showLocalNickDialog) {
        AlertDialog(
            onDismissRequest = { showLocalNickDialog = false },
            containerColor = AsphaltDark,
            title = { Text("Твоє ім'я (без Google)", color = SunsetGold) },
            text = {
                OutlinedTextField(
                    value = localNickDraft,
                    onValueChange = { localNickDraft = it.take(16) },
                    singleLine = true,
                    placeholder = { Text("Наприклад: Player1") },
                    label = { Text("Нікнейм гравця") },
                    modifier = Modifier.fillMaxWidth().testTag("local_nickname_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetLocalNickname(localNickDraft)
                        showLocalNickDialog = false
                    },
                    modifier = Modifier.height(48.dp).testTag("local_nickname_save_button"),
                ) {
                    Text("ЗБЕРЕГТИ", color = RadarMint)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLocalNickDialog = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("СКАСУВАТИ", color = TextMuted)
                }
            },
        )
    }

    if (showSavesDialog) {
        SaveSlotsDialog(
            hud = hud,
            allowSave = false,
            onSaveSlot = {},
            onLoadSlot = { slot ->
                showSavesDialog = false
                onLoadSlot(slot)
            },
            onDismiss = { showSavesDialog = false },
        )
    }

    if (showLanDialog) {
        LanMultiplayerDialog(
            hud = hud,
            lanState = lanState,
            onStartDiscovery = onLanStartDiscovery,
            onRefreshRooms = onLanRefreshRooms,
            onClearMessages = onLanClearMessages,
            onCreateRoom = { nick ->
                onSetLocalNickname(nick)
                onLanCreateRoom(nick)
            },
            onJoinRoom = { code, nick, manualIp ->
                onSetLocalNickname(nick)
                onLanJoinRoom(code, nick, manualIp)
            },
            onAssignRole = onLanAssignRole,
            onLeaveRoom = onLanLeaveRoom,
            onStartRoomGame = {
                showLanDialog = false
                onLanStartGame()
            },
            onEnterStartedGame = {
                showLanDialog = false
                onPlay()
            },
            onDismiss = { showLanDialog = false },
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, accent, CircleShape),
                )
                Text(badge, color = accent, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                Text(
                    text = name,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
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
    onOpenInventory: () -> Unit = {},
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onTriggerWanted: () -> Unit,
    onClearWanted: () -> Unit,
    onReturnToTitle: () -> Unit,
) {
    var showSavesDialog by remember { mutableStateOf(false) }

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
                        onClick = { showSavesDialog = true },
                        border = BorderStroke(1.5.dp, RadarMint),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_save_button"),
                    ) {
                        Text("СЛОТИ (10)", color = RadarMint, style = MaterialTheme.typography.labelLarge)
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
                    onClick = onOpenInventory,
                    border = BorderStroke(1.5.dp, Color(0xFFFF9F2E)),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_inventory_button"),
                ) {
                    Icon(Icons.Filled.Backpack, contentDescription = null, tint = Color(0xFFFF9F2E), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ІНВЕНТАР (${hud.playerNickname})", color = Color(0xFFFF9F2E), style = MaterialTheme.typography.labelLarge)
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

    if (showSavesDialog) {
        SaveSlotsDialog(
            hud = hud,
            allowSave = true,
            onSaveSlot = { slot ->
                onSaveSlot(slot)
                showSavesDialog = false
            },
            onLoadSlot = { slot ->
                onLoadSlot(slot)
                showSavesDialog = false
            },
            onDismiss = { showSavesDialog = false },
        )
    }
}

@Composable
private fun SaveSlotsDialog(
    hud: GameHudState,
    allowSave: Boolean,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AsphaltDark,
        title = { Text("ЗБЕРЕЖЕННЯ ГРИ (10 СЛОТІВ)", color = SunsetGold) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().height(260.dp),
            ) {
                items(hud.saveSlots) { slot ->
                    Surface(
                        color = if (slot.exists) Color(0xFF1A263C) else Color(0xFF111827),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (slot.exists) RadarMint.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "СЛОТ ${slot.slotId + 1}",
                                    color = SunsetGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                                Text(
                                    text = if (slot.exists) "${slot.heroName} • ${slot.cash} ₴" else "Порожній слот",
                                    color = if (slot.exists) Color.White else TextMuted,
                                    fontSize = 11.sp,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (allowSave) {
                                    TextButton(
                                        onClick = { onSaveSlot(slot.slotId) },
                                        modifier = Modifier.height(48.dp).testTag("save_slot_${slot.slotId}"),
                                    ) {
                                        Text("ЗБЕРЕГТИ", color = RadarMint, fontSize = 11.sp)
                                    }
                                }
                                if (slot.exists) {
                                    TextButton(
                                        onClick = { onLoadSlot(slot.slotId) },
                                        modifier = Modifier.height(48.dp).testTag("load_slot_${slot.slotId}"),
                                    ) {
                                        Text("ЗАВАНТ.", color = SkyBlue, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("ЗАКРИТИ", color = Color.White)
            }
        },
    )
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
