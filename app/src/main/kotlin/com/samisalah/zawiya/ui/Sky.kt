package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.t
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
    (Color.red(a) + (Color.red(b) - Color.red(a)) * t).roundToInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * t).roundToInt(),
    (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).roundToInt())

/** The sky at one prayer: its tiles, the dark they sit on, and the light the calligraphy is written in. */
class Sky(val base: Int, val dark: Int, val light: Int)
private val SKIES = mapOf(
    "fajr" to Sky(0xFF3B5190.toInt(), 0xFF141E42.toInt(), 0xFFDCE6FF.toInt()),
    "dhuhr" to Sky(0xFF2F7FB5.toInt(), 0xFF0F344E.toInt(), 0xFFFFF3C9.toInt()),
    "asr" to Sky(0xFFE3A93C.toInt(), 0xFF47300A.toInt(), 0xFFFFE3A3.toInt()),
    "maghrib" to Sky(0xFFD9653D.toInt(), 0xFF4A1E33.toInt(), 0xFFFFD98A.toInt()),
    "isha" to Sky(0xFF3A4384.toInt(), 0xFF12163A.toInt(), 0xFFC9D1EE.toInt()))
fun sky(prayer: String): Sky = SKIES.getValue(prayer)
fun Sky.ink() = Ink(dark, mix(dark, WHITE, .1f), WHITE, mix(light, WHITE, .35f).let { mix(dark, it, .86f) }, mix(dark, WHITE, .22f), mix(dark, light, .75f), light, INK, light)

/** The eight parts of a kept day, each with its own color of sky, bright enough for a night background. */
val POINTS = listOf("Fajr" to 0xFF6C82C4.toInt(), "Quran" to 0xFFBFDDED.toInt(), "Dhuhr" to 0xFF2F7FB5.toInt(), "Work" to 0xFF7DBDE0.toInt(),
    "Asr" to 0xFFF2BC55.toInt(), "Maghrib" to 0xFFE57B52.toInt(), "Family" to 0xFFB8577A.toInt(), "Isha" to 0xFF8E9BE0.toInt())

/** The eight pointed star. */
object Star {
    private fun x(c: Float, r: Float, deg: Float) = c + r * cos((deg - 90) * PI / 180).toFloat()
    private fun y(c: Float, r: Float, deg: Float) = c + r * sin((deg - 90) * PI / 180).toFloat()

    fun whole(p: Path, cx: Float, cy: Float, r: Float) {
        p.rewind()
        for (k in 0 until 16) { val q = if (k % 2 == 0) r else r * .765f; val a = k * 22.5f; if (k == 0) p.moveTo(x(cx, q, a), y(cy, q, a)) else p.lineTo(x(cx, q, a), y(cy, q, a)) }
        p.close()
    }

    /** One of its eight pieces, from an open middle [inner] out to a point. [k] is how far it reaches, 0 to 1. */
    fun piece(p: Path, cx: Float, cy: Float, r: Float, i: Int, inner: Float, k: Float = 1f) {
        val a = i * 45f; val r2 = r * inner; fun f(q: Float) = r2 + (q - r2) * k
        p.rewind()
        p.moveTo(x(cx, r2, a - 22.5f), y(cy, r2, a - 22.5f)); p.lineTo(x(cx, f(r * .765f), a - 22.5f), y(cy, f(r * .765f), a - 22.5f))
        p.lineTo(x(cx, f(r), a), y(cy, f(r), a)); p.lineTo(x(cx, f(r * .765f), a + 22.5f), y(cy, f(r * .765f), a + 22.5f))
        p.lineTo(x(cx, r2, a + 22.5f), y(cy, r2, a + 22.5f)); p.close()
    }

    fun at(c: Float, r: Float, i: Int, horizontal: Boolean) = if (horizontal) x(c, r, i * 45f) else y(c, r, i * 45f)
}

/** A pointed arch, the shape builders set over doors, niches and corners. Light comes from the upper left. */
object Niche {
    /** Stands on [base], [w] wide, with its point [h] above. */
    fun path(p: Path, cx: Float, base: Float, w: Float, h: Float, k: Float = .86f) {
        val r = w * k; val rise = kotlin.math.sqrt(r * r - (r - w / 2) * (r - w / 2)); val f = if (rise > h) h / rise else 1f; val spring = base - (h - rise * f)
        p.reset(); p.moveTo(cx - w / 2, base); p.lineTo(cx - w / 2, spring)
        val top = kotlin.math.acos((r - w / 2) / r)
        for (i in 1..12) { val a = top * i / 12; p.lineTo(cx - w / 2 + r - r * cos(a), spring - r * sin(a) * f) }
        for (i in 11 downTo 0) { val a = top * i / 12; p.lineTo(cx + w / 2 - r + r * cos(a), spring - r * sin(a) * f) }
        p.lineTo(cx + w / 2, base); p.close()
    }

    /** A hollow cut into the wall: its upper left side is in shadow, and light catches the floor of it. */
    fun carve(g: Canvas, p: Paint, q: Path, cx: Float, base: Float, w: Float, h: Float, color: Int, deep: Float = 1f) {
        p.style = Paint.Style.FILL; p.shader = null
        path(q, cx, base, w, h); g.save(); g.clipPath(q)
        p.color = mix(color, Color.BLACK, .42f); g.drawRect(cx - w, base - h * 1.1f, cx + w, base, p)
        path(q, cx + w * .085f * deep, base + h * .02f, w, h * (1 - .075f * deep)); p.color = mix(color, Color.BLACK, .16f); g.drawPath(q, p)
        path(q, cx + w * .15f * deep, base + h * .03f, w, h * (1 - .15f * deep)); p.color = color; g.drawPath(q, p)
        p.color = mix(color, WHITE, .38f); g.drawRect(cx - w, base - h * .035f, cx + w, base, p)
        g.restore()
    }

    /** A doorway framed in banded stone, the way they were built in Aleppo and Damascus. [inside] is what the opening shows. */
    fun door(g: Canvas, p: Paint, q: Path, cx: Float, base: Float, w: Float, h: Float, band: Float, block: Float, a: Int, b: Int, inside: Int, dp: Float) {
        p.style = Paint.Style.FILL; p.shader = null
        // the shadow it throws on the wall
        path(q, cx + 3 * dp, base, w + 2 * dp, h - 3 * dp, .84f); p.color = 0x55000000; g.drawPath(q, p)
        path(q, cx, base, w, h, .84f); g.save(); g.clipPath(q)
        val spring = base - (h - w * .77f); val wedges = 11; var k = 0; var y = spring
        while (y < base) { p.color = if (k % 2 == 0) a else b; g.drawRect(cx - w, y, cx + w, y + block + 1, p); p.color = 0x3D000000; g.drawRect(cx - w, y + block - 1.1f * dp, cx + w, y + block, p); p.color = 0x26FFFFFF; g.drawRect(cx - w, y, cx + w, y + 1.1f * dp, p); y += block; k++ }
        for (n in 0 until wedges) { p.color = if (n % 2 == 1) a else b; g.drawArc(cx - w * 1.2f, spring - w * 1.2f, cx + w * 1.2f, spring + w * 1.2f, 180f + n * 180f / wedges, 180f / wedges + .4f, true, p) }
        p.strokeWidth = 1.1f * dp; for (n in 1 until wedges) { val t = (180 + n * 180f / wedges) * PI / 180; p.color = 0x3D000000; g.drawLine(cx, spring, cx + w * 1.2f * cos(t).toFloat(), spring + w * 1.2f * sin(t).toFloat(), p) }
        // rounded: lit on the left, turning away on the right
        p.shader = android.graphics.LinearGradient(cx - w / 2, 0f, cx + w / 2, 0f, intArrayOf(0x33FFFFFF, 0x00FFFFFF, 0x00000000, 0x55000000), floatArrayOf(0f, .3f, .7f, 1f), android.graphics.Shader.TileMode.CLAMP); g.drawRect(cx - w, base - h, cx + w, base, p); p.shader = null
        g.restore()
        val iw = w - 2 * band; val ih = h - band * 1.45f
        path(q, cx + .8f * dp, base, iw + 3.2f * dp, ih + 2 * dp, .84f); p.color = mix(a, WHITE, .3f); g.drawPath(q, p)
        path(q, cx, base, iw, ih, .84f); g.save(); g.clipPath(q)
        p.color = mix(inside, Color.BLACK, .5f); g.drawRect(cx - w, base - h, cx + w, base, p)
        path(q, cx + iw * .06f, base, iw, ih - iw * .05f, .84f); p.color = mix(inside, Color.BLACK, .22f); g.drawPath(q, p)
        path(q, cx + iw * .11f, base, iw, ih - iw * .1f, .84f); p.shader = android.graphics.LinearGradient(0f, base - ih, 0f, base, mix(inside, Color.BLACK, .12f), inside, android.graphics.Shader.TileMode.CLAMP); g.drawPath(q, p); p.shader = null
        g.restore()
    }
}

/** Sami's own Thuluth from My Qalam Studio: زاوية and the prayer names. */
object Khatt {
    class Word(val path: Path, val w: Float, val h: Float)

    private val words: Map<String, Word> by lazy {
        App.app.assets.open("khatt.txt").bufferedReader().useLines { all -> all.filter { it.isNotBlank() }.associate { l ->
            val (n, b, d) = l.split('|'); val (x, y, w, h) = b.split(' ').map { it.toFloat() }
            n to Word(parse(d).apply { offset(-x, -y) }, w, h)
        } }
    }
    operator fun get(name: String): Word? = words[name]

    /** M, L, C and Z with absolute numbers, which is all the lettering uses. */
    private fun parse(d: String): Path {
        val p = Path(); var i = 0; val n = FloatArray(6)
        while (i < d.length) {
            val c = d[i++]
            if (c == 'Z') { p.close(); continue }
            val need = if (c == 'C') 6 else 2; var got = 0
            while (i < d.length && (d[i] == ' ' || d[i] == '-' || d[i].isDigit())) {
                while (d[i] == ' ') i++
                val s = i; if (d[i] == '-') i++
                while (i < d.length && d[i].isDigit()) i++
                n[got++] = d.substring(s, i).toFloat()
                if (got == need) { got = 0; when (c) { 'M' -> p.moveTo(n[0], n[1]); 'L' -> p.lineTo(n[0], n[1]); else -> p.cubicTo(n[0], n[1], n[2], n[3], n[4], n[5]) } }
            }
        }
        return p
    }

    val ARABIC_NAMES = mapOf("zawiya" to "زاوية", "fajr" to "الفجر", "dhuhr" to "الظهر", "asr" to "العصر", "maghrib" to "المغرب", "isha" to "العشاء", "jumuah" to "الجمعة")

    private val m = Matrix()
    /** Draws a word centred in a box. Words without lettering yet are set in type. */
    fun draw(g: Canvas, name: String, cx: Float, cy: Float, maxW: Float, maxH: Float, p: Paint) {
        val w = this[name]
        if (w == null) {
            val s = ARABIC_NAMES[name] ?: return
            p.typeface = ARABIC; p.textAlign = Paint.Align.CENTER; p.textSize = maxH * .72f
            val over = p.measureText(s) / maxW; if (over > 1) p.textSize /= over
            g.drawText(s, cx, cy - (p.descent() + p.ascent()) / 2, p); return
        }
        val k = minOf(maxW / w.w, maxH / w.h)
        g.save(); m.setTranslate(cx - w.w * k / 2, cy - w.h * k / 2); m.preScale(k, k); g.concat(m); g.drawPath(w.path, p); g.restore()
    }
}

@SuppressLint("ViewConstructor")
class KhattView(c: Context, private val name: String, color: Int, private val hDp: Int, private val maxWDp: Int = 160, /** Keeps the full width, so names line up in a list. */ private val even: Boolean = false) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) {
        val word = Khatt[name]; val hh = context.dp(hDp)
        val ww = if (word == null) hh * 1.5f else hh * word.w / word.h
        setMeasuredDimension(if (even) context.dp(maxWDp) else minOf(ww.roundToInt(), context.dp(maxWDp)), hh)
    }
    override fun onDraw(g: Canvas) = Khatt.draw(g, name, width / 2f, height / 2f, width.toFloat(), height.toFloat(), p)
}

/** A flat band of sky with two columns of tiles down its left side, laid as that part of the day passes. */
class BandTiles(private val c: Context, private val bg: Int, private val tile: Int, private val laid: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    override fun draw(g: Canvas) {
        val b = bounds; g.save(); g.clipRect(b); g.drawColor(bg)
        val cell = c.dp(CELL).toFloat(); val rows = maxOf(1, (b.height() / cell).roundToInt()); val ch = b.height().toFloat() / rows
        p.color = tile; p.strokeWidth = c.dp(1.4f).toFloat()
        for (i in 0 until rows * 2) {
            val x = (i % 2 + .5f) * cell.let { if (RTL) -it else it } + if (RTL) b.right else b.left; val y = b.top + (i / 2 + 1) * ch - c.dp(2.5f)
            if ((i + .5f) / (rows * 2) < laid) Niche.carve(g, p, path, x, y, cell - c.dp(6), ch - c.dp(5), tile)
            else { p.style = Paint.Style.STROKE; p.color = tile; Niche.path(path, x, y, cell - c.dp(6), ch - c.dp(5)); g.drawPath(path, p) }
        }
        g.restore()
    }
    override fun setAlpha(a: Int) = Unit
    override fun setColorFilter(f: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.OPAQUE
    companion object { const val CELL = 44 }
}

/** The top of a closed phone: a wall of carved hollows in the color of the hour. With [word], a doorway stands in the middle for it. */
@SuppressLint("ViewConstructor")
class MosaicHead(c: Context, private val sky: Sky, private val word: String?, private val hDp: Int, private val gone: Int = 0) : View(c) {
    /** Changes every second or so, under the calligraphy. */
    var line: String = ""
        set(v) { if (v != field) { field = v; contentDescription = v; invalidate() } }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    private val shades = listOf(sky.base, mix(sky.base, WHITE, .16f), mix(sky.base, sky.dark, .18f), mix(sky.base, WHITE, .3f), mix(sky.base, WHITE, .07f))

    init { if (word == null) importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), context.dp(hDp))

    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val dp = context.dp(1).toFloat(); val cell = w / 7; val ch = cell * .98f; val rows = (h / ch).toInt() + 1
        g.drawColor(mix(sky.base, sky.dark, .5f)); g.save(); g.clipRect(0f, 0f, w, h)
        // tiers of hollows, each one standing over the gap between two below it
        for (r in 0 until rows) for (x in 0..7) {
            val cx = (x + if (r % 2 == 0) .5f else 0f) * cell; val base = h - (rows - 1 - r) * ch - 2 * dp
            if (gone > 0 && r == rows / 2 && x in 2 until 2 + gone) { p.style = Paint.Style.STROKE; p.color = CORAL; p.strokeWidth = 1.8f * dp; Niche.path(path, cx, base, cell - 8 * dp, ch - 7 * dp); g.drawPath(path, p) }
            else Niche.carve(g, p, path, cx, base, cell - 4 * dp, ch - 4 * dp, shades[((x * 7 + r * 13) xor (x * r)) % 5])
        }
        if (word != null) {
            val dw = minOf(w * .6f, 236 * dp); val dh = h - 14 * dp; val band = 20 * dp; val iw = dw - 2 * band
            Niche.door(g, p, path, w / 2, h, dw, dh, band, 19 * dp, mix(sky.light, WHITE, .1f), mix(sky.base, sky.dark, .12f), sky.dark, dp)
            p.style = Paint.Style.FILL; p.color = sky.light; Khatt.draw(g, word, w / 2, h - dh * .42f, iw * .82f, dh * .32f, p)
            p.color = WHITE; p.typeface = MEDIUM; p.textAlign = Paint.Align.CENTER; p.textSize = resources.displayMetrics.scaledDensity * 17f
            while (p.measureText(line) > iw - 14 * dp && p.textSize > 20) p.textSize -= 1f
            g.drawText(line, w / 2, h - 20 * dp, p)
        }
        g.restore()
    }
}

/** Small star, filled when something is kept. [round] is the plain circle used for tasks. */
@SuppressLint("ViewConstructor")
class TickView(c: Context, private val fill: Int, private val edge: Int, private val on: Boolean, private val round: Boolean = false,
               /** The check itself. The dark look fills with cream and pale gold, where a white one is lost. */ private val mark: Int = if (fill == Skin.DARK.text || fill == Skin.DARK.gold) Skin.DARK.bg else WHITE) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    init {
        isClickable = true; isFocusable = true; isSelected = on
        accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(v: View, i: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(v, i); i.className = "android.widget.CheckBox"; i.isCheckable = true; i.isChecked = on
            }
        }
    }
    override fun onDraw(g: Canvas) {
        val x = width / 2f; val y = height / 2f; val r = context.dp(13).toFloat()
        p.strokeWidth = context.dp(2).toFloat(); p.style = if (on) Paint.Style.FILL else Paint.Style.STROKE; p.color = if (on) fill else edge
        if (round) g.drawCircle(x, y, r - p.strokeWidth / 2, p) else { Star.whole(path, x, y, r); g.drawPath(path, p) }
        if (on && round) {
            p.style = Paint.Style.STROKE; p.color = mark; p.strokeWidth = context.dp(2.4f).toFloat(); p.strokeCap = Paint.Cap.ROUND
            g.drawLine(x - r * .4f, y + r * .05f, x - r * .1f, y + r * .35f, p); g.drawLine(x - r * .1f, y + r * .35f, x + r * .45f, y - r * .32f, p)
        }
    }
}

/** A darker edge for a pale color that would be lost on a light page, or null. */
fun rim(color: Int, page: Int = Night.bg): Int? = if (page == Skin.LIGHT.bg && Colors.contrast(color, page) < 1.5) mix(color, Color.BLACK, .35f) else null

/** An icon in a small doorway. */
@SuppressLint("ViewConstructor")
class DoorIcon(c: Context, icon: Int, private val fill: Int, tint: Int, private val sizeDp: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    private val d: Drawable? = c.getDrawable(icon)?.mutate()?.apply { setTint(tint) }
    private val edge = rim(fill)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) = context.dp(sizeDp).let { setMeasuredDimension((it * .86f).toInt(), it) }
    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val x = w / 2; val lip = h * .055f
        p.style = Paint.Style.FILL; p.color = mix(fill, Color.BLACK, .38f); Niche.path(path, x, h, w, h); g.drawPath(path, p)
        p.color = mix(fill, WHITE, .3f); Niche.path(path, x - lip * .25f, h, w - lip, h - lip * .7f); g.drawPath(path, p)
        p.color = fill; Niche.path(path, x + lip * .15f, h, w - lip * 2, h - lip * 1.9f); g.drawPath(path, p)
        edge?.let { p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(1.5f).toFloat(); p.color = it; Niche.path(path, x, h - p.strokeWidth / 2, w - p.strokeWidth, h - p.strokeWidth); g.drawPath(path, p) }
        val k = (h * .215f).toInt(); val y = (h * .63f).toInt(); d?.setBounds(x.toInt() - k, y - k, x.toInt() + k, y + k); d?.draw(g)
    }
}

/** The last four weeks as stars. A null day is from before he started. */
@SuppressLint("ViewConstructor")
class NightsView(c: Context, private val days: List<Set<Int>?>, private val cols: Int = 7) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Night.bg; strokeWidth = c.dp(1.2f).toFloat() }; private val path = Path()
    init { contentDescription = t("Your last {0} days. {1}.", days.size, Reports.plural(days.count { it?.size == 8 }, "full star")) }
    override fun onMeasure(w: Int, h: Int) { val ww = MeasureSpec.getSize(w); setMeasuredDimension(ww, ((days.size + cols - 1) / cols) * ww / cols) }
    override fun onDraw(g: Canvas) {
        val cell = width / cols.toFloat(); edge.strokeWidth = context.dp(if (cols > 7) .7f else 1.2f).toFloat()
        days.forEachIndexed { d, kept -> for (i in 0 until 8) {
            Star.piece(path, ((if (RTL) cols - 1 - d % cols else d % cols) + .5f) * cell, (d / cols + .5f) * cell, cell * .485f, i, .26f)
            p.color = if (kept == null) mix(Night.bg, Night.edge, .18f) else if (i in kept) POINTS[i].second else mix(Night.bg, Night.edge, .38f)
            g.drawPath(path, p); g.drawPath(path, edge)
            if (kept != null && i in kept) rim(p.color)?.let { p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(1).toFloat(); p.color = it; g.drawPath(path, p); p.style = Paint.Style.FILL }
        } }
    }
}

/** Where the day went. Each point is a part of the day, and it reaches further the more time the phone took. */
@SuppressLint("ViewConstructor")
class PhoneStar(c: Context, private val names: List<String>, private val secs: List<Int>, private val hot: Set<Int>) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    init { contentDescription = names.indices.filter { secs[it] >= 60 }.joinToString(t(". ")) { t("{0}, {1}", names[it], Reports.dur(secs[it])) }.ifEmpty { t("No time on the phone yet") } }
    override fun onMeasure(w: Int, h: Int) { val ww = MeasureSpec.getSize(w); setMeasuredDimension(ww, (ww * .98f).toInt()) }
    override fun onDraw(g: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = width * .355f; val top = maxOf(secs.max(), 1)
        // the names stand around the star, so they can only grow a little
        val sp = resources.displayMetrics.let { minOf(it.scaledDensity, 1.3f * it.density) }
        for (i in 0 until 8) {
            Star.piece(path, cx, cy, r - context.dp(2), i, .3f); p.color = mix(Night.bg, Night.edge, .3f); g.drawPath(path, p)
            if (secs[i] >= 60) { Star.piece(path, cx, cy, r - context.dp(2), i, .3f, maxOf(.1f, secs[i].toFloat() / top)); p.color = if (i in hot) CORAL else COLORS[i]; g.drawPath(path, p)
                rim(p.color)?.let { p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(1.2f).toFloat(); p.color = it; g.drawPath(path, p); p.style = Paint.Style.FILL } }
        }
        p.style = Paint.Style.STROKE; p.color = Night.bg; p.strokeWidth = context.dp(4).toFloat()
        for (i in 0 until 8) { Star.piece(path, cx, cy, r, i, .3f); g.drawPath(path, p) }
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.textSize = 13.5f * sp
        for (i in 0 until 8) {
            val on = secs[i] >= 60; val a = t(names[i]); val b = if (on) Reports.dur(secs[i]) else t("none")
            p.typeface = MEDIUM; val half = maxOf(p.measureText(a), p.measureText(b)) / 2 + context.dp(2)
            val out = r + context.dp(if (i % 4 == 0) 24 else if (i % 4 == 2) 34 else 30)
            val x = Star.at(cx, out, i, true).coerceIn(half, width - half); val y = Star.at(cy, out, i, false)
            p.typeface = TEXT; p.color = if (on) Night.text else Night.soft; g.drawText(a, x, y - context.dp(2), p)
            p.typeface = if (on) MEDIUM else TEXT; g.drawText(b, x, y + 14f * sp, p)
        }
    }
    companion object {
        val COLORS = listOf(0xFF6C82C4, 0xFFBFDDED, 0xFF7DBDE0, 0xFF2F9BD6, 0xFFF2BC55, 0xFFE57B52, 0xFF8E9BE0, 0xFFC9A0FF).map { it.toInt() }
    }
}

/** How steady one small thing has been: filled when kept, outlined when not, faint before he started. */
@SuppressLint("ViewConstructor")
class DotsView(c: Context, private val days: List<Boolean?>) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    override fun onDraw(g: Canvas) {
        val w = (width - paddingLeft - paddingRight) / days.size.toFloat(); val r = minOf(w * .48f, height / 2f)
        days.forEachIndexed { i, d ->
            p.color = when (d) { true -> Night.gold; false -> mix(Night.bg, Night.edge, .55f); else -> Night.line }
            val k = if (d == true) 1f else .72f; Niche.path(path, paddingLeft + w * ((if (RTL) days.size - 1 - i else i) + .5f), height / 2f + r * k, r * 1.7f * k, r * 2 * k); g.drawPath(path, p)
        }
    }
}
