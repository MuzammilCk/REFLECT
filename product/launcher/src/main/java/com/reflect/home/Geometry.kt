package com.reflect.home

import kotlin.math.roundToInt

internal data class SeatBounds(val x: Int, val y: Int, val width: Int, val height: Int)

internal data class Field(
    val seats: List<SeatBounds>,
    val height: Int,
    val rowsOnly: Boolean,
    val divider: Int
)

/**
 * Coordinates are physical pixels after system insets. Hand mirrors only the geometry.
 * Each band reserves its tallest measured target before placing the next.
 * The callbacks and returned rectangles are always in placement order (0 through 8).
 */
internal fun seatGeometry(
    width: Int,
    viewport: Int,
    density: Float,
    fontScale: Float,
    left: Boolean,
    measure: (index: Int, width: Int, stacked: Boolean) -> Int
): Field {
    fun dp(n: Int) = (density * n).roundToInt()
    val rows = fontScale >= 1.30f || width < dp(310)
    val edge = minOf(dp(16), ((width - dp(112)) / 2).coerceAtLeast(0))
    val span = minOf(width - 2 * edge, dp(480))
    val start = (width - span) / 2
    val gap = dp(6)
    val bank = 6
    val bands = List(9) { if (rows) it else minOf(it, bank) }
    val heights = IntArray(bands.max() + 1)
    val boxes = List(9) { i ->
        var x = 0
        var w = span
        val stacked = !rows && i >= bank
        if (stacked) {
            w = (span - 2 * gap) / 3
            x = (w + gap) * (i - bank)
        } else if (!rows) {
            x = span * sweep[i] / 100
            w = span - x
        }
        val minimum = if (stacked) dp(92) else dp(54)
        val h = maxOf(measure(i, w, stacked), minimum)
        heights[bands[i]] = maxOf(heights[bands[i]], h)
        SeatBounds(start + x, 0, w, h)
    }
    val margin = dp(12)
    val separator = dp(18)
    val natural = margin * 2 + heights.sum() + separator + gap * (heights.size - 2)
    val extra = (viewport - natural).coerceAtLeast(0)
    val spacing = minOf(dp(20), extra / (heights.size - 1))
    // Leave surplus above the field so that the bottom landmarks remain in reach.
    var y = margin + extra - spacing * (heights.size - 1)
    var divider = 0
    val offsets = IntArray(heights.size) { row ->
        if (row == bank) divider = y - (separator + spacing) / 2
        val top = y
        y += heights[row] + spacing + if (row + 1 == bank) separator else gap
        top
    }
    return Field(boxes.mapIndexed { i, box ->
        box.copy(x = if (left) width - box.x - box.width else box.x, y = offsets[bands[i]])
    }, natural + extra, rows, divider)
}

private val sweep = intArrayOf(43, 32, 22, 14, 8, 4)
