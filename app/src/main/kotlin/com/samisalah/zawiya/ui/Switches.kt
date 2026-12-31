package com.samisalah.zawiya.ui

import android.Manifest
import android.app.NotificationManager
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Spell
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Heart

/*
 * The switches that can be flipped from more than one place, by their names in Prefs. A page and the search both come here, so a
 * switch does the same thing and has the same follow ups wherever it was tapped. Nothing that decides when the phone closes is here.
 */

/** How the switch stands. */
internal fun isOn(setting: String): Boolean = App.prefs.let { p ->
    when (setting) {
        "wuduOn" -> p.wuduOn; "sunnahOn" -> p.sunnahOn; "makeUps" -> Engine.makeUpsOn(); "fridayOn" -> p.fridayOn; "ramadanOn" -> p.ramadanOn
        "momentsOn" -> p.momentsOn; "reelsOff" -> p.reelsOff; "askOn" -> p.askOn; "spellOn" -> p.spellOn
        else -> error("no switch called $setting")
    }
}

/** Every setting as it's stored, to hand back to [putBack]. */
internal fun stored(): Map<String, Any?> = App.prefs.stored.toMap()

/**
 * Puts a switch back exactly as [was] had it. One nobody had touched is untouched again, and the dhikr keeps the time it was
 * waiting for. It writes what was there and asks nothing.
 */
internal fun MainActivity.putBack(setting: String, was: Map<String, Any?>) {
    App.prefs.restore(was, if (setting == "momentsOn") listOf("momentsOn", "momentAt") else listOf(setting))
    if (setting == "momentsOn" && !App.prefs.momentsOn) getSystemService(NotificationManager::class.java).cancel(Heart.ID_MOMENT)
    Beat.schedule(this); GuardService.poke(); draw(true)
}

/** Some letters can't spell the Arabic out, and then there's no switch for it. */
internal fun canSwitch(setting: String): Boolean = setting != "spellOn" || Spell.can(Words.lang)

/**
 * Turns [setting] on or off, the way its page does. The first time, a part of Zawiya says what it does and waits for a yes, so
 * [done] runs only once it has really changed. It gets what there is to say about it, when there is something.
 */
internal fun MainActivity.flip(setting: String, on: Boolean, done: (String?) -> Unit = { it?.let(sheets::say) }) {
    val p = App.prefs
    when (setting) {
        "wuduOn" -> turn("wudu", on) { p.wuduOn = on; Beat.schedule(this); draw(true); done(null) }
        "sunnahOn" -> turn("sunnah", on) { p.sunnahOn = on; done(null) }
        "makeUps" -> turn("makeups", on) { p.makeUps = on; draw(true); done(null) }
        "fridayOn" -> turn("friday", on) { p.fridayOn = on; draw(true); done(null) }
        "ramadanOn" -> turn("ramadan", on) { p.ramadanOn = on; Beat.schedule(this); done(null) }
        "reelsOff" -> turn("closed", on) { p.reelsOff = on; GuardService.poke(); done(null) }
        "askOn" -> { p.askOn = on; GuardService.poke(); done(null) }
        "spellOn" -> turn("spelling", on) { p.spellOn = on; draw(true); done(null) }
        "momentsOn" -> turn("dhikr", on) {
            Heart.moments(on, this); draw(true)
            if (on && !has(Manifest.permission.POST_NOTIFICATIONS)) { allow(3, Manifest.permission.POST_NOTIFICATIONS); done(null) } else done(if (on && p.placed) moments.first() else null)
        }
        else -> error("no switch called $setting")
    }
}
