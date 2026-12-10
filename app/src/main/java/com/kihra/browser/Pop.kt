package com.kihra.browser

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Themed pop-ups shaped like little old-school message boxes (title bar, icon, text, OK). */
object Pop {
    private const val TAG = "kpop"

    private fun activityOf(ctx: Context): Activity? {
        var c: Context? = ctx
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }

    /** 0 = info, 1 = warning, 2 = error */
    private fun kind(text: String): Int {
        val l = text.lowercase()
        return when {
            l.startsWith("failed") || l.contains("could not") || l.contains("can't") || l.contains("didn't work") || l.contains("error") -> 2
            l.contains("battery") || l.contains("warning") || l.startsWith("no ") || l.contains("blocked") -> 1
            else -> 0
        }
    }

    /** [onTap] adds a button with that label's action (for example Undo). */
    fun show(ctx: Context, text: String, onTap: (() -> Unit)? = null) {
        val act = activityOf(ctx)
        if (act == null || act.isFinishing) {
            try { Toast.makeText(ctx.applicationContext, text, Toast.LENGTH_SHORT).show() } catch (e: Exception) { }
            return
        }
        act.runOnUiThread { build(act, text, onTap) }
    }

    private fun build(act: Activity, text: String, onTap: (() -> Unit)?) {
        val root = act.findViewById<ViewGroup>(android.R.id.content) ?: return
        root.findViewWithTag<View>(TAG)?.let { root.removeView(it) }
        val p = Cfg.prefs(act)
        val ink = p.getInt("c_text", Cfg.D_TEXT)
        val bar = p.getInt("c_bar", Cfg.D_BAR)
        val bg = p.getInt("c_bg", Cfg.D_BG)
        val dn = act.resources.displayMetrics.density
        fun dp(n: Int) = (n * dn).toInt()
        val k = kind(text)
        if (k == 2) (act as? MainActivity)?.playError()

        val d = dp(4)
        val shadow = GradientDrawable().apply { setColor((ink and 0x00FFFFFF) or 0x66000000) }
        val layers = LayerDrawable(arrayOf(shadow, BevelBox(bg, ink, dp(2))))
        layers.setLayerInset(0, d, d, 0, 0)
        layers.setLayerInset(1, 0, 0, d, d)

        val card = LinearLayout(act)
        card.tag = TAG
        card.orientation = LinearLayout.VERTICAL
        card.background = layers
        card.setPadding(dp(3), dp(3), d + dp(3), d + dp(3))
        card.elevation = dp(12).toFloat()
        card.alpha = 0f

        val head = LinearLayout(act)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.background = Bevel.title(ink, bar)
        head.setPadding(dp(8), dp(2), dp(2), dp(2))
        val title = TextView(act)
        title.text = "K-web.exe"
        title.textSize = 12f
        title.setTextColor(Color.WHITE)
        title.setTypeface(null, Typeface.BOLD)
        head.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val x = TextView(act)
        x.text = "\u2715"
        x.textSize = 12f
        x.gravity = Gravity.CENTER
        x.setTextColor(ink)
        x.background = BevelBox(bg, ink, dp(1))
        head.addView(x, LinearLayout.LayoutParams(dp(22), dp(20)))
        card.addView(head)

        val row = LinearLayout(act)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(12), dp(12), dp(14), dp(6))
        val icon = TextView(act)
        icon.gravity = Gravity.CENTER
        icon.textSize = 18f
        icon.setTypeface(null, Typeface.BOLD)
        val oval = GradientDrawable()
        oval.shape = GradientDrawable.OVAL
        when (k) {
            2 -> { icon.text = "\u2715"; icon.setTextColor(Color.WHITE); oval.setColor(0xFFE03A3A.toInt()) }
            1 -> { icon.text = "!"; icon.setTextColor(0xFF3A2A00.toInt()); oval.setColor(0xFFFFC83A.toInt()) }
            else -> { icon.text = "i"; icon.setTextColor(Color.WHITE); oval.setColor(0xFF3A6DF0.toInt()) }
        }
        icon.background = oval
        row.addView(icon, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(12) })
        val body = TextView(act)
        body.text = text
        body.textSize = 14f
        body.setTextColor(ink)
        body.maxWidth = dp(230)
        row.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        card.addView(row)

        val btn = TextView(act)
        btn.text = if (onTap != null) "\u21B6 Undo" else "OK"
        btn.textSize = 13f
        btn.gravity = Gravity.CENTER
        btn.setTextColor(ink)
        btn.background = BevelBox(bg, ink, dp(2))
        btn.setPadding(dp(18), dp(6), dp(18), dp(6))
        card.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10); topMargin = dp(4)
        })

        val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        fun close() { root.removeView(card) }
        x.setOnClickListener { close() }
        btn.setOnClickListener { close(); onTap?.invoke() }
        root.addView(card, lp)
        card.animate().alpha(1f).setDuration(120).start()
        val life = if (onTap != null) 6000L else if (k == 2) 3800L else 2600L
        card.postDelayed({ card.animate().alpha(0f).setDuration(300).withEndAction { close() }.start() }, life)
    }
}
