package com.kihra.browser

import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.MediaSession

class Tab(val session: GeckoSession, val private: Boolean) {
    var url = ""
    var title = ""
    var progress = 0
    var loading = false
    var canBack = false
    var canFwd = false
    var desktop = false
    var scrollY = 0
    var lastScrollMs = 0L
    var media: MediaSession? = null
    var mediaPlaying = false
    var mediaTitle = ""
    val remote = object : MediaHub.Remote {
        override fun play() { media?.play() }
        override fun pause() { media?.pause() }
        override fun stop() { media?.stop() }
    }
    var pinned = false
    var thumb: android.graphics.Bitmap? = null
    var icon: android.graphics.Bitmap? = null
    var iconHost = ""
    fun label(): String = title.ifEmpty { url.ifEmpty { "New tab" } }
}
