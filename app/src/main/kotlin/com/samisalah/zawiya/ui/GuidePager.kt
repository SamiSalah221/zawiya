package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/** One thing on a guide screen. */
internal sealed class Bit {
    /** A picture, which shrinks to leave room for what comes with it. */
    class Art(val make: () -> View) : Bit()
    /** Words. They're cut between words only when one screen can't hold them. [top] is the space above, and [head] is the
     * name of the step, which stays with its picture. */
    class Words(val text: String, val top: Int, val head: Boolean = false, val make: (String) -> TextView) : Bit()
}

/**
 * Lays what's on a step out in as many short screens as it takes, measured with the real letters, so nothing ever needs scrolling.
 * Things in one group stay on one screen when they fit on one.
 */
@SuppressLint("ViewConstructor")
internal class GuidePager(c: Context, private val ink: Ink) : ViewGroup(c) {
    private var groups: List<List<Bit>> = emptyList()
    private var made = 0 to 0
    var pages: List<List<View>> = emptyList(); private set
    private val tops = HashMap<View, Int>()
    var page = 0
    /** Told which screen it settled on, once it knows how many there are. */
    var settled: (Int) -> Unit = {}
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val foot = c.dp(14)

    init { setWillNotDraw(false); isClickable = true; isFocusable = false }

    fun show(g: List<List<Bit>>, at: Int) { groups = g; page = at; made = 0 to 0; requestLayout(); invalidate() }

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w); val height = MeasureSpec.getSize(h)
        setMeasuredDimension(width, height)
        if (made != width to height) { made = width to height; lay(width - paddingLeft - paddingRight, height - paddingTop - paddingBottom - foot) }
    }

    private fun measure(v: View, width: Int, height: Int? = null) = v.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
        if (height == null) MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED) else MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))

    private fun add(v: View, top: Int) { tops[v] = context.dp(top); addViewInLayout(v, -1, v.layoutParams ?: LayoutParams(FILL, WRAP), true) }

    /** A text as one view, or as several when it's taller than the screen. */
    private fun words(b: Bit.Words, width: Int, room: Int): List<View> {
        fun view(s: String) = b.make(s).also { measure(it, width) }
        val whole = view(b.text)
        if (whole.measuredHeight <= room) return listOf(whole)
        val all = b.text.split(' '); val out = ArrayList<View>(); var from = 0
        while (from < all.size) {
            // the most words from here that still fit
            var low = from + 1; var high = all.size
            while (low < high) { val mid = (low + high + 1) / 2; if (view(all.subList(from, mid).joinToString(" ")).measuredHeight <= room) low = mid else high = mid - 1 }
            val part = view(all.subList(from, low).joinToString(" "))
            // one word wider than the screen is tall gets smaller letters, down to the smallest anyone is asked to read
            val least = 13.5f * resources.displayMetrics.scaledDensity
            while (part.measuredHeight > room && part.textSize > least) { part.setTextSize(TypedValue.COMPLEX_UNIT_PX, part.textSize * .9f); measure(part, width) }
            out += part; from = low
        }
        return out
    }

    private fun lay(width: Int, room: Int) {
        removeAllViewsInLayout(); tops.clear()
        val out = ArrayList<List<View>>(); var now = ArrayList<View>(); var used = 0; var art: View? = null
        fun turn() { if (now.isNotEmpty()) out += now; now = ArrayList(); used = 0 }
        val most = context.dp(200); val least = context.dp(96)
        for ((i, group) in groups.withIndex()) {
            val first = group.firstOrNull() ?: continue
            if (first is Bit.Art) {
                turn()
                // as tall as leaves room for the next two things under it, when that's still worth looking at
                fun tall(l: List<Bit>) = l.sumOf { b -> if (b is Bit.Words) context.dp(b.top) + b.make(b.text).also { measure(it, width) }.measuredHeight else 0 }
                val next = groups.drop(i + 1).take(2).flatten()
                // with large letters it leaves room for the name alone, so a picture never comes without saying what it is
                val named = next.take(next.indexOfFirst { it is Bit.Words && it.head } + 1)
                val high = listOf(next, named).map { room - tall(it) }.firstOrNull { it >= least }.let { minOf(most, it ?: room) }
                art = first.make(); add(art, 0); measure(art, width, high); now.add(art); used = high
                continue
            }
            val views = group.filterIsInstance<Bit.Words>().flatMap { b -> words(b, width, room).map { v -> add(v, b.top); v } }
            fun high(v: View) = v.measuredHeight + tops.getValue(v)
            val all = views.sumOf { high(it) }
            if (all <= room) {
                var rest = views
                if (used + all > room) {
                    if ((group.first() as? Bit.Words)?.head == true && art != null && art in now && used + high(views[0]) <= room) { now.add(views[0]); rest = views.drop(1) }
                    turn()
                }
                for (v in rest) { now.add(v); used += high(v) }
            } else for (v in views) {
                if (used + high(v) > room) turn()
                now.add(v); used += if (now.size == 1) v.measuredHeight else high(v)
            }
        }
        turn()
        // whatever the words leave, the picture takes
        for (p in out) {
            val picture = p.firstOrNull()?.takeIf { it === art } ?: continue
            val spare = room - p.withIndex().sumOf { (i, v) -> v.measuredHeight + if (i == 0) 0 else tops.getValue(v) }
            if (spare > 0) measure(picture, width, picture.measuredHeight + spare)
        }
        pages = out
        page = page.coerceIn(0, (out.size - 1).coerceAtLeast(0))
        settled(page)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l - paddingLeft - paddingRight
        val here = pages.getOrNull(page).orEmpty()
        for (i in 0 until childCount) { val v = getChildAt(i); v.visibility = if (v in here) VISIBLE else INVISIBLE; if (v !in here) v.layout(0, 0, 0, 0) }
        var y = paddingTop
        for ((i, v) in here.withIndex()) {
            if (i > 0) y += tops[v] ?: 0
            if (v.measuredWidth != width) measure(v, width, v.measuredHeight)
            v.layout(paddingLeft, y, paddingLeft + width, y + v.measuredHeight); y += v.measuredHeight
        }
    }

    fun turnTo(n: Int) { page = n.coerceIn(0, (pages.size - 1).coerceAtLeast(0)); requestLayout(); invalidate(); settled(page) }

    /** A dot for each short screen of this step, so it's plain there is more. */
    override fun onDraw(g: Canvas) {
        if (pages.size < 2) return
        val gap = context.dp(12).toFloat(); val start = width / 2f - gap * (pages.size - 1) / 2; val y = height - foot / 2f
        for (i in pages.indices) {
            dot.color = if (i == page) ink.gold else ink.edge
            g.drawCircle(start + gap * if (RTL) pages.size - 1 - i else i, y, context.dp(if (i == page) 4 else 3).toFloat(), dot)
        }
    }
}
