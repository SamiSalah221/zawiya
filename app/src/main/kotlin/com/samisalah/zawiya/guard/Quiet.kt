package com.samisalah.zawiya.guard

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.service.notification.Condition
import android.service.notification.ZenPolicy
import android.util.Log
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.MainActivity

/**
 * Silence, for as long as someone has a reason for it. Calls and alarms still ring.
 * It's a mode of its own in Do Not Disturb, so the phone's own settings are never changed and there's nothing of the person's to put back.
 */
object Quiet {
    private val nm get() = App.app.getSystemService(NotificationManager::class.java)
    private val state get() = Condition.newId(App.app).appendPath("quiet").build()

    /** Android asks the person to allow this once, on its own page. */
    fun allowed(): Boolean = nm.isNotificationPolicyAccessGranted
    val on: Boolean get() = App.prefs.quietFor.isNotEmpty()

    fun on(reason: String) { App.prefs.quietFor = App.prefs.quietFor + reason; turn() }
    fun off(reason: String) { if (reason in App.prefs.quietFor) { App.prefs.quietFor = App.prefs.quietFor - reason; turn() } }

    /** Takes the mode out of the phone's settings, once nothing uses it. */
    fun drop() { if (!on && App.prefs.quietRule.isNotEmpty()) { runCatching { nm.removeAutomaticZenRule(App.prefs.quietRule) }; App.prefs.quietRule = "" } }

    private fun turn() {
        if (!allowed()) return
        val want = on
        try { nm.setAutomaticZenRuleState(rule(want) ?: return, Condition(state, t("Quiet from Zawiya"), if (want) Condition.STATE_TRUE else Condition.STATE_FALSE)) }
        catch (e: Exception) {
            Log.w("Zawiya", "quiet", e)
            // never leave a phone silent: without the rule there's no silence
            if (!want) runCatching { nm.removeAutomaticZenRule(App.prefs.quietRule) }
        }
    }

    private fun rule(make: Boolean): String? {
        val had = App.prefs.quietRule
        if (had.isNotEmpty() && nm.getAutomaticZenRule(had) != null) return had
        if (!make) return null
        val policy = ZenPolicy.Builder().disallowAllSounds().allowAlarms(true).allowMedia(true).allowCalls(ZenPolicy.PEOPLE_TYPE_ANYONE).allowRepeatCallers(true)
            .showPeeking(false).showInAmbientDisplay(false).showLights(false).build()
        return nm.addAutomaticZenRule(AutomaticZenRule(t("Quiet from Zawiya"), null, ComponentName(App.app, MainActivity::class.java), state, policy, NotificationManager.INTERRUPTION_FILTER_PRIORITY, true))?.also { App.prefs.quietRule = it }
    }
}
