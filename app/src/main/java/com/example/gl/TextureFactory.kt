package com.example.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import com.example.R

class TextureFactory(private val context: Context) {
    var hero1Face = 0
    var hero2Face = 0
    var hero3Face = 0
    var hero4Face = 0
    var npcFaceMale = 0
    var npcFaceFemale = 0
    var npcFaceBabka = 0
    var npcFaceSon = 0
    var npcFaceOfficer = 0
    var npcFaceTeacher = 0
    var npcFaceAslbek = 0
    var banditTaxiFace = 0
    var roadH = 0
    var roadV = 0
    var grass = 0
    var plaza = 0
    var water = 0
    var flagUa = 0
    var rampStripes = 0
    var signFora = 0
    var signSensei = 0
    var signWeaponShop = 0
    var signKopieyka = 0
    var signAvrora = 0
    var signMilitary = 0
    var signNovaPoshta = 0
    var signTownHall = 0
    var signPharmacy = 0
    var signBusStop = 0
    var signSchool = 0
    var signCafe = 0
    var signShawarma = 0
    var signGas = 0
    var signStation = 0
    var signDymerka = 0
    var signBank = 0
    var signPolice = 0
    var signHospital = 0
    var signHome = 0
    var signSave = 0
    var signTech = 0
    var wallWindows = 0
    var wallSchool = 0
    var wallHouse = 0
    var trainSideUz = 0

    fun init() {
        hero1Face = loadDrawable(R.drawable.hero_1_face, Color.rgb(180, 150, 130))
        hero2Face = loadDrawable(R.drawable.hero_2_face, Color.rgb(190, 145, 130))
        hero3Face = loadDrawable(R.drawable.hero_3_face, Color.rgb(224, 184, 166))
        hero4Face = loadDrawable(R.drawable.hero_4_face, Color.rgb(220, 184, 158))
        npcFaceMale = uploadAndRecycle(makeFaceTexture(kind = 0), repeat = false)
        npcFaceFemale = uploadAndRecycle(makeFaceTexture(kind = 1), repeat = false)
        npcFaceBabka = uploadAndRecycle(makeFaceTexture(kind = 2), repeat = false)
        npcFaceSon = uploadAndRecycle(makeFaceTexture(kind = 3), repeat = false)
        npcFaceOfficer = uploadAndRecycle(makeFaceTexture(kind = 4), repeat = false)
        npcFaceTeacher = uploadAndRecycle(makeFaceTexture(kind = 5), repeat = false)
        npcFaceAslbek = uploadAndRecycle(makeFaceTexture(kind = 6), repeat = false)
        banditTaxiFace = loadDrawable(R.drawable.bandit_taxi_face, Color.rgb(228, 188, 166))

        roadH = uploadAndRecycle(makeRoad(horizontal = true), repeat = true)
        roadV = uploadAndRecycle(makeRoad(horizontal = false), repeat = true)
        grass = uploadAndRecycle(makeGrass(), repeat = true)
        plaza = uploadAndRecycle(makePlaza(), repeat = true)
        water = uploadAndRecycle(makeWater(), repeat = true)
        flagUa = uploadAndRecycle(makeUaFlag(), repeat = false)
        rampStripes = uploadAndRecycle(makeRampStripes(), repeat = true)
        signFora = uploadAndRecycle(makeSign("ФОРА", "СУПЕРМАРКЕТ", Color.rgb(24, 146, 76), Color.WHITE, Color.rgb(255, 224, 62)), repeat = false)
        signSensei = uploadAndRecycle(makeSign("SENSEI", "МАГАЗИН ОДЯГУ", Color.rgb(22, 24, 32), Color.WHITE, Color.rgb(255, 198, 45)), repeat = false)
        signWeaponShop = uploadAndRecycle(makeSign("ЗБРОЯ • ТИР", "СТРІЛЬБА І ТРЕНУВАННЯ", Color.rgb(72, 24, 24), Color.WHITE, Color.rgb(255, 168, 38)), repeat = false)
        signKopieyka = uploadAndRecycle(makeSign("КОПІЄЧКА", "ПРОДУКТИ • НАПОЇ", Color.rgb(218, 42, 46), Color.WHITE, Color.rgb(255, 224, 52)), repeat = false)
        signAvrora = uploadAndRecycle(makeSign("АВРОРА", "МУЛЬТИМАРКЕТ", Color.rgb(255, 206, 22), Color.rgb(22, 26, 36), Color.rgb(214, 42, 52)), repeat = false)
        signMilitary = uploadAndRecycle(makeSign("ВОЄННА БАЗА", "ТАНКИ • ГЕЛІКОПТЕРИ • ЛІТАК", Color.rgb(44, 58, 36), Color.rgb(255, 214, 58), Color.rgb(186, 198, 128)), repeat = false)
        signNovaPoshta = uploadAndRecycle(makeSign("НОВА ПОШТА", "ВІДДІЛЕННЯ №1", Color.rgb(220, 32, 42), Color.WHITE, Color.rgb(255, 224, 224)), repeat = false)
        signTownHall = uploadAndRecycle(makeSign("СЕЛИЩНА РАДА", "ВЕЛИКА ДИМЕРКА", Color.rgb(24, 66, 134), Color.rgb(255, 218, 52), Color.WHITE), repeat = false)
        signPharmacy = uploadAndRecycle(makeSign("АПТЕКА", "ЦІЛОДОБОВО", Color.rgb(240, 248, 244), Color.rgb(24, 152, 76), Color.rgb(24, 152, 76)), repeat = false)
        signBusStop = uploadAndRecycle(makeSign("ЗУПИНКА", "БРОВАРИ — В. ДИМЕРКА", Color.rgb(24, 52, 96), Color.rgb(255, 212, 42), Color.WHITE), repeat = false)
        signSchool = uploadAndRecycle(makeSign("ЛІЦЕЙ", "ВЕЛИКА ДИМЕРКА", Color.rgb(32, 92, 168), Color.WHITE, Color.rgb(255, 212, 58)), repeat = false)
        signCafe = uploadAndRecycle(makeSign("КАФЕ", "СВІЖА ВИПІЧКА", Color.rgb(186, 68, 32), Color.rgb(255, 244, 214), Color.rgb(255, 198, 72)), repeat = false)
        signShawarma = uploadAndRecycle(makeSign("ШАУРМА", "У АСЛБЕКА • 24/7", Color.rgb(198, 62, 18), Color.rgb(255, 232, 128), Color.rgb(255, 192, 36)), repeat = false)
        signGas = uploadAndRecycle(makeSign("АЗС", "РЕМОНТ • НІТРО", Color.rgb(18, 118, 212), Color.WHITE, Color.rgb(255, 212, 42)), repeat = false)
        signStation = uploadAndRecycle(makeSign("СТАНЦІЯ", "ВЕЛИКА ДИМЕРКА", Color.rgb(34, 62, 118), Color.WHITE, Color.rgb(142, 218, 255)), repeat = false)
        signDymerka = uploadAndRecycle(makeSign("ВЕЛИКА", "ДИМЕРКА", Color.rgb(20, 42, 86), Color.rgb(255, 212, 42), Color.rgb(62, 178, 255)), repeat = false)
        signBank = uploadAndRecycle(makeSign("БАНК", "ВЕЛИКА ДИМЕРКА • СЕЙФ", Color.rgb(18, 96, 52), Color.rgb(255, 214, 48), Color.rgb(255, 214, 48)), repeat = false)
        signPolice = uploadAndRecycle(makeSign("ПОЛІЦІЯ", "ВІДДІЛОК №1", Color.rgb(18, 48, 128), Color.WHITE, Color.rgb(255, 68, 78)), repeat = false)
        signHospital = uploadAndRecycle(makeSign("ЛІКАРНЯ", "ШВИДКА ДОПОМОГА 103", Color.rgb(246, 248, 252), Color.rgb(214, 34, 44), Color.rgb(214, 34, 44)), repeat = false)
        signHome = uploadAndRecycle(makeSign("ДІМ ГЕРОЇВ", "БАЗА • ЗБЕРЕЖЕННЯ", Color.rgb(24, 118, 72), Color.WHITE, Color.rgb(255, 214, 48)), repeat = false)
        signSave = uploadAndRecycle(makeSign("ЗБЕРЕГТИ", "ТОЧКА ЗБЕРЕЖЕННЯ", Color.rgb(34, 88, 168), Color.WHITE, Color.rgb(34, 229, 139)), repeat = false)
        signTech = uploadAndRecycle(makeSign("ТЕХНОМАРКЕТ", "ЗАРЯДКИ • ПАВЕРБАНКИ", Color.rgb(16, 34, 68), Color.rgb(102, 232, 255), Color.rgb(34, 229, 139)), repeat = false)
        wallWindows = uploadAndRecycle(makeWindows(Color.rgb(218, 210, 194), 4, 5, Color.rgb(52, 86, 128)), repeat = true)
        wallSchool = uploadAndRecycle(makeWindows(Color.rgb(240, 204, 138), 5, 3, Color.rgb(48, 84, 124)), repeat = false)
        wallHouse = uploadAndRecycle(makeWindows(Color.rgb(246, 238, 222), 2, 1, Color.rgb(66, 108, 146)), repeat = false)
        trainSideUz = uploadAndRecycle(makeTrainSideUz(), repeat = false)
    }

    /**
     * Crisp 256x256 painted expressive faces for NPCs, Police, Babka, Aunt, Son, & Teachers.
     * kind: 0 = Male, 1 = Female/Aunt, 2 = Babka, 3 = Son/Student, 4 = Officer, 5 = Teacher
     */
    private fun makeFaceTexture(kind: Int): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val skin = when (kind) {
            2 -> Color.rgb(232, 198, 174)
            3 -> Color.rgb(244, 208, 184)
            4 -> Color.rgb(226, 188, 160)
            6 -> Color.rgb(218, 176, 144)
            else -> Color.rgb(236, 198, 170)
        }
        c.drawColor(skin)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Subtle forehead & cheek shading for depth
        p.shader = LinearGradient(0f, 0f, 0f, s.toFloat(), Color.argb(36, 140, 90, 60), Color.argb(28, 120, 70, 50), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        p.shader = null

        // Rosy cheeks
        p.color = Color.argb(if (kind == 1 || kind == 3) 68 else 40, 232, 102, 108)
        c.drawOval(RectF(36f, 134f, 82f, 164f), p)
        c.drawOval(RectF(174f, 134f, 220f, 164f), p)

        // Babka headscarf / bangs framing
        if (kind == 2) {
            p.color = Color.rgb(168, 46, 58)
            c.drawRect(0f, 0f, s.toFloat(), 44f, p)
            c.drawRect(0f, 0f, 28f, s.toFloat(), p)
            c.drawRect(s - 28f, 0f, s.toFloat(), s.toFloat(), p)
            // Wrinkle lines
            p.color = Color.argb(85, 132, 92, 72)
            p.strokeWidth = 3f
            c.drawLine(72f, 58f, 184f, 58f, p)
            c.drawLine(84f, 70f, 172f, 70f, p)
        } else if (kind == 1 || kind == 5) {
            // Soft hair bangs
            p.color = if (kind == 5) Color.rgb(108, 66, 44) else Color.rgb(78, 46, 28)
            c.drawOval(RectF(-10f, -18f, 140f, 56f), p)
            c.drawOval(RectF(116f, -18f, 266f, 56f), p)
        }

        // Eyes (or Officer sunglasses)
        if (kind == 4) {
            // Cool police aviators
            p.color = Color.rgb(18, 22, 32)
            c.drawRoundRect(RectF(42f, 86f, 114f, 134f), 14f, 14f, p)
            c.drawRoundRect(RectF(142f, 86f, 214f, 134f), 14f, 14f, p)
            p.strokeWidth = 7f
            c.drawLine(112f, 98f, 144f, 98f, p)
            // Lens reflection highlight
            p.color = Color.argb(120, 120, 200, 255)
            p.strokeWidth = 5f
            c.drawLine(56f, 96f, 82f, 122f, p)
            c.drawLine(156f, 96f, 182f, 122f, p)
        } else {
            val eyeY = 108f
            val lx = 78f
            val rx = 178f
            // Sclera
            p.color = Color.WHITE
            c.drawOval(RectF(lx - 24f, eyeY - 16f, lx + 24f, eyeY + 16f), p)
            c.drawOval(RectF(rx - 24f, eyeY - 16f, rx + 24f, eyeY + 16f), p)
            // Iris
            p.color = when (kind) {
                1, 3 -> Color.rgb(48, 122, 186)
                2, 5 -> Color.rgb(74, 118, 78)
                else -> Color.rgb(86, 60, 40)
            }
            c.drawCircle(lx, eyeY, 11f, p)
            c.drawCircle(rx, eyeY, 11f, p)
            // Pupil + specular catchlight
            p.color = Color.rgb(18, 20, 26)
            c.drawCircle(lx, eyeY, 6f, p)
            c.drawCircle(rx, eyeY, 6f, p)
            p.color = Color.WHITE
            c.drawCircle(lx - 4f, eyeY - 4f, 3f, p)
            c.drawCircle(rx - 4f, eyeY - 4f, 3f, p)

            // Eyelashes for female/aunt
            if (kind == 1) {
                p.color = Color.rgb(24, 20, 22)
                p.strokeWidth = 4f
                c.drawLine(lx - 24f, eyeY - 10f, lx + 24f, eyeY - 14f, p)
                c.drawLine(rx - 24f, eyeY - 14f, rx + 24f, eyeY - 10f, p)
            }
        }

        // Eyebrows (expressive!)
        p.color = if (kind == 2) Color.rgb(172, 174, 180) else Color.rgb(54, 36, 24)
        p.strokeWidth = 7f
        p.strokeCap = Paint.Cap.ROUND
        if (kind == 2 || kind == 5 || kind == 4) {
            // Stern/focused brow
            c.drawLine(50f, 74f, 106f, 84f, p)
            c.drawLine(150f, 84f, 206f, 74f, p)
        } else {
            c.drawLine(52f, 80f, 104f, 76f, p)
            c.drawLine(152f, 76f, 204f, 80f, p)
        }

        // Babka / Teacher glasses
        if (kind == 2 || kind == 5) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 5f
            p.color = Color.rgb(44, 48, 58)
            c.drawRoundRect(RectF(48f, 88f, 108f, 128f), 12f, 12f, p)
            c.drawRoundRect(RectF(148f, 88f, 208f, 128f), 12f, 12f, p)
            c.drawLine(108f, 106f, 148f, 106f, p)
            p.style = Paint.Style.FILL
        }

        // Nose shading
        p.color = Color.argb(95, 168, 112, 86)
        p.strokeWidth = 5f
        c.drawLine(128f, 114f, 124f, 152f, p)
        c.drawLine(118f, 154f, 138f, 154f, p)

        // Mouth (open shouting for Son / stern for Babka / warm smile for Male/Female)
        when (kind) {
            3 -> {
                // Shouting open mouth ("МАМО!!")
                p.color = Color.rgb(156, 46, 52)
                c.drawOval(RectF(104f, 178f, 152f, 212f), p)
                p.color = Color.WHITE
                c.drawRect(112f, 180f, 144f, 188f, p)
            }
            2, 5 -> {
                // Stern mouth
                p.color = Color.rgb(158, 72, 76)
                p.strokeWidth = 6f
                c.drawLine(102f, 194f, 154f, 190f, p)
            }
            else -> {
                // Natural smile
                p.color = if (kind == 1) Color.rgb(204, 62, 84) else Color.rgb(174, 86, 82)
                p.strokeWidth = 6f
                p.style = Paint.Style.STROKE
                c.drawArc(RectF(96f, 168f, 160f, 204f), 16f, 148f, false, p)
                p.style = Paint.Style.FILL
                if (kind == 6) {
                    // Friendly Aslbek trimmed mustache & beard
                    p.color = Color.rgb(34, 24, 18)
                    c.drawRoundRect(RectF(86f, 162f, 170f, 180f), 9f, 9f, p)
                    c.drawArc(RectF(62f, 174f, 194f, 248f), 0f, 180f, true, p)
                    p.color = Color.WHITE
                    c.drawRoundRect(RectF(104f, 186f, 152f, 199f), 5f, 5f, p)
                }
            }
        }
        return bmp
    }

    private fun loadDrawable(resId: Int, fallbackColor: Int): Int {
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeResource(context.resources, resId, opts)
            if (raw == null) {
                uploadAndRecycle(makeSolid(fallbackColor), repeat = false)
            } else {
                val pot = Bitmap.createScaledBitmap(raw, 256, 256, true)
                if (pot !== raw) raw.recycle()
                uploadAndRecycle(pot, repeat = false)
            }
        } catch (t: Throwable) {
            Log.e("TextureFactory", "Failed to load drawable $resId", t)
            uploadAndRecycle(makeSolid(fallbackColor), repeat = false)
        }
    }

    private fun makeSolid(color: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        return bmp
    }

    private fun uploadAndRecycle(bmp: Bitmap, repeat: Boolean): Int {
        return try {
            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            if (tex[0] == 0) {
                if (!bmp.isRecycled) bmp.recycle()
                return 0
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            if (!bmp.isRecycled) bmp.recycle()
            tex[0]
        } catch (t: Throwable) {
            Log.e("TextureFactory", "Failed to upload texture", t)
            if (!bmp.isRecycled) bmp.recycle()
            0
        }
    }

    private fun makeRoad(horizontal: Boolean): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(46, 50, 60))

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Rich asphalt grain & tire track wear
        for (i in 0 until 650) {
            val gx = (i * 73) % size
            val gy = (i * 139) % size
            val v = 38 + (i % 26)
            p.color = Color.rgb(v, v + 2, v + 6)
            c.drawRect(gx.toFloat(), gy.toFloat(), (gx + 5).toFloat(), (gy + 5).toFloat(), p)
        }

        // Raised stone curbs & Crisp Ukrainian road markings
        if (horizontal) {
            p.color = Color.rgb(122, 128, 138)
            c.drawRect(0f, 0f, size.toFloat(), 14f, p)
            c.drawRect(0f, size - 14f, size.toFloat(), size.toFloat(), p)
            p.color = Color.rgb(228, 232, 240)
            c.drawRect(0f, 20f, size.toFloat(), 32f, p)
            c.drawRect(0f, size - 32f, size.toFloat(), size - 20f, p)
            p.color = Color.rgb(252, 206, 38)
            c.drawRect(24f, size / 2f - 7f, 210f, size / 2f + 7f, p)
            c.drawRect(284f, size / 2f - 7f, 472f, size / 2f + 7f, p)
        } else {
            p.color = Color.rgb(122, 128, 138)
            c.drawRect(0f, 0f, 14f, size.toFloat(), p)
            c.drawRect(size - 14f, 0f, size.toFloat(), size.toFloat(), p)
            p.color = Color.rgb(228, 232, 240)
            c.drawRect(20f, 0f, 32f, size.toFloat(), p)
            c.drawRect(size - 32f, 0f, size - 20f, size.toFloat(), p)
            p.color = Color.rgb(252, 206, 38)
            c.drawRect(size / 2f - 7f, 24f, size / 2f + 7f, 210f, p)
            c.drawRect(size / 2f - 7f, 284f, size / 2f + 7f, 472f, p)
        }
        return bmp
    }

    private fun makeGrass(): Bitmap {
        // Crisp winter snow blanket with gentle icy-blue drift shadows & frost sparkles
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(226, 236, 248))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 650) {
            val x = (i * 53) % size
            val y = (i * 97) % size
            p.color = when (i % 4) {
                0 -> Color.rgb(240, 246, 254)
                1 -> Color.rgb(208, 222, 238)
                2 -> Color.rgb(232, 242, 252)
                else -> Color.rgb(196, 214, 234)
            }
            c.drawOval(RectF(x.toFloat(), y.toFloat(), (x + 28).toFloat(), (y + 18).toFloat()), p)
            if (i % 19 == 0) {
                p.color = Color.WHITE
                c.drawCircle(x + 8f, y + 7f, 2.4f, p)
            }
        }
        return bmp
    }

    private fun makePlaza(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(168, 162, 150))
        val p = Paint()
        val tile = 64
        for (row in 0 until 8) {
            for (col in 0 until 8) {
                p.color = when {
                    (row + col) % 4 == 0 -> Color.rgb(198, 190, 176)
                    (row + col) % 2 == 0 -> Color.rgb(212, 204, 190)
                    else -> Color.rgb(184, 176, 164)
                }
                c.drawRect(
                    (col * tile + 2).toFloat(),
                    (row * tile + 2).toFloat(),
                    ((col + 1) * tile - 2).toFloat(),
                    ((row + 1) * tile - 2).toFloat(),
                    p,
                )
            }
        }
        return bmp
    }

    private fun makeWater(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            Color.rgb(28, 124, 204), Color.rgb(44, 178, 230),
            Shader.TileMode.MIRROR,
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        p.color = Color.argb(82, 255, 255, 255)
        for (y in 20 until size step 36) {
            c.drawRoundRect(RectF(14f, y.toFloat(), 110f, y + 6f), 4f, 4f, p)
            c.drawRoundRect(RectF(142f, y + 14f, 240f, y + 20f), 4f, 4f, p)
        }
        return bmp
    }

    private fun makeUaFlag(): Bitmap {
        val bmp = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.rgb(0, 91, 187)
        c.drawRect(0f, 0f, 256f, 64f, p)
        p.color = Color.rgb(255, 213, 0)
        c.drawRect(0f, 64f, 256f, 128f, p)
        return bmp
    }

    private fun makeRampStripes(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(255, 198, 22))
        val p = Paint()
        p.color = Color.rgb(36, 40, 48)
        for (y in 0 until size step 64) {
            c.drawRect(0f, y.toFloat(), size.toFloat(), (y + 24).toFloat(), p)
        }
        return bmp
    }

    private fun makeSign(
        title: String,
        subtitle: String,
        bgColor: Int,
        titleColor: Int,
        accentColor: Int,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(512, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bgColor)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = accentColor
        c.drawRect(0f, 0f, 512f, 10f, p)
        c.drawRect(0f, 118f, 512f, 128f, p)

        p.color = titleColor
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = 58f
        c.drawText(title, 256f, 72f, p)

        p.color = accentColor
        p.textSize = 24f
        c.drawText(subtitle, 256f, 106f, p)
        return bmp
    }

    private fun makeWindows(wallColor: Int, cols: Int, rows: Int, glassColor: Int): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(wallColor)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Architectural floor-ledge horizontal lines
        p.color = Color.argb(38, 30, 35, 45)
        val cellH = size.toFloat() / rows
        for (r in 1 until rows) {
            c.drawRect(0f, r * cellH - 3f, size.toFloat(), r * cellH + 3f, p)
        }
        val cellW = size.toFloat() / cols
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val left = col * cellW + cellW * 0.18f
                val right = (col + 1) * cellW - cellW * 0.18f
                val top = r * cellH + cellH * 0.18f
                val bottom = (r + 1) * cellH - cellH * 0.18f
                p.color = Color.rgb(246, 246, 250)
                c.drawRect(left - 5f, top - 5f, right + 5f, bottom + 7f, p)
                p.color = if ((r + col) % 4 == 0) Color.rgb(255, 226, 138) else glassColor
                c.drawRect(left, top, right, bottom, p)
                // Window crossbar mullion
                p.color = Color.rgb(242, 242, 246)
                c.drawRect((left + right) * 0.5f - 2f, top, (left + right) * 0.5f + 2f, bottom, p)
            }
        }
        return bmp
    }

    /**
     * Crisp 512x128 Ukrzaliznytsia (УЗ / ЕПЛ9Т / ЕР9М) electric train side livery texture.
     */
    private fun makeTrainSideUz(): Bitmap {
        val w = 512
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Metallic light-grey/silver body gradient
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.rgb(228, 234, 242), Color.rgb(192, 202, 214), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Subtle corrugated side ribbing
        p.color = Color.argb(38, 92, 104, 122)
        for (ry in 88 until 122 step 5) {
            c.drawRect(0f, ry.toFloat(), w.toFloat(), (ry + 2).toFloat(), p)
        }

        // Iconic Ukrainian Railways blue & yellow stripes
        p.color = Color.rgb(0, 91, 187)
        c.drawRect(0f, 0f, w.toFloat(), 16f, p)
        c.drawRect(0f, 70f, w.toFloat(), 92f, p)
        p.color = Color.rgb(255, 213, 0)
        c.drawRect(0f, 92f, w.toFloat(), 102f, p)
        p.color = Color.rgb(24, 52, 98)
        c.drawRect(0f, 118f, w.toFloat(), 128f, p)

        // Passenger windows row
        for (wx in listOf(78f, 148f, 218f, 288f, 358f)) {
            p.color = Color.rgb(42, 48, 58)
            c.drawRoundRect(RectF(wx - 2f, 24f, wx + 54f, 64f), 6f, 6f, p)
            p.color = Color.rgb(148, 198, 232)
            c.drawRoundRect(RectF(wx + 2f, 28f, wx + 50f, 60f), 4f, 4f, p)
            // Soft diagonal reflection
            p.color = Color.argb(90, 255, 255, 255)
            c.drawRect(wx + 8f, 29f, wx + 18f, 59f, p)
        }

        // Sliding door seams & yellow safety edges
        for (dx in listOf(14f, 456f)) {
            p.color = Color.rgb(255, 204, 24)
            c.drawRect(dx, 18f, dx + 42f, 116f, p)
            p.color = Color.rgb(0, 91, 187)
            c.drawRect(dx + 3f, 21f, dx + 39f, 113f, p)
            p.color = Color.rgb(152, 204, 238)
            c.drawRect(dx + 8f, 28f, dx + 34f, 62f, p)
            p.color = Color.rgb(255, 213, 0)
            c.drawRect(dx + 20f, 18f, dx + 22f, 116f, p)
        }

        // Bold "УЗ • УКРЗАЛІЗНИЦЯ" emblem centered on the blue stripe
        p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = 15f
        c.drawText("УЗ  •  УКРЗАЛІЗНИЦЯ  •  ЕПЛ9Т", 256f, 86f, p)
        p.color = Color.rgb(255, 213, 0)
        p.textSize = 12f
        c.drawText("КИЇВ — БРОВАРИ — ДИМЕРКА — БОРИСПІЛЬ", 256f, 114f, p)
        return bmp
    }
}
