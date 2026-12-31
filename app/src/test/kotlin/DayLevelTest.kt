import android.app.NotificationManager
import android.widget.TextView
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.App
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import com.samisalah.zawiya.core.Prophetic
import org.robolectric.Robolectric
import java.time.LocalDate
import com.samisalah.zawiya.guard.Heart
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.AtMasjid
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Arrive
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
        // what Zawiya writes down for itself: the level, what's in view, since when it has seen each habit, since when the adhan is called for, and that they need no setup
        fun theirs() = p.stored.filterKeys { !it.startsWith("level") && it !in setOf("opened", "explained", "offers", "callsFrom", "callsBy", "setup") }
        val before = theirs()
        val a = main()
        assertTrue("asked once", a.shows("Pick what fits you")); shot(a, "level_pick")
        a.press("Just pray on time"); a.press("Keep going")
        assertEquals(2, p.level)
        assertTrue("it says where things went", a.shows("That’s it"))
        val away = DayLevels.more(p.level, p.opened, false).size
        assertEquals("the count only when there’s something", away > 0, a.shows("out of the way"))
        if (away > 1) assertTrue("and it’s the real one", a.shows("$away things"))
        shot(a, "level_picked"); a.press("Go to today"); assertFalse(a.shows("That’s it"))
        assertEquals("no setting of theirs changed", before, theirs())
        assertFalse("nothing is suggested the moment they pick", a.shows("One small step?"))
        assertEquals("all still in view", emptyList<String>(), mine.filter { !p.shows(it) })
        for ((room, name) in listOf("shelves" to "Quran", "tree" to "Adhkar")) assertTrue(name, name in texts(main(MainActivity.ZAWIYA, room).window.decorView))
        val folded = main(); folded.goDoor(Door.DAY); folded.press("Calendars and sleep"); assertTrue("Habits", "Habits" in texts(folded.window.decorView))
        val add = main(MainActivity.ZAWIYA, "addons")
        for (row in listOf("The sunnahs on your day", "Friday extras", "Wudu check", "Dhikr through the day", "Prayer stand", "What stays closed")) assertTrue(row, add.shows(row))
        shot(day(), "level_kept_day", 2.2f)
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
        old(); assertTrue("at a free time it does come", main().shows("Pick what fits you")); p.levelAsks = 0
        at("2026-12-29T15:20"); assertFalse(main().shows("Pick what fits you")); assertEquals(0, p.levelAsks)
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
        val a = day(); shot(a, "level1_day", 1.6f)
        assertTrue(a.shows("Your prayers today")); assertTrue(a.shows("Midday, 4 rakat") || a.shows("Prayed at the masjid") || a.shows("At the masjid"))
        for (no in listOf("Morning adhkar", "Quran reading", "Duha", "sunnah")) assertFalse(no, a.shows(no))
        for (row in listOf("Learn Al-Fatihah", "Walk me through a prayer", "How to make wudu", "Zawiya walks you through each one")) assertTrue(row, a.shows(row))
        assertNull("looking at the day opens nothing", a.cover); assertFalse("and answers nothing", p.guideAsked)
        val z = main(MainActivity.ZAWIYA)
        val doors = texts(z.window.decorView)   // whole words: the hadith of the day may speak of the Quran
        for (no in listOf("Quran", "Adhkar", "Habits", "Library")) assertFalse(no, no in doors)
        z.press("Times, adhan and masjid"); assertTrue(z.shows("More in Zawiya")); shot(z, "level1_zawiya")
        val apps = main(MainActivity.APPS); assertTrue(apps.shows("Days without prayer")); apps.press("More, when you want it"); assertFalse(apps.shows("Strict mode")); shot(apps, "level1_apps", 2.2f)

        // a Friday and the day after, beat by beat: only prayer speaks
        val from = t("2027-01-01T00:00")
        for (i in 0 until 48 * 4) {
            App.fixedNow = from + i * 15 * MIN; Beat.run(App.app)
            val said = nm.allNotifications.map { "${it.extras.getString("android.title")} ${it.extras.getString("android.text")}" }
            for (no in listOf("wudu", "adhkar", "Adhkar", "Kahf", "khutbah", "bed", "The day is closing", "report")) assertFalse("$no in $said", said.any { it.contains(no, ignoreCase = true) })
        }
    }

    /** Nothing on the day touches the side of the screen, in either direction. */
    @Test fun theDayKeepsItsMargin() {
        fun check(where: String, name: String) {
            val a = day(); settle(); val root = a.window.decorView; val v = find(root) { it is TextView && it.text.toString() == name }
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
        locking {
            val a = day(); shot(a, "level2_day"); assertTrue(a.shows("Your phone closes at")); assertTrue(a.shows("More in Zawiya"))
            assertTrue("the iqamah is on its row", a.shows("Iqamah"))
        }
    }

    /** The lock switched on and running, as far as anything asking can tell. */
    private fun locking(f: () -> Unit) {
        val me = GuardService::class.java.getDeclaredField("me").apply { isAccessible = true }
        me.set(null, Robolectric.buildService(GuardService::class.java).get())
        try { f() } finally { me.set(null, null) }
    }

    @Test fun theClosingLineOnlyWhenItWill() {
        p.level = Stage.ON_TIME.n
        assertFalse("the lock isn’t on", day().shows("Your phone closes at"))
        locking {
            assertTrue(day().shows("Your phone closes at"))
            p.closing = "remind"; assertFalse("it only reminds", day().shows("Your phone closes at"))
            p.closing = "full"; p.exitUntil = App.now() + 24 * 60 * MIN; assertFalse("held open by the exit", day().shows("Your phone closes at"))
        }
    }

    @Test fun nothingOfTheirsIsAllInViewAtFour() {
        old(); val a = main(); a.press("The full day, built around the Prophet’s ﷺ way"); a.press("Keep going")
        assertTrue(a.shows("That’s it")); assertFalse("nothing is out of the way, so it doesn’t say", a.shows("out of the way"))
    }

    // ---- learning to pray, after they were here a while ----

    private fun lockOn() = android.provider.Settings.Secure.putString(App.app.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "${App.app.packageName}/.guard.GuardService")

    private fun toNew(a: MainActivity) { a.press("I am new to Islam"); a.press("Keep going") }

    @Test fun learningLaterAsksOnceIfItMayOpenByItself() {
        old(); lockOn(); p.level = 2; p.closing = "full"
        val a = main(MainActivity.APPS, "level"); toNew(a)
        assertTrue(a.shows("Open by itself after 10 minutes?")); shot(a, "level_softer"); assertEquals("nothing changes until they say so", "full", p.closing)
        a.press("Keep it as it is"); assertEquals("full", p.closing)
        p.level = 2; val b = main(MainActivity.APPS, "level"); toNew(b); assertFalse("asked once", b.shows("Open by itself after")); assertEquals("full", p.closing)
    }

    @Test fun aYesOpensItAfterTenMinutes() {
        old(); lockOn(); p.level = 2; p.closing = "full"
        val a = main(MainActivity.APPS, "level"); toNew(a); a.press("Yes, open by itself")
        assertEquals("gentle", p.closing); assertEquals(10, p.gentleMin)
        assertTrue("and the page behind says so", a.shows("Opens by itself after 10 minutes"))
    }

    @Test fun nobodyIsAskedForNothing() {
        old(); p.closing = "full"
        p.level = 2; val a = main(MainActivity.APPS, "level"); toNew(a); assertFalse("the lock isn’t on, so it isn’t true", a.shows("Open by itself after")); lockOn()
        p.level = 2; p.closing = "gentle"; val b = main(MainActivity.APPS, "level"); toNew(b); assertFalse("it does already", b.shows("Open by itself after 10 minutes?"))
        p.level = 2; p.closing = "full"; p.strict = true; val c = main(MainActivity.APPS, "level"); toNew(c); assertFalse("strict mode would say no", c.shows("Open by itself after 10 minutes?"))
        assertFalse(p.softAsked)
        p.strict = false; assertTrue("their day asks once it can", main().shows("Open by itself after 10 minutes?")); assertFalse("and not again", main().shows("Open by itself after 10 minutes?"))
    }

    @Test fun someoneWhoStartedOutNewIsNotAskedOnTheirDay() {
        lockOn(); p.hadBefore = false; p.level = 1; p.closing = "full"; assertFalse(main().shows("Open by itself after"))
    }

    @Test fun theOneScreenAsksToo() {
        old(); lockOn(); p.closing = "full"; val a = main(); toNew(a); assertTrue(a.shows("Open by itself after 10 minutes?")); a.press("Keep it as it is"); assertTrue(a.shows("That’s it"))
    }

    // ---- what still reaches them ----

    private fun remindersAfter(stage: Stage) {
        Notes.channels(App.app); old(); LevelStart.pick(App.app, stage)
        fun slot(x: Prayer) = Engine.slots(today).first { it.prayer == x }
        for (id in listOf("after", "friday", "khutbah", "ask", "atmasjid")) assertTrue(id, p.shows(id))
        assertTrue("texting is still asked about", "com.whatsapp" in p.chats)
        at("2026-12-29T15:45"); AtMasjid.seen(App.app, Arrive.Fix("ICC Tempe", 40f, 120, 20f), true)
        assertTrue("the countdown", nm.allNotifications.any { it.extras.getString("android.title") == "Asr iqamah at 4:00 PM" })
        at("2026-12-29T18:00"); Engine.plan(slot(Prayer.MAGHRIB), Plan.HOME); Engine.swore(slot(Prayer.MAGHRIB), false)
        assertEquals("the adhkar after prayer", Prayer.MAGHRIB, AfterPrayer.due()?.slot?.prayer)
        at("2027-01-01T15:26"); assertTrue("Friday’s question", Heart.asks())
    }

    @Test fun anOldUsersRemindersAtLevelOne() = remindersAfter(Stage.NEW)
    @Test fun anOldUsersRemindersAtLevelTwo() = remindersAfter(Stage.ON_TIME)

    // ---- what a yes turns on ----

    /** Two weeks of every prayer at the masjid, with the suggestions named in [no] already turned down. */
    private fun steady(vararg no: String) {
        for (d in 15..28) for (x in listOf("fajr", "dhuhr", "asr", "maghrib", "isha"))
            App.store.putPrayer("2026-12-$d/$x", Rec(Plan.MASJID, doneAt = t("2026-12-${d}T23:00"), how = "mosque"))
        p.offers = no.joinToString("\n") { "said $it 2026-12-01 2 no" }
    }

    @Test fun aYesToGoingQuietStartsNothingElse() {
        shadowOf(App.app.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        p.level = Stage.NEW.n; steady()
        val a = day(); a.press("Yes, go quiet there")
        assertTrue("it says what it does first", a.shows(Explains.of("atmasjid")!!.what)); assertFalse(p.quietOn)
        a.press("Turn it on"); assertTrue(p.quietOn); assertFalse(p.duasOn); assertFalse(p.countOn)
        a.press("Undo"); assertFalse(p.quietOn); assertTrue("as it was stored", p.duasOn && p.countOn); assertFalse(p.shows("atmasjid"))
    }

    @Test fun aHiddenSwitchStartsOnlyItself() {
        p.level = Stage.NEW.n
        val a = main(MainActivity.ZAWIYA, "at-masjid"); a.press("The duas"); a.press("Turn it on")
        assertTrue(p.duasOn); assertFalse("the countdown wasn’t asked for", p.countOn); assertFalse(p.quietOn)
    }

    @Test fun aYesToAfterPrayerAddsOnlyThat() {
        p.level = Stage.ON_TIME.n; steady("add:s-fajr2")
        assertFalse("not while it would bring the other adhkar", day().shows("Adhkar after prayer"))
        p.opened = setOf("adhkar"); p.adhkar = "zawiya"; p.afterOn = false; p.offers = ""; steady("add:s-fajr2")
        val a = day(); a.press("Yes, add it"); assertTrue(p.afterOn); assertEquals("zawiya", p.adhkar); assertTrue("after" in p.opened)
        a.press("Undo"); assertFalse(p.afterOn); assertFalse("after" in p.opened)
    }

    @Test fun aYesToASunnahAddsThatOne() {
        p.level = Stage.ON_TIME.n; p.sunnahOn = false; steady()
        assertFalse("none while the sunnahs are off", day().shows("Two rakat before Fajr"))
        p.sunnahOn = true; p.offers = ""; steady()
        val a = day(); assertTrue(a.shows("Two rakat before Fajr")); a.press("Yes, add it"); assertTrue("s-fajr2" in p.opened); assertFalse("witr" in p.opened)
    }

    // ---- level 3's day ----

    @Test fun levelThreesDay() {
        p.level = Stage.SUNNAH.n
        val a = day(); shot(a, "level3_beside", 2.4f)
        for (x in listOf("Your prayers today", "Iqamah", "Beside them, if you like", "Two rakat before Fajr", "Witr", "Adhkar after prayer", "More in Zawiya")) assertTrue(x, a.shows(x))
        assertFalse(a.shows("Quran reading"))
        // every sunnah of the day is there to tick
        val shape = Engine.shape(today)
        for (x in Prophetic.rows(shape)) assertTrue(x.id, a.shows(com.samisalah.zawiya.core.t(x.title)))
        // and each says which prayer it goes with, since "Two rakat after" alone doesn’t
        val names = texts(a.window.decorView)
        for (b in Prophetic.rows(shape).map { it.band.label }.toSet()) { val i = names.lastIndexOf(b); assertTrue(b, i > names.indexOf("Beside them, if you like")) }
        p.opened = setOf("habits"); assertFalse("habits keep the whole day", day().shows("Beside them, if you like"))
        p.opened = emptySet(); p.hadBefore = true; p.levelAsks = 2; assertFalse("so does having been here before", day().shows("Beside them, if you like"))
    }

    // ---- days without prayer ----

    @Test fun daysWithoutPrayerMeansWhatItSays() {
        p.level = Stage.NEW.n
        for ((tab, room) in listOf(MainActivity.APPS to "rest", MainActivity.ZAWIYA to "addons")) {
            p.restOn = false; at("2026-12-29T15:20")
            val a = main(tab, room); a.press("Days without prayer")
            assertFalse("nothing in the way", a.shows(Explains.of("rest")!!.what))
            assertTrue(a.shows("Nothing changes until you switch on")); assertNotNull("and it’s so", Engine.lock())
            a.press("I’m not praying these days"); assertFalse(a.shows("Nothing changes until")); assertNull(Engine.lock())
            Engine.setRest(false)
        }
    }

    // ---- undo ----

    @Test fun undoLeavesNothingBehind() {
        p.level = Stage.ON_TIME.n; steady()
        fun inView() = Levels.all.map { it.id }.filter { p.shows(it) }
        val was = inView(); val before = p.stored.keys.toSet()
        val a = day(); a.press("Yes, add it"); a.press("Undo")
        for (k in listOf("opened", "explained", "minimums", "minimumsFrom", "adhkar", "sunnahOn", "afterOn", "duasOn", "countOn", "quietOn", "quietAsked")) assertEquals(k, k in before, k in p.stored)
        LevelStart.pick(App.app, Stage.ON_TIME)
        assertEquals("and picking the level again brings nothing extra", was, inView())
    }

    // ---- the first time, from its own page ----

    @Test fun itSaysWhatItDoesBeforeAsking() {
        p.level = Stage.FULL.n
        val a = main(MainActivity.ZAWIYA, "lock-ins"); a.press("Add one"); assertTrue(a.shows(Explains.of("lockins")!!.what)); a.press("Not now")
        val c = main(MainActivity.APPS, "calendars"); c.press("Paste a link"); assertTrue(c.shows(Explains.of("calendars")!!.what))
        p.spots = listOf(Spot("s1", "Gym", 33.4, -111.9))
        val b = main(MainActivity.ZAWIYA, "lock-ins"); b.press("Add one"); assertFalse("they use it already", b.shows(Explains.of("lockins")!!.what))
    }

    @Test fun whatUnloadSendsShows() {
        p.level = Stage.NEW.n
        Engine.fromUnload("""{"zawiya":1,"tasks":[{"id":"u1","t":"Read chapter four"}]}""")
        assertTrue(p.shows("tasks")); assertFalse("the day holds it", day().shows("Your prayers today"))
    }

    @Test fun ramadanIshaAtTheMasjid() {
        p.level = Stage.NEW.n; p.quietOn = true
        val isha = Engine.slots(LocalDate.parse("2027-02-15")).first { it.prayer == Prayer.ISHA }
        App.fixedNow = isha.iqamahs.first() - 5 * MIN; Engine.tripsChanged()
        AtMasjid.seen(App.app, Arrive.Fix("ICC Tempe", 40f, 120, 20f), true)
        val v = AtMasjid.visit!!
        assertFalse(p.shows("ramadan")); assertTrue("Taraweeh fits in it", v.until - v.since > 120 * MIN)
    }

    @Test fun levelThreeAndTheFirstTime() {
        p.level = Stage.SUNNAH.n; shot(day(), "level3_day", 2.6f)
        p.level = Stage.NEW.n
        val a = main(MainActivity.DAY, "more"); shot(a, "level_more", 3f)
        a.press("Habits"); assertTrue(a.shows(Explains.of("habits")!!.what)); shot(a, "level_explain")
        a.press("Not now"); assertFalse(p.shows("habits"))
        a.press("Habits"); a.press("Turn it on"); assertTrue(p.shows("habits")); assertTrue("it won’t explain again", "habits" in p.explained)
        shot(main(MainActivity.APPS, "level"), "level_row")
    }

    @Test fun arabic() {
        App.app.speak(Lang.AR)
        old(); val a = main(); shot(a, "ar_level_pick", 1.4f); a.press(com.samisalah.zawiya.core.t("Keep going")); shot(a, "ar_level_picked"); p.hadBefore = false
        p.level = Stage.NEW.n; p.opened = emptySet(); shot(day(), "ar_level1_day", 1.8f); shot(main(MainActivity.DAY, "more"), "ar_level_more", 3f)
        p.level = Stage.ON_TIME.n; shot(day(), "ar_level2_day", 1.4f)
        p.restore(emptyMap(), listOf("minimums")); p.level = Stage.SUNNAH.n; shot(day(), "ar_level3_day", 2.2f)
    }

    @Test fun farsi() {
        App.app.speak(Lang.FA)
        old(); val a = main(); shot(a, "fa_level_pick", 1.4f); a.press(com.samisalah.zawiya.core.t("Keep going")); shot(a, "fa_level_picked"); p.hadBefore = false
        p.level = Stage.NEW.n; p.opened = emptySet(); shot(day(), "fa_level1_day", 1.8f); shot(main(MainActivity.DAY, "more"), "fa_level_more", 3f)
        p.level = Stage.ON_TIME.n; shot(day(), "fa_level2_day", 1.4f)
        p.restore(emptyMap(), listOf("minimums")); p.level = Stage.SUNNAH.n; shot(day(), "fa_level3_day", 2.2f)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun largeTextOnASmallPhone() {
        old(); shot(main(), "big_level_pick", 2.6f)
        p.level = Stage.NEW.n; p.opened = emptySet(); shot(day(), "big_level1_day", 3f); shot(main(MainActivity.ZAWIYA), "big_level1_zawiya", 3f)
    }
}
