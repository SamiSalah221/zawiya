package com.samisalah.zawiya.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.Dhikr
import com.samisalah.zawiya.core.Dua
import com.samisalah.zawiya.core.Duas
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Kept
import com.samisalah.zawiya.core.Khutbah
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Moments
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Span
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.MainActivity

/**
 * The dua list, what stayed with him from the khutbah, and dhikr through the day: what's due now, and their quiet notifications.
 * The adhan, the lock and the closed phone's screen all pass through here, so anything that goes wrong in it is left out instead of stopping them.
 */
object Heart {
    private inline fun <T> quietly(f: () -> T?): T? = try { f() } catch (e: Exception) { null }

    // ---- the dua list ----

    /** Between the adhan and the iqamah, when there's anyone to make dua for. Null any other time. */
    fun between(now: Long = App.now()): Span? = quietly {
        val all = App.prefs.duas
        if (all.isEmpty() || !App.prefs.placed) null else Duas.now(Engine.around(now), now)?.takeIf { Duas.on(all, Engine.date(now)).isNotEmpty() }
    }

    /** Changes when a few names should come up or go away, so the closed phone's screen knows to draw again. */
    fun key(): String = between()?.let { " dua ${it.s}" } ?: ""

    /** The few who come up in this stretch. Remembers that they did. */
    fun up(x: Span, now: Long = App.now()): List<Dua> = quietly {
        val all = App.prefs.duas; val these = Duas.turn(all, Engine.date(now), x.s, now); val next = Duas.merge(all, these)
        if (next != all) App.prefs.duas = next
        these
    } ?: emptyList()

    /** Marks someone as said for now. A second tap takes it back. */
    fun said(id: String, x: Span, now: Long = App.now()) { App.prefs.duas = App.prefs.duas.map { if (it.id != id) it else it.copy(said = if (it.said >= x.s) 0 else now) } }

    // ---- what stayed from the khutbah ----

    fun asks(now: Long = App.now()): Boolean = quietly {
        val d = Engine.currentDay(now)
        Levelled.khutbah && Khutbah.friday(d) == d && Engine.slots(d)[1].let { Khutbah.asks(d, now, it, App.store.prayers(d.toString())[it.key], App.prefs.khutbahs, App.prefs.khutbahSkip) }
    } ?: false

    fun back(now: Long = App.now()): Kept? = quietly { val all = App.prefs.khutbahs; if (!Levelled.khutbah || all.isEmpty()) null else Engine.currentDay(now).let { Khutbah.back(it, now, Engine.slots(it), all) } }

    /** When the reminder is due, for whoever turned it on. Null once it was sent, or when Friday's line was already answered. */
    private fun tell(now: Long): Span? {
        val p = App.prefs; if (!p.khutbahTell || !Levelled.khutbah) return null
        val d = Engine.currentDay(now); val f = Khutbah.friday(d)
        if (p.khutbahTold == f.toString() || p.khutbahs.none { it.friday == f && it.back.isEmpty() }) return null
        return Khutbah.tells(d, Engine.slots(d), Moments.day(Engine.shape(d)).e)?.takeIf { now < it.e }
    }

    // ---- dhikr through the day ----

    /** The next time one may come today. Now or before means it's due. */
    fun moment(now: Long = App.now()): Long? {
        val p = App.prefs; if (!p.momentsOn || !p.placed) return null
        val d = Engine.currentDay(now); val s = Engine.shape(d); val day = Moments.day(s); if (now >= day.e) return null
        val recs = App.store.prayers(d.toString())
        val busy = s.slots.map { Moments.quiet(it, recs[it.key]?.iqamah) } + Engine.planDay(d, now).entries.filter { it.kind == Block.EVENT }.map { Span(it.s, it.e) }
        return Moments.next(now, p.momentAt, p.momentsEvery, day, busy)
    }

    /** Turning it on starts the count from now, so nothing comes the same minute. */
    fun moments(on: Boolean, c: Context) { App.prefs.momentsOn = on; if (on) App.prefs.momentAt = App.now() else nm(c).cancel(ID_MOMENT); Beat.schedule(c) }

    // ---- with every beat ----

    /** When these next need to be looked at. One that's due while the phone is closed waits, and is looked at again a little later. */
    fun times(now: Long): List<Long> = listOfNotNull(quietly { moment(now) }, quietly { tell(now)?.s }).map { if (it > now) it else now + 15 * MIN }

    fun run(c: Context, now: Long) {
        quietly { if ((moment(now) ?: Long.MAX_VALUE) <= now && Engine.lock(now) == null) { val y = Moments.pick(App.prefs.momentLast); App.prefs.momentLast = y.id; App.prefs.momentAt = now; show(c, y) } }
        quietly { if ((tell(now)?.s ?: Long.MAX_VALUE) <= now && Engine.lock(now) == null) { App.prefs.khutbahTold = Khutbah.friday(Engine.currentDay(now)).toString(); remind(c) } }
    }

    private const val MOMENT = "moment"
    private const val KHUTBAH = "khutbah"
    const val ID_MOMENT = 60
    const val ID_KHUTBAH = 61

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)
    /** Both are silent. They wait in the list until he looks. */
    fun channels() = listOf(
        NotificationChannel(MOMENT, t("Dhikr through the day"), NotificationManager.IMPORTANCE_LOW),
        NotificationChannel(KHUTBAH, t("From Friday’s khutbah"), NotificationManager.IMPORTANCE_LOW))

    private fun open(c: Context, q: Int, tab: String, room: String?): PendingIntent = PendingIntent.getActivity(c, q,
        Intent(c, MainActivity::class.java).putExtra("tab", tab).putExtra("room", room).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun base(c: Context, ch: String) = Notification.Builder(c, ch).setSmallIcon(R.drawable.ic_note).setColor(0xFF1B2145.toInt()).setAutoCancel(true)

    private fun show(c: Context, y: Dhikr) {
        val means = if (Say.meaning(y.en)) t(y.en) else Say.cite(y.cite)
        nm(c).notify(ID_MOMENT, base(c, MOMENT).setContentTitle(y.ar).setContentText(means).setStyle(Notification.BigTextStyle().setBigContentTitle(t(y.name)).bigText("${y.ar}\n$means"))
            .setTimeoutAfter(2 * HOUR).setContentIntent(open(c, 600, MainActivity.ZAWIYA, "dhikr ${y.id}")).build())
    }

    /** His own words stay out of it, since anyone could be looking at the phone. */
    private fun remind(c: Context) = nm(c).notify(ID_KHUTBAH, base(c, KHUTBAH).setContentTitle(t("From Friday’s khutbah")).setContentText(t("What stayed with you is on your day.")).setTimeoutAfter(4 * HOUR).setContentIntent(open(c, 601, MainActivity.DAY, null)).build())
}
