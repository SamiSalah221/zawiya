import android.database.sqlite.SQLiteDatabase
import android.view.View
import android.widget.EditText
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.data.Store
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate
import org.robolectric.annotation.Config

/** The Phone tab, the Apps tab and the plus. */
class PlusPhoneTest : Phone() {
    private fun used() = listOf(0 to 300, 1 to 900, 3 to 1500, 4 to 2400, 5 to 120, 6 to 3000, 7 to 600).forEach { (part, secs) -> App.store.addPart("2026-12-29", part, secs, secs / 3) }
    private fun MainActivity.view(tag: String): View? = find(window.decorView) { it.tag == tag }
    private fun sheet(a: MainActivity, name: String) { shot(a, name, 1f) }

    @Test fun thePhoneByPrayer() {
        used()
        locking {
            val a = main(MainActivity.PHONE); shot(a, "plus_phone", 1.4f)
            // the morning is Fajr’s, noon is Dhuhr’s and the late hours are Isha’s
            assertTrue(a.view("used-fajr")!!.contentDescription.toString(), a.view("used-fajr")!!.contentDescription.contains("20 min"))
            assertTrue(a.view("used-isha")!!.contentDescription.toString(), a.view("used-isha")!!.contentDescription.contains("1 h"))
            assertNull(a.view("not-counted"))
            a.press("Who you texted, and your apps"); shot(a, "plus_phone_more", 1.6f)
            assertEquals("usage more 2026-12-29", a.top); a.back(); settle()
            assertTrue(a.view("tab:${MainActivity.PHONE}")!!.isSelected)
        }
    }

    @Test fun thePhoneWithNothingCounting() {
        val a = main(MainActivity.PHONE); shot(a, "plus_phone_off")
        assertNotNull(a.view("not-counted")); assertTrue(a.shows("Turn on the prayer lock"))
    }

    @Test fun theAppsInFiveColors() {
        App.prefs.level = 4
        shot(main(MainActivity.APPS), "plus_apps", 2.6f)
    }

    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi", fontScale = 2f) fun onASmallPhoneWithTheLargestText() {
        used(); App.prefs.level = 4
        shot(main(MainActivity.PHONE), "plus_small_phone", 2.6f); shot(main(MainActivity.APPS), "plus_small_apps", 5f)
        val a = main(); a.press("Add"); sheet(a, "plus_small_add")
    }

    @Test fun aSunPutsItOnThatPrayer() {
        at("2026-12-29T09:00")
        val a = main(); a.press("Add"); sheet(a, "plus_add")
        assertTrue("nothing is picked for them", listOf("fajr", "dhuhr", "asr", "maghrib", "isha").none { a.view("sun-$it")?.isSelected == true })
        a.type("Call the print shop"); a.view("sun-asr")?.performClick()
        a.press("Put it on Asr")
        App.store.tasks().single().let { assertEquals("asr", it.part); assertEquals(today, it.partDay); assertNull("a sun is no deadline", it.due) }
    }

    @Test fun addToAPartLightsItsSun() {
        at("2026-12-29T09:00")
        val a = main(); a.tasks.add("maghrib"); settle(); sheet(a, "plus_add_maghrib")
        assertTrue(a.view("sun-maghrib")!!.isSelected)
    }

    @Test fun withNoSunItIsForToday() {
        val a = main(); a.press("Add"); a.type("Read about wudu"); a.press("Put it on my day")
        App.store.tasks().single().let { assertNull(it.part); assertEquals(today, it.partDay); assertNull("they picked no date", it.due) }
    }

    @Test fun anyTimeKeepsItOffToday() {
        val a = main(); a.press("Add"); a.type("Read about wudu"); a.press("More"); a.press("Any time"); a.press("Keep it for later")
        App.store.tasks().single().let { assertNull(it.due); assertNull(it.partDay) }
    }

    @Test fun aSunOnAndOffLeavesNoDeadline() {
        App.store.putTask(Task("e", "Essay", 30, null, partDay = today))
        val a = main(); a.tasks.edit(App.store.tasks().single()); settle(); a.view("sun-asr")?.performClick(); settle(); a.view("sun-asr")?.performClick(); a.press("Save")
        App.store.tasks().single().let { assertNull(it.part); assertEquals(today, it.partDay); assertNull(it.due) }
    }

    @Test fun anyTimeStaysOffHoweverMuchItMatters() {
        at("2026-12-29T09:00")
        val a = main(); a.press("Add"); a.type("Read about wudu"); a.press("More"); a.press("Any time"); a.press("A lot"); a.press("Keep it for later")
        App.store.tasks().single().let { assertEquals(Task.ANY_TIME, it.part); assertNull(it.due); assertTrue(Engine.planDay(today).entries.none { e -> e.task?.id == it.id }) }
    }

    @Test fun takingASunOffKeepsItsDay() {
        at("2026-12-29T09:00")
        App.store.putTask(Task("e", "Essay", 30, null, part = "asr", partDay = today.plusDays(3)))
        val a = main(); a.tasks.edit(App.store.tasks().single()); settle(); a.view("sun-asr")?.performClick(); settle(); sheet(a, "plus_sun_off")
        assertTrue(a.shows("waits for")); a.press("Save")
        App.store.tasks().single().let { assertNull(it.part); assertEquals(today.plusDays(3), it.partDay); assertNull(it.due) }
    }

    @Test fun aDayPillWithASunSetsOnlyItsDay() {
        at("2026-12-29T09:00")
        val a = main(); a.press("Add"); a.type("Stretch"); a.view("sun-asr")?.performClick(); settle(); a.press("More"); a.press("Tomorrow")
        a.view("put")!!.performClick()
        App.store.tasks().single().let { assertEquals("asr", it.part); assertEquals(today.plusDays(1), it.partDay); assertNull(it.due) }
    }

    @Test fun aSunThatWentByStaysWithItThroughARename() {
        App.store.putTask(Task("e", "Essay", 30, null, part = "asr", partDay = today.minusDays(2)))
        val a = main(); a.tasks.edit(App.store.tasks().single()); settle(); a.press("Save")
        App.store.tasks().single().let { assertEquals("asr", it.part); assertEquals(today.minusDays(2), it.partDay); assertNull(it.due) }
    }

    @Test fun aPassedPartMeansTomorrow() {
        val a = main(); a.press("Add"); a.type("Stretch"); a.view("sun-fajr")?.performClick(); settle(); sheet(a, "plus_add_passed")
        a.press("Put it on tomorrow’s Fajr")
        App.store.tasks().single().let { assertEquals("fajr", it.part); assertEquals(today.plusDays(1), it.partDay); assertNull(it.due) }
    }

    @Test fun theSheetAtEachPrayerAndInOtherLanguages() {
        for (h in listOf("06:10", "12:40", "15:20", "17:40", "20:00")) { at("2026-12-29T$h"); val a = main(); a.press("Add"); sheet(a, "plus_add_${h.take(2)}") }
        used()
        for (l in listOf(Lang.AR, Lang.UR)) {
            App.app.speak(l); at("2026-12-29T14:00")
            val a = main(); a.tasks.add("asr"); settle(); sheet(a, "plus_add_${l.id}")
            shot(main(MainActivity.PHONE), "plus_phone_${l.id}", 1.4f); shot(main(MainActivity.APPS), "plus_apps_${l.id}", 2.6f)
        }
    }

    @Test fun aSunLeavesTheDeadlineAlone() {
        at("2026-12-29T09:00")
        App.store.putTask(Task("e", "Essay", 30, today.plusDays(5)))
        val a = main(); a.tasks.edit(App.store.tasks().single()); settle(); a.view("sun-asr")?.performClick(); a.press("Save")
        App.store.tasks().single().let { assertEquals(today.plusDays(5), it.due); assertEquals(today, it.partDay); assertEquals("asr", it.part) }
        // Save a copy and bring it back
        val saved = Copy.save(); App.store.dropTask("e"); Copy.bring(saved)
        App.store.tasks().single().let { assertEquals("asr", it.part); assertEquals(today, it.partDay) }
    }

    @Test fun theNameBoxReadsOutWhatWasTyped() {
        val a = main(); a.press("Add"); a.type("Call mum")
        assertNull(find(a.window.decorView) { it is EditText && it.text.toString() == "Call mum" }!!.contentDescription)
    }

    @Test fun addToTheSixthDayKeepsThatDay() {
        at("2026-12-29T09:00")
        val a = main(); a.day = today.plusDays(6); a.tasks.add("dhuhr"); settle(); a.type("Print tags"); a.view("sun-asr")?.performClick(); a.view("put")!!.performClick()
        App.store.tasks().single().let { assertEquals(today.plusDays(6), it.partDay); assertEquals("asr", it.part) }
    }

    @Test fun unloadTwiceMovesOnlyTheDeadline() {
        fun from(due: LocalDate?) = Task("u", "Reply about the booth", 30, due, fromUnload = true)
        App.store.replaceFromUnload(listOf(from(null)), emptyList())
        App.store.putTask(App.store.tasks().single().copy(part = "asr", partDay = today))
        for (due in listOf(today.plusDays(7), null)) {
            App.store.replaceFromUnload(listOf(from(due)), emptyList())
            App.store.tasks().single().let { assertEquals("asr", it.part); assertEquals(today, it.partDay); assertEquals(due, it.due) }
        }
    }

    @Test fun fromVersionThree() = upgrade(3)

    @Test fun fromVersionFour() = upgrade(4)

    /** An older Zawiya was put back on for a while: the number went down and the columns stayed. Coming forward again loses nothing. */
    @Test fun backToAnOlderOneAndForwardAgain() {
        val c = RuntimeEnvironment.getApplication(); App.store.close(); c.deleteDatabase("zawiya.db")
        Store(c).let { s -> s.putTask(Task("n", "New one", 15, today, 2, part = "asr", partDay = today)); s.close() }
        SQLiteDatabase.openDatabase(c.getDatabasePath("zawiya.db").path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version = 3 }
        Store(c).let { s -> s.tasks().single().let { assertEquals("New one", it.title); assertEquals("asr", it.part); assertEquals(today, it.partDay) }; s.close() }
        // and a newer one than this leaves something it can open too
        SQLiteDatabase.openDatabase(c.getDatabasePath("zawiya.db").path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version = 9 }
        Store(c).let { s -> assertEquals("New one", s.tasks().single().title); s.close() }
    }

    /** A task written by an older Zawiya comes through, on no part, and can be put on one. */
    private fun upgrade(version: Int) {
        val c = RuntimeEnvironment.getApplication(); App.store.close(); c.deleteDatabase("zawiya.db")
        SQLiteDatabase.openOrCreateDatabase(c.getDatabasePath("zawiya.db"), null).use { db ->
            db.execSQL("CREATE TABLE task(id TEXT PRIMARY KEY, title TEXT NOT NULL, mins INTEGER, due TEXT, prio INTEGER NOT NULL, doing INTEGER NOT NULL, done TEXT, unload INTEGER NOT NULL, made INTEGER NOT NULL DEFAULT 0, began INTEGER NOT NULL DEFAULT 0, why TEXT)")
            if (version >= 4) { db.execSQL("ALTER TABLE task ADD COLUMN pic TEXT"); db.execSQL("ALTER TABLE task ADD COLUMN ended INTEGER") }
            db.execSQL("INSERT INTO task(id, title, prio, doing, unload) VALUES('o', 'Old one', 2, 0, 0)")
            db.version = version
        }
        val s = Store(c)
        s.tasks().single().let { assertEquals("Old one", it.title); assertNull(it.part); assertNull(it.partDay); s.putTask(it.copy(part = "asr", partDay = today)) }
        assertEquals(today, s.tasks().single().partDay); s.close()
    }
}
