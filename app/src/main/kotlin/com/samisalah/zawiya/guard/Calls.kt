package com.samisalah.zawiya.guard

import android.app.NotificationManager
import android.content.Context
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Call
import com.samisalah.zawiya.core.Late
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.t

/** When each adhan really came. */
object Calls {
    private val p get() = App.prefs

    fun log(): List<Call> = Late.read(p.calls)
    private fun add(c: Call) { p.calls = Late.write(Late.add(log(), c)) }

    /** Finds the ones that never went out. Runs with every beat, and when his day is opened. */
    fun look(now: Long = App.now()) {
        val on = p.placed && p.adhanOn && !Engine.resting
        // turned off, just turned on, or the times themselves changed: what came in before now wasn't expected
        val by = p.run { "${Engine.zone.id} ${method.id} $laterAsr $away ${masajid.size} ${Math.round(lat * 5)} ${Math.round(lng * 5)}" }
        if (!on || p.callsFrom == 0L || p.callsFrom > now || by != p.callsBy) { p.callsFrom = now; p.callsBy = by }
        if (on) Late.gone(now, Engine.around(now), p.callsFrom).forEach { if (p.once("${it.key} adhan")) add(Call(it.key, it.adhan, null, it.jumuah)) }
    }

    /** One is going out right now. Gives back what it should say: [usual], or that it's late. */
    fun came(c: Context, s: Slot, now: Long, usual: String): String {
        if (s.adhan + Late.FINE < p.callsFrom) return usual
        if (c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) add(Call(s.key, s.adhan, now, s.jumuah))
        val late = Late.words(s.label, s.adhan, now, Engine::hm) ?: return usual
        return if (s.iqamahs.any { it > now }) t("{0} {1}", late, usual) else late
    }

    /** For an adhan left out on purpose, so it isn't taken for one that never came. */
    fun skipped(s: Slot) { p.once("${s.key} adhan") }

    /** Why the adhan would make no sound, or null when it will. */
    fun silent(c: Context): String? {
        val ch = c.getSystemService(NotificationManager::class.java).getNotificationChannel(Notes.ADHAN) ?: return null
        return if (ch.importance == NotificationManager.IMPORTANCE_NONE) "Switched off in your phone’s settings" else if (ch.importance < NotificationManager.IMPORTANCE_DEFAULT || ch.sound == null) "Set to be silent in your phone’s settings" else null
    }

    /** The one to mention on his day. */
    fun notice(now: Long): Call? {
        if (!p.adhanOn || Engine.resting) return null
        look(now)
        val today = Engine.day(now); val c = Late.notice(now, today, log(), p.callsSaid) ?: return null
        if (!p.callsSaid.startsWith(today)) p.callsSaid = "$today ${c.key}"
        return c
    }
    fun seen() { if (p.callsSaid.isNotEmpty() && !p.callsSaid.endsWith(" seen")) p.callsSaid += " seen" }
}
