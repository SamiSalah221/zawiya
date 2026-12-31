package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Clear
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Span
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.TaskPic
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate
import java.time.format.TextStyle

/** Adding something, and changing it: its name, a picture for what it is, and a sun for when. Everything else is under More. */
internal class PlusSheet(private val a: MainActivity) {
    private val s get() = a.sheets
    private val ink: Ink get() = Night

    private class Kind(val name: String, val pic: Pic)
    private val kinds = listOf(Kind("Task", Pic.WORK), Kind("Call", Pic.CALL), Kind("Study", Pic.KLASS), Kind("Errand", Pic.BAG), Kind("Meal", Pic.MEAL), Kind("Family", Pic.PEOPLE))

    /** [t] is what’s being changed, [first] a name to start with, and [from] the part of My day they came from. */
    fun show(t: Task?, first: String = "", from: String? = null): Unit = with(a) {
        val today = Engine.currentDay()
        // the day they’re looking at, when they came from a part of it
        val looking = a.day?.takeIf { it.isAfter(today) } ?: today
        // a part that is today or later is lit. One whose day has gone by is empty again
        var part: String? = if (t == null) from else t.partOn(today)
        /** The day for the part, when one has been picked: by them, or by the day of My day they came from. */
        var chosen: LocalDate? = if (t == null) looking.takeIf { from != null } else t.partDay?.takeIf { !it.isBefore(today) }
        /** [chosen] was picked with no sun lit, so it’s their deadline. */
        var asDeadline = false
        var due: LocalDate? = t?.due
        var week = due == today.plusDays(6)
        var chose = false
        var moved = t == null
        var pic: String? = t?.pic
        var mins: Int? = t?.minutes ?: if (t == null) 30 else null
        var pr = t?.priority ?: 2
        var more = false

        // no content description: a screen reader would say it in place of what they typed
        val name = field(t?.title ?: first, "Its name").apply {
            imeOptions = EditorInfo.IME_ACTION_DONE
        }

        /** The day it’s kept for with no sun lit, with or without a deadline. “Any time” under More is how to say no day. */
        fun stays(): LocalDate? = if (part != null) null else Task.sunless(today, chosen, asDeadline, due == null && !chose && (t == null || t.partDay != null))

        /** The day for the lit sun. A part of today that the clock has passed means tomorrow’s. */
        fun on(): LocalDate? {
            val p = part ?: return null
            val d = chosen?.takeIf { !it.isBefore(today) } ?: today
            return if (d == today && !Engine.shape(today).left(p, App.now())) today.plusDays(1) else d
        }
        fun called(p: String, d: LocalDate?) = tr(Engine.shape(d ?: today).slots.first { it.prayer.id == p }.label).toString()
        fun dayName(d: LocalDate) = if (d == today) tr("Today").toString() else if (d == today.plusDays(1)) tr("Tomorrow").toString() else if (d.isBefore(today) || d.isAfter(today.plusDays(6))) Say.short(d) else Say.weekday(d.dayOfWeek, TextStyle.FULL)

        fun putOn(p: String, day: LocalDate) = if (day == today) t("Put it on {0}", called(p, day))
            else if (day == today.plusDays(1)) t("Put it on tomorrow’s {0}", called(p, day)) else t("Put it on {0}, {1}", called(p, day), dayName(day))

        s.show {
            val whatBox = col(); val whenBox = col(); val putBox = col(); val moreBox = col()
            fun heading(s: String) = label(s, 19f, ink.text, BOLD) { isAccessibilityHeading = true }

            fun what() {
                whatBox.removeAllViews()
                // nothing is picked for them: a new one has no ring until they tap, and an old one shows what it wears
                val worn = if (t == null) pic?.let(Pic::of) else Pic.of(TaskPic.of(name.text.toString(), pic))
                val all = kinds + listOfNotNull(worn?.takeIf { w -> kinds.none { it.pic == w } }?.let { Kind("As it is", it) })
                val list = all.map { k -> Card(k.name, k.pic, ring = worn == k.pic, tag = "kind-${k.pic.id}") { pic = if (pic == k.pic.id) null else k.pic.id; what() } }
                whatBox.cards(across(list, 3, resources.displayMetrics.widthPixels - dp(44)), list)
                list.forEach { c -> whatBox.findViewWithTag<View>(c.tag)?.isSelected = c.ring }
            }

            var button: () -> Unit = {}
            var days: () -> Unit = {}
            fun suns() {
                whenBox.removeAllViews()
                val shape = Engine.shape(on() ?: today)
                val cells = Hours.all.map { h ->
                    val label = tr(shape.slots.first { it.prayer.id == h.id }.label).toString()
                    sun(h, label, part == h.id) {
                        part = if (part == h.id) null else h.id; moved = true
                        suns(); button(); days()
                    }
                }
                // five across where every name has room, else three, else two
                val paint = Paint().apply { typeface = BOLD; textSize = 13.5f * resources.displayMetrics.scaledDensity }
                val word = Hours.all.maxOf { h -> paint.measureText(tr(shape.slots.first { it.prayer.id == h.id }.label).toString()) }
                val wide = resources.displayMetrics.widthPixels - dp(44)
                val n = listOf(5, 3, 2).firstOrNull { (wide - (it - 1) * dp(7)) / it >= maxOf(dp(48).toFloat(), word + dp(4)) } ?: 1
                cells.chunked(n).forEachIndexed { i, some ->
                    whenBox.put(row {
                        isBaselineAligned = false; gravity = Gravity.TOP
                        some.forEachIndexed { k, c -> put(c, if (k == 0) 0 else 7, 0, WRAP, 1f) }
                        repeat(n - some.size) { put(android.widget.Space(a), 7, 0, FILL, 1f) }
                    }, if (i == 0) 0 else 10)
                }
                // what Save will do with the sun, and nothing when it leaves the day as it is
                val p = part; val day = on()
                val was = t?.partOn(today); val wasDay = t?.partDay.takeIf { was != null }
                val by = due; val kept = stays()?.takeIf { by == null || by.isAfter(today) }
                val line = when {
                    !moved || (t != null && p == was && day == wasDay) -> null
                    p != null && (chosen ?: today) == today && day != today -> t("{0} has passed today, so it goes on tomorrow’s.", called(p, today))
                    p != null -> if (t == null) null else putOn(p, day!!)
                    was != null && kept == today && by == null -> t("It comes off {0}, and finds a spot today.", called(was, wasDay))
                    was != null && kept == today.plusDays(1) -> t("It comes off {0}, and waits for tomorrow.", called(was, wasDay))
                    was != null && kept != null && kept != today -> t("It comes off {0}, and waits for {1}.", called(was, wasDay), dayName(kept))
                    was != null -> t("It comes off {0}.", called(was, wasDay))
                    kept == today.plusDays(1) -> tr("It waits for tomorrow.").toString()
                    kept != null && kept != today -> t("It waits for {0}.", dayName(kept))
                    else -> null
                }
                if (line != null) whenBox.put(label(line, 14f, ink.soft), 8)
            }

            fun save() {
                val n = name.text.toString().trim()
                if (n.isEmpty()) { name.error = tr("Say what it is"); name.requestFocus(); return }
                val same = App.store.tasks().firstOrNull { it.id != t?.id && Clear.same(it.title, n) }
                // a sun never touches the deadline, and an untouched one stays as it was
                // a part whose day went by stays on it as it is: that is how it keeps finding a spot
                val day = if (!moved) t?.partDay else on() ?: stays()
                val sun = when {
                    !moved -> t?.part
                    part != null -> part
                    due == null && day == null && (chose || t?.part == Task.ANY_TIME) -> Task.ANY_TIME
                    else -> null
                }
                val lit = part
                val x = (t ?: Task("z" + App.now(), n, mins, due, pr, made = App.now())).copy(title = n, minutes = mins, due = due, priority = pr, pic = pic, part = sun, partDay = day)
                App.store.putTask(x); s.close(); a.draw(true)
                val plan = Engine.planDay(today).entries
                val at = plan.firstOrNull { it.task?.id == x.id }
                s.say(when {
                    same != null -> t("Added. You already have one called “{0}”.", same.title)
                    moved && lit != null && day == today && at != null -> {
                        val crowded = plan.any { it !== at && it.title != "Sleep" && Span(it.s, it.e).hits(Span(at.s, at.e)) } || at.s >= Engine.shape(today).part(lit).e
                        if (crowded) t("It’s on {0} at {1}, though there’s little room.", called(lit, day), Engine.hm(at.s)) else t("It’s on {0} at {1}.", called(lit, day), Engine.hm(at.s))
                    }
                    moved && lit != null && day != null && day.isAfter(today) -> t("It’s on {0}, {1}.", called(lit, day), dayName(day))
                    at != null -> t("It’s at {0}.", Engine.hm(at.s))
                    due == today || day == today -> tr("There’s no room left today, so it waits below.").toString()
                    else -> tr("Saved for later.").toString()
                })
            }

            button = {
                putBox.removeAllViews()
                val p = part; val day = on(); val by = due
                val words = when {
                    t != null -> "Save"
                    p != null -> putOn(p, day!!)
                    by == today || by == null && stays() == today -> "Put it on my day"
                    by == null -> "Keep it for later"
                    else -> t("Add it, due {0}", dayName(by))
                }
                putBox.put(goldButton(words) { save() }.apply { tag = "put" })
            }

            fun more() {
                moreBox.removeAllViews()
                moreBox.put(row {
                    minimumHeight = dp(48); gravity = Gravity.CENTER; isClickable = true; isFocusable = true; background = press(); tag = "more"
                    contentDescription = if (more) t("Less") else t("More")
                    put(label(if (more) "Less" else "More", 16f, ink.text, BOLD), 0, WRAP)
                    setOnClickListener { more = !more; more() }
                })
                if (!more) return
                fun part2(title: String, w: View) { moreBox.put(label(title, 15f, ink.soft, MEDIUM), 14); moreBox.put(w, 8) }
                // six across are too narrow to tap on a small screen
                moreBox.put(label("How long?", 15f, ink.soft, MEDIUM), 14)
                listOf(15, 30, 45, 60, 90, 120).chunked(if (resources.displayMetrics.widthPixels < dp(380)) 3 else 6).forEach { some ->
                    moreBox.put(pills(some, mins ?: 0, { if (it % 60 == 0) t("{0} h", it / 60) else "$it" }) { mins = it; more() }, 8)
                }
                val soon = listOf<Pair<String, LocalDate?>>("Today" to today, "Tomorrow" to today.plusDays(1), "This week" to today.plusDays(6), "Any time" to null)
                fun pick(d: LocalDate?, loose: Boolean, wholeWeek: Boolean = false) {
                    moved = true
                    // with a sun lit a day is the day for that sun. “This week” and “Any time” are no day, so they take the sun off
                    if (part != null && !loose) { chosen = d; asDeadline = false }
                    else {
                        due = d; week = wholeWeek; chose = true; asDeadline = true
                        chosen = d.takeUnless { loose }
                        if (loose) part = null
                    }
                    suns(); button(); more()
                }
                val none = "" to LocalDate.MIN
                // the sun’s day while one is lit, else the deadline
                val lit = on() ?: due ?: stays()
                val whole = week && part == null
                val now = soon.firstOrNull { (w, d) -> d == lit && (w != "This week" || whole) } ?: none
                part2("Which day?", pills(soon, now, { it.first }) { (w, d) -> pick(d, w == "This week" || w == "Any time", w == "This week") })
                val rest = (2L..6L).map { today.plusDays(it) }
                moreBox.put(pills(rest, lit?.takeIf { it in rest && !(whole && it == today.plusDays(6)) } ?: LocalDate.MIN, { Say.weekday(it.dayOfWeek, TextStyle.SHORT) }) { pick(it, false) }, 8)
                part2("How much does it matter?", pills(listOf(1, 2, 3), pr, { when (it) { 1 -> "A lot"; 2 -> "Normal"; else -> "Whenever" } }) { pr = it; more() })
                if (t != null) return
                fun other(pic: Pic, title: String, sub: String, go: () -> Unit) = moreBox.put(creamRow(pic, title, sub) { s.close(); go() }, 8)
                moreBox.put(label("Something else", 15f, ink.soft, MEDIUM), 14)
                // what they typed goes along
                fun typed() = name.text.toString().trim()
                other(Pic.GYM, "Somewhere to be", "The gym, a visit. The phone can stay closed until you’re there") { a.places.lockIn(null, typed()) }
                other(Pic.TIMER, "Work on one thing now", "Closes the phone while you do it") { a.tasks.work(typed()) }
                other(Pic.QURAN, "Quran pages", Engine.pagesToday().let { (n, g) -> if (n >= g) "Today’s are done" else t("{0} left today", com.samisalah.zawiya.core.Reports.plural(g - n, "page")) }) { a.open("quran") }
                other(Pic.TICK, "A daily habit", "Small and steady") { a.open("habits"); typed().let { if (it.isNotEmpty()) HabitsPage(a).own(it) } }
                other(Pic.DUAS, "Someone to make dua for", "They come up between the adhan and the iqamah") { a.duas.edit(null, typed()) }
                other(Pic.CALENDAR, "Something from outside", "A calendar, or a list of tasks") { a.tasks.outside() }
                other(Pic.ABOUT, "Find anything", "") { a.find(typed()) }
            }

            put(name, 16)
            put(heading("What is it?"), 16); put(whatBox, 10)
            put(heading("When?"), 16); put(whenBox, 10)
            put(putBox, 16)
            put(moreBox, 8)
            put(link("Cancel", ink) { s.close() }.apply { gravity = Gravity.CENTER }, 0)
            // done on the keyboard only puts it down, so the pictures and suns are in sight
            name.setOnEditorActionListener { v, _, _ -> context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(v.windowToken, 0); v.clearFocus(); what(); true }
            days = { more() }
            what(); suns(); button(); more()
        }
    }

    /** One part of the day as a small arch of its sky, its name under it, and a gold edge on the one picked. */
    private fun sun(h: Hour, name: String, on: Boolean, tap: () -> Unit): View = a.col {
        gravity = Gravity.CENTER_HORIZONTAL; isClickable = true; isFocusable = true; tag = "sun-${h.id}"; isSelected = on
        contentDescription = name; background = press(); setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK); tap() }
        put(SunArch(a, h, on), 0, FILL, a.dp(84))
        put(a.label(name, 13.5f, ink.text, if (on) BOLD else TEXT) { gravity = Gravity.CENTER; maxLines = 1 }, 5)
    }
}

@SuppressLint("ViewConstructor")
private class SunArch(c: Context, hour: Hour, private val on: Boolean) : View(c) {
    private val art = SkyArt(c, hour, .72f, false, 9)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Hours.GOLD }
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    private fun arch(inset: Float) {
        val box = RectF(inset, inset, width - inset, height - inset)
        val top = box.width() / 2; val low = context.dp(10).toFloat()
        path.reset(); path.addRoundRect(box, floatArrayOf(top, top, top, top, low, low, low, low), Path.Direction.CW)
    }

    override fun onDraw(g: Canvas) {
        arch(if (on) context.dp(5).toFloat() else context.dp(2).toFloat())
        g.save(); g.clipPath(path); art.setBounds(0, 0, width, height); art.draw(g); g.restore()
        if (!on) return
        val w = context.dp(3).toFloat()
        p.strokeWidth = w; arch(w / 2); g.drawPath(path, p)
    }
}
