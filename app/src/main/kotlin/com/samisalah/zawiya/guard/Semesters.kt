package com.samisalah.zawiya.guard

import android.content.Context
import android.util.Log
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Semester
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Timetable
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.Executors

/** Works out the semester check away from the screen, keeps the last answer, and notices when a new term comes in. */
object Semesters {
    private val io = Executors.newSingleThreadExecutor()
    private var key = ""; private var at = 0L; private var asked = ""
    private var last: Semester.Term? = null
    /** It couldn't be worked out, like when a calendar can't be read. */
    var failed = false; private set

    /** From today for 18 weeks, or the dates he picked, until those are over. */
    fun range(today: LocalDate = Engine.date()): Pair<LocalDate, LocalDate> =
        App.prefs.semesterRange.split(' ').takeIf { it.size == 2 }?.let { runCatching { LocalDate.parse(it[0]) to LocalDate.parse(it[1]) }.getOrNull() }?.takeIf { !it.second.isBefore(today) } ?: (today to today.plusWeeks(Semester.WEEKS.toLong()).minusDays(1))

    private fun key(c: Context, r: Pair<LocalDate, LocalDate>): String = App.prefs.run {
        listOf(r, Engine.zone.id, away, lat, lng, method.id, laterAsr, gaps, jumuahAt, masjidMin, masajid.firstOrNull(), links.map { Triple(it.id, it.on, it.at) }, calOn.sorted(), calOff.sorted(), classes, semesterOut.sorted(), semesterJumuah, App.store.hidden().map { it.first }, Calendars.allowed(c)).joinToString("/")
    }

    /**
     * The term, or null while it's being worked out. [done] runs on the main thread when there's a new answer. An answer that's more than
     * a minute old is shown while a fresh one is made, since the phone's own calendars can change without saying so.
     */
    fun term(c: Context, done: () -> Unit): Semester.Term? {
        val r = range(); val k = key(c, r); val now = System.currentTimeMillis()
        val old = last.takeIf { k == key }
        if ((old != null || (failed && k == key)) && now - at in 0..60_000) return old
        if (asked != k) {
            asked = k; val p = App.prefs; val app = App.app; val zone = Engine.zone; val typed = p.classes; val out = p.semesterOut; val travel = p.masjidMin; Engine.timetable()
            io.execute {
                val t = try {
                    val from = start(r.first, zone); val to = start(r.second.plusDays(1), zone)
                    Semester.check(Calendars.fresh(app, from, to) + typed.flatMap { it.events(r.first, r.second, zone) }, Semester.days(r.first, r.second, ::slots), r.first, r.second, zone, travel, out, typed.filter { it.work }.map { it.key }.toSet())
                } catch (e: Exception) { Log.w("Zawiya", "semester", e); null }
                app.mainExecutor.execute { if (asked == k) { asked = ""; last = t; key = k; at = System.currentTimeMillis(); failed = t == null; done() } }
            }
        }
        return old
    }

    private fun start(d: LocalDate, z: ZoneId) = Timetable.at(d, LocalTime.MIN, z)

    /** Away from home, the term is still at home, so it goes by the masjid's place and not the phone's. */
    private fun slots(d: LocalDate): List<Slot> {
        val p = App.prefs; val m = p.masajid.firstOrNull()
        if (if (p.away && m != null) Timetable.sunless(d, m.lat, m.lng) else Timetable.sunless(d, p.lat, p.lng)) return emptyList()
        val all = if (p.away && m != null) Engine.timetable().day(d, Engine.zone, m.lat, m.lng, true, p.method, p.laterAsr, p.gaps, p.jumuahAt) else Engine.slots(d)
        return if (p.semesterJumuah) all else all.map { if (it.jumuah) it.copy(jumuah = false, iqamahs = emptyList()) else it }
    }

    // ---- a new term ----

    private const val MANY = 3
    private var looked = ""

    /** True for three days after a new term comes in from a calendar, or until he's seen the check. */
    fun offer(c: Context, today: LocalDate): Boolean {
        look(c, today)
        val d = runCatching { LocalDate.parse(App.prefs.semesterOffer) }.getOrNull() ?: return false
        return !today.isBefore(d) && today.isBefore(d.plusDays(3))
    }
    fun seen() { if (App.prefs.semesterOffer.isNotEmpty()) App.prefs.semesterOffer = "" }

    /** Once a day, and whenever a calendar changes: are there classes here that weren't before? */
    private fun look(c: Context, today: LocalDate) {
        val p = App.prefs; val links = p.links.filter { it.on }; if (links.isEmpty() && !Calendars.allowed(c)) return
        val k = "$today ${links.map { it.id to it.at }} ${p.calOn.sorted()} ${p.calOff.sorted()}"; if (k == looked) return
        looked = k; val app = App.app; val zone = Engine.zone
        io.execute {
            val now = try { Semester.courses(Calendars.fresh(app, start(today, zone), start(today.plusWeeks(Semester.WEEKS.toLong()), zone)), zone).filter { it.meets.size > 2 }.map { it.id }.toSet() } catch (e: Exception) { Log.w("Zawiya", "new term", e); return@execute }
            app.mainExecutor.execute { if (looked == k && now.isNotEmpty()) { val known = p.semesterKnown; if ((now - known).size >= MANY) p.semesterOffer = today.toString(); p.semesterKnown = if (known.size > 200) now else known + now } }
        }
    }

    /** Only tests need this. */
    internal fun forget() { last = null; key = ""; asked = ""; at = 0L; failed = false; looked = "" }
}
