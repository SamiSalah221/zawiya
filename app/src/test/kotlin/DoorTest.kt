import android.view.View
import android.view.ViewGroup
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Behind
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.inView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** The pages behind the three doors: what they show, that nothing behind them is lost at any level, and the way back. */
class DoorTest : Phone() {
    private val p get() = App.prefs
    private val folds = mapOf(Door.PRAY to "Times, adhan and", Door.DAY to "Calendars and sleep", Door.PHONE to "Language, text size and more")

    private fun tasks() {
        App.store.putTask(Task("t1", "Return the library books", 30, today, 1, made = App.now()))
        App.store.putTask(Task("t2", "Buy dates for Friday", 20, today, 2, made = App.now()))
    }

    private fun door(d: Door): MainActivity = main().also { it.goDoor(d); settle() }
    private fun unfold(a: MainActivity, d: Door) { a.foldsOpen.add(d); a.draw(); settle() }

    /** Every door, shut and open, with a picture of each. */
    private fun pictures(name: String, tall: Float = 1.4f) {
        for ((app, s) in mapOf("com.instagram.android" to 2460, "com.google.android.youtube" to 1500, "com.whatsapp" to 1500, "com.android.chrome" to 600)) App.store.addUsed(App.now().let(Engine::date).toString(), app, s)
        locking {
            for (d in Door.entries) {
                val a = door(d); shot(a, "door_${d.id}_$name", tall)
                unfold(a, d); shot(a, "door_${d.id}_${name}_open", tall + .8f)
            }
        }
    }

    @Test fun byDay() { p.look = "light"; tasks(); pictures("day") }
    @Test fun byNight() { p.look = "dark"; tasks(); at("2026-12-29T20:00"); pictures("night") }
    @Test fun level1() { p.level = 1; pictures("level1") }
    @Test fun level2() { p.level = 2; tasks(); pictures("level2") }
    @Test fun level3() { p.level = 3; tasks(); pictures("level3") }
    @Test fun level4() { p.level = 4; tasks(); pictures("level4") }
    @Test fun withoutPrayer() {
        p.restOn = true; Engine.setRest(true); pictures("rest")
        val a = door(Door.PRAY); assertTrue(a.shows("Not praying these days")); a.press("I’m praying again"); assertFalse(Engine.resting)
    }
    @Test @Config(fontScale = 2f) fun onVeryLargeText() { tasks(); pictures("large", 2.4f) }
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi") fun onASmallPhone() { tasks(); pictures("small", 1.8f) }
    @Test fun inArabic() { App.app.speak(Lang.AR); tasks(); pictures("ar") }
    @Test fun inUrdu() { App.app.speak(Lang.UR); tasks(); pictures("ur") }

    @Test fun theShortPages() {
        for (room in listOf("shelves", "tree", "fountain", "usage", "apps")) shot(main(MainActivity.DAY, room), "door_page_$room", 1.4f)
    }

    /** The rooms a page leads to in one tap, by the names its rows carry. */
    private fun rooms(v: View): List<String> = (listOfNotNull((v.tag as? String)?.takeIf { Doors.of(it) != null }) +
        ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { rooms(g.getChildAt(it)) } } ?: emptyList()))

    @Test fun everyPageIsBehindItsDoorAtEveryLevel() {
        p.makeUps = true
        val short = listOf("shelves", "tree", "fountain")
        for (level in 0..4) for (rest in listOf(false, true)) {
            p.level = level; p.restOn = rest; Engine.setRest(rest)
            val a = main()
            for (d in Door.entries) {
                a.goDoor(d); unfold(a, d)
                val here = LinkedHashSet(rooms(a.scroll))
                for (x in short) if (x in here) { a.into(x); here += rooms(a.scroll).filter { it != x }; a.back(); settle() }
                // what only shows once there’s something behind it
                val waiting = listOfNotNull("makeups".takeIf { !Engine.makeUpsOn() })
                val want = Behind.of(d).filter { inView(it) && it !in waiting && it != "more" && !(it == "khutbah" && !p.fridayOn && p.khutbahs.isEmpty()) }
                    .filter { x -> x !in short || (when (x) { "shelves" -> (Behind.shelves - "learn"); "tree" -> Behind.tree; else -> Behind.fountain }).any(::inView) }
                assertEquals("level $level, rest $rest, ${d.id}: not there", emptyList<String>(), want.filter { it !in here })
                assertEquals("level $level, rest $rest, ${d.id}: out of view and still there", emptyList<String>(), here.filter { !inView(it) && it != "more" })
                if (DayLevels.more(p.level, p.opened, p.unloadAt != 0L).isNotEmpty()) assertTrue("level $level, ${d.id}: one row for the rest", "more" in here)
            }
        }
    }

    @Test fun backGoesWhereItCameFromAndTheFoldStaysOpen() {
        val a = door(Door.PRAY); a.press("Library"); assertEquals("shelves", a.top); a.press("Quran"); assertEquals("quran", a.top)
        a.back(); settle(); assertEquals("shelves", a.top); a.back(); settle(); assertNull(a.top); assertEquals(Door.PRAY, a.door)
        a.press("Times, adhan and"); a.press("Prayer times"); a.back(); settle(); assertTrue("still open", a.shows("What he recited"))
        a.back(); settle(); assertNull(a.door)
        a.goDoor(Door.PRAY); settle(); assertFalse("shut again from home", a.shows("What he recited"))
    }

    @Test fun withTwoDoors() {
        p.level = 1
        val a = door(Door.PHONE); a.press("More, when you want it"); a.press("My day, for tasks"); assertEquals(Door.DAY, a.door)
        a.back(); settle(); assertEquals("back where it came from", Door.PHONE, a.door); a.back(); settle(); assertNull(a.door)
        a.goDoor(Door.PRAY); settle(); a.press("Times, adhan and"); a.press("Travel"); assertEquals("travel is with the prayers", "day", a.top)
        a.back(); settle(); assertEquals(Door.PRAY, a.door)
        p.restOn = true; Engine.setRest(true); a.goDoor(Door.PHONE); settle()
        assertFalse("nobody beside them reads that it’s on", a.shows("Days without prayer. On"))
    }

    @Test fun theLineAtTheTopOfMyPhone() {
        assertTrue("it says so when it can’t close", door(Door.PHONE).shows("The prayer lock is off"))
        locking { assertTrue("and until when it’s open", door(Door.PHONE).shows("Open until 3:11 PM")) }
    }

    @Test fun everyFoldOpensAndShuts() {
        for ((d, name) in folds) {
            val a = door(d); val shut = rooms(a.scroll).size
            a.press(name); assertTrue("${d.id} opens", rooms(a.scroll).size > shut)
            a.press(name); assertEquals("${d.id} shuts", shut, rooms(a.scroll).size)
        }
    }

    @Test fun theWholeDayIsOneTapAway() {
        tasks(); val a = door(Door.DAY); a.press("See the whole day"); assertEquals("whole", a.top); assertTrue(a.shows("Fajr"))
        a.back(); settle(); assertNull(a.top); assertEquals(Door.DAY, a.door)
    }

    @Test fun aDoubleTapOnMyDayTicksOneThing() {
        tasks(); val a = door(Door.DAY)
        fun done() = App.store.kept(today.toString()).size + (2 - App.store.tasks().size)
        val before = done()
        assertTrue(tap(a.window.decorView, "Done: ")); tap(a.window.decorView, "Done: ")
        assertEquals("the second tap is let go", before + 1, done())
    }

    @Test fun lastNightsIshaHasItsOwnLine() {
        for (x in listOf("asr", "maghrib")) pray("2026-12-29/$x"); at("2026-12-30T04:00")
        val a = door(Door.PRAY); shot(a, "door_pray_before_fajr"); assertTrue(a.shows("Isha"))
    }
}
