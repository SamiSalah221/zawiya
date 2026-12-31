
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.PowerManager
import android.view.View
import android.view.ViewGroup
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.Home
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.data.Link
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Calls
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.Courtyard
import com.samisalah.zawiya.ui.FrontCards
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The first screen: what it shows at each time of the day, how little there is to tap, and that nothing behind it was lost. */
class HomeTest : Phone() {
    private val p get() = App.prefs

    private fun tasks() {
        App.store.putTask(Task("t1", "Return the library books", 30, today, 1, made = App.now()))
        App.store.putTask(Task("t2", "Buy dates for Friday", 20, today, 2, made = App.now()))
    }

    /** Everything the phone could ask for is given, so nothing about setting up stands in front. Set the level first. */
    private fun clear() {
        val app = RuntimeEnvironment.getApplication()
        android.provider.Settings.Secure.putString(app.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "${app.packageName}/.guard.GuardService")
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
        shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
        // a calendar is asked for only where calendars are in view
        if (p.shows("calendars")) { p.links = listOf(Link("c", "https://example.com/c.ics", "Classes", true, App.now())); Calendars.forget(); Engine.tripsChanged() }
        val a = main(); assertEquals("still left to do", emptyList<String>(), a.todo().map { it.title })
    }

    private fun tappable(v: View): List<View> = if (v.visibility != View.VISIBLE) emptyList() else
        (if (v.isClickable) listOf(v) else emptyList()) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { tappable(g.getChildAt(it)) } } ?: emptyList())

    /** Three doors, one card, the other two behind one line, and the box. */
    private fun few(a: Activity, at: String) {
        val all = tappable((a as MainActivity).scroll)
        assertTrue("$at: ${all.size} things to tap, ${all.map { it.contentDescription ?: (it as? android.widget.TextView)?.text }}", all.size <= 6)
    }

    /** The clock jumps in these, so an adhan can look late. That was looked at already, except where the warning is what's shown. */
    private fun home(name: String, tall: Float = 1f): MainActivity = Calls.notice(App.now()).let { Calls.seen(); main() }.also { shot(it, "home_$name", tall); few(it, name) }

    @Test fun theDay() {
        clear(); tasks()
        val a = home("day")
        assertTrue("it says which prayer it goes with", a.shows("Dhuhr sunnah")); assertTrue(a.shows("Four before, two after"))
        assertTrue(a.shows("Find or add")); assertTrue(a.shows("My day")); assertTrue(a.shows("Pray")); assertTrue(a.shows("My phone"))
    }

    @Test fun theOtherTwo() {
        clear(); tasks()
        val a = main(); a.press("And "); shot(a, "home_list"); assertTrue(a.shows("Just the first one"))
        a.press("Just the first one"); assertFalse(a.shows("Just the first one"))
    }

    @Test fun atDusk() {
        clear(); tasks(); pray("2026-12-29/asr"); at("2026-12-29T17:30"); pray("2026-12-29/maghrib"); at("2026-12-29T18:10"); home("dusk")
    }

    @Test fun atNight() {
        clear(); tasks(); for (x in listOf("asr", "maghrib", "isha")) pray("2026-12-29/$x")
        at("2026-12-29T22:00"); home("night")
    }

    @Test fun nothingLeft() { p.level = 2; clear(); for (x in listOf("asr", "maghrib", "isha")) pray("2026-12-29/$x"); at("2026-12-29T22:00"); assertTrue(home("nothing_left").shows("Sleep well")) }

    @Test fun onFriday() { at("2027-01-01T10:00"); pray("2027-01-01/fajr"); clear(); tasks(); home("friday") }

    @Test fun inRamadan() { p.startedAt = t("2027-02-20T00:00"); at("2027-02-20T14:00"); Engine.timesChanged(); clear(); tasks(); home("ramadan") }

    @Test fun travelling() { clear(); tasks(); p.travel = "on"; Engine.timesChanged(); val a = home("travel"); if (!a.shows("You’re travelling")) a.press("And "); assertTrue(a.shows("You’re travelling")) }

    @Test fun aWarningStaysThere() {
        val a = home("warning")
        assertTrue(a.shows("Finish setting up"))
        assertFalse("a warning is opened, never ticked", a.shows("Done: Finish setting up"))
        a.press("Finish setting up"); a.back(); settle(); assertTrue(a.shows("Finish setting up"))
    }

    @Test fun aDayWithoutPrayer() {
        clear(); tasks(); p.restOn = true; Engine.setRest(true)
        val a = home("rest"); assertFalse("it says nothing about why", a.shows("Not praying these days"))
        assertTrue("and the day page still has the way back", day().shows("I’m praying again"))
    }

    @Test fun level1() {
        p.level = 1; clear(); val a = home("level1"); assertFalse("two doors", a.shows("My day")); assertTrue(a.shows("Learn Al-Fatihah"))
        a.goDoor(Door.PRAY); a.press("Times, adhan and masjid"); assertTrue("the day of prayers is in here", a.shows("Your prayers today"))
    }
    @Test fun level2() { p.level = 2; clear(); tasks(); home("level2") }
    @Test fun level3() { p.level = 3; clear(); tasks(); home("level3") }
    @Test fun level4() { p.level = 4; clear(); tasks(); home("level4") }

    @Test fun aPrayerThatIsInAndNotLogged() {
        clear(); tasks(); at("2026-12-29T16:20"); val a = home("due"); assertTrue(a.shows("Asr")); assertFalse(a.shows("Finish setting up"))
        assertNull("looking marks nothing", App.store.prayers("2026-12-29")["2026-12-29/asr"]?.doneAt)
    }

    @Test @Config(fontScale = 2f) fun onVeryLargeText() { clear(); tasks(); home("large", 1.6f); val a = home("large_window")
        val names = listOf("My day", "Pray", "My phone").map { n -> tappable(a.scroll).first { (it as? android.widget.TextView)?.text?.toString() == n } }
        val at = names.map { v -> IntArray(2).also { v.getLocationOnScreen(it) }[0] }
        assertEquals("each name under its own door", at.sorted(), at)
    }
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun onASmallPhone() { clear(); tasks(); home("small") }

    @Test fun inOtherLanguages() {
        clear(); tasks()
        for (l in listOf(Lang.AR, Lang.UR, Lang.FA, Lang.TR)) { App.app.speak(l); home(l.id) }
    }

    /** With the path up, each line on the sky is one line, inside the path and over the dome, whatever it says. */
    private fun theSky(a: MainActivity, what: String) {
        val y = find(a.window.decorView) { it is Courtyard } as Courtyard
        val f = y.placed; if (!f.full) return
        val dp = a.resources.displayMetrics.density
        assertEquals("$what: ${y.big.text}", y.big.text.toString().split('\n').size, y.big.lineCount); assertEquals("$what: ${y.quiet.text}", 1, y.quiet.lineCount)
        var at = f.words * dp
        for (i in 0 until y.big.lineCount) {
            val tall = y.big.layout.getLineBottom(i) - y.big.layout.getLineTop(i)
            assertTrue("$what: inside the path, ${y.big.text}", y.big.layout.getLineMax(i) <= 2 * Home.inside(y.across / dp, f.top, (at + .15f * tall) / dp) * dp + 2 * dp)
            at += tall
        }
        assertTrue("$what: over the dome", (at + 4 * dp + y.quiet.height) / dp <= Home.dome(y.across / dp, f.top) + 2)
    }

    @Test fun theWordsOnTheSkyStayInTheirPlace() {
        clear()
        // counting, a prayer that is due, the iqamah coming, and Friday before Jumu’ah
        for (l in listOf(Lang.EN, Lang.AR, Lang.TR, Lang.ES, Lang.UR, Lang.FA)) {
            App.app.speak(l)
            for (moment in listOf("2026-12-29T14:00", "2026-12-29T15:45", "2026-12-29T16:20", "2027-01-01T11:00")) {
                at(moment); Engine.timesChanged()
                val a = main(); shot(a, "home_sky_${l.id}_${moment.takeLast(5).replace(":", "")}"); theSky(a, "${l.id} $moment")
                if (l == Lang.EN && moment.endsWith("14:00")) assertTrue("the path is there", (find(a.window.decorView) { it is Courtyard } as Courtyard).placed.full)
            }
        }
    }

    @Test fun morningThingsDoNotWaitInTheAfternoon() {
        p.level = 4; clear()
        val a = day(); val cards = FrontCards(a).gather(today, App.now())
        assertFalse(cards.any { it.thing.id == "item adhkar-am" })
    }

    @Test fun whatIsTickedLeavesTheFront() {
        p.level = 4; clear(); tasks()
        val a = day()
        fun gather() = FrontCards(a).gather(today, App.now())
        val c = gather().first { it.thing.id == "task t1" || it.thing.id == "task t2" }
        c.tick!!(); settle()
        assertFalse("ticked, so it’s gone", gather().any { it.thing.id == c.thing.id })
    }

    private fun from(tab: String?, room: String?): MainActivity = Robolectric.buildActivity(MainActivity::class.java,
        Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).apply { tab?.let { putExtra("tab", it) }; room?.let { putExtra("room", it) } }).setup().get().also { settle() }

    @Test fun everyPageGoesBackToItsDoorAndThenHome() {
        var opened = 0
        for (r in Doors.rooms) {
            val a = from(MainActivity.DAY, r.id)
            if (a.top != r.id) continue
            opened++
            a.back(); settle(); assertEquals("${r.id} goes back to its door", r.door, a.door); assertNull(a.top)
            a.back(); settle(); assertNull("and then home from ${r.id}", a.door)
        }
        assertTrue("only $opened pages opened", opened >= 25)
    }

    @Test fun theOldNamesStillLead() {
        assertNull(from(MainActivity.DAY, null).door)
        assertEquals(Door.PRAY, from(MainActivity.ZAWIYA, null).door)
        assertEquals(Door.PHONE, from(MainActivity.PHONE, null).door)
        val a = from(MainActivity.APPS, null); assertEquals(Door.PHONE, a.door); assertNull(a.top)
    }

    @Test @Config(qualifiers = "w915dp-h412dp-land-xhdpi") fun inLandscape() { clear(); tasks(); home("landscape") }
    @Test @Config(qualifiers = "w840dp-h900dp-xhdpi") fun inAWideWindow() { clear(); tasks(); home("wide") }

    private fun circle(a: MainActivity) = assertTrue(tap(a.window.decorView, "Done: "))

    @Test fun aDoubleTapTicksOneThing() {
        p.level = 4; clear(); tasks(); at("2026-12-29T14:00")
        val a = main(); if (!texts(a.window.decorView).any { it.startsWith("Done: ") }) a.press("And ")
        settle(); settle()
        val before = App.store.kept(today.toString()).size + (2 - App.store.tasks().size)
        circle(a); if (texts(a.window.decorView).any { it.startsWith("Done: ") }) circle(a)
        assertEquals("the second tap is let go", before + 1, App.store.kept(today.toString()).size + (2 - App.store.tasks().size))
    }

    @Test fun backFromThePrayersGoesToPray() {
        p.level = 1
        val a = main(); a.press("Pray"); a.press("Times, adhan and masjid"); a.press("Your prayers today"); assertEquals("whole", a.top)
        a.back(); settle(); assertEquals(Door.PRAY, a.door); assertNull(a.top)
        a.back(); settle(); assertNull(a.door)
    }

    @Test fun lastNightsIshaIsStillThereBeforeFajr() {
        clear(); for (x in listOf("asr", "maghrib")) pray("2026-12-29/$x"); at("2026-12-30T04:00")
        val a = home("before_fajr"); assertTrue(a.shows("Isha"))
    }
}
