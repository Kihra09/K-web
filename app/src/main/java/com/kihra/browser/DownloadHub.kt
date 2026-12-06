package com.kihra.browser

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/** Entry point for the in-browser download manager (resumable, survives signal loss). */
object DownloadHub {
    const val UA = "Mozilla/5.0 (Android 14; Mobile; rv:130.0) Gecko/130.0 Firefox/130.0"

    /** Streams handed over from the browser engine (they carry the page's cookies). */
    val streams = ConcurrentHashMap<Long, InputStream>()
    val speed = ConcurrentHashMap<Long, Long>()

    /** MainActivity listens here to show themed "finished / failed" pop-ups. Events: "done", "fail". */
    @Volatile var listener: ((String, String) -> Unit)? = null

    fun enqueue(
        ctx: Context, url: String, name: String, mime: String,
        total: Long, referer: String, stream: InputStream?
    ): Long {
        val id = Db(ctx).addDownload(url, name, mime, total, referer, UA)
        if (stream != null) streams[id] = stream
        send(ctx, DownloadService.ACT_START, id)
        return id
    }

    /** Writes a finished stream (e.g. a PDF) straight into the Downloads folder. */
    fun saveStream(ctx: Context, name: String, mime: String, input: InputStream): Boolean {
        return try {
            val cv = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, FileNames.mimeFor(name, mime))
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return false
            val out = ctx.contentResolver.openOutputStream(uri) ?: return false
            out.use { o -> input.use { it.copyTo(o) } }
            cv.clear()
            cv.put(MediaStore.Downloads.IS_PENDING, 0)
            ctx.contentResolver.update(uri, cv, null, null)
            true
        } catch (e: Exception) { false }
    }

    fun send(ctx: Context, action: String, id: Long = -1L) {
        val i = Intent(ctx, DownloadService::class.java).setAction(action).putExtra("id", id)
        ContextCompat.startForegroundService(ctx, i)
    }
}
