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
    var signGas = 0
    var signStation = 0
    var signDymerka = 0
    var signBank = 0
    var signPolice = 0
    var signHospital = 0
    var signHome = 0
    var signSave = 0
    var wallWindows = 0
    var wallSchool = 0
    var wallHouse = 0

    fun init() {
        hero1Face = loadDrawable(R.drawable.hero_1_face, Color.rgb(180, 150, 130))
        hero2Face = loadDrawable(R.drawable.hero_2_face, Color.rgb(190, 145, 130))
        hero3Face = loadDrawable(R.drawable.hero_3_face, Color.rgb(224, 184, 166))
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
        signGas = uploadAndRecycle(makeSign("АЗС", "РЕМОНТ • НІТРО", Color.rgb(18, 118, 212), Color.WHITE, Color.rgb(255, 212, 42)), repeat = false)
        signStation = uploadAndRecycle(makeSign("СТАНЦІЯ", "ВЕЛИКА ДИМЕРКА", Color.rgb(34, 62, 118), Color.WHITE, Color.rgb(142, 218, 255)), repeat = false)
        signDymerka = uploadAndRecycle(makeSign("ВЕЛИКА", "ДИМЕРКА", Color.rgb(20, 42, 86), Color.rgb(255, 212, 42), Color.rgb(62, 178, 255)), repeat = false)
        signBank = uploadAndRecycle(makeSign("БАНК", "ВЕЛИКА ДИМЕРКА • СЕЙФ", Color.rgb(18, 96, 52), Color.rgb(255, 214, 48), Color.rgb(255, 214, 48)), repeat = false)
        signPolice = uploadAndRecycle(makeSign("ПОЛІЦІЯ", "ВІДДІЛОК №1", Color.rgb(18, 48, 128), Color.WHITE, Color.rgb(255, 68, 78)), repeat = false)
        signHospital = uploadAndRecycle(makeSign("ЛІКАРНЯ", "ШВИДКА ДОПОМОГА 103", Color.rgb(246, 248, 252), Color.rgb(214, 34, 44), Color.rgb(214, 34, 44)), repeat = false)
        signHome = uploadAndRecycle(makeSign("ДІМ ГЕРОЇВ", "БАЗА • ЗБЕРЕЖЕННЯ", Color.rgb(24, 118, 72), Color.WHITE, Color.rgb(255, 214, 48)), repeat = false)
        signSave = uploadAndRecycle(makeSign("ЗБЕРЕГТИ", "ТОЧКА ЗБЕРЕЖЕННЯ", Color.rgb(34, 88, 168), Color.WHITE, Color.rgb(34, 229, 139)), repeat = false)
        wallWindows = uploadAndRecycle(makeWindows(Color.rgb(218, 210, 194), 4, 5, Color.rgb(62, 96, 134)), repeat = true)
        wallSchool = uploadAndRecycle(makeWindows(Color.rgb(240, 204, 138), 5, 3, Color.rgb(58, 92, 128)), repeat = false)
        wallHouse = uploadAndRecycle(makeWindows(Color.rgb(246, 238, 222), 2, 1, Color.rgb(74, 112, 146)), repeat = false)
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
                // Scale to exact power-of-two (256x256) so GL ES 2.0 handles it safely on all GPUs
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
            // Use GL_LINEAR instead of GL_LINEAR_MIPMAP_LINEAR to avoid NPOT mipmap driver crashes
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
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(52, 56, 66))

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 200) {
            val gx = (i * 73) % size
            val gy = (i * 139) % size
            val v = 42 + (i % 24)
            p.color = Color.rgb(v, v + 2, v + 6)
            c.drawRect(gx.toFloat(), gy.toFloat(), (gx + 6).toFloat(), (gy + 6).toFloat(), p)
        }

        p.color = Color.rgb(218, 222, 232)
        if (horizontal) {
            c.drawRect(0f, 10f, size.toFloat(), 18f, p)
            c.drawRect(0f, size - 18f, size.toFloat(), size - 10f, p)
            p.color = Color.rgb(252, 204, 42)
            c.drawRect(18f, size / 2f - 5f, 110f, size / 2f + 5f, p)
            c.drawRect(148f, size / 2f - 5f, 240f, size / 2f + 5f, p)
        } else {
            c.drawRect(10f, 0f, 18f, size.toFloat(), p)
            c.drawRect(size - 18f, 0f, size - 10f, size.toFloat(), p)
            p.color = Color.rgb(252, 204, 42)
            c.drawRect(size / 2f - 5f, 18f, size / 2f + 5f, 110f, p)
            c.drawRect(size / 2f - 5f, 148f, size / 2f + 5f, 240f, p)
        }
        return bmp
    }

    private fun makeGrass(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(86, 152, 74))
        val p = Paint()
        for (i in 0 until 200) {
            val x = (i * 53) % size
            val y = (i * 97) % size
            p.color = if (i % 2 == 0) Color.rgb(98, 166, 82) else Color.rgb(72, 134, 62)
            c.drawRect(x.toFloat(), y.toFloat(), (x + 22).toFloat(), (y + 18).toFloat(), p)
        }
        return bmp
    }

    private fun makePlaza(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(192, 184, 170))
        val p = Paint()
        val tile = 64
        for (row in 0 until 4) {
            for (col in 0 until 4) {
                p.color = if ((row + col) % 2 == 0) Color.rgb(206, 198, 182) else Color.rgb(184, 176, 162)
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
            Color.rgb(34, 132, 208), Color.rgb(42, 172, 224),
            Shader.TileMode.MIRROR,
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        p.color = Color.argb(72, 255, 255, 255)
        for (y in 20 until size step 36) {
            c.drawRoundRect(RectF(14f, y.toFloat(), 110f, y + 6f), 4f, 4f, p)
            c.drawRoundRect(RectF(142f, y + 14f, 240f, y + 20f), 4f, 4f, p)
        }
        return bmp
    }

    private fun makeUaFlag(): Bitmap {
        // Exact Power-Of-Two (256x128)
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
        // Exact Power-Of-Two (512x128)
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
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(wallColor)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cellW = size.toFloat() / cols
        val cellH = size.toFloat() / rows
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val left = col * cellW + cellW * 0.2f
                val right = (col + 1) * cellW - cellW * 0.2f
                val top = r * cellH + cellH * 0.2f
                val bottom = (r + 1) * cellH - cellH * 0.2f
                p.color = Color.rgb(248, 248, 250)
                c.drawRect(left - 3f, top - 3f, right + 3f, bottom + 3f, p)
                p.color = if ((r + col) % 5 == 0) Color.rgb(252, 224, 142) else glassColor
                c.drawRect(left, top, right, bottom, p)
            }
        }
        return bmp
    }
}
