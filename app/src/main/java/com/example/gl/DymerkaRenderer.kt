package com.example.gl

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.game.Building
import com.example.game.BuildingKind
import com.example.game.CameraMode
import com.example.game.DymerkaWorldData
import com.example.game.GameHudState
import com.example.game.GamePhase
import com.example.game.GameSimulation
import com.example.game.HeroState
import com.example.game.NpcPedestrian
import com.example.game.PickupKind
import com.example.game.PoliceOfficer
import com.example.game.PropKind
import com.example.game.TimeOfDay
import com.example.game.VehicleState
import com.example.game.VehicleType
import com.example.game.WorldProp
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class DymerkaRenderer(
    private val context: Context,
    private val sim: GameSimulation,
    private val onHudUpdate: (GameHudState) -> Unit,
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    private val textures = TextureFactory(context)
    private val extraRenderer = DymerkaExtraRenderer(this, sim, textures)

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNanos = 0L
    private var hudTimer = 0f

    // Fast camera frustum cull cache per frame
    private var camFwdX = 0f
    private var camFwdZ = -1f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            shader.init()
            MeshPrimitives.init()
            textures.init()
            lastFrameNanos = System.nanoTime()
        } catch (t: Throwable) {
            Log.e("DymerkaRenderer", "onSurfaceCreated failed", t)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        try {
            val safeW = width.coerceAtLeast(1)
            val safeH = height.coerceAtLeast(1)
            GLES20.glViewport(0, 0, safeW, safeH)
            val aspect = safeW.toFloat() / safeH.toFloat()
            Matrix.perspectiveM(projMatrix, 0, 62f, aspect, 0.55f, 440f)
        } catch (t: Throwable) {
            Log.e("DymerkaRenderer", "onSurfaceChanged failed", t)
        }
    }

    internal fun isVisible(x: Float, z: Float, maxDist: Float, pad: Float = 18f): Boolean {
        val dx = x - sim.camX
        val dz = z - sim.camZ
        if (abs(dx) > maxDist || abs(dz) > maxDist) return false
        val distSq = dx * dx + dz * dz
        if (distSq > maxDist * maxDist) return false
        // Skip objects strictly behind the camera (keep close ones for shadows/hood)
        if (distSq > pad * pad) {
            val dot = dx * camFwdX + dz * camFwdZ
            if (dot < -pad) return false
        }
        return true
    }

    override fun onDrawFrame(gl: GL10?) {
        try {
            val now = System.nanoTime()
            val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastFrameNanos = now

            sim.step(dt)
            hudTimer += dt
            if (hudTimer >= 0.06f) {
                hudTimer = 0f
                onHudUpdate(sim.buildHudSnapshot())
            }

            if (shader.programId == 0 || !MeshPrimitives.isReady) {
                GLES20.glClearColor(0.18f, 0.24f, 0.36f, 1f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
                return
            }

            // Update cached camera forward vector for fast culling
            val fdx = sim.camLookX - sim.camX
            val fdz = sim.camLookZ - sim.camZ
            val flen = hypot(fdx, fdz).coerceAtLeast(0.001f)
            camFwdX = fdx / flen
            camFwdZ = fdz / flen

            val tod = sim.timeOfDay
            val nightFactor = when (tod) {
                TimeOfDay.DAY -> 0f
                TimeOfDay.SUNSET -> 0.22f
                TimeOfDay.NIGHT -> 1f
            }
            val (skyTopR, skyTopG, skyTopB) = when (tod) {
                TimeOfDay.SUNSET -> Triple(0.28f, 0.34f, 0.62f)
                TimeOfDay.DAY -> Triple(0.22f, 0.58f, 0.94f)
                TimeOfDay.NIGHT -> Triple(0.03f, 0.05f, 0.13f)
            }
            val (horR, horG, horB) = when (tod) {
                TimeOfDay.SUNSET -> Triple(0.98f, 0.58f, 0.34f)
                TimeOfDay.DAY -> Triple(0.76f, 0.88f, 0.98f)
                TimeOfDay.NIGHT -> Triple(0.10f, 0.14f, 0.26f)
            }

            GLES20.glClearColor(horR, horG, horB, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            Matrix.setLookAtM(
                viewMatrix, 0,
                sim.camX, sim.camY, sim.camZ,
                sim.camLookX, sim.camLookY, sim.camLookZ,
                0f, 1f, 0f,
            )
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            shader.use()
            shader.set3f(shader.uCameraPos, sim.camX, sim.camY, sim.camZ)
            shader.set3f(shader.uFogColor, skyTopR, skyTopG, skyTopB)
            shader.set3f(shader.uFogHorizonColor, horR, horG, horB)
            shader.set1f(shader.uFogStart, 118f)
            shader.set1f(shader.uFogEnd, 245f)
            shader.set1f(shader.uTime, sim.worldTime)
            shader.set1f(shader.uNightFactor, nightFactor)

            when (tod) {
                TimeOfDay.SUNSET -> {
                    shader.set3f(shader.uLightDir, 0.72f, 0.34f, 0.55f)
                    shader.set3f(shader.uSkyAmbient, 0.52f, 0.42f, 0.46f)
                    shader.set3f(shader.uGroundAmbient, 0.30f, 0.22f, 0.18f)
                    shader.set3f(shader.uLightColor, 1.0f, 0.76f, 0.46f)
                }
                TimeOfDay.DAY -> {
                    shader.set3f(shader.uLightDir, 0.45f, 0.85f, 0.35f)
                    shader.set3f(shader.uSkyAmbient, 0.58f, 0.64f, 0.74f)
                    shader.set3f(shader.uGroundAmbient, 0.36f, 0.36f, 0.32f)
                    shader.set3f(shader.uLightColor, 1.0f, 0.96f, 0.88f)
                }
                TimeOfDay.NIGHT -> {
                    shader.set3f(shader.uLightDir, -0.35f, 0.75f, 0.4f)
                    shader.set3f(shader.uSkyAmbient, 0.24f, 0.30f, 0.46f)
                    shader.set3f(shader.uGroundAmbient, 0.12f, 0.14f, 0.22f)
                    shader.set3f(shader.uLightColor, 0.54f, 0.66f, 0.94f)
                }
            }

            val interior = sim.currentInterior
            if (interior != null) {
                GLES20.glClearColor(0.14f, 0.15f, 0.18f, 1f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

                Matrix.setLookAtM(
                    viewMatrix, 0,
                    sim.camX, sim.camY, sim.camZ,
                    sim.camLookX, sim.camLookY, sim.camLookZ,
                    0f, 1f, 0f,
                )
                Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

                shader.use()
                shader.set3f(shader.uCameraPos, sim.camX, sim.camY, sim.camZ)
                shader.set3f(shader.uFogColor, 0.14f, 0.15f, 0.18f)
                shader.set3f(shader.uFogHorizonColor, 0.14f, 0.15f, 0.18f)
                shader.set1f(shader.uFogStart, 95f)
                shader.set1f(shader.uFogEnd, 180f)
                shader.set1f(shader.uTime, sim.worldTime)
                shader.set1f(shader.uNightFactor, 0.05f)
                shader.set3f(shader.uLightDir, 0.35f, 0.9f, 0.25f)
                shader.set3f(shader.uSkyAmbient, 0.64f, 0.64f, 0.68f)
                shader.set3f(shader.uGroundAmbient, 0.42f, 0.40f, 0.38f)
                shader.set3f(shader.uLightColor, 1.0f, 0.96f, 0.90f)

                extraRenderer.drawInteriorScene(interior)
                drawHeroes()
                extraRenderer.drawCats()
                extraRenderer.drawFirstPersonHandheld()
                drawBullets()
                drawParticles()
                return
            }

            drawSkyDome()
            drawGroundAndRoads()
            drawWheatFields()
            drawFootballPitch()
            drawLakeAndPier()
            drawRailwayAndTrain()
            drawBuildings()
            drawBusStops()
            drawProps()
            drawCentralFlags()
            drawRamps()
            drawTrees()
            drawLamps()
            drawGasPads()
            drawBankPad()
            drawSavePoint()
            drawPickups()
            drawCoins()
            drawMissionBeacons()
            drawNpcs()
            extraRenderer.drawCats()
            drawOfficers()
            drawVehicles()
            drawHeroes()
            extraRenderer.drawFirstPersonHandheld()
            drawBullets()
            drawParticles()
        } catch (t: Throwable) {
            Log.e("DymerkaRenderer", "onDrawFrame failed", t)
        }
    }

    internal fun drawMesh(
        mesh: MeshBuffer,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        color: Int,
        yaw: Float = 0f,
        pitch: Float = 0f,
        roll: Float = 0f,
        textureId: Int = 0,
        alpha: Float = 1f,
        unlit: Boolean = false,
        shaderMode: Float = 0f,
        specular: Float = 0.08f,
        uvScaleX: Float = 1f,
        uvScaleY: Float = 1f,
        uvOffsetX: Float = 0f,
        uvOffsetY: Float = 0f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (yaw != 0f) Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        if (pitch != 0f) Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        if (roll != 0f) Matrix.rotateM(modelMatrix, 0, roll, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        shader.setMat4(shader.uModelMatrix, modelMatrix)
        shader.setMat4(shader.uMvpMatrix, mvpMatrix)
        shader.set2f(shader.uUvScale, uvScaleX, uvScaleY)
        shader.set2f(shader.uUvOffset, uvOffsetX, uvOffsetY)
        shader.set4f(
            shader.uColor,
            Color.red(color) / 255f,
            Color.green(color) / 255f,
            Color.blue(color) / 255f,
            alpha,
        )
        shader.set1f(shader.uUnlit, if (unlit) 1f else 0f)
        shader.set1f(shader.uShaderMode, shaderMode)
        shader.set1f(shader.uSpecular, specular)
        if (textureId != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            shader.set1i(shader.uTexture, 0)
            shader.set1f(shader.uUseTexture, 1f)
        } else {
            shader.set1f(shader.uUseTexture, 0f)
        }
        mesh.draw(shader)
    }

    private fun drawSkyDome() {
        GLES20.glDepthMask(false)
        drawMesh(MeshPrimitives.sphereLow, sim.camX, sim.camY, sim.camZ, 300f, 300f, 300f, Color.WHITE, unlit = true, shaderMode = 4f)
        GLES20.glDepthMask(true)
    }

    private fun wrapFrac(v: Float): Float {
        val f = v - kotlin.math.floor(v.toDouble()).toFloat()
        return if (f < 0f) f + 1f else f
    }

    private fun drawGroundAndRoads() {
        // Endless meadow centered around camera with crisp world-locked grass tiling (20m tiles)
        val gx = (sim.camX / 200f).toInt() * 200f
        val gz = (sim.camZ / 200f).toInt() * 200f
        drawMesh(
            MeshPrimitives.flatQuad,
            gx, -0.06f, gz,
            1800f, 1f, 1800f,
            Color.WHITE,
            textureId = textures.grass,
            specular = 0.02f,
            uvScaleX = 1800f / 20f,
            uvScaleY = 1800f / 20f,
            uvOffsetX = wrapFrac((gx - 900f) / 20f),
            uvOffsetY = wrapFrac((gz - 900f) / 20f),
        )
        val clipRange = 360f
        val winMinX = sim.camX - clipRange
        val winMaxX = sim.camX + clipRange
        val winMinZ = sim.camZ - clipRange
        val winMaxZ = sim.camZ + clipRange
        for (r in DymerkaWorldData.roads) {
            val rMinX = r.x - r.halfW
            val rMaxX = r.x + r.halfW
            val rMinZ = r.z - r.halfD
            val rMaxZ = r.z + r.halfD
            if (rMaxX < winMinX || rMinX > winMaxX || rMaxZ < winMinZ || rMinZ > winMaxZ) continue

            val tex = when {
                r.isSidewalk -> textures.plaza
                r.horizontal -> textures.roadH
                else -> textures.roadV
            }
            // Distinct Y layers eliminate intersection Z-fighting completely
            val y = when {
                r.isSidewalk -> 0.015f
                r.horizontal -> 0.040f
                else -> 0.052f
            }
            // Clip long road axis to camera window so vertices & UVs stay sharp; keep narrow width intact
            val cx0 = if (r.horizontal || r.isSidewalk) maxOf(rMinX, winMinX) else rMinX
            val cx1 = if (r.horizontal || r.isSidewalk) minOf(rMaxX, winMaxX) else rMaxX
            val cz0 = if (!r.horizontal || r.isSidewalk) maxOf(rMinZ, winMinZ) else rMinZ
            val cz1 = if (!r.horizontal || r.isSidewalk) minOf(rMaxZ, winMaxZ) else rMaxZ
            val drawW = (cx1 - cx0).coerceAtLeast(0.5f)
            val drawD = (cz1 - cz0).coerceAtLeast(0.5f)
            val drawX = (cx0 + cx1) * 0.5f
            val drawZ = (cz0 + cz1) * 0.5f
            val scaleU: Float
            val scaleV: Float
            val offU: Float
            val offV: Float
            when {
                r.isSidewalk -> {
                    scaleU = drawW / 8f
                    scaleV = drawD / 8f
                    offU = wrapFrac(cx0 / 8f)
                    offV = wrapFrac(cz0 / 8f)
                }
                r.horizontal -> {
                    scaleU = drawW / 16f
                    scaleV = 1f
                    offU = wrapFrac(cx0 / 16f)
                    offV = 0f
                }
                else -> {
                    scaleU = 1f
                    scaleV = drawD / 16f
                    offU = 0f
                    offV = wrapFrac(cz0 / 16f)
                }
            }
            drawMesh(
                MeshPrimitives.flatQuad,
                drawX, y, drawZ,
                drawW, 1f, drawD,
                Color.WHITE,
                textureId = tex,
                specular = if (r.isSidewalk) 0.05f else 0.18f,
                uvScaleX = scaleU,
                uvScaleY = scaleV,
                uvOffsetX = offU,
                uvOffsetY = offV,
            )
        }
        if (isVisible(0f, 0f, 240f, 30f)) {
            drawMesh(MeshPrimitives.flatQuad, 0f, 0.064f, 0f, 17f, 1f, 17f, Color.rgb(54, 58, 68), specular = 0.18f)
        }
    }

    private fun drawWheatFields() {
        // Golden Ukrainian wheat fields with wind-wave shader (mode 5)
        for (wf in DymerkaWorldData.wheatFields) {
            if (abs(wf.x - sim.camX) > 360f || abs(wf.z - sim.camZ) > 360f) continue
            drawMesh(
                MeshPrimitives.flatQuad,
                wf.x, 0.024f, wf.z,
                wf.halfW * 2f, 1f, wf.halfD * 2f,
                Color.WHITE,
                shaderMode = 5f,
                specular = 0.14f,
            )
        }
    }

    private fun drawFootballPitch() {
        val px = 36f
        val pz = -42f
        if (!isVisible(px, pz, 220f, 28f)) return
        drawMesh(MeshPrimitives.flatQuad, px, 0.028f, pz, 22f, 1f, 12f, Color.rgb(52, 162, 72))
        drawMesh(MeshPrimitives.flatQuad, px, 0.044f, pz, 21f, 1f, 0.25f, Color.WHITE)
        drawMesh(MeshPrimitives.flatQuad, px, 0.044f, pz - 5.5f, 21f, 1f, 0.25f, Color.WHITE)
        drawMesh(MeshPrimitives.flatQuad, px, 0.044f, pz + 5.5f, 21f, 1f, 0.25f, Color.WHITE)
        for (dx in listOf(-10.5f, 10.5f)) {
            drawMesh(MeshPrimitives.cube, px + dx, 1.1f, pz - 1.8f, 0.18f, 2.2f, 0.18f, Color.WHITE)
            drawMesh(MeshPrimitives.cube, px + dx, 1.1f, pz + 1.8f, 0.18f, 2.2f, 0.18f, Color.WHITE)
            drawMesh(MeshPrimitives.cube, px + dx, 2.2f, pz, 0.18f, 0.18f, 3.8f, Color.WHITE)
        }
    }

    private fun drawLakeAndPier() {
        if (abs(DymerkaWorldData.LAKE_X - sim.camX) > 290f || abs(DymerkaWorldData.LAKE_Z - sim.camZ) > 290f) return
        drawMesh(
            MeshPrimitives.flatQuad,
            DymerkaWorldData.LAKE_X, 0.022f, DymerkaWorldData.LAKE_Z,
            DymerkaWorldData.LAKE_HALF_W * 2f + 5f, 1f, DymerkaWorldData.LAKE_HALF_D * 2f + 5f,
            Color.rgb(212, 194, 146),
        )
        drawMesh(
            MeshPrimitives.flatQuad,
            DymerkaWorldData.LAKE_X, 0.088f, DymerkaWorldData.LAKE_Z,
            DymerkaWorldData.LAKE_HALF_W * 2f, 1f, DymerkaWorldData.LAKE_HALF_D * 2f,
            Color.WHITE,
            textureId = textures.water,
            alpha = 0.92f,
            shaderMode = 1f,
            specular = 0.85f,
        )
        drawMesh(
            MeshPrimitives.cube,
            DymerkaWorldData.LAKE_X - DymerkaWorldData.LAKE_HALF_W + 4.5f, 0.35f, DymerkaWorldData.LAKE_Z + 2f,
            10f, 0.25f, 3.2f,
            Color.rgb(138, 92, 52),
        )
    }

    private fun drawBusStops() {
        for ((bx, bz) in DymerkaWorldData.busStops) {
            if (!isVisible(bx, bz, 190f, 12f)) continue
            drawMesh(MeshPrimitives.cube, bx, 1.4f, bz, 4.4f, 2.8f, 0.2f, Color.rgb(66, 84, 112))
            drawMesh(MeshPrimitives.cube, bx, 2.85f, bz + 0.9f, 4.8f, 0.18f, 2.2f, Color.rgb(24, 62, 128))
            drawMesh(MeshPrimitives.frontFaceQuad, bx, 2.15f, bz + 0.14f, 4.2f, 1.25f, 1f, Color.WHITE, textureId = textures.signBusStop, unlit = true)
        }
    }

    private fun drawProps() {
        for (p in DymerkaWorldData.props) {
            if (!isVisible(p.x, p.z, 175f, 12f)) continue
            drawProp(p)
        }
    }

    private fun drawProp(p: WorldProp) {
        val rad = Math.toRadians(p.yaw.toDouble()).toFloat()
        val sinY = sin(rad)
        val cosY = cos(rad)
        fun pLocal(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, pitch: Float = 0f, tex: Int = 0, unlit: Boolean = false, yawOff: Float = 0f) {
            val wx = p.x + lx * cosY + lz * sinY
            val wz = p.z - lx * sinY + lz * cosY
            drawMesh(mesh, wx, ly, wz, sx, sy, sz, col, yaw = p.yaw + yawOff, pitch = pitch, textureId = tex, unlit = unlit)
        }
        when (p.kind) {
            PropKind.BENCH -> {
                pLocal(0f, 0.45f, 0f, 2.2f, 0.16f, 0.65f, Color.rgb(142, 92, 48))
                pLocal(0f, 0.85f, -0.26f, 2.2f, 0.48f, 0.12f, Color.rgb(122, 76, 40))
                pLocal(-0.85f, 0.25f, 0f, 0.14f, 0.5f, 0.58f, Color.rgb(46, 52, 62))
                pLocal(0.85f, 0.25f, 0f, 0.14f, 0.5f, 0.58f, Color.rgb(46, 52, 62))
            }
            PropKind.FENCE -> {
                pLocal(0f, 0.7f, 0f, 7.2f, 1.3f, 0.18f, Color.rgb(148, 102, 58))
                pLocal(-3.4f, 0.85f, 0f, 0.25f, 1.7f, 0.25f, Color.rgb(104, 68, 38))
                pLocal(3.4f, 0.85f, 0f, 0.25f, 1.7f, 0.25f, Color.rgb(104, 68, 38))
            }
            PropKind.HAY_BALE -> {
                drawMesh(MeshPrimitives.cylinder, p.x, 0.9f, p.z, 1.9f, 1.6f, 1.9f, Color.rgb(228, 186, 62), yaw = p.yaw, pitch = 90f)
            }
            PropKind.TRAFFIC_LIGHT -> {
                drawMesh(MeshPrimitives.cylinder, p.x, 2.7f, p.z, 0.22f, 5.4f, 0.22f, Color.rgb(54, 60, 72))
                pLocal(0f, 4.9f, 0f, 0.55f, 1.45f, 0.45f, Color.rgb(28, 32, 38))
                val phase = (sim.worldTime * 0.4f).toInt() % 3
                pLocal(0f, 5.32f, 0.26f, 0.28f, 0.28f, 0.08f, if (phase == 0) Color.rgb(255, 48, 48) else Color.rgb(68, 18, 18), unlit = phase == 0)
                pLocal(0f, 4.9f, 0.26f, 0.28f, 0.28f, 0.08f, if (phase == 1) Color.rgb(255, 210, 42) else Color.rgb(68, 56, 18), unlit = phase == 1)
                pLocal(0f, 4.48f, 0.26f, 0.28f, 0.28f, 0.08f, if (phase == 2) Color.rgb(34, 229, 139) else Color.rgb(18, 58, 34), unlit = phase == 2)
            }
            PropKind.FLOWERBED -> {
                drawMesh(MeshPrimitives.cylinder, p.x, 0.28f, p.z, 3.6f, 0.56f, 3.6f, Color.rgb(198, 192, 182))
                drawMesh(MeshPrimitives.cylinder, p.x, 0.52f, p.z, 3.0f, 0.25f, 3.0f, Color.rgb(64, 138, 54))
                drawMesh(MeshPrimitives.sphereLow, p.x - 0.6f, 0.72f, p.z + 0.4f, 0.8f, 0.6f, 0.8f, Color.rgb(255, 92, 112))
                drawMesh(MeshPrimitives.sphereLow, p.x + 0.6f, 0.72f, p.z - 0.3f, 0.85f, 0.6f, 0.85f, Color.rgb(255, 214, 48))
            }
            PropKind.BILLBOARD -> {
                drawMesh(MeshPrimitives.cylinder, p.x, 3.6f, p.z, 0.42f, 7.2f, 0.42f, Color.rgb(72, 78, 88))
                pLocal(0f, 7.2f, 0f, 8.6f, 3.0f, 0.4f, Color.rgb(28, 34, 46))
                pLocal(0f, 7.2f, 0.25f, 8.2f, 2.6f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = textures.signDymerka, unlit = true)
                pLocal(0f, 7.2f, -0.25f, 8.2f, 2.6f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = textures.signDymerka, unlit = true, yawOff = 180f)
            }
        }
    }

    private fun drawRailwayAndTrain() {
        val z = DymerkaWorldData.RAIL_Z
        if (abs(z - sim.camZ) > 260f) return
        drawMesh(MeshPrimitives.flatQuad, sim.camX, 0.068f, z, 560f, 1f, 7f, Color.rgb(122, 118, 112))
        drawMesh(MeshPrimitives.cube, sim.camX, 0.17f, z - 1.2f, 560f, 0.18f, 0.22f, Color.rgb(168, 174, 184), specular = 0.5f)
        drawMesh(MeshPrimitives.cube, sim.camX, 0.17f, z + 1.2f, 560f, 0.18f, 0.22f, Color.rgb(168, 174, 184), specular = 0.5f)

        if (abs(sim.trainX - sim.camX) > 260f) return
        for (i in 0 until 4) {
            val cx = sim.trainX - i * 15.5f
            drawMesh(MeshPrimitives.cube, cx, 1.9f, z, 14f, 3.1f, 3.1f, Color.rgb(222, 232, 244), shaderMode = 2f, specular = 0.45f)
            drawMesh(MeshPrimitives.cube, cx, 1.55f, z, 14.08f, 0.55f, 3.16f, Color.rgb(22, 106, 198))
            drawMesh(MeshPrimitives.cube, cx, 1.15f, z, 14.08f, 0.28f, 3.16f, Color.rgb(255, 204, 24))
            drawMesh(MeshPrimitives.cube, cx, 3.55f, z, 13.8f, 0.3f, 3.0f, Color.rgb(88, 96, 108))
            // Grab ladders / side rails indicating where you can do "ЗАЧЕП"!
            drawMesh(MeshPrimitives.cube, cx - 5.2f, 1.95f, z - 1.62f, 0.16f, 2.2f, 0.12f, Color.rgb(255, 214, 48), unlit = true)
            drawMesh(MeshPrimitives.cube, cx - 5.2f, 1.95f, z + 1.62f, 0.16f, 2.2f, 0.12f, Color.rgb(255, 214, 48), unlit = true)
            drawMesh(MeshPrimitives.cube, cx + 5.2f, 1.95f, z - 1.62f, 0.16f, 2.2f, 0.12f, Color.rgb(255, 214, 48), unlit = true)
            drawMesh(MeshPrimitives.cube, cx + 5.2f, 1.95f, z + 1.62f, 0.16f, 2.2f, 0.12f, Color.rgb(255, 214, 48), unlit = true)
            if (i == 0) {
                drawMesh(MeshPrimitives.cube, cx + 7.05f, 1.6f, z, 0.2f, 0.55f, 0.9f, Color.rgb(255, 242, 172), unlit = true)
            }
        }
    }

    private fun drawBuildings() {
        for (b in DymerkaWorldData.buildings) {
            if (!isVisible(b.x, b.z, 245f, b.halfW + b.halfD + 16f)) continue
            drawBuilding(b)
        }
    }

    private fun drawBuilding(b: Building) {
        val w = b.halfW * 2f
        val d = b.halfD * 2f
        val wallTex = when (b.kind) {
            BuildingKind.APARTMENT -> textures.wallWindows
            BuildingKind.SCHOOL, BuildingKind.TOWN_HALL -> textures.wallSchool
            BuildingKind.HOUSE -> textures.wallHouse
            else -> 0
        }
        val mode = if (wallTex != 0) 3f else 0f

        if (b.kind == BuildingKind.WATER_TOWER) {
            drawMesh(MeshPrimitives.cylinder, b.x, b.height * 0.42f, b.z, 4.2f, b.height * 0.84f, 4.2f, b.wallColor)
            drawMesh(MeshPrimitives.cylinder, b.x, b.height * 0.88f, b.z, 7.6f, 4.8f, 7.6f, b.roofColor, shaderMode = 2f, specular = 0.5f)
            drawMesh(MeshPrimitives.cone, b.x, b.height * 1.06f, b.z, 8.0f, 2.6f, 8.0f, Color.rgb(66, 76, 88))
            return
        }

        drawMesh(
            MeshPrimitives.cube,
            b.x, b.height * 0.5f, b.z,
            w, b.height, d,
            if (wallTex != 0) Color.WHITE else b.wallColor,
            textureId = wallTex,
            shaderMode = mode,
            specular = 0.1f,
        )

        when (b.kind) {
            BuildingKind.CHURCH -> {
                drawMesh(MeshPrimitives.cylinder, b.x, b.height + 2.0f, b.z, 4.6f, 4.0f, 4.6f, Color.rgb(252, 250, 246))
                drawMesh(MeshPrimitives.sphereLow, b.x, b.height + 4.8f, b.z, 5.2f, 4.8f, 5.2f, b.roofColor, shaderMode = 2f, specular = 1.0f)
                drawMesh(MeshPrimitives.cone, b.x, b.height + 8.0f, b.z, 2.6f, 3.4f, 2.6f, b.roofColor, shaderMode = 2f, specular = 1.0f)
                drawMesh(MeshPrimitives.cube, b.x, b.height + 10.2f, b.z, 0.25f, 1.9f, 0.25f, Color.rgb(255, 218, 62), unlit = true)
                drawMesh(MeshPrimitives.cube, b.x, b.height + 10.5f, b.z, 1.1f, 0.22f, 0.22f, Color.rgb(255, 218, 62), unlit = true)
                for (dx in listOf(-5.2f, 5.2f)) {
                    drawMesh(MeshPrimitives.cylinder, b.x + dx, b.height + 1.0f, b.z + 2.5f, 2.4f, 2.0f, 2.4f, Color.rgb(250, 248, 242))
                    drawMesh(MeshPrimitives.sphereLow, b.x + dx, b.height + 2.6f, b.z + 2.5f, 2.8f, 2.6f, 2.8f, b.roofColor, shaderMode = 2f, specular = 1.0f)
                }
            }
            BuildingKind.GAS_STATION -> {
                drawMesh(MeshPrimitives.cube, b.x, 4.8f, b.z - 10f, 14f, 0.7f, 10f, Color.rgb(22, 134, 222), shaderMode = 2f, specular = 0.5f)
                drawMesh(MeshPrimitives.cube, b.x, 5.2f, b.z - 10f, 14.2f, 0.3f, 10.2f, Color.rgb(255, 208, 32), unlit = sim.timeOfDay == TimeOfDay.NIGHT)
                for (px in listOf(-5.2f, 5.2f)) {
                    for (pz in listOf(-13.6f, -6.4f)) {
                        drawMesh(MeshPrimitives.cube, b.x + px, 2.4f, b.z + pz, 0.6f, 4.8f, 0.6f, Color.rgb(236, 240, 246))
                    }
                }
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, 5.2f, b.z - 15.22f, 9.5f, 2.8f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signGas, unlit = true)
            }
            BuildingKind.FORA -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.5f, b.z, w + 0.8f, 1.0f, d + 0.8f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.9f, b.z + b.halfD + 0.18f, 12f, 3.6f, 1f, Color.WHITE, textureId = textures.signFora, unlit = true)
            }
            BuildingKind.SENSEI -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.4f, b.z, w + 0.7f, 0.8f, d + 0.7f, b.roofColor)
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.85f, b.z, w + 0.75f, 0.16f, d + 0.75f, Color.rgb(255, 198, 45), unlit = true)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.0f, b.z + b.halfD + 0.18f, 11.5f, 3.2f, 1f, Color.WHITE, textureId = textures.signSensei, unlit = true)
            }
            BuildingKind.WEAPON_SHOP -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.45f, b.z, w + 0.8f, 0.9f, d + 0.8f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.0f, b.z + b.halfD + 0.18f, 12f, 3.2f, 1f, Color.WHITE, textureId = textures.signWeaponShop, unlit = true)
            }
            BuildingKind.KOPIEYKA -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.4f, b.z, w + 0.7f, 0.8f, d + 0.7f, b.roofColor)
                val signZ = if (b.z < 0f) b.z + b.halfD + 0.18f else b.z - b.halfD - 0.18f
                val signYaw = if (b.z < 0f) 0f else 180f
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.95f, signZ, 11f, 3.0f, 1f, Color.WHITE, yaw = signYaw, textureId = textures.signKopieyka, unlit = true)
            }
            BuildingKind.AVRORA -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.4f, b.z, w + 0.7f, 0.8f, d + 0.7f, b.roofColor)
                val signZ = if (b.z < 0f) b.z + b.halfD + 0.18f else b.z - b.halfD - 0.18f
                val signYaw = if (b.z < 0f) 0f else 180f
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.95f, signZ, 11f, 3.0f, 1f, Color.WHITE, yaw = signYaw, textureId = textures.signAvrora, unlit = true)
            }
            BuildingKind.NOVA_POSHTA -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.35f, b.z, w + 0.6f, 0.7f, d + 0.6f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.9f, b.z + b.halfD + 0.18f, 9.5f, 2.8f, 1f, Color.WHITE, textureId = textures.signNovaPoshta, unlit = true)
            }
            BuildingKind.TOWN_HALL -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.8f, b.z, w + 1.2f, 3.6f, d + 1.2f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.2f, b.z + b.halfD + 0.18f, 12f, 3.0f, 1f, Color.WHITE, textureId = textures.signTownHall, unlit = true)
            }
            BuildingKind.PHARMACY -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.35f, b.z, w + 0.6f, 0.7f, d + 0.6f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.9f, b.z - b.halfD - 0.18f, 8.2f, 2.5f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signPharmacy, unlit = true)
            }
            BuildingKind.SCHOOL -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 2.0f, b.z, w + 1.2f, 4.0f, d + 1.2f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.2f, b.z + b.halfD + 0.18f, 11f, 3.2f, 1f, Color.WHITE, textureId = textures.signSchool, unlit = true)
            }
            BuildingKind.CAFE -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.6f, b.z, w + 1.0f, 3.2f, d + 1.0f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.9f, b.z - b.halfD - 0.18f, 8.5f, 2.6f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signCafe, unlit = true)
            }
            BuildingKind.STATION -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.4f, b.z, w + 1.4f, 2.8f, d + 1.4f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.6f, b.z - b.halfD - 0.18f, 12f, 3.4f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signStation, unlit = true)
            }
            BuildingKind.BANK -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.55f, b.z, w + 1.2f, 1.1f, d + 1.2f, b.roofColor)
                drawMesh(MeshPrimitives.cube, b.x, b.height + 1.25f, b.z, w * 0.8f, 0.35f, d * 0.8f, Color.rgb(255, 208, 38), shaderMode = 2f, specular = 0.9f)
                for (cx in listOf(-7.6f, -3.8f, 3.8f, 7.6f)) {
                    drawMesh(MeshPrimitives.cylinder, b.x + cx, b.height * 0.45f, b.z - b.halfD - 0.55f, 0.78f, b.height * 0.9f, 0.78f, Color.rgb(246, 242, 232))
                }
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.0f, b.z - b.halfD - 0.25f, 13.5f, 3.6f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signBank, unlit = true)
            }
            BuildingKind.POLICE_STATION -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.45f, b.z, w + 0.8f, 0.9f, d + 0.8f, b.roofColor)
                val flash = sin(sim.worldTime * 6.5f) > 0f
                drawMesh(MeshPrimitives.cube, b.x - 1.4f, b.height + 1.25f, b.z, 1.2f, 0.55f, 0.9f, if (flash) Color.rgb(255, 42, 52) else Color.rgb(72, 16, 20), unlit = flash)
                drawMesh(MeshPrimitives.cube, b.x + 1.4f, b.height + 1.25f, b.z, 1.2f, 0.55f, 0.9f, if (!flash) Color.rgb(42, 132, 255) else Color.rgb(16, 36, 82), unlit = !flash)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.1f, b.z + b.halfD + 0.18f, 13f, 3.4f, 1f, Color.WHITE, textureId = textures.signPolice, unlit = true)
            }
            BuildingKind.HOSPITAL -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.45f, b.z, w + 0.9f, 0.9f, d + 0.9f, Color.rgb(220, 48, 56))
                drawMesh(MeshPrimitives.cube, b.x, b.height + 1.2f, b.z, 5.2f, 0.4f, 1.4f, Color.rgb(232, 34, 46), unlit = true)
                drawMesh(MeshPrimitives.cube, b.x, b.height + 1.22f, b.z, 1.4f, 0.46f, 5.2f, Color.rgb(232, 34, 46), unlit = true)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.2f, b.z + b.halfD + 0.18f, 14f, 3.6f, 1f, Color.WHITE, textureId = textures.signHospital, unlit = true)
            }
            BuildingKind.HOME -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.9f, b.z, w + 1.2f, 3.8f, d + 1.2f, b.roofColor)
                drawMesh(MeshPrimitives.cube, b.x, 3.0f, b.z + b.halfD + 1.4f, 7.2f, 0.28f, 2.8f, Color.rgb(148, 92, 54))
                drawMesh(MeshPrimitives.cube, b.x - 3.2f, 1.5f, b.z + b.halfD + 2.5f, 0.35f, 3.0f, 0.35f, Color.rgb(122, 74, 42))
                drawMesh(MeshPrimitives.cube, b.x + 3.2f, 1.5f, b.z + b.halfD + 2.5f, 0.35f, 3.0f, 0.35f, Color.rgb(122, 74, 42))
                drawMesh(MeshPrimitives.cube, b.x, 1.45f, b.z + b.halfD + 0.12f, 2.0f, 2.9f, 0.16f, Color.rgb(104, 58, 34))
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.1f, b.z + b.halfD + 0.20f, 10.5f, 2.9f, 1f, Color.WHITE, textureId = textures.signHome, unlit = true)
            }
            BuildingKind.MILITARY_HANGAR -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.6f, b.z, w + 1.0f, 3.2f, d + 1.0f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.1f, b.z + b.halfD + 0.18f, 14f, 3.4f, 1f, Color.WHITE, textureId = textures.signMilitary, unlit = true)
            }
            BuildingKind.MILITARY_TOWER -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 1.5f, b.z, w + 1.2f, 2.6f, d + 1.2f, Color.rgb(42, 68, 86))
                val radarSpin = sim.worldTime * 48f
                drawMesh(MeshPrimitives.cube, b.x, b.height + 3.6f, b.z, 6.2f, 1.8f, 0.6f, Color.rgb(212, 224, 212), yaw = radarSpin, unlit = true)
            }
            BuildingKind.WAREHOUSE -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.4f, b.z, w + 0.8f, 0.8f, d + 0.8f, b.roofColor)
            }
            else -> {
                if (b.hasGableRoof) {
                    drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.6f, b.z, w + 0.9f, 3.2f, d + 0.9f, b.roofColor)
                } else {
                    drawMesh(MeshPrimitives.cube, b.x, b.height + 0.3f, b.z, w + 0.5f, 0.6f, d + 0.5f, b.roofColor)
                }
            }
        }

        // Visible door frame + glowing threshold mat for enterable buildings
        if (DymerkaWorldData.isBuildingEnterable(b.kind) && b.kind != BuildingKind.HOME) {
            val door = DymerkaWorldData.doorPosition(b)
            val wallFaceZ = if (door.second > b.z) b.z + b.halfD + 0.08f else b.z - b.halfD - 0.08f
            val doorCol = if (b.kind == BuildingKind.HOUSE) Color.rgb(112, 68, 38) else Color.rgb(34, 62, 108)
            drawMesh(MeshPrimitives.cube, b.x, 1.45f, wallFaceZ, 2.1f, 2.9f, 0.16f, doorCol)
            val matCol = if (b.kind == BuildingKind.HOUSE) Color.rgb(255, 196, 48) else Color.rgb(34, 229, 139)
            drawMesh(MeshPrimitives.openCylinder, door.first, 0.14f, door.second, 2.1f, 0.18f, 2.1f, matCol, alpha = 0.48f, unlit = true)
        }
    }

    private fun drawCentralFlags() {
        DymerkaWorldData.flagPositions.forEachIndexed { idx, (fx, fz) ->
            if (!isVisible(fx, fz, 220f, 12f)) return@forEachIndexed
            drawMesh(MeshPrimitives.cylinder, fx, 5.2f, fz, 0.18f, 10.4f, 0.18f, Color.rgb(220, 224, 230), specular = 0.7f)
            val flutter = sin(sim.worldTime * 4f + idx) * 8f
            val fRad = Math.toRadians(flutter.toDouble()).toFloat()
            drawMesh(MeshPrimitives.cube, fx + cos(fRad) * 1.4f, 9.4f, fz - sin(fRad) * 1.4f, 2.8f, 1.7f, 0.1f, Color.WHITE, yaw = flutter, textureId = textures.flagUa, unlit = true)
        }
    }

    private fun drawRamps() {
        for (ramp in DymerkaWorldData.ramps) {
            if (!isVisible(ramp.x, ramp.z, 220f, 14f)) continue
            drawMesh(MeshPrimitives.rampWedge, ramp.x, ramp.height * 0.5f, ramp.z, ramp.halfW * 2f, ramp.height, ramp.halfL * 2f, Color.WHITE, yaw = ramp.yaw, textureId = textures.rampStripes)
        }
    }

    private fun drawTrees() {
        for (t in DymerkaWorldData.trees) {
            if (!isVisible(t.x, t.z, 220f, 14f)) continue
            val s = t.scale
            drawMesh(MeshPrimitives.cylinder, t.x, 1.8f * s, t.z, 0.55f * s, 3.6f * s, 0.55f * s, Color.rgb(106, 72, 46))
            if (t.isPine) {
                drawMesh(MeshPrimitives.cone, t.x, 4.4f * s, t.z, 3.6f * s, 4.2f * s, 3.6f * s, Color.rgb(34, 98, 52))
                drawMesh(MeshPrimitives.cone, t.x, 6.4f * s, t.z, 2.6f * s, 3.4f * s, 2.6f * s, Color.rgb(42, 118, 62))
            } else {
                drawMesh(MeshPrimitives.sphereLow, t.x, 4.8f * s, t.z, 4.2f * s, 3.8f * s, 4.2f * s, Color.rgb(58, 138, 54))
            }
        }
    }

    private fun drawLamps() {
        val isLit = sim.timeOfDay != TimeOfDay.DAY
        val bulbColor = if (isLit) Color.rgb(255, 224, 128) else Color.rgb(240, 240, 245)
        for (l in DymerkaWorldData.lamps) {
            if (!isVisible(l.x, l.z, 195f, 12f)) continue
            drawMesh(MeshPrimitives.cylinder, l.x, 3.2f, l.z, 0.22f, 6.4f, 0.22f, Color.rgb(66, 72, 82))
            drawMesh(MeshPrimitives.cube, l.x, 6.4f, l.z, 0.85f, 0.28f, 0.85f, bulbColor, unlit = isLit)
            if (sim.timeOfDay == TimeOfDay.NIGHT) {
                drawMesh(MeshPrimitives.flatQuad, l.x, 0.095f, l.z, 8.5f, 1f, 8.5f, Color.rgb(255, 210, 120), alpha = 0.16f, unlit = true)
            }
        }
    }

    private fun drawGasPads() {
        val pulse = 0.9f + sin(sim.worldTime * 3.5f) * 0.1f
        for ((gx, gz) in DymerkaWorldData.gasPads) {
            if (!isVisible(gx, gz, 210f, 14f)) continue
            drawMesh(MeshPrimitives.openCylinder, gx, 0.15f, gz, DymerkaWorldData.GAS_PAD_RADIUS * 1.4f * pulse, 0.35f, DymerkaWorldData.GAS_PAD_RADIUS * 1.4f * pulse, Color.rgb(42, 178, 255), alpha = 0.45f, unlit = true)
        }
    }

    private fun drawCoins() {
        val spin = sim.worldTime * 140f
        for (c in sim.snapshotCoins()) {
            if (c.collected || !isVisible(c.x, c.z, 190f, 8f)) continue
            val bob = sin(sim.worldTime * 4f + c.id) * 0.22f
            drawMesh(MeshPrimitives.cylinder, c.x, c.y + bob, c.z, 1.05f, 0.22f, 1.05f, Color.rgb(255, 214, 38), yaw = spin, pitch = 90f, shaderMode = 2f, specular = 1.0f)
        }
    }

    private fun drawMissionBeacons() {
        val m = sim.activeMission
        val t = m?.currentTarget
        if (t != null) {
            val pulse = 0.92f + sin(sim.worldTime * 5f) * 0.12f
            drawMesh(MeshPrimitives.openCylinder, t.x, 8f, t.z, 6.8f * pulse, 16.0f, 6.8f * pulse, Color.rgb(255, 196, 24), alpha = 0.36f, unlit = true)
            drawMesh(MeshPrimitives.openCylinder, t.x, 0.3f, t.z, 7.6f * pulse, 0.5f, 7.6f * pulse, Color.rgb(34, 229, 139), alpha = 0.78f, unlit = true)
        } else {
            for (ms in DymerkaWorldData.missionStarts) {
                if (!isVisible(ms.x, ms.z, 220f, 12f)) continue
                val pulse = 0.9f + sin(sim.worldTime * 3.5f + ms.x) * 0.1f
                drawMesh(MeshPrimitives.openCylinder, ms.x, 2.2f, ms.z, 4.2f * pulse, 4.4f, 4.2f * pulse, Color.rgb(255, 184, 0), alpha = 0.36f, unlit = true)
            }
        }
    }

    private fun drawNpcs() {
        for (n in sim.snapshotNpcs()) {
            if (!isVisible(n.x, n.z, 150f, 10f)) continue
            drawNpc(n)
        }
    }

    private fun drawNpc(n: NpcPedestrian) {
        val flash = n.hitFlash > 0f
        val knocked = n.knockdownTimer > 0f
        val swing = if (knocked) 0f else sin(n.walkPhase) * 26f
        val drawYaw = if (knocked) n.knockedYaw else n.yaw
        drawMesh(MeshPrimitives.flatQuad, n.x, 0.082f, n.z, if (knocked) 1.6f else 0.95f, 1f, if (knocked) 1.6f else 0.95f, Color.BLACK, alpha = 0.25f, unlit = true)

        val rad = Math.toRadians(drawYaw.toDouble()).toFloat()
        val sinY = sin(rad); val cosY = cos(rad)
        fun loc(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, pitch: Float = 0f) {
            val useCol = if (flash) Color.rgb(255, 224, 150) else col
            if (knocked) {
                // Rotate NPC body horizontally onto the ground when knocked out!
                drawMesh(MeshPrimitives.cube, n.x + lx * cosY + (ly - 0.9f) * sinY, 0.26f + n.hopY, n.z - lx * sinY + (ly - 0.9f) * cosY, sx, sy, sz, useCol, yaw = drawYaw, pitch = 90f, unlit = flash)
            } else {
                drawMesh(MeshPrimitives.cube, n.x + lx * cosY + lz * sinY, n.hopY + ly, n.z - lx * sinY + lz * cosY, sx, sy, sz, useCol, yaw = drawYaw, pitch = pitch, unlit = flash)
            }
        }
        loc(-0.14f, 0.42f, 0f, 0.2f, 0.68f, 0.22f, n.pantsColor, pitch = swing)
        loc(0.14f, 0.42f, 0f, 0.2f, 0.68f, 0.22f, n.pantsColor, pitch = -swing)
        loc(0f, 1.08f, 0f, 0.52f, 0.72f, 0.28f, n.shirtColor)
        loc(-0.36f, 1.08f, 0f, 0.18f, 0.62f, 0.2f, n.shirtColor, pitch = -swing)
        loc(0.36f, 1.08f, 0f, 0.18f, 0.62f, 0.2f, n.shirtColor, pitch = swing)
        loc(0f, 1.72f, 0f, 0.44f, 0.46f, 0.42f, n.skinColor)
        loc(0f, 1.94f, 0f, 0.48f, 0.16f, 0.46f, n.hairColor)
    }

    private fun drawBankPad() {
        val bx = DymerkaWorldData.BANK_ROB_X
        val bz = DymerkaWorldData.BANK_ROB_Z
        if (!isVisible(bx, bz, 220f, 14f)) return
        val pulse = 0.9f + sin(sim.worldTime * 4.5f) * 0.12f
        drawMesh(MeshPrimitives.openCylinder, bx, 0.25f, bz, DymerkaWorldData.BANK_ROB_RADIUS * 1.15f * pulse, 0.55f, DymerkaWorldData.BANK_ROB_RADIUS * 1.15f * pulse, Color.rgb(255, 208, 38), alpha = 0.58f, unlit = true)
        drawMesh(MeshPrimitives.openCylinder, bx, 2.2f, bz, 2.6f * pulse, 4.4f, 2.6f * pulse, Color.rgb(255, 208, 38), alpha = 0.24f, unlit = true)
    }

    private fun drawSavePoint() {
        val sx = DymerkaWorldData.SAVE_X
        val sz = DymerkaWorldData.SAVE_Z
        if (!isVisible(sx, sz, 220f, 14f)) return
        val pulse = 0.92f + sin(sim.worldTime * 4.0f) * 0.1f
        val spin = sim.worldTime * 55f
        drawMesh(MeshPrimitives.openCylinder, sx, 0.22f, sz, 6.4f * pulse, 0.45f, 6.4f * pulse, Color.rgb(34, 229, 139), alpha = 0.55f, unlit = true)
        drawMesh(MeshPrimitives.openCylinder, sx, 1.3f, sz, 2.3f * pulse, 2.6f, 2.3f * pulse, Color.rgb(52, 224, 255), alpha = 0.24f, unlit = true)
        // Floating rotating save badge (offset front & back to avoid Z-fighting)
        val badgeY = 2.5f + sin(sim.worldTime * 3f) * 0.18f
        val rad = Math.toRadians(spin.toDouble()).toFloat()
        val offX = sin(rad) * 0.12f
        val offZ = cos(rad) * 0.12f
        drawMesh(MeshPrimitives.cube, sx, badgeY, sz, 2.8f, 0.95f, 0.18f, Color.rgb(34, 118, 188), yaw = spin, unlit = true)
        drawMesh(MeshPrimitives.frontFaceQuad, sx + offX, badgeY, sz + offZ, 2.6f, 0.85f, 1f, Color.WHITE, yaw = spin, textureId = textures.signSave, unlit = true)
        drawMesh(MeshPrimitives.frontFaceQuad, sx - offX, badgeY, sz - offZ, 2.6f, 0.85f, 1f, Color.WHITE, yaw = spin + 180f, textureId = textures.signSave, unlit = true)
    }

    private fun drawPickups() {
        val spin = sim.worldTime * 95f
        for (p in sim.snapshotPickups()) {
            if (p.collected || !isVisible(p.x, p.z, 195f, 10f)) continue
            val bob = sin(sim.worldTime * 3.8f + p.id) * 0.2f
            val py = p.y + bob
            if (p.kind == PickupKind.HEALTH) {
                drawMesh(MeshPrimitives.cube, p.x, py, p.z, 1.05f, 0.85f, 0.55f, Color.rgb(248, 250, 252), yaw = spin, unlit = true)
                drawMesh(MeshPrimitives.cube, p.x, py, p.z, 0.68f, 0.20f, 0.60f, Color.rgb(232, 34, 46), yaw = spin, unlit = true)
                drawMesh(MeshPrimitives.cube, p.x, py, p.z, 0.20f, 0.66f, 0.66f, Color.rgb(232, 34, 46), yaw = spin, unlit = true)
            } else {
                drawMesh(MeshPrimitives.cube, p.x, py, p.z, 0.95f, 1.05f, 0.45f, Color.rgb(42, 198, 255), yaw = spin, unlit = true)
                drawMesh(MeshPrimitives.cube, p.x, py + 0.08f, p.z, 0.62f, 0.62f, 0.54f, Color.rgb(24, 96, 178), yaw = spin, unlit = true)
            }
        }
    }

    private fun drawOfficers() {
        for (o in sim.snapshotOfficers()) {
            if (!isVisible(o.x, o.z, 165f, 10f)) continue
            drawOfficer(o)
        }
    }

    private fun drawOfficer(o: PoliceOfficer) {
        val flash = o.hitFlash > 0f
        val knocked = o.knockdownTimer > 0f
        val swing = if (knocked) 0f else sin(o.walkPhase) * 28f
        val drawYaw = if (knocked) o.knockedYaw else o.yaw
        drawMesh(MeshPrimitives.flatQuad, o.x, 0.082f, o.z, if (knocked) 1.6f else 1.0f, 1f, if (knocked) 1.6f else 1.0f, Color.BLACK, alpha = 0.28f, unlit = true)

        val rad = Math.toRadians(drawYaw.toDouble()).toFloat()
        val sinY = sin(rad); val cosY = cos(rad)
        fun loc(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, pitch: Float = 0f, unlit: Boolean = false) {
            val useCol = if (flash) Color.rgb(255, 224, 150) else col
            if (knocked) {
                drawMesh(MeshPrimitives.cube, o.x + lx * cosY + (ly - 0.9f) * sinY, 0.26f, o.z - lx * sinY + (ly - 0.9f) * cosY, sx, sy, sz, useCol, yaw = drawYaw, pitch = 90f, unlit = flash || unlit)
            } else {
                drawMesh(MeshPrimitives.cube, o.x + lx * cosY + lz * sinY, ly, o.z - lx * sinY + lz * cosY, sx, sy, sz, useCol, yaw = drawYaw, pitch = pitch, unlit = flash || unlit)
            }
        }
        val uniform = Color.rgb(24, 52, 114)
        val darkGear = Color.rgb(26, 30, 38)
        loc(-0.14f, 0.42f, 0f, 0.22f, 0.68f, 0.24f, darkGear, pitch = swing)
        loc(0.14f, 0.42f, 0f, 0.22f, 0.68f, 0.24f, darkGear, pitch = -swing)
        loc(0f, 1.08f, 0f, 0.56f, 0.74f, 0.32f, uniform)
        // Badge on chest
        loc(0.14f, 1.24f, 0.17f, 0.12f, 0.12f, 0.05f, Color.rgb(255, 214, 48), unlit = true)
        loc(-0.37f, 1.08f, 0f, 0.2f, 0.62f, 0.22f, uniform, pitch = -swing)
        // Right arm raised holding weapon when pursuing!
        val aimPitch = if (o.pursuing && !knocked) -86f else swing
        val armZ = if (o.pursuing && !knocked) 0.28f else 0f
        loc(0.37f, 1.12f, armZ, 0.2f, 0.60f, 0.22f, uniform, pitch = aimPitch)
        if (!knocked) {
            // Visible police pistol
            loc(0.37f, if (o.pursuing) 1.22f else 0.85f, if (o.pursuing) 0.68f else 0.22f, 0.10f, 0.14f, 0.42f, darkGear)
            if (o.muzzleFlashTimer > 0f) {
                loc(0.37f, 1.24f, 0.96f, 0.26f, 0.26f, 0.26f, Color.rgb(255, 224, 92), unlit = true)
            }
        }
        loc(0f, 1.72f, 0f, 0.44f, 0.44f, 0.42f, Color.rgb(232, 194, 166))
        // Police cap + yellow badge stripe
        loc(0f, 1.98f, 0f, 0.50f, 0.16f, 0.48f, uniform)
        loc(0f, 1.92f, 0.26f, 0.48f, 0.07f, 0.20f, darkGear)
    }

    private fun drawBullets() {
        for (b in sim.snapshotBullets()) {
            val alpha = (b.life / b.maxLife).coerceIn(0f, 1f)
            val sz = if (b.isCannon) 0.55f else 0.22f
            val col = when {
                b.isCannon -> Color.rgb(255, 132, 32)
                b.fromPlayer -> Color.rgb(92, 236, 255)
                else -> Color.rgb(255, 214, 62)
            }
            drawMesh(MeshPrimitives.sphereLow, b.x, b.y, b.z, sz, sz, sz, col, alpha = alpha, unlit = true)
        }
    }

    private fun drawVehicles() {
        val activeVid = sim.activeHero.inVehicleId
        val isFirstPerson = sim.cameraMode == CameraMode.FIRST_PERSON && sim.phase == GamePhase.PLAYING
        for (v in sim.snapshotVehicles()) {
            if (!isVisible(v.x, v.z, 220f, 14f)) continue
            drawVehicle(v, isPlayerCockpit = isFirstPerson && v.id == activeVid)
        }
    }

    private fun drawVehicle(v: VehicleState, isPlayerCockpit: Boolean) {
        if (extraRenderer.drawSpecialVehicle(v, isPlayerCockpit)) return
        val w = v.type.halfWidth * 2f
        val l = v.type.halfLength * 2f
        val bh = v.type.bodyHeight
        val ch = v.type.cabinHeight

        drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.15f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = 0.32f, unlit = true)

        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
        val sinY = sin(rad); val cosY = cos(rad)
        fun drawLocal(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, unlit: Boolean = false, roll: Float = 0f, extraPitch: Float = 0f, mode: Float = 2f, spec: Float = 0.72f, alpha: Float = 1f) {
            val wx = v.x + lx * cosY + lz * sinY
            val wz = v.z - lx * sinY + lz * cosY
            drawMesh(mesh, wx, v.y + ly, wz, sx, sy, sz, col, yaw = v.yaw, pitch = v.pitch + extraPitch, roll = roll, unlit = unlit, shaderMode = mode, specular = spec, alpha = alpha)
        }

        // Dedicated BMX Stunt Bicycle rendering (pivots around rear wheel during wheelies!)
        if (v.type == VehicleType.BICYCLE) {
            val pitchRad = Math.toRadians(v.pitch.toDouble()).toFloat()
            val pivotLz = -0.68f
            val pivotLy = 0.42f
            fun bikePart(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, extraPitch: Float = 0f, roll: Float = 0f, spec: Float = 0.6f) {
                // Rotate around rear wheel pivot so the front lifts realistically!
                val dy = ly - pivotLy
                val dz = lz - pivotLz
                val ry = pivotLy + dy * cos(pitchRad) - dz * sin(pitchRad)
                val rz = pivotLz + dy * sin(pitchRad) + dz * cos(pitchRad)
                val wx = v.x + lx * cosY + rz * sinY
                val wz = v.z - lx * sinY + rz * cosY
                drawMesh(mesh, wx, v.y + ry, wz, sx, sy, sz, col, yaw = v.yaw, pitch = v.pitch + extraPitch, roll = roll, shaderMode = 2f, specular = spec)
            }
            // Rear & Front spoked tires
            bikePart(0f, 0.42f, -0.68f, 0.14f, 0.84f, 0.84f, Color.rgb(26, 28, 34), MeshPrimitives.openCylinder, roll = 90f, extraPitch = v.wheelSpin, spec = 0.25f)
            bikePart(0f, 0.42f, 0.68f, 0.14f, 0.84f, 0.84f, Color.rgb(26, 28, 34), MeshPrimitives.openCylinder, roll = 90f, extraPitch = v.wheelSpin, spec = 0.25f)
            // Tire rims
            bikePart(0f, 0.42f, -0.68f, 0.10f, 0.66f, 0.66f, Color.rgb(220, 224, 232), MeshPrimitives.openCylinder, roll = 90f, extraPitch = v.wheelSpin, spec = 0.9f)
            bikePart(0f, 0.42f, 0.68f, 0.10f, 0.66f, 0.66f, Color.rgb(220, 224, 232), MeshPrimitives.openCylinder, roll = 90f, extraPitch = v.wheelSpin, spec = 0.9f)
            // BMX frame tubes
            bikePart(0f, 0.68f, 0.0f, 0.10f, 0.10f, 1.0f, v.color)
            bikePart(0f, 0.92f, -0.05f, 0.10f, 0.10f, 0.82f, v.color)
            bikePart(0f, 0.72f, -0.35f, 0.10f, 0.68f, 0.10f, v.color, extraPitch = -14f)
            bikePart(0f, 0.78f, 0.54f, 0.11f, 0.88f, 0.11f, v.color, extraPitch = 16f)
            // Saddle seat
            bikePart(0f, 1.06f, -0.44f, 0.26f, 0.11f, 0.42f, Color.rgb(34, 36, 42))
            // Handlebars + grips (clearly visible in 1st-person wheelies!)
            bikePart(0f, 1.24f, 0.52f, 0.96f, 0.09f, 0.09f, Color.rgb(34, 38, 46))
            bikePart(-0.46f, 1.24f, 0.50f, 0.18f, 0.11f, 0.11f, Color.rgb(255, 82, 62))
            bikePart(0.46f, 1.24f, 0.50f, 0.18f, 0.11f, 0.11f, Color.rgb(255, 82, 62))
            // If 1st-person riding on bike, keep handlebars slightly lower/closer so view is super crisp!
            if (isPlayerCockpit) {
                return
            }
            // Rear wheel hub peg for stunts
            bikePart(0.22f, 0.42f, -0.68f, 0.26f, 0.09f, 0.09f, Color.rgb(220, 224, 232))
            bikePart(-0.22f, 0.42f, -0.68f, 0.26f, 0.09f, 0.09f, Color.rgb(220, 224, 232))
            return
        }

        // Main lower body (visible as hood in 1st person!)
        drawLocal(0f, 0.42f + bh * 0.5f, 0f, w, bh, l, v.color)

        if (isPlayerCockpit) {
            // Render sleek 1st-person dashboard + turning steering wheel!
            drawLocal(0f, 0.42f + bh + 0.06f, 0.85f, w * 0.88f, 0.22f, 0.48f, Color.rgb(30, 34, 42), mode = 0f)
            drawLocal(0f, 0.42f + bh + 0.22f, 0.65f, 0.54f, 0.54f, 0.08f, Color.rgb(20, 22, 26), mesh = MeshPrimitives.openCylinder, roll = -v.steerAngle * 2.2f, mode = 0f)
            return
        }

        if (v.type == VehicleType.MINIBUS) {
            drawLocal(0f, 0.42f + bh + ch * 0.45f, 0f, w * 0.96f, ch, l * 0.95f, v.color)
            drawLocal(0f, 0.42f + bh + ch * 0.42f, 0f, w * 0.98f, ch * 0.45f, l * 0.88f, Color.rgb(34, 52, 76), spec = 0.95f)
            drawLocal(0f, 0.65f, 0f, w + 0.05f, 0.2f, l + 0.02f, Color.rgb(32, 92, 186))
        } else if (v.type == VehicleType.APC) {
            // Heavy olive-green Army APC turret + cannon barrel (6 Stars!)
            drawLocal(0f, 0.42f + bh + 0.35f, -0.1f, w * 0.66f, ch, l * 0.42f, Color.rgb(62, 76, 48))
            drawLocal(0f, 0.42f + bh + 0.42f, 1.55f, 0.22f, 0.22f, 2.2f, Color.rgb(42, 48, 34))
        } else if (v.type == VehicleType.SCOOTER) {
            drawLocal(0f, 0.95f, -0.25f, w * 0.72f, 0.28f, l * 0.55f, Color.rgb(42, 46, 56), mode = 0f)
            drawLocal(0f, 1.15f, 0.65f, w * 1.1f, 0.14f, 0.14f, Color.rgb(218, 224, 232))
            drawLocal(0f, 0.85f, 0.72f, 0.28f, 0.65f, 0.28f, v.color)
        } else {
            val cabinZ = if (v.type == VehicleType.SUV || v.type == VehicleType.SWAT) -0.15f else -0.22f
            val cabinL = if (v.type == VehicleType.SUV || v.type == VehicleType.SWAT) l * 0.66f else l * 0.5f
            val cabinCol = if (v.type == VehicleType.POLICE) Color.rgb(248, 250, 255) else v.color
            drawLocal(0f, 0.42f + bh + ch * 0.45f, cabinZ, w * 0.84f, ch, cabinL, cabinCol)
            drawLocal(0f, 0.42f + bh + ch * 0.45f, cabinZ, w * 0.87f, ch * 0.56f, cabinL * 0.82f, Color.rgb(26, 42, 68), spec = 0.98f)
            drawLocal(0f, 0.42f + bh + ch * 0.45f, cabinZ, w * 0.76f, ch * 0.56f, cabinL * 1.03f, Color.rgb(26, 42, 68), spec = 0.98f)
        }

        // Flashing siren lights + ground glow on Police / SWAT / APC
        if (v.type == VehicleType.POLICE || v.type == VehicleType.SWAT || v.type == VehicleType.APC) {
            if (v.type == VehicleType.POLICE) {
                drawLocal(0f, 0.42f + bh * 0.5f, 0f, w + 0.05f, 0.24f, l * 0.92f, Color.rgb(18, 98, 212))
            }
            val flash = sin(v.sirenPhase) > 0f
            drawLocal(-0.35f, 0.42f + bh + ch + 0.12f, -0.1f, 0.48f, 0.22f, 0.36f, if (flash) Color.rgb(255, 36, 48) else Color.rgb(80, 12, 16), unlit = flash, mode = 0f)
            drawLocal(0.35f, 0.42f + bh + ch + 0.12f, -0.1f, 0.48f, 0.22f, 0.36f, if (!flash) Color.rgb(36, 128, 255) else Color.rgb(12, 34, 80), unlit = !flash, mode = 0f)
            if (sim.wantedStars > 0 && sim.timeOfDay != TimeOfDay.DAY) {
                drawLocal(0f, 0.105f, 0f, 7.5f, 1f, 7.5f, if (flash) Color.rgb(255, 42, 52) else Color.rgb(42, 138, 255), mesh = MeshPrimitives.flatQuad, unlit = true, mode = 0f, alpha = 0.18f)
            }
        }

        if (v.type == VehicleType.SPORT) {
            drawLocal(0f, 0.42f + bh + 0.28f, -v.type.halfLength + 0.25f, w * 0.95f, 0.14f, 0.48f, Color.rgb(28, 32, 40), mode = 0f)
        }

        // Headlights + night beam pools
        drawLocal(-w * 0.34f, 0.72f, v.type.halfLength + 0.05f, 0.38f, 0.22f, 0.12f, Color.rgb(255, 244, 184), unlit = true, mode = 0f)
        drawLocal(w * 0.34f, 0.72f, v.type.halfLength + 0.05f, 0.38f, 0.22f, 0.12f, Color.rgb(255, 244, 184), unlit = true, mode = 0f)
        if (sim.timeOfDay == TimeOfDay.NIGHT) {
            drawLocal(0f, 0.115f, v.type.halfLength + 4.8f, w * 1.6f, 1f, 9f, Color.rgb(255, 244, 188), mesh = MeshPrimitives.flatQuad, unlit = true, mode = 0f, alpha = 0.16f)
        }
        drawLocal(-w * 0.34f, 0.72f, -v.type.halfLength - 0.05f, 0.38f, 0.2f, 0.12f, Color.rgb(255, 42, 42), unlit = true, mode = 0f)
        drawLocal(w * 0.34f, 0.72f, -v.type.halfLength - 0.05f, 0.38f, 0.2f, 0.12f, Color.rgb(255, 42, 42), unlit = true, mode = 0f)

        val wheelR = if (v.type == VehicleType.SCOOTER) 0.56f else if (v.type == VehicleType.APC) 0.92f else 0.74f
        val wxOff = if (v.type == VehicleType.SCOOTER) 0f else v.type.halfWidth - 0.05f
        val wzOff = v.type.halfLength * 0.65f
        val wheelPairs = if (v.type == VehicleType.SCOOTER) {
            listOf(0f to wzOff, 0f to -wzOff)
        } else {
            listOf(-wxOff to wzOff, wxOff to wzOff, -wxOff to -wzOff, wxOff to -wzOff)
        }
        for ((lx, lz) in wheelPairs) {
            drawLocal(lx, wheelR * 0.5f, lz, 0.34f, wheelR, wheelR, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f, spec = 0.2f)
        }
    }

    private fun drawHeroes() {
        val hideActive = sim.cameraMode == CameraMode.FIRST_PERSON && sim.phase == GamePhase.PLAYING
        for (h in sim.snapshotHeroes()) {
            if (h.inVehicleId != null) continue
            if (hideActive && h.id == sim.activeHeroId) continue
            drawHero(h)
        }
    }

    private fun drawHero(h: HeroState) {
        val faceTex = when (h.id) {
            0 -> textures.hero1Face
            1 -> textures.hero2Face
            else -> textures.hero3Face
        }
        val swing = if (h.speed > 0.4f) sin(h.walkPhase) * 32f else 0f

        drawMesh(MeshPrimitives.flatQuad, h.x, 0.086f, h.z, 1.15f, 1f, 1.15f, Color.BLACK, alpha = 0.32f, unlit = true)

        val rad = Math.toRadians(h.yaw.toDouble()).toFloat()
        val sinY = sin(rad); val cosY = cos(rad)
        fun drawLocal(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, pitch: Float = 0f, tex: Int = 0, unlit: Boolean = false) {
            drawMesh(mesh, h.x + lx * cosY + lz * sinY, h.y + ly, h.z - lx * sinY + lz * cosY, sx, sy, sz, col, yaw = h.yaw, pitch = pitch, textureId = tex, unlit = unlit)
        }

        drawLocal(-0.18f, 0.46f, 0f, 0.24f, 0.72f, 0.26f, h.pantsColor, pitch = swing)
        drawLocal(0.18f, 0.46f, 0f, 0.24f, 0.72f, 0.26f, h.pantsColor, pitch = -swing)
        drawLocal(-0.18f, 0.1f, 0.06f, 0.26f, 0.18f, 0.36f, h.shoeColor, pitch = swing)
        drawLocal(0.18f, 0.1f, 0.06f, 0.26f, 0.18f, 0.36f, h.shoeColor, pitch = -swing)

        drawLocal(0f, 1.16f, 0f, 0.62f, 0.76f, 0.34f, h.shirtColor)
        val punchProgress = (h.punchTimer / 0.28f).coerceIn(0f, 1f)
        val punchExtend = sin(punchProgress * Math.PI.toFloat())
        val leftArmPitch = if (h.punchTimer > 0f && h.punchHand == 0) -90f * punchExtend else -swing
        val rightArmPitch = if (h.punchTimer > 0f && h.punchHand == 1) -90f * punchExtend else swing
        drawLocal(-0.44f, 1.16f, if (h.punchTimer > 0f && h.punchHand == 0) 0.38f * punchExtend else 0f, 0.22f, 0.68f, 0.24f, h.sleeveColor, pitch = leftArmPitch)
        val hasGun = h.id == sim.activeHeroId && sim.activeWeapon != com.example.game.WeaponType.FIST
        val rightPitch = if (hasGun) -82f else rightArmPitch
        val rightFwd = if (hasGun) 0.28f else if (h.punchTimer > 0f && h.punchHand == 1) 0.38f * punchExtend else 0f
        drawLocal(0.44f, 1.16f, rightFwd, 0.22f, 0.68f, 0.24f, h.sleeveColor, pitch = rightPitch)
        if (hasGun) {
            drawLocal(0.44f, 1.24f, 0.64f, 0.10f, 0.14f, 0.48f, Color.rgb(42, 46, 52))
        }

        drawLocal(0f, 1.88f, 0f, 0.62f, 0.62f, 0.56f, Color.rgb(228, 192, 168))
        drawLocal(0f, 2.15f, -0.02f, 0.65f, 0.18f, 0.60f, h.hairColor)
        drawLocal(0f, 1.92f, -0.26f, 0.64f, 0.54f, 0.12f, h.hairColor)
        // Curly blonde side curls / pigtails for Каріна (hero 3)
        if (h.id == 2) {
            drawLocal(-0.38f, 1.86f, -0.06f, 0.24f, 0.56f, 0.30f, h.hairColor)
            drawLocal(0.38f, 1.86f, -0.06f, 0.24f, 0.56f, 0.30f, h.hairColor)
            drawLocal(-0.40f, 1.56f, -0.10f, 0.22f, 0.34f, 0.26f, h.hairColor)
            drawLocal(0.40f, 1.56f, -0.10f, 0.22f, 0.34f, 0.26f, h.hairColor)
            drawLocal(0f, 1.58f, -0.26f, 0.54f, 0.34f, 0.14f, h.hairColor)
        }
        drawLocal(0f, 1.88f, 0.318f, 0.58f, 0.58f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = faceTex, unlit = true)

        if (h.id == sim.activeHeroId) {
            val bob = sin(sim.worldTime * 4.5f) * 0.1f
            val markerColor = when (h.id) {
                0 -> Color.rgb(255, 196, 24)
                1 -> Color.rgb(255, 94, 108)
                else -> Color.rgb(255, 126, 182)
            }
            drawLocal(0f, 2.65f + bob, 0f, 0.42f, 0.32f, 0.42f, markerColor, mesh = MeshPrimitives.cone, pitch = 180f, unlit = true)
        }
    }

    private fun drawParticles() {
        for (p in sim.snapshotParticles()) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawMesh(MeshPrimitives.cube, p.x, p.y, p.z, p.size * alpha, p.size * alpha, p.size * alpha, p.color, alpha = alpha * 0.85f, unlit = true)
        }
    }
}
