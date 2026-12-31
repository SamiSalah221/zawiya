package com.samisalah.zawiya.ui

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Front
import com.samisalah.zawiya.guard.Engine

/** The card that says the app looks different. Someone who was set up before this version sees it once, on the first screen. */
internal object NewLook {
    /** Settled the first time this version opens. Someone who is still setting up, or about to, is never told. */
    fun decide(setUp: Boolean) { if (App.prefs.newLook.isEmpty()) App.prefs.newLook = if (setUp) "due" else "no" }

    /** Called each time the first screen is drawn, until it has been closed once. */
    fun show(a: MainActivity) {
        if (App.prefs.newLook != "due" || a.isFinishing || a.isDestroyed || !App.prefs.placed || a.sheets.showing || a.sheets.saying || Engine.lock() != null) return
        val cards = FrontCards(a); val now = App.now()
        // when that can't be told, it isn't the moment
        val busy = runCatching { cards.due(now) != null || cards.gather(Engine.date(now), now).any { waits(it.thing) } }.getOrDefault(true)
        if (busy) return
        // it counts as seen once they've closed it, so a screen rebuilt under it brings it back
        a.sheets.show({ App.prefs.newLook = "shown" }) {
            put(a.title("Zawiya looks different", Night, 24f), 14)
            put(a.body("Everything you had is still here, behind three doors: Pray, My day and My phone.", Night, 16f), 12)
            put(a.body("Looking for something? Type it into Find, the way you would say it.", Night, 16f), 10)
            put(a.button("Got it", Night, true) { a.sheets.close() }, 20)
        }
    }

    /** A late adhan or a wrong clock holds it back. A permission or the lock being off can stay that way for months, so those don't. */
    private fun waits(x: Front.Thing) = x.kind == Front.Kind.WARNING && x.warning != Front.Warning.LOCK_OFF && x.warning != Front.Warning.PERMISSION
}
