package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.t

/** The bar at the bottom: two places, a doorway for adding, two places. [places] are each a tab, its name and its picture. */
@SuppressLint("ViewConstructor")
class BottomBar(private val a: Activity, places: List<Triple<String, String, Pic>>, go: (String) -> Unit, add: () -> Unit) : FrameLayout(a) {
    private class Cell(val whole: LinearLayout, val square: View, val name: TextView)
    private val cells = LinkedHashMap<String, Cell>()
    private val row = a.row { gravity = Gravity.TOP }
    /** One half on each side of the doorway, so it stands in the middle whichever places are there. */
    private val halves = List(2) { a.row { gravity = Gravity.TOP } }
    private val gap = View(a)
    private val door: View = PlusDoor(a)
    private val p = Paint()
    private var ground = 0
    private var line = 0
    private var on = ""

    /** The doorway stands this far above the bar. */
    val rise = a.dp(18)

    init {
        clipChildren = false; clipToPadding = false; setWillNotDraw(false)
        addView(row, LayoutParams(FILL, WRAP).apply { topMargin = rise + a.dp(1) })
        places.forEachIndexed { i, (id, name, pic) ->
            val square = a.row {
                gravity = Gravity.CENTER
                put(ImageView(a).apply { setImageResource(pic.res); scaleType = ImageView.ScaleType.FIT_CENTER; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, 0, a.dp(32), a.dp(32))
                background = GradientDrawable().apply { setColor(pic.color); cornerRadius = a.dp(12).toFloat() }
            }
            val label = a.label(name, 13.5f, Night.soft) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; maxLines = 2; includeFontPadding = false }
            val whole = a.col {
                gravity = Gravity.CENTER_HORIZONTAL; pad(a.dp(1), a.dp(5), a.dp(1), a.dp(7)); minimumHeight = a.dp(64)
                isClickable = true; isFocusable = true; contentDescription = t(name); tag = "tab:$id"
                put(square, 0, a.dp(40), a.dp(40)); put(label, 4)
                setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); go(id) }
            }
            cells[id] = Cell(whole, square, label)
            halves[if (i < 2) 0 else 1].put(whole, 0, 0, WRAP, 1f)
        }
        row.put(halves[0], 0, 0, WRAP, 1f); row.put(gap, 0, a.dp(66), 1); row.put(halves[1], 0, 0, WRAP, 1f)
        addView(door.apply { isClickable = true; isFocusable = true; contentDescription = t("Add"); tag = "tab:add"; setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); add() } }, LayoutParams(a.dp(58), a.dp(66), Gravity.CENTER_HORIZONTAL))
    }

    /** A place or the doorway that has nothing behind it for this person steps out of the way. */
    fun only(without: Set<String>, plus: Boolean) {
        cells.forEach { (id, c) -> c.whole.visibility = if (id in without) View.GONE else View.VISIBLE }
        gap.visibility = if (plus) View.VISIBLE else View.GONE; door.visibility = gap.visibility
    }

    /** The page’s colors, and which place is on. */
    fun mark(id: String, ink: Ink) {
        on = id; ground = ink.panel; line = ink.line
        cells.forEach { (k, c) ->
            val here = k == id
            c.name.setTextColor(if (here) ink.text else ink.soft); c.name.typeface = if (here) BOLD else TEXT; c.whole.isSelected = here
            (c.square.background as GradientDrawable).setStroke(if (here) a.dp(3) else 0, Hours.GOLD)
            c.whole.background = press(ink.text)
        }
        invalidate()
    }

    /**
     * One size for all four names: as large as they asked for, as long as the names on each side still fit there, and never under 13.5.
     * A long name gets a wider place than a short one beside it, so no word is ever broken in two.
     */
    override fun onMeasure(w: Int, h: Int) {
        val plus = door.visibility == View.VISIBLE
        val sides = listOf(cells.values.take(2), cells.values.drop(2)).map { side -> side.filter { it.whole.visibility == View.VISIBLE } }
        val whole = MeasureSpec.getSize(w) - paddingLeft - paddingRight
        val floor = a.dp(13.5f).toFloat(); val tight = a.dp(4); val touch = a.dp(48).toFloat()
        val paint = Paint().apply { typeface = BOLD }
        fun need(c: Cell, size: Float): Float { paint.textSize = size; return maxOf(touch, paint.measureText(c.name.text.toString()) + tight) }
        // without the doorway the four share the bar evenly, however many are on each side
        val count = sides.sumOf { it.size }.coerceAtLeast(1)
        sides.forEachIndexed { i, side -> (halves[i].layoutParams as LinearLayout.LayoutParams).weight = if (plus) 1f else side.size.toFloat(); halves[i].visibility = if (side.isEmpty()) View.GONE else View.VISIBLE }
        val rooms = sides.map { side -> if (plus) (whole - a.dp(66)) / 2f else whole * side.size / count.toFloat() }
        var size = maxOf(floor, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13.5f, resources.displayMetrics))
        while (size > floor && sides.indices.any { i -> sides[i].sumOf { need(it, size).toDouble() } > rooms[i] }) size -= 1f
        size = maxOf(size, floor)
        sides.forEachIndexed { i, side ->
            // what's left over is shared out evenly
            val spare = ((rooms[i] - side.sumOf { need(it, size).toDouble() }) / side.size.coerceAtLeast(1)).toFloat().coerceAtLeast(0f)
            val total = side.sumOf { need(it, size).toDouble() }.toFloat()
            // the narrowest phones and the longest names: the letters move a little closer
            val squeeze = if (total > rooms[i] && total > 0) (rooms[i] / total).coerceIn(.88f, 1f) else 1f
            side.forEach {
                (it.whole.layoutParams as LinearLayout.LayoutParams).weight = need(it, size) + spare
                if (it.name.textSize != size) it.name.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
                if (it.name.textScaleX != squeeze) it.name.textScaleX = squeeze
            }
        }
        super.onMeasure(w, h)
    }

    override fun onDraw(g: Canvas) {
        p.color = ground; g.drawRect(0f, rise.toFloat(), width.toFloat(), height.toFloat(), p)
        p.color = line; g.drawRect(0f, rise.toFloat(), width.toFloat(), rise + a.dp(1).toFloat(), p)
    }

    /** A doorway to add something. */
    private class PlusDoor(c: Context) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        override fun onDraw(g: Canvas) {
            val w = width.toFloat(); val h = height.toFloat(); val dp = context.dp(1).toFloat()
            p.style = Paint.Style.FILL
            p.color = 0xFFE9B04A.toInt(); Niche.path(path, w / 2, h - dp, w - 2 * dp, h - 2 * dp); g.drawPath(path, p)
            p.color = Hours.GOLD; Niche.path(path, w / 2, h - 6 * dp, w - 14 * dp, h - 15 * dp); g.drawPath(path, p)
            p.style = Paint.Style.STROKE; p.color = Hours.INK; p.strokeWidth = 2.6f * dp; p.strokeCap = Paint.Cap.ROUND
            val k = w * .15f; val y = h * .62f
            g.drawLine(w / 2 - k, y, w / 2 + k, y, p); g.drawLine(w / 2, y - k, w / 2, y + k, p)
        }
    }
}
