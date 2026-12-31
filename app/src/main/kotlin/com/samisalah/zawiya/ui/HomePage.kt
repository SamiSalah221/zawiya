package com.samisalah.zawiya.ui

import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Front
import com.samisalah.zawiya.core.Home
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Timetable
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Engine

/**
 * The first screen: the next prayer, the courtyard with its doors, one thing in front, and the box to find anything.
 * The order a screen reader goes through it is the prayer, the card, the doors, the box.
 */
internal class HomePage(private val a: MainActivity) {
    /** Whether the other two are showing. */
    var open = false
    /** When a circle was last tapped. It outlives the redraw the tap brings. */
    private var ticked = -AGAIN
    private val cards = FrontCards(a)
    private val find = FindPage(a)

    /** What’s written on the sky. */
    private class Sky(val head: LinearLayout, val big: TextView, val quiet: TextView)

    fun draw(): Unit = with(a) {
        if (!App.prefs.placed) { dayPage.welcome(); return }
        val today = Engine.currentDay(); val day = dayPage
        day.look(today)
        val now = App.now(); val dark = ink === Skin.DARK; val yard = if (dark) Colors.YARD_NIGHT else Colors.YARD_DAY
        val next = day.next(); val due = cards.due(now); val shape = day.shape

        val sky = sky(yard.words, yard.soft)
        write(sky, next, due)

        val all = cards.gather(today, now)
        val last = shape.slots[4]
        val front = Front.pick(all.map { it.thing }, Front.Now(next.slot.label, App.prefs.level, Engine.resting, next.slot.jumuah, now >= last.adhan || now < shape.slots[0].adhan))
        val by = all.associateBy { it.thing.id }
        val first = front.first?.let { by.getValue(it.id) }
        val more = front.more.map { by.getValue(it.id) }

        val word = when { Engine.resting -> "zawiya"; else -> (next.waiting ?: due ?: next.slot).let { if (it.jumuah) "jumuah" else it.prayer.id } }
        val yards = Courtyard(a, yard, dark, sky.head, sky.big, sky.quiet, doors(), word) { goDoor(it) }.apply { this.sky = path(now) }

        val home = Fitted(yards)
        home.put(yards)
        val card = if (first == null) end(front.end!!) else if (open && more.isNotEmpty()) list(listOf(first) + more) else card(first)
        home.put(card.apply { id = View.generateViewId() }, 8); (card.layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(20); marginEnd = dp(20) }
        home.closed = if (open && more.isNotEmpty()) dp(8) + dp(88) else 0
        var fold: View? = null
        if (more.isNotEmpty()) {
            fold = fold(more.size); home.put(fold, 4, WRAP)
            (fold.layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER_HORIZONTAL
        }
        home.put(View(a), 0, FILL, 0, 1f)
        val box = find()
        home.put(box, 8); (box.layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(20); marginEnd = dp(20); bottomMargin = dp(12) }
        page.put(home, 0, FILL, 0, 1f)

        order(listOfNotNull(sky.head, card, fold) + yards.buttons + box)
        keep(sky, yards)
    }

    // ---- the next prayer ----

    private fun sky(words: Int, soft: Int): Sky {
        // the courtyard sets both sizes, to what fits under the sun’s path
        val big = a.label("", 37f, words, BOLD) { gravity = Gravity.CENTER; setLineSpacing(0f, .95f); includeFontPadding = false; isAccessibilityHeading = true }
        val quiet = a.label("", 16f, soft, MEDIUM) { gravity = Gravity.CENTER }
        val head = a.col { id = View.generateViewId(); put(big); put(quiet, 4); isFocusable = true }
        return Sky(head, big, quiet)
    }

    /** “Asr in” over “1 h 11 min”, where the language puts the time last. */
    private fun counted(what: String, at: Long, now: Long): String {
        val left = a.dayPage.left(at, now); val all = t("{0} in {1}", what, left); val i = all.indexOf(left)
        if (i < 0) return all
        // where the language puts the time first, it takes the first line
        if (i <= 1) {
            // and the little word that belongs to the time stays with it
            val name = all.indexOf(what, i + left.length)
            return if (name < 0) all else all.substring(0, name).trimEnd('\u2068', ' ') + "\n" + all.substring(name)
        }
        val before = all.substring(0, i).trimEnd('\u2068', ' ')
        return if (before.isEmpty()) all else before + "\n" + all.substring(before.length).trimStart()
    }

    /** True when the words changed. */
    private fun write(sky: Sky, next: DayPage.Next, due: Slot?): Boolean {
        val now = App.now(); val day = a.dayPage
        val waiting = next.waiting
        val big: String; val quiet: String
        if (waiting != null) {
            big = counted(next.what, next.at, now); quiet = t("{0} {1}", waiting.label, Engine.bare(waiting.adhan))
        } else if (due != null) {
            big = t(due.label) + "\n" + t(day.state(Engine.around(now).first { it.key == due.key })); quiet = t("at {0}", Engine.hm(due.adhan))
        } else {
            val x = next.slot; val iqamah = App.store.prayers(x.date.toString())[x.key]?.iqamah ?: x.iqamahs.firstOrNull()?.takeIf { !x.estimated }
            big = counted(next.what, next.at, now)
            quiet = when {
                day.shape.kind.ramadan && App.prefs.shows("ramadan") && x.prayer == Prayer.MAGHRIB && !Engine.resting -> t("Break your fast at {0}", Engine.hm(x.adhan))
                x.jumuah && iqamah != null -> t("Khutbah at {0}", Engine.hm(iqamah))
                iqamah != null && !x.jumuah -> t("at {0}, iqamah {1}", Engine.hm(x.adhan), Engine.hm(iqamah))
                else -> t("at {0}", Engine.hm(x.adhan))
            }
        }
        // a short window has no height for two lines
        val line = if (a.resources.configuration.screenHeightDp < SHORT) big.replace('\n', ' ') else big
        val changed = sky.big.text.toString() != line || sky.quiet.text.toString() != quiet
        if (changed) { sky.big.text = line; sky.quiet.text = quiet }
        sky.head.contentDescription = "$big, $quiet"
        return changed
    }

    private fun path(now: Long): Home.Sky? {
        val x = a.dayPage.shape; val p = App.prefs
        if (runCatching { Timetable.sunless(x.date, p.lat, p.lng) }.getOrDefault(false)) return null
        return Home.sky(now, x.slots.map { it.adhan }, x.sunrise, x.slots[4].ends)
    }

    /**
     * Counts by the minute. The screen is drawn again only when something on it changes: an adhan or an iqamah comes, a prayer’s
     * time ends, the sun rises or sets, or something on the day begins.
     */
    private fun keep(sky: Sky, yard: Courtyard) {
        val day = a.dayPage; val now = App.now(); val x = day.next(); val due = cards.due(now); val shape = day.shape
        val turns = (listOfNotNull(x.at, due?.ends, shape.sunrise, shape.slots[3].adhan, shape.slots[4].ends)
            // the adhkar after a prayer at the masjid come a while after its iqamah
            + AfterPrayer.times(now)
            + day.plan.entries.flatMap { listOf(it.s, it.e) }).filter { it > now }.minOrNull() ?: x.at
        var minute = now / 60_000
        a.each = {
            val n = App.now()
            if (n >= turns) a.draw(true) else {
                if (write(sky, x, due)) yard.requestLayout()
                if (n / 60_000 != minute) { minute = n / 60_000; yard.sky = path(n) }
            }
        }
    }

    // ---- the card ----

    private fun tick(c: FrontCards.Card): View = a.row {
        gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t("Done: {0}", c.name); background = press(Colors.CARD_ROSE)
        put(a.row {
            gravity = Gravity.CENTER; background = a.box(0, Colors.CARD_ROSE, 24)
            put(a.icon(R.drawable.ic_check, Colors.CARD_ROSE, 20), 0, a.dp(20), a.dp(20))
        }, 0, a.dp(40), a.dp(40))
        setOnClickListener {
            // the next thing’s circle lands under the same finger, so a second tap right after is let go
            val at = SystemClock.uptimeMillis()
            if (at - ticked >= AGAIN) { ticked = at; performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); c.tick!!() }
        }
    }

    private fun arrow(): View = a.icon(R.drawable.ic_next, Colors.CARD_ROSE, 24)

    private fun words(c: FrontCards.Card, size: Float, under: Float) = a.col {
        put(a.label(c.name, size, Colors.CARD_WORDS, BOLD))
        if (c.line.isNotEmpty()) put(a.label(c.line, under, Colors.CARD_SOFT), 1)
    }

    /** One thing with one control: its tick, or the whole card when it opens something. */
    private fun card(c: FrontCards.Card): View = a.row {
        background = a.box(Colors.CARD, 0, 24); minimumHeight = a.dp(80); pad(a.dp(22), a.dp(10), a.dp(14), a.dp(10))
        put(words(c, 23f, 15.5f), 0, 0, WRAP, 1f)
        if (c.tick != null) put(tick(c), 8, a.dp(48), a.dp(48)) else {
            put(arrow(), 8, a.dp(24), a.dp(24))
            isClickable = true; isFocusable = true; contentDescription = t("{0}. {1}", tr(c.name), tr(c.line)); setOnClickListener { c.open?.invoke() }
        }
    }

    private fun list(all: List<FrontCards.Card>): View = a.col {
        background = a.box(Colors.CARD, 0, 24); pad(a.dp(22), a.dp(4), a.dp(14), a.dp(4))
        all.forEach { c ->
            put(a.row {
                minimumHeight = a.dp(52); pad(0, a.dp(4), 0, a.dp(4))
                put(words(c, 18f, 14f), 0, 0, WRAP, 1f)
                if (c.tick != null) put(tick(c), 8, a.dp(48), a.dp(48)) else {
                    put(arrow(), 8, a.dp(24), a.dp(24))
                    isClickable = true; isFocusable = true; background = press(Colors.CARD_WORDS); contentDescription = t("{0}. {1}", tr(c.name), tr(c.line)); setOnClickListener { c.open?.invoke() }
                }
            })
        }
    }

    private fun end(end: Front.End): View = a.col {
        background = a.box(Colors.CARD, 0, 24); minimumHeight = a.dp(80); gravity = Gravity.CENTER_VERTICAL; pad(a.dp(22), a.dp(10), a.dp(22), a.dp(10))
        end.until?.let { put(a.label(it, 23f, Colors.CARD_WORDS, BOLD)) }
        put(a.label(end.words, if (end.until == null) 18f else 15.5f, Colors.CARD_SOFT), 1)
    }

    private fun fold(n: Int): View = a.row {
        val said = if (open) t("Just the first one") else if (n == 1) t("And 1 more") else t("And {0} more", Say.number(n))
        id = View.generateViewId(); gravity = Gravity.CENTER; minimumHeight = a.dp(48); minimumWidth = a.dp(200); isClickable = true; isFocusable = true; background = press(Colors.ON_FLOOR)
        put(a.label(said, 15.5f, Colors.ON_FLOOR, MEDIUM), 0, WRAP)
        put(a.icon(R.drawable.ic_down, Colors.ON_FLOOR, 16).apply { if (open) rotation = 180f }, 6, a.dp(16), a.dp(16))
        contentDescription = said
        setOnClickListener { open = !open; a.draw(true) }
    }

    private fun find(): View = a.row {
        id = View.generateViewId()
        background = a.box(Colors.FIND_BOX, 0, 28); minimumHeight = a.dp(56); pad(a.dp(22), a.dp(8), a.dp(22), a.dp(8))
        put(a.icon(R.drawable.ic_search, Colors.CARD_WORDS, 22), 0, a.dp(22), a.dp(22))
        put(a.label("Find or add", 17f, Colors.CARD_WORDS, MEDIUM), 12, 0, WRAP, 1f)
        isClickable = true; isFocusable = true; contentDescription = t("Find or add"); setOnClickListener { find.open() }
    }

    private fun order(all: List<View>) = all.zipWithNext().forEach { (before, after) -> after.accessibilityTraversalAfter = before.id; before.accessibilityTraversalBefore = after.id }

    /** A column that tells the courtyard how much room is left for it, once the card, the fold and the box have had theirs. */
    private inner class Fitted(private val yard: Courtyard) : LinearLayout(a) {
        /** What the card takes while the list is shut, so opening it doesn’t squeeze the picture. 0 takes it as it is. */
        var closed = 0
        init { orientation = VERTICAL }
        override fun onMeasure(w: Int, h: Int) {
            var rest = 0
            for (i in 1 until childCount) {
                val c = getChildAt(i); val m = c.layoutParams as LayoutParams
                measureChildWithMargins(c, w, 0, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), 0)
                rest += m.topMargin + m.bottomMargin + if (i == 1 && closed > 0) closed - m.topMargin else c.measuredHeight
            }
            val port = a.port.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
            yard.room = port - rest
            super.onMeasure(w, h)
        }
    }

    private companion object {
        const val AGAIN = 500L
        /** Under this many dp of screen height, the words on the sky are one line. */
        const val SHORT = 520
    }
}
