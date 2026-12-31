package com.samisalah.zawiya.ui

import android.app.AlarmManager
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Trying
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Calls
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Notes

/** Hearing the adhan and seeing the phone close before they're needed, what both depend on, and how the last adhans went. */
internal class TryPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private fun box(f: LinearLayout.() -> Unit) = page.put(a.card(ink) { pad(a.dp(18), a.dp(4), a.dp(14), a.dp(4)); f() }, 12)

    fun draw(): Unit = with(a) {
        head("Test the adhan and the lock", "So you know they work before you need them.")
        page.put(picRow(Pic.TONE, "Play the adhan now", "A real notification, marked as a test", gold = true) { play() }, 22)
        page.put(picRow(picFor("closed"), t("Close the phone for {0} seconds", Trying.SECS), "The real closed screen. It opens by itself") { close() }, 12)

        val all = needs(); section("What they need", if (all.all { it.ok }) "Everything is in place." else "Fix what’s marked, and they’ll come on time.")
        box { all.forEachIndexed { i, n -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(row(n)) } }

        section("When the adhan really came"); val log = Calls.log().takeLast(6).reversed()
        if (log.isEmpty()) page.put(small("Nothing yet. From the next one on, this shows whether it came on time.", ink), 6)
        else box { log.forEachIndexed { i, c ->
            if (i > 0) put(rule(ink), 0, FILL, dp(1))
            val how = if (c.sent == null) t("Didn’t come") else if (c.late == 0) t("On time") else t("{0} late", Reports.plural(c.late, "minute"))
            put(item(c.label, t("{0}, {1}", Say.short(Engine.date(c.at)), Engine.hm(c.at)), ink, rowTile(Pic.ADHAN), label(how, 15f, if (c.wrong) ink.warn else ink.gold, MEDIUM)).apply { contentDescription = t("{0}, {1}. {2}", c.label, Engine.hm(c.at), how) })
        } }
        page.put(small("When the phone is off or fast asleep, an adhan can come late or not at all. Leaving Zawiya out of battery saving helps the most.", ink), 10)
    }

    // ---- the two tests ----

    private fun play() {
        val no = needs().firstOrNull { it.id == "notes" && !it.ok }
        if (no != null) { s.ask("Notifications are off", "The adhan comes as a notification, so nothing can sound yet.", "Allow notifications", "Not now") { no.fix() }; return }
        Notes.adhan(a, "This is a test", "Zawiya sounds like this when a prayer comes in.")
        s.say(if (Calls.silent(a) != null) "Sent, but its sound is off. Look at the list below." else if (a.getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL) "Sent. Your phone is on silent, so it made no sound." else "Sent. If you didn’t hear it, look at the list below.")
    }

    private fun close() {
        if (GuardService.trial()) return
        val stopped = Closing.enabled(a)
        s.ask(if (stopped) "The prayer lock has stopped" else "The prayer lock is off", if (stopped) STOPPED else "It has to be on before it can close the phone, even for a test.", if (stopped) "Open the settings" else "Turn it on", "Not now") { access() }
    }

    private fun access() = a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    // ---- what they need ----

    private class Need(val id: String, val pic: Pic, val title: String, val sub: String, val ok: Boolean, val fix: () -> Unit)

    /** The same checks as in setting up, and a few that only matter here. */
    private fun needs(): List<Need> {
        val pics = mapOf("lock" to Pic.LOCK, "notes" to Pic.BELL, "battery" to Pic.BATTERY, "location" to Pic.PIN)
        val left = a.todo().filter { it.id.isNotEmpty() }.asReversed().associateBy { it.id }
        fun same(id: String, title: String, good: String) = left[id].let { Need(id, pics.getValue(id), title, it?.sub ?: good, it == null) { it?.tap?.invoke() } }
        val lock = same("lock", "The prayer lock", "On"); val notes = same("notes", "Notifications", "Allowed")
        val quiet = Calls.silent(a)
        return listOf(
            if (Closing.reminds && !lock.ok) Need("lock", Pic.LOCK, lock.title, "Off, and you chose only a reminder", true) { } else if (lock.ok && !GuardService.running) Need("lock", Pic.LOCK, lock.title, STOPPED, false) { access() } else lock,
            // the settings page, since Android only asks twice
            if (notes.ok) notes else Need("notes", Pic.BELL, notes.title, notes.sub, false) { a.leave(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.packageName)) },
            Need("sound", Pic.LOUD, "The adhan’s sound", if (!App.prefs.adhanOn) "The adhan is turned off, under Adhan and reminders" else quiet ?: "On", App.prefs.adhanOn && quiet == null) {
                if (!App.prefs.adhanOn) a.open("day") else a.leave(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, Notes.ADHAN)) },
            a.getSystemService(AlarmManager::class.java).canScheduleExactAlarms().let { ok -> Need("alarms", Pic.CLOCK, "Alarms on the minute", if (ok) "Allowed" else "Your phone may hold the adhan back for a while", ok) { a.leave(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.packageName}"))) } },
            same("battery", "Battery saving", "Zawiya is left alone"),
            same("location", "Location", "Allowed all the time"))
    }

    private fun row(n: Need): View = if (n.ok) a.item(n.title, n.sub, ink, a.rowTile(n.pic), a.icon(R.drawable.ic_check, ink.gold, 24)).apply { contentDescription = t("{0}. {1}", n.title, n.sub) }
    else a.item(n.title, n.sub, ink, a.rowTile(n.pic), a.label("Fix", 15f, ink.onAccent, MEDIUM) {
        gravity = Gravity.CENTER; minHeight = a.dp(48); background = a.box(ink.accent, 0, 24); pad(a.dp(20), 0, a.dp(20), 0); isClickable = true; isFocusable = true
        contentDescription = t("{0}: {1}", "Fix", n.title); setOnClickListener { n.fix() }
    })

    private companion object { const val STOPPED = "It’s on in your phone’s settings but isn’t running. Switch it off there, then on again" }
}
