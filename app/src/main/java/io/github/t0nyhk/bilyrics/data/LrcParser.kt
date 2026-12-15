package io.github.t0nyhk.bilyrics.data

/**
 * Parsing of lyrics from lrclib. The synced version is in the LRC format: every row starts with the time when the
 * line begins, for example "[01:23.45] some words"; a row can have several times ("[00:10.00][00:50.00] chorus").
 */
internal object LrcParser {
    private const val MIN_LINES = 4

    private const val TIME = """\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]"""
    private val timeTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val leadingTags = Regex("""^\s*(?:$TIME\s*)+""")
    private val wordTag = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")

    /** One row of the synced lyrics: when it starts (ms) and its text (empty = a break between verses). */
    class Line(val startMs: Long, val text: String)

    /** The lyrics ready for the app: [timesMs] is parallel to [lines], or null if the lyrics are not synced. */
    class Song(val lines: List<String>, val timesMs: List<Long>?)

    /**
     * Prefers the synced version (it has the time of every line) and falls back to the plain text. Returns null if
     * neither of them has enough lines to be a song.
     */
    fun toSong(synced: String?, plain: String?): Song? {
        if (!synced.isNullOrBlank()) {
            val rows = parseSynced(synced)
            tidy(rows.map { it.text }, rows.map { it.startMs })?.let { return it }
        }
        if (!plain.isNullOrBlank()) {
            // Plain text can still have times at the start of rows; they are of no use there.
            val texts = plain.lines().map { it.replaceFirst(leadingTags, "").trim() }
            tidy(texts, null)?.let { return it }
        }
        return null
    }

    /** The rows that have a time, sorted by time. Rows without a time (for example "[ar:Artist]") are skipped. */
    fun parseSynced(raw: String): List<Line> {
        val out = ArrayList<Line>()
        for (row in raw.lines()) {
            val head = leadingTags.find(row) ?: continue
            var text = row.substring(head.range.last + 1).replace(wordTag, "").trim()
            // A row that only has note symbols is an instrumental part, that is a break.
            if (text.all { it == '♪' || it == '♫' || it == '♬' || it.isWhitespace() }) text = ""
            for (tag in timeTag.findAll(head.value)) {
                out += Line(toMs(tag.groupValues[1], tag.groupValues[2], tag.groupValues[3]), text)
            }
        }
        return out.sortedBy { it.startMs }
    }

    private fun toMs(minutes: String, seconds: String, fraction: String): Long =
        minutes.toLong() * 60_000 + seconds.toLong() * 1_000 + fraction.padEnd(3, '0').take(3).toLong()

    /** No breaks at the start and the end and no two breaks in a row. */
    private fun tidy(texts: List<String>, times: List<Long>?): Song? {
        val lines = ArrayList<String>()
        val kept = ArrayList<Long>()
        for ((i, t) in texts.withIndex()) {
            if (t.isEmpty() && (lines.isEmpty() || lines.last().isEmpty())) continue
            lines += t
            if (times != null) kept += times[i]
        }
        while (lines.isNotEmpty() && lines.last().isEmpty()) {
            lines.removeAt(lines.lastIndex)
            if (times != null) kept.removeAt(kept.lastIndex)
        }
        if (lines.count { it.isNotEmpty() } < MIN_LINES) return null
        return Song(lines, if (times != null) kept else null)
    }
}
