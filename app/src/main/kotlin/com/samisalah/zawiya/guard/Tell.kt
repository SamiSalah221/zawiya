package com.samisalah.zawiya.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.LockOff
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.MainActivity

/** The lock's own notifications. The adhan and the ones at prayer time are in Notes. */
object Tell {
    const val WAITING = 41
    const val QUESTION = 42
    const val LOCK_OFF = 43
    private const val QUIET = "waiting"
    private const val LOCK = "lock"

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)

    private fun base(c: Context, ch: String) = Notification.Builder(c, ch).setSmallIcon(R.drawable.ic_note).setColor(0xFF1B2145.toInt()).setAutoCancel(true)

    private fun open(c: Context, code: Int, tab: String, room: String? = null): PendingIntent = PendingIntent.getActivity(c, code,
        Intent(c, MainActivity::class.java).putExtra("tab", tab).apply { if (room != null) putExtra("room", room) }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** The phone opened by itself and the prayer isn't logged. No sound, and nothing pops up. */
    fun waiting(c: Context, s: Slot, now: Long) {
        nm(c).createNotificationChannel(NotificationChannel(QUIET, t("Still waiting"), NotificationManager.IMPORTANCE_LOW))
        val next = s.iqamahs.firstOrNull { it > now }
        nm(c).notify(WAITING, base(c, QUIET).setContentTitle(t("{0} is still waiting", s.label))
            .setContentText(if (now >= s.ends) t("Its time has passed. Pray it when you can.") else if (next == null) t("Once you’ve prayed, tap it on your day.") else if (s.jumuah) t("Khutbah at {0}.", Engine.hm(next)) else t("Iqamah at {0}.", Engine.hm(next)))
            .setTimeoutAfter((s.ends - now).coerceAtLeast(60 * MIN)).setContentIntent(open(c, 400, "today")).build())
    }

    /** Before the adhan, in the gentle way: the same question the closed screen asks in the full one. */
    fun question(c: Context, s: Slot) {
        val (masjid, home) = Closing.intents(c, s).mapIndexed { i, x -> PendingIntent.getBroadcast(c, 401 + i, x, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
        nm(c).notify(QUESTION, base(c, "prayer").setContentTitle(t("{0}: masjid or home?", s.label)).setContentText(t("Adhan is at {0}.", Engine.hm(s.adhan)))
            .setTimeoutAfter((s.adhan - App.now()).coerceAtLeast(MIN)).setContentIntent(open(c, 400, "today"))
            .addAction(Notification.Action.Builder(null, t("Going to the masjid"), masjid).build()).addAction(Notification.Action.Builder(null, t("Praying at home"), home).build())
            .addAction(Notification.Action.Builder(null, t("I’m already at a masjid"), OtherMasjid.screen(c, s)).build()).build())
    }

    fun lockOff(c: Context, why: LockOff.Why) {
        // it comes with the adhan, so it doesn't make a sound over it
        nm(c).createNotificationChannel(NotificationChannel(LOCK, t("When the prayer lock goes off"), NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) })
        val off = why == LockOff.Why.OFF
        nm(c).notify(LOCK_OFF, base(c, LOCK).setContentTitle(if (off) t("The prayer lock is off") else t("The prayer lock has stopped"))
            .setContentText(if (off) t("Nothing closes at prayer time until it’s back on. Tap to fix it.") else t("It’s on in your phone’s settings but isn’t running. Tap to see what helps."))
            .setContentIntent(open(c, 403, "apps", if (off) "setup" else "try")).build())
    }

    /** The prayer was logged, or he answered. */
    fun clear(c: Context) { nm(c).cancel(WAITING); nm(c).cancel(QUESTION) }
    fun clearOff(c: Context) = nm(c).cancel(LOCK_OFF)
}
