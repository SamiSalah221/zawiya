package com.samisalah.zawiya.ui

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.LookBack
import com.samisalah.zawiya.core.Prophetic
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.TaskPic
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate
import java.time.format.TextStyle

/** Look back: a week of days, the five parts of the one picked with what was done in each, and room for their own words. */
internal class BackPage(private val a: MainActivity, private val prayersOn: (LocalDate?) -> Unit) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    /** The day they picked, when it isn’t today. */
    internal var picked: LocalDate? = null
    private var draft: Pair<String, String>? = null

    private class Did(val name: String, val pic: Pic)

    fun draw(): Unit = with(a) {
        val today = Engine.currentDay(); val d = picked?.takeIf { !it.isAfter(today) && it.isAfter(today.minusDays(7)) } ?: today; val day = d.toString()
        // a day before the app was there has nothing to say, and is never a day missed
        val here = !d.isBefore(Engine.date(App.prefs.startedAt))
        page.pad(dp(16), dp(18), dp(16), dp(48))
        head("Look back", "Only on this phone.")
        week(today, d)
        val slots = Engine.slots(d)
        val prayers = App.store.prayers(day).filter { it.key.startsWith("$day/") }
        val excused = prayers.any { it.value.how == Engine.EXCUSED }
        val done = prayers.filter { it.value.doneAt != null && it.value.how != "missed" && it.value.how != Engine.EXCUSED }
        val kept = App.store.kept(day).filterValues { it != "let go" }
        val parts = List(5) { ArrayList<Did>() }; val anyTime = ArrayList<Did>()
        fun into(part: Int?, x: Did) { if (part == null) anyTime.add(x) else parts[part].add(x) }
        slots.forEachIndexed { i, x -> if (x.key in done) parts[i].add(Did(if (done.getValue(x.key).how == "mosque") t("Prayed at the masjid") else t("Prayed"), Pic.RUG)) }
        // only the last day read keeps its count, so any other day shows its tick and no number
        val read = Engine.pagesToday(d).first
        if (read > 0) anyTime.add(Did(t("{0} of Quran", Reports.plural(read, "page")), Pic.QURAN))
        if ("adhkar-am" in kept) parts[0].add(Did(t("Morning adhkar"), Pic.MORNING))
        if ("dua-asr" in kept) parts[2].add(Did(t("Evening adhkar"), Pic.EVENING))
        if ("adhkar-pm" in kept) parts[4].add(Did(t("Before sleep"), Pic.SLEEP))
        val own = (Library.all + App.prefs.minimums).associateBy { it.id }
        val sunnahs = Prophetic.rows(Engine.shape(d), true, true).associateBy { it.id }
        val shown = setOfNotNull("adhkar-am", "dua-asr", "adhkar-pm", if (read > 0) "tilawah" else null)
        for (id in kept.keys - shown) {
            // only what has a name: the rest are marks the app keeps for itself
            val x = own[id]; val title = x?.title ?: sunnahs[id]?.title ?: continue
            into(LookBack.part(id, x?.seg), Did(t(title), if (x == null) Pic.RUG else TaskPic.guess(title)?.let(Pic::of) ?: Pic.TICK))
        }
        val adhans = slots.map { it.adhan }
        // done before Fajr on a day whose night hasn’t come yet
        for ((task, at) in App.store.finishedAt(day)) into(LookBack.part(at, adhans).takeUnless { at < adhans[0] && App.now() < adhans[4] }, Did(task.title, Pic.of(TaskPic.of(task.title, task.pic)) ?: Pic.TICK))
        slots.forEachIndexed { i, x -> part(x, parts[i], i == 0) }
        if (anyTime.isNotEmpty()) page.put(cream { pad(dp(14), dp(10), dp(14), dp(12)); put(onCream("At no set time", 15.5f)); rows(anyTime, Hours.CARD_WORDS) }, 8)
        page.cards(2, listOfNotNull(
            Card("The day’s prayers", Pic.RUG, if (!here) t("Before you started here") else if (excused) t("Not these days") else t("{0} of {1}", done.size, asked(d, done.keys)), tag = "prayers", start = true) { prayersOn(d.takeIf { it != today }); open("prayers") },
            if (inView("nights")) Card("Your nights", Pic.MOON, "A star for each day", tag = "nights", start = true) { open("nights") } else null,
        ), 14)
        words(d)
        if (here) counted(d, done, excused)
        page.put(col { saying(Texts.account, ink) }, 24)
    }

    /** Seven days, ending today on top of the page. */
    private fun week(today: LocalDate, on: LocalDate) = with(a) {
        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
        fun chip(d: LocalDate) = col {
            gravity = Gravity.CENTER; minimumHeight = dp(64); minimumWidth = dp(48); isClickable = true; isFocusable = true; isSelected = d == on; foreground = wash(16)
            background = if (d == on) rounded(Hours.CARD, 16) else box(0, ink.edge, 16)
            contentDescription = Say.long(d); pad(dp(2), dp(8), dp(2), dp(8))
            val color = if (d == on) Hours.CARD_WORDS else ink.text
            put(label(Say.weekday(d.dayOfWeek, TextStyle.SHORT), 13.5f, color) { gravity = Gravity.CENTER }, 0, WRAP)
            put(label(Say.number(d.dayOfMonth), 18f, color, BOLD) { gravity = Gravity.CENTER }, 0, WRAP)
            setOnClickListener { picked = d.takeIf { it != today }; draw(true) }
        }
        val names = days.map { Say.weekday(it.dayOfWeek, TextStyle.SHORT) }
        val cell = (resources.displayMetrics.widthPixels - dp(32) - dp(4) * 6) / 7
        if (big <= 1.3f && cell >= dp(48) && widest(names, 13.5f, TEXT) + dp(6) <= cell) page.put(row { isBaselineAligned = false; days.forEachIndexed { i, d -> put(chip(d), if (i == 0) 0 else 4, 0, WRAP, 1f) } }, 14)
        else page.put(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            val line = row { days.forEachIndexed { i, d -> put(chip(d), if (i == 0) 0 else 6, WRAP) } }
            addView(line)
            // the picked one stays in sight
            post { val v = line.getChildAt(days.indexOf(on)); scrollTo(v.left - (width - v.width) / 2, 0) }
        }, 14)
    }

    /** One part of the day in its prayer’s colors. With nothing done in it, only its name, quietly. */
    private fun part(x: Slot, did: List<Did>, first: Boolean) = with(a) {
        val h = Hours.of(x.prayer.id)
        page.put(col {
            background = rounded(h.band, 16); pad(dp(14), dp(10), dp(14), dp(10)); minimumHeight = dp(44); gravity = Gravity.CENTER_VERTICAL
            put(label(x.label, 17f, h.onBand, BOLD))
            rows(did, h.onBand)
        }, if (first) 16 else 8)
    }

    private fun LinearLayout.rows(all: List<Did>, color: Int) {
        for (x in all) put(a.row {
            put(PicTile(context, x.pic).apply { clipToOutline = true; background = context.rounded(0, 10) }, 0, context.dp(36), context.dp(36))
            put(context.label(x.name, 15.5f, color, MEDIUM), 10, 0, WRAP, 1f)
        }, 6)
    }

    private fun words(d: LocalDate) = with(a) {
        val day = d.toString(); val was = App.store.reflection(day)
        section("In your words", "What went well? What will you do differently tomorrow?")
        // kept while they write, so leaving the app and coming back loses nothing
        val f = field(draft?.takeIf { it.first == day }?.second ?: was, "A line or two is plenty", ink, 4); page.put(f, 12)
        f.addTextChangedListener(object : TextWatcher { override fun afterTextChanged(e: Editable) { draft = day to e.toString() }; override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit; override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit })
        page.put(button("Keep it", ink, true) { App.store.reflect(day, f.text.toString().trim()); draft = null; (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(f.windowToken, 0); draw(true); s.say("Kept.") }, 12)
        val old = App.store.reflections().filter { it.first != day }
        if (old.isNotEmpty()) { section("Before"); old.forEach { (x, w) -> page.put(label(Say.long(LocalDate.parse(x)), 14f, ink.gold, MEDIUM), 16); page.put(label(w, 16f, ink.text), 3) } }
    }

    /** How many of the day's five were theirs to pray: on the day they started, the ones before that don't count. */
    private fun asked(d: LocalDate, done: Set<String>): Int = Engine.slots(d).count { it.adhan >= App.prefs.startedAt || it.key in done }

    private fun counted(d: LocalDate, done: Map<String, *>, excused: Boolean) = with(a) {
        val day = d.toString(); val kept = App.store.kept(day).filterValues { it != "let go" }
        val from = App.prefs.minimumsFrom
        val mins = App.prefs.minimums.filter { from.isNotEmpty() && from <= day && it.id !in Engine.off() && (!it.friday || d.dayOfWeek.value == 5) }
        val r = Reports.build(App.store.used(day), App.store.sessions(day), App.prefs.feeds)
        val exits = App.store.exits(if (d == Engine.currentDay()) Engine.day() else day)
        val mosque = App.store.prayers(day).count { it.key in done.keys && it.value.how == "mosque" }
        page.put(card(ink) {
            pad(dp(18), dp(6), dp(18), dp(6))
            fun n(t: String, v: String, first: Boolean = false) { if (!first) put(rule(ink), 0, FILL, dp(1)); put(row { minimumHeight = dp(50); pad(0, dp(6), 0, dp(6)); put(label(t, 16f, ink.text), 0, 0, WRAP, 1f); put(label(v, 16f, ink.gold, MEDIUM) { gravity = Gravity.END; maxWidth = resources.displayMetrics.widthPixels / 2 }, 12, WRAP) }) }
            if (excused) n("Prayers", "Not these days", true) else if (asked(d, done.keys) < 5) n("Prayers", t("{0} of {1}", done.size, asked(d, done.keys)), true) else n("Prayers", t("{0} of 5{1}", done.size, if (mosque > 0) t(", {0} at the masjid", mosque) else ""), true)
            if (mins.isNotEmpty()) n("Habits", t("{0} of {1}", mins.count { it.id in kept }, mins.size))
            if (d == Engine.currentDay() || Engine.pagesToday(d).first > 0) n("Quran", Engine.pagesToday(d).let { t("{0} of {1}", it.first, Reports.plural(it.second, "page")) }); n("Things done", "${App.store.finished(day).size}"); n("Lost to scrolling", if (r.lostSecs < 60) "None" else Reports.dur(r.lostSecs))
            if (exits > 0) n("Emergency exit", if (exits == 1) "Once" else Reports.plural(exits, "time"))
        }, 24)
        if (exits > 0) page.put(small("An exit takes nothing away from what you kept. It’s here so you can be honest with yourself.", ink), 8)
    }
}
