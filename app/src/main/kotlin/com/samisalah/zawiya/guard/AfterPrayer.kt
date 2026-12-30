package com.samisalah.zawiya.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Following
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.AfterActivity
import com.samisalah.zawiya.ui.MainActivity

/**
 * Brings up the adhkar after a prayer. At home it comes the moment he says he prayed. At the masjid it comes a while after iqamah, as a silent
 * notification, and on the screen once he's using the phone. The lock passes through here, so anything that goes wrong is left out instead of stopping it.
 */
object AfterPrayer {
    private inline fun <T> quietly(f: () -> T?): T? = try { f() } catch (e: Exception) { null }
    private val p get() = App.prefs
    val on: Boolean get() = p.afterOn && p.adhkar != "none" && p.shows("after")

    private fun all(now: Long): List<Following.Due> {
        val recs = App.store.prayers(Engine.date(now).minusDays(1).toString()); val v = AtMasjid.visit
        return Engine.around(now).filter { it.adhan >= p.startedAt }.mapNotNull { s -> Following.due(s, recs[s.key], p.afterMin, v?.takeIf { it.key == s.key && it.came }?.since) }
    }

    /** What to ask about now, if he hasn't been asked. */
    fun due(now: Long = App.now()): Following.Due? = quietly { if (!on || !p.placed || Engine.resting) null else Following.now(now, all(now), maxOf(p.afterShown, p.afterRead)) }
    /** The same, until he has opened them, for a page that can wait. */
    fun waiting(now: Long = App.now()): Following.Due? = quietly { if (!on || !p.placed || Engine.resting) null else Following.now(now, all(now), p.afterRead) }

    fun times(now: Long): List<Long> = listOfNotNull(quietly { if (!on || !p.placed || Engine.resting) null else Following.next(now, all(now), p.afterRead)?.at })

    /** He opened them. Reading them early, right after the prayer, counts too. */
    fun read(now: Long = App.now()) {
        quietly { val soon = Following.next(now, all(now), p.afterRead)?.takeIf { it.masjid && it.at - p.afterMin * MIN <= now }; p.afterRead = maxOf(now, soon?.at ?: 0L) }
        clear(App.app)
    }
    /** He was asked, whatever he answered. */
    fun asked(now: Long = App.now()) { p.afterShown = now }

    /** With every beat, and right when he says he prayed. The lock service shows its own screen for a prayer at home, so the notification is only for when it's off. */
    fun run(c: Context, now: Long = App.now()) {
        quietly { due(now)?.let { d -> if ((d.masjid || !GuardService.running) && p.once("${d.slot.key} after")) tell(c, d) } }
    }

    /** The lock service asks here once nothing is closed. [app] is what's open, and [free] are the ones that open even in a lock: nothing covers a map or a Quran at the masjid. */
    fun show(c: Context, app: String, free: Set<String>, busy: Boolean, now: Long = App.now()): Boolean {
        if (busy || !on || Stand.active || Trial.on) return false
        val d = due(now) ?: return false
        if (d.masjid) {
            if (app == own(c)) { read(now); return false }
            if (app in free || AtMasjid.visit.let { it != null && it.key == d.slot.key && it.left != 0L }) return false
        }
        return quietly { c.startActivity(Intent(c, AfterActivity::class.java).putExtra("prayer", d.slot.prayer.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)); asked(now); true } ?: false
    }

    /** His own adhkar app, when he chose one. */
    fun own(c: Context): String? = if (p.adhkar == "own") Apps.mine(c, Apps.Tool.ADHKAR) else null
    /** Where they are: his own app, or the page in Zawiya for this prayer. */
    fun open(c: Context, prayer: String): Intent = (if (own(c) != null) Apps.intent(c, Apps.Tool.ADHKAR) else null)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ?: Intent(c, MainActivity::class.java).putExtra("tab", MainActivity.ZAWIYA).putExtra("room", "adhkar after $prayer").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun long(prayer: String) = prayer == Prayer.FAJR.id || prayer == Prayer.MAGHRIB.id

    // ---- the notification ----

    private const val AFTER = "after"
    const val ID = 65
    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)
    /** Never a sound, since people may still be praying next to him. One short buzz, unless the phone is quiet. */
    fun channel() = NotificationChannel(AFTER, t("Adhkar after prayer"), NotificationManager.IMPORTANCE_HIGH).apply { description = t("Never makes a sound"); setSound(null, null); enableVibration(true); vibrationPattern = longArrayOf(0, 90) }
    fun clear(c: Context) { nm(c).cancel(ID) }

    private fun tell(c: Context, d: Following.Due) = nm(c).notify(ID, Notification.Builder(c, AFTER).setSmallIcon(R.drawable.ic_note).setColor(0xFF1B2145.toInt()).setAutoCancel(true)
        .setContentTitle(t("Adhkar after {0}", d.slot.prayer.label)).setContentText(t(if (own(c) == null && long(d.slot.prayer.id)) "Longer than after the other prayers" else "About 5 minutes"))
        .setTimeoutAfter(d.until - d.at).setContentIntent(PendingIntent.getActivity(c, 650, open(c, d.slot.prayer.id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build())
}
