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
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

class DymerkaRenderer(
    private val context: Context,
    private val sim: GameSimulation,
    private val onHudUpdate: (GameHudState) -> Unit,
) : GLSurfaceView.Renderer {

    companion object {
        const val DEG_TO_RAD = (Math.PI / 180.0).toFloat()
        val CLEAR_GLASS_COLOR = Color.rgb(210, 236, 250)
    }

    private val shader = ShaderProgram()
    private val textures = TextureFactory(context)
    private val extraRenderer = DymerkaExtraRenderer(this, sim, textures)
    private val frameSnap = GameSimulation.RenderFrameSnapshot()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNanos = 0L
    private var hudTimer = 0f

    private var camFwdX = 0f
    private var camFwdZ = -1f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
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
            Matrix.perspectiveM(projMatrix, 0, 62f, aspect, 0.42f, 440f)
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

            val fdx = sim.camLookX - sim.camX
            val fdz = sim.camLookZ - sim.camZ
            val flen = hypot(fdx, fdz).coerceAtLeast(0.001f)
            camFwdX = fdx / flen
            camFwdZ = fdz / flen

            sim.fillRenderSnapshot(frameSnap, sim.camX, sim.camZ)

            val tod = sim.timeOfDay
            val nightFactor = when (tod) {
                TimeOfDay.DAY -> 0f
                TimeOfDay.SUNSET -> 0.22f
                TimeOfDay.NIGHT -> 1f
            }
            var skyTopR: Float; var skyTopG: Float; var skyTopB: Float
            var horR: Float; var horG: Float; var horB: Float
            when (tod) {
                TimeOfDay.SUNSET -> {
                    skyTopR = 0.24f; skyTopG = 0.34f; skyTopB = 0.58f
                    horR = 0.90f; horG = 0.68f; horB = 0.58f
                }
                TimeOfDay.DAY -> {
                    skyTopR = 0.38f; skyTopG = 0.64f; skyTopB = 0.90f
                    horR = 0.86f; horG = 0.93f; horB = 0.99f
                }
                TimeOfDay.NIGHT -> {
                    skyTopR = 0.04f; skyTopG = 0.07f; skyTopB = 0.16f
                    horR = 0.14f; horG = 0.20f; horB = 0.34f
                }
            }
            val blastFlash = sim.skyFlashIntensity.coerceIn(0f, 1f)
            if (blastFlash > 0.01f) {
                skyTopR = (skyTopR + blastFlash * 0.62f).coerceAtMost(1f)
                skyTopG = (skyTopG + blastFlash * 0.40f).coerceAtMost(1f)
                skyTopB = (skyTopB + blastFlash * 0.18f).coerceAtMost(1f)
                horR = (horR + blastFlash * 0.68f).coerceAtMost(1f)
                horG = (horG + blastFlash * 0.46f).coerceAtMost(1f)
                horB = (horB + blastFlash * 0.20f).coerceAtMost(1f)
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
                shader.set1f(shader.uUltraMode, if (sim.ultraGraphicsEnabled) 1f else 0f)
                shader.set3f(shader.uLightDir, 0.35f, 0.9f, 0.25f)
                shader.set3f(shader.uSkyAmbient, 0.64f, 0.64f, 0.68f)
                shader.set3f(shader.uGroundAmbient, 0.42f, 0.40f, 0.38f)
                shader.set3f(shader.uLightColor, 1.0f, 0.96f, 0.90f)

                extraRenderer.drawInteriorScene(interior, frameSnap)
                drawHeroes()
                extraRenderer.drawCats(frameSnap)
                extraRenderer.drawFirstPersonHandheld()
                drawBullets()
                drawParticles()
                return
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
            shader.set1f(shader.uUltraMode, if (sim.ultraGraphicsEnabled) 1f else 0f)

            when (tod) {
                TimeOfDay.SUNSET -> {
                    shader.set3f(shader.uLightDir, 0.72f, 0.34f, 0.55f)
                    shader.set3f(shader.uSkyAmbient, (0.58f + blastFlash * 0.38f).coerceAtMost(1f), (0.48f + blastFlash * 0.28f).coerceAtMost(1f), (0.58f + blastFlash * 0.14f).coerceAtMost(1f))
                    shader.set3f(shader.uGroundAmbient, 0.36f, 0.34f, 0.42f)
                    shader.set3f(shader.uLightColor, 1.0f, (0.80f + blastFlash * 0.18f).coerceAtMost(1f), (0.56f + blastFlash * 0.16f).coerceAtMost(1f))
                }
                TimeOfDay.DAY -> {
                    shader.set3f(shader.uLightDir, 0.45f, 0.86f, 0.35f)
                    shader.set3f(shader.uSkyAmbient, (0.62f + blastFlash * 0.30f).coerceAtMost(1f), (0.72f + blastFlash * 0.22f).coerceAtMost(1f), 0.86f)
                    shader.set3f(shader.uGroundAmbient, 0.46f, 0.50f, 0.56f)
                    shader.set3f(shader.uLightColor, 1.0f, 0.98f, 0.95f)
                }
                TimeOfDay.NIGHT -> {
                    shader.set3f(shader.uLightDir, -0.35f, 0.78f, 0.4f)
                    shader.set3f(shader.uSkyAmbient, (0.24f + blastFlash * 0.65f).coerceAtMost(1f), (0.34f + blastFlash * 0.45f).coerceAtMost(1f), (0.54f + blastFlash * 0.22f).coerceAtMost(1f))
                    shader.set3f(shader.uGroundAmbient, (0.14f + blastFlash * 0.40f).coerceAtMost(1f), (0.20f + blastFlash * 0.28f).coerceAtMost(1f), (0.32f + blastFlash * 0.15f).coerceAtMost(1f))
                    shader.set3f(shader.uLightColor, (0.62f + blastFlash * 0.38f).coerceAtMost(1f), (0.76f + blastFlash * 0.18f).coerceAtMost(1f), 1.0f)
                }
            }

            drawSkyDome()
            extraRenderer.drawAuroraBorealis()
            drawGroundAndRoads()
            drawZebraCrossings()
            drawWheatFields()
            drawFootballPitch()
            drawLakeAndPier()
            extraRenderer.drawTrainPlatforms()
            if (sim.trainCarMode != com.example.game.TrainCarMode.NONE &&
                sim.cameraMode == CameraMode.FIRST_PERSON &&
                sim.phase == GamePhase.PLAYING
            ) {
                drawRailwayTrackBedOnly()
                extraRenderer.drawTrainInterior(sim.trainCarMode)
            } else {
                drawRailwayAndTrain()
            }
            drawBuildings()
            drawBusStops()
            drawProps()
            drawCentralFlags()
            extraRenderer.drawChristmasTree()
            extraRenderer.drawWinterFairAndIceRink()
            drawRamps()
            drawTrees()
            drawLamps()
            extraRenderer.drawElectricPowerLines()
            extraRenderer.drawPowerPlant()
            extraRenderer.drawPpoBatteries()
            drawGasPads()
            drawBankPad()
            drawSavePoint()
            drawPickups()
            extraRenderer.drawBribeStars(frameSnap)
            extraRenderer.drawDroppedLoot(frameSnap)
            drawCoins()
            extraRenderer.drawWinterGiftsAndFireworks(frameSnap)
            extraRenderer.drawGoldenAirdrop(frameSnap)
            drawMissionBeacons()
            drawNpcs()
            extraRenderer.drawCats(frameSnap)
            drawOfficers()
            drawVehicles()
            drawHeroes()
            extraRenderer.drawFirstPersonHandheld()
            drawBullets()
            extraRenderer.drawAirThreatsAndInterceptors(frameSnap)
            drawParticles()
            extraRenderer.drawSnowfall()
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

        shader.setBlend(alpha < 0.999f)
        shader.setMat4(shader.uModelMatrix, modelMatrix)
        shader.setMat4(shader.uMvpMatrix, mvpMatrix)

        if (shader.lastUvScaleX != uvScaleX || shader.lastUvScaleY != uvScaleY) {
            shader.lastUvScaleX = uvScaleX
            shader.lastUvScaleY = uvScaleY
            shader.set2f(shader.uUvScale, uvScaleX, uvScaleY)
        }
        if (shader.lastUvOffsetX != uvOffsetX || shader.lastUvOffsetY != uvOffsetY) {
            shader.lastUvOffsetX = uvOffsetX
            shader.lastUvOffsetY = uvOffsetY
            shader.set2f(shader.uUvOffset, uvOffsetX, uvOffsetY)
        }

        shader.set4f(
            shader.uColor,
            Color.red(color) * (1f / 255f),
            Color.green(color) * (1f / 255f),
            Color.blue(color) * (1f / 255f),
            alpha,
        )

        val unlitF = if (unlit) 1f else 0f
        if (shader.lastUnlit != unlitF) {
            shader.lastUnlit = unlitF
            shader.set1f(shader.uUnlit, unlitF)
        }
        if (shader.lastShaderMode != shaderMode) {
            shader.lastShaderMode = shaderMode
            shader.set1f(shader.uShaderMode, shaderMode)
        }
        if (shader.lastSpecular != specular) {
            shader.lastSpecular = specular
            shader.set1f(shader.uSpecular, specular)
        }

        if (textureId != 0) {
            if (shader.lastTextureId != textureId) {
                shader.lastTextureId = textureId
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            }
            if (shader.lastUseTexture != 1f) {
                shader.lastUseTexture = 1f
                shader.set1f(shader.uUseTexture, 1f)
            }
        } else {
            if (shader.lastUseTexture != 0f) {
                shader.lastUseTexture = 0f
                shader.set1f(shader.uUseTexture, 0f)
            }
        }
        mesh.draw(shader)
    }

    private fun drawSkyDome() {
        GLES20.glDepthMask(false)
        drawMesh(MeshPrimitives.sphereLow, sim.camX, sim.camY, sim.camZ, 300f, 300f, 300f, Color.WHITE, unlit = true, shaderMode = 4f)
        GLES20.glDepthMask(true)
    }

    private fun wrapFrac(v: Float): Float {
        val f = v - floor(v.toDouble()).toFloat()
        return if (f < 0f) f + 1f else f
    }

    private fun drawGroundAndRoads() {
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
        val roads = DymerkaWorldData.roads
        for (i in 0 until roads.size) {
            val r = roads[i]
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
            val y = when {
                r.isSidewalk -> 0.015f
                r.horizontal -> 0.040f
                else -> 0.052f
            }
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

    private fun drawZebraCrossings() {
        val crossings = DymerkaWorldData.zebraCrossings
        val stripeCol = Color.rgb(246, 250, 255)
        val beaconCol = Color.rgb(255, 206, 36)
        for (i in 0 until crossings.size) {
            val z = crossings[i]
            val radius = maxOf(z.halfW, z.halfD) + 6f
            if (!isVisible(z.x, z.z, 210f, radius)) continue
            if (z.acrossZRoad) {
                var sx = -z.halfW + 0.9f
                val limit = z.halfW - 0.6f
                while (sx <= limit) {
                    drawMesh(
                        MeshPrimitives.flatQuad,
                        z.x + sx, 0.068f, z.z,
                        0.82f, 1f, z.halfD * 1.76f,
                        stripeCol,
                        specular = 0.12f,
                    )
                    sx += 1.75f
                }
                drawMesh(MeshPrimitives.cube, z.x, 0.072f, z.z - z.halfD - 0.25f, 0.9f, 0.04f, 0.32f, beaconCol, unlit = true)
                drawMesh(MeshPrimitives.cube, z.x, 0.072f, z.z + z.halfD + 0.25f, 0.9f, 0.04f, 0.32f, beaconCol, unlit = true)
            } else {
                var sz = -z.halfD + 0.9f
                val limit = z.halfD - 0.6f
                while (sz <= limit) {
                    drawMesh(
                        MeshPrimitives.flatQuad,
                        z.x, 0.068f, z.z + sz,
                        z.halfW * 1.76f, 1f, 0.82f,
                        stripeCol,
                        specular = 0.12f,
                    )
                    sz += 1.75f
                }
                drawMesh(MeshPrimitives.cube, z.x - z.halfW - 0.25f, 0.072f, z.z, 0.32f, 0.04f, 0.9f, beaconCol, unlit = true)
                drawMesh(MeshPrimitives.cube, z.x + z.halfW + 0.25f, 0.072f, z.z, 0.32f, 0.04f, 0.9f, beaconCol, unlit = true)
            }
        }
    }

    private fun drawWheatFields() {
        val fields = DymerkaWorldData.wheatFields
        for (i in 0 until fields.size) {
            val wf = fields[i]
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
        for (i in 0..1) {
            val dx = if (i == 0) -10.5f else 10.5f
            drawMesh(MeshPrimitives.cube, px + dx, 1.1f, pz - 1.8f, 0.18f, 2.2f, 0.18f, Color.WHITE)
            drawMesh(MeshPrimitives.cube, px + dx, 1.1f, pz + 1.8f, 0.18f, 2.2f, 0.18f, Color.WHITE)
            drawMesh(MeshPrimitives.cube, px + dx, 2.2f, pz, 0.18f, 0.18f, 3.8f, Color.WHITE)
        }
    }

    private fun drawLakeAndPier() {
        // Zero water — render Kyiv Maidan Nezalezhnosti Independence Monument when in Kyiv!
        val mx = -8400f
        val mz = -40f
        if (isVisible(mx, mz, 260f, 40f)) {
            // Circular stone plaza podium + stepped base
            drawMesh(MeshPrimitives.cylinder, mx, 0.35f, mz, 14f, 0.7f, 14f, Color.rgb(212, 206, 194))
            drawMesh(MeshPrimitives.cylinder, mx, 1.35f, mz, 9.2f, 1.6f, 9.2f, Color.rgb(228, 224, 214))
            // Classical white & blue-accented base building
            drawMesh(MeshPrimitives.cube, mx, 4.2f, mz, 6.4f, 4.8f, 6.4f, Color.rgb(244, 242, 236))
            drawMesh(MeshPrimitives.cube, mx, 6.7f, mz, 6.8f, 0.55f, 6.8f, Color.rgb(0, 91, 187))
            // Tall soaring white marble Independence Column
            drawMesh(MeshPrimitives.cylinder, mx, 17.5f, mz, 2.2f, 22.0f, 2.2f, Color.rgb(248, 248, 252), specular = 0.35f)
            // Golden capital crown & Berehynia golden statue figure on top
            drawMesh(MeshPrimitives.cylinder, mx, 28.8f, mz, 3.2f, 1.2f, 3.2f, Color.rgb(255, 214, 48), unlit = true)
            drawMesh(MeshPrimitives.sphereLow, mx, 30.8f, mz, 1.8f, 2.8f, 1.8f, Color.rgb(255, 222, 72), unlit = true)
            drawMesh(MeshPrimitives.cube, mx, 32.1f, mz, 3.6f, 0.35f, 0.45f, Color.rgb(255, 214, 42), unlit = true)
            // Ukrainian flag flying beside Maidan Monument
            drawMesh(MeshPrimitives.cylinder, mx + 9.5f, 7.0f, mz + 4f, 0.22f, 14f, 0.22f, Color.rgb(220, 224, 232))
            drawMesh(MeshPrimitives.cube, mx + 11.4f, 12.6f, mz + 4f, 3.6f, 2.2f, 0.12f, Color.WHITE, textureId = textures.flagUa, unlit = true)
        }

        // Dry East Park lawn + flowerbed where the old lake used to be (no water!)
        val lx = DymerkaWorldData.LAKE_X
        val lz = DymerkaWorldData.LAKE_Z
        if (!isVisible(lx, lz, 240f, 24f)) return
        drawMesh(MeshPrimitives.flatQuad, lx, 0.03f, lz, 28f, 1f, 22f, Color.rgb(72, 152, 68))
        drawMesh(MeshPrimitives.cylinder, lx, 0.32f, lz, 5.2f, 0.64f, 5.2f, Color.rgb(198, 192, 182))
        drawMesh(MeshPrimitives.sphereLow, lx, 0.85f, lz, 3.6f, 1.1f, 3.6f, Color.rgb(255, 208, 48))
        drawMesh(MeshPrimitives.sphereLow, lx - 1.2f, 0.92f, lz + 0.8f, 1.4f, 0.9f, 1.4f, Color.rgb(255, 92, 118))
    }

    private fun drawBusStops() {
        val stops = DymerkaWorldData.busStops
        for (i in 0 until stops.size) {
            val stop = stops[i]
            val bx = stop.first
            val bz = stop.second
            if (!isVisible(bx, bz, 190f, 12f)) continue
            val yawDeg = when {
                abs(bx) in 10.0f..13.5f -> if (bx < 0f) 90f else -90f
                abs(bx) in 73.0f..78.0f -> if (bx < 0f) 90f else -90f
                bz > 67f || bz > 8f && bz < 15f -> 180f
                else -> 0f
            }
            val rad = yawDeg * DEG_TO_RAD
            val sinY = sin(rad)
            val cosY = cos(rad)
            fun sLoc(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, tex: Int = 0, unlit: Boolean = false, mesh: MeshBuffer = MeshPrimitives.cube) {
                val wx = bx + lx * cosY + lz * sinY
                val wz = bz - lx * sinY + lz * cosY
                drawMesh(mesh, wx, ly, wz, sx, sy, sz, col, yaw = yawDeg, textureId = tex, unlit = unlit)
            }
            sLoc(0f, 1.4f, 0f, 4.4f, 2.8f, 0.22f, Color.rgb(66, 84, 112))
            sLoc(0f, 2.85f, 0.9f, 4.8f, 0.18f, 2.2f, Color.rgb(24, 62, 128))
            sLoc(0f, 3.00f, 0.9f, 4.9f, 0.10f, 2.25f, Color.rgb(242, 248, 255))
            sLoc(0f, 0.45f, 0.52f, 2.8f, 0.16f, 0.55f, Color.rgb(156, 102, 54))
            sLoc(0f, 2.15f, 0.15f, 4.2f, 1.25f, 1f, Color.WHITE, tex = textures.signBusStop, unlit = true, mesh = MeshPrimitives.frontFaceQuad)
            // Roadside glowing yellow bus stop post ("А")
            sLoc(2.6f, 1.65f, 0.5f, 0.14f, 3.3f, 0.14f, Color.rgb(255, 204, 24), mesh = MeshPrimitives.cylinder)
            sLoc(2.6f, 3.25f, 0.5f, 0.55f, 0.65f, 0.12f, Color.rgb(42, 148, 255), unlit = true)
        }
    }

    private fun drawProps() {
        val props = DymerkaWorldData.props
        for (i in 0 until props.size) {
            val p = props[i]
            if (!isVisible(p.x, p.z, 175f, 12f)) continue
            drawProp(p)
        }
    }

    private fun drawProp(p: WorldProp) {
        val rad = p.yaw * DEG_TO_RAD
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
            PropKind.TRANSFORMER -> {
                // Concrete pad + ribbed steel Ukrainian substation enclosure + ceramic insulators + caution stripe
                pLocal(0f, 0.16f, 0f, 3.6f, 0.32f, 2.6f, Color.rgb(142, 148, 156))
                pLocal(0f, 1.35f, 0f, 2.6f, 2.1f, 1.8f, Color.rgb(74, 88, 98))
                pLocal(0f, 2.25f, 0f, 2.75f, 0.22f, 1.95f, Color.rgb(255, 204, 24), unlit = true)
                pLocal(0f, 1.45f, 0.94f, 0.55f, 0.55f, 0.08f, Color.rgb(255, 204, 24), unlit = true)
                // High-voltage cooling fins & insulators on top
                pLocal(-0.85f, 2.78f, 0f, 0.22f, 0.72f, 0.22f, Color.rgb(184, 152, 118), mesh = MeshPrimitives.cylinder)
                pLocal(0f, 2.78f, 0f, 0.22f, 0.72f, 0.22f, Color.rgb(184, 152, 118), mesh = MeshPrimitives.cylinder)
                pLocal(0.85f, 2.78f, 0f, 0.22f, 0.72f, 0.22f, Color.rgb(184, 152, 118), mesh = MeshPrimitives.cylinder)
                // Snow cap on transformer roof
                pLocal(0f, 2.44f, 0f, 2.66f, 0.10f, 1.86f, Color.rgb(242, 248, 255))
                // Periodic crisp cyan-yellow electric arc spark above insulators
                val sparkPulse = sin(sim.worldTime * 11.5f + p.x * 0.13f)
                if (sparkPulse > 0.86f) {
                    pLocal(0f, 3.24f, 0f, 0.42f, 0.42f, 0.42f, Color.rgb(122, 224, 255), unlit = true)
                    pLocal(-0.22f, 3.16f, 0.08f, 0.18f, 0.46f, 0.18f, Color.rgb(255, 244, 132), unlit = true)
                }
                // Feeder pole rising to power wire with cross-arm & black cables
                pLocal(1.45f, 3.2f, -0.6f, 0.22f, 6.4f, 0.22f, Color.rgb(78, 84, 94), mesh = MeshPrimitives.cylinder)
                pLocal(1.45f, 6.1f, -0.6f, 0.18f, 0.18f, 2.2f, Color.rgb(58, 64, 74))
                pLocal(0.85f, 4.7f, -0.3f, 0.07f, 3.4f, 0.07f, Color.rgb(16, 18, 22), unlit = true)
            }
        }
    }

    private fun drawRailwayTrackBedOnly() {
        val z = DymerkaWorldData.RAIL_Z
        if (abs(z - sim.camZ) > 260f) return
        drawMesh(MeshPrimitives.flatQuad, sim.camX, 0.068f, z, 560f, 1f, 7f, Color.rgb(138, 138, 142))
        drawMesh(MeshPrimitives.cube, sim.camX, 0.17f, z - 1.2f, 560f, 0.18f, 0.22f, Color.rgb(168, 174, 184), specular = 0.5f)
        drawMesh(MeshPrimitives.cube, sim.camX, 0.17f, z + 1.2f, 560f, 0.18f, 0.22f, Color.rgb(168, 174, 184), specular = 0.5f)

        val blackWire = Color.rgb(16, 18, 22)
        // Overhead BLACK contact wire (провод) directly touching train pantograph at y = 4.5f
        drawMesh(MeshPrimitives.cube, sim.camX, 4.50f, z, 560f, 0.09f, 0.09f, blackWire, unlit = true)
        // Upper BLACK messenger/carrier wire at y = 5.20f
        drawMesh(MeshPrimitives.cube, sim.camX, 5.20f, z, 560f, 0.07f, 0.07f, blackWire, unlit = true)
        // Side feeder BLACK power lines connecting the railway poles
        drawMesh(MeshPrimitives.cube, sim.camX, 5.55f, z - 3.6f, 560f, 0.065f, 0.065f, blackWire, unlit = true)
        drawMesh(MeshPrimitives.cube, sim.camX, 5.55f, z + 3.6f, 560f, 0.065f, 0.065f, blackWire, unlit = true)

        // Utility poles (стовби), black cantilever brackets, droppers, and transformers every 24m
        val startX = (sim.camX - 250f).toInt()
        val endX = (sim.camX + 250f).toInt()
        val alignedStart = startX - (startX % 24)
        for (px in alignedStart..endX step 24) {
            val fx = px.toFloat()
            // Tall poles on both sides of the rail
            drawMesh(MeshPrimitives.cylinder, fx, 3.0f, z - 3.8f, 0.26f, 6.0f, 0.26f, Color.rgb(88, 94, 102))
            drawMesh(MeshPrimitives.cylinder, fx, 3.0f, z + 3.8f, 0.26f, 6.0f, 0.26f, Color.rgb(88, 94, 102))
            // Overhead black cross-bridge arm holding both contact & messenger wires cleanly
            drawMesh(MeshPrimitives.cube, fx, 5.26f, z, 0.16f, 0.16f, 7.8f, blackWire, unlit = true)
            drawMesh(MeshPrimitives.cube, fx, 4.56f, z - 1.9f, 0.11f, 0.11f, 3.9f, blackWire, unlit = true)
            // Vertical black insulators & droppers between poles
            drawMesh(MeshPrimitives.cube, fx, 4.86f, z, 0.12f, 0.72f, 0.12f, blackWire, unlit = true)
            drawMesh(MeshPrimitives.cube, fx + 8f, 4.85f, z, 0.05f, 0.70f, 0.05f, blackWire, unlit = true)
            drawMesh(MeshPrimitives.cube, fx + 16f, 4.85f, z, 0.05f, 0.70f, 0.05f, blackWire, unlit = true)
            // Transformer box on every 3rd pole with ceramic bushings + electric warning stripe
            if (px % 72 == 0) {
                drawMesh(MeshPrimitives.cube, fx, 4.1f, z - 3.8f, 0.78f, 0.96f, 0.86f, Color.rgb(64, 72, 82))
                drawMesh(MeshPrimitives.cube, fx, 4.52f, z - 3.8f, 0.82f, 0.12f, 0.90f, Color.rgb(255, 204, 24), unlit = true)
                drawMesh(MeshPrimitives.cylinder, fx + 0.35f, 4.7f, z - 3.8f, 0.16f, 0.45f, 0.16f, Color.rgb(198, 162, 124))
                drawMesh(MeshPrimitives.cube, fx, 5.05f, z - 3.7f, 0.06f, 0.95f, 0.06f, blackWire, unlit = true)
            }
        }
    }

    private fun drawRailwayAndTrain() {
        val z = DymerkaWorldData.RAIL_Z
        if (abs(z - sim.camZ) > 260f) return
        drawRailwayTrackBedOnly()

        if (abs(sim.trainX - sim.camX) > 260f) return
        val doorShift = sim.trainDoorOpen * 1.15f
        val seats = sim.trainPassengerSeats
        val passengerColors = intArrayOf(
            Color.rgb(218, 62, 72), Color.rgb(42, 134, 218), Color.rgb(232, 184, 46),
            Color.rgb(52, 178, 112), Color.rgb(168, 88, 212), Color.rgb(232, 122, 48),
        )
        for (i in 0 until 4) {
            val cx = sim.trainX - i * 15.5f
            // Bogies / steel wheels on rails
            for (wxOff in listOf(-4.8f, 4.8f)) {
                drawMesh(MeshPrimitives.cube, cx + wxOff, 0.42f, z, 2.2f, 0.42f, 2.6f, Color.rgb(38, 42, 48))
                drawMesh(MeshPrimitives.cylinder, cx + wxOff - 0.7f, 0.36f, z - 1.2f, 0.65f, 0.22f, 0.65f, Color.rgb(54, 60, 68), pitch = 90f)
                drawMesh(MeshPrimitives.cylinder, cx + wxOff + 0.7f, 0.36f, z - 1.2f, 0.65f, 0.22f, 0.65f, Color.rgb(54, 60, 68), pitch = 90f)
                drawMesh(MeshPrimitives.cylinder, cx + wxOff - 0.7f, 0.36f, z + 1.2f, 0.65f, 0.22f, 0.65f, Color.rgb(54, 60, 68), pitch = 90f)
                drawMesh(MeshPrimitives.cylinder, cx + wxOff + 0.7f, 0.36f, z + 1.2f, 0.65f, 0.22f, 0.65f, Color.rgb(54, 60, 68), pitch = 90f)
            }
            // Floor, roof, lower body & blue/yellow Ukrainian Railways livery
            drawMesh(MeshPrimitives.cube, cx, 0.92f, z, 14f, 1.15f, 3.1f, Color.rgb(222, 232, 244), shaderMode = 2f, specular = 0.45f)
            drawMesh(MeshPrimitives.cube, cx, 1.55f, z, 14.08f, 0.35f, 3.16f, Color.rgb(0, 91, 187))
            drawMesh(MeshPrimitives.cube, cx, 1.15f, z, 14.08f, 0.24f, 3.16f, Color.rgb(255, 213, 0))
            drawMesh(MeshPrimitives.cube, cx, 3.45f, z, 14.0f, 0.38f, 3.10f, Color.rgb(88, 96, 108))
            // Crisp painted UZ livery side panels
            if (textures.trainSideUz != 0) {
                drawMesh(MeshPrimitives.frontFaceQuad, cx, 1.48f, z - 1.59f, 13.8f, 0.92f, 1f, Color.WHITE, yaw = 180f, textureId = textures.trainSideUz, shaderMode = 2f, specular = 0.35f)
                drawMesh(MeshPrimitives.frontFaceQuad, cx, 1.48f, z + 1.59f, 13.8f, 0.92f, 1f, Color.WHITE, textureId = textures.trainSideUz, shaderMode = 2f, specular = 0.35f)
            }
            // End bulkheads + upper window lintel
            drawMesh(MeshPrimitives.cube, cx - 6.85f, 2.38f, z, 0.32f, 1.9f, 3.08f, Color.rgb(212, 224, 238))
            drawMesh(MeshPrimitives.cube, cx + 6.85f, 2.38f, z, 0.32f, 1.9f, 3.08f, Color.rgb(212, 224, 238))
            drawMesh(MeshPrimitives.cube, cx, 3.18f, z, 13.8f, 0.32f, 3.08f, Color.rgb(218, 228, 242))
            // Inter-car rubber gangway accordion connector
            if (i < 3) {
                drawMesh(MeshPrimitives.cube, cx - 7.75f, 2.1f, z, 1.5f, 2.1f, 2.1f, Color.rgb(42, 46, 52))
            }
            // Side window pillars + visible interior seats + random seated passengers
            for (slotIdx in 0..4) {
                val px = -4 + slotIdx * 2
                val sx = cx + px * 1.1f
                drawMesh(MeshPrimitives.cube, sx, 2.38f, z - 1.48f, 0.26f, 1.5f, 0.14f, Color.rgb(218, 228, 242))
                drawMesh(MeshPrimitives.cube, sx, 2.38f, z + 1.48f, 0.26f, 1.5f, 0.14f, Color.rgb(218, 228, 242))
                drawMesh(MeshPrimitives.cube, sx, 1.65f, z - 0.95f, 0.95f, 0.45f, 0.65f, Color.rgb(28, 96, 184))
                drawMesh(MeshPrimitives.cube, sx, 1.65f, z + 0.95f, 0.95f, 0.45f, 0.65f, Color.rgb(28, 96, 184))
                // Seated passenger figures visible through clear windows
                val seatBase = (i * 8 + slotIdx) % seats.size
                if (seats[seatBase]) {
                    drawMesh(MeshPrimitives.cube, sx, 2.08f, z - 0.90f, 0.42f, 0.48f, 0.36f, passengerColors[(i + slotIdx) % passengerColors.size])
                    drawMesh(MeshPrimitives.cube, sx, 2.50f, z - 0.90f, 0.32f, 0.32f, 0.32f, Color.rgb(234, 196, 170))
                }
                val seatOpp = (i * 8 + slotIdx + 3) % seats.size
                if (seats[seatOpp]) {
                    drawMesh(MeshPrimitives.cube, sx, 2.08f, z + 0.90f, 0.42f, 0.48f, 0.36f, passengerColors[(i + slotIdx + 2) % passengerColors.size])
                    drawMesh(MeshPrimitives.cube, sx, 2.50f, z + 0.90f, 0.32f, 0.32f, 0.32f, Color.rgb(234, 196, 170))
                }
            }
            // Roof pantograph touching the overhead catenary wire at y = 4.5f on motor cars (0 and 2)
            if (i == 0 || i == 2) {
                drawMesh(MeshPrimitives.cube, cx, 3.68f, z, 2.4f, 0.14f, 1.2f, Color.rgb(62, 68, 76))
                drawMesh(MeshPrimitives.cube, cx - 0.55f, 4.08f, z, 0.10f, 0.85f, 0.10f, Color.rgb(218, 62, 52), roll = 32f)
                drawMesh(MeshPrimitives.cube, cx + 0.55f, 4.08f, z, 0.10f, 0.85f, 0.10f, Color.rgb(218, 62, 52), roll = -32f)
                drawMesh(MeshPrimitives.cube, cx, 4.46f, z, 1.8f, 0.08f, 1.45f, Color.rgb(245, 208, 42), unlit = true)
            }
            // Animated sliding passenger doors on both sides
            drawMesh(MeshPrimitives.cube, cx - 5.2f + doorShift, 2.15f, z - 1.56f, 1.05f, 2.15f, 0.14f, Color.rgb(255, 204, 24))
            drawMesh(MeshPrimitives.cube, cx + 5.2f - doorShift, 2.15f, z - 1.56f, 1.05f, 2.15f, 0.14f, Color.rgb(255, 204, 24))
            drawMesh(MeshPrimitives.cube, cx - 5.2f + doorShift, 2.15f, z + 1.56f, 1.05f, 2.15f, 0.14f, Color.rgb(255, 204, 24))
            drawMesh(MeshPrimitives.cube, cx + 5.2f - doorShift, 2.15f, z + 1.56f, 1.05f, 2.15f, 0.14f, Color.rgb(255, 204, 24))

            // Front locomotive Driver's Cab (Car 0) with nose, console & machinist + clear windshield
            if (i == 0) {
                drawMesh(MeshPrimitives.cube, cx + 7.12f, 1.52f, z, 0.45f, 0.85f, 2.95f, Color.rgb(0, 91, 187))
                drawMesh(MeshPrimitives.cube, cx + 7.36f, 1.42f, z, 0.18f, 0.52f, 1.0f, Color.rgb(255, 242, 172), unlit = true)
                drawMesh(MeshPrimitives.cube, cx + 6.35f, 1.78f, z, 0.65f, 0.36f, 2.2f, Color.rgb(28, 32, 40))
                // Machinist inside cab
                drawMesh(MeshPrimitives.cube, cx + 5.35f, 2.02f, z, 0.42f, 0.56f, 0.46f, Color.rgb(24, 52, 114))
                drawMesh(MeshPrimitives.cube, cx + 5.35f, 2.48f, z, 0.38f, 0.38f, 0.38f, Color.rgb(232, 194, 166))
                drawMesh(MeshPrimitives.frontFaceQuad, cx + 5.548f, 2.48f, z, 0.36f, 0.36f, 1f, Color.WHITE, yaw = 90f, textureId = textures.npcFaceOfficer, unlit = true)
                drawMesh(MeshPrimitives.cube, cx + 5.35f, 2.72f, z, 0.44f, 0.14f, 0.44f, Color.rgb(24, 52, 114))
            }

            // Clear untinted train glass windows
            GLES20.glDepthMask(false)
            drawMesh(MeshPrimitives.cube, cx, 2.42f, z, 13.4f, 1.38f, 2.94f, CLEAR_GLASS_COLOR, specular = 0.98f, alpha = 0.19f)
            GLES20.glDepthMask(true)
        }
    }

    private fun drawBuildings() {
        val buildings = DymerkaWorldData.buildings
        for (i in 0 until buildings.size) {
            val b = buildings[i]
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
                for (i in 0..1) {
                    val dx = if (i == 0) -5.2f else 5.2f
                    drawMesh(MeshPrimitives.cylinder, b.x + dx, b.height + 1.0f, b.z + 2.5f, 2.4f, 2.0f, 2.4f, Color.rgb(250, 248, 242))
                    drawMesh(MeshPrimitives.sphereLow, b.x + dx, b.height + 2.6f, b.z + 2.5f, 2.8f, 2.6f, 2.8f, b.roofColor, shaderMode = 2f, specular = 1.0f)
                }
            }
            BuildingKind.GAS_STATION -> {
                drawMesh(MeshPrimitives.cube, b.x, 4.8f, b.z - 10f, 14f, 0.7f, 10f, Color.rgb(22, 134, 222), shaderMode = 2f, specular = 0.5f)
                drawMesh(MeshPrimitives.cube, b.x, 5.2f, b.z - 10f, 14.2f, 0.3f, 10.2f, Color.rgb(255, 208, 32), unlit = sim.timeOfDay == TimeOfDay.NIGHT)
                val postCol = Color.rgb(236, 240, 246)
                drawMesh(MeshPrimitives.cube, b.x - 5.2f, 2.4f, b.z - 13.6f, 0.6f, 4.8f, 0.6f, postCol)
                drawMesh(MeshPrimitives.cube, b.x + 5.2f, 2.4f, b.z - 13.6f, 0.6f, 4.8f, 0.6f, postCol)
                drawMesh(MeshPrimitives.cube, b.x - 5.2f, 2.4f, b.z - 6.4f, 0.6f, 4.8f, 0.6f, postCol)
                drawMesh(MeshPrimitives.cube, b.x + 5.2f, 2.4f, b.z - 6.4f, 0.6f, 4.8f, 0.6f, postCol)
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
            BuildingKind.TECH_SHOP -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.45f, b.z, w + 0.8f, 0.9f, d + 0.8f, b.roofColor)
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.92f, b.z, w + 0.86f, 0.18f, d + 0.86f, Color.rgb(52, 210, 255), unlit = true)
                drawMesh(MeshPrimitives.cube, b.x - 3.6f, 1.85f, b.z + b.halfD + 0.08f, 3.8f, 2.2f, 0.10f, Color.rgb(122, 216, 255), unlit = true)
                drawMesh(MeshPrimitives.cube, b.x + 3.6f, 1.85f, b.z + b.halfD + 0.08f, 3.8f, 2.2f, 0.10f, Color.rgb(122, 216, 255), unlit = true)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.95f, b.z + b.halfD + 0.20f, 11.6f, 3.1f, 1f, Color.WHITE, textureId = textures.signTech, unlit = true)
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
            BuildingKind.SHAWARMA -> {
                // Dark stone foundation plinth + warm timber corner trim beams
                drawMesh(MeshPrimitives.cube, b.x, 0.35f, b.z, w + 0.5f, 0.7f, d + 0.5f, Color.rgb(66, 60, 56))
                val trimCol = Color.rgb(86, 52, 30)
                for (sx in -1..1 step 2) {
                    for (sz in -1..1 step 2) {
                        drawMesh(MeshPrimitives.cube, b.x + sx * (b.halfW + 0.04f), b.height * 0.5f, b.z + sz * (b.halfD + 0.04f), 0.34f, b.height, 0.34f, trimCol)
                    }
                }
                // Warm wood-slat accent band around midsection
                drawMesh(MeshPrimitives.cube, b.x, 2.35f, b.z - b.halfD - 0.08f, w + 0.1f, 0.28f, 0.18f, Color.rgb(168, 86, 32))
                // Tall angled gabled roof + fluffy snow cap + chimney vent pipe
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.55f, b.z, w + 1.4f, 3.1f, d + 1.4f, b.roofColor)
                drawMesh(MeshPrimitives.cube, b.x, b.height + 2.95f, b.z, w * 0.88f, 0.28f, d * 0.82f, Color.rgb(242, 248, 255))
                drawMesh(MeshPrimitives.cylinder, b.x + b.halfW * 0.45f, b.height + 3.55f, b.z + 1.2f, 0.58f, 1.9f, 0.58f, Color.rgb(92, 98, 108))
                drawMesh(MeshPrimitives.cylinder, b.x + b.halfW * 0.45f, b.height + 4.55f, b.z + 1.2f, 0.86f, 0.18f, 0.86f, Color.rgb(196, 204, 214))

                // Striped burgundy/orange canopy awning + warm LED under-strip + steel posts
                val awningZ = b.z - b.halfD - 1.5f
                drawMesh(MeshPrimitives.cube, b.x, 3.25f, awningZ, w + 0.8f, 0.24f, 3.0f, Color.rgb(208, 62, 24), pitch = 8f)
                for (si in -2..2 step 2) {
                    drawMesh(MeshPrimitives.cube, b.x + si * 2.1f, 3.30f, awningZ, 1.25f, 0.26f, 3.05f, Color.rgb(248, 186, 56), pitch = 8f)
                }
                drawMesh(MeshPrimitives.cube, b.x, 3.02f, b.z - b.halfD - 0.55f, w * 0.92f, 0.10f, 0.16f, Color.rgb(255, 224, 128), unlit = true)
                for (px in -1..1 step 2) {
                    drawMesh(MeshPrimitives.cylinder, b.x + px * (b.halfW - 0.4f), 1.55f, b.z - b.halfD - 2.75f, 0.18f, 3.1f, 0.18f, Color.rgb(44, 48, 56))
                }

                // Cozy wooden winter terrace deck + 2 outdoor bistro tables with glowing lanterns
                drawMesh(MeshPrimitives.cube, b.x, 0.10f, b.z - b.halfD - 1.85f, w + 1.2f, 0.20f, 3.8f, Color.rgb(128, 84, 48))
                for (side in -1..1 step 2) {
                    val tx = b.x + side * (b.halfW - 2.0f)
                    val tz = b.z - b.halfD - 2.05f
                    drawMesh(MeshPrimitives.cylinder, tx, 0.52f, tz, 0.16f, 0.85f, 0.16f, Color.rgb(52, 56, 64))
                    drawMesh(MeshPrimitives.cylinder, tx, 0.96f, tz, 1.15f, 0.10f, 1.15f, Color.rgb(176, 118, 66))
                    drawMesh(MeshPrimitives.cube, tx, 1.14f, tz, 0.20f, 0.22f, 0.20f, Color.rgb(255, 212, 92), unlit = true)
                }

                // Glowing glass ordering window + bright illuminated front & roof signboard
                drawMesh(MeshPrimitives.cube, b.x, 1.85f, b.z - b.halfD - 0.08f, 5.4f, 1.75f, 0.12f, Color.rgb(255, 218, 146), unlit = true)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.55f, b.z - b.halfD - 0.22f, 11.2f, 3.0f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signShawarma, unlit = true)
                // Illuminated double-sided roof pylon sign visible from the boulevard
                drawMesh(MeshPrimitives.cube, b.x, b.height + 3.45f, b.z - b.halfD + 0.4f, 6.2f, 1.45f, 0.30f, Color.rgb(42, 24, 18))
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height + 3.45f, b.z - b.halfD + 0.22f, 5.9f, 1.32f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signShawarma, unlit = true)
            }
            BuildingKind.STATION -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.4f, b.z, w + 1.4f, 2.8f, d + 1.4f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.6f, b.z - b.halfD - 0.18f, 12f, 3.4f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signStation, unlit = true)
            }
            BuildingKind.BANK -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.55f, b.z, w + 1.2f, 1.1f, d + 1.2f, b.roofColor)
                drawMesh(MeshPrimitives.cube, b.x, b.height + 1.25f, b.z, w * 0.8f, 0.35f, d * 0.8f, Color.rgb(255, 208, 38), shaderMode = 2f, specular = 0.9f)
                val colColor = Color.rgb(246, 242, 232)
                for (i in 0..3) {
                    val cx = when (i) { 0 -> -7.6f; 1 -> -3.8f; 2 -> 3.8f; else -> 7.6f }
                    drawMesh(MeshPrimitives.cylinder, b.x + cx, b.height * 0.45f, b.z - b.halfD - 0.55f, 0.78f, b.height * 0.9f, 0.78f, colColor)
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
                // Cozy winter brick chimney + rising warm smoke wisps
                val chX = b.x + b.halfW * 0.48f
                val chZ = b.z - b.halfD * 0.28f
                drawMesh(MeshPrimitives.cube, chX, b.height + 3.2f, chZ, 0.95f, 2.2f, 0.95f, Color.rgb(142, 68, 52))
                drawMesh(MeshPrimitives.cube, chX, b.height + 4.3f, chZ, 1.15f, 0.22f, 1.15f, Color.rgb(240, 246, 255))
                for (si in 0 until 4) {
                    val phase = ((sim.worldTime * 0.55f + si * 0.25f) % 1f)
                    val sy = b.height + 4.7f + phase * 5.4f
                    val sx = chX + sin(sim.worldTime * 1.3f + si) * (0.35f + phase * 0.9f)
                    val sz = chZ + cos(sim.worldTime * 0.9f + si) * (0.25f + phase * 0.5f)
                    val rad = 0.65f + phase * 1.15f
                    drawMesh(MeshPrimitives.sphereLow, sx, sy, sz, rad, rad * 0.72f, rad, Color.rgb(232, 238, 246), alpha = (1f - phase) * 0.52f, unlit = true)
                }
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
                    drawMesh(MeshPrimitives.cube, b.x, b.height + 3.05f, b.z, w * 0.82f, 0.22f, d * 0.65f, Color.rgb(240, 246, 254))
                } else {
                    drawMesh(MeshPrimitives.cube, b.x, b.height + 0.3f, b.z, w + 0.5f, 0.6f, d + 0.5f, b.roofColor)
                    drawMesh(MeshPrimitives.cube, b.x, b.height + 0.68f, b.z, w + 0.42f, 0.18f, d + 0.42f, Color.rgb(242, 248, 255))
                }
            }
        }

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
        val flags = DymerkaWorldData.flagPositions
        for (idx in 0 until flags.size) {
            val pos = flags[idx]
            val fx = pos.first
            val fz = pos.second
            if (!isVisible(fx, fz, 220f, 12f)) continue
            drawMesh(MeshPrimitives.cylinder, fx, 5.2f, fz, 0.18f, 10.4f, 0.18f, Color.rgb(220, 224, 230), specular = 0.7f)
            val flutter = sin(sim.worldTime * 4f + idx) * 8f
            val fRad = flutter * DEG_TO_RAD
            drawMesh(MeshPrimitives.cube, fx + cos(fRad) * 1.4f, 9.4f, fz - sin(fRad) * 1.4f, 2.8f, 1.7f, 0.1f, Color.WHITE, yaw = flutter, textureId = textures.flagUa, unlit = true)
        }
    }

    private fun drawRamps() {
        val ramps = DymerkaWorldData.ramps
        for (i in 0 until ramps.size) {
            val ramp = ramps[i]
            if (!isVisible(ramp.x, ramp.z, 220f, 14f)) continue
            drawMesh(MeshPrimitives.rampWedge, ramp.x, ramp.height * 0.5f, ramp.z, ramp.halfW * 2f, ramp.height, ramp.halfL * 2f, Color.WHITE, yaw = ramp.yaw, textureId = textures.rampStripes)
        }
    }

    private fun drawTrees() {
        val trees = DymerkaWorldData.trees
        for (i in 0 until trees.size) {
            val t = trees[i]
            if (!isVisible(t.x, t.z, 185f, 14f)) continue
            val s = t.scale
            drawMesh(MeshPrimitives.cylinder, t.x, 1.8f * s, t.z, 0.55f * s, 3.6f * s, 0.55f * s, Color.rgb(92, 66, 48))
            if (t.isPine) {
                drawMesh(MeshPrimitives.cone, t.x, 4.4f * s, t.z, 3.6f * s, 4.2f * s, 3.6f * s, Color.rgb(28, 86, 54))
                drawMesh(MeshPrimitives.cone, t.x, 5.2f * s, t.z, 3.0f * s, 2.2f * s, 3.0f * s, Color.rgb(236, 244, 254))
                drawMesh(MeshPrimitives.cone, t.x, 6.4f * s, t.z, 2.6f * s, 3.4f * s, 2.6f * s, Color.rgb(34, 102, 64))
                drawMesh(MeshPrimitives.cone, t.x, 7.2f * s, t.z, 1.85f * s, 1.8f * s, 1.85f * s, Color.rgb(244, 249, 255))
            } else {
                drawMesh(MeshPrimitives.sphereLow, t.x, 4.8f * s, t.z, 4.2f * s, 3.6f * s, 4.2f * s, Color.rgb(218, 232, 246))
                drawMesh(MeshPrimitives.sphereLow, t.x, 5.4f * s, t.z, 3.4f * s, 2.4f * s, 3.4f * s, Color.rgb(244, 249, 255))
            }
        }
    }

    private fun drawLamps() {
        val isLit = sim.timeOfDay != TimeOfDay.DAY
        val bulbColor = if (isLit) Color.rgb(255, 224, 128) else Color.rgb(240, 240, 245)
        val lamps = DymerkaWorldData.lamps
        for (i in 0 until lamps.size) {
            val l = lamps[i]
            if (!isVisible(l.x, l.z, 165f, 12f)) continue
            drawMesh(MeshPrimitives.cylinder, l.x, 3.2f, l.z, 0.22f, 6.4f, 0.22f, Color.rgb(66, 72, 82))
            drawMesh(MeshPrimitives.cube, l.x, 6.4f, l.z, 0.85f, 0.28f, 0.85f, bulbColor, unlit = isLit)
            if (sim.timeOfDay == TimeOfDay.NIGHT) {
                drawMesh(MeshPrimitives.flatQuad, l.x, 0.095f, l.z, 8.5f, 1f, 8.5f, Color.rgb(255, 210, 120), alpha = 0.16f, unlit = true)
            }
        }
    }

    private fun drawGasPads() {
        val pulse = 0.9f + sin(sim.worldTime * 3.5f) * 0.1f
        val pads = DymerkaWorldData.gasPads
        for (i in 0 until pads.size) {
            val pad = pads[i]
            if (!isVisible(pad.first, pad.second, 210f, 14f)) continue
            drawMesh(MeshPrimitives.openCylinder, pad.first, 0.15f, pad.second, DymerkaWorldData.GAS_PAD_RADIUS * 1.4f * pulse, 0.35f, DymerkaWorldData.GAS_PAD_RADIUS * 1.4f * pulse, Color.rgb(42, 178, 255), alpha = 0.45f, unlit = true)
        }
    }

    private fun drawCoins() {
        val spin = sim.worldTime * 140f
        val coins = frameSnap.coins
        for (i in 0 until coins.size) {
            val c = coins[i]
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
            val starts = DymerkaWorldData.missionStarts
            for (i in 0 until starts.size) {
                val ms = starts[i]
                if (!isVisible(ms.x, ms.z, 220f, 12f)) continue
                val pulse = 0.9f + sin(sim.worldTime * 3.5f + ms.x) * 0.1f
                drawMesh(MeshPrimitives.openCylinder, ms.x, 2.2f, ms.z, 4.2f * pulse, 4.4f, 4.2f * pulse, Color.rgb(255, 184, 0), alpha = 0.36f, unlit = true)
            }
        }
    }

    private fun drawNpcs() {
        val npcs = frameSnap.npcs
        for (i in 0 until npcs.size) {
            val n = npcs[i]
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

        val rad = drawYaw * DEG_TO_RAD
        val sinY = sin(rad); val cosY = cos(rad)
        fun loc(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, pitch: Float = 0f) {
            val useCol = if (flash) Color.rgb(255, 224, 150) else col
            if (knocked) {
                drawMesh(MeshPrimitives.cube, n.x + lx * cosY + (ly - 0.9f) * sinY, 0.26f + n.hopY, n.z - lx * sinY + (ly - 0.9f) * cosY, sx, sy, sz, useCol, yaw = drawYaw, pitch = 90f, unlit = flash)
            } else {
                drawMesh(MeshPrimitives.cube, n.x + lx * cosY + lz * sinY, n.hopY + ly, n.z - lx * sinY + lz * cosY, sx, sy, sz, useCol, yaw = drawYaw, pitch = pitch, unlit = flash)
            }
        }
        loc(-0.14f, 0.42f, 0f, 0.2f, 0.68f, 0.22f, n.pantsColor, pitch = swing)
        loc(0.14f, 0.42f, 0f, 0.2f, 0.68f, 0.22f, n.pantsColor, pitch = -swing)
        loc(0f, 1.08f, 0f, 0.52f, 0.72f, 0.28f, n.shirtColor)
        loc(-0.36f, 1.08f, 0f, 0.18f, 0.62f, 0.2f, n.shirtColor, pitch = -swing)
        val punchProg = (n.punchTimer / 0.28f).coerceIn(0f, 1f)
        val punchExtend = sin(punchProg * Math.PI.toFloat())
        val rightArmPitch = if (n.punchTimer > 0f && !knocked) -92f * punchExtend else if (n.hasGolfClub && !knocked) -24f else swing
        val rightArmZ = if (n.punchTimer > 0f && !knocked) 0.34f * punchExtend else 0f
        loc(0.36f, 1.08f, rightArmZ, 0.18f, 0.62f, 0.2f, n.shirtColor, pitch = rightArmPitch)
        // 3D Golf club for Bandit Taxi driver!
        if (n.hasGolfClub && !knocked) {
            val clubSwing = if (n.punchTimer > 0f) (-118f * punchExtend + 18f) else -36f
            val clubZ = 0.26f + if (n.punchTimer > 0f) 0.48f * punchExtend else 0f
            val clubY = 1.06f + if (n.punchTimer > 0f) 0.12f * punchExtend else 0f
            // Metallic chrome shaft
            loc(0.42f, clubY, clubZ, 0.055f, 1.15f, 0.055f, Color.rgb(218, 224, 232), pitch = clubSwing)
            // Rubber grip near hand
            loc(0.40f, clubY - 0.18f, clubZ - 0.06f, 0.07f, 0.26f, 0.07f, Color.rgb(28, 30, 36), pitch = clubSwing)
            // Angled golf club head (driver iron)
            val swingRad = clubSwing * DEG_TO_RAD
            val headOffY = cos(swingRad) * 0.56f
            val headOffZ = -sin(swingRad) * 0.56f
            loc(0.48f, clubY + headOffY, clubZ + headOffZ, 0.22f, 0.11f, 0.12f, Color.rgb(186, 194, 206), pitch = clubSwing)
        }
        loc(0f, 1.72f, 0f, 0.44f, 0.46f, 0.42f, n.skinColor)
        loc(0f, 1.94f, 0f, 0.48f, 0.16f, 0.46f, n.hairColor)
        if (!knocked) {
            val faceTex = when {
                n.isBanditTaxiDriver -> textures.banditTaxiFace
                n.isFemale -> textures.npcFaceFemale
                else -> textures.npcFaceMale
            }
            drawMesh(
                MeshPrimitives.frontFaceQuad,
                n.x + 0.215f * sinY,
                n.hopY + 1.72f,
                n.z + 0.215f * cosY,
                0.42f,
                0.44f,
                1f,
                Color.WHITE,
                yaw = drawYaw,
                textureId = faceTex,
                unlit = true,
            )
            if (n.isBanditTaxiDriver) {
                // Pulsing bandit beacon marker above head so player can easily spot & chase him
                val bob = sin(sim.worldTime * 6f) * 0.14f
                val markerCol = if (n.isFleeingBoss) Color.rgb(255, 208, 32) else Color.rgb(255, 48, 62)
                drawMesh(MeshPrimitives.cube, n.x, 2.55f + n.hopY + bob, n.z, 0.34f, 0.34f, 0.34f, markerCol, yaw = sim.worldTime * 90f, pitch = 45f, unlit = true)
                drawMesh(MeshPrimitives.openCylinder, n.x, 0.22f, n.z, 1.35f, 0.42f, 1.35f, markerCol, alpha = 0.45f, unlit = true)
            }
        }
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
        val badgeY = 2.5f + sin(sim.worldTime * 3f) * 0.18f
        val rad = spin * DEG_TO_RAD
        val offX = sin(rad) * 0.12f
        val offZ = cos(rad) * 0.12f
        drawMesh(MeshPrimitives.cube, sx, badgeY, sz, 2.8f, 0.95f, 0.18f, Color.rgb(34, 118, 188), yaw = spin, unlit = true)
        drawMesh(MeshPrimitives.frontFaceQuad, sx + offX, badgeY, sz + offZ, 2.6f, 0.85f, 1f, Color.WHITE, yaw = spin, textureId = textures.signSave, unlit = true)
        drawMesh(MeshPrimitives.frontFaceQuad, sx - offX, badgeY, sz - offZ, 2.6f, 0.85f, 1f, Color.WHITE, yaw = spin + 180f, textureId = textures.signSave, unlit = true)
    }

    private fun drawPickups() {
        val spin = sim.worldTime * 95f
        val pickups = frameSnap.pickups
        for (i in 0 until pickups.size) {
            val p = pickups[i]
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
        val officers = frameSnap.officers
        for (i in 0 until officers.size) {
            val o = officers[i]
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

        val rad = drawYaw * DEG_TO_RAD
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
        loc(0.14f, 1.24f, 0.17f, 0.12f, 0.12f, 0.05f, Color.rgb(255, 214, 48), unlit = true)
        loc(-0.37f, 1.08f, 0f, 0.2f, 0.62f, 0.22f, uniform, pitch = -swing)
        val aimPitch = if (o.pursuing && !knocked) -86f else swing
        val armZ = if (o.pursuing && !knocked) 0.28f else 0f
        loc(0.37f, 1.12f, armZ, 0.2f, 0.60f, 0.22f, uniform, pitch = aimPitch)
        if (!knocked) {
            loc(0.37f, if (o.pursuing) 1.22f else 0.85f, if (o.pursuing) 0.68f else 0.22f, 0.10f, 0.14f, 0.42f, darkGear)
            if (o.muzzleFlashTimer > 0f) {
                loc(0.37f, 1.24f, 0.96f, 0.26f, 0.26f, 0.26f, Color.rgb(255, 224, 92), unlit = true)
            }
        }
        loc(0f, 1.72f, 0f, 0.44f, 0.44f, 0.42f, Color.rgb(232, 194, 166))
        if (!knocked) {
            drawMesh(
                MeshPrimitives.frontFaceQuad,
                o.x + 0.215f * sinY,
                1.72f,
                o.z + 0.215f * cosY,
                0.42f,
                0.42f,
                1f,
                Color.WHITE,
                yaw = drawYaw,
                textureId = textures.npcFaceOfficer,
                unlit = true,
            )
        }
        loc(0f, 1.98f, 0f, 0.50f, 0.16f, 0.48f, uniform)
        loc(0f, 1.92f, 0.26f, 0.48f, 0.07f, 0.20f, darkGear)
    }

    private fun drawBullets() {
        val bullets = frameSnap.bullets
        for (i in 0 until bullets.size) {
            val b = bullets[i]
            if (b.isSnowball) {
                drawMesh(MeshPrimitives.sphereLow, b.x, b.y, b.z, 0.28f, 0.28f, 0.28f, Color.rgb(245, 250, 255), alpha = 1f)
            } else {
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
    }

    private fun findOccupantHero(vehicleId: Int): HeroState? {
        val heroes = frameSnap.heroes
        for (i in 0 until heroes.size) {
            val h = heroes[i]
            if (h.inVehicleId == vehicleId) return h
        }
        return null
    }

    private fun drawVehicles() {
        val activeVid = sim.activeHero.inVehicleId
        val isFirstPerson = sim.cameraMode == CameraMode.FIRST_PERSON && sim.phase == GamePhase.PLAYING
        val vehicles = frameSnap.vehicles
        for (i in 0 until vehicles.size) {
            val v = vehicles[i]
            if (!isVisible(v.x, v.z, 220f, 14f)) continue
            val dx = v.x - sim.camX
            val dz = v.z - sim.camZ
            val detailLod = (dx * dx + dz * dz) < 120f * 120f
            val occupant = findOccupantHero(v.id)
            drawVehicle(v, isPlayerCockpit = isFirstPerson && v.id == activeVid, occupant = occupant, detailLod = detailLod)
        }
    }

    internal fun drawCockpitSteeringWheel(
        v: VehicleState,
        bh: Float,
        ch: Float,
        w: Float,
        sinY: Float,
        cosY: Float,
        isYoke: Boolean = false,
    ) {
        val eyeY = 0.42f + bh + ch * 0.62f
        val dashY = eyeY - 0.31f
        val dashZ = 0.94f
        val wheelY = eyeY - 0.19f
        val wheelZ = 0.79f

        fun loc(
            lx: Float,
            ly: Float,
            lz: Float,
            sx: Float,
            sy: Float,
            sz: Float,
            col: Int,
            mesh: MeshBuffer = MeshPrimitives.cube,
            unlit: Boolean = false,
            extraPitch: Float = 0f,
            extraRoll: Float = 0f,
            spec: Float = 0.25f,
            mode: Float = 0f,
        ) {
            val wx = v.x + lx * cosY + lz * sinY
            val wz = v.z - lx * sinY + lz * cosY
            drawMesh(
                mesh,
                wx,
                v.y + ly,
                wz,
                sx,
                sy,
                sz,
                col,
                yaw = v.yaw,
                pitch = v.pitch + extraPitch,
                roll = extraRoll,
                unlit = unlit,
                shaderMode = mode,
                specular = spec,
            )
        }

        // Matte dashboard & backlit animated digital instrument cluster
        val speedRatio = (kotlin.math.abs(v.speed) / v.type.maxSpeed.coerceAtLeast(1f)).coerceIn(0f, 1f)
        loc(0f, dashY, dashZ, w * 0.88f, 0.18f, 0.42f, Color.rgb(24, 28, 36))
        loc(0f, dashY + 0.065f, dashZ - 0.18f, 0.44f, 0.095f, 0.05f, Color.rgb(12, 18, 26))
        val barCol = when {
            speedRatio > 0.82f -> Color.rgb(255, 76, 86)
            speedRatio > 0.52f -> Color.rgb(255, 206, 42)
            else -> Color.rgb(34, 229, 139)
        }
        val barW = 0.04f + speedRatio * 0.28f
        loc(-0.14f + barW * 0.5f, dashY + 0.072f, dashZ - 0.21f, barW, 0.022f, 0.015f, barCol, unlit = true)
        loc(-0.09f, dashY + 0.046f, dashZ - 0.21f, 0.11f, 0.018f, 0.015f, Color.rgb(58, 198, 255), unlit = true)
        loc(0.09f, dashY + 0.046f, dashZ - 0.21f, 0.11f, 0.018f, 0.015f, Color.rgb(186, 226, 255), unlit = true)

        // Solid steering column shaft
        loc(0f, (wheelY + dashY) * 0.5f - 0.02f, (wheelZ + dashZ) * 0.5f, 0.062f, 0.062f, 0.22f, Color.rgb(34, 38, 46), MeshPrimitives.cylinder, extraPitch = 90f)

        // Exact wheel orientation matching vehicle yaw + ergonomic tilt toward driver
        val spinRad = -v.steerAngle * 0.088f
        val spinDeg = spinRad * (180f / Math.PI.toFloat())
        val tiltRad = 0.36f
        val tiltDeg = -tiltRad * (180f / Math.PI.toFloat())
        val cosT = cos(tiltRad)
        val sinT = sin(tiltRad)

        // Sculpted center airbag hub + silver trim ring + gold Ukrainian emblem accent
        loc(0f, wheelY, wheelZ, 0.112f, 0.112f, 0.042f, Color.rgb(32, 36, 44), MeshPrimitives.cylinder, extraPitch = 90f + tiltDeg, extraRoll = spinDeg, spec = 0.35f)
        loc(0f, wheelY, wheelZ - 0.014f, 0.086f, 0.086f, 0.018f, Color.rgb(188, 196, 210), MeshPrimitives.cylinder, extraPitch = 90f + tiltDeg, extraRoll = spinDeg, spec = 0.85f, mode = 2f)
        loc(0f, wheelY, wheelZ - 0.022f, 0.044f, 0.044f, 0.014f, Color.rgb(255, 208, 38), unlit = true, extraPitch = tiltDeg, extraRoll = spinDeg)

        if (isYoke) {
            // Solid aircraft yoke crossbar + two solid angled control horns
            loc(0f, wheelY, wheelZ, 0.38f, 0.036f, 0.036f, Color.rgb(36, 42, 52), extraPitch = tiltDeg, extraRoll = spinDeg, spec = 0.45f)
            for (side in -1..1 step 2) {
                val hx = side * 0.185f
                val hy = 0.068f
                val rx = cos(spinRad) * hx - sin(spinRad) * hy
                val ry = sin(spinRad) * hx + cos(spinRad) * hy
                loc(rx, wheelY + ry * cosT, wheelZ - ry * sinT, 0.036f, 0.145f, 0.036f, Color.rgb(30, 34, 42), extraPitch = tiltDeg, extraRoll = spinDeg, spec = 0.4f)
                val gx = cos(spinRad) * hx - sin(spinRad) * 0.132f
                val gy = sin(spinRad) * hx + cos(spinRad) * 0.132f
                loc(gx, wheelY + gy * cosT, wheelZ - gy * sinT, 0.042f, 0.028f, 0.042f, Color.rgb(255, 204, 24), unlit = true, extraPitch = tiltDeg, extraRoll = spinDeg)
            }
            return
        }

        // Solid smooth continuous 3D torus steering wheel rim (1 GPU draw call — ZERO dots!)
        val rimDiam = 0.344f
        loc(
            0f,
            wheelY,
            wheelZ,
            rimDiam,
            rimDiam,
            rimDiam,
            Color.rgb(28, 32, 40),
            mesh = MeshPrimitives.steeringWheelRim,
            extraPitch = tiltDeg,
            extraRoll = spinDeg,
            spec = 0.55f,
            mode = 2f,
        )

        // Inner satin brushed-aluminum accent ring hugging hub
        val radius = 0.172f
        val halfPi = (Math.PI * 0.5).toFloat()

        // Sporty gold 12-o'clock top-center centering leather band
        val topAngle = halfPi + spinRad
        val tx = cos(topAngle) * radius
        val ty = sin(topAngle) * radius
        loc(
            tx,
            wheelY + ty * cosT,
            wheelZ - ty * sinT,
            0.036f,
            0.042f,
            0.044f,
            Color.rgb(255, 204, 24),
            unlit = true,
            extraPitch = tiltDeg,
            extraRoll = spinDeg,
        )

        // 3 solid brushed-metal spokes connecting hub to rim (left, right, bottom)
        val spokeAngles = floatArrayOf(0f, Math.PI.toFloat(), -halfPi)
        for (i in 0 until spokeAngles.size) {
            val a = spokeAngles[i] + spinRad
            val rMid = radius * 0.52f
            val rx = cos(a) * rMid
            val ry = sin(a) * rMid
            val deg = a * (180f / Math.PI.toFloat())
            loc(
                rx,
                wheelY + ry * cosT,
                wheelZ - ry * sinT,
                radius * 0.92f,
                0.032f,
                0.022f,
                Color.rgb(172, 182, 196),
                extraPitch = tiltDeg,
                extraRoll = deg,
                spec = 0.85f,
                mode = 2f,
            )
        }
    }

    internal fun drawSeatedDriver(
        v: VehicleState,
        h: HeroState,
        lx: Float,
        seatY: Float,
        lz: Float,
        sinY: Float,
        cosY: Float,
    ) {
        val faceTex = when (h.id) {
            0 -> textures.hero1Face
            1 -> textures.hero2Face
            2 -> textures.hero3Face
            else -> textures.hero4Face
        }
        fun loc(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, pitch: Float = 0f, tex: Int = 0, unlit: Boolean = false) {
            val ax = lx + ox
            val az = lz + oz
            val wx = v.x + ax * cosY + az * sinY
            val wz = v.z - ax * sinY + az * cosY
            drawMesh(mesh, wx, v.y + seatY + oy, wz, sx, sy, sz, col, yaw = v.yaw, pitch = v.pitch + pitch, textureId = tex, unlit = unlit)
        }
        // Seated thighs + torso + arms reaching forward to steering wheel
        loc(0f, 0.06f, 0.20f, 0.44f, 0.18f, 0.44f, h.pantsColor)
        loc(0f, 0.34f, 0f, 0.52f, 0.54f, 0.30f, h.shirtColor)
        loc(-0.32f, 0.42f, 0.20f, 0.16f, 0.18f, 0.46f, h.sleeveColor)
        loc(0.32f, 0.42f, 0.20f, 0.16f, 0.18f, 0.46f, h.sleeveColor)
        // Head + hair + face
        loc(0f, 0.80f, 0.02f, 0.46f, 0.46f, 0.44f, Color.rgb(228, 192, 168))
        loc(0f, 1.00f, 0.0f, 0.49f, 0.15f, 0.47f, h.hairColor)
        loc(0f, 0.82f, -0.19f, 0.48f, 0.40f, 0.10f, h.hairColor)
        if (h.id == 2) {
            loc(-0.29f, 0.78f, -0.02f, 0.18f, 0.40f, 0.24f, h.hairColor)
            loc(0.29f, 0.78f, -0.02f, 0.18f, 0.40f, 0.24f, h.hairColor)
        }
        loc(0f, 0.80f, 0.26f, 0.44f, 0.44f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = faceTex, unlit = true)

        if (h.id == sim.activeHeroId) {
            val bob = sin(sim.worldTime * 4.5f) * 0.08f
            val markerColor = when (h.id) {
                0 -> Color.rgb(255, 196, 24)
                1 -> Color.rgb(255, 94, 108)
                2 -> Color.rgb(255, 126, 182)
                else -> Color.rgb(46, 213, 115)
            }
            loc(0f, 1.48f + bob, 0f, 0.36f, 0.26f, 0.36f, markerColor, mesh = MeshPrimitives.cone, pitch = 180f, unlit = true)
        }
    }

    internal fun drawSeatedNpcDriver(
        v: VehicleState,
        lx: Float,
        seatY: Float,
        lz: Float,
        shirtCol: Int,
        hatCol: Int?,
        sinY: Float,
        cosY: Float,
    ) {
        fun loc(
            ox: Float, oy: Float, oz: Float,
            sx: Float, sy: Float, sz: Float,
            col: Int,
            mesh: MeshBuffer = MeshPrimitives.cube,
            tex: Int = 0,
            unlit: Boolean = false,
        ) {
            val ax = lx + ox
            val az = lz + oz
            val wx = v.x + ax * cosY + az * sinY
            val wz = v.z - ax * sinY + az * cosY
            drawMesh(mesh, wx, v.y + seatY + oy, wz, sx, sy, sz, col, yaw = v.yaw, pitch = v.pitch, textureId = tex, unlit = unlit)
        }
        loc(0f, 0.32f, 0f, 0.48f, 0.50f, 0.28f, shirtCol)
        loc(-0.30f, 0.40f, 0.18f, 0.15f, 0.16f, 0.40f, shirtCol)
        loc(0.30f, 0.40f, 0.18f, 0.15f, 0.16f, 0.40f, shirtCol)
        loc(0f, 0.74f, 0.02f, 0.40f, 0.40f, 0.38f, Color.rgb(232, 194, 166))
        loc(0f, 0.74f, 0.215f, 0.38f, 0.38f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = if (hatCol != null) textures.npcFaceOfficer else textures.npcFaceMale, unlit = true)
        loc(0f, 0.94f, 0.02f, 0.44f, 0.14f, 0.42f, hatCol ?: Color.rgb(52, 42, 34))
    }

    private fun drawBikeRider(
        v: VehicleState,
        h: HeroState,
        pivotLy: Float,
        pivotLz: Float,
        pitchRad: Float,
        sinY: Float,
        cosY: Float,
        steerYaw: Float,
        isScooter: Boolean = false,
    ) {
        val faceTex = when (h.id) {
            0 -> textures.hero1Face
            1 -> textures.hero2Face
            2 -> textures.hero3Face
            else -> textures.hero4Face
        }
        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)
        fun rPart(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, extraPitch: Float = 0f, extraYaw: Float = 0f, tex: Int = 0, unlit: Boolean = false) {
            val ry: Float
            val rz: Float
            if (isScooter) {
                ry = ly
                rz = lz
            } else {
                val dy = ly - pivotLy
                val dz = lz - pivotLz
                ry = pivotLy + dy * cosP - dz * sinP
                rz = pivotLz + dy * sinP + dz * cosP
            }
            val wx = v.x + lx * cosY + rz * sinY
            val wz = v.z - lx * sinY + rz * cosY
            drawMesh(mesh, wx, v.y + ry, wz, sx, sy, sz, col, yaw = v.yaw + extraYaw, pitch = v.pitch + extraPitch, textureId = tex, unlit = unlit)
        }

        val pedalSwing = if (isScooter) 0f else sin(v.wheelSpin * 0.055f) * 24f
        val barRad = steerYaw * DEG_TO_RAD
        val gripShiftZ = sin(barRad) * 0.36f
        val gripCos = cos(barRad)

        if (isScooter) {
            // Legs resting forward on scooter deck + boots
            rPart(-0.18f, 0.72f, 0.14f, 0.22f, 0.62f, 0.24f, h.pantsColor, extraPitch = -24f)
            rPart(0.18f, 0.72f, 0.14f, 0.22f, 0.62f, 0.24f, h.pantsColor, extraPitch = -24f)
            rPart(-0.18f, 0.42f, 0.26f, 0.24f, 0.16f, 0.34f, h.shoeColor)
            rPart(0.18f, 0.42f, 0.26f, 0.24f, 0.16f, 0.34f, h.shoeColor)
            // Torso on scooter seat
            rPart(0f, 1.38f, -0.20f, 0.56f, 0.68f, 0.32f, h.shirtColor, extraPitch = 10f)
            // Arms gripping turning scooter bars
            rPart(-0.34f, 1.36f, 0.24f - gripShiftZ * 0.5f, 0.20f, 0.20f, 0.76f * gripCos.coerceAtLeast(0.65f), h.sleeveColor, extraPitch = 20f, extraYaw = steerYaw * 0.4f)
            rPart(0.34f, 1.36f, 0.24f + gripShiftZ * 0.5f, 0.20f, 0.20f, 0.76f * gripCos.coerceAtLeast(0.65f), h.sleeveColor, extraPitch = 20f, extraYaw = steerYaw * 0.4f)
            // Head + hair + face + pigtails
            rPart(0f, 2.02f, -0.10f, 0.58f, 0.58f, 0.52f, Color.rgb(228, 192, 168))
            rPart(0f, 2.28f, -0.12f, 0.61f, 0.16f, 0.56f, h.hairColor)
            rPart(0f, 2.06f, -0.34f, 0.60f, 0.50f, 0.12f, h.hairColor)
            if (h.id == 2) {
                rPart(-0.36f, 1.98f, -0.16f, 0.22f, 0.52f, 0.28f, h.hairColor)
                rPart(0.36f, 1.98f, -0.16f, 0.22f, 0.52f, 0.28f, h.hairColor)
            }
            rPart(0f, 2.02f, 0.18f, 0.54f, 0.54f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = faceTex, unlit = true)
            if (h.id == sim.activeHeroId) {
                val bob = sin(sim.worldTime * 4.5f) * 0.1f
                val markerColor = when (h.id) {
                    0 -> Color.rgb(255, 196, 24)
                    1 -> Color.rgb(255, 94, 108)
                    else -> Color.rgb(255, 126, 182)
                }
                rPart(0f, 2.75f + bob, -0.10f, 0.42f, 0.32f, 0.42f, markerColor, mesh = MeshPrimitives.cone, extraPitch = 180f, unlit = true)
            }
            return
        }

        // Bicycle rider seated on saddle (-0.36f) leaning forward toward turning handlebars (+0.52f)
        rPart(-0.20f, 0.80f, -0.14f, 0.22f, 0.66f, 0.24f, h.pantsColor, extraPitch = -22f + pedalSwing)
        rPart(0.20f, 0.80f, -0.14f, 0.22f, 0.66f, 0.24f, h.pantsColor, extraPitch = -22f - pedalSwing)
        rPart(-0.20f, 0.50f + pedalSwing * 0.004f, 0.04f, 0.24f, 0.16f, 0.34f, h.shoeColor)
        rPart(0.20f, 0.50f - pedalSwing * 0.004f, 0.04f, 0.24f, 0.16f, 0.34f, h.shoeColor)

        rPart(0f, 1.46f, -0.26f, 0.56f, 0.68f, 0.32f, h.shirtColor, extraPitch = 16f)
        rPart(-0.36f, 1.42f, 0.16f - gripShiftZ * 0.45f, 0.20f, 0.20f, 0.72f * gripCos.coerceAtLeast(0.65f), h.sleeveColor, extraPitch = 22f, extraYaw = steerYaw * 0.45f)
        rPart(0.36f, 1.42f, 0.16f + gripShiftZ * 0.45f, 0.20f, 0.20f, 0.72f * gripCos.coerceAtLeast(0.65f), h.sleeveColor, extraPitch = 22f, extraYaw = steerYaw * 0.45f)

        rPart(0f, 2.08f, -0.12f, 0.56f, 0.56f, 0.50f, Color.rgb(228, 192, 168))
        rPart(0f, 2.33f, -0.14f, 0.59f, 0.16f, 0.54f, h.hairColor)
        rPart(0f, 2.12f, -0.35f, 0.58f, 0.48f, 0.12f, h.hairColor)
        if (h.id == 2) {
            rPart(-0.34f, 2.04f, -0.18f, 0.22f, 0.50f, 0.28f, h.hairColor)
            rPart(0.34f, 2.04f, -0.18f, 0.22f, 0.50f, 0.28f, h.hairColor)
        }
        rPart(0f, 2.08f, 0.15f, 0.52f, 0.52f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = faceTex, unlit = true)

        if (h.id == sim.activeHeroId) {
            val bob = sin(sim.worldTime * 4.5f) * 0.1f
            val markerColor = when (h.id) {
                0 -> Color.rgb(255, 196, 24)
                1 -> Color.rgb(255, 94, 108)
                else -> Color.rgb(255, 126, 182)
            }
            rPart(0f, 2.80f + bob, -0.12f, 0.42f, 0.32f, 0.42f, markerColor, mesh = MeshPrimitives.cone, extraPitch = 180f, unlit = true)
        }
    }

    private fun drawVehicle(
        v: VehicleState,
        isPlayerCockpit: Boolean,
        occupant: HeroState?,
        detailLod: Boolean,
    ) {
        if (extraRenderer.drawSpecialVehicle(v, isPlayerCockpit, occupant, detailLod)) return
        val w = v.type.halfWidth * 2f
        val l = v.type.halfLength * 2f
        val bh = v.type.bodyHeight
        val ch = v.type.cabinHeight

        drawMesh(MeshPrimitives.flatQuad, v.x, 0.09f, v.z, w * 1.15f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = 0.32f, unlit = true)

        val rad = v.yaw * DEG_TO_RAD
        val sinY = sin(rad); val cosY = cos(rad)
        val shakeRoll = if (v.hitShakeTimer > 0f) sin(v.hitShakeTimer * 52f) * (v.hitShakeTimer / 0.42f) * 7.5f else 0f
        val shakePitch = if (v.hitShakeTimer > 0f) cos(v.hitShakeTimer * 44f) * (v.hitShakeTimer / 0.42f) * 3.8f else 0f
        val hitFlash = v.hitFlashTimer > 0f
        fun drawLocal(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, unlit: Boolean = false, roll: Float = 0f, extraPitch: Float = 0f, extraYaw: Float = 0f, mode: Float = 2f, spec: Float = 0.72f, alpha: Float = 1f) {
            val wx = v.x + lx * cosY + lz * sinY
            val wz = v.z - lx * sinY + lz * cosY
            val useCol = if (hitFlash && !unlit && alpha > 0.9f) Color.rgb(255, 240, 200) else col
            drawMesh(mesh, wx, v.y + ly, wz, sx, sy, sz, useCol, yaw = v.yaw + extraYaw, pitch = v.pitch + extraPitch + shakePitch, roll = roll + shakeRoll, unlit = unlit || hitFlash, shaderMode = mode, specular = spec, alpha = alpha)
        }

        // Dedicated BMX Stunt Bicycle with turning front fork, visible 3rd-person rider & 1st-person arms/handlebars
        if (v.type == VehicleType.BICYCLE) {
            val pitchRad = v.pitch * DEG_TO_RAD
            val cosP = cos(pitchRad)
            val sinP = sin(pitchRad)
            val pivotLz = -0.68f
            val pivotLy = 0.42f
            val steerYaw = v.steerAngle * 0.9f
            val steerRad = steerYaw * DEG_TO_RAD
            val sinS = sin(steerRad)
            val cosS = cos(steerRad)

            fun bikePart(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, extraPitch: Float = 0f, extraYaw: Float = 0f, roll: Float = 0f, spec: Float = 0.6f) {
                val dy = ly - pivotLy
                val dz = lz - pivotLz
                val ry = pivotLy + dy * cosP - dz * sinP
                val rz = pivotLz + dy * sinP + dz * cosP
                val wx = v.x + lx * cosY + rz * sinY
                val wz = v.z - lx * sinY + rz * cosY
                drawMesh(mesh, wx, v.y + ry, wz, sx, sy, sz, col, yaw = v.yaw + extraYaw, pitch = v.pitch + extraPitch, roll = roll, shaderMode = 2f, specular = spec)
            }

            fun forkPart(fx: Float, fy: Float, fzOffset: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, extraPitch: Float = 0f, roll: Float = 0f, spec: Float = 0.6f) {
                val lx = fx * cosS + fzOffset * sinS
                val lz = 0.56f - fx * sinS + fzOffset * cosS
                bikePart(lx, fy, lz, sx, sy, sz, col, mesh, extraPitch = extraPitch, extraYaw = steerYaw, roll = roll, spec = spec)
            }

            if (isPlayerCockpit) {
                // Turning cockpit handlebars & rider's sleeves gripping them cleanly inside 1st-person view!
                val sleeve = occupant?.sleeveColor ?: Color.rgb(42, 132, 224)
                val barY = 1.56f
                val barZ = 0.66f
                fun cBar(fx: Float, fy: Float, fzOff: Float, sx: Float, sy: Float, sz: Float, col: Int, yawOff: Float = steerYaw) {
                    val lx = fx * cosS + fzOff * sinS
                    val lz = barZ - fx * sinS + fzOff * cosS
                    bikePart(lx, fy, lz, sx, sy, sz, col, extraYaw = yawOff)
                }
                cBar(0f, barY, 0f, 0.72f, 0.06f, 0.06f, Color.rgb(34, 38, 46))
                cBar(-0.32f, barY, -0.02f, 0.14f, 0.08f, 0.08f, Color.rgb(255, 82, 62))
                cBar(0.32f, barY, -0.02f, 0.14f, 0.08f, 0.08f, Color.rgb(255, 82, 62))
                // Left & right sleeves + hands reaching from camera chest toward grips
                bikePart(-0.28f, barY - 0.04f, barZ - 0.24f - sinS * 0.15f, 0.12f, 0.12f, 0.36f, sleeve, extraPitch = 12f, extraYaw = steerYaw * 0.35f)
                bikePart(0.28f, barY - 0.04f, barZ - 0.24f + sinS * 0.15f, 0.12f, 0.12f, 0.36f, sleeve, extraPitch = 12f, extraYaw = steerYaw * 0.35f)
                cBar(-0.28f, barY + 0.01f, -0.04f, 0.11f, 0.10f, 0.12f, Color.rgb(228, 192, 168))
                cBar(0.28f, barY + 0.01f, -0.04f, 0.11f, 0.10f, 0.12f, Color.rgb(228, 192, 168))
                return
            }

            // Rear wheel + rim + pegs
            bikePart(0f, 0.42f, -0.68f, 0.14f, 0.84f, 0.84f, Color.rgb(26, 28, 34), MeshPrimitives.openCylinder, roll = 90f, extraPitch = v.wheelSpin, spec = 0.25f)
            bikePart(0f, 0.42f, -0.68f, 0.10f, 0.66f, 0.66f, Color.rgb(220, 224, 232), MeshPrimitives.openCylinder, roll = 90f, extraPitch = v.wheelSpin, spec = 0.9f)
            bikePart(0.22f, 0.42f, -0.68f, 0.26f, 0.09f, 0.09f, Color.rgb(220, 224, 232))
            bikePart(-0.22f, 0.42f, -0.68f, 0.26f, 0.09f, 0.09f, Color.rgb(220, 224, 232))

            // BMX frame & saddle
            bikePart(0f, 0.68f, 0.0f, 0.10f, 0.10f, 1.0f, v.color)
            bikePart(0f, 0.92f, -0.05f, 0.10f, 0.10f, 0.82f, v.color)
            bikePart(0f, 0.72f, -0.35f, 0.10f, 0.68f, 0.10f, v.color, extraPitch = -14f)
            bikePart(0f, 1.06f, -0.44f, 0.26f, 0.11f, 0.42f, Color.rgb(34, 36, 42))

            // Turning front fork, front wheel & handlebars
            forkPart(0f, 0.42f, 0.12f, 0.14f, 0.84f, 0.84f, Color.rgb(26, 28, 34), MeshPrimitives.openCylinder, roll = 90f, extraPitch = v.wheelSpin, spec = 0.25f)
            forkPart(0f, 0.42f, 0.12f, 0.10f, 0.66f, 0.66f, Color.rgb(220, 224, 232), MeshPrimitives.openCylinder, roll = 90f, extraPitch = v.wheelSpin, spec = 0.9f)
            forkPart(0f, 0.78f, 0.0f, 0.11f, 0.88f, 0.11f, v.color, extraPitch = 16f)
            forkPart(0f, 1.24f, -0.04f, 0.96f, 0.09f, 0.09f, Color.rgb(34, 38, 46))
            forkPart(-0.46f, 1.24f, -0.06f, 0.18f, 0.11f, 0.11f, Color.rgb(255, 82, 62))
            forkPart(0.46f, 1.24f, -0.06f, 0.18f, 0.11f, 0.11f, Color.rgb(255, 82, 62))

            if (occupant != null) {
                drawBikeRider(v, occupant, pivotLy, pivotLz, pitchRad, sinY, cosY, steerYaw, isScooter = false)
            }
            return
        }

        // Main lower chassis (visible as hood in 1st person!)
        drawLocal(0f, 0.42f + bh * 0.5f, 0f, w, bh, l, v.color)

        if (isPlayerCockpit) {
            if (v.type == VehicleType.SCOOTER) {
                val steerYaw = v.steerAngle * 0.85f
                val steerRad = steerYaw * DEG_TO_RAD
                val sinS = sin(steerRad)
                val sleeve = occupant?.sleeveColor ?: Color.rgb(42, 132, 224)
                drawLocal(0f, 1.56f, 0.66f, 0.74f, 0.07f, 0.07f, Color.rgb(218, 224, 232), extraYaw = steerYaw)
                drawLocal(-0.30f, 1.52f, 0.42f - sinS * 0.14f, 0.12f, 0.12f, 0.34f, sleeve, extraPitch = 12f, extraYaw = steerYaw * 0.35f)
                drawLocal(0.30f, 1.52f, 0.42f + sinS * 0.14f, 0.12f, 0.12f, 0.34f, sleeve, extraPitch = 12f, extraYaw = steerYaw * 0.35f)
                return
            }
            drawCockpitSteeringWheel(v, bh, ch, w, sinY, cosY)
            return
        }

        if (v.type == VehicleType.SCOOTER) {
            val steerYaw = v.steerAngle * 0.85f
            drawLocal(0f, 0.95f, -0.25f, w * 0.72f, 0.28f, l * 0.55f, Color.rgb(42, 46, 56), mode = 0f)
            drawLocal(0f, 1.15f, 0.65f, w * 1.1f, 0.14f, 0.14f, Color.rgb(218, 224, 232), extraYaw = steerYaw)
            drawLocal(0f, 0.85f, 0.72f, 0.28f, 0.65f, 0.28f, v.color, extraYaw = steerYaw)
            if (occupant != null) {
                drawBikeRider(v, occupant, 0.4f, 0f, 0f, sinY, cosY, steerYaw, isScooter = true)
            }
        } else if (v.type == VehicleType.APC) {
            drawLocal(0f, 0.42f + bh + 0.35f, -0.1f, w * 0.66f, ch, l * 0.42f, Color.rgb(62, 76, 48))
            drawLocal(0f, 0.42f + bh + 0.42f, 1.55f, 0.22f, 0.22f, 2.2f, Color.rgb(42, 48, 34))
        } else {
            // Hollow cabin + corner pillars + roof + seats + driver + UNTINTED CLEAR GLASS!
            val isMinibus = v.type == VehicleType.MINIBUS
            val cabinZ = if (isMinibus) 0f else if (v.type == VehicleType.SUV || v.type == VehicleType.SWAT) -0.15f else -0.22f
            val cabinL = if (isMinibus) l * 0.94f else if (v.type == VehicleType.SUV || v.type == VehicleType.SWAT) l * 0.66f else l * 0.52f
            val cabinW = if (isMinibus) w * 0.96f else w * 0.86f
            val cabinCol = if (v.type == VehicleType.POLICE) Color.rgb(248, 250, 255) else v.color
            val cabBaseY = 0.42f + bh
            val roofY = cabBaseY + ch - 0.06f

            if (isMinibus) {
                drawLocal(0f, 0.65f, 0f, w + 0.05f, 0.2f, l + 0.02f, Color.rgb(32, 92, 186))
            }

            if (!detailLod) {
                // Fast far-LOD cabin silhouette
                drawLocal(0f, cabBaseY + ch * 0.45f, cabinZ, cabinW, ch, cabinL, cabinCol)
                drawLocal(0f, cabBaseY + ch * 0.46f, cabinZ, cabinW * 1.02f, ch * 0.52f, cabinL * 0.88f, Color.rgb(168, 206, 228), spec = 0.92f)
            } else {
                // Roof panel & 4 corner pillars
                drawLocal(0f, roofY, cabinZ, cabinW, 0.12f, cabinL, cabinCol)
                val px = cabinW * 0.44f
                val pzF = cabinZ + cabinL * 0.45f
                val pzB = cabinZ - cabinL * 0.45f
                val py = cabBaseY + ch * 0.46f
                drawLocal(-px, py, pzF, 0.11f, ch, 0.11f, cabinCol)
                drawLocal(px, py, pzF, 0.11f, ch, 0.11f, cabinCol)
                drawLocal(-px, py, pzB, 0.12f, ch, 0.12f, cabinCol)
                drawLocal(px, py, pzB, 0.12f, ch, 0.12f, cabinCol)
                if (isMinibus || v.type == VehicleType.SUV || v.type == VehicleType.SWAT) {
                    drawLocal(-px, py, cabinZ, 0.10f, ch, 0.10f, cabinCol)
                    drawLocal(px, py, cabinZ, 0.10f, ch, 0.10f, cabinCol)
                }

                // Interior dashboard + seats + seated driver (hero or AI)
                val dashZ = cabinZ + cabinL * 0.34f
                val seatY = cabBaseY + 0.12f
                val frontSeatZ = cabinZ + cabinL * 0.08f
                val rearSeatZ = cabinZ - cabinL * 0.24f
                drawLocal(0f, cabBaseY + 0.16f, dashZ, cabinW * 0.84f, 0.26f, 0.26f, Color.rgb(28, 32, 38), mode = 0f)
                drawLocal(0.28f, seatY + 0.08f, frontSeatZ, 0.48f, 0.32f, 0.46f, Color.rgb(42, 46, 54), mode = 0f)
                drawLocal(-0.28f, seatY + 0.08f, frontSeatZ, 0.48f, 0.32f, 0.46f, Color.rgb(42, 46, 54), mode = 0f)
                drawLocal(0f, seatY + 0.08f, rearSeatZ, cabinW * 0.78f, 0.32f, 0.44f, Color.rgb(42, 46, 54), mode = 0f)

                val driverX = if (isMinibus) 0.32f else 0.26f
                if (occupant != null) {
                    drawSeatedDriver(v, occupant, driverX, seatY, frontSeatZ + 0.04f, sinY, cosY)
                } else if (v.isTrafficAi || abs(v.speed) > 0.5f) {
                    val isEnforcer = v.type == VehicleType.POLICE || v.type == VehicleType.SWAT
                    val shirt = when {
                        isEnforcer -> Color.rgb(24, 52, 114)
                        isMinibus -> Color.rgb(52, 112, 178)
                        else -> Color.rgb(186, 86, 62)
                    }
                    val hat = if (isEnforcer) Color.rgb(24, 52, 114) else null
                    drawSeatedNpcDriver(v, driverX, seatY, frontSeatZ + 0.04f, shirt, hat, sinY, cosY)
                }
            }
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

        // Yellow Taxi checkerboard trim & glowing roof sign (extra crimson stripe for Bandit Taxi!)
        if (v.isTaxi) {
            val sideY = 0.42f + bh * 0.68f
            val stripeCol = if (v.isBanditTaxi) Color.rgb(228, 38, 48) else Color.rgb(24, 24, 28)
            for (ci in -2..2) {
                val cz = ci * 0.48f
                val cellCol = if (ci % 2 == 0) Color.rgb(20, 22, 26) else stripeCol
                drawLocal(-w * 0.505f, sideY, cz, 0.04f, 0.16f, 0.26f, cellCol, mode = 0f)
                drawLocal(w * 0.505f, sideY, cz, 0.04f, 0.16f, 0.26f, cellCol, mode = 0f)
            }
            val signY = 0.42f + bh + ch + 0.13f
            val signCol = if (v.isBanditTaxi) Color.rgb(255, 76, 36) else Color.rgb(255, 222, 58)
            drawLocal(0f, signY, -0.15f, 0.78f, 0.22f, 0.28f, signCol, unlit = true, mode = 0f)
            drawLocal(0f, signY - 0.10f, -0.15f, 0.84f, 0.05f, 0.34f, Color.rgb(24, 26, 30), mode = 0f)
            if (v.isBanditTaxi && !v.driverExited) {
                val pulse = 0.9f + sin(sim.worldTime * 5f) * 0.1f
                drawLocal(0f, 0.14f, 0f, w * 1.45f * pulse, 0.32f, l * 1.15f * pulse, Color.rgb(255, 48, 62), mesh = MeshPrimitives.openCylinder, unlit = true, mode = 0f, alpha = 0.32f)
            }
        }

        // Headlights + taillights
        drawLocal(-w * 0.34f, 0.72f, v.type.halfLength + 0.05f, 0.38f, 0.22f, 0.12f, Color.rgb(255, 244, 184), unlit = true, mode = 0f)
        drawLocal(w * 0.34f, 0.72f, v.type.halfLength + 0.05f, 0.38f, 0.22f, 0.12f, Color.rgb(255, 244, 184), unlit = true, mode = 0f)
        if (sim.timeOfDay == TimeOfDay.NIGHT) {
            drawLocal(0f, 0.115f, v.type.halfLength + 4.8f, w * 1.6f, 1f, 9f, Color.rgb(255, 244, 188), mesh = MeshPrimitives.flatQuad, unlit = true, mode = 0f, alpha = 0.16f)
        }
        drawLocal(-w * 0.34f, 0.72f, -v.type.halfLength - 0.05f, 0.38f, 0.2f, 0.12f, Color.rgb(255, 42, 42), unlit = true, mode = 0f)
        drawLocal(w * 0.34f, 0.72f, -v.type.halfLength - 0.05f, 0.38f, 0.2f, 0.12f, Color.rgb(255, 42, 42), unlit = true, mode = 0f)

        // Wheels without list allocations
        val wheelR = if (v.type == VehicleType.SCOOTER) 0.56f else if (v.type == VehicleType.APC) 0.92f else 0.74f
        val wxOff = if (v.type == VehicleType.SCOOTER) 0f else v.type.halfWidth - 0.05f
        val wzOff = v.type.halfLength * 0.65f
        if (v.type == VehicleType.SCOOTER) {
            drawLocal(0f, wheelR * 0.5f, wzOff, 0.34f, wheelR, wheelR, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, extraYaw = v.steerAngle * 0.85f, mode = 0f, spec = 0.2f)
            drawLocal(0f, wheelR * 0.5f, -wzOff, 0.34f, wheelR, wheelR, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f, spec = 0.2f)
        } else {
            drawLocal(-wxOff, wheelR * 0.5f, wzOff, 0.34f, wheelR, wheelR, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f, spec = 0.2f)
            drawLocal(wxOff, wheelR * 0.5f, wzOff, 0.34f, wheelR, wheelR, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f, spec = 0.2f)
            drawLocal(-wxOff, wheelR * 0.5f, -wzOff, 0.34f, wheelR, wheelR, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f, spec = 0.2f)
            drawLocal(wxOff, wheelR * 0.5f, -wzOff, 0.34f, wheelR, wheelR, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f, spec = 0.2f)
        }

        // Animated hinged left driver door during carjack / entry / exit
        if (detailLod && v.driverDoorAngle > 1.5f && v.type != VehicleType.SCOOTER && v.type != VehicleType.APC) {
            val isMinibus = v.type == VehicleType.MINIBUS
            val cabinZ = if (isMinibus) 0f else if (v.type == VehicleType.SUV || v.type == VehicleType.SWAT) -0.15f else -0.22f
            val cabinL = if (isMinibus) l * 0.94f else if (v.type == VehicleType.SUV || v.type == VehicleType.SWAT) l * 0.66f else l * 0.52f
            val doorLen = (cabinL * 0.46f).coerceIn(0.85f, 1.35f)
            val halfDoor = doorLen * 0.5f
            val hingeX = w * 0.49f
            val hingeZ = cabinZ + cabinL * 0.32f
            val dRad = -v.driverDoorAngle * DEG_TO_RAD
            val doorCx = hingeX - sin(dRad) * halfDoor
            val doorCz = hingeZ - cos(dRad) * halfDoor
            val doorCol = if (v.type == VehicleType.POLICE) Color.rgb(248, 250, 255) else v.color
            drawLocal(doorCx, 0.42f + bh * 0.56f, doorCz, 0.10f, bh * 0.85f, doorLen, doorCol, extraYaw = -v.driverDoorAngle)
            GLES20.glDepthMask(false)
            drawLocal(doorCx, 0.42f + bh + ch * 0.44f, doorCz, 0.07f, ch * 0.72f, doorLen * 0.86f, CLEAR_GLASS_COLOR, extraYaw = -v.driverDoorAngle, spec = 0.98f, alpha = 0.25f)
            GLES20.glDepthMask(true)
        }

        // Untinted crystal-clear transparent glass drawn last for cars & minibus
        if (detailLod && v.type != VehicleType.SCOOTER && v.type != VehicleType.APC) {
            val isMinibus = v.type == VehicleType.MINIBUS
            val cabinZ = if (isMinibus) 0f else if (v.type == VehicleType.SUV || v.type == VehicleType.SWAT) -0.15f else -0.22f
            val cabinL = if (isMinibus) l * 0.94f else if (v.type == VehicleType.SUV || v.type == VehicleType.SWAT) l * 0.66f else l * 0.52f
            val cabinW = if (isMinibus) w * 0.96f else w * 0.86f
            val glassY = 0.42f + bh + ch * 0.46f
            val glassH = ch * 0.82f

            GLES20.glDepthMask(false)
            drawLocal(0f, glassY, cabinZ, cabinW * 0.94f, glassH, cabinL * 0.94f, CLEAR_GLASS_COLOR, spec = 0.98f, alpha = 0.22f)
            GLES20.glDepthMask(true)
        }
    }

    private fun drawHeroes() {
        val hideActive = sim.cameraMode == CameraMode.FIRST_PERSON && sim.phase == GamePhase.PLAYING
        val interior = sim.currentInterior
        val heroes = frameSnap.heroes
        for (i in 0 until heroes.size) {
            val h = heroes[i]
            if (h.inVehicleId != null) continue
            if (hideActive && h.id == sim.activeHeroId) continue
            if (interior != null) {
                if (h.id == sim.activeHeroId) {
                    drawHero(h, h.x, h.y, h.z, h.yaw)
                } else if (interior.kind == BuildingKind.HOME && h.atHome) {
                    val hx = when (h.id) {
                        0 -> -2.1f
                        1 -> 2.1f
                        2 -> -0.3f
                        else -> 2.4f
                    }
                    val hz = when (h.id) {
                        0 -> -1.8f
                        1 -> -2.1f
                        2 -> -4.1f
                        else -> -4.0f
                    }
                    val hYaw = when (h.id) {
                        0 -> 62f
                        1 -> -55f
                        2 -> 18f
                        else -> -18f
                    }
                    drawHero(h, hx, 0f, hz, hYaw)
                }
                continue
            }
            if (h.id != sim.activeHeroId && h.atHome) continue
            if (!isVisible(h.x, h.z, 170f, 10f)) continue
            drawHero(h, h.x, h.y, h.z, h.yaw)
        }
    }

    private fun drawHero(
        h: HeroState,
        posX: Float = h.x,
        posY: Float = h.y,
        posZ: Float = h.z,
        drawYaw: Float = h.yaw,
    ) {
        val faceTex = when (h.id) {
            0 -> textures.hero1Face
            1 -> textures.hero2Face
            2 -> textures.hero3Face
            else -> textures.hero4Face
        }
        val isSittingInside = sim.currentInterior?.kind == BuildingKind.HOME && h.id != sim.activeHeroId && h.atHome
        val swing = if (!isSittingInside && h.speed > 0.4f) sin(h.walkPhase) * 32f else 0f

        drawMesh(MeshPrimitives.flatQuad, posX, 0.086f, posZ, 1.15f, 1f, 1.15f, Color.BLACK, alpha = 0.32f, unlit = true)

        val rad = drawYaw * DEG_TO_RAD
        val sinY = sin(rad); val cosY = cos(rad)
        fun drawLocal(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, pitch: Float = 0f, tex: Int = 0, unlit: Boolean = false) {
            drawMesh(mesh, posX + lx * cosY + lz * sinY, posY + ly, posZ - lx * sinY + lz * cosY, sx, sy, sz, col, yaw = drawYaw, pitch = pitch, textureId = tex, unlit = unlit)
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
        val heldWeapon = if (h.id == sim.activeHeroId) sim.activeWeapon else com.example.game.WeaponType.FIST
        val hasWeapon = heldWeapon != com.example.game.WeaponType.FIST
        val isSnowball = heldWeapon == com.example.game.WeaponType.SNOWBALL
        val rightPitch = if (hasWeapon && !isSnowball) -82f else if (isSnowball) -48f else rightArmPitch
        val rightFwd = if (hasWeapon && !isSnowball) 0.28f else if (isSnowball) 0.22f else if (h.punchTimer > 0f && h.punchHand == 1) 0.38f * punchExtend else 0f
        drawLocal(0.44f, 1.16f, rightFwd, 0.22f, 0.68f, 0.24f, h.sleeveColor, pitch = rightPitch)
        if (isSnowball) {
            drawLocal(0.44f, 1.12f, 0.42f, 0.22f, 0.22f, 0.22f, Color.rgb(245, 250, 255), mesh = MeshPrimitives.sphereLow)
        } else if (hasWeapon) {
            drawLocal(0.44f, 1.24f, 0.64f, 0.10f, 0.14f, 0.48f, Color.rgb(42, 46, 52))
        }

        drawLocal(0f, 1.88f, 0f, 0.62f, 0.62f, 0.56f, Color.rgb(228, 192, 168))
        drawLocal(0f, 2.15f, -0.02f, 0.65f, 0.18f, 0.60f, h.hairColor)
        drawLocal(0f, 1.92f, -0.26f, 0.64f, 0.54f, 0.12f, h.hairColor)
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
                2 -> Color.rgb(255, 126, 182)
                else -> Color.rgb(46, 213, 115)
            }
            drawLocal(0f, 2.65f + bob, 0f, 0.42f, 0.32f, 0.42f, markerColor, mesh = MeshPrimitives.cone, pitch = 180f, unlit = true)
        }
    }

    private fun drawParticles() {
        val particles = frameSnap.particles
        for (i in 0 until particles.size) {
            val p = particles[i]
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawMesh(MeshPrimitives.cube, p.x, p.y, p.z, p.size * alpha, p.size * alpha, p.size * alpha, p.color, alpha = alpha * 0.85f, unlit = true)
        }
    }
}
