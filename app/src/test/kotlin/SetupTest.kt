import android.Manifest
import android.app.Application
import android.content.Intent
import android.location.Location
import android.os.Looper
import android.provider.Settings
import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Step
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.SetupGate
import com.samisalah.zawiya.guard.Trial
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.SetupPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The first time setup, on a made up phone. */
class SetupTest : Phone() {
    private val p get() = App.prefs
    private val phone get() = RuntimeEnvironment.getApplication()

    /** A phone Zawiya was just put on: nothing stored, and nothing prayed. */
    private fun fresh() {
        App.app.getSharedPreferences("zawiya", 0).edit().clear().commit(); App.store.writableDatabase.delete("prayer", null, null)
        p.startedAt = App.now(); Engine.timesChanged()
    }

    private fun lockOn(on: Boolean = true) = Settings.Secure.putString(phone.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, if (on) "${phone.packageName}/.guard.GuardService" else "")
    private fun allowLocation() = shadowOf(phone as Application).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    private fun open() = Robolectric.buildActivity(MainActivity::class.java, Intent(phone, MainActivity::class.java)).setup()
    private fun here(a: MainActivity) { a.setup.finder = { f -> f(Location("test").apply { latitude = ICC.lat; longitude = ICC.lng }) } }
    private fun service(): GuardService = Robolectric.buildService(GuardService::class.java).create().get().also {
        GuardService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(it); settle()
    }

    @Test fun nothingClosesBeforeTheEnd() {
        at("2026-12-29T16:00"); fresh(); allowLocation()
        val c = open(); val a = c.get(); here(a)
        fun held(step: Step) { assertEquals(step.id, p.setup); assertNull("nothing closes at ${step.id}", Engine.lock()); assertFalse(Engine.gate().locked); assertEquals("no bar", View.GONE, a.bar.visibility) }
        held(Step.HELLO); a.press("Continue"); held(Step.LEVEL); a.press("Prayers plus sunnah and adhkar"); held(Step.PLACE)
        a.press("Use my location"); held(Step.TIMES); assertTrue("one tap, and it goes on", a.shows("Do these look right?"))
        a.press("These look right"); held(Step.FIRM); a.press("Continue"); held(Step.WHY)
        a.press("Open Accessibility"); assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, shadowOf(a).nextStartedActivity.action)
        c.pause().resume(); settle(); held(Step.HELD)
        a.press("Open that page"); assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(a).nextStartedActivity.action)
        c.pause().resume(); settle(); held(Step.SWITCHON)
        a.press("Open Accessibility"); lockOn(); val s = service()
        try {
            c.pause().resume(); settle(); held(Step.ALERTS)
            a.press("Skip"); held(Step.AWAKE); a.press("Skip"); held(Step.TRY)
            a.press("Close my phone for 10 seconds"); assertTrue("the test is up", Trial.on); held(Step.TRY)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(12)); assertFalse(Trial.on)
            assertEquals(Step.READY.id, p.setup); assertEquals("counting starts here", App.now(), p.startedAt)
            assertTrue(a.shows("Asr is on now. Zawiya starts with Maghrib")); assertNull("the one that's on is left alone", Engine.lock())
            a.press("Go to today"); assertEquals("done", p.setup); assertEquals(View.VISIBLE, a.bar.visibility); assertTrue(a.shows("Fajr"))
            at("2026-12-29T18:00"); assertNotNull("and the next one closes it", Engine.lock())
        } finally { s.onDestroy() }
    }

    @Test fun someoneWhoWasHereKeepsEverything() {
        val started = p.startedAt; p.closing = "gentle"; p.wallahi = false
        val a = main(); assertEquals("done", p.setup); assertFalse(a.shows("Welcome to Zawiya")); assertTrue(a.shows("Fajr"))
        assertEquals(started, p.startedAt); assertEquals("gentle", p.closing); assertFalse(p.wallahi); assertEquals(0, p.level); assertTrue("the question stays on", p.askOn)
    }

    @Test fun anyOneSignOfHavingBeenHereIsEnough() {
        fresh(); p.lat = ICC.lat; SetupGate.decide(); assertEquals("placed", "done", p.setup)
        fresh(); p.lockWas = true; SetupGate.decide(); assertEquals("had the lock on, never placed", "done", p.setup); assertTrue(main().shows("Where are you?"))
        fresh(); pray("2026-12-29/fajr"); SetupGate.decide(); assertEquals("a saved prayer", "done", p.setup)
        fresh(); SetupGate.decide(); assertEquals("hello", p.setup); assertFalse("off for someone new", p.askOn)
    }

    @Test fun refusingEverythingStillEndsOnAWorkingApp() {
        at("2026-12-29T16:00"); fresh()
        val a = main(); a.press("Continue"); a.press("I am new to Islam")
        assertEquals("gentle", p.closing); assertEquals(10, p.gentleMin); assertFalse("no oath", p.wallahi)
        a.press("Use my location"); assertEquals("still asking", Step.PLACE.id, p.setup)
        a.setup.answered(SetupPage.PLACE, intArrayOf(-1, -1)); settle(); assertTrue(a.shows("That’s fine. Type your city instead."))
        a.type("istanb"); var n = 0; while (!(a.shows("Türkiye") || a.shows("Turkey")) && n++ < 200) { Thread.sleep(50); settle() }
        a.press("Istanbul"); a.press("These look right"); a.press("Continue"); a.press("Not now")
        assertEquals(Step.NOLOCK.id, p.setup); assertTrue("it doesn't claim to remind without alerts", a.shows("Your phone won’t close")); assertFalse(a.shows("Zawiya will only remind you"))
        a.press("Go to today"); assertEquals("done", p.setup); assertTrue(a.shows("Fajr")); assertNull(Engine.lock())
    }

    @Test fun aMistakenTapOnNewIsUndone() {
        fresh(); val a = main(); a.press("Continue"); a.press("I am new to Islam"); a.press("Back"); a.press("Just pray on time")
        assertEquals(2, p.level); assertEquals("full", p.closing); assertTrue(p.wallahi)
    }

    @Test fun backGoesOneStepAndLeavingResumes() {
        fresh(); val a = main(); a.press("Continue"); a.press("Just pray on time"); assertEquals(Step.PLACE.id, p.setup)
        assertTrue("the same step after leaving", main().shows("Where are you?"))
        a.back(); assertEquals(Step.LEVEL.id, p.setup); a.back(); assertEquals(Step.HELLO.id, p.setup); assertFalse(a.isFinishing); a.back(); assertTrue(a.isFinishing)
    }

    @Test fun theSwitchBringsZawiyaBackOnlyWhileSetupWaits() {
        fresh(); p.setup = Step.SWITCHON.id; p.setupWait = App.now() + SetupGate.WAIT
        val s = Robolectric.buildService(GuardService::class.java).create().get()
        fun started() = shadowOf(phone as Application).nextStartedActivity?.component?.className
        while (started() != null) Unit
        SetupGate.switchedOn(s); assertEquals(MainActivity::class.java.name, started()); assertEquals(0L, p.setupWait)
        SetupGate.switchedOn(s); assertNull("once", started())
        p.setup = "done"; p.setupWait = App.now() + SetupGate.WAIT; SetupGate.switchedOn(s); assertNull("and never later", started())
    }

    @Test fun aSavedCopyDoesNotBringSetupBack() {
        val old = Copy.save()
        fresh(); SetupGate.decide(); p.setup = "done"; assertFalse(p.askOn)
        Copy.bring(old); assertEquals("done", p.setup); assertTrue("the question is on again, as it was for them", p.askOn)
    }

    private fun tour(name: String, tall: Float = 1f) {
        fresh(); allowLocation(); p.lat = ICC.lat; p.lng = ICC.lng; p.level = 1; Engine.timesChanged()
        for (s in Step.entries - Step.DONE) {
            lockOn(s == Step.TRY || s == Step.READY); p.setup = s.id; p.setupEnded = false
            val a = main(); assertEquals(s.id, p.setup); shot(a, "${name}_${"%02d".format(s.ordinal)}_${s.id}", tall)
        }
    }

    @Test fun screens() = tour("setup")
    @Test fun screensInArabic() { App.app.speak(Lang.AR); tour("setup_ar") }
    @Test @Config(fontScale = 2f) fun screensWithLargeText() = tour("setup_big")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 1.3f) fun screensOnASmallPhone() = tour("setup_small")
}
