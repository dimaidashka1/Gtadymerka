package com.example.game

import android.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

object DymerkaWorldData {
    // 20 km wide x 20 km forward! (20,000m x 20,000m open world, zero water)
    const val WORLD_HALF = 10000f
    const val AREA_LABEL = "20×20 км"

    // Zero water (dry parkland instead of lake)
    const val LAKE_X = 76f
    const val LAKE_Z = -56f
    const val LAKE_HALF_W = 0f
    const val LAKE_HALF_D = 0f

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

    // Railway tracks line along South side running across the entire 20×20 km map!
    const val RAIL_Z = 96f
    const val TRAIN_LENGTH_BACK = 53.5f
    const val TRAIN_LENGTH_FRONT = 7.0f
    const val TRAIN_LOOP_MIN_X = -9880f
    const val TRAIN_LOOP_MAX_X = 9880f
    const val PLATFORM_HEIGHT = 0.68f

    val trainPlatforms: List<TrainPlatform> = listOf(
        TrainPlatform("plat_kyiv", "КИЇВ • Центральний вокзал", -8400f, RAIL_Z - 4.9f, 44f, 3.0f),
        TrainPlatform("plat_brovary", "Вокзал Бровари", -4800f, RAIL_Z - 4.7f, 36f, 2.8f),
        TrainPlatform("plat_parnykova", "Зупинка Парникова", -820f, RAIL_Z - 4.7f, 24f, 2.5f),
        TrainPlatform("plat_dymerka", "Станція Велика Димерка", -24f, RAIL_Z - 4.7f, 34f, 2.7f),
        TrainPlatform("plat_lisova", "Зупинка Лісова", 820f, RAIL_Z - 4.7f, 24f, 2.5f),
        TrainPlatform("plat_boryspil", "Станція Бориспіль", 6400f, RAIL_Z - 4.7f, 36f, 2.8f),
    )

    fun platformHeightAt(x: Float, z: Float): Float {
        for (i in 0 until trainPlatforms.size) {
            val p = trainPlatforms[i]
            if (kotlin.math.abs(x - p.x) <= p.halfW && kotlin.math.abs(z - p.z) <= p.halfD) {
                return PLATFORM_HEIGHT
            }
        }
        return 0f
    }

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

    // Hero Home & Save Point
    const val HOME_X = -46f
    const val HOME_Z = 46f
    const val HOME_SPAWN_X = -46f
    const val HOME_SPAWN_Z = 54.5f
    const val SAVE_X = -46f
    const val SAVE_Z = 54.5f

    // Military Base at the far northern edge of the 20×20 km map
    const val MILITARY_BASE_X = 210f
    const val MILITARY_BASE_Z = -8600f
    const val MILITARY_SPAWN_X = 165f
    const val MILITARY_SPAWN_Z = -8575f

    // Festive Christmas Tree (Ялинка) & Winter Fair Ice Rink — East Park Plaza, clear of all shops and roads!
    const val CHRISTMAS_TREE_X = 102f
    const val CHRISTMAS_TREE_Z = -104f
    const val CHRISTMAS_TREE_RADIUS = 3.2f
    const val RINK_X = 102f
    const val RINK_Z = -84f

    // Power Plant (Електростанція) at the far east edge of town feeding the power lines!
    const val POWER_PLANT_X = 336f
    const val POWER_PLANT_Z = -34f

    // 3D ЗРК «Щит Димерки» ППО Air-Defense Batteries guarding Velyka Dymerka
    val ppoBatteries: List<Pair<Float, Float>> = listOf(
        152f to -218f,
        -152f to 224f,
    )

    val flagPositions: List<Pair<Float, Float>> = listOf(
        -16.5f to -15.5f,
        16.5f to -15.5f,
        14.5f to 15.5f,
    )

    // 18 distinct well-separated locations for up to 6 random Police Bribe Stars (never clustered together)
    val bribeStarSpots: List<Pair<Float, Float>> by lazy {
        listOf(
            -19.5f to -19.5f,
            36f to -36f,
            -60f to -28f,
            58f to 36f,
            -38f to 42f,
            74f to -28f,
            -96f to -48f,
            104f to 42f,
            -134f to -64f,
            142f to -44f,
            -220f to 16f,
            220f to -16f,
            18f to -210f,
            -18f to 210f,
            340f to 28f,
            -340f to -28f,
            -4790f to 52f,
            -8390f to 44f,
        ).filter { !isOnCarRoad(it.first, it.second, 0.9f) }
    }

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

        // Main avenues crossing the full 20×20 km open world!
        add(RoadRect(0f, 0f, 9900f, 8.8f, horizontal = true))
        add(RoadRect(0f, 0f, 8.8f, 9900f, horizontal = false))

        // Inner town streets
        add(RoadRect(0f, -56f, 260f, 6.0f, horizontal = true))
        add(RoadRect(0f, 64f, 260f, 6.0f, horizontal = true))
        add(RoadRect(-68f, 4f, 6.0f, 140f, horizontal = false))
        add(RoadRect(68f, 34f, 6.0f, 120f, horizontal = false))

        // Expanded Greater Dymerka Avenues (North, South, East & West microdistricts)
        add(RoadRect(0f, -158f, 260f, 5.6f, horizontal = true))
        add(RoadRect(0f, 151f, 260f, 5.6f, horizontal = true))
        add(RoadRect(192f, 0f, 5.6f, 340f, horizontal = false))
        add(RoadRect(-238f, 0f, 5.6f, 340f, horizontal = false))
        add(RoadRect(0f, -340f, 260f, 6.0f, horizontal = true))
        add(RoadRect(0f, 340f, 260f, 6.0f, horizontal = true))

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

        // Outer Mega-Highway (±1100m)
        add(RoadRect(0f, -1100f, 1100f, 8.4f, horizontal = true))
        add(RoadRect(0f, 1100f, 1100f, 8.4f, horizontal = true))
        add(RoadRect(-1100f, 0f, 8.4f, 1100f, horizontal = false))
        add(RoadRect(1100f, 0f, 8.4f, 1100f, horizontal = false))

        // 20×20 km Grand Ring Highways (±4500m, ±9200m)
        add(RoadRect(0f, -4500f, 4500f, 9.2f, horizontal = true))
        add(RoadRect(0f, 4500f, 4500f, 9.2f, horizontal = true))
        add(RoadRect(-4500f, 0f, 9.2f, 4500f, horizontal = false))
        add(RoadRect(4500f, 0f, 9.2f, 4500f, horizontal = false))
        add(RoadRect(0f, -9200f, 9200f, 10.2f, horizontal = true))
        add(RoadRect(0f, 9200f, 9200f, 10.2f, horizontal = true))
        add(RoadRect(-9200f, 0f, 10.2f, 9200f, horizontal = false))
        add(RoadRect(9200f, 0f, 10.2f, 9200f, horizontal = false))

        // Far-north Military Base access road, apron & airstrip runway
        add(RoadRect(110f, -8600f, 110f, 8.2f, horizontal = true))
        add(RoadRect(210f, -8600f, 90f, 44f, horizontal = true, isSidewalk = true))
        add(RoadRect(310f, -8740f, 230f, 16f, horizontal = true))

        // Brovary city streets (x = -4800)
        add(RoadRect(-4800f, 64f, 160f, 6.2f, horizontal = true))
        add(RoadRect(-4800f, 0f, 12f, 120f, horizontal = false))

        // Boryspil Airport & city streets (x = 6400)
        add(RoadRect(6400f, 64f, 180f, 6.2f, horizontal = true))
        add(RoadRect(6400f, -45f, 12f, 125f, horizontal = false))
        add(RoadRect(6480f, -120f, 240f, 15f, horizontal = true))

        // Kyiv Capital District streets, Khreshchatyk & Maidan Nezalezhnosti plaza (x = -8400)
        add(RoadRect(-8400f, 0f, 46f, 28f, horizontal = true, isSidewalk = true))
        add(RoadRect(-8400f, -40f, 56f, 32f, horizontal = true, isSidewalk = true))
        add(RoadRect(-8400f, 64f, 240f, 7.2f, horizontal = true))
        add(RoadRect(-8400f, -72f, 240f, 7.0f, horizontal = true))
        add(RoadRect(-8400f, 0f, 9.2f, 180f, horizontal = false))
        add(RoadRect(-8470f, 0f, 7.2f, 160f, horizontal = false))
        add(RoadRect(-8330f, 0f, 7.2f, 160f, horizontal = false))
    }

    val buildings: List<Building> = buildList {
        // --- CENTRAL VELYKA DYMERKA (Central Square intersection at 0,0 kept open for traffic!) ---
        add(Building("fora", "ФОРА Супермаркет", BuildingKind.FORA, -30f, -24f, 12f, 8f, 6.8f, Color.rgb(240, 244, 240), Color.rgb(34, 152, 82)))
        add(Building("school", "Димерський Ліцей", BuildingKind.SCHOOL, 36f, -25f, 15f, 8.5f, 9.5f, Color.rgb(236, 198, 128), Color.rgb(165, 68, 52), true))
        add(Building("cafe", "Кафе і Пекарня", BuildingKind.CAFE, 24f, 22f, 7.5f, 6f, 5.4f, Color.rgb(245, 224, 196), Color.rgb(214, 102, 48), true))
        add(Building("shawarma_1", "Шаурмічна у Аслбека", BuildingKind.SHAWARMA, 26f, 80f, 7.2f, 5.6f, 5.4f, Color.rgb(248, 232, 206), Color.rgb(184, 52, 24), true))
        add(Building("avrora_1", "Аврора Мультимаркет", BuildingKind.AVRORA, 48f, 22f, 8.0f, 6.0f, 5.6f, Color.rgb(252, 236, 164), Color.rgb(255, 204, 24)))
        add(Building("kopieyka_1", "Копієчка Продукти", BuildingKind.KOPIEYKA, -88f, 22f, 8.0f, 6.0f, 5.6f, Color.rgb(248, 242, 242), Color.rgb(218, 42, 46)))
        add(Building("sensei", "Sensei (Одяг)", BuildingKind.SENSEI, -24f, -74f, 8.5f, 5.5f, 5.8f, Color.rgb(42, 46, 56), Color.rgb(22, 24, 32)))
        add(Building("weapon_shop", "Магазин зброї • Тир", BuildingKind.WEAPON_SHOP, -88f, -76f, 9.0f, 6.5f, 5.8f, Color.rgb(112, 84, 78), Color.rgb(72, 24, 24)))
        add(Building("novaposhta", "Нова Пошта №1", BuildingKind.NOVA_POSHTA, -54f, -22f, 6.5f, 5.5f, 4.9f, Color.rgb(246, 244, 244), Color.rgb(220, 32, 42)))
        add(Building("townhall", "Селищна рада", BuildingKind.TOWN_HALL, -26f, -40f, 9.5f, 6.2f, 8.6f, Color.rgb(242, 236, 222), Color.rgb(52, 86, 138), true))
        add(Building("pharmacy", "Аптека", BuildingKind.PHARMACY, 18f, 38f, 5.2f, 4.5f, 4.6f, Color.rgb(242, 248, 244), Color.rgb(28, 152, 78)))
        add(Building("gas", "АЗС Димерка", BuildingKind.GAS_STATION, -46f, 29f, 6.5f, 4.2f, 5.0f, Color.rgb(238, 240, 246), Color.rgb(22, 134, 222)))
        add(Building("church", "Свято-Покровський храм", BuildingKind.CHURCH, 24f, -88f, 8.5f, 10f, 11.5f, Color.rgb(250, 248, 242), Color.rgb(245, 192, 34)))
        add(Building("station", "Станція В. Димерка", BuildingKind.STATION, -24f, 82f, 15f, 4.8f, 5.4f, Color.rgb(214, 226, 238), Color.rgb(42, 114, 178), true))
        add(Building("bank", "БАНК Димерки", BuildingKind.BANK, BANK_X, BANK_Z, 10.5f, 7.0f, 9.2f, Color.rgb(232, 236, 242), Color.rgb(24, 134, 72)))
        add(Building("police_station", "Поліцейський відділок", BuildingKind.POLICE_STATION, POLICE_X, POLICE_Z, 10.5f, 6.8f, 8.2f, Color.rgb(214, 224, 242), Color.rgb(24, 62, 142)))
        add(Building("hospital", "Лікарня", BuildingKind.HOSPITAL, HOSPITAL_X, HOSPITAL_Z, 11.5f, 8.0f, 10.2f, Color.rgb(246, 248, 250), Color.rgb(214, 48, 56)))
        add(Building("hero_home", "Дім героїв", BuildingKind.HOME, HOME_X, HOME_Z, 8.0f, 6.0f, 6.4f, Color.rgb(252, 236, 212), Color.rgb(218, 92, 54), true))
        add(Building("tech_shop", "ТехноМаркет • Зарядки", BuildingKind.TECH_SHOP, -54f, -42f, 6.8f, 5.2f, 5.5f, Color.rgb(228, 238, 252), Color.rgb(24, 108, 224)))

        // East residential high-rises
        add(Building("apt_1", "Квартал на Броварській", BuildingKind.APARTMENT, 96f, 22f, 8.5f, 11f, 15.5f, Color.rgb(212, 204, 188), Color.rgb(92, 98, 108)))
        add(Building("apt_2", "Новобудова", BuildingKind.APARTMENT, 96f, -18f, 7.5f, 8.5f, 18.0f, Color.rgb(228, 196, 176), Color.rgb(86, 94, 106)))
        add(Building("apt_3", "ЖК Димерка", BuildingKind.APARTMENT, 134f, 26f, 10f, 10f, 17.5f, Color.rgb(222, 226, 234), Color.rgb(74, 88, 108)))
        add(Building("apt_4", "ЖК Соборний", BuildingKind.APARTMENT, 134f, -26f, 10f, 9f, 16.0f, Color.rgb(232, 212, 192), Color.rgb(86, 94, 106)))
        // Expanded Winter Districts of Velyka Dymerka
        add(Building("apt_winter_1", "ЖК Зимовий Парк", BuildingKind.APARTMENT, 172f, -26f, 10.5f, 9.5f, 19.5f, Color.rgb(226, 234, 246), Color.rgb(52, 86, 132)))
        add(Building("apt_winter_2", "ЖК Північна Зірка", BuildingKind.APARTMENT, 172f, 26f, 10.5f, 9.5f, 21.0f, Color.rgb(238, 228, 214), Color.rgb(72, 92, 118)))
        add(Building("tc_dymerka", "ТЦ Димерка Сіті", BuildingKind.FORA, -172f, -26f, 13.5f, 9.0f, 9.2f, Color.rgb(236, 242, 248), Color.rgb(34, 128, 188)))
        add(Building("cafe_winter", "Кав'ярня Сніжинка", BuildingKind.CAFE, 54f, -72f, 6.2f, 5.0f, 4.8f, Color.rgb(248, 232, 214), Color.rgb(186, 56, 48), true))
        for (i in 0 until 6) {
            val hx = 214f + (i % 3) * 34f
            val hz = -88f - (i / 3) * 44f
            add(Building("h_ext_e_$i", "Східний Ліс", BuildingKind.HOUSE, hx, hz, 5.8f, 4.8f, 4.4f + (i % 2) * 0.35f, Color.rgb(240, 236, 226), Color.rgb(66, 108, 148), true))
        }
        for (i in 0 until 4) {
            val hx = -218f - (i % 2) * 36f
            val hz = -88f - (i / 2) * 42f
            add(Building("h_ext_w_$i", "Західний Проспект", BuildingKind.HOUSE, hx, hz, 5.8f, 4.8f, 4.3f, Color.rgb(244, 230, 216), Color.rgb(172, 68, 52), true))
        }

        // Expanded Greater Dymerka District Landmarks, Shops & High-Rises
        add(Building("fora_east", "ФОРА №2 • Східна", BuildingKind.FORA, 284f, 28f, 11f, 7.5f, 6.6f, Color.rgb(240, 244, 240), Color.rgb(34, 152, 82)))
        add(Building("tech_east", "ТехноМаркет №2 • Схід", BuildingKind.TECH_SHOP, 284f, -118f, 7.5f, 5.5f, 5.6f, Color.rgb(228, 238, 252), Color.rgb(24, 108, 224)))
        add(Building("fire_dsns", "Пожежна частина ДСНС", BuildingKind.WAREHOUSE, 284f, 134f, 10f, 7f, 6.8f, Color.rgb(236, 238, 242), Color.rgb(208, 44, 48)))
        add(Building("culture_center", "Будинок Культури «Димерка»", BuildingKind.TOWN_HALL, -284f, -118f, 11f, 7f, 8.8f, Color.rgb(242, 236, 222), Color.rgb(52, 86, 138), true))
        add(Building("np_west", "Нова Пошта №3 • Захід", BuildingKind.NOVA_POSHTA, -284f, 28f, 7f, 5.5f, 5.0f, Color.rgb(246, 244, 244), Color.rgb(220, 32, 42)))
        add(Building("mall_west", "ТЦ «Димерка Молл»", BuildingKind.FORA, -284f, 134f, 12f, 7.5f, 8.6f, Color.rgb(232, 240, 248), Color.rgb(34, 128, 188)))
        add(Building("arena_north", "Спорткомплекс «Димерка Арена»", BuildingKind.SCHOOL, -48f, -296f, 14f, 8.5f, 9.2f, Color.rgb(226, 234, 246), Color.rgb(42, 112, 178), true))
        add(Building("avrora_north", "Аврора №2 • Північна", BuildingKind.AVRORA, 48f, -296f, 8f, 6f, 5.6f, Color.rgb(252, 236, 164), Color.rgb(255, 204, 24)))
        add(Building("kopieyka_south", "Копієчка №2 • Південна", BuildingKind.KOPIEYKA, -48f, 296f, 8.5f, 6f, 5.6f, Color.rgb(248, 242, 242), Color.rgb(218, 42, 46)))
        add(Building("cafe_south", "Кафе «Теплиця» • Південне", BuildingKind.CAFE, 48f, 296f, 7.5f, 6f, 5.2f, Color.rgb(245, 224, 196), Color.rgb(214, 102, 48), true))
        add(Building("apt_kalyn", "ЖК Калиновий Гай", BuildingKind.APARTMENT, 120f, 296f, 10f, 9f, 19.5f, Color.rgb(230, 224, 214), Color.rgb(66, 98, 128)))
        add(Building("apt_leleka", "ЖК Лелека", BuildingKind.APARTMENT, -120f, 296f, 10f, 9f, 18.0f, Color.rgb(222, 232, 242), Color.rgb(54, 82, 118)))
        add(Building("apt_svitanok", "ЖК Світанок", BuildingKind.APARTMENT, -120f, -296f, 10f, 9f, 20.0f, Color.rgb(234, 226, 218), Color.rgb(86, 94, 106)))
        add(Building("apt_zatysh", "ЖК Затишний Двір", BuildingKind.APARTMENT, 120f, -296f, 10f, 9f, 18.5f, Color.rgb(224, 234, 238), Color.rgb(52, 92, 112)))
        add(Building("pharmacy_west", "Аптека №2 • Захід", BuildingKind.PHARMACY, -124f, 76f, 5.2f, 4.5f, 4.6f, Color.rgb(242, 248, 244), Color.rgb(28, 152, 78)))
        add(Building("cafe_teplytsia", "Кафе «Світанок»", BuildingKind.CAFE, 218f, -28f, 6.5f, 5f, 4.8f, Color.rgb(248, 232, 214), Color.rgb(186, 56, 48), true))
        add(Building("np_east", "Нова Пошта №4 • Схід", BuildingKind.NOVA_POSHTA, 218f, 28f, 6.5f, 5f, 4.8f, Color.rgb(246, 244, 244), Color.rgb(220, 32, 42)))

        // Expanded North, South, East & West Private Cottages across Velyka Dymerka
        val bigSuburbs = listOf(
            -165f to -296f, -208f to -296f, 165f to -296f, 208f to -296f,
            -165f to 296f, -208f to 296f, 165f to 296f, 210f to 296f,
            286f to -180f, 316f to -180f, 286f to -216f, 316f to -216f,
            286f to 180f, 316f to 180f, 286f to 216f, 316f to 216f,
            -286f to 180f, -316f to 180f, -286f to 216f, -316f to 216f,
            -286f to 74f, -316f to 74f, -286f to -84f, -316f to -84f,
        )
        bigSuburbs.forEachIndexed { idx, (hx, hz) ->
            add(Building("h_big_$idx", "Садиба Великої Димерки", BuildingKind.HOUSE, hx, hz, 5.8f, 4.8f, 4.4f + (idx % 3) * 0.3f, Color.rgb(244, 236, 224), Color.rgb(72 + (idx * 29) % 120, 88, 128 - (idx * 17) % 60), true))
        }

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

        add(Building("kopieyka_2", "Копієчка Північ", BuildingKind.KOPIEYKA, 34f, -320f, 8.5f, 6.0f, 5.8f, Color.rgb(248, 242, 242), Color.rgb(218, 42, 46)))
        add(Building("avrora_2", "Аврора Південь", BuildingKind.AVRORA, 24f, 320f, 7.5f, 5.5f, 5.4f, Color.rgb(252, 236, 164), Color.rgb(255, 204, 24)))
        add(Building("out_cafe_s", "Придорожнє Кафе", BuildingKind.CAFE, -34f, 320f, 7.5f, 6f, 5.2f, Color.rgb(245, 224, 196), Color.rgb(214, 102, 48), true))
        add(Building("out_fora_far_e", "ФОРА Траса", BuildingKind.FORA, 1140f, -42f, 12f, 8f, 6.8f, Color.rgb(240, 244, 240), Color.rgb(34, 152, 82)))
        add(Building("out_np_far_w", "Нова Пошта №2", BuildingKind.NOVA_POSHTA, -1140f, 42f, 7f, 5.8f, 5.0f, Color.rgb(246, 244, 244), Color.rgb(220, 32, 42)))

        // --- MILITARY BASE AT FAR EDGE OF 20×20 KM MAP (z = -8600) ---
        add(Building("mil_hangar_1", "Військовий ангар №1", BuildingKind.MILITARY_HANGAR, 155f, -8666f, 16f, 11f, 9.5f, Color.rgb(86, 98, 72), Color.rgb(54, 64, 46)))
        add(Building("mil_hangar_2", "Військовий ангар №2", BuildingKind.MILITARY_HANGAR, 205f, -8666f, 16f, 11f, 9.5f, Color.rgb(86, 98, 72), Color.rgb(54, 64, 46)))
        add(Building("mil_barracks", "Казарма і штаб", BuildingKind.MILITARY_HANGAR, 145f, -8535f, 14f, 8f, 6.5f, Color.rgb(102, 110, 86), Color.rgb(62, 70, 52)))
        add(Building("mil_tower", "Радарна вежа", BuildingKind.MILITARY_TOWER, 265f, -8666f, 5.5f, 5.5f, 19.0f, Color.rgb(92, 102, 82), Color.rgb(52, 62, 48)))

        // --- BROVARY HUB (x = -4800) ---
        add(Building("brov_station", "Вокзал Бровари", BuildingKind.STATION, -4800f, 81.5f, 16f, 4.8f, 6.2f, Color.rgb(218, 226, 238), Color.rgb(42, 114, 178), true))
        add(Building("brov_mall", "ТЦ Термінал Бровари", BuildingKind.FORA, -4836f, 34f, 16f, 10f, 11.5f, Color.rgb(232, 238, 244), Color.rgb(34, 152, 82)))
        add(Building("brov_apt1", "ЖК Лісовий Квартал", BuildingKind.APARTMENT, -4765f, -28f, 12f, 10f, 22.0f, Color.rgb(228, 222, 214), Color.rgb(74, 88, 108)))
        add(Building("brov_apt2", "Бровари Сіті", BuildingKind.APARTMENT, -4840f, -28f, 12f, 10f, 20.0f, Color.rgb(216, 226, 238), Color.rgb(52, 72, 98)))
        add(Building("brov_cafe", "Кафе Бровари", BuildingKind.CAFE, -4760f, 34f, 9f, 6.5f, 5.8f, Color.rgb(245, 224, 196), Color.rgb(214, 102, 48), true))
        add(Building("brov_townhall", "Міськрада Бровари", BuildingKind.TOWN_HALL, -4800f, -66f, 14f, 8f, 10.2f, Color.rgb(242, 236, 222), Color.rgb(52, 86, 138), true))

        // --- BORYSPIL AIRPORT & STATION (x = 6400) ---
        add(Building("bor_station", "Станція Бориспіль", BuildingKind.STATION, 6400f, 81.5f, 16f, 4.8f, 6.0f, Color.rgb(218, 226, 238), Color.rgb(42, 114, 178), true))
        add(Building("bor_term", "Аеропорт Бориспіль D", BuildingKind.APARTMENT, 6400f, -72f, 24f, 12f, 14.0f, Color.rgb(212, 232, 248), Color.rgb(24, 96, 178)))
        add(Building("bor_tower", "Вежа аеропорту", BuildingKind.MILITARY_TOWER, 6448f, -74f, 5.2f, 5.2f, 24.0f, Color.rgb(230, 236, 244), Color.rgb(42, 118, 188)))
        add(Building("bor_apt1", "ЖК Авіатор Бориспіль", BuildingKind.APARTMENT, 6348f, 26f, 12f, 10f, 18.0f, Color.rgb(228, 234, 242), Color.rgb(66, 86, 112)))
        add(Building("bor_avrora", "Аврора • Бориспіль", BuildingKind.AVRORA, 6446f, 34f, 9f, 6.0f, 5.8f, Color.rgb(252, 236, 164), Color.rgb(255, 204, 24)))

        // --- KYIV CAPITAL CITY (x = -8400) ---
        add(Building("kyiv_station", "КИЇВ • Центральний вокзал", BuildingKind.STATION, -8400f, 81.0f, 22f, 5.2f, 9.2f, Color.rgb(236, 232, 218), Color.rgb(34, 96, 168), true))
        add(Building("kyiv_gulliver", "БЦ Київ • Гулівер", BuildingKind.APARTMENT, -8442f, -24f, 13f, 11f, 36.0f, Color.rgb(188, 216, 242), Color.rgb(36, 72, 122)))
        add(Building("kyiv_parus", "ТЦ Метрополіс Київ", BuildingKind.APARTMENT, -8358f, -24f, 13f, 11f, 32.0f, Color.rgb(214, 224, 238), Color.rgb(46, 84, 134)))
        add(Building("kyiv_globus", "ТЦ Глобус • Майдан", BuildingKind.TOWN_HALL, -8446f, -64f, 14f, 7f, 11.0f, Color.rgb(236, 242, 248), Color.rgb(42, 112, 178), true))
        add(Building("kyiv_hotel_ua", "Готель Україна • Майдан", BuildingKind.APARTMENT, -8354f, -64f, 14f, 9f, 29.0f, Color.rgb(242, 232, 214), Color.rgb(142, 112, 78)))
        add(Building("kyiv_tower_w", "Київ Вежа Захід", BuildingKind.APARTMENT, -8504f, 24f, 12f, 11f, 27.0f, Color.rgb(228, 222, 214), Color.rgb(72, 82, 98)))
        add(Building("kyiv_tower_e", "Київ Вежа Схід", BuildingKind.APARTMENT, -8296f, 24f, 12f, 11f, 28.0f, Color.rgb(222, 228, 236), Color.rgb(66, 78, 96)))
        add(Building("kyiv_sophia", "Золоті куполи Києва", BuildingKind.CHURCH, -8400f, -108f, 10f, 11f, 15.0f, Color.rgb(252, 248, 238), Color.rgb(255, 206, 38)))
        add(Building("kyiv_sensei", "Sensei • Київ", BuildingKind.SENSEI, -8442f, 34f, 9f, 5.5f, 6.2f, Color.rgb(42, 46, 56), Color.rgb(22, 24, 32)))
        add(Building("kyiv_avrora", "Аврора • Київ", BuildingKind.AVRORA, -8358f, 34f, 9f, 6.0f, 5.8f, Color.rgb(252, 236, 164), Color.rgb(255, 204, 24)))
        add(Building("kyiv_kopieyka", "Копієчка • Київ", BuildingKind.KOPIEYKA, -8504f, -24f, 8.5f, 6.0f, 5.8f, Color.rgb(248, 242, 242), Color.rgb(218, 42, 46)))
        add(Building("kyiv_shawarma", "Шаурмічна у Аслбека • Київ", BuildingKind.SHAWARMA, -8314f, 48f, 6.8f, 5.4f, 5.2f, Color.rgb(248, 228, 198), Color.rgb(208, 72, 22), true))
        add(Building("kyiv_hospital", "Лікарня Києва", BuildingKind.HOSPITAL, -8296f, -26f, 11.5f, 8.0f, 10.5f, Color.rgb(246, 248, 250), Color.rgb(214, 48, 56)))
        add(Building("kyiv_police", "Поліція Києва", BuildingKind.POLICE_STATION, -8358f, 48f, 9.5f, 5.5f, 7.6f, Color.rgb(214, 224, 242), Color.rgb(24, 62, 142)))
        add(Building("kyiv_bank", "НБУ • Банк Києва", BuildingKind.BANK, -8442f, 48f, 10.5f, 6.5f, 9.6f, Color.rgb(232, 236, 242), Color.rgb(24, 134, 72)))
        add(Building("kyiv_tech", "ТехноМаркет • Київ", BuildingKind.TECH_SHOP, -8314f, -48f, 6.8f, 5.2f, 5.6f, Color.rgb(228, 238, 252), Color.rgb(24, 108, 224)))
    }

    val zebraCrossings: List<ZebraCrossing> = listOf(
        // Main Brovarska avenue crosswalks (walk North-South across z=0 road)
        ZebraCrossing(-14.5f, 0f, 2.8f, 9.0f, acrossZRoad = true),
        ZebraCrossing(14.5f, 0f, 2.8f, 9.0f, acrossZRoad = true),
        ZebraCrossing(-46f, 0f, 2.8f, 9.0f, acrossZRoad = true),
        ZebraCrossing(34f, 0f, 2.8f, 9.0f, acrossZRoad = true),
        ZebraCrossing(-80f, 0f, 2.8f, 9.0f, acrossZRoad = true),
        ZebraCrossing(80f, 0f, 2.8f, 9.0f, acrossZRoad = true),
        // Soborna avenue crosswalks (walk East-West across x=0 road)
        ZebraCrossing(0f, -14.5f, 9.0f, 2.8f, acrossZRoad = false),
        ZebraCrossing(0f, 14.5f, 9.0f, 2.8f, acrossZRoad = false),
        ZebraCrossing(0f, -44f, 9.0f, 2.8f, acrossZRoad = false),
        ZebraCrossing(0f, 48f, 9.0f, 2.8f, acrossZRoad = false),
        // Inner horizontal streets (z = -56 and z = 64)
        ZebraCrossing(-14f, -56f, 2.6f, 6.2f, acrossZRoad = true),
        ZebraCrossing(14f, -56f, 2.6f, 6.2f, acrossZRoad = true),
        ZebraCrossing(-46f, -56f, 2.6f, 6.2f, acrossZRoad = true),
        ZebraCrossing(34f, -56f, 2.6f, 6.2f, acrossZRoad = true),
        ZebraCrossing(-14f, 64f, 2.6f, 6.2f, acrossZRoad = true),
        ZebraCrossing(14f, 64f, 2.6f, 6.2f, acrossZRoad = true),
        ZebraCrossing(-46f, 64f, 2.6f, 6.2f, acrossZRoad = true),
        ZebraCrossing(26f, 64f, 2.6f, 6.2f, acrossZRoad = true),
        // Inner vertical streets (x = -68 and x = 68)
        ZebraCrossing(-68f, -14f, 6.2f, 2.6f, acrossZRoad = false),
        ZebraCrossing(-68f, 14f, 6.2f, 2.6f, acrossZRoad = false),
        ZebraCrossing(-68f, -40f, 6.2f, 2.6f, acrossZRoad = false),
        ZebraCrossing(68f, -14f, 6.2f, 2.6f, acrossZRoad = false),
        ZebraCrossing(68f, 14f, 6.2f, 2.6f, acrossZRoad = false),
        // Expanded Dymerka town avenue crosswalks
        ZebraCrossing(-14f, -158f, 2.6f, 6.0f, acrossZRoad = true),
        ZebraCrossing(14f, -158f, 2.6f, 6.0f, acrossZRoad = true),
        ZebraCrossing(-14f, 151f, 2.6f, 6.0f, acrossZRoad = true),
        ZebraCrossing(14f, 151f, 2.6f, 6.0f, acrossZRoad = true),
        ZebraCrossing(192f, -18f, 6.0f, 2.6f, acrossZRoad = false),
        ZebraCrossing(192f, 18f, 6.0f, 2.6f, acrossZRoad = false),
        ZebraCrossing(-238f, -18f, 6.0f, 2.6f, acrossZRoad = false),
        ZebraCrossing(-238f, 18f, 6.0f, 2.6f, acrossZRoad = false),
        // Kyiv city center crosswalks
        ZebraCrossing(-8385f, 0f, 2.8f, 9.0f, acrossZRoad = true),
        ZebraCrossing(-8415f, 0f, 2.8f, 9.0f, acrossZRoad = true),
        ZebraCrossing(-8400f, 64f, 2.8f, 7.4f, acrossZRoad = true),
    )

    fun isOnZebraCrossing(x: Float, z: Float, margin: Float = 0.55f): Boolean {
        for (i in 0 until zebraCrossings.size) {
            val zc = zebraCrossings[i]
            if (kotlin.math.abs(x - zc.x) <= zc.halfW + margin &&
                kotlin.math.abs(z - zc.z) <= zc.halfD + margin
            ) return true
        }
        return false
    }

    /**
     * Strict check whether (x, z) lies inside any vehicle asphalt road or railway corridor.
     */
    fun isOnCarRoad(x: Float, z: Float, margin: Float = 0f): Boolean {
        if (kotlin.math.abs(z - RAIL_Z) < 6.0f + margin) return true
        for (r in roads) {
            if (r.isSidewalk) continue
            if (kotlin.math.abs(x - r.x) < r.halfW + margin &&
                kotlin.math.abs(z - r.z) < r.halfD + margin
            ) return true
        }
        return false
    }

    val busStops: List<Pair<Float, Float>> = listOf(
        // Brovarska eastbound & westbound stops
        19f to -11.4f,
        -28f to 11.4f,
        180f to -11.4f,
        -180f to 11.4f,
        -180f to -11.4f,
        180f to 11.4f,
        // Inner Dymerka square stops (matching Route 2)
        0f to -63.2f,
        0f to 71.2f,
        -75.2f to 10f,
        75.2f to -10f,
        // Soborna & Outer highway stops
        -11.4f to -180f,
        11.4f to 180f,
        680f to -11.4f,
        -680f to 11.4f,
        1180f to -11.4f,
        -1180f to 11.4f,
        // Expanded Dymerka town stops
        0f to -165.4f,
        0f to 158.4f,
        199.4f to 0f,
        -245.4f to 0f,
        0f to -267.4f,
        0f to 267.4f,
        // Kyiv & Brovary stops
        -4800f to 71.2f,
        -8400f to -11.4f,
        -8400f to 71.2f,
    ).filter { (bx, bz) -> !isOnCarRoad(bx, bz, 1.4f) }

    val props: List<WorldProp> = buildList {
        // Central Square flowerbeds & benches (strictly outside vehicle lanes)
        add(WorldProp(PropKind.FLOWERBED, -13.5f, -13.5f))
        add(WorldProp(PropKind.FLOWERBED, 13.5f, -13.5f))
        add(WorldProp(PropKind.FLOWERBED, -13.5f, 13.5f))
        add(WorldProp(PropKind.FLOWERBED, 13.5f, 13.5f))
        add(WorldProp(PropKind.BENCH, -10.5f, 16f, yaw = 0f))
        add(WorldProp(PropKind.BENCH, 10.5f, 16f, yaw = 0f))
        add(WorldProp(PropKind.BENCH, -16f, -10.5f, yaw = 90f))
        add(WorldProp(PropKind.BENCH, 16f, -10.5f, yaw = -90f))

        // Park benches near the Winter Ice Rink
        add(WorldProp(PropKind.BENCH, RINK_X - 12.5f, RINK_Z - 4f, yaw = 90f))
        add(WorldProp(PropKind.BENCH, RINK_X - 12.5f, RINK_Z + 4f, yaw = 90f))
        add(WorldProp(PropKind.BENCH, RINK_X, RINK_Z + 10.2f, yaw = 180f))

        // Traffic lights strictly on curb corners
        val intersections = listOf(
            0f to 0f, 0f to -56f, 0f to 64f, -68f to 0f, 68f to 0f,
            260f to 0f, -260f to 0f, 560f to 0f, -560f to 0f, 1100f to 0f, -1100f to 0f,
        )
        for ((ix, iz) in intersections) {
            add(WorldProp(PropKind.TRAFFIC_LIGHT, ix + 10.8f, iz + 10.8f, yaw = 0f))
            add(WorldProp(PropKind.TRAFFIC_LIGHT, ix - 10.8f, iz - 10.8f, yaw = 180f))
        }

        // Wooden fences along private yards
        for (fx in listOf(-86f, -96f, 86f, 96f, -120f, 120f)) {
            add(WorldProp(PropKind.FENCE, fx, -11.8f, yaw = 0f))
            add(WorldProp(PropKind.FENCE, fx, 11.8f, yaw = 0f))
        }

        // Highway billboards across the 12 km² map
        add(WorldProp(PropKind.BILLBOARD, 115f, -12.5f, yaw = 0f))
        add(WorldProp(PropKind.BILLBOARD, -115f, 12.5f, yaw = 180f))
        add(WorldProp(PropKind.BILLBOARD, 12.5f, -140f, yaw = 90f))
        add(WorldProp(PropKind.BILLBOARD, -12.5f, 160f, yaw = -90f))
        add(WorldProp(PropKind.BILLBOARD, 310f, -12.5f, yaw = 0f))
        add(WorldProp(PropKind.BILLBOARD, -310f, 12.5f, yaw = 180f))
        add(WorldProp(PropKind.BILLBOARD, 740f, -12.5f, yaw = 0f))
        add(WorldProp(PropKind.BILLBOARD, -740f, 12.5f, yaw = 180f))
        add(WorldProp(PropKind.BILLBOARD, 1180f, -12.5f, yaw = 0f))
        add(WorldProp(PropKind.BILLBOARD, -1180f, 12.5f, yaw = 180f))

        // Golden hay bales scattered around all 16 wheat fields!
        for (wf in wheatFields) {
            add(WorldProp(PropKind.HAY_BALE, wf.x - 18f, wf.z + 12f, yaw = 20f))
            add(WorldProp(PropKind.HAY_BALE, wf.x - 14f, wf.z + 15f, yaw = 45f))
            add(WorldProp(PropKind.HAY_BALE, wf.x + 22f, wf.z - 16f, yaw = 80f))
            add(WorldProp(PropKind.HAY_BALE, wf.x + 26f, wf.z - 12f, yaw = 10f))
        }
        // Electrical transformer substations across Dymerka, stations, Brovary, Boryspil & Kyiv
        add(WorldProp(PropKind.TRANSFORMER, -52f, 92f, yaw = 0f))
        add(WorldProp(PropKind.TRANSFORMER, 42f, 92f, yaw = 0f))
        add(WorldProp(PropKind.TRANSFORMER, -112f, 16f, yaw = 90f))
        add(WorldProp(PropKind.TRANSFORMER, 112f, -34f, yaw = -90f))
        add(WorldProp(PropKind.TRANSFORMER, 796f, 92f, yaw = 0f))
        add(WorldProp(PropKind.TRANSFORMER, -844f, 92f, yaw = 0f))
        add(WorldProp(PropKind.TRANSFORMER, -4828f, 92f, yaw = 0f))
        add(WorldProp(PropKind.TRANSFORMER, 6428f, 92f, yaw = 0f))
        add(WorldProp(PropKind.TRANSFORMER, -8434f, 92f, yaw = 0f))
        add(WorldProp(PropKind.TRANSFORMER, -8366f, 92f, yaw = 0f))
        add(WorldProp(PropKind.TRANSFORMER, -8458f, -12f, yaw = 90f))
    }.filter { p ->
        val margin = if (p.kind == PropKind.TRAFFIC_LIGHT) 0.9f else 1.8f
        !isOnCarRoad(p.x, p.z, margin)
    }

    val ramps: List<RampProp> = emptyList()

    val trees: List<TreeProp> = buildList {
        fun isCommercialShop(kind: BuildingKind): Boolean = when (kind) {
            BuildingKind.FORA,
            BuildingKind.SENSEI,
            BuildingKind.KOPIEYKA,
            BuildingKind.AVRORA,
            BuildingKind.WEAPON_SHOP,
            BuildingKind.CAFE,
            BuildingKind.SHAWARMA,
            BuildingKind.PHARMACY,
            BuildingKind.NOVA_POSHTA,
            BuildingKind.BANK,
            BuildingKind.TECH_SHOP,
            BuildingKind.STATION -> true
            else -> false
        }
        fun isBlockedByWorld(x: Float, z: Float, allowEastPark: Boolean = false): Boolean {
            if (isOnCarRoad(x, z, 2.6f)) return true
            if (!allowEastPark && kotlin.math.abs(x) < 125f && kotlin.math.abs(z) < 105f) return true
            if (kotlin.math.abs(x - RINK_X) < 18.5f && kotlin.math.abs(z - RINK_Z) < 14f) return true
            if (kotlin.math.abs(x - CHRISTMAS_TREE_X) < 8.5f && kotlin.math.abs(z - CHRISTMAS_TREE_Z) < 7.5f) return true
            for (b in buildings) {
                val pad = if (isCommercialShop(b.kind)) 18f else 3.2f
                if (kotlin.math.abs(x - b.x) < b.halfW + pad && kotlin.math.abs(z - b.z) < b.halfD + pad) return true
            }
            for ((gx, gz) in gasPads) {
                if (kotlin.math.hypot(x - gx, z - gz) < GAS_PAD_RADIUS + 3.5f) return true
            }
            return false
        }
        fun addIfClear(x: Float, z: Float, scale: Float, isPine: Boolean, allowEastPark: Boolean = false) {
            if (!isBlockedByWorld(x, z, allowEastPark)) add(TreeProp(x, z, scale, isPine))
        }
        // Scenic pine ring strictly around the East Park Winter Fair & Ice Rink (far from shops!)
        for (i in 0 until 12) {
            val a = i * (2f * Math.PI.toFloat() / 12f)
            val tx = RINK_X + cos(a) * 23.5f
            val tz = RINK_Z + sin(a) * 18.5f
            if (tx > 78f && tz < -62f) {
                addIfClear(tx, tz, 1.0f + (i % 3) * 0.18f, isPine = true, allowEastPark = true)
            }
        }
        // Alley along Brovarska ave across 20×20 km (spaced efficiently)
        for (x in -1320..1320 step 56) {
            if (kotlin.math.abs(x) < 28) continue
            addIfClear(x.toFloat(), 14.5f, 1.05f + ((x / 56).and(1)) * 0.24f, isPine = (x / 56) % 3 == 0)
            addIfClear(x.toFloat(), -14.5f, 1.0f + ((x / 56).and(1)) * 0.2f, isPine = (x / 56) % 2 == 0)
        }
        // Alley along Soborna ave
        for (z in -1240..1240 step 58) {
            if (kotlin.math.abs(z) < 28 || kotlin.math.abs(z - RAIL_Z.toInt()) < 16) continue
            addIfClear(14.5f, z.toFloat(), 1.05f, isPine = (z / 58) % 2 == 0)
            addIfClear(-14.5f, z.toFloat(), 1.0f, isPine = (z / 58) % 3 == 0)
        }
        // Scenic pine groves around the perimeter
        for (i in 0 until 96) {
            val angle = i * (2f * Math.PI.toFloat() / 96f)
            val rad = 1480f + (i % 4) * 48f
            addIfClear(cos(angle) * rad, sin(angle) * rad, 2.1f + (i % 3) * 0.35f, isPine = true)
        }
    }

    val lamps: List<LampProp> = buildList {
        fun addLampIfClear(x: Float, z: Float, yaw: Float) {
            if (isOnCarRoad(x, z, 0.9f)) return
            val blocked = buildings.any { kotlin.math.abs(x - it.x) < it.halfW + 1.8f && kotlin.math.abs(z - it.z) < it.halfD + 1.8f }
            if (!blocked) add(LampProp(x, z, yaw))
        }
        for (x in -680..680 step 52) {
            if (kotlin.math.abs(x) < 16) continue
            addLampIfClear(x.toFloat(), 10.2f, 180f)
            addLampIfClear(x.toFloat(), -10.2f, 0f)
        }
        for (z in -640..640 step 54) {
            if (kotlin.math.abs(z) < 16 || kotlin.math.abs(z - RAIL_Z.toInt()) < 8) continue
            addLampIfClear(10.2f, z.toFloat(), -90f)
            addLampIfClear(-10.2f, z.toFloat(), 90f)
        }
    }

    val landmarks: List<WorldLandmark> = listOf(
        WorldLandmark("Центральна площа", 0f, 0f, Color.rgb(255, 198, 45)),
        WorldLandmark("ФОРА Супермаркет", -30f, -24f, Color.rgb(34, 152, 82)),
        WorldLandmark("Аврора Маркет", 48f, 22f, Color.rgb(255, 206, 22)),
        WorldLandmark("Копієчка Продукти", -88f, 22f, Color.rgb(218, 42, 46)),
        WorldLandmark("Sensei (Одяг)", -24f, -74f, Color.rgb(255, 198, 45)),
        WorldLandmark("Магазин зброї • Тир", -88f, -76f, Color.rgb(255, 112, 62)),
        WorldLandmark("Нова Пошта №1", -54f, -22f, Color.rgb(220, 32, 42)),
        WorldLandmark("ТехноМаркет • Зарядки", -54f, -42f, Color.rgb(24, 132, 255)),
        WorldLandmark("Селищна рада", -26f, -40f, Color.rgb(255, 214, 52)),
        WorldLandmark("Димерський Ліцей", 36f, -25f, Color.rgb(236, 178, 72)),
        WorldLandmark("Свято-Покровський храм", 24f, -88f, Color.rgb(255, 214, 72)),
        WorldLandmark("АЗС Димерка", -46f, 18f, Color.rgb(42, 168, 255)),
        WorldLandmark("Східний парк • Ковзанка", RINK_X, RINK_Z, Color.rgb(102, 214, 255)),
        WorldLandmark("Головна Ялинка", CHRISTMAS_TREE_X, CHRISTMAS_TREE_Z, Color.rgb(52, 224, 138)),
        WorldLandmark("Новорічний ярмарок", RINK_X + 16f, RINK_Z, Color.rgb(255, 198, 52)),
        WorldLandmark("Електростанція", POWER_PLANT_X, POWER_PLANT_Z, Color.rgb(255, 204, 42)),
        WorldLandmark("Шаурма у Аслбека", 26f, 80f, Color.rgb(255, 132, 42)),
        WorldLandmark("ТЦ Димерка Сіті", -172f, -26f, Color.rgb(72, 168, 242)),
        WorldLandmark("ЖК Зимовий Парк", 172f, -26f, Color.rgb(186, 220, 255)),
        WorldLandmark("Станція В. Димерка", -24f, 82f, Color.rgb(112, 178, 240)),
        WorldLandmark("Кафе і Пекарня", 24f, 22f, Color.rgb(245, 134, 62)),
        WorldLandmark("Аптека", 18f, 38f, Color.rgb(28, 152, 78)),
        WorldLandmark("БАНК Димерки", BANK_X, BANK_Z, Color.rgb(255, 208, 38)),
        WorldLandmark("Поліцейський відділок", POLICE_X, POLICE_Z, Color.rgb(52, 128, 255)),
        WorldLandmark("Лікарня", HOSPITAL_X, HOSPITAL_Z, Color.rgb(255, 68, 78)),
        WorldLandmark("Дім героїв / Збереження", HOME_X, HOME_Z, Color.rgb(34, 229, 139)),
        WorldLandmark("Промзона / Склади", -138f, 26f, Color.rgb(168, 178, 192)),
        WorldLandmark("ЖК Димерка", 134f, 26f, Color.rgb(222, 226, 234)),
        WorldLandmark("ФОРА №2 • Східна", 284f, 28f, Color.rgb(34, 152, 82)),
        WorldLandmark("ТехноМаркет №2 • Схід", 284f, -118f, Color.rgb(24, 132, 255)),
        WorldLandmark("Пожежна ДСНС", 284f, 134f, Color.rgb(224, 52, 48)),
        WorldLandmark("Будинок Культури", -284f, -118f, Color.rgb(255, 214, 52)),
        WorldLandmark("ТЦ Димерка Молл", -284f, 134f, Color.rgb(72, 168, 242)),
        WorldLandmark("Спорткомплекс Арена", -48f, -296f, Color.rgb(52, 162, 255)),
        WorldLandmark("ЖК Калиновий Гай", 120f, 296f, Color.rgb(222, 226, 234)),
        WorldLandmark("ЗРК ППО «Щит Димерки»", 152f, -218f, Color.rgb(34, 229, 139)),
        WorldLandmark("Пшеничні поля", -380f, -260f, Color.rgb(248, 208, 62)),
        WorldLandmark("АЗС Східна", 360f, 32f, Color.rgb(42, 168, 255)),
        WorldLandmark("АЗС Броварська", -360f, -32f, Color.rgb(42, 168, 255)),
        WorldLandmark("Зупинка Лісова", 820f, 82f, Color.rgb(112, 178, 240)),
        WorldLandmark("Зупинка Парникова", -820f, 82f, Color.rgb(112, 178, 240)),
        WorldLandmark("Логіст. центр Схід", 820f, 40f, Color.rgb(168, 178, 192)),
        WorldLandmark("Агробаза Захід", -820f, -40f, Color.rgb(196, 188, 174)),
        WorldLandmark("Траса Кільцева 20×20 км", 4500f, 0f, Color.rgb(255, 208, 62)),
        WorldLandmark("ВІЙСЬКОВА БАЗА", MILITARY_BASE_X, MILITARY_BASE_Z, Color.rgb(122, 178, 78)),
        WorldLandmark("Вокзал Бровари", -4800f, 82f, Color.rgb(112, 178, 240)),
        WorldLandmark("Аеропорт Бориспіль", 6400f, -60f, Color.rgb(52, 192, 255)),
        WorldLandmark("КИЇВ • Майдан Незалежності", -8400f, -40f, Color.rgb(255, 214, 42)),
        WorldLandmark("КИЇВ • Вокзал і Центр", -8400f, 0f, Color.rgb(255, 208, 38)),
    )

    val missionStarts: List<MissionStartMarker> = listOf(
        MissionStartMarker(MissionType.DELIVERY, 20f, 12.5f, "Торт для Каріни", 600),
        MissionStartMarker(MissionType.TOUR, -24f, 16f, "Справа в банку", 1100),
        MissionStartMarker(MissionType.TRAIN_JOB, -24f, 74.5f, "Рейс електрички", 850),
        MissionStartMarker(MissionType.RACE, -15.5f, -12.5f, "Гран-прі 20×20 км", 950),
        MissionStartMarker(MissionType.LAKE_RESCUE, 44f, -48f, "Патруль у парку", 750),
        MissionStartMarker(MissionType.SHAWARMA_RUN, 26f, 70f, "Експрес-шаурма", 800),
        MissionStartMarker(MissionType.TECH_HEIST, -54f, -33.5f, "Кур'єр Техномаркету", 1050),
        MissionStartMarker(MissionType.TAXI_PURSUIT, -120f, 12f, "Слід таксі-бандита", 1300),
        MissionStartMarker(MissionType.FINAL_BANDIT_TAXI, 18f, 3.5f, "ФІНАЛ: Бандит-таксист", 2500),
    )

    val patrolWaypoints: List<Pair<Float, Float>> = listOf(
        0f to -56f, -68f to -56f, -68f to 64f, 68f to 64f, 68f to 0f, 260f to 0f,
        260f to -260f, -260f to -260f, -260f to 260f, 260f to 260f,
        192f to -158f, -238f to -158f, -238f to 151f, 192f to 151f,
    )

    val trafficLoopWaypoints: List<Pair<Float, Float>> = listOf(
        -260f to 0f, 260f to 0f, 260f to 260f, -260f to 260f,
    )

    val trafficRoutes: List<List<Pair<Float, Float>>> = listOf(
        // Route 0: Outer Dymerka ring (-260..260)
        listOf(-260f to 0f, 260f to 0f, 260f to 260f, -260f to 260f),
        // Route 1: Brovarska Avenue wide smooth two-lane loop
        listOf(-250f to 3.5f, 250f to 3.5f, 268f to 0f, 250f to -3.5f, -250f to -3.5f, -268f to 0f),
        // Route 2: Inner Dymerka square loop
        listOf(-68f to -56f, 68f to -56f, 68f to 64f, -68f to 64f),
        // Route 3: Soborna north-south corridor + north ring
        listOf(3.5f to -255f, 255f to -255f, 255f to 0f, -3.5f to 0f, -3.5f to 255f, -255f to 255f, -255f to -255f),
        // Route 4: Kyiv city center loop
        listOf(-8470f to 0f, -8330f to 0f, -8330f to 64f, -8470f to 64f),
        // Route 5: Expanded Greater Dymerka District Loop (North-South-East-West boulevards)
        listOf(-238f to -158f, 192f to -158f, 192f to 151f, -238f to 151f),
        // Route 6: Outer Greater Dymerka North-South Ring (-340..340)
        listOf(-260f to -340f, 260f to -340f, 260f to 340f, -260f to 340f),
    )

    val heroDialogues: List<HeroDialogue> = listOf(
        HeroDialogue(0, 2, "Каріно, бачила ту тачку? Погнали покатаємось!"),
        HeroDialogue(2, 0, "Дімо, тільки без штрафів — поліція поруч!"),
        HeroDialogue(1, 2, "Каріно, тримайся, зараз покажу стант на BMX!"),
        HeroDialogue(2, 1, "Артеме, ти тільки не падай з велика!"),
        HeroDialogue(0, 1, "Артеме, сідаємо на електричку до Києва!"),
        HeroDialogue(1, 0, "Дімо, зустрінемось на платформі чи зайдемо в Sensei!"),
        HeroDialogue(0, 2, "Ходімо в Копієчку чи Аврору після місії!"),
        HeroDialogue(2, 0, "І заїдемо в тир потренуватись зі зброєю!"),
        HeroDialogue(1, 0, "Дімо, ця пісня на радіо — просто топ!"),
        HeroDialogue(2, 1, "Обережно на півночі — там аж в кінці карти військова база!"),
    )

    fun cityName(x: Float, z: Float): String = when {
        kotlin.math.abs(x - (-8400f)) < 550f && kotlin.math.abs(z) < 500f -> "Київ"
        kotlin.math.abs(x - (-4800f)) < 420f && kotlin.math.abs(z) < 400f -> "Бровари"
        kotlin.math.abs(x - 6400f) < 450f && kotlin.math.abs(z) < 400f -> "Бориспіль"
        else -> "Велика Димерка"
    }

    fun districtName(x: Float, z: Float): String {
        val dist = kotlin.math.hypot(x, z)
        return when {
            hypot(x - MILITARY_BASE_X, z - MILITARY_BASE_Z) < 420f -> "Військова база • $AREA_LABEL"
            kotlin.math.abs(x - (-8400f)) < 450f && kotlin.math.abs(z) < 400f -> "Київ • Центр / Вокзал"
            kotlin.math.abs(x - (-4800f)) < 350f && kotlin.math.abs(z) < 350f -> "Бровари • Проспект"
            kotlin.math.abs(x - 6400f) < 400f && kotlin.math.abs(z) < 350f -> "Бориспіль • Аеропорт"
            dist < 65f -> "Центр • $AREA_LABEL"
            x < -100f && kotlin.math.abs(z) < 90f && dist < 350f -> "Промзона • $AREA_LABEL"
            x > 100f && kotlin.math.abs(z) < 90f && dist < 350f -> "ЖК / Східний парк • $AREA_LABEL"
            z > 82f && z < 160f -> "Залізниця • $AREA_LABEL"
            dist < 420f -> "Мікрорайони В. Димерки • $AREA_LABEL"
            dist < 1400f -> "Поля і траси • $AREA_LABEL"
            dist < 4800f -> "Велика траса • $AREA_LABEL"
            else -> "Дальні землі 20×20 км"
        }
    }

    private fun hypot(a: Float, b: Float): Float = kotlin.math.hypot(a, b)

    fun isBuildingEnterable(kind: BuildingKind): Boolean = true

    fun shopKindForBuilding(kind: BuildingKind): ShopKind? = when (kind) {
        BuildingKind.SENSEI -> ShopKind.SENSEI
        BuildingKind.WEAPON_SHOP -> ShopKind.WEAPONS
        BuildingKind.KOPIEYKA, BuildingKind.FORA, BuildingKind.CAFE -> ShopKind.KOPIEYKA
        BuildingKind.SHAWARMA -> ShopKind.SHAWARMA
        BuildingKind.AVRORA -> ShopKind.AVRORA
        BuildingKind.PHARMACY -> ShopKind.AVRORA
        BuildingKind.TECH_SHOP -> ShopKind.TECH
        else -> null
    }

    fun doorPosition(b: Building): Pair<Float, Float> {
        val frontPlusZ = when (b.kind) {
            BuildingKind.FORA,
            BuildingKind.NOVA_POSHTA,
            BuildingKind.TOWN_HALL,
            BuildingKind.SCHOOL,
            BuildingKind.POLICE_STATION,
            BuildingKind.HOSPITAL,
            BuildingKind.HOME,
            BuildingKind.SENSEI,
            BuildingKind.WEAPON_SHOP,
            BuildingKind.TECH_SHOP,
            BuildingKind.CHURCH,
            BuildingKind.MILITARY_HANGAR,
            BuildingKind.MILITARY_TOWER -> true
            BuildingKind.AVRORA,
            BuildingKind.KOPIEYKA -> b.z < 0f
            BuildingKind.BANK,
            BuildingKind.CAFE,
            BuildingKind.SHAWARMA,
            BuildingKind.PHARMACY,
            BuildingKind.STATION,
            BuildingKind.GAS_STATION -> false
            else -> b.z < 0f
        }
        val dz = if (frontPlusZ) b.z + b.halfD + 1.4f else b.z - b.halfD - 1.4f
        return b.x to dz
    }

    fun createMission(type: MissionType): ActiveMission = when (type) {
        MissionType.DELIVERY -> ActiveMission(
            type = type,
            title = "Торт для Каріни",
            checkpoints = listOf(
                MissionCheckpoint(24f, 12f, "Кафе", "Каріна", "Дімо, забери мій торт у Кафе біля площі!"),
                MissionCheckpoint(-54f, -12f, "Нова Пошта", "Діма", "Забрав! Тепер швидко заскочимо на Нову Пошту."),
                MissionCheckpoint(36f, -12f, "Ліцей", "Артем", "Клас! Зараз друзі біля Ліцею зацінять."),
                MissionCheckpoint(HOME_SPAWN_X, HOME_SPAWN_Z, "Дім героїв", "Каріна", "Вези все додому — святкуємо!"),
            ),
            timeLeft = 105f,
            reward = 600,
        )
        MissionType.TOUR -> ActiveMission(
            type = type,
            title = "Справа в банку",
            checkpoints = listOf(
                MissionCheckpoint(BANK_ROB_X, BANK_ROB_Z, "БАНК", "Артем", "Дивись уважно — чи не бачить нас поліція біля Банку!"),
                MissionCheckpoint(48f, 12f, "Аврора", "Діма", "Сумку забрали! Заховайся біля Аврори."),
                MissionCheckpoint(24f, -72f, "Храм", "Каріна", "Тепер їдемо до Свято-Покровського храму."),
                MissionCheckpoint(HOME_SPAWN_X, HOME_SPAWN_Z, "Дім героїв", "Артем", "Тікаємо додому і зберігаємо здобич!"),
            ),
            timeLeft = 120f,
            reward = 1100,
        )
        MissionType.TRAIN_JOB -> ActiveMission(
            type = type,
            title = "Рейс електрички",
            checkpoints = listOf(
                MissionCheckpoint(-24f, 74f, "Станція", "Діма", "Поспішай на станцію — електричка ось-ось прийде!"),
                MissionCheckpoint(46f, 72f, "Східна колія", "Артем", "Круто! Перевір вантаж вздовж колії."),
                MissionCheckpoint(-46f, 18f, "АЗС", "Каріна", "Тепер заправимось на АЗС біля дому."),
                MissionCheckpoint(HOME_SPAWN_X, HOME_SPAWN_Z, "Дім героїв", "Діма", "Місія майже зроблена — додому!"),
            ),
            timeLeft = 110f,
            reward = 850,
        )
        MissionType.RACE -> ActiveMission(
            type = type,
            title = "Гран-прі 20×20 км",
            checkpoints = listOf(
                MissionCheckpoint(180f, 0f, "Броварська пряма", "Артем", "Газ у підлогу! Доведи, що ти найшвидший!"),
                MissionCheckpoint(560f, 0f, "Східна об'їзна", "Каріна", "Ого, яка швидкість! Тримайся дороги!"),
                MissionCheckpoint(560f, 560f, "Південний поворот", "Діма", "Плавний дрифт на повороті!"),
                MissionCheckpoint(0f, 560f, "Південна пряма", "Артем", "Вмикай нітро — фініш попереду!"),
                MissionCheckpoint(0f, 0f, "Центральна площа", "Каріна", "Фініш! Ми чемпіони Великої Димерки!"),
            ),
            timeLeft = 150f,
            reward = 950,
        )
        MissionType.LAKE_RESCUE -> ActiveMission(
            type = type,
            title = "Патруль у парку",
            checkpoints = listOf(
                MissionCheckpoint(44f, -48f, "Східний парк", "Каріна", "Хтось загубив аптечку у Східному парку! Заберімо."),
                MissionCheckpoint(HOSPITAL_SPAWN_X, HOSPITAL_SPAWN_Z, "Лікарня", "Діма", "Швидко доставляємо в Лікарню!"),
                MissionCheckpoint(-30f, -12f, "ФОРА", "Артем", "Супер! Заскочимо у ФОРУ за водою."),
                MissionCheckpoint(POLICE_SPAWN_X, POLICE_SPAWN_Z, "Відділок поліції", "Каріна", "Передамо звіт у відділок поліції."),
            ),
            timeLeft = 120f,
            reward = 750,
        )
        MissionType.SHAWARMA_RUN -> ActiveMission(
            type = type,
            title = "Експрес-шаурма",
            checkpoints = listOf(
                MissionCheckpoint(26f, 70f, "Шаурмічна Аслбека", "Марко", "Аслбек підготував гаряче замовлення — веземо швидко!"),
                MissionCheckpoint(-24f, 74f, "Станція", "Діма", "Перша доставка біля станції — тримай темп!"),
                MissionCheckpoint(-54f, -33.5f, "ТехноМаркет", "Артем", "Занеси одну шаурму продавцю в ТехноМаркет."),
                MissionCheckpoint(36f, -12f, "Ліцей", "Каріна", "Фініш біля Ліцею — все ще гаряче!"),
            ),
            timeLeft = 115f,
            reward = 800,
        )
        MissionType.TECH_HEIST -> ActiveMission(
            type = type,
            title = "Кур'єр Техномаркету",
            checkpoints = listOf(
                MissionCheckpoint(-54f, -33.5f, "ТехноМаркет", "Діма", "Треба перевезти партію павербанків і зарядок 65W."),
                MissionCheckpoint(284f, -108f, "ТехноМаркет №2 • Схід", "Марко", "Добре їдемо! Перевір ящик на східній точці."),
                MissionCheckpoint(-54f, -12f, "Нова Пошта", "Каріна", "Здай посилку на Новій Пошті."),
                MissionCheckpoint(HOME_SPAWN_X, HOME_SPAWN_Z, "Дім героїв", "Артем", "Повертайся додому, заряди телефон і берися за бандита!"),
            ),
            timeLeft = 135f,
            reward = 1050,
        )
        MissionType.TAXI_PURSUIT -> ActiveMission(
            type = type,
            title = "Слід таксі-бандита",
            checkpoints = listOf(
                MissionCheckpoint(-120f, 12f, "Промзона / Склад", "Артем", "Хтось бачив жовте таксі бандита біля промзони!"),
                MissionCheckpoint(-46f, 18f, "АЗС Димерка", "Марко", "Він щойно тут заправлявся! Свіжий слід на Броварській."),
                MissionCheckpoint(192f, -140f, "Східний бульвар", "Каріна", "На камері помітили його жовту машину з ключкою в салоні!"),
                MissionCheckpoint(284f, 122f, "Пожежна ДСНС", "Діма", "Готуємось до фінальної зустрічі з бандитом-таксистом!"),
            ),
            timeLeft = 140f,
            reward = 1300,
        )
        MissionType.FINAL_BANDIT_TAXI -> ActiveMission(
            type = type,
            title = "ФІНАЛ: Бандит-таксист",
            checkpoints = listOf(
                MissionCheckpoint(18f, 3.5f, "Перехопити таксі", "Діма", "Ось він — бандит-таксист! Вдар його таксі або зупини його!"),
                MissionCheckpoint(18f, 3.5f, "Здолати бандита", "Марко", "Обережно, у нього ключка для гольфа! Не дай йому втекти!"),
            ),
            timeLeft = 240f,
            reward = 2500,
        )
    }

    fun createInitialVehicles(): MutableList<VehicleState> = mutableListOf(
        VehicleState(1, VehicleType.CLASSIC, -12f, 0f, 14f, 90f, color = Color.rgb(224, 52, 56), isPlayerOwned = true),
        // Ready-to-ride BMX stunt bicycle right beside the heroes on spawn!
        VehicleState(12, VehicleType.BICYCLE, 5.8f, 0f, 14.4f, 180f, color = Color.rgb(255, 208, 28), isPlayerOwned = true),
        VehicleState(13, VehicleType.BICYCLE, -14f, 0f, 74f, 90f, color = Color.rgb(34, 218, 178), isPlayerOwned = true),
        VehicleState(3, VehicleType.SPORT, -20f, 0f, -10f, 0f, color = Color.rgb(255, 132, 24)),
        VehicleState(4, VehicleType.SUV, 34f, 0f, -11f, 90f, color = Color.rgb(42, 118, 78)),
        VehicleState(5, VehicleType.SCOOTER, 18f, 0f, 14f, -45f, color = Color.rgb(42, 214, 158)),

        // Lively moving AI traffic across Velyka Dymerka streets (buses follow right-hand curb lanes & stop at shelters)
        VehicleState(2, VehicleType.MINIBUS, 44f, 0f, -3.5f, -90f, color = Color.rgb(252, 198, 28), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 1),
        VehicleState(6, VehicleType.CLASSIC, -26f, 0f, 64f, 90f, color = Color.rgb(48, 156, 232), isTrafficAi = true, aiTargetIndex = 2, aiRouteId = 2),
        VehicleState(9, VehicleType.SUV, 68f, 0f, 22f, 180f, color = Color.rgb(232, 238, 244), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 2),
        VehicleState(10, VehicleType.SPORT, 140f, 0f, 3.5f, 90f, color = Color.rgb(255, 62, 112), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 1),
        VehicleState(11, VehicleType.MINIBUS, -150f, 0f, 3.5f, 90f, color = Color.rgb(252, 198, 28), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 1),
        VehicleState(22, VehicleType.CLASSIC, -95f, 0f, 3.5f, 90f, color = Color.rgb(66, 178, 112), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 1),
        VehicleState(23, VehicleType.SUV, 88f, 0f, -3.5f, -90f, color = Color.rgb(52, 82, 138), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 1),
        VehicleState(24, VehicleType.CLASSIC, -40f, 0f, -56f, 90f, color = Color.rgb(228, 118, 42), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 2),
        VehicleState(25, VehicleType.SPORT, 22f, 0f, 64f, -90f, color = Color.rgb(255, 198, 34), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 2),
        VehicleState(26, VehicleType.MINIBUS, -68f, 0f, 18f, 0f, color = Color.rgb(245, 188, 44), isTrafficAi = true, aiTargetIndex = 0, aiRouteId = 2),
        VehicleState(27, VehicleType.CLASSIC, 3.5f, 0f, -95f, 180f, color = Color.rgb(186, 62, 88), isTrafficAi = true, aiTargetIndex = 0, aiRouteId = 3),
        VehicleState(28, VehicleType.SUV, -3.5f, 0f, 118f, 0f, color = Color.rgb(42, 48, 58), isTrafficAi = true, aiTargetIndex = 4, aiRouteId = 3),
        VehicleState(29, VehicleType.CLASSIC, 210f, 0f, 260f, -90f, color = Color.rgb(212, 220, 232), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 0),
        VehicleState(30, VehicleType.SPORT, -210f, 0f, 260f, 0f, color = Color.rgb(34, 218, 168), isTrafficAi = true, aiTargetIndex = 0, aiRouteId = 0),
        VehicleState(31, VehicleType.SUV, 260f, 0f, 88f, 0f, color = Color.rgb(142, 74, 52), isTrafficAi = true, aiTargetIndex = 2, aiRouteId = 0),
        VehicleState(32, VehicleType.CLASSIC, -255f, 0f, -120f, 180f, color = Color.rgb(122, 168, 224), isTrafficAi = true, aiTargetIndex = 6, aiRouteId = 3),
        // Extra lively Velyka Dymerka traffic cars
        VehicleState(38, VehicleType.CLASSIC, 180f, 0f, -3.5f, -90f, color = Color.rgb(242, 246, 252), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 1),
        VehicleState(39, VehicleType.SUV, -210f, 0f, 3.5f, 90f, color = Color.rgb(34, 168, 128), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 1),
        VehicleState(40, VehicleType.SPORT, 48f, 0f, -56f, 90f, color = Color.rgb(238, 62, 68), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 2),
        VehicleState(41, VehicleType.CLASSIC, 68f, 0f, -22f, 180f, color = Color.rgb(255, 214, 72), isTrafficAi = true, aiTargetIndex = 2, aiRouteId = 2),
        VehicleState(42, VehicleType.MINIBUS, -68f, 0f, -26f, 0f, color = Color.rgb(252, 198, 28), isTrafficAi = true, aiTargetIndex = 0, aiRouteId = 2),
        VehicleState(43, VehicleType.SUV, -12f, 0f, 64f, -90f, color = Color.rgb(72, 96, 168), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 2),
        VehicleState(44, VehicleType.CLASSIC, 3.5f, 0f, -180f, 0f, color = Color.rgb(198, 86, 62), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 3),
        VehicleState(45, VehicleType.SPORT, 255f, 0f, -96f, 180f, color = Color.rgb(66, 214, 248), isTrafficAi = true, aiTargetIndex = 2, aiRouteId = 3),
        VehicleState(46, VehicleType.CLASSIC, 120f, 0f, 260f, -90f, color = Color.rgb(142, 152, 168), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 0),
        VehicleState(47, VehicleType.SUV, -80f, 0f, 260f, -90f, color = Color.rgb(92, 56, 48), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 0),
        VehicleState(48, VehicleType.CLASSIC, -120f, 0f, -158f, 90f, color = Color.rgb(42, 134, 218), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 5),
        VehicleState(49, VehicleType.MINIBUS, 192f, 0f, -40f, 180f, color = Color.rgb(255, 196, 34), isTrafficAi = true, aiTargetIndex = 2, aiRouteId = 5),
        VehicleState(50, VehicleType.SUV, -238f, 0f, 40f, 0f, color = Color.rgb(46, 138, 86), isTrafficAi = true, aiTargetIndex = 0, aiRouteId = 5),
        VehicleState(51, VehicleType.CLASSIC, 80f, 0f, -340f, 90f, color = Color.rgb(214, 72, 62), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 6),
        VehicleState(52, VehicleType.MINIBUS, -80f, 0f, 340f, -90f, color = Color.rgb(245, 204, 48), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 6),

        // Roaming yellow Taxis — Bandit Taxi drivers exit with a golf club if you hit their taxi!
        VehicleState(53, VehicleType.CLASSIC, 38f, 0f, 3.5f, 90f, color = Color.rgb(255, 204, 18), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 1, isTaxi = true, isBanditTaxi = true),
        VehicleState(54, VehicleType.CLASSIC, -38f, 0f, -56f, 90f, color = Color.rgb(255, 204, 18), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 2, isTaxi = true, isBanditTaxi = true),
        VehicleState(55, VehicleType.CLASSIC, 68f, 0f, -8f, 180f, color = Color.rgb(255, 214, 42), isTrafficAi = true, aiTargetIndex = 2, aiRouteId = 2, isTaxi = true, isBanditTaxi = false),

        // Police patrols in Velyka Dymerka
        VehicleState(7, VehicleType.POLICE, -52f, 0f, -56f, 90f, color = Color.rgb(245, 248, 255), aiTargetIndex = 0),
        VehicleState(8, VehicleType.POLICE, 68f, 0f, 44f, 180f, color = Color.rgb(245, 248, 255), aiTargetIndex = 4),
        VehicleState(14, VehicleType.POLICE, 38f, 0f, 55f, 90f, color = Color.rgb(245, 248, 255), aiTargetIndex = 3),
        VehicleState(15, VehicleType.POLICE, 54f, 0f, 55f, -90f, color = Color.rgb(245, 248, 255), aiTargetIndex = 4),

        // Kyiv / Brovary / Boryspil vehicles!
        VehicleState(33, VehicleType.SPORT, -8430f, 0f, 0f, 90f, color = Color.rgb(255, 198, 34), isTrafficAi = true, aiTargetIndex = 1, aiRouteId = 4),
        VehicleState(34, VehicleType.MINIBUS, -8360f, 0f, 64f, -90f, color = Color.rgb(252, 198, 28), isTrafficAi = true, aiTargetIndex = 3, aiRouteId = 4),
        VehicleState(35, VehicleType.CLASSIC, -8470f, 0f, 30f, 0f, color = Color.rgb(52, 152, 228), isTrafficAi = true, aiTargetIndex = 0, aiRouteId = 4),
        VehicleState(36, VehicleType.CLASSIC, -4812f, 0f, 64f, 90f, color = Color.rgb(214, 62, 52), isPlayerOwned = true),
        VehicleState(37, VehicleType.AIRPLANE, 6420f, 0f, -120f, 90f, color = Color.rgb(232, 240, 248), isPlayerOwned = true),

        // Military Base vehicles at far north end of 20×20 km map!
        VehicleState(16, VehicleType.TANK, 165f, 0f, -8595f, 180f, color = Color.rgb(74, 88, 56), isPlayerOwned = true),
        VehicleState(17, VehicleType.TANK, 188f, 0f, -8595f, 180f, color = Color.rgb(84, 96, 62), isPlayerOwned = true),
        VehicleState(18, VehicleType.HELICOPTER, 232f, 0f, -8590f, 180f, color = Color.rgb(66, 82, 54), isPlayerOwned = true),
        VehicleState(19, VehicleType.HELICOPTER, 266f, 0f, -8590f, 180f, color = Color.rgb(52, 68, 76), isPlayerOwned = true),
        VehicleState(20, VehicleType.AIRPLANE, 185f, 0f, -8740f, 90f, color = Color.rgb(198, 206, 214), isPlayerOwned = true),
        VehicleState(21, VehicleType.AIRPLANE, 315f, 0f, -8740f, 90f, color = Color.rgb(92, 108, 78), isPlayerOwned = true),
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
        // Near Central Square sidewalks & buildings (strictly clear of vehicle lanes!)
        spots.add(Triple(-22f, 12.6f, true))
        spots.add(Triple(22f, 12.6f, true))
        spots.add(Triple(-22f, -12.6f, true))
        spots.add(Triple(22f, -12.6f, true))
        spots.add(Triple(-54f, -33.5f, true)) // Near Tech Store
        spots.add(Triple(-22f, 74f, true))
        spots.add(Triple(22f, 74f, true))
        // Around the East Park & Station platform
        spots.add(Triple(RINK_X - 14f, RINK_Z + 6f, false))
        spots.add(Triple(RINK_X - 8f, RINK_Z + 12f, true))
        spots.add(Triple(-22f, 88f, true))
        spots.add(Triple(-12f, 88f, true))
        // Outer village stops & intercity station pedestrians
        spots.add(Triple(816f, 88f, true))
        spots.add(Triple(-816f, 88f, true))
        spots.add(Triple(352f, 14f, true))
        spots.add(Triple(-352f, -14f, true))
        // Brovary, Boryspil & Kyiv pedestrians!
        spots.add(Triple(-4800f, 89f, true))
        spots.add(Triple(-4785f, 72f, true))
        spots.add(Triple(6400f, 89f, true))
        spots.add(Triple(6415f, 72f, true))
        spots.add(Triple(-8400f, 89f, true))
        spots.add(Triple(-8385f, 89f, true))
        spots.add(Triple(-8418f, 14f, true))
        spots.add(Triple(-8382f, -14f, true))
        spots.add(Triple(-8425f, 52f, true))
        spots.add(Triple(-8375f, 52f, true))
        // Expanded Greater Dymerka outer district sidewalks!
        spots.add(Triple(-270f, 24f, false))
        spots.add(Triple(270f, 24f, false))
        spots.add(Triple(270f, -118f, false))
        spots.add(Triple(-270f, -118f, false))
        spots.add(Triple(-48f, -278f, true))
        spots.add(Triple(48f, -278f, true))
        spots.add(Triple(-48f, 278f, true))
        spots.add(Triple(48f, 278f, true))
        spots.add(Triple(199f, -45f, false))
        spots.add(Triple(-245f, -45f, false))

        var npcIdSeq = 1
        spots.filter { !isOnCarRoad(it.first, it.second, 0.9f) }.forEachIndexed { idx, (px, pz, axisX) ->
            add(
                NpcPedestrian(
                    id = npcIdSeq++,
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
                    patrolDist = 11f + (idx % 3) * 4f,
                    dir = if (idx % 2 == 0) 1f else -1f,
                    zebraOnly = false,
                ),
            )
        }
        // Dedicated crosswalk pedestrians who cross roads strictly along the zebra stripes!
        val zebraWalkers = listOf(
            zebraCrossings[0], zebraCrossings[1], zebraCrossings[2], zebraCrossings[3],
            zebraCrossings[6], zebraCrossings[7], zebraCrossings[10], zebraCrossings[14],
            zebraCrossings[23], zebraCrossings[25], zebraCrossings[27], zebraCrossings[31],
        )
        zebraWalkers.forEachIndexed { idx, zc ->
            val walkAxisX = !zc.acrossZRoad
            val span = if (zc.acrossZRoad) zc.halfD + 2.6f else zc.halfW + 2.6f
            add(
                NpcPedestrian(
                    id = npcIdSeq++,
                    x = zc.x, z = zc.z,
                    yaw = if (walkAxisX) 90f else 0f,
                    speed = 1.85f + (idx % 3) * 0.25f,
                    walkPhase = idx * 0.9f,
                    shirtColor = shirts[(idx + 2) % shirts.size],
                    pantsColor = pants[(idx + 1) % pants.size],
                    hairColor = hairs[(idx + 2) % hairs.size],
                    skinColor = skins[idx % skins.size],
                    homeX = zc.x, homeZ = zc.z,
                    axisX = walkAxisX,
                    patrolDist = span,
                    dir = if (idx % 2 == 0) 1f else -1f,
                    zebraOnly = true,
                ),
            )
        }
    }.toMutableList()

    fun createInitialCoins(): MutableList<CoinProp> = buildList {
        // Every coin placed strictly along sidewalks, plazas, yards & platforms — zero objects on car roads!
        val pts = mutableListOf(
            13.5f to 16f, 16f to 13.5f, -16f to 13.5f, 13.5f to -16f,
            -38f to -13f, 44f to -13f, 62f to -13f, -56f to 22f,
            -56f to -28f, -24f to -47f, 24f to -47f, 13f to -40f,
            13f to 36f, -30f to 73f, 26f to 73f, 58f to 32f,
            40f to -34f, -46f to 18f, 46f to 13f, -46f to -13f,
            140f to 13.5f, 220f to -13.5f, -140f to 13.5f, -220f to -13.5f,
            13.5f to 160f, -13.5f to -160f, 248f to 120f, -248f to -120f,
            272f to 28f, -272f to 28f, 272f to -118f, -272f to -118f,
            -48f to -282f, 48f to 282f, 152f to -205f, -152f to 210f,
            546f to 13.5f, -546f to -13.5f, 13.5f to -546f, -13.5f to 546f,
            1086f to 13.5f, -1086f to -13.5f, 13.5f to -1086f, -13.5f to 1086f,
        )
        pts.filter { !isOnCarRoad(it.first, it.second, 0.9f) }.forEachIndexed { idx, (cx, cz) ->
            add(CoinProp(id = idx + 1, x = cx, y = 1.25f, z = cz))
        }
    }.toMutableList()

    fun createInitialPickups(): MutableList<PickupItem> = mutableListOf(
        // Health kits (Аптечки)
        PickupItem(1, PickupKind.HEALTH, HOSPITAL_SPAWN_X - 4f, 1.15f, HOSPITAL_SPAWN_Z),
        PickupItem(2, PickupKind.HEALTH, 18f, 1.15f, 30.5f), // Near Pharmacy
        PickupItem(3, PickupKind.HEALTH, -13.5f, 1.15f, 19.5f), // Central Square
        PickupItem(4, PickupKind.HEALTH, -30f, 1.15f, -12.5f), // FORA
        PickupItem(5, PickupKind.HEALTH, 36f, 1.15f, -12.5f), // School
        PickupItem(6, PickupKind.HEALTH, -46f, 1.15f, 13.5f), // Gas station
        PickupItem(7, PickupKind.HEALTH, -24f, 1.15f, 73f), // Station
        PickupItem(8, PickupKind.HEALTH, 48f, 1.15f, 13.5f), // Avrora
        PickupItem(9, PickupKind.HEALTH, 246f, 1.15f, -13f),
        PickupItem(10, PickupKind.HEALTH, -246f, 1.15f, 13f),
        // Body Armor (Бронежилети)
        PickupItem(101, PickupKind.ARMOR, POLICE_SPAWN_X + 5f, 1.15f, POLICE_SPAWN_Z),
        PickupItem(102, PickupKind.ARMOR, BANK_ROB_X - 7f, 1.15f, BANK_ROB_Z + 1f),
        PickupItem(103, PickupKind.ARMOR, 13.5f, 1.15f, 19.5f), // Central Square
        PickupItem(104, PickupKind.ARMOR, -54f, 1.15f, -12.5f), // Nova Poshta
        PickupItem(105, PickupKind.ARMOR, 24f, 1.15f, -72f), // Church square
        PickupItem(106, PickupKind.ARMOR, -138f, 1.15f, 13f), // Industrial zone
        PickupItem(107, PickupKind.ARMOR, 108f, 1.15f, 13f), // East apartments
        PickupItem(108, PickupKind.ARMOR, HOSPITAL_SPAWN_X + 5f, 1.15f, HOSPITAL_SPAWN_Z),
        PickupItem(109, PickupKind.ARMOR, -88f, 1.15f, -66f), // Near Weapon Shop
    ).filter { !isOnCarRoad(it.x, it.z, 0.9f) }.toMutableList()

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

    fun createInitialCats(): MutableList<CatEntity> = mutableListOf(
        // Hero 1 (Діма) ginger cat — Мажор
        CatEntity(
            id = 101,
            x = -4.2f,
            z = 14.0f,
            yaw = 180f,
            furColor = Color.rgb(236, 124, 34),
            accentColor = Color.rgb(255, 224, 186),
            speed = 5.4f,
            homeX = -4.2f,
            homeZ = 14.0f,
            visibleTimer = 999f,
            name = "Мажор",
            ownerHeroId = 0,
        ),
        // Hero 2 (Артем) & Hero 3 (Каріна) black cat — Фелікс
        CatEntity(
            id = 102,
            x = 1.6f,
            z = 16.0f,
            yaw = 180f,
            furColor = Color.rgb(22, 24, 28),
            accentColor = Color.rgb(34, 38, 46),
            speed = 5.4f,
            homeX = 1.6f,
            homeZ = 16.0f,
            visibleTimer = 999f,
            name = "Фелікс",
            ownerHeroId = 1,
        ),
        // Rare neighborhood cats near park, Hero Home, School yard, and cottages
        CatEntity(1, -38f, 56f, 45f, Color.rgb(238, 146, 54), Color.rgb(252, 242, 224), homeX = -38f, homeZ = 56f, visibleTimer = 40f),
        CatEntity(2, 42f, -44f, 120f, Color.rgb(42, 44, 52), Color.rgb(246, 246, 250), homeX = 42f, homeZ = -44f, visibleTimer = 32f),
        CatEntity(3, -16f, -64f, -40f, Color.rgb(168, 174, 186), Color.rgb(236, 240, 246), homeX = -16f, homeZ = -64f, visibleTimer = 28f),
        CatEntity(4, 108f, -72f, 210f, Color.rgb(244, 236, 220), Color.rgb(196, 112, 46), homeX = 108f, homeZ = -72f, visibleTimer = 36f),
        CatEntity(5, -104f, -78f, 15f, Color.rgb(218, 118, 42), Color.rgb(248, 242, 232), homeX = -104f, homeZ = -78f, visibleTimer = 30f),
        CatEntity(6, 98f, 118f, -90f, Color.rgb(112, 116, 126), Color.rgb(240, 240, 244), homeX = 98f, homeZ = 118f, visibleTimer = 35f),
    )

    fun createInitialWinterGifts(): MutableList<WinterGiftProp> {
        val candidates = listOf(
            // Central Square / Christmas Tree & Ice Rink
            CHRISTMAS_TREE_X + 6.5f to CHRISTMAS_TREE_Z - 4.5f,
            19.5f to -30.5f,
            // Near Cafe, TechMart, Shawarma & Hero Home courtyard
            26f to 16f,
            45f to 15.5f,
            28f to 70f,
            HOME_SPAWN_X - 6f to HOME_SPAWN_Z + 4f,
            // School yard, Station platform, Church square
            38f to -14f,
            -26f to 74f,
            22f to -70f,
            // Expanded Dymerka districts (Culture Center, Fire Station, North Cottages, East/West Avenues)
            -218f to 132f,
            216f to -126f,
            -118f to -142f,
            118f to 142f,
            -46f to -278f,
        )
        val boxColors = intArrayOf(
            Color.rgb(228, 48, 68),
            Color.rgb(34, 146, 238),
            Color.rgb(42, 198, 118),
            Color.rgb(168, 72, 238),
            Color.rgb(245, 132, 34),
        )
        val ribbonColors = intArrayOf(
            Color.rgb(255, 214, 48),
            Color.rgb(245, 248, 255),
            Color.rgb(255, 214, 48),
            Color.rgb(255, 214, 48),
            Color.rgb(34, 229, 139),
        )
        return candidates
            .filter { (gx, gz) ->
                !isOnCarRoad(gx, gz, 1.15f) &&
                    buildings.none { b -> b.isSolid && kotlin.math.abs(gx - b.x) < b.halfW + 0.9f && kotlin.math.abs(gz - b.z) < b.halfD + 0.9f }
            }
            .mapIndexed { idx, (gx, gz) ->
                WinterGiftProp(
                    id = idx + 1,
                    x = gx,
                    y = platformHeightAt(gx, gz) + 0.65f,
                    z = gz,
                    boxColor = boxColors[idx % boxColors.size],
                    ribbonColor = ribbonColors[idx % ribbonColors.size],
                )
            }
            .toMutableList()
    }
}
