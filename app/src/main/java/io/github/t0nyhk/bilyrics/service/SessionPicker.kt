package io.github.t0nyhk.bilyrics.service

import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import io.github.t0nyhk.bilyrics.data.SlugBuilder
import io.github.t0nyhk.bilyrics.model.Track

/**
 * What is known about one media session and how much it looks like a music track. The app (Telegram, VK and so on) does
 * not matter: music from Telegram passes like music from any player, while a voice message is filtered out by its
 * content (no artist, too short and so on).
 */
internal class SessionInfo(
    val controller: MediaController,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val state: Int,
    val actions: Long,
    val positionMs: Long,
    val positionUpdatedAt: Long,
    val speed: Float,
    val score: Int,
) {
    val playing: Boolean get() = state == PlaybackState.STATE_PLAYING
    val hasTitle: Boolean get() = title.isNotEmpty()
    val musicLike: Boolean get() = score >= SessionPicker.MUSIC_LIKE_MIN

    /** Where the playback is now, or null if the player does not report the position. */
    fun clock(): PlaybackClock? {
        if (positionMs < 0) return null
        return PlaybackClock(
            trackKey = SlugBuilder.cacheKey(toTrack()),
            positionMs = positionMs,
            updatedAt = positionUpdatedAt,
            speed = if (speed > 0f) speed else 1f,
            playing = playing,
        )
    }

    fun toTrack() = Track(
        artist = artist,
        title = title,
        sourcePackage = controller.packageName,
        playing = playing,
        album = album,
        durationSec = durationSec,
    )
}

internal object SessionPicker {

    /**
     * The "looks like music" threshold. Artist + title give 2 points, so even radio without a duration passes; a short
     * recording (-2), "speech" (-3) or a missing artist (-2) are filtered out.
     */
    const val MUSIC_LIKE_MIN = 2

    /**
     * The threshold for "remember as the last music". It is higher than MUSIC_LIKE_MIN so borderline content (for
     * example, a long voice message) does not push out a real player and does not stick after it ends.
     */
    const val REMEMBER_MIN = 4

    private const val SHORT_SEC = 30
    private const val NORMAL_MIN_SEC = 45
    private const val NORMAL_MAX_SEC = 25 * 60

    fun inspect(c: MediaController): SessionInfo {
        val md = c.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = (md?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)).orEmpty().trim()
        val album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()
        val durationSec = ((md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L) / 1000)
            .toInt().coerceAtLeast(0)
        val state = c.playbackState?.state ?: PlaybackState.STATE_NONE
        val actions = c.playbackState?.actions ?: 0L
        val positionMs = c.playbackState?.position ?: -1L
        val positionUpdatedAt = c.playbackState?.lastPositionUpdateTime ?: 0L
        val speed = c.playbackState?.playbackSpeed ?: 1f
        val contentType = c.playbackInfo?.audioAttributes?.contentType

        var score = 0

        if (title.isNotEmpty() && artist.isNotEmpty()) score += 2
        else if (title.isNotEmpty()) score -= 2
        if (album.isNotEmpty()) score += 1
        when {
            durationSec in NORMAL_MIN_SEC..NORMAL_MAX_SEC -> score += 1
            durationSec in 1 until SHORT_SEC -> score -= 2
        }
        val skipActions = PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        if ((actions and skipActions) != 0L) score += 1
        when (contentType) {
            AudioAttributes.CONTENT_TYPE_MUSIC -> score += 1
            AudioAttributes.CONTENT_TYPE_SPEECH -> score -= 3
        }

        return SessionInfo(
            controller = c,
            title = title,
            artist = artist,
            album = album,
            durationSec = durationSec,
            state = state,
            actions = actions,
            positionMs = positionMs,
            positionUpdatedAt = positionUpdatedAt,
            speed = speed,
            score = score,
        )
    }

    /**
     * Sessions that have a title, best first:
     * 0) playing and looks like music (higher score first);
     * 1) the one that played music last (we stay on it while paused);
     * 2) the other ones that look like music;
     * 3) playing but not like music (used only if there is nothing better);
     * 4) everything else.
     */
    fun order(infos: List<SessionInfo>, lastMusic: MediaSession.Token?): List<SessionInfo> {
        fun tier(i: SessionInfo) = when {
            i.playing && i.musicLike -> 0
            i.musicLike && i.controller.sessionToken == lastMusic -> 1
            i.musicLike -> 2
            i.playing -> 3
            else -> 4
        }
        // sortedWith is stable: the system's order is kept inside a group.
        return infos.filter { it.hasTitle }
            .sortedWith(compareBy<SessionInfo> { tier(it) }.thenByDescending { if (tier(it) == 0) it.score else 0 })
    }

    /**
     * Fallback songs: only sessions that look like music and "more musical" than the main one. This way a rare song
     * that is not in lrclib is not replaced by the lyrics of someone else's old paused track.
     */
    fun alternatives(ordered: List<SessionInfo>): List<SessionInfo> {
        val head = ordered.firstOrNull() ?: return emptyList()
        val headKey = SlugBuilder.cacheKey(head.toTrack())
        return ordered.drop(1)
            .filter { it.musicLike && it.score > head.score }
            .distinctBy { SlugBuilder.cacheKey(it.toTrack()) }
            .filter { SlugBuilder.cacheKey(it.toTrack()) != headKey }
    }
}
