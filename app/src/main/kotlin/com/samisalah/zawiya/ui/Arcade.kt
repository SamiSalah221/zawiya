package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import com.samisalah.zawiya.core.t

/** The way into Zawiya: striped doorways, like the ones on buildings from Salah ad-Din's time. Each one is a room. */
@SuppressLint("ViewConstructor")
class Arcade(c: Context, private val doors: List<Door>) : ViewGroup(c) {
    class Door(val name: String, val icon: Int, val color: Int, val dark: Boolean, val room: String, val tap: () -> Unit)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    private val icons = doors.map { c.getDrawable(it.icon)!!.mutate().apply { setTint(if (it.dark) INK else WHITE) } }
    private val cols = 4; private val doorH get() = context.dp(124); private val large = c.big.coerceAtMost(1.6f); private val rowH get() = context.dp(142 + 22 * large)

    init {
        setWillNotDraw(false)
        doors.forEach { q -> addView(View(c).apply { tag = q.room; isClickable = true; isFocusable = true; contentDescription = t(q.name); background = press(); setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); q.tap() } }) }
    }

    private fun col(i: Int) = if (RTL) cols - 1 - i % cols else i % cols
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), rowH * ((doors.size + cols - 1) / cols) - context.dp(10))
    override fun onLayout(ch: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val cw = width / cols
        for (i in 0 until childCount) { val x = col(i) * cw; getChildAt(i).layout(x, i / cols * rowH, x + cw, i / cols * rowH + rowH - context.dp(10)) }
    }

    override fun onDraw(g: Canvas) {
        val cw = width / cols.toFloat(); val dp = context.dp(1).toFloat(); val sp = minOf(resources.displayMetrics.scaledDensity, 1.6f * dp)
        val w = minOf(cw - 6 * dp, 92 * dp); val h = doorH.toFloat(); val stripes = intArrayOf(0xFF56629F.toInt(), 0xFF333C73.toInt())
        // one size for all of them, the largest that the longest name fits in
        p.typeface = MEDIUM; p.textSize = 14f * sp; while (doors.any { p.measureText(t(it.name)) > cw - 4 * dp } && p.textSize > 18) p.textSize -= 1f
        doors.forEachIndexed { i, d ->
            val cx = (col(i) + .5f) * cw; val name = t(d.name); val y = (i / cols) * rowH.toFloat(); val base = y + h
            Niche.door(g, p, path, cx, base, w, h - 2 * dp, 9.5f * dp, 13.6f * dp, stripes[0], stripes[1], d.color, dp)
            val s = (15 * dp).toInt(); val iy = (base - 38 * dp).toInt(); icons[i].setBounds(cx.toInt() - s, iy - s, cx.toInt() + s, iy + s); icons[i].draw(g)
            p.color = WHITE; p.textAlign = Paint.Align.CENTER
            g.drawText(name, cx, base + 21 * large * dp, p)
        }
    }
}
