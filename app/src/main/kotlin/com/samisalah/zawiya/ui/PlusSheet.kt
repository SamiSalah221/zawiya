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
import com.samisalah.zawiya.core.MIN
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
        var part: String? = t?.part ?: from
        var due: LocalDate? = t?.due ?: if (from != null) looking else null
        var chose = from != null
        var moved = t == null
        var pic: String? = t?.pic
        var mins: Int? = t?.minutes ?: if (t == null) 30 else null
        var pr = t?.priority ?: 2
        var more = false

        val name = field(t?.title ?: first, "Its name").apply {
            contentDescription = t("Its name"); imeOptions = EditorInfo.IME_ACTION_DONE
        }

        /** The day it goes on. A part of today that is over means tomorrow’s. */
        fun on(): LocalDate? {
            val p = part ?: return due
            val d = due?.takeIf { !it.isBefore(today) } ?: today
            return if (d == today && !Engine.shape(today).left(p, App.now())) today.plusDays(1) else d
        }
        fun called(p: String, d: LocalDate?) = tr(Engine.shape(d ?: today).slots.first { it.prayer.id == p }.label).toString()
        fun dayName(d: LocalDate) = if (d == today) tr("Today").toString() else if (d == today.plusDays(1)) tr("Tomorrow").toString() else if (d.isBefore(today) || d.isAfter(today.plusDays(6))) Say.short(d) else Say.weekday(d.dayOfWeek, TextStyle.FULL)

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
            fun suns() {
                whenBox.removeAllViews()
                val shape = Engine.shape(on() ?: today)
                val cells = Hours.all.map { h ->
                    val label = tr(shape.slots.first { it.prayer.id == h.id }.label).toString()
                    sun(h, label, part == h.id) {
                        part = if (part == h.id) null else h.id; moved = true
                        if (part != null) { if (due == null || due!!.isBefore(today) || (chose && due == today.plusDays(6) && t == null)) due = today }
                        else if (!chose) due = t?.due
                        suns(); button()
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
                val p = part
                if (p != null && (due == null || due == today) && on() != today)
                    whenBox.put(label(t("{0} has passed today, so it goes on tomorrow’s.", called(p, today)), 14f, ink.soft), 8)
            }

            fun save() {
                val n = name.text.toString().trim()
                if (n.isEmpty()) { name.error = tr("Say what it is"); name.requestFocus(); return }
                val same = App.store.tasks().firstOrNull { it.id != t?.id && Clear.same(it.title, n) }
                val d = if (moved) on() else t?.due
                val x = (t ?: Task("z" + App.now(), n, mins, d, pr, made = App.now())).copy(title = n, minutes = mins, due = d, priority = pr, pic = pic, part = part)
                App.store.putTask(x); s.close(); a.draw(true)
                val plan = Engine.planDay(today).entries
                val at = plan.firstOrNull { it.task?.id == x.id }
                val p = x.part
                s.say(when {
                    same != null -> t("Added. You already have one called “{0}”.", same.title)
                    p != null && d == today && at != null -> {
                        val crowded = plan.any { it !== at && Span(it.s, it.e).hits(Span(at.s, at.e)) } || at.e - at.s < (x.minutes ?: 30) * MIN
                        if (crowded) t("It’s on {0} at {1}, though there’s little room.", called(p, d), Engine.hm(at.s)) else t("It’s on {0} at {1}.", called(p, d), Engine.hm(at.s))
                    }
                    p != null && d != null && d.isAfter(today) -> t("It’s on {0}, {1}.", called(p, d), dayName(d))
                    at != null -> t("It’s at {0}.", Engine.hm(at.s))
                    d == today -> tr("There’s no room left today, so it waits below.").toString()
                    else -> tr("Saved for later.").toString()
                })
            }

            button = {
                putBox.removeAllViews()
                val p = part; val d = on()
                val words = when {
                    t != null -> "Save"
                    p != null && d == today -> t("Put it on {0}", called(p, d))
                    p != null && d == today.plusDays(1) -> t("Put it on tomorrow’s {0}", called(p, d))
                    p != null -> t("Put it on {0}, {1}", called(p, d), dayName(d!!))
                    d == null -> "Keep it for later"
                    d == today -> "Put it on my day"
                    else -> t("Add it, due {0}", dayName(d))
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
                part2("How long?", pills(listOf(15, 30, 45, 60, 90, 120), mins ?: 0, { if (it % 60 == 0) t("{0} h", it / 60) else "$it" }) { mins = it; more() })
                val soon = listOf<Pair<String, LocalDate?>>("Today" to today, "Tomorrow" to today.plusDays(1), "This week" to today.plusDays(6), "Any time" to null)
                fun pick(d: LocalDate?, loose: Boolean) {
                    due = d; chose = true; moved = true
                    if (loose) part = null
                    suns(); button(); more()
                }
                val none = "" to LocalDate.MIN
                val now = soon.firstOrNull { (w, d) -> (chose || t != null) && d == due && (part == null || (w != "This week" && w != "Any time")) } ?: none
                part2("Which day?", pills(soon, now, { it.first }) { (w, d) -> pick(d, w == "This week" || w == "Any time") })
                val days = (2L..6L).map { today.plusDays(it) }
                moreBox.put(pills(days, due?.takeIf { it in days && !(part == null && it == today.plusDays(6)) } ?: LocalDate.MIN, { Say.weekday(it.dayOfWeek, TextStyle.SHORT) }) { pick(it, false) }, 8)
                part2("How much does it matter?", pills(listOf(1, 2, 3), pr, { when (it) { 1 -> "A lot"; 2 -> "Normal"; else -> "Whenever" } }) { pr = it; more() })
                if (t != null) return
                fun other(pic: Pic, title: String, sub: String, go: () -> Unit) = moreBox.put(creamRow(pic, title, sub) { s.close(); go() }, 8)
                moreBox.put(label("Something else", 15f, ink.soft, MEDIUM), 14)
                other(Pic.GYM, "Somewhere to be", "The gym, a visit. The phone can stay closed until you’re there") { a.places.lockIn(null) }
                other(Pic.TIMER, "Work on one thing now", "Closes the phone while you do it") { a.tasks.work() }
                other(Pic.QURAN, "Quran pages", Engine.pagesToday().let { (n, g) -> if (n >= g) "Today’s are done" else t("{0} left today", com.samisalah.zawiya.core.Reports.plural(g - n, "page")) }) { a.open("quran") }
                other(Pic.TICK, "A daily habit", "Small and steady") { a.open("habits") }
                other(Pic.DUAS, "Someone to make dua for", "They come up between the adhan and the iqamah") { a.duas.edit(null) }
                other(Pic.CALENDAR, "Something from outside", "A calendar, or a list of tasks") { a.tasks.outside() }
                other(Pic.ABOUT, "Find anything", "") { a.open("find") }
            }

            put(name, 16)
            put(heading("What is it?"), 16); put(whatBox, 10)
            put(heading("When?"), 16); put(whenBox, 10)
            put(putBox, 16)
            put(moreBox, 8)
            put(link("Cancel", ink) { s.close() }.apply { gravity = Gravity.CENTER }, 0)
            // done on the keyboard only puts it down, so the pictures and suns are in sight
            name.setOnEditorActionListener { v, _, _ -> context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(v.windowToken, 0); v.clearFocus(); what(); true }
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
