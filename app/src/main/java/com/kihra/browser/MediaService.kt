package com.kihra.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import androidx.core.app.ServiceCompat

/** Keeps the process alive while media plays and shows play / pause / stop in the notification shade. */
class MediaService : Service() {
    companion object {
        const val ACT_UPDATE = "kweb.media.update"
        const val ACT_PLAY = "kweb.media.play"
        const val ACT_PAUSE = "kweb.media.pause"
        const val ACT_STOP = "kweb.media.stop"
        const val ACT_NEXT = "kweb.media.next"
        const val CH = "kweb_media"
        const val ID = 4343
        @Volatile var up = false
    }

    private var session: MediaSession? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        up = true
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CH, "Media playback", NotificationManager.IMPORTANCE_LOW))
        val s = MediaSession(this, "K-web")
        s.setCallback(object : MediaSession.Callback() {
            override fun onPlay() { MediaHub.remote?.play() }
            override fun onPause() { MediaHub.remote?.pause() }
            override fun onStop() { MediaHub.remote?.stop() }
            override fun onSkipToNext() { MediaHub.remote?.next() }
        })
        s.isActive = true
        session = s
    }

    override fun onDestroy() {
        up = false
        try { session?.release() } catch (e: Exception) { }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACT_PLAY -> MediaHub.remote?.play()
            ACT_PAUSE -> MediaHub.remote?.pause()
            ACT_NEXT -> MediaHub.remote?.next()
            ACT_STOP -> {
                val r = MediaHub.remote
                MediaHub.remote = null
                MediaHub.playing = false
                try { r?.stop() } catch (e: Exception) { }
            }
        }
        ServiceCompat.startForeground(this, ID, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        if (MediaHub.remote == null) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun pi(action: String, k: Int): PendingIntent = PendingIntent.getService(
        this, k, Intent(this, MediaService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun act(icon: Int, label: String, action: String, k: Int): Notification.Action =
        Notification.Action.Builder(Icon.createWithResource(this, icon), label, pi(action, k)).build()

    private fun build(): Notification {
        val has = MediaHub.remote != null
        val playing = MediaHub.playing
        val title = MediaHub.title.ifEmpty { "K-web media" }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = Notification.Builder(this, CH)
            .setSmallIcon(if (playing) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause)
            .setContentTitle(title)
            .setContentText(if (!has) "Stopped" else if (playing) "Playing" else "Paused")
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        if (has) {
            if (playing) b.addAction(act(android.R.drawable.ic_media_pause, "Pause", ACT_PAUSE, 1))
            else b.addAction(act(android.R.drawable.ic_media_play, "Play", ACT_PLAY, 2))
            val more = MediaHub.remote === LocalPlayer && LocalPlayer.hasNext()
            if (more) b.addAction(act(android.R.drawable.ic_media_next, "Next", ACT_NEXT, 4))
            b.addAction(act(android.R.drawable.ic_menu_close_clear_cancel, "Stop", ACT_STOP, 3))
            val style = Notification.MediaStyle().setShowActionsInCompactView(*(if (more) intArrayOf(0, 1, 2) else intArrayOf(0, 1)))
            session?.sessionToken?.let { style.setMediaSession(it) }
            b.setStyle(style)
        }
        try {
            session?.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or PlaybackState.ACTION_SKIP_TO_NEXT)
                    .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                    .build()
            )
            session?.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title).build())
        } catch (e: Exception) { }
        return b.build()
    }
}
