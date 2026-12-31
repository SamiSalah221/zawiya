package com.samisalah.zawiya.ui

import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Clear
import com.samisalah.zawiya.core.Entry
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.Why
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService

/** Adding, starting, changing and clearing things on the day. */
internal class TaskSheets(private val a: MainActivity) {
    private val s get() = a.sheets
    private val ink: Ink get() = Night
    private fun c(i: Int) = POINTS[i].second

    /** The plus, and "Add to" on a part of My day, which comes with that part’s sun lit. */
    fun add(part: String? = null) = PlusSheet(a).show(null, from = part)

    fun outside() = s.list("Bring something in", rows = listOf(
        Sheets.Row("A calendar", "Pick one on your phone, or paste a link from Canvas, Google, Outlook or your masjid", R.drawable.ic_calendar, c(6)) { a.open("calendars") },
        Sheets.Row(if (App.prefs.unloadAt == 0L) "A list of tasks" else "Tasks from Unload", if (App.prefs.unloadAt == 0L) "Paste it, one on each line" else t("Last on {0}", Say.short(Engine.date(App.prefs.unloadAt))), R.drawable.ic_pen, c(5), Pic.WORK) { a.fromUnload() }))

    // ---- a task ----

    fun edit(t: Task?, first: String = "") = PlusSheet(a).show(t, first)

    /** What the clean out offers: never something that’s on today’s plan, as it stands now or as the whole day has it. */
    fun stale(): List<Clear.Stale> {
        val d = Engine.currentDay(); val on = (Engine.planDay(d).entries + Engine.planDay(d, 0L).entries).mapNotNull { it.task?.id }.toSet()
        return Clear.stale(App.store.tasks(), App.store.finishedSince(d.minusDays(30).toString()), d, on)
    }

    /** Off today: see [Task.tomorrow]. */
    private fun moveOn(t: Task) {
        val x = t.tomorrow(Engine.currentDay())
        App.store.putTask(x.copy(doing = false, began = 0)); a.draw(true)
    }

    fun open(e: Entry?, t: Task) = s.list(t.title, listOfNotNull(e?.let { t("{0} to {1}.", Engine.hm(it.s), Engine.hm(it.e)) }, e?.why?.ifEmpty { null }, if (t.began > 0) t("Started at {0}.", Engine.hm(t.began)) else null).joinToString(" "), listOfNotNull(
        Sheets.Row("Done", "You finished it", R.drawable.ic_check, c(3)) { tick(t) },
        if (!t.doing) Sheets.Row("Start, and close the phone", t("Opens again in {0}, or when it’s done", Reports.dur(t.estimate() * 60)), R.drawable.ic_focus, c(5)) { firstFocus { Engine.focus(t, t.title, t.estimate()); a.draw(true); if (!GuardService.running) s.say("Started. The phone only closes once the prayer lock is on.") } } else null,
        if (!t.doing) Sheets.Row("Start with the phone open", "Times it, so the plan learns how long things take you", R.drawable.ic_clock, c(4)) { Engine.begin(t); a.draw(true) }
        else Sheets.Row("Stop for now", "Keeps it on your day", R.drawable.ic_clock, c(4)) { App.store.putTask(t.copy(doing = false, began = 0)); if (App.prefs.focusTask == t.id) Engine.stopFocus(); a.draw(true) },
        Sheets.Row("Clear it", "Already done, not real, or not needed. Something else takes its place", R.drawable.ic_broom, c(6)) { clear(t) },
        Sheets.Row("Change it", "Name, length, day", R.drawable.ic_pen, c(0)) { edit(t) },
        Sheets.Row("Tomorrow", "Moves it off today", R.drawable.ic_calendar, c(7), Pic.MORNING) { moveOn(t) }))

    /** The circle on the card. The timing decides what the tick means, and he can correct it. */
    fun tick(t: Task) {
        val (why, said) = Engine.tick(t); a.draw(true)
        s.say(said, if (why == Why.BEFORE) "I just did it" else "Undo") {
            App.store.unfinishTask(t.id)
            if (why == Why.BEFORE) App.store.finishTask(t.id, Engine.currentDay().toString(), Why.DONE)
            a.draw(true)
        }
    }

    /** Off the list without being done now. The likeliest reason comes first. */
    fun clear(t: Task) {
        val g = Engine.stale().firstOrNull { it.task.id == t.id }
        val all = listOf(Why.BEFORE, Why.UNREAL, Why.DROPPED).sortedBy { if (it == g?.guess) 0 else 1 }
        s.list(t("Clear “{0}”", t.title), (g?.let { t("{0}. ", it.reason) } ?: "") + t("It won’t count as work you did today."), all.map { w -> Sheets.Row(w.label, w.about, R.drawable.ic_broom, c(if (w == Why.BEFORE) 3 else if (w == Why.UNREAL) 6 else 5), if (w == Why.BEFORE) Pic.TICK else if (w == Why.UNREAL) Pic.ASK else Pic.BROOM) { leave(t, w) } })
    }

    fun leave(t: Task, w: Why) { val said = Engine.leave(t, w); a.draw(true); s.say(said, "Undo") { App.store.unfinishTask(t.id); a.draw(true) } }

    // ---- focus ----

    /** Work on one thing, asked for by itself. */
    fun work(first: String = "") = firstFocus { focus(first) }

    private fun firstFocus(go: () -> Unit) = a.turn("focus", true, App.prefs.focusUntil != 0L, go)

    private fun focus(first: String) {
        var mins = 25; val name = a.field(first, "What are you working on?")
        s.show {
            put(a.title("Work on one thing", ink, 22f), 18); put(a.small("The phone closes until you’re done. Calls, your Quran and maps still open, and prayer still comes first.", ink), 5); put(name, 14)
            val box = a.col(); put(box, 16); fun fill() { box.removeAllViews(); box.put(a.pills(listOf(15, 25, 45, 60, 90), mins, { t("{0} min", it) }) { mins = it; fill() }) }; fill()
            put(a.button("Close the phone", ink, true) { Engine.focus(null, name.text.toString().trim().ifEmpty { "One thing" }, mins); s.close(); if (!GuardService.running) s.say("The phone only closes once the prayer lock is on.") }, 22)
            put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

    // ---- a class or meeting ----

    fun event(e: Entry) {
        val ev = Engine.events(Engine.shape(a.day ?: Engine.currentDay())).firstOrNull { it.title == e.title && it.s == e.s }
        val tied = ev?.let { App.prefs.eventSpots[Calendars.one(it)] ?: App.prefs.eventSpots[Calendars.every(it)] }?.let { id -> App.prefs.spots.firstOrNull { it.id == id } }
        s.list(e.title, t("{0} to {1}{2}.{3}", Engine.hm(e.s), Engine.hm(e.e), if (e.place.isNotEmpty()) t(", {0}", e.place) else "", if (e.note.isNotEmpty()) t(" {0}", e.note) else ""), listOfNotNull(
            if (e.place.isNotEmpty()) Sheets.Row("Directions", ev?.place ?: e.place, R.drawable.ic_maps, c(4)) { try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(ev?.place ?: e.place)))) } catch (x: Exception) { s.say("No maps app could open that.") } } else null,
            if (ev != null) Sheets.Row(if (tied == null) "Close the phone until I’m there" else t("Closes until you’re at {0}", tied.name), if (tied == null) "From when it’s time to leave" else "Tap to turn it off", R.drawable.ic_shut, c(5)) {
                if (tied != null) { App.prefs.eventSpots = App.prefs.eventSpots - Calendars.one(ev) - Calendars.every(ev); Engine.tripsChanged(); GuardService.poke(); a.draw(true) }
                else a.places.pick(t("Where is {0}?", e.title), ev.place) { sp ->
                    s.list("When should it close?", e.title, listOf(Sheets.Row("Every time", "All of them, from now on", R.drawable.ic_calendar, c(3)) { tie(Calendars.every(ev), sp.id) }, Sheets.Row("Just this one", "", R.drawable.ic_check, c(0)) { tie(Calendars.one(ev), sp.id) }))
                }
            } else null,
            if (ev != null) Sheets.Row("Clear just this one", "Stays in your calendar, and leaves your day", R.drawable.ic_broom, c(6)) { hide(Calendars.one(ev), ev.title) } else null,
            if (ev != null) Sheets.Row("Clear every one", "For a class that ended, or one that isn’t yours", R.drawable.ic_broom, c(6), Pic.CALENDAR) { hide(Calendars.every(ev), ev.title) } else null))
    }

    private fun tie(key: String, spot: String) { App.prefs.eventSpots = App.prefs.eventSpots + (key to spot); Engine.tripsChanged(); GuardService.poke(); a.draw(true); s.say("The phone will close when it’s time to leave.") }
    private fun hide(key: String, title: String) { App.store.hide(key, title, Engine.currentDay().toString()); a.draw(true); s.say("Cleared. That time is open now.", "Undo") { App.store.unhide(key); a.draw(true) } }

    // ---- cleaning out ----

    /** Everything that looks finished, copied or forgotten, with one tap for each. */
    fun cleanRoom(p: LinearLayout) = with(a) {
        head("Clean out", "Things that look finished, copied or forgotten. Nothing leaves until you tap it.", pic = picFor("clean").takeIf { stale().size <= 2 && App.store.hidden().isEmpty() })
        val all = stale(); val now = App.now()
        if (all.isEmpty()) page.put(body("Nothing looks stale. Your list is clean.", ink), 26)
        for (x in all) page.put(card(ink) {
            put(label(x.task.title, 17f, ink.text, MEDIUM)); put(small(t("{0}.", x.reason), ink), 3)
            put(row {
                put(button(when (x.guess) { Why.BEFORE -> "Already done"; Why.UNREAL -> "Not real"; else -> "Not needed" }, ink, true) { leave(x.task, x.guess) }, 0, 0, WRAP, 1.3f)
                put(button("Keep", ink, false) { App.store.putTask(x.task.copy(due = x.task.due?.let { d -> if (d.isBefore(Engine.currentDay())) null else d }, made = now, title = if (x.guess == Why.UNREAL) x.task.title + " (2)" else x.task.title)); draw(true) }, 10, 0, WRAP, 1f)
            }, 14)
        }, 12)
        val gone = App.store.hidden()
        if (gone.isNotEmpty()) {
            section("Cleared from your calendar")
            gone.take(20).forEach { (k, t, _) -> page.put(item(t, if (k.startsWith("all|")) "Every one" else "Just one", ink, rowTile(Pic.CALENDAR), link("Bring back", ink) { App.store.unhide(k); draw(true) }), 4) }
        }
    }
}
