package com.reflect.home

import kotlin.math.roundToInt

/** Exercises the production solver. The height inputs stand in for Android text measurement. */
fun geometryChecks() {
    for (density in listOf(1f, 1.5f, 2f, 2.625f, 3f)) {
        fun px(dp: Int) = (density * dp).roundToInt()
        for (dp in listOf(240, 309, 310, 320, 360, 412, 600, 900)) {
            val width = px(dp)
            for (scale in listOf(1f, 1.29f, 1.35f, 1.7f, 2f)) {
                for (stroke in listOf(true, false)) for (tall in -1..8) {
                    val rows = dp < 310 || scale >= 1.30f
                    fun measure(i: Int) = if (i == tall) px(185) else px(48)
                    fun solve(left: Boolean, viewport: Int): Field {
                        var count = 0
                        val result = seatGeometry(width, viewport, density, scale, stroke, left) { i, w, stacked ->
                            check(i == count++)
                            check(stacked == (!rows && (!stroke || i >= 6)))
                            check(w >= px(if (stacked) 82 else 145))
                            measure(i)
                        }
                        check(count == 9 && result.seats.size == 9 && result.rowsOnly == rows)
                        check(result.height >= viewport)
                        result.seats.forEachIndexed { i, b ->
                            check(b.x >= px(15) && b.x + b.width <= width - px(15))
                            check(b.y >= 0 && b.y + b.height <= result.height)
                            check(b.width >= px(48) && b.height >= measure(i))
                            if (i < (if (stroke) 6 else 4)) check(b.y + b.height < result.divider)
                            else check(b.y > result.divider)
                            for (j in 0 until i) {
                                val other = result.seats[j]
                                check(b.x + b.width < other.x || other.x + other.width < b.x ||
                                    b.y + b.height < other.y || other.y + other.height < b.y)
                                if (rows) check(b.y > other.y)
                            }
                        }
                        return result
                    }
                    val natural = solve(false, 0)
                    val viewport = px(720)
                    val right = solve(false, viewport)
                    val left = solve(true, viewport)
                    check(right.height == maxOf(viewport, natural.height))
                    check(left.height == right.height && left.divider == right.divider)
                    val b = right.seats
                    for (i in b.indices) {
                        check(left.seats[i] == b[i].copy(x = width - b[i].x - b[i].width))
                    }
                    when {
                        rows -> check(b.all { it.x == b.first().x && it.width == b.first().width })
                        stroke -> {
                            check(b.take(6).zipWithNext().all { (a, c) -> a.x > c.x && a.y < c.y })
                            check(b.takeLast(3).all { it.y == b.last().y })
                        }
                        else -> {
                            check(b[0].x > b[1].x && b[0].y < b[1].y)
                            check(b[6].y < b[4].y && b[6].y > b[7].y && b[7].y > b[8].y)
                        }
                    }
                }
            }
        }
    }
}
