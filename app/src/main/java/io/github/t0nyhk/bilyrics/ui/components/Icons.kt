package io.github.t0nyhk.bilyrics.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** The back arrow (24 dp, as in Material), drawn with a brush: it looks the same in any language. */
@Composable
internal fun BackArrow() {
    val color = MaterialTheme.colorScheme.onSurface
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.size(24.dp).scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f)) {
        val u = size.width / 24f
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(21f * u, 12f * u)
            lineTo(3f * u, 12f * u)
            moveTo(10f * u, 5f * u)
            lineTo(3f * u, 12f * u)
            lineTo(10f * u, 19f * u)
        }
        drawPath(path, color, style = stroke)
    }
}


/** A globe symbol for the LRCLIB source link. */
@Composable
internal fun GlobeIcon(color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = Stroke(width = 2.dp.toPx())
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.width * 0.43f
        drawCircle(color, radius = radius, center = center, style = stroke)
        // Meridians and equator, matching the outline weight of the other small icons.
        val ovalWidth = size.width * 0.42f
        drawOval(
            color = color,
            topLeft = Offset(center.x - ovalWidth / 2f, center.y - radius),
            size = androidx.compose.ui.geometry.Size(ovalWidth, radius * 2f),
            style = stroke,
        )
        drawLine(color, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), strokeWidth = stroke.width)
        val latitudeY = radius * 0.52f
        drawLine(color, Offset(center.x - radius * 0.84f, center.y - latitudeY), Offset(center.x + radius * 0.84f, center.y - latitudeY), strokeWidth = stroke.width)
        drawLine(color, Offset(center.x - radius * 0.84f, center.y + latitudeY), Offset(center.x + radius * 0.84f, center.y + latitudeY), strokeWidth = stroke.width)
    }
}

/** A magnifier for the search (by default the text color of the outlined button). */
@Composable
internal fun SearchIcon(color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(Modifier.size(20.dp)) {
        val w = 2.dp.toPx()
        val r = size.width * 0.34f
        val c = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color, radius = r, center = c, style = Stroke(width = w))
        drawLine(
            color,
            Offset(c.x + r * 0.72f, c.y + r * 0.72f),
            Offset(size.width * 0.95f, size.height * 0.95f),
            strokeWidth = w,
            cap = StrokeCap.Round,
        )
    }
}

/** Funnel-shaped filter icon; the dot in the corner means the filter is on. */
@Composable
internal fun FilterIcon(active: Boolean) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(20.dp)) {
        // A sketch on a 900x900 grid (offset 150), the line runs along the center of the outline.
        val u = size.width / 900f
        fun x(v: Float) = (v - 150f) * u
        val path = Path().apply {
            moveTo(x(225f), x(187f))
            lineTo(x(975f), x(187f))
            lineTo(x(675f), x(600f))
            lineTo(x(675f), x(862f))
            lineTo(x(525f), x(1000f))
            lineTo(x(525f), x(600f))
            close()
            moveTo(x(525f), x(600f))
            lineTo(x(675f), x(600f))
        }
        drawPath(path, color, style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Miter))
        if (active) drawCircle(color, radius = 3.5.dp.toPx(), center = Offset(size.width - 2.dp.toPx(), 2.dp.toPx()))
    }
}

/** Three vertical dots (the ⋮ menu), drawn with a brush so they do not depend on the font. */
@Composable
internal fun MoreIcon(color: Color = MaterialTheme.colorScheme.onSurface) {
    Canvas(Modifier.size(24.dp)) {
        val r = 2.2.dp.toPx()
        listOf(0.2f, 0.5f, 0.8f).forEach { y ->
            drawCircle(color, r, Offset(size.width / 2, size.height * y))
        }
    }
}

/** The "delete" cross, drawn with a brush. */
@Composable
internal fun CloseIcon() {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(16.dp)) {
        val w = 2.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = w, cap = StrokeCap.Round)
    }
}

/** The "edit" pencil: a slanted line with a stroke under it. */
@Composable
internal fun EditIcon() {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(18.dp)) {
        val w = 2.5.dp.toPx()
        drawLine(
            color,
            Offset(size.width * 0.15f, size.height * 0.7f),
            Offset(size.width * 0.85f, size.height * 0.0f),
            strokeWidth = w,
            cap = StrokeCap.Round,
        )
        drawLine(
            color,
            Offset(0f, size.height),
            Offset(size.width, size.height),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
