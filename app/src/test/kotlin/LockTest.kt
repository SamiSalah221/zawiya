import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Style
import com.samisalah.zawiya.core.slot
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.BeatReceiver
import com.samisalah.zawiya.guard.Calls
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.RecoverReceiver
import com.samisalah.zawiya.guard.Trial
import com.samisalah.zawiya.ui.LockView
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** The three ways the phone closes, the two tests, late adhans, and a lock that went off. */
class LockTest : Phone() {
    private val real get() = App.app.getSystemService(NotificationManager::class.java)
    private fun said() = shadowOf(real).allNotifications.associate { it.extras.getString("android.title") to it.extras.getString("android.text") }
    /** What GuardService does when it puts the closed screen up. */
    private fun seen() = Closing.shown(Engine.lock() ?: error("not locked"))
    private fun raw() = App.app.getSharedPreferences("zawiya", 0)
    private fun rec(p: String) = App.store.prayers("2026-12-29")["2026-12-29/$p"]

    // ---- the gentle way ----

    @Test fun gentleOpensByItself() {
        App.prefs.closing = "gentle"; at("2026-12-29T15:12")
        val v = lockShot("90_gentle_ask"); assertTrue(texts(v).any { it == "It opens by itself at 3:22 PM." }); assertTrue(texts(v).any { it == "Phone closes at 3:20 PM, for 10 minutes at most" }); assertFalse("nothing on it says until", texts(v).any { "until you" in it })
        seen(); at("2026-12-29T15:21"); assertNotNull("still closed", Engine.lock()); seen()
        at("2026-12-29T15:22"); assertNull("then it opens", Engine.lock())
        assertNull("not prayed, not missed", rec("asr")?.how); assertNull(rec("asr")?.doneAt)
        assertEquals("Iqamah at 4:00 PM.", said()["Asr is still waiting"]); assertEquals("a quiet one", NotificationManager.IMPORTANCE_LOW, real.getNotificationChannel("waiting").importance)
        for (x in listOf("15:23", "15:40", "16:30", "17:20")) { at("2026-12-29T$x"); assertNull("it doesn't close again at $x", Engine.lock()) }
        val a = main(); a.press("Asr"); a.press("I prayed it at home"); assertEquals("home", rec("asr")?.how); assertFalse("logging it clears the note", "Asr is still waiting" in said())
        at("2026-12-29T17:30"); assertNotNull("the next prayer is a new one", Engine.lock())
    }

    @Test fun gentleAndTheMasjid() {
        App.prefs.closing = "gentle"; at("2026-12-29T15:12"); assertTrue(tap(lockShot("x"), "Going to the masjid")); assertNull(Engine.lock())
        at("2026-12-29T15:20"); val v = lockShot("91_gentle_go", 1450f); assertTrue((Engine.lock() as Lock.Prayer).gate is Gate.GoToMasjid); assertTrue(texts(v).any { it == "It opens by itself at 3:30 PM." }); seen()
        at("2026-12-29T15:29"); assertNotNull(Engine.lock()); at("2026-12-29T15:30"); assertNull("ten minutes at most", Engine.lock()); at("2026-12-29T16:05"); assertNull(Engine.lock())
    }

    @Test fun gentleAsksBeforeTheAdhanWithoutClosing() {
        App.prefs.closing = "gentle"; pray("2026-12-29/asr"); at("2026-12-29T16:57"); assertNull("Maghrib closes nothing before its adhan", Engine.lock()); Beat.run(App.app)
        assertEquals("Adhan is at 5:29 PM.", said()["Maghrib: masjid or home?"]); val s = Engine.around(App.now()).first { it.key == "2026-12-29/maghrib" }
        val n = shadowOf(real).allNotifications.first { it.extras.getString("android.title") == "Maghrib: masjid or home?" }; assertEquals(listOf("Going to the masjid", "Praying at home", "I’m already at a masjid"), n.actions.map { it.title.toString() })
        BeatReceiver().onReceive(App.app, Closing.intents(App.app, s)[1]); assertEquals(Plan.HOME, rec("maghrib")?.plan); assertFalse("answered", "Maghrib: masjid or home?" in said()); assertNull(Engine.lock())
        BeatReceiver().onReceive(App.app, Closing.intents(App.app, s)[0]); assertEquals(Plan.MASJID, rec("maghrib")?.plan); assertNotNull("40 minutes before iqamah has passed, so it closes", Engine.lock())
    }

    @Test fun onlyReminding() {
        App.prefs.closing = "remind"; App.prefs.adhanOn = false
        for (x in listOf("15:11", "15:30", "17:29", "18:50", "23:50")) { at("2026-12-29T$x"); assertNull("never closes, $x", Engine.lock()) }
        at("2026-12-29T15:11"); Beat.run(App.app); assertEquals("Iqamah at 4:00 PM.", said()["Time for Asr"])
        at("2026-12-31T12:00"); Engine.gate(); assertEquals("and nothing is called missed", emptyMap<String, Int>(), App.store.missedSince("2026-12-28"))
    }

    // ---- what he says ----

    @Test fun plainWords() {
        App.prefs.wallahi = false; App.store.putPrayer("2026-12-29/asr", com.samisalah.zawiya.core.Rec(Plan.HOME)); at("2026-12-29T15:20")
        val v = lockShot("92_plain"); assertTrue(texts(v).any { it.startsWith("I have prayed Asr") }); assertFalse(texts(v).any { "Wallahi" in it || "swearing" in it })
        Engine.plan((Engine.lock() as Lock.Prayer).gate.slot!!, Plan.MASJID); at("2026-12-29T15:29")
        val w = lockShot("x", null, t("2026-12-29T15:25")); assertTrue(texts(w).any { it.startsWith("I’m at the masjid") }); assertFalse(texts(w).any { "Wallahi" in it })
    }

    // ---- choosing ----

    @Test fun choosingHowItCloses() {
        assertEquals("everyone starts on the full one", Style.FULL, Closing.style); assertTrue(App.prefs.wallahi)
        val a = main(MainActivity.APPS); assertTrue(a.shows("Closed until you’ve prayed")); a.press("How the phone closes"); shot(a, "93_closes"); assertFalse(a.shows("Opens by itself after"))
        a.press("Gentle"); assertEquals(Style.GENTLE, Closing.style); a.press("20 min"); assertEquals(20, App.prefs.gentleMin); shot(a, "94_closes_gentle", 1.5f)
        a.press("I have prayed Asr"); assertFalse(App.prefs.wallahi); a.press("Wallahi, I have prayed Asr"); assertTrue(App.prefs.wallahi)
        a.press("Only remind me"); assertEquals(Style.REMIND, Closing.style); assertFalse("nothing to say when it never closes", a.shows("Swearing by Allah")); a.press("Full"); assertEquals(Style.FULL, Closing.style)
    }

    @Test fun strictOnlyGetsStricter() {
        App.prefs.strict = true; val a = main(MainActivity.APPS, "closes"); a.press("Gentle"); assertEquals(Style.FULL, Closing.style); assertTrue(a.shows("Turn strict mode off first")); a.press("Only remind me"); assertEquals(Style.FULL, Closing.style)
        App.prefs.closing = "gentle"; val b = main(MainActivity.APPS, "closes"); b.press("5 min"); assertEquals("not shorter", 10, App.prefs.gentleMin); b.press("15 min"); assertEquals("longer is fine", 15, App.prefs.gentleMin); shot(b, "95_closes_strict", 1.5f)
        b.press("Only remind me"); assertEquals(Style.GENTLE, Closing.style)
        // bringing back a copy isn't a way around it
        App.prefs.strict = false; App.prefs.closing = "remind"; val easy = Copy.save(); App.prefs.closing = "full"; App.prefs.strict = true; Copy.bring(easy); assertEquals("full", App.prefs.closing); assertTrue(App.prefs.strict)
        App.prefs.strict = false; Copy.bring(easy); assertEquals("without strict mode it comes back as it was", "remind", App.prefs.closing)
    }

    @Test fun changingItNeverClosesThePhone() {
        App.prefs.closing = "remind"; at("2026-12-29T15:30"); val a = main(MainActivity.APPS, "closes"); a.press("Full"); assertNull("Asr was never asked about", Engine.lock()); assertTrue(a.shows("It starts with the next prayer"))
        at("2026-12-29T16:57"); assertEquals("2026-12-29/maghrib", (Engine.lock() as Lock.Prayer).gate.slot?.key)
    }

    // ---- ways out ----

    @Test fun theWayOutWorksInAll() {
        for (w in listOf("full", "gentle")) {
            App.prefs.closing = w; App.prefs.exitUntil = 0; App.prefs.shut = emptyMap(); at("2026-12-29T15:12"); seen()
            Engine.exit("Something urgent"); assertNull("$w: the exit", Engine.lock()); at("2026-12-29T15:23"); assertEquals("$w: after it", w == "full", Engine.lock() != null)
            App.prefs.exitUntil = 0; App.prefs.shut = emptyMap(); App.prefs.strict = true; at("2026-12-29T15:12"); assertNotNull(Engine.lock()); RecoverReceiver().onReceive(App.app, Intent()); assertNull("$w: from a computer", Engine.lock()); assertFalse(App.prefs.strict)
        }
    }

    /** A settings file that got damaged opens the phone or leaves it the usual way. It never crashes the lock. */
    @Test fun brokenSettings() {
        at("2026-12-29T15:12"); raw().edit().putString("closing", "gentle").putInt("gentleMin", -7).putString("shut", ";;x y z;2026-12-29/asr soon;9 9").putString("calls", "a b;c").putString("callsSaid", "").commit()
        assertNotNull(Engine.lock()); seen(); at("2026-12-29T15:18"); assertNull("five minutes, the shortest there is", Engine.lock()); assertEquals(0, Calls.log().size)
        raw().edit().putString("shut", "2026-12-29/asr ${t("2027-06-01T00:00")}").commit(); assertNotNull(Engine.lock()); seen(); at("2026-12-29T15:24"); assertNull("a start in the future", Engine.lock())
        raw().edit().putString("closing", "nonsense").commit(); assertEquals(Style.FULL, Closing.style)
    }

    // ---- the two tests ----

    @Test fun tryingTheAdhan() {
        shadowOf(App.app as android.app.Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val a = main(MainActivity.APPS, "try"); shot(a, "96_try", 1.4f); a.press("Play the adhan now"); assertEquals("Zawiya sounds like this when a prayer comes in.", said()["This is a test"]); assertEquals("the real one's channel", "adhan", shadowOf(real).allNotifications.first { it.extras.getString("android.title") == "This is a test" }.channelId); assertEquals("a test isn't written down", 0, Calls.log().size)
        assertTrue(main(MainActivity.APPS, "setup").shows("Test the adhan and the lock")); assertTrue(main(MainActivity.APPS, "adhan").shows("Test the adhan and the lock"))
    }

    @Test fun tryingTheLock() {
        val a = main(MainActivity.APPS, "try"); a.press("Close the phone for 10 seconds"); assertTrue(a.shows("The prayer lock is off")); shot(a, "97_try_off"); a.press("Turn it on"); assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, shadowOf(a).nextStartedActivity.action)
        a.press("Fix: The prayer lock"); assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, shadowOf(a).nextStartedActivity.action)
        // what it looks like, and that nothing on it is real
        var out = 0; val h = object : LockView.Host { override fun changed() { out++ }; override fun openAllowed(which: com.samisalah.zawiya.guard.Apps.Tool, to: com.samisalah.zawiya.core.Spot?) { out++ } }
        val v = LockView(RuntimeEnvironment.getApplication(), h); v.update(Trial.Shown(Trial.example(), SystemClock.elapsedRealtime()), null, 0L); save(v, "98_trial")
        assertTrue(texts(v).any { it == "This is a test" }); assertFalse("nobody is asked to say they prayed", texts(v).any { "Wallahi" in it || "have prayed" in it }); assertTrue(tap(v, "Emergency exit")); assertTrue(tap(v, "Open it now")); assertEquals("each one opens it", 2, out)
        assertEquals("and it isn't counted as an exit", 1, Engine.exitWaitMin()); assertNull(Engine.lock()); assertNull(rec("asr"))
    }

    /** Whatever else happens, ten seconds later it's gone. */
    @Test fun theTestAlwaysEnds() {
        val s = Robolectric.buildService(GuardService::class.java).get(); fun wait(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        Trial.start(s); wait(11_000); assertFalse("by its timer", Trial.on)
        Trial.start(s); Trial.look(true); assertFalse("a call, or the screen going off", Trial.on)
        Trial.start(s); Trial.start(s); Trial.end(); assertFalse("started twice", Trial.on); Trial.end(); wait(11_000); assertFalse(Trial.on)
        assertNull("and it leaves nothing behind", Engine.lock()); assertEquals("", raw().getString("shut", ""))
    }

    // ---- late adhans ----

    @Test fun lateAdhans() {
        Beat.run(App.app); at("2026-12-29T15:18"); Beat.run(App.app); assertEquals("This came 7 minutes late. Asr came in at 3:11 PM. Iqamah at 4:00 PM.", said()["Asr"]); assertEquals(7, Calls.log().single().late)
        pray("2026-12-29/asr"); at("2026-12-29T17:45"); Beat.run(App.app); assertNull("too late to send", said()["Maghrib"]); assertNull(Calls.log().last().sent)
        val a = main(); assertTrue(a.shows("The adhan for Maghrib didn’t come")); shot(a, "99_late"); a.press("Look: The adhan for Maghrib didn’t come"); shot(a, "99_late_log", 1.4f); assertTrue(a.shows("7 minutes late")); assertTrue(a.shows("Didn’t come"))
        assertFalse("once he's looked it's gone", main().shows("The adhan for")); at("2026-12-29T18:43"); Beat.run(App.app); assertEquals("on time says nothing more", "Iqamah at 7:00 PM.", said()["Isha"]); assertEquals(0, Calls.log().last().late)
    }

    @Test fun nothingIsLateWhenItWasOff() {
        App.prefs.adhanOn = false; Beat.run(App.app); at("2026-12-29T15:40"); Beat.run(App.app); App.prefs.adhanOn = true; at("2026-12-29T16:00"); Beat.run(App.app); assertEquals(0, Calls.log().size); assertFalse(main().shows("The adhan for"))
    }

    // ---- the lock went off ----

    @Test fun tellsHimTheLockIsOff() {
        val off = "The prayer lock is off"; fun beat(x: String): Boolean { real.cancelAll(); at(x); Beat.run(App.app); return off in said() }
        assertFalse("he never turned it on", beat("2026-12-29T15:11")); App.prefs.lockWas = true
        assertTrue("at the next prayer", beat("2026-12-29T17:29")); assertFalse("once a day", beat("2026-12-29T18:43")); assertFalse("and only at a prayer", beat("2026-12-30T10:00")); assertTrue(beat("2026-12-30T12:30"))
        App.prefs.closing = "remind"; assertFalse("he only wants reminders", beat("2026-12-31T12:30")); App.prefs.closing = "full"
        App.prefs.restOn = true; at("2026-12-31T13:00"); Engine.setRest(true); assertFalse("not on these days", beat("2026-12-31T15:12")); Engine.setRest(false)
    }

    /** People who had 0.4 have time counted in apps, which only the lock does. If this version's own update turned the lock off, they still hear about it. */
    @Test fun knowsItWasOnBefore() { App.store.addUsed("2026-12-28", "com.android.chrome", 60); at("2026-12-29T15:11"); Beat.run(App.app); assertTrue("The prayer lock is off" in said()) }
}
