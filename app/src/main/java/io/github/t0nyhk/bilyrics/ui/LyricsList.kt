package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.model.LyricLine
import io.github.t0nyhk.bilyrics.model.LyricsResult
import io.github.t0nyhk.bilyrics.model.Note
import io.github.t0nyhk.bilyrics.model.lrclibLink

@Composable
internal fun SourceCaption(r: LyricsResult.Found) {
    val noteText = when (r.note) {
        Note.TRANSLATED_ML_KIT -> stringResource(R.string.note_mlkit)
        Note.TRANSLATED_LLM -> stringResource(R.string.note_llm)
        Note.LLM_FAILED_USED_ML_KIT -> stringResource(R.string.note_llm_failed)
        Note.TRANSLATION_FAILED -> stringResource(R.string.note_failed)
        null -> null
    }
    val failed = r.note == Note.LLM_FAILED_USED_ML_KIT || r.note == Note.TRANSLATION_FAILED
    val text = stringResource(R.string.source_caption, r.source) +
        (noteText?.let { " · $it" } ?: "") +
        (if (failed && r.detail != null) " (${r.detail.take(160)})" else "")
    // The source name is a link to this song's page on lrclib (or to the main page if there is no id).
    val linkStyle = TextLinkStyles(
        SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    )
    val annotated = buildAnnotatedString {
        append(text)
        val start = text.indexOf(r.source)
        if (start >= 0) {
            addLink(LinkAnnotation.Url(lrclibLink(r.url), linkStyle), start, start + r.source.length)
        }
    }
    Text(
        annotated,
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun LyricsList(lines: List<LyricLine>, hideTranslation: Boolean, fontSp: Int) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        itemsIndexed(lines) { _, line -> LineItem(line, hideTranslation, fontSp) }
        item { Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
private fun LineItem(line: LyricLine, hideTranslation: Boolean, fontSp: Int) {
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

    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = hideTranslation) { revealed = !revealed }
            .padding(vertical = 4.dp)
    ) {
        Text(
            line.original,
            style = textStyle,
            fontWeight = FontWeight.Normal,
        )
        if (showTranslation && line.translation.isNotBlank()) {
            Text(
                line.translation,
                style = textStyle.copy(fontSynthesis = FontSynthesis.All),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
