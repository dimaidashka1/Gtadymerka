package com.example.gl

import android.graphics.Color
import android.opengl.GLES20
import com.example.game.AirAlertLevel
import com.example.game.AirThreatKind
import com.example.game.Building
import com.example.game.BuildingKind
import com.example.game.CameraMode
import com.example.game.DymerkaWorldData
import com.example.game.GamePhase
import com.example.game.GameSimulation
import com.example.game.HeroState
import com.example.game.InteriorNpc
import com.example.game.InteriorNpcRole
import com.example.game.TrainCarMode
import com.example.game.VehicleState
import com.example.game.VehicleType
import com.example.game.WeaponType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class DymerkaExtraRenderer(
    private val r: DymerkaRenderer,
    private val sim: GameSimulation,
    private val textures: TextureFactory,
) {
    fun drawCats(snap: GameSimulation.RenderFrameSnapshot) {
        val indoors = sim.currentInterior != null
        val cats = snap.cats
        for (i in 0 until cats.size) {
            val cat = cats[i]
            if (!indoors && !r.isVisible(cat.x, cat.z, 130f, 6f)) continue
            val rad = cat.yaw * DymerkaRenderer.DEG_TO_RAD
            val sinY = sin(rad)
            val cosY = cos(rad)
            val step = sin(cat.walkPhase) * 22f
            val tailWag = sin(sim.worldTime * 5.2f + cat.id) * 24f

            fun cLoc(
                lx: Float, ly: Float, lz: Float,
                sx: Float, sy: Float, sz: Float,
                col: Int,
                mesh: MeshBuffer = MeshPrimitives.cube,
                pitch: Float = 0f,
                yawOff: Float = 0f,
                unlit: Boolean = false,
            ) {
                val wx = cat.x + lx * cosY + lz * sinY
                val wz = cat.z - lx * sinY + lz * cosY
                r.drawMesh(mesh, wx, ly, wz, sx, sy, sz, col, yaw = cat.yaw + yawOff, pitch = pitch, unlit = unlit)
            }

            r.drawMesh(MeshPrimitives.flatQuad, cat.x, 0.082f, cat.z, 0.65f, 1f, 0.85f, Color.BLACK, alpha = 0.22f, unlit = true)
            cLoc(0f, 0.28f, 0f, 0.24f, 0.22f, 0.56f, cat.furColor)
            cLoc(0f, 0.25f, 0.14f, 0.18f, 0.18f, 0.24f, cat.accentColor)
            if (cat.ownerHeroId == 0) {
                cLoc(0f, 0.40f, 0f, 0.10f, 0.04f, 0.42f, Color.rgb(192, 82, 18))
            }
            if (cat.ownerHeroId != null) {
                val collarCol = if (cat.ownerHeroId == 0) Color.rgb(42, 178, 255) else Color.rgb(255, 198, 42)
                cLoc(0f, 0.36f, 0.22f, 0.25f, 0.06f, 0.12f, collarCol)
                cLoc(0f, 0.32f, 0.29f, 0.06f, 0.06f, 0.04f, Color.rgb(255, 214, 52), unlit = true)
            }
            cLoc(-0.08f, 0.12f, 0.18f, 0.08f, 0.22f, 0.08f, cat.accentColor, pitch = step)
            cLoc(0.08f, 0.12f, 0.18f, 0.08f, 0.22f, 0.08f, cat.accentColor, pitch = -step)
            cLoc(-0.08f, 0.12f, -0.18f, 0.08f, 0.22f, 0.08f, cat.furColor, pitch = -step)
            cLoc(0.08f, 0.12f, -0.18f, 0.08f, 0.22f, 0.08f, cat.furColor, pitch = step)
            cLoc(0f, 0.44f, 0.28f, 0.24f, 0.22f, 0.22f, cat.furColor)
            val eyeCol = if (cat.ownerHeroId == 1) Color.rgb(255, 218, 64) else Color.rgb(120, 238, 120)
            cLoc(-0.06f, 0.47f, 0.39f, 0.05f, 0.04f, 0.03f, eyeCol, unlit = true)
            cLoc(0.06f, 0.47f, 0.39f, 0.05f, 0.04f, 0.03f, eyeCol, unlit = true)
            cLoc(-0.08f, 0.59f, 0.26f, 0.08f, 0.12f, 0.08f, cat.furColor, MeshPrimitives.cone)
            cLoc(0.08f, 0.59f, 0.26f, 0.08f, 0.12f, 0.08f, cat.furColor, MeshPrimitives.cone)
            cLoc(0f, 0.44f, -0.34f, 0.06f, 0.34f, 0.06f, cat.furColor, pitch = -38f, yawOff = tailWag)
        }
    }

    fun drawDroppedLoot(snap: GameSimulation.RenderFrameSnapshot) {
        val loot = snap.droppedLoot
        val spin = sim.worldTime * 105f
        for (i in 0 until loot.size) {
            val item = loot[i]
            if (!r.isVisible(item.x, item.z, 155f, 6f)) continue
            val bob = sin(sim.worldTime * 4.4f + item.id) * 0.14f
            val baseFloorY = DymerkaWorldData.platformHeightAt(item.x, item.z)
            if (item.cashAmount > 0) {
                r.drawMesh(MeshPrimitives.openCylinder, item.x, baseFloorY + 0.08f, item.z, 1.15f, 0.18f, 1.15f, Color.rgb(34, 229, 139), alpha = 0.50f, unlit = true)
                r.drawMesh(MeshPrimitives.cube, item.x, item.y + bob, item.z, 0.64f, 0.22f, 0.36f, Color.rgb(38, 178, 92), yaw = spin, unlit = true)
                r.drawMesh(MeshPrimitives.cube, item.x, item.y + bob + 0.01f, item.z, 0.20f, 0.24f, 0.38f, Color.rgb(255, 214, 52), yaw = spin, unlit = true)
            }
            val w = item.weapon
            if (w != null) {
                r.drawMesh(MeshPrimitives.openCylinder, item.x, baseFloorY + 0.08f, item.z, 1.45f, 0.22f, 1.45f, Color.rgb(255, 204, 24), alpha = 0.62f, unlit = true)
                val gunCol = when (w) {
                    WeaponType.PISTOL -> Color.rgb(44, 48, 56)
                    WeaponType.SHOTGUN -> Color.rgb(122, 76, 44)
                    WeaponType.RIFLE -> Color.rgb(52, 58, 44)
                    WeaponType.SNOWBALL -> Color.WHITE
                    WeaponType.FIST -> Color.DKGRAY
                }
                val gunLen = when (w) {
                    WeaponType.PISTOL -> 0.52f
                    WeaponType.SHOTGUN -> 1.05f
                    WeaponType.RIFLE -> 1.00f
                    WeaponType.SNOWBALL -> 0.26f
                    WeaponType.FIST -> 0.4f
                }
                val py = item.y + bob + 0.1f
                r.drawMesh(MeshPrimitives.cube, item.x, py, item.z, 0.12f, 0.16f, gunLen, gunCol, yaw = spin, shaderMode = 2f, specular = 0.78f)
                r.drawMesh(MeshPrimitives.cube, item.x, py - 0.12f, item.z, 0.10f, 0.20f, 0.14f, Color.rgb(168, 102, 46), yaw = spin)
            }
        }
    }

    fun drawChristmasTree() {
        val cx = DymerkaWorldData.CHRISTMAS_TREE_X
        val cz = DymerkaWorldData.CHRISTMAS_TREE_Z
        if (!r.isVisible(cx, cz, 230f, 12f)) return

        // Decorative snowy stone podium & wooden railing clear of roads
        r.drawMesh(MeshPrimitives.cylinder, cx, 0.22f, cz, 6.2f, 0.44f, 6.2f, Color.rgb(212, 220, 230))
        r.drawMesh(MeshPrimitives.cylinder, cx, 0.46f, cz, 5.4f, 0.12f, 5.4f, Color.rgb(244, 248, 255))
        for (pIdx in 0 until 8) {
            val ang = pIdx * (Math.PI.toFloat() / 4f)
            val px = cx + cos(ang) * 3.1f
            val pz = cz + sin(ang) * 3.1f
            r.drawMesh(MeshPrimitives.cylinder, px, 0.78f, pz, 0.16f, 0.85f, 0.16f, Color.rgb(122, 82, 48))
        }

        // Wrapped festive gifts under the tree
        r.drawMesh(MeshPrimitives.cube, cx - 1.5f, 0.86f, cz + 1.1f, 0.88f, 0.68f, 0.88f, Color.rgb(228, 48, 62), yaw = 18f)
        r.drawMesh(MeshPrimitives.cube, cx - 1.5f, 0.88f, cz + 1.1f, 0.92f, 0.72f, 0.18f, Color.rgb(255, 214, 48), yaw = 18f, unlit = true)
        r.drawMesh(MeshPrimitives.cube, cx + 1.4f, 0.82f, cz + 1.2f, 0.78f, 0.58f, 0.78f, Color.rgb(36, 134, 238), yaw = -24f)
        r.drawMesh(MeshPrimitives.cube, cx + 1.4f, 0.84f, cz + 1.2f, 0.16f, 0.62f, 0.82f, Color.rgb(255, 214, 48), yaw = -24f, unlit = true)
        r.drawMesh(MeshPrimitives.cube, cx + 0.2f, 0.80f, cz - 1.6f, 0.82f, 0.54f, 0.76f, Color.rgb(34, 198, 128), yaw = 12f)

        // Tree trunk + 4 tiered pine cones with snowy rims
        r.drawMesh(MeshPrimitives.cylinder, cx, 1.85f, cz, 0.72f, 2.7f, 0.72f, Color.rgb(98, 62, 36))
        r.drawMesh(MeshPrimitives.cone, cx, 3.35f, cz, 5.2f, 3.4f, 5.2f, Color.rgb(24, 96, 46))
        r.drawMesh(MeshPrimitives.cone, cx, 5.10f, cz, 4.1f, 3.0f, 4.1f, Color.rgb(30, 114, 54))
        r.drawMesh(MeshPrimitives.cone, cx, 6.75f, cz, 3.0f, 2.6f, 3.0f, Color.rgb(36, 128, 62))
        r.drawMesh(MeshPrimitives.cone, cx, 8.20f, cz, 1.9f, 2.1f, 1.9f, Color.rgb(42, 144, 72))

        // Twinkling colorful garland lights around the tree tiers
        val orbColors = intArrayOf(
            Color.rgb(255, 62, 72),
            Color.rgb(255, 214, 48),
            Color.rgb(52, 214, 255),
            Color.rgb(232, 92, 255),
            Color.rgb(42, 236, 148),
        )
        for (tier in 0 until 3) {
            val ty = 2.6f + tier * 1.9f
            val tr = 2.15f - tier * 0.52f
            val count = 8 - tier * 2
            for (k in 0 until count) {
                val ang = k * ((Math.PI.toFloat() * 2f) / count) + tier * 0.45f
                val ox = cx + cos(ang) * tr
                val oz = cz + sin(ang) * tr
                val blink = sin(sim.worldTime * 4.2f + k * 1.3f + tier) > -0.25f
                val oCol = orbColors[(k + tier) % orbColors.size]
                r.drawMesh(MeshPrimitives.sphereLow, ox, ty, oz, 0.28f, 0.28f, 0.28f, oCol, unlit = blink)
            }
        }

        // Golden glowing star topper
        val starSpin = sim.worldTime * 36f
        r.drawMesh(MeshPrimitives.cube, cx, 9.55f, cz, 0.85f, 0.85f, 0.26f, Color.rgb(255, 216, 48), yaw = starSpin, roll = 45f, unlit = true)
        r.drawMesh(MeshPrimitives.cube, cx, 9.55f, cz, 0.85f, 0.85f, 0.26f, Color.rgb(255, 232, 112), yaw = starSpin, unlit = true)
    }

    /**
     * Continuous roadside concrete utility poles with 3 insulators and sagging black power cables
     * strictly anchored from pole to pole (no floating ends across intersections).
     */
    fun drawElectricPowerLines() {
        val blackWire = Color.rgb(12, 14, 18)
        val poleCol = Color.rgb(112, 118, 126)
        val steelCol = Color.rgb(52, 58, 66)
        val insCol = Color.rgb(198, 166, 128)
        val zLine = -11.8f
        val startX = (((sim.camX - 190f) / 36f).toInt() * 36)
        val endX = startX + 380
        var prevPoleX: Float? = null
        val wireOffsets = floatArrayOf(-1.15f, 0f, 1.15f)
        for (px in startX..endX step 36) {
            val fx = px.toFloat()
            if (abs(fx) < 18f || DymerkaWorldData.isOnCarRoad(fx, zLine, 1.6f)) continue
            // Vertical concrete utility pole + steel cross-arm + 3 ceramic insulators
            r.drawMesh(MeshPrimitives.cylinder, fx, 4.25f, zLine, 0.28f, 8.5f, 0.28f, poleCol)
            r.drawMesh(MeshPrimitives.cube, fx, 7.95f, zLine, 0.16f, 0.16f, 2.95f, steelCol)
            for (wo in wireOffsets) {
                r.drawMesh(MeshPrimitives.cylinder, fx, 8.18f, zLine + wo, 0.14f, 0.34f, 0.14f, insCol)
            }
            // Connect exact pole-to-pole catenary black wires (even across wider intersections!)
            val prevX = prevPoleX
            if (prevX != null && (fx - prevX) <= 82f) {
                val span = fx - prevX
                val segLen = span / 3f + 0.08f
                val sagDeg = (span / 36f) * 3.0f
                val yMid = 8.08f - (span / 36f) * 0.34f
                val yEnd = 8.20f - (span / 36f) * 0.10f
                for (wo in wireOffsets) {
                    val wz = zLine + wo
                    r.drawMesh(MeshPrimitives.cube, prevX + span / 6f, yEnd, wz, segLen, 0.065f, 0.065f, blackWire, roll = -sagDeg, unlit = true)
                    r.drawMesh(MeshPrimitives.cube, prevX + span / 2f, yMid, wz, segLen, 0.065f, 0.065f, blackWire, unlit = true)
                    r.drawMesh(MeshPrimitives.cube, prevX + span * 5f / 6f, yEnd, wz, segLen, 0.065f, 0.065f, blackWire, roll = sagDeg, unlit = true)
                }
            }
            prevPoleX = fx
        }
    }

    /**
     * Huge Electrical Power Plant («Електростанція») at the east end of Velyka Dymerka
     * with turbine hall, cooling towers, rising steam, tall smokestack, and high-voltage pylons.
     */
    fun drawPowerPlant() {
        val px = DymerkaWorldData.POWER_PLANT_X
        val pz = DymerkaWorldData.POWER_PLANT_Z
        if (!r.isVisible(px, pz, 280f, 38f)) return

        // Industrial concrete yard pad
        r.drawMesh(MeshPrimitives.cube, px, 0.08f, pz, 56f, 0.16f, 40f, Color.rgb(122, 128, 136))

        // Main Turbine Hall with glowing control windows & snow-trimmed roof
        r.drawMesh(MeshPrimitives.cube, px - 6f, 5.5f, pz - 4f, 24f, 11f, 14f, Color.rgb(168, 174, 182))
        r.drawMesh(MeshPrimitives.cube, px - 6f, 11.2f, pz - 4f, 25f, 0.8f, 15f, Color.rgb(72, 82, 96))
        r.drawMesh(MeshPrimitives.cube, px - 6f, 11.75f, pz - 4f, 23f, 0.35f, 13f, Color.rgb(240, 246, 255))
        for (wi in -2..2) {
            r.drawMesh(MeshPrimitives.cube, px - 6f + wi * 4.2f, 5.8f, pz + 3.08f, 2.8f, 2.2f, 0.12f, Color.rgb(255, 208, 96), unlit = true)
        }

        // Two iconic cooling towers with rising animated winter steam plumes
        val steamLift = (sim.worldTime * 2.2f) % 6f
        for (ti in 0..1) {
            val tx = px + 14f + ti * 11.5f
            val tz = pz - 6f
            r.drawMesh(MeshPrimitives.cylinder, tx, 4.8f, tz, 9.6f, 9.6f, 9.6f, Color.rgb(196, 202, 210))
            r.drawMesh(MeshPrimitives.cylinder, tx, 12.2f, tz, 7.6f, 6.2f, 7.6f, Color.rgb(184, 192, 202))
            r.drawMesh(MeshPrimitives.cylinder, tx, 16.0f, tz, 8.2f, 1.8f, 8.2f, Color.rgb(198, 204, 214))
            // Animated steam puffs
            r.drawMesh(MeshPrimitives.sphereLow, tx + sin(sim.worldTime * 0.7f + ti) * 1.1f, 18.2f + steamLift * 0.6f, tz, 5.2f, 2.8f, 5.2f, Color.rgb(244, 248, 255), alpha = 0.55f, unlit = true)
            r.drawMesh(MeshPrimitives.sphereLow, tx + cos(sim.worldTime * 0.55f + ti) * 1.8f, 21.5f + steamLift, tz, 6.4f, 3.2f, 6.4f, Color.rgb(246, 250, 255), alpha = 0.35f, unlit = true)
        }

        // Tall red/white striped smokestack with blinking aviation beacon
        val sx = px - 18f
        val sz = pz - 12f
        val stripeCols = intArrayOf(Color.rgb(220, 44, 48), Color.rgb(242, 244, 248))
        for (si in 0 until 6) {
            r.drawMesh(MeshPrimitives.cylinder, sx, 2.6f + si * 5.2f, sz, 3.8f - si * 0.25f, 5.2f, 3.8f - si * 0.25f, stripeCols[si % 2])
        }
        val beaconOn = sin(sim.worldTime * 4.5f) > 0f
        r.drawMesh(MeshPrimitives.sphereLow, sx, 31.8f, sz, 0.9f, 0.9f, 0.9f, if (beaconOn) Color.rgb(255, 42, 48) else Color.rgb(92, 18, 20), unlit = beaconOn)

        // High-voltage transformer switchyard & feeder pylon toward town power line (z = -11.8)
        for (i in 0..2) {
            val tx = px - 12f + i * 9f
            val tz = pz + 11f
            r.drawMesh(MeshPrimitives.cube, tx, 1.8f, tz, 4.2f, 3.6f, 3.2f, Color.rgb(88, 102, 114))
            r.drawMesh(MeshPrimitives.cylinder, tx - 1.1f, 4.1f, tz, 0.45f, 1.2f, 0.45f, Color.rgb(198, 162, 122))
            r.drawMesh(MeshPrimitives.cylinder, tx + 1.1f, 4.1f, tz, 0.45f, 1.2f, 0.45f, Color.rgb(198, 162, 122))
            // High-voltage black feeder cable from substation to the town corridor
            r.drawMesh(MeshPrimitives.cube, tx, 7.6f, (tz + (-11.8f)) * 0.5f, 0.08f, 0.08f, abs(tz - (-11.8f)), Color.rgb(14, 16, 20), unlit = true)
        }
        // Steel gantry frame holding feeder wires
        r.drawMesh(MeshPrimitives.cube, px - 3f, 8.2f, pz + 17.5f, 24f, 0.35f, 0.35f, Color.rgb(58, 66, 78))
        r.drawMesh(MeshPrimitives.cylinder, px - 14.5f, 4.2f, pz + 17.5f, 0.42f, 8.4f, 0.42f, Color.rgb(66, 74, 86))
        r.drawMesh(MeshPrimitives.cylinder, px + 8.5f, 4.2f, pz + 17.5f, 0.42f, 8.4f, 0.42f, Color.rgb(66, 74, 86))
    }

    /**
     * Lightweight, zero-allocation falling winter snowflakes surrounding the camera outdoors.
     */
    fun drawSnowfall() {
        val t = sim.worldTime
        val cx = sim.camX
        val cz = sim.camZ
        val baseY = sim.camY - 4f
        val snowCol = Color.rgb(248, 252, 255)
        for (i in 0 until 48) {
            val h1 = (i * 73 % 100) / 100f - 0.5f
            val h2 = (i * 41 % 100) / 100f - 0.5f
            val fallSpeed = 1.6f + (i % 5) * 0.45f
            val ySpan = 15f
            val rawY = (i * 1.9f - t * fallSpeed) % ySpan
            val y = baseY + (if (rawY < 0f) rawY + ySpan else rawY)
            val driftX = sin(t * 0.8f + i * 0.7f) * 1.4f
            val driftZ = cos(t * 0.65f + i * 0.9f) * 1.4f
            val fx = cx + h1 * 32f + driftX
            val fz = cz + h2 * 32f + driftZ
            val sz = 0.09f + (i % 3) * 0.035f
            r.drawMesh(MeshPrimitives.cube, fx, y, fz, sz, sz, sz, snowCol, yaw = t * 40f + i * 15f, unlit = true)
        }
    }

    /**
     * Original winter attraction: glowing Ice Skating Rink, festive wooden Christmas Market stalls,
     * overhead warm festoon garlands, and giant/mini snowmen.
     */
    fun drawAuroraBorealis() {
        val tod = sim.timeOfDay
        if (tod == com.example.game.TimeOfDay.DAY) return
        val alphaBase = if (tod == com.example.game.TimeOfDay.NIGHT) 0.28f else 0.12f
        val t = sim.worldTime * 0.45f
        val cx = sim.camX
        val cz = sim.camZ - 165f
        val colors = intArrayOf(
            Color.rgb(42, 248, 178),
            Color.rgb(58, 198, 255),
            Color.rgb(168, 92, 255),
            Color.rgb(66, 255, 206),
        )
        for (i in 0 until 4) {
            val waveX = sin(t + i * 1.15f) * 28f
            val waveY = 72f + i * 6.5f + cos(t * 0.8f + i) * 4f
            val yaw = -14f + i * 9f + sin(t * 0.5f + i) * 4f
            r.drawMesh(
                MeshPrimitives.flatQuad,
                cx + waveX + (i - 1.5f) * 32f,
                waveY,
                cz + i * 8f,
                145f,
                1f,
                28f,
                colors[i],
                yaw = yaw,
                pitch = 78f,
                alpha = alphaBase,
                unlit = true,
            )
        }
    }

    fun drawWinterFairAndIceRink() {
        val rx = DymerkaWorldData.RINK_X
        val rz = DymerkaWorldData.RINK_Z
        if (r.isVisible(rx, rz, 200f, 22f)) {
            val rinkW = 19f
            val rinkD = 14f
            // Shimmering glossy ice slab + frosty border
            r.drawMesh(MeshPrimitives.cube, rx, 0.06f, rz, rinkW + 1.2f, 0.14f, rinkD + 1.2f, Color.rgb(236, 245, 255))
            r.drawMesh(MeshPrimitives.cube, rx, 0.10f, rz, rinkW, 0.12f, rinkD, Color.rgb(168, 224, 255), shaderMode = 2f, specular = 0.96f)
            // Wooden rink barriers with snow trim
            val railCol = Color.rgb(112, 72, 42)
            val snowTrim = Color.rgb(244, 249, 255)
            r.drawMesh(MeshPrimitives.cube, rx, 0.55f, rz - rinkD * 0.5f, rinkW, 0.9f, 0.35f, railCol)
            r.drawMesh(MeshPrimitives.cube, rx, 0.55f, rz + rinkD * 0.5f, rinkW, 0.9f, 0.35f, railCol)
            r.drawMesh(MeshPrimitives.cube, rx - rinkW * 0.5f, 0.55f, rz, 0.35f, 0.9f, rinkD, railCol)
            r.drawMesh(MeshPrimitives.cube, rx + rinkW * 0.5f, 0.55f, rz, 0.35f, 0.9f, rinkD, railCol)
            r.drawMesh(MeshPrimitives.cube, rx, 1.03f, rz - rinkD * 0.5f, rinkW + 0.1f, 0.12f, 0.42f, snowTrim)
            r.drawMesh(MeshPrimitives.cube, rx, 1.03f, rz + rinkD * 0.5f, rinkW + 0.1f, 0.12f, 0.42f, snowTrim)

            // 4 corner holiday light poles with warm glowing festoon orbs
            val poleCol = Color.rgb(66, 74, 86)
            val warmGlow = Color.rgb(255, 214, 96)
            for (sx in -1..1 step 2) {
                for (sz in -1..1 step 2) {
                    val px = rx + sx * (rinkW * 0.5f + 0.3f)
                    val pz = rz + sz * (rinkD * 0.5f + 0.3f)
                    r.drawMesh(MeshPrimitives.cylinder, px, 2.7f, pz, 0.2f, 5.4f, 0.2f, poleCol)
                    r.drawMesh(MeshPrimitives.sphereLow, px, 5.5f, pz, 0.42f, 0.42f, 0.42f, warmGlow, unlit = true)
                }
            }
            // Overhead festoon garlands crossing the rink
            for (k in -2..2) {
                val frac = k / 2.5f
                val gx = rx + frac * (rinkW * 0.45f)
                val pulse = sin(sim.worldTime * 3.2f + k) > -0.3f
                val orbCol = when (kotlin.math.abs(k) % 3) {
                    0 -> warmGlow
                    1 -> Color.rgb(255, 78, 86)
                    else -> Color.rgb(92, 224, 255)
                }
                r.drawMesh(MeshPrimitives.sphereLow, gx, 4.95f + kotlin.math.abs(frac) * 0.35f, rz - rinkD * 0.5f, 0.28f, 0.28f, 0.28f, orbCol, unlit = pulse)
                r.drawMesh(MeshPrimitives.sphereLow, gx, 4.95f + kotlin.math.abs(frac) * 0.35f, rz + rinkD * 0.5f, 0.28f, 0.28f, 0.28f, orbCol, unlit = !pulse)
            }

            // 3 cozy Christmas market wooden stalls along the east edge
            for (i in 0 until 3) {
                val sx = rx + rinkW * 0.5f + 5.2f
                val sz = rz - 5.2f + i * 5.2f
                r.drawMesh(MeshPrimitives.cube, sx, 1.2f, sz, 3.2f, 2.4f, 3.4f, Color.rgb(122, 78, 44))
                r.drawMesh(MeshPrimitives.cube, sx - 1.55f, 1.45f, sz, 0.25f, 1.1f, 2.7f, warmGlow, unlit = true)
                val awningCol = if (i % 2 == 0) Color.rgb(198, 42, 46) else Color.rgb(26, 128, 68)
                r.drawMesh(MeshPrimitives.cube, sx, 2.75f, sz, 3.8f, 0.32f, 4.0f, awningCol)
                r.drawMesh(MeshPrimitives.cube, sx, 2.98f, sz, 3.9f, 0.16f, 4.1f, snowTrim)
            }

            // Giant Snowman beside the rink
            drawSnowman(rx - rinkW * 0.5f - 3.6f, rz + 2.0f, 1.45f)
        }

        // Friendly mini-snowman near Central Christmas tree
        val tx = DymerkaWorldData.CHRISTMAS_TREE_X + 6.4f
        val tz = DymerkaWorldData.CHRISTMAS_TREE_Z
        if (r.isVisible(tx, tz, 170f, 6f)) {
            drawSnowman(tx, tz, 0.92f)
        }
    }

    private fun drawSnowman(x: Float, z: Float, scale: Float) {
        val snow = Color.rgb(246, 250, 255)
        r.drawMesh(MeshPrimitives.sphereLow, x, 0.85f * scale, z, 1.5f * scale, 1.3f * scale, 1.5f * scale, snow)
        r.drawMesh(MeshPrimitives.sphereLow, x, 2.05f * scale, z, 1.1f * scale, 1.0f * scale, 1.1f * scale, snow)
        r.drawMesh(MeshPrimitives.sphereLow, x, 2.95f * scale, z, 0.72f * scale, 0.72f * scale, 0.72f * scale, snow)
        // Red winter scarf & dark bucket hat
        r.drawMesh(MeshPrimitives.cylinder, x, 2.52f * scale, z, 0.92f * scale, 0.24f * scale, 0.92f * scale, Color.rgb(218, 42, 48))
        r.drawMesh(MeshPrimitives.cylinder, x, 3.38f * scale, z, 0.95f * scale, 0.12f * scale, 0.95f * scale, Color.rgb(34, 38, 46))
        r.drawMesh(MeshPrimitives.cylinder, x, 3.66f * scale, z, 0.58f * scale, 0.56f * scale, 0.58f * scale, Color.rgb(42, 48, 58))
        // Orange carrot nose pointing outward
        r.drawMesh(MeshPrimitives.cone, x, 2.95f * scale, z + 0.48f * scale, 0.18f * scale, 0.52f * scale, 0.18f * scale, Color.rgb(255, 118, 28), pitch = 90f)
    }

    fun drawBribeStars(snap: GameSimulation.RenderFrameSnapshot) {
        val stars = snap.bribeStars
        val spin = sim.worldTime * 96f
        for (i in 0 until stars.size) {
            val st = stars[i]
            if (!st.active || !r.isVisible(st.x, st.z, 200f, 8f)) continue
            val bob = sin(sim.worldTime * 3.8f + st.id * 1.2f) * 0.24f
            val sy = st.y + bob
            val pulse = 0.92f + sin(sim.worldTime * 4.5f + st.id) * 0.1f
            // Ground beacon ring
            r.drawMesh(MeshPrimitives.openCylinder, st.x, 0.16f, st.z, 2.2f * pulse, 0.30f, 2.2f * pulse, Color.rgb(255, 214, 48), alpha = 0.52f, unlit = true)
            // Classic GTA San Andreas spinning star badge (gold + cyan police emblem)
            r.drawMesh(MeshPrimitives.cube, st.x, sy, st.z, 1.05f, 1.05f, 0.22f, Color.rgb(255, 214, 42), yaw = spin, roll = 45f, unlit = true)
            r.drawMesh(MeshPrimitives.cube, st.x, sy, st.z, 1.05f, 1.05f, 0.22f, Color.rgb(255, 234, 112), yaw = spin, unlit = true)
            r.drawMesh(MeshPrimitives.sphereLow, st.x, sy, st.z, 0.52f, 0.52f, 0.34f, Color.rgb(42, 198, 255), unlit = true)
        }
    }

    fun drawTrainPlatforms() {
        val platforms = DymerkaWorldData.trainPlatforms
        val ph = DymerkaWorldData.PLATFORM_HEIGHT
        for (i in 0 until platforms.size) {
            val p = platforms[i]
            if (!r.isVisible(p.x, p.z, 260f, p.halfW + 18f)) continue
            val pw = p.halfW * 2f
            val pd = p.halfD * 2f
            // Concrete raised passenger platform + side steps at ends
            r.drawMesh(MeshPrimitives.cube, p.x, ph * 0.5f, p.z, pw, ph, pd, Color.rgb(186, 190, 198))
            r.drawMesh(MeshPrimitives.cube, p.x, ph + 0.02f, p.z + p.halfD - 0.22f, pw, 0.05f, 0.36f, Color.rgb(255, 204, 24), unlit = true)
            // Access steps on left and right ends so players visibly step onto platform
            r.drawMesh(MeshPrimitives.cube, p.x - p.halfW - 0.9f, ph * 0.28f, p.z, 1.8f, ph * 0.56f, pd * 0.88f, Color.rgb(162, 168, 178))
            r.drawMesh(MeshPrimitives.cube, p.x + p.halfW + 0.9f, ph * 0.28f, p.z, 1.8f, ph * 0.56f, pd * 0.88f, Color.rgb(162, 168, 178))

            // Canopy shelter with Ukrainian blue-yellow trim
            val canopyW = (pw * 0.62f).coerceAtMost(36f)
            r.drawMesh(MeshPrimitives.cube, p.x, ph + 3.25f, p.z - 0.25f, canopyW, 0.22f, pd * 0.85f, Color.rgb(24, 96, 186))
            r.drawMesh(MeshPrimitives.cube, p.x, ph + 3.40f, p.z - 0.25f, canopyW + 0.1f, 0.12f, pd * 0.88f, Color.rgb(255, 208, 32), unlit = true)
            val pillarSpan = canopyW * 0.40f
            for (k in -1..1) {
                r.drawMesh(MeshPrimitives.cylinder, p.x + k * pillarSpan, ph + 1.6f, p.z - 0.55f, 0.22f, 3.2f, 0.22f, Color.rgb(74, 82, 96))
            }
            // Station signboard facing camera / tracks
            r.drawMesh(MeshPrimitives.frontFaceQuad, p.x, ph + 2.55f, p.z + p.halfD * 0.2f, 8.8f, 2.2f, 1f, Color.WHITE, textureId = textures.signStation, unlit = true)
            // Boarding zone glowing ring when train doors are open at this station
            if (sim.trainDoorOpen > 0.2f && abs(sim.trainX - (p.x + 18f)) < p.halfW + 18f) {
                val pulse = 0.92f + sin(sim.worldTime * 4.5f) * 0.1f
                r.drawMesh(MeshPrimitives.openCylinder, p.x + 2.5f, ph + 0.14f, p.z + p.halfD - 0.8f, 2.6f * pulse, 0.28f, 2.6f * pulse, Color.rgb(34, 229, 139), alpha = 0.65f, unlit = true)
            }
        }
    }

    fun drawTrainInterior(mode: TrainCarMode) {
        val z = DymerkaWorldData.RAIL_Z
        if (mode == TrainCarMode.DRIVER_CAB) {
            val cx = sim.trainX + 4.4f
            // Cab floor, roof, back wall & panoramic window pillars
            r.drawMesh(MeshPrimitives.cube, cx, 1.05f, z, 5.2f, 0.16f, 2.95f, Color.rgb(42, 48, 58))
            r.drawMesh(MeshPrimitives.cube, cx, 3.42f, z, 5.2f, 0.18f, 2.98f, Color.rgb(212, 220, 230))
            r.drawMesh(MeshPrimitives.cube, cx - 2.4f, 2.25f, z, 0.22f, 2.3f, 2.95f, Color.rgb(52, 60, 74))
            // Corner A-pillars framing the wide front windshield
            r.drawMesh(MeshPrimitives.cube, cx + 2.4f, 2.25f, z - 1.38f, 0.18f, 2.3f, 0.18f, Color.rgb(34, 42, 54))
            r.drawMesh(MeshPrimitives.cube, cx + 2.4f, 2.25f, z + 1.38f, 0.18f, 2.3f, 0.18f, Color.rgb(34, 42, 54))
            r.drawMesh(MeshPrimitives.cube, cx + 2.4f, 1.48f, z, 0.22f, 0.85f, 2.92f, Color.rgb(24, 96, 188))
            // Driver control console desk + illuminated speedometer & route screen + throttle + brake wheel
            r.drawMesh(MeshPrimitives.cube, cx + 1.85f, 1.72f, z, 0.85f, 0.42f, 2.45f, Color.rgb(28, 32, 40))
            r.drawMesh(MeshPrimitives.cube, cx + 1.98f, 1.98f, z - 0.36f, 0.10f, 0.20f, 0.56f, Color.rgb(34, 229, 139), unlit = true)
            r.drawMesh(MeshPrimitives.cube, cx + 1.98f, 1.98f, z + 0.36f, 0.10f, 0.22f, 0.62f, Color.rgb(42, 188, 255), unlit = true)
            // Throttle lever tilted dynamically by speed
            val leverPitch = (sim.trainSpeed / 36f) * 32f
            r.drawMesh(MeshPrimitives.cube, cx + 1.55f, 2.02f, z + 0.22f, 0.10f, 0.32f, 0.08f, Color.rgb(255, 204, 24), roll = -leverPitch, unlit = true)
            // Side cab consoles & clear glass
            GLES20.glDepthMask(false)
            r.drawMesh(MeshPrimitives.cube, cx + 2.44f, 2.65f, z, 0.06f, 1.35f, 2.65f, DymerkaRenderer.CLEAR_GLASS_COLOR, specular = 0.98f, alpha = 0.18f)
            GLES20.glDepthMask(true)
            return
        }

        // Passenger carriage (Car 1) centered at sim.trainX - 15.5f
        val cx = sim.trainX - 15.5f
        r.drawMesh(MeshPrimitives.cube, cx, 1.05f, z, 13.8f, 0.16f, 2.95f, Color.rgb(58, 64, 74))
        r.drawMesh(MeshPrimitives.cube, cx, 3.44f, z, 13.8f, 0.18f, 2.95f, Color.rgb(232, 236, 244))
        r.drawMesh(MeshPrimitives.cube, cx - 6.85f, 2.25f, z, 0.20f, 2.3f, 2.95f, Color.rgb(44, 52, 66))
        r.drawMesh(MeshPrimitives.cube, cx + 6.85f, 2.25f, z, 0.20f, 2.3f, 2.95f, Color.rgb(44, 52, 66))
        // Glowing ceiling LED strip
        r.drawMesh(MeshPrimitives.cube, cx, 3.32f, z, 11.6f, 0.06f, 0.45f, Color.rgb(255, 248, 224), unlit = true)
        // Lower walls & window pillars (leaving open view out both sides!)
        r.drawMesh(MeshPrimitives.cube, cx, 1.52f, z - 1.44f, 13.6f, 0.95f, 0.10f, Color.rgb(218, 224, 236))
        r.drawMesh(MeshPrimitives.cube, cx, 1.52f, z + 1.44f, 13.6f, 0.95f, 0.10f, Color.rgb(218, 224, 236))
        r.drawMesh(MeshPrimitives.cube, cx, 3.22f, z - 1.44f, 13.6f, 0.42f, 0.10f, Color.rgb(22, 106, 198))
        r.drawMesh(MeshPrimitives.cube, cx, 3.22f, z + 1.44f, 13.6f, 0.42f, 0.10f, Color.rgb(22, 106, 198))
        for (px in -5..5 step 2) {
            r.drawMesh(MeshPrimitives.cube, cx + px * 1.1f, 2.38f, z - 1.44f, 0.18f, 1.55f, 0.12f, Color.rgb(218, 224, 236))
            r.drawMesh(MeshPrimitives.cube, cx + px * 1.1f, 2.38f, z + 1.44f, 0.18f, 1.55f, 0.12f, Color.rgb(218, 224, 236))
        }
        // Upholstered passenger bench seats + yellow vertical grab poles + seated random passengers
        val seats = sim.trainPassengerSeats
        val passengerColors = intArrayOf(
            Color.rgb(218, 62, 72), Color.rgb(42, 134, 218), Color.rgb(232, 184, 46),
            Color.rgb(52, 178, 112), Color.rgb(168, 88, 212), Color.rgb(232, 122, 48),
        )
        for (seatIdx in 0..4) {
            val sx = -4 + seatIdx * 2
            val px = cx + sx * 1.1f
            r.drawMesh(MeshPrimitives.cube, px, 1.42f, z - 1.02f, 1.2f, 0.56f, 0.72f, Color.rgb(28, 96, 184))
            r.drawMesh(MeshPrimitives.cube, px, 1.42f, z + 1.02f, 1.2f, 0.56f, 0.72f, Color.rgb(28, 96, 184))
            r.drawMesh(MeshPrimitives.cylinder, px, 2.25f, z - 0.55f, 0.06f, 2.1f, 0.06f, Color.rgb(255, 204, 24))
            r.drawMesh(MeshPrimitives.cylinder, px, 2.25f, z + 0.55f, 0.06f, 2.1f, 0.06f, Color.rgb(255, 204, 24))
            if (seats[seatIdx % seats.size]) {
                r.drawMesh(MeshPrimitives.cube, px, 1.98f, z - 0.96f, 0.44f, 0.58f, 0.36f, passengerColors[seatIdx % passengerColors.size])
                r.drawMesh(MeshPrimitives.cube, px, 2.46f, z - 0.96f, 0.34f, 0.34f, 0.34f, Color.rgb(234, 196, 170))
                val faceTex = if (seatIdx % 2 == 0) textures.npcFaceMale else textures.npcFaceFemale
                r.drawMesh(MeshPrimitives.frontFaceQuad, px, 2.46f, z - 0.78f, 0.32f, 0.32f, 1f, Color.WHITE, textureId = faceTex, unlit = true)
            }
            if (seats[(seatIdx + 5) % seats.size]) {
                r.drawMesh(MeshPrimitives.cube, px, 1.98f, z + 0.96f, 0.44f, 0.58f, 0.36f, passengerColors[(seatIdx + 2) % passengerColors.size])
                r.drawMesh(MeshPrimitives.cube, px, 2.46f, z + 0.96f, 0.34f, 0.34f, 0.34f, Color.rgb(234, 196, 170))
                val faceTex = if (seatIdx % 3 == 0) textures.npcFaceBabka else textures.npcFaceMale
                r.drawMesh(MeshPrimitives.frontFaceQuad, px, 2.46f, z + 0.78f, 0.32f, 0.32f, 1f, Color.WHITE, yaw = 180f, textureId = faceTex, unlit = true)
            }
        }
        // Sliding yellow doors at carriage ends
        val doorShift = sim.trainDoorOpen * 1.15f
        r.drawMesh(MeshPrimitives.cube, cx - 5.2f + doorShift, 2.12f, z - 1.44f, 0.95f, 1.95f, 0.14f, Color.rgb(255, 204, 24))
        r.drawMesh(MeshPrimitives.cube, cx + 5.2f - doorShift, 2.12f, z - 1.44f, 0.95f, 1.95f, 0.14f, Color.rgb(255, 204, 24))
    }

    fun drawSpecialVehicle(
        v: VehicleState,
        isPlayerCockpit: Boolean,
        occupant: HeroState?,
        detailLod: Boolean,
    ): Boolean {
        val w = v.type.halfWidth * 2f
        val l = v.type.halfLength * 2f
        val bh = v.type.bodyHeight
        val ch = v.type.cabinHeight

        val rad = v.yaw * DymerkaRenderer.DEG_TO_RAD
        val sinY = sin(rad)
        val cosY = cos(rad)
        fun vLoc(
            lx: Float, ly: Float, lz: Float,
            sx: Float, sy: Float, sz: Float,
            col: Int,
            mesh: MeshBuffer = MeshPrimitives.cube,
            unlit: Boolean = false,
            roll: Float = 0f,
            extraPitch: Float = 0f,
            extraYaw: Float = 0f,
            mode: Float = 2f,
            spec: Float = 0.55f,
            alpha: Float = 1f,
        ) {
            val wx = v.x + lx * cosY + lz * sinY
            val wz = v.z - lx * sinY + lz * cosY
            r.drawMesh(mesh, wx, v.y + ly, wz, sx, sy, sz, col, yaw = v.yaw + extraYaw, pitch = v.pitch + extraPitch, roll = roll, unlit = unlit, shaderMode = mode, specular = spec, alpha = alpha)
        }

        when (v.type) {
            VehicleType.TANK -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.1f, 1f, l * 1.05f, Color.BLACK, yaw = v.yaw, alpha = 0.36f, unlit = true)
                if (isPlayerCockpit) {
                    vLoc(0f, 1.35f, 2.8f, 0.32f, 0.32f, 4.6f, Color.rgb(66, 80, 50))
                    r.drawCockpitSteeringWheel(v, bh, ch, w, sinY, cosY)
                    return true
                }
                vLoc(-w * 0.44f, 0.48f, 0f, 0.72f, 0.92f, l * 0.98f, Color.rgb(34, 38, 32), mode = 0f)
                vLoc(w * 0.44f, 0.48f, 0f, 0.72f, 0.92f, l * 0.98f, Color.rgb(34, 38, 32), mode = 0f)
                vLoc(0f, 0.85f, 0f, w * 0.82f, 0.92f, l * 0.90f, v.color)
                vLoc(0f, 1.65f, -0.15f, w * 0.62f, 0.74f, l * 0.48f, Color.rgb(64, 78, 48))
                vLoc(0f, 1.72f, 2.95f, 0.26f, 0.26f, 4.4f, Color.rgb(52, 64, 40))
                vLoc(0f, 2.1f, -0.3f, 0.75f, 0.25f, 0.75f, Color.rgb(48, 56, 42), MeshPrimitives.cylinder)
                return true
            }

            VehicleType.HELICOPTER -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.3f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = (0.34f - v.y * 0.002f).coerceAtLeast(0.08f), unlit = true)
                val rotorYaw = v.wheelSpin + sim.worldTime * 320f
                if (isPlayerCockpit) {
                    r.drawCockpitSteeringWheel(v, bh, ch, w, sinY, cosY, isYoke = true)
                    vLoc(0f, 2.85f, 0.3f, 8.2f, 0.05f, 0.35f, Color.rgb(40, 44, 48), extraYaw = rotorYaw, mode = 0f, alpha = 0.6f)
                    return true
                }
                vLoc(-0.95f, 0.14f, 0.1f, 0.14f, 0.14f, 3.6f, Color.rgb(44, 48, 54))
                vLoc(0.95f, 0.14f, 0.1f, 0.14f, 0.14f, 3.6f, Color.rgb(44, 48, 54))
                vLoc(-0.95f, 0.42f, -0.6f, 0.10f, 0.55f, 0.10f, Color.rgb(44, 48, 54))
                vLoc(0.95f, 0.42f, -0.6f, 0.10f, 0.55f, 0.10f, Color.rgb(44, 48, 54))
                vLoc(-0.95f, 0.42f, 0.8f, 0.10f, 0.55f, 0.10f, Color.rgb(44, 48, 54))
                vLoc(0.95f, 0.42f, 0.8f, 0.10f, 0.55f, 0.10f, Color.rgb(44, 48, 54))

                // Rear fuselage + floor + ceiling (open cockpit with clear glass canopy!)
                vLoc(0f, 1.35f, -0.45f, 2.15f, 1.55f, 2.9f, v.color)
                vLoc(0f, 0.72f, 1.55f, 1.98f, 0.36f, 1.85f, v.color)
                vLoc(0f, 2.04f, 1.40f, 1.90f, 0.14f, 1.55f, v.color)
                vLoc(-0.88f, 1.44f, 2.02f, 0.12f, 1.15f, 0.12f, Color.rgb(34, 38, 44), mode = 0f)
                vLoc(0.88f, 1.44f, 2.02f, 0.12f, 1.15f, 0.12f, Color.rgb(34, 38, 44), mode = 0f)

                if (detailLod) {
                    vLoc(0f, 1.05f, 1.32f, 1.3f, 0.34f, 0.46f, Color.rgb(42, 46, 54), mode = 0f)
                    vLoc(0f, 1.14f, 1.82f, 1.5f, 0.28f, 0.45f, Color.rgb(34, 38, 44), mode = 0f)
                    if (occupant != null) {
                        r.drawSeatedDriver(v, occupant, 0f, 1.06f, 1.32f, sinY, cosY)
                    }
                }

                // Tail boom, tail fin & rotors
                vLoc(0f, 1.55f, -3.4f, 0.55f, 0.55f, 4.2f, v.color)
                vLoc(0f, 2.15f, -5.2f, 0.24f, 1.35f, 0.85f, v.color)
                vLoc(0.32f, 2.35f, -5.2f, 0.08f, 1.35f, 0.22f, Color.rgb(255, 208, 42), extraPitch = rotorYaw)
                vLoc(0f, 2.38f, 0.2f, 0.28f, 0.55f, 0.28f, Color.rgb(34, 38, 42), MeshPrimitives.cylinder)
                vLoc(0f, 2.66f, 0.2f, 9.6f, 0.07f, 0.42f, Color.rgb(32, 36, 40), extraYaw = rotorYaw)
                vLoc(0f, 2.68f, 0.2f, 0.42f, 0.07f, 9.6f, Color.rgb(255, 208, 42), extraYaw = rotorYaw)

                // Crystal-clear untinted helicopter canopy drawn after cabin interior
                GLES20.glDepthMask(false)
                vLoc(0f, 1.44f, 1.65f, 1.82f, 1.06f, 1.55f, DymerkaRenderer.CLEAR_GLASS_COLOR, spec = 0.98f, alpha = 0.22f)
                GLES20.glDepthMask(true)
                return true
            }

            VehicleType.AIRPLANE -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.15f, 1f, l * 1.05f, Color.BLACK, yaw = v.yaw, alpha = (0.32f - v.y * 0.002f).coerceAtLeast(0.08f), unlit = true)
                val propAngle = v.wheelSpin + sim.worldTime * 420f
                if (isPlayerCockpit) {
                    r.drawCockpitSteeringWheel(v, bh, ch, w, sinY, cosY, isYoke = true)
                    vLoc(0f, 1.45f, 3.6f, 2.2f, 0.14f, 0.08f, Color.rgb(42, 46, 52), roll = propAngle, mode = 0f, alpha = 0.65f)
                    return true
                }
                vLoc(0f, 1.35f, 0f, 1.55f, 1.45f, 7.6f, v.color)
                if (detailLod && occupant != null) {
                    r.drawSeatedDriver(v, occupant, 0f, 1.72f, 0.72f, sinY, cosY)
                }
                vLoc(0f, 1.42f, 0.6f, 11.4f, 0.18f, 1.95f, v.color)
                vLoc(-3.6f, 1.48f, 0.6f, 1.6f, 0.22f, 1.98f, Color.rgb(0, 91, 187), unlit = true)
                vLoc(3.6f, 1.48f, 0.6f, 1.6f, 0.22f, 1.98f, Color.rgb(255, 213, 0), unlit = true)
                vLoc(0f, 1.45f, -3.5f, 4.2f, 0.14f, 1.1f, v.color)
                vLoc(0f, 2.35f, -3.5f, 0.22f, 1.85f, 1.25f, v.color)
                vLoc(-1.05f, 0.42f, 1.3f, 0.24f, 0.72f, 0.72f, Color.rgb(28, 30, 34), MeshPrimitives.cylinder, roll = 90f)
                vLoc(1.05f, 0.42f, 1.3f, 0.24f, 0.72f, 0.72f, Color.rgb(28, 30, 34), MeshPrimitives.cylinder, roll = 90f)
                vLoc(0f, 1.35f, 3.95f, 0.35f, 0.35f, 0.45f, Color.rgb(42, 46, 52), MeshPrimitives.cone, extraPitch = 90f)
                vLoc(0f, 1.35f, 4.18f, 2.4f, 0.18f, 0.10f, Color.rgb(255, 208, 42), roll = propAngle)

                GLES20.glDepthMask(false)
                vLoc(0f, 2.18f, 0.8f, 1.25f, 0.78f, 2.4f, DymerkaRenderer.CLEAR_GLASS_COLOR, spec = 0.98f, alpha = 0.24f)
                GLES20.glDepthMask(true)
                return true
            }

            VehicleType.FIRE_TRUCK -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.15f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = 0.32f, unlit = true)
                val bodyCol = Color.rgb(218, 34, 38)
                vLoc(0f, 0.42f + bh * 0.5f, 0f, w, bh, l, bodyCol)
                if (isPlayerCockpit) {
                    r.drawCockpitSteeringWheel(v, bh, ch, w, sinY, cosY)
                    return true
                }
                // Rear pump compartment
                vLoc(0f, 0.42f + bh + ch * 0.46f, -l * 0.16f, w * 0.94f, ch, l * 0.62f, bodyCol)
                // Hollow front cab with seats, driver & untinted clear glass!
                val cabZ0 = l * 0.16f
                val cabZ1 = l * 0.46f
                val cabCz = (cabZ0 + cabZ1) * 0.5f
                val cabLen = cabZ1 - cabZ0
                val roofY = 0.42f + bh + ch - 0.07f
                vLoc(0f, roofY, cabCz, w * 0.94f, 0.14f, cabLen, bodyCol)
                vLoc(-w * 0.43f, 0.42f + bh + ch * 0.46f, cabZ1 - 0.08f, 0.14f, ch, 0.14f, bodyCol)
                vLoc(w * 0.43f, 0.42f + bh + ch * 0.46f, cabZ1 - 0.08f, 0.14f, ch, 0.14f, bodyCol)
                vLoc(-w * 0.43f, 0.42f + bh + ch * 0.46f, cabZ0 + 0.08f, 0.16f, ch, 0.16f, bodyCol)
                vLoc(w * 0.43f, 0.42f + bh + ch * 0.46f, cabZ0 + 0.08f, 0.16f, ch, 0.16f, bodyCol)

                if (detailLod) {
                    val seatY = 0.42f + bh + 0.16f
                    vLoc(0.42f, seatY, cabCz - 0.1f, 0.58f, 0.36f, 0.52f, Color.rgb(38, 42, 48), mode = 0f)
                    vLoc(-0.42f, seatY, cabCz - 0.1f, 0.58f, 0.36f, 0.52f, Color.rgb(38, 42, 48), mode = 0f)
                    vLoc(0f, 0.42f + bh + 0.22f, cabZ1 - 0.22f, w * 0.80f, 0.34f, 0.32f, Color.rgb(28, 32, 38), mode = 0f)
                    if (occupant != null) {
                        r.drawSeatedDriver(v, occupant, 0.36f, 0.42f + bh + 0.12f, cabCz - 0.06f, sinY, cosY)
                    } else if (v.isTrafficAi || kotlin.math.abs(v.speed) > 0.5f) {
                        r.drawSeatedNpcDriver(v, 0.36f, 0.42f + bh + 0.12f, cabCz - 0.06f, Color.rgb(198, 46, 42), Color.rgb(245, 206, 48), sinY, cosY)
                    }
                }

                vLoc(0f, 0.95f, 0f, w + 0.06f, 0.24f, l * 0.96f, Color.WHITE)
                vLoc(0f, 0.42f + bh + 0.35f, -1.1f, 0.92f, 0.26f, l * 0.62f, Color.rgb(210, 218, 228), spec = 0.85f)
                val flash = sin(v.sirenPhase) > 0f
                vLoc(-0.55f, 0.42f + bh + ch + 0.14f, 1.4f, 0.45f, 0.22f, 0.35f, if (flash) Color.rgb(42, 138, 255) else Color.rgb(18, 42, 84), unlit = flash, mode = 0f)
                vLoc(0.55f, 0.42f + bh + ch + 0.14f, 1.4f, 0.45f, 0.22f, 0.35f, if (!flash) Color.rgb(255, 42, 52) else Color.rgb(72, 16, 20), unlit = !flash, mode = 0f)
                val hw = v.type.halfWidth
                val wzOff = v.type.halfLength * 0.65f
                vLoc(-hw, 0.42f, wzOff, 0.38f, 0.84f, 0.84f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)
                vLoc(hw, 0.42f, wzOff, 0.38f, 0.84f, 0.84f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)
                vLoc(-hw, 0.42f, -wzOff, 0.38f, 0.84f, 0.84f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)
                vLoc(hw, 0.42f, -wzOff, 0.38f, 0.84f, 0.84f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)

                if (detailLod) {
                    GLES20.glDepthMask(false)
                    vLoc(0f, 0.42f + bh + ch * 0.46f, cabCz, w * 0.88f, ch * 0.84f, cabLen * 0.94f, DymerkaRenderer.CLEAR_GLASS_COLOR, spec = 0.98f, alpha = 0.22f)
                    GLES20.glDepthMask(true)
                }
                return true
            }

            VehicleType.AMBULANCE -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.15f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = 0.32f, unlit = true)
                val bodyCol = Color.rgb(248, 250, 254)
                vLoc(0f, 0.42f + bh * 0.5f, 0f, w, bh, l, bodyCol)
                if (isPlayerCockpit) {
                    r.drawCockpitSteeringWheel(v, bh, ch, w, sinY, cosY)
                    return true
                }
                // Rear medical cabin + hollow front cab
                vLoc(0f, 0.42f + bh + ch * 0.45f, -l * 0.14f, w * 0.94f, ch, l * 0.64f, bodyCol)
                val cabZ0 = l * 0.18f
                val cabZ1 = l * 0.45f
                val cabCz = (cabZ0 + cabZ1) * 0.5f
                val cabLen = cabZ1 - cabZ0
                val roofY = 0.42f + bh + ch - 0.07f
                vLoc(0f, roofY, cabCz, w * 0.94f, 0.14f, cabLen, bodyCol)
                vLoc(-w * 0.43f, 0.42f + bh + ch * 0.45f, cabZ1 - 0.08f, 0.13f, ch, 0.13f, bodyCol)
                vLoc(w * 0.43f, 0.42f + bh + ch * 0.45f, cabZ1 - 0.08f, 0.13f, ch, 0.13f, bodyCol)

                if (detailLod) {
                    val seatY = 0.42f + bh + 0.16f
                    vLoc(0.38f, seatY, cabCz - 0.08f, 0.55f, 0.34f, 0.50f, Color.rgb(42, 46, 52), mode = 0f)
                    vLoc(-0.38f, seatY, cabCz - 0.08f, 0.55f, 0.34f, 0.50f, Color.rgb(42, 46, 52), mode = 0f)
                    vLoc(0f, 0.42f + bh + 0.22f, cabZ1 - 0.20f, w * 0.80f, 0.32f, 0.30f, Color.rgb(28, 32, 38), mode = 0f)
                    if (occupant != null) {
                        r.drawSeatedDriver(v, occupant, 0.34f, 0.42f + bh + 0.12f, cabCz - 0.05f, sinY, cosY)
                    } else if (v.isTrafficAi || kotlin.math.abs(v.speed) > 0.5f) {
                        r.drawSeatedNpcDriver(v, 0.34f, 0.42f + bh + 0.12f, cabCz - 0.05f, Color.rgb(236, 244, 250), Color.rgb(54, 42, 34), sinY, cosY)
                    }
                }

                vLoc(0f, 0.95f, 0f, w + 0.05f, 0.22f, l * 0.95f, Color.rgb(228, 38, 48))
                vLoc(0f, 0.42f + bh + ch + 0.05f, -0.4f, 0.9f, 0.06f, 0.3f, Color.rgb(228, 38, 48), unlit = true)
                vLoc(0f, 0.42f + bh + ch + 0.06f, -0.4f, 0.3f, 0.06f, 0.9f, Color.rgb(228, 38, 48), unlit = true)
                val flash = sin(v.sirenPhase) > 0f
                vLoc(0f, 0.42f + bh + ch + 0.14f, 1.3f, 0.95f, 0.20f, 0.34f, if (flash) Color.rgb(42, 148, 255) else Color.rgb(20, 52, 92), unlit = flash, mode = 0f)
                val hw = v.type.halfWidth
                val wzOff = v.type.halfLength * 0.65f
                vLoc(-hw, 0.40f, wzOff, 0.34f, 0.78f, 0.78f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)
                vLoc(hw, 0.40f, wzOff, 0.34f, 0.78f, 0.78f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)
                vLoc(-hw, 0.40f, -wzOff, 0.34f, 0.78f, 0.78f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)
                vLoc(hw, 0.40f, -wzOff, 0.34f, 0.78f, 0.78f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)

                if (detailLod) {
                    GLES20.glDepthMask(false)
                    vLoc(0f, 0.42f + bh + ch * 0.45f, cabCz, w * 0.88f, ch * 0.84f, cabLen * 0.94f, DymerkaRenderer.CLEAR_GLASS_COLOR, spec = 0.98f, alpha = 0.22f)
                    GLES20.glDepthMask(true)
                }
                return true
            }

            else -> return false
        }
    }

    fun drawFirstPersonHandheld() {
        val h = sim.activeHero
        if (sim.cameraMode != CameraMode.FIRST_PERSON || sim.phase != GamePhase.PLAYING || h.inVehicleId != null) return

        val yawRad = sim.lookYaw * DymerkaRenderer.DEG_TO_RAD
        val pitchRad = sim.lookPitch * DymerkaRenderer.DEG_TO_RAD
        val cosP = cos(pitchRad)
        val fx = sin(yawRad) * cosP
        val fy = sin(pitchRad)
        val fz = cos(yawRad) * cosP
        val rx = -cos(yawRad)
        val rz = sin(yawRad)

        if (sim.showPhone) {
            val px = sim.camX + fx * 0.56f + rx * 0.18f
            val py = sim.camY - 0.14f + fy * 0.45f
            val pz = sim.camZ + fz * 0.56f + rz * 0.18f
            r.drawMesh(MeshPrimitives.cube, px, py, pz, 0.16f, 0.28f, 0.03f, Color.rgb(22, 26, 34), yaw = sim.lookYaw, pitch = -sim.lookPitch + 8f)
            r.drawMesh(MeshPrimitives.cube, px - fx * 0.018f, py, pz - fz * 0.018f, 0.14f, 0.24f, 0.01f, Color.rgb(38, 138, 245), yaw = sim.lookYaw, pitch = -sim.lookPitch + 8f, unlit = true)
            return
        }

        val weapon = sim.activeWeapon
        if (weapon == WeaponType.SNOWBALL) {
            val throwAnim = (h.punchTimer / 0.22f).coerceIn(0f, 1f)
            val swing = sin(throwAnim * Math.PI.toFloat())
            val bx = sim.camX + fx * (0.56f + swing * 0.34f) + rx * 0.25f
            val by = sim.camY - 0.18f + fy * (0.48f + swing * 0.28f) + swing * 0.12f
            val bz = sim.camZ + fz * (0.56f + swing * 0.34f) + rz * 0.25f
            r.drawMesh(MeshPrimitives.sphereLow, bx, by, bz, 0.20f, 0.20f, 0.20f, Color.rgb(245, 250, 255))
            return
        }
        if (weapon != WeaponType.FIST) {
            val recoil = (h.punchTimer / 0.16f).coerceIn(0f, 1f) * 0.09f
            val gx = sim.camX + fx * (0.64f - recoil) + rx * 0.26f
            val gy = sim.camY - 0.22f + fy * (0.55f - recoil) + recoil * 0.15f
            val gz = sim.camZ + fz * (0.64f - recoil) + rz * 0.26f
            val barrelLen = when (weapon) {
                WeaponType.PISTOL -> 0.34f
                WeaponType.SHOTGUN -> 0.72f
                WeaponType.RIFLE -> 0.68f
                WeaponType.SNOWBALL -> 0.26f
                WeaponType.FIST -> 0.3f
            }
            val bodyCol = when (weapon) {
                WeaponType.PISTOL -> Color.rgb(44, 48, 56)
                WeaponType.SHOTGUN -> Color.rgb(122, 76, 44)
                WeaponType.RIFLE -> Color.rgb(52, 56, 44)
                WeaponType.SNOWBALL -> Color.WHITE
                WeaponType.FIST -> Color.DKGRAY
            }
            r.drawMesh(MeshPrimitives.cube, gx, gy, gz, 0.08f, 0.11f, barrelLen, bodyCol, yaw = sim.lookYaw, pitch = -sim.lookPitch, shaderMode = 2f, specular = 0.75f)
            if (weapon == WeaponType.RIFLE) {
                r.drawMesh(MeshPrimitives.cube, gx + fx * 0.06f, gy - 0.10f, gz + fz * 0.06f, 0.06f, 0.16f, 0.09f, Color.rgb(168, 92, 42), yaw = sim.lookYaw, pitch = -sim.lookPitch + 15f)
            }
            if (sim.muzzleFlashTimer > 0f) {
                val mx = gx + fx * (barrelLen * 0.58f)
                val my = gy + fy * (barrelLen * 0.58f) + 0.02f
                val mz = gz + fz * (barrelLen * 0.58f)
                r.drawMesh(MeshPrimitives.sphereLow, mx, my, mz, 0.18f, 0.18f, 0.18f, Color.rgb(255, 224, 92), unlit = true)
            }
            return
        }

        if (h.punchTimer <= 0f) return
        val p = (h.punchTimer / 0.28f).coerceIn(0f, 1f)
        val thrust = sin(p * Math.PI.toFloat())
        val side = if (h.punchHand == 0) -0.34f else 0.34f
        val dist = 0.58f + thrust * 0.72f
        val fistX = sim.camX + fx * dist + rx * side * (1f - thrust * 0.45f)
        val fistY = sim.camY - 0.26f + thrust * 0.16f
        val fistZ = sim.camZ + fz * dist + rz * side * (1f - thrust * 0.45f)
        r.drawMesh(MeshPrimitives.cube, fistX, fistY, fistZ, 0.22f, 0.20f, 0.42f, h.sleeveColor, yaw = sim.lookYaw)
        r.drawMesh(MeshPrimitives.sphereLow, fistX + fx * 0.22f, fistY + 0.02f, fistZ + fz * 0.22f, 0.24f, 0.22f, 0.24f, Color.rgb(232, 192, 166))
    }

    fun drawInteriorScene(b: Building, snap: GameSimulation.RenderFrameSnapshot) {
        val hw = sim.interiorRoomHalfW
        val hd = sim.interiorRoomHalfD
        val roomH = 4.6f

        if (sim.inApartmentLobby && b.kind == BuildingKind.APARTMENT) {
            r.drawMesh(MeshPrimitives.flatQuad, 0f, 0f, 0f, hw * 2f, 1f, hd * 2f, Color.rgb(188, 194, 202), specular = 0.32f)
            r.drawMesh(MeshPrimitives.cube, 0f, roomH + 0.15f, 0f, hw * 2f, 0.3f, hd * 2f, Color.rgb(232, 236, 240))
            val lobbyWall = Color.rgb(212, 224, 214)
            r.drawMesh(MeshPrimitives.cube, 0f, roomH * 0.5f, -hd - 0.15f, hw * 2f + 0.6f, roomH, 0.3f, lobbyWall)
            r.drawMesh(MeshPrimitives.cube, 0f, roomH * 0.5f, hd + 0.15f, hw * 2f + 0.6f, roomH, 0.3f, lobbyWall)
            r.drawMesh(MeshPrimitives.cube, -hw - 0.15f, roomH * 0.5f, 0f, 0.3f, roomH, hd * 2f + 0.6f, lobbyWall)
            r.drawMesh(MeshPrimitives.cube, hw + 0.15f, roomH * 0.5f, 0f, 0.3f, roomH, hd * 2f + 0.6f, lobbyWall)
            // Lower painted wainscot strip around stairwell walls
            r.drawMesh(MeshPrimitives.cube, 0f, 0.7f, -hd + 0.02f, hw * 2f, 1.4f, 0.08f, Color.rgb(92, 134, 114))
            r.drawMesh(MeshPrimitives.cube, -hw + 0.02f, 0.7f, 0f, 0.08f, 1.4f, hd * 2f, Color.rgb(92, 134, 114))
            r.drawMesh(MeshPrimitives.cube, hw - 0.02f, 0.7f, 0f, 0.08f, 1.4f, hd * 2f, Color.rgb(92, 134, 114))
            // Ceiling lights
            r.drawMesh(MeshPrimitives.cube, 0f, roomH - 0.05f, -3.5f, 2.4f, 0.1f, 1.2f, Color.rgb(255, 248, 224), unlit = true)
            r.drawMesh(MeshPrimitives.cube, 0f, roomH - 0.05f, 3.5f, 2.4f, 0.1f, 1.2f, Color.rgb(255, 248, 224), unlit = true)
            // Street exit door at front (+hd)
            r.drawMesh(MeshPrimitives.cube, 0f, 1.45f, hd - 0.04f, 2.4f, 2.9f, 0.18f, Color.rgb(66, 74, 88))
            r.drawMesh(MeshPrimitives.openCylinder, 0f, 0.08f, hd - 1.35f, 2.6f, 0.16f, 2.6f, Color.rgb(34, 229, 139), alpha = 0.55f, unlit = true)
            // Staircase climbing up along the left wall
            for (stepIdx in 0 until 7) {
                r.drawMesh(
                    MeshPrimitives.cube,
                    -hw + 2.1f,
                    0.22f + stepIdx * 0.34f,
                    2.5f - stepIdx * 0.95f,
                    3.2f,
                    0.44f + stepIdx * 0.68f,
                    0.95f,
                    Color.rgb(164, 170, 178),
                )
            }
            r.drawMesh(MeshPrimitives.cube, -hw + 3.7f, 1.7f, -0.5f, 0.12f, 1.2f, 6.8f, Color.rgb(52, 58, 68))
            // Metal mailboxes mounted on right wall
            r.drawMesh(MeshPrimitives.cube, hw - 0.25f, 1.65f, 0.8f, 0.32f, 1.55f, 3.4f, Color.rgb(66, 92, 138))
            r.drawMesh(MeshPrimitives.cube, hw - 0.42f, 1.75f, 0.8f, 0.06f, 1.15f, 2.8f, Color.rgb(212, 220, 232))
            // Steel elevator doors + illuminated call button on back-right
            r.drawMesh(MeshPrimitives.cube, 4.4f, 1.55f, -hd + 0.18f, 2.3f, 3.1f, 0.22f, Color.rgb(154, 162, 174), shaderMode = 2f, specular = 0.72f)
            r.drawMesh(MeshPrimitives.cube, 4.4f, 1.55f, -hd + 0.30f, 0.08f, 2.9f, 0.06f, Color.rgb(42, 48, 58))
            r.drawMesh(MeshPrimitives.cube, 5.9f, 1.45f, -hd + 0.14f, 0.22f, 0.42f, 0.08f, Color.rgb(255, 198, 42), unlit = true)
            // Apartment door straight ahead (-hd) with bright welcome pad
            r.drawMesh(MeshPrimitives.cube, 0f, 1.45f, -hd + 0.12f, 2.2f, 2.9f, 0.22f, Color.rgb(112, 66, 38))
            r.drawMesh(MeshPrimitives.cube, 0.75f, 1.38f, -hd + 0.26f, 0.16f, 0.12f, 0.14f, Color.rgb(255, 214, 52), unlit = true)
            r.drawMesh(MeshPrimitives.cube, 0f, 2.15f, -hd + 0.25f, 0.55f, 0.25f, 0.06f, Color.rgb(255, 204, 24), unlit = true)
            r.drawMesh(MeshPrimitives.openCylinder, 0f, 0.09f, -hd + 1.45f, 2.7f, 0.18f, 2.7f, Color.rgb(42, 198, 255), alpha = 0.62f, unlit = true)

            val iNpcs = snap.interiorNpcs
            for (i in 0 until iNpcs.size) {
                drawInteriorNpc(iNpcs[i])
            }
            return
        }

        val floorCol: Int
        val wallCol: Int
        when (b.kind) {
            BuildingKind.SCHOOL -> { floorCol = Color.rgb(212, 196, 164); wallCol = Color.rgb(242, 232, 206) }
            BuildingKind.SENSEI -> { floorCol = Color.rgb(42, 46, 54); wallCol = Color.rgb(228, 228, 234) }
            BuildingKind.WEAPON_SHOP -> { floorCol = Color.rgb(74, 78, 84); wallCol = Color.rgb(112, 102, 92) }
            BuildingKind.KOPIEYKA -> { floorCol = Color.rgb(232, 234, 238); wallCol = Color.rgb(250, 240, 238) }
            BuildingKind.SHAWARMA -> { floorCol = Color.rgb(176, 134, 98); wallCol = Color.rgb(246, 224, 188) }
            BuildingKind.AVRORA -> { floorCol = Color.rgb(248, 242, 214); wallCol = Color.rgb(252, 246, 222) }
            BuildingKind.HOME, BuildingKind.HOUSE, BuildingKind.APARTMENT -> {
                floorCol = Color.rgb(184, 138, 92); wallCol = Color.rgb(244, 236, 220)
            }
            BuildingKind.BANK -> { floorCol = Color.rgb(222, 226, 234); wallCol = Color.rgb(238, 236, 228) }
            BuildingKind.POLICE_STATION -> { floorCol = Color.rgb(188, 196, 208); wallCol = Color.rgb(222, 230, 242) }
            BuildingKind.CHURCH -> { floorCol = Color.rgb(142, 96, 56); wallCol = Color.rgb(248, 242, 226) }
            BuildingKind.MILITARY_HANGAR, BuildingKind.MILITARY_TOWER -> {
                floorCol = Color.rgb(92, 98, 90); wallCol = Color.rgb(116, 126, 108)
            }
            BuildingKind.HOSPITAL, BuildingKind.PHARMACY -> { floorCol = Color.rgb(234, 244, 242); wallCol = Color.rgb(246, 250, 250) }
            BuildingKind.TECH_SHOP -> { floorCol = Color.rgb(218, 228, 244); wallCol = Color.rgb(236, 244, 254) }
            else -> { floorCol = Color.rgb(198, 202, 210); wallCol = Color.rgb(232, 236, 242) }
        }

        r.drawMesh(MeshPrimitives.flatQuad, 0f, 0f, 0f, hw * 2f, 1f, hd * 2f, floorCol, specular = 0.28f)
        r.drawMesh(MeshPrimitives.cube, 0f, roomH + 0.15f, 0f, hw * 2f, 0.3f, hd * 2f, Color.rgb(226, 230, 238))
        r.drawMesh(MeshPrimitives.cube, 0f, roomH * 0.5f, -hd - 0.15f, hw * 2f + 0.6f, roomH, 0.3f, wallCol)
        r.drawMesh(MeshPrimitives.cube, 0f, roomH * 0.5f, hd + 0.15f, hw * 2f + 0.6f, roomH, 0.3f, wallCol)
        r.drawMesh(MeshPrimitives.cube, -hw - 0.15f, roomH * 0.5f, 0f, 0.3f, roomH, hd * 2f + 0.6f, wallCol)
        r.drawMesh(MeshPrimitives.cube, hw + 0.15f, roomH * 0.5f, 0f, 0.3f, roomH, hd * 2f + 0.6f, wallCol)

        val lOffX = hw * 0.45f
        val lOffZ = hd * 0.45f
        val lightCol = Color.rgb(255, 250, 232)
        r.drawMesh(MeshPrimitives.cube, -lOffX, roomH - 0.05f, -lOffZ, 2.8f, 0.1f, 1.4f, lightCol, unlit = true)
        r.drawMesh(MeshPrimitives.cube, lOffX, roomH - 0.05f, -lOffZ, 2.8f, 0.1f, 1.4f, lightCol, unlit = true)
        r.drawMesh(MeshPrimitives.cube, -lOffX, roomH - 0.05f, lOffZ, 2.8f, 0.1f, 1.4f, lightCol, unlit = true)
        r.drawMesh(MeshPrimitives.cube, lOffX, roomH - 0.05f, lOffZ, 2.8f, 0.1f, 1.4f, lightCol, unlit = true)

        r.drawMesh(MeshPrimitives.cube, 0f, 1.45f, hd - 0.04f, 2.4f, 2.9f, 0.18f, Color.rgb(74, 48, 32))
        r.drawMesh(MeshPrimitives.cube, 0f, 3.1f, hd - 0.06f, 2.4f, 0.45f, 0.16f, Color.rgb(34, 212, 118), unlit = true)
        r.drawMesh(MeshPrimitives.openCylinder, 0f, 0.08f, hd - 1.35f, 2.6f, 0.16f, 2.6f, Color.rgb(34, 229, 139), alpha = 0.55f, unlit = true)

        when (b.kind) {
            BuildingKind.SCHOOL -> {
                r.drawMesh(MeshPrimitives.cube, 0f, 2.1f, -hd + 0.12f, 8.4f, 2.2f, 0.15f, Color.rgb(26, 92, 54))
                r.drawMesh(MeshPrimitives.cube, 0f, 0.85f, -hd + 2.2f, 3.2f, 0.8f, 1.1f, Color.rgb(156, 102, 54))
                val deskCol = Color.rgb(186, 134, 76)
                for (colIdx in 0 until 4) {
                    val dx = when (colIdx) { 0 -> -8f; 1 -> -3.5f; 2 -> 3.5f; else -> 8f }
                    r.drawMesh(MeshPrimitives.cube, dx, 0.72f, -4.5f, 1.6f, 0.72f, 0.9f, deskCol)
                    r.drawMesh(MeshPrimitives.cube, dx, 0.72f, 1.5f, 1.6f, 0.72f, 0.9f, deskCol)
                }
            }
            BuildingKind.WEAPON_SHOP -> {
                r.drawMesh(MeshPrimitives.cube, 1.5f, 0.65f, -1.8f, hw * 1.4f, 1.3f, 0.65f, Color.rgb(92, 54, 34))
                r.drawMesh(MeshPrimitives.cube, -6.5f, 0.6f, 3.5f, 2.4f, 1.2f, 4.5f, Color.rgb(68, 48, 34))
                r.drawMesh(MeshPrimitives.cube, -hw + 0.25f, 2.1f, 3.5f, 0.25f, 2.4f, 5.2f, Color.rgb(42, 46, 52))
                val laneCol = Color.rgb(232, 62, 52)
                r.drawMesh(MeshPrimitives.cube, -6.5f, 0.04f, -8.2f, 0.14f, 0.04f, 11.5f, laneCol, unlit = true)
                r.drawMesh(MeshPrimitives.cube, -2.5f, 0.04f, -8.2f, 0.14f, 0.04f, 11.5f, laneCol, unlit = true)
                r.drawMesh(MeshPrimitives.cube, 1.5f, 0.04f, -8.2f, 0.14f, 0.04f, 11.5f, laneCol, unlit = true)
                r.drawMesh(MeshPrimitives.cube, 5.5f, 0.04f, -8.2f, 0.14f, 0.04f, 11.5f, laneCol, unlit = true)

                val targets = snap.rangeTargets
                for (i in 0 until targets.size) {
                    val rt = targets[i]
                    val col = if (rt.hitTimer > 0f) Color.rgb(34, 229, 139) else Color.rgb(238, 52, 52)
                    r.drawMesh(MeshPrimitives.cube, rt.x, rt.y * 0.5f, rt.z, 0.14f, rt.y, 0.14f, Color.rgb(62, 66, 72))
                    r.drawMesh(MeshPrimitives.cylinder, rt.x, rt.y, rt.z, 1.25f, 0.16f, 1.25f, Color.WHITE, pitch = 90f)
                    r.drawMesh(MeshPrimitives.cylinder, rt.x, rt.y, rt.z + 0.09f, 0.68f, 0.12f, 0.68f, col, pitch = 90f, unlit = rt.hitTimer > 0f)
                }
            }
            BuildingKind.SENSEI -> {
                r.drawMesh(MeshPrimitives.frontFaceQuad, 0f, 3.1f, -hd + 0.12f, 5.4f, 1.35f, 1f, Color.WHITE, textureId = textures.signSensei, unlit = true)
                r.drawMesh(MeshPrimitives.cube, 0f, 0.55f, -3.5f, 5.5f, 1.1f, 1.0f, Color.rgb(26, 28, 36))
                val metalCol = Color.rgb(210, 214, 222)
                r.drawMesh(MeshPrimitives.cube, -5.5f, 1.1f, 0.8f, 0.2f, 2.2f, 3.4f, metalCol)
                r.drawMesh(MeshPrimitives.cube, -5.5f, 1.35f, 0.8f, 0.65f, 1.1f, 2.6f, Color.rgb(228, 62, 82))
                r.drawMesh(MeshPrimitives.cube, 5.5f, 1.1f, 0.8f, 0.2f, 2.2f, 3.4f, metalCol)
                r.drawMesh(MeshPrimitives.cube, 5.5f, 1.35f, 0.8f, 0.65f, 1.1f, 2.6f, Color.rgb(52, 148, 228))
            }
            BuildingKind.KOPIEYKA, BuildingKind.AVRORA, BuildingKind.FORA -> {
                val tex = when (b.kind) {
                    BuildingKind.KOPIEYKA -> textures.signKopieyka
                    BuildingKind.AVRORA -> textures.signAvrora
                    else -> textures.signFora
                }
                val shelfCol = when (b.kind) {
                    BuildingKind.KOPIEYKA -> Color.rgb(218, 42, 46)
                    BuildingKind.AVRORA -> Color.rgb(255, 204, 24)
                    else -> Color.rgb(34, 152, 82)
                }
                r.drawMesh(MeshPrimitives.frontFaceQuad, 0f, 3.1f, -hd + 0.12f, 5.6f, 1.4f, 1f, Color.WHITE, textureId = tex, unlit = true)
                r.drawMesh(MeshPrimitives.cube, 0f, 0.55f, -3.8f, 5.2f, 1.1f, 1.0f, shelfCol)
                val body = Color.rgb(236, 238, 244)
                r.drawMesh(MeshPrimitives.cube, -5.6f, 1.05f, 0.4f, 1.1f, 2.1f, 6.2f, body)
                r.drawMesh(MeshPrimitives.cube, -5.6f, 1.55f, 0.4f, 1.18f, 0.35f, 6.0f, shelfCol)
                r.drawMesh(MeshPrimitives.cube, 5.6f, 1.05f, 0.4f, 1.1f, 2.1f, 6.2f, body)
                r.drawMesh(MeshPrimitives.cube, 5.6f, 1.55f, 0.4f, 1.18f, 0.35f, 6.0f, shelfCol)
            }
            BuildingKind.HOME, BuildingKind.HOUSE, BuildingKind.APARTMENT -> {
                // Cozy home/apartment living room + bedroom + kitchen
                val rugCol = if (b.kind == BuildingKind.HOME) Color.rgb(42, 134, 186) else Color.rgb(176, 72, 62)
                r.drawMesh(MeshPrimitives.flatQuad, 0f, 0.02f, -0.4f, 5.8f, 1f, 4.4f, rugCol)
                // Sofa & colorful cushions on the left
                r.drawMesh(MeshPrimitives.cube, -3.2f, 0.42f, -0.6f, 1.3f, 0.65f, 3.4f, Color.rgb(92, 118, 152))
                r.drawMesh(MeshPrimitives.cube, -3.65f, 0.92f, -0.6f, 0.35f, 0.65f, 3.4f, Color.rgb(74, 96, 128))
                r.drawMesh(MeshPrimitives.cube, -3.1f, 0.85f, -1.4f, 0.45f, 0.42f, 0.55f, Color.rgb(255, 198, 48))
                // Coffee table + widescreen TV on right wall
                r.drawMesh(MeshPrimitives.cube, -1.0f, 0.34f, -0.6f, 1.1f, 0.48f, 1.6f, Color.rgb(142, 94, 52))
                r.drawMesh(MeshPrimitives.cube, 4.2f, 0.55f, -0.6f, 0.9f, 1.1f, 2.8f, Color.rgb(68, 48, 34))
                r.drawMesh(MeshPrimitives.cube, 4.4f, 1.62f, -0.6f, 0.16f, 1.15f, 2.1f, Color.rgb(20, 24, 30))
                r.drawMesh(MeshPrimitives.cube, 4.30f, 1.62f, -0.6f, 0.06f, 0.96f, 1.9f, Color.rgb(52, 146, 224), unlit = true)
                // Kitchen counter + fridge at back-left
                r.drawMesh(MeshPrimitives.cube, -4.4f, 0.55f, -hd + 1.2f, 4.2f, 1.1f, 1.2f, Color.rgb(218, 222, 228))
                r.drawMesh(MeshPrimitives.cube, -4.4f, 1.14f, -hd + 1.2f, 4.26f, 0.12f, 1.26f, Color.rgb(122, 86, 56))
                r.drawMesh(MeshPrimitives.cube, -7.2f, 1.25f, -hd + 1.2f, 1.2f, 2.5f, 1.2f, Color.rgb(240, 244, 248))
                // Bed + pillow at back-right + framed painting + sunny window
                r.drawMesh(MeshPrimitives.cube, 4.6f, 0.40f, -hd + 2.0f, 2.4f, 0.65f, 3.2f, Color.rgb(126, 78, 44))
                r.drawMesh(MeshPrimitives.cube, 4.6f, 0.72f, -hd + 1.9f, 2.2f, 0.25f, 2.9f, Color.rgb(42, 152, 208))
                r.drawMesh(MeshPrimitives.cube, 4.6f, 0.92f, -hd + 0.85f, 1.6f, 0.20f, 0.65f, Color.WHITE)
                r.drawMesh(MeshPrimitives.cube, 0f, 2.3f, -hd + 0.10f, 3.2f, 1.6f, 0.12f, Color.rgb(128, 198, 248), unlit = true)
                if (b.kind == BuildingKind.HOME) {
                    // Phone charging dock desk with live charging indicator LED
                    r.drawMesh(MeshPrimitives.cube, 2.2f, 0.45f, -hd + 1.25f, 1.2f, 0.90f, 0.95f, Color.rgb(78, 86, 102))
                    r.drawMesh(MeshPrimitives.cube, 2.2f, 0.95f, -hd + 1.25f, 0.62f, 0.08f, 0.46f, Color.rgb(24, 30, 42))
                    val ledCol = when {
                        sim.phoneBattery >= 99.5f -> Color.rgb(34, 229, 139)
                        sim.fastChargerOwned -> Color.rgb(52, 214, 255)
                        else -> Color.rgb(255, 198, 42)
                    }
                    r.drawMesh(MeshPrimitives.cube, 2.2f, 1.03f, -hd + 1.25f, 0.36f, 0.06f, 0.22f, ledCol, unlit = true)
                }
            }
            BuildingKind.BANK -> {
                r.drawMesh(MeshPrimitives.flatQuad, 0f, 0.02f, 0f, 6.2f, 1f, 7.6f, Color.rgb(162, 174, 192))
                r.drawMesh(MeshPrimitives.cube, 0f, 0.65f, -1.8f, hw * 1.3f, 1.3f, 0.8f, Color.rgb(104, 72, 46))
                r.drawMesh(MeshPrimitives.cube, 0f, 1.95f, -hd + 0.45f, 3.8f, 3.4f, 0.65f, Color.rgb(86, 94, 108), shaderMode = 2f, specular = 0.85f)
                r.drawMesh(MeshPrimitives.cylinder, 0f, 1.95f, -hd + 0.85f, 1.4f, 0.24f, 1.4f, Color.rgb(255, 208, 42), pitch = 90f, shaderMode = 2f, specular = 0.9f)
                r.drawMesh(MeshPrimitives.cube, -4.2f, 0.45f, -4.5f, 1.4f, 0.9f, 1.2f, Color.rgb(255, 214, 48), shaderMode = 2f, specular = 0.9f)
            }
            BuildingKind.POLICE_STATION -> {
                r.drawMesh(MeshPrimitives.cube, -2.5f, 0.6f, -2.2f, 5.4f, 1.2f, 1.1f, Color.rgb(34, 58, 106))
                r.drawMesh(MeshPrimitives.cube, 0f, 2.4f, -hd + 0.14f, 3.4f, 1.8f, 0.12f, Color.WHITE, textureId = textures.flagUa, unlit = true)
                for (bar in 0 until 6) {
                    r.drawMesh(MeshPrimitives.cylinder, 3.2f + bar * 0.8f, 1.8f, -2.8f, 0.10f, 3.6f, 0.10f, Color.rgb(66, 72, 84))
                }
            }
            BuildingKind.HOSPITAL, BuildingKind.PHARMACY -> {
                r.drawMesh(MeshPrimitives.cube, 0f, 0.6f, -4.2f, 5.2f, 1.2f, 1.0f, Color.rgb(220, 234, 240))
                r.drawMesh(MeshPrimitives.cube, -4.5f, 0.48f, -0.8f, 1.5f, 0.72f, 2.6f, Color.rgb(242, 248, 252))
                r.drawMesh(MeshPrimitives.cube, 4.5f, 0.48f, -0.8f, 1.5f, 0.72f, 2.6f, Color.rgb(242, 248, 252))
                r.drawMesh(MeshPrimitives.cube, -3.5f, 1.55f, -0.8f, 0.45f, 0.45f, 0.14f, Color.rgb(34, 229, 139), unlit = true)
                r.drawMesh(MeshPrimitives.cube, 0f, 2.6f, -hd + 0.14f, 1.8f, 0.45f, 0.12f, Color.rgb(232, 34, 46), unlit = true)
                r.drawMesh(MeshPrimitives.cube, 0f, 2.6f, -hd + 0.14f, 0.45f, 1.8f, 0.12f, Color.rgb(232, 34, 46), unlit = true)
            }
            BuildingKind.CHURCH -> {
                r.drawMesh(MeshPrimitives.flatQuad, 0f, 0.02f, 0f, 2.4f, 1f, hd * 1.6f, Color.rgb(168, 34, 44))
                r.drawMesh(MeshPrimitives.cube, 0f, 0.75f, -hd + 2.4f, 4.2f, 1.5f, 1.6f, Color.rgb(255, 208, 52), shaderMode = 2f, specular = 0.85f)
                r.drawMesh(MeshPrimitives.cube, -3.6f, 0.5f, -0.4f, 2.6f, 0.9f, 0.8f, Color.rgb(112, 68, 36))
                r.drawMesh(MeshPrimitives.cube, 3.6f, 0.5f, -0.4f, 2.6f, 0.9f, 0.8f, Color.rgb(112, 68, 36))
                r.drawMesh(MeshPrimitives.cube, -3.6f, 0.5f, 2.2f, 2.6f, 0.9f, 0.8f, Color.rgb(112, 68, 36))
                r.drawMesh(MeshPrimitives.cube, 3.6f, 0.5f, 2.2f, 2.6f, 0.9f, 0.8f, Color.rgb(112, 68, 36))
            }
            BuildingKind.MILITARY_HANGAR, BuildingKind.MILITARY_TOWER -> {
                r.drawMesh(MeshPrimitives.cube, -4.4f, 0.75f, -2.5f, 2.2f, 1.5f, 2.2f, Color.rgb(66, 84, 52))
                r.drawMesh(MeshPrimitives.cube, 4.2f, 0.65f, -2.5f, 2.4f, 1.3f, 1.8f, Color.rgb(74, 92, 58))
                r.drawMesh(MeshPrimitives.cube, 0f, 1.4f, -hd + 0.35f, 3.6f, 2.2f, 0.25f, Color.rgb(34, 48, 38))
                r.drawMesh(MeshPrimitives.cube, 0f, 1.5f, -hd + 0.48f, 3.1f, 1.7f, 0.08f, Color.rgb(34, 229, 139), unlit = true)
            }
            BuildingKind.CAFE -> {
                r.drawMesh(MeshPrimitives.cube, 0f, 0.55f, -4.2f, 6.2f, 1.1f, 1.1f, Color.rgb(116, 72, 42))
                for (tx in -1..1 step 2) {
                    r.drawMesh(MeshPrimitives.cylinder, tx * 3.8f, 0.45f, 0.2f, 1.4f, 0.85f, 1.4f, Color.rgb(168, 114, 68))
                }
            }
            BuildingKind.SHAWARMA -> {
                // Warm backsplash accent wall + illuminated Shawarma wall sign
                r.drawMesh(MeshPrimitives.cube, 0f, 1.95f, -hd + 0.08f, hw * 1.85f, 3.6f, 0.12f, Color.rgb(92, 46, 30))
                r.drawMesh(MeshPrimitives.frontFaceQuad, 0f, 3.25f, -hd + 0.16f, 6.2f, 1.55f, 1f, Color.WHITE, textureId = textures.signShawarma, unlit = true)
                // Modern wood-slat service counter with warm glowing orange LED kickstrip
                r.drawMesh(MeshPrimitives.cube, 0f, 0.58f, -2.4f, 8.2f, 1.16f, 1.2f, Color.rgb(104, 58, 28))
                r.drawMesh(MeshPrimitives.cube, 0f, 0.14f, -1.78f, 8.1f, 0.12f, 0.08f, Color.rgb(255, 134, 34), unlit = true)
                r.drawMesh(MeshPrimitives.cube, 0f, 1.20f, -2.4f, 8.38f, 0.12f, 1.36f, Color.rgb(246, 168, 62))
                // Stainless steel exhaust hood overhead
                r.drawMesh(MeshPrimitives.cube, -1.8f, 3.35f, -5.6f, 4.6f, 0.45f, 1.8f, Color.rgb(192, 200, 210), shaderMode = 2f, specular = 0.85f)
                // Dual rotating vertical doner shawarma grill spits behind counter
                for (gi in 0..1) {
                    val gx = -3.0f + gi * 2.2f
                    r.drawMesh(MeshPrimitives.cube, gx, 0.56f, -5.6f, 1.45f, 1.12f, 1.3f, Color.rgb(184, 192, 202), shaderMode = 2f, specular = 0.8f)
                    r.drawMesh(MeshPrimitives.cube, gx, 2.05f, -6.15f, 1.22f, 1.95f, 0.22f, Color.rgb(48, 52, 60))
                    r.drawMesh(MeshPrimitives.cube, gx - 0.34f, 2.05f, -6.0f, 0.12f, 1.6f, 0.10f, Color.rgb(255, 108, 32), unlit = true)
                    r.drawMesh(MeshPrimitives.cube, gx + 0.34f, 2.05f, -6.0f, 0.12f, 1.6f, 0.10f, Color.rgb(255, 108, 32), unlit = true)
                    val meatCol = if (gi == 0) Color.rgb(168, 92, 36) else Color.rgb(188, 128, 64)
                    r.drawMesh(MeshPrimitives.cylinder, gx, 1.95f, -5.45f, 0.72f, 1.55f, 0.72f, meatCol, yaw = sim.worldTime * (84f + gi * 20f))
                    r.drawMesh(MeshPrimitives.cylinder, gx, 2.75f, -5.45f, 0.10f, 0.55f, 0.10f, Color.rgb(212, 218, 226))
                }
                // Cold drinks / ayran fridge on back-right
                r.drawMesh(MeshPrimitives.cube, 3.8f, 1.35f, -6.0f, 1.9f, 2.7f, 1.2f, Color.rgb(232, 240, 248))
                r.drawMesh(MeshPrimitives.cube, 3.8f, 1.45f, -5.36f, 1.5f, 1.9f, 0.08f, Color.rgb(112, 206, 255), unlit = true)
                // Cozy winter dining booths, tables & glowing overhead pendant lamps
                for (tx in -1..1 step 2) {
                    val cx = tx * 4.5f
                    r.drawMesh(MeshPrimitives.cylinder, cx, 0.45f, 1.4f, 1.55f, 0.88f, 1.55f, Color.rgb(148, 96, 52))
                    r.drawMesh(MeshPrimitives.cube, cx, 0.98f, 1.4f, 0.24f, 0.22f, 0.24f, Color.rgb(255, 212, 92), unlit = true)
                    r.drawMesh(MeshPrimitives.cube, cx, 0.36f, 2.6f, 2.1f, 0.72f, 0.75f, Color.rgb(168, 46, 38))
                    r.drawMesh(MeshPrimitives.cube, cx, 0.82f, 2.92f, 2.1f, 0.72f, 0.18f, Color.rgb(148, 36, 30))
                    // Warm hanging pendant lamp
                    r.drawMesh(MeshPrimitives.cylinder, cx, 3.8f, 1.4f, 0.06f, 1.8f, 0.06f, Color.rgb(34, 36, 40))
                    r.drawMesh(MeshPrimitives.cone, cx, 2.9f, 1.4f, 0.88f, 0.38f, 0.88f, Color.rgb(255, 204, 102), unlit = true)
                }
            }
            BuildingKind.TECH_SHOP -> {
                r.drawMesh(MeshPrimitives.cube, 0f, 2.15f, -hd + 0.08f, hw * 1.85f, 3.9f, 0.12f, Color.rgb(16, 36, 74))
                r.drawMesh(MeshPrimitives.frontFaceQuad, 0f, 3.2f, -hd + 0.16f, 6.4f, 1.5f, 1f, Color.WHITE, textureId = textures.signTech, unlit = true)
                // Sleek glass & neon-blue Tech Store counter
                r.drawMesh(MeshPrimitives.cube, 0f, 0.56f, -3.2f, 7.6f, 1.12f, 1.2f, Color.rgb(22, 32, 52))
                r.drawMesh(MeshPrimitives.cube, 0f, 0.14f, -2.56f, 7.5f, 0.12f, 0.08f, Color.rgb(42, 196, 255), unlit = true)
                r.drawMesh(MeshPrimitives.cube, 0f, 1.15f, -3.2f, 7.8f, 0.10f, 1.3f, Color.rgb(184, 224, 255))
                // Left & right gadget showcase tables (smartphones, power banks, fast chargers)
                for (side in -1..1 step 2) {
                    val sx = side * 4.8f
                    r.drawMesh(MeshPrimitives.cube, sx, 0.55f, 0.2f, 1.8f, 1.1f, 5.4f, Color.rgb(28, 42, 68))
                    r.drawMesh(MeshPrimitives.cube, sx, 1.14f, 0.2f, 1.9f, 0.08f, 5.5f, Color.rgb(48, 192, 255), unlit = true)
                    for (slot in -1..1) {
                        r.drawMesh(MeshPrimitives.cube, sx, 1.34f, 0.2f + slot * 1.5f, 0.42f, 0.34f, 0.68f, if (slot == 0) Color.rgb(34, 229, 139) else Color.rgb(255, 206, 48), unlit = true)
                    }
                }
            }
            else -> {
                r.drawMesh(MeshPrimitives.cube, 0f, 0.55f, -3.6f, 6.0f, 1.1f, 1.1f, Color.rgb(138, 96, 58))
                r.drawMesh(MeshPrimitives.cube, -4.2f, 0.85f, -0.5f, 1.6f, 1.7f, 3.2f, Color.rgb(156, 114, 68))
                r.drawMesh(MeshPrimitives.cube, 4.2f, 0.85f, -0.5f, 1.6f, 1.7f, 3.2f, Color.rgb(156, 114, 68))
            }
        }

        val iNpcs = snap.interiorNpcs
        for (i in 0 until iNpcs.size) {
            drawInteriorNpc(iNpcs[i])
        }
    }

    private fun drawInteriorNpc(n: InteriorNpc) {
        val s = n.scale
        val swing = sin(n.walkPhase) * 28f
        val rad = n.yaw * DymerkaRenderer.DEG_TO_RAD
        val sinY = sin(rad)
        val cosY = cos(rad)
        fun loc(
            lx: Float, ly: Float, lz: Float,
            sx: Float, sy: Float, sz: Float,
            col: Int,
            mesh: MeshBuffer = MeshPrimitives.cube,
            pitch: Float = 0f,
            tex: Int = 0,
            unlit: Boolean = false,
        ) {
            r.drawMesh(
                mesh,
                n.x + lx * cosY * s + lz * sinY * s,
                ly * s,
                n.z - lx * sinY * s + lz * cosY * s,
                sx * s, sy * s, sz * s,
                col, yaw = n.yaw, pitch = pitch, textureId = tex, unlit = unlit,
            )
        }
        r.drawMesh(MeshPrimitives.flatQuad, n.x, 0.04f, n.z, 0.9f * s, 1f, 0.9f * s, Color.BLACK, alpha = 0.24f, unlit = true)
        loc(-0.14f, 0.42f, 0f, 0.2f, 0.68f, 0.22f, n.pantsColor, pitch = swing)
        loc(0.14f, 0.42f, 0f, 0.2f, 0.68f, 0.22f, n.pantsColor, pitch = -swing)
        loc(0f, 1.08f, 0f, 0.52f, 0.72f, 0.28f, n.shirtColor)
        loc(-0.36f, 1.08f, 0f, 0.18f, 0.62f, 0.2f, n.shirtColor, pitch = -swing)
        if (n.role == InteriorNpcRole.SON_CALLING_MOM) {
            // Right arm raised holding phone to ear while panicking
            loc(0.36f, 1.32f, 0.16f, 0.18f, 0.56f, 0.2f, n.shirtColor, pitch = -115f)
            loc(0.28f, 1.66f, 0.14f, 0.08f, 0.22f, 0.14f, Color.rgb(34, 178, 255), unlit = true)
        } else {
            loc(0.36f, 1.08f, 0f, 0.18f, 0.62f, 0.2f, n.shirtColor, pitch = swing)
        }
        loc(0f, 1.72f, 0f, 0.44f, 0.46f, 0.42f, n.skinColor)
        loc(0f, 1.94f, 0f, 0.48f, 0.16f, 0.46f, n.hairColor)

        val faceTex = when (n.role) {
            InteriorNpcRole.BABKA -> textures.npcFaceBabka
            InteriorNpcRole.AUNT -> textures.npcFaceFemale
            InteriorNpcRole.SON_CALLING_MOM -> textures.npcFaceSon
            InteriorNpcRole.TEACHER -> textures.npcFaceTeacher
            InteriorNpcRole.ASLBEK -> textures.npcFaceAslbek
            InteriorNpcRole.GUARD, InteriorNpcRole.HOMEOWNER -> textures.npcFaceOfficer
            else -> textures.npcFaceMale
        }
        loc(0f, 1.72f, 0.215f, 0.42f, 0.44f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = faceTex, unlit = true)

        when (n.role) {
            InteriorNpcRole.STUDENT -> {
                loc(0f, 1.12f, -0.22f, 0.38f, 0.46f, 0.20f, Color.rgb(255, 198, 42))
            }
            InteriorNpcRole.ASLBEK -> {
                // Tall white chef hat + red/orange shawarma apron
                loc(0f, 2.12f, 0f, 0.44f, 0.34f, 0.44f, Color.WHITE)
                loc(0f, 0.96f, 0.16f, 0.48f, 0.72f, 0.06f, Color.rgb(218, 72, 24))
            }
            InteriorNpcRole.BABKA -> {
                // Festive babka headscarf + broom
                loc(0f, 1.90f, -0.06f, 0.50f, 0.34f, 0.48f, Color.rgb(198, 52, 74))
                loc(0.42f, 1.10f, 0.26f, 0.07f, 1.45f, 0.07f, Color.rgb(138, 92, 46), pitch = 22f)
            }
            InteriorNpcRole.AUNT -> {
                // Handbag
                loc(-0.42f, 0.72f, 0.08f, 0.14f, 0.32f, 0.30f, Color.rgb(168, 42, 92))
            }
            else -> {}
        }
    }

    fun drawAirThreatsAndInterceptors(snap: GameSimulation.RenderFrameSnapshot) {
        if (sim.currentInterior != null) return

        // Sweeping ППО searchlight cones during Yellow or Red Air Alerts
        if (sim.airAlertLevel != AirAlertLevel.NONE) {
            val px = sim.activeHero.x
            val pz = sim.activeHero.z
            val beamCol = if (sim.airAlertLevel == AirAlertLevel.RED_MISSILE) {
                Color.rgb(255, 195, 120)
            } else {
                Color.rgb(185, 228, 255)
            }
            for (b in 0 until 2) {
                val offAng = b * 2.2f + 0.6f
                val bx = px + cos(offAng) * 68f
                val bz = pz + sin(offAng) * 68f
                val sweepYaw = sin(sim.worldTime * (0.9f + b * 0.4f) + b) * 45f + b * 110f
                val tilt = 22f + cos(sim.worldTime * 1.1f + b) * 10f
                r.drawMesh(
                    MeshPrimitives.cone,
                    bx, 24f, bz,
                    7.5f, 48f, 7.5f,
                    beamCol,
                    yaw = sweepYaw,
                    pitch = tilt,
                    alpha = 0.14f,
                    unlit = true,
                )
            }
        }

        val threats = snap.airThreats
        for (i in 0 until threats.size) {
            val t = threats[i]
            val rad = t.yaw * DymerkaRenderer.DEG_TO_RAD
            val sinY = sin(rad)
            val cosY = cos(rad)
            if (t.kind == AirThreatKind.SHAHED) {
                // Dark delta-wing Shahed UAV with buzzing rear prop & blinking strobe
                r.drawMesh(MeshPrimitives.cube, t.x, t.y, t.z, 0.55f, 0.36f, 3.2f, Color.rgb(34, 38, 44), yaw = t.yaw, pitch = t.pitch)
                r.drawMesh(MeshPrimitives.cube, t.x - sinY * 0.45f, t.y, t.z - cosY * 0.45f, 3.6f, 0.10f, 1.45f, Color.rgb(44, 48, 56), yaw = t.yaw)
                // Tail fin
                r.drawMesh(MeshPrimitives.cube, t.x - sinY * 1.25f, t.y + 0.32f, t.z - cosY * 1.25f, 0.10f, 0.55f, 0.65f, Color.rgb(30, 34, 40), yaw = t.yaw)
                // Spinning pusher prop & warning orange/red strobe beacon
                val propSpin = (sim.worldTime * 1800f) % 360f
                r.drawMesh(MeshPrimitives.cube, t.x - sinY * 1.70f, t.y, t.z - cosY * 1.70f, 0.95f, 0.12f, 0.08f, Color.rgb(180, 190, 200), yaw = t.yaw, roll = propSpin)
                val pulse = if (((sim.worldTime * 6f).toInt() % 2) == 0) Color.rgb(255, 88, 32) else Color.rgb(255, 210, 48)
                r.drawMesh(MeshPrimitives.cube, t.x - sinY * 1.5f, t.y + 0.12f, t.z - cosY * 1.5f, 0.34f, 0.34f, 0.34f, pulse, unlit = true)
            } else {
                // Cruise / ballistic missile with bright fiery rocket exhaust plume
                r.drawMesh(MeshPrimitives.cube, t.x, t.y, t.z, 0.56f, 0.56f, 5.2f, Color.rgb(225, 232, 240), yaw = t.yaw, pitch = t.pitch)
                r.drawMesh(MeshPrimitives.cone, t.x + sinY * 2.9f, t.y, t.z + cosY * 2.9f, 0.58f, 1.35f, 0.58f, Color.rgb(224, 52, 42), yaw = t.yaw, pitch = 90f + t.pitch)
                r.drawMesh(MeshPrimitives.cube, t.x - sinY * 1.8f, t.y, t.z - cosY * 1.8f, 1.9f, 0.09f, 0.85f, Color.rgb(180, 190, 204), yaw = t.yaw)
                val flicker = 0.85f + sin(sim.worldTime * 42f + t.id) * 0.25f
                r.drawMesh(MeshPrimitives.cone, t.x - sinY * 3.1f, t.y, t.z - cosY * 3.1f, 0.72f * flicker, 2.2f * flicker, 0.72f * flicker, Color.rgb(255, 168, 38), yaw = t.yaw, pitch = -90f + t.pitch, unlit = true)
                r.drawMesh(MeshPrimitives.cube, t.x - sinY * 2.8f, t.y, t.z - cosY * 2.8f, 0.48f, 0.48f, 0.9f, Color.rgb(255, 240, 150), yaw = t.yaw, unlit = true)
            }
        }

        // Fast climbing ППО surface-to-air interceptor rockets
        val interceptors = snap.interceptors
        for (i in 0 until interceptors.size) {
            val m = interceptors[i]
            val rad = m.yaw * DymerkaRenderer.DEG_TO_RAD
            val sinY = sin(rad)
            val cosY = cos(rad)
            r.drawMesh(MeshPrimitives.cube, m.x, m.y, m.z, 0.34f, 0.34f, 3.0f, Color.rgb(240, 248, 255), yaw = m.yaw, pitch = m.pitch)
            r.drawMesh(
                MeshPrimitives.cube,
                m.x - sinY * 1.6f, m.y - 0.8f, m.z - cosY * 1.6f,
                0.55f, 0.55f, 1.4f,
                Color.rgb(96, 232, 255),
                yaw = m.yaw,
                pitch = m.pitch,
                unlit = true,
            )
            r.drawMesh(
                MeshPrimitives.cube,
                m.x - sinY * 2.1f, m.y - 1.1f, m.z - cosY * 2.1f,
                0.42f, 0.42f, 0.9f,
                Color.rgb(255, 224, 110),
                yaw = m.yaw,
                pitch = m.pitch,
                unlit = true,
            )
        }

        // Massive multi-stage 3D mid-air explosions when Shaheds or missiles are shot down
        val explosions = snap.skyExplosions
        for (i in 0 until explosions.size) {
            val ex = explosions[i]
            val p = (ex.age / ex.duration).coerceIn(0f, 1f)
            // Expanding shockwave blast ring
            val ringExpand = (p * 1.45f).coerceIn(0.05f, 1.35f)
            val ringR = ex.maxRadius * ringExpand
            val ringAlpha = ((1f - p) * (1f - p) * 0.78f).coerceIn(0f, 0.78f)
            if (ringAlpha > 0.03f) {
                val ringCol = if (p < 0.25f) Color.rgb(255, 248, 200) else Color.rgb(255, 168, 62)
                r.drawMesh(
                    MeshPrimitives.openCylinder,
                    ex.x, ex.y, ex.z,
                    ringR * 2f, 1.2f + (1f - p) * 1.8f, ringR * 2f,
                    ringCol,
                    alpha = ringAlpha,
                    unlit = true,
                )
            }
            // Blinding white-yellow plasma core flash in early stage
            if (p < 0.36f) {
                val flashP = (p / 0.36f).coerceIn(0f, 1f)
                val coreSize = ex.maxRadius * (0.45f + sin(flashP * 3.14159f) * 0.65f)
                r.drawMesh(
                    MeshPrimitives.sphereLow,
                    ex.x, ex.y, ex.z,
                    coreSize, coreSize, coreSize,
                    Color.rgb(255, 250, 210),
                    alpha = (1f - flashP * 0.65f),
                    unlit = true,
                )
            }
            // Multi-lobe orange-crimson fireball
            if (p < 0.78f) {
                val fireP = (p / 0.78f).coerceIn(0f, 1f)
                val fAlpha = ((1f - fireP) * 0.90f).coerceIn(0f, 0.90f)
                val mainR = ex.maxRadius * (0.42f + fireP * 0.68f)
                r.drawMesh(
                    MeshPrimitives.sphereLow,
                    ex.x, ex.y + fireP * 2.5f, ex.z,
                    mainR, mainR * 0.92f, mainR,
                    Color.rgb(255, 134, 34),
                    alpha = fAlpha,
                    unlit = true,
                )
                r.drawMesh(
                    MeshPrimitives.sphereLow,
                    ex.x + mainR * 0.28f, ex.y - mainR * 0.14f, ex.z - mainR * 0.22f,
                    mainR * 0.72f, mainR * 0.72f, mainR * 0.72f,
                    Color.rgb(245, 58, 24),
                    alpha = fAlpha * 0.85f,
                    unlit = true,
                )
                r.drawMesh(
                    MeshPrimitives.sphereLow,
                    ex.x - mainR * 0.26f, ex.y + mainR * 0.20f, ex.z + mainR * 0.24f,
                    mainR * 0.68f, mainR * 0.68f, mainR * 0.68f,
                    Color.rgb(255, 198, 52),
                    alpha = fAlpha * 0.85f,
                    unlit = true,
                )
            }
            // Billowing dark smoke cloud rising after detonation
            if (p > 0.14f) {
                val smP = ((p - 0.14f) / 0.86f).coerceIn(0f, 1f)
                val smAlpha = ((1f - smP) * 0.68f).coerceIn(0f, 0.68f)
                val smR = ex.maxRadius * (0.55f + smP * 0.85f)
                r.drawMesh(
                    MeshPrimitives.sphereLow,
                    ex.x, ex.y + 3.0f + smP * 9.5f, ex.z,
                    smR, smR * 0.78f, smR,
                    Color.rgb(68, 72, 82),
                    alpha = smAlpha,
                )
                r.drawMesh(
                    MeshPrimitives.sphereLow,
                    ex.x - smR * 0.25f, ex.y + 1.8f + smP * 7.2f, ex.z + smR * 0.22f,
                    smR * 0.78f, smR * 0.66f, smR * 0.78f,
                    Color.rgb(52, 56, 64),
                    alpha = smAlpha * 0.9f,
                )
            }
        }
    }

    /**
     * 3D Air-Defense Battery («ЗРК Щит Димерки») guarding Velyka Dymerka with spinning radar dish
     * and angled interceptor launch tubes.
     */
    fun drawPpoBatteries() {
        val alert = sim.airAlertLevel
        val batteries = DymerkaWorldData.ppoBatteries
        for (idx in 0 until batteries.size) {
            val (bx, bz) = batteries[idx]
            if (!r.isVisible(bx, bz, 220f, 16f)) continue

            // Concrete tactical pad
            r.drawMesh(MeshPrimitives.cube, bx, 0.09f, bz, 11f, 0.18f, 11f, Color.rgb(122, 128, 136))
            // Armored tactical launcher chassis
            r.drawMesh(MeshPrimitives.cube, bx, 1.3f, bz, 3.4f, 1.4f, 7.4f, Color.rgb(68, 82, 56))
            r.drawMesh(MeshPrimitives.cube, bx, 2.25f, bz + 2.3f, 3.1f, 1.35f, 2.2f, Color.rgb(58, 72, 48))
            r.drawMesh(MeshPrimitives.cube, bx, 2.45f, bz + 3.42f, 2.4f, 0.72f, 0.12f, Color.rgb(32, 68, 92), unlit = true)
            // Wheels
            for (wz in listOf(-2.5f, 0f, 2.4f)) {
                for (wx in listOf(-1.68f, 1.68f)) {
                    r.drawMesh(MeshPrimitives.cylinder, bx + wx, 0.62f, bz + wz, 1.1f, 0.45f, 1.1f, Color.rgb(28, 30, 34), roll = 90f)
                }
            }
            // Angled 4-tube SAM missile rack
            for (tx in listOf(-0.85f, -0.28f, 0.28f, 0.85f)) {
                r.drawMesh(MeshPrimitives.cylinder, bx + tx, 3.15f, bz - 1.1f, 0.42f, 4.4f, 0.42f, Color.rgb(86, 102, 72), pitch = -42f)
                r.drawMesh(MeshPrimitives.cylinder, bx + tx, 4.55f, bz + 0.35f, 0.36f, 0.22f, 0.36f, Color.rgb(218, 224, 230), pitch = -42f)
            }
            // Rotating air-defense radar dish + glowing status beacon
            val radarYaw = sim.worldTime * 88f + idx * 90f
            r.drawMesh(MeshPrimitives.cylinder, bx, 3.1f, bz + 0.8f, 0.45f, 1.4f, 0.45f, Color.rgb(54, 62, 48))
            r.drawMesh(MeshPrimitives.cube, bx, 3.95f, bz + 0.8f, 2.8f, 1.15f, 0.32f, Color.rgb(198, 208, 214), yaw = radarYaw, pitch = -18f)
            val beaconColor = when (alert) {
                AirAlertLevel.RED_MISSILE -> Color.rgb(255, 62, 62)
                AirAlertLevel.YELLOW_SHAHED -> Color.rgb(255, 204, 38)
                AirAlertLevel.NONE -> Color.rgb(34, 229, 139)
            }
            r.drawMesh(MeshPrimitives.sphereLow, bx, 4.75f, bz + 0.8f, 0.42f, 0.42f, 0.42f, beaconColor, unlit = true)
        }
    }

    fun drawWinterGiftsAndFireworks(snap: GameSimulation.RenderFrameSnapshot) {
        val gifts = snap.winterGifts
        val spin = sim.worldTime * 72f
        for (i in 0 until gifts.size) {
            val g = gifts[i]
            if (!r.isVisible(g.x, g.z, 200f, 3f)) continue
            val floorY = DymerkaWorldData.platformHeightAt(g.x, g.z)
            val bob = sin(sim.worldTime * 3.6f + g.id * 0.9f) * 0.16f
            val cy = floorY + 0.70f + bob
            val yRot = spin + g.id * 35f

            r.drawMesh(MeshPrimitives.openCylinder, g.x, floorY + 0.08f, g.z, 1.85f, 0.20f, 1.85f, Color.rgb(52, 232, 162), alpha = 0.54f, unlit = true)
            r.drawMesh(MeshPrimitives.cube, g.x, cy, g.z, 0.92f, 0.82f, 0.92f, g.boxColor, yaw = yRot, shaderMode = 2f, specular = 0.45f)
            r.drawMesh(MeshPrimitives.cube, g.x, cy + 0.36f, g.z, 1.00f, 0.16f, 1.00f, g.boxColor, yaw = yRot)
            r.drawMesh(MeshPrimitives.cube, g.x, cy + 0.02f, g.z, 0.20f, 0.92f, 1.04f, g.ribbonColor, yaw = yRot, unlit = true)
            r.drawMesh(MeshPrimitives.cube, g.x, cy + 0.02f, g.z, 1.04f, 0.92f, 0.20f, g.ribbonColor, yaw = yRot, unlit = true)
            r.drawMesh(MeshPrimitives.sphereLow, g.x, cy + 0.54f, g.z, 0.34f, 0.24f, 0.34f, g.ribbonColor, yaw = yRot, unlit = true)
        }

        val rockets = snap.fireworkRockets
        for (i in 0 until rockets.size) {
            val fw = rockets[i]
            if (!r.isVisible(fw.x, fw.z, 310f, 6f)) continue
            r.drawMesh(MeshPrimitives.cylinder, fw.x, fw.y, fw.z, 0.22f, 0.90f, 0.22f, fw.color, unlit = true)
            r.drawMesh(MeshPrimitives.cone, fw.x, fw.y + 0.55f, fw.z, 0.26f, 0.40f, 0.26f, Color.rgb(255, 240, 148), unlit = true)
            r.drawMesh(MeshPrimitives.sphereLow, fw.x, fw.y - 0.55f, fw.z, 0.36f, 0.36f, 0.36f, Color.rgb(255, 198, 72), alpha = 0.85f, unlit = true)
        }
    }

    /**
     * Golden Parachute Airdrop: tall sky beacon beam, glowing gold/cyan supply crate,
     * and open parachute canopy + rigging while descending.
     */
    fun drawGoldenAirdrop(snap: GameSimulation.RenderFrameSnapshot) {
        val drop = snap.goldenAirdrop ?: return
        val floorY = DymerkaWorldData.platformHeightAt(drop.x, drop.z)
        val t = sim.worldTime
        val pulse = 0.72f + sin(t * 5.2f) * 0.28f
        val spin = if (drop.landed) t * 46f else t * 22f

        // Tall vertical golden sky beacon visible across the city
        r.drawMesh(
            MeshPrimitives.openCylinder,
            drop.x, floorY + 26f, drop.z,
            1.55f + (1f - pulse) * 0.65f, 52f, 1.55f + (1f - pulse) * 0.65f,
            Color.rgb(255, 208, 42),
            alpha = 0.16f + pulse * 0.10f,
            unlit = true,
        )
        r.drawMesh(
            MeshPrimitives.openCylinder,
            drop.x, floorY + 0.12f, drop.z,
            3.4f + sin(t * 4f) * 0.45f, 0.24f, 3.4f + sin(t * 4f) * 0.45f,
            Color.rgb(255, 208, 42),
            alpha = 0.45f,
            unlit = true,
        )

        val cy = drop.y
        // Crate body (rich gold + dark tactical bands)
        r.drawMesh(MeshPrimitives.cube, drop.x, cy, drop.z, 1.75f, 1.45f, 1.75f, Color.rgb(246, 192, 34), yaw = spin, shaderMode = 2f, specular = 0.75f)
        r.drawMesh(MeshPrimitives.cube, drop.x, cy, drop.z, 1.84f, 0.24f, 1.84f, Color.rgb(28, 36, 52), yaw = spin)
        r.drawMesh(MeshPrimitives.cube, drop.x, cy + 0.10f, drop.z, 0.36f, 1.52f, 1.86f, Color.rgb(46, 213, 115), yaw = spin, unlit = true)
        r.drawMesh(MeshPrimitives.cube, drop.x, cy + 0.10f, drop.z, 1.86f, 1.52f, 0.36f, Color.rgb(46, 213, 115), yaw = spin, unlit = true)
        r.drawMesh(MeshPrimitives.sphereLow, drop.x, cy + 0.96f, drop.z, 0.44f, 0.44f, 0.44f, Color.rgb(255, 240, 128), unlit = true)

        if (!drop.landed) {
            val chuteY = cy + 4.9f
            // Parachute canopy (blue & gold Ukrainian-themed dome)
            r.drawMesh(MeshPrimitives.sphereLow, drop.x, chuteY, drop.z, 5.4f, 2.2f, 5.4f, Color.rgb(41, 168, 255), yaw = spin)
            r.drawMesh(MeshPrimitives.sphereLow, drop.x, chuteY + 0.65f, drop.z, 4.1f, 1.45f, 4.1f, Color.rgb(255, 214, 48), yaw = spin)
            // Four suspension cords
            for (sx in -1..1 step 2) {
                for (sz in -1..1 step 2) {
                    val cordX = drop.x + sx * 1.15f
                    val cordZ = drop.z + sz * 1.15f
                    r.drawMesh(
                        MeshPrimitives.cylinder,
                        cordX, cy + 2.45f, cordZ,
                        0.06f, 4.1f, 0.06f,
                        Color.rgb(232, 238, 244),
                        pitch = sz * 22f,
                        roll = -sx * 22f,
                        unlit = true,
                    )
                }
            }
        }
    }
}
