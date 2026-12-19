package com.example.game

import android.content.Context
import android.util.Log

/**
 * Lightweight offline SharedPreferences persistence for Velyka Dymerka 3D.
 */
class GameSaveStore(context: Context) {
    private val prefs = context.getSharedPreferences("dymerka_save_v1", Context.MODE_PRIVATE)

    data class SavedData(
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
    )

    fun hasSave(): Boolean = try {
        prefs.getBoolean("has_save", false)
    } catch (_: Throwable) {
        false
    }

    fun save(data: SavedData): Boolean = try {
        val vehNames = data.unlockedVehicles.joinToString(",") { it.name }
        prefs.edit()
            .putBoolean("has_save", true)
            .putInt("cash", data.cash)
            .putInt("score", data.score)
            .putFloat("health", data.health)
            .putFloat("armor", data.armor)
            .putInt("active_hero_id", data.activeHeroId.coerceIn(0, 2))
            .putString("hero_0", data.heroNames.getOrElse(0) { "Артем" })
            .putString("hero_1", data.heroNames.getOrElse(1) { "Макс" })
            .putString("hero_2", data.heroNames.getOrElse(2) { "Каріна" })
            .putFloat("px", data.playerX)
            .putFloat("pz", data.playerZ)
            .putInt("speed_lvl", data.speedUpgradeLevel.coerceIn(1, 5))
            .putInt("nitro_lvl", data.nitroUpgradeLevel.coerceIn(1, 5))
            .putString("vehicles", vehNames)
            .apply()
        true
    } catch (t: Throwable) {
        Log.w("GameSaveStore", "Save failed", t)
        false
    }

    fun load(): SavedData? = try {
        if (!hasSave()) return null
        val vehSet = prefs.getString("vehicles", "")
            ?.split(",")
            ?.mapNotNull { name ->
                VehicleType.entries.find { it.name == name }
            }
            ?.toMutableSet()
            ?: mutableSetOf()
        vehSet.add(VehicleType.CLASSIC)
        vehSet.add(VehicleType.BICYCLE)

        SavedData(
            cash = prefs.getInt("cash", 500).coerceAtLeast(0),
            score = prefs.getInt("score", 0).coerceAtLeast(0),
            health = prefs.getFloat("health", 100f).coerceIn(20f, 100f),
            armor = prefs.getFloat("armor", 0f).coerceIn(0f, 100f),
            activeHeroId = prefs.getInt("active_hero_id", 0).coerceIn(0, 2),
            heroNames = listOf(
                prefs.getString("hero_0", "Артем") ?: "Артем",
                prefs.getString("hero_1", "Макс") ?: "Макс",
                prefs.getString("hero_2", "Каріна") ?: "Каріна",
            ),
            playerX = prefs.getFloat("px", DymerkaWorldData.HOME_SPAWN_X),
            playerZ = prefs.getFloat("pz", DymerkaWorldData.HOME_SPAWN_Z),
            speedUpgradeLevel = prefs.getInt("speed_lvl", 1).coerceIn(1, 5),
            nitroUpgradeLevel = prefs.getInt("nitro_lvl", 1).coerceIn(1, 5),
            unlockedVehicles = vehSet,
        )
    } catch (t: Throwable) {
        Log.w("GameSaveStore", "Load failed", t)
        null
    }
}
