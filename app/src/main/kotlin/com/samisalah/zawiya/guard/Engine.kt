package com.samisalah.zawiya.guard

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.Clear
import com.samisalah.zawiya.core.DayKind
import com.samisalah.zawiya.core.DayPlan
import com.samisalah.zawiya.core.DayShape
import com.samisalah.zawiya.core.Event
import com.samisalah.zawiya.core.ExitPolicy
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Hijri
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.core.Learn
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.PlanInput
import com.samisalah.zawiya.core.Planner
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Risk
import com.samisalah.zawiya.core.Road
import com.samisalah.zawiya.core.ScrollPolicy
import com.samisalah.zawiya.core.Session
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.Timetable
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.Trip
import com.samisalah.zawiya.core.Why
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.data.Masjid
import com.samisalah.zawiya.data.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** Why the phone is closed. */
sealed interface Lock {
    data class Prayer(val gate: Gate) : Lock
    data class Scroll(val until: Long) : Lock
    /** On the way to somewhere he promised to be. */
    data class Away(val due: Due) : Lock
    /** He closed it himself, to work on one thing. */
    data class Focus(val until: Long, val title: String) : Lock
}

/** What he said he was doing, while it's still going. */
class Live(val id: Long, val kind: Kind, val who: String?, val pkg: String, var budgetSecs: Int) {
    var secs = 0
    var seenAt = App.now()
}

/** The one place that reads and changes state. Everything here is called on the main thread. */
/** Somewhere he has to be. The phone closes at [leave] and opens when he gets there. */
data class Due(val key: String, val title: String, val spot: Spot, val leave: Long, val s: Long, val e: Long, val closes: Boolean)

object Engine {
    const val EXCUSED = "excused"
    private var table: Timetable? = null
    private var cacheKey = ""
    private var cache: List<Slot> = emptyList()
    var live: Live? = null

    val zone: ZoneId get() = ZoneId.systemDefault()
    fun date(now: Long = App.now()): LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    fun day(now: Long = App.now()): String = date(now).toString()
    fun hm(t: Long): String = Say.clock(t, zone)
    /** The same without AM or PM. */
    fun bare(t: Long): String = Say.bare(t, zone)

    // ---- times ----

    private fun imported() = File(App.app.filesDir, "masjid_times.csv")

    /** Masjid timetables people have sent in, from assets/masajid. */
    val shipped: List<Pair<Masjid, String>> by lazy {
        App.app.assets.list("masajid").orEmpty().sorted().mapNotNull { f -> val t = App.app.assets.open("masajid/$f").bufferedReader().use { it.readText() }; Timetable.place(t)?.let { (n, y, x) -> Masjid(n, y, x, 120) to t } }
    }

    fun timetable(): Timetable = table ?: run {
        val f = imported()
        val mine = if (f.exists()) runCatching { Timetable.parse(f.readText()) }.getOrNull() else null
        // a timetable that ships with the app only fits the masjid it came from
        val theirs = shipped.firstOrNull { (m, _) -> App.prefs.masajid.any { Math.abs(it.lat - m.lat) < .01 && Math.abs(it.lng - m.lng) < .01 } }?.second
        val kept = theirs?.let(Timetable::parse)
        // what the masjid posts now comes before the copy that ships with the app
        val live = MasjidTimes.table(kept)
        (mine ?: live ?: kept ?: Timetable.NONE).also { table = it }
    }

    fun timesChanged() { table = null; cacheKey = "" }

    /** Throws if the file isn't a timetable. */
    fun importTimetable(csv: String): LocalDate? {
        val t = Timetable.parse(csv)
        requireNotNull(t.lastDay) { "No days in this file" }
        imported().writeText(csv)
        table = t; cacheKey = ""
        return t.lastDay
    }

    fun slots(d: LocalDate): List<Slot> {
        val p = App.prefs
        return timetable().day(d, zone, p.lat, p.lng, !p.away && p.masajid.isNotEmpty(), p.method, p.laterAsr, p.gaps, p.jumuahAt, p.iqamahMine)
    }

    fun around(now: Long): List<Slot> {
        val d = date(now)
        val key = App.prefs.run { "$d/${zone.id}/$away/$lat/$lng/${method.id}/$laterAsr/$gaps/$jumuahAt/$iqamahMine/$liveAt/$liveOff/${masajid.size}" }
        if (key != cacheKey) { cache = (-1L..1L).flatMap { slots(d.plusDays(it)) }; cacheKey = key }
        return cache
    }

    // ---- the lock ----

    fun gate(now: Long = App.now()): Gate {
        if (!App.prefs.placed || App.prefs.settingUp) return Gate.Open(null)
        rest(now)
        val recs = App.store.prayers(date(now).minusDays(2).toString())
        val v = Closing.evaluate(now, around(now), recs)
        v.settle.forEach { (k, r) -> App.store.putPrayer(k, r); if (r.how != "missed") logged(k, r.how!!) }
        return v.gate
    }

    // ---- days without prayer ----

    val resting: Boolean get() = App.prefs.restFrom != 0L

    /** Each prayer that comes in on these days is set down as excused, so nothing closes for it and nothing is owed. */
    private fun rest(now: Long) {
        val from = App.prefs.restFrom; if (from == 0L) return
        val recs = App.store.prayers(date(now).minusDays(2).toString())
        for (s in around(now)) if (s.ends > from && s.adhan <= now) { val r = recs[s.key] ?: Rec(); if (r.doneAt == null) { App.store.putPrayer(s.key, r.copy(doneAt = now, how = EXCUSED)); House.send("prayed", s.date.toString(), s.prayer.id, EXCUSED) } }
    }

    /** Turning it off brings back the prayer whose time it still is. */
    fun setRest(on: Boolean, now: Long = App.now()) {
        if (on == resting) return
        App.prefs.restFrom = if (on) now else 0L
        if (!on) { val recs = App.store.prayers(date(now).minusDays(1).toString()); around(now).filter { now in it.adhan until it.ends && recs[it.key]?.how == EXCUSED }.forEach { App.store.putPrayer(it.key, recs.getValue(it.key).copy(doneAt = null, how = null)) } }
        else Notes.clearPrayer(App.app)
        gate(now); Beat.schedule(App.app); GuardService.poke()
    }

    fun lock(now: Long = App.now()): Lock? {
        // nothing closes before the first time setup ends
        if (App.prefs.settingUp) return null
        if (now < App.prefs.exitUntil) return null
        val g = gate(now)
        if (g.locked) return Lock.Prayer(g)
        trip(now)?.let { return Lock.Away(it) }
        if (now < App.prefs.focusUntil) return Lock.Focus(App.prefs.focusUntil, App.prefs.focusTitle)
        val s = App.prefs.scrollUntil
        return if (now < s) Lock.Scroll(s) else null
    }

    // ---- lock-ins ----

    private var dues: List<Due> = emptyList(); private var duesAt = 0L; private var duesDay = ""
    fun tripsChanged() { duesAt = 0L }

    fun trips(d: LocalDate, s: DayShape): List<Trip> {
        val all = App.prefs.lockIns.filter { it.on(d) }; if (all.isEmpty()) return emptyList()
        val spots = App.prefs.spots.associateBy { it.id }; val moved = App.prefs.moved
        return all.map { w -> "$d/${w.id}".let { k -> Trip(k, w, spots[w.spot]?.name ?: w.title, moved[k]?.toLongOrNull() ?: w.at?.let { s.at(it / 60, it % 60) }) } }
    }

    /** Everywhere he's due today, from his lock-ins and from events he tied to a place. */
    fun dues(now: Long = App.now()): List<Due> {
        val d = currentDay(now)
        if (duesDay == d.toString() && now - duesAt in 0..20_000) return dues
        val spots = App.prefs.spots.associateBy { it.id }; val out = ArrayList<Due>()
        if (spots.isNotEmpty()) {
            val i = input(d, now, emptyList())
            Planner.trips(i).filter { it.kind == Block.EVENT }.forEach { e ->
                val w = i.trips.first { it.key == e.trip }.what
                spots[w.spot]?.let { out += Due(e.trip!!, w.title, it, e.s - w.goMin * MIN, e.s, e.e, w.closes) }
            }
            val tied = App.prefs.eventSpots
            if (tied.isNotEmpty()) i.events.filter { it.solid }.forEach { e ->
                (tied[Calendars.one(e)] ?: tied[Calendars.every(e)])?.let(spots::get)?.let { out += Due(Calendars.one(e), e.title, it, e.s - App.prefs.leaveMin * MIN, e.s, e.e, true) }
            }
        }
        dues = out.sortedBy { it.leave }; duesAt = now; duesDay = d.toString()
        return dues
    }

    /** The one that keeps the phone closed right now, if any. */
    fun trip(now: Long = App.now()): Due? {
        if (App.prefs.spots.isEmpty()) return null
        val open = dues(now).filter { it.closes && now >= it.leave && now < it.e }; if (open.isEmpty()) return null
        val went = App.store.went(currentDay(now).toString())
        return open.firstOrNull { it.key !in went }
    }

    /** [how] is "there" or "skipped". Null puts it back. */
    fun went(due: Due, how: String?) { App.store.setWent(currentDay().toString(), due.key, due.title, how, App.now()); Beat.schedule(App.app); GuardService.poke() }

    /** Moves a lock-in to the next open time today. Null when there isn't one. */
    fun tripLater(key: String): Long? {
        val d = currentDay(); val t = Planner.later(input(d, App.now(), emptyList()), key) ?: return null
        App.prefs.moved = App.prefs.moved + (key to t.toString()); App.store.setWent(d.toString(), key, "", null, 0); tripsChanged(); GuardService.poke()
        return t
    }

    private fun rec(s: Slot): Rec = App.store.prayers(s.date.toString())[s.key] ?: Rec()

    fun plan(s: Slot, plan: Plan, iqamah: Long? = null) {
        App.store.putPrayer(s.key, rec(s).copy(plan = plan, iqamah = iqamah ?: s.iqamahs.firstOrNull()))
        Closing.answered(s, plan)
        if (plan == Plan.MASJID) House.send("leaving", s.date.toString(), s.prayer.id, null)
    }

    /** GPS put him at the masjid. The prayer itself is logged a little after iqamah. */
    fun arrived(s: Slot) { App.store.putPrayer(s.key, rec(s).copy(plan = Plan.MASJID, arrivedAt = App.now())) }

    /** [both] is for a journey, when he prayed this one and the one after it together. */
    fun swore(s: Slot, late: Boolean, both: Boolean = false) {
        val how = if (late) "late" else "home"
        App.store.putPrayer(s.key, rec(s).copy(doneAt = App.now(), how = how)); logged(s.key, how)
        val next = Road.with(s.prayer)
        if (both && next != null) slots(s.date).first { it.prayer == next }.let { App.store.putPrayer(it.key, rec(it).copy(doneAt = App.now(), how = how)); logged(it.key, how) }
        AfterPrayer.run(App.app)
    }

    /** Fixes how a prayer was logged. Null means it hasn't been prayed. */
    fun fix(s: Slot, how: String?) {
        App.store.putPrayer(s.key, rec(s).copy(doneAt = if (how == null) null else App.now(), how = how, arrivedAt = null))
        if (how != null && how != "missed") { logged(s.key, how); AfterPrayer.run(App.app) } else { Beat.schedule(App.app); AfterPrayer.clear(App.app) }
        GuardService.poke()
    }

    /** On a journey, by where he is or because he said so. */
    val travelling: Boolean get() = when (App.prefs.travel) { "on" -> true; "off" -> false; else -> App.prefs.away && App.prefs.masajid.isNotEmpty() }

    private fun logged(key: String, how: String) {
        val (day, prayer) = key.split('/')
        House.send("prayed", day, prayer, how)
        if (App.prefs.unloadNotes) Notes.forUnload(App.app, "$day $prayer ${if (how == "mosque") "mosque" else "home"}")
        Notes.clearPrayer(App.app)
        Beat.schedule(App.app)
    }

    // ---- way out ----

    fun exitWaitMin(now: Long = App.now()): Int = ExitPolicy.waitMin(App.store.exits(day(now)))

    fun exit(reason: String) {
        val now = App.now()
        App.store.addExit(day(now), now, reason)
        App.prefs.exitUntil = now + ExitPolicy.OPEN_MIN * MIN
    }

    // ---- what are you doing? ----

    fun scrollLockMin(now: Long = App.now()): Int = ScrollPolicy.lockMin(App.store.scrollsToday(day(now)))

    fun start(kind: Kind, who: String?, pkg: String) {
        val now = App.now()
        val mins = scrollLockMin(now)
        val id = App.store.addSession(day(now), Session(kind, who?.trim()?.ifEmpty { null }, pkg, now, 0))
        if (kind == Kind.SCROLL) { live = null; App.prefs.scrollUntil = now + mins * MIN }
        else live = Live(id, kind, who, pkg, kind.budgetMin * 60)
    }

    fun flushLive() { live?.let { App.store.setSessionSecs(it.id, it.secs) } }

    // ---- strict mode ----

    const val RELEASE_HOURS = 24
    fun askRelease() { App.prefs.releaseAt = App.now() + RELEASE_HOURS * HOUR }
    /** Only counts when the time is known for sure, so changing the clock doesn't end it early. */
    fun releaseReady(): Boolean = App.prefs.releaseAt.let { it != 0L && App.now() >= it } && App.sure()
    fun release() {
        App.prefs.strict = false; App.prefs.releaseAt = 0L
        Owner.release(App.app)
    }

    // ---- the day ----

    fun kind(d: LocalDate): DayKind {
        val h = Hijri.of(d, App.prefs.hijriShift); val n = Hijri.of(d.plusDays(1), App.prefs.hijriShift); val on = App.prefs.ramadanOn && App.prefs.shows("ramadan")
        fun fasts(x: LocalDate) = "fast" in App.store.kept(x.toString())
        return DayKind(h, on && h.ramadan, h.eid, fasts(d) && !h.eid, (on && n.ramadan) || (fasts(d.plusDays(1)) && !n.eid), travelling)
    }

    fun shape(d: LocalDate): DayShape = DayShape(d, slots(d), slots(d.plusDays(1)), App.prefs.sleepHours.toDouble(), zone,
        App.prefs.late.split(' ').takeIf { it[0] == d.toString() }?.getOrNull(1)?.toLongOrNull(), kind(d), App.prefs.masjidMin)

    fun workLate(hours: Int?) {
        val now = App.now()
        App.prefs.late = if (hours == null) "" else "${currentDay(now)} ${now + hours * HOUR + 30 * MIN}"
        Beat.schedule(App.app)
    }

    /** The day he's in. After midnight and before getting up, that's still yesterday's. */
    fun currentDay(now: Long = App.now()): LocalDate = date(now).let { d -> if (now < shape(d).wake - 2 * HOUR) d.minusDays(1) else d }

    private fun input(d: LocalDate, now: Long, tasks: List<Task>): PlanInput {
        val day = d.toString(); val s = shape(d); val off = off() + if (App.prefs.sunnahOn) SHOWN else emptySet()
        return PlanInput(now, s, App.store.prayers(day), tasks, events(s), App.store.added(day), if (App.prefs.shows("habits")) App.prefs.minimums.filter { it.id !in off() } else emptyList(), App.store.kept(day).keys, App.store.closed(day), if (App.prefs.shows("open-time")) App.prefs.suggestMax else 0, off,
            Learn.pace(App.store.timed()), App.prefs.leaveMin, trips(d, s))
    }

    /** Everything on his calendars from getting up to getting up again. */
    fun events(s: DayShape): List<Event> = Calendars.events(App.app, minOf(s.wake, s.date.atStartOfDay(zone).toInstant().toEpochMilli() + HOUR), s.nextWake)

    fun planDay(d: LocalDate, now: Long = App.now()): DayPlan = Planner.plan(input(d, now, App.store.tasks()))

    /** A deadline that can't be met with the open time left before it. */
    fun risk(d: LocalDate = currentDay()): Risk.Late? = Risk.first(App.store.tasks(), d, Learn.pace(App.store.timed())) { x -> Planner.open(input(x, App.now(), emptyList())) }

    // ---- finishing and clearing ----

    /** What takes the open spot at [from] once something leaves it. */
    private fun filler(from: Long): String {
        val d = currentDay(); val p = planDay(d)
        val t = p.entries.firstOrNull { it.kind == Block.TASK && it.e > maxOf(from, App.now()) } ?: return if (p.entries.any { it.kind == Block.TASK }) "" else "Nothing else is due, so that time is open."
        return if (t.s <= maxOf(from, App.now()) + 10 * MIN) t("{0} takes its place, at {1}.", t.title, hm(t.s)) else t("Next is {0}, at {1}.", t.title, hm(t.s))
    }

    private fun spot(t: Task): Long = planDay(currentDay()).entries.firstOrNull { it.task?.id == t.id }?.s ?: App.now()

    /** He ticked it. The timing decides whether that was work just now, or something finished before. Returns what to tell him. */
    fun tick(t: Task): Pair<Why, String> { val why = Clear.tick(t, App.now()); return why to leave(t, why) }

    /** Takes a task off the list for a reason, and says what fills the spot. */
    fun leave(t: Task, why: Why): String {
        val at = spot(t); val now = App.now()
        if (why == Why.DONE) Clear.took(t, now)?.let { App.store.addTimed(day(now), t.estimate(), it) }
        App.store.finishTask(t.id, currentDay().toString(), why)
        if (App.prefs.focusTask == t.id) stopFocus()
        val head = when (why) { Why.DONE -> "Done."; Why.BEFORE -> "Cleared as already done."; Why.UNREAL -> "Cleared. It won’t come back."; Why.DROPPED -> "Cleared." }
        return t("{0} {1}", head, filler(at)).trim()
    }

    fun stale(): List<Clear.Stale> = currentDay().let { d -> Clear.stale(App.store.tasks(), App.store.finishedSince(d.minusDays(30).toString()), d) }

    fun begin(t: Task) { App.store.putTask(t.copy(doing = true, began = App.now())) }

    /** Closes the phone while he works on it. */
    fun focus(t: Task?, title: String, mins: Int) {
        if (t != null) begin(t)
        App.prefs.focusTask = t?.id ?: ""; App.prefs.focusTitle = title; App.prefs.focusUntil = App.now() + mins * MIN
        GuardService.poke()
    }
    fun stopFocus() { App.prefs.focusUntil = 0L; App.prefs.focusTask = ""; GuardService.poke() }

    /** Library things he has switched off: adhkar kept off his day, or Friday extras. */
    private val SHOWN = setOf("duha", "qaylulah", "family", "dua-asr")
    fun off(): Set<String> = buildSet {
        if (App.prefs.adhkar == "none") { add("adhkar-am"); add("adhkar-pm"); add("dua-asr") }
        if (!App.prefs.fridayOn || !App.prefs.shows("friday")) { add("kahf"); add("salawat") }
    }

    /** Make ups are an extra. On by itself only if he already keeps count of them. */
    fun makeUpsOn(): Boolean = App.prefs.shows("makeups") && (App.prefs.makeUps ?: (App.prefs.owedFrom.isNotEmpty() || App.store.anyQada()))

    /** The last [n] days as stars, oldest first: which of the eight parts were kept. Null before he started. */
    fun nights(n: Int, today: LocalDate = currentDay()): List<Set<Int>?> {
        val from = today.minusDays(n - 1L).toString(); val first = date(App.prefs.startedAt).toString()
        val recs = App.store.prayers(from); val kept = App.store.keptSince(from); val worked = App.store.finishedDays(from)
        return (n - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong()).toString()
            if (d < first) return@map null
            buildSet {
                Prayer.entries.forEach { p -> recs["$d/${p.id}"]?.let { if (it.doneAt != null && it.how != "missed") add(POINT.getValue(p)) } }
                if (listOf("tilawah", "hifz", "murajaah").any { d in (kept[it] ?: emptySet()) }) add(1)
                if (d in worked) add(3)
                if (d in (kept["family"] ?: emptySet())) add(6)
            }
        }
    }
    private val POINT = mapOf(Prayer.FAJR to 0, Prayer.DHUHR to 2, Prayer.ASR to 4, Prayer.MAGHRIB to 5, Prayer.ISHA to 7)

    /** Pages read today, and how many he means to read. */
    fun pagesToday(d: LocalDate = currentDay()): Pair<Int, Int> {
        val read = App.prefs.quran("read").split(' ').takeIf { it[0] == d.toString() }?.getOrNull(1)?.toIntOrNull() ?: 0
        val page = App.prefs.quran("page").toIntOrNull() ?: 0
        val by = runCatching { LocalDate.parse(App.prefs.quran("by")) }.getOrNull()
        val pace = by?.let { com.samisalah.zawiya.core.Khatmah.perDay((page - read).coerceAtLeast(0), d, it) }?.let { Math.ceil(it).toInt() }
        return read to (pace ?: App.prefs.quran("goal").toIntOrNull() ?: 2).coerceIn(1, 604)
    }

    /** Returns true when that finished the whole Quran. A minus takes pages back. */
    fun readPages(n: Int, d: LocalDate = currentDay()): Boolean {
        val p = App.prefs; val next = (p.quran("page").toIntOrNull() ?: 0) + n
        val done = next >= com.samisalah.zawiya.core.Khatmah.PAGES
        p.setQuran("read", "$d ${(pagesToday(d).first + n).coerceAtLeast(0)}")
        p.setQuran("page", if (done) "1" else "${maxOf(next, 1)}"); if (done) p.setQuran("pos", "")
        if (n > 0) keep(d, "tilawah", "done")
        return done
    }

    /** The memorized pages that come around today. */
    fun revise(d: LocalDate = currentDay()): List<Int> = com.samisalah.zawiya.core.Juz.today(App.prefs.quran("juz"), App.prefs.quran("every").toIntOrNull() ?: 30, d)

    /** From half an hour before bed until it's time to get up. */
    fun windingDown(now: Long = App.now()): Boolean {
        val s = shape(currentDay(now))
        return now >= s.bed - 30 * MIN && now < s.nextWake
    }

    fun keep(d: LocalDate, item: String, how: String?) {
        if (App.prefs.minimumsFrom.isEmpty()) App.prefs.minimumsFrom = d.toString()
        App.store.keep(d.toString(), item, how)
    }

    /** Kept on how many of the last 30 days, or since he started. */
    fun consistency(item: String, today: LocalDate): Pair<Int, List<Boolean?>> {
        val from = App.prefs.minimumsFrom.ifEmpty { today.toString() }
        val days = App.store.keptSince(today.minusDays(29).toString())[item] ?: emptySet()
        val dots = (29 downTo 0).map { today.minusDays(it.toLong()).toString().let { x -> if (x < from) null else x in days } }
        return dots.count { it == true } to dots
    }

    /** One less left, because he prayed it. */
    fun madeUp(p: Prayer) = App.store.addQada(currentDay().toString(), p, 1)
    /** One more left: undoes today's, or adds to what he owes. */
    fun giveBack(p: Prayer) {
        val d = currentDay().toString()
        if ((App.store.qada(d)[p.id] ?: 0) > 0) App.store.addQada(d, p, -1)
        else { if (App.prefs.owedFrom.isEmpty()) App.prefs.owedFrom = d; App.prefs.setOwed(p.id, App.prefs.owed(p.id) + 1) }
    }
    /** Sets how many are left right now. */
    fun setLeft(p: Prayer, n: Int) {
        if (App.prefs.owedFrom.isEmpty()) App.prefs.owedFrom = currentDay().toString()
        val from = App.prefs.owedFrom
        App.prefs.setOwed(p.id, n + (App.store.madeSince(from)[p.id] ?: 0) - (App.store.missedSince(from)[p.id] ?: 0))
    }

    /** Make ups left, by the rule he set: prayed ones come off, a missed prayer goes back on. */
    fun owed(): Map<Prayer, Int> {
        val from = App.prefs.owedFrom
        if (from.isEmpty()) return emptyMap()
        val made = App.store.madeSince(from); val missed = App.store.missedSince(from)
        return Prayer.entries.associateWith { (App.prefs.owed(it.id) + (missed[it.id] ?: 0) - (made[it.id] ?: 0)).coerceAtLeast(0) }
    }

    /** Reads what Unload sent over. Returns how many tasks came in, or throws if it isn't that. */
    fun fromUnload(text: String): Int {
        val o = JSONObject(text.substring(text.indexOf('{').coerceAtLeast(0), text.lastIndexOf('}') + 1))
        require(o.optInt("zawiya") == 1) { "Not from Unload" }
        val ts = o.getJSONArray("tasks")
        val tasks = (0 until ts.length()).map { i ->
            val t = ts.getJSONObject(i)
            Task(t.getString("id"), t.getString("t"), if (t.has("m")) t.getInt("m") else null, t.optString("due").ifEmpty { null }?.let(LocalDate::parse),
                t.optInt("p", 2).coerceIn(1, 3), t.optInt("doing") == 1, true, App.now())
        }
        val es = o.optJSONArray("events") ?: JSONArray()
        val events = (0 until es.length()).map { i ->
            val e = es.getJSONObject(i)
            Event(e.getString("t"), OffsetDateTime.parse(e.getString("s")).toInstant().toEpochMilli(), OffsetDateTime.parse(e.getString("e")).toInstant().toEpochMilli())
        }
        App.store.replaceFromUnload(tasks, events)
        // what they sent over shows, whatever their level
        if (App.prefs.level != 0) App.prefs.opened = App.prefs.opened + setOf("tasks", "unload")
        // the make up balance only comes in once, so it can't overwrite what he's prayed since
        o.optJSONObject("makeups")?.let { m ->
            if (App.prefs.owedFrom.isEmpty()) {
                App.prefs.owedFrom = m.getString("from")
                Prayer.entries.forEach { App.prefs.setOwed(it.id, m.getJSONObject("left").getInt(it.id)) }
            }
        }
        App.prefs.unloadAt = App.now()
        return tasks.size
    }

    /** One day in the same shape Unload keeps in days/<date>. */
    fun unloadDay(d: LocalDate): JSONObject {
        val prayed = JSONObject()
        App.store.prayers(d.toString()).filterKeys { it.startsWith("$d/") }.forEach { (k, r) ->
            if (r.doneAt != null && r.how != "missed" && r.how != EXCUSED) prayed.put(k.substringAfter('/'), if (r.how == "mosque") "mosque" else "home")
        }
        val qada = JSONObject()
        App.store.qada(d.toString()).forEach { (k, n) -> if (n > 0) qada.put(k, n) }
        val min = JSONObject()
        val own = App.prefs.minimums.map { it.id }.toSet() + Library.all.map { it.id }
        App.store.kept(d.toString()).forEach { (k, v) -> if (v != "let go" && k in own) min.put(k, v) }
        return JSONObject().put("prayed", prayed).put("qada", qada).put("min", min)
    }
}
