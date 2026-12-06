package com.kihra.browser

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/**
 * Player.exe: a screen for LocalPlayer. Closing the screen does NOT stop the music or video,
 * it keeps playing like a background tab until you press stop (here or in the notification).
 */
class PlayerActivity : AppCompatActivity() {
    private val INK = 0xFF4B2BC4.toInt()
    private val BORDER = 0xFF5A32C8.toInt()
    private val PINK = 0xFFFFD1F0.toInt()
    private val ui = Handler(Looper.getMainLooper())
    private var root: FrameLayout? = null
    private var surface: SurfaceView? = null
    private var holder: SurfaceHolder? = null
    private var controls: LinearLayout? = null
    private var playBtn: TextView? = null
    private var seek: SeekBar? = null
    private var timeV: TextView? = null
    private var tracking = false
    private var inPip = false
    private val tick = object : Runnable {
        override fun run() { update(); ui.postDelayed(this, 500) }
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun box(fill: Int, stroke: Int, w: Int = 2) =
        GradientDrawable().apply { setColor(fill); setStroke(dp(w), stroke) }

    private fun fmt(ms: Int): String {
        val s = ms / 1000
        return "%d:%02d".format(s / 60, s % 60)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        title = "Player.exe \u2661"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        handle(intent)
        if (!LocalPlayer.active()) { finish(); return }
        build()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
        if (!LocalPlayer.active()) { finish(); return }
        build()
    }

    private fun handle(i: Intent) {
        val u = i.data ?: return
        LocalPlayer.open(this, u, i.getStringExtra("name") ?: "Playing", i.getStringExtra("type") ?: "")
    }

    private fun button(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 18f
        setTextColor(INK)
        gravity = Gravity.CENTER
        background = box(PINK, BORDER)
        layoutParams = LinearLayout.LayoutParams(dp(46), dp(42)).apply { marginEnd = dp(6) }
        setOnClickListener { onClick() }
    }

    private fun build() {
        val video = LocalPlayer.isVideo
        val r = FrameLayout(this)
        root = r
        if (video) r.setBackgroundColor(0xFF000000.toInt()) else r.background = Cfg.patternBg(this)

        surface = null
        if (video) {
            val sv = SurfaceView(this)
            sv.holder.addCallback(object : SurfaceHolder.Callback {
                override fun surfaceCreated(h: SurfaceHolder) { holder = h; LocalPlayer.attach(h) }
                override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { }
                override fun surfaceDestroyed(h: SurfaceHolder) { if (holder === h) { holder = null; LocalPlayer.detach() } }
            })
            r.addView(sv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
            surface = sv
            LocalPlayer.onVideoSize = { fit() }
            r.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fit() }
        } else {
            val d = ContextCompat.getDrawable(this, R.drawable.mascot_happy)
            (d as? BitmapDrawable)?.isFilterBitmap = false
            r.addView(ImageView(this).apply { setImageDrawable(d) },
                FrameLayout.LayoutParams(dp(150), dp(150), Gravity.CENTER).apply { bottomMargin = dp(40) })
            r.addView(TextView(this).apply {
                text = LocalPlayer.name
                textSize = 16f
                setTextColor(INK)
                gravity = Gravity.CENTER
                setPadding(dp(20), 0, dp(20), 0)
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
                .apply { topMargin = dp(110) })
        }

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(dp(8), dp(8), dp(8), dp(8))
        bar.background = box(0xF2FBEFFF.toInt(), BORDER, 3)
        controls = bar

        val pb = button("\u275A\u275A") {
            if (LocalPlayer.playing) LocalPlayer.pause() else LocalPlayer.play()
            update()
        }
        playBtn = pb
        bar.addView(pb)

        val sb = SeekBar(this)
        sb.progressTintList = ColorStateList.valueOf(0xFFFF7ED8.toInt())
        sb.thumbTintList = ColorStateList.valueOf(0xFFFF7ED8.toInt())
        sb.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, v: Int, fromUser: Boolean) {
                if (fromUser) timeV?.text = fmt(v) + " / " + fmt(LocalPlayer.duration())
            }
            override fun onStartTrackingTouch(s: SeekBar?) { tracking = true }
            override fun onStopTrackingTouch(s: SeekBar?) {
                tracking = false
                LocalPlayer.seekTo(s?.progress ?: 0)
            }
        })
        seek = sb
        bar.addView(sb)

        val tv = TextView(this)
        tv.textSize = 12f
        tv.setTextColor(INK)
        tv.setPadding(dp(6), 0, dp(8), 0)
        timeV = tv
        bar.addView(tv)

        if (video) bar.addView(button("\u25A2") { enterPip() })
        bar.addView(button("\u25A0") { LocalPlayer.stop(); finish() })

        r.addView(bar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        setContentView(r)
        update()
    }

    private fun fit() {
        val s = surface ?: return
        val r = root ?: return
        val vw = LocalPlayer.videoW
        val vh = LocalPlayer.videoH
        if (vw <= 0 || vh <= 0 || r.width <= 0 || r.height <= 0) return
        val k = minOf(r.width.toFloat() / vw, r.height.toFloat() / vh)
        val w = (vw * k).toInt()
        val h = (vh * k).toInt()
        val lp = s.layoutParams as FrameLayout.LayoutParams
        if (lp.width != w || lp.height != h) {
            lp.width = w
            lp.height = h
            lp.gravity = Gravity.CENTER
            s.layoutParams = lp
        }
    }

    private fun update() {
        if (!LocalPlayer.active()) {
            if (!isFinishing) finish()
            return
        }
        val d = LocalPlayer.duration()
        val pos = LocalPlayer.position()
        if (!tracking) {
            seek?.max = d.coerceAtLeast(1)
            seek?.progress = pos
            timeV?.text = fmt(pos) + " / " + fmt(d)
        }
        playBtn?.text = if (LocalPlayer.playing) "\u275A\u275A" else "\u25B6"
    }

    private fun enterPip() {
        try {
            val w = LocalPlayer.videoW.coerceAtLeast(16)
            val h = LocalPlayer.videoH.coerceAtLeast(16)
            val ratio = (w.toFloat() / h).coerceIn(0.42f, 2.39f)
            enterPictureInPictureMode(
                PictureInPictureParams.Builder().setAspectRatio(Rational((ratio * 1000).toInt(), 1000)).build()
            )
        } catch (e: Exception) { }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (LocalPlayer.active() && LocalPlayer.isVideo && LocalPlayer.playing) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        controls?.visibility = if (inPip) View.GONE else View.VISIBLE
        if (inPip) supportActionBar?.hide() else supportActionBar?.show()
    }

    override fun onResume() {
        super.onResume()
        ui.removeCallbacks(tick)
        ui.post(tick)
    }

    override fun onPause() {
        ui.removeCallbacks(tick)
        super.onPause()
    }

    override fun onDestroy() {
        LocalPlayer.onVideoSize = null
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
