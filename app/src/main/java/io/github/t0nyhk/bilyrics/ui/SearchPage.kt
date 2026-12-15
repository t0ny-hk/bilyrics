package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.data.LrcTrack
import io.github.t0nyhk.bilyrics.ui.components.Badge
import io.github.t0nyhk.bilyrics.ui.components.SongCard

/**
 * The manual search in lrclib: a query field, a button and the list of songs. A tap on a song opens it (it is
 * translated like a song of the player), and the arrow at the top leaves the search.
 */
@Composable
internal fun SearchPage(vm: LyricsViewModel, onBack: () -> Unit, onOpen: () -> Unit) {
    val manual = vm.manual
    val ui by manual.ui.collectAsStateWithLifecycle()
    val playing by vm.track.collectAsStateWithLifecycle()

    // If the song that is playing was not found, only a correction of its name is needed: start from it.
    LaunchedEffect(Unit) {
        val track = playing
        if (manual.ui.value.query.isBlank() && track != null) {
            manual.setQuery("${track.artist} ${track.title}".trim())
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        SearchBar(ui.query, manual::setQuery, onClose = onBack, onSubmit = manual::search)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = manual::search, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.search_button))
        }
        Spacer(Modifier.height(8.dp))

        when {
            ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            ui.error != null -> Text(
                stringResource(R.string.error_network, ui.error.orEmpty()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ui.searched && ui.results.isEmpty() -> Text(
                stringResource(R.string.history_empty_filtered),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(ui.results, key = { it.id.takeIf { id -> id > 0 } ?: it.hashCode() }) { song ->
                    ResultRow(song) {
                        manual.open(song)
                        onOpen()
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

/** A found song: "Artist — Title", below it the length and the album. */
@Composable
private fun ResultRow(song: LrcTrack, onClick: () -> Unit) {
    SongCard(onClick) {
        Text(
            "${song.artist} — ${song.title}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (song.durationSec > 0 || song.album.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (song.durationSec > 0) Badge(formatDuration(song.durationSec))
                if (song.album.isNotBlank()) {
                    Text(
                        song.album,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 225 seconds -> "3:45". */
internal fun formatDuration(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)
