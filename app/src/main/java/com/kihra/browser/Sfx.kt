package com.kihra.browser

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/** Tiny 8-bit sound effects (original, generated for K-web). Off unless the user turns them on. */
class Sfx(ctx: Context) {
    var enabled = false
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(3)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val blipId = pool.load(ctx, R.raw.blip, 1)
    private val popId = pool.load(ctx, R.raw.pop, 1)
    private val chimeId = pool.load(ctx, R.raw.chime, 1)
    private val startupId = pool.load(ctx, R.raw.startup, 1)
    private val errorId = pool.load(ctx, R.raw.error, 1)

    private fun play(id: Int) { if (enabled) pool.play(id, 0.5f, 0.5f, 1, 0, 1f) }
    fun blip() = play(blipId)
    fun pop() = play(popId)
    fun chime() = play(chimeId)
    fun startup() = play(startupId)
    fun error() = play(errorId)
    fun release() = pool.release()
}
