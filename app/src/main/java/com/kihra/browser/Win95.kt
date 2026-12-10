package com.kihra.browser

import android.animation.AnimatorListenerAdapter
import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable
import android.os.PowerManager
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import java.util.WeakHashMap

/** The "pastel Win95 pixel desktop" building blocks from the Kihra design system. */
object Win95 {
    private fun dn() = Resources.getSystem().displayMetrics.density

    fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
        return Color.argb(255, ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }

    // ---------- bevels ----------
    /** Raised box (button, window). Sunken when the fill is FIELD or NIGHT. A PINK edge adds a selection frame. */
    fun box(fill: Int, edge: Int, strokePx: Int): Drawable = Bevel(fill, edge, false)
    fun sunken(fill: Int): Drawable = Bevel(fill, 0, true)

    /** Raised button that turns sunken while pressed. */
    fun button(fill: Int): Drawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), Bevel(fill, 0, true))
        addState(intArrayOf(), Bevel(fill, 0, false))
    }

    private class Bevel(val fill: Int, val edge: Int, val forceSunk: Boolean) : Drawable() {
        private val p = Paint()
        private fun r(c: Canvas, x: Float, y: Float, w: Float, h: Float, col: Int) {
            if (w <= 0f || h <= 0f) return
            p.color = col
            c.drawRect(x, y, x + w, y + h, p)
        }
        override fun draw(c: Canvas) {
            val b = bounds
            val x = b.left.toFloat(); val y = b.top.toFloat(); val w = b.width().toFloat(); val h = b.height().toFloat()
            val u = 1.2f * dn()
            val sunk = forceSunk || fill == Skin.t(Skin.FIELD) || fill == Skin.t(Skin.NIGHT)
            val hi = Skin.t(Skin.HI); val night = Skin.t(Skin.NIGHT); val face = Skin.t(Skin.FACE); val shade = Skin.t(Skin.SHADE)
            val tl = if (sunk) night else hi; val br = if (sunk) hi else night
            val tl2 = if (sunk) shade else face; val br2 = if (sunk) face else shade
            r(c, x, y, w, h, fill)
            r(c, x, y, w, u, tl); r(c, x, y, u, h, tl)
            r(c, x, y + h - u, w, u, br); r(c, x + w - u, y, u, h, br)
            r(c, x + u, y + u, w - 2 * u, u, tl2); r(c, x + u, y + u, u, h - 2 * u, tl2)
            r(c, x + u, y + h - 2 * u, w - 2 * u, u, br2); r(c, x + w - 2 * u, y + u, u, h - 2 * u, br2)
            if (edge != 0 && edge == Skin.t(Skin.PINK)) {
                val e = 2.4f * dn()
                r(c, x, y, w, e, edge); r(c, x, y + h - e, w, e, edge); r(c, x, y, e, h, edge); r(c, x + w - e, y, e, h, edge)
            }
        }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ---------- title bars with the moving light sweep ----------
    class Title(val bar0: Int, val bar: Int) : Drawable() {
        var sweep = 0f
        private val p = Paint()
        override fun draw(c: Canvas) {
            val b = bounds
            val x = b.left.toFloat(); val y = b.top.toFloat(); val w = b.width().toFloat(); val h = b.height().toFloat()
            for (i in 0 until 24) {
                p.color = mix(bar0, bar, i / 23f)
                c.drawRect(x + w * i / 24f, y, x + w * (i + 1) / 24f + 1f, y + h, p)
            }
            val sx = x + sweep * (w + 120f * dn()) - 40f * dn()
            val a = maxOf(x, sx); val z = minOf(x + w, sx + 16f * dn())
            if (z > a) { p.color = 0x34FFFFFF; c.drawRect(a, y, z, y + h, p) }
        }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }

    private val sweeps = WeakHashMap<View, ValueAnimator>()

    /** Gradient title bar. Light sweep runs only while on screen and never in battery saver. */
    fun titleBar(v: View, bar0: Int, bar: Int) {
        val d = Title(bar0, bar)
        v.background = d
        sweeps.remove(v)?.cancel()
        val ps = try { v.context.getSystemService(PowerManager::class.java).isPowerSaveMode } catch (e: Exception) { false }
        if (ps) return
        val a = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3200; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
            addUpdateListener { d.sweep = it.animatedValue as Float; d.invalidateSelf() }
        }
        sweeps[v] = a
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) { if (!a.isStarted) a.start() }
            override fun onViewDetachedFromWindow(x: View) { a.cancel() }
        })
        if (v.isAttachedToWindow) a.start()
    }

    /** White title text with a dark copy behind it, for readability. */
    fun titleText(t: TextView) {
        t.setTextColor(Color.WHITE)
        t.setShadowLayer(1f, 0.8f * dn(), 0.8f * dn(), 0xB0000000.toInt())
    }

    // ---------- chunky progress blocks ----------
    class Blocks(val color: Int) : Drawable() {
        private val p = Paint()
        override fun draw(c: Canvas) {
            val b = bounds
            val bw = 6f * dn(); val gap = 2f * dn()
            val n = ((level / 10000f) * (b.width() / (bw + gap))).toInt()
            p.color = color
            for (i in 0 until n) c.drawRect(b.left + i * (bw + gap), b.top.toFloat(), b.left + i * (bw + gap) + bw, b.bottom.toFloat(), p)
        }
        override fun onLevelChange(level: Int): Boolean { invalidateSelf(); return true }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ---------- little glitch when a window closes ----------
    fun glitch(v: View, then: () -> Unit) {
        val d = 8f * dn()
        ObjectAnimator.ofFloat(v, "translationX", 0f, -d, d, -d / 2, 0f).apply {
            duration = 170
            addListener(object : AnimatorListenerAdapter() { override fun onAnimationEnd(a: Animator) { v.translationX = 0f; then() } })
            start()
        }
    }

    // ---------- start-menu style popup ----------
    private class Banner(act: Activity, val label: String) : View(act) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            p.shader = LinearGradient(0f, height.toFloat(), 0f, 0f, Skin.t(Skin.BAR0), Skin.t(Skin.PINK), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            p.shader = null
            p.textSize = 17f * dn(); p.typeface = Typeface.DEFAULT_BOLD
            c.save(); c.rotate(-90f, 0f, height.toFloat())
            p.color = 0xB0000000.toInt(); c.drawText(label, 10f * dn() + 1f, height + width * 0.72f + 1f, p)
            p.color = Color.WHITE; c.drawText(label, 10f * dn(), height + width * 0.72f, p)
            c.restore()
        }
    }

    fun menu(act: Activity, anchor: View, menu: Menu, onPick: (MenuItem) -> Unit) {
        fun dp(n: Int) = (n * act.resources.displayMetrics.density).toInt()
        val ink = Skin.t(Skin.INK)
        var pop: PopupWindow? = null
        val list = LinearLayout(act)
        list.orientation = LinearLayout.VERTICAL
        list.setPadding(dp(3), dp(3), dp(3), dp(3))
        for (i in 0 until menu.size()) {
            val mi = menu.getItem(i)
            val raw = mi.title.toString()
            val header = raw.startsWith("\u2014")
            val sub = raw.endsWith("\u2026")
            val row = LinearLayout(act)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(12), dp(if (header) 6 else 10), dp(12), dp(if (header) 2 else 10))
            val tv = TextView(act)
            tv.text = (if (mi.isCheckable) (if (mi.isChecked) "\u2713 " else "   ") else "") + (if (sub) raw.removeSuffix("\u2026").trim() else raw)
            tv.textSize = if (header) 11f else 15f
            tv.setTextColor(if (header) Skin.t(Skin.GREY) else ink)
            if (header) tv.setTypeface(null, Typeface.BOLD)
            row.addView(tv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (sub) row.addView(TextView(act).apply { text = "\u25B8"; setTextColor(ink) })
            if (!header && mi.isEnabled) {
                row.background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_pressed), ColorDrawable(Skin.t(Skin.SOFT)))
                    addState(intArrayOf(), ColorDrawable(0))
                }
                row.setOnClickListener { pop?.dismiss(); onPick(mi) }
            }
            list.addView(row)
        }
        val sv = ScrollView(act)
        sv.addView(list)
        val root = LinearLayout(act)
        root.orientation = LinearLayout.HORIZONTAL
        root.setPadding(dp(3), dp(3), dp(3), dp(3))
        root.background = box(Skin.t(Skin.FACE), 0, 0)
        root.addView(Banner(act, "K-web 95"), LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(sv, LinearLayout.LayoutParams(dp(214), ViewGroup.LayoutParams.WRAP_CONTENT))
        val dm = act.resources.displayMetrics
        list.measure(View.MeasureSpec.makeMeasureSpec(dp(214), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = minOf(list.measuredHeight + dp(12), (dm.heightPixels * 0.72f).toInt())
        val w = dp(214 + 26 + 12)
        val pw = PopupWindow(root, w, h, true)
        pw.setBackgroundDrawable(ColorDrawable(0))
        pw.isOutsideTouchable = true
        pw.elevation = dp(12).toFloat()
        pop = pw
        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)
        val x = loc[0].coerceIn(0, maxOf(0, dm.widthPixels - w))
        val y = if (loc[1] > dm.heightPixels / 2) maxOf(0, loc[1] - h) else loc[1] + anchor.height
        pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
    }

    // ---------- tiny pixel icons for the desktop ----------
    private val ICONS = mapOf(
        "folder" to listOf("..............", ".kkkkk........", ".kyyyykkkkkkk.", ".kyyyyyyyyyyk.", ".kyyyyyyyyyyk.", ".kyyyypyyyyyk.", ".kyyypppyyyyk.", ".kyyyyppyyyyk.", ".kyyyyyyyyyyk.", ".kkkkkkkkkkkk."),
        "down" to listOf("......cc......", "......cc......", "......cc......", "....cccccc....", ".....cccc.....", "......cc......", ".kkkkkkkkkkkk.", ".kggggggggggk.", ".kkkkkkkkkkkk."),
        "trash" to listOf("....kkkk......", ".kkkkkkkkkk...", "..kggggggk....", "..kgkgkgkk....", "..kgkgkgkk....", "..kgkgkgkk....", "..kgkgkgkk....", "..kggggggk....", "...kkkkkk....."),
        "gear" to listOf(".....kk.....", "..k..kk..k..", ".kkkkkkkkkk.", "..kkgggggkk.", ".kkgg..ggkk.", "kkkgg..ggkkk", ".kkgg..ggkk.", "..kkgggggkk.", ".kkkkkkkkkk.", "..k..kk..k..", ".....kk.....")
    )

    fun icon(name: String, scale: Int): Bitmap {
        val g = ICONS[name] ?: ICONS.getValue("folder")
        val w = g.maxOf { it.length }
        val bmp = Bitmap.createBitmap(w * scale, g.size * scale, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val pal = mapOf('k' to Skin.t(Skin.NIGHT), 'y' to Skin.t(Skin.GOLD), 'p' to Skin.t(Skin.PINK), 'c' to Skin.t(Skin.CYAN),
            'g' to Skin.t(Skin.LILAC), 'w' to Skin.t(Skin.HI))
        for ((y, row) in g.withIndex()) for ((x, ch) in row.withIndex()) {
            val col = pal[ch] ?: continue
            p.color = col
            c.drawRect((x * scale).toFloat(), (y * scale).toFloat(), ((x + 1) * scale).toFloat(), ((y + 1) * scale).toFloat(), p)
        }
        return bmp
    }

    // ---------- boot splash ----------
    private class BlockBar(act: Activity) : View(act) {
        var frac = 0f
        private val p = Paint()
        override fun onDraw(c: Canvas) {
            val d = resources.displayMetrics.density
            val bw = 10f * d; val gap = 3f * d
            val n = ((width) / (bw + gap)).toInt()
            p.color = Skin.t(Skin.FIELD); c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            p.color = Skin.t(Skin.PINK)
            for (i in 0 until (n * frac).toInt()) c.drawRect(i * (bw + gap) + gap, gap, i * (bw + gap) + gap + bw, height - gap, p)
        }
    }

    fun boot(act: Activity, sfx: Sfx) {
        val root = act.findViewById<ViewGroup>(android.R.id.content) ?: return
        val dn = act.resources.displayMetrics.density
        fun dp(n: Int) = (n * dn).toInt()
        val v = FrameLayout(act)
        v.setBackgroundColor(Skin.t(Skin.NIGHT))
        v.isClickable = true
        val col = LinearLayout(act)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        val face = ImageView(act)
        val d = androidx.core.content.ContextCompat.getDrawable(act, R.drawable.mascot_happy)
        (d as? BitmapDrawable)?.isFilterBitmap = false
        face.setImageDrawable(d)
        col.addView(face, LinearLayout.LayoutParams(dp(120), dp(120)))
        col.addView(TextView(act).apply { text = "K-web 95"; textSize = 26f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER })
        col.addView(TextView(act).apply { text = "starting up..."; textSize = 12f; setTextColor(Skin.t(Skin.GREY)); gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(14)) })
        val bar = BlockBar(act)
        bar.background = sunken(Skin.t(Skin.FIELD))
        col.addView(bar, LinearLayout.LayoutParams(dp(220), dp(22)))
        v.addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        root.addView(v, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        sfx.startup()
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100
            addUpdateListener { bar.frac = it.animatedValue as Float; bar.invalidate() }
            start()
        }
        v.postDelayed({ v.animate().alpha(0f).setDuration(260).withEndAction { root.removeView(v) }.start() }, 1450)
    }
}
