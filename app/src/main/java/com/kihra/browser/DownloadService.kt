package com.kihra.browser

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

private class Fatal(msg: String) : Exception(msg)
private class Opened(val input: InputStream, val start: Long, val total: Long)

/**
 * Foreground download manager. Data goes to a private ".part" file first and only appears in
 * Downloads once it is complete, so a lost signal can never leave a corrupt file behind.
 * After a drop it resumes with an HTTP Range request from exactly where it stopped.
 */
class DownloadService : Service() {
    companion object {
        const val ACT_START = "kweb.dl.start"
        const val ACT_PAUSE = "kweb.dl.pause"
        const val ACT_RESUME = "kweb.dl.resume"
        const val ACT_CANCEL = "kweb.dl.cancel"
        const val ACT_RESUME_ALL = "kweb.dl.resume_all"
        const val CH = "kweb_downloads"
        const val FG_ID = 4242
    }

    private val lock = Object()
    private val running = ConcurrentHashMap<Long, Worker>()
    private val pool = Executors.newFixedThreadPool(3)
    private lateinit var db: Db
    private lateinit var nm: NotificationManager
    private var netCb: ConnectivityManager.NetworkCallback? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        db = Db(this)
        nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Downloads", NotificationManager.IMPORTANCE_LOW))
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { wake() }
        }
        netCb = cb
        try { getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(cb) } catch (e: Exception) { }
    }

    override fun onDestroy() {
        try { netCb?.let { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) } } catch (e: Exception) { }
        pool.shutdown()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        showForeground()
        val id = intent?.getLongExtra("id", -1L) ?: -1L
        when (intent?.action) {
            ACT_START, ACT_RESUME -> if (id >= 0) startWorker(id)
            ACT_PAUSE -> pause(id)
            ACT_CANCEL -> cancel(id)
            ACT_RESUME_ALL -> db.listDownloads()
                .filter { it.status == "DOWNLOADING" || it.status == "WAITING" || it.status == "QUEUED" }
                .forEach { startWorker(it.id) }
        }
        checkIdle()
        return START_NOT_STICKY
    }

    private fun wake() { synchronized(lock) { lock.notifyAll() } }

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, DownloadsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun actionIntent(action: String, id: Long, k: Int): PendingIntent = PendingIntent.getService(
        this, id.toInt() * 4 + k, Intent(this, DownloadService::class.java).setAction(action).putExtra("id", id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun showForeground() {
        val n = NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("K-web downloads")
            .setContentText(if (running.isEmpty()) "Getting ready..." else "${running.size} active")
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(openIntent())
            .build()
        ServiceCompat.startForeground(this, FG_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    private fun checkIdle() {
        if (running.isEmpty()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startWorker(id: Long) {
        val row = db.getDownload(id) ?: return
        if (row.status == "DONE") return
        running[id]?.let { if (!it.paused && !it.canceled) return }
        val w = Worker(id)
        running[id] = w
        pool.execute(w)
    }

    private fun pause(id: Long) {
        val w = running[id]
        if (w != null) { w.paused = true; w.stop(); wake() }
        else { db.setStatus(id, "PAUSED"); notifyState(id) }
    }

    private fun cancel(id: Long) {
        val w = running[id]
        if (w != null) { w.canceled = true; w.stop(); wake() }
        else { File(partDir(), "$id.part").delete(); db.removeDownload(id); nm.cancel(100 + id.toInt()) }
    }

    private fun partDir(): File = File(getExternalFilesDir(null) ?: filesDir, "dl").apply { mkdirs() }

    private fun fmt(b: Long): String =
        if (b < 1024) "$b B" else if (b < 1048576) "%.0f KB".format(b / 1024.0) else "%.1f MB".format(b / 1048576.0)

    // ---------- notifications ----------

    private fun notifyProgress(d: Dl, done: Long, total: Long, bps: Long) {
        val pct = if (total > 0) (done * 100 / total).toInt() else 0
        val text = (if (total > 0) "$pct%  " else "") + fmt(done) + (if (total > 0) " of " + fmt(total) else "") + "  " + fmt(bps) + "/s"
        val b = NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(d.name).setContentText(text)
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(openIntent())
            .setProgress(100, pct, total <= 0)
            .addAction(0, "Pause", actionIntent(ACT_PAUSE, d.id, 0))
        nm.notify(100 + d.id.toInt(), b.build())
    }

    private fun notifyState(id: Long) {
        val d = db.getDownload(id) ?: return
        val b = NotificationCompat.Builder(this, CH).setContentTitle(d.name).setOnlyAlertOnce(true).setContentIntent(openIntent())
        when (d.status) {
            "PAUSED" -> b.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentText("Paused - " + fmt(d.done) + " saved")
                .addAction(0, "Resume", actionIntent(ACT_RESUME, id, 1)).addAction(0, "Cancel", actionIntent(ACT_CANCEL, id, 2))
            "WAITING" -> b.setSmallIcon(android.R.drawable.stat_sys_download).setOngoing(true)
                .setContentText(d.error.ifEmpty { "Waiting for connection..." } + " (" + fmt(d.done) + " saved)")
                .addAction(0, "Pause", actionIntent(ACT_PAUSE, id, 0))
            "FAILED" -> b.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentText("Failed: " + d.error)
                .addAction(0, "Retry", actionIntent(ACT_RESUME, id, 1)).setAutoCancel(true)
            "DONE" -> b.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentText("Download complete \u2661").setAutoCancel(true)
            else -> return
        }
        nm.notify(100 + id.toInt(), b.build())
    }

    // ---------- worker ----------

    private inner class Worker(val id: Long) : Runnable {
        @Volatile var paused = false
        @Volatile var canceled = false
        @Volatile var conn: HttpURLConnection? = null
        @Volatile var stream: InputStream? = null

        fun stop() {
            try { conn?.disconnect() } catch (e: Exception) { }
            try { stream?.close() } catch (e: Exception) { }
        }

        override fun run() {
            try {
                work()
            } catch (e: Throwable) {
                db.setStatus(id, "FAILED", e.message ?: "failed")
                notifyState(id)
                DownloadHub.listener?.invoke("fail", db.getDownload(id)?.name ?: "")
            } finally {
                DownloadHub.speed.remove(id)
                running.remove(id, this)
                Handler(Looper.getMainLooper()).post { checkIdle() }
            }
        }

        private fun waitFor(ms: Long) {
            synchronized(lock) { try { lock.wait(ms) } catch (e: InterruptedException) { } }
        }

        private fun wifiBlocked(): Boolean =
            Cfg.prefs(this@DownloadService).getBoolean("dl_wifi", false) &&
                getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

        private fun work() {
            val part = File(partDir(), "$id.part")
            var geckoStream: InputStream? = DownloadHub.streams.remove(id)
            if (geckoStream != null) part.delete()
            var attempt = 0
            var lastDone = -1L

            while (true) {
                if (canceled) { part.delete(); db.removeDownload(id); nm.cancel(100 + id.toInt()); return }
                if (paused) { db.setStatus(id, "PAUSED"); notifyState(id); return }
                val d = db.getDownload(id) ?: return
                if (geckoStream == null && wifiBlocked()) {
                    db.setStatus(id, "WAITING", "Waiting for Wi-Fi")
                    notifyState(id)
                    waitFor(5000)
                    continue
                }
                db.setStatus(id, "DOWNLOADING")
                try {
                    val input: InputStream
                    val start: Long
                    var total = d.total
                    if (geckoStream != null) {
                        input = geckoStream; start = 0L
                    } else {
                        val offset = if (part.exists()) part.length() else 0L
                        if (d.total > 0 && offset >= d.total) { finish(part, d); return }
                        val o = openRanged(d, offset, part)
                        input = o.input; start = o.start
                        if (o.total > 0) total = o.total
                    }
                    geckoStream = null
                    stream = input
                    val done = try { copy(d, input, part, start, total) } finally { try { input.close() } catch (e: Exception) { } }
                    if (canceled) continue
                    if (paused) continue
                    if (total > 0 && done < total) throw IOException("connection lost at $done of $total")
                    db.updateProgress(id, done, if (total > 0) total else done)
                    finish(part, db.getDownload(id) ?: d)
                    return
                } catch (e: IOException) {
                    if (canceled || paused) continue
                    val now = if (part.exists()) part.length() else 0L
                    if (now > lastDone) { attempt = 0; lastDone = now }
                    attempt++
                    if (attempt > 40) throw Fatal("Gave up after many tries (" + (e.message ?: "network error") + ")")
                    db.setStatus(id, "WAITING", "No signal - will resume by itself")
                    notifyState(id)
                    waitFor(minOf(2000L * attempt, 20000L))
                }
            }
        }

        private fun openRanged(d: Dl, offset: Long, part: File): Opened {
            var url = d.url
            var hops = 0
            while (true) {
                val c = URL(url).openConnection() as HttpURLConnection
                conn = c
                c.connectTimeout = 15000
                c.readTimeout = 25000
                c.instanceFollowRedirects = false
                c.setRequestProperty("User-Agent", d.ua)
                c.setRequestProperty("Accept", "*/*")
                c.setRequestProperty("Accept-Encoding", "identity")
                if (d.referer.isNotEmpty()) c.setRequestProperty("Referer", d.referer)
                if (offset > 0) {
                    c.setRequestProperty("Range", "bytes=$offset-")
                    val v = if (d.etag.isNotEmpty()) d.etag else d.lastmod
                    if (v.isNotEmpty()) c.setRequestProperty("If-Range", v)
                }
                val code = c.responseCode
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    val loc = c.getHeaderField("Location") ?: throw IOException("redirect without location")
                    url = URL(URL(url), loc).toString()
                    c.disconnect()
                    if (++hops > 6) throw Fatal("Too many redirects")
                    continue
                }
                return when {
                    code == 206 -> {
                        val cr = c.getHeaderField("Content-Range") ?: ""
                        Opened(c.inputStream, offset, cr.substringAfter('/', "").toLongOrNull() ?: -1L)
                    }
                    code == 200 -> {
                        val total = c.contentLengthLong
                        db.setMeta(id, c.getHeaderField("ETag") ?: "", c.getHeaderField("Last-Modified") ?: "", total)
                        Opened(c.inputStream, 0L, total)
                    }
                    code == 416 -> { part.delete(); throw IOException("range not satisfiable, starting over") }
                    code == 408 || code == 429 -> throw IOException("HTTP $code")
                    code in 400..499 -> throw Fatal("Server said $code. If this link needs a login, open the page again in K-web and re-download.")
                    else -> throw IOException("HTTP $code")
                }
            }
        }

        private fun copy(d: Dl, input: InputStream, part: File, start: Long, total: Long): Long {
            RandomAccessFile(part, "rw").use { raf ->
                raf.setLength(start)
                raf.seek(start)
                var done = start
                val buf = ByteArray(64 * 1024)
                var lastT = SystemClock.elapsedRealtime()
                var lastBytes = done
                while (!paused && !canceled) {
                    val n = input.read(buf)
                    if (n < 0) break
                    raf.write(buf, 0, n)
                    done += n
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastT >= 500) {
                        val bps = (done - lastBytes) * 1000 / (now - lastT)
                        DownloadHub.speed[id] = bps
                        lastT = now
                        lastBytes = done
                        db.updateProgress(id, done, total)
                        notifyProgress(d, done, total, bps)
                    }
                }
                db.updateProgress(id, done, total)
                return done
            }
        }

        private fun finish(part: File, d: Dl) {
            var name = d.name
            val ext = name.substringAfterLast('.', "")
            if (ext.isEmpty() || ext.equals("bin", true)) {
                val real = FileNames.sniff(part)
                if (real != null) {
                    name = (if (ext.isEmpty()) name else name.substringBeforeLast('.')) + "." + real
                    db.setName(id, name)
                }
            }
            val uri = publish(part, name, d.mime)
            db.finishDownload(id, uri.toString(), part.length())
            part.delete()
            notifyState(id)
            DownloadHub.listener?.invoke("done", name)
        }

        private fun publish(part: File, name: String, mimeHint: String): Uri {
            val mime = FileNames.mimeFor(name, mimeHint)
            val cv = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                ?: throw Fatal("Could not create the file in Downloads")
            val out = contentResolver.openOutputStream(uri) ?: throw Fatal("Could not write to Downloads")
            out.use { o -> FileInputStream(part).use { it.copyTo(o) } }
            cv.clear()
            cv.put(MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, cv, null, null)
            return uri
        }
    }
}
