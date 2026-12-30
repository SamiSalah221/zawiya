package com.samisalah.zawiya.guard

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Closes
import com.samisalah.zawiya.core.Held
import com.samisalah.zawiya.core.How
import com.samisalah.zawiya.core.LockOff
import com.samisalah.zawiya.core.Look
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Late
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Setup
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Style
import com.samisalah.zawiya.core.Verdict
import com.samisalah.zawiya.core.slot
import com.samisalah.zawiya.core.t

/** How the phone closes for prayer: what he picked, and where it is now. The deciding is in core/Style.kt. */
object Closing {
    private val p get() = App.prefs
    private val held = Held()
    private var look: Look? = null

    val style: Style get() = Style.of(p.closing)
    val gentle: Boolean get() = style == Style.GENTLE
    val reminds: Boolean get() = style == Style.REMIND
    fun how() = How(style, Closes.minutes(p.gentleMin), p.shut)

    /** Stands where the plain question to GateKeeper stood, and in the full way it is that question. */
    fun evaluate(now: Long, slots: List<Slot>, recs: Map<String, Rec>): Verdict {
        val l = Closes.evaluate(now, slots, recs, p.rules, p.countFrom, how()); look = l
        l.let.forEach { open(it, now) }
        return Verdict(l.gate, l.settle)
    }

    /** When the closed screen opens without an answer. */
    fun opensAt(): Long? = if (gentle) look?.opensAt else null

    /** It opened by itself. It stays open for this prayer, and one quiet notification says so. */
    private fun open(s: Slot, now: Long) {
        if (p.shut[s.key] == Closes.LET) return
        note(mapOf(s.key to Closes.LET))
        Notes.clearPrayer(App.app); Tell.waiting(App.app, s, now)
    }

    private fun note(m: Map<String, Long>) { p.shut = (p.shut + m).toSortedMap().let { all -> all.keys.toList().takeLast(20).associateWith(all::getValue) } }

    /** The closed screen is up for this. Called again every second while it is. */
    fun shown(lock: Lock, now: Long = App.now()) {
        if (!gentle || lock !is Lock.Prayer) return
        val l = look ?: return; val first = l.up.firstOrNull() ?: return
        start(l, now)
        // the second clock: even if the first one is wrong, it doesn't stay closed for longer than he picked
        if (held.over(first.key, SystemClock.elapsedRealtime(), p.gentleMin)) l.up.forEach { open(it, now) }
    }

    private fun start(l: Look, now: Long) { val new = Closes.shown(now, l, p.shut); if (new.isNotEmpty()) { note(new); Beat.schedule(App.app) } }

    /** He said where he's praying. */
    fun answered(s: Slot, plan: Plan) {
        if (!gentle) return
        held.forget()
        p.shut = Closes.answered(s.key, plan, Engine.gate().slot?.key == s.key, p.shut)
    }

    /** When it opens by itself, for the alarm that says the prayer is still waiting. Null until the count has started. */
    fun next(now: Long): Long? {
        val l = look?.takeIf { gentle && it.up.isNotEmpty() } ?: return null; val shut = p.shut
        return l.opensAt?.takeIf { it > now && l.up.all { s -> (shut[s.key] ?: Long.MAX_VALUE) in 0..now } }
    }

    // ---- changing it ----

    enum class Said { /** Strict mode is on, and that would make it easier. */ NO, DONE, /** A prayer that's already here is left alone. */ NEXT }

    fun set(to: Style, minutes: Int = p.gentleMin): Said {
        val was = how(); val next = was.copy(style = to, minutes = Closes.minutes(minutes)); if (was == next) return Said.DONE
        if (!Closes.may(p.strict, was, next)) return Said.NO
        val now = App.now(); var spared = emptySet<String>()
        if (p.placed) {
            Engine.gate(now)
            spared = Closes.spared(now, Engine.around(now), App.store.prayers(Engine.date(now).minusDays(2).toString()), p.rules, p.countFrom, how(), how().copy(style = to, minutes = next.minutes))
            if (spared.isNotEmpty()) note(spared.associateWith { Closes.LET })
        }
        p.closing = to.id; p.gentleMin = next.minutes; held.forget(); look = null
        if (p.setupEnded && to != Style.REMIND && enabled(App.app)) p.closedBefore = true
        Engine.gate(now); Beat.schedule(App.app); GuardService.poke()
        return if (spared.isEmpty()) Said.DONE else Said.NEXT
    }

    /** A copy that was brought back can't be the way around strict mode. */
    fun restored(was: How) { if (!Closes.may(p.strict, was, how())) { p.closing = was.style.id; p.gentleMin = was.minutes }; look = null }

    // ---- words for the closed screen ----

    private fun atMost() = Reports.plural(Closes.minutes(p.gentleMin), "minute")
    /** Under "Going to the masjid". */
    fun going(at: Long): String = if (at <= App.now()) t("Phone stays closed for {0} at most", atMost()) else t("Phone closes at {0}, for {1} at most", Engine.hm(at), atMost())
    /** Under "Praying at home". */
    fun home(s: Slot): String = if (App.now() < s.adhan) t("Phone closes at {0}, for {1} at most", Engine.hm(s.adhan), atMost()) else "Phone opens once you’ve prayed"
    /** In the notification at prayer time. */
    fun untilThen(): String = if (gentle) t("Your phone closes for {0} at most.", atMost()) else "Your phone is closed until you’ve prayed."

    // ---- with each beat ----

    private const val MASJID = "com.samisalah.zawiya.MASJID "
    private const val HOME = "com.samisalah.zawiya.HOME "
    fun intents(c: Context, s: Slot): List<Intent> = listOf(MASJID, HOME).map { Intent(c, BeatReceiver::class.java).setAction(it + s.key) }

    /** An answer from the notification that asks before the adhan. True when it was one. */
    fun heard(c: Context, i: Intent): Boolean {
        val a = i.action ?: return false; val plan = if (a.startsWith(MASJID)) Plan.MASJID else if (a.startsWith(HOME)) Plan.HOME else return false
        val now = App.now(); val key = a.substringAfter(' ')
        Engine.around(now).firstOrNull { it.key == key && now < it.ends && App.store.prayers(it.date.toString())[key]?.doneAt == null }?.let { Engine.plan(it, plan) }
        Tell.clear(c); Beat.schedule(c); GuardService.poke()
        return true
    }

    fun beat(c: Context, now: Long) {
        // with the lock off nobody sees the closed screen, so the count can't wait for that
        if (gentle && !GuardService.running) look?.let { start(it, now) }
        if (!p.placed || p.settingUp || Engine.resting) return
        val all = Engine.around(now); fun rec(s: Slot) = App.store.prayers(s.date.toString())[s.key] ?: Rec()
        if (gentle) all.firstOrNull { s -> !s.jumuah && now >= s.opensAt(p.lead) && now < s.adhan && rec(s).let { it.doneAt == null && it.arrivedAt == null && it.plan == Plan.NONE } }?.let { if (p.once("${it.key} asked")) Tell.question(c, it) }
        val here = all.firstOrNull { now >= it.adhan && now < it.adhan + Late.GONE } ?: return
        // the adhan is the reminder when it's on
        if (reminds && !p.adhanOn && rec(here).doneAt == null && p.once("${here.key} remind")) Notes.prayer(c, t("Time for {0}", here.label), if (here.iqamahs.isEmpty()) "It’s time." else if (here.jumuah) t("Khutbah at {0}.", Engine.hm(here.iqamahs.first())) else t("Iqamah at {0}.", Engine.hm(here.iqamahs.first())))
        lockOff(c, here, now)
    }

    // ---- whether the lock is on ----

    /** What the phone's settings say. */
    fun enabled(c: Context): Boolean = (Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains("${c.packageName}/")

    /** The lock just started. */
    fun on() {
        if (Setup.firstClose(p.setupEnded, p.closedBefore, reminds)) { p.closeFrom = App.now(); p.closedBefore = true }
        p.lockWas = true; p.lockGone = 0; Tell.clearOff(App.app)
    }

    /** Before this was kept, only the lock counted time in apps, so any of that means it was on. */
    private fun had(now: Long): Boolean = p.lockWas ?: (0L..7L).any { App.store.used(Engine.date(now).minusDays(it).toString()).isNotEmpty() }.also { p.lockWas = it }

    private fun lockOff(c: Context, here: Slot, now: Long) {
        val on = enabled(c); val running = GuardService.running; val had = had(now)
        if (p.once("${here.key} lock")) p.lockGone = if (on && !running) p.lockGone + 1 else 0
        val why = LockOff.why(style, Engine.resting, had, on, running, p.lockGone) ?: return
        if (p.once("${Engine.day(now)} lock off")) Tell.lockOff(c, why)
    }
}
