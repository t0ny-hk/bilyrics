package io.github.t0nyhk.bilyrics.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.model.HistoryItem
import io.github.t0nyhk.bilyrics.ui.components.BackArrow
import io.github.t0nyhk.bilyrics.ui.components.Badge
import io.github.t0nyhk.bilyrics.ui.components.CloseIcon
import io.github.t0nyhk.bilyrics.ui.components.FilterIcon
import io.github.t0nyhk.bilyrics.ui.components.PageHeader
import io.github.t0nyhk.bilyrics.ui.components.SearchIcon
import io.github.t0nyhk.bilyrics.ui.components.SongCard
import io.github.t0nyhk.bilyrics.ui.components.bleedStart
import java.util.Locale

@Composable
internal fun HistoryPage(
    vm: LyricsViewModel,
    filterSource: String?,
    filterTarget: String?,
    onFilterChange: (source: String?, target: String?) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    searching: Boolean,
    onSearchingChange: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
) {
    val items by vm.history.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadHistory() }

    var showFilter by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<HistoryItem?>(null) }
    val unknown = stringResource(R.string.language_unknown)

    val q = query.trim()
    val shown = items.filter {
        (filterSource == null || it.sourceBase == filterSource) &&
            (filterTarget == null || it.target == filterTarget) &&
            (q.isEmpty() || it.artist.contains(q, ignoreCase = true) || it.title.contains(q, ignoreCase = true))
    }
    val searchText = stringResource(R.string.search_button)
    val filterText = stringResource(R.string.filter_button)
    val filterActive = filterSource != null || filterTarget != null

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (searching) {
            SearchBar(
                query,
                onQueryChange,
                onClose = {
                    onQueryChange("")
                    onSearchingChange(false)
                },
            )
        } else {
            PageHeader(stringResource(R.string.menu_history), onBack) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { onSearchingChange(true) },
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.semantics { contentDescription = searchText },
                    ) { SearchIcon() }
                    OutlinedButton(
                        onClick = { showFilter = true },
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.semantics { contentDescription = filterText },
                    ) { FilterIcon(filterActive) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        when {
            items.isEmpty() -> Text(
                stringResource(R.string.history_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            shown.isEmpty() -> Text(
                stringResource(R.string.history_empty_filtered),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Text(
                        stringResource(R.string.history_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                items(shown, key = { it.key }) { item ->
                    HistoryRow(
                        item,
                        unknown,
                        onClick = { onOpen(item.key) },
                        onLongClick = { toDelete = item },
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showFilter) {
        FilterDialog(
            sources = items.mapNotNull { it.sourceBase }.distinct(),
            targets = items.map { it.target }.distinct(),
            source = filterSource,
            target = filterTarget,
            onChange = onFilterChange,
            onDismiss = { showFilter = false },
        )
    }

    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text("${item.artist} — ${item.title}") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteFromHistory(item.key)
                    toDelete = null
                }) { Text(stringResource(R.string.delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/**
 * The search row instead of the title: the arrow closes the search, the cross clears the query. With [onSubmit] the
 * keyboard gets a "search" key (the history is filtered while typing and does not need it).
 */
@Composable
internal fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onSubmit: (() -> Unit)? = null,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(Modifier.fillMaxWidth().bleedStart(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { BackArrow() }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            singleLine = true,
            keyboardOptions = if (onSubmit != null) {
                KeyboardOptions(imeAction = ImeAction.Search)
            } else {
                KeyboardOptions.Default
            },
            keyboardActions = KeyboardActions(onSearch = { onSubmit?.invoke() }),
            trailingIcon = if (query.isNotEmpty()) {
                { IconButton(onClick = { onQueryChange("") }) { CloseIcon() } }
            } else null,
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
    }
}

/**
 * A history card: "Artist — Title" in large type, below it a badge with the languages ("JA → EN") and when the song
 * was saved.
 */
@Composable
private fun HistoryRow(item: HistoryItem, unknown: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    val badge = if (item.translated) {
        "${(item.sourceBase ?: "?").uppercase()} → ${item.target.uppercase()}"
    } else {
        stringResource(R.string.history_original_only, languageName(item.sourceLang, unknown))
    }
    val saved = remember(item.savedAt) { relativeTime(item.savedAt) }

    SongCard(onClick, onLongClick) {
        Text(
            "${item.artist} — ${item.title}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(badge)
            if (saved.isNotEmpty()) {
                Text(
                    saved,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "2 days ago" in the system language; empty if the time is not known (entries of older versions). */
private fun relativeTime(savedAt: Long): String =
    if (savedAt <= 0) "" else DateUtils.getRelativeTimeSpanString(
        savedAt,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()

/** The history filter: by original language and by translation language (null = "All"). */
@Composable
private fun FilterDialog(
    sources: List<String>,
    targets: List<String>,
    source: String?,
    target: String?,
    onChange: (String?, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val unknown = stringResource(R.string.language_unknown)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.filter_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FilterPicker(
                    label = stringResource(R.string.filter_original),
                    selected = source,
                    options = sources,
                    display = { languageName(it, unknown) },
                    onSelect = { onChange(it, target) },
                )
                FilterPicker(
                    label = stringResource(R.string.filter_translation),
                    selected = target,
                    options = targets,
                    display = { languageName(it, unknown) },
                    onSelect = { onChange(source, it) },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.filter_done)) } },
        dismissButton = {
            TextButton(onClick = { onChange(null, null) }) { Text(stringResource(R.string.filter_reset)) }
        },
    )
}

@Composable
private fun FilterPicker(
    label: String,
    selected: String?,
    options: List<String>,
    display: (String) -> String,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val all = stringResource(R.string.filter_all)
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        Box {
            OutlinedButton(onClick = { expanded = true }, Modifier.fillMaxWidth()) {
                Text(selected?.let(display) ?: all)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(all) },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    },
                )
                options.sortedBy(display).forEach { code ->
                    DropdownMenuItem(
                        text = { Text(display(code)) },
                        onClick = {
                            onSelect(code)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

/** The language name in the system language: "French", "французский", "フランス語"... */
internal fun languageName(tag: String?, unknown: String): String {
    if (tag == null) return unknown
    val base = tag.substringBefore('-')
    val locale = Locale.getDefault()
    val name = Locale.forLanguageTag(base).getDisplayLanguage(locale)
    return name.ifBlank { base }.replaceFirstChar { it.titlecase(locale) }
}
