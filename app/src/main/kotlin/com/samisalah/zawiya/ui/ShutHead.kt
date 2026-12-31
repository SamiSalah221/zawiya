package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.samisalah.zawiya.core.Arch
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Shut

/** The height of the status bar, for a wall that runs up behind it. */
internal fun Context.statusTop(): Int = runCatching {
    getSystemService(WindowManager::class.java).currentWindowMetrics.windowInsets
        .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()).top
}.getOrDefault(dp(40))

/** A small tool at the bottom of the closed phone: its icon on a tile with a rounded top. */
internal fun Context.toolTile(res: Int, ink: Ink): View = ImageView(this).apply {
    setImageResource(res); imageTintList = ColorStateList.valueOf(ink.text); setPadding(dp(13), dp(11), dp(13), dp(11))
    val top = dp(24).toFloat(); val foot = dp(8).toFloat()
    background = GradientDrawable().apply { setColor(ink.panel); cornerRadii = floatArrayOf(top, top, top, top, foot, foot, foot, foot) }
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

/**
 * The top of a closed phone: a wall with one large arch, open on the floor's color, the prayer's [word] in calligraphy and the quiet [line]
 * under it. When there's no room for the arch, the name and the line stay in one low strip of wall. [bar] is what's under the status bar.
 *
 * The closed phone gives it a [sky] in place of the arch: that prayer's sky with the masjid and the calligraphy, and the line under it on the
 * floor. The sky gets shorter first, and then only a strip of it is left.
 */
@SuppressLint("ViewConstructor")
class ArchHead(c: Context, ink: Ink, private val word: String?, private val hDp: Int, bar: Int, private val sky: Hour? = null) : View(c) {
    /** Changes every second or so, under the calligraphy. */
    var line: String = ""
        set(v) {
            if (v == field) return
            field = v; contentDescription = v; invalidate()
            if (width > 0 && (inArch(width) != archFits || (stacked(width)?.height ?: 0) != stackedHeight || under(width) != underHeight)) requestLayout()
        }
    /** How tall it may be, or below zero when nothing limits it. [ShutColumn] sets it. */
    internal var room = -1
    /** What's under the status bar. It moves when the phone says where the bar ends. */
    internal var bar = bar
    private var night = ink === Skin.SHUT_NIGHT
    // under a sky only the wall and the words on it are its own, for the strip
    private var look = if (sky != null) Shut(sky.skyTop, 0, 0, sky.onSky, ink.bg, ink.panel, ink.text, ink.soft, ink.line, ink.edge, ink.accent, ink.onAccent, ink.warn)
        else if (night) Colors.SHUT_NIGHT else Colors.SHUT_DAY
    /** A low sun stands between the masjid and the name, so nothing is written over it. */
    private val scene = sky?.let { SkyPic(c, it, orbX = if (word != null && it.orbY > .35f) .52f else it.orbX) }
    private var underHeight = 0
    // the rest is for setup, which stands the same arch over a page of its own
    /** Its own heights in pixels, over [bar]: with the arch, the least the arch gets, and the strip without it. */
    private var own: Triple<Int, Int, Int>? = null
    /** What stands in the page in the arch's place when there's no room for it. */
    internal var spare: KhattView? = null
    private var icon: Drawable? = null
    private var arched = true
    /** A wall with [art] in its arch, or with [arch] false only a strip of wall. The system's icons are left to the page. */
    internal fun page(dark: Boolean, arch: Boolean, art: Int, ideal: Int, least: Int) {
        night = dark; look = if (dark) Colors.SHUT_NIGHT else Colors.SHUT_DAY; arched = arch; own = Triple(ideal, least, 0); turns = false
        icon = if (art == 0) null else context.getDrawable(art)?.mutate()?.apply { setTint(look.warm) }
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private var turns = true
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path(); private val m = Matrix()
    private var bare = false
    /** Only the strip is up. The tests look at this. */
    internal val bareNow: Boolean get() = bare
    private var archFits = true
    private var stackedHeight = 0
    /** The line was drawn past its place. The tests look at this. */
    internal var spills = false
        private set

    init { if (word == null) importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    private fun sp(v: Float) = v * resources.displayMetrics.scaledDensity
    private fun letters(size: Float) { p.typeface = MEDIUM; p.textAlign = Paint.Align.CENTER; p.textSize = size; p.style = Paint.Style.FILL }
    /** How tall the line is in this language's letters. */
    private fun lineHeight(): Int { letters(sp(16f)); return (p.descent() - p.ascent()).toInt() + 1 }

    override fun onMeasure(w: Int, h: Int) {
        val d = context.dp(1); val text = lineHeight()
        val ideal = own?.let { bar + it.first } ?: context.dp(hDp)
        val least = least()
        val strip = bar + (own?.third ?: if (word == null) 8 * d else maxOf(48 * d, text + 14 * d))
        val across = MeasureSpec.getSize(w)
        archFits = inArch(across); val two = stacked(across); stackedHeight = two?.height ?: 0
        bare = goes(across); underHeight = under(across)
        if (sky != null && !bare) {
            val full = maxOf(ideal, least)
            return setMeasuredDimension(across, (if (room < 0) full else (room - underHeight).coerceIn(least, full)) + underHeight)
        }
        val low = if (two == null) strip else maxOf(strip, bar + two.height + 14 * d)
        setMeasuredDimension(across, if (bare) low else Arch.height(room, ideal, least, low))
    }

    private fun least(): Int = bar + (own?.second ?: if (word == null) 60 * context.dp(1) else if (sky != null) 96 * context.dp(1) else 108 * context.dp(1) + lineHeight())
    /** Whether there's only room for the strip on a screen [across] wide. */
    internal fun goes(across: Int): Boolean = !arched || !inArch(across) || room in 0 until least() + under(across)

    /** What a sky has under it: the edge of the floor, and the line when there is one, with room for the tails of its letters. */
    private fun under(across: Int): Int = if (sky == null) 0 else context.dp(8) + if (line.isEmpty()) 0 else context.dp(12) + said(across).height + context.dp(5)
    private fun said(across: Int): StaticLayout {
        letters(sp(16f))
        val q = TextPaint(p).apply { textAlign = Paint.Align.LEFT; color = look.words }
        return StaticLayout.Builder.obtain(line, 0, line.length, q, maxOf(across - context.dp(32), 1)).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
    }

    /** The line at its smallest. */
    private fun shortest(): Float { letters(sp(13.5f)); return p.measureText(line) }
    /** Whether the line fits inside the widest arch there can be on this screen. */
    private fun inArch(across: Int): Boolean { if (sky != null) return true; val d = context.dp(1); return shortest() <= minOf(across - 40f * d, (across - 16f * d) * 188f / 228f) - 8 * d }
    /** The line on its own, on as many lines as it needs, when it doesn't fit beside the calligraphy. The screen's title says the prayer too. */
    private fun stacked(across: Int): StaticLayout? {
        val d = context.dp(1)
        if (shortest() <= across - (if (word == null) 40f else 132f) * d) return null
        val q = TextPaint(p).apply { textAlign = Paint.Align.LEFT; color = look.onWall }
        return StaticLayout.Builder.obtain(line, 0, line.length, q, maxOf(across - 32 * d, 1)).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
    }

    // the wall is pale by day, so the small icons over it turn dark. An arch further down a page leaves them alone
    private val pale: Boolean get() = sky?.let { isLight(it.skyTop) } ?: !night
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (turns && bar > 0) bars(pale) }
    // back from under the resting screen, which had turned them light
    override fun onVisibilityAggregated(seen: Boolean) { super.onVisibilityAggregated(seen); if (turns && seen && bar > 0) bars(pale) }
    override fun onDetachedFromWindow() { if (turns && bar > 0) bars(false); super.onDetachedFromWindow() }
    private fun bars(dark: Boolean) {
        runCatching { windowInsetsController?.setSystemBarsAppearance(if (dark) WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS else 0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS) }
    }

    /** The line, made to fit [width] and never under 13.5. */
    private fun fit(width: Float, color: Int) {
        letters(sp(16f)); p.color = color
        while (p.measureText(line) > width && p.textSize > sp(13.5f)) p.textSize = maxOf(p.textSize - 1f, sp(13.5f))
        spills = p.measureText(line) > width + 1
    }

    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = context.dp(1).toFloat()
        g.drawColor(look.wall)
        if (bare) strip(g, w, h, d) else if (sky != null) sky(g, sky, w, d) else arch(g, w, h, d)
    }

    private fun sky(g: Canvas, hour: Hour, w: Float, d: Float) {
        spills = false
        val scene = scene ?: return
        val tall = height - underHeight; val h = tall.toFloat()
        if (scene.width != width || scene.height != tall) {
            scene.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(tall, MeasureSpec.EXACTLY)); scene.layout(0, 0, width, tall)
        }
        scene.draw(g)
        p.style = Paint.Style.FILL
        if (word != null) {
            // on the side a line ends on, away from the masjid, and as large as the sky lets it be
            val box = minOf(96 * d, h - bar - 8 * d, maxOf(h * .32f, 56 * d)); val wide = minOf(w * .44f, 180 * d)
            val cx = if (RTL) 24 * d + wide / 2 else w - 24 * d - wide / 2
            val cy = maxOf(h - maxOf(8 * d, h * .18f) - box / 2, bar + 4 * d + box / 2)
            p.color = hour.pen; Khatt.draw(g, word, cx, cy, wide, box, p)
        }
        p.color = look.tile; g.drawRect(0f, h, w, h + 8 * d, p)
        p.color = look.floor; g.drawRect(0f, h + 8 * d, w, height.toFloat(), p)
        if (line.isEmpty()) return
        g.save(); g.translate(16 * d, h + 20 * d); said(width).draw(g); g.restore()
    }

    private fun strip(g: Canvas, w: Float, h: Float, d: Float) {
        val mid = (bar + h) / 2
        stacked(width)?.let { two ->
            spills = two.height > height - bar
            g.save(); g.translate(16 * d, mid - two.height / 2f); two.draw(g); g.restore(); return
        }
        // a setup page's strip is all taken by its own back button and progress
        if (own != null) return
        val name = if (word == null) 0f else 92 * d
        p.style = Paint.Style.FILL; p.color = look.onWall
        if (word != null) Khatt.draw(g, word, if (line.isEmpty()) w / 2 else if (RTL) w - 16 * d - name / 2 else 16 * d + name / 2, mid, name, minOf(40 * d, h - bar - 6 * d), p)
        if (line.isEmpty()) return
        val room = w - name - 40 * d
        fit(room, look.onWall)
        g.drawText(line, if (RTL) 16 * d + room / 2 else w - 16 * d - room / 2, mid - (p.descent() + p.ascent()) / 2, p)
    }

    private fun arch(g: Canvas, w: Float, h: Float, d: Float) {
        val start = maxOf(bar + 4 * d, h * 24f / 292f); val tall = h - start
        // as wide as the drawing has it, and wider when the line needs it
        letters(sp(16f))
        val wide = maxOf(tall * 228f / 268f, minOf(p.measureText(line) + 16 * d, w - 40 * d) * 228f / 188f, 170 * d).coerceAtMost(w - 16 * d)
        val kx = wide / 228f; val ky = tall / 268f
        // the drawing is 390 across with the arch's point at 195, and its shaded side is where a line starts
        m.reset(); m.setTranslate(-195f, -24f); m.postScale(if (RTL) -kx else kx, ky); m.postTranslate(w / 2, start)
        p.style = Paint.Style.FILL
        for ((shape, color) in listOf(TRIM to look.trim, JAMB to look.jamb, OPEN to look.floor)) {
            path.reset(); shape(path); path.transform(m); p.color = color; g.drawPath(path, p)
        }
        val mid = w / 2 + (if (RTL) -8f else 8f) * kx; val inner = 188f * kx
        fit(inner - 8 * d, look.words)
        val under = h - minOf(18 * d, tall * .07f)
        if (line.isNotEmpty()) g.drawText(line, mid, under - p.descent(), p)
        icon?.let { art ->
            // in the middle of the opening, under where it comes to its point
            val size = minOf(60 * d, tall * .36f).toInt(); val x = (mid - size / 2).toInt(); val y = (start + tall * .62f - size / 2).toInt()
            art.setBounds(x, y, x + size, y + size); art.draw(g)
        }
        if (word == null) return
        val foot = under - lineHeight() - 6 * d
        val box = minOf(76 * d, foot - start - tall * .2f)
        if (box > 16 * d) { p.color = look.warm; p.style = Paint.Style.FILL; Khatt.draw(g, word, mid, foot - box / 2 - minOf(12 * d, (foot - start - box) * .15f), minOf(inner * .66f, 150 * d), box, p) }
    }

    private companion object {
        val TRIM: (Path) -> Unit = { p -> p.moveTo(81f, 292f); p.lineTo(81f, 147f); p.cubicTo(81f, 88f, 143f, 67f, 195f, 24f); p.cubicTo(247f, 67f, 309f, 88f, 309f, 147f); p.lineTo(309f, 292f); p.close() }
        val JAMB: (Path) -> Unit = { p -> p.moveTo(93f, 292f); p.lineTo(93f, 155f); p.cubicTo(93f, 99f, 148f, 79f, 195f, 38f); p.cubicTo(242f, 79f, 297f, 99f, 297f, 155f); p.lineTo(297f, 292f); p.close() }
        val OPEN: (Path) -> Unit = { p -> p.moveTo(109f, 292f); p.lineTo(109f, 160f); p.cubicTo(109f, 107f, 160f, 87f, 203f, 48f); p.cubicTo(246f, 87f, 297f, 107f, 297f, 160f); p.lineTo(297f, 292f); p.close() }
    }
}

/**
 * A column with an [ArchHead] at the top. Everything else is measured first, at the height it wants, and the arch gets what's left.
 * That is how it gets smaller, and goes, before a word or a button is pushed off the screen.
 */
@SuppressLint("ViewConstructor")
class ShutColumn(c: Context) : LinearLayout(c) {
    init { orientation = VERTICAL }

    private fun head(v: View): ArchHead? = v as? ArchHead ?: (v as? ViewGroup)?.takeIf { it !is ScrollView }?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { g.getChildAt(it) as? ArchHead } }

    override fun onMeasure(w: Int, h: Int) {
        val top = (0 until childCount).map { getChildAt(it) }.firstOrNull { head(it) != null }
        if (top != null) {
            val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            // what stands in for the arch is left out while the room is counted
            val head = head(top)!!
            fun stand(out: Boolean) { head.spare?.let { s -> s.out = out; var v: View? = s; while (v != null && v !== this) { v.forceLayout(); v = v.parent as? View } } }
            stand(true)
            var taken = paddingTop + paddingBottom
            for (i in 0 until childCount) {
                val v = getChildAt(i)
                if (v === top || v.visibility == GONE) continue
                val at = v.layoutParams as LayoutParams
                // what scrolls is as tall as what's in it
                val scrolls = v as? ScrollView
                val inner = if (scrolls != null) scrolls.getChildAt(0) ?: continue else v
                val side = paddingLeft + paddingRight + at.leftMargin + at.rightMargin + (scrolls?.let { it.paddingLeft + it.paddingRight } ?: 0)
                inner.measure(getChildMeasureSpec(w, side, inner.layoutParams?.width ?: FILL), free)
                taken += inner.measuredHeight + at.topMargin + at.bottomMargin + (scrolls?.let { it.paddingTop + it.paddingBottom } ?: 0)
            }
            head.room = if (MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED) -1 else maxOf(0, MeasureSpec.getSize(h) - taken)
            head.forceLayout(); top.forceLayout()
            stand(!head.goes(MeasureSpec.getSize(w)))
        }
        super.onMeasure(w, h)
    }
}
