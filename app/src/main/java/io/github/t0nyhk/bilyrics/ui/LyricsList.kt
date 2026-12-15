package io.github.t0nyhk.bilyrics.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.model.LyricLine
import io.github.t0nyhk.bilyrics.model.LyricsResult
import io.github.t0nyhk.bilyrics.model.Note
import io.github.t0nyhk.bilyrics.model.lrclibLink
import io.github.t0nyhk.bilyrics.ui.components.GlobeIcon

/** After the user scrolls the lyrics by hand, they are not scrolled to the current line for this long. */
private const val USER_SCROLL_PAUSE_MS = 6_000L

/**
 * Chips under the header: where the lyrics come from (a link to the song's page on lrclib, or to the main page if
 * there is no id) and how they were translated.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SourceChips(r: LyricsResult.Found) {
    val uriHandler = LocalUriHandler.current
    val noteText = when (r.note) {
        Note.TRANSLATED_ML_KIT -> stringResource(R.string.note_mlkit)
        Note.TRANSLATED_LLM -> stringResource(R.string.note_llm)
        Note.LLM_PARTLY_FAILED -> stringResource(R.string.note_llm_partial, r.failedParts, r.totalParts)
        Note.LLM_FAILED_USED_ML_KIT -> stringResource(R.string.note_llm_failed)
        Note.TRANSLATION_FAILED -> stringResource(R.string.note_failed)
        null -> null
    }
    val failed = r.note == Note.LLM_PARTLY_FAILED ||
        r.note == Note.LLM_FAILED_USED_ML_KIT ||
        r.note == Note.TRANSLATION_FAILED

    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val chipContent = MaterialTheme.colorScheme.onPrimaryContainer
            Chip(
                text = r.source,
                icon = { GlobeIcon(color = chipContent) },
                onClick = { uriHandler.openUri(lrclibLink(r.url)) },
            )
            if (r.progress != null) {
                // The lyrics are already shown, the translation is still going.
                Chip(text = r.progress)
            } else if (noteText != null) {
                Chip(
                    text = noteText,
                    container = if (failed) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                    content = if (failed) MaterialTheme.colorScheme.onErrorContainer else chipContent,
                )
            }
        }
        if (failed && r.detail != null) {
            Text(
                "(${r.detail.take(160)})",
                Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A chip. All chips have the same height and the same look, so they stand on one level. A clickable chip is not made
 * with Surface(onClick = ...) on purpose: that one grows to the 48 dp touch size and would stand lower than the others.
 */
@Composable
private fun Chip(
    text: String,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    icon: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Surface(shape = RoundedCornerShape(50), color = container) {
        Row(
            Modifier
                .heightIn(min = CHIP_HEIGHT)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = content)
        }
    }
}

private val CHIP_HEIGHT = 32.dp

/**
 * The lyrics. [currentIndex] is the line that is being sung (-1 if the lyrics are not synced): its pair of lines is
 * highlighted and the list follows it, except for a few seconds after the user scrolled by hand.
 */
@Composable
internal fun LyricsList(lines: List<LyricLine>, hideTranslation: Boolean, fontSp: Int, currentIndex: Int = -1) {
    // A new song starts from the top.
    key(System.identityHashCode(lines)) {
        val listState = rememberLazyListState()
        var followAfter by remember { mutableLongStateOf(0L) }

        LaunchedEffect(listState) {
            listState.interactionSource.interactions.collect { interaction ->
                if (interaction is DragInteraction.Start) {
                    followAfter = SystemClock.elapsedRealtime() + USER_SCROLL_PAUSE_MS
                }
            }
        }
        LaunchedEffect(currentIndex) {
            if (currentIndex >= 0 && SystemClock.elapsedRealtime() >= followAfter) {
                // The current line goes to the upper third of the screen, so the next lines are visible.
                listState.animateScrollToItem(currentIndex, -(listState.layoutInfo.viewportSize.height / 3))
            }
        }

        // The horizontal padding is 4 + 12 dp of a line, so the text is 16 dp from the edge, like the other screens.
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 4.dp), state = listState) {
            itemsIndexed(lines) { i, line -> LineItem(line, hideTranslation, fontSp, current = i == currentIndex) }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun LineItem(line: LyricLine, hideTranslation: Boolean, fontSp: Int, current: Boolean) {
    if (line.isBreak) {
        Spacer(Modifier.height(16.dp))
        return
    }
    // When the translation is hidden, it is gone completely (no empty space); a tap on a line shows or hides it.
    var revealed by remember(hideTranslation) { mutableStateOf(false) }
    val showTranslation = !hideTranslation || revealed
    val textStyle = MaterialTheme.typography.titleMedium.copy(
        fontSize = fontSp.sp,
        lineHeight = (fontSp * 1.4f).sp,
    )
    val textColor = if (current) MaterialTheme.colorScheme.onPrimary else Color.Unspecified

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (current) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(enabled = hideTranslation) { revealed = !revealed }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            line.original,
            style = textStyle,
            color = textColor,
            fontWeight = FontWeight.Normal,
        )
        if (showTranslation && line.translation.isNotBlank()) {
            Text(
                line.translation,
                style = textStyle.copy(fontSynthesis = FontSynthesis.All),
                color = textColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
