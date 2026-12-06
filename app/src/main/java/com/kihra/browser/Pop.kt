package com.kihra.browser

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Themed pop-up messages (they replace Android toasts): a little pixel window in the app's own colors. */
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

    fun show(ctx: Context, text: String) {
        val act = activityOf(ctx)
        if (act == null || act.isFinishing) {
            try { Toast.makeText(ctx.applicationContext, text, Toast.LENGTH_SHORT).show() } catch (e: Exception) { }
            return
        }
        act.runOnUiThread { build(act, text) }
    }

    private fun build(act: Activity, text: String) {
        val root = act.findViewById<ViewGroup>(android.R.id.content) ?: return
        root.findViewWithTag<View>(TAG)?.let { root.removeView(it) }
        val p = Cfg.prefs(act)
        val ink = p.getInt("c_text", Cfg.D_TEXT)
        val bar = p.getInt("c_bar", Cfg.D_BAR)
        val bg = p.getInt("c_bg", Cfg.D_BG)
        val dn = act.resources.displayMetrics.density
        fun dp(n: Int) = (n * dn).toInt()
        val d = dp(4)
        val frame = GradientDrawable().apply { setColor(bg); setStroke(dp(2), ink) }
        val shadow = GradientDrawable().apply { setColor((ink and 0x00FFFFFF) or 0x66000000) }
        val layers = LayerDrawable(arrayOf(shadow, frame))
        layers.setLayerInset(0, d, d, 0, 0)
        layers.setLayerInset(1, 0, 0, d, d)

        val card = LinearLayout(act)
        card.tag = TAG
        card.orientation = LinearLayout.VERTICAL
        card.background = layers
        card.setPadding(0, 0, d, d)
        card.elevation = dp(12).toFloat()
        card.alpha = 0f

        val head = TextView(act)
        head.text = "\u2605 K-web.exe"
        head.textSize = 11f
        head.setTextColor(ink)
        head.setBackgroundColor(bar)
        head.setPadding(dp(8), dp(3), dp(8), dp(3))

        val body = TextView(act)
        body.text = text
        body.textSize = 14f
        body.setTextColor(ink)
        body.maxWidth = dp(300)
        body.setPadding(dp(12), dp(10), dp(12), dp(10))

        card.addView(head)
        card.addView(body)
        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        )
        lp.bottomMargin = dp(if (act is MainActivity) 70 else 32)
        card.setOnClickListener { root.removeView(card) }
        root.addView(card, lp)
        card.animate().alpha(1f).setDuration(120).start()
        card.postDelayed({
            card.animate().alpha(0f).setDuration(300).withEndAction { root.removeView(card) }.start()
        }, 2400)
    }
}
