package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Home
import com.samisalah.zawiya.core.Yard
import kotlin.math.cos
import kotlin.math.sin

/**
 * The place the first screen opens on: the sky with the sun’s path, the dome, the wall with its doors and the floor. It’s drawn
 * in a space 390 wide and scaled to the screen. The doors and what is written on the sky are real views on top of the drawing.
 * Right to left, the whole place is mirrored, and the calligraphy isn’t. Nothing in it moves by itself.
 */
@SuppressLint("ViewConstructor")
internal class Courtyard(c: Context, private val yard: Yard, private val night: Boolean, private val words: View, val big: TextView, val quiet: TextView, doors: List<Door>,
    private val word: String, private val tap: (Door) -> Unit) : ViewGroup(c) {
    /** Where the sun or the moon is, or null when the times can’t say, and then the path is drawn without it. */
    var sky: Home.Sky? = null; set(v) { if (field != v) { field = v; invalidate() } }
    /** How tall the picture and the door names may be together. */
    var room = 0

    /** Where each door stands in the drawing, its left side, its width, and how much of the wall it takes. */
    private class Way(val door: Door, val x: Float, val w: Float, val tall: Float, val hitX: Float, val hitW: Float, val size: Float, val name: TextView) { var box = Home.Box(0f, 0f) }

    private val ways: List<Way> = doors.map { d ->
        val name = object : TextView(c) {
            override fun onInitializeAccessibilityNodeInfo(i: AccessibilityNodeInfo) { super.onInitializeAccessibilityNodeInfo(i); i.className = "android.widget.Button" }
        }.apply {
            id = View.generateViewId()
            text = tr(when (d) { Door.DAY -> "My day"; Door.PRAY -> "Pray"; Door.PHONE -> "My phone" }); contentDescription = text
            typeface = BOLD; maxLines = 1; setTextColor(Colors.ON_FLOOR); gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            minWidth = context.dp(48); minHeight = context.dp(48); setPadding(context.dp(2), 0, context.dp(2), context.dp(8))
            isClickable = true; isFocusable = true; background = press(Colors.ON_FLOOR)
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); tap(d) }
        }
        when (d) {
            Door.DAY -> Way(d, 26f, 82f, .66f, 2f, 130f, 19f, name)
            Door.PRAY -> Way(d, 133f, 124f, .84f, 133f, 124f, 22f, name)
            Door.PHONE -> Way(d, 282f, 82f, .66f, 258f, 130f, 19f, name)
        }
    }

    /** The doors in the order they’re read. */
    val buttons: List<View> get() = ways.map { it.name }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()
    /** How the last measure came out. */
    var placed = Home.Fit(0f, 0f, 0f, true, 0f, 0f); private set
    private var names = 0
    private var built: Pair<Int, Home.Fit>? = null

    init {
        setWillNotDraw(false)
        addView(words)
        ways.forEach { addView(it.name) }
    }

    /** How wide the drawing’s own 390 is, in pixels. A wide or short window has wall to both sides of it. */
    var across = 0f; private set
    private val s get() = across / 390f
    private val side get() = (width - across) / 2

    /** [t]’s words as they’d be laid out at [size] pixels, [wide] pixels across. Measuring this way changes nothing on the screen. */
    private fun laid(t: TextView, size: Float, wide: Int): StaticLayout =
        StaticLayout.Builder.obtain(t.text, 0, t.text.length, TextPaint(t.paint).apply { textSize = size }, wide).setLineSpacing(0f, t.lineSpacingMultiplier)
            .setIncludePad(t.includeFontPadding).setUseLineSpacingFromFallbacks(true).build()

    /** The lines of a text, each measured at a size of 100 pixels. */
    private fun lines(t: TextView): List<Home.Line> {
        val x = laid(t, 100f, 100_000)
        val tall = x.height / (100f * maxOf(1, x.lineCount))
        return List(x.lineCount) { Home.Line(x.getLineWidth(it) / 100f * 1.02f, tall) }
    }

    /** Each door’s name on one line, under its door where it can be. */
    private fun name(width: Int, s: Float) {
        val dp = resources.displayMetrics.density
        val unit = dp * context.big
        // side by side in the order the doors stand in, which isn’t the order they’re read in
        val stand = ways.sortedBy { it.hitX }
        val wide = stand.map { it.name.paint.textSize.let { size -> it.name.paint.measureText(it.name.text.toString()) / size } }
        val all = Home.names(width.toFloat(), wide, stand.map { it.size * minOf(1f, s / dp) * unit }, stand.map { Home.Box(it.hitX * s, it.hitW * s) }, context.dp(8).toFloat(), 18f * unit)
        stand.forEachIndexed { i, x -> x.name.setTextSize(TypedValue.COMPLEX_UNIT_PX, all.sizes[i]); x.box = all.boxes[i] }
    }

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w); val dp = resources.displayMetrics.density
        across = Home.drawn(width / dp, room / dp, 34f) * dp
        val s = this.s
        name(across.toInt(), s)
        names = context.dp(34)
        ways.forEach { x ->
            x.name.measure(MeasureSpec.makeMeasureSpec(x.box.w.toInt(), MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED)
            names = maxOf(names, x.name.lineHeight + context.dp(12))
        }
        val scale = context.big
        val most = 37f * minOf(1f, across / dp / 390f) * scale; val mostQuiet = 16f * scale
        val wrapped = (370f * s).toInt()
        val plain = (laid(big, most * dp, wrapped).height + laid(quiet, mostQuiet * dp, wrapped).height) / dp + 4f
        placed = Home.fit(across / dp, room / dp, names / dp, scale >= 1.5f, lines(big), lines(quiet).first(), plain, most, mostQuiet, scale)
        big.setTextSize(TypedValue.COMPLEX_UNIT_PX, placed.big * dp); quiet.setTextSize(TypedValue.COMPLEX_UNIT_PX, placed.quiet * dp)
        words.measure(MeasureSpec.makeMeasureSpec(if (placed.full) across.toInt() else wrapped, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED)
        val tall = ((placed.top + placed.wall) * dp).toInt() + names
        ways.forEach { x ->
            val top = (placed.top + placed.wall * (1 - x.tall)) * dp - 15 * s
            x.name.measure(MeasureSpec.makeMeasureSpec(x.box.w.toInt(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(tall - top.toInt(), MeasureSpec.EXACTLY))
        }
        setMeasuredDimension(width, tall)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val key = (r - l) to placed
        if (key != built) { build(); built = key }
        val at = ((r - l) - words.measuredWidth) / 2; val y = context.dp(placed.words)
        words.layout(at, y, at + words.measuredWidth, y + words.measuredHeight)
        ways.forEach { x ->
            val left = (side + if (RTL) across - x.box.x - x.box.w else x.box.x).toInt()
            x.name.layout(left, b - t - x.name.measuredHeight, left + x.name.measuredWidth, b - t)
        }
    }

    // built once for each size, so drawing makes nothing
    private class Shape(val path: Path, val color: Int)
    private val behind = ArrayList<Shape>(); private val doorways = ArrayList<Shape>(); private val front = ArrayList<Shape>()
    private val moon = Path()
    private var air: Shader? = null

    private fun shape(to: ArrayList<Shape>, color: Int, draw: Path.() -> Unit) { to += Shape(Path().apply(draw), color) }

    /** An arch standing at [x] on [base], with its point [h] above. All in pixels. */
    private fun arch(to: ArrayList<Shape>, color: Int, x: Float, base: Float, w: Float, h: Float) = shape(to, color) {
        val t = base - h
        moveTo(x, base); lineTo(x, t + h * .46f)
        cubicTo(x, t + h * .24f, x + w * .27f, t + h * .16f, x + w / 2, t)
        cubicTo(x + w * .73f, t + h * .16f, x + w, t + h * .24f, x + w, t + h * .46f)
        lineTo(x + w, base); close()
    }

    private fun build() {
        val s = this.s; val dp = resources.displayMetrics.density
        val top = placed.top * dp; val wall = placed.wall * dp; val base = top + wall
        // how much the drawing is squeezed from its own height
        val k = wall / (212f * s)
        air = LinearGradient(0f, 0f, 0f, top + 40 * s, yard.skyTop, yard.skyLow, Shader.TileMode.CLAMP)
        behind.clear(); doorways.clear(); front.clear()
        if (placed.full) dome(s, top + 34 * s)
        for (x in ways) {
            val h = wall * x.tall
            arch(doorways, yard.trim, (x.x - 9) * s, base, (x.w + 18) * s, h + 15 * s)
            arch(doorways, yard.jamb, x.x * s, base, x.w * s, h)
            arch(doorways, when (x.door) { Door.DAY -> yard.dayDoor; Door.PRAY -> yard.glow; Door.PHONE -> yard.phoneDoor }, (x.x + x.w * .1f) * s, base, x.w * .9f * s, h - 8 * s)
        }
        shape(front, yard.hill) {
            if (day) {
                moveTo(34 * s, base); lineTo(34 * s, base - 26 * k * s)
                cubicTo(52 * s, base - 36 * k * s, 84 * s, base - 34 * k * s, 108 * s, base - 25 * k * s); lineTo(108 * s, base)
            } else {
                moveTo(0f, base); lineTo(0f, base - 20 * k * s); cubicTo(30 * s, base - 34 * k * s, 84 * s, base - 32 * k * s, 112 * s, base)
            }
            close()
        }
        // the shaded side of the moon, around the moon’s middle
        moon.reset(); moon.moveTo(4 * s, -13.5f * s)
        moon.arcTo(-10 * s, -14 * s, 18 * s, 14 * s, -73f, 146f, false)
        moon.arcTo(-17 * s, -18 * s, 19 * s, 18 * s, 48f, -96f, false)
        moon.close()
    }

    private val day get() = ways.any { it.door == Door.DAY }

    private fun draw(g: Canvas, all: List<Shape>) { p.style = Paint.Style.FILL; for (x in all) { p.color = x.color; g.drawPath(x.path, p) } }
    private fun circle(g: Canvas, x: Float, y: Float, r: Float, color: Int) { p.style = Paint.Style.FILL; p.color = color; g.drawCircle(x, y, r, p) }
    private fun block(g: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, round: Float = 0f) { p.style = Paint.Style.FILL; p.color = color; g.drawRoundRect(l, t, r, b, round, round, p) }

    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val s = this.s; val dp = resources.displayMetrics.density
        val top = placed.top * dp; val wall = placed.wall * dp; val base = top + wall
        val k = wall / (212f * s)
        p.shader = air; p.style = Paint.Style.FILL
        g.drawRect(0f, 0f, w, base, p); p.shader = null
        // the 390 of the drawing stands in the middle, and mirrors there
        fun middle() { g.save(); if (RTL) g.scale(-1f, 1f, w / 2, 0f); g.translate(side, 0f) }
        middle()
        if (night) for ((x, y) in STARS) if (y * s < top) circle(g, x * s, y * s, 1.8f * s, Colors.ON_FLOOR)
        if (placed.full) {
            draw(g, behind)
            block(g, 193.5f * s, top - 62 * s, 196.5f * s, top - 46 * s, yard.domeShade)
            path(g, s, top)
        }
        g.restore()

        // the wall runs to both edges, over the foot of the dome
        block(g, 0f, top, w, base, yard.wall)
        block(g, 0f, top, w, top + 8 * s, yard.trim)
        middle()
        draw(g, doorways)
        // the garden is in front of My day, and stands larger on its own where there is no door for it
        draw(g, front)
        if (day) tree(g, 72 * s, base - 18 * k * s, .8f * k * s) else tree(g, 62 * s, base - 22 * k * s, 1.25f * k * s)
        if (ways.any { it.door == Door.PHONE }) phone(g, 327 * s, base - 6 * k * s, k * s)

        g.restore()
        block(g, 0f, base, w, height.toFloat(), yard.floor)
        block(g, 0f, base, w, base + 7 * s, yard.edge)

        val pray = ways.firstOrNull { it.door == Door.PRAY } ?: return
        p.style = Paint.Style.FILL; p.color = yard.letters
        Khatt.draw(g, word, side + (pray.x + pray.w / 2) * s, base - 54 * k * s, 96 * s, 54 * k * s, p)
    }

    private fun dome(s: Float, b: Float) {
        fun x(u: Float) = u * s
        fun y(u: Float) = b - u * s
        shape(behind, yard.dome) {
            moveTo(x(126f), y(0f)); cubicTo(x(126f), y(54f), x(160f), y(62f), x(195f), y(82f))
            cubicTo(x(230f), y(62f), x(264f), y(54f), x(264f), y(0f)); close()
        }
        shape(behind, yard.domeShade) {
            moveTo(x(195f), y(82f)); cubicTo(x(230f), y(62f), x(264f), y(54f), x(264f), y(0f)); lineTo(x(212f), y(0f))
            cubicTo(x(212f), y(44f), x(208f), y(64f), x(195f), y(82f)); close()
        }
    }

    private fun path(g: Canvas, s: Float, top: Float) {
        val cx = 195 * s; val cy = top - 2 * s; val rx = 169 * s; val ry = cy - 74 * top / 288f
        oval.set(cx - rx, cy - ry, cx + rx, cy + ry)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 4 * s; p.color = yard.path; g.drawArc(oval, 180f, 180f, false, p)
        val x = sky ?: return
        p.color = yard.past; g.drawArc(oval, 180f, 180f * x.at, false, p)
        // left to right along the path, from 0 to 1
        fun across(t: Float) = cx + rx * cos(Math.PI * (1 - t)).toFloat()
        fun up(t: Float) = cy - ry * sin(Math.PI * (1 - t)).toFloat()
        for (i in x.points.indices) {
            val t = x.points[i]; val u = across(t); val v = up(t)
            if (i == x.next) {
                circle(g, u, v, 9 * s, yard.orb); p.style = Paint.Style.STROKE; p.color = yard.past; p.strokeWidth = 3 * s; g.drawCircle(u, v, 9 * s, p)
            } else circle(g, u, v, 4.5f * s, if (t < x.at) yard.past else yard.path)
        }
        val u = across(x.at); val v = up(x.at)
        if (x.moon) {
            circle(g, u, v, 14 * s, yard.orb)
            g.save(); g.translate(u, v); p.style = Paint.Style.FILL; p.color = Colors.MOON_SHADE; g.drawPath(moon, p); g.restore()
        } else {
            circle(g, u, v, 22 * s, Colors.SUN_HALO)
            circle(g, u, v, 14 * s, yard.orb)
        }
    }

    private fun tree(g: Canvas, x: Float, base: Float, s: Float) {
        block(g, x - 2.5f * s, base - 40 * s, x + 2.5f * s, base, Colors.TRUNK)
        circle(g, x, base - 52 * s, 22 * s, Colors.LEAF)
        circle(g, x - 15 * s, base - 39 * s, 14 * s, Colors.LEAF)
        circle(g, x + 15 * s, base - 40 * s, 15 * s, Colors.LEAF_DARK)
    }

    private fun phone(g: Canvas, x: Float, base: Float, s: Float) {
        block(g, x - 14 * s, base - 58 * s, x + 14 * s, base - 8 * s, Colors.HANDSET, 5 * s)
        block(g, x - 10.5f * s, base - 53 * s, x + 10.5f * s, base - 14 * s, if (night) Colors.HANDSET_NIGHT else Colors.HANDSET_DAY, 2.5f * s)
        block(g, x - 22 * s, base - 8 * s, x + 22 * s, base, Colors.HANDSET_STAND)
    }

    private companion object {
        val STARS = listOf(44f to 96f, 150f to 26f, 262f to 44f, 318f to 84f, 352f to 40f, 28f to 150f, 366f to 170f, 74f to 214f, 330f to 232f)
    }
}
