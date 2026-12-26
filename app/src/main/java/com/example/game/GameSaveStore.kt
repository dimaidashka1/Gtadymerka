package com.example.game

import android.content.Context
import android.util.Log

/**
 * Lightweight offline SharedPreferences persistence supporting up to 10 save slots for Velyka Dymerka 3D.
 */
class GameSaveStore(context: Context) {
    private val prefs = context.getSharedPreferences("dymerka_saves_v3", Context.MODE_PRIVATE)

    data class SavedData(
        val slotId: Int,
        val cash: Int,
        val score: Int,
        val health: Float,
        val armor: Float,
        val activeHeroId: Int,
        val heroNames: List<String>,
        val playerX: Float,
        val playerZ: Float,
        val speedUpgradeLevel: Int,
        val nitroUpgradeLevel: Int,
        val unlockedVehicles: Set<VehicleType>,
        val ownedWeapons: Set<WeaponType> = setOf(WeaponType.FIST),
        val weaponSkill: Int = 0,
        val phoneBattery: Float = 100f,
        val powerBankCount: Int = 1,
        val fastChargerOwned: Boolean = false,
        val batterySaverOwned: Boolean = false,
        val hdCameraLensOwned: Boolean = false,
        val wirelessEarbudsOwned: Boolean = false,
        val completedMissions: Set<MissionType> = emptySet(),
        val campaignCompleted: Boolean = false,
        val ultraGraphicsEnabled: Boolean = true,
        val timestamp: Long = System.currentTimeMillis(),
    )

    fun hasSave(slot: Int = 0): Boolean = try {
        prefs.getBoolean("has_save_$slot", false)
    } catch (_: Throwable) {
        false
    }

    fun getExistingSlots(): List<Int> {
        val list = mutableListOf<Int>()
        for (i in 0..9) {
            if (hasSave(i)) list.add(i)
        }
        return list
    }

    fun savePlayerNickname(nick: String) {
        val clean = nick.trim().take(16).ifEmpty { "Player1" }
        try {
            prefs.edit().putString("local_player_nickname", clean).apply()
        } catch (_: Throwable) {
        }
    }

    fun loadPlayerNickname(): String = try {
        prefs.getString("local_player_nickname", "Player1")?.trim()?.takeIf { it.isNotEmpty() } ?: "Player1"
    } catch (_: Throwable) {
        "Player1"
    }

    fun save(slot: Int, data: SavedData): Boolean = try {
        val s = slot.coerceIn(0, 9)
        val vehNames = data.unlockedVehicles.joinToString(",") { it.name }
        val weapNames = data.ownedWeapons.joinToString(",") { it.name }
        val missionNames = data.completedMissions.joinToString(",") { it.name }
        prefs.edit()
            .putBoolean("has_save_$s", true)
            .putInt("cash_$s", data.cash)
            .putInt("score_$s", data.score)
            .putFloat("health_$s", data.health)
            .putFloat("armor_$s", data.armor)
            .putInt("active_hero_id_$s", data.activeHeroId.coerceIn(0, 3))
            .putString("hero_0_$s", data.heroNames.getOrElse(0) { "Діма" })
            .putString("hero_1_$s", data.heroNames.getOrElse(1) { "Артем" })
            .putString("hero_2_$s", data.heroNames.getOrElse(2) { "Каріна" })
            .putString("hero_3_$s", data.heroNames.getOrElse(3) { "Марко" })
            .putFloat("px_$s", data.playerX)
            .putFloat("pz_$s", data.playerZ)
            .putInt("speed_lvl_$s", data.speedUpgradeLevel.coerceIn(1, 5))
            .putInt("nitro_lvl_$s", data.nitroUpgradeLevel.coerceIn(1, 5))
            .putString("vehicles_$s", vehNames)
            .putString("weapons_$s", weapNames)
            .putString("missions_done_$s", missionNames)
            .putBoolean("campaign_done_$s", data.campaignCompleted)
            .putBoolean("ultra_gfx_$s", data.ultraGraphicsEnabled)
            .putInt("weapon_skill_$s", data.weaponSkill.coerceIn(0, 100))
            .putFloat("phone_bat_$s", data.phoneBattery.coerceIn(0f, 100f))
            .putInt("power_bank_$s", data.powerBankCount.coerceIn(0, 99))
            .putBoolean("fast_chg_$s", data.fastChargerOwned)
            .putBoolean("bat_saver_$s", data.batterySaverOwned)
            .putBoolean("hd_lens_$s", data.hdCameraLensOwned)
            .putBoolean("earbuds_$s", data.wirelessEarbudsOwned)
            .putLong("time_$s", System.currentTimeMillis())
            .apply()
        true
    } catch (t: Throwable) {
        Log.w("GameSaveStore", "Save slot $slot failed", t)
        false
    }

    fun load(slot: Int = 0): SavedData? = try {
        val s = slot.coerceIn(0, 9)
        if (!hasSave(s)) return null
        val vehSet = prefs.getString("vehicles_$s", "")
            ?.split(",")
            ?.mapNotNull { name ->
                VehicleType.entries.find { it.name == name }
            }
            ?.toMutableSet()
            ?: mutableSetOf()
        vehSet.add(VehicleType.CLASSIC)
        vehSet.add(VehicleType.BICYCLE)

        val weapSet = prefs.getString("weapons_$s", "")
            ?.split(",")
            ?.mapNotNull { name ->
                WeaponType.entries.find { it.name == name }
            }
            ?.toMutableSet()
            ?: mutableSetOf()
        weapSet.add(WeaponType.FIST)
        weapSet.add(WeaponType.SNOWBALL)

        val doneMissions = prefs.getString("missions_done_$s", "")
            ?.split(",")
            ?.mapNotNull { name ->
                MissionType.entries.find { it.name == name }
            }
            ?.toSet()
            ?: emptySet()

        SavedData(
            slotId = s,
            cash = prefs.getInt("cash_$s", 500).coerceAtLeast(0),
            score = prefs.getInt("score_$s", 0).coerceAtLeast(0),
            health = prefs.getFloat("health_$s", 100f).coerceIn(20f, 100f),
            armor = prefs.getFloat("armor_$s", 0f).coerceIn(0f, 100f),
            activeHeroId = prefs.getInt("active_hero_id_$s", 0).coerceIn(0, 3),
            heroNames = listOf(
                prefs.getString("hero_0_$s", "Діма") ?: "Діма",
                prefs.getString("hero_1_$s", "Артем") ?: "Артем",
                prefs.getString("hero_2_$s", "Каріна") ?: "Каріна",
                prefs.getString("hero_3_$s", "Марко")
                    ?.takeIf { it.isNotBlank() && it != "Макс" }
                    ?: "Марко",
            ),
            playerX = prefs.getFloat("px_$s", DymerkaWorldData.HOME_SPAWN_X),
            playerZ = prefs.getFloat("pz_$s", DymerkaWorldData.HOME_SPAWN_Z),
            speedUpgradeLevel = prefs.getInt("speed_lvl_$s", 1).coerceIn(1, 5),
            nitroUpgradeLevel = prefs.getInt("nitro_lvl_$s", 1).coerceIn(1, 5),
            unlockedVehicles = vehSet,
            ownedWeapons = weapSet,
            weaponSkill = prefs.getInt("weapon_skill_$s", 0).coerceIn(0, 100),
            phoneBattery = prefs.getFloat("phone_bat_$s", 100f).coerceIn(0f, 100f),
            powerBankCount = prefs.getInt("power_bank_$s", 1).coerceIn(0, 99),
            fastChargerOwned = prefs.getBoolean("fast_chg_$s", false),
            batterySaverOwned = prefs.getBoolean("bat_saver_$s", false),
            hdCameraLensOwned = prefs.getBoolean("hd_lens_$s", false),
            wirelessEarbudsOwned = prefs.getBoolean("earbuds_$s", false),
            completedMissions = doneMissions,
            campaignCompleted = prefs.getBoolean("campaign_done_$s", false),
            ultraGraphicsEnabled = prefs.getBoolean("ultra_gfx_$s", true),
            timestamp = prefs.getLong("time_$s", System.currentTimeMillis()),
        )
    } catch (t: Throwable) {
        Log.w("GameSaveStore", "Load slot $slot failed", t)
        null
    }
}
