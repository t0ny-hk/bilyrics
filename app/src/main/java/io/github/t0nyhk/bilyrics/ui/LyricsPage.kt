package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.model.LyricsResult
import io.github.t0nyhk.bilyrics.ui.components.MoreIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsPage(vm: LyricsViewModel, onNavigate: (Screen) -> Unit) {
    val track by vm.track.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val hideTranslation by vm.hideTranslation.collectAsStateWithLifecycle()
    val fontIndex by vm.fontSize.collectAsStateWithLifecycle()
    val unknownArtist = stringResource(R.string.unknown_artist)
    var menuOpen by remember { mutableStateOf(false) }
    val moreText = stringResource(R.string.menu_more)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    track?.title ?: stringResource(R.string.nothing_playing),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                track?.let {
                    Text(
                        it.artist.ifBlank { unknownArtist },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.semantics { contentDescription = moreText },
                ) { MoreIcon() }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    listOf(
                        R.string.menu_history to Screen.HISTORY,
                        R.string.settings_title to Screen.SETTINGS,
                        R.string.menu_about to Screen.ABOUT,
                    ).forEach { (label, target) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = {
                                menuOpen = false
                                onNavigate(target)
                            },
                        )
                    }
                }
            }
        }

        // A swipe down repeats the neural network translation if it did not answer last time.
        PullToRefreshBox(
            isRefreshing = false, // the loading is shown by ourselves, under the text
            onRefresh = vm::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(Modifier.fillMaxSize()) {
            when (val s = state) {
                UiState.Idle -> Message(stringResource(R.string.idle_message))
                is UiState.Loading -> Column {
                    Message(s.stage)
                    CircularProgressIndicator(
                        Modifier.padding(start = 16.dp).size(28.dp),
                        strokeWidth = 3.dp,
                    )
                }
                is UiState.Done -> when (val r = s.result) {
                    is LyricsResult.Found -> {
                        SourceCaption(r)
                        LyricsList(r.lines, hideTranslation, FONT_SP[fontIndex.coerceIn(0, FONT_SP.lastIndex)])
                    }
                    LyricsResult.NotFound -> Text(
                        stringResource(R.string.not_found),
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    is LyricsResult.Error -> Column(Modifier.padding(16.dp)) {
                        Text(r.message, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = vm::retry) { Text(stringResource(R.string.retry)) }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        Modifier.padding(16.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
