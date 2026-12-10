package com.kihra.browser

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

/** A short "K-web 95" start screen: Kuu, the name and a blocky loading bar. Shown once per launch. */
object BootSplash {
    fun show(act: Activity) {
        val root = act.findViewById<ViewGroup>(android.R.id.content) ?: return
        val dn = act.resources.displayMetrics.density
        fun dp(n: Int) = (n * dn).toInt()
        val screen = FrameLayout(act)
        screen.setBackgroundColor(0xFF2D1878.toInt())
        screen.isClickable = true
        val col = LinearLayout(act)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        val d = ContextCompat.getDrawable(act, R.drawable.mascot_happy)
        (d as? BitmapDrawable)?.isFilterBitmap = false
        col.addView(ImageView(act).apply { setImageDrawable(d) }, LinearLayout.LayoutParams(dp(130), dp(130)))
        col.addView(TextView(act).apply {
            text = "K-web 95"; textSize = 28f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0)
        })
        col.addView(TextView(act).apply {
            text = "starting up..."; textSize = 12f; setTextColor(0xFFFFB8E8.toInt()); gravity = Gravity.CENTER; setPadding(0, dp(2), 0, dp(14))
        })
        val bar = LinearLayout(act)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.setPadding(dp(4), dp(4), dp(4), dp(4))
        bar.background = BevelBox(0xFF120A2A.toInt(), 0xFFFFB8E8.toInt(), dp(2))
        val blocks = ArrayList<View>()
        for (i in 0 until 12) {
            val b = View(act)
            b.setBackgroundColor(0xFF3A2A7A.toInt())
            bar.addView(b, LinearLayout.LayoutParams(dp(14), dp(18)).apply { marginEnd = dp(2) })
            blocks.add(b)
        }
        col.addView(bar)
        screen.addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        root.addView(screen, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val h = Handler(Looper.getMainLooper())
        for (i in blocks.indices) h.postDelayed({ blocks[i].setBackgroundColor(0xFFFF7ED8.toInt()) }, 120L * (i + 1))
        h.postDelayed({ screen.animate().alpha(0f).setDuration(350).withEndAction { root.removeView(screen) }.start() }, 1750)
    }
}
