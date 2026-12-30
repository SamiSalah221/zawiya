package com.samisalah.zawiya.guard

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Fade
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.slot

/**
 * The guide that's open right now, on the closed phone or on a page. It's only kept in memory: it never logs a prayer and never
 * closes the phone. All it can do is keep an already closed screen up a little longer, so the gentle way doesn't take it away in the
 * middle of a prayer.
 */
object Walk {
    /** Left alone this long, it lets go. */
    const val IDLE = 10 * MIN

    var closed: Run? = null; private set
    var slot: Slot? = null; private set
    private var touched = 0L
    /** The closed screen it was on came down, so it holds nothing until it is on one again. Their place is kept. */
    private var down = false
    /** The emergency exit is on screen, so the guide holds nothing open. */
    var aside = false
    /** They closed it. Their place is kept for this prayer. */
    var away = false; private set
    /** The one on a page inside the app. */
    var page: Run? = null

    fun start(s: Slot) {
        end()
        val memory = Fade.Memory.read(App.prefs.guideFade)
        // the cards come first until they've agreed to see less of them
        val cards = Guide.cards(App.prefs.guideWho).filter { memory.help(it.part) == Fade.FULL }
        closed = Run("closed", cards + Guide.wudu(memory.help(Guide.WHOLE_WUDU)) + Guide.prayer(s.prayer, Engine.travelling, App.prefs.guideNotYet), s.prayer)
        slot = s; touch()
    }

    fun touch() { touched = App.now() }
    fun recent(now: Long = App.now()): Boolean = now - touched in 0 until IDLE

    fun up() { down = false }
    fun down() { down = true }
    fun leave() { away = true }
    fun resume() { away = false; touch() }

    fun end() {
        // a go that stopped part way still counts, once
        closed?.let { run ->
            if (!run.counted && run.seen.isNotEmpty()) {
                run.counted = true
                App.prefs.guideFade = Fade.ran(Fade.Memory.read(App.prefs.guideFade), run.seen, run.helped, Engine.date(App.now()).toEpochDay()).pack()
            }
        }
        closed = null; slot = null; aside = false; away = false; down = false
    }

    /**
     * What the closed screen shows when the lock asks for [real]. While they're in the guide it stays, also when the phone would have
     * opened by itself or the next prayer has come in. It's only for a screen that's already closed, and it never opens one.
     */
    fun over(real: Lock?, now: Long = App.now()): Lock? {
        val held = holding(now) as Lock.Prayer? ?: return real
        return if ((real as? Lock.Prayer)?.gate?.slot?.key == held.gate.slot?.key) real else held
    }

    /** What keeps the closed screen up while someone is in the middle of it, after it would have opened by itself. Null lets it open. */
    fun holding(now: Long = App.now()): Lock? {
        val s = slot ?: return null
        if (closed == null || down || aside || away || !recent(now) || now < App.prefs.exitUntil || Engine.resting) return null
        if (App.store.prayers(s.date.toString())[s.key]?.doneAt != null) return null
        return Lock.Prayer(if (now >= s.ends) Gate.PrayLate(s) else Gate.PrayHome(s, s.adhan + App.prefs.rules.minPrayMin * MIN))
    }
}
