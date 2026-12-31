package com.samisalah.zawiya.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Duas
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Juz
import com.samisalah.zawiya.core.Reel
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Engine

private const val WIDE = 390f
private const val TALL = 764f
private const val SAND_WORDS = 0xFF2A1430.toInt()

/** How a name sits on its place. */
private enum class Plate { CREAM, BARE }

/**
 * One thing in a place. [room] is what it opens. The touch covers [left], [top] to [right], [bottom] of the drawing, and its
 * name starts [name] down it, [wide] across and centered on [middle].
 */
private class Spot(
    val title: String, val quiet: String, val room: String, val pic: Pic,
    val left: Int, val top: Int, val right: Int, val bottom: Int,
    val name: Int, val wide: Int, val middle: Int, val plate: Plate = Plate.CREAM,
    val open: (() -> Unit)? = null,
)

/** The library, the tree and the fountain: each a place, with what can be tapped lying over where it’s drawn. */
internal class PlacePage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page

    fun library(): Unit = with(a) {
        val p = App.prefs; val d = Engine.currentDay(); val (read, goal) = Engine.pagesToday(d); val rev = Engine.revise(d)
        val pages = if (read < goal && !Engine.resting) t("{0} today", Reports.plural(goal - read, "page")) else ""
        val all = listOf(
            Spot("Quran", pages, "quran", Pic.QURAN, 70, 180, 320, 392, 330, 230, 195),
            Spot("Al-Fatihah and short surahs", "", "learn", Pic.VOICE, 34, 396, 194, 574, 514, 156, 114),
            Spot("What you carry", if (rev.isNotEmpty() && p.shows("hifz")) Juz.label(rev) else "", "revise", Pic.HEART, 200, 396, 362, 574, 514, 156, 280),
            Spot("Where each thing is from", "", "library", Pic.BOOKS, 34, 578, 200, 750, 690, 156, 114),
            Spot("What stayed with you", "", "khutbah", Pic.MINBAR, 204, 578, 362, 750, 690, 156, 280),
        ).filter { inView(it.room) }
        place("Library", "Pull something off the shelf", R.drawable.place_library, all, fits(all), all)
        // nothing else on the way here leads to it
        inset(picRow(Pic.VOICE, "What he recited", "By prayer and by time, as the reports have it.", "recited") { open("recited") }, 14)
        val q = Texts.daily[Math.floorMod(Engine.currentDay().toEpochDay(), Texts.daily.size.toLong()).toInt()]
        inset(col { saying(q, ink) }, 24)
    }

    private class Fruit(val title: String, val room: String, val pic: Pic, val color: Int, val quiet: String = "")

    fun tree(): Unit = with(a) {
        val due = adhkarNow(App.now())
        fun fruit(title: String, room: String, pic: Pic, color: Long) =
            Fruit(title, room, pic, color.toInt(), if (due != null && room.startsWith(due)) "Now" else if (room == "dhikr" && App.prefs.momentsOn) "On" else "")
        val hung = listOf(
            fruit("After each prayer", "adhkar after", Pic.MASJID, 0xFF2B8C86), fruit("Dhikr through the day", "dhikr", Pic.DHIKR, 0xFF7D4B8E),
            fruit("Morning", "adhkar morning", Pic.MORNING, 0xFFD0802A), fruit("Evening", "adhkar evening", Pic.EVENING, 0xFFA8482C),
            fruit("Before sleep", "adhkar sleep", Pic.SLEEP, 0xFF3A3F86), fruit("On waking", "adhkar wake", Pic.WAKING, 0xFF4C86B8),
            fruit("The masjid", "adhkar masjid", Pic.PIN, 0xFF6B57B0), fruit("With food", "adhkar food", Pic.MEAL, 0xFFD9652F),
            fruit("Salawat", "adhkar salawat", Pic.SALAWAT, 0xFFC2963E), fruit("The dua list", "duas", Pic.DUAS, 0xFF2F7A6B),
        ).filter { inView(it.room) }
        val heart = fruit("For how you feel", "hearts", Pic.HEART, 0xFFC2574B).takeIf { inView(it.room) }
        top("The tree", "Pick one")
        if (big >= 1.5f) {
            page.put(PlaceStrip(this, R.drawable.place_tree), 14, FILL, dp(150))
            val some = col { pad(dp(16), 0, dp(16), 0) }
            some.cards(2, (hung + listOfNotNull(heart)).map { f -> Card(f.title, f.pic, f.quiet, ring = f.quiet == "Now", tag = f.room) { open(f.room) } }, 0)
            page.put(some, 14)
        } else page.put(crown(hung, heart), 14)
        if (inView("duas") && Duas.on(App.prefs.duas, Engine.currentDay()).isNotEmpty()) inset(a.duas.picItem(), 14)
        if (inView("adhkar")) inset(picRow(Pic.BEADS, "Adhkar", "All of them on one page", "adhkar") { open("adhkar") }, 14)
    }

    /** Rows of two and three, or of one and two where a word wouldn’t sit whole in a third of the page. */
    private fun crown(hung: List<Fruit>, heart: Fruit?): View = with(a) {
        val wide = resources.displayMetrics.widthPixels
        val three = (wide - dp(24)) / 3
        val wordy = widest(hung.map { tr(it.title).toString() }, 14f) + dp(14) > three
        val column = if (wordy) (wide - dp(20)) / 2 else three
        val pattern = if (wordy) listOf(1, 2) else listOf(2, 3)
        PlaceTree(this).apply {
            var at = 0; var row = 0
            while (at < hung.size) {
                val some = hung.subList(at, minOf(at + pattern[row % 2], hung.size)); at += some.size; row++
                put(row {
                    gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP; isBaselineAligned = false
                    some.forEachIndexed { i, f ->
                        val v = hanging(f, column)
                        // the middle one of three hangs higher than its neighbors
                        if (some.size == 3 && i != 1) v.setPadding(0, dp(22), 0, 0)
                        // put takes dp
                        put(v, if (i == 0) 0 else if (some.size == 2 && !wordy) 28 else 4, column, WRAP)
                    }
                }, if (row == 1) 0 else 10)
            }
            if (heart != null) put(row {
                gravity = Gravity.CENTER; tag = heart.room; isClickable = true; isFocusable = true; foreground = wash(16)
                contentDescription = t(heart.title)
                put(FruitBall(context, heart.pic, heart.color, false), 0, dp(96), dp(106))
                put(leaf(heart), 10, WRAP, WRAP)
                setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); open(heart.room) }
            }, 28)
        }
    }

    private fun hanging(f: Fruit, column: Int): LinearLayout = with(a) {
        col {
            gravity = Gravity.CENTER_HORIZONTAL; tag = f.room; isClickable = true; isFocusable = true; foreground = wash(16)
            contentDescription = if (f.quiet.isEmpty()) tr(f.title) else t("{0}. {1}", tr(f.title), tr(f.quiet))
            val ball = minOf(column - dp(8), dp(92))
            put(FruitBall(context, f.pic, f.color, f.quiet == "Now"), 0, ball, ball + dp(10))
            put(leaf(f), 2, WRAP, WRAP)
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); open(f.room) }
        }
    }

    /** A fruit’s name, on a leaf dark enough to read it on. */
    private fun leaf(f: Fruit): View = with(a) {
        col {
            gravity = Gravity.CENTER_HORIZONTAL; pad(dp(6), dp(3), dp(6), dp(4))
            background = rounded(if (f.quiet == "Now") 0xFF8C5A10.toInt() else 0xD91D4A2F.toInt(), 12)
            put(label(f.title, 14f, WHITE, BOLD) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setLineSpacing(0f, 1f) }, 0, WRAP)
            if (f.quiet.isNotEmpty()) put(label(f.quiet, 13.5f, WHITE) { gravity = Gravity.CENTER }, 0, WRAP)
        }
    }

    fun fountain(): Unit = with(a) {
        val p = App.prefs
        val doors = listOf(
            Spot("Make wudu", t("{0} steps", Guide.WUDU.size), "guide " + "steps wudu", Pic.DROP, 10, 170, 130, 500, 446, 120, 70, Plate.BARE),
            Spot("Pray", "Every motion", "guide " + "steps pray", Pic.RUG, 135, 140, 255, 500, 446, 120, 195, Plate.BARE),
            Spot("Al-Fatihah", "With the voice", "learn", Pic.QURAN, 260, 170, 380, 500, 446, 120, 320, Plate.BARE),
        ).filter { inView(it.room) }
        place("Fountain", "Walk through a door", R.drawable.place_fountain, doors, fits(doors), doors, water = true) { art ->
            if (inView("guide")) {
                val woman = p.guideWho == "woman"
                fun figure(step: String) = GuideFigure(this, step, woman, reel = Reel().apply { done = true }, still = true).apply {
                    bare = true; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }
                art.stand(figure("hands"), 14, 336, 126, 432)
                art.stand(figure("p-hands"), 112, 288, 278, 429)
            }
            if (inView("learn")) art.stand(PicTile(this, Pic.QURAN, .96f, false), 274, 330, 366, 400)
        }
        // the first time, the short cards for the first day come first
        if (inView("guide")) inset(picRow(Pic.RUG, "Learn to pray", "Wudu and the prayer, step by step", "guide") { open("guide"); if (!p.guideFirst) open("guide first") }, 14)
    }

    /** The adhkar that fit this hour and aren’t done, as the room they open. */
    private fun adhkarNow(now: Long): String? {
        val p = App.prefs
        if (p.adhkar != "zawiya" || !p.shows("adhkar")) return null
        val d = Engine.currentDay(); val sh = Engine.shape(d); val kept = App.store.kept(d.toString()); val x = sh.slots
        return when {
            p.shows("after") && AfterPrayer.waiting(now) != null -> "adhkar after"
            p.shows("sleep") && Engine.windingDown(now) && "adhkar-pm" !in kept -> "adhkar sleep"
            now in x[0].adhan until sh.duha.s && "adhkar-am" !in kept -> "adhkar morning"
            now >= x[2].adhan && now < x[3].adhan && "dua-asr" !in kept -> "adhkar evening"
            else -> null
        }
    }

    private fun nameSize() = 15f
    private fun scale() = a.resources.displayMetrics.widthPixels / WIDE

    /** How tall [words] come out on a plate [room] wide, in lines. Zero lines when a word of it would be broken. */
    private fun lines(words: String, size: Float, face: android.graphics.Typeface, room: Int): StaticLayout? {
        if (room <= 0) return null
        val paint = TextPaint().apply { textSize = size * a.resources.displayMetrics.scaledDensity; typeface = face }
        if (words.split(' ').any { paint.measureText(it) > room }) return null
        return StaticLayout.Builder.obtain(words, 0, words.length, paint, room).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
    }

    /** Whether a plate with this on it ends before the next thing under it begins. */
    private fun sits(s: Spot, all: List<Spot>, quiet: Boolean): Boolean = with(a) {
        val room = (s.wide * scale()).toInt() - dp(12)
        val name = lines(tr(s.title).toString(), nameSize(), BOLD, room)?.takeIf { it.lineCount <= 2 } ?: return false
        val under = if (quiet && s.quiet.isNotEmpty()) lines(tr(s.quiet).toString(), 13.5f, TEXT, room) ?: return false else null
        val tall = maxOf(dp(48), name.height + (under?.height ?: 0) + dp(9))
        val next = all.filter { it.top > s.name && it.left < s.right && s.left < it.right }.minOfOrNull { it.top } ?: TALL.toInt()
        s.name * scale() + tall <= next * scale()
    }

    /** Whether every name sits whole on its plate here. With large text they go on cards. */
    private fun fits(all: List<Spot>): Boolean = a.big < 1.5f && all.all { sits(it, all, false) }

    private fun inset(v: View, top: Int) { page.put(v, top); (v.layoutParams as LinearLayout.LayoutParams).apply { marginStart = a.dp(16); marginEnd = a.dp(16) } }

    private fun place(title: String, sub: String, res: Int, spots: List<Spot>, whole: Boolean, cards: List<Spot>, water: Boolean = false, stand: (PlaceArt) -> Unit = {}): Unit = with(a) {
        top(title, sub)
        if (whole) {
            val art = PlaceArt(this, res, water)
            spots.forEach { art.lay(spot(it, sits(it, spots, true)), it.left, it.top, it.right, it.bottom) }
            // over the names’ touch, so their own play buttons answer and the rest of them opens the door
            stand(art)
            page.put(art, 14)
        } else {
            page.put(PlaceStrip(this, res), 14, FILL, dp(150))
            val some = col { pad(dp(16), 0, dp(16), 0) }
            some.cards(2, cards.map { s -> Card(s.title, s.pic, s.quiet, ring = s.quiet == "Now", tag = s.room) { go(s) } }, 0)
            page.put(some, 14)
        }
    }

    private fun top(title: String, sub: String): Unit = with(a) {
        page.pad(0, 0, 0, dp(32))
        head(title, sub)
        for (i in 0 until page.childCount) (page.getChildAt(i).layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(16); marginEnd = dp(16); if (i == 0) topMargin = dp(18) }
    }

    private fun go(s: Spot) { s.open?.invoke() ?: a.open(s.room) }

    private fun spot(s: Spot, under: Boolean): View = with(a) {
        SpotView(this, ((s.name - s.top) * scale()).toInt(), ((s.middle - s.left) * scale()).toInt()).apply {
            tag = s.room; isClickable = true; isFocusable = true; foreground = wash(16)
            contentDescription = if (s.quiet.isEmpty()) tr(s.title) else t("{0}. {1}", tr(s.title), tr(s.quiet))
            val words = col {
                gravity = Gravity.CENTER_HORIZONTAL
                val color = if (s.plate == Plate.CREAM) Hours.CARD_WORDS else SAND_WORDS
                pad(dp(6), dp(if (s.plate == Plate.BARE) 0 else 4), dp(6), dp(if (s.plate == Plate.BARE) 0 else 5))
                // the same sand as the floor it lies on
                if (s.plate == Plate.BARE) background = rounded(0xFFE9D3A6.toInt(), 10)
                if (s.plate == Plate.CREAM) { background = rounded(Hours.CARD, 12); minimumHeight = dp(48); gravity = Gravity.CENTER }
                put(label(s.title, nameSize(), color, BOLD) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setLineSpacing(0f, 1f) })
                if (under && s.quiet.isNotEmpty()) put(label(s.quiet, 13.5f, Hours.CARD_SOFT) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
            }
            addView(words, ViewGroup.LayoutParams((s.wide * scale()).toInt(), WRAP))
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); go(s) }
        }
    }
}

/** A name over its part of the drawing. */
@SuppressLint("ViewConstructor")
private class SpotView(c: Context, private val down: Int, private val middle: Int) : ViewGroup(c) {
    override fun onMeasure(w: Int, h: Int) {
        val words = getChildAt(0)
        words.measure(MeasureSpec.makeMeasureSpec(words.layoutParams.width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        setMeasuredDimension(maxOf(MeasureSpec.getSize(w), context.dp(48)), maxOf(MeasureSpec.getSize(h), down + words.measuredHeight, context.dp(48)))
    }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val words = getChildAt(0); val x = middle - words.measuredWidth / 2
        words.layout(x, down, x + words.measuredWidth, down + words.measuredHeight)
    }
}

/**
 * The drawing of a place, as wide as the screen and in its own proportions. Everything on it is put where it’s drawn, the same in
 * every language. [water] lets the fountain fall, still when animations are off.
 */
@SuppressLint("ViewConstructor")
internal class PlaceArt(c: Context, res: Int, private val water: Boolean) : ViewGroup(c) {
    private val art = c.getDrawable(res)!!
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val at = HashMap<View, IntArray>()
    init { setWillNotDraw(false); layoutDirection = LAYOUT_DIRECTION_LTR; clipChildren = false }

    fun lay(v: View, l: Int, t: Int, r: Int, b: Int) { at[v] = intArrayOf(l, t, r, b); v.layoutDirection = if (RTL) LAYOUT_DIRECTION_RTL else LAYOUT_DIRECTION_LTR; addView(v) }
    /** Something to look at, standing in the drawing. */
    fun stand(v: View, l: Int, t: Int, r: Int, b: Int) = lay(v, l, t, r, b)

    override fun onMeasure(w: Int, h: Int) {
        val wide = MeasureSpec.getSize(w); val k = wide / WIDE; var tall = (TALL * k).toInt()
        for (i in 0 until childCount) {
            val v = getChildAt(i); val q = at.getValue(v)
            v.measure(MeasureSpec.makeMeasureSpec(((q[2] - q[0]) * k).toInt(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(((q[3] - q[1]) * k).toInt(), MeasureSpec.EXACTLY))
            tall = maxOf(tall, (q[1] * k).toInt() + v.measuredHeight)
        }
        setMeasuredDimension(wide, tall)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val k = width / WIDE
        for (i in 0 until childCount) { val v = getChildAt(i); val q = at.getValue(v); val x = (q[0] * k).toInt(); val y = (q[1] * k).toInt(); v.layout(x, y, x + v.measuredWidth, y + v.measuredHeight) }
    }

    override fun onDraw(g: Canvas) {
        val k = width / WIDE
        art.setBounds(0, 0, width, (TALL * k).toInt()); art.draw(g)
        g.save(); g.scale(k, k)
        if (water) falling(g)
        g.restore()
    }

    /** Drops going down the four arcs of water, slowly. */
    private fun falling(g: Canvas) {
        val moving = ValueAnimator.areAnimatorsEnabled(); val t = if (moving) SystemClock.uptimeMillis() % 2400 / 2400f else .5f
        p.style = Paint.Style.FILL; p.color = 0xFFE4F6FF.toInt()
        for (arc in ARCS) for (i in 0..1) {
            val u = (t + i * .5f) % 1f; val v = 1 - u
            fun at(j: Int) = v * v * v * arc[j] + 3 * v * v * u * arc[j + 2] + 3 * v * u * u * arc[j + 4] + u * u * u * arc[j + 6]
            g.drawCircle(at(0), at(1), 4f, p)
        }
        if (moving && isShown) postInvalidateDelayed(40)
    }

    private companion object {
        /** The same arcs as in tools/pics.py, each from its top down. */
        val ARCS = listOf(
            floatArrayOf(195f, 522f, 190f, 500f, 160f, 506f, 152f, 552f), floatArrayOf(195f, 522f, 200f, 500f, 230f, 506f, 238f, 552f),
            floatArrayOf(150f, 562f, 130f, 570f, 118f, 600f, 116f, 640f), floatArrayOf(240f, 562f, 260f, 570f, 272f, 600f, 274f, 640f),
        )
    }
}

/** The top of a place, for when its names go on cards under it. */
@SuppressLint("ViewConstructor")
private class PlaceStrip(c: Context, res: Int) : View(c) {
    private val art = c.getDrawable(res)!!
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) {
        val tall = (width * TALL / WIDE).toInt()
        g.clipRect(0, 0, width, height); g.translate(0f, -(tall - height) * .28f); art.setBounds(0, 0, width, tall); art.draw(g)
    }
}

/** One fruit: its picture in its own color, ringed in cream on a short stem, and in gold while it’s the one that’s due. */
@SuppressLint("ViewConstructor")
internal class FruitBall(c: Context, private val pic: Pic, private val color: Int, private val due: Boolean) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val art = c.getDrawable(pic.res)!!
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) {
        val stem = context.dp(10).toFloat(); val x = width / 2f; val r = minOf(width.toFloat(), height - stem) / 2; val y = stem + r
        p.color = 0xFF2F5B3E.toInt(); g.drawRect(x - context.dp(2), 0f, x + context.dp(2), stem + context.dp(2), p)
        p.color = if (due) Hours.GOLD else 0xFFFFF6E6.toInt(); g.drawCircle(x, y, r, p)
        p.color = color; g.drawCircle(x, y, r - context.dp(if (due) 6 else 4), p)
        val s = r * 1.4f / 100f
        art.setBounds((x - 50 * s).toInt(), (y - 35 * s).toInt(), (x + 50 * s).toInt(), (y + 35 * s).toInt()); art.draw(g)
    }
}

/** The tree behind its fruit: the crown as tall as the rows make it, the trunk, and the hill it stands on. */
@SuppressLint("ViewConstructor")
internal class PlaceTree(c: Context) : LinearLayout(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    init { orientation = VERTICAL; setWillNotDraw(false); setPadding(c.dp(6), c.dp(22), c.dp(6), c.dp(60)) }
    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        // the last row is the heart by the trunk, and the leaves stop above it
        val last = getChildAt(childCount - 1)
        val leaves = if (last?.tag == "hearts") last.top - context.dp(20).toFloat() else h - context.dp(110)
        g.drawColor(0xFFCFE8D4.toInt())
        p.style = Paint.Style.FILL; p.color = 0xFF6B4630.toInt()
        path.rewind(); path.moveTo(w * .41f, h); path.cubicTo(w * .46f, h - (h - leaves) * .4f, w * .46f, leaves, w * .43f, leaves - w * .3f)
        path.lineTo(w * .57f, leaves - w * .3f); path.cubicTo(w * .54f, leaves, w * .55f, h - (h - leaves) * .4f, w * .61f, h); path.close(); g.drawPath(path, p)
        val r = w * .3f; val bottom = maxOf(r, leaves - r)
        val rows = maxOf(1, Math.ceil(((bottom - r) / (r * .9f)).toDouble()).toInt())
        for (i in 0..rows) {
            val y = r + (bottom - r) * i / rows
            p.color = 0xFF3F7A55.toInt(); g.drawCircle(r * .8f, y + r * .15f, r * .85f, p); g.drawCircle(w - r * .8f, y + r * .15f, r * .85f, p)
        }
        for (i in 0..rows) { p.color = if (i % 2 == 0) 0xFF5B9E76.toInt() else 0xFF4F8F6B.toInt(); g.drawCircle(w / 2, r * .85f + (bottom - r) * i / rows, r, p) }
        p.color = 0xFF7DB36F.toInt()
        path.rewind(); path.moveTo(0f, h - context.dp(44)); path.cubicTo(w * .28f, h - context.dp(68), w * .72f, h - context.dp(58), w, h - context.dp(38)); path.lineTo(w, h); path.lineTo(0f, h); path.close(); g.drawPath(path, p)
    }
}
