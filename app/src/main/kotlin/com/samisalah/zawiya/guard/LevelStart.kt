package com.samisalah.zawiya.guard

import android.content.Context
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.Levels
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.Stage

/** Switches that only count while their part of Zawiya is in view for this person. */
object Levelled {
    private val p get() = App.prefs
    val wudu: Boolean get() = p.wuduOn && p.shows("wudu")
    val nudges: Boolean get() = p.nudges && p.shows("nudges")
    val khutbah: Boolean get() = p.fridayOn && p.shows("khutbah")
    val duas: Boolean get() = p.duasOn && p.shows("atmasjid")
    val count: Boolean get() = p.countOn && p.shows("atmasjid")
}

/** Keeps what someone had, and writes down the level they pick. Nothing here touches the lock or a prayer. */
object LevelStart {
    private val p get() = App.prefs

    /**
     * Once, on the first start that knows about levels: is this someone who was here already? If so, what's on for them today is written
     * down before anything can change it. If it fails it's tried again next time, and Zawiya goes on showing everything.
     */
    fun settle(c: Context) {
        if (p.hadBefore != null) return
        runCatching {
            val old = DayLevels.usedBeforeLevels(p.level, p.stored, App.store.prayers("0000").values.any { it.doneAt != null })
            if (old) {
                p.freeze(DayLevels.DEFAULTS)
                if ("minimums" !in p.stored) p.minimums = DayLevels.HABITS.mapNotNull(Library::get)
                val calendars = runCatching { Calendars.any(c) }.getOrDefault(false)
                p.opened = p.opened + DayLevels.had(p.stored, App.store.keptSince("0000").keys, App.store.filled(), calendars)
                p.explained = p.explained + p.opened
            }
            p.hadBefore = old
        }
    }

    /** Picking a level, the first time or any time after. What they turned on or used stays in view. No setting changes. */
    /**
     * Before At the masjid is first opened for someone who didn't have it: only what they asked for starts with it, "duas", "count" or
     * neither. Whoever already had it keeps their switches.
     */
    fun onlyAtMasjid(asked: String = "") {
        if (p.shows("atmasjid")) return
        p.duasOn = asked == "duas"; p.countOn = asked == "count"
    }

    fun pick(c: Context, stage: Stage) {
        p.opened = p.opened + Levels.found(p.stored, App.store.keptSince("0000").keys, App.store.filled())
        p.explained = p.explained + p.opened
        p.level = stage.n
        Beat.schedule(c); GuardService.poke()
    }
}
