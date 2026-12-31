import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.widget.ScrollView
import android.widget.TextView
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Live
import com.samisalah.zawiya.ui.AskActivity
import android.content.Intent
import android.location.Location
import android.os.Looper
import android.provider.Settings
import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Step
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.SetupGate
import com.samisalah.zawiya.guard.Trial
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.SetupPage
import com.samisalah.zawiya.ui.SetupRoom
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
        // as if counting had been going all day, so only setup's hold keeps Asr from closing
        p.startedAt = t("2026-12-29T00:00")
        val c = open(); val a = c.get(); here(a)
        fun held(step: Step) { assertEquals(step.id, p.setup); assertNull("nothing closes at ${step.id}", Engine.lock()); assertFalse(Engine.gate().locked); assertEquals("nothing of the app behind it", View.GONE, a.scroll.visibility) }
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
            assertEquals(Step.READY.id, p.setup); assertEquals("counting starts here", App.now(), p.countFrom)
            assertTrue(a.shows("Asr is on now. Zawiya starts with Maghrib")); assertNull("the one that's on is left alone", Engine.lock())
            a.press("Go to today"); assertEquals("done", p.setup); assertEquals(View.VISIBLE, a.scroll.visibility); a.go(MainActivity.DAY); settle(); assertTrue(a.shows("Fajr"))
            at("2026-12-29T18:00"); assertNotNull("and the next one closes it", Engine.lock())
        } finally { s.onDestroy() }
    }

    @Test fun someoneWhoWasHereKeepsEverything() {
        val started = p.startedAt; p.closing = "gentle"; p.wallahi = false
        val a = day(); assertEquals("done", p.setup); assertFalse(a.shows("Welcome to Zawiya")); assertTrue(a.shows("Fajr"))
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
        none()
        SetupGate.switchedOn(s); assertEquals(MainActivity::class.java.name, started()); assertEquals(0L, p.setupWait)
        SetupGate.switchedOn(s); assertNull("once", started())
        p.setup = "done"; p.setupWait = App.now() + SetupGate.WAIT; SetupGate.switchedOn(s); assertNull("and never later", started())
    }

    @Test fun aSavedCopyDoesNotBringSetupBack() {
        val old = Copy.save()
        fresh(); SetupGate.decide(); p.setup = "done"; assertFalse(p.askOn)
        Copy.bring(old); assertEquals("done", p.setup); assertTrue("the question is on again, as it was for them", p.askOn)
    }

    private fun started(): String? = shadowOf(phone as Application).nextStartedActivity?.component?.className
    private fun none() { while (started() != null) Unit }
    private fun posted() = shadowOf(phone.getSystemService(NotificationManager::class.java)).allNotifications.map { "${it.extras.getCharSequence("android.title")}" }
    private fun quiet() = phone.getSystemService(NotificationManager::class.java).cancelAll()

    // onServiceConnected: SetupGate.switchedOn(this)
    @Test fun theServiceStartingIsWhatBringsZawiyaBack() {
        fresh(); p.setup = Step.SWITCHON.id; p.setupWait = App.now() + SetupGate.WAIT; lockOn(); none()
        val s = service()
        try { assertEquals(MainActivity::class.java.name, started()) } finally { s.onDestroy() }
    }

    // Closing.beat: || p.settingUp
    @Test fun noReminderWhileSettingUp() {
        fresh(); p.lat = ICC.lat; p.lng = ICC.lng; p.closing = "remind"; p.adhanOn = false; p.setup = Step.ALERTS.id; Engine.timesChanged()
        App.fixedNow = maghrib() + MIN; quiet()
        Closing.beat(phone, App.now()); assertEquals(emptyList<String>(), posted())
        p.setupEnded = true; Closing.beat(phone, App.now()); assertTrue("and the same beat does remind afterwards", posted().isNotEmpty())
    }

    private fun maghrib() = Engine.slots(Engine.date()).first { it.prayer == Prayer.MAGHRIB }.adhan

    // Beat.run: !up on the warning, the wudu question, wind down and the report
    @Test fun onlyTheAdhanSpeaksDuringSetup() {
        fresh(); p.lat = ICC.lat; p.lng = ICC.lng; p.setup = Step.ALERTS.id; p.adhanOn = false; Engine.timesChanged()
        fun held(at: Long, title: String) {
            App.fixedNow = at; p.setupEnded = false; p.wuduAt = 0L; quiet(); Beat.run(phone)
            assertFalse("$title during setup", posted().any { it.startsWith(title) })
            p.setupEnded = true; p.wuduAt = 0L; Beat.run(phone); assertTrue("$title afterwards, in ${posted()}", posted().any { it.startsWith(title) })
        }
        val bed = Engine.shape(Engine.date()).bed
        held(t("2026-12-29T16:00"), "Do you have wudu?")
        held(maghrib() - 5 * MIN, "Maghrib is at")
        held(bed - 20 * MIN, "The day is closing")
        held(t("2026-12-29T22:05"), "Today’s report is ready")
    }

    // Beat.run: unfinished()
    @Test fun leftHalfWayItSaysSoOnceTheNextDay() {
        fresh(); val a = main(); a.press("Continue")
        val told = "Finish setting up"
        at("2026-12-29T20:00"); quiet(); Beat.run(phone); assertFalse("not the same day", told in posted())
        at("2026-12-30T15:00"); Beat.run(phone); assertTrue(told in posted())
        quiet(); at("2026-12-31T15:00"); Beat.run(phone); assertFalse("once", told in posted())
        assertEquals("and setup never ends by itself", Step.LEVEL.id, p.setup); assertNull(Engine.lock())
    }

    // SetupPage.turnOn: p.setupEnded = false
    @Test fun turningItOnFromTheLastScreenHoldsAgain() {
        at("2026-12-29T16:00"); fresh(); p.lat = ICC.lat; p.lng = ICC.lng; Engine.timesChanged(); p.setup = Step.WHY.id
        val a = main(); a.press("Not now"); assertTrue(p.setupEnded)
        at("2026-12-29T18:30"); assertNotNull(Engine.lock())
        a.press("Turn it on"); assertEquals(Step.WHY.id, p.setup); assertNull("held while they're at the switch", Engine.lock())
        p.setupWait = App.now() + SetupGate.WAIT; lockOn(); none()
        val s = service()
        try {
            assertEquals("and it brings them back", MainActivity::class.java.name, started())
        } finally { s.onDestroy() }
    }

    // Closing.on: Setup.firstClose
    @Test fun theFirstTimeEverItStartsWithTheNextPrayer() {
        at("2026-12-29T16:00"); fresh(); p.lat = ICC.lat; p.lng = ICC.lng; Engine.timesChanged()
        p.setup = "done"; SetupGate.ended(); val began = p.startedAt
        at("2027-01-02T18:30"); assertNotNull("Maghrib would close it", Engine.lock())
        lockOn(); Closing.on(); assertNull("the first time, that one is left alone", Engine.lock()); assertEquals("and the days before are still theirs", began, p.startedAt)
        at("2027-01-03T06:30"); assertNotNull("the next one closes", Engine.lock())
        val from = p.closeFrom; lockOn(false); lockOn(); Closing.on()
        assertEquals("off and on again skips nothing", from, p.closeFrom); assertNotNull(Engine.lock())
    }

    // Closing.on: someone who never had a setup
    @Test fun turningTheLockOnChangesNothingForSomeoneWhoWasHere() {
        p.setup = "done"; lockOn(); Closing.on()
        assertEquals(0L, p.closeFrom); assertEquals(p.startedAt, p.countFrom)
    }

    // SetupPage.brought, and MainActivity's 16
    @Test fun aSavedCopyOnHelloGoesOnToTheSwitch() {
        p.closing = "gentle"; val kept = Copy.save()
        fresh(); val a = main(); assertTrue(a.shows("I have a saved copy"))
        a.setup.brought("{\"zawiyaCopy\":1,\"data\":{}}"); settle()
        assertEquals("a broken one stays on hello", Step.HELLO.id, p.setup); assertTrue(a.shows("That isn’t a Zawiya copy."))
        a.setup.brought(kept); settle()
        assertEquals(Step.WHY.id, p.setup); assertEquals("gentle", p.closing); assertNull(Engine.lock())
    }

    // Trial.seen, and a.each in SetupPage.render
    @Test fun aTestCutShortDoesNotCount() {
        fresh(); p.lat = ICC.lat; p.lng = ICC.lng; Engine.timesChanged(); lockOn(); p.setup = Step.TRY.id
        val s = service()
        try {
            val a = main(); a.press("Close my phone for 10 seconds"); assertTrue(Trial.on)
            Trial.look(true); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            assertEquals(Step.TRY.id, p.setup); assertTrue(a.shows("The test was cut short.")); assertTrue(a.shows("Go on"))
            a.press("Try again"); assertTrue(Trial.on)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(12)); assertEquals(Step.READY.id, p.setup)
        } finally { s.onDestroy() }
    }

    // GuardService.doing: !askOn
    @Test fun openingAFeedAsksNothingWhileTheQuestionIsOff() {
        p.setup = "done"; p.askOn = false; val s = service()
        try {
            GuardService::class.java.getDeclaredField("app").apply { isAccessible = true }.set(s, "com.instagram.android"); Engine.live = null
            none(); s.check(); assertNull(started())
            p.askOn = true; s.check(); assertEquals(AskActivity::class.java.name, started())
        } finally { s.onDestroy() }
    }

    // GuardService.onAccessibilityEvent: askOn on the scroll flicks
    @Test fun scrollingAsksNothingWhileTheQuestionIsOff() {
        p.setup = "done"; val s = service(); val app = "com.instagram.android"
        try {
            var now = App.now()
            fun flicks() = repeat(30) {
                now += 1000; App.fixedNow = now
                s.onAccessibilityEvent(AccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply { packageName = app })
            }
            Engine.live = Live(1, Kind.entries.first { it != Kind.SCROLL }, null, app, 0)
            p.askOn = false; none(); flicks(); assertNull(started())
            p.askOn = true; flicks(); assertEquals(AskActivity::class.java.name, started())
        } finally { s.onDestroy() }
    }

    /** What someone sees before touching anything has to hold [v] whole. */
    private fun whole(a: MainActivity, v: View) {
        val scroll = find(a.window.decorView) { it is ScrollView && it !== a.scroll } as ScrollView
        val r = Rect(); v.getDrawingRect(r); scroll.offsetDescendantRectToMyCoords(v, r)
        assertTrue("${r.bottom} is below ${scroll.height}", r.bottom <= scroll.height)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 1.3f) fun aSmallPhoneShowsAllFiveTimesAndTheDots() {
        fresh(); p.lat = ICC.lat; p.lng = ICC.lng; p.level = 1; Engine.timesChanged()
        p.setup = Step.TIMES.id; val times = main(); shot(times, "setup_small_five")
        whole(times, find(times.window.decorView) { (it as? TextView)?.text?.toString() == "Isha" }!!)
        p.setup = Step.HELD.id; val held = main(); shot(held, "setup_small_dots")
        whole(held, find(held.window.decorView) { it.contentDescription == "The three dots are at the top of the page." }!!)
    }

    /** The sun and the masjid stand in the room that's left, and give way when there isn't any. */
    @Test fun theSkyGivesWayFirst() {
        fresh(); p.lat = ICC.lat; p.lng = ICC.lng; Engine.timesChanged()
        fun room(s: Step): SetupRoom { p.setup = s.id; p.setupEnded = false; val a = main(); settle(); return find(a.window.decorView) { it is SetupRoom } as SetupRoom }
        assertTrue("on the welcome", room(Step.HELLO).scene)
        p.level = 1; assertFalse("not behind a page full of words", room(Step.METHOD).scene)
    }

    /** A copy made when there was a choice of light or dark still comes back. */
    @Test fun aCopyWithTheOldLookComesBack() {
        p.look = "dark"; val kept = Copy.save()
        fresh(); val a = main(); a.setup.brought(kept); settle()
        assertFalse(a.shows("That isn’t a Zawiya copy.")); assertEquals("dark", p.look)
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
    @Test fun screensInUrdu() { App.app.speak(Lang.UR); tour("setup_ur") }
    @Test fun screensInTurkish() { App.app.speak(Lang.TR); tour("setup_tr") }
    @Test fun screensInSpanish() { App.app.speak(Lang.ES); tour("setup_es") }
    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi", fontScale = 2f) fun screensAtTheNarrowest() = tour("setup_320")
    @Test @Config(qualifiers = "w411dp-h914dp-420dpi") fun screensOnATallPhone() = tour("setup_411")
    @Test fun screensInFarsi() { App.app.speak(Lang.FA); tour("setup_fa") }
    @Test @Config(fontScale = 2f) fun screensWithLargeText() = tour("setup_big")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 1.3f) fun screensOnASmallPhone() = tour("setup_small")
    @Test @Config(qualifiers = "w800dp-h360dp-land-320dpi", fontScale = 1.5f) fun screensSideways() = tour("setup_side")
    @Test @Config(qualifiers = "w411dp-h420dp-notlong-420dpi", fontScale = 1.5f) fun screensInSplitScreen() = tour("setup_split")
}
