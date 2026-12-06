package com.kihra.browser

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.PowerManager
import android.view.SurfaceHolder

/** Player.exe's engine. Lives outside any screen, so music and video keep playing until stopped. */
object LocalPlayer : MediaHub.Remote {
    private var mp: MediaPlayer? = null
    private var app: Context? = null
    var uri: Uri? = null
        private set
    var name = ""
        private set
    var isVideo = false
        private set
    var ready = false
        private set
    var playing = false
        private set
    var videoW = 0
    var videoH = 0
    var onChange: (() -> Unit)? = null
    var onVideoSize: (() -> Unit)? = null

    fun active(): Boolean = mp != null
    fun sig(): String = if (mp != null) "|P" + name.take(12) + playing else ""

    fun open(ctx: Context, u: Uri, n: String, type: String) {
        if (mp != null) {
            if (uri == u) return
            stop()
        }
        val a = ctx.applicationContext
        app = a
        uri = u
        name = n
        isVideo = type.startsWith("video/")
        ready = false
        playing = false
        videoW = 0
        videoH = 0
        val m = MediaPlayer()
        mp = m
        try {
            m.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(if (isVideo) AudioAttributes.CONTENT_TYPE_MOVIE else AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            m.setWakeMode(a, PowerManager.PARTIAL_WAKE_LOCK)
            m.setDataSource(a, u)
            m.setOnPreparedListener { pl ->
                ready = true
                pl.start()
                playing = true
                changed()
            }
            m.setOnVideoSizeChangedListener { _, w, h ->
                videoW = w
                videoH = h
                onVideoSize?.invoke()
            }
            m.setOnCompletionListener {
                playing = false
                changed()
            }
            m.setOnErrorListener { _, _, _ ->
                val c = app
                stop()
                if (c != null) Pop.show(c, "Can't play this file here")
                true
            }
            m.prepareAsync()
        } catch (e: Exception) {
            val c = app
            stop()
            if (c != null) Pop.show(c, "Can't play this file here")
            return
        }
        changed()
    }

    private fun changed() {
        val a = app
        if (a != null && mp != null) MediaHub.publish(a, this, name, playing)
        onChange?.invoke()
    }

    override fun play() {
        val m = mp ?: return
        if (!ready) return
        try { m.start(); playing = true } catch (e: Exception) { }
        changed()
    }

    override fun pause() {
        val m = mp ?: return
        try { m.pause(); playing = false } catch (e: Exception) { }
        changed()
    }

    override fun stop() {
        val a = app
        val m = mp
        mp = null
        uri = null
        ready = false
        playing = false
        videoW = 0
        videoH = 0
        if (m != null) {
            try { m.stop() } catch (e: Exception) { }
            try { m.release() } catch (e: Exception) { }
        }
        if (a != null) MediaHub.release(a, this)
        onChange?.invoke()
    }

    fun position(): Int = try { if (ready) (mp?.currentPosition ?: 0) else 0 } catch (e: Exception) { 0 }
    fun duration(): Int = try { if (ready) (mp?.duration ?: 0) else 0 } catch (e: Exception) { 0 }
    fun seekTo(ms: Int) { try { mp?.seekTo(ms) } catch (e: Exception) { } }
    fun attach(h: SurfaceHolder) { try { mp?.setDisplay(h) } catch (e: Exception) { } }
    fun detach() { try { mp?.setDisplay(null) } catch (e: Exception) { } }
}
