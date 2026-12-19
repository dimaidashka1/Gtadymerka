package com.example.gl

import android.graphics.Color
import com.example.game.Building
import com.example.game.BuildingKind
import com.example.game.CameraMode
import com.example.game.DymerkaWorldData
import com.example.game.GamePhase
import com.example.game.GameSimulation
import com.example.game.InteriorNpc
import com.example.game.InteriorNpcRole
import com.example.game.TimeOfDay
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
    fun drawCats() {
        val indoors = sim.currentInterior != null
        for (cat in sim.snapshotCats()) {
            if (!indoors && !r.isVisible(cat.x, cat.z, 130f, 6f)) continue
            val rad = Math.toRadians(cat.yaw.toDouble()).toFloat()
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
            // Body & chest patch
            cLoc(0f, 0.28f, 0f, 0.24f, 0.22f, 0.56f, cat.furColor)
            cLoc(0f, 0.25f, 0.14f, 0.18f, 0.18f, 0.24f, cat.accentColor)
            // Subtle ginger tabby dorsal stripe for Мажор
            if (cat.ownerHeroId == 0) {
                cLoc(0f, 0.40f, 0f, 0.10f, 0.04f, 0.42f, Color.rgb(192, 82, 18))
            }
            // Gold collar + medallion tag for named hero companion cats (Мажор & Фелікс)
            if (cat.ownerHeroId != null) {
                val collarCol = if (cat.ownerHeroId == 0) Color.rgb(42, 178, 255) else Color.rgb(255, 198, 42)
                cLoc(0f, 0.36f, 0.22f, 0.25f, 0.06f, 0.12f, collarCol)
                cLoc(0f, 0.32f, 0.29f, 0.06f, 0.06f, 0.04f, Color.rgb(255, 214, 52), unlit = true)
            }
            // 4 Paws
            cLoc(-0.08f, 0.12f, 0.18f, 0.08f, 0.22f, 0.08f, cat.accentColor, pitch = step)
            cLoc(0.08f, 0.12f, 0.18f, 0.08f, 0.22f, 0.08f, cat.accentColor, pitch = -step)
            cLoc(-0.08f, 0.12f, -0.18f, 0.08f, 0.22f, 0.08f, cat.furColor, pitch = -step)
            cLoc(0.08f, 0.12f, -0.18f, 0.08f, 0.22f, 0.08f, cat.furColor, pitch = step)
            // Head + nose + bright glowing eyes + pointy ears
            cLoc(0f, 0.44f, 0.28f, 0.24f, 0.22f, 0.22f, cat.furColor)
            val eyeCol = if (cat.ownerHeroId == 1) Color.rgb(255, 218, 64) else Color.rgb(120, 238, 120)
            cLoc(-0.06f, 0.47f, 0.39f, 0.05f, 0.04f, 0.03f, eyeCol, unlit = true)
            cLoc(0.06f, 0.47f, 0.39f, 0.05f, 0.04f, 0.03f, eyeCol, unlit = true)
            cLoc(-0.08f, 0.59f, 0.26f, 0.08f, 0.12f, 0.08f, cat.furColor, MeshPrimitives.cone)
            cLoc(0.08f, 0.59f, 0.26f, 0.08f, 0.12f, 0.08f, cat.furColor, MeshPrimitives.cone)
            // Tail curved up & wagging
            cLoc(0f, 0.44f, -0.34f, 0.06f, 0.34f, 0.06f, cat.furColor, pitch = -38f, yawOff = tailWag)
        }
    }

    fun drawSpecialVehicle(v: VehicleState, isPlayerCockpit: Boolean): Boolean {
        val w = v.type.halfWidth * 2f
        val l = v.type.halfLength * 2f
        val bh = v.type.bodyHeight
        val ch = v.type.cabinHeight

        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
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
                    // Armored periscope dash & cannon barrel visible ahead!
                    vLoc(0f, 1.35f, 2.8f, 0.32f, 0.32f, 4.6f, Color.rgb(66, 80, 50))
                    vLoc(0f, 1.15f, 0.9f, w * 0.72f, 0.28f, 0.5f, Color.rgb(42, 48, 36), mode = 0f)
                    return true
                }
                // Heavy armored tracks
                vLoc(-w * 0.44f, 0.48f, 0f, 0.72f, 0.92f, l * 0.98f, Color.rgb(34, 38, 32), mode = 0f)
                vLoc(w * 0.44f, 0.48f, 0f, 0.72f, 0.92f, l * 0.98f, Color.rgb(34, 38, 32), mode = 0f)
                // Main hull
                vLoc(0f, 0.85f, 0f, w * 0.82f, 0.92f, l * 0.90f, v.color)
                // Turret + long 125mm cannon
                vLoc(0f, 1.65f, -0.15f, w * 0.62f, 0.74f, l * 0.48f, Color.rgb(64, 78, 48))
                vLoc(0f, 1.72f, 2.95f, 0.26f, 0.26f, 4.4f, Color.rgb(52, 64, 40))
                vLoc(0f, 2.1f, -0.3f, 0.75f, 0.25f, 0.75f, Color.rgb(48, 56, 42), MeshPrimitives.cylinder)
                return true
            }

            VehicleType.HELICOPTER -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.3f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = (0.34f - v.y * 0.002f).coerceAtLeast(0.08f), unlit = true)
                val rotorYaw = v.wheelSpin + sim.worldTime * 320f
                if (isPlayerCockpit) {
                    vLoc(0f, 1.0f, 1.15f, w * 0.52f, 0.36f, 0.55f, Color.rgb(30, 36, 42), mode = 0f)
                    // Spinning overhead rotor disk subtly visible above cockpit
                    vLoc(0f, 2.85f, 0.3f, 8.2f, 0.05f, 0.35f, Color.rgb(40, 44, 48), extraYaw = rotorYaw, mode = 0f, alpha = 0.6f)
                    return true
                }
                // Landing skids
                vLoc(-0.95f, 0.14f, 0.1f, 0.14f, 0.14f, 3.6f, Color.rgb(44, 48, 54))
                vLoc(0.95f, 0.14f, 0.1f, 0.14f, 0.14f, 3.6f, Color.rgb(44, 48, 54))
                vLoc(-0.95f, 0.42f, -0.6f, 0.10f, 0.55f, 0.10f, Color.rgb(44, 48, 54))
                vLoc(0.95f, 0.42f, -0.6f, 0.10f, 0.55f, 0.10f, Color.rgb(44, 48, 54))
                vLoc(-0.95f, 0.42f, 0.8f, 0.10f, 0.55f, 0.10f, Color.rgb(44, 48, 54))
                vLoc(0.95f, 0.42f, 0.8f, 0.10f, 0.55f, 0.10f, Color.rgb(44, 48, 54))
                // Cabin + glass nose
                vLoc(0f, 1.35f, 0.3f, 2.15f, 1.55f, 4.4f, v.color)
                vLoc(0f, 1.50f, 1.85f, 1.85f, 1.05f, 1.65f, Color.rgb(34, 62, 92), spec = 0.95f)
                // Tail boom & tail fin
                vLoc(0f, 1.55f, -3.4f, 0.55f, 0.55f, 4.2f, v.color)
                vLoc(0f, 2.15f, -5.2f, 0.24f, 1.35f, 0.85f, v.color)
                // Tail rotor
                vLoc(0.32f, 2.35f, -5.2f, 0.08f, 1.35f, 0.22f, Color.rgb(255, 208, 42), extraPitch = rotorYaw)
                // Main rotor mast + 2 spinning crossing blades
                vLoc(0f, 2.38f, 0.2f, 0.28f, 0.55f, 0.28f, Color.rgb(34, 38, 42), MeshPrimitives.cylinder)
                vLoc(0f, 2.66f, 0.2f, 9.6f, 0.07f, 0.42f, Color.rgb(32, 36, 40), extraYaw = rotorYaw)
                vLoc(0f, 2.68f, 0.2f, 0.42f, 0.07f, 9.6f, Color.rgb(255, 208, 42), extraYaw = rotorYaw)
                return true
            }

            VehicleType.AIRPLANE -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.15f, 1f, l * 1.05f, Color.BLACK, yaw = v.yaw, alpha = (0.32f - v.y * 0.002f).coerceAtLeast(0.08f), unlit = true)
                val propAngle = v.wheelSpin + sim.worldTime * 420f
                if (isPlayerCockpit) {
                    vLoc(0f, 1.35f, 1.1f, 1.6f, 0.34f, 0.5f, Color.rgb(32, 36, 44), mode = 0f)
                    vLoc(0f, 1.45f, 3.6f, 2.2f, 0.14f, 0.08f, Color.rgb(42, 46, 52), roll = propAngle, mode = 0f, alpha = 0.65f)
                    return true
                }
                // Fuselage + canopy + nose
                vLoc(0f, 1.35f, 0f, 1.55f, 1.45f, 7.6f, v.color)
                vLoc(0f, 1.95f, 0.8f, 1.25f, 0.75f, 2.4f, Color.rgb(38, 72, 112), spec = 0.95f)
                // Main wings (wide Ukrainian An-2 / jet silhouette)
                vLoc(0f, 1.42f, 0.6f, 11.4f, 0.18f, 1.95f, v.color)
                vLoc(-3.6f, 1.48f, 0.6f, 1.6f, 0.22f, 1.98f, Color.rgb(0, 91, 187), unlit = true)
                vLoc(3.6f, 1.48f, 0.6f, 1.6f, 0.22f, 1.98f, Color.rgb(255, 213, 0), unlit = true)
                // Tail stabilizers
                vLoc(0f, 1.45f, -3.5f, 4.2f, 0.14f, 1.1f, v.color)
                vLoc(0f, 2.35f, -3.5f, 0.22f, 1.85f, 1.25f, v.color)
                // Landing gear wheels
                vLoc(-1.05f, 0.42f, 1.3f, 0.24f, 0.72f, 0.72f, Color.rgb(28, 30, 34), MeshPrimitives.cylinder, roll = 90f)
                vLoc(1.05f, 0.42f, 1.3f, 0.24f, 0.72f, 0.72f, Color.rgb(28, 30, 34), MeshPrimitives.cylinder, roll = 90f)
                // Nose propeller
                vLoc(0f, 1.35f, 3.95f, 0.35f, 0.35f, 0.45f, Color.rgb(42, 46, 52), MeshPrimitives.cone, extraPitch = 90f)
                vLoc(0f, 1.35f, 4.18f, 2.4f, 0.18f, 0.10f, Color.rgb(255, 208, 42), roll = propAngle)
                return true
            }

            VehicleType.FIRE_TRUCK -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.15f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = 0.32f, unlit = true)
                vLoc(0f, 0.42f + bh * 0.5f, 0f, w, bh, l, Color.rgb(218, 34, 38))
                if (isPlayerCockpit) {
                    vLoc(0f, 0.42f + bh + 0.06f, 0.85f, w * 0.88f, 0.22f, 0.48f, Color.rgb(30, 34, 42), mode = 0f)
                    vLoc(0f, 0.42f + bh + 0.22f, 0.65f, 0.54f, 0.54f, 0.08f, Color.rgb(20, 22, 26), mesh = MeshPrimitives.openCylinder, roll = -v.steerAngle * 2.2f, mode = 0f)
                    return true
                }
                vLoc(0f, 0.42f + bh + ch * 0.45f, 0.6f, w * 0.94f, ch, l * 0.42f, Color.rgb(218, 34, 38))
                vLoc(0f, 0.95f, 0f, w + 0.06f, 0.24f, l * 0.96f, Color.WHITE)
                // Silver ladder on top
                vLoc(0f, 0.42f + bh + 0.35f, -1.1f, 0.92f, 0.26f, l * 0.62f, Color.rgb(210, 218, 228), spec = 0.85f)
                val flash = sin(v.sirenPhase) > 0f
                vLoc(-0.55f, 0.42f + bh + ch + 0.14f, 1.4f, 0.45f, 0.22f, 0.35f, if (flash) Color.rgb(42, 138, 255) else Color.rgb(18, 42, 84), unlit = flash, mode = 0f)
                vLoc(0.55f, 0.42f + bh + ch + 0.14f, 1.4f, 0.45f, 0.22f, 0.35f, if (!flash) Color.rgb(255, 42, 52) else Color.rgb(72, 16, 20), unlit = !flash, mode = 0f)
                val wzOff = v.type.halfLength * 0.65f
                for ((lx, lz) in listOf(-v.type.halfWidth to wzOff, v.type.halfWidth to wzOff, -v.type.halfWidth to -wzOff, v.type.halfWidth to -wzOff)) {
                    vLoc(lx, 0.42f, lz, 0.38f, 0.84f, 0.84f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)
                }
                return true
            }

            VehicleType.AMBULANCE -> {
                r.drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.15f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = 0.32f, unlit = true)
                vLoc(0f, 0.42f + bh * 0.5f, 0f, w, bh, l, Color.rgb(248, 250, 254))
                if (isPlayerCockpit) {
                    vLoc(0f, 0.42f + bh + 0.06f, 0.85f, w * 0.88f, 0.22f, 0.48f, Color.rgb(30, 34, 42), mode = 0f)
                    vLoc(0f, 0.42f + bh + 0.22f, 0.65f, 0.54f, 0.54f, 0.08f, Color.rgb(20, 22, 26), mesh = MeshPrimitives.openCylinder, roll = -v.steerAngle * 2.2f, mode = 0f)
                    return true
                }
                vLoc(0f, 0.42f + bh + ch * 0.45f, -0.35f, w * 0.94f, ch, l * 0.72f, Color.rgb(248, 250, 254))
                vLoc(0f, 0.95f, 0f, w + 0.05f, 0.22f, l * 0.95f, Color.rgb(228, 38, 48))
                // Red cross on roof
                vLoc(0f, 0.42f + bh + ch + 0.05f, -0.4f, 0.9f, 0.06f, 0.3f, Color.rgb(228, 38, 48), unlit = true)
                vLoc(0f, 0.42f + bh + ch + 0.06f, -0.4f, 0.3f, 0.06f, 0.9f, Color.rgb(228, 38, 48), unlit = true)
                val flash = sin(v.sirenPhase) > 0f
                vLoc(0f, 0.42f + bh + ch + 0.14f, 1.3f, 0.95f, 0.20f, 0.34f, if (flash) Color.rgb(42, 148, 255) else Color.rgb(20, 52, 92), unlit = flash, mode = 0f)
                val wzOff = v.type.halfLength * 0.65f
                for ((lx, lz) in listOf(-v.type.halfWidth to wzOff, v.type.halfWidth to wzOff, -v.type.halfWidth to -wzOff, v.type.halfWidth to -wzOff)) {
                    vLoc(lx, 0.40f, lz, 0.34f, 0.78f, 0.78f, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f)
                }
                return true
            }

            else -> return false
        }
    }

    fun drawFirstPersonHandheld() {
        val h = sim.activeHero
        if (sim.cameraMode != CameraMode.FIRST_PERSON || sim.phase != GamePhase.PLAYING || h.inVehicleId != null) return

        val yawRad = Math.toRadians(sim.lookYaw.toDouble()).toFloat()
        val pitchRad = Math.toRadians(sim.lookPitch.toDouble()).toFloat()
        val cosP = cos(pitchRad)
        val fx = sin(yawRad) * cosP
        val fy = sin(pitchRad)
        val fz = cos(yawRad) * cosP
        val rx = -cos(yawRad)
        val rz = sin(yawRad)

        // 1) Handheld Smartphone held in front of eye when Phone is toggled on!
        if (sim.showPhone) {
            val px = sim.camX + fx * 0.56f + rx * 0.18f
            val py = sim.camY - 0.14f + fy * 0.45f
            val pz = sim.camZ + fz * 0.56f + rz * 0.18f
            r.drawMesh(MeshPrimitives.cube, px, py, pz, 0.16f, 0.28f, 0.03f, Color.rgb(22, 26, 34), yaw = sim.lookYaw, pitch = -sim.lookPitch + 8f)
            r.drawMesh(MeshPrimitives.cube, px - fx * 0.018f, py, pz - fz * 0.018f, 0.14f, 0.24f, 0.01f, Color.rgb(38, 138, 245), yaw = sim.lookYaw, pitch = -sim.lookPitch + 8f, unlit = true)
            return
        }

        // 2) Equipped Firearm (Pistol / Shotgun / Rifle)
        val weapon = sim.activeWeapon
        if (weapon != WeaponType.FIST) {
            val recoil = (h.punchTimer / 0.16f).coerceIn(0f, 1f) * 0.09f
            val gx = sim.camX + fx * (0.64f - recoil) + rx * 0.26f
            val gy = sim.camY - 0.22f + fy * (0.55f - recoil) + recoil * 0.15f
            val gz = sim.camZ + fz * (0.64f - recoil) + rz * 0.26f
            val barrelLen = when (weapon) {
                WeaponType.PISTOL -> 0.34f
                WeaponType.SHOTGUN -> 0.72f
                WeaponType.RIFLE -> 0.68f
                WeaponType.FIST -> 0.3f
            }
            val bodyCol = when (weapon) {
                WeaponType.PISTOL -> Color.rgb(44, 48, 56)
                WeaponType.SHOTGUN -> Color.rgb(122, 76, 44)
                WeaponType.RIFLE -> Color.rgb(52, 56, 44)
                WeaponType.FIST -> Color.DKGRAY
            }
            r.drawMesh(MeshPrimitives.cube, gx, gy, gz, 0.08f, 0.11f, barrelLen, bodyCol, yaw = sim.lookYaw, pitch = -sim.lookPitch, shaderMode = 2f, specular = 0.75f)
            if (weapon == WeaponType.RIFLE) {
                // Curved AK magazine + wood stock accent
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

        // 3) Bare fist punch animation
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

    fun drawInteriorScene(b: Building) {
        val hw = sim.interiorRoomHalfW
        val hd = sim.interiorRoomHalfD
        val roomH = 4.6f

        val (floorCol, wallCol) = when (b.kind) {
            BuildingKind.SCHOOL -> Color.rgb(212, 196, 164) to Color.rgb(242, 232, 206)
            BuildingKind.SENSEI -> Color.rgb(42, 46, 54) to Color.rgb(228, 228, 234)
            BuildingKind.WEAPON_SHOP -> Color.rgb(74, 78, 84) to Color.rgb(112, 102, 92)
            BuildingKind.KOPIEYKA -> Color.rgb(232, 234, 238) to Color.rgb(250, 240, 238)
            BuildingKind.AVRORA -> Color.rgb(248, 242, 214) to Color.rgb(252, 246, 222)
            BuildingKind.HOME, BuildingKind.HOUSE -> Color.rgb(184, 138, 92) to Color.rgb(244, 236, 220)
            BuildingKind.HOSPITAL, BuildingKind.PHARMACY -> Color.rgb(234, 244, 242) to Color.rgb(246, 250, 250)
            else -> Color.rgb(198, 202, 210) to Color.rgb(232, 236, 242)
        }

        // Floor, ceiling, and 4 walls
        r.drawMesh(MeshPrimitives.flatQuad, 0f, 0f, 0f, hw * 2f, 1f, hd * 2f, floorCol, specular = 0.25f)
        r.drawMesh(MeshPrimitives.cube, 0f, roomH + 0.15f, 0f, hw * 2f, 0.3f, hd * 2f, Color.rgb(226, 230, 238))
        r.drawMesh(MeshPrimitives.cube, 0f, roomH * 0.5f, -hd - 0.15f, hw * 2f + 0.6f, roomH, 0.3f, wallCol)
        r.drawMesh(MeshPrimitives.cube, 0f, roomH * 0.5f, hd + 0.15f, hw * 2f + 0.6f, roomH, 0.3f, wallCol)
        r.drawMesh(MeshPrimitives.cube, -hw - 0.15f, roomH * 0.5f, 0f, 0.3f, roomH, hd * 2f + 0.6f, wallCol)
        r.drawMesh(MeshPrimitives.cube, hw + 0.15f, roomH * 0.5f, 0f, 0.3f, roomH, hd * 2f + 0.6f, wallCol)

        // Bright ceiling light panels
        for (lx in listOf(-hw * 0.45f, hw * 0.45f)) {
            for (lz in listOf(-hd * 0.45f, hd * 0.45f)) {
                r.drawMesh(MeshPrimitives.cube, lx, roomH - 0.05f, lz, 2.8f, 0.1f, 1.4f, Color.rgb(255, 250, 232), unlit = true)
            }
        }

        // Exit Door & Glowing Green Exit Pad at +Z wall
        r.drawMesh(MeshPrimitives.cube, 0f, 1.45f, hd - 0.04f, 2.4f, 2.9f, 0.18f, Color.rgb(74, 48, 32))
        r.drawMesh(MeshPrimitives.cube, 0f, 3.1f, hd - 0.06f, 2.4f, 0.45f, 0.16f, Color.rgb(34, 212, 118), unlit = true)
        r.drawMesh(MeshPrimitives.openCylinder, 0f, 0.08f, hd - 1.35f, 2.6f, 0.16f, 2.6f, Color.rgb(34, 229, 139), alpha = 0.55f, unlit = true)

        // Room-specific furniture & props
        when (b.kind) {
            BuildingKind.SCHOOL -> {
                // Green chalkboard at the front + wooden school desks!
                r.drawMesh(MeshPrimitives.cube, 0f, 2.1f, -hd + 0.12f, 8.4f, 2.2f, 0.15f, Color.rgb(26, 92, 54))
                r.drawMesh(MeshPrimitives.cube, 0f, 0.85f, -hd + 2.2f, 3.2f, 0.8f, 1.1f, Color.rgb(156, 102, 54))
                for (dx in listOf(-8f, -3.5f, 3.5f, 8f)) {
                    for (dz in listOf(-4.5f, 1.5f)) {
                        r.drawMesh(MeshPrimitives.cube, dx, 0.72f, dz, 1.6f, 0.72f, 0.9f, Color.rgb(186, 134, 76))
                    }
                }
            }
            BuildingKind.WEAPON_SHOP -> {
                // Firing counter barrier + red range lanes + weapon rack
                r.drawMesh(MeshPrimitives.cube, 1.5f, 0.65f, -1.8f, hw * 1.4f, 1.3f, 0.65f, Color.rgb(92, 54, 34))
                r.drawMesh(MeshPrimitives.cube, -6.5f, 0.6f, 3.5f, 2.4f, 1.2f, 4.5f, Color.rgb(68, 48, 34))
                r.drawMesh(MeshPrimitives.cube, -hw + 0.25f, 2.1f, 3.5f, 0.25f, 2.4f, 5.2f, Color.rgb(42, 46, 52))
                for (lx in listOf(-6.5f, -2.5f, 1.5f, 5.5f)) {
                    r.drawMesh(MeshPrimitives.cube, lx, 0.04f, -8.2f, 0.14f, 0.04f, 11.5f, Color.rgb(232, 62, 52), unlit = true)
                }
                // Live moving targets!
                for (rt in sim.snapshotRangeTargets()) {
                    val col = if (rt.hitTimer > 0f) Color.rgb(34, 229, 139) else Color.rgb(238, 52, 52)
                    r.drawMesh(MeshPrimitives.cube, rt.x, rt.y * 0.5f, rt.z, 0.14f, rt.y, 0.14f, Color.rgb(62, 66, 72))
                    r.drawMesh(MeshPrimitives.cylinder, rt.x, rt.y, rt.z, 1.25f, 0.16f, 1.25f, Color.WHITE, pitch = 90f)
                    r.drawMesh(MeshPrimitives.cylinder, rt.x, rt.y, rt.z + 0.09f, 0.68f, 0.12f, 0.68f, col, pitch = 90f, unlit = rt.hitTimer > 0f)
                }
            }
            BuildingKind.SENSEI -> {
                // Clothing racks + neon wall sign + counter
                r.drawMesh(MeshPrimitives.frontFaceQuad, 0f, 3.1f, -hd + 0.12f, 5.4f, 1.35f, 1f, Color.WHITE, textureId = textures.signSensei, unlit = true)
                r.drawMesh(MeshPrimitives.cube, 0f, 0.55f, -3.5f, 5.5f, 1.1f, 1.0f, Color.rgb(26, 28, 36))
                for ((rx, rc) in listOf(-5.5f to Color.rgb(228, 62, 82), 5.5f to Color.rgb(52, 148, 228), -5.5f to Color.rgb(245, 198, 42))) {
                    r.drawMesh(MeshPrimitives.cube, rx, 1.1f, 0.8f, 0.2f, 2.2f, 3.4f, Color.rgb(210, 214, 222))
                    r.drawMesh(MeshPrimitives.cube, rx, 1.35f, 0.8f, 0.65f, 1.1f, 2.6f, rc)
                }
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
                for (ax in listOf(-5.6f, 5.6f)) {
                    r.drawMesh(MeshPrimitives.cube, ax, 1.05f, 0.4f, 1.1f, 2.1f, 6.2f, Color.rgb(236, 238, 244))
                    r.drawMesh(MeshPrimitives.cube, ax, 1.55f, 0.4f, 1.18f, 0.35f, 6.0f, shelfCol)
                }
            }
            BuildingKind.HOME, BuildingKind.HOUSE -> {
                // Living room rug, sofa, coffee table, TV
                r.drawMesh(MeshPrimitives.flatQuad, 0f, 0.02f, -0.5f, 5.2f, 1f, 4.0f, if (b.kind == BuildingKind.HOME) Color.rgb(42, 134, 186) else Color.rgb(168, 72, 62))
                r.drawMesh(MeshPrimitives.cube, -3.2f, 0.45f, -1.2f, 1.2f, 0.9f, 3.2f, Color.rgb(122, 86, 62))
                r.drawMesh(MeshPrimitives.cube, 0f, 0.35f, -1.2f, 1.6f, 0.55f, 1.2f, Color.rgb(142, 94, 52))
                r.drawMesh(MeshPrimitives.cube, 3.6f, 1.1f, -1.2f, 0.2f, 1.1f, 2.0f, Color.rgb(22, 26, 32))
            }
            else -> {
                r.drawMesh(MeshPrimitives.cube, 0f, 0.55f, -3.6f, 6.0f, 1.1f, 1.1f, Color.rgb(138, 96, 58))
            }
        }

        // Interior NPCs (Students, Teachers, Homeowners, Clerks)
        for (npc in sim.snapshotInteriorNpcs()) {
            drawInteriorNpc(npc)
        }
    }

    private fun drawInteriorNpc(n: InteriorNpc) {
        val s = n.scale
        val swing = sin(n.walkPhase) * 28f
        val rad = Math.toRadians(n.yaw.toDouble()).toFloat()
        val sinY = sin(rad)
        val cosY = cos(rad)
        fun loc(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, pitch: Float = 0f) {
            r.drawMesh(
                MeshPrimitives.cube,
                n.x + lx * cosY * s + lz * sinY * s,
                ly * s,
                n.z - lx * sinY * s + lz * cosY * s,
                sx * s, sy * s, sz * s,
                col, yaw = n.yaw, pitch = pitch,
            )
        }
        r.drawMesh(MeshPrimitives.flatQuad, n.x, 0.04f, n.z, 0.9f * s, 1f, 0.9f * s, Color.BLACK, alpha = 0.24f, unlit = true)
        loc(-0.14f, 0.42f, 0f, 0.2f, 0.68f, 0.22f, n.pantsColor, pitch = swing)
        loc(0.14f, 0.42f, 0f, 0.2f, 0.68f, 0.22f, n.pantsColor, pitch = -swing)
        loc(0f, 1.08f, 0f, 0.52f, 0.72f, 0.28f, n.shirtColor)
        loc(-0.36f, 1.08f, 0f, 0.18f, 0.62f, 0.2f, n.shirtColor, pitch = -swing)
        loc(0.36f, 1.08f, 0f, 0.18f, 0.62f, 0.2f, n.shirtColor, pitch = swing)
        loc(0f, 1.72f, 0f, 0.44f, 0.46f, 0.42f, n.skinColor)
        loc(0f, 1.94f, 0f, 0.48f, 0.16f, 0.46f, n.hairColor)
        if (n.role == InteriorNpcRole.STUDENT) {
            // Colorful school backpack!
            loc(0f, 1.12f, -0.22f, 0.38f, 0.46f, 0.20f, Color.rgb(255, 198, 42))
        }
    }
}
