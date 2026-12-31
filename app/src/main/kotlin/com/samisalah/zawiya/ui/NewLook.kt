package com.samisalah.zawiya.ui

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Front
import com.samisalah.zawiya.guard.Engine

/** The card that says the app looks different. Someone who was set up before this version sees it once, on the first screen. */
internal object NewLook {
    /** Settled the first time this version opens. Someone who is still setting up, or about to, is never told. */
    fun decide(setUp: Boolean) { if (App.prefs.newLook.isEmpty()) App.prefs.newLook = if (setUp) "due" else "no" }

    /** Called on the first screen. It waits while there's a sheet up, a prayer to pray, or something wrong. */
    fun show(a: MainActivity) {
        if (App.prefs.newLook != "due" || a.isFinishing || a.isDestroyed || !App.prefs.placed || a.sheets.showing || Engine.lock() != null) return
        val cards = FrontCards(a); val now = App.now()
        // when that can't be told, it isn't the moment
        val busy = runCatching { cards.due(now) != null || cards.gather(Engine.date(now), now).any { it.thing.kind == Front.Kind.WARNING } }.getOrDefault(true)
        if (busy) return
        App.prefs.newLook = "shown"
        a.sheets.show {
            put(a.title("Zawiya looks different", Night, 24f), 14)
            put(a.body("Everything you had is still here, behind three doors: Pray, My day and My phone.", Night, 16f), 12)
            put(a.body("Looking for something? Type it into Find, the way you would say it.", Night, 16f), 10)
            put(a.button("Got it", Night, true) { a.sheets.close() }, 20)
        }
    }
}
