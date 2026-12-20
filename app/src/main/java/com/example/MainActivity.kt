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
import com.example.firebase.GoogleAuthHelper
import com.example.firebase.MultiplayerRepository
import com.example.firebase.findActivity
import com.example.game.GamePhase
import com.example.game.GameSaveStore
import com.example.game.GameSimulation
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
    private lateinit var authHelper: GoogleAuthHelper
    private lateinit var multiplayerRepo: MultiplayerRepository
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
        authHelper = GoogleAuthHelper(applicationContext)
        multiplayerRepo = MultiplayerRepository(applicationContext)

        setContent {
            MyApplicationTheme {
                DymerkaGameRoot(
                    sim = simulation,
                    soundEngine = soundEngine,
                    newYearMusic = newYearMusic,
                    authHelper = authHelper,
                    multiplayerRepo = multiplayerRepo,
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
            authHelper.release()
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
    authHelper: GoogleAuthHelper,
    multiplayerRepo: MultiplayerRepository,
    onGlViewCreated: (GLSurfaceView) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hud by remember { mutableStateOf(sim.buildHudSnapshot()) }
    val currentUser by authHelper.currentUser.collectAsState()
    val authBusy by authHelper.isBusy.collectAsState()
    var activeRoomCode by remember { mutableStateOf<String?>(null) }
    var roomBusy by remember { mutableStateOf(false) }
    var roomError by remember { mutableStateOf<String?>(null) }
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

    // Silent Credential Manager auto sign-in for returning Google users
    LaunchedEffect(Unit) {
        val activity = context.findActivity()
        if (activity != null && currentUser == null) {
            authHelper.attemptAutoSignIn(activity)
        }
    }

    // Observe active Firestore room & members while signed in
    LaunchedEffect(activeRoomCode, currentUser?.uid) {
        val code = activeRoomCode
        val uid = currentUser?.uid
        if (code == null || uid == null) {
            sim.clearMultiplayerRoom()
            hud = sim.buildHudSnapshot()
            return@LaunchedEffect
        }
        val roomJob = launch {
            try {
                multiplayerRepo.observeRoom(code).collect { roomDoc ->
                    if (roomDoc == null || roomDoc.status == "closed") {
                        activeRoomCode = null
                        sim.clearMultiplayerRoom()
                        roomError = "Кімната закрита."
                        hud = sim.buildHudSnapshot()
                    } else if (roomDoc.status == "playing" && hud.phase == GamePhase.TITLE) {
                        sim.startGame()
                        hud = sim.buildHudSnapshot()
                    }
                }
            } catch (_: Throwable) {
                roomError = "Втрачено зв'язок із кімнатою."
            }
        }
        val membersJob = launch {
            try {
                multiplayerRepo.observeMembers(code).collect { members ->
                    val amHost = members.any { it.uid == uid && it.isHost }
                    val snapshots = members.mapIndexed { idx, m ->
                        MultiplayerMemberSnapshot(
                            id = idx + 1,
                            nickname = m.nickname,
                            assignedHeroId = m.assignedHeroId,
                            isHost = m.isHost,
                            uid = m.uid,
                        )
                    }
                    val remoteTransforms = members
                        .filter { it.uid != uid }
                        .map { m -> m.assignedHeroId to Triple(m.x.toFloat(), m.y.toFloat(), m.z.toFloat()) }
                    val remoteYaws = members
                        .filter { it.uid != uid }
                        .associate { m -> m.assignedHeroId to m.yaw.toFloat() }
                    sim.applyRemoteRoomState(
                        roomCode = code,
                        myUid = uid,
                        isHost = amHost,
                        members = snapshots,
                        remoteTransforms = remoteTransforms,
                        remoteYaws = remoteYaws,
                    )
                    hud = sim.buildHudSnapshot()
                }
            } catch (_: Throwable) {
                roomError = "Помилка оновлення гравців."
            }
        }
        try {
            while (isActive) {
                if (sim.buildHudSnapshot().phase == GamePhase.PLAYING) {
                    val tf = sim.getLocalPlayerTransform()
                    multiplayerRepo.updateMyTransform(
                        roomCode = code,
                        x = tf.x,
                        y = tf.y,
                        z = tf.z,
                        yaw = tf.yaw,
                        activity = tf.activity,
                        nickname = tf.nickname,
                    )
                }
                delay(450L)
            }
        } finally {
            roomJob.cancel()
            membersJob.cancel()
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
                    onCheckNickname = { name ->
                        val ok = sim.checkAndSetNickname(name)
                        hud = sim.buildHudSnapshot()
                        ok
                    },
                    onCreateRoom = { hostNick ->
                        if (currentUser == null) {
                            roomError = "Спочатку увійдіть через Google."
                            ""
                        } else {
                            roomBusy = true
                            roomError = null
                            val tf = sim.getLocalPlayerTransform()
                            scope.launch {
                                val res = multiplayerRepo.createRoom(hostNick, tf.x, tf.y, tf.z, tf.yaw)
                                roomBusy = false
                                res.onSuccess { code ->
                                    activeRoomCode = code
                                }.onFailure { err ->
                                    roomError = err.message ?: "Не вдалося створити кімнату."
                                }
                            }
                            ""
                        }
                    },
                    onJoinRoom = { code, guestNick ->
                        if (currentUser == null) {
                            roomError = "Спочатку увійдіть через Google."
                            false
                        } else {
                            roomBusy = true
                            roomError = null
                            val tf = sim.getLocalPlayerTransform()
                            scope.launch {
                                val res = multiplayerRepo.joinRoom(code, guestNick, tf.x, tf.y, tf.z, tf.yaw)
                                roomBusy = false
                                res.onSuccess {
                                    activeRoomCode = code.trim()
                                }.onFailure { err ->
                                    roomError = err.message ?: "Кімнату не знайдено."
                                }
                            }
                            true
                        }
                    },
                    onAssignRole = { playerId, targetUid, heroId ->
                        val code = activeRoomCode
                        if (code != null && targetUid.isNotEmpty()) {
                            scope.launch {
                                multiplayerRepo.assignRole(code, targetUid, heroId)
                                    .onFailure { err -> roomError = err.message }
                            }
                        } else {
                            sim.assignPlayerRole(playerId, heroId)
                            hud = sim.buildHudSnapshot()
                        }
                    },
                    onLeaveRoom = {
                        val code = activeRoomCode
                        val wasHost = hud.multiplayerIsHost
                        if (code != null) {
                            activeRoomCode = null
                            sim.clearMultiplayerRoom()
                            hud = sim.buildHudSnapshot()
                            scope.launch {
                                multiplayerRepo.leaveRoom(code, wasHost)
                            }
                        }
                    },
                    onStartRoomGame = {
                        val code = activeRoomCode
                        if (code != null && hud.multiplayerIsHost) {
                            scope.launch {
                                multiplayerRepo.updateRoomStatus(code, "playing")
                            }
                        }
                    },
                    signedInEmail = currentUser?.email ?: currentUser?.displayName,
                    authBusy = authBusy,
                    roomBusy = roomBusy,
                    roomError = roomError,
                    onGoogleSignIn = {
                        val activity = context.findActivity() ?: return@TitleScreenOverlay
                        roomError = null
                        scope.launch {
                            authHelper.signInWithGoogle(activity)
                                .onFailure { err -> roomError = err.message }
                        }
                    },
                    onGoogleSignOut = {
                        val code = activeRoomCode
                        val wasHost = hud.multiplayerIsHost
                        activeRoomCode = null
                        sim.clearMultiplayerRoom()
                        hud = sim.buildHudSnapshot()
                        scope.launch {
                            if (code != null) multiplayerRepo.leaveRoom(code, wasHost)
                            authHelper.signOut()
                        }
                    },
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
