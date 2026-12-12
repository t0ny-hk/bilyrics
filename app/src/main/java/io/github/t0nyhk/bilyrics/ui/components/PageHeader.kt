package io.github.t0nyhk.bilyrics.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shifts the content by [by] to the left beyond the page margin and stretches it to the right by the same amount: the
 * inner padding of the arrow button disappears and the arrow lines up with the text below it. In RTL languages the
 * direction is mirrored automatically.
 */
internal fun Modifier.bleedStart(by: Dp = 12.dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-extra, 0) }
}

/** The page header: a drawn back arrow, the title and (on the right) extra buttons. */
@Composable
internal fun PageHeader(title: String?, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().bleedStart(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { BackArrow() }
        if (title != null) AutoShrinkTitle(title, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
        trailing()
    }
}

/**
 * The title is 28 sp. If it does not fit the width (or a word would have to be broken in the middle), the font shrinks
 * smoothly until everything fits.
 */
@Composable
private fun AutoShrinkTitle(text: String, modifier: Modifier = Modifier) {
    var size by remember(text) { mutableStateOf(28f) }
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.headlineMedium.copy(fontSize = size.sp, lineHeight = (size * 1.3f).sp),
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { r ->
            val brokenWord = (0 until r.lineCount - 1).any { i ->
                val end = r.getLineEnd(i)
                end in 1 until text.length && !text[end - 1].isWhitespace() && !text[end].isWhitespace()
            }
            if ((r.hasVisualOverflow || brokenWord) && size > 16f) size *= 0.92f
        },
    )
}
