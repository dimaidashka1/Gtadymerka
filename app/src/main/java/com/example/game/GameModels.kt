package com.example.game

enum class GamePhase {
    TITLE,
    PLAYING,
    PAUSED,
}

enum class TimeOfDay(val labelUk: String) {
    SUNSET("Захід"),
    DAY("День"),
    NIGHT("Ніч"),
}

enum class CameraMode(val labelUk: String) {
    FIRST_PERSON("1-ша"),
    THIRD_PERSON("3-тя"),
}

enum class VehicleType(
    val displayName: String,
    val maxSpeed: Float,
    val accel: Float,
    val turnRate: Float,
    val halfWidth: Float,
    val halfLength: Float,
    val bodyHeight: Float,
    val cabinHeight: Float,
    val price: Int,
) {
    CLASSIC("Класика ВАЗ", 28f, 17f, 2.5f, 1.05f, 2.2f, 0.7f, 0.6f, 0),
    BICYCLE("BMX Велик", 22f, 18f, 3.65f, 0.36f, 1.08f, 0.42f, 0.25f, 0),
    MINIBUS("Маршрутка", 24f, 13f, 2.0f, 1.25f, 3.2f, 1.05f, 1.15f, 500),
    SPORT("Спорткар", 40f, 26f, 2.95f, 1.1f, 2.35f, 0.58f, 0.48f, 1200),
    SUV("Позашляховик", 30f, 18f, 2.25f, 1.22f, 2.55f, 0.85f, 0.72f, 800),
    POLICE("Патруль", 35f, 22f, 2.75f, 1.08f, 2.3f, 0.68f, 0.58f, 0),
    SWAT("КОРД / Спецназ", 33f, 21f, 2.35f, 1.32f, 2.8f, 1.0f, 0.95f, 0),
    APC("БТР / Армія", 29f, 16f, 1.8f, 1.55f, 3.5f, 1.25f, 0.68f, 0),
    SCOOTER("Скутер", 26f, 21f, 3.35f, 0.55f, 1.25f, 0.55f, 0.35f, 300),
    TANK("Танк Т-64", 21f, 12f, 1.35f, 1.85f, 3.7f, 1.15f, 0.75f, 0),
    HELICOPTER("Вертоліт Мі-8", 38f, 22f, 2.2f, 1.75f, 4.4f, 1.45f, 0.9f, 0),
    AIRPLANE("Літак Ан-2", 58f, 26f, 1.75f, 3.6f, 4.3f, 1.1f, 0.8f, 0),
    FIRE_TRUCK("Пожежна ДСНС", 29f, 16f, 1.9f, 1.32f, 3.6f, 1.28f, 0.85f, 0),
    AMBULANCE("Швидка 103", 33f, 20f, 2.3f, 1.22f, 2.95f, 1.05f, 0.85f, 0),
}

enum class BuildingKind {
    SCHOOL,
    FORA,
    SENSEI,
    WEAPON_SHOP,
    KOPIEYKA,
    AVRORA,
    NOVA_POSHTA,
    TOWN_HALL,
    PHARMACY,
    CHURCH,
    CAFE,
    SHAWARMA,
    GAS_STATION,
    STATION,
    WAREHOUSE,
    WATER_TOWER,
    HOUSE,
    APARTMENT,
    BANK,
    POLICE_STATION,
    HOSPITAL,
    HOME,
    SAVE_POINT,
    MILITARY_HANGAR,
    MILITARY_TOWER,
    TECH_SHOP,
}

enum class WeaponType(
    val titleUk: String,
    val price: Int,
    val damage: Int,
    val fireRate: Float,
    val spread: Float,
    val pellets: Int,
    val range: Float,
) {
    FIST("Кулаки", 0, 1, 0.28f, 0f, 0, 3.9f),
    SNOWBALL("Сніжка", 0, 0, 0.30f, 0.02f, 1, 34f),
    PISTOL("Пістолет ПМ", 250, 2, 0.34f, 0.03f, 1, 56f),
    SHOTGUN("Дробовик", 650, 2, 0.72f, 0.14f, 4, 34f),
    RIFLE("Автомат АК", 1100, 2, 0.14f, 0.05f, 1, 72f),
}

enum class ShopKind(val titleUk: String, val subtitleUk: String) {
    SENSEI("SENSEI • ОДЯГ", "Стильний одяг для Діми, Артема і Каріни"),
    WEAPONS("МАГАЗИН ЗБРОЇ • ТИР", "Купуй зброю та тренуйся у тирі"),
    KOPIEYKA("КОПІЄЧКА", "Свіжа їжа, напої та перекус"),
    AVRORA("АВРОРА", "Броня, аптечки та корисні дрібниці"),
    SHAWARMA("ШАУРМА У АСЛБЕКА", "Гаряча шаурма • Зимовий чай • Аслбек"),
    TECH("ТЕХНОМАРКЕТ • ЗАРЯДКИ", "Павербанки, швидкі зарядки 65W, оптика та гарнітура"),
}

enum class EmergencyService(val titleUk: String, val numberUk: String) {
    POLICE("Поліція", "102"),
    FIRE("Пожежники ДСНС", "101"),
    AMBULANCE("Швидка допомога", "103"),
}

enum class InteriorNpcRole {
    STUDENT,
    TEACHER,
    HOMEOWNER,
    CLERK,
    ASLBEK,
    GUARD,
    BABKA,
    AUNT,
    SON_CALLING_MOM,
}

enum class StrangerPersona {
    BABKA,
    AUNT,
    SON_CALLING_MOM,
}

enum class EndState {
    NONE,
    WASTED,
    BUSTED,
}

enum class RadioStation(
    val titleUk: String,
    val freqLabel: String,
    val streamUrl: String,
    val backupUrl: String = "",
) {
    OFF("Вимк.", "FM", "", ""),
    HIT_FM_UKR("Хіт FM Україна", "101.7", "https://online.hitfm.ua/HitFM_Ukr", "https://online.hitfm.ua/HitFM"),
    LUX_FM("Люкс FM", "103.1", "https://lux.radio.tvstitch.com/kyiv/lux_adv_sd", "https://online.hitfm.ua/HitFM_Top"),
    RADIO_ROKS("Radio ROKS", "103.6", "https://online.radioroks.ua/RadioROKS_Ukr", "https://online.radioroks.ua/RadioROKS"),
    KISS_FM("Kiss FM", "106.5", "https://online.kissfm.ua/KissFM_Ukr", "https://online.kissfm.ua/KissFM"),
    MELODIA_FM("Мелодія FM", "95.2", "https://online.melodiafm.ua/MelodiaFM", "https://online.hitfm.ua/HitFM_HD"),
}

enum class PickupKind {
    HEALTH,
    ARMOR,
}

data class PoliceBribeStar(
    val id: Int,
    var x: Float,
    var y: Float = 1.35f,
    var z: Float,
    var active: Boolean = true,
    var respawnTimer: Float = 0f,
    var spotIndex: Int = 0,
)

enum class MissionType(val titleUk: String) {
    DELIVERY("Торт для Каріни"),
    TOUR("Справа в банку"),
    TRAIN_JOB("Рейс електрички"),
    RACE("Гран-прі 20×20 км"),
    LAKE_RESCUE("Патруль у парку"),
    SHAWARMA_RUN("Експрес-шаурма"),
    TECH_HEIST("Кур'єр Техномаркету"),
    TAXI_PURSUIT("Слід таксі-бандита"),
    FINAL_BANDIT_TAXI("ФІНАЛ: Бандит-таксист"),
}

enum class PropKind {
    BENCH,
    FENCE,
    HAY_BALE,
    TRAFFIC_LIGHT,
    FLOWERBED,
    BILLBOARD,
    TRANSFORMER,
}

data class WorldProp(
    val kind: PropKind,
    val x: Float,
    val z: Float,
    val yaw: Float = 0f,
    val scale: Float = 1f,
)

data class WheatField(
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfD: Float,
)

data class NpcPedestrian(
    val id: Int,
    var x: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float,
    var walkPhase: Float,
    val shirtColor: Int,
    val pantsColor: Int,
    val hairColor: Int,
    val skinColor: Int,
    val homeX: Float,
    val homeZ: Float,
    val axisX: Boolean,
    val patrolDist: Float,
    var dir: Float = 1f,
    var panicTimer: Float = 0f,
    var hopY: Float = 0f,
    var hp: Int = 3,
    var knockdownTimer: Float = 0f,
    var knockedYaw: Float = 0f,
    var hitFlash: Float = 0f,
    var droppedCash: Boolean = false,
    var hostileTimer: Float = 0f,
    var punchTimer: Float = 0f,
    var punchCooldown: Float = 0f,
    var isAngryOwner: Boolean = false,
    val isFemale: Boolean = (id % 2 == 0),
    val zebraOnly: Boolean = false,
    val isBanditTaxiDriver: Boolean = false,
    val hasGolfClub: Boolean = false,
    val maxHp: Int = 3,
    var isFleeingBoss: Boolean = false,
    var fleePhaseTriggered: Boolean = false,
    var bossFromMission: Boolean = false,
)

data class DroppedLoot(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val cashAmount: Int,
    val weapon: WeaponType? = null,
    val ammoAmount: Int = 0,
    var life: Float = 55f,
)

enum class TrainCarMode {
    NONE,
    PASSENGER,
    DRIVER_CAB,
}

enum class TrainDestination(
    val id: String,
    val titleUk: String,
    val subtitleUk: String,
    val stationX: Float,
    val spawnX: Float,
    val spawnZ: Float,
    val fare: Int,
) {
    DYMERKA("dymerka", "Велика Димерка", "Рідне місто • Центр", -24f, -24f, 89.2f, 0),
    BROVARY("brovary", "Бровари", "Торговий проспект і ТЦ", -4800f, -4800f, 89.2f, 35),
    BORYSPIL("boryspil", "Бориспіль", "Аеропорт і термінал", 6400f, 6400f, 89.2f, 55),
    KYIV("kyiv", "Київ (Вокзал)", "Столиця, хмарочоси, Майдан", -8400f, -8400f, 89.2f, 80),
}

data class TrainPlatform(
    val id: String,
    val label: String,
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfD: Float,
)

data class PoliceOfficer(
    val id: Int,
    var x: Float,
    var y: Float = 0f,
    var z: Float,
    var yaw: Float = 0f,
    var speed: Float = 2.1f,
    var walkPhase: Float = 0f,
    val homeX: Float,
    val homeZ: Float,
    val axisX: Boolean = true,
    val patrolDist: Float = 12f,
    var dir: Float = 1f,
    var hp: Int = 4,
    var knockdownTimer: Float = 0f,
    var knockedYaw: Float = 0f,
    var hitFlash: Float = 0f,
    var shootCooldown: Float = 1.4f,
    var muzzleFlashTimer: Float = 0f,
    var fromVehicleId: Int? = null,
    var pursuing: Boolean = false,
)

data class PickupItem(
    val id: Int,
    val kind: PickupKind,
    val x: Float,
    val y: Float = 1.1f,
    val z: Float,
    var collected: Boolean = false,
    var respawnTimer: Float = 0f,
)

data class BulletTracer(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    val fromPlayer: Boolean = false,
    val damage: Int = 1,
    val isCannon: Boolean = false,
    val isSnowball: Boolean = false,
)

data class WinterGiftProp(
    val id: Int,
    val x: Float,
    val y: Float = 0.65f,
    val z: Float,
    val boxColor: Int,
    val ribbonColor: Int,
    var collected: Boolean = false,
)

data class FireworkRocket(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var fuse: Float,
    val color: Int,
)

data class CatEntity(
    val id: Int,
    var x: Float,
    var z: Float,
    var yaw: Float,
    val furColor: Int,
    val accentColor: Int,
    var speed: Float = 1.6f,
    var walkPhase: Float = 0f,
    var stateTimer: Float = 2f,
    var wanderYaw: Float = 0f,
    var meowCooldown: Float = 0f,
    val homeX: Float,
    val homeZ: Float,
    var visibleTimer: Float = 0f,
    val name: String = "",
    val ownerHeroId: Int? = null,
)

data class InteriorNpc(
    val id: Int,
    val role: InteriorNpcRole,
    var x: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float,
    var walkPhase: Float,
    val shirtColor: Int,
    val pantsColor: Int,
    val hairColor: Int,
    val skinColor: Int,
    var homeX: Float,
    var homeZ: Float,
    var patrolDist: Float,
    var dir: Float = 1f,
    var axisX: Boolean = true,
    var scoldCooldown: Float = 0f,
    val scale: Float = 1f,
    var callingMomTimer: Float = 0f,
    var chasesPlayer: Boolean = false,
)

data class RangeTarget(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    val baseX: Float,
    val moveSpeed: Float,
    val moveRange: Float,
    var hitTimer: Float = 0f,
    var phase: Float = 0f,
)

data class HeroState(
    val id: Int,
    var name: String,
    var shirtColor: Int,
    var sleeveColor: Int,
    var pantsColor: Int,
    var shoeColor: Int,
    val hairColor: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float = 0f,
    var vy: Float = 0f,
    var speed: Float = 0f,
    var walkPhase: Float = 0f,
    var inVehicleId: Int? = null,
    var grounded: Boolean = true,
    var punchTimer: Float = 0f,
    var punchHand: Int = 0,
    var attachedToTrain: Boolean = false,
    var trainOffsetX: Float = 0f,
    var trainSideZ: Float = -1.9f,
    var onTrainRoof: Boolean = false,
    var aiGoalX: Float = x,
    var aiGoalZ: Float = z,
    var aiTimer: Float = 4f + id * 3f,
    var aiDriveTimer: Float = 0f,
    var aiWaypointIdx: Int = id,
    var activityLabel: String = "Гуляє містом",
    var atHome: Boolean = false,
)

data class VehicleState(
    val id: Int,
    val type: VehicleType,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var pitch: Float = 0f,
    var speed: Float = 0f,
    var vy: Float = 0f,
    var steerAngle: Float = 0f,
    var wheelSpin: Float = 0f,
    var color: Int,
    var nitro: Float = 100f,
    var driftSmokeTimer: Float = 0f,
    var grounded: Boolean = true,
    var isPlayerOwned: Boolean = false,
    var isTrafficAi: Boolean = false,
    var isChaseSpawn: Boolean = false,
    var aiTargetIndex: Int = 0,
    var sirenPhase: Float = 0f,
    var airTime: Float = 0f,
    var health: Float = 100f,
    var wheelieAngle: Float = 0f,
    var wheelieTime: Float = 0f,
    var officersDeployed: Boolean = false,
    var driverDoorAngle: Float = 0f,
    var aiRouteId: Int = 0,
    var busStopWaitTimer: Float = 0f,
    var busStopCooldown: Float = 0f,
    var lastBusStopIdx: Int = -1,
    var stuckTimer: Float = 0f,
    var reverseEscapeTimer: Float = 0f,
    var reverseSteerDir: Float = 1f,
    var prevCheckX: Float = x,
    var prevCheckZ: Float = z,
    val isTaxi: Boolean = false,
    val isBanditTaxi: Boolean = false,
    var hitShakeTimer: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var hitCount: Int = 0,
    var driverExited: Boolean = false,
)

data class Building(
    val id: String,
    val label: String,
    val kind: BuildingKind,
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfD: Float,
    val height: Float,
    val wallColor: Int,
    val roofColor: Int,
    val hasGableRoof: Boolean = false,
    val isSolid: Boolean = true,
)

data class RoadRect(
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfD: Float,
    val horizontal: Boolean,
    val isSidewalk: Boolean = false,
)

data class ZebraCrossing(
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfD: Float,
    val acrossZRoad: Boolean,
)

data class TechPhoto(
    val id: Long,
    val timestampLabel: String,
    val locationLabel: String,
    val filePath: String,
)

data class TreeProp(val x: Float, val z: Float, val scale: Float, val isPine: Boolean)

data class LampProp(val x: Float, val z: Float, val yaw: Float)

data class RampProp(
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfL: Float,
    val height: Float,
    val yaw: Float,
)

data class CoinProp(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    var collected: Boolean = false,
    var respawnTimer: Float = 0f,
)

data class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    var color: Int,
)

data class MissionCheckpoint(
    val x: Float,
    val z: Float,
    val label: String,
    val speaker: String = "",
    val line: String = "",
)

data class HeroDialogue(
    val fromHeroId: Int,
    val toHeroId: Int,
    val text: String,
)

data class ActiveMission(
    val type: MissionType,
    val title: String,
    val checkpoints: List<MissionCheckpoint>,
    var currentIndex: Int = 0,
    var timeLeft: Float = 60f,
    val reward: Int = 350,
) {
    val currentTarget: MissionCheckpoint?
        get() = checkpoints.getOrNull(currentIndex)
}

data class MissionStartMarker(
    val type: MissionType,
    val x: Float,
    val z: Float,
    val label: String,
    val reward: Int,
)

data class WorldLandmark(
    val name: String,
    val x: Float,
    val z: Float,
    val color: Int,
)

data class ControlInput(
    @Volatile var moveX: Float = 0f,
    @Volatile var moveY: Float = 0f,
    @Volatile var sprint: Boolean = false,
    @Volatile var jumpPressed: Boolean = false,
    @Volatile var punchPressed: Boolean = false,
    @Volatile var trainGrabPressed: Boolean = false,
    @Volatile var robPressed: Boolean = false,
    @Volatile var throttle: Float = 0f,
    @Volatile var brake: Float = 0f,
    @Volatile var steer: Float = 0f,
    @Volatile var nitro: Boolean = false,
    @Volatile var wheelieHeld: Boolean = false,
    @Volatile var handbrake: Boolean = false,
    @Volatile var hornPressed: Boolean = false,
    @Volatile var ascendHeld: Boolean = false,
    @Volatile var descendHeld: Boolean = false,
    @Volatile var cameraYawDelta: Float = 0f,
    @Volatile var cameraPitchDelta: Float = 0f,
)

data class RadarBlip(
    val x: Float,
    val z: Float,
    val kind: BlipKind,
    val color: Int,
)

enum class BlipKind {
    VEHICLE,
    BUDDY,
    NPC,
    POLICE,
    COIN,
    MISSION,
    MISSION_START,
    GAS,
    HEALTH,
    ARMOR,
    BANK,
    POLICE_STATION,
    HOSPITAL,
    TRAIN,
    HOME,
    SAVE,
    SHOP,
    MILITARY_BASE,
    CAT,
    BRIBE_STAR,
    GIFT,
    AIRDROP,
    BANDIT,
}

data class GoldenAirdrop(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var landed: Boolean = false,
    var life: Float = 95f,
    var rewardCash: Int = 750,
    var pulsePhase: Float = 0f,
)

data class MultiplayerMemberSnapshot(
    val id: Int,
    val nickname: String,
    val assignedHeroId: Int,
    val isHost: Boolean,
    val uid: String = "",
)

enum class AirAlertLevel(val titleUk: String, val detailUk: String) {
    NONE("ВІДБІЙ ТРИВОГИ", "Небо чисте • Спокійно"),
    YELLOW_SHAHED("ЖОВТА ТРИВОГА", "Загроза ударних БпЛА (Шахед)"),
    RED_MISSILE("ЧЕРВОНА ТРИВОГА", "Ракетна / Балістична загроза!"),
}

enum class AirThreatKind {
    SHAHED,
    MISSILE,
}

data class AirThreat(
    val id: Int,
    val kind: AirThreatKind,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var yaw: Float,
    var pitch: Float = 0f,
    var targetForPpo: Boolean = false,
    var life: Float = 18f,
    var age: Float = 0f,
)

data class InterceptorMissile(
    val id: Int,
    val targetId: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var yaw: Float = 0f,
    var pitch: Float = -60f,
    var life: Float = 6.5f,
)

data class SkyExplosion(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    var age: Float = 0f,
    val duration: Float = 1.65f,
    val maxRadius: Float = 16f,
    val isMissile: Boolean = false,
)

data class SaveSlotSummary(
    val slotId: Int,
    val exists: Boolean,
    val cash: Int = 0,
    val heroName: String = "",
)

data class GameHudState(
    val phase: GamePhase = GamePhase.TITLE,
    val timeOfDay: TimeOfDay = TimeOfDay.SUNSET,
    val timeFormatted: String = "13:00",
    val playerNickname: String = "Player1",
    val nicknameError: String? = null,
    val isOnlineMode: Boolean = false,
    val multiplayerRoomCode: String? = null,
    val multiplayerIsHost: Boolean = false,
    val multiplayerJoinError: String? = null,
    val multiplayerMembers: List<MultiplayerMemberSnapshot> = emptyList(),
    val trainPassengerCount: Int = 0,
    val saveSlots: List<SaveSlotSummary> = emptyList(),
    val cameraMode: CameraMode = CameraMode.FIRST_PERSON,
    val activeHeroId: Int = 0,
    val hero1Name: String = "Діма",
    val hero2Name: String = "Артем",
    val hero3Name: String = "Каріна",
    val hero4Name: String = "Марко",
    val activePetName: String = "Мажор",
    val activePetIsBlack: Boolean = false,
    val cash: Int = 500,
    val score: Int = 0,
    val health: Int = 100,
    val armor: Int = 0,
    val shawarmaCount: Int = 1,
    val winterTeaCount: Int = 1,
    val snackCount: Int = 1,
    val powerBankCount: Int = 1,
    val phoneBattery: Int = 100,
    val isPhoneCharging: Boolean = false,
    val phoneDead: Boolean = false,
    val fastChargerOwned: Boolean = false,
    val batterySaverOwned: Boolean = false,
    val hdCameraLensOwned: Boolean = false,
    val wirelessEarbudsOwned: Boolean = false,
    val allHeroesHome: Boolean = false,
    val endState: EndState = EndState.NONE,
    val endTimerSec: Int = 0,
    val wantedStars: Int = 0,
    val wantedCooldownProgress: Float = 0f,
    val policeCanSeePlayer: Boolean = false,
    val isBeingArrested: Boolean = false,
    val arrestProgress: Float = 0f,
    val canRobBank: Boolean = false,
    val bankRobbing: Boolean = false,
    val bankRobProgress: Float = 0f,
    val bankCooldownSec: Int = 0,
    val canSaveAtPoint: Boolean = false,
    val hasSavedGame: Boolean = false,
    val showMap: Boolean = false,
    val showPhone: Boolean = false,
    val phoneCallStatus: String? = null,
    val activeShop: ShopKind? = null,
    val inInteriorName: String? = null,
    val inInteriorKind: BuildingKind? = null,
    val inApartmentLobby: Boolean = false,
    val nearApartmentFlatDoor: Boolean = false,
    val canEnterBuildingLabel: String? = null,
    val lockedBuildingHint: String? = null,
    val nearExitDoor: Boolean = false,
    val canOpenShopKind: ShopKind? = null,
    val activeWeapon: WeaponType = WeaponType.FIST,
    val ownedWeapons: Set<WeaponType> = setOf(WeaponType.FIST),
    val ammo: Int = 0,
    val weaponSkill: Int = 0,
    val subtitleSpeaker: String? = null,
    val subtitleTo: String? = null,
    val subtitleText: String? = null,
    val subtitleAccentHex: Long = 0xFFFFB800L,
    val radioStation: RadioStation = RadioStation.HIT_FM_UKR,
    val radioTitle: String = "Хіт FM Україна",
    val radioFreq: String = "101.7",
    val radioStatus: String = "Інтернет FM",
    val radioEverywhere: Boolean = false,
    val speedKmh: Int = 0,
    val nitroPercent: Float = 1f,
    val inVehicle: Boolean = false,
    val isBicycleOrScooter: Boolean = false,
    val isAircraft: Boolean = false,
    val isTank: Boolean = false,
    val altitudeMeters: Int = 0,
    val isWheelieActive: Boolean = false,
    val wheelieComboCash: Int = 0,
    val canGrabTrain: Boolean = false,
    val isOnTrain: Boolean = false,
    val trainBonusCash: Int = 0,
    val canBoardTrain: Boolean = false,
    val trainMode: TrainCarMode = TrainCarMode.NONE,
    val trainSpeedKmh: Int = 0,
    val trainAtStationName: String? = null,
    val showTrainDestinations: Boolean = false,
    val trainTravelBanner: String? = null,
    val currentCityName: String = "Велика Димерка",
    val isCarjacking: Boolean = false,
    val nearbyNpcInPunchRange: Boolean = false,
    val currentVehicleName: String = "",
    val canEnterVehicle: Boolean = false,
    val nearbyVehicleName: String = "",
    val nearestLandmark: String = "Центральна площа",
    val districtLabel: String = "Центр • 20×20 км",
    val activeMissionTitle: String? = null,
    val activeMissionStep: String? = null,
    val activeMissionTimeLeft: Int = 0,
    val canStartMissionLabel: String? = null,
    val canStartMissionReward: Int = 0,
    val bannerText: String? = null,
    val bannerColorHex: Long = 0xFFFFB800L,
    val soundEnabled: Boolean = true,
    val showGarage: Boolean = false,
    val speedUpgradeLevel: Int = 1,
    val nitroUpgradeLevel: Int = 1,
    val unlockedVehicles: Set<VehicleType> = setOf(VehicleType.CLASSIC, VehicleType.BICYCLE),
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val camYaw: Float = 180f,
    val airAlertLevel: AirAlertLevel = AirAlertLevel.NONE,
    val airAlertSecondsLeft: Int = 0,
    val airAlertSinceLabel: String = "13:00",
    val isCurfew: Boolean = false,
    val curfewSafeAtHome: Boolean = false,
    val curfewGraceSec: Int = 0,
    val curfewSpeedScale: Float = 1f,
    val ppoInterceptCount: Int = 0,
    val collectedGiftsCount: Int = 0,
    val totalGiftsCount: Int = 0,
    val fireworkCooldownSec: Int = 0,
    val driftComboMultiplier: Int = 1,
    val driftComboCash: Int = 0,
    val airdropActive: Boolean = false,
    val airdropDistanceM: Int = 0,
    val ultraGraphicsEnabled: Boolean = true,
    val banditBossHpPercent: Float? = null,
    val banditBossFleeing: Boolean = false,
    val completedMissionsCount: Int = 0,
    val totalMissionsCount: Int = 0,
    val campaignCompleted: Boolean = false,
    val showBohdanivkaFinale: Boolean = false,
    val radarBlips: List<RadarBlip> = emptyList(),
)
