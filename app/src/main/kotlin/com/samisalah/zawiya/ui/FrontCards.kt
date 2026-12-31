package com.samisalah.zawiya.ui

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.Entry
import com.samisalah.zawiya.core.Front
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Home
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.AtMasjid
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.OtherMasjid
import com.samisalah.zawiya.guard.Where
import java.time.LocalDate

/**
 * What can stand in front on the first screen. Everything here is read from the day page, so the two never say different things.
 * [Front.pick] chooses. A card is ticked with [tick] when one tap marks it done, and opened with [open] when not.
 */
internal class FrontCards(private val a: MainActivity) {
    class Card(val thing: Front.Thing, val name: String, val line: String, val tick: (() -> Unit)? = null, val open: (() -> Unit)? = null)

    private val day get() = a.dayPage
    private val p get() = App.prefs

    /** The prayer whose time is in and isn’t logged, with the time it is to be prayed in. */
    fun due(now: Long): Slot? {
        if (Engine.resting) return null
        val around = Engine.around(now)
        return Home.due(now, around, App.store.prayers(around.first().date.toString()), p.startedAt)
    }

    /** Ticks, says so, and offers to take it back. */
    private fun done(mark: () -> Unit, back: () -> Unit) { mark(); a.sheets.say("Done.", "Undo") { back(); a.draw(true) } }

    fun gather(today: LocalDate, now: Long): List<Card> = buildList {
        val shape = day.shape; val plan = day.plan; val kept = day.kept
        val simple = a.levels.simple()
        fun card(id: String, kind: Front.Kind, name: String, line: String, at: Long = Long.MAX_VALUE, warning: Front.Warning? = null, prayer: Boolean = false,
            learning: Boolean = false, travel: Boolean = false, opened: Boolean = false, tick: (() -> Unit)? = null, open: (() -> Unit)? = null) =
            add(Card(Front.Thing(id, kind, at, warning, prayer, learning, travel, opened), name, line, tick, open))

        // ---- what's wrong ----
        // Only what can cost someone a prayer stands ahead of one: the lock, a permission, an adhan that didn't come, a clock that's off.
        // The rest waits its turn, and all of it is on the day page.

        if (!Engine.travelling && p.travelSeen) p.travelSeen = false
        for (n in day.warnings(today, false)) when (n.id) {
            // days without prayer say nothing about it here. The way back is on the day page and in the settings
            "rest" -> Unit
            "travel" -> card("travel", Front.Kind.DAY, n.title, n.sub, travel = true, opened = p.travelSeen, prayer = true, open = { p.travelSeen = true; n.tap() })
            "setup" -> {
                val todo = a.todo()
                val why = when {
                    todo.any { it.id == "lock" && it.must } && !Engine.resting -> Front.Warning.LOCK_OFF
                    todo.any { it.must && it.id != "lock" } -> Front.Warning.PERMISSION
                    else -> null
                }
                if (why != null) card("setup", Front.Kind.WARNING, n.title, n.sub, warning = why, open = n.tap)
                else card("setup", Front.Kind.TODO, n.title, n.sub, open = n.tap)
            }
            "calls" -> card("calls", Front.Kind.WARNING, n.title, n.sub, warning = Front.Warning.ADHAN, prayer = true, open = n.tap)
            // moving tasks is done by the button that says so, on the day
            "move" -> card("move", Front.Kind.TODO, n.title, n.sub, at = 0, open = { a.whole() })
            "risk" -> card("risk", Front.Kind.TODO, n.title, n.sub, at = 0, open = n.tap)
            else -> card(n.id, Front.Kind.TODO, n.title, n.sub, open = n.tap)
        }
        Where.city?.takeIf { Where.clockOff() }?.let {
            card("clock", Front.Kind.WARNING, t("Your phone’s clock isn’t on {0}’s time, so prayer times will look off until it is.", Where.name(it)), "Change the city", open = { a.masjidPage.city() })
        }

        // ---- praying ----

        visitShown(now)?.let { v ->
            card("masjid", Front.Kind.PRAYER, t("You’re at {0}", v.masjid), if (AtMasjid.quiet) "Your phone is quiet" else "At the masjid", at = 0, open = { a.whole() })
        }
        due(now)?.let { x ->
            // the sheet and its words are about the prayer itself, not the time it was moved to
            val own = Engine.around(now).first { it.key == x.key }
            card("prayer", Front.Kind.PRAYER, x.label, day.state(own), at = x.adhan, prayer = true, open = { day.prayerSheet(own) })
        }
        if (OtherMasjid.question() != null) card("save-masjid", Front.Kind.TODO, "Save this masjid?", "Give it a name", at = 0, open = { a.whole() })

        // ---- learning ----

        if (p.level == Stage.NEW.n) listOf(Triple("learn", "Learn Al-Fatihah", "The part you say in every prayer"), Triple("guide pray", "Walk me through a prayer", "The one whose time it is"),
            Triple("guide wudu", "How to make wudu", "Washing before you pray")).forEachIndexed { i, (room, name, sub) -> card(room, Front.Kind.TODO, name, sub, at = i.toLong(), learning = true, open = { a.open(room) }) }

        // ---- what is due ----

        val after = if (p.adhkar == "zawiya" && p.shows("adhkar") && p.shows("after")) AfterPrayer.waiting(now)?.slot?.prayer else null
        if (after != null) card("after", Front.Kind.DUE, t("Adhkar after {0}", after.label), if (AfterPrayer.long(after.id)) "Longer than after the other prayers" else "About 5 minutes",
            at = 0, prayer = true, open = { a.open("adhkar after ${after.id}") })

        // Friday's own, then the sunnahs of this part of the day. Someone whose day is only the prayers has them when the day page lists them
        val extra = !simple || p.level == Stage.SUNNAH.n
        val band = shape.band(now); val jumuah = shape.slots.firstOrNull { it.jumuah }
        var friday = false
        fun fridays(id: String, name: String, line: String, at: Long, tick: () -> Unit) {
            val front = !friday && jumuah != null && now < jumuah.adhan
            friday = true
            card(id, if (front) Front.Kind.DAY else Front.Kind.DUE, name, line, at = at, tick = tick)
        }
        val sunnahs = if (extra) day.sunnahRows() else emptyList()
        // and not before their time is in. Friday’s own are for the whole day
        for (x in sunnahs) if (x.id !in kept && (if (DayLevels.row(x.id) == "friday") x.band <= band else x.band == band && x.at <= now)) {
            val tick = { done({ day.mark(x.id) }) { day.mark(x.id) } }
            if (DayLevels.row(x.id) == "friday") fridays(x.id, x.title, x.sub, x.at, tick)
            // the day page has it under the prayer’s own name. Here it stands alone, so it says which prayer it belongs to
            else if (x.id in AROUND) card(x.id, Front.Kind.DUE, t("{0} sunnah", t(x.band.label)), x.title, at = x.at, prayer = true, tick = tick)
            else card(x.id, Front.Kind.DUE, x.title, x.sub, at = x.at, prayer = true, tick = tick)
        }

        // what the day holds that has a circle beside it
        val shown = if (simple) plan.entries.filter { it.item == "kahf" || it.item == "salawat" }.takeIf { extra }.orEmpty() else plan.entries
        for (e in shown) {
            val item = e.item
            if (item == null || item in kept || (e.kind != Block.ADDED && e.kind != Block.ROUTINE) || e.s > now) continue
            val friday = item == "kahf" || item == "salawat"
            // what belonged to an earlier part of the day doesn’t stand in front any more. It stays on the day page.
            // Quran reading that has passed is the pages that are left, below
            if (item == "tilawah" && (e.e <= now || Engine.resting) || !friday && item != "tilawah" && shape.band(e.s) < band) continue
            if ((e.title == "Wind down" || e.title == "Sleep") && !p.shows("sleep")) continue
            if (e.title == "Sleep" || sunnahs.any { it.id == item }) continue
            val name = if (e.title == "Wind down") "Bedtime adhkar" else e.title
            val tick = { done({ day.markEntry(item, e.added) }) { e.added?.let(App.store::unfinishAdded); Engine.keep(today, item, null) } }
            if (friday) fridays(item, name, "Now", e.s, tick)
            else card("item $item", Front.Kind.DUE, name, "Now", at = e.s, tick = tick)
        }

        val (read, goal) = Engine.pagesToday(today)
        if (!simple && !Engine.resting && p.shows("quran") && read < goal && "tilawah" !in kept && plan.entries.none { it.item == "tilawah" && it.e > now })
            card("quran", Front.Kind.DUE, "Quran", t("{0} left today", Reports.plural(goal - read, "page")), at = now, open = { a.open("quran") })

        // Ramadan's own, when they're near
        if (!simple && shape.kind.ramadan && p.shows("ramadan")) plan.entries.firstOrNull { e -> e.item == null && ("Suhoor" in e.title || "Iftar" in e.title || "Taraweeh" in e.title) && e.e > now && e.s - now < HOUR }
            ?.let { card("ramadan", Front.Kind.DAY, it.title, Engine.hm(it.s), at = it.s, open = { a.whole() }) }

        // ---- today's tasks and classes ----

        if (!simple) {
            for (e in plan.entries) {
                if (e.kind == Block.TASK && e.task != null && (e.task.doing || e.e > now)) {
                    val task = e.task
                    card("task ${task.id}", Front.Kind.TODO, task.title, line(task, e, now), at = if (task.doing) 0 else e.s, tick = { a.tasks.tick(task) })
                }
                if (e.kind == Block.EVENT && e.e > now) card("event ${e.title} ${e.s}", Front.Kind.TODO, e.title,
                    if (now >= e.s) t("Now, until {0}", Engine.hm(e.e)) else t("{0} to {1}", Engine.bare(e.s), Engine.hm(e.e)), at = e.s,
                    open = { if (e.trip != null) a.whole() else a.tasks.event(e) })
            }
            Engine.events(shape).filter { it.due && Engine.date(it.s) == today }.forEach { e -> card("due ${e.title}", Front.Kind.TODO, e.title, t("Due {0}.", Say.long(today)), at = e.s, open = { a.whole() }) }
        }
    }

    private fun line(task: com.samisalah.zawiya.core.Task, e: Entry, now: Long): String {
        val at = if (task.doing) t("Started {0}", if (task.began > 0) Engine.hm(task.began) else "already") else if (now >= e.s) "Now" else Engine.hm(e.s)
        val due = when (val n = task.daysLeft(Engine.currentDay())) { null -> ""; 0L -> t(", due today"); 1L -> t(", due tomorrow"); else -> if (n < 0) t(", was due {0}", Say.short(task.due!!)) else t(", due {0}", Say.short(task.due!!)) }
        return t("{0}, {1}{2}", at, Reports.dur(((e.e - e.s) / 1000).toInt()), due)
    }
}

/** The sunnahs named only by how many come before and after. */
private val AROUND = setOf("s-dhuhr", "s-maghrib2", "s-isha2")
