package com.example.ui

import android.graphics.Color as AndroidColor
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameHudState
import com.example.game.ShopKind
import com.example.game.WeaponType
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

private data class SenseiOutfit(
    val name: String,
    val subtitle: String,
    val price: Int,
    val shirt: Int,
    val sleeve: Int,
    val pants: Int,
    val shoe: Int,
)

private data class KopieykaProduct(
    val title: String,
    val subtitle: String,
    val healAmount: Int,
    val price: Int,
)

private data class AvroraProduct(
    val title: String,
    val subtitle: String,
    val armorAdd: Int,
    val healAdd: Int,
    val price: Int,
)

private data class TechProduct(
    val id: String,
    val title: String,
    val subtitle: String,
    val price: Int,
    val owned: Boolean = false,
)

@Composable
fun ShopOverlay(
    hud: GameHudState,
    shopKind: ShopKind,
    onClose: () -> Unit,
    onBuySenseiOutfit: (Int, String, Int, Int, Int, Int, Int) -> Unit,
    onBuyWeapon: (WeaponType) -> Unit,
    onBuyAmmoPack: (Int, Int) -> Unit,
    onStartRangeTraining: () -> Unit,
    onBuyKopieykaItem: (String, Int, Int) -> Unit,
    onBuyAvroraItem: (String, Int, Int, Int) -> Unit,
    onBuyShawarmaItem: (String, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onBuyTechItem: (String, Int) -> Unit = { _, _ -> },
) {
    var selectedHeroId by remember(hud.activeHeroId) { mutableIntStateOf(hud.activeHeroId) }

    val accentColor = when (shopKind) {
        ShopKind.SENSEI -> SunsetGold
        ShopKind.WEAPONS -> ActionCrimson
        ShopKind.KOPIEYKA -> Color(0xFFFF5252)
        ShopKind.AVRORA -> Color(0xFFFFD524)
        ShopKind.SHAWARMA -> Color(0xFFFF8C24)
        ShopKind.TECH -> SkyBlue
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8080D18))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = AsphaltDark,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(2.dp, accentColor),
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val icon = when (shopKind) {
                            ShopKind.SENSEI -> Icons.Filled.Checkroom
                            ShopKind.WEAPONS -> Icons.Filled.GpsFixed
                            ShopKind.KOPIEYKA -> Icons.Filled.Fastfood
                            ShopKind.AVRORA -> Icons.Filled.ShoppingBag
                            ShopKind.SHAWARMA -> Icons.Filled.Fastfood
                            ShopKind.TECH -> Icons.Filled.BatteryChargingFull
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = shopKind.titleUk, tint = accentColor)
                        }
                        Column {
                            Text(
                                text = shopKind.titleUk,
                                color = accentColor,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = shopKind.subtitleUk,
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            color = Color(0xFF142033),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RadarMint.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = "${hud.cash} ₴",
                                color = RadarMint,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1C263B))
                                .testTag("close_shop_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Закрити магазин", tint = Color.White)
                        }
                    }
                }

                when (shopKind) {
                    ShopKind.SENSEI -> {
                        val heroNames = listOf(hud.hero1Name, hud.hero2Name, hud.hero3Name, hud.hero4Name)
                        val heroAccents = listOf(HeroOneAccent, HeroTwoAccent, HeroThreeAccent, HeroFourAccent)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            heroNames.forEachIndexed { idx, name ->
                                val selected = selectedHeroId == idx
                                val accent = heroAccents[idx]
                                Surface(
                                    color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF182236),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { selectedHeroId = idx }
                                        .testTag("sensei_hero_tab_$idx"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = name,
                                            color = if (selected) accent else Color.White,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                }
                            }
                        }

                        val outfits = remember {
                            listOf(
                                SenseiOutfit(
                                    "Худі Димерка",
                                    "Темно-синя оверсайз худі + кроси",
                                    140,
                                    AndroidColor.rgb(34, 62, 128),
                                    AndroidColor.rgb(24, 48, 102),
                                    AndroidColor.rgb(32, 36, 48),
                                    AndroidColor.rgb(242, 244, 248),
                                ),
                                SenseiOutfit(
                                    "Спортивка Золото",
                                    "Чорно-золотий костюм Sensei Pro",
                                    210,
                                    AndroidColor.rgb(24, 26, 32),
                                    AndroidColor.rgb(242, 184, 34),
                                    AndroidColor.rgb(28, 30, 38),
                                    AndroidColor.rgb(255, 198, 42),
                                ),
                                SenseiOutfit(
                                    "М'ятний Стріт",
                                    "Свіжий стрітвір із сірими карго",
                                    180,
                                    AndroidColor.rgb(34, 204, 146),
                                    AndroidColor.rgb(26, 170, 120),
                                    AndroidColor.rgb(74, 82, 92),
                                    AndroidColor.rgb(248, 248, 250),
                                ),
                                SenseiOutfit(
                                    "Карміновий Бомбер",
                                    "Червона куртка + темний денім",
                                    220,
                                    AndroidColor.rgb(212, 42, 56),
                                    AndroidColor.rgb(32, 32, 38),
                                    AndroidColor.rgb(38, 52, 82),
                                    AndroidColor.rgb(240, 240, 240),
                                ),
                                SenseiOutfit(
                                    "Лаванда & Джинс",
                                    "Ніжний пастельний лук для міста",
                                    190,
                                    AndroidColor.rgb(186, 132, 244),
                                    AndroidColor.rgb(162, 110, 224),
                                    AndroidColor.rgb(58, 88, 142),
                                    AndroidColor.rgb(252, 250, 255),
                                ),
                                SenseiOutfit(
                                    "Тактичний Хакі",
                                    "Мілітарі комплект із берцями",
                                    260,
                                    AndroidColor.rgb(66, 86, 56),
                                    AndroidColor.rgb(54, 72, 46),
                                    AndroidColor.rgb(48, 56, 42),
                                    AndroidColor.rgb(28, 28, 30),
                                ),
                            )
                        }

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            items(outfits) { outfit ->
                                Surface(
                                    color = Color(0xFF182236),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onBuySenseiOutfit(
                                                selectedHeroId,
                                                outfit.name,
                                                outfit.shirt,
                                                outfit.sleeve,
                                                outfit.pants,
                                                outfit.shoe,
                                                outfit.price,
                                            )
                                        },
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
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(outfit.shirt))
                                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(outfit.pants))
                                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                                                )
                                            }
                                            Column {
                                                Text(outfit.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                                Text(outfit.subtitle, color = TextMuted, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Surface(
                                            color = SunsetGold,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text(
                                                    text = "${outfit.price} ₴",
                                                    color = DeepNight,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ShopKind.WEAPONS -> {
                        // Shooting range CTA + stats row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = onStartRangeTraining,
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = DeepNight),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f).height(50.dp).testTag("start_range_training_button"),
                            ) {
                                Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ТРЕНУВАТИСЬ У ТИРІ (БЕЗКОШТОВНО)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Surface(
                                color = Color(0xFF172338),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SkyBlue.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(0.7f).height(50.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text("Навичка: ${hud.weaponSkill}%", color = SunsetGold, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                    Text("Набої: ${hud.ammo}", color = SkyBlue, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        val guns = listOf(WeaponType.PISTOL, WeaponType.SHOTGUN, WeaponType.RIFLE)
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            items(guns) { w ->
                                val owned = w in hud.ownedWeapons
                                val selected = hud.activeWeapon == w
                                Surface(
                                    color = if (selected) Color(0xFF1F2D46) else Color(0xFF182236),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        if (selected) 2.dp else 1.dp,
                                        when {
                                            selected -> SunsetGold
                                            owned -> RadarMint.copy(alpha = 0.5f)
                                            else -> Color.White.copy(alpha = 0.14f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onBuyWeapon(w) }
                                        .testTag("weapon_card_${w.name}"),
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
                                            Icon(Icons.Filled.Security, contentDescription = null, tint = if (owned) RadarMint else ActionCrimson)
                                            Column {
                                                Text(w.titleUk, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "Дальність ${w.range.toInt()} м • Шкода ${w.damage} • ${if (w.pellets > 1) "${w.pellets} дробинки" else "Точний"}",
                                                    color = TextMuted,
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        }
                                        Surface(
                                            color = when {
                                                selected -> SunsetGold
                                                owned -> RadarMint
                                                else -> ActionCrimson
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text(
                                                    text = when {
                                                        selected -> "ОБРАНО"
                                                        owned -> "ВЗЯТИ"
                                                        else -> "${w.price} ₴"
                                                    },
                                                    color = if (selected || owned) DeepNight else Color.White,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onBuyAmmoPack(30, 80) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2B42)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(50.dp).testTag("buy_ammo_30"),
                                    ) {
                                        Text("+30 НАБОЇВ (80 ₴)", color = SkyBlue, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = { onBuyAmmoPack(80, 180) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2B42)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(50.dp).testTag("buy_ammo_80"),
                                    ) {
                                        Text("+80 НАБОЇВ (180 ₴)", color = SunsetGold, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    ShopKind.KOPIEYKA -> {
                        val items = remember {
                            listOf(
                                KopieykaProduct("Хот-дог Димерський", "Відновлює +25 здоров'я", 25, 40),
                                KopieykaProduct("Кава Лате + Круасан", "Відновлює +20 здоров'я", 20, 30),
                                KopieykaProduct("Гаряча Піца 4 Сири", "Відновлює +55 здоров'я", 55, 90),
                                KopieykaProduct("Енергетик + Обід", "Повне відновлення +100 HP", 100, 150),
                            )
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            items(items) { item ->
                                Surface(
                                    color = Color(0xFF182236),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onBuyKopieykaItem(item.title, item.healAmount, item.price) },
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
                                            Icon(Icons.Filled.Fastfood, contentDescription = null, tint = Color(0xFFFF6E6E))
                                            Column {
                                                Text(item.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                                Text(item.subtitle, color = RadarMint, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Surface(
                                            color = RadarMint,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text("${item.price} ₴", color = DeepNight, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ShopKind.AVRORA -> {
                        val items = remember {
                            listOf(
                                AvroraProduct("Легкий бронежилет", "Додає +50% броні", 50, 0, 180),
                                AvroraProduct("Посилений бронежилет", "Додає +100% броні", 100, 0, 320),
                                AvroraProduct("Аптечка ДСНС", "Лікує +70 здоров'я", 0, 70, 120),
                                AvroraProduct("Набір виживання PRO", "+50 HP та +50% броні", 50, 50, 260),
                            )
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            items(items) { item ->
                                Surface(
                                    color = Color(0xFF182236),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onBuyAvroraItem(item.title, item.armorAdd, item.healAdd, item.price) },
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
                                            Icon(Icons.Filled.Shield, contentDescription = null, tint = SkyBlue)
                                            Column {
                                                Text(item.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                                Text(item.subtitle, color = SkyBlue, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Surface(
                                            color = SunsetGold,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text("${item.price} ₴", color = DeepNight, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ShopKind.SHAWARMA -> {
                        val items = remember {
                            listOf(
                                AvroraProduct("Класична шаурма від Аслбека", "Курятина, соус часниковий, +45 HP", 0, 45, 60),
                                AvroraProduct("Подвійна з сиром", "Максимум м'яса та сиру • +80 HP +15% броні", 15, 80, 95),
                                AvroraProduct("Вогняна Димерка XL", "Гострий соус • +100 HP +25% броні", 25, 100, 120),
                                AvroraProduct("Зимовий гарячий чай", "З лимоном і медом — зігріває! +30 HP", 0, 30, 30),
                                AvroraProduct("Айран + Картопля фрі", "Свіжий айран і хрустка фрі • +50 HP", 10, 50, 55),
                            )
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            items(items) { item ->
                                Surface(
                                    color = Color(0xFF231812),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFF8C24).copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onBuyShawarmaItem(item.title, item.armorAdd, item.healAdd, item.price) }
                                        .testTag("shawarma_item_${item.price}"),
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
                                            Icon(Icons.Filled.Fastfood, contentDescription = null, tint = Color(0xFFFFA73B))
                                            Column {
                                                Text(item.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                                Text(item.subtitle, color = Color(0xFFFFD484), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Surface(
                                            color = Color(0xFFFF8C24),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text("${item.price} ₴", color = DeepNight, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ShopKind.TECH -> {
                        Surface(
                            color = Color(0xFF102038),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SkyBlue.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Заряд телефону: ${hud.phoneBattery}%",
                                    color = if (hud.phoneBattery <= 20) ActionCrimson else RadarMint,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "Павербанків: ${hud.powerBankCount} шт.",
                                    color = SkyBlue,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                        val items = listOf(
                            TechProduct("powerbank_1", "Павербанк 10000 мАг", "Додає +1 павербанк у рюкзак (+55% заряду кожен)", 120),
                            TechProduct("powerbank_pro", "Павербанк PRO 20000 мАг", "+2 павербанки + миттєво +30% заряду зараз", 220),
                            TechProduct("fast_charger", "Швидка зарядка 65W додому", "Заряджає телефон у Домі героїв у 3 рази швидше", 350, owned = hud.fastChargerOwned),
                            TechProduct("battery_saver", "Оптимізатор батареї EcoPro", "Телефон розряджається у 2 рази повільніше", 280, owned = hud.batterySaverOwned),
                            TechProduct("hd_lens", "HD-об'єктив для камери", "Відкриває 2x зум у додатку Камера", 420, owned = hud.hdCameraLensOwned),
                            TechProduct("earbuds", "Бездротові навушники Pro", "Економія заряду при прослуховуванні радіо поза авто", 240, owned = hud.wirelessEarbudsOwned),
                            TechProduct("instant_charge", "Експрес-зарядка на вітрині", "Миттєво заряджає телефон до 100%", 60),
                        )
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            items(items) { item ->
                                Surface(
                                    color = Color(0xFF142138),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, if (item.owned) RadarMint.copy(alpha = 0.65f) else SkyBlue.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onBuyTechItem(item.id, item.price) }
                                        .testTag("tech_item_${item.id}"),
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
                                            Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = if (item.owned) RadarMint else SkyBlue)
                                            Column {
                                                Text(item.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                                Text(item.subtitle, color = SkyBlue.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Surface(
                                            color = if (item.owned) RadarMint else SkyBlue,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text(
                                                    text = if (item.owned) "ВЖЕ Є" else "${item.price} ₴",
                                                    color = DeepNight,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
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
    }
}
