package com.samisalah.zawiya.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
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
private enum class Plate { CREAM, LEAF, BARE }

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
            Spot("Quran", pages, "quran", Pic.QURAN, 70, 180, 320, 392, 340, 230, 195),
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

    fun tree(): Unit = with(a) {
        val due = adhkarNow(App.now())
        fun fruit(id: String, title: String, room: String, pic: Pic): Spot {
            val (x, y) = FRUIT.getValue(id)
            return Spot(title, if (due != null && room.startsWith(due)) "Now" else if (room == "dhikr" && App.prefs.momentsOn) "On" else "", room, pic, x - 65, y - 38, x + 65, y + 44, y + 40, 130, x, Plate.LEAF)
        }
        val fruits = listOf(
            fruit("masjid", "After each prayer", "adhkar after", Pic.MASJID), fruit("dhikr", "Dhikr through the day", "dhikr", Pic.DHIKR),
            fruit("morning", "Morning", "adhkar morning", Pic.MORNING), fruit("evening", "Evening", "adhkar evening", Pic.EVENING),
            fruit("sleep", "Before sleep", "adhkar sleep", Pic.SLEEP), fruit("waking", "On waking", "adhkar wake", Pic.WAKING),
            fruit("pin", "The masjid", "adhkar masjid", Pic.PIN), fruit("meal", "With food", "adhkar food", Pic.MEAL),
            fruit("salawat", "Salawat", "adhkar salawat", Pic.SALAWAT), fruit("duas", "The dua list", "duas", Pic.DUAS),
            Spot("For how you feel", "", "hearts", Pic.HEART, 68, 588, 368, 686, 618, 184, 266, Plate.LEAF),
        )
        val shown = fruits.filter { inView(it.room) }
        // a fruit with no name would look broken, so where a level leaves some out they come as cards, closed up
        place("The tree", "Pick one", R.drawable.place_tree, shown, shown.size == fruits.size && fits(shown), shown,
            glow = fruits.firstOrNull { it.quiet == "Now" }?.let { s -> FRUIT.values.firstOrNull { it.first == s.middle && it.second + 40 == s.name } })
        if (inView("duas") && Duas.on(App.prefs.duas, Engine.currentDay()).isNotEmpty()) inset(a.duas.picItem(), 14)
        if (inView("adhkar")) inset(picRow(Pic.BEADS, "Adhkar", "All of them on one page", "adhkar") { open("adhkar") }, 14)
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
                val woman = p.guideWho == "woman"; val still = !ValueAnimator.areAnimatorsEnabled()
                art.stand(GuideFigure(this, "hands", woman, reel = Reel().apply { done = true }, ink = WATER_DOOR, still = still), 18, 290, 122, 430)
                art.stand(GuideFigure(this, "p-hands", woman, reel = Reel().apply { done = true }, ink = PRAY_DOOR, still = still), 143, 270, 247, 430)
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

    /** Whether every name sits whole on its plate here, in two lines at most. With large text they go on cards. */
    private fun fits(all: List<Spot>): Boolean = with(a) {
        if (big >= 1.5f) return false
        val paint = TextPaint().apply { textSize = nameSize() * resources.displayMetrics.scaledDensity; typeface = BOLD }
        all.all { s ->
            val room = (s.wide * scale()).toInt() - dp(12); val name = tr(s.title).toString()
            room > 0 && name.split(' ').all { paint.measureText(it) <= room } &&
                StaticLayout.Builder.obtain(name, 0, name.length, paint, room).setAlignment(Layout.Alignment.ALIGN_NORMAL).build().lineCount <= 2
        }
    }

    private fun inset(v: View, top: Int) { page.put(v, top); (v.layoutParams as LinearLayout.LayoutParams).apply { marginStart = a.dp(16); marginEnd = a.dp(16) } }

    private fun place(title: String, sub: String, res: Int, spots: List<Spot>, whole: Boolean, cards: List<Spot>, glow: Pair<Int, Int>? = null, water: Boolean = false, stand: (PlaceArt) -> Unit = {}): Unit = with(a) {
        page.pad(0, 0, 0, dp(32))
        head(title, sub)
        for (i in 0 until page.childCount) (page.getChildAt(i).layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(16); marginEnd = dp(16); if (i == 0) topMargin = dp(18) }
        if (whole) {
            val art = PlaceArt(this, res, glow, water)
            spots.forEach { art.lay(spot(it), it.left, it.top, it.right, it.bottom) }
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

    private fun go(s: Spot) { s.open?.invoke() ?: a.open(s.room) }

    private fun spot(s: Spot): View = with(a) {
        SpotView(this, ((s.name - s.top) * scale()).toInt(), ((s.middle - s.left) * scale()).toInt()).apply {
            tag = s.room; isClickable = true; isFocusable = true; foreground = wash(16)
            contentDescription = if (s.quiet.isEmpty()) tr(s.title) else t("{0}. {1}", tr(s.title), tr(s.quiet))
            val words = col {
                gravity = Gravity.CENTER_HORIZONTAL
                val color = when (s.plate) { Plate.CREAM -> Hours.CARD_WORDS; Plate.LEAF -> WHITE; Plate.BARE -> SAND_WORDS }
                pad(dp(6), dp(if (s.plate == Plate.BARE) 0 else 4), dp(6), dp(if (s.plate == Plate.BARE) 0 else 5))
                // the same sand as the floor it lies on
                if (s.plate == Plate.BARE) background = rounded(0xFFE9D3A6.toInt(), 10)
                if (s.plate == Plate.CREAM) { background = rounded(Hours.CARD, 12); minimumHeight = dp(48); gravity = Gravity.CENTER }
                if (s.plate == Plate.LEAF) background = rounded(if (s.quiet == "Now") 0xFF8C5A10.toInt() else 0xD91D4A2F.toInt(), 12)
                put(label(s.title, nameSize(), color, BOLD) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setLineSpacing(0f, 1f) })
                if (s.quiet.isNotEmpty()) put(label(s.quiet, 13.5f, if (s.plate == Plate.LEAF) WHITE else Hours.CARD_SOFT) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
            }
            addView(words, ViewGroup.LayoutParams((s.wide * scale()).toInt(), WRAP))
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); go(s) }
        }
    }

    private companion object {
        val WATER_DOOR = Skin.of(Hours.page(0xFF17607F.toInt(), 0xFF17607F.toInt(), 0xFF7FC7DB.toInt()))
        val PRAY_DOOR = Skin.of(Hours.page(0xFF5A2F78.toInt(), 0xFF5A2F78.toInt(), 0xFFC9A0FF.toInt()))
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
 * every language. [glow] rings the fruit that’s due, and [water] lets the fountain fall, still when animations are off.
 */
@SuppressLint("ViewConstructor")
internal class PlaceArt(c: Context, res: Int, private val glow: Pair<Int, Int>?, private val water: Boolean) : ViewGroup(c) {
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
        glow?.let { (x, y) -> p.style = Paint.Style.FILL; p.color = 0x66FFD98A; g.drawCircle(x.toFloat(), y.toFloat(), 50f, p); p.style = Paint.Style.STROKE; p.strokeWidth = 5f; p.color = Hours.GOLD; g.drawCircle(x.toFloat(), y.toFloat(), 40f, p) }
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
