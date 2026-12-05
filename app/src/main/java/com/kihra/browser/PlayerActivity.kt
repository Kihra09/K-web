package com.kihra.browser

import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.MediaController
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity

/** Player.exe: plays downloaded music and video without leaving K-web. */
class PlayerActivity : AppCompatActivity() {
    private lateinit var video: VideoView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val uri = intent.data
        if (uri == null) { finish(); return }
        val name = intent.getStringExtra("name") ?: "Playing"
        val isAudio = (intent.getStringExtra("type") ?: "").startsWith("audio/")
        title = "Player.exe \u2661"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val dp = resources.displayMetrics.density
        val root = FrameLayout(this).apply { background = Cfg.patternBg(this@PlayerActivity) }
        video = VideoView(this)

        if (isAudio) {
            val d = androidx.core.content.ContextCompat.getDrawable(this, R.drawable.mascot_happy)
            (d as? BitmapDrawable)?.isFilterBitmap = false
            root.addView(ImageView(this).apply { setImageDrawable(d) },
                FrameLayout.LayoutParams((160 * dp).toInt(), (160 * dp).toInt(), Gravity.CENTER))
            root.addView(TextView(this).apply {
                text = name; textSize = 16f; setTextColor(0xFF4B2BC4.toInt()); gravity = Gravity.CENTER
                setPadding((20 * dp).toInt(), 0, (20 * dp).toInt(), 0)
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
                .apply { topMargin = (110 * dp).toInt() })
            video.alpha = 0f
        } else {
            root.setBackgroundColor(0xFF000000.toInt())
        }
        root.addView(video, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))

        val mc = MediaController(this)
        mc.setAnchorView(video)
        video.setMediaController(mc)
        video.setVideoURI(uri)
        video.setOnPreparedListener { video.start() }
        video.setOnErrorListener { _, _, _ ->
            Toast.makeText(this, "Can't play this file here", Toast.LENGTH_SHORT).show()
            true
        }
        setContentView(root)
    }

    override fun onPause() {
        if (::video.isInitialized) video.pause()
        super.onPause()
    }

    override fun onDestroy() {
        if (::video.isInitialized) video.stopPlayback()
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
