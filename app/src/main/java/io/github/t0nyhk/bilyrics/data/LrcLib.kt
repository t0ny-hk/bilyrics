package io.github.t0nyhk.bilyrics.data

import io.github.t0nyhk.bilyrics.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * A song from lrclib: its database id, the names stored there and the lines of the original lyrics. [timesMs] has the
 * start time of every line (parallel to [lines]) if lrclib has the synced lyrics, otherwise it is null.
 */
data class LrcTrack(
    val id: Long,
    val artist: String,
    val title: String,
    val lines: List<String>,
    val timesMs: List<Long>? = null,
    val album: String = "",
    val durationSec: Int = 0,
) {
    /** The song's page on the lrclib site (the main page if there is no id). */
    val url: String get() = if (id > 0) "https://lrclib.net/tracks/$id" else "https://lrclib.net"
}

/**
 * Client of the open lyrics database https://lrclib.net (the API needs no key). It provides only the original
 * lyrics; the translation is made by MachineTranslator or LlmTranslator.
 *
 * The client follows the "Implementation Requirements" of https://lrclib.net/docs: it identifies itself with a
 * User-Agent ([Http.APP_UA]), honors Retry-After ([Http.get]) and sends requests strictly one at a time with a
 * pause between them ([throttle]).
 */
object LrcLib {
    private const val API = "https://lrclib.net/api"

    /** lrclib rejects a duration outside of this range (in seconds). */
    private const val MIN_DURATION_SEC = 1
    private const val MAX_DURATION_SEC = 3600

    /**
     * The docs recommend a pause of 200-500 ms between requests and allow about 90 requests per minute to an
     * identified client. The app stays below both.
     */
    private const val MIN_GAP_MS = 300L
    private const val MAX_REQUESTS_PER_MINUTE = 60
    private val throttle = RequestThrottle(MIN_GAP_MS, MAX_REQUESTS_PER_MINUTE)

    /**
     * The public ID of the app, if it is registered at https://lrclib.net/developers (it is not a secret, so it is safe
     * to keep it in the code). Registration is optional and anonymous access remains available, so leave this empty
     * if the app is not registered. lrclib rejects an invalid ID with 401.
     */
    private const val APP_ID = "QnlSs9ovpAnmAabkV0LSXY9NYz0JlkPuxtyf50NNLDA"
    private val headers: Map<String, String> =
        if (APP_ID.isBlank()) emptyMap() else mapOf("Lrclib-App-Id" to APP_ID)

    /**
     * The song with its original lyrics (an empty line is a break between verses), or null if it was not found.
     *
     * Lookups go from the most precise to the fuzziest and stop at the first hit, so a song that exists costs a
     * single request. The requests are sent one after another, never in parallel.
     */
    suspend fun find(track: Track): LrcTrack? {
        val title = SlugBuilder.cleanTitle(track.title)
        val artists = listOf(track.artist.trim(), SlugBuilder.primaryArtist(track.artist))
            .filter { it.isNotEmpty() }
            .distinct()
        val duration = track.durationSec.takeIf { it in MIN_DURATION_SEC..MAX_DURATION_SEC }

        // /get requires an artist. With the album and duration it is the most precise (lrclib allows +-2 s).
        for (artist in artists) {
            val base = "$API/get?artist_name=${enc(artist)}&track_name=${enc(title)}"
            if (duration != null) {
                val album = if (track.album.isNotBlank()) "&album_name=${enc(track.album)}" else ""
                fetchLyrics("$base$album&duration=$duration", track)?.let { return it }
            }
            fetchLyrics(base, track)?.let { return it }
        }

        val artistParam = artists.lastOrNull()?.let { "&artist_name=${enc(it)}" }.orEmpty()
        return search("$API/search?track_name=${enc(title)}$artistParam", track)
    }

    /**
     * The manual search: songs whose title, artist or album contains [query] (lrclib returns at most 20). Records
     * without lyrics are left out, because there is nothing to show or translate. A network failure is an IOException.
     */
    suspend fun searchSongs(query: String): List<LrcTrack> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val arr = JSONArray(request("$API/search?q=${enc(q)}") ?: "[]")
        return (0 until arr.length()).mapNotNull { parseSong(arr.getJSONObject(it)) }
    }

    /** One request to /get: the song, or null (not found / no lyrics). A network failure is an IOException. */
    private suspend fun fetchLyrics(url: String, track: Track): LrcTrack? {
        val body = request(url) ?: return null
        return pick(JSONObject(body), track)
    }

    /** Fuzzy search. Only a result whose title and artist really look like ours is accepted. */
    private suspend fun search(url: String, track: Track): LrcTrack? {
        val arr = JSONArray(request(url) ?: "[]")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (!looksLikeSame(o, track)) continue
            pick(o, track)?.let { return it }
        }
        return null
    }

    /** Every request to lrclib goes through here, so they are always spaced out. */
    private suspend fun request(url: String): String? =
        throttle.execute { withContext(Dispatchers.IO) { Http.get(url, headers = headers) } }

    /** The title and artist of the search result look like what is playing (otherwise it is someone else's song). */
    private fun looksLikeSame(o: JSONObject, track: Track): Boolean {
        val wantTitle = SlugBuilder.slug(SlugBuilder.cleanTitle(track.title))
        val gotTitle = SlugBuilder.slug(SlugBuilder.cleanTitle(o.optString("trackName", "")))
        if (wantTitle.isEmpty() || gotTitle.isEmpty() || !similar(wantTitle, gotTitle)) return false

        val wantArtist = SlugBuilder.slug(SlugBuilder.primaryArtist(track.artist))
        val gotArtist = SlugBuilder.slug(o.optString("artistName", ""))
        if (wantArtist.isEmpty() || gotArtist.isEmpty()) return true
        // The artist is in Cyrillic in the player and in Latin letters in lrclib (or vice versa): comparing letters
        // makes no sense, a matching title is enough.
        val differentScripts = isLatin(wantArtist) != isLatin(gotArtist)
        return differentScripts || similar(wantArtist, gotArtist)
    }

    private fun similar(a: String, b: String): Boolean =
        a == b || (minOf(a.length, b.length) >= 3 && (a.contains(b) || b.contains(a)))

    private fun isLatin(s: String) = s.any { it in 'a'..'z' }

    private fun pick(o: JSONObject, track: Track): LrcTrack? = parseSong(o, track.artist, track.title)

    /** A song from a record of lrclib, or null if the record has no lyrics (or is an instrumental). */
    private fun parseSong(o: JSONObject, fallbackArtist: String = "", fallbackTitle: String = ""): LrcTrack? {
        if (o.optBoolean("instrumental", false)) return null
        val song = LrcParser.toSong(o.stringOrNull("syncedLyrics"), o.stringOrNull("plainLyrics")) ?: return null
        return LrcTrack(
            id = o.optLong("id", -1),
            artist = o.optString("artistName", "").ifBlank { fallbackArtist },
            title = o.optString("trackName", "").ifBlank { fallbackTitle },
            lines = song.lines,
            timesMs = song.timesMs,
            album = o.stringOrNull("albumName").orEmpty(),
            durationSec = o.optDouble("duration", 0.0).toInt(),
        )
    }

    /** A string field, or null if it is missing or null (optString would return the text "null" for a JSON null). */
    private fun JSONObject.stringOrNull(name: String): String? = if (isNull(name)) null else getString(name)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
