package io.github.t0nyhk.bilyrics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Icon

/**
 * Builds a Quick Settings icon from the existing monochrome launcher artwork.
 * The source PNG has generous transparent margins; crop those before scaling
 * the glyph into the tile's icon canvas so it is visually comparable in size
 * to Android's built-in Quick Settings icons.
 */
internal object TileIcon {

    fun create(context: Context): Icon {
        val source = BitmapFactory.decodeResource(
            context.resources,
            R.drawable.ic_launcher_monochrome,
        )

        val bounds = alphaBounds(source)
        val cropped = Bitmap.createBitmap(
            source,
            bounds.left,
            bounds.top,
            bounds.width(),
            bounds.height(),
        )

        val outputSize = 192
        val output = Bitmap.createBitmap(
            outputSize,
            outputSize,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val maxGlyphSize = outputSize * 0.94f
        val scale = minOf(
            maxGlyphSize / cropped.width,
            maxGlyphSize / cropped.height,
        )
        val width = cropped.width * scale
        val height = cropped.height * scale
        val left = (outputSize - width) / 2f
        val top = (outputSize - height) / 2f

        canvas.drawBitmap(
            cropped,
            null,
            Rect(
                left.toInt(),
                top.toInt(),
                (left + width).toInt(),
                (top + height).toInt(),
            ),
            paint,
        )

        if (cropped !== source) cropped.recycle()
        source.recycle()
        return Icon.createWithBitmap(output)
    }

    private fun alphaBounds(bitmap: Bitmap): Rect {
        var left = bitmap.width
        var top = bitmap.height
        var right = -1
        var bottom = -1
        val row = IntArray(bitmap.width)

        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in row.indices) {
                if ((row[x] ushr 24) > 16) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }

        return if (right >= left && bottom >= top) {
            Rect(left, top, right + 1, bottom + 1)
        } else {
            Rect(0, 0, bitmap.width, bitmap.height)
        }
    }
}
