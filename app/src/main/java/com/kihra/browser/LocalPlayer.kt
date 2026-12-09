package com.kihra.browser

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.PowerManager
import android.view.SurfaceHolder
import org.json.JSONArray
import org.json.JSONObject

/** Player.exe's engine with a play queue. Lives outside any screen, so playback continues until stopped. */
object LocalPlayer : MediaHub.Remote {
    class Item(val uri: Uri, val name: String, val type: String)

    private val queue = mutableListOf<Item>()
    var index = -1
        private set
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
    private val SPEEDS = floatArrayOf(0.75f, 1f, 1.25f, 1.5f, 2f)
    private var speedIdx = 1
    fun speedLabel(): String = (if (SPEEDS[speedIdx] % 1f == 0f) SPEEDS[speedIdx].toInt().toString() else SPEEDS[speedIdx].toString()) + "x"

    fun cycleSpeed() {
        speedIdx = (speedIdx + 1) % SPEEDS.size
        applySpeed()
    }

    /** Only touched while playing: on some phones changing the speed of a paused player would start it. */
    private fun applySpeed() {
        val m = mp ?: return
        if (!ready || !playing) return
        try { m.playbackParams = m.playbackParams.setSpeed(SPEEDS[speedIdx]) } catch (e: Exception) { }
    }

    fun saveQueue(ctx: Context) {
        val a = JSONArray()
        for (i in queue) a.put(JSONObject().put("u", i.uri.toString()).put("n", i.name).put("t", i.type))
        Cfg.prefs(ctx).edit().putString("player_queue", a.toString()).apply()
    }

    fun savedQueue(ctx: Context): List<Item> {
        val txt = Cfg.prefs(ctx).getString("player_queue", null) ?: return emptyList()
        return try {
            val a = JSONArray(txt)
            (0 until a.length()).map { val o = a.getJSONObject(it); Item(Uri.parse(o.getString("u")), o.getString("n"), o.optString("t", "audio/*")) }
        } catch (e: Exception) { emptyList() }
    }

    var videoW = 0
    var videoH = 0
    var onChange: (() -> Unit)? = null
    var onVideoSize: (() -> Unit)? = null

    fun active(): Boolean = mp != null
    fun sig(): String = if (mp != null) "|P" + name.take(12) + playing + index else ""
    fun hasNext(): Boolean = index + 1 < queue.size
    fun hasPrev(): Boolean = index > 0
    fun queueNames(): List<String> = queue.map { it.name }

    /** Plays one file now and makes it the whole queue. */
    fun open(ctx: Context, u: Uri, n: String, type: String) {
        if (mp != null && uri == u) return
        queue.clear()
        queue.add(Item(u, n, type))
        index = 0
        start(ctx.applicationContext, queue[0])
    }

    /** Adds files to the end of the queue; starts playing if nothing is playing. */
    fun enqueue(ctx: Context, items: List<Item>) {
        if (items.isEmpty()) return
        val first = queue.size
        queue.addAll(items)
        if (mp == null) {
            index = first
            start(ctx.applicationContext, queue[first])
        } else changed()
    }

    fun playAt(i: Int) {
        val a = app ?: return
        if (i in queue.indices) {
            index = i
            start(a, queue[i])
        }
    }

    override fun next() { if (hasNext()) playAt(index + 1) }
    fun prev() { if (position() > 3000 || !hasPrev()) seekTo(0) else playAt(index - 1) }

    private fun dropPlayer() {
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
    }

    private fun start(a: Context, item: Item) {
        dropPlayer()
        app = a
        uri = item.uri
        name = item.name
        isVideo = item.type.startsWith("video/")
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
            m.setDataSource(a, item.uri)
            m.setOnPreparedListener { pl ->
                if (mp !== pl) return@setOnPreparedListener
                ready = true
                pl.start()
                playing = true
                applySpeed()
                changed()
            }
            m.setOnVideoSizeChangedListener { _, w, h ->
                videoW = w
                videoH = h
                onVideoSize?.invoke()
            }
            m.setOnCompletionListener {
                if (mp !== m) return@setOnCompletionListener
                if (hasNext()) next() else { playing = false; changed() }
            }
            m.setOnErrorListener { _, _, _ ->
                if (mp === m) failed(a)
                true
            }
            m.prepareAsync()
        } catch (e: Exception) {
            failed(a)
            return
        }
        changed()
    }

    private fun failed(a: Context) {
        Pop.show(a, "Can't play this file here")
        if (hasNext()) next() else stop()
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
        applySpeed()
        changed()
    }

    override fun pause() {
        val m = mp ?: return
        try { m.pause(); playing = false } catch (e: Exception) { }
        changed()
    }

    override fun stop() {
        val a = app
        dropPlayer()
        queue.clear()
        index = -1
        if (a != null) MediaHub.release(a, this)
        onChange?.invoke()
    }

    fun position(): Int = try { if (ready) (mp?.currentPosition ?: 0) else 0 } catch (e: Exception) { 0 }
    fun duration(): Int = try { if (ready) (mp?.duration ?: 0) else 0 } catch (e: Exception) { 0 }
    fun seekTo(ms: Int) { try { mp?.seekTo(ms) } catch (e: Exception) { } }
    fun attach(h: SurfaceHolder) { try { mp?.setDisplay(h) } catch (e: Exception) { } }
    fun detach() { try { mp?.setDisplay(null) } catch (e: Exception) { } }
}
