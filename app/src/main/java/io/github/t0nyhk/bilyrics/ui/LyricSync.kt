package io.github.t0nyhk.bilyrics.ui

import io.github.t0nyhk.bilyrics.model.LyricLine

/** Finding the line that is being sung now. */
internal object LyricSync {
    /**
     * A little ahead of the player: its position is updated with a delay, and a line that lights up slightly early
     * feels better than one that lights up late.
     */
    private const val LOOKAHEAD_MS = 250L

    /**
     * The index of the last line that has started at [positionMs], or -1 if the song has not started yet or the lines
     * have no times. Breaks between verses are skipped, so during an instrumental part the last line stays lit.
     */
    fun currentIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var current = -1
        for ((i, line) in lines.withIndex()) {
            if (line.isBreak || !line.isTimed) continue
            if (line.startMs <= positionMs + LOOKAHEAD_MS) current = i else break
        }
        return current
    }
}
