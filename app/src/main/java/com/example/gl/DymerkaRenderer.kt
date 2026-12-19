package com.example.gl

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.Building
import com.example.game.BuildingKind
import com.example.game.DymerkaWorldData
import com.example.game.GameHudState
import com.example.game.GameSimulation
import com.example.game.HeroState
import com.example.game.TimeOfDay
import com.example.game.VehicleState
import com.example.game.VehicleType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class DymerkaRenderer(
    private val context: Context,
    private val sim: GameSimulation,
    private val onHudUpdate: (GameHudState) -> Unit,
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    private val textures = TextureFactory(context)

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNanos = 0L
    private var hudTimer = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        shader.init()
        MeshPrimitives.init()
        textures.init()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 58f, aspect, 0.5f, 340f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        sim.step(dt)
        hudTimer += dt
        if (hudTimer >= 0.055f) {
            hudTimer = 0f
            onHudUpdate(sim.buildHudSnapshot())
        }

        // Atmosphere per TimeOfDay
        val nightFactor = when (sim.timeOfDay) {
            TimeOfDay.DAY -> 0f
            TimeOfDay.SUNSET -> 0.22f
            TimeOfDay.NIGHT -> 1f
        }
        val (skyTopR, skyTopG, skyTopB) = when (sim.timeOfDay) {
            TimeOfDay.SUNSET -> Triple(0.28f, 0.34f, 0.62f)
            TimeOfDay.DAY -> Triple(0.22f, 0.58f, 0.94f)
            TimeOfDay.NIGHT -> Triple(0.03f, 0.05f, 0.13f)
        }
        val (horR, horG, horB) = when (sim.timeOfDay) {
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
        GLES20.glUniform3f(shader.uCameraPos, sim.camX, sim.camY, sim.camZ)
        GLES20.glUniform3f(shader.uFogColor, skyTopR, skyTopG, skyTopB)
        GLES20.glUniform3f(shader.uFogHorizonColor, horR, horG, horB)
        GLES20.glUniform1f(shader.uFogStart, 78f)
        GLES20.glUniform1f(shader.uFogEnd, 200f)
        GLES20.glUniform1f(shader.uTime, sim.worldTime)
        GLES20.glUniform1f(shader.uNightFactor, nightFactor)

        when (sim.timeOfDay) {
            TimeOfDay.SUNSET -> {
                GLES20.glUniform3f(shader.uLightDir, 0.72f, 0.34f, 0.55f)
                GLES20.glUniform3f(shader.uSkyAmbient, 0.52f, 0.42f, 0.46f)
                GLES20.glUniform3f(shader.uGroundAmbient, 0.30f, 0.22f, 0.18f)
                GLES20.glUniform3f(shader.uLightColor, 1.0f, 0.76f, 0.46f)
            }
            TimeOfDay.DAY -> {
                GLES20.glUniform3f(shader.uLightDir, 0.45f, 0.85f, 0.35f)
                GLES20.glUniform3f(shader.uSkyAmbient, 0.58f, 0.64f, 0.74f)
                GLES20.glUniform3f(shader.uGroundAmbient, 0.36f, 0.36f, 0.32f)
                GLES20.glUniform3f(shader.uLightColor, 1.0f, 0.96f, 0.88f)
            }
            TimeOfDay.NIGHT -> {
                GLES20.glUniform3f(shader.uLightDir, -0.35f, 0.75f, 0.4f)
                GLES20.glUniform3f(shader.uSkyAmbient, 0.24f, 0.30f, 0.46f)
                GLES20.glUniform3f(shader.uGroundAmbient, 0.12f, 0.14f, 0.22f)
                GLES20.glUniform3f(shader.uLightColor, 0.54f, 0.66f, 0.94f)
            }
        }

        drawSkyDome()
        drawGroundAndRoads()
        drawFootballPitch()
        drawLakeAndPier()
        drawRailwayAndTrain()
        drawBuildings()
        drawBusStops()
        drawCentralFlags()
        drawRamps()
        drawTrees()
        drawLamps()
        drawGasPad()
        drawCoins()
        drawMissionBeacons()
        drawVehicles()
        drawHeroes()
        drawParticles()
    }

    private fun drawMesh(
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
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (yaw != 0f) Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        if (pitch != 0f) Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        if (roll != 0f) Matrix.rotateM(modelMatrix, 0, roll, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(
            shader.uColor,
            Color.red(color) / 255f,
            Color.green(color) / 255f,
            Color.blue(color) / 255f,
            alpha,
        )
        GLES20.glUniform1f(shader.uUnlit, if (unlit) 1f else 0f)
        GLES20.glUniform1f(shader.uShaderMode, shaderMode)
        GLES20.glUniform1f(shader.uSpecular, specular)
        if (textureId != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glUniform1i(shader.uTexture, 0)
            GLES20.glUniform1f(shader.uUseTexture, 1f)
        } else {
            GLES20.glUniform1f(shader.uUseTexture, 0f)
        }
        mesh.draw(shader)
    }

    private fun drawSkyDome() {
        GLES20.glDepthMask(false)
        drawMesh(
            MeshPrimitives.sphereLow,
            sim.camX, sim.camY, sim.camZ,
            420f, 420f, 420f,
            Color.WHITE,
            unlit = true,
            shaderMode = 4f,
        )
        GLES20.glDepthMask(true)
    }

    private fun drawGroundAndRoads() {
        drawMesh(
            MeshPrimitives.flatQuad,
            0f, -0.02f, 0f,
            360f, 1f, 360f,
            Color.WHITE,
            textureId = textures.grass,
            specular = 0.02f,
        )
        for (r in DymerkaWorldData.roads) {
            val tex = when {
                r.isSidewalk -> textures.plaza
                r.horizontal -> textures.roadH
                else -> textures.roadV
            }
            val y = if (r.isSidewalk) 0.01f else 0.04f
            drawMesh(
                MeshPrimitives.flatQuad,
                r.x, y, r.z,
                r.halfW * 2f, 1f, r.halfD * 2f,
                Color.WHITE,
                textureId = tex,
                specular = if (r.isSidewalk) 0.05f else 0.14f,
            )
        }
        drawMesh(
            MeshPrimitives.flatQuad,
            0f, 0.05f, 0f,
            15f, 1f, 15f,
            Color.rgb(54, 58, 68),
            specular = 0.14f,
        )
    }

    private fun drawFootballPitch() {
        // School sports ground beside Димерський Ліцей
        val px = 34f
        val pz = -40f
        drawMesh(MeshPrimitives.flatQuad, px, 0.02f, pz, 22f, 1f, 12f, Color.rgb(52, 162, 72))
        // White field markings
        drawMesh(MeshPrimitives.flatQuad, px, 0.03f, pz, 21f, 1f, 0.25f, Color.WHITE)
        drawMesh(MeshPrimitives.flatQuad, px, 0.03f, pz - 5.5f, 21f, 1f, 0.25f, Color.WHITE)
        drawMesh(MeshPrimitives.flatQuad, px, 0.03f, pz + 5.5f, 21f, 1f, 0.25f, Color.WHITE)
        // Goals
        for (dx in listOf(-10.5f, 10.5f)) {
            drawMesh(MeshPrimitives.cube, px + dx, 1.1f, pz - 1.8f, 0.18f, 2.2f, 0.18f, Color.WHITE)
            drawMesh(MeshPrimitives.cube, px + dx, 1.1f, pz + 1.8f, 0.18f, 2.2f, 0.18f, Color.WHITE)
            drawMesh(MeshPrimitives.cube, px + dx, 2.2f, pz, 0.18f, 0.18f, 3.8f, Color.WHITE)
        }
    }

    private fun drawLakeAndPier() {
        // Sandy shore border
        drawMesh(
            MeshPrimitives.flatQuad,
            DymerkaWorldData.LAKE_X, 0.02f, DymerkaWorldData.LAKE_Z,
            DymerkaWorldData.LAKE_HALF_W * 2f + 5f, 1f, DymerkaWorldData.LAKE_HALF_D * 2f + 5f,
            Color.rgb(212, 194, 146),
        )
        // Animated shimmering water shader (mode = 1)
        drawMesh(
            MeshPrimitives.flatQuad,
            DymerkaWorldData.LAKE_X, 0.08f, DymerkaWorldData.LAKE_Z,
            DymerkaWorldData.LAKE_HALF_W * 2f, 1f, DymerkaWorldData.LAKE_HALF_D * 2f,
            Color.WHITE,
            textureId = textures.water,
            alpha = 0.92f,
            shaderMode = 1f,
            specular = 0.85f,
        )
        // Wooden pier extending into lake
        drawMesh(
            MeshPrimitives.cube,
            DymerkaWorldData.LAKE_X - DymerkaWorldData.LAKE_HALF_W + 4.5f, 0.35f, DymerkaWorldData.LAKE_Z + 2f,
            10f, 0.25f, 3.2f,
            Color.rgb(138, 92, 52),
        )
    }

    private fun drawBusStops() {
        for ((bx, bz) in DymerkaWorldData.busStops) {
            drawMesh(MeshPrimitives.cube, bx, 1.4f, bz, 4.4f, 2.8f, 0.2f, Color.rgb(66, 84, 112))
            drawMesh(MeshPrimitives.cube, bx, 2.85f, bz + 0.9f, 4.8f, 0.18f, 2.2f, Color.rgb(24, 62, 128))
            drawMesh(
                MeshPrimitives.frontFaceQuad,
                bx, 2.15f, bz + 0.14f,
                4.2f, 1.25f, 1f,
                Color.WHITE,
                textureId = textures.signBusStop,
                unlit = true,
            )
        }
    }

    private fun drawRailwayAndTrain() {
        val z = DymerkaWorldData.RAIL_Z
        drawMesh(MeshPrimitives.flatQuad, 0f, 0.02f, z, 280f, 1f, 7f, Color.rgb(122, 118, 112))
        drawMesh(MeshPrimitives.cube, 0f, 0.14f, z - 1.2f, 280f, 0.18f, 0.22f, Color.rgb(168, 174, 184), specular = 0.5f)
        drawMesh(MeshPrimitives.cube, 0f, 0.14f, z + 1.2f, 280f, 0.18f, 0.22f, Color.rgb(168, 174, 184), specular = 0.5f)

        for (i in 0 until 3) {
            val cx = sim.trainX - i * 15.5f
            drawMesh(MeshPrimitives.cube, cx, 1.9f, z, 14f, 3.1f, 3.1f, Color.rgb(222, 232, 244), shaderMode = 2f, specular = 0.45f)
            drawMesh(MeshPrimitives.cube, cx, 1.55f, z, 14.08f, 0.55f, 3.16f, Color.rgb(22, 106, 198))
            drawMesh(MeshPrimitives.cube, cx, 1.15f, z, 14.08f, 0.28f, 3.16f, Color.rgb(255, 204, 24))
            drawMesh(MeshPrimitives.cube, cx, 3.55f, z, 13.8f, 0.3f, 3.0f, Color.rgb(88, 96, 108))
            if (i == 0) {
                drawMesh(MeshPrimitives.cube, cx + 7.05f, 1.6f, z, 0.2f, 0.55f, 0.9f, Color.rgb(255, 242, 172), unlit = true)
            }
        }
    }

    private fun drawBuildings() {
        for (b in DymerkaWorldData.buildings) {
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
            BuildingKind.MONUMENT -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 1.8f, b.z, 1.8f, 3.6f, 1.8f, Color.rgb(232, 226, 214))
                drawMesh(
                    MeshPrimitives.sphereLow,
                    b.x, b.height + 4.3f, b.z,
                    2.0f, 2.0f, 2.0f,
                    Color.rgb(255, 204, 34),
                    shaderMode = 2f,
                    specular = 0.95f,
                )
                drawMesh(
                    MeshPrimitives.frontFaceQuad,
                    b.x, b.height * 0.58f, b.z + b.halfD + 0.08f,
                    4.4f, 1.4f, 1f,
                    Color.WHITE,
                    textureId = textures.signDymerka,
                    unlit = true,
                )
            }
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
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, 5.2f, b.z - 4.85f, 9.5f, 2.8f, 1f, Color.WHITE, textureId = textures.signGas, unlit = true)
            }
            BuildingKind.FORA -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.5f, b.z, w + 0.8f, 1.0f, d + 0.8f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.9f, b.z + b.halfD + 0.12f, 12f, 3.6f, 1f, Color.WHITE, textureId = textures.signFora, unlit = true)
            }
            BuildingKind.ATB -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.4f, b.z, w + 0.8f, 0.8f, d + 0.8f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.0f, b.z - b.halfD - 0.12f, 11f, 3.2f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signAtb, unlit = true)
            }
            BuildingKind.NOVA_POSHTA -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.35f, b.z, w + 0.6f, 0.7f, d + 0.6f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.9f, b.z + b.halfD + 0.12f, 9.5f, 2.8f, 1f, Color.WHITE, textureId = textures.signNovaPoshta, unlit = true)
            }
            BuildingKind.TOWN_HALL -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.8f, b.z, w + 1.2f, 3.6f, d + 1.2f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.2f, b.z + b.halfD + 0.12f, 12f, 3.0f, 1f, Color.WHITE, textureId = textures.signTownHall, unlit = true)
            }
            BuildingKind.PHARMACY -> {
                drawMesh(MeshPrimitives.cube, b.x, b.height + 0.35f, b.z, w + 0.6f, 0.7f, d + 0.6f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.9f, b.z - b.halfD - 0.12f, 8.2f, 2.5f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signPharmacy, unlit = true)
            }
            BuildingKind.SCHOOL -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 2.0f, b.z, w + 1.2f, 4.0f, d + 1.2f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 1.2f, b.z + b.halfD + 0.12f, 11f, 3.2f, 1f, Color.WHITE, textureId = textures.signSchool, unlit = true)
            }
            BuildingKind.CAFE -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.6f, b.z, w + 1.0f, 3.2f, d + 1.0f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.9f, b.z - b.halfD - 0.12f, 8.5f, 2.6f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signCafe, unlit = true)
            }
            BuildingKind.STATION -> {
                drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.4f, b.z, w + 1.4f, 2.8f, d + 1.4f, b.roofColor)
                drawMesh(MeshPrimitives.frontFaceQuad, b.x, b.height - 0.6f, b.z - b.halfD - 0.12f, 12f, 3.4f, 1f, Color.WHITE, yaw = 180f, textureId = textures.signStation, unlit = true)
            }
            else -> {
                if (b.hasGableRoof) {
                    drawMesh(MeshPrimitives.gableRoof, b.x, b.height + 1.6f, b.z, w + 0.9f, 3.2f, d + 0.9f, b.roofColor)
                } else {
                    drawMesh(MeshPrimitives.cube, b.x, b.height + 0.3f, b.z, w + 0.5f, 0.6f, d + 0.5f, b.roofColor)
                }
            }
        }
    }

    private fun drawCentralFlags() {
        DymerkaWorldData.flagPositions.forEachIndexed { idx, (fx, fz) ->
            drawMesh(MeshPrimitives.cylinder, fx, 5.2f, fz, 0.18f, 10.4f, 0.18f, Color.rgb(220, 224, 230), specular = 0.7f)
            val flutter = sin(sim.worldTime * 4f + idx) * 8f
            drawMesh(
                MeshPrimitives.cube,
                fx + 1.4f, 9.4f, fz,
                2.8f, 1.7f, 0.1f,
                Color.WHITE,
                yaw = flutter,
                textureId = textures.flagUa,
                unlit = true,
            )
        }
    }

    private fun drawRamps() {
        for (ramp in DymerkaWorldData.ramps) {
            drawMesh(
                MeshPrimitives.rampWedge,
                ramp.x, ramp.height * 0.5f, ramp.z,
                ramp.halfW * 2f, ramp.height, ramp.halfL * 2f,
                Color.WHITE,
                yaw = ramp.yaw,
                textureId = textures.rampStripes,
            )
        }
    }

    private fun drawTrees() {
        for (t in DymerkaWorldData.trees) {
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
            drawMesh(MeshPrimitives.cylinder, l.x, 3.2f, l.z, 0.22f, 6.4f, 0.22f, Color.rgb(66, 72, 82))
            drawMesh(MeshPrimitives.cube, l.x, 6.4f, l.z, 0.85f, 0.28f, 0.85f, bulbColor, unlit = isLit)
            if (sim.timeOfDay == TimeOfDay.NIGHT) {
                drawMesh(MeshPrimitives.flatQuad, l.x, 0.08f, l.z, 8.5f, 1f, 8.5f, Color.rgb(255, 210, 120), alpha = 0.16f, unlit = true)
            }
        }
    }

    private fun drawGasPad() {
        val pulse = 0.9f + sin(sim.worldTime * 3.5f) * 0.1f
        drawMesh(
            MeshPrimitives.openCylinder,
            DymerkaWorldData.GAS_PAD_X, 0.15f, DymerkaWorldData.GAS_PAD_Z,
            DymerkaWorldData.GAS_PAD_RADIUS * 1.4f * pulse, 0.35f, DymerkaWorldData.GAS_PAD_RADIUS * 1.4f * pulse,
            Color.rgb(42, 178, 255),
            alpha = 0.45f,
            unlit = true,
        )
    }

    private fun drawCoins() {
        val spin = sim.worldTime * 140f
        for (c in sim.snapshotCoins()) {
            if (c.collected) continue
            val bob = sin(sim.worldTime * 4f + c.id) * 0.22f
            drawMesh(
                MeshPrimitives.cylinder,
                c.x, c.y + bob, c.z,
                1.05f, 0.22f, 1.05f,
                Color.rgb(255, 214, 38),
                yaw = spin,
                pitch = 90f,
                shaderMode = 2f,
                specular = 1.0f,
            )
        }
    }

    private fun drawMissionBeacons() {
        val m = sim.activeMission
        if (m?.currentTarget != null) {
            val t = m.currentTarget!!
            val pulse = 0.92f + sin(sim.worldTime * 5f) * 0.12f
            drawMesh(MeshPrimitives.openCylinder, t.x, 4.5f, t.z, 6.4f * pulse, 9.0f, 6.4f * pulse, Color.rgb(255, 196, 24), alpha = 0.35f, unlit = true)
            drawMesh(MeshPrimitives.openCylinder, t.x, 0.3f, t.z, 7.2f * pulse, 0.5f, 7.2f * pulse, Color.rgb(34, 229, 139), alpha = 0.78f, unlit = true)
        } else {
            for (ms in DymerkaWorldData.missionStarts) {
                val pulse = 0.9f + sin(sim.worldTime * 3.5f + ms.x) * 0.1f
                drawMesh(MeshPrimitives.openCylinder, ms.x, 2.2f, ms.z, 4.2f * pulse, 4.4f, 4.2f * pulse, Color.rgb(255, 184, 0), alpha = 0.36f, unlit = true)
            }
        }
    }

    private fun drawVehicles() {
        for (v in sim.snapshotVehicles()) {
            drawVehicle(v)
        }
    }

    private fun drawVehicle(v: VehicleState) {
        val w = v.type.halfWidth * 2f
        val l = v.type.halfLength * 2f
        val bh = v.type.bodyHeight
        val ch = v.type.cabinHeight

        drawMesh(MeshPrimitives.flatQuad, v.x, 0.08f, v.z, w * 1.15f, 1f, l * 1.1f, Color.BLACK, yaw = v.yaw, alpha = 0.32f, unlit = true)

        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
        val sinY = sin(rad)
        val cosY = cos(rad)

        fun drawLocal(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, unlit: Boolean = false, roll: Float = 0f, extraPitch: Float = 0f, mode: Float = 2f, spec: Float = 0.72f) {
            val wx = v.x + lx * cosY + lz * sinY
            val wz = v.z - lx * sinY + lz * cosY
            drawMesh(mesh, wx, v.y + ly, wz, sx, sy, sz, col, yaw = v.yaw, pitch = v.pitch + extraPitch, roll = roll, unlit = unlit, shaderMode = mode, specular = spec)
        }

        // Glossy clearcoat paint shader (mode = 2)
        drawLocal(0f, 0.42f + bh * 0.5f, 0f, w, bh, l, v.color)

        if (v.type == VehicleType.MINIBUS) {
            drawLocal(0f, 0.42f + bh + ch * 0.45f, 0f, w * 0.96f, ch, l * 0.95f, v.color)
            drawLocal(0f, 0.42f + bh + ch * 0.42f, 0f, w * 0.98f, ch * 0.45f, l * 0.88f, Color.rgb(34, 52, 76), spec = 0.95f)
            drawLocal(0f, 0.65f, 0f, w + 0.05f, 0.2f, l + 0.02f, Color.rgb(32, 92, 186))
        } else if (v.type == VehicleType.SCOOTER) {
            drawLocal(0f, 0.95f, -0.25f, w * 0.72f, 0.28f, l * 0.55f, Color.rgb(42, 46, 56), mode = 0f)
            drawLocal(0f, 1.15f, 0.65f, w * 1.1f, 0.14f, 0.14f, Color.rgb(218, 224, 232))
            drawLocal(0f, 0.85f, 0.72f, 0.28f, 0.65f, 0.28f, v.color)
        } else {
            val cabinZ = if (v.type == VehicleType.SUV) -0.15f else -0.22f
            val cabinL = if (v.type == VehicleType.SUV) l * 0.66f else l * 0.5f
            val cabinCol = if (v.type == VehicleType.POLICE) Color.rgb(248, 250, 255) else v.color
            drawLocal(0f, 0.42f + bh + ch * 0.45f, cabinZ, w * 0.84f, ch, cabinL, cabinCol)
            drawLocal(0f, 0.42f + bh + ch * 0.45f, cabinZ, w * 0.86f, ch * 0.7f, cabinL * 0.92f, Color.rgb(26, 42, 68), spec = 0.98f)
        }

        if (v.type == VehicleType.POLICE) {
            drawLocal(0f, 0.42f + bh * 0.5f, 0f, w + 0.05f, 0.24f, l * 0.92f, Color.rgb(18, 98, 212))
            val flash = sin(v.sirenPhase) > 0f
            drawLocal(-0.35f, 0.42f + bh + ch + 0.1f, -0.1f, 0.48f, 0.22f, 0.36f, if (flash) Color.rgb(255, 36, 48) else Color.rgb(80, 12, 16), unlit = flash, mode = 0f)
            drawLocal(0.35f, 0.42f + bh + ch + 0.1f, -0.1f, 0.48f, 0.22f, 0.36f, if (!flash) Color.rgb(36, 128, 255) else Color.rgb(12, 34, 80), unlit = !flash, mode = 0f)
        }

        if (v.type == VehicleType.SPORT) {
            drawLocal(0f, 0.42f + bh + 0.28f, -v.type.halfLength + 0.25f, w * 0.95f, 0.14f, 0.48f, Color.rgb(28, 32, 40), mode = 0f)
        }

        drawLocal(-w * 0.34f, 0.72f, v.type.halfLength + 0.02f, 0.38f, 0.22f, 0.12f, Color.rgb(255, 244, 184), unlit = true, mode = 0f)
        drawLocal(w * 0.34f, 0.72f, v.type.halfLength + 0.02f, 0.38f, 0.22f, 0.12f, Color.rgb(255, 244, 184), unlit = true, mode = 0f)
        drawLocal(-w * 0.34f, 0.72f, -v.type.halfLength - 0.02f, 0.38f, 0.2f, 0.12f, Color.rgb(255, 42, 42), unlit = true, mode = 0f)
        drawLocal(w * 0.34f, 0.72f, -v.type.halfLength - 0.02f, 0.38f, 0.2f, 0.12f, Color.rgb(255, 42, 42), unlit = true, mode = 0f)

        val wheelR = if (v.type == VehicleType.SCOOTER) 0.56f else 0.74f
        val wxOff = if (v.type == VehicleType.SCOOTER) 0f else v.type.halfWidth - 0.05f
        val wzOff = v.type.halfLength * 0.65f
        val wheelPairs = if (v.type == VehicleType.SCOOTER) {
            listOf(0f to wzOff, 0f to -wzOff)
        } else {
            listOf(-wxOff to wzOff, wxOff to wzOff, -wxOff to -wzOff, wxOff to -wzOff)
        }
        for ((lx, lz) in wheelPairs) {
            drawLocal(lx, wheelR * 0.5f, lz, 0.32f, wheelR, wheelR, Color.rgb(28, 30, 36), MeshPrimitives.cylinder, roll = 90f, extraPitch = v.wheelSpin, mode = 0f, spec = 0.2f)
        }
    }

    private fun drawHeroes() {
        for (h in sim.snapshotHeroes()) {
            if (h.inVehicleId != null) continue
            drawHero(h)
        }
    }

    private fun drawHero(h: HeroState) {
        val faceTex = if (h.id == 0) textures.hero1Face else textures.hero2Face
        val swing = if (h.speed > 0.4f) sin(h.walkPhase) * 32f else 0f

        drawMesh(MeshPrimitives.flatQuad, h.x, 0.07f, h.z, 1.15f, 1f, 1.15f, Color.BLACK, alpha = 0.32f, unlit = true)

        val rad = Math.toRadians(h.yaw.toDouble()).toFloat()
        val sinY = sin(rad)
        val cosY = cos(rad)

        fun drawLocal(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: Int, mesh: MeshBuffer = MeshPrimitives.cube, pitch: Float = 0f, tex: Int = 0, unlit: Boolean = false) {
            val wx = h.x + lx * cosY + lz * sinY
            val wz = h.z - lx * sinY + lz * cosY
            drawMesh(mesh, wx, h.y + ly, wz, sx, sy, sz, col, yaw = h.yaw, pitch = pitch, textureId = tex, unlit = unlit)
        }

        drawLocal(-0.18f, 0.46f, 0f, 0.24f, 0.72f, 0.26f, h.pantsColor, pitch = swing)
        drawLocal(0.18f, 0.46f, 0f, 0.24f, 0.72f, 0.26f, h.pantsColor, pitch = -swing)
        drawLocal(-0.18f, 0.1f, 0.06f, 0.26f, 0.18f, 0.36f, h.shoeColor, pitch = swing)
        drawLocal(0.18f, 0.1f, 0.06f, 0.26f, 0.18f, 0.36f, h.shoeColor, pitch = -swing)

        drawLocal(0f, 1.16f, 0f, 0.62f, 0.76f, 0.34f, h.shirtColor)
        drawLocal(-0.44f, 1.16f, 0f, 0.22f, 0.68f, 0.24f, h.sleeveColor, pitch = -swing)
        drawLocal(0.44f, 1.16f, 0f, 0.22f, 0.68f, 0.24f, h.sleeveColor, pitch = swing)

        drawLocal(0f, 1.88f, 0f, 0.62f, 0.62f, 0.56f, Color.rgb(228, 192, 168))
        drawLocal(0f, 2.15f, -0.02f, 0.65f, 0.18f, 0.60f, h.hairColor)
        drawLocal(0f, 1.92f, -0.26f, 0.64f, 0.54f, 0.12f, h.hairColor)
        drawLocal(0f, 1.88f, 0.29f, 0.58f, 0.58f, 1f, Color.WHITE, mesh = MeshPrimitives.frontFaceQuad, tex = faceTex, unlit = true)

        if (h.id == sim.activeHeroId) {
            val bob = sin(sim.worldTime * 4.5f) * 0.1f
            drawLocal(0f, 2.65f + bob, 0f, 0.42f, 0.32f, 0.42f, Color.rgb(255, 196, 24), mesh = MeshPrimitives.cone, pitch = 180f, unlit = true)
        }
    }

    private fun drawParticles() {
        for (p in sim.snapshotParticles()) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawMesh(MeshPrimitives.cube, p.x, p.y, p.z, p.size * alpha, p.size * alpha, p.size * alpha, p.color, alpha = alpha * 0.85f, unlit = true)
        }
    }
}
