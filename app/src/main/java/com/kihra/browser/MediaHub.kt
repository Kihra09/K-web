package com.kihra.browser

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
    @Volatile var sleepAt = 0L
    private val timer = Handler(Looper.getMainLooper())

    /** Pauses whatever is playing after [minutes] (0 = off). */
    fun sleepIn(ctx: Context, minutes: Int) {
        timer.removeCallbacksAndMessages(null)
        if (minutes <= 0) { sleepAt = 0L; return }
        sleepAt = SystemClock.uptimeMillis() + minutes * 60_000L
        timer.postDelayed({ sleepAt = 0L; try { remote?.pause() } catch (e: Exception) { } }, minutes * 60_000L)
    }

    fun sleepLeftMin(): Int {
        val left = sleepAt - SystemClock.uptimeMillis()
        return if (sleepAt > 0L && left > 0) ((left + 59_999L) / 60_000L).toInt() else 0
    }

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
