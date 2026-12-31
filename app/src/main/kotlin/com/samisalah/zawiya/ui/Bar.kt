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
            if (i == 2) row.put(gap, 0, a.dp(66), 1)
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
            row.put(whole, 0, 0, WRAP, 1f)
        }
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

    /** One size for all four names: as large as they asked for, as long as the longest still fits its place, and never under 13.5. */
    override fun onMeasure(w: Int, h: Int) {
        val shown = cells.values.filter { it.whole.visibility == View.VISIBLE }
        if (shown.isNotEmpty()) {
            val room = (MeasureSpec.getSize(w) - paddingLeft - paddingRight - if (door.visibility == View.VISIBLE) a.dp(66) else 0) / shown.size - a.dp(2)
            val floor = a.dp(13.5f).toFloat()
            var size = maxOf(floor, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13.5f, resources.displayMetrics))
            val paint = Paint().apply { typeface = BOLD }
            while (size > floor && shown.any { paint.textSize = size; paint.measureText(it.name.text.toString()) > room }) size -= 1f
            shown.forEach { if (it.name.textSize != maxOf(size, floor)) it.name.setTextSize(TypedValue.COMPLEX_UNIT_PX, maxOf(size, floor)) }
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
