package com.samisalah.zawiya.guard

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.Adhans
import com.samisalah.zawiya.core.Entry
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Setup
import com.samisalah.zawiya.core.WuduPolicy
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.NextWidget

object Notes {
    private const val PRAYER = "prayer"
    private const val WUDU = "wudu"
    private const val BEFORE = "before"
    private const val REPORT = "report"
    private const val LOG = "log"
    const val ADHAN = "adhan"
    private const val DAY = "day"
    private const val ID_PRAYER = 1
    private const val ID_WUDU = 2
    private const val ID_REPORT = 3
    private const val ID_LOG = 4
    private const val ID_WIND = 5
    private const val ID_ADHAN = 6
    private const val ID_DAY = 7
    private const val ID_BEFORE = 8
    private const val ID_UPDATE = 9
    private const val ID_SETUP = 11
    private const val ID_IQAMAH = 30
    private const val UPDATE = "update"

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun channels(c: Context) = nm(c).createNotificationChannels(listOf(
        NotificationChannel(PRAYER, t("Prayer time"), NotificationManager.IMPORTANCE_HIGH),
        NotificationChannel(ADHAN, t("Adhan"), NotificationManager.IMPORTANCE_HIGH).apply { description = t("Pick any adhan on your phone as its sound") },
        NotificationChannel(DAY, t("Classes and work"), NotificationManager.IMPORTANCE_DEFAULT),
        NotificationChannel(BEFORE, t("Before prayer"), NotificationManager.IMPORTANCE_DEFAULT),
        NotificationChannel(WUDU, t("Wudu check"), NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) },
        NotificationChannel(REPORT, t("Day report"), NotificationManager.IMPORTANCE_DEFAULT),
        NotificationChannel(UPDATE, t("Updates"), NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) },
        NotificationChannel(LOG, t("Prayer log for Unload"), NotificationManager.IMPORTANCE_LOW),
    ) + Heart.channels() + MasjidNotes.channels() + AfterPrayer.channel())

    private fun open(c: Context, tab: String, room: String? = null): PendingIntent = PendingIntent.getActivity(
        c, (tab + room.orEmpty()).hashCode(), Intent(c, MainActivity::class.java).putExtra("tab", tab).putExtra("room", room).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun act(c: Context, what: String): PendingIntent = PendingIntent.getBroadcast(
        c, what.hashCode(), Intent(c, BeatReceiver::class.java).setAction(what),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun base(c: Context, ch: String) =
        Notification.Builder(c, ch).setSmallIcon(R.drawable.ic_note).setColor(0xFF1B2145.toInt()).setAutoCancel(true)

    fun prayer(c: Context, title: String, text: String) =
        nm(c).notify(ID_PRAYER, base(c, PRAYER).setContentTitle(t(title)).setContentText(t(text))
            .setCategory(Notification.CATEGORY_ALARM).setContentIntent(open(c, "today")).build())

    fun adhan(c: Context, title: String, text: String, ch: String = ADHAN) =
        nm(c).notify(ID_ADHAN, base(c, ch).setContentTitle(t(title)).setContentText(t(text)).setCategory(Notification.CATEGORY_ALARM).setTimeoutAfter(30 * MIN).setContentIntent(open(c, "today")).build())

    /** An iqamah that moved. [n] keeps two prayers from covering each other. */
    fun iqamah(c: Context, title: String, text: String, n: Int) { nm(c).notify(ID_IQAMAH + n, base(c, BEFORE).setContentTitle(t(title)).setContentText(t(text)).setStyle(Notification.BigTextStyle().bigText(t(text))).setContentIntent(open(c, "settings", "iqamah")).build()) }

    fun before(c: Context, title: String, text: String) =
        nm(c).notify(ID_BEFORE, base(c, BEFORE).setContentTitle(t(title)).setContentText(t(text)).setTimeoutAfter(30 * MIN).setContentIntent(open(c, "today")).build())

    /** [task] adds a button that starts it and closes the phone. */
    fun day(c: Context, title: String, text: String, task: String? = null) =
        nm(c).notify(ID_DAY, base(c, DAY).setContentTitle(t(title)).setContentText(t(text)).setTimeoutAfter(60 * MIN).setContentIntent(open(c, "today"))
            .apply { if (task != null) addAction(Notification.Action.Builder(null, t("Start, close the phone"), act(c, BeatReceiver.FOCUS + task)).build()) }.build())
    fun clearDay(c: Context) = nm(c).cancel(ID_DAY)

    /** Opens Updates, or [go] when Android needs him to confirm. */
    fun update(c: Context, title: String, text: String, go: Intent? = null) =
        nm(c).notify(ID_UPDATE, base(c, UPDATE).setContentTitle(t(title)).setContentText(t(text)).setContentIntent(PendingIntent.getActivity(c, 92,
            go ?: Intent(c, MainActivity::class.java).putExtra("tab", "apps").putExtra("room", "updates").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build())

    fun clearPrayer(c: Context) { nm(c).cancel(ID_PRAYER); Tell.clear(c) }

    fun wudu(c: Context, had: Boolean) =
        nm(c).notify(ID_WUDU, base(c, WUDU).setContentTitle(t(if (had) "Still have wudu?" else "Do you have wudu?"))
            .setContentIntent(open(c, "today")).setTimeoutAfter(55 * MIN)
            .addAction(Notification.Action.Builder(null, t("Yes"), act(c, BeatReceiver.WUDU_YES)).build())
            .addAction(Notification.Action.Builder(null, t("No"), act(c, BeatReceiver.WUDU_NO)).build()).build())

    fun clearWudu(c: Context) = nm(c).cancel(ID_WUDU)

    fun wind(c: Context, bed: String) =
        nm(c).notify(ID_WIND, base(c, REPORT).setContentTitle(t("The day is closing")).setContentText(t("Bed by {0} to be up for Fajr. Then nothing else today.", bed))
            .setContentIntent(open(c, "today")).build())

    fun report(c: Context) =
        nm(c).notify(ID_REPORT, base(c, REPORT).setContentTitle(t("Today’s report is ready"))
            .setContentText(t("Where the time went, and who you texted.")).setContentIntent(open(c, "phone")).build())

    /** Setup was left half way. Its channel is only made for someone it's sent to. */
    fun setup(c: Context) {
        nm(c).createNotificationChannel(NotificationChannel("setup", t("Finish setting up"), NotificationManager.IMPORTANCE_DEFAULT))
        nm(c).notify(ID_SETUP, base(c, "setup").setContentTitle(t("Finish setting up")).setContentText(t("Your phone won’t close yet.")).setContentIntent(open(c, "today")).build())
    }
    fun clearSetup(c: Context) = nm(c).cancel(ID_SETUP)

    /** Read by the app that already forwards notifications to email, which Unload checks. */
    fun forUnload(c: Context, line: String) =
        nm(c).notify(ID_LOG, base(c, LOG).setContentTitle(t("Zawiya prayer log")).setContentText(line).setTimeoutAfter(5 * MIN).build())
}

/** One alarm at a time: whatever is due next. */
object Beat {
    private const val REPORT_HOUR = 22
    /** An alarm is never set closer than this. */
    private const val SOON = 5_000L
    /** When the last one was set for, on the phone's own clock. */
    private var last = 0L

    @SuppressLint("ScheduleExactAlarm")
    fun schedule(c: Context) {
        Glances.soon()
        val now = App.now()
        val recs = App.store.prayers(Engine.date(now).minusDays(1).toString())
        val lead = App.prefs.lead
        val times = ArrayList<Long>()
        Engine.around(now).filter { recs[it.key]?.doneAt == null }.map { it.opensAt(lead) }.filter { it > now }.minOrNull()?.let(times::add)
        times += reportAt(now).let { if (it > now) it else it + 24 * 60 * MIN }
        // not during setup, when it isn't asked: a time that's due and never taken would ring over and over
        if (Levelled.wudu && !App.prefs.settingUp) times += wuduAt(now)
        unfinished()?.let { if (it > now) times += it }
        Engine.around(now).map { it.adhan }.filter { it > now }.minOrNull()?.let(times::add)
        if (App.prefs.before > 0) Engine.around(now).filter { it.prayer.id != "fajr" }.map { it.adhan - App.prefs.before * MIN }.filter { it > now }.minOrNull()?.let(times::add)
        Engine.dues(now).flatMap { listOf(it.leave, it.e) }.filter { it > now }.minOrNull()?.let(times::add)
        if (Levelled.nudges) nudge(now).map { it.s }.filter { it > now }.minOrNull()?.let(times::add)
        for (t in listOf(App.prefs.focusUntil, App.prefs.scrollUntil)) if (t > now) times += t
        Closing.next(now)?.let(times::add)
        Stand.ends?.let { if (it > now) times += it }
        times += windAt(now).let { if (it > now) it else it + 24 * 60 * MIN }
        times += Heart.times(now)
        times += AtMasjid.times(c, now)
        times += AfterPrayer.times(now)
        times += OtherMasjid.times(now)
        // a recording is deleted on the hour it turns a week old
        runCatching { Recitation.ends(now) }.getOrNull()?.let(times::add)
        // keeps the hidden apps right even if the lock service was switched off
        if (Owner.active(c)) times += now + 15 * MIN
        // network time and the phone's own clock can differ, and alarms use the phone's clock
        val skew = System.currentTimeMillis() - now
        val clock = System.currentTimeMillis(); val due = times.min() + skew; val floor = clock + SOON
        // one that's about to go off stays where it is, or being asked again and again would keep pushing it back and the adhan would never come
        val at = if (due > floor) due else if (last in clock + 1..floor) last else floor
        last = at
        val pi = PendingIntent.getBroadcast(c, 7, Intent(c, BeatReceiver::class.java).setAction(BeatReceiver.BEAT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        c.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    /** Leaving for a class or meeting, one with no place, and the start of planned work. */
    private fun nudge(now: Long): List<Entry> = try {
        Engine.planDay(Engine.currentDay(now), now).entries.filter { it.e > now && (it.place.isNotEmpty() && it.kind == Block.ROUTINE || it.kind == Block.EVENT && it.place.isEmpty() || it.kind == Block.TASK && it.task?.doing == false) }
    } catch (e: Exception) { emptyList() }

    private fun unfinished() = App.prefs.run { Setup.tellAt(settingUp, setupTold, setupAt) }

    private fun reportAt(now: Long) = Engine.date(now).atTime(REPORT_HOUR, 0).atZone(Engine.zone).toInstant().toEpochMilli()

    private fun windAt(now: Long) = Engine.shape(Engine.date(now)).bed - 30 * MIN

    private fun wuduAt(now: Long): Long {
        val fajr = Engine.around(now).filter { it.prayer.id == "fajr" }.map { it.adhan }.firstOrNull { it > now } ?: (now + 8 * 60 * MIN)
        val night = minOf(reportAt(fajr - 12 * 60 * MIN), fajr)
        return WuduPolicy.nextAsk(now, App.prefs.wuduEveryMin, App.prefs.wuduAt, night, fajr)
    }

    fun run(c: Context) {
        val now = App.now()
        Stand.tidy() // first, so a phone that was resting can hear the adhan
        val day = Engine.day(now)
        if (App.prefs.once("$day day")) House.sendDay(now)
        House.flush()

        val gate = Engine.gate(now)
        val s = when (gate) {
            is Gate.Ask -> gate.slot
            is Gate.GoToMasjid -> gate.slot
            is Gate.PrayHome -> gate.slot
            is Gate.PrayLate -> gate.slot
            is Gate.Open -> null
        }
        if (s != null && App.prefs.once("${s.key} ${gate.javaClass.simpleName}")) when (gate) {
            is Gate.Ask -> Notes.prayer(c, t("{0}: masjid or home?", s.label), if (now < s.adhan) t("Adhan is at {0}.", Engine.hm(s.adhan)) else t("Iqamah is at {0}.", Engine.hm(s.iqamahs.first())))
            is Gate.GoToMasjid -> Notes.prayer(c, "Head to the masjid", t("{0} iqamah is at {1}.", s.label, Engine.hm(gate.iqamah)))
            is Gate.PrayHome -> Notes.prayer(c, t("Time for {0}", s.label), Closing.untilThen())
            is Gate.PrayLate -> Notes.prayer(c, t("{0} is still waiting", s.label), "Its time has passed. Pray it now.")
            is Gate.Open -> Unit
        }
        Closing.beat(c, now); Calls.look(now)
        // until setup ends, only the adhan speaks up, and one word a day later that it isn't finished
        val up = App.prefs.settingUp
        unfinished()?.let { if (now >= it && c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) { App.prefs.setupTold = true; Notes.setup(c) } }
        val calls = App.prefs.placed && !Engine.resting
        // the reciter is quiet when a prayer comes in, so it never talks over the adhan
        if (calls && Engine.around(now).any { now >= it.adhan && now < it.adhan + 10 * MIN && App.prefs.once("${it.key} voice") }) Voice.stop()
        if (calls && App.prefs.adhanOn) Engine.around(now).firstOrNull { now >= it.adhan && now < it.adhan + 10 * MIN && App.prefs.once("${it.key} adhan") && Adhans.sounds(it, App.prefs.skipAdhan) }?.let {
            Notes.adhan(c, it.label, Calls.came(c, it, now, if (it.iqamahs.isEmpty()) "It’s time." else if (it.jumuah) t("Khutbah at {0}.", Engine.hm(it.iqamahs.first())) else t("Iqamah at {0}.", Engine.hm(it.iqamahs.first()))), if (App.prefs.fajrOwn && it.prayer.id == "fajr") MasjidNotes.FAJR else Notes.ADHAN)
        }
        AtMasjid.beat(c, now)
        OtherMasjid.beat(c, now)
        // Fajr is left out, since he may be asleep
        if (calls && !up && App.prefs.before > 0) Engine.around(now).firstOrNull { it.prayer.id != "fajr" && now >= it.adhan - App.prefs.before * MIN - MIN / 2 && now < it.adhan && App.store.prayers(it.date.toString())[it.key]?.doneAt == null }?.let {
            if (App.prefs.once("${it.key} before")) Notes.before(c, t("{0} is at {1}", it.label, Engine.hm(it.adhan)), if (Levelled.wudu && !App.prefs.wudu) "A good time to finish up and make wudu." else "A good time to finish up.")
        }
        if (Levelled.nudges && Engine.lock(now) == null) nudge(now).filter { now >= it.s - MIN && now < it.s + 5 * MIN }.forEach { e ->
            if (App.prefs.once("$day nudge ${e.kind} ${e.title}")) Notes.day(c, e.title, if (e.kind == Block.TASK) t("This is its time, {0} minutes.", (e.e - e.s) / MIN) else if (e.kind == Block.EVENT) t("Starts at {0}.", Engine.hm(e.s)) else t("So you’re there by {0}.", Engine.hm(e.e)), e.task?.id)
        }
        Calendars.refresh(); MasjidTimes.look(); MasjidTimes.tell(c)
        Updates.check(c); Updates.glance(c)
        // nothing about the recordings may ever stop the alarm from being set again
        runCatching { Recitation.beat() }.onFailure { android.util.Log.w("Zawiya", "recitation", it) }
        NextWidget.update(c)
        if (Levelled.wudu && !up && !Engine.resting && now >= wuduAt(now)) { App.prefs.wuduAt = now; Notes.wudu(c, App.prefs.wudu) }
        if (!up && App.prefs.shows("sleep") && now >= windAt(now) && now < windAt(now) + 60 * MIN && App.prefs.once("$day wind")) Notes.wind(c, Engine.hm(windAt(now) + 30 * MIN))
        if (!up && App.prefs.shows("report") && now >= reportAt(now) && App.prefs.once("$day report")) Notes.report(c)
        Heart.run(c, now)
        AfterPrayer.run(c, now)

        // If the lock service is off, feeds stay hidden until it's back on.
        if (Owner.active(c)) Owner.feeds(c, Engine.lock(now) != null || (App.prefs.strict && !GuardService.running))
        GuardService.poke()
        schedule(c)
    }
}

class BeatReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Closing.heard(c, i)) return
        i.action?.takeIf { it.startsWith(FOCUS) }?.let { a ->
            App.store.tasks().firstOrNull { it.id == a.removePrefix(FOCUS) }?.let { Engine.focus(it, it.title, it.estimate()) }
            Notes.clearDay(c); Beat.schedule(c); return
        }
        when (i.action) {
            WUDU_YES, WUDU_NO -> {
                App.prefs.wudu = i.action == WUDU_YES
                App.prefs.wuduAt = App.now()
                Notes.clearWudu(c)
                GuardService.poke()
                Beat.schedule(c)
            }
            UPDATE -> Updates.answer(c, i)
            Intent.ACTION_MY_PACKAGE_REPLACED -> { Updates.done(c); Beat.run(c) }
            else -> Beat.run(c)
        }
    }

    companion object {
        const val FOCUS = "com.samisalah.zawiya.FOCUS "
        const val UPDATE = "com.samisalah.zawiya.UPDATE"
        const val BEAT = "com.samisalah.zawiya.BEAT"
        const val WUDU_YES = "com.samisalah.zawiya.WUDU_YES"
        const val WUDU_NO = "com.samisalah.zawiya.WUDU_NO"
    }
}
