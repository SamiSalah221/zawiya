package com.samisalah.zawiya.guard

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Arrive
import com.samisalah.zawiya.core.Adhans
import com.samisalah.zawiya.core.Dhikr
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Hijri
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Hush
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.MainActivity

/**
 * Being at a masjid around a prayer: the phone goes quiet, the dua comes up, and it counts down to iqamah. GuardService hands it every look at where he is, and
 * asks it how soon to look again. The rules are in core/Arrive.kt. Everything here is on the main thread.
 *
 * It never marks a prayer for someone who didn't say he was going. A neighbor of the masjid would have prayers logged that he never prayed.
 */
object AtMasjid {
    private val p get() = App.prefs
    /** From Android 15 an app turns its own Do Not Disturb on and off, and the person’s own is out of its reach. Only tests change this. */
    internal var own = Build.VERSION.SDK_INT >= 35
    /** Metres to the nearest masjid at the last look. */
    private var metres: Float? = null

    val visit: Arrive.Visit? get() = Arrive.Visit.of(p.visit)
    /** The visit going on right now, or null. */
    fun here(now: Long = App.now()): Arrive.Visit? = visit?.takeIf { it.on(now) }
    /** Tells one state of the closed phone's screen from another. */
    fun mark(now: Long = App.now()): String = here(now)?.let { " at ${it.key} ${now < it.at}" } ?: ""

    /** Whether there's anything to notice for. With all three switched off, it looks no more than it did before. */
    private val on get() = p.masajid.isNotEmpty() && (p.quietOn || Levelled.duas || Levelled.count)
    private fun recs(now: Long) = App.store.prayers(Engine.date(now).minusDays(1).toString())
    private fun near(now: Long): Arrive.Near? = if (on) Arrive.near(now, Engine.around(now), recs(now)) else null

    // ---- how often it looks ----

    /** How long GuardService waits between two looks. */
    fun pace(now: Long): Long = Arrive.pace(near(now) != null, here(now), metres) * MIN - 20_000

    private fun mayLook(c: Context) = GuardService.running && c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Every time Beat should wake up for this. */
    fun times(c: Context, now: Long): List<Long> {
        val out = ArrayList<Long>(); val v = here(now)
        v?.let { out += it.until }; Hush.of(p.quiet)?.let { out += maxOf(it.until, now + MIN) }
        remind(now).map { it.second }.filter { it > now }.minOrNull()?.let(out::add)
        if (mayLook(c)) {
            if (v != null || near(now) != null) { val due = GuardService.looked + pace(now) + 20_000; out += if (due > now + 15_000) due else now + pace(now) + 20_000 }
            else if (on) Arrive.next(now, Engine.around(now), recs(now))?.let(out::add)
        }
        return out.filter { it > now }
    }

    // ---- each look ----

    /** [mark] is for a look in the background, when he said he's going and the phone would otherwise wait for him to open it. */
    fun seen(c: Context, l: Location, mark: Boolean) {
        if (l.accuracy > 200f) return
        val o = FloatArray(1)
        val (m, d) = p.masajid.map { m -> Location.distanceBetween(l.latitude, l.longitude, m.lat, m.lng, o); m to o[0] }.minByOrNull { it.second } ?: return
        seen(c, Arrive.Fix(m.name, d, m.radiusM, l.accuracy), mark)
    }

    internal fun seen(c: Context, f: Arrive.Fix, mark: Boolean) {
        val now = App.now(); val n = near(now); val wasIn = p.atIn; val before = p.visit; metres = f.metres
        if (f.inside) p.atIn = true else if (f.outside) p.atIn = false
        if (on || visit?.on(now) == true) when (val s = Arrive.step(now, f, visit, wasIn, n, n != null && n.slot.prayer == Prayer.ISHA && Hijri.of(n.slot.date, p.hijriShift).ramadan)) {
            is Arrive.Step.Came -> { save(s.v); if (s.v.came) MasjidNotes.here(c, s.v, name(s.v), true) }
            is Arrive.Step.Stayed -> { save(s.v); if (s.v.came) MasjidNotes.here(c, s.v, name(s.v), false) }
            is Arrive.Step.Still -> save(s.v)
            is Arrive.Step.Left -> { save(s.v); loud(c); MasjidNotes.gone(c, s.v) }
            Arrive.Step.None -> Unit
        }
        hush(c, now)
        if (mark && f.inside) ((Engine.lock(now) as? Lock.Prayer)?.gate as? Gate.GoToMasjid)?.let { Engine.arrived(it.slot) }
        if (mark || p.visit != before) Beat.schedule(c)
    }

    private fun save(v: Arrive.Visit) { p.visit = v.pack() }
    private fun name(v: Arrive.Visit): String = slot(v)?.label ?: ""
    fun slot(v: Arrive.Visit): Slot? = Engine.around(v.since).firstOrNull { it.key == v.key }

    // ---- quiet, and the sound back ----

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)
    fun allowed(c: Context): Boolean = nm(c).isNotificationPolicyAccessGranted
    val quiet: Boolean get() = p.quiet.isNotEmpty()

    /** Once for each visit. What the phone was like is written down before anything changes, and the way back is set at the same time. */
    private fun hush(c: Context, now: Long) {
        val v = here(now) ?: return
        if (!p.quietOn || v.hushed || v.out != 0L || quiet || !allowed(c)) return
        save(v.copy(hushed = true)); val was = nm(c).currentInterruptionFilter
        if (!Hush.may(was, own)) return
        val up = SystemClock.elapsedRealtime()
        p.quiet = Hush(was, Hush.PRIORITY, now, v.until, up).pack()
        // no alarm, no quiet
        val ok = safe { c.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, up + (v.until - now), end(c)); nm(c).setInterruptionFilter(Hush.PRIORITY) }
        if (!ok) loud(c)
    }

    private fun end(c: Context) = PendingIntent.getBroadcast(c, 500, Intent(c, HushReceiver::class.java).setAction(HushReceiver.END), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Puts the sound back to what it was, if it's still the way Zawiya left it. */
    fun loud(c: Context) {
        val q = Hush.of(p.quiet) ?: run { if (quiet) p.quiet = ""; return }
        // without the permission there's nothing Zawiya can change, and Android has already ended what Zawiya started
        val done = !allowed(c) || safe { q.back(nm(c).currentInterruptionFilter, own)?.let(nm(c)::setInterruptionFilter) }
        if (done) { p.quiet = ""; c.getSystemService(AlarmManager::class.java).cancel(end(c)) }
    }

    /** Every time Beat runs: the sound comes back when its time is up, whatever else happened. */
    fun beat(c: Context, now: Long) {
        Hush.of(p.quiet)?.let { if (it.over(now, SystemClock.elapsedRealtime()) || !p.quietOn) loud(c) }
        if (quiet && here(now) == null) loud(c)
        for ((s, at) in remind(now)) if (now >= at - 20_000 && now < (rec(s)?.iqamah ?: s.iqamahs.first()) && p.once("${s.key} iqamah")) MasjidNotes.soon(c, s, rec(s)?.iqamah ?: s.iqamahs.first())
    }

    /**
     * When Zawiya starts, after an update, a restart of the phone, or Android closing it. The sound comes back first. If he's still at the masjid, the next look
     * makes it quiet again, unless he had changed it himself.
     */
    fun wake(c: Context) {
        val q = Hush.of(p.quiet) ?: return
        val mine = try { nm(c).currentInterruptionFilter == q.set } catch (e: Exception) { false }
        loud(c)
        if (mine) visit?.let { save(it.copy(hushed = false)) }
    }

    /** Someone turned Do Not Disturb on or off. If it wasn't Zawiya, it's theirs from here on. */
    fun changed(c: Context) {
        val q = Hush.of(p.quiet) ?: return
        if (q.theirs(nm(c).currentInterruptionFilter, App.now())) loud(c)
    }

    /** The switch in "At the masjid". */
    fun quietly(c: Context, yes: Boolean) { p.quietOn = yes; if (!yes) return loud(c); here()?.let { save(it.copy(hushed = false)) }; again(c) }
    /** For when it was only just allowed, while he's already there. */
    fun again(c: Context) = hush(c, App.now())

    private inline fun safe(f: () -> Unit): Boolean = try { f(); true } catch (e: Exception) { Log.e("Zawiya", "quiet", e); false }

    // ---- before iqamah ----

    private fun rec(s: Slot): Rec? = App.store.prayers(s.date.toString())[s.key]

    /** The prayers there's a word to say about before iqamah, and when. */
    private fun remind(now: Long): List<Pair<Slot, Long>> {
        if (p.iqamahMin == 0 || p.masajid.isEmpty() || Engine.resting) return emptyList()
        val all = recs(now); val v = here(now)
        return Engine.around(now).filter { it.iqamahs.isNotEmpty() && it.iqamahs.last() > now && it.key != v?.key }.mapNotNull { s -> Adhans.iqamah(s, all[s.key], p.iqamahMin, p.adhanOn && Adhans.sounds(s, p.skipAdhan))?.let { s to it } }
    }

    // ---- what's said ----

    private fun dua(id: String): Dhikr = Adhkar.sets.first { it.id == "masjid" }.all.first { it.id == id }
    val goingIn: Dhikr get() = dua("doors")
    val goingOut: Dhikr get() = dua("leaving")

    /** He's here and says so with one tap, for a phone that's still asking. */
    fun praying(v: Arrive.Visit) { slot(v)?.let { Engine.plan(it, Plan.MASJID, v.at); Engine.arrived(it) } }
}

/** This part's notifications: ids in the 50s, request codes in the 500s. Fajr's own adhan and the word before iqamah have sound. The ones at the masjid never do. */
object MasjidNotes {
    private const val MASJID = "masjid"; private const val IQAMAH = "iqamah"
    const val FAJR = "adhan-fajr"
    private const val ID_HERE = 50; private const val ID_GONE = 51; private const val ID_IQAMAH = 52

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun channels(): List<NotificationChannel> = listOf(
        NotificationChannel(IQAMAH, t("Before iqamah"), NotificationManager.IMPORTANCE_DEFAULT),
        NotificationChannel(MASJID, t("At the masjid"), NotificationManager.IMPORTANCE_DEFAULT).apply { description = t("The dua and the countdown. Never makes a sound"); setSound(null, null); enableVibration(false); lockscreenVisibility = Notification.VISIBILITY_PUBLIC }) + if (App.prefs.fajrOwn) listOf(fajr()) else emptyList()

    /** Only made once someone wants it, so it isn't one more line in the phone's settings for everyone else. */
    fun fajr() = NotificationChannel(FAJR, t("Adhan for Fajr"), NotificationManager.IMPORTANCE_HIGH).apply { description = t("Pick any adhan on your phone as its sound") }
    fun fajr(c: Context) = nm(c).createNotificationChannel(fajr())

    private fun open(c: Context) = PendingIntent.getActivity(c, 501, Intent(c, MainActivity::class.java).putExtra("tab", MainActivity.DAY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun base(c: Context, ch: String) = Notification.Builder(c, ch).setSmallIcon(R.drawable.ic_note).setColor(0xFF1B2145.toInt()).setAutoCancel(true).setContentIntent(open(c)).setVisibility(Notification.VISIBILITY_PUBLIC)

    private fun words(d: Dhikr) = d.ar + if (Say.meaning(d.en)) "\n" + t(d.en) else ""

    /** [came] is for walking in. Someone who stayed on from the prayer before only gets the countdown. */
    @SuppressLint("NotificationPermission")
    fun here(c: Context, v: Arrive.Visit, prayer: String, came: Boolean) {
        val now = App.now(); val soon = Levelled.count && v.at > now; val dua = Levelled.duas && came
        nm(c).cancel(ID_IQAMAH); if (!soon && !dua) return
        val d = AtMasjid.goingIn
        val title = if (soon) (if (v.jumuah) t("Khutbah at {0}", Engine.hm(v.at)) else t("{0} iqamah at {1}", prayer, Engine.hm(v.at))) else t("You’re at {0}", v.masjid)
        val b = base(c, MASJID).setContentTitle(title).setContentText(if (dua) d.ar else t("You’re at {0}", v.masjid)).setTimeoutAfter(if (soon) v.at - now else 15 * MIN)
        if (dua) b.setStyle(Notification.BigTextStyle().bigText(words(d) + if (v.at - now > 3 * MIN) "\n" + t("Two rakat before you sit.") else ""))
        // the notification's clock is the phone's own, which can differ from the network's
        if (soon) b.setWhen(v.at + (System.currentTimeMillis() - now)).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        nm(c).notify(ID_HERE, b.build())
    }

    @SuppressLint("NotificationPermission")
    fun gone(c: Context, v: Arrive.Visit) {
        nm(c).cancel(ID_HERE); if (!Levelled.duas || !v.came) return
        val d = AtMasjid.goingOut
        nm(c).notify(ID_GONE, base(c, MASJID).setContentTitle(t("On your way out")).setContentText(d.ar).setStyle(Notification.BigTextStyle().bigText(words(d))).setTimeoutAfter(15 * MIN).build())
    }

    @SuppressLint("NotificationPermission")
    fun soon(c: Context, s: Slot, at: Long) = nm(c).notify(ID_IQAMAH, base(c, IQAMAH).setContentTitle(if (s.jumuah) t("Khutbah is at {0}", Engine.hm(at)) else if (s.estimated) t("{0} iqamah is about {1}", s.label, Engine.hm(at)) else t("{0} iqamah is at {1}", s.label, Engine.hm(at)))
        .setContentText(t("A good time to be on your way.")).setTimeoutAfter((at - App.now()).coerceAtLeast(MIN)).build())
}

/** Ends the quiet on time by itself, and hears when someone changes Do Not Disturb. */
class HushReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (i.action == END) AtMasjid.loud(c) else AtMasjid.changed(c) }
    companion object { const val END = "com.samisalah.zawiya.QUIET_END" }
}
