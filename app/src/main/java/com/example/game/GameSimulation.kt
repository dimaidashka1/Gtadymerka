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

    var phase: GamePhase = GamePhase.TITLE
    var timeOfDay: TimeOfDay = TimeOfDay.SUNSET

    val heroes: List<HeroState> = listOf(
        // Hero 1: boy in grey tee with patterned sleeves (from photo 1)
        HeroState(
            id = 0,
            name = "Артем",
            shirtColor = Color.rgb(168, 174, 168),
            sleeveColor = Color.rgb(36, 40, 48),
            pantsColor = Color.rgb(42, 54, 78),
            shoeColor = Color.rgb(238, 240, 244),
            hairColor = Color.rgb(66, 44, 28),
            x = -3.2f, y = 0f, z = 11.5f, yaw = 180f,
        ),
        // Hero 2: boy in bright red tee (from photo 2)
        HeroState(
            id = 1,
            name = "Макс",
            shirtColor = Color.rgb(218, 42, 52),
            sleeveColor = Color.rgb(200, 32, 42),
            pantsColor = Color.rgb(36, 40, 50),
            shoeColor = Color.rgb(245, 245, 248),
            hairColor = Color.rgb(52, 36, 24),
            x = 2.8f, y = 0f, z = 12.2f, yaw = 180f,
        ),
    )

    var activeHeroId: Int = 0
    val vehicles: MutableList<VehicleState> = DymerkaWorldData.createInitialVehicles()
    val coins: MutableList<CoinProp> = DymerkaWorldData.createInitialCoins()
    val particles: MutableList<Particle> = mutableListOf()

    var cash: Int = 350
    var score: Int = 0
    var wantedStars: Int = 0
    private var wantedCooldown: Float = 0f
    private var sirenTimer: Float = 0f
    private var bumpCooldown: Float = 0f
    private var gasCooldown: Float = 0f

    var activeMission: ActiveMission? = null
    var showGarage: Boolean = false
        private set
    var speedUpgradeLevel: Int = 1
    var nitroUpgradeLevel: Int = 1
    val unlockedVehicles: MutableSet<VehicleType> = mutableSetOf(VehicleType.CLASSIC)

    var bannerText: String? = null
    var bannerColorHex: Long = 0xFFFFB800L
    private var bannerTimer: Float = 0f

    val input = ControlInput()

    // Camera state
    var camX = 0f
    var camY = 12f
    var camZ = 28f
    var camLookX = 0f
    var camLookY = 2f
    var camLookZ = 0f
    var userCamYaw = 0f
    var userCamPitch = 17f
    var worldTime = 0f

    // Train moving along railway line
    var trainX = -95f

    private var nextVehicleId = 30
    private var nextMissionIndex = 0

    val activeHero: HeroState get() = heroes[activeHeroId]
    val buddyHero: HeroState get() = heroes[1 - activeHeroId]

    fun activeVehicle(): VehicleState? {
        val vid = activeHero.inVehicleId ?: return null
        return vehicles.find { it.id == vid }
    }

    fun resetInput() = synchronized(lock) {
        input.moveX = 0f
        input.moveY = 0f
        input.sprint = false
        input.jumpPressed = false
        input.throttle = 0f
        input.brake = 0f
        input.steer = 0f
        input.nitro = false
        input.handbrake = false
        input.hornPressed = false
        input.cameraYawDelta = 0f
        input.cameraPitchDelta = 0f
    }

    fun startGame() = synchronized(lock) {
        phase = GamePhase.PLAYING
        showBanner("Ласкаво просимо у Велику Димерку!", 0xFFFFB800L, 2.8f)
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

    fun switchHero(targetId: Int? = null) = synchronized(lock) {
        val nextId = targetId ?: (1 - activeHeroId)
        if (nextId == activeHeroId) return@synchronized
        activeHeroId = nextId
        userCamYaw = 0f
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
                ?: (0f to 12f)

            activeHero.inVehicleId = null
            activeHero.x = safeExit.first
            activeHero.y = 0f
            activeHero.z = safeExit.second
            activeHero.yaw = currentVeh.yaw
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
        nearest.isTrafficAi = false
        activeHero.inVehicleId = nearest.id
        activeHero.x = nearest.x
        activeHero.z = nearest.z
        activeHero.y = nearest.y
        buddyHero.inVehicleId = nearest.id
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
        if (type !in unlockedVehicles) {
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
            x = spot.first.coerceIn(-105f, 105f),
            y = 0f,
            z = spot.second.coerceIn(-105f, 105f),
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
            wantedStars = 0
            showBanner("Авто перефарбовано! Зірки знято", 0xFF22E58BL, 2.2f)
        } else {
            showBanner("Новий колір авто!", 0xFF29A8FFL, 1.6f)
        }
        sound.playUpgrade()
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

        // Move scenic electric train
        trainX += dt * 11.5f
        if (trainX > 125f) trainX = -125f

        if (phase == GamePhase.TITLE) {
            updateTitleCamera()
            updateTrafficAI(dt)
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

        if (input.hornPressed) {
            input.hornPressed = false
            sound.playHorn()
            if (activeVehicle() != null) {
                spawnBurst(playerPosition().first, 1.8f, playerPosition().second, Color.rgb(255, 224, 62), 6)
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
            updateActiveHeroOnFoot(dt)
            updateBuddyHeroOnFoot(dt)
        }

        updateTrafficAI(dt)
        updatePoliceAI(dt)
        updateCoins(dt)
        updateMission(dt)
        updateGasPad()
        updateParticles(dt)
        updateGameplayCamera(dt)

        input.cameraYawDelta = 0f
        input.cameraPitchDelta = 0f
        input.jumpPressed = false
    }

    private fun updateTitleCamera() {
        val angle = worldTime * 0.2f
        val radius = 32f
        camX = sin(angle) * radius
        camZ = cos(angle) * radius
        camY = 12.2f + sin(worldTime * 0.45f) * 1.1f
        camLookX = 0f
        camLookY = 3.0f
        camLookZ = -2f
    }

    private fun updateActiveHeroOnFoot(dt: Float) {
        val h = activeHero
        val speedMult = if (input.sprint) 11.2f else 6.8f
        val mag = hypot(input.moveX, input.moveY).coerceAtMost(1f)

        if (mag > 0.08f) {
            val camForwardX = camLookX - camX
            val camForwardZ = camLookZ - camZ
            val len = hypot(camForwardX, camForwardZ).coerceAtLeast(0.001f)
            val fx = camForwardX / len
            val fz = camForwardZ / len
            val rx = -fz
            val rz = fx

            val vx = (fx * input.moveY + rx * input.moveX) * speedMult
            val vz = (fz * input.moveY + rz * input.moveX) * speedMult

            val nextX = h.x + vx * dt
            val nextZ = h.z + vz * dt
            if (!collidesWorld(nextX, h.z, 0.55f)) h.x = nextX
            if (!collidesWorld(h.x, nextZ, 0.55f)) h.z = nextZ

            val targetYaw = Math.toDegrees(atan2(vx.toDouble(), vz.toDouble())).toFloat()
            h.yaw = lerpAngle(h.yaw, targetYaw, (dt * 12f).coerceAtMost(1f))
            h.speed = speedMult * mag
            h.walkPhase += dt * (if (input.sprint) 14f else 9.5f) * mag
        } else {
            h.speed *= 0.8f
        }

        if (input.jumpPressed && h.grounded) {
            h.vy = 8.4f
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
        h.x = h.x.coerceIn(-DymerkaWorldData.WORLD_HALF + 8f, DymerkaWorldData.WORLD_HALF - 8f)
        h.z = h.z.coerceIn(-DymerkaWorldData.WORLD_HALF + 8f, DymerkaWorldData.WORLD_HALF - 8f)
    }

    private fun updateBuddyHeroOnFoot(dt: Float) {
        val b = buddyHero
        if (b.inVehicleId != null) return
        val dx = activeHero.x - b.x
        val dz = activeHero.z - b.z
        val dist = hypot(dx, dz)
        if (dist > 3.6f) {
            val spd = if (dist > 10f) 9.8f else 6.0f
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
        if (dist > 38f) {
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

        val effectiveMax = if (boosting) maxSpd * 1.42f else maxSpd
        val effectiveAccel = if (boosting) accel * 1.8f else accel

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
        val targetSteer = -input.steer * 28f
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

        val limit = DymerkaWorldData.WORLD_HALF - 7f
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

        if (!v.grounded || v.y > rampH + 0.05f) {
            v.vy -= 18.5f * dt
            v.y += v.vy * dt
            v.airTime += dt
            v.pitch = (v.vy * 1.4f).coerceIn(-16f, 22f)
            if (v.y <= rampH) {
                if (v.airTime > 0.45f) {
                    val bonus = (v.airTime * 120f).toInt()
                    cash += bonus
                    score += bonus
                    showBanner("СУПЕР СТРИБОК! +$bonus ₴", 0xFFFFB800L, 2.2f)
                    sound.playCoin()
                    spawnBurst(v.x, 0.8f, v.z, Color.rgb(255, 204, 42), 12)
                }
                v.y = rampH
                v.vy = 0f
                v.grounded = true
                v.airTime = 0f
                v.pitch = 0f
            }
        } else {
            v.y = rampH
            v.pitch = if (onRamp) 14f else 0f
        }

        v.wheelSpin += v.speed * dt * 160f
        v.driftSmokeTimer -= dt
        if (input.handbrake && abs(v.speed) > 9f && v.grounded && v.driftSmokeTimer <= 0f) {
            spawnDriftSmoke(v)
            v.driftSmokeTimer = 0.055f
            if (abs(input.steer) > 0.4f) {
                score += 2
            }
        }

        for (other in vehicles) {
            if (other.id == v.id) continue
            val d = hypot(other.x - v.x, other.z - v.z)
            val minD = other.type.halfWidth + v.type.halfWidth + 0.55f
            if (d < minD && d > 0.01f) {
                val push = (minD - d) * 0.5f
                val nx = (v.x - other.x) / d
                val nz = (v.z - other.z) / d
                val newVx = v.x + nx * push
                val newVz = v.z + nz * push
                if (!collidesWorld(newVx, newVz, colR)) {
                    v.x = newVx
                    v.z = newVz
                }
                other.x -= nx * push
                other.z -= nz * push
                if (other.type == VehicleType.POLICE && bumpCooldown <= 0f && abs(v.speed) > 6f) {
                    wantedStars = (wantedStars + 1).coerceAtMost(5)
                    wantedCooldown = 18f
                    sound.playSirenChirp()
                    showBanner("ПАТРУЛЬ! $wantedStars ★ — Їдь на АЗС!", 0xFFFF4757L, 2.3f)
                    bumpCooldown = 1.2f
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
            if (dist < 6f) {
                v.aiTargetIndex = (v.aiTargetIndex + 1) % waypoints.size
            }
            val spd = if (v.type == VehicleType.MINIBUS) 8.5f else 10.5f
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
                sirenTimer = 2.4f
                sound.playSirenChirp()
            }
            if (wantedCooldown <= 0f) {
                wantedStars = (wantedStars - 1).coerceAtLeast(0)
                wantedCooldown = 14f
                if (wantedStars == 0) {
                    showBanner("Погоня позаду! +150 ₴", 0xFF22E58BL, 2.2f)
                    cash += 150
                    score += 150
                }
            }
        }

        for (v in vehicles) {
            if (v.type != VehicleType.POLICE || v.id == activeHero.inVehicleId) continue
            v.sirenPhase += dt * (if (wantedStars > 0) 9f else 3f)

            val (tx, tz) = if (wantedStars > 0 && phase == GamePhase.PLAYING) {
                pos.first to pos.second
            } else {
                DymerkaWorldData.patrolWaypoints[v.aiTargetIndex % DymerkaWorldData.patrolWaypoints.size]
            }

            val dx = tx - v.x
            val dz = tz - v.z
            val dist = hypot(dx, dz)

            if ((wantedStars == 0 || phase != GamePhase.PLAYING) && dist < 8f) {
                v.aiTargetIndex = (v.aiTargetIndex + 1) % DymerkaWorldData.patrolWaypoints.size
            }

            val desiredSpeed = when {
                wantedStars > 0 && phase == GamePhase.PLAYING && dist > 6f -> 15f + wantedStars * 2.1f
                wantedStars > 0 && phase == GamePhase.PLAYING && dist <= 6f -> 0f
                else -> 11f
            }
            val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            v.yaw = lerpAngle(v.yaw, targetYaw, (dt * 3.2f).coerceAtMost(1f))
            val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
            val nx = v.x + sin(rad) * desiredSpeed * dt
            val nz = v.z + cos(rad) * desiredSpeed * dt
            if (!collidesWorld(nx, v.z, 1.4f)) v.x = nx
            if (!collidesWorld(v.x, nz, 1.4f)) v.z = nz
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
            if (d < (if (activeVehicle() != null) 3.4f else 2.2f)) {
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
        if (hypot(target.x - pos.first, target.z - pos.second) < 7.5f) {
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
        val d = hypot(v.x - DymerkaWorldData.GAS_PAD_X, v.z - DymerkaWorldData.GAS_PAD_Z)
        if (d < DymerkaWorldData.GAS_PAD_RADIUS && gasCooldown <= 0f) {
            v.nitro = 100f
            v.health = 100f
            if (wantedStars > 0) {
                wantedStars = 0
                showBanner("АЗС: Нітро повне! Погоню скинуто", 0xFF22E58BL, 2.4f)
            } else {
                showBanner("АЗС: Нітро заправлено!", 0xFF29A8FFL, 1.8f)
            }
            sound.playUpgrade()
            gasCooldown = 6f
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
        userCamYaw += input.cameraYawDelta * 0.25f
        userCamPitch = (userCamPitch + input.cameraPitchDelta * 0.16f).coerceIn(8f, 40f)

        val veh = activeVehicle()
        val targetX: Float
        val targetY: Float
        val targetZ: Float
        val dist: Float
        val yawDeg: Float

        if (veh != null) {
            targetX = veh.x
            targetY = veh.y + 1.5f
            targetZ = veh.z
            dist = 10.2f + (abs(veh.speed) / 36f) * 3.8f
            yawDeg = veh.yaw + 180f + userCamYaw
        } else {
            targetX = activeHero.x
            targetY = activeHero.y + 1.75f
            targetZ = activeHero.z
            dist = 7.2f
            yawDeg = activeHero.yaw + 180f + userCamYaw
        }

        if (abs(input.cameraYawDelta) < 0.1f && veh != null && abs(veh.speed) > 3f) {
            userCamYaw *= (1f - dt * 1.4f).coerceAtLeast(0f)
        }

        val yRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val pRad = Math.toRadians(userCamPitch.toDouble()).toFloat()
        val horiz = cos(pRad) * dist
        val desiredX = targetX + sin(yRad) * horiz
        val desiredZ = targetZ + cos(yRad) * horiz
        val desiredY = targetY + sin(pRad) * dist

        val smooth = (dt * 7.5f).coerceAtMost(1f)
        camX += (desiredX - camX) * smooth
        camY += (desiredY - camY) * smooth
        camZ += (desiredZ - camZ) * smooth

        camLookX += (targetX - camLookX) * (dt * 12f).coerceAtMost(1f)
        camLookY += (targetY - camLookY) * (dt * 12f).coerceAtMost(1f)
        camLookZ += (targetZ - camLookZ) * (dt * 12f).coerceAtMost(1f)
    }

    private fun collidesWorld(x: Float, z: Float, radius: Float): Boolean {
        for (b in DymerkaWorldData.buildings) {
            if (!b.isSolid) continue
            if (abs(x - b.x) < b.halfW + radius && abs(z - b.z) < b.halfD + radius) {
                return true
            }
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
        if (particles.size > 70) return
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
        if (particles.size > 70) return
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
            if (particles.size > 90) return@repeat
            val a = (Math.random() * 2 * PI).toFloat()
            val s = 2.5f + Math.random().toFloat() * 3.5f
            particles.add(
                Particle(
                    x, y, z,
                    cos(a) * s,
                    2.5f + Math.random().toFloat() * 3.5f,
                    sin(a) * s,
                    0.5f, 0.5f, 0.35f,
                    color,
                ),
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
            add(RadarBlip(DymerkaWorldData.GAS_PAD_X, DymerkaWorldData.GAS_PAD_Z, BlipKind.GAS, Color.rgb(42, 168, 255)))
            if (buddyHero.inVehicleId == null) {
                add(RadarBlip(buddyHero.x, buddyHero.z, BlipKind.BUDDY, Color.rgb(34, 229, 139)))
            }
            for (veh in vehicles) {
                if (veh.id == v?.id) continue
                if (veh.type == VehicleType.POLICE) {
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
            if (m?.currentTarget != null) {
                add(RadarBlip(m.currentTarget!!.x, m.currentTarget!!.z, BlipKind.MISSION, Color.rgb(255, 184, 0)))
            } else {
                for (ms in DymerkaWorldData.missionStarts) {
                    add(RadarBlip(ms.x, ms.z, BlipKind.MISSION_START, Color.rgb(255, 184, 0)))
                }
            }
        }

        GameHudState(
            phase = phase,
            timeOfDay = timeOfDay,
            activeHeroId = activeHeroId,
            hero1Name = heroes[0].name,
            hero2Name = heroes[1].name,
            cash = cash,
            score = score,
            wantedStars = wantedStars,
            speedKmh = ((abs(v?.speed ?: 0f) * 3.8f).toInt()),
            nitroPercent = (v?.nitro ?: 100f) / 100f,
            inVehicle = v != null,
            currentVehicleName = v?.type?.displayName ?: "",
            canEnterVehicle = nearestVeh != null,
            nearbyVehicleName = nearestVeh?.type?.displayName ?: "",
            nearestLandmark = landmark,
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
            radarBlips = blips,
        )
    }

    fun snapshotParticles(): List<Particle> = synchronized(lock) {
        particles.map { it.copy() }
    }

    fun snapshotVehicles(): List<VehicleState> = synchronized(lock) {
        vehicles.map { it.copy() }
    }

    fun snapshotHeroes(): List<HeroState> = synchronized(lock) {
        heroes.map { it.copy() }
    }

    fun snapshotCoins(): List<CoinProp> = synchronized(lock) {
        coins.map { it.copy() }
    }
}
