package com.samisalah.zawiya.guard

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.util.Log
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Elsewhere
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Road
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.data.Masjid
import com.samisalah.zawiya.ui.ElsewhereActivity

/**
 * Someone says they're at a masjid that isn't saved. The prayer is written down as an arrival first, so the phone opens whatever the location
 * can tell. Only after that does it look where they are, to ask once whether to save the place. The rules are in core/Elsewhere.kt.
 * Its notification is id 70, its request codes are in the 700s.
 */
object OtherMasjid {
    const val ID = 70
    private const val CHANNEL = "elsewhere"
    private const val RADIUS = 120
    /** How old a fix can be and still be where they are: 30 seconds. */
    private const val FRESH_NS = 30_000_000_000L
    private val p get() = App.prefs

    private fun rec(s: Slot): Rec = App.store.prayers(s.date.toString())[s.key] ?: Rec()
    val said: Elsewhere.Said? get() = Elsewhere.Said.of(p.elsewhere)

    fun may(s: Slot, now: Long = App.now()): Boolean = !Engine.resting && s.adhan >= p.startedAt && Elsewhere.may(now, s, rec(s), p.lead)

    /** They held the button. [told] is the time they tapped for when it starts, and [both] is for a journey, praying it with the one after. */
    fun take(c: Context, s: Slot, told: Long? = null, both: Boolean = false): Boolean {
        val now = App.now(); if (!may(s, now)) return false
        val at = Elsewhere.starts(now, s, p.gaps, told)
        val next = if (both) Road.with(s.prayer)?.let { n -> Engine.slots(s.date).firstOrNull { it.prayer == n && rec(it).let { r -> r.doneAt == null && r.arrivedAt == null } } } else null
        val all = listOfNotNull(s, next)
        all.forEach { App.store.putPrayer(it.key, Elsewhere.take(now, rec(it), at)) }
        p.elsewhere = Elsewhere.Said(all.map { it.key }, at, s.jumuah, now).pack()
        // no quiet can be set at a place that isn't saved, so the adhan still to come is skipped
        if (now < s.adhan) p.skipAdhan = s.key
        Closing.answered(s, Plan.MASJID)
        Notes.clearPrayer(App.app); clear(App.app)
        Beat.schedule(App.app); GuardService.poke()
        try { look(c) } catch (e: Exception) { Log.e("Zawiya", "place", e) }
        return true
    }

    /** Whether this one can still be taken back: they said it here, and it isn't logged yet. */
    fun taken(s: Slot): Boolean = said?.let { s.key in it.keys } == true && rec(s).let { it.arrivedAt != null && it.doneAt == null }

    fun undo() {
        val x = said ?: return
        val all = App.store.prayers(x.keys.minOf { it.substringBefore('/') })
        x.keys.forEach { k -> all[k]?.let { if (it.doneAt == null) App.store.putPrayer(k, Elsewhere.back(it)) } }
        if (p.skipAdhan in x.keys) p.skipAdhan = ""
        forget(); Beat.schedule(App.app); GuardService.poke()
    }

    // ---- where that was ----

    /** A fix taken on the road would save the road as the masjid. */
    private fun still(l: Location) = !(l.hasSpeed() && l.speed > 2f)

    /** Only when location is allowed and on. A recent fix will do, and otherwise it asks for one. */
    @SuppressLint("MissingPermission")
    private fun look(c: Context) {
        if (c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = c.getSystemService(LocationManager::class.java)
        if (!lm.isLocationEnabled) return
        val up = SystemClock.elapsedRealtimeNanos()
        val last = listOf(LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { lm.hasProvider(it) }.mapNotNull { lm.getLastKnownLocation(it) }.filter { up - it.elapsedRealtimeNanos in 0..FRESH_NS && still(it) && it.accuracy <= Elsewhere.SHARP_M }.minByOrNull { it.accuracy }
        if (last != null) return place(last)
        if (lm.hasProvider(LocationManager.FUSED_PROVIDER)) lm.getCurrentLocation(LocationManager.FUSED_PROVIDER, null, c.mainExecutor) { l -> l?.let(::place) }
    }

    /** Kept only while there's a question to ask about it. */
    internal fun place(l: Location) {
        val x = said ?: return
        // a fix that comes much later could be from anywhere
        if (x.lat != null || App.now() - x.tapped > 3 * MIN || !still(l) || l.accuracy > Elsewhere.SHARP_M) return
        if (Elsewhere.worth(l.latitude, l.longitude, saved(), Elsewhere.places(p.elsewhereNo))) p.elsewhere = x.copy(lat = l.latitude, lng = l.longitude).pack()
        Beat.schedule(App.app)
    }

    private fun saved() = p.masajid.map { Elsewhere.Point(it.lat, it.lng, it.radiusM) }

    // ---- "Save this masjid?" ----

    /** What to ask about now, or null. It drops the place as soon as there's nothing left to ask. */
    fun question(now: Long = App.now()): Elsewhere.Said? {
        val x = said ?: run { if (p.elsewhere.isNotEmpty()) p.elsewhere = ""; return null }
        val first = x.keys.first()
        return when (Elsewhere.ask(now, x, App.store.prayers(first.substringBefore('/'))[first], saved(), Elsewhere.places(p.elsewhereNo))) {
            Elsewhere.Ask.NOW -> x
            Elsewhere.Ask.WAIT -> null
            Elsewhere.Ask.FORGET -> { forget(); null }
        }
    }

    /** It joins the list at the end. The main one stays the main one. */
    fun save(name: String) {
        val x = question() ?: return; val lat = x.lat ?: return; val lng = x.lng ?: return
        val first = p.masajid.isEmpty()
        p.masajid = p.masajid + Masjid(name, lat, lng, RADIUS)
        if (first) { p.away = false; p.lat = lat; p.lng = lng }
        forget()
        Where.hold(); Engine.timesChanged(); Engine.tripsChanged(); Beat.schedule(App.app); GuardService.moved()
    }

    /** Remembered for that place, so it isn't asked there again. */
    fun no() {
        val x = said
        if (x?.lat != null && x.lng != null) p.elsewhereNo = Elsewhere.turnDown(p.elsewhereNo, x.lat, x.lng)
        forget()
    }

    private fun forget() { p.elsewhere = ""; clear(App.app) }

    // ---- with each beat ----

    fun times(now: Long): List<Long> = said?.let { x -> listOf(x.at + p.rules.settleMin * MIN, x.askAt, x.askAt + Elsewhere.LASTS * 60 * MIN).filter { it > now }.take(1) } ?: emptyList()

    fun beat(c: Context, now: Long) {
        val x = question(now) ?: return
        if (p.once("${x.keys.first()} save")) tell(c)
    }

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)
    fun clear(c: Context) = nm(c).cancel(ID)

    @SuppressLint("NotificationPermission")
    private fun tell(c: Context) {
        // people may still be praying next to them, so it never makes a sound
        nm(c).createNotificationChannel(NotificationChannel(CHANNEL, t("Saving a masjid"), NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false) })
        nm(c).notify(ID, Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_note).setColor(0xFF1B2145.toInt()).setAutoCancel(true)
            .setContentTitle(t("Save this masjid?")).setContentText(t("Next time your phone can open there by itself."))
            .setContentIntent(PendingIntent.getActivity(c, 700, Intent(c, ElsewhereActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build())
    }

    /** The third button under "Masjid or home?" in the gentle way. It opens the screen with the button to hold. */
    fun screen(c: Context, s: Slot): PendingIntent = PendingIntent.getActivity(c, 701, Intent(c, ElsewhereActivity::class.java).putExtra(ElsewhereActivity.KEY, s.key).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
