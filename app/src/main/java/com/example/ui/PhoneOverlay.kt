package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.PhoneAndroid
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.EmergencyService
import com.example.game.GameHudState
import com.example.ui.theme.ActionCrimson
import com.example.ui.theme.DeepNight
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextMuted

@Composable
fun PhoneOverlay(
    hud: GameHudState,
    onDialBeep: () -> Unit,
    onDialEmergency: (String, EmergencyService) -> Unit,
    onClose: () -> Unit,
) {
    var dialed by remember { mutableStateOf("") }
    var localHint by remember { mutableStateOf<String?>(null) }
    val isEmergencyNumber = dialed == "911" || dialed == "112"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99060A14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color(0xFF0E1525),
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(2.5.dp, SkyBlue.copy(alpha = 0.85f)),
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Phone status bar + close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhoneAndroid,
                            contentDescription = null,
                            tint = SkyBlue,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = "СМАРТФОН • ЕКСТРЕНИЙ ЗВ'ЯЗОК",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                            )
                            Text(
                                text = "Набери 911 або 112 та обери службу",
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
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

                // Live status banner if an emergency call was dispatched
                val activeStatus = hud.phoneCallStatus ?: localHint
                if (activeStatus != null) {
                    Surface(
                        color = if (hud.phoneCallStatus != null) Color(0xFF132D24) else Color(0xFF2B1820),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (hud.phoneCallStatus != null) RadarMint else SunsetGold,
                        ),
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

                // Two-column landscape phone body: Keypad (Left) + Service Choice (Right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // Left: Dialed display, quick 911/112 buttons, numeric keypad
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF141D32))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Number screen
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A101D))
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (dialed.isEmpty()) "Введіть 911 / 112" else dialed,
                                color = when {
                                    isEmergencyNumber -> RadarMint
                                    dialed.isEmpty() -> TextMuted
                                    else -> Color.White
                                },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = if (dialed.isEmpty()) 14.sp else 22.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            IconButton(
                                onClick = {
                                    if (dialed.isNotEmpty()) {
                                        dialed = dialed.dropLast(1)
                                        localHint = null
                                        onDialBeep()
                                    }
                                },
                                modifier = Modifier.size(48.dp).testTag("phone_backspace_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "Стерти цифру",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Quick 911 / 112 presets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Button(
                                onClick = {
                                    dialed = "911"
                                    localHint = null
                                    onDialBeep()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (dialed == "911") SunsetGold else Color(0xFF1F2D49),
                                    contentColor = if (dialed == "911") DeepNight else SunsetGold,
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("phone_quick_911"),
                            ) {
                                Text("911", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Button(
                                onClick = {
                                    dialed = "112"
                                    localHint = null
                                    onDialBeep()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (dialed == "112") SkyBlue else Color(0xFF1F2D49),
                                    contentColor = if (dialed == "112") DeepNight else SkyBlue,
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("phone_quick_112"),
                            ) {
                                Text("112", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }

                        // Keypad grid (1-9, *, 0, C)
                        val rows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                            listOf("*", "0", "C"),
                        )
                        for (row in rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (key in row) {
                                    DialKeyButton(
                                        label = key,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            onDialBeep()
                                            localHint = null
                                            if (key == "C") {
                                                dialed = ""
                                            } else if (dialed.length < 6) {
                                                dialed += key
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Right: Emergency Dispatch Service selection
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF141D32))
                            .border(
                                1.5.dp,
                                if (isEmergencyNumber) RadarMint else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(18.dp),
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (isEmergencyNumber) "З'ЄДНАНО ($dialed) — КОГО ВИКЛИКАТИ?" else "ОБЕРИ СЛУЖБУ ПІСЛЯ 911 / 112",
                            color = if (isEmergencyNumber) RadarMint else SunsetGold,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        )

                        EmergencyServiceCard(
                            title = "ПОЛІЦІЯ (102)",
                            subtitle = "Надсилає патруль з мигалками до тебе",
                            icon = Icons.Filled.LocalPolice,
                            accent = SkyBlue,
                            enabled = true,
                            highlighted = isEmergencyNumber,
                            testTagName = "call_police_button",
                            onClick = {
                                val num = if (isEmergencyNumber) dialed else "112"
                                dialed = num
                                localHint = null
                                onDialEmergency(num, EmergencyService.POLICE)
                            },
                        )

                        EmergencyServiceCard(
                            title = "ПОЖЕЖНИКИ ДСНС (101)",
                            subtitle = "Виїжджає червона пожежна машина",
                            icon = Icons.Filled.LocalFireDepartment,
                            accent = SunsetGold,
                            enabled = true,
                            highlighted = isEmergencyNumber,
                            testTagName = "call_fire_button",
                            onClick = {
                                val num = if (isEmergencyNumber) dialed else "112"
                                dialed = num
                                localHint = null
                                onDialEmergency(num, EmergencyService.FIRE)
                            },
                        )

                        EmergencyServiceCard(
                            title = "ШВИДКА ДОПОМОГА (103)",
                            subtitle = "Прибуває карета 103 та лікує здоров'я",
                            icon = Icons.Filled.LocalHospital,
                            accent = ActionCrimson,
                            enabled = true,
                            highlighted = isEmergencyNumber,
                            testTagName = "call_ambulance_button",
                            onClick = {
                                val num = if (isEmergencyNumber) dialed else "911"
                                dialed = num
                                localHint = null
                                onDialEmergency(num, EmergencyService.AMBULANCE)
                            },
                        )

                        OutlinedButton(
                            onClick = onClose,
                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("phone_put_away_button"),
                        ) {
                            Text("ПОКЛАСТИ В КИШЕНЮ", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialKeyButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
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
            Text(
                text = label,
                color = if (label == "C") ActionCrimson else Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun EmergencyServiceCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean,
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
            .height(54.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTagName),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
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
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(title, color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp))
                    Text(subtitle, color = TextMuted, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.Filled.Call, contentDescription = "Виклик", tint = accent, modifier = Modifier.size(20.dp))
        }
    }
}
