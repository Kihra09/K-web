package com.kihra.browser

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/** Entry point for the in-browser download manager (resumable, survives signal loss). */
object DownloadHub {
    const val UA = "Mozilla/5.0 (Android 14; Mobile; rv:130.0) Gecko/130.0 Firefox/130.0"

    /** Streams handed over from the browser engine (they carry the page's cookies). */
    val streams = ConcurrentHashMap<Long, InputStream>()
    val speed = ConcurrentHashMap<Long, Long>()

    fun enqueue(
        ctx: Context, url: String, name: String, mime: String,
        total: Long, referer: String, stream: InputStream?
    ): Long {
        val id = Db(ctx).addDownload(url, name, mime, total, referer, UA)
        if (stream != null) streams[id] = stream
        send(ctx, DownloadService.ACT_START, id)
        return id
    }

    fun send(ctx: Context, action: String, id: Long = -1L) {
        val i = Intent(ctx, DownloadService::class.java).setAction(action).putExtra("id", id)
        ContextCompat.startForegroundService(ctx, i)
    }
}
