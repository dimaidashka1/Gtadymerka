package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.DymerkaWorldData
import com.example.game.GameSimulation
import com.example.game.RadioStation
import com.example.game.SoundEngine
import com.example.game.TrainCarMode
import com.example.game.TrainDestination
import com.example.game.VehicleType
import com.example.game.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `unselected heroes live independent lives and keep HTTPS radio URLs`() {
        for (st in RadioStation.entries) {
            if (st != RadioStation.OFF) {
                assertTrue("Expected HTTPS URL for ${st.name}", st.streamUrl.startsWith("https://"))
            }
        }

        val sim = GameSimulation(SoundEngine())
        sim.startGame()
        val start1X = sim.heroes[1].x
        val start1Z = sim.heroes[1].z
        val start2X = sim.heroes[2].x
        val start2Z = sim.heroes[2].z

        // Step simulation for 6 seconds while player stands still as Діма (id 0)
        repeat(180) {
            sim.step(1f / 30f)
        }

        val moved1 = hypot(sim.heroes[1].x - start1X, sim.heroes[1].z - start1Z)
        val moved2 = hypot(sim.heroes[2].x - start2X, sim.heroes[2].z - start2Z)
        assertTrue("Expected Артем to roam independently (moved=$moved1)", moved1 > 0.5f)
        assertTrue("Expected Каріна to roam independently (moved=$moved2)", moved2 > 0.5f)

        // Switching hero changes active hero without teleporting them to Діма
        val dimaX = sim.heroes[0].x
        val dimaZ = sim.heroes[0].z
        sim.switchHero(1)
        assertEquals(1, sim.activeHeroId)
        assertNotEquals(dimaX, sim.activeHero.x)
        assertTrue(hypot(sim.activeHero.x - dimaX, sim.activeHero.z - dimaZ) > 0.1f || sim.activeHero.inVehicleId != null)

        val snap = GameSimulation.RenderFrameSnapshot()
        sim.fillRenderSnapshot(snap, sim.camX, sim.camZ)
        assertEquals(3, snap.heroes.size)
        sim.radio.release()
    }

    @Test
    fun `velyka dymerka has expanded moving traffic`() {
        val sim = GameSimulation(SoundEngine())
        sim.startGame()

        val dymerkaTraffic = sim.vehicles.filter { it.isTrafficAi && abs(it.x) < 400f && abs(it.z) < 400f }
        assertTrue("Expected >= 16 AI traffic vehicles in Velyka Dymerka, got ${dymerkaTraffic.size}", dymerkaTraffic.size >= 16)

        val beforePos = dymerkaTraffic.associate { it.id to (it.x to it.z) }
        repeat(60) {
            sim.step(1f / 30f)
        }
        val movedCount = dymerkaTraffic.count { v ->
            val prev = beforePos[v.id] ?: return@count false
            hypot(v.x - prev.first, v.z - prev.second) > 0.5f
        }
        assertTrue("Expected most Dymerka traffic vehicles to drive smoothly (moved=$movedCount)", movedCount >= 12)
        sim.radio.release()
    }

    @Test
    fun `npc death drops cash and uncommon weapon loot collected on proximity`() {
        val sim = GameSimulation(SoundEngine())
        sim.startGame()
        val startCash = sim.cash
        val startAmmo = sim.ammo

        val npcCash = sim.npcs[0].apply {
            x = sim.activeHero.x + 1.0f
            z = sim.activeHero.z
        }
        val npcGun = sim.npcs[1].apply {
            x = sim.activeHero.x + 1.2f
            z = sim.activeHero.z + 0.3f
        }

        sim.spawnNpcDrop(npcCash, forcedWeapon = null)
        sim.spawnNpcDrop(npcGun, forcedWeapon = WeaponType.PISTOL)

        assertTrue("Expected cash drop in droppedLoot", sim.droppedLoot.any { it.cashAmount > 0 })
        assertTrue("Expected pistol drop in droppedLoot", sim.droppedLoot.any { it.weapon == WeaponType.PISTOL })

        // Step a few frames so proximity pickup collects the dropped cash and weapon
        repeat(10) {
            sim.step(1f / 30f)
        }

        assertTrue("Expected cash to increase after picking up NPC drop", sim.cash > startCash)
        assertTrue("Expected PISTOL to be unlocked from NPC drop", sim.ownedWeapons.contains(WeaponType.PISTOL))
        assertTrue("Expected ammo to increase from NPC weapon drop", sim.ammo > startAmmo)
        assertTrue("Expected nearby droppedLoot to be collected", sim.droppedLoot.isEmpty())
        sim.radio.release()
    }

    @Test
    fun `animated carjack opens door ejects npc and seats player`() {
        val sim = GameSimulation(SoundEngine())
        sim.startGame()

        val trafficCar = sim.vehicles.first {
            it.isTrafficAi && it.type != VehicleType.BICYCLE && it.type != VehicleType.SCOOTER
        }
        sim.activeHero.inVehicleId = null
        sim.activeHero.x = trafficCar.x + 2.0f
        sim.activeHero.z = trafficCar.z
        val initialNpcCount = sim.npcs.size

        sim.toggleEnterExitVehicle()
        assertTrue("Expected carjacking sequence to begin", sim.buildHudSnapshot().isCarjacking)

        // Advance past door-open + ejection phase (~0.8s)
        var maxDoorAngle = 0f
        repeat(26) {
            sim.step(1f / 30f)
            if (trafficCar.driverDoorAngle > maxDoorAngle) {
                maxDoorAngle = trafficCar.driverDoorAngle
            }
        }
        assertTrue("Expected driver door to swing open during carjack (max=$maxDoorAngle)", maxDoorAngle > 20f)
        assertEquals("Expected 1 ejected driver NPC added to street", initialNpcCount + 1, sim.npcs.size)

        // Advance to finish boarding and closing door (~1.7s total)
        repeat(35) {
            sim.step(1f / 30f)
        }
        assertFalse("Expected carjacking sequence to finish", sim.buildHudSnapshot().isCarjacking)
        assertEquals("Expected player seated in hijacked vehicle", trafficCar.id, sim.activeHero.inVehicleId)
        sim.radio.release()
    }

    @Test
    fun `train boarding driver cab switching and intercity travel to kyiv`() {
        val sim = GameSimulation(SoundEngine())
        sim.startGame()

        // Position train stopped at Velyka Dymerka platform and place hero beside passenger doors
        sim.trainX = -6f
        sim.trainSpeed = 0f
        sim.activeHero.inVehicleId = null
        sim.activeHero.attachedToTrain = false
        sim.activeHero.x = -18f
        sim.activeHero.z = DymerkaWorldData.RAIL_Z - 3.5f

        assertTrue("Expected hero to be near train doors", sim.isNearTrainDoors())
        sim.boardTrain()
        assertEquals(TrainCarMode.PASSENGER, sim.trainCarMode)

        sim.switchTrainCompartment()
        assertEquals(TrainCarMode.DRIVER_CAB, sim.trainCarMode)

        sim.travelToCity(TrainDestination.KYIV)
        repeat(65) {
            sim.step(1f / 30f)
        }

        val hud = sim.buildHudSnapshot()
        assertEquals("Київ", hud.currentCityName)
        assertTrue("Expected train to arrive at Kyiv platform (~ -12800f), trainX=${sim.trainX}", abs(sim.trainX - TrainDestination.KYIV.stationX) < 60f)

        sim.exitTrainToPlatform()
        assertEquals(TrainCarMode.NONE, sim.trainCarMode)
        assertTrue("Expected hero standing on raised Kyiv platform", sim.activeHero.y >= DymerkaWorldData.PLATFORM_HEIGHT - 0.1f)
        sim.radio.release()
    }
}
