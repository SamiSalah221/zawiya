import android.app.NotificationManager
import android.content.Intent
import android.location.Location
import android.provider.Settings
import android.widget.Chronometer
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Arrive
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Method
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.guard.AtMasjid
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.HushReceiver
import com.samisalah.zawiya.guard.Notes
import com.samisalah.zawiya.guard.MasjidNotes
import com.samisalah.zawiya.guard.Where
import com.samisalah.zawiya.ui.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import java.util.Locale

/** Reaching the masjid and leaving it, the sound that always comes back, the adhan's own room, and a city picked by hand. */
class MasjidTest : Phone() {
    private val real get() = App.app.getSystemService(NotificationManager::class.java)
    private val nm get() = shadowOf(real)
    private val filter get() = real.currentInterruptionFilter
    private fun said() = nm.allNotifications.map { it.extras.getString("android.title") }
    private fun note(title: String) = nm.allNotifications.first { it.extras.getString("android.title") == title }
    private fun look(metres: Float, mark: Boolean = true) = AtMasjid.seen(App.app, Arrive.Fix("ICC Tempe", metres, 120, 20f), mark)
    private fun asr() = Engine.slots(today).first { it.prayer == Prayer.ASR }
    private fun rec() = App.store.prayers("2026-12-29")["2026-12-29/asr"]
    private fun ready() { nm.setNotificationPolicyAccessGranted(true); App.prefs.quietOn = true }
    private fun wait(what: String, f: () -> Boolean) { val end = System.currentTimeMillis() + 15_000; while (!f()) { assertTrue(what, System.currentTimeMillis() < end); Thread.sleep(20); settle() } }

    @After fun asItWas() { AtMasjid.own = true }

    // ---- arriving and leaving ----

    @Test fun reachingTheMasjid() {
        ready(); at("2026-12-29T15:45"); look(3000f); assertEquals("not yet", 1, filter); assertNull(AtMasjid.here())
        look(40f); assertEquals("quiet", 2, filter); assertNotNull(AtMasjid.here())
        note("Asr iqamah at 4:00 PM").let { n -> assertTrue("it counts down", n.extras.getBoolean("android.showChronometer") && n.extras.getBoolean("android.chronometerCountDown")); val big = n.extras.getCharSequence("android.bigText").toString(); assertTrue("the dua for going in", AtMasjid.goingIn.ar in big && "Two rakat before you sit." in big); assertEquals("and never a sound", null, real.getNotificationChannel(n.channelId).sound) }
        val a = day(); assertTrue(a.shows("You’re at ICC Tempe") && a.shows("Asr iqamah in") && a.shows("Your phone is quiet")); shot(a, "90_at_masjid", 1.3f)
        assertNull("noticing doesn't log a prayer for someone who didn't say he was going", rec()?.arrivedAt); assertNotNull("so the phone still asks", Engine.lock())
        val v = lockShot("91_lock_at_masjid"); assertTrue(texts(v).any { it == "You’re at ICC Tempe" }); assertTrue(tap(v, "I’m here for Asr")); assertNull("one tap opens it", Engine.lock())
        at("2026-12-29T16:11"); assertNull(Engine.lock()); assertEquals("and it's logged after iqamah", "mosque", rec()?.how); assertEquals("still quiet", 2, filter)
        at("2026-12-29T16:20"); look(900f); assertEquals("the sound is back", 1, filter); assertTrue("On your way out" in said()); assertFalse("the countdown is gone", "Asr iqamah at 4:00 PM" in said()); day().let { assertTrue(it.shows("On your way out")); shot(it, "92_leaving") }
        at("2026-12-29T16:40"); assertFalse("and so is the card, after a while", day().shows("On your way out"))
    }

    @Test fun theCountdownKeepsPlainDigits() {
        val was = Locale.getDefault(); Locale.setDefault(Locale("fa", "IR"))
        try {
            ready(); App.app.speak(Lang.FA); at("2026-12-29T15:45"); look(40f)
            val a = day(); val c = find(a.window.decorView) { it is Chronometer } as Chronometer
            assertTrue(c.text.toString(), c.text.matches(Regex("1[45]:[0-9]{2}")))
        } finally { Locale.setDefault(was) }
    }

    @Test fun theSoundAlwaysComesBack() {
        ready()
        fun quiet(what: String, f: () -> Unit) {
            App.prefs.visit = ""; App.prefs.atIn = false; App.prefs.quietOn = true; at("2026-12-29T15:45"); look(40f); assertEquals("$what: quiet first", 2, filter); assertTrue(AtMasjid.quiet)
            f(); assertEquals(what, 1, filter); assertFalse(what, AtMasjid.quiet)
        }
        for (own in listOf(true, false)) { AtMasjid.own = own
            quiet("leaving") { at("2026-12-29T16:20"); look(900f) }
            quiet("two looks just outside") { look(150f); assertEquals("one could be wrong", 2, filter); look(150f) }
            quiet("the limit, with no look at all") { at("2026-12-29T17:14"); Beat.run(App.app); assertEquals(2, filter); at("2026-12-29T17:15"); Beat.run(App.app) }
            quiet("its own alarm") { HushReceiver().onReceive(App.app, Intent(HushReceiver.END)) }
            quiet("a clock that went back") { at("2026-12-29T13:00"); Beat.run(App.app) }
            quiet("the switch") { AtMasjid.quietly(App.app, false) }
            quiet("saying so on the screen") { day().press("Bring the sound back now") }
            quiet("a lost visit") { App.prefs.visit = ""; Beat.run(App.app) }
            quiet("starting again, or a restart of the phone") { AtMasjid.wake(App.app) }
            look(40f); assertEquals("and quiet again if he's still there", 2, filter); AtMasjid.loud(App.app); look(40f); assertEquals("but not once it was brought back", 1, filter)
        }
    }

    @Test fun whatHeChoseStays() {
        ready(); AtMasjid.own = false
        at("2026-12-29T15:45"); look(40f); real.setInterruptionFilter(3); at("2026-12-29T16:20"); look(900f); assertEquals("he changed it, so it's his", 3, filter)
        App.prefs.visit = ""; App.prefs.atIn = false; at("2026-12-29T15:45"); real.setInterruptionFilter(4); look(40f); assertFalse("already quiet, so nothing to do", AtMasjid.quiet); at("2026-12-29T16:20"); look(900f); assertEquals(4, filter)
        for (own in listOf(true, false)) {
            AtMasjid.own = own; App.prefs.visit = ""; App.prefs.atIn = false; at("2026-12-29T15:45"); real.setInterruptionFilter(1); look(40f); assertEquals(2, filter)
            real.setInterruptionFilter(1); at("2026-12-29T15:50"); HushReceiver().onReceive(App.app, Intent(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)); assertFalse(AtMasjid.quiet); look(40f); assertEquals("it doesn't argue", 1, filter)
        }
    }

    @Test fun withoutPermissionOrInterest() {
        at("2026-12-29T15:45"); App.prefs.quietOn = true; look(40f); assertEquals("not allowed, so no silence", 1, filter); assertTrue("the rest still works", "Asr iqamah at 4:00 PM" in said())
        nm.setNotificationPolicyAccessGranted(true); AtMasjid.again(App.app); assertEquals("allowed while he's there", 2, filter); AtMasjid.loud(App.app)
        App.prefs.visit = ""; App.prefs.atIn = false; real.cancelAll(); App.prefs.quietOn = false; App.prefs.duasOn = false; App.prefs.countOn = false; look(40f); assertNull("all off, so nothing is noticed", AtMasjid.here()); assertEquals("and it looks once an hour", 60 * MIN - 20_000, AtMasjid.pace(App.now()))
    }

    @Test fun theCountdownAloneOrTheDuaAlone() {
        at("2026-12-29T15:45"); App.prefs.duasOn = false; look(40f); note("Asr iqamah at 4:00 PM").let { assertNull("no dua", it.extras.getCharSequence("android.bigText")) }; at("2026-12-29T16:20"); look(900f); assertFalse("On your way out" in said())
        App.prefs.visit = ""; real.cancelAll(); at("2026-12-29T16:55"); App.prefs.duasOn = true; App.prefs.countOn = false; look(40f); assertTrue("You’re at ICC Tempe" in said())
    }

    @Test fun aNeighborIsLeftAlone() {
        App.prefs.atIn = true; at("2026-12-29T15:45"); look(40f); assertTrue("no notification", said().none { it != null && ("iqamah at" in it || "You’re at" in it) }); assertTrue("the day still counts down", day().shows("Asr iqamah in")); assertNull(rec()?.arrivedAt)
    }

    /** What the phone did before this, and still does: it opens for someone who said he's going. */
    @Test fun sayingItFirst() {
        at("2026-12-29T15:25"); Engine.plan(asr(), Plan.MASJID); assertNotNull(Engine.lock()); look(40f, mark = false); assertNull("the lock's own listener marks it itself", rec()?.arrivedAt)
        look(40f); assertNotNull("a look in the background does it too", rec()?.arrivedAt); assertNull(Engine.lock())
        at("2026-12-29T16:55"); Engine.plan(Engine.slots(today).first { it.prayer == Prayer.MAGHRIB }, Plan.HOME); look(40f); assertNull("not when he said home", App.store.prayers("2026-12-29")["2026-12-29/maghrib"]?.arrivedAt)
    }

    @Test fun howOftenItLooks() {
        at("2026-12-29T10:00"); assertEquals(60 * MIN - 20_000, AtMasjid.pace(App.now())); at("2026-12-29T15:20"); look(2000f); assertEquals(5 * MIN - 20_000, AtMasjid.pace(App.now())); look(12_000f); assertEquals(12 * MIN - 20_000, AtMasjid.pace(App.now()))
        pray("2026-12-29/asr", "home"); assertEquals("prayed, so no more looking", 60 * MIN - 20_000, AtMasjid.pace(App.now()))
    }

    @Test fun theRoom() {
        val a = main(MainActivity.APPS, "at-masjid"); shot(a, "93_masjid_room", 2.6f); assertTrue(a.shows("Bukhari 444, Muslim 714")); a.press("Yes, go quiet there"); assertTrue(App.prefs.quietOn); shot(a, "94_masjid_allow")
        a.press("Open that page"); assertEquals(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, shadowOf(a).nextStartedActivity.action); assertFalse("said once", a.shows("Let your phone go quiet by itself?"))
        assertTrue(a.shows("Allow Do Not Disturb")); nm.setNotificationPolicyAccessGranted(true); a.draw(); assertFalse(a.shows("Allow Do Not Disturb"))
        a.press("The duas"); assertFalse(App.prefs.duasOn); a.press("Countdown to iqamah"); assertFalse(App.prefs.countOn)
        App.app.speak(Lang.AR); shot(main(MainActivity.APPS, "at-masjid"), "93_masjid_room_ar", 2.6f)
    }

    // ---- the adhan ----

    @Test fun skippingOne() {
        val a = main(MainActivity.APPS, "adhan"); shot(a, "95_adhan", 1.9f); assertTrue(a.shows("Asr is next, at 3:11 PM")); a.press("Skip this adhan"); assertEquals("2026-12-29/asr", App.prefs.skipAdhan); a.press("Undo"); assertEquals("", App.prefs.skipAdhan)
        val b = day(); b.sheet("maghrib"); assertFalse("only the next one", b.shows("Skip this adhan")); b.sheets.close(); settle(); b.sheet("asr"); shot(b, "96_skip_sheet"); b.press("Skip this adhan"); assertEquals("2026-12-29/asr", App.prefs.skipAdhan); b.sheet("asr"); assertTrue(b.shows("Let this adhan call")); b.sheets.close()
        at("2026-12-29T15:11"); Beat.run(App.app); assertFalse("it doesn't call", "Asr" in said()); assertNotNull("the phone still closes", Engine.lock()); assertNull("and the prayer isn't touched", rec()?.doneAt)
        at("2026-12-29T17:29"); Beat.run(App.app); assertTrue("the next one calls", "Maghrib" in said())
    }

    @Test fun fajrsOwnSound() {
        val a = main(MainActivity.APPS, "adhan"); assertNull(real.getNotificationChannel(MasjidNotes.FAJR)); a.press("Its own sound for Fajr"); assertNotNull(real.getNotificationChannel(MasjidNotes.FAJR)); a.press("Fajr’s sound"); assertEquals(MasjidNotes.FAJR, shadowOf(a).nextStartedActivity.getStringExtra(Settings.EXTRA_CHANNEL_ID))
        at("2026-12-29T15:11"); Beat.run(App.app); assertEquals(Notes.ADHAN, note("Asr").channelId); at("2026-12-30T06:04"); Beat.run(App.app); assertEquals(MasjidNotes.FAJR, note("Fajr").channelId)
        App.prefs.fajrOwn = false; at("2026-12-31T06:04"); Beat.run(App.app); assertEquals("off means the usual one", Notes.ADHAN, note("Fajr").channelId)
    }

    @Test fun beforeIqamah() {
        at("2026-12-29T12:50"); Beat.run(App.app); assertFalse("Dhuhr is prayed", said().any { it != null && "iqamah is at" in it }); at("2026-12-29T15:49"); Beat.run(App.app); assertFalse("Asr iqamah is at 4:00 PM" in said())
        at("2026-12-29T15:50"); Beat.run(App.app); assertTrue("Asr iqamah is at 4:00 PM" in said()); look(3000f); look(40f); assertFalse("no need once he's there", "Asr iqamah is at 4:00 PM" in said())
        at("2026-12-29T18:44"); Engine.plan(Engine.slots(today).first { it.prayer == Prayer.ISHA }, Plan.HOME); at("2026-12-29T18:50"); Beat.run(App.app); assertFalse("not when he's praying at home", said().any { it != null && it.startsWith("Isha iqamah is") })
        App.prefs.masajid = emptyList(); Engine.timesChanged(); assertTrue(main(MainActivity.APPS, "adhan").shows("Add your masjid, and Zawiya can tell you"))
    }

    // ---- a city by its name ----

    @Test fun pickingACity() {
        App.app.getSharedPreferences("zawiya", 0).edit().remove("masajid").remove("method").remove("lat").remove("lng").commit(); Engine.timesChanged()
        val a = main(); shot(a, "97_welcome"); a.press("Type my city"); a.type("istanb"); wait("the list") { a.shows("Türkiye") || a.shows("Turkey") }; shot(a, "98_city"); a.press("Istanbul"); assertEquals("TR", Where.city?.cc); assertEquals("Diyanet's times for Turkey", Method.TURKEY, App.prefs.method); assertEquals("in Istanbul", 41.01, App.prefs.lat, .02)
        val said = texts(a.window.decorView).map { it.replace("\u2068", "").replace("\u2069", "") }
        assertTrue("My day names a prayer and its time", said.any { Regex("^(Fajr|Dhuhr|Asr|Maghrib|Isha|Jumu’ah), [0-9]{1,2}:[0-9]{2}").containsMatchIn(it) }); assertTrue("and it says why times look off", a.shows("Your phone’s clock isn’t on Istanbul’s time")); shot(a, "99_other_clock")
        a.open("masjid"); settle(); shot(a, "99_where", 1.6f); assertTrue(a.shows("You picked this one")); a.press("Change the city"); a.type("غزه"); wait("Arabic letters") { a.shows("غزة") }; assertTrue(a.shows("Palestine")); shot(a, "98_city_arabic"); a.press("غزة"); assertEquals("PS", Where.city?.cc)
        Where.follow(Location("test").apply { latitude = ICC.lat; longitude = ICC.lng }); assertNull(Where.city); assertFalse(day().shows("Your phone’s clock isn’t on")); assertTrue(main(MainActivity.APPS, "masjid").shows("Prayer times follow your phone"))
    }

    @Test fun aCityAndAMasjid() {
        val all = Where.read(App.app); Where.pick(all.find("Tempe").first()); assertFalse("close to his masjid, so its times hold", App.prefs.away); assertEquals("at the masjid itself", ICC.lat, App.prefs.lat, .0001); assertTrue(asr().iqamahs.isNotEmpty())
        at("2026-12-29T15:45"); look(40f); assertNotNull("and arriving is still noticed", AtMasjid.here())
        Where.pick(all.find("Lahore").first()); assertTrue(App.prefs.away); assertTrue("far from it there's no iqamah", asr().iqamahs.isEmpty()); assertEquals("a method he picked stays", Method.MASJID, App.prefs.method)
        App.app.speak(Lang.TR); App.app.getSharedPreferences("zawiya", 0).edit().remove("method").commit(); assertEquals("Turkish speakers start on Diyanet's", Method.TURKEY, App.prefs.method); App.app.speak(Lang.EN); assertEquals(Method.KARACHI, App.prefs.method)
    }
}
