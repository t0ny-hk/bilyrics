package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.model.LyricsResult
import io.github.t0nyhk.bilyrics.ui.components.PageHeader

/**
 * A song picked in the manual search, translated like a song of the player. The arrow goes back to the results. The
 * lyrics are not synced here: the highlight of the current line is only for the song that is playing.
 */
@Composable
internal fun SearchResultPage(vm: LyricsViewModel, onBack: () -> Unit) {
    val opened by vm.manual.opened.collectAsStateWithLifecycle()
    val hide by vm.hideTranslation.collectAsStateWithLifecycle()
    val fontIndex by vm.fontSize.collectAsStateWithLifecycle()

    val current = opened
    // The song is gone (for example, the app was restarted): there is nothing to show here.
    LaunchedEffect(current == null) { if (current == null) onBack() }
    if (current == null) return

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            PageHeader(null, onBack)
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(current.song.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                current.song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (val state = current.state) {
            is UiState.Done -> when (val result = state.result) {
                is LyricsResult.Found -> {
                    SourceChips(result)
                    LyricsList(result.lines, hide, FONT_SP[fontIndex.coerceIn(0, FONT_SP.lastIndex)])
                }
                LyricsResult.NotFound -> Message(stringResource(R.string.not_found))
                is LyricsResult.Error -> Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(result.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { vm.manual.open(current.song) }) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            is UiState.Loading -> if (state.stage.isNotBlank()) Message(state.stage)
            UiState.Idle -> Unit
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
