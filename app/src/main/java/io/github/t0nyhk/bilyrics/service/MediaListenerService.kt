package io.github.t0nyhk.bilyrics.service

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService

/**
 * The service does nothing with notifications. Its mere presence plus the "Notification access" permission makes it
 * possible to read active media sessions (VK Music and others).
 */
class MediaListenerService : NotificationListenerService() {

    private var manager: MediaSessionManager? = null
    private var component: ComponentName? = null
    private var controllers: List<MediaController> = emptyList()

    /**
     * The session that played music last: while it is paused we stay on it instead of jumping to another player. Voice
     * messages and other "non-music" never get here.
     */
    private var lastMusic: MediaSession.Token? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> bind(list ?: emptyList()) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val m = getSystemService(MediaSessionManager::class.java)
        val c = ComponentName(this, MediaListenerService::class.java)
        manager = m
        component = c
        try {
            m.addOnActiveSessionsChangedListener(sessionsListener, c)
            bind(m.getActiveSessions(c))
        } catch (_: SecurityException) {
            // Permission is not granted: nothing to do.
        }
    }

    override fun onListenerDisconnected() {
        try {
            manager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
        controllers.forEach { it.unregisterCallback(controllerCallback) }
        controllers = emptyList()
        lastMusic = null
        NowPlaying.set(null)
        super.onListenerDisconnected()
    }

    private fun bind(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(controllerCallback) }
        controllers = list
        controllers.forEach { it.registerCallback(controllerCallback) }
        refresh()
    }

    private fun refresh() {
        // Every session is scored by its content (see SessionPicker): artist, title, album, duration and so on. Music
        // from any app (Telegram included) passes, while a voice message goes to the bottom of the list.
        val infos = controllers.map { SessionPicker.inspect(it) }
        infos.filter { it.playing && it.score >= SessionPicker.REMEMBER_MIN }
            .maxByOrNull { it.score }
            ?.let { lastMusic = it.controller.sessionToken }

        val ordered = SessionPicker.order(infos, lastMusic)
        val alternatives = SessionPicker.alternatives(ordered)

        val chosen = ordered.firstOrNull()
        if (chosen == null) {
            NowPlaying.set(null)
            return
        }
        NowPlaying.set(chosen.toTrack(), alternatives.map { it.toTrack() })
    }
}
