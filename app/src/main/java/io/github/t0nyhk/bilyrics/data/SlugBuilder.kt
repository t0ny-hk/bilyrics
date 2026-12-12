package io.github.t0nyhk.bilyrics.data

import io.github.t0nyhk.bilyrics.model.Track
import java.text.Normalizer

/** Cleans "dirty" player metadata (feat., Remastered, brackets) for search and cache keys. */
object SlugBuilder {

    private val artistSplit =
        Regex("""\s*(,|&|;|/|\sx\s|\sfeat\.?\s|\sft\.?\s|\sfeaturing\s)\s*""", RegexOption.IGNORE_CASE)
    private val brackets = Regex("""\s*[\(\[][^\)\]]*[\)\]]""")
    private val dashSuffix = Regex("""\s+[-–—]\s+.*$""")
    private val featInTitle =
        Regex("""\s*[\(\[]?\s*\b(feat\.?|ft\.?|featuring)\s.*$""", RegexOption.IGNORE_CASE)

    /** Cache key: "artist__title" without case and punctuation. */
    fun cacheKey(track: Track): String =
        slug(track.artist) + "__" + slug(track.title)

    /** The first artist from "A feat. B", "A & B", "A, B". */
    fun primaryArtist(raw: String): String {
        val full = raw.trim()
        return full.split(artistSplit).firstOrNull()?.trim().orEmpty().ifEmpty { full }
    }

    /** The title without feat., brackets and suffixes like " - Remastered 2011". */
    fun cleanTitle(raw: String): String {
        val t = raw.replace(featInTitle, "").replace(brackets, "").replace(dashSuffix, "").trim()
        return t.ifEmpty { raw.trim() }
    }

    /**
     * Any letters and digits (including Cyrillic and hieroglyphs) are kept, everything else becomes "_". For titles
     * that are not in Latin script the key is not empty either.
     */
    fun slug(s: String): String {
        val n = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        return n.lowercase()
            .replace("'", "").replace("’", "")
            .replace(Regex("[^\\p{L}\\p{Nd}]+"), "_")
            .trim('_')
            .take(80)
    }
}
