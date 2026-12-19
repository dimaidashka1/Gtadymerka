package com.example.game

import android.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

object DymerkaWorldData {
    // 3464m x 3464m = 11,999,296 m² ≈ 12.0 km²!
    const val WORLD_HALF = 1732f
    const val AREA_LABEL = "12 км²"

    // Lake bounds (Eastern park pond in Velyka Dymerka)
    const val LAKE_X = 76f
    const val LAKE_Z = -56f
    const val LAKE_HALF_W = 28f
    const val LAKE_HALF_D = 22f

    // Gas station repair / cool-down pads (shared single source of truth)
    const val GAS_PAD_X = -46f
    const val GAS_PAD_Z = 18f
    const val GAS_PAD_RADIUS = 8.5f

    val gasPads: List<Pair<Float, Float>> = listOf(
        GAS_PAD_X to GAS_PAD_Z,
        360f to 21f,
        -360f to -21f,
        1060f to 21f,
        -1060f to -21f,
        21f to -1060f,
        -21f to 1060f,
    )

    // Railway tracks line along South side running across the entire 12 km² map!
    const val RAIL_Z = 96f
    const val TRAIN_LENGTH_BACK = 53.5f
    const val TRAIN_LENGTH_FRONT = 7.0f
    const val TRAIN_LOOP_MIN_X = -260f
    const val TRAIN_LOOP_MAX_X = 280f

    // Bank robbery, Police Station (arrest respawn), Hospital (death respawn)
    const val BANK_X = -24f
    const val BANK_Z = 34f
    const val BANK_ROB_X = -24f
    const val BANK_ROB_Z = 22.5f
    const val BANK_ROB_RADIUS = 7.2f
    const val BANK_ROB_REWARD = 1500

    const val POLICE_X = 46f
    const val POLICE_Z = 44f
    const val POLICE_SPAWN_X = 46f
    const val POLICE_SPAWN_Z = 54.5f

    const val HOSPITAL_X = -92f
    const val HOSPITAL_Z = -26f
    const val HOSPITAL_SPAWN_X = -92f
    const val HOSPITAL_SPAWN_Z = -13.5f

    // Flagpoles at Central Square
    val flagPositions: List<Pair<Float, Float>> = listOf(
        -7.5f to -7.5f,
        7.5f to -7.5f,
        0f to -30f,
    )

    // Golden Ukrainian wheat fields surrounding the village across the 12 km² zone
    val wheatFields: List<WheatField> = listOf(
        WheatField(-380f, -260f, 110f, 80f),
        WheatField(380f, -260f, 115f, 85f),
        WheatField(-420f, 340f, 120f, 90f),
        WheatField(420f, 360f, 115f, 85f),
        WheatField(0f, -520f, 140f, 85f),
        WheatField(0f, 520f, 140f, 85f),
        WheatField(-620f, 0f, 80f, 130f),
        WheatField(620f, 0f, 80f, 130f),
        // Outer 12 km² vast golden steppe fields
        WheatField(-860f, -720f, 200f, 150f),
        WheatField(860f, -720f, 200f, 150f),
        WheatField(-860f, 760f, 210f, 160f),
        WheatField(860f, 760f, 210f, 160f),
        WheatField(-1380f, -340f, 180f, 220f),
        WheatField(1380f, 340f, 180f, 220f),
        WheatField(-340f, -1380f, 220f, 160f),
        WheatField(340f, 1380f, 220f, 160f),
    )

    val roads: List<RoadRect> = buildList {
        // Central Square paved plaza
        add(RoadRect(0f, 0f, 24f, 24f, horizontal = true, isSidewalk = true))

        // Main avenue: вул. Броварська (full East-West highway across 3.36 km!)
        add(RoadRect(0f, 0f, 1680f, 8.2f, horizontal = true))
        // Cross avenue: вул. Соборна (full North-South highway across 3.28 km!)
        add(RoadRect(0f, 0f, 8.2f, 1640f, horizontal = false))

        // Inner town streets
        add(RoadRect(0f, -56f, 260f, 6.0f, horizontal = true))
        add(RoadRect(0f, 64f, 260f, 6.0f, horizontal = true))
        add(RoadRect(-68f, 4f, 6.0f, 140f, horizontal = false))
        add(RoadRect(68f, 34f, 6.0f, 120f, horizontal = false))

        // Inner Ring Boulevard (±260m)
        add(RoadRect(0f, -260f, 260f, 6.8f, horizontal = true))
        add(RoadRect(0f, 260f, 260f, 6.8f, horizontal = true))
        add(RoadRect(-260f, 0f, 6.8f, 260f, horizontal = false))
        add(RoadRect(260f, 0f, 6.8f, 260f, horizontal = false))

        // Middle Highway / Об'їзна (±560m)
        add(RoadRect(0f, -560f, 560f, 7.6f, horizontal = true))
        add(RoadRect(0f, 560f, 560f, 7.6f, horizontal = true))
        add(RoadRect(-560f, 0f, 7.6f, 560f, horizontal = false))
        add(RoadRect(560f, 0f, 7.6f, 560f, horizontal = false))

        // Outer Mega-Highway / Кільцева 12 км² (±1100m)
        add(RoadRect(0f, -1100f, 1100f, 8.4f, horizontal = true))
        add(RoadRect(0f, 1100f, 1100f, 8.4f, horizontal = true))
        add(RoadRect(-1100f, 0f, 8.4f, 1100f, horizontal = false))
        add(RoadRect(1100f, 0f, 8.4f, 1100f, horizontal = false))
    }

    val buildings: List<Building> = buildList {
        // --- CENTRAL VELYKA DYMERKA ---
        add(Building("monument", "Центральна площа", BuildingKind.MONUMENT, 0f, 0f, 2.6f, 2.6f, 3.4f, Color.rgb(218, 212, 198), Color.rgb(255, 198, 45)))
        add(Building("fora", "ФОРА Супермаркет", BuildingKind.FORA, -30f, -24f, 12f, 8f, 6.8f, Color.rgb(240, 244, 240), Color.rgb(34, 152, 82)))
        add(Building("school", "Димерський Ліцей", BuildingKind.SCHOOL, 36f, -25f, 15f, 8.5f, 9.5f, Color.rgb(236, 198, 128), Color.rgb(165, 68, 52), true))
        add(Building("cafe", "Кафе і Пекарня", BuildingKind.CAFE, 24f, 22f, 7.5f, 6f, 5.4f, Color.rgb(245, 224, 196), Color.rgb(214, 102, 48), true))
        add(Building("atb", "АТБ Маркет", BuildingKind.ATB, 46f, 24f, 10.5f, 7.2f, 6.2f, Color.rgb(228, 234, 244), Color.rgb(18, 66, 152)))
        add(Building("novaposhta", "Нова Пошта №1", BuildingKind.NOVA_POSHTA, -48f, -22f, 6.5f, 5.5f, 4.9f, Color.rgb(246, 244, 244), Color.rgb(220, 32, 42)))
        add(Building("townhall", "Селищна рада", BuildingKind.TOWN_HALL, -26f, -40f, 9.5f, 6.2f, 8.6f, Color.rgb(242, 236, 222), Color.rgb(52, 86, 138), true))
        add(Building("pharmacy", "Аптека", BuildingKind.PHARMACY, 18f, 38f, 5.2f, 4.5f, 4.6f, Color.rgb(242, 248, 244), Color.rgb(28, 152, 78)))
        add(Building("gas", "АЗС Димерка", BuildingKind.GAS_STATION, -46f, 29f, 6.5f, 4.2f, 5.0f, Color.rgb(238, 240, 246), Color.rgb(22, 134, 222)))
        add(Building("church", "Свято-Покровський храм", BuildingKind.CHURCH, 0f, -84f, 8.5f, 10f, 11.5f, Color.rgb(250, 248, 242), Color.rgb(245, 192, 34)))
        add(Building("station", "Станція В. Димерка", BuildingKind.STATION, -24f, 82f, 15f, 4.8f, 5.4f, Color.rgb(214, 226, 238), Color.rgb(42, 114, 178), true))
        add(Building("bank", "БАНК Димерки", BuildingKind.BANK, BANK_X, BANK_Z, 10.5f, 7.0f, 9.2f, Color.rgb(232, 236, 242), Color.rgb(24, 134, 72)))
        add(Building("police_station", "Поліцейський відділок", BuildingKind.POLICE_STATION, POLICE_X, POLICE_Z, 10.5f, 6.8f, 8.2f, Color.rgb(214, 224, 242), Color.rgb(24, 62, 142)))
        add(Building("hospital", "Лікарня", BuildingKind.HOSPITAL, HOSPITAL_X, HOSPITAL_Z, 11.5f, 8.0f, 10.2f, Color.rgb(246, 248, 250), Color.rgb(214, 48, 56)))

        // East residential high-rises
        add(Building("apt_1", "Квартал на Броварській", BuildingKind.APARTMENT, 96f, 22f, 8.5f, 11f, 15.5f, Color.rgb(212, 204, 188), Color.rgb(92, 98, 108)))
        add(Building("apt_2", "Новобудова", BuildingKind.APARTMENT, 96f, -18f, 7.5f, 8.5f, 18.0f, Color.rgb(228, 196, 176), Color.rgb(86, 94, 106)))
        add(Building("apt_3", "ЖК Димерка", BuildingKind.APARTMENT, 134f, 26f, 10f, 10f, 17.5f, Color.rgb(222, 226, 234), Color.rgb(74, 88, 108)))
        add(Building("apt_4", "ЖК Соборний", BuildingKind.APARTMENT, 134f, -26f, 10f, 9f, 16.0f, Color.rgb(232, 212, 192), Color.rgb(86, 94, 106)))

        // West industrial & warehouse zone (Промзона)
        add(Building("wh_1", "Промзона / Склад", BuildingKind.WAREHOUSE, -138f, 26f, 16f, 10f, 8.5f, Color.rgb(174, 180, 190), Color.rgb(84, 96, 114)))
        add(Building("wh_2", "Автобаза", BuildingKind.WAREHOUSE, -138f, -26f, 18f, 10f, 7.8f, Color.rgb(188, 182, 172), Color.rgb(98, 86, 76)))
        add(Building("wh_3", "Елеватор / Ангар", BuildingKind.WAREHOUSE, -206f, 34f, 18f, 12f, 10.5f, Color.rgb(196, 202, 210), Color.rgb(66, 98, 138)))
        add(Building("water_tower_1", "Водонапірна вежа", BuildingKind.WATER_TOWER, -172f, -110f, 3.8f, 3.8f, 18.5f, Color.rgb(172, 178, 186), Color.rgb(34, 118, 188)))
        add(Building("water_tower_2", "Водонапірна вежа", BuildingKind.WATER_TOWER, 210f, 170f, 3.8f, 3.8f, 17.5f, Color.rgb(172, 178, 186), Color.rgb(34, 118, 188)))
        add(Building("water_tower_3", "Водонапірна вежа Пн", BuildingKind.WATER_TOWER, -620f, -610f, 4.2f, 4.2f, 20.5f, Color.rgb(172, 178, 186), Color.rgb(34, 118, 188)))
        add(Building("water_tower_4", "Водонапірна вежа Пд", BuildingKind.WATER_TOWER, 620f, 610f, 4.2f, 4.2f, 20.5f, Color.rgb(172, 178, 186), Color.rgb(34, 118, 188)))

        val wallPalette = listOf(
            Color.rgb(246, 238, 218),
            Color.rgb(226, 238, 224),
            Color.rgb(244, 226, 206),
            Color.rgb(232, 238, 248),
            Color.rgb(248, 242, 232),
        )
        val roofPalette = listOf(
            Color.rgb(178, 68, 52),
            Color.rgb(62, 128, 86),
            Color.rgb(62, 104, 152),
            Color.rgb(188, 92, 46),
            Color.rgb(94, 72, 62),
        )

        var houseIdx = 0
        // North-West private sector
        for (ix in 0 until 4) {
            for (iz in 0 until 3) {
                val hx = -112f - ix * 36f
                val hz = -92f - iz * 44f
                add(Building("hnw_$houseIdx", "Приватний сектор", BuildingKind.HOUSE, hx, hz, 5.8f, 4.8f, 4.3f + (houseIdx % 2) * 0.4f, wallPalette[houseIdx % wallPalette.size], roofPalette[houseIdx % roofPalette.size], true))
                houseIdx++
            }
        }
        // North-East private sector
        for (ix in 0 until 4) {
            for (iz in 0 until 3) {
                val hx = 132f + ix * 38f
                val hz = -92f - iz * 44f
                add(Building("hne_$houseIdx", "Дачний масив", BuildingKind.HOUSE, hx, hz, 5.8f, 4.8f, 4.2f + (houseIdx % 3) * 0.35f, wallPalette[houseIdx % wallPalette.size], roofPalette[houseIdx % roofPalette.size], true))
                houseIdx++
            }
        }
        // South-West private sector
        for (ix in 0 until 4) {
            for (iz in 0 until 3) {
                val hx = -104f - ix * 38f
                val hz = 132f + iz * 38f
                add(Building("hsw_$houseIdx", "Південний квартал", BuildingKind.HOUSE, hx, hz, 5.8f, 4.8f, 4.2f, wallPalette[houseIdx % wallPalette.size], roofPalette[houseIdx % roofPalette.size], true))
                houseIdx++
            }
        }
        // South-East private sector
        for (ix in 0 until 4) {
            for (iz in 0 until 3) {
                val hx = 104f + ix * 38f
                val hz = 132f + iz * 38f
                add(Building("hse_$houseIdx", "Залізничний масив", BuildingKind.HOUSE, hx, hz, 5.6f, 4.8f, 4.4f, wallPalette[houseIdx % wallPalette.size], roofPalette[houseIdx % roofPalette.size], true))
                houseIdx++
            }
        }
        // Outer satellite village clusters along the 12 km² highways
        val clusters = listOf(
            -420f to -38f, -455f to 38f, 415f to -38f, 455f to 38f,
            -42f to -380f, 42f to -415f, -42f to 380f, 42f to 415f,
            -320f to -315f, 320f to -315f, -320f to 315f, 320f to 315f,
            // Far 12 km² villages (Богданівка, Залісся, Шевченкове напрямки)
            -920f to -42f, -960f to 42f, 920f to -42f, 960f to 42f,
            -46f to -920f, 46f to -960f, -46f to 920f, 46f to 960f,
            -1150f to -1150f, 1150f to -1150f, -1150f to 1150f, 1150f to 1150f,
        )
        clusters.forEachIndexed { idx, (cx, cz) ->
            add(Building("out_h_$idx", "Околиця Димерки", BuildingKind.HOUSE, cx, cz, 6.2f, 5.2f, 4.6f, wallPalette[idx % wallPalette.size], roofPalette[idx % roofPalette.size], true))
            add(Building("out_h2_$idx", "Околиця Димерки", BuildingKind.HOUSE, cx + 22f, cz, 5.5f, 4.8f, 4.2f, wallPalette[(idx + 1) % wallPalette.size], roofPalette[(idx + 2) % roofPalette.size], true))
        }
        // Far highway hubs & industrial warehouses on the 12 km² mega-ring
        add(Building("mega_wh_e", "Логістичний центр Схід", BuildingKind.WAREHOUSE, 820f, 40f, 22f, 12f, 10f, Color.rgb(184, 192, 204), Color.rgb(42, 92, 152)))
        add(Building("mega_wh_w", "Агробаза Захід", BuildingKind.WAREHOUSE, -820f, -40f, 22f, 12f, 10f, Color.rgb(196, 188, 174), Color.rgb(112, 82, 52)))
        add(Building("mega_apt_n", "Північний квартал", BuildingKind.APARTMENT, 46f, -720f, 10f, 10f, 17f, Color.rgb(220, 224, 234), Color.rgb(74, 88, 108)))
        add(Building("mega_apt_s", "Південний квартал", BuildingKind.APARTMENT, -46f, 720f, 10f, 10f, 16f, Color.rgb(232, 212, 192), Color.rgb(86, 94, 106)))
        add(Building("mega_station_e", "Зупинка Лісова", BuildingKind.STATION, 820f, 82f, 14f, 4.6f, 5.2f, Color.rgb(214, 226, 238), Color.rgb(42, 114, 178), true))
        add(Building("mega_station_w", "Зупинка Парникова", BuildingKind.STATION, -820f, 82f, 14f, 4.6f, 5.2f, Color.rgb(214, 226, 238), Color.rgb(42, 114, 178), true))

        // Gas stations matching gasPads
        add(Building("out_gas_e", "АЗС Східна", BuildingKind.GAS_STATION, 360f, 32f, 6.5f, 4.2f, 5.0f, Color.rgb(238, 240, 246), Color.rgb(22, 134, 222)))
        add(Building("out_gas_w", "АЗС Броварська", BuildingKind.GAS_STATION, -360f, -32f, 6.5f, 4.2f, 5.0f, Color.rgb(238, 240, 246), Color.rgb(22, 134, 222)))
        add(Building("out_gas_me", "АЗС Траса Схід", BuildingKind.GAS_STATION, 1060f, 32f, 6.5f, 4.2f, 5.0f, Color.rgb(238, 240, 246), Color.rgb(22, 134, 222)))
        add(Building("out_gas_mw", "АЗС Траса Захід", BuildingKind.GAS_STATION, -1060f, -32f, 6.5f, 4.2f, 5.0f, Color.rgb(238, 240, 246), Color.rgb(22, 134, 222)))
        add(Building("out_gas_mn", "АЗС Північ", BuildingKind.GAS_STATION, 32f, -1060f, 6.5f, 4.2f, 5.0f, Color.rgb(238, 240, 246), Color.rgb(22, 134, 222)))
        add(Building("out_gas_ms", "АЗС Південь", BuildingKind.GAS_STATION, -32f, 1060f, 6.5f, 4.2f, 5.0f, Color.rgb(238, 240, 246), Color.rgb(22, 134, 222)))

        add(Building("out_fora_n", "Маркет Північ", BuildingKind.ATB, 34f, -320f, 10f, 7f, 6.0f, Color.rgb(228, 234, 244), Color.rgb(18, 66, 152)))
        add(Building("out_cafe_s", "Придорожнє Кафе", BuildingKind.CAFE, -34f, 320f, 7.5f, 6f, 5.2f, Color.rgb(245, 224, 196), Color.rgb(214, 102, 48), true))
        add(Building("out_fora_far_e", "ФОРА Траса", BuildingKind.FORA, 1140f, -42f, 12f, 8f, 6.8f, Color.rgb(240, 244, 240), Color.rgb(34, 152, 82)))
        add(Building("out_np_far_w", "Нова Пошта №2", BuildingKind.NOVA_POSHTA, -1140f, 42f, 7f, 5.8f, 5.0f, Color.rgb(246, 244, 244), Color.rgb(220, 32, 42)))
    }

    val busStops: List<Pair<Float, Float>> = listOf(
        18f to -10.5f,
        -28f to 10.5f,
        180f to -10.5f,
        -180f to 10.5f,
        -10.5f to -180f,
        10.5f to 180f,
        680f to -10.5f,
        -680f to 10.5f,
        1180f to -10.5f,
        -1180f to 10.5f,
    )

    val props: List<WorldProp> = buildList {
        // Central Square flowerbeds & benches
        add(WorldProp(PropKind.FLOWERBED, -13f, -13f))
        add(WorldProp(PropKind.FLOWERBED, 13f, -13f))
        add(WorldProp(PropKind.FLOWERBED, -13f, 13f))
        add(WorldProp(PropKind.FLOWERBED, 13f, 13f))
        add(WorldProp(PropKind.BENCH, -10f, 16f, yaw = 0f))
        add(WorldProp(PropKind.BENCH, 10f, 16f, yaw = 0f))
        add(WorldProp(PropKind.BENCH, -16f, -10f, yaw = 90f))
        add(WorldProp(PropKind.BENCH, 16f, -10f, yaw = -90f))

        // Park benches near the Lake
        add(WorldProp(PropKind.BENCH, LAKE_X - LAKE_HALF_W - 4f, LAKE_Z - 6f, yaw = 90f))
        add(WorldProp(PropKind.BENCH, LAKE_X - LAKE_HALF_W - 4f, LAKE_Z + 8f, yaw = 90f))
        add(WorldProp(PropKind.BENCH, LAKE_X, LAKE_Z + LAKE_HALF_D + 4f, yaw = 180f))

        // Traffic lights at main intersections
        val intersections = listOf(
            0f to 0f, 0f to -56f, 0f to 64f, -68f to 0f, 68f to 0f,
            260f to 0f, -260f to 0f, 560f to 0f, -560f to 0f, 1100f to 0f, -1100f to 0f,
        )
        for ((ix, iz) in intersections) {
            add(WorldProp(PropKind.TRAFFIC_LIGHT, ix + 10.5f, iz + 10.5f, yaw = 0f))
            add(WorldProp(PropKind.TRAFFIC_LIGHT, ix - 10.5f, iz - 10.5f, yaw = 180f))
        }

        // Wooden fences along private yards
        for (fx in listOf(-86f, -96f, 86f, 96f, -120f, 120f)) {
            add(WorldProp(PropKind.FENCE, fx, -11.5f, yaw = 0f))
            add(WorldProp(PropKind.FENCE, fx, 11.5f, yaw = 0f))
        }

        // Highway billboards across the 12 km² map
        add(WorldProp(PropKind.BILLBOARD, 115f, -12f, yaw = 0f))
        add(WorldProp(PropKind.BILLBOARD, -115f, 12f, yaw = 180f))
        add(WorldProp(PropKind.BILLBOARD, 12f, -140f, yaw = 90f))
        add(WorldProp(PropKind.BILLBOARD, -12f, 160f, yaw = -90f))
        add(WorldProp(PropKind.BILLBOARD, 310f, -12f, yaw = 0f))
        add(WorldProp(PropKind.BILLBOARD, -310f, 12f, yaw = 180f))
        add(WorldProp(PropKind.BILLBOARD, 740f, -12f, yaw = 0f))
        add(WorldProp(PropKind.BILLBOARD, -740f, 12f, yaw = 180f))
        add(WorldProp(PropKind.BILLBOARD, 1180f, -12f, yaw = 0f))
        add(WorldProp(PropKind.BILLBOARD, -1180f, 12f, yaw = 180f))

        // Golden hay bales scattered around all 16 wheat fields!
        for (wf in wheatFields) {
            add(WorldProp(PropKind.HAY_BALE, wf.x - 18f, wf.z + 12f, yaw = 20f))
            add(WorldProp(PropKind.HAY_BALE, wf.x - 14f, wf.z + 15f, yaw = 45f))
            add(WorldProp(PropKind.HAY_BALE, wf.x + 22f, wf.z - 16f, yaw = 80f))
            add(WorldProp(PropKind.HAY_BALE, wf.x + 26f, wf.z - 12f, yaw = 10f))
        }
    }

    val ramps: List<RampProp> = listOf(
        RampProp(x = 34f, z = 0f, halfW = 3.2f, halfL = 5.5f, height = 2.4f, yaw = 90f),
        RampProp(x = -34f, z = 64f, halfW = 3.2f, halfL = 5.0f, height = 2.2f, yaw = -90f),
        RampProp(x = 68f, z = 24f, halfW = 3.0f, halfL = 5.0f, height = 2.5f, yaw = 0f),
        RampProp(x = -68f, z = -22f, halfW = 3.0f, halfL = 5.0f, height = 2.2f, yaw = 180f),
        RampProp(x = 180f, z = 0f, halfW = 3.6f, halfL = 6.5f, height = 3.0f, yaw = 90f),
        RampProp(x = -180f, z = 0f, halfW = 3.6f, halfL = 6.5f, height = 3.0f, yaw = -90f),
        RampProp(x = 0f, z = -190f, halfW = 3.6f, halfL = 6.5f, height = 3.0f, yaw = 180f),
        RampProp(x = 0f, z = 200f, halfW = 3.6f, halfL = 6.5f, height = 3.0f, yaw = 0f),
        // BMX stunt ramp right beside Central Square!
        RampProp(x = 12f, z = 19f, halfW = 2.4f, halfL = 4.0f, height = 1.65f, yaw = 90f),
        // Outer highway mega-ramps
        RampProp(x = 680f, z = 0f, halfW = 4.0f, halfL = 7.2f, height = 3.5f, yaw = 90f),
        RampProp(x = -680f, z = 0f, halfW = 4.0f, halfL = 7.2f, height = 3.5f, yaw = -90f),
        RampProp(x = 0f, z = -760f, halfW = 4.0f, halfL = 7.2f, height = 3.5f, yaw = 180f),
        RampProp(x = 0f, z = 760f, halfW = 4.0f, halfL = 7.2f, height = 3.5f, yaw = 0f),
    )

    val trees: List<TreeProp> = buildList {
        // Park around the lake
        for (i in 0 until 16) {
            val a = i * (2f * Math.PI.toFloat() / 16f)
            add(TreeProp(LAKE_X + cos(a) * (LAKE_HALF_W + 9.5f), LAKE_Z + sin(a) * (LAKE_HALF_D + 9.0f), 1.0f + (i % 3) * 0.2f, isPine = i % 2 == 0))
        }
        // Alley along Brovarska ave across 12 km² (spaced efficiently)
        for (x in -1320..1320 step 56) {
            if (kotlin.math.abs(x) < 28) continue
            add(TreeProp(x.toFloat(), 14.5f, 1.05f + ((x / 56).and(1)) * 0.24f, isPine = (x / 56) % 3 == 0))
            add(TreeProp(x.toFloat(), -14.5f, 1.0f + ((x / 56).and(1)) * 0.2f, isPine = (x / 56) % 2 == 0))
        }
        // Alley along Soborna ave
        for (z in -1240..1240 step 58) {
            if (kotlin.math.abs(z) < 28 || kotlin.math.abs(z - RAIL_Z.toInt()) < 16) continue
            add(TreeProp(14.5f, z.toFloat(), 1.05f, isPine = (z / 58) % 2 == 0))
            add(TreeProp(-14.5f, z.toFloat(), 1.0f, isPine = (z / 58) % 3 == 0))
        }
        // Scenic pine groves around the 12 km² perimeter
        for (i in 0 until 96) {
            val angle = i * (2f * Math.PI.toFloat() / 96f)
            val rad = 1480f + (i % 4) * 48f
            add(TreeProp(cos(angle) * rad, sin(angle) * rad, 2.1f + (i % 3) * 0.35f, isPine = true))
        }
    }

    val lamps: List<LampProp> = buildList {
        for (x in -680..680 step 52) {
            if (kotlin.math.abs(x) < 16) continue
            add(LampProp(x.toFloat(), 9.8f, 180f))
            add(LampProp(x.toFloat(), -9.8f, 0f))
        }
        for (z in -640..640 step 54) {
            if (kotlin.math.abs(z) < 16) continue
            add(LampProp(9.8f, z.toFloat(), -90f))
            add(LampProp(-9.8f, z.toFloat(), 90f))
        }
    }

    val landmarks: List<WorldLandmark> = listOf(
        WorldLandmark("Центральна площа", 0f, 0f, Color.rgb(255, 198, 45)),
        WorldLandmark("ФОРА Супермаркет", -30f, -24f, Color.rgb(34, 152, 82)),
        WorldLandmark("АТБ Маркет", 46f, 24f, Color.rgb(24, 92, 198)),
        WorldLandmark("Нова Пошта №1", -48f, -22f, Color.rgb(220, 32, 42)),
        WorldLandmark("Селищна рада", -26f, -40f, Color.rgb(255, 214, 52)),
        WorldLandmark("Димерський Ліцей", 36f, -25f, Color.rgb(236, 178, 72)),
        WorldLandmark("Свято-Покровський храм", 0f, -84f, Color.rgb(255, 214, 72)),
        WorldLandmark("АЗС Димерка", -46f, 18f, Color.rgb(42, 168, 255)),
        WorldLandmark("Озеро / Ставок", LAKE_X, LAKE_Z, Color.rgb(52, 178, 245)),
        WorldLandmark("Станція В. Димерка", -24f, 82f, Color.rgb(112, 178, 240)),
        WorldLandmark("Кафе і Пекарня", 24f, 22f, Color.rgb(245, 134, 62)),
        WorldLandmark("Аптека", 18f, 38f, Color.rgb(28, 152, 78)),
        WorldLandmark("БАНК Димерки", BANK_X, BANK_Z, Color.rgb(255, 208, 38)),
        WorldLandmark("Поліцейський відділок", POLICE_X, POLICE_Z, Color.rgb(52, 128, 255)),
        WorldLandmark("Лікарня", HOSPITAL_X, HOSPITAL_Z, Color.rgb(255, 68, 78)),
        WorldLandmark("Промзона / Склади", -138f, 26f, Color.rgb(168, 178, 192)),
        WorldLandmark("ЖК Димерка", 134f, 26f, Color.rgb(222, 226, 234)),
        WorldLandmark("Пшеничні поля", -380f, -260f, Color.rgb(248, 208, 62)),
        WorldLandmark("АЗС Східна", 360f, 32f, Color.rgb(42, 168, 255)),
        WorldLandmark("АЗС Броварська", -360f, -32f, Color.rgb(42, 168, 255)),
        WorldLandmark("Зупинка Лісова", 820f, 82f, Color.rgb(112, 178, 240)),
        WorldLandmark("Зупинка Парникова", -820f, 82f, Color.rgb(112, 178, 240)),
        WorldLandmark("Логіст. центр Схід", 820f, 40f, Color.rgb(168, 178, 192)),
        WorldLandmark("Агробаза Захід", -820f, -40f, Color.rgb(196, 188, 174)),
        WorldLandmark("Траса Кільцева 12 км²", 1100f, 0f, Color.rgb(255, 208, 62)),
    )

    val missionStarts: List<MissionStartMarker> = listOf(
        MissionStartMarker(MissionType.DELIVERY, 20f, 12f, "Доставка піци", 450),
        MissionStartMarker(MissionType.RACE, -14f, 0f, "Перегони по Броварській", 750),
        MissionStartMarker(MissionType.TOUR, 0f, -26f, "Тур по Димерці", 600),
    )

    val patrolWaypoints: List<Pair<Float, Float>> = listOf(
        0f to -56f, -68f to -56f, -68f to 64f, 68f to 64f, 68f to 0f, 260f to 0f,
        260f to -260f, -260f to -260f, -260f to 260f, 260f to 260f,
    )

    val trafficLoopWaypoints: List<Pair<Float, Float>> = listOf(
        -260f to 0f, 260f to 0f, 260f to 260f, -260f to 260f,
    )

    fun districtName(x: Float, z: Float): String {
        val dist = kotlin.math.hypot(x, z)
        return when {
            dist < 65f -> "Центр • $AREA_LABEL"
            x < -100f && kotlin.math.abs(z) < 90f && dist < 350f -> "Промзона • $AREA_LABEL"
            x > 100f && kotlin.math.abs(z) < 90f && dist < 350f -> "ЖК / Ставок • $AREA_LABEL"
            z > 82f && z < 160f -> "Залізниця • $AREA_LABEL"
            dist < 300f -> "Приватний сектор • $AREA_LABEL"
            dist < 850f -> "Поля і траси • $AREA_LABEL"
            else -> "Околиці 12 км²"
        }
    }

    fun createMission(type: MissionType): ActiveMission = when (type) {
        MissionType.DELIVERY -> ActiveMission(
            type = type,
            title = "Доставка піци по Димерці",
            checkpoints = listOf(
                MissionCheckpoint(-30f, -10f, "ФОРА"),
                MissionCheckpoint(46f, 10f, "АТБ"),
                MissionCheckpoint(36f, -10f, "Ліцей"),
                MissionCheckpoint(-24f, 64f, "Станція"),
                MissionCheckpoint(24f, 10f, "Кафе"),
            ),
            timeLeft = 85f,
            reward = 450,
        )
        MissionType.RACE -> ActiveMission(
            type = type,
            title = "Гран-прі Броварської",
            checkpoints = listOf(
                MissionCheckpoint(140f, 0f, "Східна пряма"),
                MissionCheckpoint(260f, 0f, "Кільце Схід"),
                MissionCheckpoint(260f, 260f, "Південний поворот"),
                MissionCheckpoint(-260f, 260f, "Західна траса"),
                MissionCheckpoint(-260f, 0f, "Броварський виїзд"),
                MissionCheckpoint(0f, 0f, "Фініш на площі"),
            ),
            timeLeft = 115f,
            reward = 750,
        )
        MissionType.TOUR -> ActiveMission(
            type = type,
            title = "Великий тур по Димерці",
            checkpoints = listOf(
                MissionCheckpoint(0f, -64f, "Храм"),
                MissionCheckpoint(-48f, -10f, "Нова Пошта"),
                MissionCheckpoint(-46f, 18f, "АЗС"),
                MissionCheckpoint(48f, -48f, "Ставок"),
                MissionCheckpoint(0f, 14f, "Центральна площа"),
            ),
            timeLeft = 95f,
            reward = 600,
        )
    }

    fun createInitialVehicles(): MutableList<VehicleState> = mutableListOf(
        VehicleState(1, VehicleType.CLASSIC, -12f, 0f, 14f, 90f, color = Color.rgb(224, 52, 56), isPlayerOwned = true),
        // Ready-to-ride BMX stunt bicycle right beside the heroes on spawn!
        VehicleState(12, VehicleType.BICYCLE, 5.8f, 0f, 14.4f, 180f, color = Color.rgb(255, 208, 28), isPlayerOwned = true),
        VehicleState(13, VehicleType.BICYCLE, -14f, 0f, 82f, 90f, color = Color.rgb(34, 218, 178), isPlayerOwned = true),
        VehicleState(2, VehicleType.MINIBUS, 28f, 0f, -3.5f, -90f, color = Color.rgb(252, 198, 28), isTrafficAi = true, aiTargetIndex = 0),
        VehicleState(3, VehicleType.SPORT, -20f, 0f, -10f, 0f, color = Color.rgb(255, 132, 24)),
        VehicleState(4, VehicleType.SUV, 34f, 0f, -11f, 90f, color = Color.rgb(42, 118, 78)),
        VehicleState(5, VehicleType.SCOOTER, 18f, 0f, 14f, -45f, color = Color.rgb(42, 214, 158)),
        VehicleState(6, VehicleType.CLASSIC, -18f, 0f, 64f, 90f, color = Color.rgb(48, 156, 232), isTrafficAi = true, aiTargetIndex = 2),
        VehicleState(9, VehicleType.SUV, 68f, 0f, 22f, 180f, color = Color.rgb(232, 238, 244), isTrafficAi = true, aiTargetIndex = 1),
        VehicleState(10, VehicleType.SPORT, 140f, 0f, 3.5f, 90f, color = Color.rgb(255, 62, 112), isTrafficAi = true, aiTargetIndex = 1),
        VehicleState(11, VehicleType.MINIBUS, -150f, 0f, -3.5f, 90f, color = Color.rgb(252, 198, 28), isTrafficAi = true, aiTargetIndex = 1),
        VehicleState(7, VehicleType.POLICE, -52f, 0f, -56f, 90f, color = Color.rgb(245, 248, 255), aiTargetIndex = 0),
        VehicleState(8, VehicleType.POLICE, 68f, 0f, 44f, 180f, color = Color.rgb(245, 248, 255), aiTargetIndex = 4),
        VehicleState(14, VehicleType.POLICE, 38f, 0f, 55f, 90f, color = Color.rgb(245, 248, 255), aiTargetIndex = 3),
        VehicleState(15, VehicleType.POLICE, 54f, 0f, 55f, -90f, color = Color.rgb(245, 248, 255), aiTargetIndex = 4),
    )

    fun createInitialNpcs(): MutableList<NpcPedestrian> = buildList {
        val shirts = listOf(
            Color.rgb(232, 82, 74), Color.rgb(52, 134, 218), Color.rgb(245, 196, 48),
            Color.rgb(56, 178, 112), Color.rgb(168, 92, 218), Color.rgb(244, 244, 248),
            Color.rgb(242, 128, 42), Color.rgb(44, 52, 68),
        )
        val pants = listOf(Color.rgb(42, 54, 78), Color.rgb(34, 36, 44), Color.rgb(88, 72, 58), Color.rgb(56, 86, 128))
        val hairs = listOf(Color.rgb(62, 42, 26), Color.rgb(34, 26, 20), Color.rgb(168, 128, 68), Color.rgb(122, 64, 38))
        val skins = listOf(Color.rgb(234, 196, 168), Color.rgb(224, 182, 152), Color.rgb(242, 208, 182))

        val spots = mutableListOf<Triple<Float, Float, Boolean>>()
        // Central sidewalks along Brovarska
        for (x in -180..180 step 20) {
            if (kotlin.math.abs(x) < 10) continue
            spots.add(Triple(x.toFloat(), 11.2f, true))
            spots.add(Triple(x.toFloat(), -11.2f, true))
        }
        // Central sidewalks along Soborna
        for (z in -160..160 step 22) {
            if (kotlin.math.abs(z) < 12 || kotlin.math.abs(z - RAIL_Z.toInt()) < 12) continue
            spots.add(Triple(11.2f, z.toFloat(), false))
            spots.add(Triple(-11.2f, z.toFloat(), false))
        }
        // Near Central Square right in front of spawn so player can interact quickly
        spots.add(Triple(-6f, 8.5f, true))
        spots.add(Triple(8f, 9.5f, true))
        spots.add(Triple(0f, 18f, true))
        // Around the Lake park & Station platform
        spots.add(Triple(LAKE_X - LAKE_HALF_W - 6f, LAKE_Z, false))
        spots.add(Triple(LAKE_X - 10f, LAKE_Z + LAKE_HALF_D + 6f, true))
        spots.add(Triple(-22f, 88f, true))
        spots.add(Triple(-12f, 88f, true))
        // Outer village stops
        spots.add(Triple(816f, 88f, true))
        spots.add(Triple(-816f, 88f, true))
        spots.add(Triple(352f, 14f, true))
        spots.add(Triple(-352f, -14f, true))

        spots.forEachIndexed { idx, (px, pz, axisX) ->
            add(
                NpcPedestrian(
                    id = idx + 1,
                    x = px, z = pz,
                    yaw = if (axisX) 90f else 0f,
                    speed = 1.6f + (idx % 4) * 0.35f,
                    walkPhase = (idx * 1.1f),
                    shirtColor = shirts[idx % shirts.size],
                    pantsColor = pants[idx % pants.size],
                    hairColor = hairs[idx % hairs.size],
                    skinColor = skins[idx % skins.size],
                    homeX = px, homeZ = pz,
                    axisX = axisX,
                    patrolDist = 14f + (idx % 5) * 6f,
                    dir = if (idx % 2 == 0) 1f else -1f,
                ),
            )
        }
    }.toMutableList()

    fun createInitialCoins(): MutableList<CoinProp> = buildList {
        val pts = mutableListOf(
            0f to 16f, 16f to 0f, -16f to 0f, 0f to -16f,
            -38f to 0f, 44f to 0f, 66f to 0f, -68f to 22f,
            -68f to -28f, -24f to -56f, 24f to -56f, 0f to -40f,
            0f to 36f, -30f to 64f, 26f to 64f, 68f to 32f,
            40f to -34f, -46f to 18f, 46f to 11f, -46f to -11f,
            140f to 0f, 220f to 0f, -140f to 0f, -220f to 0f,
            0f to 160f, 0f to -160f, 260f to 120f, -260f to -120f,
            560f to 0f, -560f to 0f, 0f to -560f, 0f to 560f,
            1100f to 0f, -1100f to 0f, 0f to -1100f, 0f to 1100f,
        )
        pts.forEachIndexed { idx, (cx, cz) ->
            add(CoinProp(id = idx + 1, x = cx, y = 1.25f, z = cz))
        }
    }.toMutableList()

    fun createInitialPickups(): MutableList<PickupItem> = mutableListOf(
        // Health kits (Аптечки)
        PickupItem(1, PickupKind.HEALTH, HOSPITAL_SPAWN_X - 4f, 1.15f, HOSPITAL_SPAWN_Z),
        PickupItem(2, PickupKind.HEALTH, 18f, 1.15f, 30.5f), // Near Pharmacy
        PickupItem(3, PickupKind.HEALTH, -8f, 1.15f, 19.5f), // Central Square
        PickupItem(4, PickupKind.HEALTH, -30f, 1.15f, -12.5f), // FORA
        PickupItem(5, PickupKind.HEALTH, 36f, 1.15f, -12.5f), // School
        PickupItem(6, PickupKind.HEALTH, -46f, 1.15f, 12.5f), // Gas station
        PickupItem(7, PickupKind.HEALTH, -24f, 1.15f, 72f), // Station
        PickupItem(8, PickupKind.HEALTH, 46f, 1.15f, 12.5f), // ATB
        PickupItem(9, PickupKind.HEALTH, 260f, 1.15f, -12f),
        PickupItem(10, PickupKind.HEALTH, -260f, 1.15f, 12f),
        // Body Armor (Бронежилети)
        PickupItem(101, PickupKind.ARMOR, POLICE_SPAWN_X + 5f, 1.15f, POLICE_SPAWN_Z),
        PickupItem(102, PickupKind.ARMOR, BANK_ROB_X - 7f, 1.15f, BANK_ROB_Z + 1f),
        PickupItem(103, PickupKind.ARMOR, 9.5f, 1.15f, 19.5f), // Central Square (easy to find!)
        PickupItem(104, PickupKind.ARMOR, -48f, 1.15f, -12.5f), // Nova Poshta
        PickupItem(105, PickupKind.ARMOR, 0f, 1.15f, -66f), // Church square
        PickupItem(106, PickupKind.ARMOR, -138f, 1.15f, 12f), // Industrial zone
        PickupItem(107, PickupKind.ARMOR, 108f, 1.15f, 12f), // East apartments
        PickupItem(108, PickupKind.ARMOR, HOSPITAL_SPAWN_X + 5f, 1.15f, HOSPITAL_SPAWN_Z),
    )

    fun createInitialOfficers(): MutableList<PoliceOfficer> = mutableListOf(
        // Officers guarding Police Station
        PoliceOfficer(1, POLICE_SPAWN_X - 5f, 0f, POLICE_SPAWN_Z + 2f, yaw = 0f, homeX = POLICE_SPAWN_X - 5f, homeZ = POLICE_SPAWN_Z + 2f, axisX = true, patrolDist = 9f),
        PoliceOfficer(2, POLICE_SPAWN_X + 5f, 0f, POLICE_SPAWN_Z + 4f, yaw = 180f, homeX = POLICE_SPAWN_X + 5f, homeZ = POLICE_SPAWN_Z + 4f, axisX = false, patrolDist = 7f),
        // Officer guarding the Bank!
        PoliceOfficer(3, BANK_ROB_X + 8.5f, 0f, BANK_ROB_Z - 1f, yaw = 90f, homeX = BANK_ROB_X + 6f, homeZ = BANK_ROB_Z - 1f, axisX = true, patrolDist = 10f),
        PoliceOfficer(4, BANK_ROB_X - 8.5f, 0f, BANK_ROB_Z - 3f, yaw = -90f, homeX = BANK_ROB_X - 6f, homeZ = BANK_ROB_Z - 3f, axisX = true, patrolDist = 9f),
        // Street patrol officers around Central Square, Station & Hospital
        PoliceOfficer(5, -14f, 0f, -12.5f, yaw = 90f, homeX = -14f, homeZ = -12.5f, axisX = true, patrolDist = 14f),
        PoliceOfficer(6, 16f, 0f, -12.5f, yaw = -90f, homeX = 16f, homeZ = -12.5f, axisX = true, patrolDist = 14f),
        PoliceOfficer(7, -14f, 0f, 70f, yaw = 90f, homeX = -14f, homeZ = 70f, axisX = true, patrolDist = 16f),
        PoliceOfficer(8, HOSPITAL_SPAWN_X + 4f, 0f, HOSPITAL_SPAWN_Z + 1f, yaw = 90f, homeX = HOSPITAL_SPAWN_X, homeZ = HOSPITAL_SPAWN_Z + 1f, axisX = true, patrolDist = 10f),
    )
}
