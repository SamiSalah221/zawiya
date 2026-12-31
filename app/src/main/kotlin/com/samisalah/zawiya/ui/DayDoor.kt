package com.samisalah.zawiya.ui

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Behind
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Entry
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate

/** Behind My day: the one thing now, what’s left today, and the rest folded at the end. The whole day is one tap further. */
internal class DayDoor(private val a: MainActivity) {
    private val page get() = a.page
    private val today: LocalDate get() = Engine.currentDay()

    /** Something left today. [from] is when it starts, 0 for what is being done, and [tick] marks it done when one tap can. */
    private class Thing(val name: String, val from: Long, val at: String, val more: String, val tick: (() -> Unit)?, val open: () -> Unit)

    fun draw(): Unit = with(a) {
        val now = App.now(); dayPage.look(today)
        val all = things(now)
        val last = all.maxOfOrNull { it.from } ?: 0L
        doorHead(Door.DAY, "My day", when {
            all.isEmpty() -> t("Nothing left today")
            last > now -> t("{0}, all before {1}", Reports.plural(all.size, "thing"), Engine.hm(last))
            else -> Reports.plural(all.size, "thing")
        })

        doorMiddle {
            val one = all.firstOrNull()
            if (one != null) {
                put(row {
                    put(col {
                        isClickable = true; isFocusable = true; background = press(); setOnClickListener { one.open() }
                        put(label(if (one.from <= now) "Now" else "Next", 15f, Night.gold, MEDIUM))
                        put(label(one.name, 27f, Night.text, BOLD), 1)
                        put(label(if (one.from <= now) one.more else listOf(one.at, one.more).filter { it.isNotEmpty() }.joinToString(t(", ")), 15.5f, Night.soft), 1)
                    }, 0, 0, WRAP, 1f)
                    one.tick?.let { put(circle(one.name, it), 8, dp(48), dp(48)) }
                })
                val rest = all.drop(1)
                if (rest.isNotEmpty()) put(col {
                    put(View(a).apply { setBackgroundColor(Night.line) }, 0, FILL, dp(1))
                    val list = col()
                    rest.take(5).forEach { x -> list.line(null, 0, x.name, x.at, x.tick?.let { circle(x.name, it) }, x.open) }
                    if (rest.size > 5) list.line(null, 0, t("And {0} more", Say.number(rest.size - 5))) { open("whole") }
                    put(list)
                }, 14)
            }
            if (listOf("tasks", "lockins", "focus", "habits", "duas").any(App.prefs::shows)) put(row {
                gravity = Gravity.CENTER; minimumHeight = dp(52); background = box(yard().floor, 0, 26); isClickable = true; isFocusable = true; contentDescription = t("Add")
                foreground = press(com.samisalah.zawiya.core.Colors.ON_FLOOR)
                put(icon(R.drawable.ic_add, com.samisalah.zawiya.core.Colors.ON_FLOOR, 21), 0, dp(21), dp(21))
                put(label("Add", 17f, com.samisalah.zawiya.core.Colors.ON_FLOOR, MEDIUM), 10, WRAP)
                setOnClickListener { tasks.add() }
            }, 14)
            put(col { line("whole", R.drawable.ic_day, "See the whole day") { open("whole") } }, 8)
        }

        fold(Door.DAY, "Calendars and sleep") {
            Behind.dayFold.filter(::inView).forEach { row(it) }
            if (App.prefs.shows("tasks") || App.prefs.shows("unload")) line(null, R.drawable.ic_pen, if (App.prefs.unloadAt == 0L) "Bring in tasks" else "Tasks from Unload", "") { fromUnload() }
        }

        // drawn again when something on the day begins or ends
        val due = FrontCards(a).due(now)
        val turns = (dayPage.plan.entries.flatMap { listOf(it.s, it.e) } + listOfNotNull(due?.ends, dayPage.shape.sunrise) + dayPage.shape.slots.map { it.adhan }).filter { it > now }.minOrNull()
        a.each = { if (turns != null && App.now() >= turns) a.draw(true) }
    }

    /** A circle that ticks, with the same way to take it back as anywhere. */
    private fun circle(name: String, tick: () -> Unit): View = a.row {
        gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t("Done: {0}", name); background = press()
        put(a.row {
            gravity = Gravity.CENTER; background = a.box(0, Night.gold, 20)
            put(a.icon(R.drawable.ic_check, Night.gold, 18), 0, a.dp(18), a.dp(18))
        }, 0, a.dp(40), a.dp(40))
        setOnClickListener { a.ticking(this, tick) }
    }

    private fun go(item: String?) { if (item == null) a.open("whole") else a.dayPage.room(item) }

    /** What’s left today, in order. The prayers are behind Pray, and the sunnahs beside them are on the whole day. */
    private fun things(now: Long): List<Thing> {
        val day = a.dayPage; val kept = day.kept
        val out = ArrayList<Thing>()
        // where the level keeps the day to the five prayers, they are what’s left of it
        if (a.levels.simple()) {
            // what’s due comes first, from wherever in the week it is, then the ones still ahead today
            val recs = App.store.prayers(today.toString())
            val due = FrontCards(a).due(now)?.let { d -> Engine.around(now).first { it.key == d.key } }
            val ahead = if (Engine.resting) emptyList() else day.shape.slots.filter { it.adhan > now && it.key != due?.key && recs[it.key]?.doneAt == null }
            (listOfNotNull(due) + ahead).forEach { x -> out += Thing(x.label, x.adhan, Engine.hm(x.adhan), "", null) { day.prayerSheet(x) } }
            return out
        }
        for (e in day.plan.entries) {
            val item = e.item
            val at = if (now >= e.s) t("Now") else Engine.hm(e.s)
            when (e.kind) {
                Block.PRAYER, Block.REST -> Unit
                Block.TASK -> e.task?.let { task ->
                    if (task.doing || e.e > now) out += Thing(task.title, if (task.doing) 0 else e.s, at, more(task, e), { a.tasks.tick(task) }) { a.tasks.open(e, task) }
                }
                Block.EVENT -> if (e.e > now) out += Thing(e.title, e.s, at, if (now >= e.s) t("Now, until {0}", Engine.hm(e.e)) else t("{0} to {1}", Engine.bare(e.s), Engine.hm(e.e)), null) {
                    if (e.trip != null) a.open("whole") else a.tasks.event(e)
                }
                Block.ADDED, Block.ROUTINE -> {
                    val gone = e.e <= now
                    if (gone || item != null && item in kept || (e.title == "Wind down" || e.title == "Sleep") && !App.prefs.shows("sleep")) continue
                    val name = if (e.title == "Wind down") "Bedtime adhkar" else e.title
                    val tick = if (item == null || e.title == "Sleep") null else ({
                        day.markEntry(item, e.added)
                        a.sheets.say("Done.", "Undo") { e.added?.let(App.store::unfinishAdded); Engine.keep(today, item, null); a.draw(true) }
                    })
                    out += Thing(name, e.s, at, "", tick) { go(item) }
                }
            }
        }
        Engine.events(day.shape).filter { it.due && Engine.date(it.s) == today }.forEach { e -> out += Thing(e.title, e.s, Engine.hm(e.s), t("Due {0}.", Say.long(today)), null) { a.open("whole") } }
        return out.sortedBy { it.from }
    }

    private fun more(task: com.samisalah.zawiya.core.Task, e: Entry): String {
        val due = when (val n = task.daysLeft(today)) { null -> ""; 0L -> t(", due today"); 1L -> t(", due tomorrow"); else -> if (n < 0) t(", was due {0}", Say.short(task.due!!)) else t(", due {0}", Say.short(task.due!!)) }
        return Reports.dur(((e.e - e.s) / 1000).toInt()) + due
    }

    private fun LinearLayout.row(room: String) {
        val p = App.prefs
        fun go(icon: Int, name: String, state: String = "") { line(room, icon, name, state) { a.open(room) } }
        when (room) {
            "calendars" -> (p.links.count { it.on } + Calendars.phone(a).count { it.on }).let { go(R.drawable.ic_calendar, "Calendars", if (it == 0) "" else Reports.plural(it, "calendar")) }
            "semester" -> go(R.drawable.ic_calendar, "Check my semester")
            "habits" -> go(R.drawable.ic_check, "Habits", if (owed()) "You can still make it up" else "")
            "lock-ins" -> go(R.drawable.ic_maps, "Lock-ins", p.lockIns.joinToString(t(", ")) { it.title })
            "day" -> go(R.drawable.ic_moon, "Your day", "Sleep, travel, suggestions")
            "back" -> go(R.drawable.ic_pen, "Look back")
            "nights" -> go(R.drawable.ic_moon, "Nights")
            "clean" -> go(R.drawable.ic_broom, "Clean out")
            "learned" -> go(R.drawable.ic_clock, "What it learned")
        }
    }

    /** A habit of yesterday’s that can still be made up. */
    private fun owed(): Boolean {
        val p = App.prefs; val y = today.minusDays(1)
        if (p.minimumsFrom.isEmpty() || p.minimumsFrom > y.toString()) return false
        val kept = App.store.kept(y.toString()); val off = Engine.off()
        return p.minimums.any { !it.friday && it.id !in off && it.id !in kept }
    }

    // ---- the whole day ----

    fun room(name: String): Boolean {
        when (name) { "whole" -> whole(); else -> return false }
        return true
    }

    /** The day page as it has always been, with the way back and the plus at its top. */
    private fun whole() {
        a.wayOut(if (listOf("tasks", "lockins", "focus", "habits", "duas").any(App.prefs::shows)) ({ a.tasks.add() }) else null, 12)
        a.dayPage.draw()
    }
}
