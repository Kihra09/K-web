package com.kihra.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Screen shaders: TV and game-style looks drawn over the whole app (like a filter on a real screen).
 * Touches pass straight through. Animated looks redraw ~14 times a second.
 */
class ScreenFx @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    companion object {
        val NAMES = listOf(
            "Off", "CRT Classic", "CRT Curved Glass", "Trinitron (aperture grille)", "Old TV Static",
            "VHS Tape", "Game Boy", "Amber Terminal", "Green Phosphor", "Sepia Film",
            "Neon Vaporwave", "Dream Bloom", "LCD Pixel Grid", "Blueprint", "Arcade Cabinet"
        )
        private val ANIMATED = setOf(4, 5, 9, 14)
    }

    private var mode = 0
    private var level = 0.6f
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var scanShader: BitmapShader? = null
    private var maskShader: BitmapShader? = null
    private var gridShader: BitmapShader? = null
    private var gridCell = 0
    private var noiseShader: BitmapShader? = null

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        visibility = GONE
    }

    fun set(newMode: Int, percent: Int) {
        mode = newMode.coerceIn(0, NAMES.size - 1)
        level = (percent / 100f).coerceIn(0f, 1f)
        visibility = if (mode == 0) GONE else VISIBLE
        invalidate()
    }

    // ---------- tiles (built once, reused) ----------

    private fun scanTile(): BitmapShader {
        scanShader?.let { return it }
        val period = maxOf(3, (3 * d).toInt())
        val bmp = Bitmap.createBitmap(1, period, Bitmap.Config.ARGB_8888)
        for (y in 0 until period) {
            val a = when (y) { 0 -> 255; 1 -> 150; else -> 0 }
            bmp.setPixel(0, y, Color.argb(a, 0, 0, 0))
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also { scanShader = it }
    }

    private fun maskTile(): BitmapShader {
        maskShader?.let { return it }
        val bmp = Bitmap.createBitmap(3, 1, Bitmap.Config.ARGB_8888)
        bmp.setPixel(0, 0, Color.argb(255, 255, 0, 0))
        bmp.setPixel(1, 0, Color.argb(255, 0, 255, 0))
        bmp.setPixel(2, 0, Color.argb(255, 0, 0, 255))
        val sh = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val m = Matrix()
        val s = maxOf(1f, d * 0.7f)
        m.setScale(s, 1f)
        sh.setLocalMatrix(m)
        maskShader = sh
        return sh
    }

    private fun gridTile(cell: Int): BitmapShader {
        if (gridShader != null && gridCell == cell) return gridShader!!
        val bmp = Bitmap.createBitmap(cell, cell, Bitmap.Config.ARGB_8888)
        for (i in 0 until cell) {
            bmp.setPixel(i, 0, Color.WHITE)
            bmp.setPixel(0, i, Color.WHITE)
        }
        gridCell = cell
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also { gridShader = it }
    }

    private fun noiseTile(): BitmapShader {
        noiseShader?.let { return it }
        val n = 160
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val r = Random(7)
        for (y in 0 until n) for (x in 0 until n) {
            val g = r.nextInt(256)
            bmp.setPixel(x, y, Color.argb(r.nextInt(30, 160), g, g, g))
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also { noiseShader = it }
    }

    // ---------- effect pieces ----------

    private fun fill(c: Canvas, shader: Shader?, color: Int, a: Float) {
        paint.shader = shader
        paint.color = color
        paint.alpha = (255 * a.coerceIn(0f, 1f)).toInt()
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
    }

    private fun scan(c: Canvas, a: Float) = fill(c, scanTile(), Color.BLACK, a)
    private fun mask(c: Canvas, a: Float) = fill(c, maskTile(), Color.WHITE, a)
    private fun grid(c: Canvas, cellDp: Int, a: Float) = fill(c, gridTile(maxOf(3, (cellDp * d).toInt())), Color.WHITE, a)
    private fun tint(c: Canvas, color: Int, a: Float) = fill(c, null, color, a)

    private fun noise(c: Canvas, a: Float) {
        val sh = noiseTile()
        val m = Matrix()
        m.setTranslate(Random.nextInt(160).toFloat(), Random.nextInt(160).toFloat())
        sh.setLocalMatrix(m)
        fill(c, sh, Color.WHITE, a)
    }

    private fun vignette(c: Canvas, a: Float, color: Int = Color.BLACK, start: Float = 0.5f) {
        val w = width.toFloat()
        val h = height.toFloat()
        val edge = Color.argb((255 * a.coerceIn(0f, 1f)).toInt(), Color.red(color), Color.green(color), Color.blue(color))
        val clear = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
        paint.shader = RadialGradient(
            w / 2f, h / 2f, hypot(w, h) / 2f,
            intArrayOf(clear, clear, edge), floatArrayOf(0f, start, 1f), Shader.TileMode.CLAMP
        )
        paint.color = Color.WHITE
        paint.alpha = 255
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    private fun corners(c: Canvas, a: Float, radiusDp: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val path = Path()
        path.addRect(0f, 0f, w, h, Path.Direction.CW)
        path.addRoundRect(RectF(0f, 0f, w, h), radiusDp * d, radiusDp * d, Path.Direction.CCW)
        path.fillType = Path.FillType.EVEN_ODD
        paint.shader = null
        paint.color = Color.BLACK
        paint.alpha = (255 * a.coerceIn(0f, 1f)).toInt()
        c.drawPath(path, paint)
    }

    private fun glare(c: Canvas, a: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = LinearGradient(
            0f, 0f, w * 0.7f, h * 0.35f,
            Color.argb((255 * a.coerceIn(0f, 1f)).toInt(), 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP
        )
        paint.color = Color.WHITE
        paint.alpha = 255
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    private fun gradient(c: Canvas, top: Int, bottom: Int, a: Float) {
        val h = height.toFloat()
        val al = (255 * a.coerceIn(0f, 1f)).toInt()
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            Color.argb(al, Color.red(top), Color.green(top), Color.blue(top)),
            Color.argb(al, Color.red(bottom), Color.green(bottom), Color.blue(bottom)),
            Shader.TileMode.CLAMP
        )
        paint.color = Color.WHITE
        paint.alpha = 255
        c.drawRect(0f, 0f, width.toFloat(), h, paint)
        paint.shader = null
    }

    private fun vhsBar(c: Canvas, l: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val t = (SystemClock.uptimeMillis() % 4500L) / 4500f
        val bandH = 70f * d
        val y = t * (h + bandH) - bandH
        paint.shader = LinearGradient(
            0f, y, 0f, y + bandH,
            intArrayOf(Color.argb(0, 255, 255, 255), Color.argb((60 * l).toInt(), 255, 255, 255), Color.argb(0, 255, 255, 255)),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        paint.color = Color.WHITE
        paint.alpha = 255
        c.drawRect(0f, y, w, y + bandH, paint)
        paint.shader = null
        // little tracking glitches
        paint.color = Color.WHITE
        paint.alpha = (70 * l).toInt()
        repeat(2) {
            val gy = Random.nextFloat() * h
            c.drawRect(0f, gy, w * (0.3f + Random.nextFloat() * 0.7f), gy + 2f * d, paint)
        }
    }

    private fun flicker(c: Canvas, l: Float) {
        paint.shader = null
        paint.color = Color.BLACK
        paint.alpha = (Random.nextFloat() * 28 * l).toInt()
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }

    // ---------- the looks ----------

    override fun onDraw(c: Canvas) {
        if (mode == 0 || width == 0 || height == 0) return
        val l = level
        when (mode) {
            1 -> { scan(c, 0.50f * l); mask(c, 0.22f * l); vignette(c, 0.55f * l); corners(c, 0.75f * l, 26f) }
            2 -> { scan(c, 0.40f * l); mask(c, 0.18f * l); vignette(c, 0.90f * l, start = 0.35f); corners(c, 1f * l, 60f); glare(c, 0.30f * l) }
            3 -> { mask(c, 0.55f * l); scan(c, 0.18f * l); vignette(c, 0.35f * l); corners(c, 0.5f * l, 18f) }
            4 -> { noise(c, 0.85f * l); scan(c, 0.20f * l); vignette(c, 0.45f * l); corners(c, 0.6f * l, 24f) }
            5 -> { tint(c, 0xFFFF9A50.toInt(), 0.07f * l); scan(c, 0.32f * l); noise(c, 0.30f * l); vhsBar(c, l); vignette(c, 0.40f * l) }
            6 -> { tint(c, 0xFF8BAC0F.toInt(), 0.38f * l); grid(c, 3, 0.20f * l); vignette(c, 0.30f * l, 0xFF0F380F.toInt()) }
            7 -> { tint(c, 0xFFFFB000.toInt(), 0.30f * l); scan(c, 0.45f * l); vignette(c, 0.55f * l); corners(c, 0.6f * l, 22f) }
            8 -> { tint(c, 0xFF33FF66.toInt(), 0.22f * l); scan(c, 0.50f * l); noise(c, 0.10f * l); vignette(c, 0.60f * l); corners(c, 0.7f * l, 24f) }
            9 -> { tint(c, 0xFF8B5A2B.toInt(), 0.30f * l); noise(c, 0.30f * l); vignette(c, 0.65f * l); flicker(c, l) }
            10 -> { gradient(c, 0xFFFF4FD8.toInt(), 0xFF30E0FF.toInt(), 0.17f * l); scan(c, 0.30f * l); vignette(c, 0.35f * l, 0xFF2A0A5E.toInt()) }
            11 -> { tint(c, 0xFFFFFFFF.toInt(), 0.09f * l); vignette(c, 0.55f * l, 0xFFFF9AE0.toInt(), 0.3f); glare(c, 0.25f * l) }
            12 -> { grid(c, 3, 0.35f * l); mask(c, 0.10f * l) }
            13 -> { tint(c, 0xFF2050C0.toInt(), 0.28f * l); grid(c, 24, 0.20f * l); vignette(c, 0.30f * l, 0xFF001040.toInt()) }
            14 -> { mask(c, 0.45f * l); scan(c, 0.55f * l); vignette(c, 0.55f * l); corners(c, 0.8f * l, 30f); flicker(c, l) }
        }
        if (mode in ANIMATED) postInvalidateDelayed(70)
    }
}
