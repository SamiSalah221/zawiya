package com.samisalah.zawiya.guard

import android.content.Context
import android.util.Log
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Iqamah
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Masjidal
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Timetable
import com.samisalah.zawiya.core.t
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.concurrent.Executors

/** Follows the iqamah times a masjid posts, and says when one moves. It looks twice a day, and keeps the last ones for when there's no internet. */
object MasjidTimes {
    private val io = Executors.newSingleThreadExecutor()
    private fun file() = File(App.app.filesDir, "live.csv")
    /** Only tests replace this. */
    internal var fetch: (String) -> String = ::web
    internal fun web(u: String): String {
        val h = URL(u).openConnection() as HttpURLConnection
        return try { h.connectTimeout = 15_000; h.readTimeout = 30_000; h.setRequestProperty("Accept", "application/json, text/html"); check(h.responseCode == 200) { t("it answered {0}", h.responseCode) }
            val b = h.inputStream.use { it.readNBytes(LIMIT + 1) }; check(b.size <= LIMIT) { "too big" }; b.toString(Charsets.UTF_8) } finally { h.disconnect() }
    }
    private const val LIMIT = 4_000_000

    /** The number of the masjid being followed, or null. The main masjid's own, or the one that came with its timetable. */
    fun id(): String? {
        if (App.prefs.liveOff) return null; val m = App.prefs.masajid.firstOrNull() ?: return null
        val s = m.live.ifEmpty { Engine.shipped.firstOrNull { (x, _) -> Math.abs(x.lat - m.lat) < .01 && Math.abs(x.lng - m.lng) < .01 }?.second?.let(Timetable::live).orEmpty() }
        return s.takeIf { it.startsWith("masjidal ") }?.substringAfter(' ')
    }

    private fun kept(): Pair<String, Timetable>? = try { file().takeIf { it.exists() }?.readText()?.let { it.lineSequence().first().removePrefix("# ") to Timetable.parse(it) } } catch (e: Exception) { null }

    /** What the masjid posted last. A Jumu'ah the feed leaves out is taken from [other], which happens when a masjid has three. */
    fun table(other: Timetable?): Timetable? {
        val me = id() ?: return null; val (who, live) = kept()?.takeIf { it.first == me } ?: return null
        val rows = if (other == null) live.rows else other.rows + live.rows
        return Timetable(rows, if (other != null && other.jumuah.containsAll(live.jumuah)) other.jumuah else live.jumuah)
    }

    /**
     * Looks when it's been half a day, or when asked. [done] hears what came of it.
     * Never name this check: [web] uses Kotlin's own check, and would call this one instead, so every download would ask for two more.
     */
    fun look(now: Boolean = false, done: ((String) -> Unit)? = null) {
        val me = id() ?: return; val p = App.prefs; val at = System.currentTimeMillis()
        if (!now && (at - p.liveAt < 12 * HOUR || at - p.liveTried < 30 * MIN)) return
        p.liveTried = at; val from = Engine.date().minusDays(1)
        io.execute {
            val got = try { Masjidal.read(fetch(Masjidal.url(me, from, from.plusDays(75)))) } catch (e: Exception) { Log.w("Zawiya", "iqamah", e); null }
            App.app.mainExecutor.execute { if (got == null) done?.invoke("Couldn’t reach your masjid’s times. The last ones stay.") else { keep(me, got); done?.invoke("These are the newest.") } }
        }
    }

    /** Puts new times in, and says what the masjid changed about days it had already posted. */
    internal fun keep(me: String, got: Masjidal.Posted) {
        val old = kept()?.takeIf { it.first == me }?.second; file().writeText("# $me\n" + Masjidal.csv(got)); App.prefs.liveAt = System.currentTimeMillis(); Engine.timesChanged(); Engine.tripsChanged()
        if (old != null && App.prefs.iqamahNews) Iqamah.changed(old.rows, got.rows, Engine.date()).forEach { m ->
            if (App.prefs.once("moved ${m.prayer.id} ${m.on} ${m.to}")) Notes.iqamah(App.app, t("{0} moved at your masjid", m.prayer.label), t("Iqamah is {0} instead of {1}, from {2}.", Say.clock(m.to), Say.clock(m.from), day(m.on)), m.prayer.ordinal)
        }
        Beat.schedule(App.app); GuardService.poke()
    }

    private fun day(d: LocalDate): String = when (d) { Engine.date() -> t("today"); Engine.date().plusDays(1) -> t("tomorrow"); else -> Say.long(d) }

    /** The evening before a set time moves, once. */
    fun tell(c: Context) {
        if (!App.prefs.iqamahNews || Engine.resting || App.prefs.away) return; val now = App.now(); val d = Engine.date(now); val s = Engine.slots(d)
        if (s[0].iqamahs.isEmpty() || now < s[3].adhan + 20 * MIN) return
        val m = Iqamah.moves(Engine.timetable().rows, d.plusDays(1)); if (m.isEmpty() || !App.prefs.once("moves ${d.plusDays(1)}")) return
        Notes.iqamah(c, "New iqamah times from tomorrow", m.joinToString(t(", ")) { t("{0} {1}", it.prayer.label, Say.clock(it.to)) }, 9)
    }

    // ---- starting to follow one ----

    class Found(val id: String, val posted: Masjidal.Posted)

    /** From a link to the masjid's times, its website, or its number. The website is opened once to look for the number in it. */
    fun find(s: String, done: (Found?, String) -> Unit) {
        val text = s.trim(); val from = Engine.date()
        io.execute {
            var why = "That didn’t have a masjid’s times in it. Look for a link with masjid_id in it."
            val f = try {
                val me = Masjidal.id(text) ?: Regex("(https?://)?[\\w.-]+\\.[a-z]{2,}\\S*", RegexOption.IGNORE_CASE).matchEntire(text)?.value?.let { u ->
                    val page = fetch(if (u.startsWith("http", true)) u.replaceFirst("http://", "https://", true) else "https://$u")
                    Masjidal.id(page).also { if (it == null && "masjidal" in page.lowercase()) why = "That site gets its times from Masjidal, but doesn’t show its number. Open the masjid in the Athan+ app, share its times, and paste that link." }
                }
                me?.let { Masjidal.read(fetch(Masjidal.url(it, from, from.plusDays(75))))?.let { p -> Found(it, p) } }
            } catch (e: Exception) { Log.w("Zawiya", "masjid", e); why = "Couldn’t open that. Check the link and your internet."; null }
            App.app.mainExecutor.execute { done(f, why) }
        }
    }

    fun follow(f: Found) {
        App.prefs.masajid = App.prefs.masajid.mapIndexed { i, m -> if (i == 0) m.copy(live = "masjidal ${f.id}") else m }; App.prefs.liveOff = false; keep(f.id, f.posted)
    }
    fun stop() { App.prefs.masajid = App.prefs.masajid.mapIndexed { i, m -> if (i == 0) m.copy(live = "") else m }; App.prefs.liveOff = true; App.prefs.liveAt = 0L; file().delete(); Engine.timesChanged(); Engine.tripsChanged(); Beat.schedule(App.app) }
}
