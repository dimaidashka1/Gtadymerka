package com.example.game

import android.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

object DymerkaWorldData {
    const val WORLD_HALF = 128f

    // Lake bounds (Eastern park pond in Velyka Dymerka)
    const val LAKE_X = 68f
    const val LAKE_Z = -48f
    const val LAKE_HALF_W = 24f
    const val LAKE_HALF_D = 18f

    // Gas station repair / cool-down pad
    const val GAS_PAD_X = -46f
    const val GAS_PAD_Z = 18f
    const val GAS_PAD_RADIUS = 7.5f

    // Railway tracks line along South side
    const val RAIL_Z = 82f

    // Flagpoles at Central Square
    val flagPositions: List<Pair<Float, Float>> = listOf(
        -7.5f to -7.5f,
        7.5f to -7.5f,
    )

    val roads: List<RoadRect> = buildList {
        // Sidewalks around central plaza
        add(RoadRect(0f, 0f, 22f, 22f, horizontal = true, isSidewalk = true))

        // Main avenue: вул. Броварська (East-West at z = 0)
        add(RoadRect(0f, 0f, 118f, 7.2f, horizontal = true))
        // Cross avenue: вул. Соборна (North-South at x = 0)
        add(RoadRect(0f, 0f, 7.2f, 108f, horizontal = false))
        // Secondary street: вул. Київська (East-West North at z = -52)
        add(RoadRect(-18f, -52f, 64f, 5.4f, horizontal = true))
        // Secondary street: вул. Залізнична (East-West South at z = 54)
        add(RoadRect(0f, 54f, 104f, 5.4f, horizontal = true))
        // West loop: x = -60
        add(RoadRect(-60f, 1f, 5.4f, 58f, horizontal = false))
        // East loop: x = 62 (south of lake)
        add(RoadRect(62f, 27f, 5.4f, 32f, horizontal = false))
    }

    val buildings: List<Building> = listOf(
        // Central Square Monument pedestal
        Building(
            id = "monument",
            label = "Центральна площа",
            kind = BuildingKind.MONUMENT,
            x = 0f, z = 0f,
            halfW = 2.6f, halfD = 2.6f, height = 3.2f,
            wallColor = Color.rgb(218, 212, 198),
            roofColor = Color.rgb(255, 198, 45),
        ),
        // ФОРА Supermarket (North-West of central crossroads)
        Building(
            id = "fora",
            label = "ФОРА Супермаркет",
            kind = BuildingKind.FORA,
            x = -29f, z = -22f,
            halfW = 12f, halfD = 8f, height = 6.8f,
            wallColor = Color.rgb(240, 244, 240),
            roofColor = Color.rgb(34, 152, 82),
        ),
        // Димерський Ліцей (School, North-East)
        Building(
            id = "school",
            label = "Димерський Ліцей",
            kind = BuildingKind.SCHOOL,
            x = 34f, z = -24f,
            halfW = 15f, halfD = 8.5f, height = 9.5f,
            wallColor = Color.rgb(236, 198, 128),
            roofColor = Color.rgb(165, 68, 52),
            hasGableRoof = true,
        ),
        // Кафе / Пекарня (South-East near square)
        Building(
            id = "cafe",
            label = "Кафе і Пекарня",
            kind = BuildingKind.CAFE,
            x = 24f, z = 20f,
            halfW = 7.5f, halfD = 6f, height = 5.4f,
            wallColor = Color.rgb(245, 224, 196),
            roofColor = Color.rgb(214, 102, 48),
            hasGableRoof = true,
        ),
        // АТБ Маркет (East along Brovarska)
        Building(
            id = "atb",
            label = "АТБ Маркет",
            kind = BuildingKind.ATB,
            x = 46f, z = 22f,
            halfW = 10.5f, halfD = 7.2f, height = 6.2f,
            wallColor = Color.rgb(228, 234, 244),
            roofColor = Color.rgb(18, 66, 152),
        ),
        // Нова Пошта №1 (West near ФОРА)
        Building(
            id = "novaposhta",
            label = "Нова Пошта №1",
            kind = BuildingKind.NOVA_POSHTA,
            x = -46f, z = -22f,
            halfW = 6.5f, halfD = 5.5f, height = 4.9f,
            wallColor = Color.rgb(246, 244, 244),
            roofColor = Color.rgb(220, 32, 42),
        ),
        // Димерська селищна рада (North-West of Soborna near center)
        Building(
            id = "townhall",
            label = "Селищна рада",
            kind = BuildingKind.TOWN_HALL,
            x = -24f, z = -39f,
            halfW = 9.5f, halfD = 6.2f, height = 8.4f,
            wallColor = Color.rgb(242, 236, 222),
            roofColor = Color.rgb(52, 86, 138),
            hasGableRoof = true,
        ),
        // Аптека near center
        Building(
            id = "pharmacy",
            label = "Аптека",
            kind = BuildingKind.PHARMACY,
            x = 18f, z = 36f,
            halfW = 5.2f, halfD = 4.5f, height = 4.6f,
            wallColor = Color.rgb(242, 248, 244),
            roofColor = Color.rgb(28, 152, 78),
        ),
        // АЗС Gas Station (West along Brovarska)
        Building(
            id = "gas",
            label = "АЗС Димерка",
            kind = BuildingKind.GAS_STATION,
            x = -46f, z = 28f,
            halfW = 6.5f, halfD = 4.2f, height = 5.0f,
            wallColor = Color.rgb(238, 240, 246),
            roofColor = Color.rgb(22, 134, 222),
        ),
        // Свято-Покровський храм (North end of Soborna street)
        Building(
            id = "church",
            label = "Свято-Покровський храм",
            kind = BuildingKind.CHURCH,
            x = 0f, z = -76f,
            halfW = 8.5f, halfD = 10f, height = 11.5f,
            wallColor = Color.rgb(250, 248, 242),
            roofColor = Color.rgb(245, 192, 34),
        ),
        // Залізнична станція (South near tracks)
        Building(
            id = "station",
            label = "Станція В. Димерка",
            kind = BuildingKind.STATION,
            x = -24f, z = 71f,
            halfW = 14f, halfD = 4.5f, height = 5.2f,
            wallColor = Color.rgb(214, 226, 238),
            roofColor = Color.rgb(42, 114, 178),
            hasGableRoof = true,
        ),
        // Apartment blocks (East residential quarter)
        Building(
            id = "apt_1",
            label = "Будинок на Броварській",
            kind = BuildingKind.APARTMENT,
            x = 84f, z = 20f,
            halfW = 8.5f, halfD = 11f, height = 14.5f,
            wallColor = Color.rgb(212, 204, 188),
            roofColor = Color.rgb(92, 98, 108),
        ),
        Building(
            id = "apt_2",
            label = "Новобудова",
            kind = BuildingKind.APARTMENT,
            x = 84f, z = -18f,
            halfW = 7.5f, halfD = 8.5f, height = 16.5f,
            wallColor = Color.rgb(228, 196, 176),
            roofColor = Color.rgb(86, 94, 106),
        ),
        // Private Ukrainian village sector (West & South-West & North-West)
        Building("h1", "Приватний сектор", BuildingKind.HOUSE, -34f, -72f, 5.5f, 4.5f, 4.4f, Color.rgb(244, 236, 214), Color.rgb(176, 68, 52), true),
        Building("h2", "Приватний сектор", BuildingKind.HOUSE, -56f, -72f, 5.2f, 4.5f, 4.2f, Color.rgb(220, 236, 224), Color.rgb(62, 128, 86), true),
        Building("h3", "Приватний сектор", BuildingKind.HOUSE, -82f, -24f, 5.8f, 4.8f, 4.5f, Color.rgb(242, 228, 200), Color.rgb(74, 104, 152), true),
        Building("h4", "Приватний сектор", BuildingKind.HOUSE, -82f, 22f, 5.6f, 4.8f, 4.4f, Color.rgb(248, 240, 228), Color.rgb(186, 86, 48), true),
        Building("h5", "Приватний сектор", BuildingKind.HOUSE, -84f, 48f, 5.2f, 4.4f, 4.1f, Color.rgb(230, 238, 248), Color.rgb(58, 102, 148), true),
        Building("h6", "Приватний сектор", BuildingKind.HOUSE, -24f, 34f, 5.2f, 4.2f, 4.0f, Color.rgb(246, 230, 198), Color.rgb(162, 74, 48), true),
        Building("h7", "Приватний сектор", BuildingKind.HOUSE, 38f, 42f, 5.5f, 4.5f, 4.3f, Color.rgb(234, 242, 228), Color.rgb(76, 134, 72), true),
        Building("h8", "Приватний сектор", BuildingKind.HOUSE, 34f, 69f, 5.4f, 4.4f, 4.2f, Color.rgb(246, 234, 212), Color.rgb(176, 72, 54), true),
        Building("h9", "Приватний сектор", BuildingKind.HOUSE, 28f, -72f, 5.4f, 4.5f, 4.4f, Color.rgb(236, 238, 246), Color.rgb(66, 108, 158), true),
    )

    val busStops: List<Pair<Float, Float>> = listOf(
        18f to -9.5f,
        -28f to 9.5f,
    )

    val ramps: List<RampProp> = listOf(
        RampProp(x = 34f, z = 0f, halfW = 3.2f, halfL = 5.5f, height = 2.4f, yaw = 90f),
        RampProp(x = -34f, z = 54f, halfW = 3.2f, halfL = 5.0f, height = 2.2f, yaw = -90f),
        RampProp(x = 62f, z = 24f, halfW = 3.0f, halfL = 5.0f, height = 2.5f, yaw = 0f),
        RampProp(x = -60f, z = -22f, halfW = 3.0f, halfL = 5.0f, height = 2.2f, yaw = 180f),
    )

    val trees: List<TreeProp> = buildList {
        // Park around the lake
        val lakeAngles = listOf(0.2f, 0.7f, 1.3f, 2.0f, 2.6f, 3.3f, 4.0f, 4.7f, 5.4f)
        for (a in lakeAngles) {
            add(
                TreeProp(
                    x = LAKE_X + cos(a) * (LAKE_HALF_W + 7.5f),
                    z = LAKE_Z + sin(a) * (LAKE_HALF_D + 7.0f),
                    scale = 1.0f + (a % 0.4f),
                    isPine = a.toInt() % 2 == 0,
                ),
            )
        }
        // Alley along Brovarska & Soborna
        val avenuePositions = listOf(
            -16f to 13f, -16f to -13f, 16f to 13f, 16f to -13f,
            46f to -13f, 70f to 13f, -40f to 13f,
            -13f to -38f, 13f to -38f, -13f to 32f, 13f to 32f,
            -13f to -64f, 13f to -64f, 14f to 70f, 4f to 70f,
            -48f to -54f, -72f to -48f, -72f to 0f, -72f to 32f,
            48f to 42f, 72f to 42f, 94f to 38f, 96f to -4f,
        )
        avenuePositions.forEachIndexed { idx, (tx, tz) ->
            add(TreeProp(tx, tz, 0.9f + (idx % 3) * 0.18f, isPine = idx % 3 == 0))
        }
        // Outer forest ring for lush horizon
        for (i in 0 until 40) {
            val angle = i * (2f * Math.PI.toFloat() / 40f)
            val rad = 112f + (i % 3) * 6f
            add(
                TreeProp(
                    x = cos(angle) * rad,
                    z = sin(angle) * rad,
                    scale = 1.35f + (i % 4) * 0.2f,
                    isPine = i % 2 == 0,
                ),
            )
        }
    }

    val lamps: List<LampProp> = buildList {
        val xs = listOf(-46f, -24f, 24f, 48f, 74f)
        for (x in xs) {
            add(LampProp(x, 9.2f, 180f))
            add(LampProp(x, -9.2f, 0f))
        }
        val zs = listOf(-40f, -22f, 22f, 40f, 64f)
        for (z in zs) {
            add(LampProp(9.2f, z, -90f))
            add(LampProp(-9.2f, z, 90f))
        }
    }

    val landmarks: List<WorldLandmark> = listOf(
        WorldLandmark("Центральна площа", 0f, 0f, Color.rgb(255, 198, 45)),
        WorldLandmark("ФОРА Супермаркет", -29f, -22f, Color.rgb(34, 152, 82)),
        WorldLandmark("АТБ Маркет", 46f, 22f, Color.rgb(24, 92, 198)),
        WorldLandmark("Нова Пошта №1", -46f, -22f, Color.rgb(220, 32, 42)),
        WorldLandmark("Селищна рада", -24f, -39f, Color.rgb(255, 214, 52)),
        WorldLandmark("Димерський Ліцей", 34f, -24f, Color.rgb(236, 178, 72)),
        WorldLandmark("Свято-Покровський храм", 0f, -76f, Color.rgb(255, 214, 72)),
        WorldLandmark("АЗС Димерка", -46f, 18f, Color.rgb(42, 168, 255)),
        WorldLandmark("Озеро / Ставок", LAKE_X, LAKE_Z, Color.rgb(52, 178, 245)),
        WorldLandmark("Станція В. Димерка", -24f, 71f, Color.rgb(112, 178, 240)),
        WorldLandmark("Кафе і Пекарня", 24f, 20f, Color.rgb(245, 134, 62)),
        WorldLandmark("Аптека", 18f, 36f, Color.rgb(28, 152, 78)),
    )

    val missionStarts: List<MissionStartMarker> = listOf(
        MissionStartMarker(MissionType.DELIVERY, 20f, 12f, "Доставка піци", 400),
        MissionStartMarker(MissionType.RACE, -14f, 0f, "Перегони по Броварській", 600),
        MissionStartMarker(MissionType.TOUR, 0f, -26f, "Тур по Димерці", 500),
    )

    val patrolWaypoints: List<Pair<Float, Float>> = listOf(
        0f to -52f,
        -60f to -52f,
        -60f to 54f,
        62f to 54f,
        62f to 0f,
        0f to 0f,
    )

    val trafficLoopWaypoints: List<Pair<Float, Float>> = listOf(
        -60f to 0f,
        62f to 0f,
        62f to 54f,
        -60f to 54f,
    )

    fun createMission(type: MissionType): ActiveMission = when (type) {
        MissionType.DELIVERY -> ActiveMission(
            type = type,
            title = "Доставка піци по Димерці",
            checkpoints = listOf(
                MissionCheckpoint(-29f, -10f, "ФОРА"),
                MissionCheckpoint(46f, 10f, "АТБ"),
                MissionCheckpoint(34f, -10f, "Ліцей"),
                MissionCheckpoint(-24f, 54f, "Станція"),
                MissionCheckpoint(24f, 10f, "Кафе"),
            ),
            timeLeft = 80f,
            reward = 450,
        )
        MissionType.RACE -> ActiveMission(
            type = type,
            title = "Перегони по Броварській",
            checkpoints = listOf(
                MissionCheckpoint(48f, 0f, "Східний поворот"),
                MissionCheckpoint(62f, 54f, "Південний кут"),
                MissionCheckpoint(-60f, 54f, "Західний поворот"),
                MissionCheckpoint(-60f, 0f, "Північний виїзд"),
                MissionCheckpoint(0f, 0f, "Фініш на площі"),
            ),
            timeLeft = 80f,
            reward = 650,
        )
        MissionType.TOUR -> ActiveMission(
            type = type,
            title = "Великий тур по Димерці",
            checkpoints = listOf(
                MissionCheckpoint(0f, -58f, "Храм"),
                MissionCheckpoint(-46f, -10f, "Нова Пошта"),
                MissionCheckpoint(-46f, 18f, "АЗС"),
                MissionCheckpoint(44f, -44f, "Ставок"),
                MissionCheckpoint(0f, 14f, "Центральна площа"),
            ),
            timeLeft = 90f,
            reward = 550,
        )
    }

    fun createInitialVehicles(): MutableList<VehicleState> = mutableListOf(
        // Classic bright red sedan right near the central square
        VehicleState(
            id = 1, type = VehicleType.CLASSIC,
            x = -12f, y = 0f, z = 14f, yaw = 90f,
            color = Color.rgb(224, 52, 56), isPlayerOwned = true,
        ),
        // Iconic yellow Ukrainian minibus (Маршрутка) cruising Brovarska ave
        VehicleState(
            id = 2, type = VehicleType.MINIBUS,
            x = 22f, y = 0f, z = -3.8f, yaw = -90f,
            color = Color.rgb(252, 198, 28),
            isTrafficAi = true, aiTargetIndex = 0,
        ),
        // Golden sunset sports coupe near ФОРА
        VehicleState(
            id = 3, type = VehicleType.SPORT,
            x = -20f, y = 0f, z = -10f, yaw = 0f,
            color = Color.rgb(255, 132, 24),
        ),
        // Forest green SUV near School
        VehicleState(
            id = 4, type = VehicleType.SUV,
            x = 34f, y = 0f, z = -11f, yaw = 90f,
            color = Color.rgb(42, 118, 78),
        ),
        // Mint scooter near Cafe
        VehicleState(
            id = 5, type = VehicleType.SCOOTER,
            x = 18f, y = 0f, z = 14f, yaw = -45f,
            color = Color.rgb(42, 214, 158),
        ),
        // Sky blue classic cruising town loop
        VehicleState(
            id = 6, type = VehicleType.CLASSIC,
            x = -18f, y = 0f, z = 54f, yaw = 90f,
            color = Color.rgb(48, 156, 232),
            isTrafficAi = true, aiTargetIndex = 2,
        ),
        // White SUV cruising south-east loop
        VehicleState(
            id = 9, type = VehicleType.SUV,
            x = 62f, y = 0f, z = 22f, yaw = 180f,
            color = Color.rgb(232, 238, 244),
            isTrafficAi = true, aiTargetIndex = 2,
        ),
        // Patrol cars cruising the main avenues
        VehicleState(
            id = 7, type = VehicleType.POLICE,
            x = -52f, y = 0f, z = -52f, yaw = 90f,
            color = Color.rgb(245, 248, 255),
            aiTargetIndex = 0,
        ),
        VehicleState(
            id = 8, type = VehicleType.POLICE,
            x = 62f, y = 0f, z = 44f, yaw = 180f,
            color = Color.rgb(245, 248, 255),
            aiTargetIndex = 4,
        ),
    )

    fun createInitialCoins(): MutableList<CoinProp> = buildList {
        val pts = listOf(
            0f to 16f, 16f to 0f, -16f to 0f, 0f to -16f,
            -38f to 0f, 44f to 0f, 66f to 0f, -60f to 22f,
            -60f to -28f, -24f to -52f, 24f to -52f, 0f to -40f,
            0f to 36f, -30f to 54f, 26f to 54f, 62f to 32f,
            40f to -34f, -46f to 18f, 46f to 11f, -46f to -11f,
        )
        pts.forEachIndexed { idx, (cx, cz) ->
            add(CoinProp(id = idx + 1, x = cx, y = 1.25f, z = cz))
        }
    }.toMutableList()
}
