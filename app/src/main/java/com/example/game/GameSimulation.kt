package com.example.game

import android.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

class GameSimulation(
    private val sound: SoundEngine,
    val radio: UkrainianRadio = UkrainianRadio(),
    val voice: UkrainianVoiceEngine = UkrainianVoiceEngine(),
) {
    private val lock = Any()

    @Volatile var phase: GamePhase = GamePhase.TITLE
    @Volatile var timeOfDay: TimeOfDay = TimeOfDay.SUNSET
    @Volatile var cameraMode: CameraMode = CameraMode.FIRST_PERSON

    val heroes: List<HeroState> = listOf(
        HeroState(
            id = 0, name = "Діма",
            shirtColor = Color.rgb(168, 174, 168),
            sleeveColor = Color.rgb(36, 40, 48),
            pantsColor = Color.rgb(42, 54, 78),
            shoeColor = Color.rgb(238, 240, 244),
            hairColor = Color.rgb(66, 44, 28),
            x = -3.2f, y = 0f, z = 14.5f, yaw = 180f,
            aiGoalX = -24f, aiGoalZ = -60f, aiTimer = 6f, activityLabel = "Йде в Sensei",
        ),
        HeroState(
            id = 1, name = "Артем",
            shirtColor = Color.rgb(218, 42, 52),
            sleeveColor = Color.rgb(200, 32, 42),
            pantsColor = Color.rgb(36, 40, 50),
            shoeColor = Color.rgb(245, 245, 248),
            hairColor = Color.rgb(52, 36, 24),
            x = 2.8f, y = 0f, z = 15.2f, yaw = 180f,
            aiGoalX = 36f, aiGoalZ = -12f, aiTimer = 4f, activityLabel = "Біля Ліцею",
        ),
        HeroState(
            id = 2, name = "Каріна",
            shirtColor = Color.rgb(246, 192, 206),
            sleeveColor = Color.rgb(236, 172, 190),
            pantsColor = Color.rgb(52, 66, 98),
            shoeColor = Color.rgb(248, 248, 250),
            hairColor = Color.rgb(226, 198, 128),
            x = 0.0f, y = 0f, z = 16.5f, yaw = 180f,
            aiGoalX = 24f, aiGoalZ = 12f, aiTimer = 5f, activityLabel = "Прямує в Кафе",
        ),
        HeroState(
            id = 3, name = "Марко",
            shirtColor = Color.rgb(42, 186, 118),
            sleeveColor = Color.rgb(30, 148, 94),
            pantsColor = Color.rgb(38, 46, 62),
            shoeColor = Color.rgb(242, 244, 248),
            hairColor = Color.rgb(112, 82, 54),
            x = 5.4f, y = 0f, z = 14.2f, yaw = 180f,
            aiGoalX = -18f, aiGoalZ = 22f, aiTimer = 7f, activityLabel = "Гуляє парком",
        ),
    )

    // Precomputed static radar blips so HUD never rebuilds world-fixed markers 15x/sec
    private val staticRadarBlips: List<RadarBlip> = buildList {
        for ((gx, gz) in DymerkaWorldData.gasPads) {
            add(RadarBlip(gx, gz, BlipKind.GAS, Color.rgb(42, 168, 255)))
        }
        add(RadarBlip(DymerkaWorldData.BANK_ROB_X, DymerkaWorldData.BANK_ROB_Z, BlipKind.BANK, Color.rgb(255, 208, 38)))
        add(RadarBlip(DymerkaWorldData.POLICE_X, DymerkaWorldData.POLICE_Z, BlipKind.POLICE_STATION, Color.rgb(52, 128, 255)))
        add(RadarBlip(DymerkaWorldData.HOSPITAL_X, DymerkaWorldData.HOSPITAL_Z, BlipKind.HOSPITAL, Color.rgb(255, 68, 78)))
        add(RadarBlip(DymerkaWorldData.HOME_X, DymerkaWorldData.HOME_Z, BlipKind.HOME, Color.rgb(34, 229, 139)))
        add(RadarBlip(DymerkaWorldData.SAVE_X, DymerkaWorldData.SAVE_Z, BlipKind.SAVE, Color.rgb(52, 224, 255)))
        add(RadarBlip(DymerkaWorldData.MILITARY_BASE_X, DymerkaWorldData.MILITARY_BASE_Z, BlipKind.MILITARY_BASE, Color.rgb(128, 198, 78)))
        for (b in DymerkaWorldData.buildings) {
            if (DymerkaWorldData.shopKindForBuilding(b.kind) != null || b.kind == BuildingKind.SCHOOL) {
                val col = when (b.kind) {
                    BuildingKind.SENSEI -> Color.rgb(245, 198, 62)
                    BuildingKind.WEAPON_SHOP -> Color.rgb(255, 112, 62)
                    BuildingKind.KOPIEYKA -> Color.rgb(218, 42, 46)
                    BuildingKind.AVRORA -> Color.rgb(255, 220, 42)
                    BuildingKind.TECH_SHOP -> Color.rgb(24, 148, 255)
                    BuildingKind.SCHOOL -> Color.rgb(236, 178, 72)
                    else -> Color.rgb(72, 206, 132)
                }
                add(RadarBlip(b.x, b.z, BlipKind.SHOP, col))
            }
        }
        val mStarts = DymerkaWorldData.missionStarts
        for (ms in mStarts) {
            add(RadarBlip(ms.x, ms.z, BlipKind.MISSION_START, Color.rgb(255, 184, 0)))
        }
    }

    @Volatile var activeHeroId: Int = 0
    private var saveStore: GameSaveStore? = null
    private var cachedSaveSlots: List<SaveSlotSummary> = (0..9).map { SaveSlotSummary(it, false, 0, "") }
    private var cachedHasSavedGame: Boolean = false

    private fun refreshSaveSlotCache() {
        val store = saveStore
        if (store == null) {
            cachedSaveSlots = (0..9).map { SaveSlotSummary(it, false, 0, "") }
            cachedHasSavedGame = false
            return
        }
        val list = ArrayList<SaveSlotSummary>(10)
        var anySaved = false
        for (s in 0..9) {
            val saved = store.load(s)
            if (saved != null) anySaved = true
            list.add(
                SaveSlotSummary(
                    slotId = s,
                    exists = saved != null,
                    cash = saved?.cash ?: 0,
                    heroName = saved?.let { it.heroNames.getOrElse(it.activeHeroId) { "Діма" } } ?: "",
                ),
            )
        }
        cachedSaveSlots = list
        cachedHasSavedGame = anySaved
    }
    data class OnlinePlayerModel(
        val id: Int,
        var name: String,
        val heroId: Int,
        var x: Float,
        var z: Float,
        var yaw: Float,
        var activity: String,
    )

    val onlinePlayers: MutableList<OnlinePlayerModel> = mutableListOf(
        OnlinePlayerModel(1, "Артем99", 1, 16f, 18f, 0f, "Гуляє по Димерці"),
        OnlinePlayerModel(2, "Каріна_Про", 2, -22f, 25f, 90f, "У магазині Sensei"),
        OnlinePlayerModel(3, "Богдан_Укр", 0, 50f, -35f, 180f, "В поїзді Укрзалізниці"),
        OnlinePlayerModel(4, "Тарас_Бровари", 1, -65f, -45f, 45f, "Тренується в тирі"),
    )

    var playerNickname: String = "Player1"
    var nicknameError: String? = null
    var isOnlineMode: Boolean = false
    var shawarmaCount: Int = 1
    var winterTeaCount: Int = 1
    var snackCount: Int = 1
    var powerBankCount: Int = 1
    @Volatile var phoneBattery: Float = 100f
    var fastChargerOwned: Boolean = false
    var batterySaverOwned: Boolean = false
    var hdCameraLensOwned: Boolean = false
    var wirelessEarbudsOwned: Boolean = false
    private var chargeSfxCooldown: Float = 0f
    private var lowBatteryWarned: Boolean = false
    private var deadBatteryWarned: Boolean = false

    data class MultiplayerPlayerModel(
        val id: Int,
        val nickname: String,
        var assignedHeroId: Int,
        val isHost: Boolean,
        val uid: String = "",
    )

    var multiplayerRoomCode: String? = null
    val multiplayerPlayers: MutableList<MultiplayerPlayerModel> = mutableListOf()
    var multiplayerIsHost: Boolean = false
    var multiplayerJoinError: String? = null
    var multiplayerMyUid: String? = null
    @Volatile var remoteControlledHeroIds: Set<Int> = emptySet()

    // Air raid alert system: calm most of the time, occasional Yellow (Shahed) or Red (Missile/Ballistic)
    @Volatile var airAlertLevel: AirAlertLevel = AirAlertLevel.NONE
    private var airAlertTimer: Float = 75f
    private var airAlertSinceLabel: String = "13:00"

    // Visible sky threats, ППО interceptions & massive explosions
    val airThreats: MutableList<AirThreat> = mutableListOf()
    val interceptors: MutableList<InterceptorMissile> = mutableListOf()
    val skyExplosions: MutableList<SkyExplosion> = mutableListOf()
    @Volatile var skyFlashIntensity: Float = 0f
    @Volatile var blastShakeTimer: Float = 0f
    @Volatile var blastShakeStrength: Float = 0f
    @Volatile var ppoInterceptCount: Int = 0
    private var nextAirId: Int = 1
    private var airSpawnTimer: Float = 1.6f
    private var airSfxTimer: Float = 0f
    private var ppoBannerCooldown: Float = 0f
    private var winterWindTimer: Float = 7f
    private var nextFireworkId: Int = 1
    private var fireworkCooldown: Float = 0f
    private var autoFireworkTimer: Float = 14f

    // Curfew 01:00 - 05:00 state
    private var wasCurfewActive: Boolean = false
    private var curfewGraceTimer: Float = 0f
    private var curfewWantedCooldown: Float = 0f
    private var curfewWantedActive: Boolean = false

    // Footsteps & vehicle SFX trackers
    private var lastHeroStepHalf: Int = 0
    private var engineSfxTimer: Float = 0f
    private var driftSfxTimer: Float = 0f

    data class PlayerTransformSnapshot(
        val x: Float,
        val y: Float,
        val z: Float,
        val yaw: Float,
        val activity: String,
        val nickname: String,
    )

    fun getLocalPlayerTransform(): PlayerTransformSnapshot = synchronized(lock) {
        val v = activeVehicle()
        val x = v?.x ?: activeHero.x
        val y = if (v != null) 0f else activeHero.y
        val z = v?.z ?: activeHero.z
        val yaw = v?.yaw ?: activeHero.yaw
        val act = when {
            activeHero.attachedToTrain -> "В поїзді Укрзалізниці"
            v != null -> "Їде: ${v.type.displayName}"
            currentInterior != null -> "У будівлі"
            phase == GamePhase.TITLE -> "У лобі"
            else -> "Гуляє по Димерці"
        }
        PlayerTransformSnapshot(x, y, z, yaw, act, playerNickname)
    }

    fun applyRemoteRoomState(
        roomCode: String?,
        myUid: String?,
        isHost: Boolean,
        members: List<MultiplayerMemberSnapshot>,
        remoteTransforms: List<Pair<Int, Triple<Float, Float, Float>>> = emptyList(),
        remoteYaws: Map<Int, Float> = emptyMap(),
    ) = synchronized(lock) {
        multiplayerRoomCode = roomCode
        multiplayerMyUid = myUid
        multiplayerIsHost = isHost
        multiplayerPlayers.clear()
        val remoteIds = mutableSetOf<Int>()
        for (m in members) {
            val clampedHero = m.assignedHeroId.coerceIn(0, 3)
            multiplayerPlayers.add(
                MultiplayerPlayerModel(
                    id = m.id,
                    nickname = m.nickname,
                    assignedHeroId = clampedHero,
                    isHost = m.isHost,
                    uid = m.uid,
                ),
            )
            if (m.uid == myUid) {
                activeHeroId = clampedHero
            } else {
                remoteIds.add(clampedHero)
            }
        }
        remoteControlledHeroIds = remoteIds
        val worldLimit = DymerkaWorldData.WORLD_HALF - 5f
        for ((heroId, pos) in remoteTransforms) {
            if (heroId in heroes.indices && heroId != activeHeroId &&
                pos.first.isFinite() && pos.second.isFinite() && pos.third.isFinite()
            ) {
                val h = heroes[heroId]
                h.inVehicleId = null
                h.atHome = false
                h.x = pos.first.coerceIn(-worldLimit, worldLimit)
                h.y = pos.second.coerceIn(-10f, 900f)
                h.z = pos.third.coerceIn(-worldLimit, worldLimit)
                remoteYaws[heroId]?.takeIf { it.isFinite() }?.let { h.yaw = it }
            }
        }
        isOnlineMode = roomCode != null
    }

    fun updateRemoteLanPositions(remoteMembers: List<LanMember>) = synchronized(lock) {
        if (multiplayerRoomCode == null) return@synchronized
        val worldLimit = DymerkaWorldData.WORLD_HALF - 5f
        val updatedIds = remoteControlledHeroIds.toMutableSet()
        for (m in remoteMembers) {
            if (!m.hasTransform) continue
            if (!m.x.isFinite() || !m.y.isFinite() || !m.z.isFinite() || !m.yaw.isFinite()) continue
            val heroId = m.assignedHeroId.coerceIn(0, 3)
            if (heroId == activeHeroId) continue
            updatedIds.add(heroId)
            val h = heroes[heroId]
            h.inVehicleId = null
            h.atHome = false
            h.x = m.x.coerceIn(-worldLimit, worldLimit)
            h.y = m.y.coerceIn(-10f, 900f)
            h.z = m.z.coerceIn(-worldLimit, worldLimit)
            h.yaw = m.yaw
        }
        updatedIds.remove(activeHeroId)
        remoteControlledHeroIds = updatedIds
    }

    fun clearMultiplayerRoom() = synchronized(lock) {
        multiplayerRoomCode = null
        multiplayerIsHost = false
        multiplayerPlayers.clear()
        multiplayerJoinError = null
        remoteControlledHeroIds = emptySet()
        isOnlineMode = false
    }

    fun setMultiplayerError(message: String?) = synchronized(lock) {
        multiplayerJoinError = message
    }

    fun createMultiplayerRoom(hostNickname: String): String = synchronized(lock) {
        val code = (1000 + (Math.random() * 8999).toInt()).toString()
        multiplayerRoomCode = code
        multiplayerIsHost = true
        multiplayerPlayers.clear()
        multiplayerPlayers.add(MultiplayerPlayerModel(1, hostNickname, 0, isHost = true))
        multiplayerJoinError = null
        code
    }

    fun joinMultiplayerRoom(code: String, guestNickname: String): Boolean = synchronized(lock) {
        val trimmed = code.trim()
        if (trimmed != multiplayerRoomCode) {
            multiplayerJoinError = "Кімнату з таким кодом не знайдено!"
            return@synchronized false
        }
        if (multiplayerPlayers.size >= 4) {
            multiplayerJoinError = "Кімната вже заповнена (максимум 4 гравці)!"
            return@synchronized false
        }
        val assignedHero = multiplayerPlayers.size.coerceIn(0, 3)
        multiplayerPlayers.add(MultiplayerPlayerModel(multiplayerPlayers.size + 1, guestNickname, assignedHero, isHost = false))
        multiplayerJoinError = null
        multiplayerIsHost = false
        true
    }

    fun assignPlayerRole(playerId: Int, heroId: Int) = synchronized(lock) {
        if (!multiplayerIsHost) return@synchronized
        val p = multiplayerPlayers.find { it.id == playerId }
        if (p != null) {
            p.assignedHeroId = heroId.coerceIn(0, 3)
        }
    }

    fun checkAndSetNickname(desired: String): Boolean = synchronized(lock) {
        val trimmed = desired.trim().take(16)
        if (trimmed.isEmpty()) {
            nicknameError = "Ім'я не може бути порожнім!"
            return@synchronized false
        }
        val collision = multiplayerPlayers.any {
            it.uid != multiplayerMyUid && it.nickname.equals(trimmed, ignoreCase = true)
        }
        if (collision) {
            nicknameError = "Ім'я «$trimmed» вже зайняте в кімнаті!"
            return@synchronized false
        }
        playerNickname = trimmed
        saveStore?.savePlayerNickname(trimmed)
        nicknameError = null
        true
    }

    fun setLocalNickname(desired: String): String = synchronized(lock) {
        val clean = desired.trim().take(16).ifEmpty { "Player1" }
        playerNickname = clean
        nicknameError = null
        saveStore?.savePlayerNickname(clean)
        clean
    }

    private fun updateOnlinePlayers(dt: Float) {
        for (op in onlinePlayers) {
            op.yaw += (Math.random().toFloat() - 0.5f) * 1.2f * dt
            val speed = 2.0f
            op.x += sin(Math.toRadians(op.yaw.toDouble())).toFloat() * speed * dt
            op.z += cos(Math.toRadians(op.yaw.toDouble())).toFloat() * speed * dt
        }
    }

    val vehicles: MutableList<VehicleState> = DymerkaWorldData.createInitialVehicles()
    val npcs: MutableList<NpcPedestrian> = DymerkaWorldData.createInitialNpcs()
    val officers: MutableList<PoliceOfficer> = DymerkaWorldData.createInitialOfficers()
    val cats: MutableList<CatEntity> = DymerkaWorldData.createInitialCats()
    val interiorNpcs: MutableList<InteriorNpc> = mutableListOf()
    val rangeTargets: MutableList<RangeTarget> = mutableListOf()
    val pickups: MutableList<PickupItem> = DymerkaWorldData.createInitialPickups()
    val coins: MutableList<CoinProp> = DymerkaWorldData.createInitialCoins()
    val winterGifts: MutableList<WinterGiftProp> = DymerkaWorldData.createInitialWinterGifts()
    val fireworkRockets: MutableList<FireworkRocket> = mutableListOf()
    val bribeStars: MutableList<PoliceBribeStar> = createInitialBribeStars()
    val droppedLoot: MutableList<DroppedLoot> = mutableListOf()
    val bullets: MutableList<BulletTracer> = mutableListOf()
    val particles: MutableList<Particle> = mutableListOf()

    private fun createInitialBribeStars(): MutableList<PoliceBribeStar> {
        val spots = DymerkaWorldData.bribeStarSpots
        val indices = spots.indices.shuffled().take(6)
        return indices.mapIndexed { idx, spotIdx ->
            val pt = spots[spotIdx]
            PoliceBribeStar(
                id = idx + 1,
                x = pt.first,
                y = 1.35f,
                z = pt.second,
                active = true,
                respawnTimer = 0f,
                spotIndex = spotIdx,
            )
        }.toMutableList()
    }

    var cash: Int = 500
    var score: Int = 0
    @Volatile var health: Float = 100f
    @Volatile var armor: Float = 0f
    @Volatile var endState: EndState = EndState.NONE
    private var endTimer: Float = 0f
    @Volatile var wantedStars: Int = 0
    private var wantedCooldown: Float = 0f
    private var wantedMaxCooldown: Float = 22f
    private var peakWantedReached: Int = 0
    private var sirenTimer: Float = 0f
    private var bumpCooldown: Float = 0f
    private var gasCooldown: Float = 0f
    private var trainBonusTimer: Float = 0f
    private var trainBonusCash: Int = 0
    private var trainSurfTotalTime: Float = 0f
    private var trainAlertTriggered: Boolean = false
    private var wheelieBonusTimer: Float = 0f
    private var wheelieComboCash: Int = 0
    // Drift Combo bonus state
    private var driftComboTimer: Float = 0f
    private var driftIdleTimer: Float = 0f
    private var driftComboMultiplier: Int = 1
    private var driftComboCash: Int = 0
    // Golden Parachute Airdrop state
    private var goldenAirdrop: GoldenAirdrop? = null
    private var airdropSpawnTimer: Float = 18f
    private var nextAirdropId: Int = 1
    private var lastPunchHitTimer: Float = 0f
    private var arrestProgress: Float = 0f
    private var isBeingArrested: Boolean = false
    private var bankRobbing: Boolean = false
    private var bankRobTimer: Float = 0f
    private val bankRobDuration: Float = 5.5f
    private var bankCooldown: Float = 0f
    private var nextOfficerId: Int = 100
    private var nextLootId: Int = 1
    private var nextDynamicNpcId: Int = 1000
    private var damageFlashTimer: Float = 0f

    // Weapons & Shooting Range
    @Volatile var activeWeapon: WeaponType = WeaponType.FIST
    val ownedWeapons: MutableSet<WeaponType> = mutableSetOf(WeaponType.FIST, WeaponType.SNOWBALL)
    var ammo: Int = 0
    var weaponSkill: Int = 0
    private var fireCooldown: Float = 0f
    @Volatile var muzzleFlashTimer: Float = 0f
    private var tempRangePistol: Boolean = false
    private var tankCannonCooldown: Float = 0f

    // Interiors, Shops, & Phone
    @Volatile var currentInterior: Building? = null
    @Volatile var interiorRoomHalfW: Float = 10f
    @Volatile var interiorRoomHalfD: Float = 10f
    @Volatile var inApartmentLobby: Boolean = false
        private set
    var activeShop: ShopKind? = null
        private set
    @Volatile var showPhone: Boolean = false
        private set
    var phoneCallStatus: String? = null
        private set
    private var phoneClearTimer: Float = 0f
    private var emergencyVehicleId: Int? = null
    private var emergencyServiceActive: EmergencyService? = null
    private var emergencyTargetX: Float = 0f
    private var emergencyTargetZ: Float = 0f
    private var emergencyFireSprayTimer: Float = 0f
    private var emergencyStayTimer: Float = 0f
    private var emergencyStuckTimer: Float = 0f
    private var emergencyLastDist: Float = 999f
    private var emergencyDeployed: Boolean = false
    private var houseTrespassReported: Boolean = false

    @Volatile var activeMission: ActiveMission? = null
    @Volatile var ultraGraphicsEnabled: Boolean = true
    val completedMissions: MutableSet<MissionType> = mutableSetOf()
    var campaignCompleted: Boolean = false
    var showBohdanivkaFinale: Boolean = false
        private set
    private var activeBanditBossId: Int? = null
    private var banditBossVehicleId: Int? = null
    var showGarage: Boolean = false
        private set
    var showMap: Boolean = false
        private set
    var speedUpgradeLevel: Int = 1
    var nitroUpgradeLevel: Int = 1
    val unlockedVehicles: MutableSet<VehicleType> = mutableSetOf(VehicleType.CLASSIC, VehicleType.BICYCLE)

    var bannerText: String? = null
    var bannerColorHex: Long = 0xFFFFB800L
    private var bannerTimer: Float = 0f

    private var subtitleSpeaker: String? = null
    private var subtitleTo: String? = null
    private var subtitleText: String? = null
    private var subtitleAccentHex: Long = 0xFFFFB800L
    private var subtitleTimer: Float = 0f
    private var nextChatterTimer: Float = 18f
    private var cachedPoliceCanSee: Boolean = false

    val input = ControlInput()

    // Smooth camera state (yaw = 180 looks North towards -Z)
    @Volatile var camX = 0f
    @Volatile var camY = 12f
    @Volatile var camZ = 28f
    @Volatile var camLookX = 0f
    @Volatile var camLookY = 2f
    @Volatile var camLookZ = 0f
    @Volatile var lookYaw = 180f
    var lookPitch = 2f
    var thirdPersonYawOffset = 0f
    var thirdPersonPitch = 16f
    @Volatile var worldTime = 0f

    // Train stations, doors, Driver's Cab & intercity travel
    @Volatile var trainX = -32f
    @Volatile var trainDoorOpen = 0f
    @Volatile var trainSpeed = 14.5f
    @Volatile var activeTrainStationX = -24f
    @Volatile var trainCarMode: TrainCarMode = TrainCarMode.NONE
    @Volatile var trainPassengerCount: Int = (6..16).random()
    // Random seated passengers per car (4 cars × 8 seats max each, updated at every station)
    val trainPassengerSeats: BooleanArray = BooleanArray(32) { (it * 7 + 3) % 11 < 6 }
    var showTrainDestinations: Boolean = false
        private set
    private var trainStopTimer: Float = 0f
    private var trainStopCooldown: Float = 0f
    private var trainTransitTimer: Float = 0f
    private var trainTransitTarget: TrainDestination? = null
    private var trainTravelBanner: String? = null
    private var trainClackDist: Float = 0f
    private var trainAccelSfxTimer: Float = 0f
    private var trainWasStopped: Boolean = false

    private fun refreshTrainPassengers() {
        var total = 0
        for (i in trainPassengerSeats.indices) {
            val occupied = Math.random() < 0.48
            trainPassengerSeats[i] = occupied
            if (occupied) total++
        }
        if (total < 3) {
            trainPassengerSeats[2] = true
            trainPassengerSeats[9] = true
            trainPassengerSeats[14] = true
            total = 3
        }
        trainPassengerCount = total
    }

    // Animated carjacking sequence
    private data class CarjackSequence(
        val vehicleId: Int,
        var timer: Float = 0f,
        var npcEjected: Boolean = false,
        var doorOpened: Boolean = false,
        var boarded: Boolean = false,
        val angryDriver: Boolean = false,
    )
    private var carjackState: CarjackSequence? = null

    private var nextVehicleId = 40
    private var nextMissionIndex = 0

    val activeHero: HeroState get() = heroes[activeHeroId.coerceIn(0, heroes.lastIndex)]
    val buddyHeroes: List<HeroState> get() = heroes.filter { it.id != activeHeroId }

    private val gasPads = DymerkaWorldData.gasPads

    fun activeVehicle(): VehicleState? {
        val vid = activeHero.inVehicleId ?: return null
        return vehicles.find { it.id == vid }
    }

    fun resetInput() = synchronized(lock) {
        input.moveX = 0f
        input.moveY = 0f
        input.sprint = false
        input.jumpPressed = false
        input.punchPressed = false
        input.trainGrabPressed = false
        input.robPressed = false
        input.throttle = 0f
        input.brake = 0f
        input.steer = 0f
        input.nitro = false
        input.wheelieHeld = false
        input.handbrake = false
        input.hornPressed = false
        input.ascendHeld = false
        input.descendHeld = false
        input.cameraYawDelta = 0f
        input.cameraPitchDelta = 0f
    }

    fun attachSaveStore(store: GameSaveStore) = synchronized(lock) {
        saveStore = store
        playerNickname = store.loadPlayerNickname()
        refreshSaveSlotCache()
    }

    var gameMinuteOfDay: Float = 780f // Starts at 13:00 (780 min), 1 real sec = 1 game min

    fun saveGame(slot: Int = 0): Boolean = synchronized(lock) {
        val store = saveStore ?: return@synchronized false
        val pos = outdoorPlayerPosition()
        val ok = store.save(
            slot,
            GameSaveStore.SavedData(
                slotId = slot,
                cash = cash,
                score = score,
                health = health,
                armor = armor,
                activeHeroId = activeHeroId,
                heroNames = heroes.map { it.name },
                playerX = pos.first,
                playerZ = pos.second,
                speedUpgradeLevel = speedUpgradeLevel,
                nitroUpgradeLevel = nitroUpgradeLevel,
                unlockedVehicles = unlockedVehicles.toSet(),
                ownedWeapons = ownedWeapons.toSet(),
                weaponSkill = weaponSkill,
                phoneBattery = phoneBattery,
                powerBankCount = powerBankCount,
                fastChargerOwned = fastChargerOwned,
                batterySaverOwned = batterySaverOwned,
                hdCameraLensOwned = hdCameraLensOwned,
                wirelessEarbudsOwned = wirelessEarbudsOwned,
                completedMissions = completedMissions.toSet(),
                campaignCompleted = campaignCompleted,
                ultraGraphicsEnabled = ultraGraphicsEnabled,
            ),
        )
        if (ok) {
            refreshSaveSlotCache()
            sound.playPickup()
            showBanner("ГРУ ЗБЕРЕЖЕНО У СЛОТ ${slot + 1}!", 0xFF22E58BL, 2.2f)
        } else {
            showBanner("Не вдалося зберегти гру", 0xFFFF4757L, 2.0f)
        }
        ok
    }

    fun loadGame(slot: Int = 0): Boolean = synchronized(lock) {
        val store = saveStore ?: return@synchronized false
        val saved = store.load(slot) ?: return@synchronized false
        cash = saved.cash
        score = saved.score
        health = saved.health
        armor = saved.armor
        activeHeroId = saved.activeHeroId.coerceIn(0, heroes.lastIndex)
        saved.heroNames.forEachIndexed { idx, name ->
            if (idx in heroes.indices && name.isNotBlank()) {
                heroes[idx].name = name
            }
        }
        speedUpgradeLevel = saved.speedUpgradeLevel
        nitroUpgradeLevel = saved.nitroUpgradeLevel
        unlockedVehicles.clear()
        unlockedVehicles.addAll(saved.unlockedVehicles)
        ownedWeapons.clear()
        ownedWeapons.addAll(saved.ownedWeapons)
        ownedWeapons.add(WeaponType.FIST)
        ownedWeapons.add(WeaponType.SNOWBALL)
        if (activeWeapon !in ownedWeapons) activeWeapon = WeaponType.FIST
        weaponSkill = saved.weaponSkill
        phoneBattery = saved.phoneBattery.coerceIn(0f, 100f)
        powerBankCount = saved.powerBankCount.coerceIn(0, 99)
        fastChargerOwned = saved.fastChargerOwned
        batterySaverOwned = saved.batterySaverOwned
        hdCameraLensOwned = saved.hdCameraLensOwned
        wirelessEarbudsOwned = saved.wirelessEarbudsOwned
        completedMissions.clear()
        completedMissions.addAll(saved.completedMissions)
        campaignCompleted = saved.campaignCompleted
        ultraGraphicsEnabled = saved.ultraGraphicsEnabled
        showBohdanivkaFinale = false
        activeBanditBossId = null
        banditBossVehicleId = null
        lowBatteryWarned = phoneBattery <= 15f
        deadBatteryWarned = phoneBattery <= 0.1f

        currentInterior = null
        inApartmentLobby = false
        interiorNpcs.clear()
        rangeTargets.clear()
        tempRangePistol = false
        activeShop = null
        showPhone = false
        trainCarMode = TrainCarMode.NONE
        showTrainDestinations = false
        trainTransitTimer = 0f
        trainTransitTarget = null
        trainTravelBanner = null
        carjackState = null

        activeHero.inVehicleId = null
        activeHero.attachedToTrain = false
        activeHero.onTrainRoof = false
        activeHero.y = 0f
        activeHero.vy = 0f
        activeHero.grounded = true
        activeHero.speed = 0f
        val safeX = if (!collidesOutdoorWorld(saved.playerX, saved.playerZ, 0.55f)) saved.playerX else DymerkaWorldData.HOME_SPAWN_X
        val safeZ = if (!collidesOutdoorWorld(saved.playerX, saved.playerZ, 0.55f)) saved.playerZ else DymerkaWorldData.HOME_SPAWN_Z
        activeHero.x = safeX
        activeHero.z = safeZ
        val nearDest = TrainDestination.entries.minByOrNull { abs(safeX - it.stationX) }
        if (nearDest != null && abs(safeX - nearDest.stationX) < 600f) {
            activeTrainStationX = nearDest.stationX
            trainX = nearDest.stationX - 18f
        }
        lookYaw = activeHero.yaw
        lookPitch = 2f
        thirdPersonYawOffset = 0f
        snapCompanionCatsToOwners()
        wantedStars = 0
        arrestProgress = 0f
        isBeingArrested = false
        curfewWantedActive = false
        wasCurfewActive = false
        curfewGraceTimer = 0f
        airThreats.clear()
        interceptors.clear()
        skyExplosions.clear()
        skyFlashIntensity = 0f
        blastShakeTimer = 0f
        blastShakeStrength = 0f
        driftComboCash = 0
        driftComboTimer = 0f
        driftIdleTimer = 0f
        driftComboMultiplier = 1
        goldenAirdrop = null
        airdropSpawnTimer = 18f
        endState = EndState.NONE
        showMap = false
        showGarage = false
        phase = GamePhase.PLAYING
        sound.playUpgrade()
        showBanner("ЗБЕРЕЖЕННЯ ЗАВАНТАЖЕНО!", 0xFF29A8FFL, 2.2f)
        true
    }

    fun setMapVisible(visible: Boolean) = synchronized(lock) {
        showMap = visible
        if (visible) resetInput()
    }

    fun teleportTo(x: Float, z: Float, label: String) = synchronized(lock) {
        if (currentInterior != null) {
            currentInterior = null
            inApartmentLobby = false
            interiorNpcs.clear()
            rangeTargets.clear()
            tempRangePistol = false
        }
        activeShop = null
        trainCarMode = TrainCarMode.NONE
        showTrainDestinations = false
        trainTransitTimer = 0f
        trainTransitTarget = null
        trainTravelBanner = null
        carjackState = null

        val currentVeh = activeVehicle()
        val tx = x.coerceIn(-DymerkaWorldData.WORLD_HALF + 20f, DymerkaWorldData.WORLD_HALF - 20f)
        val tz = z.coerceIn(-DymerkaWorldData.WORLD_HALF + 20f, DymerkaWorldData.WORLD_HALF - 20f)
        val destNear = TrainDestination.entries.find { abs(tx - it.stationX) < 650f }
        if (destNear != null) {
            activeTrainStationX = destNear.stationX
            trainX = destNear.stationX + 12f
            trainStopTimer = 4.5f
            trainDoorOpen = 1f
            trainSpeed = 0f
        }
        if (currentVeh != null) {
            currentVeh.x = tx
            currentVeh.z = tz
            currentVeh.y = 0f
            currentVeh.speed = 0f
            currentVeh.vy = 0f
            currentVeh.grounded = true
            for (h in heroes) {
                if (h.inVehicleId == currentVeh.id) {
                    h.x = tx
                    h.z = tz
                    h.y = 0f
                }
            }
        } else {
            activeHero.attachedToTrain = false
            activeHero.onTrainRoof = false
            activeHero.x = tx
            activeHero.z = tz
            activeHero.y = DymerkaWorldData.platformHeightAt(tx, tz)
            activeHero.vy = 0f
            activeHero.grounded = true
        }
        showMap = false
        snapCompanionCatsToOwners()
        sound.playSwitchHero()
        showBanner("Переміщено: $label", 0xFF29A8FFL, 1.8f)
    }

    fun startGame() = synchronized(lock) {
        phase = GamePhase.PLAYING
        showMap = false
        showGarage = false
        lookYaw = activeHero.yaw
        lookPitch = 2f
        showBanner("Велика Димерка 20×20 км • 4 герої • Айрдроп • Дрифт", 0xFFFFB800L, 3.0f)
        showSubtitle(
            speaker = heroes[2].name,
            to = heroes[0].name,
            text = "Ласкаво просимо у Велику Димерку! Наш дім і збереження поруч з банком.",
            accentHex = heroAccentHex(2),
            duration = 5.0f,
        )
    }

    fun toggleCameraMode() = synchronized(lock) {
        cameraMode = if (cameraMode == CameraMode.FIRST_PERSON) {
            CameraMode.THIRD_PERSON
        } else {
            CameraMode.FIRST_PERSON
        }
        thirdPersonYawOffset = 0f
        lookYaw = activeVehicle()?.yaw ?: activeHero.yaw
        lookPitch = if (cameraMode == CameraMode.FIRST_PERSON) 2f else 0f
        showBanner(
            if (cameraMode == CameraMode.FIRST_PERSON) "Камера: від 1-ї особи" else "Камера: від 3-ї особи",
            0xFF29A8FFL,
            1.6f,
        )
    }

    fun togglePause() = synchronized(lock) {
        resetInput()
        phase = when (phase) {
            GamePhase.PLAYING -> GamePhase.PAUSED
            GamePhase.PAUSED -> GamePhase.PLAYING
            GamePhase.TITLE -> GamePhase.TITLE
        }
    }

    fun returnToTitle() = synchronized(lock) {
        resetInput()
        voice.stop()
        activeHero.attachedToTrain = false
        trainCarMode = TrainCarMode.NONE
        showTrainDestinations = false
        trainTransitTimer = 0f
        carjackState = null
        currentInterior = null
        inApartmentLobby = false
        showGarage = false
        showMap = false
        activeShop = null
        showPhone = false
        phase = GamePhase.TITLE
    }

    fun cycleTimeOfDay() = synchronized(lock) {
        when (timeOfDay) {
            TimeOfDay.SUNSET -> {
                gameMinuteOfDay = 780f // 13:00 DAY
                timeOfDay = TimeOfDay.DAY
            }
            TimeOfDay.DAY -> {
                gameMinuteOfDay = 45f // 00:45 NIGHT (right before 01:00 curfew)
                timeOfDay = TimeOfDay.NIGHT
            }
            TimeOfDay.NIGHT -> {
                gameMinuteOfDay = 1110f // 18:30 SUNSET
                timeOfDay = TimeOfDay.SUNSET
            }
        }
        val totalMin = (gameMinuteOfDay.toInt() % 1440 + 1440) % 1440
        val hh = (totalMin / 60).toString().padStart(2, '0')
        val mm = (totalMin % 60).toString().padStart(2, '0')
        showBanner("Час доби: ${timeOfDay.labelUk} ($hh:$mm)", 0xFF29A8FFL, 1.8f)
    }

    fun toggleSound() {
        sound.enabled = !sound.enabled
        voice.enabled = sound.enabled
        if (!sound.enabled) voice.stop()
        syncRadioState()
    }

    private fun syncRadioState() {
        val playingNow = phase == GamePhase.PLAYING && endState == EndState.NONE
        val curfewNow = isCurfewWindow()
        val inVeh = activeVehicle() != null
        radio.syncState(
            enabled = sound.enabled,
            inVehicle = inVeh && playingNow,
            paused = !playingNow,
            curfewBlocked = curfewNow,
            batteryBlocked = phoneBattery <= 0.1f,
        )
    }

    fun nextRadioStation() = synchronized(lock) {
        if (isCurfewWindow()) {
            showBanner("01:00–05:00 • Комендантська година: радіо мовчить", 0xFFFFB800L, 2.0f)
            return@synchronized
        }
        val next = radio.nextStation()
        sound.playRadioClick()
        syncRadioState()
        showBanner(
            if (next == RadioStation.OFF) "Радіо вимкнено" else "Радіо: ${next.freqLabel} FM • ${next.titleUk}",
            0xFF29A8FFL,
            1.8f,
        )
    }

    fun selectRadioStation(station: RadioStation) = synchronized(lock) {
        if (isCurfewWindow() && station != RadioStation.OFF) {
            showBanner("01:00–05:00 • Комендантська година: радіо не працює", 0xFFFFB800L, 2.2f)
            return@synchronized
        }
        if (phoneBattery <= 0.1f && activeVehicle() == null && station != RadioStation.OFF) {
            showBanner("Телефон розряджений (0%)! Заряди вдома або павербанком", 0xFFFF4757L, 2.4f)
            return@synchronized
        }
        radio.selectStation(station)
        sound.playRadioClick()
        syncRadioState()
        showBanner(
            if (station == RadioStation.OFF) "Радіо вимкнено" else "Радіо: ${station.freqLabel} FM • ${station.titleUk}",
            0xFF29A8FFL,
            1.8f,
        )
    }

    fun toggleRadioEverywhere() = synchronized(lock) {
        if (isCurfewWindow()) {
            showBanner("01:00–05:00 • Комендантська година: радіо не працює", 0xFFFFB800L, 2.0f)
            return@synchronized
        }
        if (phoneBattery <= 0.1f) {
            showBanner("Телефон розряджений! Заряди вдома або павербанком", 0xFFFF4757L, 2.2f)
            return@synchronized
        }
        val enabled = radio.togglePlayEverywhere()
        sound.playRadioClick()
        syncRadioState()
        showBanner(
            if (enabled) "Радіо в навушниках увімкнено всюди!" else "Радіо грає лише в транспорті",
            0xFF22E58BL,
            2.0f,
        )
    }

    fun triggerBankRobbery() = synchronized(lock) {
        if (bankRobbing || bankCooldown > 0f || endState != EndState.NONE) return@synchronized
        val pos = playerPosition()
        if (hypot(pos.first - DymerkaWorldData.BANK_ROB_X, pos.second - DymerkaWorldData.BANK_ROB_Z) <= DymerkaWorldData.BANK_ROB_RADIUS + 1.5f) {
            bankRobbing = true
            bankRobTimer = 0f
            sound.playAlarm()
            showBanner("ПОГРАБУВАННЯ БАНКУ! Тримайся поруч!", 0xFFFFB800L, 2.8f)
            raiseWantedStar("Тривога у банку!")
            if (wantedStars < 2) raiseWantedStar("Сейф зламано!")
        }
    }

    fun triggerWantedStar() = synchronized(lock) {
        raiseWantedStar("Виклик погоні!")
    }

    fun clearWantedStars() = synchronized(lock) {
        wantedStars = 0
        peakWantedReached = 0
        arrestProgress = 0f
        isBeingArrested = false
        curfewWantedActive = false
        vehicles.removeAll { it.isChaseSpawn && it.id != activeHero.inVehicleId }
        officers.removeAll { it.fromVehicleId != null }
        for (v in vehicles) v.officersDeployed = false
        showBanner("Розшук знято!", 0xFF22E58BL, 1.8f)
    }

    private fun raiseWantedStar(reason: String) {
        if (wantedStars < 6) {
            wantedStars++
            peakWantedReached = maxOf(peakWantedReached, wantedStars)
        }
        wantedMaxCooldown = 16f + wantedStars * 4.5f
        wantedCooldown = wantedMaxCooldown
        sound.playSirenChirp()

        val label = when (wantedStars) {
            1 -> "★ 1 ЗІРКА: Патруль!"
            2 -> "★★ 2 ЗІРКИ: Погоня посилюється!"
            3 -> "★★★ 3 ЗІРКИ: Перехват!"
            4 -> "★★★★ 4 ЗІРКИ: КОРД / Спецназ!"
            5 -> "★★★★★ 5 ЗІРОК: Повна тривога!"
            else -> "★★★★★★ 6 ЗІРОК: АРМІЯ / БТР!"
        }
        showBanner("$label ($reason)", 0xFFFF4757L, 2.6f)
        spawnChaseUnitForLevel(wantedStars)
    }

    private fun spawnChaseUnitForLevel(level: Int) {
        val activeChase = vehicles.count { it.isChaseSpawn }
        val maxChase = when {
            level >= 6 -> 6
            level >= 4 -> 4
            else -> 2
        }
        if (activeChase >= maxChase) return

        val pos = playerPosition()
        val angle = (Math.random() * 2.0 * PI).toFloat()
        val spawnDist = 78f + (Math.random().toFloat() * 28f)
        val sx = (pos.first + cos(angle) * spawnDist).coerceIn(-DymerkaWorldData.WORLD_HALF + 30f, DymerkaWorldData.WORLD_HALF - 30f)
        val sz = (pos.second + sin(angle) * spawnDist).coerceIn(-DymerkaWorldData.WORLD_HALF + 30f, DymerkaWorldData.WORLD_HALF - 30f)

        val unitType = when {
            level >= 6 -> VehicleType.APC
            level >= 4 -> VehicleType.SWAT
            else -> VehicleType.POLICE
        }
        val unitColor = when (unitType) {
            VehicleType.APC -> Color.rgb(74, 92, 58)
            VehicleType.SWAT -> Color.rgb(26, 30, 38)
            else -> Color.rgb(245, 248, 255)
        }
        vehicles.add(
            VehicleState(
                id = nextVehicleId++,
                type = unitType,
                x = sx, y = 0f, z = sz,
                yaw = Math.toDegrees(atan2((pos.first - sx).toDouble(), (pos.second - sz).toDouble())).toFloat(),
                color = unitColor,
                isChaseSpawn = true,
            ),
        )
    }

    private fun spawnCurfewPatrolNearPlayer() {
        val pos = playerPosition()
        val nearCount = vehicles.count {
            (it.type == VehicleType.POLICE || it.type == VehicleType.SWAT) &&
                it.id != activeHero.inVehicleId &&
                hypot(it.x - pos.first, it.z - pos.second) < 70f
        }
        if (nearCount >= 2 || vehicles.count { it.isChaseSpawn } >= 4) return
        val angle = (Math.random() * 2.0 * PI).toFloat()
        val spawnDist = 42f + Math.random().toFloat() * 14f
        var sx = (pos.first + cos(angle) * spawnDist).coerceIn(-DymerkaWorldData.WORLD_HALF + 30f, DymerkaWorldData.WORLD_HALF - 30f)
        var sz = (pos.second + sin(angle) * spawnDist).coerceIn(-DymerkaWorldData.WORLD_HALF + 30f, DymerkaWorldData.WORLD_HALF - 30f)
        if (collidesOutdoorWorld(sx, sz, 2.2f)) {
            sx = (pos.first - cos(angle) * 38f).coerceIn(-DymerkaWorldData.WORLD_HALF + 30f, DymerkaWorldData.WORLD_HALF - 30f)
            sz = (pos.second - sin(angle) * 38f).coerceIn(-DymerkaWorldData.WORLD_HALF + 30f, DymerkaWorldData.WORLD_HALF - 30f)
        }
        vehicles.add(
            VehicleState(
                id = nextVehicleId++,
                type = VehicleType.POLICE,
                x = sx, y = 0f, z = sz,
                yaw = Math.toDegrees(atan2((pos.first - sx).toDouble(), (pos.second - sz).toDouble())).toFloat(),
                color = Color.rgb(245, 248, 255),
                isChaseSpawn = true,
            ),
        )
    }

    fun switchHero(targetId: Int? = null) = synchronized(lock) {
        if (multiplayerRoomCode != null) {
            showBanner("У LAN-кімнаті героя обирає створювач!", 0xFFFFB703L, 1.8f)
            return@synchronized
        }
        val nextId = if (targetId != null && targetId in heroes.indices) {
            targetId
        } else {
            (activeHeroId + 1) % heroes.size
        }
        if (nextId == activeHeroId) return@synchronized
        // If switching away while indoors, return cleanly to the open world at that hero's location
        if (currentInterior != null) {
            currentInterior = null
            inApartmentLobby = false
            interiorNpcs.clear()
            rangeTargets.clear()
            activeShop = null
            if (tempRangePistol) {
                tempRangePistol = false
                if (activeWeapon !in ownedWeapons) activeWeapon = WeaponType.FIST
            }
        }
        trainCarMode = TrainCarMode.NONE
        showTrainDestinations = false
        carjackState = null
        driftComboCash = 0
        driftComboTimer = 0f
        driftIdleTimer = 0f
        driftComboMultiplier = 1
        activeHeroId = nextId
        thirdPersonYawOffset = 0f
        val veh = activeVehicle()
        lookYaw = veh?.yaw ?: activeHero.yaw
        // Jump camera immediately if new hero is living across town
        val pos = playerPosition()
        if (hypot(pos.first - camX, pos.second - camZ) > 22f) {
            val yRad = Math.toRadians((lookYaw + 180f).toDouble()).toFloat()
            camX = pos.first + sin(yRad) * 8f
            camZ = pos.second + cos(yRad) * 8f
            camY = (veh?.y ?: activeHero.y) + 2.6f
            camLookX = pos.first
            camLookY = (veh?.y ?: activeHero.y) + 1.6f
            camLookZ = pos.second
        }
        snapCompanionCatsToOwners()
        sound.playSwitchHero()
        val isMajor = nextId == 0 || nextId == 3
        val petName = if (isMajor) "Мажор" else "Фелікс"
        showBanner("Герой: ${activeHero.name} (${activeHero.activityLabel}) • Кіт $petName", heroAccentHex(activeHeroId), 2.1f)
        if (phase == GamePhase.PLAYING && sound.enabled) {
            val greet = when (nextId) {
                0 -> "${activeHero.name} на зв'язку! Мажор поруч."
                1 -> "${activeHero.name} готовий! Погнали."
                3 -> "${activeHero.name} на місці! Мажор зі мною."
                else -> "${activeHero.name} тут! Фелікс зі мною."
            }
            voice.speak(greet, voiceRoleForSpeaker(activeHero.name))
        }
    }

    fun petActiveCat() = synchronized(lock) {
        val isMajor = activeHeroId == 0 || activeHeroId == 3
        val cat = if (isMajor) {
            cats.find { it.ownerHeroId == 0 }
        } else {
            cats.find { it.ownerHeroId == 1 }
        }
        sound.playMeow()
        if (cat != null) {
            val burstCol = if (isMajor) Color.rgb(255, 168, 56) else Color.rgb(210, 224, 248)
            spawnBurst(cat.x, 0.55f, cat.z, burstCol, 8)
            cat.meowCooldown = 8f
        }
        score += 10
        val label = if (isMajor) {
            "Мажор (рижий кіт): Мур-мяу! (+10 очок)"
        } else {
            "Фелікс (чорний кіт): Мур-мяу! (+10 очок)"
        }
        showBanner(label, if (isMajor) 0xFFFF9F43L else 0xFFD0D8E8L, 2.0f)
    }

    fun renameHero(heroId: Int, newName: String) = synchronized(lock) {
        val cleaned = newName.trim().take(16)
        if (cleaned.isNotEmpty() && heroId in heroes.indices) {
            heroes[heroId].name = cleaned
        }
    }

    fun toggleEnterExitVehicle() = synchronized(lock) {
        if (currentInterior != null || carjackState != null || trainCarMode != TrainCarMode.NONE) return@synchronized
        val currentVeh = activeVehicle()
        if (currentVeh != null) {
            val rad = Math.toRadians(currentVeh.yaw.toDouble()).toFloat()
            val sideOffset = currentVeh.type.halfWidth + 1.5f
            val candidates = listOf(
                currentVeh.x + cos(rad) * sideOffset to currentVeh.z - sin(rad) * sideOffset,
                currentVeh.x - cos(rad) * sideOffset to currentVeh.z + sin(rad) * sideOffset,
                currentVeh.x - sin(rad) * (currentVeh.type.halfLength + 1.5f) to currentVeh.z - cos(rad) * (currentVeh.type.halfLength + 1.5f),
                currentVeh.x + sin(rad) * (currentVeh.type.halfLength + 1.5f) to currentVeh.z + cos(rad) * (currentVeh.type.halfLength + 1.5f),
            )
            val safeExit = candidates.firstOrNull { !collidesOutdoorWorld(it.first, it.second, 0.55f) }
                ?: (currentVeh.x to currentVeh.z)

            val dropY = maxOf(currentVeh.y.coerceAtLeast(0f), DymerkaWorldData.platformHeightAt(safeExit.first, safeExit.second))
            activeHero.inVehicleId = null
            activeHero.x = safeExit.first
            activeHero.y = dropY
            activeHero.vy = 0f
            activeHero.grounded = dropY <= 0.1f || DymerkaWorldData.platformHeightAt(safeExit.first, safeExit.second) > 0f
            activeHero.z = safeExit.second
            activeHero.yaw = currentVeh.yaw
            lookYaw = currentVeh.yaw
            currentVeh.speed = 0f
            if (currentVeh.type != VehicleType.BICYCLE && currentVeh.type != VehicleType.SCOOTER) {
                currentVeh.driverDoorAngle = 62f
                sound.playDoorOpen()
            } else {
                sound.playEnterCar()
            }
            wheelieComboCash = 0
            wheelieBonusTimer = 0f
            driftComboCash = 0
            driftComboTimer = 0f
            driftIdleTimer = 0f
            driftComboMultiplier = 1
            resetInput()
            return@synchronized
        }

        val nearest = findNearestVehicle(7.5f) ?: return@synchronized
        // If an autonomous hero was driving this car, politely drop them out like GTA!
        for (h in heroes) {
            if (h.id != activeHeroId && h.inVehicleId == nearest.id) {
                h.inVehicleId = null
                h.x = nearest.x + 2.0f
                h.z = nearest.z + 1.2f
                h.y = 0f
                h.activityLabel = "Йде пішки"
            }
        }
        val hasDoorAnimation = nearest.isTrafficAi &&
            nearest.type != VehicleType.BICYCLE &&
            nearest.type != VehicleType.SCOOTER
        if (hasDoorAnimation) {
            activeHero.attachedToTrain = false
            nearest.isTrafficAi = false
            nearest.isChaseSpawn = false
            nearest.speed = 0f
            val angry = Math.random() < 0.45
            carjackState = CarjackSequence(vehicleId = nearest.id, angryDriver = angry)
            thirdPersonYawOffset = 0f
            resetInput()
            sound.playDoorOpen()
            showBanner("Відчиняєш двері водія...", 0xFFFFB800L, 1.5f)
            return@synchronized
        }

        activeHero.attachedToTrain = false
        nearest.isTrafficAi = false
        nearest.isChaseSpawn = false
        activeHero.inVehicleId = nearest.id
        activeHero.x = nearest.x
        activeHero.z = nearest.z
        activeHero.y = nearest.y
        wheelieComboCash = 0
        wheelieBonusTimer = 0f
        driftComboCash = 0
        driftComboTimer = 0f
        driftIdleTimer = 0f
        driftComboMultiplier = 1
        thirdPersonYawOffset = 0f
        resetInput()
        sound.playEnterCar()
        showBanner("Сіли в: ${nearest.type.displayName}", 0xFF22E58BL, 1.8f)
    }

    fun toggleUltraGraphics() = synchronized(lock) {
        ultraGraphicsEnabled = !ultraGraphicsEnabled
        sound.playUpgrade()
        showBanner(
            if (ultraGraphicsEnabled) "УЛЬТРА-ГРАФІКА І ШЕЙДЕРИ: УВІМКНЕНО!" else "Графіка: Стандартна",
            if (ultraGraphicsEnabled) 0xFF22E58BL else 0xFFFFB800L,
            2.2f,
        )
    }

    fun dismissBohdanivkaFinale() = synchronized(lock) {
        showBohdanivkaFinale = false
    }

    fun replayCampaign() = synchronized(lock) {
        completedMissions.clear()
        campaignCompleted = false
        showBohdanivkaFinale = false
        activeMission = null
        activeBanditBossId = null
        banditBossVehicleId = null
        nextMissionIndex = 0
        sound.playUpgrade()
        showBanner("Кампанію Великої Димерки розпочато заново!", 0xFFFFB800L, 2.4f)
    }

    fun startNearbyMissionOrNext() = synchronized(lock) {
        if (activeMission != null) {
            activeMission = null
            activeBanditBossId = null
            banditBossVehicleId = null
            showBanner("Місію скасовано", 0xFFFF4757L, 1.6f)
            return@synchronized
        }
        val pos = playerPosition()
        val nearby = DymerkaWorldData.missionStarts.minByOrNull {
            hypot(it.x - pos.first, it.z - pos.second)
        }
        val chosen = if (nearby != null && hypot(nearby.x - pos.first, nearby.z - pos.second) < 12f) {
            nearby
        } else {
            val firstUncompleted = DymerkaWorldData.missionStarts.firstOrNull { it.type !in completedMissions }
            firstUncompleted ?: run {
                val idx = nextMissionIndex % DymerkaWorldData.missionStarts.size
                nextMissionIndex++
                DymerkaWorldData.missionStarts[idx]
            }
        }
        val created = DymerkaWorldData.createMission(chosen.type)
        activeMission = created
        activeBanditBossId = null
        banditBossVehicleId = null
        if (chosen.type == MissionType.FINAL_BANDIT_TAXI) {
            prepareFinalBanditTaxiBoss()
        }
        sound.playUpgrade()
        showBanner("Місія: ${chosen.label}!", 0xFFFFB800L, 2.4f)
        val first = created.currentTarget
        if (first != null && first.line.isNotBlank()) {
            showSubtitle(
                speaker = first.speaker.ifBlank { activeHero.name },
                to = null,
                text = first.line,
                accentHex = speakerAccentHex(first.speaker),
                duration = 5.2f,
            )
        }
    }

    private fun prepareFinalBanditTaxiBoss() {
        // Ensure a fresh Bandit Taxi is cruising nearby on Brovarska avenue for the finale
        val existing = vehicles.firstOrNull { it.isBanditTaxi && !it.driverExited && it.id != activeHero.inVehicleId }
        val taxi = if (existing != null) {
            existing.driverExited = false
            existing.isTrafficAi = true
            existing.hitCount = 0
            existing.health = 100f
            existing
        } else {
            val spawnX = 24f
            val spawnZ = 3.5f
            val fresh = VehicleState(
                id = nextVehicleId++,
                type = VehicleType.CLASSIC,
                x = spawnX,
                y = 0f,
                z = spawnZ,
                yaw = 90f,
                color = Color.rgb(255, 198, 18),
                isTrafficAi = true,
                aiTargetIndex = 1,
                aiRouteId = 1,
                isTaxi = true,
                isBanditTaxi = true,
            )
            vehicles.add(fresh)
            fresh
        }
        banditBossVehicleId = taxi.id
        // Remove any lingering free-roam bandit boss NPC so final fight is clean
        npcs.removeAll { it.isBanditTaxiDriver && it.bossFromMission }
        sound.playRedAlertSiren()
    }

    private fun ejectBanditTaxiDriver(veh: VehicleState, fromFinalMission: Boolean) {
        if (veh.driverExited) return
        veh.driverExited = true
        veh.isTrafficAi = false
        veh.speed = 0f
        veh.driverDoorAngle = 72f
        val rad = Math.toRadians(veh.yaw.toDouble()).toFloat()
        val sinY = sin(rad)
        val cosY = cos(rad)
        val ejectLx = veh.type.halfWidth + 1.55f
        val ex = veh.x + ejectLx * cosY - 0.1f * sinY
        val ez = veh.z - ejectLx * sinY - 0.1f * cosY
        val safeX = if (!collidesWorld(ex, ez, 0.5f)) ex else veh.x - ejectLx * cosY
        val safeZ = if (!collidesWorld(ex, ez, 0.5f)) ez else veh.z + ejectLx * sinY
        val bossHp = if (fromFinalMission) 18 else 8
        val bandit = NpcPedestrian(
            id = nextDynamicNpcId++,
            x = safeX,
            z = safeZ,
            yaw = veh.yaw - 90f,
            speed = 4.2f,
            walkPhase = 0f,
            shirtColor = Color.rgb(34, 36, 44),
            pantsColor = Color.rgb(24, 28, 38),
            hairColor = Color.rgb(178, 138, 86),
            skinColor = Color.rgb(232, 194, 170),
            homeX = safeX,
            homeZ = safeZ,
            axisX = true,
            patrolDist = 30f,
            hp = bossHp,
            maxHp = bossHp,
            hostileTimer = 999f,
            punchCooldown = 0.65f,
            isAngryOwner = true,
            isFemale = false,
            isBanditTaxiDriver = true,
            hasGolfClub = true,
            bossFromMission = fromFinalMission,
        )
        npcs.add(bandit)
        if (fromFinalMission || activeBanditBossId == null) {
            activeBanditBossId = bandit.id
        }
        val m = activeMission
        if (fromFinalMission && m != null && m.type == MissionType.FINAL_BANDIT_TAXI && m.currentIndex == 0) {
            m.currentIndex = 1
        }
        sound.playGolfSwing()
        spawnBurst(safeX, 1.35f, safeZ, Color.rgb(255, 72, 56), 14)
        showBanner(
            if (fromFinalMission) "БАНДИТ-ТАКСИСТ ВИЙШОВ! Здолай його!" else "БАНДИТ-ТАКСИСТ вийшов з ключкою для гольфа!",
            0xFFFF4757L,
            3.2f,
        )
        showSubtitle(
            speaker = "Бандит-таксист",
            to = activeHero.name,
            text = if (fromFinalMission) "Ах ти! Подивимось, як ти витримаєш мою ключку для гольфа!" else "Хто вдарив моє таксі?! Зараз провчу ключкою для гольфа!",
            accentHex = 0xFFFF4757L,
            duration = 4.6f,
        )
    }

    private fun handleBanditDefeated(npc: NpcPedestrian) {
        if (activeBanditBossId == npc.id) {
            activeBanditBossId = null
        }
        val m = activeMission
        if (npc.bossFromMission && m != null && m.type == MissionType.FINAL_BANDIT_TAXI) {
            completeActiveMission(m)
        } else if (!npc.droppedCash) {
            npc.droppedCash = true
            cash += 450
            score += 650
            sound.playMissionComplete()
            spawnBurst(npc.x, 1.5f, npc.z, Color.rgb(255, 214, 48), 22)
            showBanner("БАНДИТА-ТАКСИСТА ПЕРЕМОЖЕНО! +450 ₴", 0xFF22E58BL, 3.0f)
        }
    }

    private fun completeActiveMission(m: ActiveMission) {
        cash += m.reward
        score += m.reward
        completedMissions.add(m.type)
        activeMission = null
        sound.playMissionComplete()
        spawnBurst(playerPosition().first, 2.2f, playerPosition().second, Color.rgb(255, 214, 48), 26)
        if (m.type == MissionType.FINAL_BANDIT_TAXI || completedMissions.size >= MissionType.entries.size) {
            campaignCompleted = true
            showBohdanivkaFinale = true
            showBanner("УСІ МІСІЇ ПРОЙДЕНО! Наступна частина — БОГДАНІВКА!", 0xFFFFD84BL, 5.0f)
            showSubtitle(
                speaker = activeHero.name,
                to = null,
                text = "Бандита-таксиста переможено! Велика Димерка вільна — далі їдемо в Богданівку!",
                accentHex = 0xFF22E58BL,
                duration = 6.0f,
            )
        } else {
            showBanner("МІСІЯ ВИКОНАНА! +${m.reward} ₴ (${completedMissions.size}/${MissionType.entries.size})", 0xFF22E58BL, 3.0f)
        }
        saveGame(0)
    }

    private fun hitVehicleWithPunch(veh: VehicleState, fromWeapon: Boolean = false) {
        veh.hitShakeTimer = 0.42f
        veh.hitFlashTimer = 0.14f
        veh.hitCount += 1
        veh.health = (veh.health - if (fromWeapon) 16f else 12f).coerceAtLeast(10f)
        sound.playCarHit()
        val hitY = veh.y + 0.9f
        spawnBurst(veh.x, hitY, veh.z, Color.rgb(255, 198, 52), 12)
        spawnBurst(veh.x, hitY + 0.35f, veh.z, Color.rgb(255, 112, 32), 6)

        if (veh.isBanditTaxi && !veh.driverExited) {
            val isFinal = activeMission?.type == MissionType.FINAL_BANDIT_TAXI || veh.id == banditBossVehicleId
            ejectBanditTaxiDriver(veh, fromFinalMission = isFinal)
        } else if (!fromWeapon) {
            if (veh.hitCount % 2 == 1) {
                sound.playHorn()
            }
            showBanner("БАМ! Удар по ${veh.type.displayName}!", 0xFFFFB800L, 1.4f)
            if (canPoliceSeePlayer() && wantedStars == 0 && bumpCooldown <= 0f) {
                raiseWantedStar("Хуліганство: удар по машині!")
                bumpCooldown = 4.0f
            }
        }
    }

    fun spawnOrBuyVehicle(type: VehicleType, color: Int) = synchronized(lock) {
        if (type !in unlockedVehicles && type.price > 0) {
            if (cash < type.price) {
                showBanner("Потрібно ${type.price} ₴!", 0xFFFF4757L, 1.8f)
                return@synchronized
            }
            cash -= type.price
            unlockedVehicles.add(type)
            sound.playUpgrade()
        }
        val pos = playerPosition()
        val yaw = activeVehicle()?.yaw ?: activeHero.yaw
        val rad = Math.toRadians(yaw.toDouble()).toFloat()
        val candidateSpots = listOf(
            pos.first + sin(rad) * 4.5f to pos.second + cos(rad) * 4.5f,
            pos.first to pos.second,
            0f to 14f,
            -14f to 0f,
        )
        val spot = candidateSpots.firstOrNull {
            !collidesWorld(it.first, it.second, type.halfWidth + 0.6f)
        } ?: (0f to 14f)

        val v = VehicleState(
            id = nextVehicleId++,
            type = type,
            x = spot.first.coerceIn(-DymerkaWorldData.WORLD_HALF + 20f, DymerkaWorldData.WORLD_HALF - 20f),
            y = 0f,
            z = spot.second.coerceIn(-DymerkaWorldData.WORLD_HALF + 20f, DymerkaWorldData.WORLD_HALF - 20f),
            yaw = yaw,
            color = color,
            isPlayerOwned = true,
        )
        vehicles.add(v)
        activeHero.inVehicleId = v.id
        showGarage = false
        resetInput()
        sound.playEnterCar()
        showBanner("Нове авто: ${type.displayName}", 0xFF22E58BL, 2.0f)
    }

    fun repaintCurrentVehicle(color: Int) = synchronized(lock) {
        val v = activeVehicle() ?: return@synchronized
        v.color = color
        if (wantedStars > 0) {
            clearWantedStars()
        } else {
            showBanner("Новий колір авто!", 0xFF29A8FFL, 1.6f)
            sound.playUpgrade()
        }
    }

    fun buySpeedUpgrade() = synchronized(lock) {
        val cost = speedUpgradeLevel * 300
        if (speedUpgradeLevel >= 5) {
            showBanner("Двигун вже на максимумі!", 0xFF22E58BL, 1.6f)
            return@synchronized
        }
        if (cash < cost) {
            showBanner("Потрібно $cost ₴!", 0xFFFF4757L, 1.6f)
            return@synchronized
        }
        cash -= cost
        speedUpgradeLevel++
        sound.playUpgrade()
        showBanner("Тюнінг двигуна: Рівень $speedUpgradeLevel", 0xFFFFB800L, 2.0f)
    }

    fun buyNitroUpgrade() = synchronized(lock) {
        val cost = nitroUpgradeLevel * 250
        if (nitroUpgradeLevel >= 5) {
            showBanner("Нітро вже на максимумі!", 0xFF22E58BL, 1.6f)
            return@synchronized
        }
        if (cash < cost) {
            showBanner("Потрібно $cost ₴!", 0xFFFF4757L, 1.6f)
            return@synchronized
        }
        cash -= cost
        nitroUpgradeLevel++
        sound.playUpgrade()
        showBanner("Тюнінг нітро: Рівень $nitroUpgradeLevel", 0xFF29A8FFL, 2.0f)
    }

    fun setGarageVisible(visible: Boolean) = synchronized(lock) {
        showGarage = visible
        if (visible) resetInput()
    }

    fun showBanner(text: String, colorHex: Long, duration: Float = 2.2f) {
        bannerText = text
        bannerColorHex = colorHex
        bannerTimer = duration
    }

    private fun heroAccentHex(heroId: Int): Long = when (heroId) {
        0 -> 0xFFFFB800L
        1 -> 0xFFFF5E6CL
        2 -> 0xFFFF7EB6L
        else -> 0xFF2ED573L
    }

    private fun speakerAccentHex(speaker: String): Long = when (speaker) {
        heroes[0].name, "Діма" -> 0xFFFFB800L
        heroes[1].name, "Артем" -> 0xFFFF5E6CL
        heroes[2].name, "Каріна" -> 0xFFFF7EB6L
        heroes[3].name, "Марко" -> 0xFF2ED573L
        else -> 0xFF29A8FFL
    }

    private fun voiceRoleForSpeaker(speaker: String): VoiceRole = when (speaker) {
        heroes[0].name, "Діма" -> VoiceRole.HERO_MALE
        heroes[1].name, "Артем" -> VoiceRole.HERO_MALE
        heroes[2].name, "Каріна" -> VoiceRole.HERO_FEMALE
        heroes[3].name, "Марко" -> VoiceRole.HERO_MALE
        "Бабка" -> VoiceRole.BABKA
        "Тьотка" -> VoiceRole.AUNT
        "Синок" -> VoiceRole.SON
        "Учитель" -> VoiceRole.TEACHER
        "Школяр" -> VoiceRole.SON
        "Диспетчер 112" -> VoiceRole.DISPATCH
        else -> VoiceRole.HERO_MALE
    }

    private var activeStrangerPersona: StrangerPersona? = null

    private fun showSubtitle(speaker: String, to: String?, text: String, accentHex: Long, duration: Float = 4.6f) {
        subtitleSpeaker = speaker
        subtitleTo = to
        subtitleText = text
        subtitleAccentHex = accentHex
        subtitleTimer = duration
        if (sound.enabled) {
            voice.speak(text, voiceRoleForSpeaker(speaker))
        }
    }

    // --- Weapons, Interiors, Shops, & Phone Controls ---

    fun cycleWeapon() = synchronized(lock) {
        if (activeVehicle() != null) return@synchronized
        val available = WeaponType.entries.filter {
            it in ownedWeapons || (currentInterior?.kind == BuildingKind.WEAPON_SHOP && it == WeaponType.PISTOL)
        }
        if (available.size <= 1) {
            showBanner("Купуй зброю у Магазині зброї (на заході)", 0xFF29A8FFL, 2.0f)
            return@synchronized
        }
        val idx = available.indexOf(activeWeapon)
        activeWeapon = available[(idx + 1) % available.size]
        sound.playRadioClick()
        showBanner("Зброя: ${activeWeapon.titleUk}", 0xFFFFB800L, 1.5f)
    }

    fun setPhoneVisible(visible: Boolean) = synchronized(lock) {
        showPhone = visible
        if (visible) {
            sound.playPhoneBeep(920f)
            resetInput()
        }
    }

    fun dialEmergency(dialedNumber: String, service: EmergencyService) = synchronized(lock) {
        sound.playPhoneDial()
        val outPos = outdoorPlayerPosition()
        var sx = outPos.first
        var sz = outPos.second
        // Pick a road-clear spawn point ~38..48m away so emergency units always reach you fast!
        for (attempt in 0 until 16) {
            val angle = ((attempt / 16f) * 2f * PI.toFloat()) + Math.random().toFloat() * 0.25f
            val spawnDist = 38f + (attempt % 3) * 4.5f
            val cx = (outPos.first + cos(angle) * spawnDist).coerceIn(-DymerkaWorldData.WORLD_HALF + 25f, DymerkaWorldData.WORLD_HALF - 25f)
            val cz = (outPos.second + sin(angle) * spawnDist).coerceIn(-DymerkaWorldData.WORLD_HALF + 25f, DymerkaWorldData.WORLD_HALF - 25f)
            if (!collidesOutdoorWorld(cx, cz, 2.2f)) {
                sx = cx
                sz = cz
                break
            }
        }
        val yaw = Math.toDegrees(atan2((outPos.first - sx).toDouble(), (outPos.second - sz).toDouble())).toFloat()

        // Remove older emergency service vehicle if still pending
        emergencyVehicleId?.let { oldId ->
            vehicles.removeAll { it.id == oldId && it.id != activeHero.inVehicleId }
        }

        val vType = when (service) {
            EmergencyService.POLICE -> VehicleType.POLICE
            EmergencyService.FIRE -> VehicleType.FIRE_TRUCK
            EmergencyService.AMBULANCE -> VehicleType.AMBULANCE
        }
        val vColor = when (service) {
            EmergencyService.POLICE -> Color.rgb(245, 248, 255)
            EmergencyService.FIRE -> Color.rgb(218, 36, 36)
            EmergencyService.AMBULANCE -> Color.rgb(248, 250, 252)
        }
        val veh = VehicleState(
            id = nextVehicleId++,
            type = vType,
            x = sx, y = 0f, z = sz,
            yaw = yaw,
            color = vColor,
            isChaseSpawn = service == EmergencyService.POLICE,
        )
        vehicles.add(veh)
        emergencyVehicleId = veh.id
        emergencyServiceActive = service
        emergencyTargetX = outPos.first
        emergencyTargetZ = outPos.second
        emergencyFireSprayTimer = 0f
        emergencyStayTimer = 0f
        emergencyStuckTimer = 0f
        emergencyLastDist = hypot(outPos.first - sx, outPos.second - sz)
        emergencyDeployed = false

        val msg = when (service) {
            EmergencyService.POLICE -> "Дзвінок $dialedNumber → Поліція 102 вже їде до вас!"
            EmergencyService.FIRE -> "Дзвінок $dialedNumber → Пожежна ДСНС 101 мчить із сиренами!"
            EmergencyService.AMBULANCE -> "Дзвінок $dialedNumber → Швидка 103 вже в дорозі!"
        }
        phoneCallStatus = msg
        phoneClearTimer = 7.0f
        sound.playSirenChirp()
        showBanner(msg, 0xFF29A8FFL, 2.8f)
        if (sound.enabled) {
            val spoken = when (service) {
                EmergencyService.POLICE -> "Служба $dialedNumber. Патруль поліції виїхав на вашу адресу."
                EmergencyService.FIRE -> "Служба $dialedNumber. Пожежна бригада ДСНС уже в дорозі."
                EmergencyService.AMBULANCE -> "Служба $dialedNumber. Карета швидкої допомоги виїхала до вас."
            }
            voice.speak(spoken, VoiceRole.DISPATCH)
        }
    }

    fun openShop(kindOverride: ShopKind? = null) = synchronized(lock) {
        val kind = kindOverride
            ?: currentInterior?.let { DymerkaWorldData.shopKindForBuilding(it.kind) }
            ?: return@synchronized
        activeShop = kind
        resetInput()
        sound.playDoorOpen()
    }

    fun closeShop() = synchronized(lock) {
        activeShop = null
    }

    fun buySenseiOutfit(heroId: Int, outfitName: String, shirt: Int, sleeve: Int, pants: Int, shoe: Int, price: Int) = synchronized(lock) {
        val hero = heroes.getOrNull(heroId) ?: return@synchronized
        if (cash < price) {
            showBanner("Потрібно $price ₴!", 0xFFFF4757L, 1.8f)
            return@synchronized
        }
        cash -= price
        hero.shirtColor = shirt
        hero.sleeveColor = sleeve
        hero.pantsColor = pants
        hero.shoeColor = shoe
        score += 20
        sound.playCashRegister()
        showBanner("Sensei: ${hero.name} вдягнув «$outfitName»!", 0xFF22E58BL, 2.2f)
    }

    fun buyShopWeapon(weapon: WeaponType) = synchronized(lock) {
        if (weapon in ownedWeapons) {
            activeWeapon = weapon
            sound.playRadioClick()
            showBanner("Обрано: ${weapon.titleUk}", 0xFFFFB800L, 1.8f)
            return@synchronized
        }
        if (cash < weapon.price) {
            showBanner("Потрібно ${weapon.price} ₴!", 0xFFFF4757L, 1.8f)
            return@synchronized
        }
        cash -= weapon.price
        ownedWeapons.add(weapon)
        activeWeapon = weapon
        ammo += when (weapon) {
            WeaponType.PISTOL -> 36
            WeaponType.SHOTGUN -> 16
            WeaponType.RIFLE -> 60
            WeaponType.FIST, WeaponType.SNOWBALL -> 0
        }
        score += 40
        sound.playCashRegister()
        showBanner("Куплено: ${weapon.titleUk} (+набої)!", 0xFF22E58BL, 2.2f)
    }

    fun buyAmmoPack(amount: Int, price: Int) = synchronized(lock) {
        if (cash < price) {
            showBanner("Потрібно $price ₴!", 0xFFFF4757L, 1.8f)
            return@synchronized
        }
        cash -= price
        ammo += amount
        sound.playCashRegister()
        showBanner("Куплено +$amount набоїв!", 0xFF29A8FFL, 1.8f)
    }

    fun startRangeTraining() = synchronized(lock) {
        activeShop = null
        if (activeWeapon == WeaponType.FIST) {
            activeWeapon = WeaponType.PISTOL
            tempRangePistol = WeaponType.PISTOL !in ownedWeapons
        }
        sound.playUpgrade()
        showBanner("Тир: Цілься в мішені та тисни ВОГОНЬ! (+25 ₴)", 0xFFFFB800L, 2.6f)
    }

    fun buyKopieykaItem(title: String, healAmount: Int, price: Int) = synchronized(lock) {
        if (cash < price) {
            showBanner("Потрібно $price ₴!", 0xFFFF4757L, 1.8f)
            return@synchronized
        }
        cash -= price
        health = (health + healAmount).coerceAtMost(100f)
        snackCount = (snackCount + 1).coerceAtMost(99)
        score += 15
        sound.playCashRegister()
        showBanner("Копієчка: $title! +$healAmount HP (+1 в інвентар)", 0xFF22E58BL, 1.8f)
    }

    fun buyAvroraItem(title: String, armorAdd: Int, healAdd: Int, price: Int) = synchronized(lock) {
        if (cash < price) {
            showBanner("Потрібно $price ₴!", 0xFFFF4757L, 1.8f)
            return@synchronized
        }
        cash -= price
        if (armorAdd > 0) armor = (armor + armorAdd).coerceAtMost(100f)
        if (healAdd > 0) health = (health + healAdd).coerceAtMost(100f)
        winterTeaCount = (winterTeaCount + 1).coerceAtMost(99)
        score += 20
        sound.playCashRegister()
        showBanner("Аврора: $title куплено!", 0xFF29A8FFL, 1.8f)
    }

    fun buyShawarmaItem(title: String, armorAdd: Int, healAdd: Int, price: Int) = synchronized(lock) {
        if (cash < price) {
            voice.speak("Брат, трошки не вистачає грошей. Забігай пізніше!", VoiceRole.ASLBEK)
            showBanner("Аслбек: потрібно $price ₴!", 0xFFFF4757L, 2.0f)
            return@synchronized
        }
        cash -= price
        if (armorAdd > 0) armor = (armor + armorAdd).coerceAtMost(100f)
        if (healAdd > 0) health = (health + healAdd).coerceAtMost(100f)
        if (title.contains("чай", ignoreCase = true)) {
            winterTeaCount = (winterTeaCount + 1).coerceAtMost(99)
        } else {
            shawarmaCount = (shawarmaCount + 1).coerceAtMost(99)
        }
        score += 25
        sound.playSizzle()
        sound.playCashRegister()
        voice.speak("Тримай, друже! Гаряча, щойно з гриля! Смачного!", VoiceRole.ASLBEK)
        showBanner("Аслбек: $title! +$healAdd HP${if (armorAdd > 0) " +$armorAdd броні" else ""} (+1 в інвентар)", 0xFFFF9F2EL, 2.4f)
    }

    fun buyTechItem(itemId: String, price: Int) = synchronized(lock) {
        when (itemId) {
            "fast_charger" -> if (fastChargerOwned) {
                showBanner("Швидка зарядка 65W вже встановлена вдома!", 0xFF22E58BL, 1.8f)
                return@synchronized
            }
            "battery_saver" -> if (batterySaverOwned) {
                showBanner("Еко-оптимізація батареї вже активна!", 0xFF22E58BL, 1.8f)
                return@synchronized
            }
            "hd_lens" -> if (hdCameraLensOwned) {
                showBanner("HD-об'єктив камери вже встановлено!", 0xFF22E58BL, 1.8f)
                return@synchronized
            }
            "earbuds" -> if (wirelessEarbudsOwned) {
                showBanner("Бездротові навушники вже є!", 0xFF22E58BL, 1.8f)
                return@synchronized
            }
            "instant_charge" -> if (phoneBattery >= 99.5f) {
                showBanner("Батарея вже 100%!", 0xFF22E58BL, 1.6f)
                return@synchronized
            }
        }
        if (cash < price) {
            showBanner("Потрібно $price ₴!", 0xFFFF4757L, 1.8f)
            return@synchronized
        }
        cash -= price
        score += 20
        sound.playCashRegister()
        when (itemId) {
            "powerbank_1" -> {
                powerBankCount = (powerBankCount + 1).coerceAtMost(99)
                showBanner("ТехноМаркет: Павербанк 10000 мАг (+1 в інвентар)!", 0xFF29A8FFL, 2.2f)
            }
            "powerbank_pro" -> {
                powerBankCount = (powerBankCount + 2).coerceAtMost(99)
                phoneBattery = (phoneBattery + 30f).coerceAtMost(100f)
                lowBatteryWarned = phoneBattery <= 15f
                deadBatteryWarned = false
                sound.playChargeDing()
                showBanner("ТехноМаркет: Павербанк PRO (+2 шт. + 30% заряду)!", 0xFF22E58BL, 2.4f)
            }
            "fast_charger" -> {
                fastChargerOwned = true
                sound.playUpgrade()
                showBanner("Швидка зарядка 65W тепер працює вдома!", 0xFF22E58BL, 2.4f)
            }
            "battery_saver" -> {
                batterySaverOwned = true
                sound.playUpgrade()
                showBanner("Батарея телефону розряджається у 2 рази повільніше!", 0xFF22E58BL, 2.4f)
            }
            "hd_lens" -> {
                hdCameraLensOwned = true
                sound.playUpgrade()
                showBanner("HD Об'єктив встановлено: доступний 2x зум у камері!", 0xFF29A8FFL, 2.4f)
            }
            "earbuds" -> {
                wirelessEarbudsOwned = true
                sound.playUpgrade()
                showBanner("Навушники: економія батареї під час прослуховування радіо!", 0xFF29A8FFL, 2.4f)
            }
            "instant_charge" -> {
                phoneBattery = 100f
                lowBatteryWarned = false
                deadBatteryWarned = false
                sound.playChargeDing()
                showBanner("Телефон заряджено до 100% на вітрині!", 0xFF22E58BL, 2.0f)
            }
        }
    }

    fun usePowerBank() = synchronized(lock) {
        useInventoryItem("powerbank")
    }

    fun recordPhotoTaken() = synchronized(lock) {
        sound.playCameraShutter()
        val drain = if (batterySaverOwned) 0.7f else 1.3f
        phoneBattery = (phoneBattery - drain).coerceAtLeast(0f)
        score += 15
    }

    fun useInventoryItem(kind: String) = synchronized(lock) {
        when (kind) {
            "shawarma" -> if (shawarmaCount > 0) {
                shawarmaCount--
                health = (health + 40f).coerceAtMost(100f)
                armor = (armor + 15f).coerceAtMost(100f)
                sound.playSizzle()
                showBanner("З'їв гарячу шаурму! +40 HP • +15 броні", 0xFFFF9F2EL, 2.0f)
            }
            "tea" -> if (winterTeaCount > 0) {
                winterTeaCount--
                health = (health + 30f).coerceAtMost(100f)
                sound.playPickup()
                showBanner("Випив зимовий чай! +30 HP", 0xFF56C8FFL, 2.0f)
            }
            "snack" -> if (snackCount > 0) {
                snackCount--
                health = (health + 25f).coerceAtMost(100f)
                sound.playPickup()
                showBanner("Перекусив! +25 HP", 0xFF22E58BL, 2.0f)
            }
            "powerbank" -> if (powerBankCount > 0 && phoneBattery < 99.5f) {
                powerBankCount--
                phoneBattery = (phoneBattery + 55f).coerceAtMost(100f)
                lowBatteryWarned = phoneBattery <= 15f
                deadBatteryWarned = false
                sound.playChargeDing()
                syncRadioState()
                showBanner("Павербанк зарядив телефон (${phoneBattery.toInt()}%)!", 0xFF29A8FFL, 2.2f)
            } else if (powerBankCount <= 0) {
                showBanner("Немає павербанків! Купи в ТехноМаркеті", 0xFFFF4757L, 2.2f)
            }
        }
    }

    fun enterNearbyBuilding() = synchronized(lock) {
        if (currentInterior != null || activeVehicle() != null || activeHero.attachedToTrain) return@synchronized
        val near = findNearbyBuilding() ?: return@synchronized

        currentInterior = near
        inApartmentLobby = near.kind == BuildingKind.APARTMENT
        houseTrespassReported = false
        activeStrangerPersona = null
        interiorNpcs.clear()
        rangeTargets.clear()
        bullets.clear()

        when (near.kind) {
            BuildingKind.SCHOOL -> {
                interiorRoomHalfW = 14f
                interiorRoomHalfD = 12f
                populateSchoolInterior()
            }
            BuildingKind.WEAPON_SHOP -> {
                interiorRoomHalfW = 10f
                interiorRoomHalfD = 14f
                populateWeaponRangeInterior()
            }
            BuildingKind.HOUSE -> {
                interiorRoomHalfW = 7.6f
                interiorRoomHalfD = 7.0f
                populateStrangerHouseInterior()
            }
            BuildingKind.APARTMENT -> {
                // Під'їзд! Спочатку заходиш у під'їзд з ліфтом, сходами і поштовими скриньками
                interiorRoomHalfW = 7.2f
                interiorRoomHalfD = 8.4f
                populateApartmentLobbyInterior()
            }
            BuildingKind.HOME -> {
                interiorRoomHalfW = 8.8f
                interiorRoomHalfD = 8.2f
                health = 100f
                sound.playChargeDing()
                if (curfewWantedActive && wantedStars > 0) {
                    wantedStars = 0
                    peakWantedReached = 0
                    arrestProgress = 0f
                    isBeingArrested = false
                    curfewWantedActive = false
                    vehicles.removeAll { it.isChaseSpawn && it.id != activeHero.inVehicleId }
                    officers.removeAll { it.fromVehicleId != null }
                    for (v in vehicles) v.officersDeployed = false
                }
                val bannerMsg = if (isCurfewWindow()) {
                    "Дім героїв: Безпечно! Телефон на зарядці (${phoneBattery.toInt()}%)"
                } else {
                    "Дім героїв: Здоров'я 100% • Телефон заряджається!"
                }
                showBanner(bannerMsg, 0xFF22E58BL, 2.8f)
            }
            BuildingKind.BANK -> {
                interiorRoomHalfW = 11.5f
                interiorRoomHalfD = 10.5f
                populateBankOrOfficialInterior(near)
            }
            BuildingKind.HOSPITAL, BuildingKind.POLICE_STATION -> {
                interiorRoomHalfW = 11.0f
                interiorRoomHalfD = 10.0f
                populateBankOrOfficialInterior(near)
            }
            BuildingKind.CHURCH -> {
                interiorRoomHalfW = 10.0f
                interiorRoomHalfD = 11.5f
                populateShopInterior(near)
            }
            BuildingKind.MILITARY_HANGAR, BuildingKind.WAREHOUSE -> {
                interiorRoomHalfW = 13.0f
                interiorRoomHalfD = 13.0f
                populateBankOrOfficialInterior(near)
            }
            else -> {
                interiorRoomHalfW = 9.5f
                interiorRoomHalfD = 9.0f
                populateShopInterior(near)
            }
        }

        activeHero.x = 0f
        activeHero.y = 0f
        activeHero.z = interiorRoomHalfD - 2.0f
        activeHero.yaw = 180f
        lookYaw = 180f
        lookPitch = 1f
        snapCompanionCatsToOwners()
        sound.playDoorOpen()
        if (near.kind == BuildingKind.SCHOOL) {
            showBanner("Димерський Ліцей • Школярі бігають по коридору!", 0xFFFFB800L, 2.6f)
        } else if (near.kind == BuildingKind.HOUSE) {
            triggerStrangerHouseReaction()
        } else if (near.kind == BuildingKind.APARTMENT) {
            showBanner("Під'їзд будинку • Підійди до дверей у кінці щоб зайти в квартиру!", 0xFF29A8FFL, 3.0f)
        } else if (near.kind == BuildingKind.WEAPON_SHOP) {
            if (activeWeapon == WeaponType.FIST) {
                activeWeapon = WeaponType.PISTOL
                tempRangePistol = WeaponType.PISTOL !in ownedWeapons
            }
            showBanner("Магазин зброї і Тир • Стріляй по мішенях або відкрий МАГАЗИН!", 0xFFFFB800L, 2.8f)
        } else if (near.kind == BuildingKind.SHAWARMA) {
            sound.playSizzle()
            voice.speak("Салам, брат! Заходь погрітися! Найкраща шаурма у всій Великій Димерці!", VoiceRole.ASLBEK)
            showBanner("Шаурмічна у Аслбека • Натисни МАГАЗИН щоб замовити!", 0xFFFF9F2EL, 3.0f)
        } else if (near.kind == BuildingKind.TECH_SHOP) {
            showBanner("ТехноМаркет • Павербанки, зарядки 65W та оптика! Натисни МАГАЗИН!", 0xFF29A8FFL, 3.0f)
        } else if (DymerkaWorldData.shopKindForBuilding(near.kind) != null) {
            showBanner("${near.label} • Натисни МАГАЗИН щоб зробити покупки!", 0xFF22E58BL, 2.4f)
        } else if (near.kind != BuildingKind.HOME) {
            showBanner("Всередині: ${near.label}", 0xFF29A8FFL, 2.0f)
        }
    }

    fun enterApartmentFlat() = synchronized(lock) {
        val b = currentInterior ?: return@synchronized
        if (!inApartmentLobby || b.kind != BuildingKind.APARTMENT) return@synchronized
        inApartmentLobby = false
        interiorRoomHalfW = 7.6f
        interiorRoomHalfD = 7.0f
        interiorNpcs.clear()
        bullets.clear()
        populateStrangerHouseInterior()
        activeHero.x = 0f
        activeHero.y = 0f
        activeHero.z = interiorRoomHalfD - 2.0f
        activeHero.yaw = 180f
        lookYaw = 180f
        sound.playDoorOpen()
        triggerStrangerHouseReaction()
    }

    private fun triggerStrangerHouseReaction() {
        houseTrespassReported = true
        sound.playAlarm()
        val persona = activeStrangerPersona ?: StrangerPersona.BABKA
        when (persona) {
            StrangerPersona.BABKA -> {
                showSubtitle(
                    speaker = "Бабка",
                    to = activeHero.name,
                    text = "Ах ти ж розбійнику! А ну геть з моєї хати, зараз віником прожену і 102 викличу!",
                    accentHex = 0xFFFF4757L,
                    duration = 5.0f,
                )
            }
            StrangerPersona.AUNT -> {
                showSubtitle(
                    speaker = "Тьотка",
                    to = activeHero.name,
                    text = "Хто тебе сюди пустив?! Виходь негайно з чужого дому, я вже дзвоню в поліцію!",
                    accentHex = 0xFFFF5E6CL,
                    duration = 5.0f,
                )
            }
            StrangerPersona.SON_CALLING_MOM -> {
                showSubtitle(
                    speaker = "Синок",
                    to = "Мама",
                    text = "МАМОО!! МАМО, ДО НАС У ХАТУ ХТОСЬ ЗАЛІЗ!! Алло, мамо, визивай поліцію 102!!",
                    accentHex = 0xFFFFB800L,
                    duration = 5.2f,
                )
            }
        }
        raiseWantedStar("Вторгнення в чуже житло!")
    }

    fun exitInterior() = synchronized(lock) {
        val b = currentInterior ?: return@synchronized
        val door = DymerkaWorldData.doorPosition(b)
        currentInterior = null
        inApartmentLobby = false
        activeStrangerPersona = null
        interiorNpcs.clear()
        rangeTargets.clear()
        activeShop = null
        bullets.clear()
        if (tempRangePistol) {
            tempRangePistol = false
            if (activeWeapon !in ownedWeapons) activeWeapon = WeaponType.FIST
        }
        val safeX = if (!collidesOutdoorWorld(door.first, door.second, 0.55f)) door.first else door.first + 2f
        val safeZ = if (!collidesOutdoorWorld(door.first, door.second, 0.55f)) door.second else door.second + 2f
        activeHero.x = safeX
        activeHero.y = 0f
        activeHero.z = safeZ
        activeHero.yaw = if (door.second > b.z) 0f else 180f
        lookYaw = activeHero.yaw
        snapCompanionCatsToOwners()
        sound.playDoorOpen()
        showBanner("Вийшли з: ${b.label}", 0xFF29A8FFL, 1.5f)
    }

    private fun populateSchoolInterior() {
        val shirtColors = listOf(
            Color.rgb(245, 206, 48), Color.rgb(52, 168, 235),
            Color.rgb(242, 92, 128), Color.rgb(66, 204, 122), Color.rgb(174, 118, 242),
        )
        for (i in 0 until 5) {
            val sx = -9f + i * 4.5f
            val sz = -5.5f + (i % 3) * 3.5f
            interiorNpcs.add(
                InteriorNpc(
                    id = i + 1,
                    role = InteriorNpcRole.STUDENT,
                    x = sx, z = sz, yaw = if (i % 2 == 0) 90f else -90f,
                    speed = 4.6f + (i % 3) * 0.65f,
                    walkPhase = i * 0.9f,
                    shirtColor = shirtColors[i % shirtColors.size],
                    pantsColor = Color.rgb(42, 54, 78),
                    hairColor = Color.rgb(62, 42, 26),
                    skinColor = Color.rgb(236, 198, 170),
                    homeX = sx, homeZ = sz,
                    patrolDist = 4.5f + (i % 2) * 3.0f,
                    dir = if (i % 2 == 0) 1f else -1f,
                    axisX = i % 2 == 0,
                    scale = 0.82f,
                ),
            )
        }
        // Two strict Teachers!
        interiorNpcs.add(
            InteriorNpc(
                id = 10, role = InteriorNpcRole.TEACHER,
                x = -5f, z = -2f, yaw = 90f, speed = 1.9f, walkPhase = 0f,
                shirtColor = Color.rgb(112, 52, 86), pantsColor = Color.rgb(34, 36, 46),
                hairColor = Color.rgb(92, 58, 38), skinColor = Color.rgb(238, 200, 172),
                homeX = 0f, homeZ = -2f, patrolDist = 7.5f, axisX = true, scale = 1.04f,
            ),
        )
        interiorNpcs.add(
            InteriorNpc(
                id = 11, role = InteriorNpcRole.TEACHER,
                x = 6f, z = 4f, yaw = 180f, speed = 1.8f, walkPhase = 1.2f,
                shirtColor = Color.rgb(42, 68, 108), pantsColor = Color.rgb(32, 34, 42),
                hairColor = Color.rgb(162, 162, 168), skinColor = Color.rgb(236, 198, 172),
                homeX = 6f, homeZ = 2f, patrolDist = 4.5f, axisX = false, scale = 1.04f,
            ),
        )
    }

    private fun populateWeaponRangeInterior() {
        interiorNpcs.add(
            InteriorNpc(
                id = 20, role = InteriorNpcRole.CLERK,
                x = -6.2f, z = 3.5f, yaw = 90f, speed = 0.6f, walkPhase = 0f,
                shirtColor = Color.rgb(54, 62, 48), pantsColor = Color.rgb(32, 34, 38),
                hairColor = Color.rgb(42, 34, 28), skinColor = Color.rgb(232, 194, 166),
                homeX = -6.2f, homeZ = 3.5f, patrolDist = 1.6f, axisX = false,
            ),
        )
        // Moving shooting range targets downrange!
        rangeTargets.add(RangeTarget(1, -4.5f, 1.5f, -7.5f, baseX = -4.5f, moveSpeed = 2.6f, moveRange = 2.8f, phase = 0f))
        rangeTargets.add(RangeTarget(2, 3.5f, 1.6f, -9.5f, baseX = 3.5f, moveSpeed = 3.4f, moveRange = 3.5f, phase = 1.5f))
        rangeTargets.add(RangeTarget(3, 0.0f, 1.8f, -11.5f, baseX = 0.0f, moveSpeed = 4.2f, moveRange = 5.5f, phase = 3.1f))
        rangeTargets.add(RangeTarget(4, -2.0f, 1.4f, -6.2f, baseX = -2.0f, moveSpeed = 1.9f, moveRange = 2.2f, phase = 0.8f))
    }

    private fun populateApartmentLobbyInterior() {
        // Neighbouring babka peeking around the hallway!
        interiorNpcs.add(
            InteriorNpc(
                id = 29, role = InteriorNpcRole.BABKA,
                x = -2.5f, z = -1.2f, yaw = 0f, speed = 1.4f, walkPhase = 0f,
                shirtColor = Color.rgb(138, 72, 92), pantsColor = Color.rgb(52, 48, 56),
                hairColor = Color.rgb(214, 214, 222), skinColor = Color.rgb(234, 196, 170),
                homeX = -2.5f, homeZ = -1.2f, patrolDist = 2.4f, axisX = false,
            ),
        )
    }

    private fun populateStrangerHouseInterior() {
        val roll = (Math.random() * 3).toInt().coerceIn(0, 2)
        val persona = StrangerPersona.entries[roll]
        activeStrangerPersona = persona
        when (persona) {
            StrangerPersona.BABKA -> interiorNpcs.add(
                InteriorNpc(
                    id = 31, role = InteriorNpcRole.BABKA,
                    x = -1.8f, z = -2.0f, yaw = 0f, speed = 3.6f, walkPhase = 0f,
                    shirtColor = Color.rgb(148, 62, 82), pantsColor = Color.rgb(44, 42, 52),
                    hairColor = Color.rgb(220, 222, 228), skinColor = Color.rgb(236, 198, 172),
                    homeX = 0f, homeZ = -2.0f, patrolDist = 4.5f, axisX = true,
                    chasesPlayer = true,
                ),
            )
            StrangerPersona.AUNT -> interiorNpcs.add(
                InteriorNpc(
                    id = 32, role = InteriorNpcRole.AUNT,
                    x = 1.8f, z = -2.2f, yaw = 0f, speed = 3.2f, walkPhase = 0f,
                    shirtColor = Color.rgb(218, 74, 128), pantsColor = Color.rgb(46, 52, 68),
                    hairColor = Color.rgb(168, 62, 46), skinColor = Color.rgb(238, 200, 172),
                    homeX = 0f, homeZ = -2.2f, patrolDist = 4.5f, axisX = true,
                    chasesPlayer = true,
                ),
            )
            StrangerPersona.SON_CALLING_MOM -> interiorNpcs.add(
                InteriorNpc(
                    id = 33, role = InteriorNpcRole.SON_CALLING_MOM,
                    x = 0f, z = -1.6f, yaw = 0f, speed = 5.0f, walkPhase = 0f,
                    shirtColor = Color.rgb(42, 162, 232), pantsColor = Color.rgb(42, 54, 78),
                    hairColor = Color.rgb(92, 62, 34), skinColor = Color.rgb(240, 202, 176),
                    homeX = 0f, homeZ = -1.6f, patrolDist = 5.5f, axisX = true,
                    scale = 0.80f, callingMomTimer = 8.0f,
                ),
            )
        }
    }

    private fun populateBankOrOfficialInterior(b: Building) {
        val guardShirt = when (b.kind) {
            BuildingKind.POLICE_STATION -> Color.rgb(24, 58, 134)
            BuildingKind.MILITARY_HANGAR -> Color.rgb(66, 86, 48)
            BuildingKind.HOSPITAL -> Color.rgb(244, 248, 252)
            else -> Color.rgb(36, 44, 58)
        }
        interiorNpcs.add(
            InteriorNpc(
                id = 38, role = InteriorNpcRole.GUARD,
                x = -4.2f, z = -2.5f, yaw = 90f, speed = 1.4f, walkPhase = 0f,
                shirtColor = guardShirt, pantsColor = Color.rgb(28, 32, 40),
                hairColor = Color.rgb(46, 36, 28), skinColor = Color.rgb(232, 194, 166),
                homeX = -4.2f, homeZ = -2.5f, patrolDist = 3.2f, axisX = false,
            ),
        )
        interiorNpcs.add(
            InteriorNpc(
                id = 39, role = InteriorNpcRole.CLERK,
                x = 1.2f, z = -5.5f, yaw = 0f, speed = 0.9f, walkPhase = 0f,
                shirtColor = if (b.kind == BuildingKind.BANK) Color.rgb(22, 42, 74) else guardShirt,
                pantsColor = Color.rgb(32, 36, 44),
                hairColor = Color.rgb(72, 48, 32), skinColor = Color.rgb(238, 200, 172),
                homeX = 1.2f, homeZ = -5.5f, patrolDist = 3.0f, axisX = true,
            ),
        )
    }

    private fun populateShopInterior(b: Building) {
        if (b.kind == BuildingKind.SHAWARMA) {
            interiorNpcs.add(
                InteriorNpc(
                    id = 45, role = InteriorNpcRole.ASLBEK,
                    x = 0f, z = -3.9f, yaw = 0f, speed = 0.6f, walkPhase = 0f,
                    shirtColor = Color.rgb(248, 248, 250), pantsColor = Color.rgb(34, 38, 46),
                    hairColor = Color.rgb(32, 24, 18), skinColor = Color.rgb(218, 176, 144),
                    homeX = 0f, homeZ = -3.9f, patrolDist = 1.8f, axisX = true,
                ),
            )
            return
        }
        val clerkShirt = when (b.kind) {
            BuildingKind.SENSEI -> Color.rgb(28, 30, 38)
            BuildingKind.KOPIEYKA -> Color.rgb(218, 42, 46)
            BuildingKind.AVRORA -> Color.rgb(255, 204, 24)
            BuildingKind.FORA -> Color.rgb(34, 152, 82)
            BuildingKind.CHURCH -> Color.rgb(52, 42, 72)
            BuildingKind.PHARMACY -> Color.rgb(246, 248, 252)
            BuildingKind.TECH_SHOP -> Color.rgb(24, 128, 232)
            else -> Color.rgb(62, 108, 178)
        }
        interiorNpcs.add(
            InteriorNpc(
                id = 40, role = InteriorNpcRole.CLERK,
                x = 0f, z = -4.8f, yaw = 0f, speed = 0.8f, walkPhase = 0f,
                shirtColor = clerkShirt, pantsColor = Color.rgb(34, 38, 48),
                hairColor = Color.rgb(52, 36, 24), skinColor = Color.rgb(236, 198, 170),
                homeX = 0f, homeZ = -4.8f, patrolDist = 2.5f, axisX = true,
            ),
        )
    }

    private var electricHumTimer: Float = 0f

    fun step(rawDt: Float) = synchronized(lock) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += dt
        if (skyFlashIntensity > 0f) {
            skyFlashIntensity = (skyFlashIntensity - dt * 1.85f).coerceAtLeast(0f)
        }
        if (blastShakeTimer > 0f) {
            blastShakeTimer = (blastShakeTimer - dt).coerceAtLeast(0f)
            if (blastShakeTimer <= 0f) blastShakeStrength = 0f
        }
        val curfewClockNow = isCurfewWindow()
        val clockSpeed = when {
            phase != GamePhase.PLAYING -> 1f
            curfewClockNow && currentInterior?.kind == BuildingKind.HOME -> 8.0f
            curfewClockNow -> 4.5f
            else -> 1f
        }
        gameMinuteOfDay += dt * clockSpeed
        if (gameMinuteOfDay >= 1440f) gameMinuteOfDay -= 1440f
        if (abs(gameMinuteOfDay - 1080f) <= 0.5f) {
            showBanner("ОЛІМПІАДИ В ДИМЕРЦІ! Змагання у спортзалі та на стадіоні!", 0xFF29A8FFL, 3.5f)
        }
        timeOfDay = when {
            gameMinuteOfDay >= 360f && gameMinuteOfDay < 1080f -> TimeOfDay.DAY
            gameMinuteOfDay >= 1080f && gameMinuteOfDay < 1260f -> TimeOfDay.SUNSET
            else -> TimeOfDay.NIGHT
        }

        // Sync live Internet Ukrainian car radio playback state cleanly
        syncRadioState()

        updateTrainSystem(dt)
        updateOnlinePlayers(dt)
        if (phase == GamePhase.PLAYING && currentInterior == null) {
            winterWindTimer -= dt
            if (winterWindTimer <= 0f) {
                winterWindTimer = 15f + Math.random().toFloat() * 7f
                sound.playWinterWindAmbience()
            }
            electricHumTimer -= dt
            if (electricHumTimer <= 0f) {
                val px = activeHero.x
                val pz = activeHero.z
                val nearSubstation = DymerkaWorldData.props.any {
                    it.kind == PropKind.TRANSFORMER && abs(it.x - px) < 16f && abs(it.z - pz) < 16f
                }
                if (nearSubstation) {
                    sound.playElectricHum()
                    electricHumTimer = 3.8f
                } else {
                    electricHumTimer = 1.0f
                }
            }
        }

        if (fireworkCooldown > 0f) fireworkCooldown = (fireworkCooldown - dt).coerceAtLeast(0f)

        if (phase == GamePhase.TITLE) {
            updateTitleCamera()
            updateTrafficAI(dt)
            updateNpcs(dt)
            updateCats(dt)
            updateOfficers(dt)
            updatePoliceAI(dt)
            separateOverlappingVehicles()
            updateBullets(dt)
            updateFireworks(dt)
            updateParticles(dt)
            return@synchronized
        }
        if (phase == GamePhase.PAUSED || showGarage || showMap || activeShop != null || showTrainDestinations) return@synchronized

        // Wasted / Busted cinematic respawn countdown
        if (endState != EndState.NONE) {
            endTimer -= dt
            updateParticles(dt)
            updateBullets(dt)
            if (endTimer <= 0f) {
                completeRespawn()
            }
            return@synchronized
        }

        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerText = null
        }
        updateCurfew(dt)
        updatePhoneBattery(dt)
        updateAirAlerts(dt)
        updateAirThreats(dt)
        if (subtitleTimer > 0f) {
            subtitleTimer -= dt
            if (subtitleTimer <= 0f) {
                subtitleSpeaker = null
                subtitleTo = null
                subtitleText = null
            }
        }
        // Rare spontaneous hero-to-hero chatter subtitles
        nextChatterTimer -= dt
        if (nextChatterTimer <= 0f && subtitleText == null && wantedStars == 0 && endState == EndState.NONE) {
            nextChatterTimer = 22f + Math.random().toFloat() * 14f
            val list = DymerkaWorldData.heroDialogues
            if (list.isNotEmpty()) {
                val dlg = list[(Math.random() * list.size).toInt().coerceIn(0, list.lastIndex)]
                val fromH = heroes.getOrElse(dlg.fromHeroId) { activeHero }
                val toH = heroes.getOrElse(dlg.toHeroId) { heroes.first() }
                showSubtitle(
                    speaker = fromH.name,
                    to = toH.name,
                    text = dlg.text,
                    accentHex = heroAccentHex(fromH.id),
                    duration = 4.6f,
                )
            }
        }
        if (phoneClearTimer > 0f) {
            phoneClearTimer -= dt
            if (phoneClearTimer <= 0f) phoneCallStatus = null
        }
        if (fireCooldown > 0f) fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (tankCannonCooldown > 0f) tankCannonCooldown = (tankCannonCooldown - dt).coerceAtLeast(0f)
        if (bumpCooldown > 0f) bumpCooldown -= dt
        if (gasCooldown > 0f) gasCooldown -= dt
        if (lastPunchHitTimer > 0f) lastPunchHitTimer -= dt
        if (activeHero.punchTimer > 0f) {
            activeHero.punchTimer = (activeHero.punchTimer - dt).coerceAtLeast(0f)
        }

        // Apply intuitive camera look-drag globally (Right drag = look right, Up drag = look up)
        if (abs(input.cameraYawDelta) > 0.001f || abs(input.cameraPitchDelta) > 0.001f) {
            if (cameraMode == CameraMode.FIRST_PERSON) {
                if (activeVehicle() != null) {
                    thirdPersonYawOffset = (thirdPersonYawOffset - input.cameraYawDelta * 0.22f).coerceIn(-85f, 85f)
                } else {
                    lookYaw -= input.cameraYawDelta * 0.24f
                }
                lookPitch = (lookPitch - input.cameraPitchDelta * 0.16f).coerceIn(-42f, 52f)
            } else {
                thirdPersonYawOffset -= input.cameraYawDelta * 0.26f
                thirdPersonPitch = (thirdPersonPitch + input.cameraPitchDelta * 0.16f).coerceIn(8f, 44f)
            }
        }

        if (input.hornPressed) {
            input.hornPressed = false
            val veh = activeVehicle()
            if (veh != null && veh.type == VehicleType.TANK) {
                fireTankCannon(veh)
            } else {
                if (veh != null && (veh.type == VehicleType.BICYCLE || veh.type == VehicleType.SCOOTER)) {
                    sound.playBikeBell()
                } else {
                    sound.playHorn()
                }
                val pos = playerPosition()
                spawnBurst(pos.first, 1.8f, pos.second, Color.rgb(255, 224, 62), 6)
                for (npc in npcs) {
                    if (npc.knockdownTimer <= 0f && hypot(npc.x - pos.first, npc.z - pos.second) < 16f) {
                        npc.panicTimer = 3.5f
                    }
                }
            }
        }

        val currentVeh = activeVehicle()
        if (carjackState != null) {
            updateCarjackSequence(dt)
        } else if (trainCarMode != TrainCarMode.NONE) {
            updateInsideTrain(dt)
        } else if (currentVeh != null) {
            updateDrivenVehicle(currentVeh, dt)
            activeHero.x = currentVeh.x
            activeHero.y = currentVeh.y
            activeHero.z = currentVeh.z
            activeHero.yaw = currentVeh.yaw
        } else {
            if (input.trainGrabPressed && currentInterior == null) {
                input.trainGrabPressed = false
                toggleTrainGrab()
            }
            if (activeHero.attachedToTrain && currentInterior == null) {
                updateTrainSurfing(dt)
            } else {
                updateActiveHeroOnFoot(dt)
            }
        }
        updateAutonomousHeroes(dt)

        if (input.robPressed && currentInterior == null) {
            input.robPressed = false
            triggerBankRobbery()
        }

        cachedPoliceCanSee = if (currentInterior != null) false else canPoliceSeePlayer()
        if (currentInterior != null) {
            updateInteriorEntities(dt)
            updateCats(dt)
        } else {
            updateTrafficAI(dt)
            updateNpcs(dt)
            updateCats(dt)
            updateOfficers(dt)
            updatePoliceAI(dt)
            separateOverlappingVehicles()
            updateEmergencyVehicle(dt)
            updatePickups(dt)
            updateDroppedLoot(dt)
            updateBankRobbery(dt)
            updateCoins(dt)
            updateWinterGifts(dt)
            updateGoldenAirdrop(dt)
            updateBribeStars(dt)
            updateMission(dt)
            updateGasPad()
        }
        if (currentInterior == null) {
            updateFireworks(dt)
        }
        updateBullets(dt)
        updateParticles(dt)
        updateGameplayCamera(dt)

        if (damageFlashTimer > 0f) damageFlashTimer = (damageFlashTimer - dt).coerceAtLeast(0f)

        input.cameraYawDelta = 0f
        input.cameraPitchDelta = 0f
        input.jumpPressed = false
        input.punchPressed = false
        input.trainGrabPressed = false
        input.robPressed = false
    }

    private fun updateTitleCamera() {
        val angle = worldTime * 0.18f
        val radius = 34f
        camX = sin(angle) * radius
        camZ = cos(angle) * radius
        camY = 12.6f + sin(worldTime * 0.45f) * 1.1f
        camLookX = 0f
        camLookY = 3.0f
        camLookZ = -2f
    }

    private fun updateActiveHeroOnFoot(dt: Float) {
        val h = activeHero
        val speedMult = if (input.sprint) 12.0f else 7.2f
        val mag = hypot(input.moveX, input.moveY).coerceAtMost(1f)

        if (mag > 0.08f) {
            // Move relative to the horizontal view direction
            val viewYawRad = if (cameraMode == CameraMode.FIRST_PERSON) {
                Math.toRadians(lookYaw.toDouble()).toFloat()
            } else {
                atan2((camLookX - camX).toDouble(), (camLookZ - camZ).toDouble()).toFloat()
            }
            val fx = sin(viewYawRad)
            val fz = cos(viewYawRad)
            // Right-hand side perpendicular vector when looking along (fx, 0, fz) with Y-up:
            val rx = -fz
            val rz = fx

            val vx = (fx * input.moveY + rx * input.moveX) * speedMult
            val vz = (fz * input.moveY + rz * input.moveX) * speedMult

            val nextX = h.x + vx * dt
            val nextZ = h.z + vz * dt
            if (!collidesWorld(nextX, h.z, 0.55f)) h.x = nextX
            if (!collidesWorld(h.x, nextZ, 0.55f)) h.z = nextZ

            if (cameraMode == CameraMode.FIRST_PERSON) {
                h.yaw = lookYaw
            } else {
                val targetYaw = Math.toDegrees(atan2(vx.toDouble(), vz.toDouble())).toFloat()
                h.yaw = lerpAngle(h.yaw, targetYaw, (dt * 12f).coerceAtMost(1f))
            }
            h.speed = speedMult * mag
            h.walkPhase += dt * (if (input.sprint) 14f else 9.5f) * mag
            if (h.grounded) {
                val halfStep = (h.walkPhase / PI.toFloat()).toInt()
                if (halfStep != lastHeroStepHalf) {
                    lastHeroStepHalf = halfStep
                    val onRink = currentInterior == null &&
                        hypot(h.x - DymerkaWorldData.RINK_X, h.z - DymerkaWorldData.RINK_Z) < 15.5f
                    if (onRink) {
                        sound.playIceGlide()
                    } else {
                        sound.playStep(onSnow = currentInterior == null, sprinting = input.sprint)
                    }
                }
            }
        } else {
            h.speed *= 0.8f
            if (cameraMode == CameraMode.FIRST_PERSON) h.yaw = lookYaw
        }

        if (input.punchPressed) {
            performActionAttack()
        }

        val groundY = if (currentInterior != null) 0f else DymerkaWorldData.platformHeightAt(h.x, h.z)
        if (input.jumpPressed && h.grounded) {
            h.vy = 8.8f
            h.grounded = false
            sound.playJump()
        }
        if (!h.grounded || h.y > groundY + 0.02f) {
            val wasAirborne = !h.grounded
            h.vy -= 22f * dt
            h.y += h.vy * dt
            if (h.y <= groundY) {
                h.y = groundY
                h.vy = 0f
                h.grounded = true
                if (wasAirborne) sound.playLand()
            }
        } else if (h.y < groundY) {
            h.y = groundY
            h.vy = 0f
            h.grounded = true
        }
        val lim = if (currentInterior != null) interiorRoomHalfW else DymerkaWorldData.WORLD_HALF - 10f
        val limZ = if (currentInterior != null) interiorRoomHalfD else DymerkaWorldData.WORLD_HALF - 10f
        h.x = h.x.coerceIn(-lim, lim)
        h.z = h.z.coerceIn(-limZ, limZ)
    }

    private fun performActionAttack() {
        val weapon = activeWeapon
        if (weapon == WeaponType.FIST) {
            if (activeHero.punchTimer <= 0.08f) {
                performPunch()
            }
            return
        }
        if (fireCooldown > 0f) return
        if (weapon == WeaponType.SNOWBALL) {
            fireCooldown = weapon.fireRate
            activeHero.punchTimer = 0.22f
            sound.playSnowballThrow()

            val aimYawDeg = if (cameraMode == CameraMode.FIRST_PERSON) lookYaw else activeHero.yaw
            val yawRad = Math.toRadians(aimYawDeg.toDouble()).toFloat()
            val pitchRad = Math.toRadians(lookPitch.toDouble()).toFloat()
            val cosP = cos(pitchRad)
            val dx = sin(yawRad) * cosP
            val dy = sin(pitchRad)
            val dz = cos(yawRad) * cosP

            val h = activeHero
            val startX = h.x + sin(yawRad) * 0.72f
            val startY = if (cameraMode == CameraMode.FIRST_PERSON) camY - 0.10f else h.y + 1.48f
            val startZ = h.z + cos(yawRad) * 0.72f
            val throwSpeed = 28f
            bullets.add(
                BulletTracer(
                    x = startX,
                    y = startY,
                    z = startZ,
                    vx = dx * throwSpeed,
                    vy = dy * throwSpeed + 3.2f,
                    vz = dz * throwSpeed,
                    life = 2.4f,
                    maxLife = 2.4f,
                    fromPlayer = true,
                    damage = 0,
                    isSnowball = true,
                ),
            )
            if (bullets.size > 40) bullets.removeAt(0)
            return
        }
        val inShootingRange = currentInterior?.kind == BuildingKind.WEAPON_SHOP
        if (!inShootingRange && ammo <= 0) {
            activeWeapon = WeaponType.FIST
            showBanner("Набої закінчились! Перемкнуто на кулаки", 0xFFFF4757L, 2.0f)
            return
        }
        if (!inShootingRange) {
            ammo = (ammo - 1).coerceAtLeast(0)
        }
        fireCooldown = weapon.fireRate
        muzzleFlashTimer = 0.09f
        activeHero.punchTimer = 0.16f
        sound.playGunshot()

        val aimYawDeg = if (cameraMode == CameraMode.FIRST_PERSON) lookYaw else activeHero.yaw
        val yawRad = Math.toRadians(aimYawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(lookPitch.toDouble()).toFloat()
        val cosP = cos(pitchRad)
        val dx = sin(yawRad) * cosP
        val dy = sin(pitchRad)
        val dz = cos(yawRad) * cosP

        val h = activeHero
        val startX = h.x + sin(yawRad) * 0.75f
        val startY = if (cameraMode == CameraMode.FIRST_PERSON) camY - 0.12f else h.y + 1.38f
        val startZ = h.z + cos(yawRad) * 0.75f
        val bulletSpeed = 76f
        val maxLife = weapon.range / bulletSpeed

        repeat(weapon.pellets.coerceAtLeast(1)) {
            val sx = (Math.random().toFloat() - 0.5f) * weapon.spread
            val sy = (Math.random().toFloat() - 0.5f) * weapon.spread * 0.6f
            val sz = (Math.random().toFloat() - 0.5f) * weapon.spread
            bullets.add(
                BulletTracer(
                    x = startX,
                    y = startY,
                    z = startZ,
                    vx = (dx + sx) * bulletSpeed,
                    vy = (dy + sy) * bulletSpeed,
                    vz = (dz + sz) * bulletSpeed,
                    life = maxLife,
                    maxLife = maxLife,
                    fromPlayer = true,
                    damage = weapon.damage,
                ),
            )
        }
        if (bullets.size > 40) bullets.removeAt(0)

        if (currentInterior == null && canPoliceSeePlayer() && wantedStars == 0 && bumpCooldown <= 0f) {
            raiseWantedStar("Стрілянина на вулиці!")
            bumpCooldown = 3.5f
        }
    }

    private fun performPunch() {
        val h = activeHero
        h.punchTimer = 0.28f
        h.punchHand = 1 - h.punchHand
        sound.playPunch()

        val yawRad = Math.toRadians(h.yaw.toDouble()).toFloat()
        val fx = sin(yawRad)
        val fz = cos(yawRad)

        if (currentInterior != null) {
            spawnBurst(h.x + fx * 1.1f, h.y + 1.4f, h.z + fz * 1.1f, Color.rgb(220, 228, 240), 2)
            return
        }

        var target: NpcPedestrian? = null
        var bestNpcDist = Float.MAX_VALUE
        for (npc in npcs) {
            if (npc.knockdownTimer > 0f) continue
            val dx = npc.x - h.x
            val dz = npc.z - h.z
            if (abs(dx) > 3.9f || abs(dz) > 3.9f) continue
            val dist = hypot(dx, dz)
            if (dist > 3.9f) continue
            val valid = if (dist < 1.9f) true else ((dx / dist) * fx + (dz / dist) * fz) > 0.25f
            if (valid && dist < bestNpcDist) {
                bestNpcDist = dist
                target = npc
            }
        }

        if (target != null) {
            val dx = target.x - h.x
            val dz = target.z - h.z
            val d = hypot(dx, dz).coerceAtLeast(0.1f)
            val pushX = (dx / d) * 1.45f
            val pushZ = (dz / d) * 1.45f
            if (!collidesWorld(target.x + pushX, target.z, 0.45f)) target.x += pushX
            if (!collidesWorld(target.x, target.z + pushZ, 0.45f)) target.z += pushZ

            target.hitFlash = 0.18f
            target.hp -= 1
            target.hopY = 0.45f
            lastPunchHitTimer = 0.5f
            spawnBurst(target.x, 1.35f, target.z, Color.rgb(255, 214, 72), 8)

            if (target.hp <= 0) {
                target.knockdownTimer = if (target.isBanditTaxiDriver) 18.0f else 6.0f
                target.knockedYaw = h.yaw
                target.panicTimer = 0f
                target.hostileTimer = 0f
                target.isFleeingBoss = false
                if (target.isBanditTaxiDriver) {
                    handleBanditDefeated(target)
                } else if (!target.droppedCash) {
                    target.droppedCash = true
                    spawnNpcDrop(target)
                    sound.playCoin()
                    showBanner("НОКАУТ! Збирай гроші та лут!", 0xFFFFB800L, 1.8f)
                } else {
                    showBanner("ЗБИВ ПЕРЕХОЖОГО!", 0xFFFF4757L, 1.5f)
                }
                if (canPoliceSeePlayer()) {
                    if (wantedStars < 2 || bumpCooldown <= 0f) {
                        raiseWantedStar("Поліція бачила бійку!")
                        bumpCooldown = 3.2f
                    }
                } else {
                    showBanner("Ніхто з поліції не побачив!", 0xFF22E58BL, 1.8f)
                }
            } else {
                target.panicTimer = 4.0f
                spawnBurst(target.x, 1.5f, target.z, Color.WHITE, 5)
                if (canPoliceSeePlayer()) {
                    if (wantedStars == 0 && bumpCooldown <= 0f) {
                        raiseWantedStar("Поліція побачила напад!")
                        bumpCooldown = 3.5f
                    }
                } else if (wantedStars == 0) {
                    showBanner("Тихо — поліції немає в полі зору!", 0xFF22E58BL, 1.5f)
                }
            }
            return
        }

        // Also allow punching Police Officers!
        var offTarget: PoliceOfficer? = null
        var bestOffDist = Float.MAX_VALUE
        for (off in officers) {
            if (off.knockdownTimer > 0f) continue
            val dx = off.x - h.x
            val dz = off.z - h.z
            if (abs(dx) > 3.9f || abs(dz) > 3.9f) continue
            val dist = hypot(dx, dz)
            if (dist > 3.9f) continue
            val valid = if (dist < 1.9f) true else ((dx / dist) * fx + (dz / dist) * fz) > 0.2f
            if (valid && dist < bestOffDist) {
                bestOffDist = dist
                offTarget = off
            }
        }

        if (offTarget != null) {
            val dx = offTarget.x - h.x
            val dz = offTarget.z - h.z
            val d = hypot(dx, dz).coerceAtLeast(0.1f)
            val pushX = (dx / d) * 1.35f
            val pushZ = (dz / d) * 1.35f
            if (!collidesWorld(offTarget.x + pushX, offTarget.z, 0.45f)) offTarget.x += pushX
            if (!collidesWorld(offTarget.x, offTarget.z + pushZ, 0.45f)) offTarget.z += pushZ
            offTarget.hitFlash = 0.18f
            offTarget.hp -= 1
            lastPunchHitTimer = 0.5f
            spawnBurst(offTarget.x, 1.4f, offTarget.z, Color.rgb(120, 198, 255), 9)
            if (offTarget.hp <= 0) {
                offTarget.knockdownTimer = 5.5f
                offTarget.knockedYaw = h.yaw
                arrestProgress = 0f
                cash += 120
                score += 120
                sound.playCoin()
                showBanner("ЗНЕШКОДИВ ОФІЦЕРА! +120 ₴", 0xFFFF4757L, 2.0f)
                raiseWantedStar("Напад на поліцейського!")
            } else if (wantedStars < 2 || bumpCooldown <= 0f) {
                raiseWantedStar("Удар по офіцеру!")
                bumpCooldown = 2.8f
            }
        } else {
            // Check nearby vehicles so the player can punch ANY car (and provoke the Bandit Taxi driver!)
            var vehTarget: VehicleState? = null
            var bestVehDist = Float.MAX_VALUE
            for (veh in vehicles) {
                if (veh.id == h.inVehicleId || veh.y > 2.2f) continue
                val reach = maxOf(veh.type.halfWidth, veh.type.halfLength) + 2.15f
                val dx = veh.x - h.x
                val dz = veh.z - h.z
                if (abs(dx) > reach || abs(dz) > reach) continue
                val dist = hypot(dx, dz)
                if (dist <= reach && dist < bestVehDist) {
                    val frontDot = if (dist < 2.2f) 1f else ((dx / dist) * fx + (dz / dist) * fz)
                    if (frontDot > 0.12f) {
                        bestVehDist = dist
                        vehTarget = veh
                    }
                }
            }
            if (vehTarget != null) {
                lastPunchHitTimer = 0.5f
                hitVehicleWithPunch(vehTarget, fromWeapon = false)
            } else {
                // Subtle air whiff spark
                spawnBurst(h.x + fx * 1.1f, h.y + 1.4f, h.z + fz * 1.1f, Color.rgb(220, 228, 240), 2)
            }
        }
    }

    private fun isNearTrain(): Boolean {
        val h = activeHero
        if (h.inVehicleId != null || h.attachedToTrain) return false
        val withinX = h.x >= trainX - DymerkaWorldData.TRAIN_LENGTH_BACK - 3f &&
            h.x <= trainX + DymerkaWorldData.TRAIN_LENGTH_FRONT + 3f
        val withinZ = abs(h.z - DymerkaWorldData.RAIL_Z) < 6.4f
        return withinX && withinZ
    }

    fun toggleTrainGrab() = synchronized(lock) {
        val h = activeHero
        if (h.attachedToTrain) {
            // Jump safely off train side
            h.attachedToTrain = false
            h.onTrainRoof = false
            h.z = DymerkaWorldData.RAIL_Z + (if (h.trainSideZ < 0f) -4.2f else 4.2f)
            h.y = 1.6f
            h.vy = 5.4f
            h.grounded = false
            if (trainBonusCash > 0) {
                showBanner("Зіскочив! Бонус зачепу: +$trainBonusCash ₴", 0xFF22E58BL, 2.2f)
            } else {
                showBanner("Зіскочив з електрички!", 0xFF29A8FFL, 1.6f)
            }
            trainBonusCash = 0
            trainSurfTotalTime = 0f
            trainAlertTriggered = false
            sound.playJump()
            return@synchronized
        }
        if (isNearTrain()) {
            h.attachedToTrain = true
            h.onTrainRoof = false
            h.grounded = true
            h.vy = 0f
            h.trainOffsetX = (h.x - trainX).coerceIn(-52f, 5.2f)
            h.trainSideZ = if (h.z < DymerkaWorldData.RAIL_Z) -1.95f else 1.95f
            h.yaw = 90f
            lookYaw = 90f
            trainBonusCash = 0
            trainBonusTimer = 0f
            trainSurfTotalTime = 0f
            trainAlertTriggered = false
            sound.playTrainGrab()
            spawnBurst(h.x, 1.4f, h.z, Color.rgb(42, 198, 255), 8)
            showBanner("ЗАЧЕП! Вгору — на дах, Вліво/Вправо — по вагонах", 0xFF22E58BL, 2.8f)
        }
    }

    private fun updateTrainSurfing(dt: Float) {
        val h = activeHero
        // Move along train cars with joystick horizontal axis
        if (abs(input.moveX) > 0.15f) {
            h.trainOffsetX = (h.trainOffsetX + input.moveX * 8.5f * dt).coerceIn(-52.5f, 5.5f)
        }
        // Hop up onto the roof or back down to the side rail
        if (input.moveY > 0.65f && !h.onTrainRoof) {
            h.onTrainRoof = true
            sound.playJump()
            showBanner("На даху електрички!", 0xFFFFB800L, 1.6f)
        } else if (input.moveY < -0.65f && h.onTrainRoof) {
            h.onTrainRoof = false
            sound.playTrainGrab()
        }

        if (input.jumpPressed) {
            toggleTrainGrab()
            return
        }

        h.x = trainX + h.trainOffsetX
        h.z = DymerkaWorldData.RAIL_Z + (if (h.onTrainRoof) 0f else h.trainSideZ)
        h.y = if (h.onTrainRoof) 3.72f else 1.05f
        h.yaw = 90f
        h.speed = 15.5f
        h.walkPhase += dt * 4f

        // Award continuous adrenaline bonus cash for train surfing!
        trainBonusTimer += dt
        trainSurfTotalTime += dt
        if (trainBonusTimer >= 1.2f) {
            trainBonusTimer = 0f
            cash += 20
            score += 25
            trainBonusCash += 20
            sound.playCoin()
            spawnBurst(h.x, h.y + 0.5f, h.z, Color.rgb(255, 204, 42), 4)
        }
        if (trainSurfTotalTime > 4.5f && !trainAlertTriggered && wantedStars == 0) {
            trainAlertTriggered = true
            raiseWantedStar("Зачеп на електричці!")
        }
    }

    private fun nearestStoppedStationName(): String? {
        if (abs(trainSpeed) > 3.5f) return null
        val plat = DymerkaWorldData.trainPlatforms.firstOrNull {
            trainX >= it.x - it.halfW && trainX <= it.x + it.halfW + 46f
        }
        return plat?.label
    }

    fun isNearTrainDoors(): Boolean {
        val h = activeHero
        if (currentInterior != null || h.inVehicleId != null || h.attachedToTrain || trainCarMode != TrainCarMode.NONE) {
            return false
        }
        val withinX = h.x >= trainX - DymerkaWorldData.TRAIN_LENGTH_BACK - 2.5f &&
            h.x <= trainX + DymerkaWorldData.TRAIN_LENGTH_FRONT + 2.5f
        val withinZ = abs(h.z - DymerkaWorldData.RAIL_Z) < 8.5f
        return withinX && withinZ
    }

    fun boardTrain() = synchronized(lock) {
        if (!isNearTrainDoors()) return@synchronized
        val h = activeHero
        h.attachedToTrain = false
        h.onTrainRoof = false
        h.grounded = true
        h.vy = 0f
        // If near locomotive front (within 10m of trainX), enter Driver's Cab directly; else Passenger car
        trainCarMode = if (h.x > trainX - 9.5f) TrainCarMode.DRIVER_CAB else TrainCarMode.PASSENGER
        lookYaw = if (trainCarMode == TrainCarMode.DRIVER_CAB) 90f else 0f
        lookPitch = 0f
        thirdPersonYawOffset = 0f
        resetInput()
        sound.playDoorOpen()
        showBanner(
            if (trainCarMode == TrainCarMode.DRIVER_CAB) "У кабіні машиніста! Керуй потягом!" else "У вагоні! Обери місто чи кабіну",
            0xFF22E58BL,
            2.4f,
        )
    }

    fun exitTrainToPlatform() = synchronized(lock) {
        if (trainCarMode == TrainCarMode.NONE) return@synchronized
        val h = activeHero
        val exitX = if (trainCarMode == TrainCarMode.DRIVER_CAB) trainX + 3.2f else trainX - 15.5f
        val exitZ = DymerkaWorldData.RAIL_Z - 4.4f
        trainCarMode = TrainCarMode.NONE
        showTrainDestinations = false
        h.x = exitX
        h.z = exitZ
        h.y = DymerkaWorldData.platformHeightAt(exitX, exitZ)
        h.vy = 0f
        h.grounded = true
        h.yaw = 180f
        lookYaw = 180f
        lookPitch = 2f
        thirdPersonYawOffset = 0f
        snapCompanionCatsToOwners()
        resetInput()
        sound.playDoorOpen()
        showBanner("Вийшов з потяга!", 0xFF29A8FFL, 1.8f)
    }

    fun switchTrainCompartment() = synchronized(lock) {
        if (trainCarMode == TrainCarMode.NONE) return@synchronized
        trainCarMode = if (trainCarMode == TrainCarMode.PASSENGER) {
            lookYaw = 90f
            TrainCarMode.DRIVER_CAB
        } else {
            lookYaw = 0f
            TrainCarMode.PASSENGER
        }
        thirdPersonYawOffset = 0f
        lookPitch = 0f
        sound.playDoorOpen()
        showBanner(
            if (trainCarMode == TrainCarMode.DRIVER_CAB) "Кабіна машиніста" else "Пасажирський вагон",
            0xFFFFB800L,
            1.8f,
        )
    }

    fun openTrainDestinations() = synchronized(lock) {
        if (trainCarMode == TrainCarMode.NONE) return@synchronized
        showTrainDestinations = true
        resetInput()
    }

    fun closeTrainDestinations() = synchronized(lock) {
        showTrainDestinations = false
    }

    fun travelToCity(dest: TrainDestination) = synchronized(lock) {
        showTrainDestinations = false
        if (trainCarMode == TrainCarMode.NONE) return@synchronized
        if (dest.fare > 0 && cash < dest.fare) {
            showBanner("Потрібно ${dest.fare} ₴ на квиток!", 0xFFFF4757L, 2.0f)
            return@synchronized
        }
        cash -= dest.fare
        trainTransitTarget = dest
        trainTransitTimer = 1.6f
        trainTravelBanner = "Їдемо потягом до: ${dest.titleUk}..."
        sound.playTrainHorn()
        sound.playTrainDoorChime()
        if (sound.enabled) {
            voice.speak("Обережно, двері зачиняються. Поїзд вирушає до станції ${dest.titleUk}.", VoiceRole.DISPATCH)
        }
        showBanner("Потяг вирушає до: ${dest.titleUk}!", 0xFF22E58BL, 2.4f)
    }

    private fun updateTrainSystem(dt: Float) {
        val playerNearTrain = trainCarMode != TrainCarMode.NONE ||
            activeHero.attachedToTrain ||
            (currentInterior == null && hypot(activeHero.x - trainX, activeHero.z - DymerkaWorldData.RAIL_Z) < 165f)

        // Intercity Express transit jump to destination platform!
        val transitTarget = trainTransitTarget
        if (trainTransitTimer > 0f && transitTarget != null) {
            trainTransitTimer -= dt
            trainDoorOpen = (trainDoorOpen - dt * 3f).coerceAtLeast(0f)
            trainSpeed = (trainSpeed + dt * 28f).coerceAtMost(52f)
            trainX += trainSpeed * dt * (if (transitTarget.stationX >= trainX) 1f else -1f)
            trainClackDist += abs(trainSpeed) * dt
            if (phase == GamePhase.PLAYING && trainClackDist >= 12.5f) {
                trainClackDist = 0f
                sound.playTrainClack(1f)
            }
            if (trainTransitTimer <= 0f) {
                activeTrainStationX = transitTarget.stationX
                trainX = transitTarget.stationX + 18f
                trainSpeed = 0f
                trainStopTimer = 6.5f
                trainStopCooldown = 14f
                trainDoorOpen = 1f
                trainWasStopped = true
                trainTransitTarget = null
                trainTravelBanner = null
                refreshTrainPassengers()
                sound.playTrainBrakeHiss()
                sound.playTrainDoorChime()
                if (sound.enabled) {
                    voice.speak("Станція ${transitTarget.titleUk}. Усі пасажири, прибули.", VoiceRole.DISPATCH)
                }
                showBanner("Прибули: ${transitTarget.titleUk}! Пасажирів: $trainPassengerCount", 0xFF22E58BL, 3.0f)
            }
            val h = activeHero
            h.x = if (trainCarMode == TrainCarMode.DRIVER_CAB) trainX + 3.5f else trainX - 15.5f
            h.z = DymerkaWorldData.RAIL_Z
            h.y = 1.5f
            snapCompanionCatsToOwners()
            return
        }

        if (trainStopCooldown > 0f) trainStopCooldown = (trainStopCooldown - dt).coerceAtLeast(0f)

        // Manual player driving from the Driver's Cab with authentic UZ acceleration curve!
        if (trainCarMode == TrainCarMode.DRIVER_CAB && phase == GamePhase.PLAYING && endState == EndState.NONE) {
            val prevSpeed = abs(trainSpeed)
            // Realistic Ukrainian electric train inertia: strong low-end torque, steady climb to 38 m/s
            val accelRate = if (prevSpeed < 10f) 9.5f else 6.2f
            val accel = (input.throttle - input.brake) * accelRate
            if (abs(input.throttle) > 0.05f || abs(input.brake) > 0.05f) {
                trainSpeed = (trainSpeed + accel * dt).coerceIn(-18f, 38f)
            } else {
                trainSpeed *= (1f - dt * 0.42f).coerceAtLeast(0f)
                if (abs(trainSpeed) < 0.2f) trainSpeed = 0f
            }
            val curSpeed = abs(trainSpeed)
            val speedRatio = (curSpeed / 38f).coerceIn(0f, 1f)
            if (prevSpeed < 0.4f && curSpeed >= 0.4f) {
                sound.playTrainHorn()
            }
            if (prevSpeed > 2.2f && curSpeed <= 0.35f) {
                sound.playTrainBrakeHiss()
            }
            trainAccelSfxTimer -= dt
            if (input.throttle > 0.2f && curSpeed > 0.6f && trainAccelSfxTimer <= 0f) {
                sound.playTrainAccelHum(speedRatio)
                trainAccelSfxTimer = 0.46f
            }
            trainClackDist += curSpeed * dt
            if (curSpeed > 2.5f && trainClackDist >= 11.5f) {
                trainClackDist = 0f
                sound.playTrainClack(speedRatio)
            }
            trainX = (trainX + trainSpeed * dt).coerceIn(-DymerkaWorldData.WORLD_HALF + 80f, DymerkaWorldData.WORLD_HALF - 80f)
            val nearAnyPlatform = DymerkaWorldData.trainPlatforms.any {
                trainX >= it.x - it.halfW && trainX <= it.x + it.halfW + 46f
            }
            val wantDoorsOpen = nearAnyPlatform && curSpeed < 2.2f
            val prevDoor = trainDoorOpen
            trainDoorOpen = if (wantDoorsOpen) {
                (trainDoorOpen + dt * 2.2f).coerceAtMost(1f)
            } else {
                (trainDoorOpen - dt * 2.8f).coerceAtLeast(0f)
            }
            if (prevDoor < 0.1f && trainDoorOpen >= 0.1f) {
                refreshTrainPassengers()
                sound.playTrainDoorChime()
            }
            val nearPlat = DymerkaWorldData.trainPlatforms.minByOrNull { abs(trainX - (it.x + 18f)) }
            if (nearPlat != null && abs(trainX - (nearPlat.x + 18f)) < 120f) {
                activeTrainStationX = nearPlat.x
            }
            return
        }

        // Scheduled station stop with doors sliding open & chime
        if (trainStopTimer > 0f) {
            trainStopTimer -= dt
            trainSpeed = 0f
            trainDoorOpen = (trainDoorOpen + dt * 2.4f).coerceAtMost(1f)
            if (trainStopTimer <= 0f) {
                trainStopCooldown = 14f
                trainWasStopped = true
                if (phase == GamePhase.PLAYING && playerNearTrain) {
                    sound.playTrainDoorChime()
                    sound.playTrainHorn()
                    val curPlat = DymerkaWorldData.trainPlatforms.minByOrNull { abs(it.x - activeTrainStationX) }
                    if (sound.enabled && curPlat != null && (trainCarMode != TrainCarMode.NONE || activeHero.attachedToTrain)) {
                        voice.speak("Обережно, двері зачиняються. Відправляємось зі станції ${curPlat.label}.", VoiceRole.DISPATCH)
                    }
                }
            }
            return
        }

        // Full-map 20×20 km intercity loop (-9880..+9880) stopping smoothly at every station platform
        val nextPlat = DymerkaWorldData.trainPlatforms.firstOrNull { (it.x + 18f) >= trainX - 2f }
        if (nextPlat != null) {
            activeTrainStationX = nextPlat.x
        }
        val stopPoint = nextPlat?.let { it.x + 18f } ?: Float.MAX_VALUE
        val distToStop = if (nextPlat != null) stopPoint - trainX else Float.MAX_VALUE

        if (nextPlat != null && trainStopCooldown <= 0f && distToStop in -2f..15f) {
            trainStopTimer = 5.5f
            trainSpeed = 0f
            activeTrainStationX = nextPlat.x
            refreshTrainPassengers()
            if (phase == GamePhase.PLAYING && playerNearTrain) {
                sound.playTrainBrakeHiss()
                sound.playTrainDoorChime()
                if (sound.enabled) {
                    voice.speak("Прибуває електропоїзд. ${nextPlat.label}.", VoiceRole.DISPATCH)
                }
            }
            if (trainCarMode != TrainCarMode.NONE || activeHero.attachedToTrain) {
                showBanner("Станція ${nextPlat.label}", 0xFF22E58BL, 2.5f)
            }
            return
        }

        trainDoorOpen = (trainDoorOpen - dt * 2.8f).coerceAtLeast(0f)
        val targetSpeed = when {
            nextPlat != null && trainStopCooldown <= 0f && distToStop in -2f..65f -> 8.5f
            nextPlat != null && trainStopCooldown <= 0f && distToStop in 65f..190f -> 20.0f
            else -> 46.0f
        }
        val prevSpd = trainSpeed
        // Smooth realistic acceleration from standstill & express intercity cruise
        val rate = if (targetSpeed > trainSpeed) 0.9f else 1.85f
        trainSpeed += (targetSpeed - trainSpeed) * (dt * rate).coerceAtMost(1f)
        if (trainWasStopped && trainSpeed > 0.8f) {
            trainWasStopped = false
            trainAccelSfxTimer = 0.05f
        }
        val prevTrainX = trainX
        trainX += dt * trainSpeed
        if (phase == GamePhase.PLAYING && playerNearTrain) {
            val sr = (abs(trainSpeed) / 42f).coerceIn(0.08f, 1f)
            trainAccelSfxTimer -= dt
            if (trainSpeed > prevSpd + 0.01f && trainSpeed < 22f && trainAccelSfxTimer <= 0f) {
                sound.playTrainAccelHum(sr)
                trainAccelSfxTimer = 0.55f
            }
            trainClackDist += abs(trainSpeed) * dt
            if (abs(trainSpeed) > 3.0f && trainClackDist >= 12.0f) {
                trainClackDist = 0f
                sound.playTrainClack(sr)
            }
            if (nextPlat != null && prevTrainX < stopPoint - 85f && trainX >= stopPoint - 85f) {
                sound.playTrainHorn()
            }
        }
        if (trainX > DymerkaWorldData.TRAIN_LOOP_MAX_X) {
            trainX = DymerkaWorldData.TRAIN_LOOP_MIN_X
            activeTrainStationX = DymerkaWorldData.trainPlatforms.first().x
            if (activeHero.attachedToTrain) {
                activeHero.x = trainX + activeHero.trainOffsetX
                snapCompanionCatsToOwners()
            }
        }
    }

    private fun updateInsideTrain(dt: Float) {
        val h = activeHero
        h.x = if (trainCarMode == TrainCarMode.DRIVER_CAB) trainX + 3.5f else trainX - 15.5f
        h.z = DymerkaWorldData.RAIL_Z
        h.y = 1.65f
        h.yaw = if (trainCarMode == TrainCarMode.DRIVER_CAB) 90f else lookYaw
        h.speed = abs(trainSpeed)
        if (input.jumpPressed) {
            input.jumpPressed = false
            exitTrainToPlatform()
        }
    }

    private fun updateCarjackSequence(dt: Float) {
        val seq = carjackState ?: return
        val veh = vehicles.find { it.id == seq.vehicleId } ?: run {
            carjackState = null
            return
        }
        val h = activeHero
        seq.timer += dt
        val rad = Math.toRadians(veh.yaw.toDouble()).toFloat()
        val sinY = sin(rad)
        val cosY = cos(rad)
        val doorLx = veh.type.halfWidth + 0.72f
        val doorLz = 0.15f
        val standX = veh.x + doorLx * cosY + doorLz * sinY
        val standZ = veh.z - doorLx * sinY + doorLz * cosY

        // Phase 1 (0..0.45s): Step up to left door & swing door open
        if (seq.timer < 0.45f) {
            val t = (seq.timer / 0.45f).coerceIn(0f, 1f)
            h.x += (standX - h.x) * (dt * 12f).coerceAtMost(1f)
            h.z += (standZ - h.z) * (dt * 12f).coerceAtMost(1f)
            h.y = DymerkaWorldData.platformHeightAt(h.x, h.z)
            h.yaw = veh.yaw - 90f
            veh.driverDoorAngle = t * 68f
        } else if (seq.timer < 0.95f) {
            // Phase 2 (0.45..0.95s): Punch driver & pull them out onto street!
            veh.driverDoorAngle = 68f
            h.x = standX
            h.z = standZ
            h.yaw = veh.yaw - 90f
            if (!seq.doorOpened) {
                seq.doorOpened = true
                h.punchTimer = 0.28f
                h.punchHand = 1
                sound.playPunch()
            }
            if (!seq.npcEjected && seq.timer >= 0.62f) {
                seq.npcEjected = true
                val ejectLx = veh.type.halfWidth + 1.65f
                val ex = veh.x + ejectLx * cosY - 0.1f * sinY
                val ez = veh.z - ejectLx * sinY - 0.1f * cosY
                val isBanditCar = veh.isBanditTaxi
                val isFinalBandit = isBanditCar && (activeMission?.type == MissionType.FINAL_BANDIT_TAXI || veh.id == banditBossVehicleId)
                if (isBanditCar) veh.driverExited = true
                val driverShirt = if (isBanditCar) Color.rgb(34, 36, 44) else if (veh.type == VehicleType.MINIBUS) Color.rgb(52, 112, 178) else Color.rgb(186, 86, 62)
                val bossHp = if (isFinalBandit) 18 else if (isBanditCar) 8 else 3
                val spawnedDriver = NpcPedestrian(
                    id = nextDynamicNpcId++,
                    x = ex, z = ez,
                    yaw = veh.yaw - 90f,
                    speed = if (isBanditCar) 4.2f else 3.2f,
                    walkPhase = 0f,
                    shirtColor = driverShirt,
                    pantsColor = Color.rgb(42, 48, 62),
                    hairColor = if (isBanditCar) Color.rgb(178, 138, 86) else Color.rgb(56, 38, 28),
                    skinColor = Color.rgb(232, 194, 166),
                    homeX = ex, homeZ = ez,
                    patrolDist = 18f,
                    axisX = true,
                    hp = bossHp,
                    maxHp = bossHp,
                    knockdownTimer = 1.05f,
                    knockedYaw = veh.yaw - 90f,
                    hopY = 0.35f,
                    panicTimer = if (seq.angryDriver || isBanditCar) 0f else 6f,
                    hostileTimer = if (isBanditCar) 999f else if (seq.angryDriver) 26f else 0f,
                    isAngryOwner = seq.angryDriver || isBanditCar,
                    isFemale = false,
                    isBanditTaxiDriver = isBanditCar,
                    hasGolfClub = isBanditCar,
                    bossFromMission = isFinalBandit,
                    punchCooldown = 1.05f,
                )
                npcs.add(spawnedDriver)
                if (isBanditCar) {
                    activeBanditBossId = spawnedDriver.id
                    if (isFinalBandit && activeMission?.currentIndex == 0) {
                        activeMission?.currentIndex = 1
                    }
                    sound.playGolfSwing()
                }
                spawnBurst(ex, 1.3f, ez, Color.rgb(255, 214, 72), 7)
                if (isBanditCar) {
                    showBanner("БАНДИТ-ТАКСИСТ дістав ключку для гольфа!", 0xFFFF4757L, 2.5f)
                } else if (seq.angryDriver) {
                    showBanner("Водій захищає своє авто!", 0xFFFF4757L, 2.2f)
                } else {
                    showBanner("Викинув водія з машини!", 0xFFFFB800L, 1.6f)
                }
            }
        } else if (seq.timer < 1.48f) {
            // Phase 3 (0.95..1.48s): Slide into driver seat & shut door!
            if (!seq.boarded) {
                seq.boarded = true
                h.inVehicleId = veh.id
                h.x = veh.x
                h.y = veh.y
                h.z = veh.z
                h.yaw = veh.yaw
                lookYaw = veh.yaw
                wheelieComboCash = 0
                wheelieBonusTimer = 0f
                driftComboCash = 0
                driftComboTimer = 0f
                driftIdleTimer = 0f
                driftComboMultiplier = 1
                sound.playEnterCar()
            }
            val closeT = ((seq.timer - 0.95f) / 0.45f).coerceIn(0f, 1f)
            veh.driverDoorAngle = (1f - closeT) * 68f
        } else {
            veh.driverDoorAngle = 0f
            carjackState = null
            if (canPoliceSeePlayer() && wantedStars == 0 && bumpCooldown <= 0f) {
                raiseWantedStar("Викрадення авто на очах у поліції!")
                bumpCooldown = 3.5f
            }
        }
    }

    fun spawnNpcDrop(npc: NpcPedestrian, forcedWeapon: WeaponType? = null) {
        val ang = Math.random().toFloat() * 6.283f
        val cx = npc.x + cos(ang) * 0.45f
        val cz = npc.z + sin(ang) * 0.45f
        val cashRoll = Math.random()
        if (cashRoll < 0.92 || forcedWeapon == null) {
            val amount = 65 + (Math.random() * 91).toInt()
            droppedLoot.add(
                DroppedLoot(
                    id = nextLootId++,
                    x = cx, y = DymerkaWorldData.platformHeightAt(cx, cz) + 0.55f, z = cz,
                    cashAmount = amount,
                    weapon = null,
                    ammoAmount = 0,
                ),
            )
        }
        // Uncommon-moderate weapon drop (~22% chance: "рідко дуже. Ну так собі, ну редко і не редко")
        val weaponRoll = Math.random()
        val droppedGun: WeaponType? = forcedWeapon ?: if (weaponRoll < 0.22) {
            val wTypeRoll = Math.random()
            when {
                wTypeRoll < 0.55 -> WeaponType.PISTOL
                wTypeRoll < 0.83 -> WeaponType.SHOTGUN
                else -> WeaponType.RIFLE
            }
        } else null

        if (droppedGun != null) {
            val wx = npc.x - cos(ang) * 0.55f
            val wz = npc.z - sin(ang) * 0.55f
            val rounds = when (droppedGun) {
                WeaponType.PISTOL -> 16
                WeaponType.SHOTGUN -> 8
                WeaponType.RIFLE -> 24
                WeaponType.FIST, WeaponType.SNOWBALL -> 0
            }
            droppedLoot.add(
                DroppedLoot(
                    id = nextLootId++,
                    x = wx, y = DymerkaWorldData.platformHeightAt(wx, wz) + 0.65f, z = wz,
                    cashAmount = 0,
                    weapon = droppedGun,
                    ammoAmount = rounds,
                ),
            )
        }
        while (droppedLoot.size > 48) {
            droppedLoot.removeAt(0)
        }
    }

    private fun updateDroppedLoot(dt: Float) {
        val pos = playerPosition()
        val pickRadius = if (activeVehicle() != null) 3.8f else 2.7f
        val it = droppedLoot.iterator()
        while (it.hasNext()) {
            val item = it.next()
            item.life -= dt
            if (item.life <= 0f) {
                it.remove()
                continue
            }
            if (hypot(item.x - pos.first, item.z - pos.second) <= pickRadius) {
                if (item.cashAmount > 0) {
                    cash += item.cashAmount
                    score += item.cashAmount
                    sound.playCoin()
                    spawnBurst(item.x, item.y, item.z, Color.rgb(68, 229, 139), 8)
                    showBanner("Підібрано гроші: +${item.cashAmount} ₴", 0xFF22E58BL, 1.6f)
                }
                item.weapon?.let { w ->
                    ownedWeapons.add(w)
                    if (activeWeapon == WeaponType.FIST) activeWeapon = w
                    ammo += item.ammoAmount
                    score += 50
                    sound.playPickup()
                    spawnBurst(item.x, item.y, item.z, Color.rgb(255, 204, 24), 10)
                    showBanner("ЗБРОЯ: ${w.titleUk} (+${item.ammoAmount} патр.)", 0xFFFFB800L, 2.2f)
                }
                it.remove()
            }
        }
    }

    private data class TownHangoutSpot(val x: Float, val z: Float, val label: String)

    private val heroHangoutSpots = listOf(
        TownHangoutSpot(24f, 12f, "Біля Кафе"),
        TownHangoutSpot(26f, 72.5f, "Біля Шаурми Аслбека"),
        TownHangoutSpot(-24f, -60f, "Біля Sensei"),
        TownHangoutSpot(DymerkaWorldData.RINK_X - 12f, DymerkaWorldData.RINK_Z + 12f, "Біля Ковзанки та Ялинки"),
        TownHangoutSpot(36f, -12f, "Біля Ліцею"),
        TownHangoutSpot(DymerkaWorldData.HOME_SPAWN_X, DymerkaWorldData.HOME_SPAWN_Z, "Біля дому"),
        TownHangoutSpot(48f, 11f, "Біля Аврори"),
        TownHangoutSpot(-24f, 70f, "На станції"),
        TownHangoutSpot(-8f, 10f, "На площі"),
    )

    private fun isCurfewWindow(): Boolean {
        val totalMin = (gameMinuteOfDay.toInt() % 1440 + 1440) % 1440
        return totalMin in 60 until 300
    }

    private fun updatePhoneBattery(dt: Float) {
        if (chargeSfxCooldown > 0f) chargeSfxCooldown = (chargeSfxCooldown - dt).coerceAtLeast(0f)
        val atHome = currentInterior?.kind == BuildingKind.HOME
        if (atHome) {
            if (phoneBattery < 100f) {
                val rate = if (fastChargerOwned) 38f else 20f
                val prev = phoneBattery
                phoneBattery = (phoneBattery + rate * dt).coerceAtMost(100f)
                lowBatteryWarned = false
                deadBatteryWarned = false
                if (prev < 100f && phoneBattery >= 100f) {
                    sound.playChargeDing()
                    showBanner("Телефон повністю заряджено (100%)!", 0xFF22E58BL, 2.0f)
                }
            }
            return
        }

        // Drain while out in town (radio in headphones / open phone drains slightly faster)
        var drainPerSec = 0.22f
        if (showPhone) drainPerSec += 0.45f
        val radioOnHeadphones = radio.enabled && radio.playEverywhere && activeVehicle() == null &&
            radio.station != RadioStation.OFF && !isCurfewWindow()
        if (radioOnHeadphones) {
            drainPerSec += if (wirelessEarbudsOwned) 0.16f else 0.34f
        }
        if (batterySaverOwned) drainPerSec *= 0.52f

        phoneBattery = (phoneBattery - drainPerSec * dt).coerceAtLeast(0f)
        if (phoneBattery <= 15f && phoneBattery > 0.1f && !lowBatteryWarned) {
            lowBatteryWarned = true
            sound.playPhoneBeep(540f)
            showBanner("Низький заряд телефону (${phoneBattery.toInt()}%)! Заряди вдома або павербанком!", 0xFFFFB800L, 3.0f)
        } else if (phoneBattery <= 0.1f && !deadBatteryWarned) {
            deadBatteryWarned = true
            sound.playPhoneBeep(320f)
            syncRadioState()
            showBanner("Телефон сів (0%)! Купи павербанк у ТехноМаркеті або заряди вдома!", 0xFFFF4757L, 3.4f)
        }
    }

    private fun updateCurfew(dt: Float) {
        val curfewNow = isCurfewWindow()
        if (curfewNow) {
            if (!wasCurfewActive) {
                wasCurfewActive = true
                curfewGraceTimer = 18f
                curfewWantedCooldown = 0f
                sound.playCurfewAlarm()
                showBanner("КОМЕНДАНТСЬКА ГОДИНА (01:00–05:00 • ЧАС ПРИСКОРЕНО)! Всі герої йдуть додому!", 0xFFFFB800L, 4.8f)
                if (sound.enabled) {
                    voice.speak(
                        "Увага! Комендантська година з першої до п'ятої. Усім повертатися додому, радіо тимчасово мовчить!",
                        VoiceRole.DISPATCH,
                    )
                }
            }
            val safeAtHome = currentInterior?.kind == BuildingKind.HOME
            if (safeAtHome) {
                if (curfewWantedActive && wantedStars > 0) {
                    wantedStars = 0
                    peakWantedReached = 0
                    arrestProgress = 0f
                    isBeingArrested = false
                    vehicles.removeAll { it.isChaseSpawn && it.id != activeHero.inVehicleId }
                    officers.removeAll { it.fromVehicleId != null }
                    for (v in vehicles) v.officersDeployed = false
                }
                curfewWantedActive = false
            } else {
                if (curfewGraceTimer > 0f) {
                    curfewGraceTimer = (curfewGraceTimer - dt).coerceAtLeast(0f)
                }
                if (curfewGraceTimer <= 0f && currentInterior == null && phase == GamePhase.PLAYING && endState == EndState.NONE) {
                    curfewWantedCooldown -= dt
                    if (curfewWantedCooldown <= 0f) {
                        curfewWantedCooldown = 14f
                        curfewWantedActive = true
                        if (wantedStars < 2) {
                            raiseWantedStar("Порушення комендантської години!")
                        } else {
                            wantedCooldown = wantedMaxCooldown
                            sound.playSirenChirp()
                        }
                        spawnCurfewPatrolNearPlayer()
                    }
                }
            }
        } else if (wasCurfewActive) {
            wasCurfewActive = false
            curfewGraceTimer = 0f
            for (h in heroes) {
                h.atHome = false
            }
            if (curfewWantedActive) {
                curfewWantedActive = false
                if (wantedStars in 1..2) clearWantedStars()
            }
            showBanner("05:00 • Кінець комендантської години! Місто прокидається!", 0xFF22E58BL, 3.2f)
        }
    }

    private fun updateAirAlerts(dt: Float) {
        airAlertTimer -= dt
        if (airAlertTimer > 0f) return
        val totalMin = (gameMinuteOfDay.toInt() % 1440 + 1440) % 1440
        val hh = (totalMin / 60).toString().padStart(2, '0')
        val mm = (totalMin % 60).toString().padStart(2, '0')
        airAlertSinceLabel = "$hh:$mm"

        if (airAlertLevel == AirAlertLevel.NONE) {
            val isRed = Math.random() < 0.40
            airAlertLevel = if (isRed) AirAlertLevel.RED_MISSILE else AirAlertLevel.YELLOW_SHAHED
            airAlertTimer = 32f + Math.random().toFloat() * 14f
            airSpawnTimer = 1.1f
            airSfxTimer = 0.8f
            if (isRed) {
                sound.playRedAlertSiren()
                showBanner("ЧЕРВОНА ТРИВОГА! Ракетна / Балістична загроза!", 0xFFFF4757L, 5.2f)
            } else {
                sound.playYellowAlertChime()
                showBanner("ЖОВТА ТРИВОГА: Загроза Шахедів (БпЛА)", 0xFFFACC15L, 4.8f)
            }
        } else {
            airAlertLevel = AirAlertLevel.NONE
            airAlertTimer = 95f + Math.random().toFloat() * 50f
            sound.playAlertClearChime()
            showBanner("ВІДБІЙ ТРИВОГИ — Небо чисте!", 0xFF22E58BL, 3.8f)
        }
    }

    private fun updateAirThreats(dt: Float) {
        if (ppoBannerCooldown > 0f) ppoBannerCooldown = (ppoBannerCooldown - dt).coerceAtLeast(0f)
        val pos = outdoorPlayerPosition()

        if (airAlertLevel != AirAlertLevel.NONE && currentInterior == null && phase == GamePhase.PLAYING) {
            airSpawnTimer -= dt
            if (airSpawnTimer <= 0f && airThreats.size < 3) {
                val isMissile = airAlertLevel == AirAlertLevel.RED_MISSILE
                val angle = (Math.random() * 2.0 * PI).toFloat()
                val spawnR = if (isMissile) 152f else 108f
                val sx = pos.first + cos(angle) * spawnR
                val sz = pos.second + sin(angle) * spawnR
                val sy = if (isMissile) 46f + Math.random().toFloat() * 14f else 34f + Math.random().toFloat() * 12f
                val passOffset = (Math.random().toFloat() - 0.5f) * 28f
                val tx = pos.first - sin(angle) * passOffset
                val tz = pos.second + cos(angle) * passOffset
                val dx = tx - sx
                val dz = tz - sz
                val d = hypot(dx, dz).coerceAtLeast(1f)
                val spd = if (isMissile) 42f else 20.5f
                val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                airThreats.add(
                    AirThreat(
                        id = nextAirId++,
                        kind = if (isMissile) AirThreatKind.MISSILE else AirThreatKind.SHAHED,
                        x = sx, y = sy, z = sz,
                        vx = (dx / d) * spd,
                        vy = if (isMissile) -0.45f else 0f,
                        vz = (dz / d) * spd,
                        yaw = yaw,
                        pitch = if (isMissile) 3f else 0f,
                        life = if (isMissile) 10f else 16f,
                    ),
                )
                airSpawnTimer = if (isMissile) 4.4f + Math.random().toFloat() * 2.4f else 4.8f + Math.random().toFloat() * 2.6f
                if (isMissile) sound.playMissileRoar() else sound.playShahedBuzz()
                airSfxTimer = 1.6f
            }

            airSfxTimer -= dt
            if (airSfxTimer <= 0f && airThreats.isNotEmpty()) {
                val nearest = airThreats.minByOrNull { hypot(it.x - pos.first, it.z - pos.second) }
                if (nearest != null && hypot(nearest.x - pos.first, nearest.z - pos.second) < 205f) {
                    if (nearest.kind == AirThreatKind.MISSILE) {
                        sound.playMissileRoar()
                        airSfxTimer = 1.75f
                    } else {
                        sound.playShahedBuzz()
                        airSfxTimer = 1.6f
                    }
                } else {
                    airSfxTimer = 0.8f
                }
            }
        }

        val threatIt = airThreats.iterator()
        while (threatIt.hasNext()) {
            val t = threatIt.next()
            t.age += dt
            t.life -= dt
            t.x += t.vx * dt
            t.y += t.vy * dt
            t.z += t.vz * dt

            if (particles.size < 82) {
                if (t.kind == AirThreatKind.MISSILE && Math.random() < 0.72) {
                    particles.add(
                        Particle(
                            t.x, t.y, t.z,
                            -t.vx * 0.08f, 0.6f, -t.vz * 0.08f,
                            0.55f, 0.55f, 0.95f,
                            if (Math.random() < 0.6) Color.rgb(255, 168, 42) else Color.rgb(245, 248, 255),
                        ),
                    )
                } else if (t.kind == AirThreatKind.SHAHED && Math.random() < 0.24) {
                    particles.add(
                        Particle(
                            t.x, t.y, t.z,
                            0f, 0.4f, 0f,
                            0.45f, 0.45f, 0.55f,
                            Color.rgb(180, 192, 208),
                        ),
                    )
                }
            }

            if (!t.targetForPpo && t.age >= (if (t.kind == AirThreatKind.MISSILE) 1.35f else 2.20f)) {
                t.targetForPpo = true
                val battery = if (hypot(pos.first, pos.second) < 560f) {
                    DymerkaWorldData.ppoBatteries.minByOrNull { hypot(it.first - t.x, it.second - t.z) }
                } else null
                val lx: Float
                val lz: Float
                if (battery != null) {
                    lx = battery.first
                    lz = battery.second
                } else {
                    val launchAng = (Math.random() * 2.0 * PI).toFloat()
                    val launchR = 55f + Math.random().toFloat() * 45f
                    lx = pos.first + cos(launchAng) * launchR
                    lz = pos.second + sin(launchAng) * launchR
                }
                interceptors.add(
                    InterceptorMissile(
                        id = nextAirId++,
                        targetId = t.id,
                        x = lx, y = 3.2f, z = lz,
                    ),
                )
                spawnBurst(lx, 3.6f, lz, Color.rgb(255, 224, 130), 10)
                if (currentInterior == null) {
                    sound.playPatriotRadarPing()
                    sound.playAirDefenseLaunch()
                }
            }

            if (t.life <= 0f || t.y < 2f) {
                threatIt.remove()
            }
        }

        val intIt = interceptors.iterator()
        while (intIt.hasNext()) {
            val m = intIt.next()
            m.life -= dt
            val target = airThreats.firstOrNull { it.id == m.targetId }
            if (target == null || m.life <= 0f) {
                intIt.remove()
                continue
            }
            val dx = target.x - m.x
            val dy = target.y - m.y
            val dz = target.z - m.z
            val d3 = hypot(hypot(dx, dz), dy).coerceAtLeast(0.1f)
            val spd = 82f
            m.vx = (dx / d3) * spd
            m.vy = (dy / d3) * spd
            m.vz = (dz / d3) * spd
            m.x += m.vx * dt
            m.y += m.vy * dt
            m.z += m.vz * dt
            m.yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val horiz = hypot(dx, dz).coerceAtLeast(0.1f)
            m.pitch = -Math.toDegrees(atan2(dy.toDouble(), horiz.toDouble())).toFloat()

            if (particles.size < 130 && Math.random() < 0.72) {
                particles.add(
                    Particle(
                        m.x, m.y, m.z,
                        0f, 0.2f, 0f,
                        0.45f, 0.45f, 0.70f,
                        if (Math.random() < 0.5) Color.rgb(120, 232, 255) else Color.rgb(255, 224, 130),
                    ),
                )
            }

            if (d3 < 7.2f) {
                val isMissile = target.kind == AirThreatKind.MISSILE
                airThreats.removeAll { it.id == target.id }
                intIt.remove()
                skyExplosions.add(
                    SkyExplosion(
                        id = nextAirId++,
                        x = target.x,
                        y = target.y,
                        z = target.z,
                        age = 0f,
                        duration = if (isMissile) 2.25f else 1.75f,
                        maxRadius = if (isMissile) 25f else 17f,
                        isMissile = isMissile,
                    ),
                )
                skyFlashIntensity = if (isMissile) 1.0f else 0.72f
                val distToBlast = hypot(target.x - pos.first, target.z - pos.second)
                val proximity = (1f - (distToBlast / 240f)).coerceIn(0.28f, 1.0f)
                blastShakeStrength = (if (isMissile) 1.15f else 0.74f) * proximity
                blastShakeTimer = if (isMissile) 0.80f else 0.52f
                spawnBigBlastParticles(target.x, target.y, target.z, isMissile)
                sound.playSkyInterceptBoom(isMissile = isMissile)
                if (phase == GamePhase.PLAYING) {
                    ppoInterceptCount++
                    val bonus = if (isMissile) 300 else 150
                    if (currentInterior == null) {
                        cash += bonus
                        score += bonus
                    }
                    if (ppoBannerCooldown <= 0f) {
                        ppoBannerCooldown = 2.6f
                        val label = if (isMissile) {
                            "ППО ЗБИЛА РАКЕТУ! ПОТУЖНИЙ ВИБУХ!" + if (currentInterior == null) " +$bonus ₴" else ""
                        } else {
                            "ППО ЗБИЛА ШАХЕД! ПОТУЖНИЙ ВИБУХ!" + if (currentInterior == null) " +$bonus ₴" else ""
                        }
                        showBanner(label, 0xFF22E58BL, 2.8f)
                    }
                }
            }
        }

        val expIt = skyExplosions.iterator()
        while (expIt.hasNext()) {
            val exp = expIt.next()
            exp.age += dt
            if (exp.age >= exp.duration) {
                expIt.remove()
            }
        }
    }

    private fun spawnBigBlastParticles(x: Float, y: Float, z: Float, isMissile: Boolean) {
        val sparkCount = if (isMissile) 44 else 30
        val smokeCount = if (isMissile) 18 else 12
        repeat(sparkCount) {
            if (particles.size >= 148) return@repeat
            val az = (Math.random() * 2.0 * PI).toFloat()
            val el = ((Math.random() - 0.35) * PI * 0.75).toFloat()
            val spd = (if (isMissile) 14f else 10f) + Math.random().toFloat() * 14f
            val col = when ((Math.random() * 3.0).toInt()) {
                0 -> Color.rgb(255, 244, 175)
                1 -> Color.rgb(255, 168, 42)
                else -> Color.rgb(255, 76, 32)
            }
            particles.add(
                Particle(
                    x = x, y = y, z = z,
                    vx = cos(az) * cos(el) * spd,
                    vy = sin(el) * spd + 3.5f,
                    vz = sin(az) * cos(el) * spd,
                    life = 0.75f + Math.random().toFloat() * 0.55f,
                    maxLife = 1.25f,
                    size = if (isMissile) 1.35f else 1.0f,
                    color = col,
                ),
            )
        }
        repeat(smokeCount) {
            if (particles.size >= 165) return@repeat
            val az = (Math.random() * 2.0 * PI).toFloat()
            val spd = 2.5f + Math.random().toFloat() * 4.5f
            particles.add(
                Particle(
                    x = x + (Math.random().toFloat() - 0.5f) * 3.5f,
                    y = y + (Math.random().toFloat() - 0.3f) * 2.5f,
                    z = z + (Math.random().toFloat() - 0.5f) * 3.5f,
                    vx = cos(az) * spd,
                    vy = 4.5f + Math.random().toFloat() * 4.5f,
                    vz = sin(az) * spd,
                    life = 1.4f + Math.random().toFloat() * 0.9f,
                    maxLife = 2.3f,
                    size = if (isMissile) 2.5f else 1.9f,
                    color = Color.rgb(72, 76, 84),
                ),
            )
        }
    }

    private fun pickHeroHangout(h: HeroState) {
        val spot = heroHangoutSpots[((Math.random() * heroHangoutSpots.size).toInt()).coerceIn(0, heroHangoutSpots.lastIndex)]
        h.aiGoalX = spot.x + (Math.random().toFloat() - 0.5f) * 5f
        h.aiGoalZ = spot.z + (Math.random().toFloat() - 0.5f) * 5f
        h.activityLabel = spot.label
        h.aiTimer = 14f + Math.random().toFloat() * 14f
    }

    private fun isVehicleOccupied(vehId: Int): Boolean {
        for (other in heroes) {
            if (other.inVehicleId == vehId) return true
        }
        return false
    }

    private fun isAutonomousDriveAllowed(v: VehicleState): Boolean =
        v.type != VehicleType.POLICE &&
            v.type != VehicleType.SWAT &&
            v.type != VehicleType.APC &&
            v.type != VehicleType.TANK &&
            v.type != VehicleType.HELICOPTER &&
            v.type != VehicleType.AIRPLANE &&
            v.type != VehicleType.FIRE_TRUCK &&
            v.type != VehicleType.AMBULANCE &&
            !v.isChaseSpawn &&
            !isVehicleOccupied(v.id)

    private fun updateAutonomousHeroes(dt: Float) {
        val waypoints = DymerkaWorldData.trafficLoopWaypoints
        val remoteIds = remoteControlledHeroIds
        val curfewNow = isCurfewWindow()
        for (h in heroes) {
            if (h.id == activeHeroId || h.id in remoteIds) continue

            // During curfew (01:00–05:00) all non-active heroes rush home and stay indoors!
            if (curfewNow) {
                val homeDoorX = DymerkaWorldData.HOME_SPAWN_X
                val homeDoorZ = DymerkaWorldData.HOME_SPAWN_Z
                if (h.atHome) {
                    h.x = homeDoorX
                    h.z = homeDoorZ
                    h.speed = 0f
                    h.activityLabel = "Вдома (комендантська)"
                    continue
                }
                val vid = h.inVehicleId
                if (vid != null) {
                    val veh = vehicles.find { it.id == vid }
                    if (veh == null || veh.id == activeHero.inVehicleId) {
                        h.inVehicleId = null
                    } else {
                        val dx = homeDoorX - veh.x
                        val dz = homeDoorZ - veh.z
                        val distHome = hypot(dx, dz)
                        if (distHome < 12.5f) {
                            veh.speed = 0f
                            veh.steerAngle = 0f
                            h.inVehicleId = null
                            h.x = veh.x
                            h.z = veh.z
                            h.y = 0f
                        } else {
                            val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                            veh.yaw = lerpAngle(veh.yaw, targetYaw, (dt * 4.5f).coerceAtMost(1f))
                            val rad = Math.toRadians(veh.yaw.toDouble()).toFloat()
                            val spd = 15.5f
                            val nx = veh.x + sin(rad) * spd * dt
                            val nz = veh.z + cos(rad) * spd * dt
                            val colR = veh.type.halfWidth + 0.45f
                            if (!collidesOutdoorWorld(nx, nz, colR)) {
                                veh.x = nx
                                veh.z = nz
                            } else {
                                val altRad = Math.toRadians((veh.yaw + 45f).toDouble()).toFloat()
                                if (!collidesOutdoorWorld(veh.x + sin(altRad) * spd * dt, veh.z + cos(altRad) * spd * dt, colR)) {
                                    veh.yaw += 45f
                                    veh.x += sin(altRad) * spd * dt
                                    veh.z += cos(altRad) * spd * dt
                                } else {
                                    veh.inVehicleIdResetFallback(h)
                                }
                            }
                            veh.wheelSpin += spd * dt * 135f
                            veh.speed = spd
                            h.x = veh.x; h.y = veh.y; h.z = veh.z; h.yaw = veh.yaw; h.speed = spd
                            h.activityLabel = "Їде додому (комендантська)"
                            continue
                        }
                    }
                }
                val dx = homeDoorX - h.x
                val dz = homeDoorZ - h.z
                val dist = hypot(dx, dz)
                if (dist <= 4.5f) {
                    h.atHome = true
                    h.x = homeDoorX
                    h.z = homeDoorZ
                    h.speed = 0f
                    h.activityLabel = "Вдома (комендантська)"
                } else {
                    h.activityLabel = "Поспішає додому!"
                    val spd = 6.2f
                    val baseAngle = atan2(dx.toDouble(), dz.toDouble())
                    val probeOffsets = floatArrayOf(0f, 0.58f, -0.58f, 1.12f, -1.12f)
                    var moved = false
                    for (off in probeOffsets) {
                        val ang = baseAngle + off
                        val nx = h.x + sin(ang).toFloat() * spd * dt
                        val nz = h.z + cos(ang).toFloat() * spd * dt
                        if (!collidesOutdoorWorld(nx, nz, 0.54f)) {
                            h.x = nx
                            h.z = nz
                            h.yaw = lerpAngle(h.yaw, Math.toDegrees(ang).toFloat(), dt * 9f)
                            h.speed = spd
                            h.walkPhase += dt * 11f
                            moved = true
                            break
                        }
                    }
                    if (!moved && dist > 90f) {
                        h.atHome = true
                        h.x = homeDoorX
                        h.z = homeDoorZ
                        h.speed = 0f
                    }
                }
                continue
            } else if (h.atHome) {
                h.atHome = false
                pickHeroHangout(h)
            }

            val vid = h.inVehicleId
            if (vid != null) {
                val veh = vehicles.find { it.id == vid }
                if (veh == null || veh.id == activeHero.inVehicleId) {
                    h.inVehicleId = null
                    pickHeroHangout(h)
                    continue
                }
                if (veh.reverseEscapeTimer > 0f) {
                    veh.reverseEscapeTimer = (veh.reverseEscapeTimer - dt).coerceAtLeast(0f)
                    veh.yaw += veh.reverseSteerDir * 68f * dt
                    val rRad = Math.toRadians(veh.yaw.toDouble()).toFloat()
                    val backSpd = -5.4f
                    val bx = veh.x + sin(rRad) * backSpd * dt
                    val bz = veh.z + cos(rRad) * backSpd * dt
                    val colR = veh.type.halfWidth + 0.50f
                    if (!collidesOutdoorWorld(bx, bz, colR)) {
                        veh.x = bx
                        veh.z = bz
                    }
                    veh.speed = backSpd
                    veh.wheelSpin += backSpd * dt * 135f
                    veh.stuckTimer = 0f
                    veh.prevCheckX = veh.x
                    veh.prevCheckZ = veh.z
                    h.x = veh.x; h.y = veh.y; h.z = veh.z; h.yaw = veh.yaw; h.speed = backSpd
                    continue
                }

                val (tx, tz) = waypoints[h.aiWaypointIdx % waypoints.size]
                val dx = tx - veh.x
                val dz = tz - veh.z
                val dist = hypot(dx, dz)
                if (dist < 11f) {
                    h.aiWaypointIdx = (h.aiWaypointIdx + 1) % waypoints.size
                }
                val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val yawDiff = ((targetYaw - veh.yaw + 540f) % 360f) - 180f
                veh.steerAngle += ((-yawDiff).coerceIn(-24f, 24f) - veh.steerAngle) * (dt * 6f).coerceAtMost(1f)
                veh.yaw = lerpAngle(veh.yaw, targetYaw, (dt * 3.4f).coerceAtMost(1f))
                val baseSpd = if (veh.type == VehicleType.BICYCLE || veh.type == VehicleType.SCOOTER) 9.2f else 12.2f
                val rad = Math.toRadians(veh.yaw.toDouble()).toFloat()
                val fx = sin(rad)
                val fz = cos(rad)
                // Smart obstacle avoidance: follow moving cars, steer around stopped/oncoming ones
                var speedMult = 1f
                var avoidSteer = 0f
                for (other in vehicles) {
                    if (other.id == veh.id) continue
                    val ox = other.x - veh.x
                    val oz = other.z - veh.z
                    if (abs(ox) > 12f || abs(oz) > 12f) continue
                    val od = hypot(ox, oz)
                    if (od < 11.2f && od > 0.1f && ((ox / od) * fx + (oz / od) * fz) > 0.50f) {
                        val oRad = Math.toRadians(other.yaw.toDouble()).toFloat()
                        val sameDir = (sin(oRad) * fx + cos(oRad) * fz) > 0.55f
                        val cross = fx * oz - fz * ox
                        val steerDir = if (cross >= 0f) 1f else -1f
                        if (other.isTrafficAi && sameDir && abs(other.speed) > 2.2f) {
                            speedMult = if (od < 5.2f) 0f else minOf(speedMult, 0.42f)
                            if (od < 6.4f) avoidSteer += steerDir * 0.45f
                        } else {
                            avoidSteer += steerDir * 1.15f
                            speedMult = minOf(speedMult, if (od < 3.4f) 0.18f else 0.55f)
                        }
                    }
                }
                if (speedMult > 0f) {
                    for (otherH in heroes) {
                        if (otherH.id == h.id || otherH.inVehicleId != null) continue
                        val ox = otherH.x - veh.x
                        val oz = otherH.z - veh.z
                        val od = hypot(ox, oz)
                        if (od < 7.5f && od > 0.1f && ((ox / od) * fx + (oz / od) * fz) > 0.65f) {
                            speedMult = if (od < 4.2f) 0f else 0.38f
                            break
                        }
                    }
                }
                if (abs(avoidSteer) > 0.01f) {
                    veh.yaw += avoidSteer.coerceIn(-1.4f, 1.4f) * 68f * dt
                }
                val aRad = Math.toRadians(veh.yaw.toDouble()).toFloat()
                val afx = sin(aRad)
                val afz = cos(aRad)
                val spd = baseSpd * speedMult
                val nx = veh.x + afx * spd * dt
                val nz = veh.z + afz * spd * dt
                val colR = veh.type.halfWidth + 0.50f
                if (!collidesOutdoorWorld(nx, nz, colR)) {
                    veh.x = nx
                    veh.z = nz
                } else {
                    val altYaw1 = veh.yaw + 42f
                    val ar1 = Math.toRadians(altYaw1.toDouble()).toFloat()
                    val altYaw2 = veh.yaw - 42f
                    val ar2 = Math.toRadians(altYaw2.toDouble()).toFloat()
                    val stepDist = maxOf(spd * dt, 3.2f * dt)
                    if (!collidesOutdoorWorld(veh.x + sin(ar1) * stepDist, veh.z + cos(ar1) * stepDist, colR)) {
                        veh.yaw = altYaw1
                        veh.x += sin(ar1) * stepDist
                        veh.z += cos(ar1) * stepDist
                    } else if (!collidesOutdoorWorld(veh.x + sin(ar2) * stepDist, veh.z + cos(ar2) * stepDist, colR)) {
                        veh.yaw = altYaw2
                        veh.x += sin(ar2) * stepDist
                        veh.z += cos(ar2) * stepDist
                    } else {
                        veh.reverseEscapeTimer = 1.1f
                        veh.reverseSteerDir = if ((h.id % 2) == 0) 1f else -1f
                    }
                }
                val moved = hypot(veh.x - veh.prevCheckX, veh.z - veh.prevCheckZ)
                if (moved > 0.65f) {
                    veh.prevCheckX = veh.x
                    veh.prevCheckZ = veh.z
                    veh.stuckTimer = 0f
                } else {
                    veh.stuckTimer += dt
                    if (veh.stuckTimer > 1.7f) {
                        veh.stuckTimer = 0f
                        veh.reverseEscapeTimer = 1.25f
                        veh.reverseSteerDir = if (((veh.id + h.id) % 2) == 0) 1f else -1f
                    }
                }
                veh.wheelSpin += spd * dt * 135f
                veh.speed = spd
                h.x = veh.x
                h.y = veh.y
                h.z = veh.z
                h.yaw = veh.yaw
                h.speed = spd

                h.aiDriveTimer -= dt
                if (h.aiDriveTimer <= 0f) {
                    // Park car and continue living on foot!
                    veh.speed = 0f
                    veh.steerAngle = 0f
                    h.inVehicleId = null
                    val exitX = veh.x + cos(rad) * (veh.type.halfWidth + 1.4f)
                    val exitZ = veh.z - sin(rad) * (veh.type.halfWidth + 1.4f)
                    if (!collidesOutdoorWorld(exitX, exitZ, 0.55f)) {
                        h.x = exitX
                        h.z = exitZ
                    }
                    h.y = 0f
                    h.speed = 0f
                    pickHeroHangout(h)
                }
                continue
            }

            // On foot autonomous life: roam town with smooth obstacle/car/hero avoidance!
            h.aiTimer -= dt
            val dx = h.aiGoalX - h.x
            val dz = h.aiGoalZ - h.z
            val dist = hypot(dx, dz)

            // Check if walking toward a parked car ready to drive
            val nearCar = vehicles.firstOrNull { v ->
                isAutonomousDriveAllowed(v) && abs(v.x - h.x) < 16f && abs(v.z - h.z) < 16f && hypot(v.x - h.x, v.z - h.z) < 5.5f
            }
            if (nearCar != null && h.aiTimer < 6f) {
                nearCar.isTrafficAi = false
                h.inVehicleId = nearCar.id
                h.x = nearCar.x
                h.z = nearCar.z
                h.y = nearCar.y
                h.aiDriveTimer = 26f + Math.random().toFloat() * 18f
                h.aiWaypointIdx = waypoints.indices.minByOrNull { idx ->
                    val wp = waypoints[idx]
                    hypot(wp.first - nearCar.x, wp.second - nearCar.z)
                } ?: (h.id % waypoints.size)
                h.activityLabel = "Їде: ${nearCar.type.displayName}"
                continue
            }

            if (dist > 1.6f) {
                val spd = if (dist > 35f) 4.2f else 2.8f
                var dirX = dx / dist
                var dirZ = dz / dist

                // Gentle repulsion from other heroes & active vehicles so they never bump into you!
                for (otherH in heroes) {
                    if (otherH.id == h.id) continue
                    val sx = h.x - otherH.x
                    val sz = h.z - otherH.z
                    val sd = hypot(sx, sz)
                    if (sd in 0.1f..2.6f) {
                        val push = (2.6f - sd) * 0.7f
                        dirX += (sx / sd) * push
                        dirZ += (sz / sd) * push
                    }
                }
                for (veh in vehicles) {
                    if (abs(veh.x - h.x) > 6f || abs(veh.z - h.z) > 6f) continue
                    val sx = h.x - veh.x
                    val sz = h.z - veh.z
                    val sd = hypot(sx, sz)
                    val safeR = veh.type.halfWidth + 2.4f
                    if (sd in 0.1f..safeR) {
                        val push = (safeR - sd) * 1.15f
                        dirX += (sx / sd) * push
                        dirZ += (sz / sd) * push
                    }
                }
                val dLen = hypot(dirX, dirZ).coerceAtLeast(0.001f)
                dirX /= dLen
                dirZ /= dLen

                // Probe forward and angled escape directions around buildings/poles
                val baseAngle = atan2(dirX.toDouble(), dirZ.toDouble())
                val probeOffsets = floatArrayOf(0f, 0.58f, -0.58f, 1.12f, -1.12f)
                var moved = false
                for (off in probeOffsets) {
                    val ang = baseAngle + off
                    val vx = sin(ang).toFloat() * spd
                    val vz = cos(ang).toFloat() * spd
                    val nx = h.x + vx * dt
                    val nz = h.z + vz * dt
                    if (!collidesOutdoorWorld(nx, nz, 0.56f)) {
                        h.x = nx
                        h.z = nz
                        h.yaw = lerpAngle(h.yaw, Math.toDegrees(ang).toFloat(), dt * 7.5f)
                        h.speed = spd
                        h.walkPhase += dt * 7.5f
                        moved = true
                        break
                    }
                }
                if (!moved) {
                    pickHeroHangout(h)
                }
            } else {
                h.speed = 0f
                if (h.aiTimer <= 0f) {
                    // ~50% chance to seek a nearby free car to drive around Dymerka!
                    val targetCar = if (Math.random() < 0.52) {
                        vehicles.filter { isAutonomousDriveAllowed(it) }
                            .minByOrNull { hypot(it.x - h.x, it.z - h.z) }
                            ?.takeIf { hypot(it.x - h.x, it.z - h.z) < 120f }
                    } else null
                    if (targetCar != null) {
                        h.aiGoalX = targetCar.x
                        h.aiGoalZ = targetCar.z
                        h.aiTimer = 20f
                        h.activityLabel = "Йде до ${targetCar.type.displayName}"
                    } else {
                        pickHeroHangout(h)
                    }
                }
            }
        }
    }

    private fun VehicleState.inVehicleIdResetFallback(h: HeroState) {
        speed = 0f
        h.inVehicleId = null
        h.x = x
        h.z = z
        h.y = 0f
    }

    private fun updateDrivenVehicle(v: VehicleState, dt: Float) {
        if (v.type == VehicleType.HELICOPTER || v.type == VehicleType.AIRPLANE) {
            updateDrivenAircraft(v, dt)
            return
        }
        if (v.type == VehicleType.TANK && input.punchPressed) {
            fireTankCannon(v)
        }
        val speedBonus = 1f + (speedUpgradeLevel - 1) * 0.14f
        val maxSpd = v.type.maxSpeed * speedBonus
        val accel = v.type.accel * speedBonus

        val boosting = input.nitro && v.nitro > 1f && input.throttle > 0.1f
        if (boosting) {
            val drain = 26f / (1f + (nitroUpgradeLevel - 1) * 0.25f)
            v.nitro = (v.nitro - drain * dt).coerceAtLeast(0f)
            if (v.driftSmokeTimer <= 0f) {
                spawnNitroFlame(v)
                v.driftSmokeTimer = 0.04f
            }
        } else {
            val regen = 12f + (nitroUpgradeLevel - 1) * 3f
            v.nitro = (v.nitro + regen * dt).coerceAtMost(100f)
        }

        val effectiveMax = if (boosting) maxSpd * 1.44f else maxSpd
        val effectiveAccel = if (boosting) accel * 1.85f else accel

        if (input.throttle > 0.05f) {
            v.speed += effectiveAccel * input.throttle * dt
        } else if (input.brake > 0.05f) {
            if (v.speed > 1.5f) {
                v.speed -= accel * 1.85f * input.brake * dt
            } else {
                v.speed -= accel * 0.72f * input.brake * dt
            }
        } else {
            val drag = if (input.handbrake) 22f else 9f
            if (abs(v.speed) < drag * dt) v.speed = 0f
            else v.speed -= sign(v.speed) * drag * dt
        }

        if (input.handbrake && abs(v.speed) > 4f) {
            v.speed *= (1f - dt * 0.9f)
        }
        v.speed = v.speed.coerceIn(-maxSpd * 0.45f, effectiveMax)

        val steerFactor = (abs(v.speed) / 8f).coerceIn(0f, 1f) * (if (v.speed >= 0f) 1f else -1f)
        val driftTurn = if (input.handbrake) 1.42f else 1f
        val targetSteer = -input.steer * 30f
        v.steerAngle += (targetSteer - v.steerAngle) * (dt * 12f).coerceAtMost(1f)
        v.yaw += -input.steer * v.type.turnRate * 57.3f * steerFactor * driftTurn * dt

        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
        val vx = sin(rad) * v.speed
        val vz = cos(rad) * v.speed

        val nextX = v.x + vx * dt
        val nextZ = v.z + vz * dt
        val colR = v.type.halfWidth + 0.35f

        var bumped = false
        if (!collidesWorld(nextX, v.z, colR)) v.x = nextX else { v.speed *= -0.35f; bumped = true }
        if (!collidesWorld(v.x, nextZ, colR)) v.z = nextZ else { v.speed *= -0.35f; bumped = true }

        val limit = DymerkaWorldData.WORLD_HALF - 10f
        if (v.x < -limit || v.x > limit) {
            v.x = v.x.coerceIn(-limit, limit)
            v.speed *= -0.4f
        }
        if (v.z < -limit || v.z > limit) {
            v.z = v.z.coerceIn(-limit, limit)
            v.speed *= -0.4f
        }

        if (bumped && bumpCooldown <= 0f && abs(v.speed) > 2f) {
            sound.playBump()
            bumpCooldown = 0.25f
        }

        // Speed-camera trigger when racing dangerously fast through Central Square (>118 km/h)
        if (
            abs(v.speed) > 31f &&
            hypot(v.x, v.z) < 42f &&
            wantedStars == 0 &&
            bumpCooldown <= 0f
        ) {
            raiseWantedStar("Перевищення швидкості!")
            bumpCooldown = 4f
        }

        var rampH = 0f
        var onRamp = false
        for (ramp in DymerkaWorldData.ramps) {
            val rRad = Math.toRadians(ramp.yaw.toDouble()).toFloat()
            val rx = (v.x - ramp.x) * cos(-rRad) - (v.z - ramp.z) * sin(-rRad)
            val rz = (v.x - ramp.x) * sin(-rRad) + (v.z - ramp.z) * cos(-rRad)
            if (abs(rx) <= ramp.halfW && abs(rz) <= ramp.halfL) {
                val progress = ((rz + ramp.halfL) / (ramp.halfL * 2f)).coerceIn(0f, 1f)
                rampH = maxOf(rampH, progress * ramp.height)
                onRamp = true
                if (progress > 0.72f && abs(v.speed) > 12f && v.grounded) {
                    v.vy = 6.5f + (abs(v.speed) / 30f) * 5.2f
                    v.grounded = false
                    v.airTime = 0f
                    sound.playJump()
                }
            }
        }

        val isTwoWheeler = v.type == VehicleType.BICYCLE || v.type == VehicleType.SCOOTER
        if (isTwoWheeler && input.jumpPressed && v.grounded) {
            v.vy = 7.4f
            v.grounded = false
            v.airTime = 0f
            sound.playJump()
        }

        // Wheelie / Стантік mechanic on Bicycle & Scooter!
        val wantsWheelie = isTwoWheeler && input.wheelieHeld
        val targetWheelie = when {
            wantsWheelie && abs(v.speed) > 2.2f -> if (boosting) 42f else 36f
            wantsWheelie -> 14f
            else -> 0f
        }
        v.wheelieAngle += (targetWheelie - v.wheelieAngle) * (dt * 7.5f).coerceAtMost(1f)
        if (v.wheelieAngle > 18f && v.grounded && abs(v.speed) > 3f) {
            v.wheelieTime += dt
            wheelieBonusTimer += dt
            score += 1
            if (v.driftSmokeTimer <= 0f) {
                spawnDriftSmoke(v)
                v.driftSmokeTimer = 0.085f
            }
            if (wheelieBonusTimer >= 1.4f) {
                wheelieBonusTimer = 0f
                val reward = if (v.type == VehicleType.BICYCLE) 45 else 35
                cash += reward
                score += reward
                wheelieComboCash += reward
                sound.playWheelie()
                spawnBurst(v.x, v.y + 0.4f, v.z, Color.rgb(255, 214, 42), 6)
                showBanner("СТАНТ НА ЗАДНЬОМУ! +$reward ₴", 0xFFFFB800L, 1.5f)
            }
        } else {
            if (v.wheelieTime > 1.0f && wheelieComboCash > 0) {
                wheelieComboCash = 0
            }
            v.wheelieTime = 0f
            wheelieBonusTimer = 0f
        }

        if (!v.grounded || v.y > rampH + 0.05f) {
            v.vy -= 18.5f * dt
            v.y += v.vy * dt
            v.airTime += dt
            v.pitch = (v.vy * 1.4f - v.wheelieAngle).coerceIn(-46f, 22f)
            if (v.y <= rampH) {
                if (v.airTime > 0.42f) {
                    val bonus = (v.airTime * (if (v.type == VehicleType.BICYCLE) 160f else 120f)).toInt()
                    cash += bonus
                    score += bonus
                    showBanner(
                        if (v.type == VehicleType.BICYCLE) "BMX СУПЕР СТРИБОК! +$bonus ₴" else "СУПЕР СТРИБОК! +$bonus ₴",
                        0xFFFFB800L,
                        2.2f,
                    )
                    sound.playCoin()
                    spawnBurst(v.x, 0.8f, v.z, Color.rgb(255, 204, 42), 12)
                }
                v.y = rampH
                v.vy = 0f
                v.grounded = true
                if (v.airTime > 0.25f) sound.playLand()
                v.airTime = 0f
                v.pitch = -v.wheelieAngle
            }
        } else {
            v.y = rampH
            // Negative pitch raises the front (+Z) nose upward for authentic wheelie tilt!
            v.pitch = (if (onRamp) -14f else 0f) - v.wheelieAngle
        }

        v.wheelSpin += v.speed * dt * 160f
        v.driftSmokeTimer -= dt
        if (driftSfxTimer > 0f) driftSfxTimer = (driftSfxTimer - dt).coerceAtLeast(0f)
        if (!isTwoWheeler && (abs(v.speed) > 1.2f || input.throttle > 0.08f)) {
            engineSfxTimer -= dt
            if (engineSfxTimer <= 0f) {
                engineSfxTimer = 0.25f
                val ratio = (abs(v.speed) / maxSpd.coerceAtLeast(1f)).coerceIn(0.08f, 1f)
                sound.playEnginePurr(
                    speedRatio = ratio,
                    isSport = v.type == VehicleType.SPORT,
                    isHeavy = v.type == VehicleType.TANK || v.type == VehicleType.APC || v.type == VehicleType.MINIBUS || v.type == VehicleType.FIRE_TRUCK,
                )
            }
        }
        val isDriftingNow = !isTwoWheeler && input.handbrake && abs(v.speed) > 7f && v.grounded
        if (isDriftingNow) {
            if (driftSfxTimer <= 0f) {
                sound.playTireScreech()
                driftSfxTimer = 0.30f
            }
            if (v.driftSmokeTimer <= 0f && abs(v.speed) > 9f) {
                spawnDriftSmoke(v)
                v.driftSmokeTimer = 0.055f
                if (abs(input.steer) > 0.35f) score += 2
            }
            if (abs(input.steer) > 0.30f) {
                driftIdleTimer = 0f
                driftComboTimer += dt
                driftComboMultiplier = (1 + (driftComboTimer / 1.4f).toInt()).coerceIn(1, 5)
                val add = (dt * 28f * driftComboMultiplier).toInt().coerceAtLeast(1)
                driftComboCash = (driftComboCash + add).coerceAtMost(900)
                if (bumped && driftComboCash > 0) {
                    driftComboCash = 0
                    driftComboTimer = 0f
                    driftComboMultiplier = 1
                }
            }
        } else if (driftComboCash > 0) {
            driftIdleTimer += dt
            if (bumped) {
                driftComboCash = 0
                driftComboTimer = 0f
                driftComboMultiplier = 1
                driftIdleTimer = 0f
            } else if (driftIdleTimer >= 1.35f) {
                if (driftComboCash >= 25) {
                    val payout = driftComboCash
                    cash += payout
                    score += payout
                    sound.playCoin()
                    spawnBurst(v.x, v.y + 0.6f, v.z, Color.rgb(46, 213, 115), 10)
                    showBanner("ДРИФТ x$driftComboMultiplier ЗАРАХОВАНО! +$payout ₴", 0xFF2ED573L, 2.2f)
                }
                driftComboCash = 0
                driftComboTimer = 0f
                driftComboMultiplier = 1
                driftIdleTimer = 0f
            }
        }

        for (other in vehicles) {
            if (other.id == v.id) continue
            val dx = other.x - v.x
            val dz = other.z - v.z
            if (abs(dx) > 10f || abs(dz) > 10f) continue
            val d = hypot(dx, dz)
            val minD = other.type.halfWidth + v.type.halfWidth + 0.55f
            if (d < minD && d > 0.01f) {
                val push = (minD - d) * 0.5f
                val nx = -dx / d
                val nz = -dz / d
                if (!collidesWorld(v.x + nx * push, v.z + nz * push, colR)) {
                    v.x += nx * push
                    v.z += nz * push
                }
                other.x -= nx * push
                other.z -= nz * push
                if (
                    (other.type == VehicleType.POLICE || other.type == VehicleType.SWAT || other.type == VehicleType.APC) &&
                    bumpCooldown <= 0f && abs(v.speed) > 6f
                ) {
                    raiseWantedStar("Зіткнення з патрулем!")
                    bumpCooldown = 2.0f
                }
            }
        }
    }

    private fun updateDrivenAircraft(v: VehicleState, dt: Float) {
        val isHeli = v.type == VehicleType.HELICOPTER
        val speedBonus = 1f + (speedUpgradeLevel - 1) * 0.12f
        val maxSpd = v.type.maxSpeed * speedBonus
        val accel = v.type.accel * speedBonus
        val boosting = input.nitro && v.nitro > 1f
        if (boosting) {
            v.nitro = (v.nitro - 20f * dt).coerceAtLeast(0f)
        } else {
            v.nitro = (v.nitro + 14f * dt).coerceAtMost(100f)
        }
        val effectiveMax = if (boosting) maxSpd * 1.35f else maxSpd

        if (input.throttle > 0.05f) {
            v.speed += accel * input.throttle * dt
        } else if (input.brake > 0.05f) {
            v.speed -= accel * 1.25f * input.brake * dt
        } else if (isHeli) {
            val drag = 8f
            if (abs(v.speed) < drag * dt) v.speed = 0f else v.speed -= sign(v.speed) * drag * dt
        } else {
            // Airplane glides forward gently while airborne
            if (v.y > 1.5f) {
                if (v.speed < 20f) v.speed += 6f * dt
            } else {
                v.speed *= (1f - dt * 0.6f)
            }
        }
        v.speed = v.speed.coerceIn(if (isHeli) -14f else -6f, effectiveMax)

        val turnBase = if (isHeli) v.type.turnRate else v.type.turnRate * (abs(v.speed) / 14f).coerceIn(0.35f, 1.15f)
        v.yaw += -input.steer * turnBase * 57.3f * dt
        v.steerAngle = -input.steer * 25f

        val targetVy = when {
            input.ascendHeld -> if (isHeli) 11.5f else if (abs(v.speed) > 10f || v.y > 1f) 12.5f else 5.0f
            input.descendHeld -> -10.5f
            isHeli -> 0f
            v.y > 0.5f && abs(v.speed) > 16f -> 0f
            v.y > 0.5f -> -2.8f
            else -> 0f
        }
        v.vy += (targetVy - v.vy) * (dt * 6f).coerceAtMost(1f)
        v.y = (v.y + v.vy * dt).coerceIn(0f, 145f)
        v.grounded = v.y <= 0.1f

        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
        val nx = v.x + sin(rad) * v.speed * dt
        val nz = v.z + cos(rad) * v.speed * dt
        if (v.y > 6.5f) {
            // Above buildings & trees!
            v.x = nx
            v.z = nz
        } else {
            val colR = v.type.halfWidth * 0.7f
            if (!collidesOutdoorWorld(nx, v.z, colR)) v.x = nx else v.speed *= -0.25f
            if (!collidesOutdoorWorld(v.x, nz, colR)) v.z = nz else v.speed *= -0.25f
        }
        val lim = DymerkaWorldData.WORLD_HALF - 24f
        v.x = v.x.coerceIn(-lim, lim)
        v.z = v.z.coerceIn(-lim, lim)

        v.wheelSpin += dt * (if (isHeli) 1380f else 1750f)
        v.pitch = if (isHeli) {
            -(v.speed / maxSpd) * 14f
        } else {
            (-v.vy * 1.45f).coerceIn(-22f, 22f)
        }
    }

    private fun fireTankCannon(v: VehicleState) {
        if (tankCannonCooldown > 0f) return
        tankCannonCooldown = 0.95f
        sound.playTankCannon()
        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
        val fx = sin(rad)
        val fz = cos(rad)
        val startX = v.x + fx * (v.type.halfLength + 1.2f)
        val startZ = v.z + fz * (v.type.halfLength + 1.2f)
        bullets.add(
            BulletTracer(
                x = startX,
                y = v.y + 1.65f,
                z = startZ,
                vx = fx * 68f,
                vy = 0f,
                vz = fz * 68f,
                life = 1.15f,
                maxLife = 1.15f,
                fromPlayer = true,
                damage = 6,
                isCannon = true,
            ),
        )
        spawnBurst(startX, v.y + 1.65f, startZ, Color.rgb(255, 168, 42), 14)
        if (canPoliceSeePlayer() && wantedStars < 3) {
            raiseWantedStar("Танковий залп у місті!")
        }
    }

    private fun companionOwnerFor(cat: CatEntity): HeroState? = when (cat.ownerHeroId) {
        0 -> if (activeHeroId == 3) heroes[3] else heroes[0]
        1 -> if (activeHeroId == 2) heroes[2] else heroes[1]
        else -> null
    }

    private fun snapCompanionCatsToOwners() {
        for (cat in cats) {
            val owner = companionOwnerFor(cat) ?: continue
            val side = if (cat.ownerHeroId == 0) -1.25f else 1.25f
            val rad = Math.toRadians(owner.yaw.toDouble()).toFloat()
            val tx = owner.x + cos(rad) * side - sin(rad) * 0.65f
            val tz = owner.z - sin(rad) * side - cos(rad) * 0.65f
            cat.x = tx
            cat.z = tz
            cat.yaw = owner.yaw
            cat.visibleTimer = 999f
        }
    }

    private fun updateCats(dt: Float) {
        val pos = playerPosition()
        for (cat in cats) {
            if (cat.meowCooldown > 0f) cat.meowCooldown = (cat.meowCooldown - dt).coerceAtLeast(0f)

            val owner = companionOwnerFor(cat)
            if (owner != null) {
                cat.visibleTimer = 999f
                if (owner.inVehicleId != null || owner.attachedToTrain) {
                    cat.x = owner.x
                    cat.z = owner.z
                    cat.yaw = owner.yaw
                    continue
                }
                val side = if (cat.ownerHeroId == 0) -1.25f else 1.25f
                val back = 0.65f
                val rad = Math.toRadians(owner.yaw.toDouble()).toFloat()
                val tx = owner.x + cos(rad) * side - sin(rad) * back
                val tz = owner.z - sin(rad) * side - cos(rad) * back
                val dx = tx - cat.x
                val dz = tz - cat.z
                val dist = hypot(dx, dz)
                if (dist > 28f) {
                    cat.x = tx
                    cat.z = tz
                    cat.yaw = owner.yaw
                } else if (dist > 0.45f) {
                    val spd = if (dist > 6f) 9.8f else 5.8f
                    val nx = cat.x + (dx / dist) * spd * dt
                    val nz = cat.z + (dz / dist) * spd * dt
                    if (currentInterior != null) {
                        cat.x = nx.coerceIn(-(interiorRoomHalfW - 0.8f), interiorRoomHalfW - 0.8f)
                        cat.z = nz.coerceIn(-(interiorRoomHalfD - 0.8f), interiorRoomHalfD - 0.8f)
                    } else {
                        if (!collidesOutdoorWorld(nx, cat.z, 0.3f)) cat.x = nx
                        if (!collidesOutdoorWorld(cat.x, nz, 0.3f)) cat.z = nz
                    }
                    val moveYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                    cat.yaw = lerpAngle(cat.yaw, moveYaw, dt * 10f)
                    cat.walkPhase += dt * 13f
                } else {
                    cat.yaw = lerpAngle(cat.yaw, owner.yaw, dt * 6f)
                }
                continue
            }

            if (currentInterior != null || isCurfewWindow()) continue

            if (cat.visibleTimer <= 0f) {
                cat.visibleTimer += dt
                if (cat.visibleTimer >= 0f) {
                    // Rare respawn near a sidewalk or yard in town
                    val angle = (Math.random() * 2.0 * PI).toFloat()
                    val dist = 20f + Math.random().toFloat() * 44f
                    val rx = (pos.first + cos(angle) * dist).coerceIn(-450f, 450f)
                    val rz = (pos.second + sin(angle) * dist).coerceIn(-450f, 450f)
                    if (!collidesOutdoorWorld(rx, rz, 0.5f)) {
                        cat.x = rx
                        cat.z = rz
                        cat.visibleTimer = 28f + Math.random().toFloat() * 24f
                    } else {
                        cat.visibleTimer = -10f
                    }
                }
                continue
            }

            cat.visibleTimer -= dt
            if (cat.visibleTimer <= 0f) {
                cat.visibleTimer = -(22f + Math.random().toFloat() * 28f)
                continue
            }

            val distP = hypot(cat.x - pos.first, cat.z - pos.second)
            if (distP > 160f) continue

            if (distP < 4.2f && cat.meowCooldown <= 0f && activeVehicle() == null) {
                cat.meowCooldown = 10f
                sound.playMeow()
                score += 15
                showBanner("Рідкісний котик: Мяу! (+15 очок)", 0xFFFFB800L, 1.9f)
                spawnBurst(cat.x, 0.6f, cat.z, Color.rgb(255, 224, 140), 5)
            }

            cat.stateTimer -= dt
            if (cat.stateTimer <= 0f) {
                cat.stateTimer = 2.0f + Math.random().toFloat() * 2.8f
                cat.wanderYaw = (Math.random() * 360.0).toFloat()
            }
            val rad = Math.toRadians(cat.wanderYaw.toDouble()).toFloat()
            val nx = cat.x + sin(rad) * cat.speed * dt
            val nz = cat.z + cos(rad) * cat.speed * dt
            if (!collidesOutdoorWorld(nx, cat.z, 0.35f) && hypot(nx - cat.homeX, nz - cat.homeZ) < 28f) {
                cat.x = nx
                cat.z = nz
                cat.yaw = lerpAngle(cat.yaw, cat.wanderYaw, dt * 6f)
                cat.walkPhase += dt * 11f
            } else {
                cat.wanderYaw = (cat.wanderYaw + 135f) % 360f
            }
        }
    }

    private fun updateInteriorEntities(dt: Float) {
        val interior = currentInterior ?: return
        val h = activeHero
        for (npc in interiorNpcs) {
            if (npc.scoldCooldown > 0f) npc.scoldCooldown = (npc.scoldCooldown - dt).coerceAtLeast(0f)
            if (npc.callingMomTimer > 0f) npc.callingMomTimer = (npc.callingMomTimer - dt).coerceAtLeast(0f)

            val dist = hypot(npc.x - h.x, npc.z - h.z)

            if (npc.chasesPlayer && dist < 14f) {
                val dx = h.x - npc.x
                val dz = h.z - npc.z
                if (dist > 1.35f) {
                    val nx = (npc.x + (dx / dist) * npc.speed * dt).coerceIn(-interiorRoomHalfW + 0.9f, interiorRoomHalfW - 0.9f)
                    val nz = (npc.z + (dz / dist) * npc.speed * dt).coerceIn(-interiorRoomHalfD + 0.9f, interiorRoomHalfD - 0.9f)
                    npc.x = nx
                    npc.z = nz
                }
                npc.yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                npc.walkPhase += dt * 11f
                if (dist < 2.2f && npc.scoldCooldown <= 0f) {
                    npc.scoldCooldown = 4.6f
                    val who = if (npc.role == InteriorNpcRole.BABKA) "Бабка" else "Тьотка"
                    val line = if (npc.role == InteriorNpcRole.BABKA) {
                        "А ну марш на вулицю! Я тобі покажу як по чужих хатах лазити!"
                    } else {
                        "Ти ще тут?! Зараз поліція тебе забере!"
                    }
                    showSubtitle(who, h.name, line, 0xFFFF4757L, 3.6f)
                    showBanner("$who: Геть з хати!", 0xFFFF4757L, 1.8f)
                    sound.playPunch()
                }
                continue
            }

            if (npc.role == InteriorNpcRole.SON_CALLING_MOM) {
                val move = npc.speed * npc.dir * dt
                val nx = npc.x + move
                if (abs(nx) < interiorRoomHalfW - 1.2f) {
                    npc.x = nx
                } else {
                    npc.dir *= -1f
                }
                npc.yaw = if (npc.dir > 0f) 90f else -90f
                npc.walkPhase += dt * 14f
                if (npc.scoldCooldown <= 0f) {
                    npc.scoldCooldown = 4.4f
                    showSubtitle(
                        speaker = "Синок",
                        to = "Мама",
                        text = "МАМО!! Він ще в квартирі!! Скоріше 102!!",
                        accentHex = 0xFFFFB800L,
                        duration = 3.5f,
                    )
                }
                continue
            }

            val move = npc.speed * npc.dir * dt
            if (npc.axisX) {
                val nx = npc.x + move
                if (abs(nx) < interiorRoomHalfW - 1.1f && abs(nx - npc.homeX) <= npc.patrolDist) {
                    npc.x = nx
                } else {
                    npc.dir *= -1f
                }
                npc.yaw = if (npc.dir > 0f) 90f else -90f
            } else {
                val nz = npc.z + move
                if (abs(nz) < interiorRoomHalfD - 1.3f && abs(nz - npc.homeZ) <= npc.patrolDist) {
                    npc.z = nz
                } else {
                    npc.dir *= -1f
                }
                npc.yaw = if (npc.dir > 0f) 0f else 180f
            }
            npc.walkPhase += dt * (if (npc.role == InteriorNpcRole.STUDENT) 13f else 6f)

            if (interior.kind == BuildingKind.SCHOOL && dist < 7.0f && npc.scoldCooldown <= 0f) {
                npc.scoldCooldown = 8.5f
                if (npc.role == InteriorNpcRole.TEACHER) {
                    val lines = listOf(
                        "Чому ти зайшов без змінки?! Іди на урок!",
                        "У коридорі не бігати! Зараз зателефоную батькам!",
                        "Що тут робиш під час уроку? Вийди або поводься тихо!",
                    )
                    val line = lines[(Math.random() * lines.size).toInt().coerceIn(0, lines.lastIndex)]
                    showSubtitle("Учитель", h.name, line, 0xFFFF5E6CL, 4.2f)
                    showBanner("Учитель: $line", 0xFFFF4757L, 2.2f)
                } else if (npc.role == InteriorNpcRole.STUDENT && Math.random() < 0.55) {
                    showSubtitle("Школяр", h.name, "Ой, вибач! Ми біжимо на перерву!", 0xFF29A8FFL, 3.0f)
                }
            } else if (inApartmentLobby && npc.role == InteriorNpcRole.BABKA && dist < 4.5f && npc.scoldCooldown <= 0f) {
                npc.scoldCooldown = 7.5f
                showSubtitle("Бабка", h.name, "Куди це ти в під'їзд пішов? Не сміти на сходах!", 0xFFFFB800L, 3.6f)
            }
        }

        // Moving targets inside Weapon Shop shooting range
        for (rt in rangeTargets) {
            if (rt.hitTimer > 0f) rt.hitTimer = (rt.hitTimer - dt).coerceAtLeast(0f)
            rt.phase += dt * rt.moveSpeed
            rt.x = rt.baseX + sin(rt.phase) * rt.moveRange
        }
    }

    private fun updateEmergencyVehicle(dt: Float) {
        val vid = emergencyVehicleId ?: return
        val service = emergencyServiceActive ?: return
        val v = vehicles.find { it.id == vid } ?: run {
            emergencyVehicleId = null
            emergencyServiceActive = null
            return
        }
        if (v.id == activeHero.inVehicleId) {
            emergencyVehicleId = null
            emergencyServiceActive = null
            return
        }
        v.sirenPhase += dt * 11f
        val pos = playerPosition()
        val dx = pos.first - v.x
        val dz = pos.second - v.z
        val dist = hypot(dx, dz)

        if (!emergencyDeployed && dist > 9.5f) {
            val baseYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val spd = 19.5f
            var moved = false
            // Try direct heading then steering around buildings/lake so emergency services always reach the player
            val steerOffsets = floatArrayOf(0f, 35f, -35f, 70f, -70f)
            for (offDeg in steerOffsets) {
                val tryYaw = baseYaw + offDeg
                val rad = Math.toRadians(tryYaw.toDouble()).toFloat()
                val nx = v.x + sin(rad) * spd * dt
                val nz = v.z + cos(rad) * spd * dt
                if (!collidesOutdoorWorld(nx, nz, 1.55f)) {
                    v.yaw = lerpAngle(v.yaw, tryYaw, (dt * 5.2f).coerceAtMost(1f))
                    v.x = nx
                    v.z = nz
                    v.speed = spd
                    moved = true
                    break
                }
            }
            if (!moved) {
                emergencyStuckTimer += dt
            } else if (dist > emergencyLastDist - 0.12f * dt) {
                emergencyStuckTimer += dt * 0.7f
            } else {
                emergencyStuckTimer = 0f
            }
            emergencyLastDist = dist

            // Failsafe unblock if terrain/building blocks direct line > 2.2s
            if (emergencyStuckTimer > 2.2f) {
                emergencyStuckTimer = 0f
                val ang = Math.toRadians(baseYaw.toDouble()).toFloat()
                val hopDist = (dist - 8.5f).coerceIn(4f, 14f)
                val hx = (v.x + sin(ang) * hopDist).coerceIn(-DymerkaWorldData.WORLD_HALF + 20f, DymerkaWorldData.WORLD_HALF - 20f)
                val hz = (v.z + cos(ang) * hopDist).coerceIn(-DymerkaWorldData.WORLD_HALF + 20f, DymerkaWorldData.WORLD_HALF - 20f)
                if (!collidesOutdoorWorld(hx, hz, 1.55f)) {
                    v.x = hx
                    v.z = hz
                }
            }
            v.wheelSpin += spd * dt * 150f
        } else {
            v.speed = 0f
            if (!emergencyDeployed) {
                emergencyDeployed = true
                emergencyStayTimer = 10.0f
                when (service) {
                    EmergencyService.AMBULANCE -> {
                        health = 100f
                        armor = maxOf(armor, 25f)
                        sound.playPickup()
                        spawnBurst(pos.first, 1.4f, pos.second, Color.rgb(34, 229, 139), 14)
                        showBanner("ШВИДКА 103 прибула! Здоров'я 100%!", 0xFF22E58BL, 2.8f)
                        phoneCallStatus = "Швидка 103 прибула та вилікувала вас!"
                        phoneClearTimer = 5f
                        if (sound.enabled) voice.speak("Карета швидкої допомоги на місці. Здоров'я повністю відновлено.", VoiceRole.DISPATCH)
                    }
                    EmergencyService.FIRE -> {
                        emergencyFireSprayTimer = 5.5f
                        armor = 100f
                        health = (health + 20f).coerceAtMost(100f)
                        sound.playUpgrade()
                        showBanner("ПОЖЕЖНА ДСНС 101 на місці! Броня 100% + Водяна завіса!", 0xFF29A8FFL, 2.8f)
                        phoneCallStatus = "Пожежники ДСНС 101 прибули!"
                        phoneClearTimer = 5f
                        if (sound.enabled) voice.speak("Пожежний розрахунок ДСНС на місці. Водяну завісу увімкнено.", VoiceRole.DISPATCH)
                    }
                    EmergencyService.POLICE -> {
                        val pRad = Math.toRadians(v.yaw.toDouble()).toFloat()
                        val ox = v.x - cos(pRad) * (v.type.halfWidth + 1.5f)
                        val oz = v.z + sin(pRad) * (v.type.halfWidth + 1.5f)
                        if (officers.size < 22 && !collidesOutdoorWorld(ox, oz, 0.45f)) {
                            officers.add(
                                PoliceOfficer(
                                    id = nextOfficerId++,
                                    x = ox, y = 0f, z = oz,
                                    yaw = v.yaw,
                                    speed = 4.2f,
                                    homeX = ox, homeZ = oz,
                                    fromVehicleId = v.id,
                                    pursuing = wantedStars > 0,
                                ),
                            )
                        }
                        showBanner("ПАТРУЛЬ 102 прибув на ваш виклик!", 0xFF29A8FFL, 2.6f)
                        phoneCallStatus = "Патруль поліції 102 прибув!"
                        phoneClearTimer = 5f
                        if (sound.enabled) voice.speak("Патруль поліції сто два прибув на ваш виклик.", VoiceRole.DISPATCH)
                    }
                }
            }

            if (service == EmergencyService.FIRE && emergencyFireSprayTimer > 0f) {
                emergencyFireSprayTimer -= dt
                spawnBurst(v.x, 2.3f, v.z, Color.rgb(120, 212, 255), 3)
            }

            emergencyStayTimer -= dt
            if (emergencyStayTimer <= 0f) {
                emergencyVehicleId = null
                emergencyServiceActive = null
                emergencyDeployed = false
            }
        }
    }

    private fun updateBribeStars(dt: Float) {
        val pos = playerPosition()
        val pickDist = if (activeVehicle() != null) 3.8f else 2.7f
        val spots = DymerkaWorldData.bribeStarSpots
        for (star in bribeStars) {
            if (!star.active) {
                star.respawnTimer -= dt
                if (star.respawnTimer <= 0f && spots.isNotEmpty()) {
                    var nextIdx = (star.spotIndex + 1 + (Math.random() * 5).toInt()) % spots.size
                    for (attempt in 0 until 8) {
                        val candidate = (Math.random() * spots.size).toInt().coerceIn(0, spots.lastIndex)
                        var inUse = false
                        for (other in bribeStars) {
                            if (other.active && other.spotIndex == candidate) {
                                inUse = true
                                break
                            }
                        }
                        if (!inUse) {
                            nextIdx = candidate
                            break
                        }
                    }
                    val pt = spots[nextIdx]
                    star.spotIndex = nextIdx
                    star.x = pt.first
                    star.z = pt.second
                    star.active = true
                }
                continue
            }

            if (hypot(star.x - pos.first, star.z - pos.second) <= pickDist) {
                if (wantedStars > 0) {
                    wantedStars = (wantedStars - 1).coerceAtLeast(0)
                    arrestProgress = 0f
                    isBeingArrested = false
                    star.active = false
                    star.respawnTimer = 24f
                    sound.playPickup()
                    spawnBurst(star.x, 1.5f, star.z, Color.rgb(255, 224, 72), 14)
                    if (wantedStars == 0) {
                        peakWantedReached = 0
                        vehicles.removeAll { it.isChaseSpawn && it.id != activeHero.inVehicleId }
                        officers.removeAll { it.fromVehicleId != null }
                        for (v in vehicles) v.officersDeployed = false
                        showBanner("ЗІРКА -1 ★! Розшук повністю знято!", 0xFF22E58BL, 2.6f)
                    } else {
                        showBanner("ЗІРКА ХАБАРЯ! -1 ★ розшуку (залишилось $wantedStars★)", 0xFF29A8FFL, 2.4f)
                    }
                }
            }
        }
    }

    private fun updateNpcs(dt: Float) {
        val curfewNow = isCurfewWindow()
        val pos = playerPosition()
        val driving = activeVehicle()
        val speedAbs = abs(driving?.speed ?: 0f)

        for (npc in npcs) {
            if (curfewNow && !npc.isBanditTaxiDriver) continue
            if (npc.hitFlash > 0f) npc.hitFlash = (npc.hitFlash - dt).coerceAtLeast(0f)
            if (npc.punchTimer > 0f) npc.punchTimer = (npc.punchTimer - dt).coerceAtLeast(0f)
            if (npc.punchCooldown > 0f) npc.punchCooldown = (npc.punchCooldown - dt).coerceAtLeast(0f)

            // Only full physics for NPCs within 260m (always update active bandit boss!)
            val dxP = npc.x - pos.first
            val dzP = npc.z - pos.second
            if (!npc.isBanditTaxiDriver && (abs(dxP) > 260f || abs(dzP) > 260f)) continue

            if (npc.knockdownTimer > 0f) {
                npc.knockdownTimer -= dt
                npc.hopY = (npc.hopY - dt * 2.5f).coerceAtLeast(0f)
                if (npc.knockdownTimer <= 0f) {
                    npc.hp = npc.maxHp
                    npc.panicTimer = if (npc.isAngryOwner) 0f else 5.5f
                    npc.droppedCash = false
                    if (npc.isBanditTaxiDriver) npc.isFleeingBoss = false
                }
                continue
            }

            val distP = hypot(dxP, dzP)
            // Bandit Taxi Driver fleeing phase when hurt badly during the final mission!
            if (npc.isBanditTaxiDriver && npc.bossFromMission && !npc.fleePhaseTriggered &&
                npc.hp <= (npc.maxHp * 0.45f).toInt().coerceAtLeast(3)
            ) {
                npc.fleePhaseTriggered = true
                npc.isFleeingBoss = true
                sound.playAlarm()
                showBanner("БАНДИТ-ТАКСИСТ ТІКАЄ! Наздожени і добий!", 0xFFFFB800L, 3.2f)
                showSubtitle(
                    speaker = "Бандит-таксист",
                    to = activeHero.name,
                    text = "Все, я тікаю! Ти мене ще пошкодуєш!",
                    accentHex = 0xFFFFB800L,
                    duration = 4.2f,
                )
            }

            if (npc.isBanditTaxiDriver && npc.isFleeingBoss && phase == GamePhase.PLAYING && endState == EndState.NONE) {
                val len = distP.coerceAtLeast(0.1f)
                var fx = dxP / len
                var fz = dzP / len
                val fleeSpd = 6.9f
                // Steer around buildings so boss doesn't get stuck on a wall while escaping
                if (collidesWorld(npc.x + fx * fleeSpd * dt, npc.z + fz * fleeSpd * dt, 0.48f)) {
                    val altX = -fz
                    val altZ = fx
                    if (!collidesWorld(npc.x + altX * fleeSpd * dt, npc.z + altZ * fleeSpd * dt, 0.48f)) {
                        fx = altX; fz = altZ
                    } else {
                        fx = -altX; fz = -altZ
                    }
                }
                val nx = (npc.x + fx * fleeSpd * dt).coerceIn(-450f, 450f)
                val nz = (npc.z + fz * fleeSpd * dt).coerceIn(-450f, 450f)
                if (!collidesWorld(nx, npc.z, 0.45f)) npc.x = nx
                if (!collidesWorld(npc.x, nz, 0.45f)) npc.z = nz
                npc.yaw = Math.toDegrees(atan2(fx.toDouble(), fz.toDouble())).toFloat()
                npc.walkPhase += dt * 16f
                npc.hopY = abs(sin(npc.walkPhase)) * 0.16f
                // Still defends himself with golf club if player gets right beside him
                if (distP <= 2.6f && (driving == null || speedAbs < 5.5f) && npc.punchCooldown <= 0f) {
                    npc.punchTimer = 0.34f
                    npc.punchCooldown = 1.05f
                    npc.yaw = Math.toDegrees(atan2((-dxP).toDouble(), (-dzP).toDouble())).toFloat()
                    sound.playGolfSwing()
                    spawnBurst(pos.first, 1.35f, pos.second, Color.rgb(255, 198, 48), 9)
                    applyPlayerDamage(11f)
                    showBanner("УДАР КЛЮЧКОЮ ДЛЯ ГОЛЬФА!", 0xFFFF4757L, 1.4f)
                }
            } else if (npc.hostileTimer > 0f && phase == GamePhase.PLAYING && endState == EndState.NONE && currentInterior == null && trainCarMode == TrainCarMode.NONE) {
                npc.hostileTimer = (npc.hostileTimer - dt).coerceAtLeast(0f)
                val maxChaseDist = if (npc.isBanditTaxiDriver) 180f else 70f
                val stopDist = if (npc.hasGolfClub) 2.2f else 1.75f
                if (distP > stopDist && distP < maxChaseDist) {
                    val toX = -dxP / distP.coerceAtLeast(0.1f)
                    val toZ = -dzP / distP.coerceAtLeast(0.1f)
                    val chaseSpd = if (npc.isBanditTaxiDriver) 5.85f else 5.4f
                    if (!collidesWorld(npc.x + toX * chaseSpd * dt, npc.z, 0.42f)) npc.x += toX * chaseSpd * dt
                    if (!collidesWorld(npc.x, npc.z + toZ * chaseSpd * dt, 0.42f)) npc.z += toZ * chaseSpd * dt
                    npc.yaw = Math.toDegrees(atan2(toX.toDouble(), toZ.toDouble())).toFloat()
                    npc.walkPhase += dt * (if (npc.isBanditTaxiDriver) 14.5f else 13f)
                    npc.hopY = abs(sin(npc.walkPhase)) * 0.12f
                }
                val strikeDist = if (npc.hasGolfClub) 2.85f else 2.45f
                if (distP <= strikeDist && (driving == null || speedAbs < 5.5f) && npc.punchCooldown <= 0f) {
                    npc.punchTimer = if (npc.hasGolfClub) 0.34f else 0.28f
                    npc.punchCooldown = if (npc.hasGolfClub) 0.95f else 1.15f
                    npc.yaw = Math.toDegrees(atan2((-dxP).toDouble(), (-dzP).toDouble())).toFloat()
                    if (npc.hasGolfClub) {
                        sound.playGolfSwing()
                        spawnBurst(pos.first, 1.35f, pos.second, Color.rgb(255, 198, 48), 9)
                        applyPlayerDamage(12f)
                        showBanner("БАНДИТ-ТАКСИСТ вдарив ключкою для гольфа!", 0xFFFF4757L, 1.6f)
                    } else {
                        sound.playPunch()
                        spawnBurst(pos.first, 1.35f, pos.second, Color.rgb(255, 112, 62), 6)
                        applyPlayerDamage(6f)
                        showBanner("Злий водій захищає авто!", 0xFFFF4757L, 1.5f)
                    }
                }
            } else if (npc.panicTimer > 0f) {
                npc.panicTimer -= dt
                val len = distP.coerceAtLeast(0.1f)
                val sx = (dxP / len) * 6.2f
                val sz = (dzP / len) * 6.2f
                val nx = npc.x + sx * dt
                val nz = npc.z + sz * dt
                val canStepX = !collidesWorld(nx, npc.z, 0.4f) &&
                    (!DymerkaWorldData.isOnCarRoad(nx, npc.z, 0.2f) || DymerkaWorldData.isOnZebraCrossing(nx, npc.z))
                val canStepZ = !collidesWorld(npc.x, nz, 0.4f) &&
                    (!DymerkaWorldData.isOnCarRoad(npc.x, nz, 0.2f) || DymerkaWorldData.isOnZebraCrossing(npc.x, nz))
                if (canStepX) npc.x = nx
                if (canStepZ) npc.z = nz
                npc.yaw = Math.toDegrees(atan2(sx.toDouble(), sz.toDouble())).toFloat()
                npc.walkPhase += dt * 15f
                npc.hopY = abs(sin(npc.walkPhase)) * 0.2f
            } else {
                // Pedestrians NEVER wander onto car asphalt unless crossing at a Zebra Crosswalk!
                val move = npc.speed * npc.dir * dt
                if (npc.axisX) {
                    val nx = npc.x + move
                    val roadBlocked = !npc.zebraOnly &&
                        DymerkaWorldData.isOnCarRoad(nx, npc.z, 0.35f) &&
                        !DymerkaWorldData.isOnZebraCrossing(nx, npc.z)
                    if (abs(nx - npc.homeX) <= npc.patrolDist && !roadBlocked && !collidesOutdoorWorld(nx, npc.z, 0.35f)) {
                        npc.x = nx
                    } else {
                        npc.dir *= -1f
                    }
                    npc.yaw = if (npc.dir > 0f) 90f else -90f
                } else {
                    val nz = npc.z + move
                    val roadBlocked = !npc.zebraOnly &&
                        DymerkaWorldData.isOnCarRoad(npc.x, nz, 0.35f) &&
                        !DymerkaWorldData.isOnZebraCrossing(npc.x, nz)
                    if (abs(nz - npc.homeZ) <= npc.patrolDist && !roadBlocked && !collidesOutdoorWorld(npc.x, nz, 0.35f)) {
                        npc.z = nz
                    } else {
                        npc.dir *= -1f
                    }
                    npc.yaw = if (npc.dir > 0f) 0f else 180f
                }
                npc.walkPhase += dt * 6.5f
                npc.hopY = 0f
            }

            if (driving != null && driving.y < 2.2f && distP < 2.3f && speedAbs > 6f && npc.knockdownTimer <= 0f) {
                if (npc.isBanditTaxiDriver) {
                    npc.hp -= if (speedAbs > 18f) 6 else 3
                    npc.hitFlash = 0.2f
                    npc.hopY = 0.65f
                    if (npc.hp <= 0) {
                        npc.knockdownTimer = 18.0f
                        npc.knockedYaw = driving.yaw
                        npc.hostileTimer = 0f
                        npc.isFleeingBoss = false
                        handleBanditDefeated(npc)
                    } else {
                        showBanner("ЗБИВ БАНДИТА! (${npc.hp}/${npc.maxHp} HP)", 0xFFFFB800L, 1.4f)
                    }
                } else {
                    npc.hp = 0
                    npc.knockdownTimer = 5.5f
                    npc.knockedYaw = driving.yaw
                    npc.hostileTimer = 0f
                    npc.hopY = 0.8f
                    if (!npc.droppedCash) {
                        npc.droppedCash = true
                        spawnNpcDrop(npc)
                    }
                }
                spawnBurst(npc.x, 1.2f, npc.z, Color.rgb(255, 224, 92), 8)
                sound.playCarHit()
                if (canPoliceSeePlayer() && bumpCooldown <= 0f) {
                    raiseWantedStar("Поліція бачила наїзд!")
                    bumpCooldown = 2.8f
                }
            }
        }
    }

    private fun updateTrafficAI(dt: Float) {
        val routes = DymerkaWorldData.trafficRoutes
        val busStops = DymerkaWorldData.busStops
        val activeCarjackVid = carjackState?.vehicleId
        val curfewNow = isCurfewWindow()
        for (v in vehicles) {
            if (v.hitShakeTimer > 0f) v.hitShakeTimer = (v.hitShakeTimer - dt).coerceAtLeast(0f)
            if (v.hitFlashTimer > 0f) v.hitFlashTimer = (v.hitFlashTimer - dt).coerceAtLeast(0f)
            if (v.id != activeCarjackVid && v.driverDoorAngle > 0f && !(v.type == VehicleType.MINIBUS && v.busStopWaitTimer > 0f)) {
                v.driverDoorAngle = (v.driverDoorAngle - dt * 115f).coerceAtLeast(0f)
            }
            if (!v.isTrafficAi || v.id == activeHero.inVehicleId) continue
            if (curfewNow && v.id != banditBossVehicleId) {
                v.speed = 0f
                continue
            }

            // Public buses stop cleanly at bus stops along their route, open doors, then continue
            if (v.type == VehicleType.MINIBUS) {
                if (v.busStopCooldown > 0f) {
                    v.busStopCooldown = (v.busStopCooldown - dt).coerceAtLeast(0f)
                }
                if (v.busStopWaitTimer > 0f) {
                    v.busStopWaitTimer = (v.busStopWaitTimer - dt).coerceAtLeast(0f)
                    v.speed = (v.speed - dt * 16f).coerceAtLeast(0f)
                    v.driverDoorAngle = (v.driverDoorAngle + dt * 180f).coerceAtMost(46f)
                    if (v.speed > 0.1f) {
                        val bRad = Math.toRadians(v.yaw.toDouble()).toFloat()
                        val nx = v.x + sin(bRad) * v.speed * dt
                        val nz = v.z + cos(bRad) * v.speed * dt
                        if (!collidesWorld(nx, nz, 1.6f)) {
                            v.x = nx
                            v.z = nz
                        }
                        v.wheelSpin += v.speed * dt * 130f
                    }
                    if (v.busStopWaitTimer <= 0f) {
                        v.busStopCooldown = 12f
                    }
                    continue
                }
            }

            // Reverse escape maneuver whenever an AI driver got blocked or wedged
            if (v.reverseEscapeTimer > 0f) {
                v.reverseEscapeTimer = (v.reverseEscapeTimer - dt).coerceAtLeast(0f)
                v.yaw += v.reverseSteerDir * 68f * dt
                val rRad = Math.toRadians(v.yaw.toDouble()).toFloat()
                val backSpd = -5.6f
                val bx = v.x + sin(rRad) * backSpd * dt
                val bz = v.z + cos(rRad) * backSpd * dt
                if (!collidesWorld(bx, bz, 1.55f)) {
                    v.x = bx
                    v.z = bz
                }
                v.speed = backSpd
                v.wheelSpin += backSpd * dt * 130f
                v.stuckTimer = 0f
                v.prevCheckX = v.x
                v.prevCheckZ = v.z
                continue
            }

            val waypoints = routes[v.aiRouteId % routes.size]
            val (tx, tz) = waypoints[v.aiTargetIndex % waypoints.size]
            val dx = tx - v.x
            val dz = tz - v.z
            val dist = hypot(dx, dz)
            if (dist < 10.5f) {
                v.aiTargetIndex = (v.aiTargetIndex + 1) % waypoints.size
            }
            val baseSpd = when (v.type) {
                VehicleType.MINIBUS -> 9.8f
                VehicleType.SPORT -> 14.5f
                else -> 11.8f
            }
            val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val yawDiff = ((targetYaw - v.yaw + 540f) % 360f) - 180f
            v.steerAngle += ((-yawDiff).coerceIn(-24f, 24f) - v.steerAngle) * (dt * 6f).coerceAtMost(1f)
            v.yaw = lerpAngle(v.yaw, targetYaw, (dt * 3.8f).coerceAtMost(1f))
            val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
            val fx = sin(rad)
            val fz = cos(rad)

            // Check if bus arrived alongside a matching bus stop shelter
            if (v.type == VehicleType.MINIBUS && v.busStopCooldown <= 0f) {
                for (stopIdx in busStops.indices) {
                    if (stopIdx == v.lastBusStopIdx) continue
                    val (sx, sz) = busStops[stopIdx]
                    val ox = sx - v.x
                    val oz = sz - v.z
                    if (abs(ox) > 11f || abs(oz) > 11f) continue
                    val stopDist = hypot(ox, oz)
                    val fwdProj = ox * fx + oz * fz
                    if (stopDist < 10.6f && fwdProj in -2.5f..4.5f) {
                        v.busStopWaitTimer = 4.2f
                        v.lastBusStopIdx = stopIdx
                        if (phase == GamePhase.PLAYING && hypot(v.x - activeHero.x, v.z - activeHero.z) < 38f) {
                            sound.playTrainBrakeHiss()
                        }
                        break
                    }
                }
            }

            // Smart avoidance: follow same-direction moving cars, steer around stopped/parked/oncoming blockers!
            var speedMult = if (abs(yawDiff) > 45f) 0.65f else 1f
            var avoidSteer = 0f
            for (other in vehicles) {
                if (other.id == v.id) continue
                val ox = other.x - v.x
                val oz = other.z - v.z
                if (abs(ox) > 13f || abs(oz) > 13f) continue
                val od = hypot(ox, oz)
                val minSep = v.type.halfWidth + other.type.halfWidth + 0.6f
                if (od < 11.5f && od > 0.1f && ((ox / od) * fx + (oz / od) * fz) > 0.48f) {
                    val oRad = Math.toRadians(other.yaw.toDouble()).toFloat()
                    val sameDir = (sin(oRad) * fx + cos(oRad) * fz) > 0.55f
                    val cross = fx * oz - fz * ox
                    val steerDir = if (cross >= 0f) 1f else -1f
                    if (other.isTrafficAi && sameDir && abs(other.speed) > 2.2f && other.busStopWaitTimer <= 0f) {
                        speedMult = if (od < minSep + 2.2f) 0f else minOf(speedMult, 0.40f)
                        if (od < 6.4f) avoidSteer += steerDir * 0.4f
                    } else {
                        // Stopped car, bus at stop, parked car, or oncoming lane -> steer around!
                        avoidSteer += steerDir * 1.15f
                        speedMult = minOf(speedMult, if (od < minSep + 0.8f) 0.18f else 0.54f)
                    }
                }
            }
            if (speedMult > 0f) {
                for (h in heroes) {
                    if (h.inVehicleId != null) continue
                    val ox = h.x - v.x
                    val oz = h.z - v.z
                    if (abs(ox) > 9f || abs(oz) > 9f) continue
                    val od = hypot(ox, oz)
                    if (od < 7.8f && od > 0.1f && ((ox / od) * fx + (oz / od) * fz) > 0.66f) {
                        speedMult = if (od < 4.4f) 0f else minOf(speedMult, 0.34f)
                        break
                    }
                }
            }
            if (abs(avoidSteer) > 0.01f) {
                v.yaw += avoidSteer.coerceIn(-1.4f, 1.4f) * 72f * dt
            }
            val aRad = Math.toRadians(v.yaw.toDouble()).toFloat()
            val afx = sin(aRad)
            val afz = cos(aRad)

            val targetSpd = baseSpd * speedMult
            v.speed += (targetSpd - v.speed) * (dt * 4.8f).coerceAtMost(1f)
            val spd = v.speed
            val nx = v.x + afx * spd * dt
            val nz = v.z + afz * spd * dt
            if (!collidesWorld(nx, nz, 1.55f)) {
                v.x = nx
                v.z = nz
            } else {
                val leftRad = Math.toRadians((v.yaw + 38f).toDouble()).toFloat()
                val rightRad = Math.toRadians((v.yaw - 38f).toDouble()).toFloat()
                val nudge = maxOf(abs(spd) * dt, 3.2f * dt)
                if (!collidesWorld(v.x + sin(leftRad) * nudge, v.z + cos(leftRad) * nudge, 1.55f)) {
                    v.yaw += 42f
                    v.x += sin(leftRad) * nudge
                    v.z += cos(leftRad) * nudge
                } else if (!collidesWorld(v.x + sin(rightRad) * nudge, v.z + cos(rightRad) * nudge, 1.55f)) {
                    v.yaw -= 42f
                    v.x += sin(rightRad) * nudge
                    v.z += cos(rightRad) * nudge
                } else {
                    v.reverseEscapeTimer = 1.2f
                    v.reverseSteerDir = if ((v.id % 2) == 0) 1f else -1f
                }
            }
            val moved = hypot(v.x - v.prevCheckX, v.z - v.prevCheckZ)
            if (moved > 0.7f) {
                v.prevCheckX = v.x
                v.prevCheckZ = v.z
                v.stuckTimer = 0f
            } else {
                v.stuckTimer += dt
                if (v.stuckTimer > 1.75f) {
                    v.stuckTimer = 0f
                    v.reverseEscapeTimer = 1.25f
                    v.reverseSteerDir = if (((v.id + v.aiTargetIndex) % 2) == 0) 1f else -1f
                }
            }
            v.wheelSpin += spd * dt * 130f
        }
    }

    private fun separateOverlappingVehicles() {
        val count = vehicles.size
        for (i in 0 until count) {
            val a = vehicles[i]
            if (a.y > 2.2f) continue
            for (j in i + 1 until count) {
                val b = vehicles[j]
                if (b.y > 2.2f) continue
                val dx = b.x - a.x
                val dz = b.z - a.z
                if (abs(dx) > 7f || abs(dz) > 7f) continue
                val d = hypot(dx, dz)
                val minD = a.type.halfWidth + b.type.halfWidth + 0.45f
                if (d < minD) {
                    val nx = if (d > 0.01f) dx / d else if ((i % 2) == 0) 1f else 0f
                    val nz = if (d > 0.01f) dz / d else if ((i % 2) == 0) 0f else 1f
                    val push = (minD - d) * 0.52f
                    val aIsPlayer = a.id == activeHero.inVehicleId
                    val bIsPlayer = b.id == activeHero.inVehicleId
                    if (!aIsPlayer && !collidesWorld(a.x - nx * push, a.z - nz * push, 1.4f)) {
                        a.x -= nx * push
                        a.z -= nz * push
                    }
                    if (!bIsPlayer && !collidesWorld(b.x + nx * push, b.z + nz * push, 1.4f)) {
                        b.x += nx * push
                        b.z += nz * push
                    }
                    // Ramming a Bandit Taxi hard also shakes it and forces the bandit out with his golf club!
                    if (aIsPlayer || bIsPlayer) {
                        val playerVeh = if (aIsPlayer) a else b
                        val otherVeh = if (aIsPlayer) b else a
                        if (abs(playerVeh.speed) > 7.5f && bumpCooldown <= 0f) {
                            otherVeh.hitShakeTimer = 0.42f
                            otherVeh.hitFlashTimer = 0.14f
                            sound.playCarHit()
                            spawnBurst((a.x + b.x) * 0.5f, 1.0f, (a.z + b.z) * 0.5f, Color.rgb(255, 198, 52), 10)
                            bumpCooldown = 0.45f
                            if (otherVeh.isBanditTaxi && !otherVeh.driverExited) {
                                val isFinal = activeMission?.type == MissionType.FINAL_BANDIT_TAXI || otherVeh.id == banditBossVehicleId
                                ejectBanditTaxiDriver(otherVeh, fromFinalMission = isFinal)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updatePoliceAI(dt: Float) {
        val pos = playerPosition()
        if (wantedStars > 0 && phase == GamePhase.PLAYING) {
            // Lose stars faster when out of police line of sight!
            val decayRate = if (cachedPoliceCanSee) 0.25f else 1.15f
            wantedCooldown -= dt * decayRate
            sirenTimer -= dt
            if (sirenTimer <= 0f) {
                sirenTimer = (2.6f - wantedStars * 0.25f).coerceAtLeast(1.0f)
                sound.playSirenChirp()
            }
            if (wantedCooldown <= 0f) {
                wantedStars = (wantedStars - 1).coerceAtLeast(0)
                wantedMaxCooldown = 16f
                wantedCooldown = wantedMaxCooldown
                if (wantedStars == 0) {
                    curfewWantedActive = false
                    val reward = peakWantedReached * 180
                    cash += reward
                    score += reward
                    peakWantedReached = 0
                    vehicles.removeAll { it.isChaseSpawn && it.id != activeHero.inVehicleId }
                    showBanner("ВТЕЧА ВДАЛАСЯ! +$reward ₴", 0xFF22E58BL, 2.8f)
                    sound.playMissionComplete()
                }
            }
        }

        for (v in vehicles) {
            val isEnforcer = v.type == VehicleType.POLICE || v.type == VehicleType.SWAT || v.type == VehicleType.APC
            if (!isEnforcer || v.id == activeHero.inVehicleId) continue
            v.sirenPhase += dt * (if (wantedStars > 0) 9f + wantedStars else 3f)

            if (v.reverseEscapeTimer > 0f) {
                v.reverseEscapeTimer = (v.reverseEscapeTimer - dt).coerceAtLeast(0f)
                v.yaw += v.reverseSteerDir * 72f * dt
                val rRad = Math.toRadians(v.yaw.toDouble()).toFloat()
                val bx = v.x - sin(rRad) * 6.2f * dt
                val bz = v.z - cos(rRad) * 6.2f * dt
                if (!collidesWorld(bx, bz, 1.5f)) {
                    v.x = bx
                    v.z = bz
                }
                v.wheelSpin -= 6.2f * dt * 150f
                v.stuckTimer = 0f
                v.prevCheckX = v.x
                v.prevCheckZ = v.z
                continue
            }

            val (tx, tz) = if (wantedStars > 0 && phase == GamePhase.PLAYING) {
                pos.first to pos.second
            } else {
                DymerkaWorldData.patrolWaypoints[v.aiTargetIndex % DymerkaWorldData.patrolWaypoints.size]
            }

            val dx = tx - v.x
            val dz = tz - v.z
            val dist = hypot(dx, dz)

            if ((wantedStars == 0 || phase != GamePhase.PLAYING) && dist < 10f) {
                v.aiTargetIndex = (v.aiTargetIndex + 1) % DymerkaWorldData.patrolWaypoints.size
            }

            val desiredSpeed = when {
                wantedStars > 0 && phase == GamePhase.PLAYING && dist > 11f -> 15.5f + wantedStars * 2.2f
                wantedStars > 0 && phase == GamePhase.PLAYING && dist <= 11f -> 0f
                else -> 11.5f
            }
            val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            v.yaw = lerpAngle(v.yaw, targetYaw, (dt * 3.8f).coerceAtMost(1f))
            val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
            val fx = sin(rad)
            val fz = cos(rad)
            var avoidSteer = 0f
            for (other in vehicles) {
                if (other.id == v.id || other.id == activeHero.inVehicleId) continue
                val ox = other.x - v.x
                val oz = other.z - v.z
                if (abs(ox) > 10f || abs(oz) > 10f) continue
                val od = hypot(ox, oz)
                if (od < 8.5f && od > 0.1f && ((ox / od) * fx + (oz / od) * fz) > 0.45f) {
                    val cross = fx * oz - fz * ox
                    avoidSteer += if (cross >= 0f) 1.1f else -1.1f
                }
            }
            if (abs(avoidSteer) > 0.01f) {
                v.yaw += avoidSteer.coerceIn(-1.4f, 1.4f) * 76f * dt
            }
            val aRad = Math.toRadians(v.yaw.toDouble()).toFloat()
            val nx = v.x + sin(aRad) * desiredSpeed * dt
            val nz = v.z + cos(aRad) * desiredSpeed * dt
            if (desiredSpeed > 0.1f) {
                if (!collidesWorld(nx, v.z, 1.5f)) v.x = nx
                if (!collidesWorld(v.x, nz, 1.5f)) v.z = nz
                val moved = hypot(v.x - v.prevCheckX, v.z - v.prevCheckZ)
                if (moved > 0.6f) {
                    v.prevCheckX = v.x
                    v.prevCheckZ = v.z
                    v.stuckTimer = 0f
                } else {
                    v.stuckTimer += dt
                    if (v.stuckTimer > 1.6f) {
                        v.stuckTimer = 0f
                        v.reverseEscapeTimer = 1.15f
                        v.reverseSteerDir = if ((v.id % 2) == 0) 1f else -1f
                    }
                }
            }
            v.wheelSpin += desiredSpeed * dt * 150f

            // Officers exit patrol cars on foot when close to a wanted player!
            if (
                wantedStars > 0 &&
                phase == GamePhase.PLAYING &&
                !v.officersDeployed &&
                dist < 17f &&
                officers.size < 20
            ) {
                v.officersDeployed = true
                val ox = v.x - cos(rad) * (v.type.halfWidth + 1.4f)
                val oz = v.z + sin(rad) * (v.type.halfWidth + 1.4f)
                val sx = if (!collidesWorld(ox, oz, 0.45f)) ox else v.x + cos(rad) * (v.type.halfWidth + 1.4f)
                val sz = if (!collidesWorld(ox, oz, 0.45f)) oz else v.z - sin(rad) * (v.type.halfWidth + 1.4f)
                officers.add(
                    PoliceOfficer(
                        id = nextOfficerId++,
                        x = sx, y = 0f, z = sz,
                        yaw = targetYaw,
                        speed = 4.6f,
                        homeX = sx, homeZ = sz,
                        fromVehicleId = v.id,
                        pursuing = true,
                        shootCooldown = 1.0f,
                    ),
                )
                if (wantedStars >= 3) {
                    val ox2 = v.x + cos(rad) * (v.type.halfWidth + 1.6f)
                    val oz2 = v.z - sin(rad) * (v.type.halfWidth + 1.6f)
                    if (!collidesWorld(ox2, oz2, 0.45f)) {
                        officers.add(
                            PoliceOfficer(
                                id = nextOfficerId++,
                                x = ox2, y = 0f, z = oz2,
                                yaw = targetYaw,
                                speed = 4.8f,
                                homeX = ox2, homeZ = oz2,
                                fromVehicleId = v.id,
                                pursuing = true,
                                shootCooldown = 1.3f,
                            ),
                        )
                    }
                }
                showBanner("Офіцер вийшов з машини!", 0xFFFF4757L, 1.8f)
                sound.playSirenChirp()
            }
        }
    }

    private fun updateOfficers(dt: Float) {
        val pos = playerPosition()
        val driving = activeVehicle()
        val playerSpeedAbs = abs(driving?.speed ?: 0f)
        var arrestingAny = false

        for (off in officers) {
            if (off.hitFlash > 0f) off.hitFlash = (off.hitFlash - dt).coerceAtLeast(0f)
            if (off.muzzleFlashTimer > 0f) off.muzzleFlashTimer = (off.muzzleFlashTimer - dt).coerceAtLeast(0f)

            val dx = pos.first - off.x
            val dz = pos.second - off.z
            if (abs(dx) > 220f || abs(dz) > 220f) continue
            val dist = hypot(dx, dz)

            if (off.knockdownTimer > 0f) {
                off.knockdownTimer -= dt
                if (off.knockdownTimer <= 0f) {
                    off.hp = 4
                }
                continue
            }

            // Friendly knock-out if player car hits officer at speed
            if (driving != null && dist < 2.2f && playerSpeedAbs > 7.5f) {
                off.knockdownTimer = 4.8f
                off.knockedYaw = driving.yaw
                spawnBurst(off.x, 1.2f, off.z, Color.rgb(120, 198, 255), 8)
                sound.playPunch()
                if (bumpCooldown <= 0f) {
                    raiseWantedStar("Наїзд на поліцію!")
                    bumpCooldown = 2.6f
                }
                continue
            }

            val seesPlayer = hasLineOfSight(off.x, off.z, pos.first, pos.second)
            val shouldChase = wantedStars > 0 && phase == GamePhase.PLAYING && endState == EndState.NONE && dist < 78f && (seesPlayer || dist < 18f)
            off.pursuing = shouldChase

            if (shouldChase) {
                val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                off.yaw = lerpAngle(off.yaw, targetYaw, (dt * 9f).coerceAtMost(1f))

                // Move toward player unless right on top
                if (dist > 1.9f) {
                    val chaseSpd = (3.6f + wantedStars * 0.42f).coerceAtMost(6.2f)
                    val vx = (dx / dist) * chaseSpd
                    val vz = (dz / dist) * chaseSpd
                    if (!collidesWorld(off.x + vx * dt, off.z, 0.42f)) off.x += vx * dt
                    if (!collidesWorld(off.x, off.z + vz * dt, 0.42f)) off.z += vz * dt
                    off.walkPhase += dt * 11f
                }

                // Armed shooting ONLY when officer has line of sight!
                if (wantedStars >= 2 && seesPlayer && dist in 4.2f..24f) {
                    off.shootCooldown -= dt
                    if (off.shootCooldown <= 0f) {
                        off.shootCooldown = (1.85f - wantedStars * 0.16f).coerceAtLeast(0.75f)
                        off.muzzleFlashTimer = 0.14f
                        fireOfficerBullet(off, pos.first, pos.second)
                    }
                }

                // Arrest attempt ONLY when officer sees the player and is close enough!
                val canArrestHere = seesPlayer && dist < 2.9f && (driving == null || playerSpeedAbs < 6.0f) && !activeHero.attachedToTrain
                if (canArrestHere) {
                    arrestingAny = true
                }
            } else {
                // Calm street foot patrol around assigned post
                val move = off.speed * 0.72f * off.dir * dt
                if (off.axisX) {
                    off.x += move
                    off.yaw = if (off.dir > 0f) 90f else -90f
                    if (abs(off.x - off.homeX) > off.patrolDist) off.dir *= -1f
                } else {
                    off.z += move
                    off.yaw = if (off.dir > 0f) 0f else 180f
                    if (abs(off.z - off.homeZ) > off.patrolDist) off.dir *= -1f
                }
                off.walkPhase += dt * 6f
            }
        }

        if (arrestingAny && wantedStars > 0 && endState == EndState.NONE) {
            isBeingArrested = true
            arrestProgress = (arrestProgress + dt * 0.56f).coerceAtMost(1f)
            if (arrestProgress >= 1f) {
                triggerBusted()
            }
        } else {
            isBeingArrested = false
            arrestProgress = (arrestProgress - dt * 0.8f).coerceAtLeast(0f)
        }
    }

    private fun fireOfficerBullet(off: PoliceOfficer, tx: Float, tz: Float) {
        sound.playGunshot()
        val dx = tx - off.x
        val dz = tz - off.z
        val d = hypot(dx, dz).coerceAtLeast(0.1f)
        val spd = 42f
        val startX = off.x + (dx / d) * 0.55f
        val startZ = off.z + (dz / d) * 0.55f
        val spread = (Math.random().toFloat() - 0.5f) * 2.2f
        bullets.add(
            BulletTracer(
                x = startX,
                y = 1.25f,
                z = startZ,
                vx = (dx / d) * spd + spread,
                vy = 0f,
                vz = (dz / d) * spd - spread,
                life = 0.62f,
                maxLife = 0.62f,
            ),
        )
        if (bullets.size > 28) bullets.removeAt(0)
    }

    private fun updateBullets(dt: Float) {
        val pos = playerPosition()
        val hitRadius = if (activeVehicle() != null) 1.65f else 0.95f
        val it = bullets.iterator()
        while (it.hasNext()) {
            val b = it.next()
            b.life -= dt
            if (b.isSnowball) {
                b.vy -= 9.8f * dt
            }
            b.x += b.vx * dt
            b.y += b.vy * dt
            b.z += b.vz * dt
            if (b.life <= 0f || b.y < 0.05f) {
                if (b.isSnowball && b.y < 0.05f) {
                    spawnBurst(b.x, 0.25f, b.z, Color.rgb(245, 250, 255), 8)
                    sound.playSnowballSplash()
                }
                it.remove()
                continue
            }

            if (currentInterior != null) {
                if (collidesInterior(b.x, b.z, 0.08f)) {
                    if (b.isSnowball) {
                        spawnBurst(b.x, b.y, b.z, Color.rgb(245, 250, 255), 7)
                        sound.playSnowballSplash()
                    } else {
                        spawnBurst(b.x, b.y, b.z, Color.rgb(255, 224, 130), 3)
                    }
                    it.remove()
                    continue
                }
                if (b.fromPlayer && currentInterior?.kind == BuildingKind.WEAPON_SHOP) {
                    val hitTarget = rangeTargets.firstOrNull { rt ->
                        hypot(b.x - rt.x, b.z - rt.z) < 0.95f && abs(b.y - rt.y) < 0.95f
                    }
                    if (hitTarget != null) {
                        hitTarget.hitTimer = 0.4f
                        if (b.isSnowball) {
                            score += 10
                            sound.playSnowballSplash()
                            spawnBurst(hitTarget.x, hitTarget.y, hitTarget.z, Color.rgb(245, 250, 255), 10)
                            showBanner("СНІЖКОЮ В МІШЕНЬ! +10 очок", 0xFF7DD3FCL, 1.3f)
                        } else {
                            cash += 25
                            score += 30
                            weaponSkill = (weaponSkill + 2).coerceAtMost(100)
                            sound.playCoin()
                            spawnBurst(hitTarget.x, hitTarget.y, hitTarget.z, Color.rgb(255, 212, 42), 9)
                            showBanner("МІШЕНЬ! +25 ₴ (Навичка $weaponSkill%)", 0xFF22E58BL, 1.4f)
                        }
                        it.remove()
                        continue
                    }
                }
                continue
            }

            if (collidesOutdoorWorld(b.x, b.z, 0.1f)) {
                if (b.isSnowball) {
                    spawnBurst(b.x, b.y.coerceAtLeast(0.4f), b.z, Color.rgb(245, 250, 255), 8)
                    sound.playSnowballSplash()
                } else if (b.isCannon) {
                    spawnBurst(b.x, b.y.coerceAtLeast(1f), b.z, Color.rgb(255, 132, 32), 18)
                    sound.playBump()
                }
                it.remove()
                continue
            }

            if (b.fromPlayer) {
                var hitSomething = false
                for (npc in npcs) {
                    if (npc.knockdownTimer > 0f) continue
                    if (hypot(b.x - npc.x, b.z - npc.z) < (if (b.isSnowball) 1.05f else 0.85f) && b.y < 2.3f) {
                        if (b.isSnowball) {
                            npc.hopY = 0.35f
                            npc.hitFlash = 0.16f
                            npc.panicTimer = 1.6f
                            cash += 10
                            score += 15
                            sound.playSnowballSplash()
                            spawnBurst(npc.x, 1.4f, npc.z, Color.rgb(245, 250, 255), 11)
                            showBanner("СНІЖКОЮ ВЛУЧИВ! +10 ₴", 0xFF7DD3FCL, 1.2f)
                        } else {
                            npc.hp -= b.damage
                            npc.hitFlash = 0.18f
                            spawnBurst(npc.x, 1.3f, npc.z, Color.rgb(255, 198, 62), 6)
                            if (npc.hp <= 0) {
                                npc.knockdownTimer = if (npc.isBanditTaxiDriver) 18.0f else 6f
                                npc.knockedYaw = activeHero.yaw
                                npc.hostileTimer = 0f
                                npc.isFleeingBoss = false
                                if (npc.isBanditTaxiDriver) {
                                    handleBanditDefeated(npc)
                                } else if (!npc.droppedCash) {
                                    npc.droppedCash = true
                                    spawnNpcDrop(npc)
                                }
                            } else {
                                npc.panicTimer = if (npc.isAngryOwner) 0f else 4f
                            }
                            if (canPoliceSeePlayer() && wantedStars == 0) {
                                raiseWantedStar("Стрілянина по людях!")
                            }
                        }
                        hitSomething = true
                        break
                    }
                }
                if (!hitSomething) {
                    for (off in officers) {
                        if (off.knockdownTimer > 0f) continue
                        if (hypot(b.x - off.x, b.z - off.z) < (if (b.isSnowball) 1.05f else 0.9f) && b.y < 2.3f) {
                            if (b.isSnowball) {
                                off.hitFlash = 0.16f
                                score += 20
                                sound.playSnowballSplash()
                                spawnBurst(off.x, 1.45f, off.z, Color.rgb(245, 250, 255), 11)
                                showBanner("Сніжний жарт з поліцією! (+20 очок)", 0xFF7DD3FCL, 1.3f)
                            } else {
                                off.hp -= b.damage
                                off.hitFlash = 0.18f
                                spawnBurst(off.x, 1.3f, off.z, Color.rgb(120, 198, 255), 8)
                                if (off.hp <= 0) {
                                    off.knockdownTimer = 6f
                                    off.knockedYaw = activeHero.yaw
                                    cash += 120
                                    score += 120
                                    showBanner("ПОЛІЦЕЙСЬКОГО НЕЙТРАЛІЗОВАНО! +120 ₴", 0xFFFF4757L, 1.8f)
                                }
                                if (bumpCooldown <= 0f) {
                                    raiseWantedStar("Стрілянина в офіцера!")
                                    bumpCooldown = 2.4f
                                }
                            }
                            hitSomething = true
                            break
                        }
                    }
                }
                if (!hitSomething) {
                    for (veh in vehicles) {
                        if (veh.id == activeHero.inVehicleId) continue
                        if (hypot(b.x - veh.x, b.z - veh.z) < veh.type.halfLength + (if (b.isSnowball) 0.8f else 1.15f) && b.y < 2.6f) {
                            if (b.isSnowball) {
                                sound.playSnowballSplash()
                                spawnBurst(b.x, b.y.coerceAtLeast(0.9f), b.z, Color.rgb(245, 250, 255), 10)
                            } else if (b.isCannon) {
                                veh.hitShakeTimer = 0.55f
                                veh.hitFlashTimer = 0.2f
                                spawnBurst(veh.x, 1.4f, veh.z, Color.rgb(255, 118, 32), 20)
                                sound.playBump()
                                if (veh.isBanditTaxi && !veh.driverExited) {
                                    ejectBanditTaxiDriver(veh, fromFinalMission = (activeMission?.type == MissionType.FINAL_BANDIT_TAXI || veh.id == banditBossVehicleId))
                                } else if (veh.isChaseSpawn) {
                                    cash += 200
                                    score += 200
                                    showBanner("ТАНК: ЦІЛЬ ЗНИЩЕНО! +200 ₴", 0xFFFFB800L, 1.8f)
                                }
                            } else {
                                hitVehicleWithPunch(veh, fromWeapon = true)
                            }
                            hitSomething = true
                            break
                        }
                    }
                }
                if (hitSomething) {
                    it.remove()
                    continue
                }
            } else if (
                phase == GamePhase.PLAYING &&
                endState == EndState.NONE &&
                hypot(b.x - pos.first, b.z - pos.second) < hitRadius
            ) {
                val dmg = if (activeVehicle() != null) 6f else 11f
                applyPlayerDamage(dmg)
                spawnBurst(b.x, 1.2f, b.z, Color.rgb(255, 92, 62), 4)
                it.remove()
            }
        }
    }

    private fun applyPlayerDamage(amount: Float) {
        if (endState != EndState.NONE) return
        damageFlashTimer = 0.25f
        var rem = amount
        if (armor > 0f) {
            val absorbed = minOf(armor, rem * 0.85f)
            armor = (armor - absorbed).coerceAtLeast(0f)
            rem = (rem - absorbed).coerceAtLeast(0f)
        }
        health = (health - rem).coerceAtLeast(0f)
        if (health <= 0f) {
            triggerWasted()
        }
    }

    private fun triggerWasted() {
        if (endState != EndState.NONE) return
        endState = EndState.WASTED
        endTimer = 2.6f
        bankRobbing = false
        arrestProgress = 0f
        isBeingArrested = false
        resetInput()
        sound.playWasted()
        showBanner("ВИ ЗАГИНУЛИ! Доставка в лікарню...", 0xFFFF4757L, 2.5f)
    }

    private fun triggerBusted() {
        if (endState != EndState.NONE) return
        endState = EndState.BUSTED
        endTimer = 2.6f
        bankRobbing = false
        arrestProgress = 0f
        isBeingArrested = false
        resetInput()
        sound.playBusted()
        showBanner("ЗААРЕШТОВАНО! Доставка у відділок...", 0xFF29A8FFL, 2.5f)
    }

    private fun completeRespawn() {
        val wasArrested = endState == EndState.BUSTED
        val fee = if (wasArrested) minOf(cash, 200) else minOf(cash, 150)
        cash -= fee

        currentInterior = null
        inApartmentLobby = false
        interiorNpcs.clear()
        rangeTargets.clear()
        tempRangePistol = false
        activeShop = null
        showPhone = false
        trainCarMode = TrainCarMode.NONE
        showTrainDestinations = false
        trainTransitTimer = 0f
        trainTransitTarget = null
        trainTravelBanner = null
        carjackState = null
        activeTrainStationX = -24f
        trainX = -32f

        // Eject active hero safely from vehicle/train (other heroes keep living their own lives!)
        activeHero.inVehicleId = null
        activeHero.attachedToTrain = false
        activeHero.onTrainRoof = false
        activeHero.vy = 0f
        activeHero.y = 0f
        activeHero.grounded = true
        activeHero.speed = 0f

        val rx = if (wasArrested) DymerkaWorldData.POLICE_SPAWN_X else DymerkaWorldData.HOSPITAL_SPAWN_X
        val rz = if (wasArrested) DymerkaWorldData.POLICE_SPAWN_Z else DymerkaWorldData.HOSPITAL_SPAWN_Z
        activeHero.x = rx
        activeHero.z = rz
        activeHero.yaw = 0f
        lookYaw = 0f
        lookPitch = 2f
        thirdPersonYawOffset = 0f
        snapCompanionCatsToOwners()

        health = 100f
        if (wasArrested) armor = 0f
        wantedStars = 0
        peakWantedReached = 0
        arrestProgress = 0f
        isBeingArrested = false
        curfewWantedActive = false
        if (wasArrested && isCurfewWindow()) {
            // Release in the morning at 05:05 after curfew violation arrest
            gameMinuteOfDay = 305f
            wasCurfewActive = false
            curfewGraceTimer = 0f
        }
        bullets.clear()
        vehicles.removeAll { it.isChaseSpawn }
        officers.removeAll { it.fromVehicleId != null }
        for (v in vehicles) v.officersDeployed = false

        endState = EndState.NONE
        endTimer = 0f
        showBanner(
            if (wasArrested) "Випущено з відділку поліції (-$fee ₴)" else "Виписано з лікарні (-$fee ₴)",
            if (wasArrested) 0xFF29A8FFL else 0xFF22E58BL,
            2.6f,
        )
    }

    private fun updatePickups(dt: Float) {
        val pos = playerPosition()
        for (p in pickups) {
            if (p.collected) {
                p.respawnTimer -= dt
                if (p.respawnTimer <= 0f) p.collected = false
                continue
            }
            val d = hypot(p.x - pos.first, p.z - pos.second)
            if (d < 2.8f) {
                when (p.kind) {
                    PickupKind.HEALTH -> if (health < 100f) {
                        health = (health + 50f).coerceAtMost(100f)
                        p.collected = true
                        p.respawnTimer = 35f
                        sound.playPickup()
                        spawnBurst(p.x, p.y, p.z, Color.rgb(34, 229, 139), 8)
                        showBanner("АПТЕЧКА! +50 Здоров'я", 0xFF22E58BL, 1.8f)
                    }
                    PickupKind.ARMOR -> if (armor < 100f) {
                        armor = (armor + 50f).coerceAtMost(100f)
                        p.collected = true
                        p.respawnTimer = 40f
                        sound.playPickup()
                        spawnBurst(p.x, p.y, p.z, Color.rgb(42, 198, 255), 8)
                        showBanner("БРОНЕЖИЛЕТ! +50 Броні", 0xFF29A8FFL, 1.8f)
                    }
                }
            }
        }
    }

    private fun updateBankRobbery(dt: Float) {
        if (bankCooldown > 0f) bankCooldown = (bankCooldown - dt).coerceAtLeast(0f)
        if (!bankRobbing) return
        val pos = playerPosition()
        val dist = hypot(pos.first - DymerkaWorldData.BANK_ROB_X, pos.second - DymerkaWorldData.BANK_ROB_Z)
        if (dist > 14f) {
            bankRobbing = false
            bankRobTimer = 0f
            showBanner("Пограбування скасовано — ти відійшов від банку!", 0xFFFF4757L, 2.0f)
            return
        }
        bankRobTimer += dt
        if (bankRobTimer >= bankRobDuration) {
            bankRobbing = false
            bankRobTimer = 0f
            bankCooldown = 45f
            cash += DymerkaWorldData.BANK_ROB_REWARD
            score += DymerkaWorldData.BANK_ROB_REWARD
            sound.playMissionComplete()
            spawnBurst(DymerkaWorldData.BANK_ROB_X, 2.0f, DymerkaWorldData.BANK_ROB_Z, Color.rgb(255, 214, 42), 20)
            while (wantedStars < 4) {
                raiseWantedStar("Банк пограбовано!")
            }
            showBanner("БАНК ПОГРАБОВАНО! +${DymerkaWorldData.BANK_ROB_REWARD} ₴!", 0xFFFFB800L, 3.0f)
        }
    }

    private fun updateCoins(dt: Float) {
        val pos = playerPosition()
        for (coin in coins) {
            if (coin.collected) {
                coin.respawnTimer -= dt
                if (coin.respawnTimer <= 0f) coin.collected = false
                continue
            }
            val d = hypot(coin.x - pos.first, coin.z - pos.second)
            if (d < (if (activeVehicle() != null) 3.6f else 2.4f)) {
                coin.collected = true
                coin.respawnTimer = 28f
                cash += 50
                score += 50
                sound.playCoin()
                spawnBurst(coin.x, coin.y, coin.z, Color.rgb(255, 212, 42), 8)
            }
        }
    }

    private fun updateMission(dt: Float) {
        val m = activeMission ?: return
        m.timeLeft -= dt
        if (m.timeLeft <= 0f) {
            activeMission = null
            activeBanditBossId = null
            banditBossVehicleId = null
            showBanner("Час вийшов! Спробуй ще раз", 0xFFFF4757L, 2.5f)
            return
        }

        // Special live-tracking final boss mission against the Bandit Taxi Driver!
        if (m.type == MissionType.FINAL_BANDIT_TAXI) {
            val bossNpc = activeBanditBossId?.let { id -> npcs.find { it.id == id } }
            val bossTaxi = banditBossVehicleId?.let { id -> vehicles.find { it.id == id } }
                ?: vehicles.firstOrNull { it.isBanditTaxi && !it.driverExited }
            if (bossNpc != null && bossNpc.knockdownTimer <= 0f) {
                m.currentIndex = 1
                // Keep beacon locked onto the running/fighting boss
                val updated = m.checkpoints.toMutableList()
                updated[1] = updated[1].copy(x = bossNpc.x, z = bossNpc.z)
                activeMission = m.copy(checkpoints = updated)
            } else if (bossTaxi != null && !bossTaxi.driverExited) {
                val updated = m.checkpoints.toMutableList()
                updated[0] = updated[0].copy(x = bossTaxi.x, z = bossTaxi.z)
                activeMission = m.copy(checkpoints = updated)
                val pos = playerPosition()
                if (hypot(bossTaxi.x - pos.first, bossTaxi.z - pos.second) < 6.5f) {
                    // Getting right next to his taxi in the finale forces him out with the golf club!
                    ejectBanditTaxiDriver(bossTaxi, fromFinalMission = true)
                }
            }
            return
        }

        val target = m.currentTarget ?: return
        val pos = playerPosition()
        if (hypot(target.x - pos.first, target.z - pos.second) < 8.5f) {
            sound.playCoin()
            spawnBurst(target.x, 2f, target.z, Color.rgb(34, 229, 139), 14)
            m.currentIndex++
            if (m.currentIndex >= m.checkpoints.size) {
                completeActiveMission(m)
            } else {
                val next = m.currentTarget
                showBanner("Точка пройдена! Далі: ${next?.label ?: ""}", 0xFFFFB800L, 1.8f)
                if (next != null && next.line.isNotBlank()) {
                    showSubtitle(
                        speaker = next.speaker.ifBlank { activeHero.name },
                        to = null,
                        text = next.line,
                        accentHex = speakerAccentHex(next.speaker),
                        duration = 4.8f,
                    )
                }
            }
        }
    }

    private fun updateGasPad() {
        val v = activeVehicle() ?: return
        for ((gx, gz) in gasPads) {
            val d = hypot(v.x - gx, v.z - gz)
            if (d < DymerkaWorldData.GAS_PAD_RADIUS && gasCooldown <= 0f) {
                v.nitro = 100f
                v.health = 100f
                if (wantedStars > 0) {
                    clearWantedStars()
                    showBanner("АЗС: Нітро повне! Погоню скинуто", 0xFF22E58BL, 2.4f)
                } else {
                    showBanner("АЗС: Нітро заправлено!", 0xFF29A8FFL, 1.8f)
                }
                sound.playUpgrade()
                gasCooldown = 6f
                break
            }
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) {
                it.remove()
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy -= 4f * dt
            if (p.y < 0.08f) p.y = 0.08f
        }
    }

    private fun updateGameplayCamera(dt: Float) {
        if (trainCarMode != TrainCarMode.NONE) {
            val zTrack = DymerkaWorldData.RAIL_Z
            if (trainCarMode == TrainCarMode.DRIVER_CAB) {
                if (cameraMode == CameraMode.FIRST_PERSON) {
                    camX = trainX + 5.2f
                    camY = 2.48f
                    camZ = zTrack
                    val totalYaw = Math.toRadians((90f + thirdPersonYawOffset).toDouble()).toFloat()
                    val pRad = Math.toRadians(lookPitch.coerceIn(-35f, 40f).toDouble()).toFloat()
                    val cosP = cos(pRad)
                    camLookX = camX + sin(totalYaw) * cosP * 25f
                    camLookY = camY + sin(pRad) * 25f
                    camLookZ = camZ + cos(totalYaw) * cosP * 25f
                } else {
                    camX = trainX - 8f
                    camY = 7.4f
                    camZ = zTrack - 14f
                    camLookX = trainX + 12f
                    camLookY = 2.2f
                    camLookZ = zTrack
                }
            } else {
                if (cameraMode == CameraMode.FIRST_PERSON) {
                    camX = trainX - 15.5f
                    camY = 2.30f
                    camZ = zTrack - 0.52f
                    val yRad = Math.toRadians(lookYaw.toDouble()).toFloat()
                    val pRad = Math.toRadians(lookPitch.coerceIn(-35f, 40f).toDouble()).toFloat()
                    val cosP = cos(pRad)
                    camLookX = camX + sin(yRad) * cosP * 22f
                    camLookY = camY + sin(pRad) * 22f
                    camLookZ = camZ + cos(yRad) * cosP * 22f
                } else {
                    camX = trainX - 28f
                    camY = 6.8f
                    camZ = zTrack - 13f
                    camLookX = trainX - 15.5f
                    camLookY = 2.1f
                    camLookZ = zTrack
                }
            }
            return
        }

        val veh = activeVehicle()

        if (cameraMode == CameraMode.FIRST_PERSON) {
            val pRad = Math.toRadians(lookPitch.toDouble()).toFloat()
            if (veh != null) {
                val isBike = veh.type == VehicleType.BICYCLE || veh.type == VehicleType.SCOOTER
                val vRad = Math.toRadians(veh.yaw.toDouble()).toFloat()
                val eyeHeight = if (isBike) {
                    veh.y + 1.92f + (veh.wheelieAngle / 42f) * 0.25f
                } else {
                    veh.y + 0.42f + veh.type.bodyHeight + veh.type.cabinHeight * 0.62f
                }
                camX = veh.x + sin(vRad) * (if (isBike) 0.1f else 0.25f)
                camY = eyeHeight
                camZ = veh.z + cos(vRad) * (if (isBike) 0.1f else 0.25f)

                val totalYaw = Math.toRadians((veh.yaw + thirdPersonYawOffset).toDouble()).toFloat()
                if (abs(veh.speed) > 2f) {
                    thirdPersonYawOffset *= (1f - dt * 2.5f).coerceAtLeast(0f)
                }
                val vehPitchRad = Math.toRadians((lookPitch + veh.wheelieAngle * 0.36f).coerceIn(-42f, 58f).toDouble()).toFloat()
                val cosP = cos(vehPitchRad)
                camLookX = camX + sin(totalYaw) * cosP * 20f
                camLookY = camY + sin(vehPitchRad) * 20f
                camLookZ = camZ + cos(totalYaw) * cosP * 20f
            } else {
                // On-foot true 1st-person eye camera with gentle walk bob
                val bob = if (activeHero.speed > 0.6f && activeHero.grounded) {
                    sin(activeHero.walkPhase * 2f) * 0.06f
                } else 0f
                camX = activeHero.x
                camY = activeHero.y + 1.92f + bob
                camZ = activeHero.z
                val yRad = Math.toRadians(lookYaw.toDouble()).toFloat()
                val cosP = cos(pRad)
                camLookX = camX + sin(yRad) * cosP * 20f
                camLookY = camY + sin(pRad) * 20f
                camLookZ = camZ + cos(yRad) * cosP * 20f
            }
            return
        }

        // Smooth Third-Person Camera (never spins crazily on foot!)
        val targetX: Float
        val targetY: Float
        val targetZ: Float
        val dist: Float
        val yawDeg: Float

        if (veh != null) {
            targetX = veh.x
            targetY = veh.y + 1.55f
            targetZ = veh.z
            dist = 10.6f + (abs(veh.speed) / 38f) * 3.8f
            yawDeg = veh.yaw + 180f + thirdPersonYawOffset
            if (abs(input.cameraYawDelta) < 0.05f && abs(veh.speed) > 3f) {
                thirdPersonYawOffset *= (1f - dt * 1.8f).coerceAtLeast(0f)
            }
        } else {
            targetX = activeHero.x
            targetY = activeHero.y + 1.75f
            targetZ = activeHero.z
            dist = 7.4f
            yawDeg = lookYaw + 180f + thirdPersonYawOffset
        }

        val yRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val pRad = Math.toRadians(thirdPersonPitch.toDouble()).toFloat()
        val horiz = cos(pRad) * dist
        val desiredX = targetX + sin(yRad) * horiz
        val desiredZ = targetZ + cos(yRad) * horiz
        val desiredY = targetY + sin(pRad) * dist

        val smooth = (dt * 9.0f).coerceAtMost(1f)
        camX += (desiredX - camX) * smooth
        camY += (desiredY - camY) * smooth
        camZ += (desiredZ - camZ) * smooth

        camLookX += (targetX - camLookX) * (dt * 14f).coerceAtMost(1f)
        camLookY += (targetY - camLookY) * (dt * 14f).coerceAtMost(1f)
        camLookZ += (targetZ - camLookZ) * (dt * 14f).coerceAtMost(1f)

        if (blastShakeTimer > 0f && blastShakeStrength > 0f) {
            val env = (blastShakeTimer / 0.80f).coerceIn(0f, 1f) * blastShakeStrength * 0.42f
            val sx = sin(worldTime * 54f) * env
            val sy = cos(worldTime * 67f) * env * 0.85f
            val sz = sin(worldTime * 48f + 1.3f) * env
            camX += sx
            camY += sy
            camZ += sz
            camLookX += sx * 0.65f
            camLookY += sy * 0.65f
            camLookZ += sz * 0.65f
        }
    }

    private fun collidesWorld(x: Float, z: Float, radius: Float): Boolean {
        if (currentInterior != null) return collidesInterior(x, z, radius)
        return collidesOutdoorWorld(x, z, radius)
    }

    private fun collidesInterior(x: Float, z: Float, radius: Float): Boolean {
        if (abs(x) > interiorRoomHalfW - radius - 0.1f) return true
        if (abs(z) > interiorRoomHalfD - radius - 0.1f) return true
        val kind = currentInterior?.kind
        // Firing barrier counter inside Weapon Shop range so shooters stand in safe zone
        if (kind == BuildingKind.WEAPON_SHOP && abs(z - (-1.8f)) < 0.55f + radius && x > -4f) {
            return true
        }
        return false
    }

    private fun collidesOutdoorWorld(x: Float, z: Float, radius: Float): Boolean {
        for (b in DymerkaWorldData.buildings) {
            if (!b.isSolid) continue
            // Ultra-fast broadphase reject across 100+ buildings
            if (abs(x - b.x) > b.halfW + radius) continue
            if (abs(z - b.z) > b.halfD + radius) continue
            return true
        }
        if (hypot(x - DymerkaWorldData.CHRISTMAS_TREE_X, z - DymerkaWorldData.CHRISTMAS_TREE_Z) < DymerkaWorldData.CHRISTMAS_TREE_RADIUS + radius * 0.35f) {
            return true
        }
        return false
    }

    private fun hasLineOfSight(ax: Float, az: Float, bx: Float, bz: Float): Boolean {
        val dx = bx - ax
        val dz = bz - az
        val minSegX = minOf(ax, bx)
        val maxSegX = maxOf(ax, bx)
        val minSegZ = minOf(az, bz)
        val maxSegZ = maxOf(az, bz)
        for (b in DymerkaWorldData.buildings) {
            if (!b.isSolid) continue
            if (b.x + b.halfW < minSegX || b.x - b.halfW > maxSegX) continue
            if (b.z + b.halfD < minSegZ || b.z - b.halfD > maxSegZ) continue
            var tMin = 0f
            var tMax = 1f
            if (abs(dx) < 0.0001f) {
                if (ax < b.x - b.halfW || ax > b.x + b.halfW) continue
            } else {
                val ood = 1f / dx
                var t1 = (b.x - b.halfW - ax) * ood
                var t2 = (b.x + b.halfW - ax) * ood
                if (t1 > t2) {
                    val tmp = t1; t1 = t2; t2 = tmp
                }
                tMin = maxOf(tMin, t1)
                tMax = minOf(tMax, t2)
                if (tMin > tMax) continue
            }
            if (abs(dz) < 0.0001f) {
                if (az < b.z - b.halfD || az > b.z + b.halfD) continue
            } else {
                val ood = 1f / dz
                var t1 = (b.z - b.halfD - az) * ood
                var t2 = (b.z + b.halfD - az) * ood
                if (t1 > t2) {
                    val tmp = t1; t1 = t2; t2 = tmp
                }
                tMin = maxOf(tMin, t1)
                tMax = minOf(tMax, t2)
                if (tMin > tMax) continue
            }
            return false
        }
        return true
    }

    private fun canPoliceSeePlayer(maxFootDist: Float = 38f, maxCarDist: Float = 46f): Boolean {
        val pos = playerPosition()
        for (off in officers) {
            if (off.knockdownTimer > 0f) continue
            val dx = pos.first - off.x
            val dz = pos.second - off.z
            if (abs(dx) > maxFootDist || abs(dz) > maxFootDist) continue
            val dist = hypot(dx, dz)
            if (dist > maxFootDist) continue
            val inFront = if (dist < 14f) {
                true
            } else {
                val rad = Math.toRadians(off.yaw.toDouble()).toFloat()
                val fx = sin(rad)
                val fz = cos(rad)
                ((dx / dist) * fx + (dz / dist) * fz) > -0.15f
            }
            if (inFront && hasLineOfSight(off.x, off.z, pos.first, pos.second)) {
                return true
            }
        }
        val activeVid = activeHero.inVehicleId
        for (veh in vehicles) {
            if (veh.id == activeVid) continue
            val isEnforcer = veh.type == VehicleType.POLICE || veh.type == VehicleType.SWAT || veh.type == VehicleType.APC
            if (!isEnforcer) continue
            val dx = pos.first - veh.x
            val dz = pos.second - veh.z
            if (abs(dx) > maxCarDist || abs(dz) > maxCarDist) continue
            val dist = hypot(dx, dz)
            if (dist > maxCarDist) continue
            val inFront = if (dist < 16f) {
                true
            } else {
                val rad = Math.toRadians(veh.yaw.toDouble()).toFloat()
                val fx = sin(rad)
                val fz = cos(rad)
                ((dx / dist) * fx + (dz / dist) * fz) > -0.15f
            }
            if (inFront && hasLineOfSight(veh.x, veh.z, pos.first, pos.second)) {
                return true
            }
        }
        return false
    }

    private fun findNearestVehicle(maxDist: Float): VehicleState? {
        return vehicles
            .map { it to hypot(it.x - activeHero.x, it.z - activeHero.z) }
            .filter { it.second <= maxDist }
            .minByOrNull { it.second }
            ?.first
    }

    private fun findNearbyBuilding(): Building? {
        if (currentInterior != null || activeVehicle() != null || activeHero.attachedToTrain) return null
        var best: Building? = null
        var bestScore = Float.MAX_VALUE
        for (b in DymerkaWorldData.buildings) {
            val door = DymerkaWorldData.doorPosition(b)
            val dDoor = hypot(activeHero.x - door.first, activeHero.z - door.second)
            val dx = maxOf(0f, abs(activeHero.x - b.x) - b.halfW)
            val dz = maxOf(0f, abs(activeHero.z - b.z) - b.halfD)
            val dBox = hypot(dx, dz)
            if (dDoor < 4.8f || dBox < 2.8f) {
                val sc = minOf(dDoor, dBox)
                if (sc < bestScore) {
                    bestScore = sc
                    best = b
                }
            }
        }
        return best
    }

    private fun outdoorPlayerPosition(): Pair<Float, Float> {
        val interior = currentInterior
        if (interior != null) return DymerkaWorldData.doorPosition(interior)
        val v = activeVehicle()
        return if (v != null) v.x to v.z else activeHero.x to activeHero.z
    }

    private fun playerPosition(): Pair<Float, Float> {
        val v = activeVehicle()
        return if (v != null) v.x to v.z else activeHero.x to activeHero.z
    }

    private fun spawnDriftSmoke(v: VehicleState) {
        if (particles.size > 65) return
        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
        val bx = v.x - sin(rad) * (v.type.halfLength * 0.85f)
        val bz = v.z - cos(rad) * (v.type.halfLength * 0.85f)
        particles.add(
            Particle(
                bx, 0.25f, bz,
                (Math.random().toFloat() - 0.5f) * 1.4f,
                1.4f + Math.random().toFloat(),
                (Math.random().toFloat() - 0.5f) * 1.4f,
                0.55f, 0.55f, 0.65f,
                Color.rgb(232, 232, 236),
            ),
        )
    }

    private fun spawnNitroFlame(v: VehicleState) {
        if (particles.size > 65) return
        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
        val bx = v.x - sin(rad) * (v.type.halfLength + 0.2f)
        val bz = v.z - cos(rad) * (v.type.halfLength + 0.2f)
        particles.add(
            Particle(
                bx, 0.45f, bz,
                -sin(rad) * 4f,
                0.4f,
                -cos(rad) * 4f,
                0.28f, 0.28f, 0.52f,
                if (Math.random() > 0.45) Color.rgb(42, 198, 255) else Color.rgb(255, 168, 28),
            ),
        )
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, color: Int, count: Int) {
        repeat(count) {
            if (particles.size > 96) return@repeat
            val a = (Math.random() * 2 * PI).toFloat()
            val s = 2.5f + Math.random().toFloat() * 3.5f
            particles.add(
                Particle(x, y, z, cos(a) * s, 2.5f + Math.random().toFloat() * 3.5f, sin(a) * s, 0.5f, 0.5f, 0.35f, color),
            )
        }
    }

    private fun updateWinterGifts(dt: Float) {
        val pos = playerPosition()
        val pickRadius = if (activeVehicle() != null) 3.8f else 2.8f
        for (gift in winterGifts) {
            if (gift.collected) continue
            if (hypot(gift.x - pos.first, gift.z - pos.second) <= pickRadius) {
                gift.collected = true
                sound.playGiftUnwrap()
                spawnBurst(gift.x, gift.y + 0.6f, gift.z, Color.rgb(255, 214, 54), 16)
                spawnBurst(gift.x, gift.y + 0.9f, gift.z, Color.rgb(52, 224, 152), 12)
                val roll = (gift.id + cash) % 4
                val rewardMsg = when (roll) {
                    0 -> {
                        val bonus = 200 + ((gift.id * 35) % 151)
                        cash += bonus
                        score += bonus
                        "+$bonus ₴"
                    }
                    1 -> {
                        powerBankCount += 1
                        phoneBattery = (phoneBattery + 30f).coerceAtMost(100f)
                        lowBatteryWarned = phoneBattery <= 15f
                        deadBatteryWarned = false
                        score += 120
                        "+1 Павербанк + 30% заряду"
                    }
                    2 -> {
                        armor = (armor + 35f).coerceAtMost(100f)
                        health = (health + 25f).coerceAtMost(100f)
                        score += 120
                        "+35 Броні + 25 HP"
                    }
                    else -> {
                        shawarmaCount += 1
                        cash += 150
                        score += 160
                        "+1 Шаурма + 150 ₴"
                    }
                }
                val collected = winterGifts.count { it.collected }
                val total = winterGifts.size
                if (collected == total && total > 0) {
                    cash += 500
                    score += 500
                    showBanner("ВСІ ЗИМОВІ ПОДАРУНКИ ЗІБРАНО ($collected/$total)! +500 ₴ БОНУС!", 0xFFFFD42AL, 3.6f)
                } else {
                    showBanner("ЗИМОВИЙ ПОДАРУНОК ($collected/$total): $rewardMsg!", 0xFF34E098L, 2.8f)
                }
            }
        }
    }

    private val airdropSpots = listOf(
        Pair(-38f, -14f),
        Pair(42f, 18f),
        Pair(18f, -54f),
        Pair(-46f, 48f),
        Pair(58f, -44f),
        Pair(-12f, 64f),
    )

    private fun updateGoldenAirdrop(dt: Float) {
        val current = goldenAirdrop
        if (current == null) {
            airdropSpawnTimer -= dt
            if (airdropSpawnTimer <= 0f) {
                airdropSpawnTimer = 95f
                val startIdx = ((nextAirdropId * 7 + cash).coerceAtLeast(0)) % airdropSpots.size
                var chosen = Pair(2f, -14f)
                for (offset in airdropSpots.indices) {
                    val candidate = airdropSpots[(startIdx + offset) % airdropSpots.size]
                    if (!collidesOutdoorWorld(candidate.first, candidate.second, 2.2f)) {
                        chosen = candidate
                        break
                    }
                }
                val floorY = DymerkaWorldData.platformHeightAt(chosen.first, chosen.second)
                goldenAirdrop = GoldenAirdrop(
                    id = nextAirdropId++,
                    x = chosen.first,
                    y = floorY + 58f,
                    z = chosen.second,
                    landed = false,
                    life = 95f,
                    rewardCash = 750,
                )
                showBanner("ЗОЛОТИЙ АЙРДРОП НА ПАРАШУТІ! Встигни першим!", 0xFFFFD42AL, 3.6f)
                sound.playCoin()
            }
            return
        }

        current.pulsePhase += dt * 4f
        val floorY = DymerkaWorldData.platformHeightAt(current.x, current.z)
        if (!current.landed) {
            current.y = (current.y - 6.8f * dt).coerceAtLeast(floorY + 0.85f)
            if (current.y <= floorY + 0.88f) {
                current.landed = true
                current.y = floorY + 0.85f
                spawnBurst(current.x, floorY + 0.9f, current.z, Color.rgb(255, 214, 48), 18)
                spawnBurst(current.x, floorY + 1.1f, current.z, Color.rgb(46, 213, 115), 12)
                sound.playLand()
            }
        } else {
            current.y = floorY + 0.85f + sin(current.pulsePhase) * 0.14f
        }

        current.life -= dt
        val pos = playerPosition()
        val pickR = if (activeVehicle() != null) 4.8f else 3.6f
        if (current.landed && hypot(current.x - pos.first, current.z - pos.second) <= pickR) {
            cash += current.rewardCash
            score += 450
            armor = (armor + 60f).coerceAtMost(100f)
            health = 100f
            powerBankCount += 1
            phoneBattery = 100f
            lowBatteryWarned = false
            deadBatteryWarned = false
            ammo += 25
            spawnBurst(current.x, floorY + 1.0f, current.z, Color.rgb(255, 214, 48), 24)
            spawnBurst(current.x, floorY + 1.2f, current.z, Color.rgb(46, 213, 115), 18)
            sound.playGiftUnwrap()
            launchFestiveFireworks(current.x, current.z)
            showBanner("АЙРДРОП ЗАБРАНО! +${current.rewardCash} ₴, Броня, Павербанк і Салют!", 0xFF2ED573L, 4.0f)
            goldenAirdrop = null
            airdropSpawnTimer = 85f
            return
        }

        if (current.life <= 0f) {
            goldenAirdrop = null
            airdropSpawnTimer = 70f
        }
    }

    fun launchFestiveFireworks(originX: Float? = null, originZ: Float? = null) = synchronized(lock) {
        if (fireworkCooldown > 0f && originX == null) {
            showBanner("Салют готується... (${fireworkCooldown.toInt()} с)", 0xFFFFB800L, 1.5f)
            return@synchronized
        }
        val pos = outdoorPlayerPosition()
        val bx = originX ?: pos.first
        val bz = originZ ?: pos.second
        val palette = intArrayOf(
            Color.rgb(255, 78, 98),
            Color.rgb(54, 224, 152),
            Color.rgb(62, 198, 255),
            Color.rgb(255, 214, 52),
            Color.rgb(198, 118, 255),
        )
        for (i in 0 until 5) {
            val ang = (i * 1.25f) + Math.random().toFloat() * 0.45f
            val spreadR = 4.5f + i * 1.6f
            fireworkRockets.add(
                FireworkRocket(
                    id = nextFireworkId++,
                    x = bx + cos(ang) * spreadR,
                    y = 1.2f,
                    z = bz + sin(ang) * spreadR,
                    vx = (Math.random().toFloat() - 0.5f) * 4.2f,
                    vy = 21f + Math.random().toFloat() * 7.5f,
                    vz = (Math.random().toFloat() - 0.5f) * 4.2f,
                    fuse = 1.05f + i * 0.16f,
                    color = palette[i % palette.size],
                ),
            )
        }
        if (originX == null) {
            fireworkCooldown = 8f
            score += 40
            showBanner("СВЯТКОВИЙ САЛЮТ У ВЕЛИКІЙ ДИМЕРЦІ!", 0xFFFFD42AL, 2.5f)
        }
        sound.playFireworkLaunch()
    }

    private fun spawnFireworkBurstParticles(x: Float, y: Float, z: Float, primaryColor: Int) {
        val secondary = Color.rgb(255, 240, 148)
        repeat(24) { idx ->
            if (particles.size > 110) return@repeat
            val theta = (Math.random() * 2.0 * PI).toFloat()
            val phi = ((Math.random() - 0.35) * PI).toFloat()
            val spd = 6.5f + Math.random().toFloat() * 8.5f
            val vx = cos(theta) * cos(phi) * spd
            val vy = sin(phi) * spd + 3.2f
            val vz = sin(theta) * cos(phi) * spd
            val col = if (idx % 3 == 0) secondary else primaryColor
            particles.add(
                Particle(x, y, z, vx, vy, vz, 0.95f, 0.95f, 0.55f, col),
            )
        }
    }

    private fun updateFireworks(dt: Float) {
        val minutes = ((gameMinuteOfDay.toInt() % 1440) + 1440) % 1440
        val isFestiveEvening = minutes >= 1080 || minutes < 60
        if (phase == GamePhase.PLAYING && isFestiveEvening && airAlertLevel == AirAlertLevel.NONE) {
            autoFireworkTimer -= dt
            if (autoFireworkTimer <= 0f) {
                autoFireworkTimer = 26f + Math.random().toFloat() * 14f
                launchFestiveFireworks(DymerkaWorldData.CHRISTMAS_TREE_X, DymerkaWorldData.CHRISTMAS_TREE_Z)
            }
        }
        val it = fireworkRockets.iterator()
        while (it.hasNext()) {
            val fw = it.next()
            fw.fuse -= dt
            fw.vy -= 5.2f * dt
            fw.x += fw.vx * dt
            fw.y += fw.vy * dt
            fw.z += fw.vz * dt
            if (particles.size < 95 && Math.random() < 0.45) {
                particles.add(
                    Particle(fw.x, fw.y - 0.3f, fw.z, 0f, -1.2f, 0f, 0.25f, 0.25f, 0.28f, Color.rgb(255, 224, 130)),
                )
            }
            if (fw.fuse <= 0f || fw.vy <= 0.5f) {
                spawnFireworkBurstParticles(fw.x, fw.y, fw.z, fw.color)
                skyFlashIntensity = maxOf(skyFlashIntensity, 0.45f)
                sound.playFireworkBurst()
                it.remove()
            }
        }
    }

    private fun lerpAngle(from: Float, to: Float, t: Float): Float {
        var diff = (to - from) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return from + diff * t
    }

    fun buildHudSnapshot(): GameHudState = synchronized(lock) {
        val totalMins = (gameMinuteOfDay.toInt() % 1440 + 1440) % 1440
        val tHours = totalMins / 60
        val tMins = totalMins % 60
        val timeFmt = String.format("%02d:%02d", tHours, tMins)

        val pos = outdoorPlayerPosition()
        val v = activeVehicle()
        val nearestVeh = if (v == null && currentInterior == null) findNearestVehicle(7.5f) else null
        val landmark = DymerkaWorldData.landmarks.minByOrNull {
            hypot(it.x - pos.first, it.z - pos.second)
        }?.name ?: "Велика Димерка"

        val startMission = if (activeMission == null && currentInterior == null) {
            DymerkaWorldData.missionStarts.firstOrNull {
                hypot(it.x - pos.first, it.z - pos.second) < 12f
            }
        } else null

        val nearbyB = findNearbyBuilding()
        val canEnterLabel = if (nearbyB != null && DymerkaWorldData.isBuildingEnterable(nearbyB.kind)) nearbyB.label else null
        val lockedHint = if (nearbyB != null && !DymerkaWorldData.isBuildingEnterable(nearbyB.kind)) "${nearbyB.label}: зачинено" else null
        val nearExit = currentInterior != null && activeHero.z >= interiorRoomHalfD - 4.2f
        val shopKindHere = currentInterior?.let { DymerkaWorldData.shopKindForBuilding(it.kind) }

        val curfewNow = isCurfewWindow()
        val blips = buildList(staticRadarBlips.size + 48) {
            addAll(staticRadarBlips)
            add(RadarBlip(trainX - 20f, DymerkaWorldData.RAIL_Z, BlipKind.TRAIN, Color.rgb(180, 224, 255)))
            for (cat in cats) {
                val owner = companionOwnerFor(cat)
                if (owner != null) {
                    if (owner.inVehicleId == null && !owner.attachedToTrain && (!curfewNow || !owner.atHome)) {
                        val catCol = if (cat.ownerHeroId == 0) Color.rgb(255, 146, 42) else Color.rgb(212, 220, 236)
                        add(RadarBlip(cat.x, cat.z, BlipKind.CAT, catCol))
                    }
                } else if (!curfewNow && cat.visibleTimer > 0f && abs(cat.x - pos.first) < 95f && abs(cat.z - pos.second) < 95f) {
                    add(RadarBlip(cat.x, cat.z, BlipKind.CAT, Color.rgb(255, 178, 72)))
                }
            }
            for (p in pickups) {
                if (!p.collected) {
                    add(
                        RadarBlip(
                            p.x, p.z,
                            if (p.kind == PickupKind.HEALTH) BlipKind.HEALTH else BlipKind.ARMOR,
                            if (p.kind == PickupKind.HEALTH) Color.rgb(34, 229, 139) else Color.rgb(42, 198, 255),
                        ),
                    )
                }
            }
            for (buddy in buddyHeroes) {
                val col = when (buddy.id) {
                    0 -> Color.rgb(255, 184, 0)
                    1 -> Color.rgb(255, 94, 108)
                    else -> Color.rgb(255, 126, 182)
                }
                add(RadarBlip(buddy.x, buddy.z, BlipKind.BUDDY, col))
            }
            for (npc in npcs) {
                if (npc.isBanditTaxiDriver && npc.knockdownTimer <= 0f) {
                    add(RadarBlip(npc.x, npc.z, BlipKind.BANDIT, Color.rgb(255, 48, 62)))
                } else if (!curfewNow && abs(npc.x - pos.first) < 95f && abs(npc.z - pos.second) < 95f) {
                    add(RadarBlip(npc.x, npc.z, BlipKind.NPC, Color.rgb(188, 200, 220)))
                }
            }
            for (off in officers) {
                if (off.knockdownTimer <= 0f && abs(off.x - pos.first) < 110f && abs(off.z - pos.second) < 110f) {
                    add(RadarBlip(off.x, off.z, BlipKind.POLICE, Color.rgb(52, 128, 255)))
                }
            }
            for (veh in vehicles) {
                if (veh.id == v?.id) continue
                val isEnforcer = veh.type == VehicleType.POLICE || veh.type == VehicleType.SWAT || veh.type == VehicleType.APC
                if (veh.isBanditTaxi && !veh.driverExited) {
                    add(RadarBlip(veh.x, veh.z, BlipKind.BANDIT, Color.rgb(255, 76, 36)))
                } else if (isEnforcer) {
                    add(RadarBlip(veh.x, veh.z, BlipKind.POLICE, Color.rgb(255, 71, 87)))
                } else if (!curfewNow || !veh.isTrafficAi) {
                    add(RadarBlip(veh.x, veh.z, BlipKind.VEHICLE, Color.rgb(220, 228, 240)))
                }
            }
            for (c in coins) {
                if (!c.collected) {
                    add(RadarBlip(c.x, c.z, BlipKind.COIN, Color.rgb(255, 212, 42)))
                }
            }
            for (gift in winterGifts) {
                if (!gift.collected && abs(gift.x - pos.first) < 260f && abs(gift.z - pos.second) < 260f) {
                    add(RadarBlip(gift.x, gift.z, BlipKind.GIFT, Color.rgb(52, 232, 162)))
                }
            }
            goldenAirdrop?.let { drop ->
                add(RadarBlip(drop.x, drop.z, BlipKind.AIRDROP, Color.rgb(255, 214, 48)))
            }
            for (star in bribeStars) {
                if (star.active) {
                    add(RadarBlip(star.x, star.z, BlipKind.BRIBE_STAR, Color.rgb(255, 232, 64)))
                }
            }
            val m = activeMission
            val target = m?.currentTarget
            if (target != null) {
                add(RadarBlip(target.x, target.z, BlipKind.MISSION, Color.rgb(255, 184, 0)))
            }
        }

        val camFwdYaw = Math.toDegrees(atan2((camLookX - camX).toDouble(), (camLookZ - camZ).toDouble())).toFloat()
        var npcInPunchRange = false
        if (currentInterior == null && v == null && !activeHero.attachedToTrain) {
            if (!curfewNow) {
                for (npc in npcs) {
                    if (npc.knockdownTimer <= 0f && abs(npc.x - activeHero.x) <= 3.8f && abs(npc.z - activeHero.z) <= 3.8f &&
                        hypot(npc.x - activeHero.x, npc.z - activeHero.z) <= 3.8f
                    ) {
                        npcInPunchRange = true
                        break
                    }
                }
            }
            if (!npcInPunchRange) {
                for (off in officers) {
                    if (off.knockdownTimer <= 0f && abs(off.x - activeHero.x) <= 3.8f && abs(off.z - activeHero.z) <= 3.8f &&
                        hypot(off.x - activeHero.x, off.z - activeHero.z) <= 3.8f
                    ) {
                        npcInPunchRange = true
                        break
                    }
                }
            }
            if (!npcInPunchRange) {
                for (veh in vehicles) {
                    if (abs(veh.x - activeHero.x) <= 4.6f && abs(veh.z - activeHero.z) <= 4.6f) {
                        val reach = veh.type.halfLength + 1.85f
                        if (hypot(veh.x - activeHero.x, veh.z - activeHero.z) <= reach) {
                            npcInPunchRange = true
                            break
                        }
                    }
                }
            }
        }
        val distToBank = hypot(pos.first - DymerkaWorldData.BANK_ROB_X, pos.second - DymerkaWorldData.BANK_ROB_Z)
        val distToSave = hypot(pos.first - DymerkaWorldData.SAVE_X, pos.second - DymerkaWorldData.SAVE_Z)
        val everyHeroHome = heroes.all { h ->
            if (h.id == activeHeroId) currentInterior?.kind == BuildingKind.HOME else h.atHome
        }

        val mpMembers = multiplayerPlayers.map {
            MultiplayerMemberSnapshot(it.id, it.nickname, it.assignedHeroId, it.isHost, it.uid)
        }

        GameHudState(
            phase = phase,
            timeOfDay = timeOfDay,
            timeFormatted = timeFmt,
            playerNickname = playerNickname,
            nicknameError = nicknameError,
            isOnlineMode = isOnlineMode,
            multiplayerRoomCode = multiplayerRoomCode,
            multiplayerIsHost = multiplayerIsHost,
            multiplayerJoinError = multiplayerJoinError,
            multiplayerMembers = mpMembers,
            trainPassengerCount = trainPassengerCount,
            saveSlots = cachedSaveSlots,
            cameraMode = cameraMode,
            activeHeroId = activeHeroId,
            hero1Name = heroes[0].name,
            hero2Name = heroes[1].name,
            hero3Name = heroes[2].name,
            hero4Name = heroes[3].name,
            activePetName = if (activeHeroId == 0 || activeHeroId == 3) "Мажор" else "Фелікс",
            activePetIsBlack = activeHeroId == 1 || activeHeroId == 2,
            cash = cash,
            score = score,
            health = health.toInt().coerceIn(0, 100),
            armor = armor.toInt().coerceIn(0, 100),
            shawarmaCount = shawarmaCount,
            winterTeaCount = winterTeaCount,
            snackCount = snackCount,
            powerBankCount = powerBankCount,
            phoneBattery = phoneBattery.toInt().coerceIn(0, 100),
            isPhoneCharging = currentInterior?.kind == BuildingKind.HOME && phoneBattery < 100f,
            phoneDead = phoneBattery <= 0.1f,
            fastChargerOwned = fastChargerOwned,
            batterySaverOwned = batterySaverOwned,
            hdCameraLensOwned = hdCameraLensOwned,
            wirelessEarbudsOwned = wirelessEarbudsOwned,
            endState = endState,
            endTimerSec = endTimer.toInt().coerceAtLeast(0),
            wantedStars = wantedStars,
            wantedCooldownProgress = if (wantedStars > 0) (wantedCooldown / wantedMaxCooldown).coerceIn(0f, 1f) else 0f,
            policeCanSeePlayer = cachedPoliceCanSee,
            isBeingArrested = isBeingArrested,
            arrestProgress = arrestProgress.coerceIn(0f, 1f),
            canRobBank = currentInterior == null && !bankRobbing && bankCooldown <= 0f && distToBank <= DymerkaWorldData.BANK_ROB_RADIUS,
            bankRobbing = bankRobbing,
            bankRobProgress = (bankRobTimer / bankRobDuration).coerceIn(0f, 1f),
            bankCooldownSec = bankCooldown.toInt().coerceAtLeast(0),
            canSaveAtPoint = currentInterior?.kind == BuildingKind.HOME || (currentInterior == null && distToSave <= 7.5f),
            hasSavedGame = cachedHasSavedGame,
            showMap = showMap,
            showPhone = showPhone,
            phoneCallStatus = phoneCallStatus,
            activeShop = activeShop,
            inInteriorName = if (inApartmentLobby) "${currentInterior?.label ?: "Будинок"} • Під'їзд" else currentInterior?.label,
            inInteriorKind = currentInterior?.kind,
            inApartmentLobby = inApartmentLobby,
            nearApartmentFlatDoor = inApartmentLobby && activeHero.z <= -interiorRoomHalfD + 4.2f,
            canEnterBuildingLabel = canEnterLabel,
            lockedBuildingHint = lockedHint,
            nearExitDoor = nearExit,
            canOpenShopKind = shopKindHere,
            activeWeapon = activeWeapon,
            ownedWeapons = ownedWeapons.toSet(),
            ammo = ammo,
            weaponSkill = weaponSkill,
            subtitleSpeaker = subtitleSpeaker,
            subtitleTo = subtitleTo,
            subtitleText = subtitleText,
            subtitleAccentHex = subtitleAccentHex,
            radioStation = radio.station,
            radioTitle = radio.station.titleUk,
            radioFreq = radio.station.freqLabel,
            radioStatus = radio.statusLabel,
            radioEverywhere = radio.playEverywhere,
            speedKmh = ((abs(v?.speed ?: (if (activeHero.attachedToTrain) 15.5f else 0f)) * 3.8f).toInt()),
            nitroPercent = (v?.nitro ?: 100f) / 100f,
            inVehicle = v != null,
            isBicycleOrScooter = v != null && (v.type == VehicleType.BICYCLE || v.type == VehicleType.SCOOTER),
            isAircraft = v != null && (v.type == VehicleType.HELICOPTER || v.type == VehicleType.AIRPLANE),
            isTank = v != null && v.type == VehicleType.TANK,
            altitudeMeters = ((v?.y ?: 0f) * 1f).toInt(),
            isWheelieActive = v != null && v.wheelieAngle > 16f,
            wheelieComboCash = wheelieComboCash,
            canGrabTrain = currentInterior == null && isNearTrain(),
            canBoardTrain = isNearTrainDoors(),
            isOnTrain = activeHero.attachedToTrain,
            trainMode = trainCarMode,
            trainSpeedKmh = (abs(trainSpeed) * 3.8f).toInt(),
            trainAtStationName = nearestStoppedStationName(),
            showTrainDestinations = showTrainDestinations,
            trainTravelBanner = trainTravelBanner,
            currentCityName = DymerkaWorldData.cityName(pos.first, pos.second),
            isCarjacking = carjackState != null,
            trainBonusCash = trainBonusCash,
            nearbyNpcInPunchRange = npcInPunchRange,
            currentVehicleName = v?.type?.displayName ?: "",
            canEnterVehicle = nearestVeh != null && !activeHero.attachedToTrain && currentInterior == null && trainCarMode == TrainCarMode.NONE && carjackState == null,
            nearbyVehicleName = nearestVeh?.type?.displayName ?: "",
            nearestLandmark = currentInterior?.label ?: landmark,
            districtLabel = DymerkaWorldData.districtName(pos.first, pos.second),
            activeMissionTitle = activeMission?.title,
            activeMissionStep = activeMission?.let {
                "${it.currentIndex + 1}/${it.checkpoints.size} • ${it.currentTarget?.label ?: ""}"
            },
            activeMissionTimeLeft = (activeMission?.timeLeft ?: 0f).toInt(),
            canStartMissionLabel = startMission?.label,
            canStartMissionReward = startMission?.reward ?: 0,
            bannerText = bannerText,
            bannerColorHex = bannerColorHex,
            soundEnabled = sound.enabled,
            showGarage = showGarage,
            speedUpgradeLevel = speedUpgradeLevel,
            nitroUpgradeLevel = nitroUpgradeLevel,
            unlockedVehicles = unlockedVehicles.toSet(),
            playerX = pos.first,
            playerZ = pos.second,
            playerYaw = v?.yaw ?: activeHero.yaw,
            camYaw = camFwdYaw,
            airAlertLevel = airAlertLevel,
            airAlertSecondsLeft = airAlertTimer.toInt().coerceAtLeast(0),
            airAlertSinceLabel = airAlertSinceLabel,
            isCurfew = curfewNow,
            curfewSafeAtHome = currentInterior?.kind == BuildingKind.HOME,
            curfewGraceSec = curfewGraceTimer.toInt().coerceAtLeast(0),
            curfewSpeedScale = when {
                !curfewNow -> 1f
                currentInterior?.kind == BuildingKind.HOME -> 8f
                else -> 4.5f
            },
            ppoInterceptCount = ppoInterceptCount,
            collectedGiftsCount = winterGifts.count { it.collected },
            totalGiftsCount = winterGifts.size,
            fireworkCooldownSec = fireworkCooldown.toInt().coerceAtLeast(0),
            driftComboMultiplier = driftComboMultiplier,
            driftComboCash = driftComboCash,
            airdropActive = goldenAirdrop != null,
            airdropDistanceM = goldenAirdrop?.let { hypot(it.x - pos.first, it.z - pos.second).toInt() } ?: 0,
            ultraGraphicsEnabled = ultraGraphicsEnabled,
            banditBossHpPercent = activeBanditBossId
                ?.let { id -> npcs.find { it.id == id && it.knockdownTimer <= 0f } }
                ?.let { (it.hp.toFloat() / it.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
            banditBossFleeing = activeBanditBossId
                ?.let { id -> npcs.find { it.id == id && it.knockdownTimer <= 0f } }
                ?.isFleeingBoss == true,
            completedMissionsCount = completedMissions.size,
            totalMissionsCount = MissionType.entries.size,
            campaignCompleted = campaignCompleted,
            showBohdanivkaFinale = showBohdanivkaFinale,
            allHeroesHome = everyHeroHome,
            radarBlips = blips,
        )
    }

    class RenderFrameSnapshot {
        val particles = ArrayList<Particle>(128)
        val vehicles = ArrayList<VehicleState>(48)
        val heroes = ArrayList<HeroState>(4)
        val npcs = ArrayList<NpcPedestrian>(64)
        val officers = ArrayList<PoliceOfficer>(32)
        val cats = ArrayList<CatEntity>(12)
        val interiorNpcs = ArrayList<InteriorNpc>(16)
        val rangeTargets = ArrayList<RangeTarget>(8)
        val pickups = ArrayList<PickupItem>(24)
        val droppedLoot = ArrayList<DroppedLoot>(32)
        val bullets = ArrayList<BulletTracer>(32)
        val coins = ArrayList<CoinProp>(48)
        val winterGifts = ArrayList<WinterGiftProp>(24)
        val fireworkRockets = ArrayList<FireworkRocket>(12)
        var goldenAirdrop: GoldenAirdrop? = null
        val bribeStars = ArrayList<PoliceBribeStar>(6)
        val airThreats = ArrayList<AirThreat>(8)
        val interceptors = ArrayList<InterceptorMissile>(8)
        val skyExplosions = ArrayList<SkyExplosion>(8)
    }

    fun fillRenderSnapshot(out: RenderFrameSnapshot, camX: Float, camZ: Float) = synchronized(lock) {
        val curfewNow = isCurfewWindow()
        out.particles.clear()
        for (p in particles) {
            if (abs(p.x - camX) <= 180f && abs(p.z - camZ) <= 180f) out.particles.add(p.copy())
        }
        out.vehicles.clear()
        for (v in vehicles) {
            // During curfew (01:00–05:00), hide civilian traffic cars so only police cruisers patrol empty streets!
            if (curfewNow && v.isTrafficAi && v.id != activeHero.inVehicleId) continue
            if (abs(v.x - camX) <= 235f && abs(v.z - camZ) <= 235f) out.vehicles.add(v.copy())
        }
        out.heroes.clear()
        for (h in heroes) out.heroes.add(h.copy())

        out.npcs.clear()
        if (!curfewNow) {
            for (n in npcs) {
                if (abs(n.x - camX) <= 165f && abs(n.z - camZ) <= 165f) out.npcs.add(n.copy())
            }
        }
        out.officers.clear()
        for (o in officers) {
            if (abs(o.x - camX) <= 180f && abs(o.z - camZ) <= 180f) out.officers.add(o.copy())
        }
        out.cats.clear()
        for (cat in cats) {
            val owner = companionOwnerFor(cat)
            val show = if (owner != null) {
                owner.inVehicleId == null && !owner.attachedToTrain &&
                    (!owner.atHome || currentInterior?.kind == BuildingKind.HOME) &&
                    (currentInterior == null || owner.id == activeHeroId || currentInterior?.kind == BuildingKind.HOME)
            } else {
                !curfewNow && currentInterior == null && cat.visibleTimer > 0f
            }
            if (show && (currentInterior != null || (abs(cat.x - camX) <= 145f && abs(cat.z - camZ) <= 145f))) {
                out.cats.add(cat.copy())
            }
        }
        out.interiorNpcs.clear()
        for (i in interiorNpcs) out.interiorNpcs.add(i.copy())

        out.rangeTargets.clear()
        for (rt in rangeTargets) out.rangeTargets.add(rt.copy())

        out.pickups.clear()
        for (p in pickups) {
            if (!p.collected && abs(p.x - camX) <= 205f && abs(p.z - camZ) <= 205f) out.pickups.add(p.copy())
        }
        out.droppedLoot.clear()
        for (dl in droppedLoot) {
            if (abs(dl.x - camX) <= 190f && abs(dl.z - camZ) <= 190f) out.droppedLoot.add(dl.copy())
        }
        out.bullets.clear()
        for (b in bullets) out.bullets.add(b.copy())

        out.coins.clear()
        for (c in coins) {
            if (!c.collected && abs(c.x - camX) <= 200f && abs(c.z - camZ) <= 200f) out.coins.add(c.copy())
        }
        out.winterGifts.clear()
        for (g in winterGifts) {
            if (!g.collected && abs(g.x - camX) <= 210f && abs(g.z - camZ) <= 210f) out.winterGifts.add(g.copy())
        }
        out.fireworkRockets.clear()
        for (fw in fireworkRockets) {
            if (abs(fw.x - camX) <= 320f && abs(fw.z - camZ) <= 320f) out.fireworkRockets.add(fw.copy())
        }
        out.goldenAirdrop = goldenAirdrop?.copy()
        out.bribeStars.clear()
        for (bs in bribeStars) {
            if (bs.active && abs(bs.x - camX) <= 220f && abs(bs.z - camZ) <= 220f) out.bribeStars.add(bs.copy())
        }
        out.airThreats.clear()
        for (t in airThreats) {
            if (abs(t.x - camX) <= 320f && abs(t.z - camZ) <= 320f) out.airThreats.add(t.copy())
        }
        out.interceptors.clear()
        for (m in interceptors) {
            if (abs(m.x - camX) <= 320f && abs(m.z - camZ) <= 320f) out.interceptors.add(m.copy())
        }
        out.skyExplosions.clear()
        for (ex in skyExplosions) {
            if (abs(ex.x - camX) <= 340f && abs(ex.z - camZ) <= 340f) out.skyExplosions.add(ex.copy())
        }
    }

    fun snapshotParticles(): List<Particle> = synchronized(lock) { particles.map { it.copy() } }
    fun snapshotVehicles(): List<VehicleState> = synchronized(lock) { vehicles.map { it.copy() } }
    fun snapshotHeroes(): List<HeroState> = synchronized(lock) { heroes.map { it.copy() } }
    fun snapshotNpcs(): List<NpcPedestrian> = synchronized(lock) { npcs.map { it.copy() } }
    fun snapshotOfficers(): List<PoliceOfficer> = synchronized(lock) { officers.map { it.copy() } }
    fun snapshotCats(): List<CatEntity> = synchronized(lock) {
        cats.filter { cat ->
            val owner = companionOwnerFor(cat)
            if (owner != null) {
                owner.inVehicleId == null && !owner.attachedToTrain &&
                    (currentInterior == null || owner.id == activeHeroId)
            } else {
                currentInterior == null && cat.visibleTimer > 0f
            }
        }.map { it.copy() }
    }
    fun snapshotInteriorNpcs(): List<InteriorNpc> = synchronized(lock) { interiorNpcs.map { it.copy() } }
    fun snapshotRangeTargets(): List<RangeTarget> = synchronized(lock) { rangeTargets.map { it.copy() } }
    fun snapshotPickups(): List<PickupItem> = synchronized(lock) { pickups.map { it.copy() } }
    fun snapshotDroppedLoot(): List<DroppedLoot> = synchronized(lock) { droppedLoot.map { it.copy() } }
    fun snapshotBullets(): List<BulletTracer> = synchronized(lock) { bullets.map { it.copy() } }
    fun snapshotCoins(): List<CoinProp> = synchronized(lock) { coins.map { it.copy() } }
    fun snapshotBribeStars(): List<PoliceBribeStar> = synchronized(lock) { bribeStars.map { it.copy() } }
}
