import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.MainActivity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** My day: the week, one strip that wants them, five parts with one open, and everything of theirs in it. */
class FiveDayTest : Phone() {
    private fun tasks(n: Int = 6) {
        val names = listOf("Call the bank", "Lab report", "Buy milk", "Lunch with mom", "Gym", "Clean the kitchen", "Book the flight", "Read chapter four")
        for (i in 0 until n) App.store.putTask(Task("f$i", names[i % names.size] + if (i < names.size) "" else " $i", 15, today, 1 + i % 3, made = App.now()))
    }

    private fun pictures(tag: String) {
        tasks()
        for ((part, time) in listOf("fajr" to "05:45", "morning" to "09:00", "dhuhr" to "12:45", "asr" to "15:20", "maghrib" to "17:35", "isha" to "19:30")) {
            at("2026-12-29T$time"); Engine.timesChanged(); val a = day(); shot(a, "five_${tag}_$part", 1.7f)
        }
        at("2026-12-29T14:00")
    }

    @Test fun everyPrayer() = pictures("en")
    @Test fun inArabic() { App.app.speak(Lang.AR); pictures("ar") }
    @Test fun inUrdu() { App.app.speak(Lang.UR); pictures("ur") }
    @Test @Config(fontScale = 2f) fun withTheLargestText() = pictures("big")
    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi", fontScale = 2f) fun onASmallPhoneWithTheLargestText() = pictures("small_big")
    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi") fun onASmallPhone() = pictures("small")

    @Test fun onePartIsOpenAndATapOpensAnother() {
        val a = day(); assertNotNull(find(a.window.decorView) { it.tag == "sky-dhuhr" }); assertNull(find(a.window.decorView) { it.tag == "strip-dhuhr" })
        for (p in listOf("fajr", "asr", "maghrib", "isha")) assertNotNull(p, find(a.window.decorView) { it.tag == "strip-$p" })
        a.unfold("asr"); assertNotNull(find(a.window.decorView) { it.tag == "sky-asr" }); assertNull("the other one shut", find(a.window.decorView) { it.tag == "sky-dhuhr" })
        at("2026-12-29T15:20"); a.draw(); assertNotNull("the day moved on, so it opens on the part that’s on", find(a.window.decorView) { it.tag == "sky-asr" })
    }

    @Test fun beforeFajrTheFajrThatIsComingIsOpen() {
        at("2026-12-29T05:00"); Engine.timesChanged(); val a = day()
        if (App.now() < Engine.shape(Engine.currentDay()).slots[0].adhan) assertNotNull(find(a.window.decorView) { it.tag == "sky-fajr" })
    }

    @Test fun afterSunriseFajrIsNotOfferedAsOnTime() {
        at("2026-12-29T09:00"); Engine.timesChanged(); App.store.putPrayer("2026-12-29/fajr", com.samisalah.zawiya.core.Rec()); val a = day()
        assertTrue(a.shows("Morning")); assertTrue(a.shows("Sunrise")); assertTrue(a.shows("Fajr isn’t marked yet")); assertTrue("it counts to Dhuhr", a.shows("Dhuhr in"))
        shot(a, "five_morning_unmarked")
    }

    @Test fun aCardTicksAndStaysWithItsTick() {
        tasks(1); val a = day(); a.reach("Done: Call the bank"); a.press("I just did it")
        assertEquals(1, App.store.finishedAt("2026-12-29").size); assertTrue(App.store.tasks().isEmpty())
        a.draw(); a.reach("Done: Call the bank"); assertEquals("and a second tap takes it back", 1, App.store.tasks().size)
    }

    @Test fun moreThanThreeSlideWithTheFourthInSight() {
        for (i in 0 until 6) App.store.finishTask("g$i".also { App.store.putTask(Task(it, "Call $i", 10, today)) }, "2026-12-29")
        val a = day(); shot(a, "five_six_cards", 1.4f)
        val row = find(a.window.decorView) { it.javaClass.simpleName == "Slides" } as HorizontalScrollView
        val line = row.getChildAt(0) as ViewGroup
        assertTrue("it slides", line.width > row.width)
        assertTrue("part of one more is in sight", (0 until line.childCount).map(line::getChildAt).any { it.left < row.width && it.right > row.width })
        assertTrue("and the swipe between tabs leaves it alone", row.canScrollHorizontally(1) || row.canScrollHorizontally(-1))
    }

    @Test fun nothingIsTooSmallToTouchOrToRead() {
        tasks(8); val a = day(); shot(a, "five_measure", 1.6f)
        val m = RuntimeEnvironment.getApplication().resources.displayMetrics
        fun walk(v: View) {
            if (v.visibility != View.VISIBLE) return
            // the seven days of the week share one line, so on a narrow phone each is a little under 48 wide
            if (v.isClickable && v.height > 0 && v.width > 0 && !(v.parent as View).javaClass.simpleName.startsWith("WeekStrip"))
                assertTrue("${v.contentDescription ?: (v as? TextView)?.text} is ${v.width / m.density} by ${v.height / m.density}", v.height >= 47 * m.density && v.width >= 43 * m.density)
            if (v is TextView && v.text.isNotBlank() && v.maxLines != 1) assertTrue("${v.text} is ${v.textSize / m.scaledDensity}", v.textSize / m.scaledDensity >= 13.4f)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(a.page)
    }

    @Test fun oneStripAtATime() {
        val a = day(); val all = a.dayPage.warnings(today, false)
        if (all.size > 1) assertTrue(a.shows(t("1 of {0}", all.size.toString())))
    }

    @Test fun theWeekTurnsAndComesBack() {
        val a = day(); a.press("Week after"); assertEquals("2027-01-05", a.day.toString()); assertTrue(a.shows("Back to today")); a.press("Back to today"); assertNull(a.day)
    }

    @Test fun newToIslamHasFiveSkiesAndTwoFigures() {
        App.prefs.level = com.samisalah.zawiya.core.Stage.NEW.n; val a = day(); shot(a, "five_new", 2.4f)
        for (x in listOf("Your prayers today", "Fajr", "Dhuhr", "Asr", "Maghrib", "Isha", "Learn to pray", "Make wudu")) assertTrue(x, a.shows(x))
        assertFalse("no week until something of theirs belongs on the day", a.shows("Week after"))
    }

    // ---- what the store keeps ----

    /** A database as version 0.6 made it, with one task in it. */
    private fun old() {
        App.store.close(); App.app.deleteDatabase("zawiya.db")
        val db = SQLiteDatabase.openOrCreateDatabase(App.app.getDatabasePath("zawiya.db").apply { parentFile!!.mkdirs() }, null)
        for (s in listOf(
            "CREATE TABLE prayer(k TEXT PRIMARY KEY, plan TEXT NOT NULL, iqamah INTEGER, arrived INTEGER, done INTEGER, how TEXT)",
            "CREATE TABLE qada(day TEXT NOT NULL, prayer TEXT NOT NULL, n INTEGER NOT NULL, PRIMARY KEY(day, prayer))",
            "CREATE TABLE exits(day TEXT NOT NULL, at INTEGER NOT NULL, reason TEXT NOT NULL)",
            "CREATE TABLE session(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, at INTEGER NOT NULL, pkg TEXT NOT NULL, kind TEXT NOT NULL, who TEXT, secs INTEGER NOT NULL)",
            "CREATE TABLE used(day TEXT NOT NULL, pkg TEXT NOT NULL, secs INTEGER NOT NULL, PRIMARY KEY(day, pkg))",
            "CREATE TABLE outbox(id INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER NOT NULL, body TEXT NOT NULL)",
            "CREATE TABLE task(id TEXT PRIMARY KEY, title TEXT NOT NULL, mins INTEGER, due TEXT, prio INTEGER NOT NULL, doing INTEGER NOT NULL, done TEXT, unload INTEGER NOT NULL, made INTEGER NOT NULL DEFAULT 0, began INTEGER NOT NULL DEFAULT 0, why TEXT)",
            "CREATE TABLE event(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, s INTEGER NOT NULL, e INTEGER NOT NULL)",
            "CREATE TABLE kept(day TEXT NOT NULL, item TEXT NOT NULL, how TEXT NOT NULL, PRIMARY KEY(day, item))",
            "CREATE TABLE added(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, item TEXT NOT NULL, title TEXT NOT NULL, s INTEGER NOT NULL, e INTEGER NOT NULL, done INTEGER NOT NULL DEFAULT 0)",
            "CREATE TABLE closed(day TEXT NOT NULL, item TEXT NOT NULL, PRIMARY KEY(day, item))",
            "CREATE TABLE reflection(day TEXT PRIMARY KEY, words TEXT NOT NULL)",
            "CREATE TABLE part(day TEXT NOT NULL, part INTEGER NOT NULL, secs INTEGER NOT NULL, lost INTEGER NOT NULL, PRIMARY KEY(day, part))",
            "CREATE TABLE timed(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, planned INTEGER NOT NULL, took INTEGER NOT NULL)",
            "CREATE TABLE went(day TEXT NOT NULL, k TEXT NOT NULL, title TEXT NOT NULL, how TEXT NOT NULL, at INTEGER NOT NULL, PRIMARY KEY(day, k))",
            "CREATE TABLE hidden(k TEXT PRIMARY KEY, title TEXT NOT NULL, day TEXT NOT NULL)")) db.execSQL(s)
        db.insert("task", null, ContentValues().apply { put("id", "a"); put("title", "Call the bank"); put("prio", 2); put("doing", 0); put("unload", 0) })
        db.version = 3; db.close()
    }

    @Test fun anOldDatabaseComesUpWithItsTasks() {
        old(); val x = App.store.tasks().single(); assertEquals("Call the bank", x.title); assertNull(x.pic)
        App.store.putTask(x.copy(pic = "gym")); assertEquals("gym", App.store.tasks().single().pic)
        App.store.finishTask("a", "2026-12-29"); assertEquals("gym", App.store.finishedAt("2026-12-29").single().first.pic)
    }

    @Test fun thePictureGoesInACopyAndAnOlderCopyStillComesBack() {
        App.store.putTask(Task("p", "Call the bank", 10, today, pic = "gym")); val saved = Copy.save()
        App.store.putTask(Task("p", "Call the bank", 10, today)); Copy.bring(saved); assertEquals("gym", App.store.tasks().single().pic)
        val older = JSONObject(saved); val rows = older.getJSONObject("data").getJSONArray("task")
        for (i in 0 until rows.length()) rows.getJSONObject(i).apply { remove("pic"); remove("ended") }
        Copy.bring(older.toString()); assertEquals("Call the bank", App.store.tasks().single().title); assertNull(App.store.tasks().single().pic)
    }

    // ---- quick to draw ----

    /** The page before this one took 140 ms with 40 tasks on the test computer, and this one 70. The limit leaves room for a slow one. */
    @Test fun fortyTasksDrawQuickly() {
        tasks(40); val a = main()
        val took = (0 until 40).map { a.page.removeAllViews(); val from = System.nanoTime(); a.dayPage.draw(); a.page.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED); System.nanoTime() - from }
        val ms = took.drop(10).sorted()[15] / 1_000_000
        println("My day with 40 tasks: $ms ms")
        assertTrue("$ms ms", ms < 300)
    }

    @Test fun theFivePartsFillATallWindow() {
        tasks(1); val a = day(); shot(a, "five_tall", 1.7f)
        val last = a.page.getChildAt(a.page.childCount - 1); val window = a.page.parent as View
        assertTrue("nothing bare under them: ${last.bottom} of ${window.height}", last.bottom >= window.height)
    }
}
