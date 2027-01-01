package com.reflect.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

data class Seat(
    val index: Int,
    val label: String,
    val kind: Kind?,
    val icon: Drawable?,
    val note: String?,
    val empty: Boolean,
    val selected: Boolean
)

fun spaceView(
    context: Context,
    space: Space,
    left: Boolean,
    seats: List<Seat>,
    palette: Palette,
    editing: Boolean,
    onTap: (Int) -> Unit,
    onHold: (Int) -> Unit
): View {
    require(seats.size == 9)
    val stroke = space == Space.STROKE
    val home = HomeField(context, stroke, left, palette)
    var previous: View? = null
    seats.forEachIndexed { position, seat ->
        val button = SeatButton(context, seat, left, palette, editing, !stroke && position == 1)
        button.id = View.generateViewId()
        button.tag = "seat-${seat.index}"
        button.setOnClickListener { onTap(seat.index) }
        if (!editing && !seat.empty && seat.kind != null && seat.note != "Private") {
            button.setOnLongClickListener {
                onHold(seat.index)
                true
            }
        }
        previous?.let {
            it.nextFocusForwardId = button.id
            button.accessibilityTraversalAfter = it.id
        }
        home.addView(button)
        previous = button
    }
    return home
}

/** The caller retains the originating field and checks its revision before delivery. */
fun applySeatIcon(root: View, index: Int, icon: Drawable) {
    val button = root.findViewWithTag<View>("seat-$index") as? SeatButton ?: return
    button.bindIcon(icon)
}

private fun View.px(dp: Int) = (dp * resources.displayMetrics.density).roundToInt()

private class HomeField(
    context: Context,
    val stroke: Boolean,
    val leftHand: Boolean,
    val palette: Palette
) : ViewGroup(context) {
    private lateinit var field: Field
    private val path = Path()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    init {
        setWillNotDraw(false)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val viewport = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            MeasureSpec.getSize(heightMeasureSpec)
        } else 0
        field = seatGeometry(
            width, viewport, resources.displayMetrics.density, resources.configuration.fontScale,
            stroke, leftHand
        ) { i, w, stacked ->
            (getChildAt(i) as SeatButton).measureSeat(w, stacked)
        }
        setMeasuredDimension(width, resolveSize(field.height, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        field.seats.forEachIndexed { i, box ->
            getChildAt(i).layout(box.x, box.y, box.x + box.width, box.y + box.height)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val density = resources.displayMetrics.density
        val y = field.divider.toFloat()
        val inset = field.seats.minOf { it.x }.toFloat()
        pen.strokeWidth = density
        pen.color = palette.line
        if (stroke || field.rowsOnly) {
            canvas.drawLine(inset, y, width - inset, y, pen)
        } else {
            val bend = px(9) * if (leftHand) -1f else 1f
            path.rewind()
            path.moveTo(inset, y)
            path.cubicTo(width * .36f, y - bend, width * .64f, y + bend, width - inset, y)
            canvas.drawPath(path, pen)
        }
        if (!stroke || field.rowsOnly) return

        // Join successive badge centres behind the icons. Keep both ends inside
        // the sweep so the brush can never extend over the first or last label.
        pen.color = palette.accent
        pen.alpha = 115
        var previousX = 0f
        var previousY = 0f
        for (i in 0..5) {
            val button = getChildAt(i) as SeatButton
            val x = button.left + button.badgeCenter
            val cy = button.top + button.height / 2f
            if (i > 0) {
                val dy = (cy - previousY) / 3
                val dx = (x - previousX) / 3
                path.rewind()
                path.moveTo(previousX, previousY)
                path.cubicTo(previousX + dx * 1.2f, previousY + dy, x - dx * .8f, cy - dy, x, cy)
                pen.strokeWidth = density * (5f - i * .65f)
                canvas.drawPath(path, pen)
            }
            previousX = x
            previousY = cy
        }
    }
}

// One focus and activation target for the badge, text, status and whitespace.
private class SeatButton(
    context: Context,
    seat: Seat,
    private val leftHand: Boolean,
    private val palette: Palette,
    editing: Boolean,
    feature: Boolean
) : ViewGroup(context) {
    private val badge = SeatIcon(context, seat, palette)
    private val captions = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }
    private var stacked = false
    private val checkMark = if (editing && seat.selected && seat.note != "Private") {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    } else null
    val badgeCenter get() = badge.left + badge.width / 2f
    fun bindIcon(icon: Drawable) = badge.bindIcon(icon)

    init {
        val reserved = seat.note == "Private"
        val title = when {
            reserved -> "Private"
            seat.empty -> "Add"
            else -> seat.label
        }
        val note = seat.note?.takeIf { !reserved && !seat.empty && it.isNotBlank() && it != title }
        isFocusable = true
        isSelected = checkMark != null
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        if (editing && !reserved && seat.kind != null) {
            stateDescription = if (isSelected) "Selected, tap again to edit" else "Move or edit"
        }
        contentDescription = listOfNotNull(title, note, "Seat ${seat.index + 1}").joinToString(", ")
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), tile(palette.document, palette.accent, 2))
            addState(intArrayOf(android.R.attr.state_focused), tile(palette.surface, palette.ink, 3))
            addState(intArrayOf(android.R.attr.state_selected), tile(palette.document, palette.accent, 2))
            addState(intArrayOf(), when {
                editing || seat.empty -> tile(palette.surface, palette.line, 1, true)
                feature -> tile(palette.surface, palette.line, 1)
                else -> tile(0, 0, 0)
            })
        }
        addView(badge)
        addView(captions)
        captions.addView(caption(title, false))
        if (note != null) captions.addView(caption(note, true))
    }

    private fun tile(fill: Int, border: Int, thickness: Int, dashed: Boolean = false) =
        GradientDrawable().apply {
            cornerRadius = px(18).toFloat()
            setColor(fill)
            if (dashed) setStroke(px(thickness), border, px(5).toFloat(), px(4).toFloat())
            else setStroke(px(thickness), border)
        }

    private fun caption(value: String, secondary: Boolean) = TextView(context).apply {
        text = value
        textSize = if (secondary) 12f else 14f
        if (!secondary) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (secondary) palette.muted else palette.ink)
        maxLines = if (secondary) 2 else if (resources.configuration.fontScale >= 1.30f) 4 else 2
        ellipsize = TextUtils.TruncateAt.END
        textDirection = TEXT_DIRECTION_FIRST_STRONG
    }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val mark = checkMark ?: return
        val d = resources.displayMetrics.density
        val x = badge.right - 5f * d
        val y = badge.top + 5f * d
        mark.color = palette.accent
        canvas.drawCircle(x, y, 9f * d, mark)
        mark.color = palette.onAccent
        mark.strokeWidth = 2f * d
        canvas.drawLine(x - 4f * d, y, x - d, y + 3f * d, mark)
        canvas.drawLine(x - d, y + 3f * d, x + 4f * d, y - 3f * d, mark)
    }

    fun measureSeat(w: Int, stack: Boolean): Int {
        if (stacked != stack) {
            stacked = stack
            forceLayout()
        }
        val alignment = if (stacked) Gravity.CENTER else if (leftHand) Gravity.RIGHT else Gravity.LEFT
        for (i in 0 until captions.childCount) (captions.getChildAt(i) as TextView).gravity = alignment
        measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED)
        return measuredHeight
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val size = px(44)
        val square = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
        badge.measure(square, square)
        val textWidth = w - if (stacked) px(10) else size + px(22)
        captions.measure(MeasureSpec.makeMeasureSpec(textWidth.coerceAtLeast(0), MeasureSpec.EXACTLY),
            MeasureSpec.UNSPECIFIED)
        // Keep normal titles and one-line statuses on a stable two-line footprint.
        // Unusually tall scripts or longer text can grow the field instead of clipping.
        val title = captions.getChildAt(0) as TextView
        val textHeight = maxOf(captions.measuredHeight, 2 * title.lineHeight + px(4))
        val h = if (stacked) size + px(4) + textHeight else maxOf(size, textHeight)
        setMeasuredDimension(w, h + px(10))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val size = badge.measuredWidth
        val x = if (stacked) (width - size) / 2 else if (leftHand) width - size - px(5) else px(5)
        val y = if (stacked) px(5) else (height - size) / 2
        badge.layout(x, y, x + size, y + size)
        val tx = if (stacked || leftHand) px(5) else x + size + px(12)
        val ty = if (stacked) y + size + px(4) else (height - captions.measuredHeight) / 2
        captions.layout(tx, ty, tx + captions.measuredWidth, ty + captions.measuredHeight)
    }
}

// Use the resolved Android icon when supplied. The fallback marks are vector
// strokes in a 24-unit square and remain distinct without their colour cues.
private class SeatIcon(context: Context, seat: Seat, private val palette: Palette) : ImageView(context) {
    private val reserved = seat.note == "Private"
    private val empty = seat.empty && !reserved
    private val kind = seat.kind.takeUnless { empty || reserved }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.35f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        seat.icon?.let(::bindIcon)
    }

    fun bindIcon(icon: Drawable) {
        if (kind != null) setImageDrawable(icon.constantState?.newDrawable(resources) ?: icon)
    }

    override fun onDraw(canvas: Canvas) {
        pen.style = Paint.Style.FILL
        if (drawable != null) {
            pen.color = palette.paper
            canvas.drawCircle(width / 2f, height / 2f, width / 2f, pen)
            super.onDraw(canvas)
            return
        }
        canvas.save()
        canvas.scale(width / 24f, height / 24f)
        pen.color = when (kind) {
            Kind.CONTACT -> palette.person
            Kind.MEDIA, Kind.PLACE -> palette.media
            Kind.DOCUMENT, Kind.LINK -> palette.document
            Kind.APP, Kind.SHORTCUT, Kind.COLLECTION -> palette.app
            null -> palette.surface
        }
        val radius = when (kind) {
            Kind.CONTACT, Kind.MEDIA, null -> 12f
            Kind.DOCUMENT, Kind.COLLECTION -> 5f
            else -> 8f
        }
        canvas.drawRoundRect(0f, 0f, 24f, 24f, radius, radius, pen)
        pen.style = Paint.Style.STROKE
        pen.color = if (empty) palette.accent else palette.ink
        path.rewind()
        with(canvas) {
            when (kind) {
                null -> if (empty) {
                    drawLine(7f, 12f, 17f, 12f, pen)
                    drawLine(12f, 7f, 12f, 17f, pen)
                } else {
                    drawRoundRect(6.5f, 10f, 17.5f, 18f, 2f, 2f, pen)
                    drawArc(8.5f, 5f, 15.5f, 15f, 180f, 180f, false, pen)
                    drawLine(12f, 13f, 12f, 15f, pen)
                }
                Kind.CONTACT -> {
                    drawCircle(12f, 9f, 3.25f, pen)
                    drawArc(6f, 14f, 18f, 22f, 180f, 180f, false, pen)
                }
                Kind.MEDIA -> {
                    path.moveTo(9f, 6f)
                    path.lineTo(18f, 12f)
                    path.lineTo(9f, 18f)
                    path.close()
                    pen.style = Paint.Style.FILL_AND_STROKE
                }
                Kind.DOCUMENT -> {
                    drawRoundRect(7f, 5f, 17f, 19f, 1.6f, 1.6f, pen)
                    drawLine(10f, 10f, 14f, 10f, pen)
                    drawLine(10f, 13.5f, 13f, 13.5f, pen)
                }
                Kind.PLACE -> {
                    path.moveTo(12f, 19f)
                    path.cubicTo(5f, 13f, 5f, 5f, 12f, 5f)
                    path.cubicTo(19f, 5f, 19f, 13f, 12f, 19f)
                    drawCircle(12f, 10f, 1.8f, pen)
                }
                Kind.LINK -> {
                    rotate(-45f, 12f, 12f)
                    drawRoundRect(4f, 9f, 11f, 15f, 3f, 3f, pen)
                    drawRoundRect(13f, 9f, 20f, 15f, 3f, 3f, pen)
                    drawLine(8f, 12f, 16f, 12f, pen)
                }
                Kind.SHORTCUT -> {
                    path.moveTo(6f, 17f)
                    path.lineTo(6f, 11f)
                    path.lineTo(18f, 11f)
                    path.moveTo(13f, 6f)
                    path.lineTo(18f, 11f)
                    path.lineTo(13f, 16f)
                }
                Kind.COLLECTION -> {
                    drawRoundRect(5f, 9f, 19f, 18f, 2f, 2f, pen)
                    drawLine(7f, 6f, 13f, 6f, pen)
                }
                Kind.APP -> for (x in 9..15 step 6) for (y in 9..15 step 6) {
                    drawCircle(x.toFloat(), y.toFloat(), 2f, pen)
                }
            }
            drawPath(path, pen)
            restore()
        }
    }
}
