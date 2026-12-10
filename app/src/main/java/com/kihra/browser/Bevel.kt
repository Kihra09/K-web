package com.kihra.browser

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable

/** A box with classic raised 3D edges (light top-left, shaded bottom-right) inside a dark outline. */
class BevelBox(private val fill: Int, private val ink: Int, private val strokePx: Int) : GradientDrawable() {
    private val paint = Paint()

    init {
        setColor(fill)
        setStroke(strokePx, ink)
    }

    override fun draw(c: Canvas) {
        super.draw(c)
        val s = Math.max(1, strokePx)
        val l = (bounds.left + s).toFloat()
        val t = (bounds.top + s).toFloat()
        val r = (bounds.right - s).toFloat()
        val b = (bounds.bottom - s).toFloat()
        if (r - l < s * 4 || b - t < s * 4) return
        paint.color = 0xCCFFFFFF.toInt()
        c.drawRect(l, t, r, t + s, paint)
        c.drawRect(l, t, l + s, b, paint)
        paint.color = (ink and 0x00FFFFFF) or 0x66000000
        c.drawRect(l, b - s, r, b, paint)
        c.drawRect(r - s, t, r, b, paint)
    }
}

object Bevel {
    fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(x: Int, sh: Int) = (x shr sh) and 0xFF
        fun m(sh: Int) = (ch(a, sh) + (ch(b, sh) - ch(a, sh)) * f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
    }

    /** Title-bar gradient, deep color on the left to hot pink on the right (white text on top). */
    fun title(ink: Int, bar: Int): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ink or 0xFF000000.toInt(), mix(bar, 0xFFFF7ED8.toInt(), 0.55f)))
}
