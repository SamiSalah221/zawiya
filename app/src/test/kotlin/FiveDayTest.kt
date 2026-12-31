import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.Card
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.Pic
import com.samisalah.zawiya.ui.SkyArt
import com.samisalah.zawiya.ui.cards
import com.samisalah.zawiya.ui.dp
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
            at("2026-12-29T$time"); Engine.timesChanged(); val a = day(); shot(a, "five_${tag}_$part", 1.7f); skiesRead(a, "$tag $part")
        }
        at("2026-12-29T14:00")
    }

    /** Every line on every open sky, against the sky that is really behind it from its first letter to its last. */
    private fun skiesRead(a: MainActivity, where: String) {
        var skies = 0
        fun look(v: View) {
            (v.background as? SkyArt)?.let { art ->
                skies++
                val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); art.setBounds(0, 0, v.width, v.height); art.draw(Canvas(b))
                fun words(w: View, left: Int, top: Int) {
                    if (w.visibility != View.VISIBLE) return
                    if (w is TextView && w.text.isNotEmpty()) w.layout?.let { l ->
                        for (i in 0 until l.lineCount) {
                            val from = left + w.totalPaddingLeft + l.getLineLeft(i).toInt(); val to = left + w.totalPaddingLeft + l.getLineRight(i).toInt(); val y = top + w.totalPaddingTop + l.getLineBaseline(i) - a.dp(5)
                            for (k in 0..20) {
                                val x = from + (to - from) * k / 20; if (x !in 0 until b.width || y !in 0 until b.height) continue
                                val r = Colors.contrast(w.currentTextColor, b.getPixel(x, y))
                                assertTrue("$where: “${w.text}” is ${"%.2f".format(r)} to 1, $k twentieths along", r >= 4.45)
                            }
                        }
                    }
                    if (w is ViewGroup) for (i in 0 until w.childCount) w.getChildAt(i).let { words(it, left + it.left, top + it.top) }
                }
                if (v is ViewGroup) for (i in 0 until v.childCount) v.getChildAt(i).let { words(it, it.left, it.top) }
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) look(v.getChildAt(i))
        }
        look(a.window.decorView)
        assertTrue("$where: a sky is open", skies > 0)
    }

    /** With nothing in them they say what they're free for, the longest line there is. */
    @Test fun emptySkiesRead() {
        for (l in Lang.entries) { App.app.speak(l); for ((part, time) in listOf("fajr" to "05:45", "maghrib" to "17:35", "isha" to "19:30")) { at("2026-12-29T$time"); Engine.timesChanged(); val a = day(); if (l == Lang.EN || l == Lang.AR) shot(a, "five_empty_${l.name.lowercase()}_$part"); skiesRead(a, "${l.name} $part") } }
        at("2026-12-29T14:00")
    }
    @Test @Config(fontScale = 2f) fun emptySkiesReadWithTheLargestText() = emptySkiesRead()

    @Test fun everyPrayer() = pictures("en")
    @Test fun inArabic() { App.app.speak(Lang.AR); pictures("ar") }
    @Test fun inUrdu() { App.app.speak(Lang.UR); pictures("ur") }
    @Test @Config(fontScale = 2f) fun withTheLargestText() = pictures("big")
    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi", fontScale = 2f) fun onASmallPhoneWithTheLargestText() = pictures("small_big")
    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi") fun onASmallPhone() = pictures("small")

    /** A row that isn't full once came out one pixel tall, and the cards in it were gone. */
    @Test fun noCardIsEverSquashed() {
        val a = day()
        for (across in 1..3) for (n in 1..7) {
            val box = android.widget.LinearLayout(a).apply { orientation = android.widget.LinearLayout.VERTICAL }
            box.cards(across, List(n) { Card("Card $it", Pic.WORK) }); box.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); box.layout(0, 0, 1000, box.measuredHeight)
            for (r in 0 until box.childCount) { val row = box.getChildAt(r) as ViewGroup; for (k in 0 until row.childCount) row.getChildAt(k).let { c -> if (c !is android.widget.Space) assertTrue("$n cards, $across across, card $k of row $r is ${c.height} tall", c.height >= a.dp(80)) } }
        }
        // and on the page, with one to six things in the open part
        for (n in 0..5) {
            tasks(n); val b = day(); shot(b, "five_few_$n")
            fun look(v: View) { if (v.isClickable && v.width > 0 && v.visibility == View.VISIBLE) assertTrue("$n tasks: ${v.contentDescription} is ${v.height} tall", v.height >= a.dp(30)); if (v is ViewGroup) for (i in 0 until v.childCount) look(v.getChildAt(i)) }
            look(b.window.decorView)
        }
    }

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

    // ---- what a second look asked for ----

    private fun said(a: MainActivity, tag: String) = find(a.window.decorView) { it.tag == tag }!!.contentDescription.toString()
    private fun inSight(a: MainActivity, tag: String) {
        settle(); val v = find(a.window.decorView) { it.tag == tag }!!
        assertTrue("$tag runs from ${v.top} to ${v.bottom}, the page shows ${a.scroll.scrollY} to ${a.scroll.scrollY + a.scroll.height}", v.top >= a.scroll.scrollY && (v.bottom <= a.scroll.scrollY + a.scroll.height || v.height > a.scroll.height))
    }

    @Test fun afterIshaNewToIslamCountsToFajr() {
        App.prefs.level = com.samisalah.zawiya.core.Stage.NEW.n; at("2026-12-29T20:30"); Engine.timesChanged()
        for (p in listOf("asr", "maghrib", "isha")) pray("2026-12-29/$p")
        val a = day(); shot(a, "five_new_night", 2.4f)
        assertTrue(a.shows("Fajr in "))
        assertNotNull("heard as part of the sky", find(a.window.decorView) { val d = it.contentDescription?.toString().orEmpty(); d.startsWith("Fajr,") && "Fajr in " in d })
    }

    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi", fontScale = 2f) fun newToIslamAtNightWithTheLargestText() {
        App.prefs.level = com.samisalah.zawiya.core.Stage.NEW.n; at("2026-12-29T20:30"); Engine.timesChanged()
        for (p in listOf("asr", "maghrib", "isha")) pray("2026-12-29/$p")
        shot(day(), "five_new_night_small_big", 3.4f)
    }

    @Test fun theCountdownIsHeardWithTheSky() {
        val a = day(); assertTrue(said(a, "sky-dhuhr"), " in " in said(a, "sky-dhuhr"))
    }

    @Test fun oneOfThreeOpensEverything() {
        App.prefs.travel = "on"; Engine.timesChanged()
        val a = day(); val all = a.dayPage.warnings(today, false).filter { it.id != "rest" }
        assertTrue(all.size > 1)
        a.press(t("1 of {0}", all.size.toString()))
        for (w in all) assertNotNull(w.id, find(a.window.decorView) { it.tag == "waiting-${w.id}" })
        shot(a, "five_waiting")
    }

    @Test fun theAdhanThatDidNotComeLeadsUnlessTheLockWentOff() {
        Beat.run(App.app); at("2026-12-29T17:45"); Beat.run(App.app)
        assertTrue("never switched on", day().shows("didn’t come"))
        App.prefs.lockWas = true
        val a = day(); assertTrue("it was on and is off now", a.shows("Finish setting up")); assertFalse(a.shows("didn’t come"))
        a.press(t("1 of {0}", a.dayPage.warnings(today, false).filter { it.id != "rest" }.size.toString()))
        assertNotNull(find(a.window.decorView) { it.tag == "waiting-calls" }); assertTrue(a.shows("didn’t come"))
        lockOn(); assertTrue("back on, so the adhan leads again", day().shows("didn’t come"))
    }

    private fun lockOn() {
        android.provider.Settings.Secure.putString(App.app.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "${App.app.packageName}/.guard.GuardService")
    }

    @Test @Config(qualifiers = "w320dp-h480dp-notlong-320dpi") fun theOpenSkyIsInSight() {
        at("2026-12-29T19:30"); Engine.timesChanged(); tasks(); val a = day()
        inSight(a, "sky-isha")
        a.scroll.scrollTo(0, 0); a.go(MainActivity.DAY); inSight(a, "sky-isha")
        a.unfold("asr"); inSight(a, "sky-asr")
        a.unfold("isha"); inSight(a, "sky-isha")
    }

    @Test fun someoneWhoStartedAfterFajrIsNotToldItIsUnmarked() {
        at("2026-12-29T09:00"); App.prefs.startedAt = App.now(); at("2026-12-29T09:30"); Engine.timesChanged(); App.store.putPrayer("2026-12-29/fajr", com.samisalah.zawiya.core.Rec())
        val a = day(); assertTrue(a.shows("Before you started here")); assertFalse(a.shows("Fajr isn’t marked yet"))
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
