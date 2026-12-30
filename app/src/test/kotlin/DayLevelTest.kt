import android.app.NotificationManager
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.Explains
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Levels
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.LevelStart
import com.samisalah.zawiya.guard.Notes
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What a level shows: whoever was here keeps everything, and whoever is new sees only their level. */
class DayLevelTest : Phone() {
    private val p get() = App.prefs
    private val nm get() = shadowOf(App.app.getSystemService(NotificationManager::class.java))

    /** Someone on 0.5.3 with a mix: some things turned on, one off, most never touched. */
    private fun old() {
        p.hadBefore = null; p.lockWas = true; p.momentsOn = true; p.standOn = true; p.reelsOff = true; p.nudges = false
        LevelStart.settle(App.app)
    }

    private val mine = listOf("sunnah", "witr", "friday", "ramadan", "wudu", "adhkar", "after", "atmasjid", "dhikr", "stand", "closed", "habits", "quran", "open-time", "sleep")

    @Test fun whatTheyHadStays() {
        old(); assertEquals(true, p.hadBefore)
        // what Zawiya writes down for itself: the level, what's in view, and since when it has seen each habit
        fun theirs() = p.stored.filterKeys { !it.startsWith("level") && it !in setOf("opened", "explained", "offers") }
        val before = theirs()
        val a = main()
        assertTrue("asked once", a.shows("Pick what fits you")); shot(a, "level_pick")
        a.press("Just pray on time"); a.press("Keep going")
        assertEquals(2, p.level)
        assertEquals("no setting of theirs changed", before, theirs())
        assertFalse("nothing is suggested the moment they pick", a.shows("One small step?"))
        assertEquals("all still in view", emptyList<String>(), mine.filter { !p.shows(it) })
        val z = main(MainActivity.ZAWIYA)
        for (door in listOf("Quran", "Adhkar", "Habits")) assertTrue(door, z.shows(door))
        val add = main(MainActivity.ZAWIYA, "addons")
        for (row in listOf("The sunnahs on your day", "Friday extras", "Wudu check", "Dhikr through the day", "Prayer stand", "What stays closed")) assertTrue(row, add.shows(row))
        shot(main(), "level_kept_day", 2.2f)
    }

    @Test fun withoutAPick() {
        old(); val a = main(); a.press("Not now")
        assertEquals(0, p.level); assertEquals(emptyList<String>(), Levels.all.map { it.id }.filter { !p.shows(it) })
        assertFalse("not again straight away", main().shows("Pick what fits you"))
        at("2026-12-29T21:30"); for (x in listOf("asr", "maghrib", "isha")) pray("2026-12-29/$x", "home")
        assertTrue("once more later", main().shows("Pick what fits you"))
        at("2026-12-30T10:00"); pray("2026-12-30/fajr", "home"); assertFalse("and then never", main().shows("Pick what fits you"))
    }

    @Test fun neverOverAPrayer() {
        old(); at("2026-12-29T15:20"); assertFalse(main().shows("Pick what fits you")); assertEquals(0, p.levelAsks)
    }

    @Test fun anOldCopyOnANewPhone() {
        p.lockWas = true; p.momentsOn = true; p.nudges = false
        // a copy as 0.5.3 saved it: nothing about levels, and only the settings someone had touched
        val written = DayLevels.DEFAULTS.keys - "nudges" + "minimums"
        val o = JSONObject(Copy.save()); val prefs = o.getJSONObject("prefs")
        for (k in written + listOf("hadBefore", "level", "opened", "explained", "levelAsks", "levelAskedAt")) prefs.remove(k)
        p.hadBefore = false
        Copy.bring(o.toString())
        assertEquals(true, p.hadBefore); assertEquals(0, p.level); assertFalse(p.nudges)
        assertEquals("today’s defaults are written down", emptyList<String>(), written.filter { it !in p.stored })
        assertEquals(emptyList<String>(), mine.filter { it != "stand" && it != "closed" && it !in p.opened })
        assertTrue(main().shows("Pick what fits you"))
    }

    @Test fun newAtLevelOne() {
        Notes.channels(App.app); p.level = Stage.NEW.n;
        val above = Levels.all.filter { it.level != Stage.NEW && !it.always }.map { it.id }
        assertEquals(emptyList<String>(), above.filter { p.shows(it) })
        val a = main(); shot(a, "level1_day", 1.6f)
        assertTrue(a.shows("Your prayers today")); assertTrue(a.shows("After noon, 4 rakat") || a.shows("Prayed at the masjid") || a.shows("At the masjid"))
        for (no in listOf("Morning adhkar", "Quran reading", "Duha", "sunnah")) assertFalse(no, a.shows(no))
        for ((room, row) in listOf("learn" to "Learn Al-Fatihah", "guide pray" to "Walk me through a prayer", "guide wudu" to "How to make wudu")) assertEquals(row, a.exists(room), a.shows(row))
        val z = main(MainActivity.ZAWIYA)
        val doors = texts(z.window.decorView)   // whole words: the hadith of the day may speak of the Quran
        for (no in listOf("Quran", "Adhkar", "Habits", "Library")) assertFalse(no, no in doors)
        assertTrue(z.shows("More in Zawiya")); shot(z, "level1_zawiya")
        val apps = main(MainActivity.APPS); assertTrue(apps.shows("Days without prayer")); assertFalse(apps.shows("Strict mode")); shot(apps, "level1_apps", 2.2f)

        // a Friday and the day after, beat by beat: only prayer speaks
        val from = t("2027-01-01T00:00")
        for (i in 0 until 48 * 4) {
            App.fixedNow = from + i * 15 * MIN; Beat.run(App.app)
            val said = nm.allNotifications.map { "${it.extras.getString("android.title")} ${it.extras.getString("android.text")}" }
            for (no in listOf("wudu", "adhkar", "Adhkar", "Kahf", "khutbah", "bed", "report")) assertFalse("$no in $said", said.any { no in it })
        }
    }

    /** Nothing on the day touches the side of the screen, in either direction. */
    @Test fun theDayKeepsItsMargin() {
        fun check(where: String, name: String) {
            val a = main(); settle(); val root = a.window.decorView; val v = find(root) { it is TextView && it.text.toString() == name }
            assertTrue("$name is on $where", v != null)
            val at = IntArray(2); v!!.getLocationInWindow(at); val edge = (16 * root.resources.displayMetrics.density).toInt()
            assertTrue("$name on $where starts at ${at[0]}", at[0] >= edge && at[0] + v.width <= root.width - edge)
        }
        for (l in listOf(Lang.EN, Lang.AR)) {
            App.app.speak(l)
            for (n in 1..3) { p.level = n; check("level $n in $l", com.samisalah.zawiya.core.t("More in Zawiya")) }
            p.level = 1; check("level 1 in $l", com.samisalah.zawiya.core.t("Your prayers today"))
        }
    }

    @Test fun levelTwo() {
        p.level = Stage.ON_TIME.n
        val a = main(); shot(a, "level2_day"); assertTrue(a.shows("Your phone closes at")); assertTrue(a.shows("More in Zawiya"))
    }

    @Test fun levelThreeAndTheFirstTime() {
        p.level = Stage.SUNNAH.n; shot(main(), "level3_day", 2.6f)
        p.level = Stage.NEW.n
        val a = main(MainActivity.DAY, "more"); shot(a, "level_more", 3f)
        a.press("Habits"); assertTrue(a.shows(Explains.of("habits")!!.what)); shot(a, "level_explain")
        a.press("Not now"); assertFalse(p.shows("habits"))
        a.press("Habits"); a.press("Turn it on"); assertTrue(p.shows("habits")); assertTrue("it won’t explain again", "habits" in p.explained)
        shot(main(MainActivity.APPS, "level"), "level_row")
    }

    @Test fun arabic() {
        App.app.speak(Lang.AR)
        old(); shot(main(), "ar_level_pick", 1.4f)
        p.level = Stage.NEW.n; p.opened = emptySet(); shot(main(), "ar_level1_day", 1.8f); shot(main(MainActivity.DAY, "more"), "ar_level_more", 3f)
        p.level = Stage.ON_TIME.n; shot(main(), "ar_level2_day", 1.4f)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun largeTextOnASmallPhone() {
        old(); shot(main(), "big_level_pick", 2.6f)
        p.level = Stage.NEW.n; p.opened = emptySet(); shot(main(), "big_level1_day", 3f); shot(main(MainActivity.ZAWIYA), "big_level1_zawiya", 3f)
    }
}
