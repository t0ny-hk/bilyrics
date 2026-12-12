package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.t0nyhk.bilyrics.model.HistoryEntry
import io.github.t0nyhk.bilyrics.ui.components.PageHeader

@Composable
internal fun DetailPage(vm: LyricsViewModel, key: String?, onBack: () -> Unit) {
    val hide by vm.hideTranslation.collectAsStateWithLifecycle()
    val fontIndex by vm.fontSize.collectAsStateWithLifecycle()
    var entry by remember(key) { mutableStateOf<HistoryEntry?>(null) }

    LaunchedEffect(key) {
        val e = if (key == null) null else vm.readEntry(key)
        if (e == null) onBack() else entry = e
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            PageHeader(null, onBack)
        }
        entry?.let { e ->
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    e.item.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    e.item.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SourceCaption(e.found)
            LyricsList(e.found.lines, hide, FONT_SP[fontIndex.coerceIn(0, FONT_SP.lastIndex)])
        }
    }
}
