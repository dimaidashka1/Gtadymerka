package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.game.GamePhase
import com.example.game.GameSimulation
import com.example.game.SoundEngine
import com.example.gl.DymerkaRenderer
import com.example.ui.GameControlsOverlay
import com.example.ui.GarageOverlay
import com.example.ui.PauseMenuOverlay
import com.example.ui.TitleScreenOverlay
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private lateinit var soundEngine: SoundEngine
    private lateinit var simulation: GameSimulation
    private var glView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        soundEngine = SoundEngine()
        simulation = GameSimulation(soundEngine)

        setContent {
            MyApplicationTheme {
                DymerkaGameRoot(
                    sim = simulation,
                    onGlViewCreated = { glView = it },
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glView?.onResume()
    }

    override fun onPause() {
        simulation.resetInput()
        glView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        soundEngine.release()
        super.onDestroy()
    }
}

@Composable
private fun DymerkaGameRoot(
    sim: GameSimulation,
    onGlViewCreated: (GLSurfaceView) -> Unit,
) {
    var hud by remember { mutableStateOf(sim.buildHudSnapshot()) }

    BackHandler(enabled = hud.phase != GamePhase.TITLE || hud.showGarage) {
        when {
            hud.showGarage -> {
                sim.setGarageVisible(false)
                hud = sim.buildHudSnapshot()
            }
            hud.phase == GamePhase.PLAYING -> {
                sim.togglePause()
                hud = sim.buildHudSnapshot()
            }
            hud.phase == GamePhase.PAUSED -> {
                sim.togglePause()
                hud = sim.buildHudSnapshot()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                    preserveEGLContextOnPause = true
                    setRenderer(
                        DymerkaRenderer(
                            context = ctx,
                            sim = sim,
                            onHudUpdate = { snapshot ->
                                post { hud = snapshot }
                            },
                        ),
                    )
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    onGlViewCreated(this)
                }
            },
        )

        when (hud.phase) {
            GamePhase.TITLE -> {
                TitleScreenOverlay(
                    hud = hud,
                    onSelectHero = { id ->
                        sim.switchHero(id)
                        hud = sim.buildHudSnapshot()
                    },
                    onRenameHero = { id, name ->
                        sim.renameHero(id, name)
                        hud = sim.buildHudSnapshot()
                    },
                    onPlay = {
                        sim.startGame()
                        hud = sim.buildHudSnapshot()
                    },
                )
            }
            GamePhase.PLAYING -> {
                if (!hud.showGarage) {
                    GameControlsOverlay(
                        hud = hud,
                        input = sim.input,
                        onSwitchHero = {
                            sim.switchHero()
                            hud = sim.buildHudSnapshot()
                        },
                        onEnterExitVehicle = {
                            sim.toggleEnterExitVehicle()
                            hud = sim.buildHudSnapshot()
                        },
                        onToggleMission = {
                            sim.startNearbyMissionOrNext()
                            hud = sim.buildHudSnapshot()
                        },
                        onToggleCamera = {
                            sim.toggleCameraMode()
                            hud = sim.buildHudSnapshot()
                        },
                        onOpenGarage = {
                            sim.setGarageVisible(true)
                            hud = sim.buildHudSnapshot()
                        },
                        onCycleTime = {
                            sim.cycleTimeOfDay()
                            hud = sim.buildHudSnapshot()
                        },
                        onToggleSound = {
                            sim.toggleSound()
                            hud = sim.buildHudSnapshot()
                        },
                        onPause = {
                            sim.togglePause()
                            hud = sim.buildHudSnapshot()
                        },
                    )
                }
            }
            GamePhase.PAUSED -> {
                if (!hud.showGarage) {
                    PauseMenuOverlay(
                        hud = hud,
                        onResume = {
                            sim.togglePause()
                            hud = sim.buildHudSnapshot()
                        },
                        onOpenGarage = {
                            sim.setGarageVisible(true)
                            hud = sim.buildHudSnapshot()
                        },
                        onTriggerWanted = {
                            sim.triggerWantedStar()
                            hud = sim.buildHudSnapshot()
                        },
                        onClearWanted = {
                            sim.clearWantedStars()
                            hud = sim.buildHudSnapshot()
                        },
                        onReturnToTitle = {
                            sim.returnToTitle()
                            hud = sim.buildHudSnapshot()
                        },
                    )
                }
            }
        }

        if (hud.showGarage) {
            GarageOverlay(
                hud = hud,
                onDismiss = {
                    sim.setGarageVisible(false)
                    hud = sim.buildHudSnapshot()
                },
                onSpawnVehicle = { type, color ->
                    sim.spawnOrBuyVehicle(type, color)
                    hud = sim.buildHudSnapshot()
                },
                onRepaint = { color ->
                    sim.repaintCurrentVehicle(color)
                    hud = sim.buildHudSnapshot()
                },
                onUpgradeSpeed = {
                    sim.buySpeedUpgrade()
                    hud = sim.buildHudSnapshot()
                },
                onUpgradeNitro = {
                    sim.buyNitroUpgrade()
                    hud = sim.buildHudSnapshot()
                },
            )
        }
    }
}
