package com.example.game

import android.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

class GameSimulation(private val sound: SoundEngine) {
    private val lock = Any()

    @Volatile var phase: GamePhase = GamePhase.TITLE
    @Volatile var timeOfDay: TimeOfDay = TimeOfDay.SUNSET
    @Volatile var cameraMode: CameraMode = CameraMode.FIRST_PERSON

    val heroes: List<HeroState> = listOf(
        HeroState(
            id = 0, name = "Артем",
            shirtColor = Color.rgb(168, 174, 168),
            sleeveColor = Color.rgb(36, 40, 48),
            pantsColor = Color.rgb(42, 54, 78),
            shoeColor = Color.rgb(238, 240, 244),
            hairColor = Color.rgb(66, 44, 28),
            x = -3.2f, y = 0f, z = 14.5f, yaw = 180f,
        ),
        HeroState(
            id = 1, name = "Макс",
            shirtColor = Color.rgb(218, 42, 52),
            sleeveColor = Color.rgb(200, 32, 42),
            pantsColor = Color.rgb(36, 40, 50),
            shoeColor = Color.rgb(245, 245, 248),
            hairColor = Color.rgb(52, 36, 24),
            x = 2.8f, y = 0f, z = 15.2f, yaw = 180f,
        ),
    )

    @Volatile var activeHeroId: Int = 0
    val vehicles: MutableList<VehicleState> = DymerkaWorldData.createInitialVehicles()
    val npcs: MutableList<NpcPedestrian> = DymerkaWorldData.createInitialNpcs()
    val coins: MutableList<CoinProp> = DymerkaWorldData.createInitialCoins()
    val particles: MutableList<Particle> = mutableListOf()

    var cash: Int = 500
    var score: Int = 0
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
    private var lastPunchHitTimer: Float = 0f

    @Volatile var activeMission: ActiveMission? = null
    var showGarage: Boolean = false
        private set
    var speedUpgradeLevel: Int = 1
    var nitroUpgradeLevel: Int = 1
    val unlockedVehicles: MutableSet<VehicleType> = mutableSetOf(VehicleType.CLASSIC, VehicleType.BICYCLE)

    var bannerText: String? = null
    var bannerColorHex: Long = 0xFFFFB800L
    private var bannerTimer: Float = 0f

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

    @Volatile var trainX = -32f

    private var nextVehicleId = 40
    private var nextMissionIndex = 0

    val activeHero: HeroState get() = heroes[activeHeroId]
    val buddyHero: HeroState get() = heroes[1 - activeHeroId]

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
        input.throttle = 0f
        input.brake = 0f
        input.steer = 0f
        input.nitro = false
        input.wheelieHeld = false
        input.handbrake = false
        input.hornPressed = false
        input.cameraYawDelta = 0f
        input.cameraPitchDelta = 0f
    }

    fun startGame() = synchronized(lock) {
        phase = GamePhase.PLAYING
        lookYaw = activeHero.yaw
        lookPitch = 2f
        showBanner("Велика Димерка 12 км² • BMX • ЗАЧЕП • 6★", 0xFFFFB800L, 2.8f)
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
        activeHero.attachedToTrain = false
        showGarage = false
        phase = GamePhase.TITLE
    }

    fun cycleTimeOfDay() = synchronized(lock) {
        timeOfDay = when (timeOfDay) {
            TimeOfDay.SUNSET -> TimeOfDay.DAY
            TimeOfDay.DAY -> TimeOfDay.NIGHT
            TimeOfDay.NIGHT -> TimeOfDay.SUNSET
        }
        showBanner("Час доби: ${timeOfDay.labelUk}", 0xFF29A8FFL, 1.8f)
    }

    fun toggleSound() {
        sound.enabled = !sound.enabled
    }

    fun triggerWantedStar() = synchronized(lock) {
        raiseWantedStar("Виклик погоні!")
    }

    fun clearWantedStars() = synchronized(lock) {
        wantedStars = 0
        peakWantedReached = 0
        vehicles.removeAll { it.isChaseSpawn && it.id != activeHero.inVehicleId }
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

    fun switchHero(targetId: Int? = null) = synchronized(lock) {
        val nextId = targetId ?: (1 - activeHeroId)
        if (nextId == activeHeroId) return@synchronized
        activeHeroId = nextId
        thirdPersonYawOffset = 0f
        lookYaw = activeVehicle()?.yaw ?: activeHero.yaw
        sound.playSwitchHero()
        showBanner("Ви граєте за: ${activeHero.name}", 0xFF29A8FFL, 1.8f)
    }

    fun renameHero(heroId: Int, newName: String) = synchronized(lock) {
        val cleaned = newName.trim().take(16)
        if (cleaned.isNotEmpty() && heroId in heroes.indices) {
            heroes[heroId].name = cleaned
        }
    }

    fun toggleEnterExitVehicle() = synchronized(lock) {
        val currentVeh = activeVehicle()
        if (currentVeh != null) {
            val rad = Math.toRadians(currentVeh.yaw.toDouble()).toFloat()
            val sideOffset = currentVeh.type.halfWidth + 1.5f
            val candidates = listOf(
                currentVeh.x - cos(rad) * sideOffset to currentVeh.z + sin(rad) * sideOffset,
                currentVeh.x + cos(rad) * sideOffset to currentVeh.z - sin(rad) * sideOffset,
                currentVeh.x - sin(rad) * (currentVeh.type.halfLength + 1.5f) to currentVeh.z - cos(rad) * (currentVeh.type.halfLength + 1.5f),
                currentVeh.x + sin(rad) * (currentVeh.type.halfLength + 1.5f) to currentVeh.z + cos(rad) * (currentVeh.type.halfLength + 1.5f),
            )
            val safeExit = candidates.firstOrNull { !collidesWorld(it.first, it.second, 0.55f) }
                ?: (0f to 14f)

            activeHero.inVehicleId = null
            activeHero.x = safeExit.first
            activeHero.y = 0f
            activeHero.z = safeExit.second
            activeHero.yaw = currentVeh.yaw
            lookYaw = currentVeh.yaw
            currentVeh.speed = 0f

            if (buddyHero.inVehicleId == currentVeh.id) {
                buddyHero.inVehicleId = null
                val buddySpot = candidates.firstOrNull {
                    !collidesWorld(it.first, it.second, 0.55f) &&
                        hypot(it.first - safeExit.first, it.second - safeExit.second) > 1.2f
                } ?: (safeExit.first + 1.6f to safeExit.second)
                buddyHero.x = buddySpot.first
                buddyHero.y = 0f
                buddyHero.z = buddySpot.second
            }
            resetInput()
            sound.playEnterCar()
            return@synchronized
        }

        val nearest = findNearestVehicle(7.5f) ?: return@synchronized
        activeHero.attachedToTrain = false
        nearest.isTrafficAi = false
        nearest.isChaseSpawn = false
        activeHero.inVehicleId = nearest.id
        activeHero.x = nearest.x
        activeHero.z = nearest.z
        activeHero.y = nearest.y
        buddyHero.inVehicleId = nearest.id
        wheelieComboCash = 0
        wheelieBonusTimer = 0f
        thirdPersonYawOffset = 0f
        resetInput()
        sound.playEnterCar()
        showBanner("Сіли в: ${nearest.type.displayName}", 0xFF22E58BL, 1.8f)
    }

    fun startNearbyMissionOrNext() = synchronized(lock) {
        if (activeMission != null) {
            activeMission = null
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
            val idx = nextMissionIndex % DymerkaWorldData.missionStarts.size
            nextMissionIndex++
            DymerkaWorldData.missionStarts[idx]
        }
        activeMission = DymerkaWorldData.createMission(chosen.type)
        sound.playUpgrade()
        showBanner("Місія: ${chosen.label}!", 0xFFFFB800L, 2.4f)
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
        buddyHero.inVehicleId = v.id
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

    fun step(rawDt: Float) = synchronized(lock) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += dt

        // Train crosses the entire 12 km² map and slows gently near Central Station for easy grabbing!
        val nearStation = trainX > -72f && trainX < 38f
        val trainSpeed = if (nearStation) 7.5f else 15.5f
        trainX += dt * trainSpeed
        if (trainX > 1680f) trainX = -1680f

        if (phase == GamePhase.TITLE) {
            updateTitleCamera()
            updateTrafficAI(dt)
            updateNpcs(dt)
            updatePoliceAI(dt)
            updateParticles(dt)
            return@synchronized
        }
        if (phase == GamePhase.PAUSED || showGarage) return@synchronized

        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerText = null
        }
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
            sound.playHorn()
            val pos = playerPosition()
            spawnBurst(pos.first, 1.8f, pos.second, Color.rgb(255, 224, 62), 6)
            // Nearby NPCs react to the horn!
            for (npc in npcs) {
                if (npc.knockdownTimer <= 0f && hypot(npc.x - pos.first, npc.z - pos.second) < 16f) {
                    npc.panicTimer = 3.5f
                }
            }
        }

        val currentVeh = activeVehicle()
        if (currentVeh != null) {
            updateDrivenVehicle(currentVeh, dt)
            activeHero.x = currentVeh.x
            activeHero.y = currentVeh.y
            activeHero.z = currentVeh.z
            activeHero.yaw = currentVeh.yaw
            buddyHero.x = currentVeh.x
            buddyHero.y = currentVeh.y
            buddyHero.z = currentVeh.z
            buddyHero.yaw = currentVeh.yaw
        } else {
            if (input.trainGrabPressed) {
                input.trainGrabPressed = false
                toggleTrainGrab()
            }
            if (activeHero.attachedToTrain) {
                updateTrainSurfing(dt)
            } else {
                updateActiveHeroOnFoot(dt)
            }
            updateBuddyHeroOnFoot(dt)
        }

        updateTrafficAI(dt)
        updateNpcs(dt)
        updatePoliceAI(dt)
        updateCoins(dt)
        updateMission(dt)
        updateGasPad()
        updateParticles(dt)
        updateGameplayCamera(dt)

        input.cameraYawDelta = 0f
        input.cameraPitchDelta = 0f
        input.jumpPressed = false
        input.punchPressed = false
        input.trainGrabPressed = false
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
        } else {
            h.speed *= 0.8f
            if (cameraMode == CameraMode.FIRST_PERSON) h.yaw = lookYaw
        }

        if (input.punchPressed && activeHero.punchTimer <= 0.08f) {
            performPunch()
        }

        if (input.jumpPressed && h.grounded) {
            h.vy = 8.8f
            h.grounded = false
            sound.playJump()
        }
        if (!h.grounded || h.y > 0f) {
            h.vy -= 22f * dt
            h.y += h.vy * dt
            if (h.y <= 0f) {
                h.y = 0f
                h.vy = 0f
                h.grounded = true
            }
        }
        val lim = DymerkaWorldData.WORLD_HALF - 10f
        h.x = h.x.coerceIn(-lim, lim)
        h.z = h.z.coerceIn(-lim, lim)
    }

    private fun performPunch() {
        val h = activeHero
        h.punchTimer = 0.28f
        h.punchHand = 1 - h.punchHand
        sound.playPunch()

        val yawRad = Math.toRadians(h.yaw.toDouble()).toFloat()
        val fx = sin(yawRad)
        val fz = cos(yawRad)

        val target = npcs
            .filter { it.knockdownTimer <= 0f }
            .map { it to hypot(it.x - h.x, it.z - h.z) }
            .filter { (npc, dist) ->
                if (dist > 3.9f) return@filter false
                if (dist < 1.9f) return@filter true
                val dot = ((npc.x - h.x) / dist) * fx + ((npc.z - h.z) / dist) * fz
                dot > 0.25f
            }
            .minByOrNull { it.second }
            ?.first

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
                target.knockdownTimer = 4.6f
                target.knockedYaw = h.yaw
                target.panicTimer = 0f
                val bonus = 30 + (Math.random() * 35).toInt()
                if (!target.droppedCash) {
                    target.droppedCash = true
                    cash += bonus
                    score += bonus
                    sound.playCoin()
                    showBanner("НОКАУТ! +$bonus ₴", 0xFFFFB800L, 1.8f)
                } else {
                    showBanner("ЗБИВ ПЕРЕХОЖОГО!", 0xFFFF4757L, 1.5f)
                }
                if (wantedStars < 2 || bumpCooldown <= 0f) {
                    raiseWantedStar("Бійка з перехожим!")
                    bumpCooldown = 3.2f
                }
            } else {
                target.panicTimer = 4.0f
                spawnBurst(target.x, 1.5f, target.z, Color.WHITE, 5)
                if (wantedStars == 0 && bumpCooldown <= 0f) {
                    raiseWantedStar("Напад на перехожого!")
                    bumpCooldown = 3.5f
                }
            }
        } else {
            // Subtle air whiff spark
            spawnBurst(h.x + fx * 1.1f, h.y + 1.4f, h.z + fz * 1.1f, Color.rgb(220, 228, 240), 2)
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

    private fun updateBuddyHeroOnFoot(dt: Float) {
        val b = buddyHero
        if (b.inVehicleId != null) return
        val dx = activeHero.x - b.x
        val dz = activeHero.z - b.z
        val dist = hypot(dx, dz)
        if (dist > 3.6f) {
            val spd = if (dist > 10f) 10.2f else 6.2f
            val vx = (dx / dist) * spd
            val vz = (dz / dist) * spd
            val nx = b.x + vx * dt
            val nz = b.z + vz * dt
            if (!collidesWorld(nx, b.z, 0.5f)) b.x = nx
            if (!collidesWorld(b.x, nz, 0.5f)) b.z = nz
            b.yaw = lerpAngle(b.yaw, Math.toDegrees(atan2(vx.toDouble(), vz.toDouble())).toFloat(), dt * 8f)
            b.speed = spd
            b.walkPhase += dt * 9f
        } else {
            b.speed = 0f
        }
        if (dist > 40f) {
            val fx = activeHero.x - 2.4f
            val fz = activeHero.z - 2.4f
            if (!collidesWorld(fx, fz, 0.55f)) {
                b.x = fx
                b.z = fz
            }
        }
    }

    private fun updateDrivenVehicle(v: VehicleState, dt: Float) {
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
        if (input.handbrake && abs(v.speed) > 9f && v.grounded && v.driftSmokeTimer <= 0f) {
            spawnDriftSmoke(v)
            v.driftSmokeTimer = 0.055f
            if (abs(input.steer) > 0.4f) score += 2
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

    private fun updateNpcs(dt: Float) {
        val pos = playerPosition()
        val driving = activeVehicle()
        val speedAbs = abs(driving?.speed ?: 0f)

        for (npc in npcs) {
            if (npc.hitFlash > 0f) npc.hitFlash = (npc.hitFlash - dt).coerceAtLeast(0f)

            // Only full physics for NPCs within 260m for ultra-high FPS
            val dxP = npc.x - pos.first
            val dzP = npc.z - pos.second
            if (abs(dxP) > 260f || abs(dzP) > 260f) continue

            if (npc.knockdownTimer > 0f) {
                npc.knockdownTimer -= dt
                npc.hopY = (npc.hopY - dt * 2.5f).coerceAtLeast(0f)
                if (npc.knockdownTimer <= 0f) {
                    npc.hp = 3
                    npc.panicTimer = 5.5f
                    npc.droppedCash = false
                }
                continue
            }

            val distP = hypot(dxP, dzP)
            if (npc.panicTimer > 0f) {
                npc.panicTimer -= dt
                val len = distP.coerceAtLeast(0.1f)
                val sx = (dxP / len) * 6.2f
                val sz = (dzP / len) * 6.2f
                if (!collidesWorld(npc.x + sx * dt, npc.z, 0.4f)) npc.x += sx * dt
                if (!collidesWorld(npc.x, npc.z + sz * dt, 0.4f)) npc.z += sz * dt
                npc.yaw = Math.toDegrees(atan2(sx.toDouble(), sz.toDouble())).toFloat()
                npc.walkPhase += dt * 15f
                npc.hopY = abs(sin(npc.walkPhase)) * 0.2f
            } else {
                val move = npc.speed * npc.dir * dt
                if (npc.axisX) {
                    npc.x += move
                    npc.yaw = if (npc.dir > 0f) 90f else -90f
                    if (abs(npc.x - npc.homeX) > npc.patrolDist) npc.dir *= -1f
                } else {
                    npc.z += move
                    npc.yaw = if (npc.dir > 0f) 0f else 180f
                    if (abs(npc.z - npc.homeZ) > npc.patrolDist) npc.dir *= -1f
                }
                npc.walkPhase += dt * 6.5f
                npc.hopY = 0f
            }

            // Friendly arcade reaction if player car bumps near an NPC -> knockdown + wanted star!
            if (driving != null && distP < 2.3f && speedAbs > 6f && npc.knockdownTimer <= 0f) {
                npc.knockdownTimer = 3.8f
                npc.knockedYaw = driving.yaw
                npc.hopY = 0.8f
                spawnBurst(npc.x, 1.2f, npc.z, Color.rgb(255, 224, 92), 8)
                sound.playPunch()
                if (bumpCooldown <= 0f) {
                    raiseWantedStar("Наїзд на перехожого!")
                    bumpCooldown = 2.8f
                }
            }
        }
    }

    private fun updateTrafficAI(dt: Float) {
        val waypoints = DymerkaWorldData.trafficLoopWaypoints
        for (v in vehicles) {
            if (!v.isTrafficAi || v.id == activeHero.inVehicleId) continue
            val (tx, tz) = waypoints[v.aiTargetIndex % waypoints.size]
            val dx = tx - v.x
            val dz = tz - v.z
            val dist = hypot(dx, dz)
            if (dist < 10f) {
                v.aiTargetIndex = (v.aiTargetIndex + 1) % waypoints.size
            }
            val spd = if (v.type == VehicleType.MINIBUS) 9.5f else 11.5f
            val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            v.yaw = lerpAngle(v.yaw, targetYaw, (dt * 3.0f).coerceAtMost(1f))
            val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
            val nx = v.x + sin(rad) * spd * dt
            val nz = v.z + cos(rad) * spd * dt
            if (!collidesWorld(nx, v.z, 1.5f)) v.x = nx
            if (!collidesWorld(v.x, nz, 1.5f)) v.z = nz
            v.wheelSpin += spd * dt * 130f
        }
    }

    private fun updatePoliceAI(dt: Float) {
        val pos = playerPosition()
        if (wantedStars > 0 && phase == GamePhase.PLAYING) {
            wantedCooldown -= dt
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
                wantedStars > 0 && phase == GamePhase.PLAYING && dist > 6f -> 15f + wantedStars * 2.4f
                wantedStars > 0 && phase == GamePhase.PLAYING && dist <= 6f -> 0f
                else -> 11.5f
            }
            val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            v.yaw = lerpAngle(v.yaw, targetYaw, (dt * 3.4f).coerceAtMost(1f))
            val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
            val nx = v.x + sin(rad) * desiredSpeed * dt
            val nz = v.z + cos(rad) * desiredSpeed * dt
            if (!collidesWorld(nx, v.z, 1.5f)) v.x = nx
            if (!collidesWorld(v.x, nz, 1.5f)) v.z = nz
            v.wheelSpin += desiredSpeed * dt * 150f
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
            showBanner("Час вийшов! Спробуй ще раз", 0xFFFF4757L, 2.5f)
            return
        }
        val target = m.currentTarget ?: return
        val pos = playerPosition()
        if (hypot(target.x - pos.first, target.z - pos.second) < 8.5f) {
            sound.playCoin()
            spawnBurst(target.x, 2f, target.z, Color.rgb(34, 229, 139), 14)
            m.currentIndex++
            if (m.currentIndex >= m.checkpoints.size) {
                cash += m.reward
                score += m.reward
                activeMission = null
                sound.playMissionComplete()
                showBanner("МІСІЯ ВИКОНАНА! +${m.reward} ₴", 0xFF22E58BL, 3.0f)
            } else {
                val next = m.currentTarget
                showBanner("Точка пройдена! Далі: ${next?.label ?: ""}", 0xFFFFB800L, 1.8f)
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
    }

    private fun collidesWorld(x: Float, z: Float, radius: Float): Boolean {
        for (b in DymerkaWorldData.buildings) {
            if (!b.isSolid) continue
            // Ultra-fast broadphase reject across 100+ buildings
            if (abs(x - b.x) > b.halfW + radius) continue
            if (abs(z - b.z) > b.halfD + radius) continue
            return true
        }
        if (
            abs(x - DymerkaWorldData.LAKE_X) < DymerkaWorldData.LAKE_HALF_W + radius * 0.5f &&
            abs(z - DymerkaWorldData.LAKE_Z) < DymerkaWorldData.LAKE_HALF_D + radius * 0.5f
        ) {
            return true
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
            if (particles.size > 85) return@repeat
            val a = (Math.random() * 2 * PI).toFloat()
            val s = 2.5f + Math.random().toFloat() * 3.5f
            particles.add(
                Particle(x, y, z, cos(a) * s, 2.5f + Math.random().toFloat() * 3.5f, sin(a) * s, 0.5f, 0.5f, 0.35f, color),
            )
        }
    }

    private fun lerpAngle(from: Float, to: Float, t: Float): Float {
        var diff = (to - from) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return from + diff * t
    }

    fun buildHudSnapshot(): GameHudState = synchronized(lock) {
        val pos = playerPosition()
        val v = activeVehicle()
        val nearestVeh = if (v == null) findNearestVehicle(7.5f) else null
        val landmark = DymerkaWorldData.landmarks.minByOrNull {
            hypot(it.x - pos.first, it.z - pos.second)
        }?.name ?: "Велика Димерка"

        val startMission = if (activeMission == null) {
            DymerkaWorldData.missionStarts.firstOrNull {
                hypot(it.x - pos.first, it.z - pos.second) < 12f
            }
        } else null

        val blips = buildList {
            for ((gx, gz) in gasPads) {
                add(RadarBlip(gx, gz, BlipKind.GAS, Color.rgb(42, 168, 255)))
            }
            if (buddyHero.inVehicleId == null) {
                add(RadarBlip(buddyHero.x, buddyHero.z, BlipKind.BUDDY, Color.rgb(34, 229, 139)))
            }
            for (npc in npcs) {
                if (abs(npc.x - pos.first) < 95f && abs(npc.z - pos.second) < 95f) {
                    add(RadarBlip(npc.x, npc.z, BlipKind.NPC, Color.rgb(188, 200, 220)))
                }
            }
            for (veh in vehicles) {
                if (veh.id == v?.id) continue
                val isEnforcer = veh.type == VehicleType.POLICE || veh.type == VehicleType.SWAT || veh.type == VehicleType.APC
                if (isEnforcer) {
                    add(RadarBlip(veh.x, veh.z, BlipKind.POLICE, Color.rgb(255, 71, 87)))
                } else {
                    add(RadarBlip(veh.x, veh.z, BlipKind.VEHICLE, Color.rgb(220, 228, 240)))
                }
            }
            for (c in coins) {
                if (!c.collected) {
                    add(RadarBlip(c.x, c.z, BlipKind.COIN, Color.rgb(255, 212, 42)))
                }
            }
            val m = activeMission
            val target = m?.currentTarget
            if (target != null) {
                add(RadarBlip(target.x, target.z, BlipKind.MISSION, Color.rgb(255, 184, 0)))
            } else {
                for (ms in DymerkaWorldData.missionStarts) {
                    add(RadarBlip(ms.x, ms.z, BlipKind.MISSION_START, Color.rgb(255, 184, 0)))
                }
            }
        }

        val camFwdYaw = Math.toDegrees(atan2((camLookX - camX).toDouble(), (camLookZ - camZ).toDouble())).toFloat()
        val npcInPunchRange = v == null && !activeHero.attachedToTrain && npcs.any {
            it.knockdownTimer <= 0f && hypot(it.x - activeHero.x, it.z - activeHero.z) <= 3.8f
        }

        GameHudState(
            phase = phase,
            timeOfDay = timeOfDay,
            cameraMode = cameraMode,
            activeHeroId = activeHeroId,
            hero1Name = heroes[0].name,
            hero2Name = heroes[1].name,
            cash = cash,
            score = score,
            wantedStars = wantedStars,
            wantedCooldownProgress = if (wantedStars > 0) (wantedCooldown / wantedMaxCooldown).coerceIn(0f, 1f) else 0f,
            speedKmh = ((abs(v?.speed ?: (if (activeHero.attachedToTrain) 15.5f else 0f)) * 3.8f).toInt()),
            nitroPercent = (v?.nitro ?: 100f) / 100f,
            inVehicle = v != null,
            isBicycleOrScooter = v != null && (v.type == VehicleType.BICYCLE || v.type == VehicleType.SCOOTER),
            isWheelieActive = v != null && v.wheelieAngle > 16f,
            wheelieComboCash = wheelieComboCash,
            canGrabTrain = isNearTrain(),
            isOnTrain = activeHero.attachedToTrain,
            trainBonusCash = trainBonusCash,
            nearbyNpcInPunchRange = npcInPunchRange,
            currentVehicleName = v?.type?.displayName ?: "",
            canEnterVehicle = nearestVeh != null && !activeHero.attachedToTrain,
            nearbyVehicleName = nearestVeh?.type?.displayName ?: "",
            nearestLandmark = landmark,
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
            radarBlips = blips,
        )
    }

    fun snapshotParticles(): List<Particle> = synchronized(lock) { particles.map { it.copy() } }
    fun snapshotVehicles(): List<VehicleState> = synchronized(lock) { vehicles.map { it.copy() } }
    fun snapshotHeroes(): List<HeroState> = synchronized(lock) { heroes.map { it.copy() } }
    fun snapshotNpcs(): List<NpcPedestrian> = synchronized(lock) { npcs.map { it.copy() } }
    fun snapshotCoins(): List<CoinProp> = synchronized(lock) { coins.map { it.copy() } }
}
