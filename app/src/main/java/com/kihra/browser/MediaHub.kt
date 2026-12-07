package com.kihra.browser

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/** The one media source (a web tab or Player.exe) that owns the notification controls. */
object MediaHub {
    interface Remote {
        fun play()
        fun pause()
        fun stop()
        fun next() { }
    }

    @Volatile var remote: Remote? = null
    @Volatile var title = ""
    @Volatile var playing = false

    fun publish(ctx: Context, r: Remote, t: String, isPlaying: Boolean) {
        val prev = remote
        if (prev != null && prev !== r && playing && isPlaying) {
            try { prev.pause() } catch (e: Exception) { }
        }
        remote = r
        title = t
        playing = isPlaying
        send(ctx, MediaService.ACT_UPDATE)
    }

    fun release(ctx: Context, r: Remote) {
        if (remote !== r) return
        remote = null
        playing = false
        if (MediaService.up) send(ctx, MediaService.ACT_UPDATE)
    }

    fun shutdown(ctx: Context) {
        val r = remote
        remote = null
        playing = false
        try { r?.stop() } catch (e: Exception) { }
        if (MediaService.up) send(ctx, MediaService.ACT_UPDATE)
    }

    private fun send(ctx: Context, action: String) {
        val i = Intent(ctx.applicationContext, MediaService::class.java).setAction(action)
        try {
            if (MediaService.up) ctx.applicationContext.startService(i)
            else ContextCompat.startForegroundService(ctx.applicationContext, i)
        } catch (e: Exception) { }
    }
}
