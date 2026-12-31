package com.samisalah.zawiya.ui

import android.graphics.Color
import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Letter
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Semester
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Semesters
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

/** The whole term of classes against every prayer: what needs a plan, when, and an email to ask for ten minutes. */
internal class SemesterPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private fun c(i: Int) = POINTS[i].second
    private var unfolded = false
    /** Which prayer the picture shows, for the class it was picked on. */
    private var seen: Pair<String, Prayer>? = null

    fun room(name: String): Boolean {
        when {
            name == "semester" -> term()
            name.startsWith(CLASS) -> one(name.removePrefix(CLASS))
            name.startsWith(LETTER) -> letter(name.removePrefix(LETTER))
            else -> return false
        }
        return true
    }

    /** A new answer is in. Someone in the middle of writing isn't interrupted. */
    private fun fresh() { if (!a.isDestroyed && (a.sheets.showing || a.currentFocus !is EditText)) a.draw(true) }
    private fun color(f: Semester.Fit) = when (f) { Semester.Fit.PLAN -> ink.warn; Semester.Fit.TIGHT -> ink.gold; else -> c(3) }
    private fun waiting() = page.put(a.body(if (Semesters.failed) "Zawiya couldn’t read your calendars just now. Try again in a minute." else "Going through every day of it.", ink), 26)

    // ---- the answer ----

    private fun term() {
        with(a) {
            Semesters.seen(); val p = App.prefs
            head("Your semester", "Every class or shift ahead, held up against every prayer.", pic = picFor("semester").takeIf { !p.placed || !Calendars.any(this) && p.classes.isEmpty() })
            if (!p.placed) { page.put(body("First Zawiya needs to know where you pray.", ink), 22); page.put(button("Use my location", ink, true) { locate() }, 18); page.put(button("Add my masjid instead", ink, false) { places.masjid(null) }, 12); return }
            if (!Calendars.any(this) && p.classes.isEmpty()) { empty(); return }
            val r = Semesters.term(this, ::fresh); if (r == null) { waiting(); return }
            page.put(title(if (r.classes.isEmpty()) "Nothing repeats in these dates." else r.summary, ink, 24f), 24)
            page.put(link(t("Checked {0} to {1}. Change the dates", Say.short(r.from), Say.short(r.to)), ink) { dates() }, 2, WRAP)
            val by = r.classes.groupBy { it.fit }
            by[Semester.Fit.PLAN]?.let { section("Needs a plan", top = 16); it.forEach(::card) }
            by[Semester.Fit.TIGHT]?.let { section("Good to know"); it.forEach(::card) }
            if (r.once.isNotEmpty()) { section("Just once"); r.once.forEach(::card) }
            by[Semester.Fit.FINE]?.let { l ->
                page.put(item(t("{0} with room for every prayer", if (l.all { it.course.work }) Reports.plural(l.size, "shift") else Reports.plural(l.size, "class")), if (unfolded) "Tap to fold them away" else "Tap to see them", ink, mini(Pic.TICK, 44)) { unfolded = !unfolded; draw(true) }, 24)
                if (unfolded) l.forEach { j -> page.put(item(j.course.title, j.course.line, ink, rowTile(Pic.TERM)) { open(CLASS + j.course.id) }, 2) }
            }
            if (r.fridays && p.semesterJumuah) page.put(item("Add your Jumu’ah times", "Then Fridays are checked too", ink, mini(Pic.MASJID, 44)) { open("masjid") }, 14)
            page.put(picRow(Pic.EDIT, "Type a class in", "Good for trying out a schedule before you sign up") { form(null) }, 24)
            if (p.masajid.isNotEmpty()) page.put(switch("Check Jumu’ah", "Turn it off if you pray Dhuhr on Fridays", p.semesterJumuah, icon = rowTile(Pic.MINBAR)) { p.semesterJumuah = it; draw(true) }, 14)
            if (r.left > 0) page.put(link(t("{0} left out. Bring back", Reports.plural(r.left, "thing")), ink) { p.semesterOut = emptySet(); draw(true) }, 10, WRAP)
            if (r.missing > 0) page.put(small(t("There are {0} when the sun doesn’t rise or set where you are. Ask your masjid how they pray on those.", Reports.plural(r.missing, "day")), ink), 16)
            if (p.away) p.masajid.firstOrNull()?.let { page.put(small(t("You’re away from home, so this goes by {0}. If your phone is on another time zone, look again when you’re back.", it.name), ink), 16) }
            page.put(small("Prayer times months ahead are worked out from the sun, so your masjid’s can be a few minutes off from these.", ink), 16)
        }
    }

    private fun empty() = with(a) {
        page.put(card(ink) {
            put(label("Bring in your classes first", 19f, ink.text, BOLD))
            put(small("Most schools give a calendar link, and so do many jobs. Once it’s in, Zawiya goes through every class and every prayer until the term ends, clock changes too.", ink), 5)
        }, 24)
        page.put(picRow(picFor("calendars"), "Add a calendar", "From your phone, or a link", gold = true) { open("calendars") }, 18)
        page.put(picRow(Pic.EDIT, "Type a class in", "Good for trying out a schedule before you sign up") { form(null) }, 12)
    }

    /** What happens, when, and the way through. */
    private fun LinearLayout.finding(f: Semester.Finding, top: Int) = put(a.row {
        gravity = Gravity.TOP
        put(View(a).apply { background = a.box(color(f.fit), 0, 5) }, 0, a.dp(10), a.dp(10)); (getChildAt(0).layoutParams as LinearLayout.LayoutParams).topMargin = a.dp(7)
        put(a.col { put(a.label(f.what, 16f, ink.text, MEDIUM)); put(a.small(f.whenever, ink), 2); if (f.how.isNotEmpty()) put(a.label(f.how, 15f, ink.text), 6) }, 12, 0, WRAP, 1f)
    }, top)

    private fun card(j: Semester.Judged) = with(a) {
        page.put(card(ink) {
            isClickable = true; isFocusable = true; foreground = press(); setOnClickListener { open(CLASS + j.course.id) }
            contentDescription = t("{0}. {1}", j.course.title, j.course.line) + ". " + j.hard.joinToString(" ") { "${it.what} ${it.whenever} ${it.how}" }
            put(row { put(mini(Pic.TERM, 46).apply { (background as android.graphics.drawable.GradientDrawable).setStroke(dp(3), color(j.fit)) }, 0, dp(46), dp(46)); put(col { put(label(j.course.title, 18f, ink.text, BOLD)); put(small(j.course.line, ink), 1) }, 14, 0, WRAP, 1f); put(icon(R.drawable.ic_next, ink.soft, 20), 8, dp(20), dp(20)) })
            j.hard.take(3).forEach { finding(it, 14) }
            if (j.hard.size > 3) put(small(t("And {0} more", j.hard.size - 3), ink), 12)
        }, 12)
    }

    // ---- one class ----

    private fun one(id: String) {
        with(a) {
            val r = Semesters.term(this, ::fresh); val j = r?.find(id)
            if (j == null) { head("Your semester"); if (r == null) waiting() else page.put(body("That one isn’t in these dates.", ink), 26); return }
            val k = j.course; val asks = j.hard.filter { it.ask }; val typed = App.prefs.classes.firstOrNull { it.key == id }
            head(k.title, k.line); if (!k.once) page.put(small(k.span, ink), 2)
            if (j.hard.isEmpty()) page.put(label("Every prayer has room.", 19f, ink.text, BOLD), 22)
            else page.put(card(ink) { j.hard.forEachIndexed { i, f -> finding(f, if (i == 0) 0 else 18) } }, 22)
            if (asks.isNotEmpty()) {
                page.put(picRow(Pic.LETTER, if (k.work) "Write to my manager" else "Write to the professor", "A short email, ready for you to change", gold = true) { write(k, k.work) }, 18)
                page.put(link(if (k.work) "Write to a professor instead" else "Write to a manager instead", ink) { write(k, !k.work) }, 4, WRAP)
                if (!k.work && k.first.isAfter(Engine.date())) page.put(small("It hasn’t started yet, so another section might sit better with the prayers.", ink), 8)
                if (!k.work && asks.any { it.jumuah }) page.put(small("Many campuses have a Jumu’ah of their own, closer and at other times. The Muslim students there will know.", ink), 8)
                if (asks.any { !it.jumuah }) page.put(small("Zawiya doesn’t suggest joining two prayers for this. Scholars differ on it, so ask yours.", ink), 8)
            }
            picture(r, j)
            val rest = j.findings.filter { it.fit == Semester.Fit.FINE }
            if (rest.isNotEmpty()) { section("The rest of its prayers"); rest.forEach { page.put(label(it.what, 15.5f, ink.text), 8) } }
            r.clocks(k)?.let { page.put(small(t("The clocks change on {0}, and prayer times jump with them.", Say.long(it)), ink), 16) }
            if (typed != null) { page.put(button("Change it", ink, false) { form(typed) }, 26); page.put(link("Remove it", ink) { val was = App.prefs.classes; App.prefs.classes = was - typed; back(); s.say("Removed.", "Undo") { App.prefs.classes = was; draw(true) } }, 6, WRAP) }
            else page.put(link("Leave it out of this check", ink) { val was = App.prefs.semesterOut; App.prefs.semesterOut = was + id; back(); s.say("Left out. It’s still on your day.", "Undo") { App.prefs.semesterOut = was; draw(true) } }, 22, WRAP)
        }
    }

    /** The prayer's time moving through the term, against a class that doesn't move. */
    private fun picture(r: Semester.Term, j: Semester.Judged) {
        val all = (j.hard + j.findings).filter { !it.jumuah }.map { it.prayer }.distinct(); if (j.course.once || all.isEmpty()) return
        val now = seen?.takeIf { it.first == j.course.id && it.second in all }?.second ?: all[0]; val pic = Semester.picture(r, j, now); if (pic.weeks.size < 2) return
        with(a) {
            section("Through the term"); if (all.size > 1) page.put(pills(all.sorted(), now, { it.label }) { seen = j.course.id to it; draw(true) }, 12)
            page.put(card(ink) {
                pad(dp(14), dp(16), dp(14), dp(14)); put(TermView(this@with, pic))
                fun key(color: Int, w: String) = put(row { put(View(a).apply { background = box(color, 0, 3) }, 0, dp(12), dp(12)); put(small(w, ink), 9, 0, WRAP, 1f) }, 6)
                put(View(a), 4, FILL, 1); key(TermView.CLASS, if (j.course.work) "Your shift, week by week" else "Your class, week by week"); if (pic.weeks.any { it.fit != Semester.Fit.PLAN }) key(ink.gold, t("The time for {0}", now.label)); if (pic.weeks.any { it.fit == Semester.Fit.PLAN }) key(Hours.COVERED, "Weeks when all of it is covered")
            }, 12)
        }
    }

    // ---- the email ----

    private class Draft(var subject: String, var body: String)
    // kept while he writes, one for each language, so leaving and coming back loses nothing
    private val drafts = HashMap<String, Draft>()
    private var english = true

    private fun write(k: Semester.Course, boss: Boolean) = a.open(LETTER + (if (boss) "work/" else "class/") + k.id)

    private fun letter(x: String) {
        with(a) {
            val boss = x.startsWith("work/"); val en = english || Words.lang == Lang.EN; val key = "$x/$en"
            head(if (boss) "Write to my manager" else "Write to the professor", "Change anything you like. Zawiya never sends it, you do.")
            var d = drafts[key]
            if (d == null) {
                val r = Semesters.term(this, ::fresh); if (r == null) { waiting(); return }
                val w = r.find(x.substringAfter('/'))?.let { Letter.write(it, boss, en) }; if (w == null) { page.put(body("There’s nothing to ask about this one anymore.", ink), 26); return }
                d = Draft(w.subject, w.body); drafts[key] = d
            }
            val now = d
            if (Words.lang != Lang.EN) page.put(pills(listOf(true, false), en, { if (it) Lang.EN.label else Words.lang.label }) { english = it; draw(true) }, 20)
            fun part(name: String, was: String, lines: Int, set: (String) -> Unit): EditText {
                page.put(label(name, 15f, ink.soft, MEDIUM), 20)
                return field(was, name, ink, lines).apply {
                    contentDescription = t(name); if (en) { textDirection = View.TEXT_DIRECTION_LTR; textAlignment = View.TEXT_ALIGNMENT_TEXT_START }
                    addTextChangedListener(object : TextWatcher { override fun afterTextChanged(e: Editable) = set(e.toString()); override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit; override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit })
                    page.put(this, 8)
                }
            }
            part("Subject", now.subject, 1) { now.subject = it }; part("The email", now.body, 12) { now.body = it }
            page.put(small("The parts in brackets are yours to fill in.", ink), 8)
            page.put(button("Open in my email app", ink, true) { send(now) }, 16)
            page.put(picRow(Pic.PASTE, "Copy it", "Without the subject") { copy(now.body, "Copied.") }, 12)
            page.put(link("Start over", ink) { drafts.remove(key); draw(true) }, 8, WRAP)
        }
    }

    private fun send(d: Draft) {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:?subject=${Uri.encode(d.subject)}&body=${Uri.encode(d.body)}")).putExtra(Intent.EXTRA_SUBJECT, d.subject).putExtra(Intent.EXTRA_TEXT, d.body)
        try { a.startActivity(i) } catch (e: Exception) { s.say("No email app could open that. You can copy it instead.") }
    }

    // ---- typing one in, and picking dates ----

    private fun day(d: LocalDate, set: (LocalDate) -> Unit) = DatePickerDialog(a, picker(), { _, y, m, n -> set(LocalDate.of(y, m + 1, n)) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    private fun LinearLayout.pair(l: View, r: View) = put(a.row { put(l, 0, 0, WRAP, 1f); put(r, 10, 0, WRAP, 1f) }, 8)

    private fun form(old: Semester.Typed?) {
        val p = App.prefs; val (from, to) = Semesters.range(); val like = p.classes.lastOrNull()?.takeIf { it.last.isAfter(from) }
        var x = old ?: Semester.Typed("c" + App.now().toString(36), "", emptySet(), 540, 615, like?.first ?: from, like?.last ?: to, like?.work ?: false)
        val name = a.field(x.title, "Its name")
        s.show {
            put(a.title(if (old == null) "Type a class in" else "Change it", ink, 22f), 18); put(a.small("It’s only for this check, and doesn’t go on your day.", ink), 4); put(name, 14)
            val box = a.col(); put(box)
            fun fill() { box.removeAllViews(); with(box) {
                put(a.pills(listOf(false, true), x.work, { if (it) "A shift" else "A class" }) { x = x.copy(work = it); fill() }, 12)
                put(a.row { for (d in 1..7) put(a.label(Say.weekday(DayOfWeek.of(d), TextStyle.NARROW), 15f, if (d in x.days) ink.onAccent else ink.text, MEDIUM) {
                    gravity = Gravity.CENTER; minHeight = a.dp(48); isClickable = true; isFocusable = true; isSelected = d in x.days; contentDescription = Say.weekday(DayOfWeek.of(d))
                    background = a.box(if (d in x.days) ink.accent else 0, if (d in x.days) 0 else mix(ink.bg, ink.edge, .6f), 24); setOnClickListener { x = x.copy(days = if (d in x.days) x.days - d else x.days + d); fill() }
                }, if (d == 1) 0 else 6, 0, WRAP, 1f) }, 14)
                fun time(m: Int, sub: String, set: (Int) -> Unit) = dayButton(Say.clock(Semester.minute(m)), sub) { TimePickerDialog(a, picker(), { _, h, n -> set(h * 60 + n); fill() }, m / 60, m % 60, Words.h24 ?: Words.lang.h24).show() }
                // moving the start keeps the length
                pair(time(x.start, "Starts") { m -> x = x.copy(start = m, end = Math.floorMod(m + Math.floorMod(x.end - x.start, 1440), 1440)) }, time(x.end, "Ends") { x = x.copy(end = it) })
                if (x.end <= x.start) put(a.small("It ends the next day.", ink), 6)
                pair(dayButton(Say.short(x.first), "First day") { day(x.first) { x = x.copy(first = it); fill() } }, dayButton(Say.short(x.last), "Last day") { day(x.last) { x = x.copy(last = it); fill() } })
            } }
            fill()
            put(a.button(if (old == null) "Check it" else "Save", ink, true) {
                val n = name.text.toString().trim(); if (n.isEmpty()) { name.error = t("Give it a name"); return@button }
                if (x.days.isEmpty()) { s.say("Pick at least one day."); return@button }
                if (x.last.isBefore(x.first)) { s.say("The last day is before the first one."); return@button }
                p.classes = p.classes.filter { it.id != x.id } + x.copy(title = n); s.close(); if (old == null) a.draw(true) else a.back()
            }, 18)
            put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

    private fun dates() {
        var (from, to) = Semesters.range()
        fun set(v: String) { App.prefs.semesterRange = v; s.close(); a.draw() }
        s.show {
            put(a.title("Which dates?", ink, 22f), 18); put(a.small("The term you’re thinking about, from its first day to its last.", ink), 5)
            val box = a.col(); put(box, 8)
            fun fill() { box.removeAllViews(); box.pair(dayButton(Say.short(from), "First day") { day(from) { d -> to = d.plusDays(java.time.temporal.ChronoUnit.DAYS.between(from, to)); from = d; fill() } }, dayButton(Say.short(to), "Last day") { day(to) { to = it; fill() } }) }
            fill()
            put(a.button("Check these", ink, true) { if (to.isBefore(from)) s.say("The last day is before the first one.") else if (to.isAfter(from.plusWeeks(LONG))) s.say("That’s longer than a school year. Pick a closer last day.") else set("$from $to") }, 18)
            put(a.button(t("The next {0} weeks", Semester.WEEKS), ink, false) { set("") }, 10)
        }
    }

    private companion object { const val CLASS = "semester/class/"; const val LETTER = "semester/letter/"; const val LONG = 44L }

    /** A day of the term to pick, with what it is under it. */
    private fun dayButton(day: String, what: String, tap: () -> Unit): View = a.col {
        gravity = Gravity.CENTER; minimumHeight = a.dp(58); pad(a.dp(12), a.dp(11), a.dp(12), a.dp(11))
        background = a.box(Color.TRANSPARENT, ink.edge, 30); foreground = a.wash(30)
        put(a.label(day, 17f, ink.text, MEDIUM) { gravity = Gravity.CENTER }); put(a.label(what, 13.5f, ink.soft) { gravity = Gravity.CENTER }, 2)
        isClickable = true; isFocusable = true; tag = "day-pick"; contentDescription = t("{0}. {1}", day, t(what)); setOnClickListener { tap() }
    }
}

/** Weeks across, hours down. The class stays where it is, and the prayer moves through it. */
@SuppressLint("ViewConstructor")
internal class TermView(c: Context, private val pic: Semester.Picture) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val weeks = pic.weeks
    private val lo: Int; private val hi: Int
    init {
        // a prayer that runs far past the class is cut off, so the part that matters stays readable
        lo = minOf(pic.start, weeks.minOf { it.adhan }.coerceAtLeast(pic.start - 90)) - 20; hi = maxOf(pic.end, weeks.maxOf { it.ends }.coerceAtMost(pic.end + 90)) + 20
        val n = weeks.count { it.fit == Semester.Fit.PLAN }; fun at(m: Int) = Say.clock(Semester.minute(m))
        contentDescription = t("A picture of {0}. {1} comes in at {2} at the start and at {3} by the end.", Reports.plural(weeks.size, "week"), pic.name, at(weeks.first().adhan), at(weeks.last().adhan)) + if (n > 0) t(" All of its time is covered in {0}.", Reports.plural(n, "week")) else ""
    }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), context.dp(216))
    override fun onDraw(g: Canvas) {
        val dp = context.dp(1).toFloat(); p.style = Paint.Style.FILL; p.typeface = TEXT; p.textSize = 13.5f * resources.displayMetrics.scaledDensity
        val a = Say.clock(Semester.minute(pic.start)); val b = Say.clock(Semester.minute(pic.end)); val side = maxOf(p.measureText(a), p.measureText(b)) + 8 * dp
        val foot = p.textSize + 10 * dp; val h = height - foot; val cw = (width - side) / weeks.size
        fun y(m: Int) = (m.coerceIn(lo, hi) - lo) / (hi - lo).toFloat() * h
        // time reads the way the language does
        fun x(i: Int) = if (RTL) width - side - (i + 1) * cw else side + i * cw
        val gap = 1.5f * dp; val bar = minOf(cw * .56f, 16 * dp); val r = 3 * dp
        p.color = CLASS
        weeks.forEachIndexed { i, w -> if (w.held) g.drawRoundRect(x(i) + gap / 2, y(pic.start), x(i) + cw - gap / 2, y(pic.end), r, r, p) }
        weeks.forEachIndexed { i, w -> val l = x(i) + (cw - bar) / 2; p.color = if (w.fit == Semester.Fit.PLAN) Hours.COVERED else Night.gold; g.drawRoundRect(l, y(w.adhan), l + bar, y(w.ends), r, r, p) }
        p.color = Night.soft; p.textAlign = if (RTL) Paint.Align.RIGHT else Paint.Align.LEFT; val edge = if (RTL) width.toFloat() else 0f; val mid = (p.descent() + p.ascent()) / 2
        g.drawText(a, edge, (y(pic.start) - mid).coerceAtLeast(p.textSize), p); g.drawText(b, edge, (y(pic.end) - mid).coerceAtLeast(y(pic.start) - mid + p.textSize * 1.1f), p)
        // a date now and then, as many as fit
        var free = if (RTL) width - side else side
        weeks.forEachIndexed { i, w -> if (i % 4 == 0) { val s = Say.short(w.date); val n = p.measureText(s); val from = if (RTL) x(i) + cw else x(i)
            if (if (RTL) from <= free && from - n >= 0 else from >= free && from + n <= width) { g.drawText(s, from, height - 4 * dp, p); free = if (RTL) from - n - 10 * dp else from + n + 10 * dp } } }
    }
    companion object { val CLASS: Int get() = mix(Night.panel, 0xFF7DBDE0.toInt(), .42f) }
}
