package com.samisalah.zawiya.guard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Setup
import com.samisalah.zawiya.core.Step
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.MainActivity

/** The parts of the first time setup that live outside its screens. The order of the steps is in core/Setup.kt. */
object SetupGate {
    private val p get() = App.prefs
    /** How long after being sent to the switch that turning it on still brings Zawiya back. */
    const val WAIT = 10 * 60_000L

    /**
     * Decides once whether this phone gets the setup. It runs before the first screen is drawn and before the lock notes that it
     * started, so someone new isn't taken for someone who was already here.
     */
    fun decide() {
        if (p.setup.isNotEmpty()) return
        p.setup = Setup.who("", p.level, p.placed, p.lockWas != null, App.store.prayers("0000").isNotEmpty())
        // written only for someone new. It is safe wherever they stop, and the getter still answers yes for everyone else
        if (p.setup == Step.HELLO.id) p.askOn = false
    }

    /** Prayers are counted from here, so one that came while they were setting up doesn't close the phone. */
    fun ended() {
        p.startedAt = App.now(); p.setupEnded = true
        Beat.schedule(App.app); GuardService.poke()
    }

    /**
     * The switch was turned on while setup was waiting for it, so Zawiya comes back to the front. A running accessibility service may
     * start a screen from the background. If a phone refuses, Android says nothing, so a short message says how to get back.
     */
    fun switchedOn(s: AccessibilityService) {
        val until = p.setupWait
        p.setupWait = 0L
        if (!p.settingUp || App.now() >= until) return
        runCatching { s.startActivity(Intent(s, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        Handler(Looper.getMainLooper()).postDelayed({ if (!Updates.looking) Toast.makeText(s, t("It’s on. Press back until you see Zawiya."), Toast.LENGTH_LONG).show() }, 2500)
    }
}
