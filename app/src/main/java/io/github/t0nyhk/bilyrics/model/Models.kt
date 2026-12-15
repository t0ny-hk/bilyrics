package io.github.t0nyhk.bilyrics.model

/** What is playing in the player now. */
data class Track(
    val artist: String,
    val title: String,
    val sourcePackage: String?,
    val playing: Boolean,
    /** Album and duration in seconds (0 = unknown): they help to find the song in lrclib more precisely. */
    val album: String = "",
    val durationSec: Int = 0,
)

/**
 * One line of text: the original plus its translation. An empty pair is a break between verses. [startMs] is when the
 * line starts in the recording (for the synced lyrics), or -1 if the time is not known.
 */
data class LyricLine(val original: String, val translation: String, val startMs: Long = -1L) {
    val isBreak: Boolean get() = original.isBlank() && translation.isBlank()
    val isTimed: Boolean get() = startMs >= 0
}

/** A remark about the found text; its text comes from the resources (system language). */
enum class Note { TRANSLATED_ML_KIT, TRANSLATED_LLM, LLM_PARTLY_FAILED, LLM_FAILED_USED_ML_KIT, TRANSLATION_FAILED }

sealed interface LyricsResult {
    /** [source] is where the text comes from, [note] is a remark about the translation (null if there was none). */
    data class Found(
        val url: String,
        val lines: List<LyricLine>,
        val source: String,
        val note: Note?,
        /** The technical reason if the translation failed (shown in the caption). */
        val detail: String? = null,
        /** With [Note.LLM_PARTLY_FAILED]: how many of the [totalParts] parts the neural network did not translate. */
        val failedParts: Int = 0,
        val totalParts: Int = 0,
        /**
         * While the translation is still going (for example, a language model is downloading) the lyrics are already
         * shown without it, and this is what the app is doing now. It is never stored.
         */
        val progress: String? = null,
    ) : LyricsResult

    data object NotFound : LyricsResult
    data class Error(val message: String) : LyricsResult
}

/**
 * A history entry: which song, from which language and into which language it was translated. The text itself is in the
 * cache file.
 */
data class HistoryItem(
    val key: String,
    val artist: String,
    val title: String,
    /** The original language (a code like "fr" or "ja-Latn"), or null if it could not be detected. */
    val sourceLang: String?,
    /** Translation language code (en, ru, ...). */
    val target: String,
    val note: Note?,
    val savedAt: Long,
) {
    /** Whether the song had a translation (otherwise only the original is shown). */
    val translated: Boolean get() = note == Note.TRANSLATED_LLM || note == Note.TRANSLATED_ML_KIT
    val sourceBase: String? get() = sourceLang?.substringBefore('-')?.lowercase()
}

/** A history entry together with its text. */
data class HistoryEntry(val item: HistoryItem, val found: LyricsResult.Found)

/** Connecting a neural network by API (DeepSeek, Mistral, Groq, OpenRouter and others). */
data class LlmConfig(
    val key: String = "",
    val url: String = "",
    val model: String = "",
) {
    val isConfigured: Boolean get() = key.isNotBlank() && url.isNotBlank() && model.isNotBlank()
}

/** A saved neural network. [id] is needed to select, change and delete entries. */
data class LlmProfile(val id: String, val key: String, val url: String, val model: String) {
    val config: LlmConfig get() = LlmConfig(key, url, model)

    /** The label in the list: "model · site". */
    val title: String
        get() {
            val host = runCatching { java.net.URI(url.trim()).host }.getOrNull()
                ?.removePrefix("www.")
            return if (host.isNullOrBlank()) model else "$model · $host"
        }
}

/**
 * A link to the song's page on lrclib (lrclib.net/tracks/<id>). The id is taken from the saved address; if it is
 * missing (old entries), the link leads to the site's main page.
 */
fun lrclibLink(stored: String): String {
    val id = Regex("""lrclib\.net/(?:api/get|tracks)/(\d+)""").find(stored)?.groupValues?.get(1)
    return if (id != null) "https://lrclib.net/tracks/$id" else "https://lrclib.net"
}
