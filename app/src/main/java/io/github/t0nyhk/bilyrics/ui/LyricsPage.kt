package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.data.SlugBuilder
import io.github.t0nyhk.bilyrics.model.LyricLine
import io.github.t0nyhk.bilyrics.model.LyricsResult
import io.github.t0nyhk.bilyrics.service.NowPlaying
import io.github.t0nyhk.bilyrics.ui.components.MoreIcon
import io.github.t0nyhk.bilyrics.ui.components.SearchIcon
import kotlinx.coroutines.delay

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
    val searchText = stringResource(R.string.search_button)
    val primary = MaterialTheme.colorScheme.primary
    val onHeader = MaterialTheme.colorScheme.onPrimary
    val headerBrush = Brush.verticalGradient(listOf(primary, lerp(primary, Color.Black, 0.15f)))

    Column(Modifier.fillMaxSize()) {
        // A gradient header in the colors of the theme: the song, its artist and the buttons.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(headerBrush)
                .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    track?.title ?: stringResource(R.string.nothing_playing),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onHeader,
                )
                track?.let {
                    Text(
                        it.artist.ifBlank { unknownArtist },
                        style = MaterialTheme.typography.bodyMedium,
                        color = onHeader.copy(alpha = 0.85f),
                    )
                }
            }
            // The manual search in lrclib: for a song that was not found, or to look at a song without the player.
            IconButton(
                onClick = { onNavigate(Screen.SEARCH) },
                modifier = Modifier.semantics { contentDescription = searchText },
            ) { SearchIcon(color = onHeader) }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.semantics { contentDescription = moreText },
                ) { MoreIcon(color = onHeader) }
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
                        SourceChips(r)
                        SyncedLyrics(
                            lines = r.lines,
                            shownKey = track?.let { SlugBuilder.cacheKey(it) },
                            hideTranslation = hideTranslation,
                            fontSp = FONT_SP[fontIndex.coerceIn(0, FONT_SP.lastIndex)],
                        )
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

/**
 * The lyrics of the song that is playing now. If the lyrics are synced and the player reports its position, the line
 * that is being sung is found five times a second (only while the screen is visible) and highlighted.
 * [shownKey] is the cache key of the song the lyrics were found for: the position of another track is of no use.
 */
@Composable
private fun SyncedLyrics(lines: List<LyricLine>, shownKey: String?, hideTranslation: Boolean, fontSp: Int) {
    val clock by NowPlaying.clock.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var currentIndex by remember(lines) { mutableIntStateOf(-1) }

    val c = clock
    val synced = c != null && c.trackKey == shownKey && lines.any { it.isTimed }
    LaunchedEffect(lines, c, synced) {
        if (!synced || c == null) {
            currentIndex = -1
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                currentIndex = LyricSync.currentIndex(lines, c.nowMs())
                delay(SYNC_INTERVAL_MS)
            }
        }
    }
    LyricsList(lines, hideTranslation, fontSp, currentIndex)
}

private const val SYNC_INTERVAL_MS = 200L
