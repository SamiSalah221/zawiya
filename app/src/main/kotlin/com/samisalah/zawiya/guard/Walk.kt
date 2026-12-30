package com.samisalah.zawiya.guard

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.Slot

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
    /** The emergency exit is on screen, so the guide holds nothing open. */
    var aside = false
    /** The one on a page inside the app. */
    var page: Run? = null

    fun start(s: Slot) {
        val wudu = Guide.wudu(com.samisalah.zawiya.core.Fade.Memory.read(App.prefs.guideFade).help(Guide.WHOLE_WUDU))
        closed = Run("closed", wudu + Guide.prayer(s.prayer, Engine.travelling, App.prefs.guideNotYet), s.prayer)
        slot = s; aside = false; touch()
    }

    fun touch() { touched = App.now() }

    fun end() { closed = null; slot = null; aside = false }

    /** What keeps the closed screen up while someone is in the middle of it, after it would have opened by itself. Null lets it open. */
    fun holding(now: Long = App.now()): Lock? {
        val s = slot ?: return null
        if (closed == null || aside || now - touched !in 0 until IDLE || now < App.prefs.exitUntil || Engine.resting) return null
        if (App.store.prayers(s.date.toString())[s.key]?.doneAt != null) return null
        return Lock.Prayer(if (now >= s.ends) Gate.PrayLate(s) else Gate.PrayHome(s, s.adhan + App.prefs.rules.minPrayMin * MIN))
    }
}
