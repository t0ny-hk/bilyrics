package io.github.t0nyhk.bilyrics.service

import android.os.SystemClock

/**
 * Where the playback of the track [trackKey] was at the moment [updatedAt] (SystemClock.elapsedRealtime) and how fast
 * it goes. Media sessions report the position only when something changes (play, pause, seek), so the current position
 * is calculated from that.
 */
data class PlaybackClock(
    val trackKey: String,
    val positionMs: Long,
    val updatedAt: Long,
    val speed: Float,
    val playing: Boolean,
) {
    fun nowMs(now: Long = SystemClock.elapsedRealtime()): Long =
        if (playing) positionMs + ((now - updatedAt) * speed).toLong() else positionMs
}
