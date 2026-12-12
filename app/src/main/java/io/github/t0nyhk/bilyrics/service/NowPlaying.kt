package io.github.t0nyhk.bilyrics.service

import io.github.t0nyhk.bilyrics.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Shared storage of "what is playing now". It is updated by MediaListenerService. */
object NowPlaying {
    private val _track = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _track

    /**
     * Fallback songs from other sessions that look more like music than [track]. They are used only if no lyrics were
     * found for [track] (for example, because it was a voice message).
     */
    private val _alternatives = MutableStateFlow<List<Track>>(emptyList())
    val alternatives: StateFlow<List<Track>> = _alternatives

    fun set(track: Track?, alternatives: List<Track> = emptyList()) {
        // Fallbacks first, then the main one: whoever sees the new song immediately sees its fallbacks too.
        _alternatives.value = alternatives
        _track.value = track
    }
}
