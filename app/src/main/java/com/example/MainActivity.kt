package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.util.Log
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.game.GamePhase
import com.example.game.GameSaveStore
import com.example.game.GameSimulation
import com.example.game.LanMultiplayerManager
import com.example.game.MultiplayerMemberSnapshot
import com.example.game.NewYearMusicEngine
import com.example.game.SoundEngine
import com.example.gl.DymerkaRenderer
import com.example.ui.CompanyIntroOverlay
import com.example.ui.FullMapOverlay
import com.example.ui.GameControlsOverlay
import com.example.ui.GarageOverlay
import com.example.ui.InventoryOverlay
import com.example.ui.LoadingScreenOverlay
import com.example.ui.PauseMenuOverlay
import com.example.ui.PhoneOverlay
import com.example.ui.ShopOverlay
import com.example.ui.TitleScreenOverlay
import com.example.ui.TrainDestinationOverlay
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var soundEngine: SoundEngine
    private lateinit var newYearMusic: NewYearMusicEngine
    private lateinit var simulation: GameSimulation
    private lateinit var lanMultiplayer: LanMultiplayerManager
    private var glView: GLSurfaceView? = null
    private var appPaused = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        soundEngine = SoundEngine()
        newYearMusic = NewYearMusicEngine()
        simulation = GameSimulation(soundEngine)
        simulation.attachSaveStore(GameSaveStore(this))
        simulation.voice.attachContext(this)
        simulation.radio.start()
        lanMultiplayer = LanMultiplayerManager(applicationContext)

        setContent {
            MyApplicationTheme {
                DymerkaGameRoot(
                    sim = simulation,
                    soundEngine = soundEngine,
                    newYearMusic = newYearMusic,
                    lanMultiplayer = lanMultiplayer,
                    onGlViewCreated = { glView = it },
                )
            }
        }
        window.decorView.post {
            hideSystemBars()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        try {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } catch (t: Throwable) {
            Log.w("MainActivity", "hideSystemBars skipped", t)
        }
    }

    override fun onResume() {
        super.onResume()
        appPaused = false
        window.decorView.post { hideSystemBars() }
        simulation.radio.syncState(soundEngine.enabled, simulation.radio.inVehicle, false)
        newYearMusic.syncMenuState(
            inMenu = simulation.phase == GamePhase.TITLE,
            soundEnabled = soundEngine.enabled,
            appPaused = false,
        )
        try {
            glView?.onResume()
        } catch (t: Throwable) {
            Log.e("MainActivity", "glView.onResume failed", t)
        }
    }

    override fun onPause() {
        appPaused = true
        simulation.resetInput()
        simulation.radio.syncState(soundEngine.enabled, simulation.radio.inVehicle, true)
        newYearMusic.stop()
        try {
            glView?.onPause()
        } catch (t: Throwable) {
            Log.e("MainActivity", "glView.onPause failed", t)
        }
        super.onPause()
    }

    override fun onDestroy() {
        try {
            lanMultiplayer.release()
            simulation.voice.release()
            simulation.radio.release()
            newYearMusic.release()
            soundEngine.release()
        } catch (t: Throwable) {
            Log.w("MainActivity", "soundEngine.release failed", t)
        }
        super.onDestroy()
    }
}

@Composable
private fun DymerkaGameRoot(
    sim: GameSimulation,
    soundEngine: SoundEngine,
    newYearMusic: NewYearMusicEngine,
    lanMultiplayer: LanMultiplayerManager,
    onGlViewCreated: (GLSurfaceView) -> Unit,
) {
    var hud by remember { mutableStateOf(sim.buildHudSnapshot()) }
    val lanState by lanMultiplayer.state.collectAsState()
    var lastHandledStartSignal by remember { mutableStateOf(0L) }
    var showIntro by remember { mutableStateOf(true) }
    var showInventory by remember { mutableStateOf(false) }
    var showLoadingScreen by remember { mutableStateOf(false) }
    var pendingLoadSlot by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(hud.phase, hud.soundEnabled, showIntro, showLoadingScreen) {
        newYearMusic.syncMenuState(
            inMenu = hud.phase == GamePhase.TITLE && !showIntro && !showLoadingScreen,
            soundEnabled = hud.soundEnabled,
            appPaused = false,
        )
    }

    // Wire low-latency direct position callbacks from LAN IO threads
    LaunchedEffect(lanMultiplayer) {
        lanMultiplayer.onRemotePositionsUpdated = { remotes ->
            sim.updateRemoteLanPositions(remotes)
        }
        lanMultiplayer.onRoomClosedByHost = {
            sim.clearMultiplayerRoom()
        }
    }

    // Sync LAN roster & assigned heroes into GameSimulation
    LaunchedEffect(lanState.isConnected, lanState.roomCode, lanState.isHost, lanState.members) {
        val code = lanState.roomCode
        if (!lanState.isConnected || code == null) {
            sim.clearMultiplayerRoom()
            hud = sim.buildHudSnapshot()
        } else {
            val snapshots = lanState.members.mapIndexed { idx, m ->
                MultiplayerMemberSnapshot(
                    id = idx + 1,
                    nickname = m.nickname,
                    assignedHeroId = m.assignedHeroId,
                    isHost = m.isHost,
                    uid = m.clientId,
                )
            }
            val remoteTransforms = lanState.members
                .filter { it.clientId != lanState.myClientId }
                .map { m -> m.assignedHeroId to Triple(m.x, m.y, m.z) }
            val remoteYaws = lanState.members
                .filter { it.clientId != lanState.myClientId }
                .associate { m -> m.assignedHeroId to m.yaw }
            sim.applyRemoteRoomState(
                roomCode = code,
                myUid = lanState.myClientId,
                isHost = lanState.isHost,
                members = snapshots,
                remoteTransforms = remoteTransforms,
                remoteYaws = remoteYaws,
            )
            hud = sim.buildHudSnapshot()
        }
    }

    // Auto-start all devices simultaneously when host hits СТАРТ ГРИ
    LaunchedEffect(lanState.startSignalId) {
        if (lanState.startSignalId > lastHandledStartSignal && lanState.isConnected) {
            lastHandledStartSignal = lanState.startSignalId
            if (hud.phase == GamePhase.TITLE && !showLoadingScreen) {
                pendingLoadSlot = null
                showLoadingScreen = true
                newYearMusic.stop()
            }
        }
    }

    // Replicate local position over LAN at ~12 Hz during gameplay; stop UDP discovery while playing
    LaunchedEffect(lanState.isConnected, hud.phase) {
        if (hud.phase == GamePhase.PLAYING) {
            lanMultiplayer.stopDiscovery()
        }
        if (!lanState.isConnected || hud.phase != GamePhase.PLAYING) return@LaunchedEffect
        while (isActive) {
            val snap = sim.buildHudSnapshot()
            if (snap.phase == GamePhase.PLAYING) {
                val tf = sim.getLocalPlayerTransform()
                lanMultiplayer.sendLocalPosition(
                    heroId = snap.activeHeroId,
                    x = tf.x,
                    y = tf.y,
                    z = tf.z,
                    yaw = tf.yaw,
                    inVehicle = snap.inVehicle,
                )
            }
            delay(85L)
        }
    }

    BackHandler(enabled = hud.phase != GamePhase.TITLE || hud.showGarage || hud.showMap || hud.showPhone || hud.showTrainDestinations || hud.activeShop != null) {
        when {
            hud.showTrainDestinations -> {
                sim.closeTrainDestinations()
                hud = sim.buildHudSnapshot()
            }
            hud.activeShop != null -> {
                sim.closeShop()
                hud = sim.buildHudSnapshot()
            }
            hud.showPhone -> {
                sim.setPhoneVisible(false)
                hud = sim.buildHudSnapshot()
            }
            hud.showMap -> {
                sim.setMapVisible(false)
                hud = sim.buildHudSnapshot()
            }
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
                    setEGLConfigChooser(SafeEglConfigChooser())
                    preserveEGLContextOnPause = true
                    setRenderer(
                        DymerkaRenderer(
                            context = ctx,
                            sim = sim,
                            onHudUpdate = { snapshot ->
                                if (isAttachedToWindow) {
                                    post { hud = snapshot }
                                }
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
                        pendingLoadSlot = null
                        showLoadingScreen = true
                        newYearMusic.stop()
                    },
                    onLoadSlot = { slot ->
                        pendingLoadSlot = slot
                        showLoadingScreen = true
                        newYearMusic.stop()
                    },
                    onSetLocalNickname = { name ->
                        sim.setLocalNickname(name)
                        hud = sim.buildHudSnapshot()
                    },
                    onOpenInventory = { showInventory = true },
                    onToggleSound = {
                        sim.toggleSound()
                        hud = sim.buildHudSnapshot()
                    },
                    lanState = lanState,
                    onLanStartDiscovery = { lanMultiplayer.startDiscovery() },
                    onLanRefreshRooms = { lanMultiplayer.refreshRooms() },
                    onLanClearMessages = { lanMultiplayer.clearMessages() },
                    onLanCreateRoom = { hostNick -> lanMultiplayer.createRoom(hostNick) },
                    onLanJoinRoom = { code, guestNick, manualIp ->
                        lanMultiplayer.joinRoom(code, guestNick, manualIp)
                    },
                    onLanAssignRole = { targetClientId, heroId ->
                        lanMultiplayer.assignRole(targetClientId, heroId)
                    },
                    onLanLeaveRoom = { lanMultiplayer.leaveRoom() },
                    onLanStartGame = { lanMultiplayer.startGameForRoom() },
                )
            }
            GamePhase.PLAYING -> {
                if (!hud.showGarage && !hud.showMap && !hud.showPhone && !hud.showTrainDestinations && hud.activeShop == null) {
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
                        onOpenMap = {
                            sim.setMapVisible(true)
                            hud = sim.buildHudSnapshot()
                        },
                        onSaveGame = {
                            sim.saveGame()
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
                        onNextRadio = {
                            sim.nextRadioStation()
                            hud = sim.buildHudSnapshot()
                        },
                        onRobBank = {
                            sim.triggerBankRobbery()
                            hud = sim.buildHudSnapshot()
                        },
                        onOpenPhone = {
                            sim.setPhoneVisible(true)
                            hud = sim.buildHudSnapshot()
                        },
                        onEnterBuilding = {
                            sim.enterNearbyBuilding()
                            hud = sim.buildHudSnapshot()
                        },
                        onExitBuilding = {
                            sim.exitInterior()
                            hud = sim.buildHudSnapshot()
                        },
                        onOpenShop = {
                            sim.openShop()
                            hud = sim.buildHudSnapshot()
                        },
                        onCycleWeapon = {
                            sim.cycleWeapon()
                            hud = sim.buildHudSnapshot()
                        },
                        onPetCat = {
                            sim.petActiveCat()
                            hud = sim.buildHudSnapshot()
                        },
                        onBoardTrain = {
                            sim.boardTrain()
                            hud = sim.buildHudSnapshot()
                        },
                        onExitTrain = {
                            sim.exitTrainToPlatform()
                            hud = sim.buildHudSnapshot()
                        },
                        onSwitchTrainCompartment = {
                            sim.switchTrainCompartment()
                            hud = sim.buildHudSnapshot()
                        },
                        onOpenTrainDestinations = {
                            sim.openTrainDestinations()
                            hud = sim.buildHudSnapshot()
                        },
                    )
                }
            }
            GamePhase.PAUSED -> {
                if (!hud.showGarage && !hud.showMap) {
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
                        onOpenMap = {
                            sim.setMapVisible(true)
                            hud = sim.buildHudSnapshot()
                        },
                        onOpenInventory = { showInventory = true },
                        onSaveSlot = { slot ->
                            sim.saveGame(slot)
                            hud = sim.buildHudSnapshot()
                        },
                        onLoadSlot = { slot ->
                            sim.loadGame(slot)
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

        if (hud.showMap) {
            FullMapOverlay(
                hud = hud,
                onClose = {
                    sim.setMapVisible(false)
                    hud = sim.buildHudSnapshot()
                },
                onSaveGame = {
                    sim.saveGame()
                    hud = sim.buildHudSnapshot()
                },
                onLoadGame = {
                    sim.loadGame()
                    hud = sim.buildHudSnapshot()
                },
                onTeleportTo = { x, z, label ->
                    sim.teleportTo(x, z, label)
                    hud = sim.buildHudSnapshot()
                },
            )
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

        if (hud.showPhone) {
            PhoneOverlay(
                hud = hud,
                onDialBeep = { soundEngine.playPhoneBeep() },
                onDialEmergency = { number, service ->
                    sim.dialEmergency(number, service)
                    hud = sim.buildHudSnapshot()
                },
                onOpenMap = {
                    sim.setMapVisible(true)
                    hud = sim.buildHudSnapshot()
                },
                onOpenGarage = {
                    sim.setGarageVisible(true)
                    hud = sim.buildHudSnapshot()
                },
                onNextRadio = {
                    sim.nextRadioStation()
                    hud = sim.buildHudSnapshot()
                },
                onSelectRadio = { station ->
                    sim.selectRadioStation(station)
                    hud = sim.buildHudSnapshot()
                },
                onToggleRadioEverywhere = {
                    sim.toggleRadioEverywhere()
                    hud = sim.buildHudSnapshot()
                },
                onClose = {
                    sim.setPhoneVisible(false)
                    hud = sim.buildHudSnapshot()
                },
            )
        }

        hud.activeShop?.let { shopKind ->
            ShopOverlay(
                hud = hud,
                shopKind = shopKind,
                onClose = {
                    sim.closeShop()
                    hud = sim.buildHudSnapshot()
                },
                onBuySenseiOutfit = { heroId, name, shirt, sleeve, pants, shoe, price ->
                    sim.buySenseiOutfit(heroId, name, shirt, sleeve, pants, shoe, price)
                    hud = sim.buildHudSnapshot()
                },
                onBuyWeapon = { weapon ->
                    sim.buyShopWeapon(weapon)
                    hud = sim.buildHudSnapshot()
                },
                onBuyAmmoPack = { amount, price ->
                    sim.buyAmmoPack(amount, price)
                    hud = sim.buildHudSnapshot()
                },
                onStartRangeTraining = {
                    sim.startRangeTraining()
                    hud = sim.buildHudSnapshot()
                },
                onBuyKopieykaItem = { title, heal, price ->
                    sim.buyKopieykaItem(title, heal, price)
                    hud = sim.buildHudSnapshot()
                },
                onBuyAvroraItem = { title, armor, heal, price ->
                    sim.buyAvroraItem(title, armor, heal, price)
                    hud = sim.buildHudSnapshot()
                },
                onBuyShawarmaItem = { title, armor, heal, price ->
                    sim.buyShawarmaItem(title, armor, heal, price)
                    hud = sim.buildHudSnapshot()
                },
            )
        }

        if (hud.showTrainDestinations) {
            TrainDestinationOverlay(
                hud = hud,
                onSelectDestination = { dest ->
                    sim.travelToCity(dest)
                    hud = sim.buildHudSnapshot()
                },
                onClose = {
                    sim.closeTrainDestinations()
                    hud = sim.buildHudSnapshot()
                },
            )
        }

        if (showInventory) {
            InventoryOverlay(
                hud = hud,
                canUseConsumables = hud.phase != GamePhase.TITLE,
                onUseItem = { kind ->
                    sim.useInventoryItem(kind)
                    hud = sim.buildHudSnapshot()
                },
                onClose = { showInventory = false },
            )
        }

        if (showLoadingScreen) {
            val activeHeroName = when (hud.activeHeroId) {
                1 -> hud.hero2Name
                2 -> hud.hero3Name
                else -> hud.hero1Name
            }
            LoadingScreenOverlay(
                playerNickname = hud.playerNickname,
                heroName = activeHeroName,
                onLoaded = {
                    val slot = pendingLoadSlot
                    pendingLoadSlot = null
                    showLoadingScreen = false
                    if (slot != null) sim.loadGame(slot) else sim.startGame()
                    hud = sim.buildHudSnapshot()
                },
            )
        }

        if (showIntro) {
            CompanyIntroOverlay(
                onPlayIntroSound = { soundEngine.playCompanyIntro() },
                onFinished = { showIntro = false },
            )
        }
    }
}

private class SafeEglConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val candidates = arrayOf(
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 24,
                EGL10.EGL_NONE,
            ),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 24,
                EGL10.EGL_NONE,
            ),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE,
            ),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE,
            ),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_RED_SIZE, 5,
                EGL10.EGL_GREEN_SIZE, 6,
                EGL10.EGL_BLUE_SIZE, 5,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE,
            ),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_NONE,
            ),
        )
        val numConfigs = IntArray(1)
        for (spec in candidates) {
            if (egl.eglChooseConfig(display, spec, null, 0, numConfigs) && numConfigs[0] > 0) {
                val configs = arrayOfNulls<EGLConfig>(numConfigs[0])
                if (egl.eglChooseConfig(display, spec, configs, numConfigs[0], numConfigs)) {
                    val chosen = configs.firstOrNull { it != null }
                    if (chosen != null) return chosen
                }
            }
        }
        val allCount = IntArray(1)
        egl.eglGetConfigs(display, null, 0, allCount)
        val fallbackConfigs = arrayOfNulls<EGLConfig>(allCount[0].coerceAtLeast(1))
        egl.eglGetConfigs(display, fallbackConfigs, fallbackConfigs.size, allCount)
        return fallbackConfigs.firstOrNull { it != null }
            ?: throw IllegalStateException("No EGL configs available on this device")
    }
}
