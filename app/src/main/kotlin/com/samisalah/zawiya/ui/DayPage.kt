package com.samisalah.zawiya.ui

import android.content.Intent
import android.provider.AlarmClock
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Band
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.DayPlan
import com.samisalah.zawiya.core.DayShape
import com.samisalah.zawiya.core.Entry
import com.samisalah.zawiya.core.Event
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prophetic
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Saying
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Suggestion
import com.samisalah.zawiya.core.Sunnah
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Why
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Calls
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.OtherMasjid
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Levelled
import com.samisalah.zawiya.guard.Semesters
import java.time.LocalDate

/** The day: what’s read for it, and the sheets and words behind what’s on it. [FiveDay] draws it. */
internal class DayPage(private val a: MainActivity) {
    private val page get() = a.page
    private val s get() = a.sheets
    private lateinit var d: LocalDate
    private var live = false
    private var now = 0L
    /** The day last read by look(). Nothing below may be asked before it. */
    internal lateinit var shape: DayShape; private set
    internal lateinit var plan: DayPlan; private set
    internal lateinit var kept: Map<String, String>; private set

    /** Reads one day without drawing it. The Prayers room uses this too. */
    fun look(x: LocalDate) { now = App.now(); d = x; live = d == Engine.currentDay(now); shape = Engine.shape(d); plan = Engine.planDay(d, now); kept = App.store.kept(d.toString()) }

    fun draw() {
        if (!App.prefs.placed) { welcome(); return }
        val today = Engine.currentDay()
        five.draw(today)
    }

    private val five by lazy { FiveDay(a, this) }
    fun reopened() = five.reopened()
    fun skies(today: LocalDate, first: Boolean) = five.skies(today, first)

    /** Before Zawiya knows where this is, any prayer time would be wrong, so it asks first and shows none. */
    fun welcome(): Unit = with(a) {
        page.put(col {
            pad(dp(22), dp(26), dp(22), dp(10))
            put(KhattView(a, "zawiya", Night.gold, 84, 220), 0, WRAP)
            put(title("Where are you?", Night, 30f), 26)
            put(body("Zawiya builds the day around the prayers, so it starts with where you pray. This stays on your phone, and nothing closes until it knows.", Night), 10)
            put(button("Use my location", Night, true) { locate() }, 26)
            put(button("Add my masjid instead", Night, false, "By name, link or numbers") { places.masjid(null) }, 12)
            put(button("Type my city", Night, false, "No location and no internet needed") { masjidPage.city() }, 12)
            put(link("What else it needs", Night) { open("setup") }, 14, WRAP)
        })
    }

    /** One thing that wants him, and what its button does. [id] says which it is to the first screen. */
    class Notice(val id: String, val icon: Int, val color: Int, val title: String, val sub: String, val act: String, val tap: () -> Unit)

    /** Everything to mention at the top of the day. With [capped], what can wait is left out once three are up. */
    fun warnings(today: LocalDate, capped: Boolean): List<Notice> = buildList {
        fun room() = !capped || size < 3
        if (Engine.resting) add(Notice("rest", R.drawable.ic_moon, POINTS[6].second, "Not praying these days", "Nothing closes for prayer, and nothing is owed", "I’m back") { Engine.setRest(false); a.draw(true) })
        val todo = a.todo()
        if (todo.isNotEmpty()) add(Notice("setup", R.drawable.ic_gear, Night.accent, if (todo.any { it.must }) "Finish setting up" else "Make it yours", t("{0} left", Reports.plural(todo.size, "thing")), "Open") { a.open("setup") })
        if (App.prefs.shows("semester") && Semesters.offer(a, today)) add(Notice("semester", R.drawable.ic_calendar, POINTS[3].second, "A new term is on your calendar", "See where its classes meet the prayers", "Check") { a.open("semester") })
        if (Engine.travelling) add(Notice("travel", R.drawable.ic_plane, POINTS[1].second, "You’re travelling", "Four rakat become two, and you can join prayers", "How") { travel() })
        Engine.risk(d)?.let { r -> add(Notice("risk", R.drawable.ic_clock, POINTS[4].second, r.task.title, r.text, "See") { a.tasks.open(null, r.task) }) }
        if (room() && plan.move.isNotEmpty()) { val over = plan.dueMin - plan.freeMin; add(Notice("move", R.drawable.ic_calendar, POINTS[4].second, t("Today is over by {0}", Reports.dur(over * 60)), t("Moving {0} makes it fit", plan.move.joinToString(t(" and ")) { it.title }), "Move") {
            val was = plan.move; was.forEach { App.store.putTask(it.copy(due = today.plusDays(1))) }; a.draw(true); s.say("Moved to tomorrow.", "Undo") { was.forEach(App.store::putTask); a.draw(true) } }) }
        if (room()) Calls.notice(now)?.let { c -> add(Notice("calls", R.drawable.ic_clock, POINTS[4].second, if (c.sent == null) t("The adhan for {0} didn’t come", c.label) else t("The adhan for {0} came {1} late", c.label, Reports.plural(c.late, "minute")), "See what’s holding it back", "Look") { Calls.seen(); a.open("try") }) }
        val stale = Engine.stale()
        if (room() && stale.isNotEmpty()) add(Notice("stale", R.drawable.ic_broom, POINTS[6].second, if (stale.size == 1) t("“{0}” looks stale", stale[0].task.title) else t("{0} things look finished or copied", stale.size), if (stale.size == 1) stale[0].reason else "Clean them out so the day is real", "Look") { a.open("clean") })
    }

    fun notices(today: LocalDate) = five.strip(today)

    fun travel() = s.show {
        put(a.title("Praying on the road", Night, 22f), 18)
        put(a.body("Dhuhr, Asr and Isha are two rakat. Fajr stays two and Maghrib stays three. If you’re on the move, join Dhuhr with Asr, or Maghrib with Isha, in the time of either one. While you’re settled somewhere, he prayed each in its own time.", Night), 8)
        put(a.col { saying(Texts.shorten, Night) }, 20); put(a.col { saying(Texts.join, Night) }, 20); put(a.col { saying(Texts.journey, Night) }, 20)
        put(a.small("Scholars differ on how long a stay still counts as travel, and the Hanafi school keeps every prayer in its own time on the road too. Ask yours.", Night), 16)
        put(a.button("I’m not travelling", Night, false, "Until you’re home again") { App.prefs.travel = "off"; s.close(); Engine.timesChanged(); GuardService.poke(); a.draw(true) }, 20)
        put(a.button("Close", Night, true) { s.close() }, 10)
    }

    fun due(e: Event) = s.list(e.title, t("Due {0}.", Say.long(d)), listOf(
        Sheets.Row("Make it a task", "So the day finds time for it", R.drawable.ic_check, POINTS[3].second, Pic.WORK) { a.tasks.edit(null, e.title) },
        Sheets.Row("Clear it", "Already handed in, or not yours", R.drawable.ic_broom, POINTS[6].second) { val k = Calendars.one(e); App.store.hide(k, e.title, d.toString()); a.draw(true); s.say("Cleared.", "Undo") { App.store.unhide(k); a.draw(true) } }))

    /** The colors of a row that sits on the page itself. */
    private class Look(val bg: Int, val tile: Int, val fg: Int, val line: Int) { val soft = mix(fg, bg, .18f) }

    // sunnah prayers stay off the day while someone isn't praying
    fun sunnahsOn() = App.prefs.sunnahOn && !(Engine.resting && !d.isBefore(Engine.currentDay(now)))

    fun sunnahRows(): List<Sunnah> = if (!sunnahsOn()) emptyList() else
        Prophetic.rows(shape, App.prefs.fridayOn && App.prefs.shows("friday"), App.prefs.backHome == d.toString()).filter { App.prefs.shows(DayLevels.row(it.id)) && (it.id != "s-sit" || App.prefs.adhkar != "none") }

    /** Friday's two readings, then the day's sunnahs under the name of their time, for the day that starts from the five prayers. */
    fun extras(): List<View> {
        val l = plain()
        val friday = plan.entries.filter { it.item == "kahf" || it.item == "salawat" }.map { entry(it, l)() }
        return friday + sunnahRows().groupBy { it.band }.toSortedMap().flatMap { (b, all) ->
            listOf(a.small(b.label, Night).apply { isAccessibilityHeading = true; setPadding(0, a.dp(8), 0, 0) }) + all.map { sunnah(it, l) }
        }
    }

    /** What is counted down to: the iqamah of a prayer that is in and not logged, or else the next adhan. */
    class Next(val what: String, val at: Long, /** The prayer whose iqamah it is, when it is one. */ val waiting: Slot?, val slot: Slot)

    fun next(): Next {
        val next = Engine.around(now).first { it.adhan > now }; val iq = shape.slots.firstOrNull { x -> x.adhan <= now && x.iqamahs.any { it > now } && App.store.prayers(d.toString())[x.key]?.doneAt == null }
        val n = App.now()
        iq?.let { x -> x.iqamahs.firstOrNull { it > n }?.let { return Next(if (x.jumuah) "Khutbah" else "Iqamah", it, x, x) } }
        return Next(next.label, next.adhan, null, next)
    }

    /** How long until [at], to the minute. */
    fun left(at: Long, n: Long = App.now()): String = ((at - n) / 1000).toInt().let { if (it < 60) "under a minute" else Reports.dur(it) }

    /** What comes next, big enough to read from across the desk. */
    fun count(t: android.widget.TextView) {
        val x = next()
        a.each = {
            val n = App.now()
            if (n >= x.at) a.draw(true) else t.text = t("{0} in {1}", x.what, left(x.at, n))
        }
    }

    private fun rec(x: Slot) = App.store.prayers(x.date.toString())[x.key] ?: Rec()

    fun state(x: Slot): String {
        val r = rec(x); val moved = plan.entries.firstOrNull { it.kind == Block.PRAYER && it.slot?.key == x.key }?.note ?: ""
        return when {
            r.how == "mosque" -> "At the masjid"; r.how == "home" -> "Prayed"; r.how == "late" -> "Prayed late"; r.how == "missed" -> "Missed. Pray it when you can"; r.how == Engine.EXCUSED -> "Not praying these days"
            r.arrivedAt != null -> "You’re there"
            Engine.resting && x.ends > now -> "Not praying these days"
            live && x.adhan < App.prefs.startedAt -> "Before you started here"
            r.plan == Plan.LATER -> "Joining it with the next one"
            x.jumuah && r.iqamah == null && x.iqamahs.isNotEmpty() -> x.iqamahs.joinToString(t(" or ")) { Engine.hm(it) }
            r.plan == Plan.HOME || x.iqamahs.isEmpty() -> if (moved.isNotEmpty()) moved else if (live && now > x.adhan && now < x.ends) t("Until {0}", Engine.hm(x.ends)) else "At home"
            else -> (if (x.estimated) t("Iqamah about ") else t("Iqamah ")) + Engine.hm(r.iqamah ?: x.iqamahs[0]) + if (moved.isNotEmpty()) t(". {0}", t("Pray {0}", moved.replaceFirstChar { it.lowercase(Words.lang.locale) }).replaceFirstChar { it.uppercase(Words.lang.locale) }) else ""
        }
    }

    /** Fixing how a prayer was logged, and what goes with it. */
    fun prayerSheet(x: Slot) {
        val about = aboutThen(x)
        val r = rec(x); val begun = x.adhan <= App.now(); val name = x.label
        fun set(how: String?, said: String) { val was = rec(x); Engine.fix(x, how); a.draw(true); s.say(said, "Undo") { App.store.putPrayer(x.key, was); GuardService.poke(); a.draw(true) } }
        s.list(t("{0}, {1}", name, Say.short(x.date)), if (begun) Say.stop(state(x)) else t("Adhan at {0}. {1}.", Engine.hm(x.adhan), state(x)), listOfNotNull(
            if (begun && r.how != "mosque") Sheets.Row("I prayed it at the masjid", "", R.drawable.ic_prayers, POINTS[2].second) { set("mosque", t("{0} at the masjid.", name)) } else null,
            if (begun && r.how != "home") Sheets.Row("I prayed it at home", "You’re saying this before Allah", R.drawable.ic_check, POINTS[3].second, Pic.HOME) { set("home", t("{0}, prayed.", name)) } else null,
            if (begun && r.how != "missed" && App.now() > x.ends) Sheets.Row("I missed it", "No shame in writing it down", R.drawable.ic_pen, POINTS[5].second, Pic.CLOCK) { set("missed", "Written down. Make it up when you can.") } else null,
            if (r.doneAt != null) Sheets.Row("I haven’t prayed it yet", "Takes the log off", R.drawable.ic_broom, POINTS[6].second, Pic.UNDO) { set(null, "Taken off.") } else null,
            a.masjidPage.skipRow(x),
            if (OtherMasjid.may(x)) Sheets.Row("I’m already at a masjid", "One you haven’t saved", R.drawable.ic_prayers, POINTS[2].second, Pic.PIN) { a.startActivity(android.content.Intent(a, ElsewhereActivity::class.java).putExtra(ElsewhereActivity.KEY, x.key)) } else null,
            if (OtherMasjid.taken(x)) Sheets.Row("I’m not there after all", "Takes back that you’re at a masjid", R.drawable.ic_broom, POINTS[6].second) { OtherMasjid.undo(); a.draw(true) } else null,
            recitedRow(a, x),
            if (App.prefs.adhkar == "zawiya" && App.prefs.shows("adhkar")) Sheets.Row("Adhkar after it", if (x.prayer.id == "fajr" || x.prayer.id == "maghrib") "Longer after this one" else "About 5 minutes", R.drawable.ic_adhkar, POINTS[0].second) { a.open("adhkar after ${x.prayer.id}") } else null,
            if (Engine.makeUpsOn()) Sheets.Row(t("I prayed one make up {0} too", name), t("{0} left", left(x)), R.drawable.ic_add, POINTS[7].second, Pic.MAKEUP) { Engine.madeUp(x.prayer); a.draw(true); s.say(t("One less. {0} left.", left(x)), "Undo") { Engine.giveBack(x.prayer); a.draw(true) } } else null)) {
            about.forEach { put(a.small(it, Night), 8) }
        }
    }

    /** What’s said about that time of day, for the sheet that opens on it. */
    private fun aboutThen(x: Slot): List<String> {
        if (!sunnahsOn() || !App.prefs.shows("sunnah")) return emptyList()
        val sh = Engine.shape(x.date); val bands = Hours.bands(Hours.of(x.prayer.id))
        return (bands.map { Prophetic.line(it, sh) } + if (Band.MORNING in bands) Prophetic.rests(sh).map { it.second } else emptyList()).filter { it.isNotEmpty() }
    }

    private fun left(x: Slot) = Say.number(Engine.owed()[x.prayer] ?: 0)

    /** For rows that sit on the page itself and not on a band of sky, so they take the page’s colors. */
    private fun plain() = Look(Night.bg, Night.panel, Night.text, Night.line)

    /** The wudu row, for the day that is only the prayers. */
    fun wuduRow(): View = wudu(plain())

    private fun wudu(l: Look) = tick(App.prefs.wudu, "Wudu", if (App.prefs.wudu) t("Since {0}", Engine.hm(App.prefs.wuduAt)) else "Tap when you have it", l, true) { App.prefs.wudu = !App.prefs.wudu; App.prefs.wuduAt = App.now(); a.draw(true) }

    // ---- what's in it ----

    /** [text] opens more about it, the mark on the left changes it. */
    private fun tick(on: Boolean, t: String, sub: String, l: Look, round: Boolean = false, text: (() -> Unit)? = null, set: () -> Unit): View = a.row {
        minimumHeight = a.dp(48)
        put(TickView(a, l.fg, l.fg, on, round, mark = l.bg).apply { contentDescription = tr(t); setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); set() } }, 0, a.dp(48), a.dp(48)); (getChildAt(0).layoutParams as LinearLayout.LayoutParams).marginStart = -a.dp(10)
        put(a.col { put(a.label(t, 15.5f, l.fg, MEDIUM)); if (sub.isNotEmpty()) put(a.label(sub, 13.5f, l.soft), 1); if (text != null) { isClickable = true; isFocusable = true; background = press(l.fg); setOnClickListener { text() } } }, 4, 0, WRAP, 1f)
    }

    fun keep(id: String, how: String? = "done") { Engine.keep(d, id, if (id in kept) null else how); a.draw(true) }

    private fun sunnah(x: Sunnah, l: Look) = tick(x.id in kept, x.title, x.sub, l, text = { about(x) }) { mark(x.id) }

    /** A sunnah’s own circle. Fasting can be said for a day that isn’t here, and moves the night before it. */
    fun mark(id: String) {
        if (!d.isAfter(Engine.currentDay())) { keep(id); if (id == "fast") Beat() } else if (id == "fast") { keep(id); Beat() } else s.say("That day isn’t here yet.")
    }

    /** The circle beside something on the day. [added] is what they put there from a suggestion. */
    fun markEntry(item: String?, added: Long?) { if (item != null) { Engine.keep(d, item, "done"); added?.let(App.store::finishAdded) }; a.draw(true) }
    @Suppress("FunctionName") private fun Beat() { Engine.tripsChanged(); com.samisalah.zawiya.guard.Beat.schedule(a) }

    private val say = mapOf("s-fajr2" to "Two before Fajr", "s-sit" to "Sitting until sunrise", "s-ghusl" to "Ghusl", "duha" to "Duha", "qaylulah" to "Midday rest", "s-dhuhr" to "The twelve rakat", "s-maghrib2" to "The twelve rakat", "s-isha2" to "The twelve rakat",
        "taraweeh" to "Standing its nights", "witr" to "Ending with witr", "night" to "The last third", "s-jumuah" to "The best day", "home2" to "Coming home")
    fun about(x: Sunnah) = s.show {
        val y: Saying? = Texts.behind.flatMap { it.second }.firstOrNull { it.first == (say[x.id] ?: when { x.why == "Day of Arafah" -> "Arafah"; "Ashura" in x.why -> "Ashura"; "white" in x.why -> "The white days"; else -> "Mondays and Thursdays" }) }?.second
        put(a.title(x.title, Night, 22f), 18); put(a.body(t("{0}{1}{2}", x.sub, if (x.sub.isNotEmpty()) ". " else "", t(if (x.id == "witr") "Most scholars hold that it’s a confirmed sunnah, and the Hanafi school holds that it’s required." else "Optional, always.")), Night), 6)
        if (y != null) put(a.col { saying(y, Night) }, 20)
        put(a.small(t("Source for this one: {0}", Say.cite(x.cite)), Night), 14)
        if (x.id == "night" || x.id == "fast") put(a.button(t("Set an alarm for {0}", Engine.hm(if (x.id == "night") shape.lastThird else shape.slots[0].adhan - 50 * MIN)), Night, false) { s.close(); alarm(if (x.id == "night") shape.lastThird else shape.slots[0].adhan - 50 * MIN, x.title) }, 18)
        put(a.button("Close", Night, false) { s.close() }, 14)
    }

    fun alarm(t: Long, what: String) {
        val h = java.time.Instant.ofEpochMilli(t).atZone(Engine.zone)
        try { a.startActivity(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h.hour).putExtra(AlarmClock.EXTRA_MINUTES, h.minute).putExtra(AlarmClock.EXTRA_MESSAGE, what)) } catch (e: Exception) { s.say("No clock app could take that.") }
    }

    private fun entry(e: Entry, l: Look): (() -> View) = { tick(e.item in kept, e.title, Engine.hm(e.s), l, text = { room(e.item!!) }) { keep(e.item!!) } }

    fun food(t: String, note: String) = s.show {
        put(a.title(t, Night, 22f), 18); if (note.isNotEmpty()) put(a.body(note, Night), 6)
        if ("Iftar" in t) { put(a.col { saying(Texts.iftar, Night) }, 20); put(a.col { saying(Texts.fed, Night) }, 20) } else if ("Suhoor" in t) put(a.col { saying(Texts.behind.first { it.first == "Fasting" }.second.first { it.first == "Suhoor" }.second, Night) }, 20)
        else if ("Taraweeh" in t) put(a.col { saying(Texts.behind.first { it.first == "Ramadan" }.second.first { it.first == "Standing its nights" }.second, Night) }, 20)
        put(a.button("Close", Night, false) { s.close() }, 18)
    }

    fun room(item: String) = when (item) { "adhkar-am" -> a.open("adhkar morning"); "adhkar-pm" -> a.open("adhkar sleep"); "tilawah", "hifz", "murajaah" -> a.open("quran"); else -> a.open("library") }

    fun due(t: Task): String = when (val n = t.daysLeft(d)) { null -> ""; 0L -> t(", due today"); 1L -> t(", due tomorrow"); else -> if (n < 0) t(", was due {0}", Say.short(t.due!!)) else if (n < 7) t(", due {0}", Say.weekday(t.due!!.dayOfWeek)) else t(", due {0}", Say.short(t.due!!)) }

    fun trip(e: Entry) {
        val w = App.prefs.lockIns.firstOrNull { e.trip!!.endsWith("/${it.id}") } ?: return; val due = Engine.dues().firstOrNull { it.key == e.trip }
        s.list(e.title, t("{0} to {1}. {2}", Engine.hm(e.s), Engine.hm(e.e), e.note), listOfNotNull(
            if (live) Sheets.Row("Later today", "The next open time, clear of every prayer", R.drawable.ic_clock, POINTS[4].second) { val t = Engine.tripLater(e.trip!!); a.draw(true); s.say(if (t == null) "There’s no open time left today." else t("Moved to {0}.", Engine.hm(t))) } else null,
            if (live && due != null) Sheets.Row("I went", "", R.drawable.ic_check, POINTS[3].second) { Engine.went(due, "there"); a.draw(true) } else null,
            if (live && due != null && now < e.s - w.goMin * MIN) Sheets.Row("Skip it today", "", R.drawable.ic_broom, POINTS[6].second) { Engine.went(due, "skipped"); a.draw(true) } else null,
            Sheets.Row("Change this lock-in", "Days, time, place", R.drawable.ic_pen, POINTS[0].second) { a.places.lockIn(w) }))
    }

    /** What it is and where it's from, or why it's being offered again. */
    private fun more(g: Suggestion): String {
        val today = Engine.revise(d)
        if (g.item.id == "murajaah" && today.isNotEmpty()) return Say.stop(com.samisalah.zawiya.core.Juz.label(today))
        val i = Library.get(g.item.id) ?: return g.why
        return if (App.prefs.minimums.any { it.id == i.id }) g.why else t("{0} {1}.", i.about, Say.cite(i.cite))
    }

    fun suggestion(g: Suggestion) = s.list(g.item.title, t("{0}, {1}. {2}", Engine.hm(g.s), Reports.dur(((g.e - g.s) / 1000).toInt()), more(g)), listOf(
        Sheets.Row("Add it", "", R.drawable.ic_add, POINTS[3].second) { App.store.addToDay(d.toString(), g.item.id, g.item.title, g.s, g.e); a.draw(true) },
        Sheets.Row("Not today", "", R.drawable.ic_broom, POINTS[6].second) { App.store.close(d.toString(), g.item.id); a.draw(true) }))
}
