package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameHudState
import com.example.game.TrainDestination
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.DeepNight
import com.example.ui.theme.RadarMint
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextMuted

@Composable
fun TrainDestinationOverlay(
    hud: GameHudState,
    onSelectDestination: (TrainDestination) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD80A101E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = AsphaltDark,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(2.dp, SkyBlue),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
                            imageVector = Icons.Filled.Train,
                            contentDescription = "Маршрут потяга",
                            tint = SunsetGold,
                            modifier = Modifier.size(24.dp),
                        )
                        Column {
                            Text(
                                text = "ЕКСПРЕС ПОТЯГ • КУДИ ЇХАТИ?",
                                color = SunsetGold,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Зараз місто: ${hud.currentCityName} • Готівка: ${hud.cash} ₴",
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
                            .background(Color(0xFF1E2940))
                            .testTag("close_train_destinations_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Закрити меню маршрутів", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                for (dest in TrainDestination.entries) {
                    val isCurrent = hud.currentCityName.equals(dest.titleUk.substringBefore(" "), ignoreCase = true) ||
                        (dest == TrainDestination.DYMERKA && hud.currentCityName == "Велика Димерка")
                    val canAfford = hud.cash >= dest.fare
                    val accent = when {
                        isCurrent -> RadarMint
                        canAfford -> SkyBlue
                        else -> Color.White.copy(alpha = 0.35f)
                    }

                    Surface(
                        color = if (isCurrent) Color(0xFF162C2B) else Color(0xFF162034),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("train_dest_${dest.name.lowercase()}")
                            .clickable(enabled = canAfford) { onSelectDestination(dest) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = dest.titleUk,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                )
                                Text(
                                    text = if (isCurrent) "Поточна станція" else dest.subtitleUk,
                                    color = TextMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Surface(
                                color = if (dest.fare == 0) RadarMint else if (canAfford) SunsetGold else Color(0xFF2D3548),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = if (dest.fare == 0) "БЕЗКОШТ." else "${dest.fare} ₴",
                                    color = if (canAfford) DeepNight else Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
