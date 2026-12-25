package com.example.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameHudState
import com.example.game.LanMultiplayerManager
import com.example.game.LanUiState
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

private data class HeroChoiceUi(
    val id: Int,
    val name: String,
    val portraitRes: Int,
    val accent: Color,
)

@Composable
fun LanMultiplayerDialog(
    hud: GameHudState,
    lanState: LanUiState,
    onStartDiscovery: () -> Unit,
    onRefreshRooms: () -> Unit,
    onClearMessages: () -> Unit,
    onCreateRoom: (String) -> Unit,
    onJoinRoom: (code: String, nickname: String, manualIp: String?) -> Unit,
    onAssignRole: (targetClientId: String, heroId: Int) -> Unit,
    onLeaveRoom: () -> Unit,
    onStartRoomGame: () -> Unit,
    onEnterStartedGame: () -> Unit,
    onDismiss: () -> Unit,
) {
    var nickInput by remember(hud.playerNickname) { mutableStateOf(hud.playerNickname) }
    var codeInput by remember { mutableStateOf("") }
    var manualIpInput by remember { mutableStateOf("") }
    var showManualIp by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onClearMessages()
        onStartDiscovery()
    }

    val heroChoices = remember(hud.hero1Name, hud.hero2Name, hud.hero3Name, hud.hero4Name) {
        listOf(
            HeroChoiceUi(0, hud.hero1Name, R.drawable.hero_1_portrait, HeroOneAccent),
            HeroChoiceUi(1, hud.hero2Name, R.drawable.hero_2_portrait, HeroTwoAccent),
            HeroChoiceUi(2, hud.hero3Name, R.drawable.hero_3_portrait, HeroThreeAccent),
            HeroChoiceUi(3, hud.hero4Name, R.drawable.hero_4_portrait, HeroFourAccent),
        )
    }

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AsphaltDark,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = if (lanState.isConnected) RadarMint else SkyBlue,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = if (lanState.roomCode != null) {
                            "LAN КІМНАТА #${lanState.roomCode} (${lanState.members.size}/${LanMultiplayerManager.MAX_PLAYERS})"
                        } else {
                            "LAN МУЛЬТИПЛЕЄР"
                        },
                        color = SunsetGold,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("lan_dialog_close_icon"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Закрити", tint = TextMuted)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!lanState.isConnected || lanState.roomCode == null) {
                    Text(
                        text = "Тільки локальна мережа (Wi-Fi або точка доступу). Без інтернету й без Google-акаунту.",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                    )

                    OutlinedTextField(
                        value = nickInput,
                        onValueChange = {
                            nickInput = it.take(16)
                            localError = null
                            onClearMessages()
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = RadarMint)
                        },
                        label = { Text("Твоє ім'я (унікальне в LAN)") },
                        placeholder = { Text("Наприклад: Player1") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lan_nickname_input"),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = {
                                codeInput = it.filter { ch -> ch.isDigit() }.take(4)
                                localError = null
                                onClearMessages()
                            },
                            label = { Text("Код (4 цифри)") },
                            placeholder = { Text("1234") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lan_code_input"),
                        )
                        Button(
                            onClick = {
                                val cleanNick = nickInput.trim()
                                if (cleanNick.isEmpty()) {
                                    localError = "Введіть ім'я гравця!"
                                } else {
                                    localError = null
                                    onCreateRoom(cleanNick)
                                }
                            },
                            enabled = !lanState.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = DeepNight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("lan_create_room_button"),
                        ) {
                            Text(
                                text = if (lanState.isBusy) "..." else "СТВОРИТИ",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val cleanNick = nickInput.trim()
                            val cleanManualIp = manualIpInput
                                .filter { it.isDigit() || it == '.' || it == ':' }
                                .trim()
                                .takeIf { showManualIp && it.isNotEmpty() }
                            val manualHostOnly = cleanManualIp?.substringBefore(':')
                            when {
                                cleanNick.isEmpty() -> localError = "Введіть ім'я гравця!"
                                codeInput.length != 4 -> localError = "Введіть рівно 4 цифри коду!"
                                manualHostOnly != null && lanState.localIp.isNotEmpty() && manualHostOnly == lanState.localIp ->
                                    localError = "Ти ввів свій власний IP (${lanState.localIp}). Введи IP телефона-хоста."
                                else -> {
                                    localError = null
                                    onClearMessages()
                                    onJoinRoom(codeInput, cleanNick, cleanManualIp)
                                }
                            }
                        },
                        enabled = !lanState.isBusy,
                        border = BorderStroke(1.6.dp, SkyBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lan_join_room_button"),
                    ) {
                        Text(
                            text = if (lanState.isBusy) "ПІДКЛЮЧЕННЯ..." else "ЗАЙТИ В КІМНАТУ",
                            color = SkyBlue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }

                    // Discovered LAN rooms list
                    Surface(
                        color = Color(0xFF10192A),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "КІМНАТИ В МЕРЕЖІ LAN (${lanState.discoveredRooms.size})",
                                    color = RadarMint,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                TextButton(
                                    onClick = onRefreshRooms,
                                    modifier = Modifier.height(48.dp).testTag("lan_refresh_button"),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Оновити", tint = SkyBlue, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ОНОВИТИ", color = SkyBlue, fontSize = 10.sp)
                                }
                            }
                            if (lanState.discoveredRooms.isEmpty()) {
                                Text(
                                    text = if (lanState.localIp.isNotEmpty()) {
                                        "Поки що кімнат немає. Твій IP: ${lanState.localIp}"
                                    } else {
                                        "Підключись до спільного Wi-Fi або точки доступу."
                                    },
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            } else {
                                lanState.discoveredRooms.forEach { room ->
                                    val isFull = room.playerCount >= room.maxPlayers
                                    Surface(
                                        color = if (codeInput == room.code) Color(0xFF1D2F4C) else Color(0xFF152238),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.2.dp,
                                            when {
                                                codeInput == room.code -> SunsetGold
                                                isFull -> ActionCrimson.copy(alpha = 0.5f)
                                                else -> RadarMint.copy(alpha = 0.45f)
                                            },
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isFull) {
                                                codeInput = room.code
                                                manualIpInput = room.hostIp
                                                localError = null
                                                onClearMessages()
                                            }
                                            .testTag("lan_discovered_room_${room.code}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "#${room.code} • Хост: ${room.hostNickname}",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "IP: ${room.hostIp} • ${room.memberNames.joinToString(", ")}",
                                                    color = TextMuted,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                )
                                            }
                                            Text(
                                                text = "${room.playerCount}/${room.maxPlayers}",
                                                color = if (isFull) ActionCrimson else RadarMint,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Optional manual IP fallback for routers blocking UDP broadcast
                    TextButton(
                        onClick = { showManualIp = !showManualIp },
                        modifier = Modifier.height(48.dp).testTag("lan_toggle_manual_ip"),
                    ) {
                        Text(
                            text = if (showManualIp) "Приховати ручний IP" else "Не видно кімнату? Ввести IP хоста",
                            color = TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                    if (showManualIp) {
                        OutlinedTextField(
                            value = manualIpInput,
                            onValueChange = {
                                manualIpInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ':' }.take(21)
                                localError = null
                                onClearMessages()
                            },
                            label = { Text("IP хоста (не твій!)") },
                            placeholder = { Text("Напр. 192.168.0.106") },
                            supportingText = if (lanState.localIp.isNotEmpty()) {
                                {
                                    Text(
                                        text = "Твій IP: ${lanState.localIp} — вводь IP створювача",
                                        color = TextMuted,
                                        fontSize = 10.sp,
                                    )
                                }
                            } else null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().testTag("lan_manual_ip_input"),
                        )
                    }
                } else {
                    // Inside an active LAN Room!
                    Surface(
                        color = Color(0xFF0E182B),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(2.dp, RadarMint),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("КОД КІМНАТИ (4 ЦИФРИ)", color = TextMuted, fontSize = 10.sp)
                                Text(
                                    text = lanState.roomCode.orEmpty(),
                                    color = RadarMint,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 4.sp,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (lanState.isHost) "ТИ СТВОРЮВАЧ" else "ТИ ГОСТЬ",
                                    color = if (lanState.isHost) SunsetGold else SkyBlue,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (lanState.localIp.isNotEmpty()) {
                                    Text(
                                        text = "IP: ${lanState.localIp}",
                                        color = TextMuted,
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = if (lanState.isHost) {
                            "Обери головного героя для кожного гравця (макс. 4):"
                        } else {
                            "Гравці в кімнаті (героїв обирає створювач):"
                        },
                        color = SunsetGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )

                    lanState.members.forEach { member ->
                        val assignedChoice = heroChoices.getOrElse(member.assignedHeroId) { heroChoices[0] }
                        val isMe = member.clientId == lanState.myClientId
                        Surface(
                            color = if (isMe) Color(0xFF1A2944) else Color(0xFF141F34),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (isMe) SunsetGold.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.14f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = buildString {
                                            append(member.nickname)
                                            if (member.isHost) append(" • ХОСТ")
                                            if (isMe) append(" (ти)")
                                        },
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Image(
                                            painter = painterResource(id = assignedChoice.portraitRes),
                                            contentDescription = assignedChoice.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .border(1.5.dp, assignedChoice.accent, CircleShape),
                                        )
                                        Text(
                                            text = assignedChoice.name,
                                            color = assignedChoice.accent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                if (lanState.isHost) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        heroChoices.chunked(2).forEach { pair ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                pair.forEach { hero ->
                                                    val selected = member.assignedHeroId == hero.id
                                                    Surface(
                                                        color = if (selected) hero.accent else Color(0xFF0E1524),
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(
                                                            1.4.dp,
                                                            if (selected) hero.accent else Color.White.copy(alpha = 0.22f),
                                                        ),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .clickable { onAssignRole(member.clientId, hero.id) }
                                                            .testTag("lan_assign_${member.clientId}_${hero.id}"),
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.Center,
                                                        ) {
                                                            Image(
                                                                painter = painterResource(id = hero.portraitRes),
                                                                contentDescription = null,
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .size(22.dp)
                                                                    .clip(CircleShape)
                                                                    .border(1.dp, if (selected) DeepNight else hero.accent, CircleShape),
                                                            )
                                                            Spacer(modifier = Modifier.width(5.dp))
                                                            Text(
                                                                text = hero.name,
                                                                color = if (selected) DeepNight else Color.White,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onLeaveRoom,
                        border = BorderStroke(1.2.dp, ActionCrimson.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lan_leave_room_button"),
                    ) {
                        Text("ПОКИНУТИ КІМНАТУ", color = ActionCrimson, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                val err = localError ?: lanState.errorMessage
                if (err != null) {
                    Surface(
                        color = ActionCrimson.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ActionCrimson.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err,
                            color = Color(0xFFFFA5AC),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                if (lanState.infoMessage != null && err == null) {
                    Text(
                        text = lanState.infoMessage,
                        color = RadarMint.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                    )
                }
            }
        },
        confirmButton = {
            if (lanState.isConnected && lanState.roomCode != null) {
                if (lanState.isHost) {
                    Button(
                        onClick = onStartRoomGame,
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = DeepNight),
                        modifier = Modifier.height(48.dp).testTag("lan_start_game_button"),
                    ) {
                        Text("СТАРТ ГРИ", fontWeight = FontWeight.Bold)
                    }
                } else if (lanState.status == "playing") {
                    Button(
                        onClick = onEnterStartedGame,
                        colors = ButtonDefaults.buttonColors(containerColor = RadarMint, contentColor = DeepNight),
                        modifier = Modifier.height(48.dp).testTag("lan_enter_game_button"),
                    ) {
                        Text("УВІЙТИ В ГРУ", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "Чекаємо хоста...",
                        color = SkyBlue,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp),
            ) {
                Text("ЗАКРИТИ", color = Color.White)
            }
        },
    )
}
