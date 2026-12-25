package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameHudState
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.DeepNight
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextMuted

@Composable
fun InventoryOverlay(
    hud: GameHudState,
    canUseConsumables: Boolean,
    onUseItem: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val activeHeroName = when (hud.activeHeroId) {
        1 -> hud.hero2Name
        2 -> hud.hero3Name
        3 -> hud.hero4Name
        else -> hud.hero1Name
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD0091122))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag("inventory_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = AsphaltDark,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(2.dp, SkyBlue.copy(alpha = 0.85f)),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Backpack,
                            contentDescription = "Інвентар",
                            tint = SunsetGold,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "ІНВЕНТАР • ${hud.playerNickname}",
                                color = SunsetGold,
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                            )
                            Text(
                                text = "Герой: $activeHeroName  •  Кіт: ${hud.activePetName}  •  ${hud.cash} ₴",
                                color = SkyBlue,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("inventory_close_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Закрити", tint = Color.White)
                    }
                }

                // Quick status chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatChip(label = "Здоров'я", value = "${hud.health}%", color = RadarMint, modifier = Modifier.weight(1f))
                    StatChip(label = "Броня", value = "${hud.armor}%", color = SkyBlue, modifier = Modifier.weight(1f))
                    StatChip(label = "Батарея", value = "${hud.phoneBattery}%", color = if (hud.phoneBattery <= 20) SunsetGold else RadarMint, modifier = Modifier.weight(1f))
                    StatChip(label = "Патрони", value = "${hud.ammo}", color = SunsetGold, modifier = Modifier.weight(1f))
                    StatChip(label = "Очки", value = "${hud.score}", color = Color(0xFFFF8F3C), modifier = Modifier.weight(1f))
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Text("ЇЖА ТА ЗИМОВІ НАПОЇ", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    item {
                        ConsumableRow(
                            icon = Icons.Filled.Restaurant,
                            title = "Гаряча шаурма від Аслбека",
                            subtitle = "+40 HP • +15 броні",
                            count = hud.shawarmaCount,
                            accent = Color(0xFFFF9838),
                            enabled = canUseConsumables && hud.shawarmaCount > 0,
                            onUse = { onUseItem("shawarma") },
                            tag = "use_shawarma_button",
                        )
                    }
                    item {
                        ConsumableRow(
                            icon = Icons.Filled.LocalCafe,
                            title = "Зимовий обліпиховий чай",
                            subtitle = "+30 HP • зігріває в мороз",
                            count = hud.winterTeaCount,
                            accent = SkyBlue,
                            enabled = canUseConsumables && hud.winterTeaCount > 0,
                            onUse = { onUseItem("tea") },
                            tag = "use_tea_button",
                        )
                    }
                    item {
                        ConsumableRow(
                            icon = Icons.Filled.Fastfood,
                            title = "Перекус із Копієчки",
                            subtitle = "+25 HP",
                            count = hud.snackCount,
                            accent = RadarMint,
                            enabled = canUseConsumables && hud.snackCount > 0,
                            onUse = { onUseItem("snack") },
                            tag = "use_snack_button",
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("ЕЛЕКТРОНІКА ТА ЗАРЯДКА", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    item {
                        ConsumableRow(
                            icon = Icons.Filled.BatteryChargingFull,
                            title = "Павербанк 10000 мАг",
                            subtitle = "+55% заряду телефону • зараз ${hud.phoneBattery}%",
                            count = hud.powerBankCount,
                            accent = SkyBlue,
                            enabled = canUseConsumables && hud.powerBankCount > 0 && hud.phoneBattery < 100,
                            onUse = { onUseItem("powerbank") },
                            tag = "use_powerbank_button",
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("ЗБРОЯ (${hud.ownedWeapons.size})", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            hud.ownedWeapons.forEach { w ->
                                val isActive = w == hud.activeWeapon
                                Surface(
                                    color = if (isActive) Color(0xFF1E3252) else Color(0xFF111A2C),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isActive) SunsetGold else Color.White.copy(alpha = 0.2f)),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(Icons.Filled.Security, contentDescription = null, tint = if (isActive) SunsetGold else TextMuted, modifier = Modifier.size(16.dp))
                                        Text(w.titleUk, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("ТРАНСПОРТ У ГАРАЖІ (${hud.unlockedVehicles.size})", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    item {
                        Surface(
                            color = Color(0xFF111A2C),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(20.dp))
                                Text(
                                    text = hud.unlockedVehicles.joinToString(" • ") { it.displayName },
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("ЗИМОВІ ПОДАРУНКИ (${hud.collectedGiftsCount}/${hud.totalGiftsCount})", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    item {
                        Surface(
                            color = Color(0xFF102422),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RadarMint.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Знайдено у Димерці та околицях",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 12.sp,
                                )
                                Text(
                                    text = "${hud.collectedGiftsCount}/${hud.totalGiftsCount}",
                                    color = RadarMint,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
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
private fun StatChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF111A2C),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, color = TextMuted, fontSize = 10.sp)
            Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ConsumableRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    count: Int,
    accent: Color,
    enabled: Boolean,
    onUse: () -> Unit,
    tag: String,
) {
    Surface(
        color = Color(0xFF152034),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = if (count > 0) 0.5f else 0.18f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                Column {
                    Text("$title  ×$count", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(subtitle, color = TextMuted, fontSize = 11.sp)
                }
            }
            Button(
                onClick = onUse,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = DeepNight,
                    disabledContainerColor = Color(0xFF223048),
                    disabledContentColor = TextMuted,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(tag),
            ) {
                Text(if (enabled) "ВЗЯТИ" else "×$count", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
