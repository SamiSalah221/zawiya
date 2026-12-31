package com.samisalah.zawiya.ui

import android.graphics.Color
import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Islamic
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Prophetic
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Why
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Engine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/** The cream of the strips that ask for something, the gold of the picked day, and the ink on both. */
private val DOT = mapOf("fajr" to 0xFF8FA0D8.toInt(), "dhuhr" to 0xFF7DBDE0.toInt(), "asr" to 0xFFF2BC55.toInt(), "maghrib" to 0xFFE57B52.toInt(), "isha" to 0xFF8E9BE0.toInt())
/** The same five, deep enough to show on the gold. */
private val DEEP = mapOf("fajr" to 0xFF3B5190.toInt(), "dhuhr" to 0xFF1B6394.toInt(), "asr" to 0xFF7C4B12.toInt(), "maghrib" to 0xFF8C2F1E.toInt(), "isha" to 0xFF252C63.toInt())

/**
 * My day: the week, what wants them first, and the five parts of the day with one open. It only draws. [page] reads the day and keeps
 * the sheets, so a tap does here what it always did.
 */
internal class FiveDay(private val a: MainActivity, private val reads: DayPage) {
    private val s get() = a.sheets
    /** The part they opened, with the day and the current part at the time, so it goes back once either moves on. */
    private var picked: Triple<String, LocalDate, String>? = null
    private val parts = FiveParts(a, reads)

    fun reopened() { picked = null }

    fun draw(today: LocalDate) {
        if (a.levels.simple()) { a.day = null; reads.look(today); head(today, today, week = false); if (Engine.resting) excused(); a.levels.day(today, reads.shape); return }
        val d = a.day ?: today
        reads.look(d)
        val now = App.now(); val live = d == Engine.currentDay(now); val shape = reads.shape
        head(d, today, week = true)
        if (Engine.resting) excused()
        if (live) { strip(today); a.masjidPage.onDay(); a.saveMasjidCard() }

        // the part whose time it is, which before Fajr is the Fajr that's coming
        val on = if (!live) "" else if (now < shape.slots[0].adhan) Hours.FAJR.id else Skin.hour(now).id
        val things = parts.things(d, live, now)
        val open = picked?.takeIf { it.second == d && it.third == on }?.first
            ?: on.ifEmpty { Hours.all.firstOrNull { !things[it.id].isNullOrEmpty() }?.id ?: Hours.DHUHR.id }
        val closing = live && App.prefs.shows("sleep") && Engine.windingDown(now)
        for (h in Hours.all) {
            val mine = things[h.id].orEmpty()
            if (h.id == open) parts.opened(h, mine, d, live, now, current = h.id == on)
            else parts.closed(h, mine, d) {
                picked = Triple(h.id, d, on); a.draw(true)
                // the part that shut may have been above, so the new sky is brought back into sight
                a.scroll.post { a.nowAt?.let { a.reveal(it, a.scroll.scrollY) } }
            }
        }
        val wait = waiting(d, live)
        if (closing) night(today, wait) else if (wait.isNotEmpty()) waitStrip(wait, d)
        parts.under(d, live)
        val more = a.page.childCount
        a.levels.inset { a.levels.moreRow() }
        if ((a.page.getChildAt(more) as android.view.ViewGroup).childCount == 0) a.page.removeViewAt(more)
        ground()
        // what changes what's on the page without a tap: the sun coming up, and bedtime
        if (live) {
            // the open part counts down to the next adhan, and draws again then. Another one open does not, so it is watched for here
            val later = listOf(shape.sunrise, shape.bed - 30 * MIN, reads.next().at).filter { it > now }.minOrNull()
            if (later != null) { val was = a.each; a.each = { if (App.now() >= later) a.draw(true) else was() } }
        }
    }

    /** When the five parts are the last thing on the page they go right down to the bar, with no bare strip under them. */
    private fun ground() {
        val last = a.page.getChildAt(a.page.childCount - 1) ?: return
        val strip = (last.tag as? String)?.let { it == "cream" || it.startsWith("strip-") } == true
        if (!strip && last.tag != "body") return
        a.page.pad(0, 0, 0, 0)
        // the doorway of the bar stands over the middle of the bottom, so a button there keeps out from under it
        if (!strip) last.pad(0, a.dp(12), 0, a.dp(36))
    }

    // ---- the name of the day, and the week ----

    private fun head(d: LocalDate, today: LocalDate, week: Boolean): Unit = with(a) {
        val away = d != today
        val name = if (away) Say.weekday(d.dayOfWeek, TextStyle.FULL) else t("My day")
        val hijri = reads.shape.kind.hijri?.label ?: ""
        val narrow = big > 1.15f || resources.displayMetrics.widthPixels < dp(380)
        fun arrow(icon: Int, what: String, to: LocalDate) = row {
            gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t(what); background = press()
            setOnClickListener { go(to, today) }; put(icon(icon, ink.text, 22), 0, dp(22), dp(22))
        }
        a.page.put(row {
            pad(dp(18), dp(14), dp(6), dp(6))
            put(col {
                put(title(name, ink, 29f))
                val date = if (away) Say.long(d) else ""
                if (date.isNotEmpty()) put(label(date, 14f, ink.soft), 2)
                if (narrow && hijri.isNotEmpty()) put(label(hijri, 15f, ink.soft, MEDIUM), 2)
            }, 0, 0, WRAP, 1f)
            if (!narrow && hijri.isNotEmpty()) put(label(hijri, 15f, ink.text, MEDIUM), 8, WRAP)
            if (week) {
                put(arrow(R.drawable.ic_back, "Week before", d.minusWeeks(1)), 4, dp(48), dp(48))
                put(arrow(R.drawable.ic_next, "Week after", d.plusWeeks(1)), 0, dp(48), dp(48))
            } else pad(dp(18), dp(14), dp(18), dp(6))
        })
        if (away) a.page.put(row { pad(dp(18), 0, dp(18), dp(4)); put(link("Back to today", ink) { go(today, today) }, 0, WRAP) })
        // a special day, and what lasts all day
        val lines = listOfNotNull(reads.shape.kind.hijri?.let(Islamic::special)) + Engine.events(reads.shape).filter { it.allDay && !it.due }.map { it.title }
        if (lines.isNotEmpty()) a.page.put(label(lines.joinToString(" · ") { tr(it) }, 15f, ink.gold, MEDIUM) { pad(dp(18), 0, dp(18), dp(6)) })
        if (week) week(d, today)
    }

    private fun go(x: LocalDate, today: LocalDate) { a.day = x.takeIf { it != today }; a.draw() }

    private fun week(d: LocalDate, today: LocalDate): Unit = with(a) {
        val mon = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)); val z = Engine.zone
        val from = mon.atStartOfDay(z).toInstant().toEpochMilli(); val to = mon.plusDays(7).atStartOfDay(z).toInstant().toEpochMilli()
        val by = Calendars.events(a, from, to).groupBy { Engine.date(it.s) }
        val strip = WeekStrip(a) { step -> go(d.plusWeeks(step.toLong()), today) }.apply { pad(dp(2), dp(4), dp(2), dp(10)) }
        for (i in 0L..6L) {
            val x = mon.plusDays(i); val picked = x == d; val here = by[x].orEmpty()
            val n = here.count { it.solid }; val due = here.any { it.due }
            // a dot for each part of the day something of theirs falls in
            val dots = here.filter { it.solid || it.due }.map { Skin.hour(it.s).id }.distinct().sortedBy { id -> Hours.all.indexOfFirst { it.id == id } }.take(4)
            strip.put(col {
                gravity = Gravity.CENTER; minimumHeight = dp(76); pad(0, dp(8), 0, dp(8))
                if (picked) background = box(Hours.GOLD, 0, 18) else if (x == today) background = box(0, Hours.GOLD, 18)
                isClickable = true; isFocusable = true; isSelected = picked
                contentDescription = Say.long(x) + (if (n > 0) t(", {0}", Reports.plural(n, "event")) else "") + if (due) t(", something due") else ""
                setOnClickListener { go(x, today) }
                val c = if (picked) Hours.INK else ink.text
                put(label(Say.weekday(x.dayOfWeek, TextStyle.SHORT), 14f, c) { gravity = Gravity.CENTER; snug() })
                put(label("${x.dayOfMonth}", 20f, c, BOLD) { gravity = Gravity.CENTER; snug() })
                put(row { gravity = Gravity.CENTER; dots.forEachIndexed { k, id -> put(View(a).apply { background = box((if (picked) DEEP else DOT).getValue(id), 0, 3) }, if (k == 0) 0 else 3, dp(6), dp(6)) } }, 3, FILL, dp(6))
            }, 0, 0, WRAP, 1f)
        }
        a.page.put(strip)
    }

    // ---- the strips ----

    /** A cream strip with a picture, two short lines, and a button or small pictures. */
    private fun cream(pic: Pic?, name: CharSequence, sub: CharSequence, act: String?, more: CharSequence?, minis: List<Pic>, others: (() -> Unit)? = null, tap: () -> Unit): View = with(a) {
        row {
            pad(dp(16), dp(10), dp(14), dp(10)); minimumHeight = dp(62); background = box(Hours.CARD, 0, 0); tag = "cream"
            val under = big > 1.3f
            if (pic != null) put(mini(pic, 48), 0, dp(48), dp(48))
            val button = act?.let {
                label(it, 15f, ink.onAccent, BOLD) {
                    gravity = Gravity.CENTER; minHeight = dp(48); minWidth = dp(64); background = box(ink.bg, 0, 24); setTextColor(Hours.CARD); pad(dp(18), 0, dp(18), 0)
                    isClickable = true; isFocusable = true; contentDescription = t("{0}: {1}", it, tr(name)); setOnClickListener { tap() }
                }
            }
            put(col {
                put(label(name, 16.5f, Hours.CARD_WORDS, BOLD))
                if (sub.isNotEmpty()) put(label(sub, 13.5f, Hours.CARD_SOFT), 1)
                if (more != null) put(label(more, 13.5f, Hours.CARD_WORDS, BOLD) {
                    gravity = Gravity.CENTER; minHeight = dp(48); minWidth = dp(64); background = box(Color.TRANSPARENT, Hours.CARD_SOFT, 24); pad(dp(14), 0, dp(14), 0)
                    isClickable = true; isFocusable = true; contentDescription = t("{0}. {1}", more, t("What’s waiting")); setOnClickListener { others?.invoke() }
                }, 6, WRAP)
                if (under) {
                    if (button != null) put(button, 8, WRAP)
                    if (minis.isNotEmpty()) put(row { minis.forEachIndexed { k, p -> put(mini(p, 36), if (k == 0) 0 else 6, dp(36), dp(36)) } }, 8)
                }
            }, if (pic != null) 12 else 0, 0, WRAP, 1f)
            if (!under) {
                if (button != null) put(button, 10, WRAP)
                minis.forEachIndexed { k, p -> put(mini(p, 36), if (k == 0) 10 else 6, dp(36), dp(36)) }
            }
            if (act == null) {
                isClickable = true; isFocusable = true; foreground = press(Hours.INK); setOnClickListener { tap() }
                contentDescription = if (sub.isEmpty()) tr(name) else t("{0}. {1}", tr(name), tr(sub))
            }
        }
    }

    private fun excused() {
        a.page.put(cream(Pic.MOON, "Not praying these days", "Nothing closes for prayer, and nothing is owed", "I’m back", null, emptyList()) { Engine.setRest(false); a.draw(true) })
    }

    /** The one thing that matters most. The next shows once this one is dealt with. */
    fun strip(today: LocalDate) {
        // a lock that was on and has gone off comes first, then the adhan that didn't come, then the other permissions, then the rest. Travel lasts and the nice-to-haves
        // are never done, so they wait behind the others
        val todo = a.todo(); val off = App.prefs.lockWas == true && todo.any { it.id == "lock" && it.must }; val must = todo.any { it.must }
        val all = reads.warnings(today, false).filter { it.id != "rest" }.sortedBy { when (it.id) { "setup" -> if (off) 0 else if (must) 2 else 5; "calls" -> 1; "travel" -> 4; else -> 3 } }
        val w = all.firstOrNull() ?: return
        val more = if (all.size > 1) t("1 of {0}", Say.number(all.size)) else null
        a.page.put(cream(picFor(w.id), w.title, w.sub, w.act, more, emptyList(), { waitingFor(all) }, w.tap))
    }

    private fun picFor(id: String) = when (id) { "setup" -> Pic.GEAR; "calls" -> Pic.ADHAN; "semester" -> Pic.TERM; "travel" -> Pic.PLANE; "risk" -> Pic.CLOCK; "move" -> Pic.CALENDAR; else -> Pic.BROOM }

    /** Everything behind "1 of 3", each with its picture, its words and its button. */
    private fun waitingFor(all: List<DayPage.Notice>) = s.show {
        put(a.title("What’s waiting", Night, 22f), 18)
        all.forEachIndexed { k, w -> put(cream(picFor(w.id), w.title, w.sub, w.act, null, emptyList()) { s.close(); w.tap() }.apply { background = a.box(Hours.CARD, 0, 18); tag = "waiting-${w.id}" }, if (k == 0) 14 else 8) }
        put(a.button("Close", Night, false) { s.close() }, 16)
    }

    /** Everything that didn't fit today. */
    private fun waiting(d: LocalDate, live: Boolean) = reads.plan.entries.mapNotNull { it.task?.id }.toSet().let { on ->
        (if (live) reads.plan.waiting else emptyList()).filter { it.id !in on }.distinctBy { it.id }
    }

    private fun waitStrip(wait: List<com.samisalah.zawiya.core.Task>, d: LocalDate) {
        a.page.put(cream(null, t("Not on today yet, {0}", Say.number(wait.size)), "", null, null, wait.take(4).map(parts::picOf)) { waitSheet(wait, d) })
    }

    private fun waitSheet(wait: List<com.samisalah.zawiya.core.Task>, d: LocalDate) = s.show {
        put(a.title("Not on today", Night, 22f), 18); put(a.small("None of these are on today’s plan. Tap one to change it.", Night), 5)
        wait.forEachIndexed { i, x -> put(parts.taskRow(x, d), if (i == 0) 14 else 8) }
        put(a.button("Close", Night, false) { s.close() }, 16)
    }

    // ---- near bedtime ----

    private fun night(today: LocalDate, wait: List<com.samisalah.zawiya.core.Task>) {
        val shape = reads.shape
        val line = t("In bed by {0}, up at {1}", Engine.hm(shape.bed), Engine.hm(shape.nextWake))
        a.page.put(cream(Pic.SLEEP, line, "", null, null, emptyList()) {
            val own = App.prefs.adhkar == "own"; val now = App.now()
            s.list("The day is closing", t("In bed by {0}, up at {1}. He slept early, for the end of the night.", Engine.hm(shape.bed), Engine.hm(shape.nextWake)), listOfNotNull(
                if (App.prefs.adhkar != "none" && App.prefs.shows("adhkar")) Sheets.Row("Bedtime adhkar", "", R.drawable.ic_adhkar, Pic.BEADS.color) {
                    if (own) com.samisalah.zawiya.guard.Apps.intent(a, com.samisalah.zawiya.guard.Apps.Tool.ADHKAR)?.let(a::startActivity) ?: a.open("adhkar sleep") else a.open("adhkar sleep")
                } else null,
                Sheets.Row("Tomorrow", "", R.drawable.ic_calendar, Pic.CALENDAR.color, Pic.MORNING) { a.day = today.plusDays(1); a.draw() },
                if (now < shape.bed + 4 * com.samisalah.zawiya.core.HOUR) Sheets.Row("I have to work tonight", "", R.drawable.ic_clock, Pic.CLOCK.color) {
                    App.prefs.late = "$today ${maxOf(now, shape.bed) + 2 * com.samisalah.zawiya.core.HOUR}"; a.draw(true); s.say("Bedtime moved two hours. Fajr didn’t.")
                } else null,
                if (wait.isNotEmpty()) Sheets.Row(t("Not on today yet, {0}", Say.number(wait.size)), "", R.drawable.ic_check, Pic.WORK.color, Pic.WORK) { waitSheet(wait, today) } else null))
        })
    }

    /** New to Islam: the five skies, one under another. */
    fun skies(today: LocalDate, first: Boolean) = parts.skies(today, first)
}

/** A week that a swipe turns. It answers for itself sideways, so the swipe between tabs leaves it alone. */
@SuppressLint("ViewConstructor")
private class WeekStrip(c: Context, private val turn: (Int) -> Unit) : LinearLayout(c) {
    private val slop = ViewConfiguration.get(c).scaledTouchSlop * 2
    private var x0 = 0f; private var y0 = 0f
    init { orientation = HORIZONTAL; isClickable = true; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun canScrollHorizontally(direction: Int) = true
    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { x0 = e.x; y0 = e.y }
        val across = e.actionMasked == MotionEvent.ACTION_MOVE && abs(e.x - x0) > slop && abs(e.x - x0) > abs(e.y - y0) * 1.5f
        if (across) parent?.requestDisallowInterceptTouchEvent(true)
        return across
    }
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { x0 = e.x; y0 = e.y }
        if (e.actionMasked == MotionEvent.ACTION_UP && abs(e.x - x0) > context.dp(48) && abs(e.x - x0) > abs(e.y - y0))
            // toward the start of the line is the week after
            turn(if ((e.x < x0) != RTL) 1 else -1)
        return true
    }
}

/** A picture on its color, small. */
fun Context.mini(pic: Pic, size: Int): View = FrameLayout(this).apply {
    tag = pic; background = box(pic.color, 0, size * 3 / 10); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    val w = dp(size) * 72 / 100
    addView(View(context).apply { background = context.getDrawable(pic.res); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, FrameLayout.LayoutParams(w, w * 7 / 10, Gravity.CENTER))
    minimumWidth = dp(size); minimumHeight = dp(size)
}
