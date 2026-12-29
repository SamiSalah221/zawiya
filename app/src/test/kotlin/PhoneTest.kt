import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.LockIn
import com.samisalah.zawiya.core.Method
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.Suggest
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Update
import com.samisalah.zawiya.core.Why
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.data.Link
import com.samisalah.zawiya.data.Masjid
import com.samisalah.zawiya.data.Store
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.Updates
import com.samisalah.zawiya.ui.AskActivity
import com.samisalah.zawiya.ui.LockView
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.NextWidget
import com.samisalah.zawiya.ui.Qibla
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.util.TimeZone

/** Walks real days through the app's own storage and screens, and saves a picture of each screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-notlong-420dpi")
class PhoneTest {
    private val out = File("build/shots").apply { mkdirs() }
    private val host = object : LockView.Host { override fun changed() = Unit; override fun openAllowed(which: Apps.Tool, to: Spot?) = Unit }
    private val today: LocalDate = LocalDate.parse("2026-12-29")
    private val ICC = Masjid("ICC Tempe", 33.4240604, -111.9369396, 120)

    @Before fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Phoenix"))
        App.prefs.startedAt = t("2026-12-29T00:00"); App.prefs.masajid = listOf(ICC); App.prefs.method = Method.MASJID
        Engine.timesChanged(); Engine.tripsChanged(); Calendars.forget()
        at("2026-12-29T14:00")
        for (p in listOf("fajr", "dhuhr")) pray("2026-12-29/$p")
    }

    @After fun tearDown() { App.app.speak(Lang.EN); App.fixedNow = null; Engine.live = null; Engine.timesChanged(); Engine.tripsChanged(); Calendars.forget() }

    private fun at(s: String) { App.fixedNow = t(s); Engine.tripsChanged() }
    private fun pray(k: String, how: String = "mosque") = App.store.putPrayer(k, Rec(if (how == "mosque") Plan.MASJID else Plan.HOME, doneAt = App.now(), how = how))
    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450))

    private fun save(v: View, name: String, tall: Float = 1f) {
        settle()
        val m = RuntimeEnvironment.getApplication().resources.displayMetrics
        val h = (m.heightPixels * tall).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(m.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, m.widthPixels, h)
        val b = Bitmap.createBitmap(m.widthPixels, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun lockShot(name: String, metres: Float? = null, since: Long = App.now(), then: (LockView) -> Unit = {}): LockView {
        val l = Engine.lock() ?: error("not locked at $name")
        return LockView(RuntimeEnvironment.getApplication(), host).also { it.update(l, metres, since); then(it); save(it, name) }
    }

    private fun texts(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> listOfNotNull(v.contentDescription?.toString()) + (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> listOfNotNull(v.contentDescription?.toString())
    }

    /** The top thing on the screen wins, the way a finger would find it. */
    private fun tap(v: View, s: String): Boolean {
        if (v is ViewGroup && (v.childCount - 1 downTo 0).any { tap(v.getChildAt(it), s) }) return true
        return v.isClickable && (v.contentDescription?.startsWith(s) == true || (v as? TextView)?.text?.toString() == s) && v.performClick()
    }
    private fun find(v: View, f: (View) -> Boolean): View? = if (f(v)) v else (v as? ViewGroup)?.let { g -> (g.childCount - 1 downTo 0).firstNotNullOfOrNull { find(g.getChildAt(it), f) } }

    private fun Activity.shows(s: String) = texts(window.decorView).any { s in it }
    private fun Activity.press(s: String) { settle(); assertTrue("nothing to tap called \"$s\" in ${texts(window.decorView).filter { it.length < 60 }.distinct().take(80)}", tap(window.decorView, s)); settle() }
    private fun Activity.type(s: String) { (find(window.decorView) { it is EditText } as EditText).setText(s) }
    private fun shot(a: Activity, name: String, tall: Float = 1f) = save(a.window.decorView, name, tall)
    private fun main(tab: String = MainActivity.DAY, room: String? = null): MainActivity =
        Robolectric.buildActivity(MainActivity::class.java, Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).putExtra("tab", tab)).setup().get().also { if (room != null) it.open(room); settle() }

    // ---- the lock ----

    @Test fun masjidDay() {
        assertNull(Engine.lock())
        at("2026-12-29T15:12")
        val ask = lockShot("01_ask")
        assertTrue(tap(ask, "Going to the masjid"))
        assertNull("free until 40 min before iqamah", Engine.lock())
        at("2026-12-29T15:25")
        assertTrue(texts(lockShot("02_go", 1450f)).any { it == "0.9 miles away" })
        at("2026-12-29T15:29")
        lockShot("03_go_stuck", null, t("2026-12-29T15:25")).let { v -> assertTrue(texts(v).any { it.startsWith("Wallahi, I’m at the masjid") }) }
        Engine.arrived(((Engine.lock() as Lock.Prayer).gate as Gate.GoToMasjid).slot)
        assertNull("arrival opens the phone", Engine.lock())
        at("2026-12-29T16:11")
        assertNull(Engine.lock())
        assertEquals("mosque", App.store.prayers("2026-12-29")["2026-12-29/asr"]?.how)
        assertEquals("mosque", Engine.unloadDay(today).getJSONObject("prayed").getString("asr"))
    }

    @Test fun homeDay() {
        at("2026-12-29T15:12")
        assertTrue(tap(lockShot("x"), "Praying at home"))
        lockShot("04_home_wait")
        at("2026-12-29T15:20"); App.prefs.wudu = true
        assertTrue(texts(lockShot("05_home_oath")).any { it.startsWith("Wallahi, I have prayed Asr") })
        Engine.swore(((Engine.lock() as Lock.Prayer).gate as Gate.PrayHome).slot, false)
        assertNull(Engine.lock())
        assertEquals("home", App.store.prayers("2026-12-29")["2026-12-29/asr"]?.how)
    }

    @Test fun sleptThroughFajr() { at("2026-12-30T09:10"); for (p in listOf("asr", "maghrib", "isha")) pray("2026-12-29/$p", "home"); lockShot("06_late") }
    @Test fun friday() { App.prefs.startedAt = t("2027-01-01T07:00"); at("2027-01-01T11:55"); lockShot("07_friday") }

    @Test fun exitTakesTime() {
        at("2026-12-29T15:12")
        val v = lockShot("08_exit_why") { assertTrue(tap(it, "Emergency exit")) }
        assertTrue(tap(v, "Something urgent")); save(v, "09_exit_wait")
        assertNotNull("still closed while waiting", Engine.lock())
        at("2026-12-29T15:13"); v.update(Engine.lock()!!, null, 0)
        assertNull("opens after the wait", Engine.lock())
        at("2026-12-29T15:24"); assertNotNull("closes again after ten minutes", Engine.lock())
        assertEquals("next wait doubles", 2, Engine.exitWaitMin())
    }

    @Test fun scrolling() {
        Engine.start(Kind.SCROLL, null, "com.instagram.android"); lockShot("10_scroll")
        at("2026-12-29T14:16"); assertNull(Engine.lock()); assertEquals(30, Engine.scrollLockMin())
    }

    private fun seed() {
        val d = "2026-12-29"
        for ((p, s) in mapOf("com.instagram.android" to 4260, "com.google.android.youtube" to 2700, "com.whatsapp" to 1500, "com.android.chrome" to 1980)) App.store.addUsed(d, p, s)
        for ((i, x) in listOf(300 to 0, 1500 to 300, 2400 to 1900, 1800 to 700, 900 to 0, 1200 to 0, 1740 to 1500, 600 to 560).withIndex()) App.store.addPart(d, i, x.first, x.second)
        for ((w, s) in listOf("Omar" to 420, "Mama" to 300, "Omar" to 600, "Yousef" to 240, "Omar" to 180)) { Engine.start(Kind.TEXT, w, "com.whatsapp"); Engine.live!!.secs = s; Engine.flushLive() }
        Engine.start(Kind.POST, null, "com.instagram.android"); Engine.live!!.secs = 900; Engine.flushLive(); Engine.live = null
    }

    private val unload = """{"zawiya":1,"made":"2026-12-29","tasks":[
        {"id":"t1","t":"Send the flag design proof","m":45,"due":"2026-12-29","p":1},{"id":"t2","t":"Reply about the booth","m":15,"due":"2026-12-30","p":2},
        {"id":"t3","t":"Finish the assessment","m":150,"due":"2027-01-02","p":1},{"id":"t4","t":"Clean up the workshop shelf","p":3},{"id":"t5","t":"Old invoice question","due":"2026-12-10","p":2}],
        "events":[],"makeups":{"from":"2026-12-29","left":{"fajr":400,"dhuhr":401,"asr":403,"maghrib":403,"isha":403}}}"""

    /** A class twice a week, one meeting, and something due, the way a school calendar sends them. */
    private fun classes() {
        val f = File(App.app.filesDir, "link-c.ics")
        f.writeText(listOf("BEGIN:VCALENDAR", "X-WR-CALNAME:Classes",
            "BEGIN:VEVENT", "UID:a", "DTSTART;TZID=America/Phoenix:20261222T150000", "DTEND;TZID=America/Phoenix:20261222T161500", "RRULE:FREQ=WEEKLY;BYDAY=TU,TH", "SUMMARY:Algorithms", "LOCATION:Science Hall, Room 170", "END:VEVENT",
            "BEGIN:VEVENT", "UID:b", "DTSTART;TZID=America/Phoenix:20261229T190000", "DTEND;TZID=America/Phoenix:20261229T194500", "SUMMARY:Study group", "END:VEVENT",
            "BEGIN:VEVENT", "UID:c", "DTSTART;TZID=America/Phoenix:20261229T235900", "DTEND;TZID=America/Phoenix:20261229T235900", "SUMMARY:Lab report", "END:VEVENT", "END:VCALENDAR").joinToString("\r\n"))
        App.prefs.links = listOf(Link("c", "https://example.com/c.ics", "Classes", true, System.currentTimeMillis())); Calendars.forget(); Engine.tripsChanged()
    }

    @Test fun askScreens() {
        seed()
        fun open(pkg: String, mode: String) = Robolectric.buildActivity(AskActivity::class.java, Intent(RuntimeEnvironment.getApplication(), AskActivity::class.java).putExtra("pkg", pkg).putExtra("mode", mode)).setup().get()
        shot(open("com.instagram.android", AskActivity.OPEN), "11_what")
        open("com.whatsapp", AskActivity.OPEN).let { a -> shot(a, "12_who"); a.press("Omar"); assertEquals("Omar", Engine.live?.who) }
        Engine.live!!.secs = 600; shot(open("com.whatsapp", AskActivity.AGAIN), "13_again")
        shot(open("com.android.chrome", AskActivity.PAUSE), "14_pause")
        assertEquals("nothing about it is kept", 6, App.store.sessions("2026-12-29").size - 1)
    }

    // ---- the day ----

    @Test fun theDay() {
        classes(); App.prefs.minimumsFrom = "2026-12-20"
        assertEquals(5, Engine.fromUnload("Here it is:\n$unload"))
        val a = main(); shot(a, "20_day"); shot(a, "21_day_all", 3.4f)
        assertTrue("the class is on it", a.shows("Algorithms")); assertTrue("so is what's due", a.shows("Lab report"))
        assertTrue("Asr's iqamah lands in class, so it moves", Engine.planDay(today).entries.first { it.slot?.prayer == Prayer.ASR }.let { it.note.isNotEmpty() })
        a.press("Done: Send the flag design proof")
        assertEquals("ticked a moment after it came in, so it was done before", "Send the flag design proof", App.store.cleared("2026-12-29").single().second)
        a.press("I just did it"); assertEquals(listOf("Send the flag design proof"), App.store.finished("2026-12-29").map { it.second })
        Engine.fromUnload(unload); assertFalse("finished things don't come back with a new import", App.store.tasks().any { it.id == "t1" })
        a.draw(); a.press("Add it"); assertEquals(1, App.store.added("2026-12-29").size)
        a.press("Two rakat after, at home"); assertTrue("s-maghrib2" in App.store.kept("2026-12-29"))
    }

    @Test fun addingAndClearing() {
        val a = main(); a.press("Add"); shot(a, "22_add"); a.press("Something to do"); shot(a, "23_task_form")
        a.type("Call the print shop"); a.press("45"); a.press("A lot"); a.press("Put it on my day")
        App.store.tasks().single().let { assertEquals("Call the print shop", it.title); assertEquals(45, it.minutes); assertEquals(1, it.priority); assertEquals(today, it.due) }
        assertTrue(a.shows("It’s at"))
        a.press("Call the print shop"); shot(a, "24_task"); a.press("Clear it"); shot(a, "25_clear"); a.press("It isn’t a real task")
        assertEquals(0, App.store.tasks().size); assertEquals(Why.UNREAL, App.store.cleared("2026-12-29").single().third)
        a.press("Undo"); assertEquals(1, App.store.tasks().size)
        a.press("Call the print shop"); a.press("Start with the phone open"); at("2026-12-29T14:50"); a.draw(); a.press("Done: Call the print shop")
        assertEquals(1, App.store.finished("2026-12-29").size); assertEquals("planned 45, took 50", listOf(45 to 50), App.store.timed().map { it.planned to it.took })
    }

    @Test fun unrealThingsStayGone() {
        Engine.fromUnload(unload); Engine.leave(App.store.tasks().first { it.id == "t2" }, Why.UNREAL)
        Engine.fromUnload(unload.replace("\"t2\"", "\"t99\"")); assertFalse("even with a new id", App.store.tasks().any { it.title == "Reply about the booth" })
        App.store.putTask(Task("n", "clean up the  Workshop shelf!", 20, null, made = App.now()))
        val a = main(); a.open("clean"); settle(); shot(a, "26_clean"); assertTrue(a.shows("A copy of one you already have")); assertTrue(a.shows("Its date passed"))
        a.press("Already done"); assertFalse(App.store.tasks().any { it.id == "t5" })
    }

    @Test fun clearingAClass() {
        classes(); val a = main(); a.press("Algorithms"); shot(a, "27_class"); a.press("Clear every one")
        assertFalse(a.shows("Science Hall")); assertTrue(Engine.events(Engine.shape(today.plusDays(2))).isEmpty())
        a.press("Undo"); assertTrue(Engine.events(Engine.shape(today)).any { it.title == "Algorithms" })
    }

    @Test fun night() {
        for (p in listOf("asr", "maghrib", "isha")) pray("2026-12-29/$p")
        at("2026-12-29T21:30"); assertTrue(Engine.windingDown()); Engine.fromUnload(unload)
        val a = main(); shot(a, "28_night"); a.press("Tomorrow"); shot(a, "29_tomorrow", 3f)
        assertTrue(a.shows("Reply about the booth")); assertEquals("2026-12-30", a.day.toString()); a.back(); assertNull(a.day)
        Engine.workLate(2); assertFalse("working late opens the day back up", Engine.windingDown())
        at("2026-12-29T23:35"); assertTrue("and it closes again after", Engine.windingDown())
        Engine.workLate(null)
        at("2026-12-30T00:40"); assertEquals("after midnight it's still the same day", "2026-12-29", Engine.currentDay().toString())
        at("2026-12-30T06:30"); assertEquals("2026-12-30", Engine.currentDay().toString()); assertFalse(Engine.windingDown())
    }

    @Test fun kindsOfDays() {
        App.prefs.travel = "on"; Engine.timesChanged(); shot(main(), "30_travel", 2.6f)
        App.prefs.travel = "auto"; App.prefs.startedAt = t("2027-02-20T00:00"); at("2027-02-20T14:00"); Engine.timesChanged(); assertTrue("Ramadan", Engine.kind(Engine.currentDay()).ramadan); for (p in listOf("fajr", "dhuhr")) pray("2027-02-20/$p"); shot(main(), "31_ramadan", 3.2f)
        App.prefs.ramadanOn = false; assertFalse(Engine.kind(Engine.currentDay()).ramadan); App.prefs.ramadanOn = true
        val eid = (0L..60L).map { LocalDate.parse("2027-02-20").plusDays(it) }.first { Engine.kind(it).eid }
        App.prefs.startedAt = t("${eid}T00:00"); at("${eid}T10:00"); pray("$eid/fajr"); shot(main(), "32_eid", 2.2f)
    }

    // ---- somewhere to be ----

    @Test fun lockIns() {
        App.prefs.spots = listOf(Spot("g", "City Gym", 33.4, -111.9)); classes()
        val a = main(room = "lock-ins"); a.press("Add one"); a.press("City Gym"); shot(a, "33_lockin_form"); a.type("Gym"); a.press("Tuesday"); a.press("Lock it in")
        val w = App.prefs.lockIns.single(); assertEquals("Gym", w.title); assertEquals(setOf(1, 2, 3, 5), w.days); shot(a, "34_lockins")
        val e = Engine.planDay(today).entries.first { it.trip != null && it.kind == Block.EVENT }
        assertTrue("never on a prayer", Engine.planDay(today).entries.none { it.kind == Block.PRAYER && it.s < e.e && it.e > e.s })
        for (p in listOf("asr", "maghrib", "isha")) pray("2026-12-29/$p")
        App.fixedNow = e.s - 10 * 60_000; Engine.tripsChanged(); assertTrue(Engine.lock() is Lock.Away)
        val v = lockShot("35_away", 2100f); assertTrue(texts(v).any { it.startsWith("Time for Gym") })
        Engine.went((Engine.lock() as Lock.Away).due, "there"); assertNull("being there opens it", Engine.lock())
        App.prefs.lockIns = listOf(LockIn("x", "Barber", "g", date = "2026-12-29", at = 15 * 60 + 40, mins = 30)); Engine.tripsChanged()
        Engine.planDay(today).entries.first { it.title == "Barber" && it.kind == Block.EVENT }.let { b -> assertTrue("asked for Asr's own time, and it moved", Engine.planDay(today).entries.none { it.kind == Block.PRAYER && it.s < b.e && it.e > b.s }) }
    }

    @Test fun aClassThatCloses() {
        classes(); App.prefs.spots = listOf(Spot("c", "Science Hall", 33.41, -111.93)); val a = main(); a.press("Algorithms"); a.press("Close the phone until I’m there"); a.press("Science Hall"); a.press("Every time")
        pray("2026-12-29/asr"); at("2026-12-29T14:50"); assertTrue(Engine.lock() is Lock.Away); at("2026-12-29T16:16"); assertNull("over when class is", Engine.lock())
    }

    @Test fun focus() {
        Engine.fromUnload(unload); val a = main(); a.press("Send the flag design proof"); a.press("Start, and close the phone")
        assertTrue(Engine.lock() is Lock.Focus); val v = lockShot("36_focus"); assertTrue(tap(v, "It’s done")); assertNull(Engine.lock()); assertEquals(1, App.store.finished("2026-12-29").size)
        Engine.focus(null, "Study", 60); at("2026-12-29T14:45"); assertTrue(Engine.lock() is Lock.Focus)
        at("2026-12-29T15:12"); assertTrue("prayer comes before focus", Engine.lock() == null || Engine.lock() is Lock.Prayer)
    }

    // ---- Zawiya ----

    @Test fun zawiyaTab() {
        Engine.fromUnload(unload); App.prefs.minimumsFrom = "2026-12-20"; App.prefs.startedAt = t("2026-12-18T00:00")
        for (d in listOf(20, 21, 22, 24, 25, 27)) App.store.keep("2026-12-$d", "tilawah", "done")
        for (d in 20..27) { App.store.keep("2026-12-$d", "adhkar-am", "done"); for (p in listOf("fajr", "dhuhr", "asr", "maghrib", "isha")) if (d != 23 || p != "fajr") pray("2026-12-$d/$p", if (d % 2 == 0) "home" else "mosque") }
        for (p in listOf("fajr", "dhuhr", "asr", "maghrib", "isha")) pray("2026-12-28/$p"); App.store.keep("2026-12-28", "family", "done"); App.store.keep("2026-12-28", "tilawah", "done")
        App.prefs.setQuran("page", "49"); App.prefs.setQuran("pos", "2:283"); App.prefs.setQuran("by", "2027-01-31"); App.store.reflect("2026-12-28", "Made it to the masjid for Fajr.")
        val a = main(MainActivity.ZAWIYA); shot(a, "40_zawiya", 1.45f)
        a.press("Prayers"); shot(a, "41_prayers", 1.3f); a.press("Asr"); shot(a, "42_prayer_sheet"); a.sheets.close(); settle(); a.back()
        a.press("Quran"); shot(a, "43_quran", 1.35f); a.press("Read 5 pages"); assertEquals("54", App.prefs.quran("page")); assertTrue("tilawah" in App.store.kept("2026-12-29")); a.press("One page back"); assertEquals("53", App.prefs.quran("page"))
        a.press("What you carry"); a.press("Juz 30"); a.press("Juz 30"); a.press("Juz 29"); a.press("Juz 29"); a.press("Juz 28"); a.press("Juz 1,"); a.press("Juz 1,"); assertEquals(3, com.samisalah.zawiya.core.Juz.carried(App.prefs.quran("juz"))); shot(a, "56_carry", 1.35f); assertTrue("the last row is there", a.shows("Old, in turn")); a.press("I revised it"); assertTrue("murajaah" in App.store.kept("2026-12-29")); a.back()
        a.press("For how you feel"); shot(a, "44_hearts"); a.press("Anxious"); shot(a, "45_anxious", 1.2f); a.sheets.close(); settle(); a.back(); a.back()
        a.press("Adhkar"); shot(a, "46_adhkar"); a.back()
        a.press("Habits"); shot(a, "48_habits", 1.2f); a.back()
        a.press("Library"); shot(a, "49_library", 1.2f); a.press("The evening and night"); shot(a, "50_shelf", 2.4f); a.back(); a.back()
        a.press("Look back"); shot(a, "51_back", 1.3f); a.type("Steady day."); a.draw(); assertTrue("words survive a redraw", a.shows("Steady day.")); a.press("Keep it"); assertEquals("Steady day.", App.store.reflection("2026-12-29")); a.back()
        a.press("Nights"); shot(a, "52_nights"); a.back()
        a.press("Add-ons"); shot(a, "53_addons", 1.6f); a.press("Open make ups"); shot(a, "54_makeups", 1.2f)
        assertEquals(2010, Engine.owed().values.sum()); a.press("More: Fajr make ups"); a.press("More: Fajr make ups"); assertEquals(2008, Engine.owed().values.sum()); a.press("Less: Fajr make ups"); assertEquals(2009, Engine.owed().values.sum())
        Engine.fromUnload(unload.replace("400", "9999")); assertEquals("a second import can't change the balance", 2009, Engine.owed().values.sum())
        for (s in Texts.behind) { a.go(MainActivity.ZAWIYA); a.open("library ${s.first}"); assertTrue(a.shows(s.second[0].first)) }
        a.go(MainActivity.ZAWIYA); a.open("qibla"); shot(a, "55_qibla")
        assertEquals("San Francisco, as published", 18.843, Qibla.bearing(37.7749, -122.4194), .05); assertEquals("New York, as published", 58.4817, Qibla.bearing(40.7128, -74.0059), .05); assertEquals("Tempe", 30.2, Qibla.bearing(33.424, -111.937), .1); assertEquals("London, 119", 119.0, Qibla.bearing(51.5074, -.1278), .5); assertEquals("Jakarta, 295", 295.1, Qibla.bearing(-6.2088, 106.8456), .5)
    }

    @Test fun countingAdhkar() {
        at("2026-12-29T07:10"); val a = main(room = "adhkar morning"); val set = Adhkar.sets.first { it.id == "morning" }
        shot(a, "47_morning", 3.2f); assertTrue(a.shows("0 of ${set.all.size}"))
        fun card(s: String) = texts(a.window.decorView).first { it.startsWith("$s. ") }
        a.press("Al-Ikhlas"); a.press("Al-Ikhlas"); assertTrue(card("Al-Ikhlas").startsWith("Al-Ikhlas. 2 of 3")); assertTrue("the next surah has its own count", card("Al-Falaq").startsWith("Al-Falaq. 0 of 3"))
        find(a.window.decorView) { it.contentDescription?.startsWith("Al-Ikhlas. ") == true }!!.performLongClick(); assertTrue("holding takes one back", card("Al-Ikhlas").startsWith("Al-Ikhlas. 1 of 3"))
        repeat(5) { a.press("Al-Ikhlas") }; assertTrue("extra taps don't lose it", card("Al-Ikhlas").startsWith("Al-Ikhlas. Said")); repeat(2) { a.press("Al-Falaq") }; shot(a, "47_counting", 1.6f)
        assertTrue("it keeps his place", main(room = "adhkar morning").let { b -> b.shows("Al-Falaq. 2 of 3") && b.shows("Al-Ikhlas. Said") })
        a.press("Once"); assertEquals(1, App.prefs.times("tahlil")); a.press("There is no god but Allah"); assertTrue(card("There is no god but Allah").startsWith("There is no god but Allah. Said"))
        for (d in set.all) repeat(100) { if (!card(d.name).startsWith("${d.name}. Said")) a.press(d.name) }
        assertTrue("saying all of them keeps it", "adhkar-am" in App.store.kept("2026-12-29")); assertTrue(a.shows("All ${set.all.size} said"))
        a.press("Show ${set.more.size} more"); shot(a, "47_differ", 6f); a.press("Allah is enough for me"); assertTrue(card("Allah is enough for me").startsWith("Allah is enough for me. 1 of 7"))
        a.press("Start these over"); assertTrue(card("Al-Ikhlas").startsWith("Al-Ikhlas. 0 of 3"))
        at("2026-12-30T07:10"); assertTrue("a new day starts empty", main(room = "adhkar morning").shows("0 of ${set.all.size}"))
    }

    @Test fun adhkarAfterEachPrayer() {
        val a = main(room = "adhkar after"); repeat(33) { a.press("Subhan Allah") }; assertTrue(a.shows("Subhan Allah. Said")); assertTrue(a.shows("Alhamdulillah. 0 of 33")); assertTrue("Fajr and Maghrib have their own, kept apart", a.shows("After Fajr and Maghrib") && a.shows("The other prayers don’t have these")); assertTrue(a.shows("Al-Ikhlas. Once")); shot(a, "57_after", 4f)
        at("2026-12-29T15:30"); assertTrue("Asr starts over", main(room = "adhkar after").shows("Subhan Allah. 0 of 33"))
        for ((time, name) in listOf("2026-12-29T17:45" to "Maghrib", "2026-12-30T06:20" to "Fajr")) {
            at(time); val m = main(room = "adhkar after"); assertTrue(m.shows("After $name")); assertTrue("each surah three times", m.shows("Al-Ikhlas. 0 of 3") && m.shows("Al-Falaq. 0 of 3") && m.shows("An-Nas. 0 of 3")); assertTrue("and the ten", m.shows("Only after Fajr and Maghrib") && m.shows("Ten after Fajr and Maghrib. 0 of 10")); assertFalse(m.shows("The other prayers don’t have these")); shot(m, "57_after_${name.lowercase()}", 5.2f)
        }
        at("2026-12-29T21:40"); val b = main(room = "adhkar sleep"); shot(b, "57_sleep", 2.4f); assertTrue(b.shows("Allahu akbar. 0 of 34"))
    }

    @Test fun theWholeSource() {
        for (x in Adhkar.sets) { val a = main(room = "adhkar ${x.id}"); if (x.more.isNotEmpty()) a.press("Show ${x.more.size} more")
            for (y in x.all + x.more) { a.press("Where ${y.name} comes from"); for (k in y.src) { val o = Adhkar.sources.getValue(k); assertTrue("$k: who, the words, and where", a.shows(o.who) && a.shows(o.ar) && a.shows(o.story) && a.shows(o.at) && o.grades.all { a.shows(it.first) }) }
                if (x.id == "morning" && y.id == "ikhlas") shot(a, "58_source", 2.3f); if (x.id == "morning" && y.id == "pleased") shot(a, "58_source_differ", 2f); a.sheets.close(); settle() } }
    }

    // ---- updating itself ----

    private fun wait(what: String, f: () -> Boolean) { val end = System.currentTimeMillis() + 8000; while (!f()) { assertTrue(what, System.currentTimeMillis() < end); Thread.sleep(20); settle() } }

    @Test fun updatingItself() {
        val me = Update.Found("com.samisalah.zawiya", 4, "0.3.1", setOf("his key")); var file: Update.Found? = me.copy(code = 5, name = "0.3.2"); val own = Updates.own; val read = Updates.read
        Updates.own = { me }; Updates.read = { _, _ -> file }
        try {
            val f = File(App.app.cacheDir, "Zawiya.apk").apply { writeText("an app") }; val u = android.net.Uri.fromFile(f)
            fun give(x: Update.Found?): String { file = x; var s = ""; Updates.file(App.app, u) { _, said -> s = said }; wait("an answer") { s.isNotEmpty() }; return s }
            assertEquals("That’s the version you have.", give(me)); assertEquals("That one isn’t signed by Zawiya, so it can’t update this one.", give(me.copy(code = 9, keys = setOf("someone")))); assertEquals("That’s a different app.", give(me.copy(pkg = "x", code = 9))); assertEquals("That isn’t a finished app file. Try downloading it again.", give(null)); assertNull("none of those are kept", Updates.ready(App.app))
            val a = main(MainActivity.APPS, "updates"); shot(a, "77_updates", 1.1f); assertTrue(a.shows("Let Zawiya update itself")); assertEquals("Zawiya 0.3.2 is ready.", give(me.copy(code = 5, name = "0.3.2"))); a.draw(); shot(a, "78_update_ready", 1.2f); assertTrue(a.shows("0.3.2 is ready"))
            val nm = shadowOf(App.app.getSystemService(android.app.NotificationManager::class.java)); Updates.looking = false; Updates.offer(App.app); assertTrue("without permission it says so once", nm.allNotifications.any { it.extras.getString("android.title") == "Zawiya 0.3.2 is ready" })
            shadowOf(App.app.packageManager).setCanRequestPackageInstalls(true)
            at("2026-12-29T15:12"); assertNotNull(Engine.lock()); Updates.offer(App.app); assertEquals("never during a lock", 0L, App.prefs.updateTried)
            at("2026-12-29T14:00"); Updates.looking = true; Updates.offer(App.app); assertEquals("never while he's in it", 0L, App.prefs.updateTried)
            Updates.looking = false; Updates.offer(App.app); assertEquals("then by itself", 5L, App.prefs.updateTried)
            Updates.done(App.app); assertNull(Updates.ready(App.app)); assertTrue(nm.allNotifications.any { it.extras.getString("android.title") == "Zawiya is now 0.3.1" })
            file = me.copy(code = 6, name = "0.3.3"); val b = Robolectric.buildActivity(MainActivity::class.java, Intent(App.app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("application/vnd.android.package-archive").putExtra(Intent.EXTRA_STREAM, u)).setup().get(); wait("sharing the file opens Updates") { b.shows("0.3.3 is ready") }
        } finally { Updates.own = own; Updates.read = read; Updates.looking = false }
    }

    @Test fun updatesFromThePage() {
        val me = Update.Found("com.samisalah.zawiya", 5, "0.4.0", setOf("key")); var tag: String? = null; val asked = ArrayList<String>(); val own = Updates.own; val read = Updates.read; val net = Updates.net
        Updates.own = { me }; Updates.read = { _, _ -> me.copy(code = 6, name = "0.4.1") }
        Updates.net = object : Updates.Net {
            override fun latest() = tag?.let { "${Update.HOME}/releases/tag/$it" } ?: "${Update.HOME}/releases"
            override fun <T> open(url: String, f: (java.io.InputStream) -> T): T { asked += url; return f((if (url.endsWith(".txt")) "Bigger letters." else "an app").byteInputStream()) }
        }
        try {
            fun look(): String { var s = ""; Updates.check(App.app, true) { s = it }; wait("an answer") { s.isNotEmpty() }; return s }
            assertEquals("No newer version yet.", look()); tag = "v0.4.0"; assertEquals("You have the newest.", look()); assertTrue("nothing is downloaded for that", asked.isEmpty())
            tag = "v0.4.1"; assertEquals("Zawiya 0.4.1 is ready.", look()); assertEquals(listOf(Update.file("v0.4.1"), Update.news("v0.4.1")), asked); assertEquals("0.4.1", Updates.ready(App.app)?.name)
            assertEquals("it isn't downloaded twice", "Zawiya 0.4.1 is ready.", look()); assertEquals(2, asked.size)
            val a = main(MainActivity.APPS, "updates"); assertTrue(a.shows("Bigger letters.")); shot(a, "79_update_page", 1.3f)
            App.prefs.updateLook = false; App.prefs.updateAt = 0; Updates.check(App.app); assertEquals("off means off", 0L, App.prefs.updateAt)
        } finally { Updates.own = own; Updates.read = read; Updates.net = net }
    }

    // ---- for everyone ----

    @Test fun suggestions() {
        val a = main(MainActivity.APPS); a.press("Suggestions"); shot(a, "80_suggest", 1.2f); a.press("Send it"); assertNull("not an empty one", shadowOf(a).nextStartedActivity)
        a.type("A widget with all five prayers"); a.press("Something’s wrong"); assertTrue("switching keeps the words", (find(a.window.decorView) { it is EditText } as EditText).text.toString() == "A widget with all five prayers"); a.press("An idea"); a.press("Send it")
        shadowOf(a).nextStartedActivity.let { assertEquals(Intent.ACTION_VIEW, it.action); assertEquals(Suggest.link(Suggest.Kind.IDEA, "A widget with all five prayers", "", ""), it.dataString) }
        a.press("Vote on what’s next"); assertEquals(Suggest.VOTES, shadowOf(a).nextStartedActivity.dataString)
        val b = main(room = "adhkar morning"); b.press("Where Al-Ikhlas comes from"); b.press("Something wrong here? Tell us"); settle(); assertTrue("a mistake in a text starts written", (find(b.window.decorView) { it is EditText } as EditText).text.toString().startsWith("Al-Ikhlas, Quran 112"))
        val c = main(MainActivity.APPS, "about"); shot(c, "81_about", 2f); assertTrue(c.shows("no ads")); c.press("The code"); assertEquals(Update.HOME, shadowOf(c).nextStartedActivity.dataString)
    }

    @Test fun daysWithoutPrayer() {
        at("2026-12-29T15:12"); assertNotNull(Engine.lock()); val a = main(MainActivity.ZAWIYA, "addons"); assertFalse(a.shows("I’m not praying these days")); a.press("Days without prayer"); a.press("I’m not praying these days"); assertTrue(Engine.resting); shot(a, "82_rest", 2.6f)
        assertNull("the phone opens", Engine.lock()); assertEquals("prayed ones stay prayed", "mosque", App.store.prayers("2026-12-29")["2026-12-29/dhuhr"]?.how)
        for (x in listOf("2026-12-29T17:40", "2026-12-29T21:00", "2026-12-30T06:30", "2026-12-30T13:00", "2026-12-31T12:40")) { at(x); assertNull("nothing closes at $x", Engine.lock()) }
        assertEquals("nothing is missed or owed", emptyMap<String, Int>(), App.store.missedSince("2026-12-29")); assertTrue(main().shows("Not praying these days")); main().let { shot(it, "83_rest_day", 1.4f); assertFalse("no sunnah prayers on the day either", it.shows("Four before") || it.shows("Witr") || it.shows("Tap when you have it")) }; assertTrue(main(room = "back").shows("Not these days"))
        main().press("I’m praying again: Not praying these days"); assertFalse(Engine.resting); assertNotNull("the prayer whose time it is comes back", Engine.lock()); assertEquals("and only that one", Engine.EXCUSED, App.store.prayers("2026-12-30")["2026-12-31/fajr"]?.how)
        App.prefs.restOn = false; App.prefs.strict = true; main(MainActivity.ZAWIYA, "addons").press("Days without prayer"); assertFalse("it isn't a way around strict mode", App.prefs.restOn)
    }

    @Test fun someoneNew() {
        App.app.getSharedPreferences("zawiya", 0).edit().remove("masajid").remove("method").remove("lat").remove("lng").commit(); Engine.timesChanged(); at("2026-12-29T15:12")
        assertFalse(App.prefs.placed); assertNull("nothing locks before it knows where they are", Engine.lock()); val a = main(); assertTrue(a.shows("Where are you?")); assertFalse("and shows no times", a.shows("Fajr")); shot(a, "75_new")
        App.prefs.lat = 51.5074; App.prefs.lng = -.1278; Engine.timesChanged(); assertTrue(main(room = "setup").shows("Check your prayer times")); val b = main(room = "times"); shot(b, "76_times", 1.6f); assertFalse(App.prefs.picked); b.press("These are right"); assertTrue(App.prefs.picked)
        val l = main(); l.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("", "- Call home\n* Buy dates\n\n[ ] Return the books")); l.open("apps"); l.fromUnload(); l.press("Paste what I copied"); assertEquals(setOf("Call home", "Buy dates", "Return the books"), App.store.tasks().map { it.title }.toSet())
    }

    /** 0.2.0 and 0.3.0 leave any installer page with "Zawiya" on it, so the name there has to be spelled so that search misses it. */
    @Test fun getsPastTheOldStrictMode() {
        val pm = App.app.packageManager; val label = App.app.applicationInfo.loadLabel(pm).toString()
        assertFalse(label, label.lowercase().contains("zawiya")); assertEquals("Zāwiya", label)
        assertEquals("the home screen still says Zawiya", "Zawiya", pm.getActivityInfo(android.content.ComponentName(App.app, MainActivity::class.java), 0).loadLabel(pm).toString())
    }

    @Test fun warnings() {
        val nm = shadowOf(App.app.getSystemService(android.app.NotificationManager::class.java)); fun said() = nm.allNotifications.map { it.extras.getString("android.title") }
        at("2026-12-29T15:01"); com.samisalah.zawiya.guard.Beat.run(App.app); assertTrue("ten minutes before Asr", said().any { it == "Asr is at 3:11 PM" })
        at("2026-12-29T15:11"); com.samisalah.zawiya.guard.Beat.run(App.app); assertTrue("and the adhan itself", said().any { it == "Asr" })
        at("2026-12-29T14:00"); Engine.fromUnload(unload); com.samisalah.zawiya.guard.Beat.run(App.app); val n = nm.allNotifications.first { it.extras.getString("android.title") == "Send the flag design proof" }; assertEquals("Start, close the phone", n.actions.single().title)
        com.samisalah.zawiya.guard.BeatReceiver().onReceive(App.app, Intent(com.samisalah.zawiya.guard.BeatReceiver.FOCUS + "t1")); assertTrue("and it does", Engine.lock() is Lock.Focus); Engine.stopFocus()
        App.prefs.backHome = "2026-12-29"; at("2026-12-29T09:00"); assertTrue(main().shows("Two rakat at the masjid")); assertTrue("sunrise window is on the day", main().shows("No voluntary prayer until 7:46"))
    }

    @Test fun fixingAPrayer() {
        val a = main(); a.press("Dhuhr"); a.press("I prayed it at home"); assertEquals("home", App.store.prayers("2026-12-29")["2026-12-29/dhuhr"]?.how)
        a.press("Undo"); assertEquals("mosque", App.store.prayers("2026-12-29")["2026-12-29/dhuhr"]?.how)
        a.press("Dhuhr"); a.press("I haven’t prayed it yet"); assertNull(App.store.prayers("2026-12-29")["2026-12-29/dhuhr"]?.doneAt); assertNotNull("and the phone closes for it", Engine.lock())
    }

    @Test fun makeUpsAreAnExtra() {
        assertFalse("off until he turns them on", Engine.makeUpsOn()); assertFalse(main(MainActivity.ZAWIYA).shows("make up")); assertFalse(main().shows("make up"))
        val a = main(room = "makeups"); a.press("Work it out"); a.press("Set them all"); assertEquals(365 * 5, Engine.owed().values.sum()); assertTrue(Engine.makeUpsOn())
    }

    // ---- phone and apps ----

    @Test fun phoneAndApps() {
        seed(); classes(); shot(main(MainActivity.PHONE), "60_phone", 1.6f); shot(main(MainActivity.APPS), "61_apps", 2f)
        for ((i, r) in listOf("calendars", "masjid", "day", "ask", "extras", "closed", "strict", "learned", "data", "lights", "setup").withIndex()) shot(main(MainActivity.APPS, r), "${62 + i}_$r", if (r == "masjid") 2.2f else if (r == "closed") 1.5f else 1.1f)
    }

    @Test fun nothingPersonalIsBuiltIn() {
        App.prefs.masajid = emptyList(); App.prefs.lat = ICC.lat; App.prefs.lng = ICC.lng; Engine.timesChanged()
        val s = Engine.slots(today); assertTrue("no iqamah without a masjid", s.all { it.iqamahs.isEmpty() }); assertNull(Engine.timetable().lastDay)
        val a = main(); assertFalse(a.shows("ICC")); assertTrue(a.shows("Finish setting up")); assertEquals(0, App.store.tasks().size)
        a.open("masjid"); assertTrue(a.shows("Add my masjid")); shot(a, "76_masjid_new")
    }

    @Test fun placesFromText() {
        val a = main(); assertEquals(33.424 to -111.936, a.places.numbers("33.424, -111.936")); assertEquals(33.424 to -111.936, a.places.numbers("https://www.google.com/maps/@33.424,-111.936,17z")); assertNull(a.places.numbers("the gym"))
        a.press("Add"); a.press("Somewhere to be"); a.type("Gym"); val f = ArrayList<EditText>(); fun all(v: View) { if (v is EditText) f += v; if (v is ViewGroup) for (i in 0 until v.childCount) all(v.getChildAt(i)) }; all(a.window.decorView)
        f.last().setText("33.41, -111.92"); f.first().setText("Gym"); shot(a, "77_place"); a.press("Search"); assertEquals("Gym", App.prefs.spots.single().name); assertTrue(a.shows("What’s at Gym?"))
    }

    // ---- keeping what was there ----

    private fun old(version: Int, f: (android.database.sqlite.SQLiteDatabase) -> Unit): Store {
        val c = RuntimeEnvironment.getApplication(); App.store.close(); c.deleteDatabase("zawiya.db")
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(c.getDatabasePath("zawiya.db"), null).use { db -> f(db); db.version = version }
        return Store(c)
    }
    private fun first(db: android.database.sqlite.SQLiteDatabase) {
        for (s in FIRST) db.execSQL(s)
        db.execSQL("INSERT INTO qada VALUES('2026-12-28', 'fajr', 7)")
    }

    @Test fun updateFromTheFirstVersion() { old(1, ::first).use { s -> assertEquals(7, s.qada("2026-12-28")["fajr"]); assertEquals(0, s.tasks().size); assertEquals(emptyMap<String, String>(), s.kept("2026-12-28")); assertEquals(0, s.timed().size) } }

    @Test fun updateFromTheOneOnHisPhone() {
        old(2) { db ->
            first(db)
            for (s in SECOND) db.execSQL(s)
            db.execSQL("INSERT INTO task(id, title, mins, due, prio, doing, unload, done) VALUES('a', 'Still here', 30, '2026-12-30', 1, 0, 1, NULL)"); db.execSQL("INSERT INTO task(id, title, mins, due, prio, doing, unload, done) VALUES('b', 'Finished', 30, NULL, 2, 0, 0, '2026-12-28')")
            db.execSQL("INSERT INTO kept VALUES('2026-12-28', 'tilawah', 'done')")
        }.use { s ->
            assertEquals("Still here", s.tasks().single().title); assertEquals(listOf("Finished"), s.finished("2026-12-28").map { it.second }); assertEquals("done", s.kept("2026-12-28")["tilawah"]); assertEquals(7, s.qada("2026-12-28")["fajr"])
            s.finishTask("a", "2026-12-29", Why.UNREAL); assertEquals("Still here", s.cleared("2026-12-29").single().second)
        }
        App.app.getSharedPreferences("zawiya", 0).edit().remove("masajid").remove("method").remove("since").commit(); App.prefs.settle { Engine.shipped.first().first }; assertEquals("the masjid that was built in stays", "ICC Tempe", App.prefs.masajid.single().name); assertEquals(Method.MASJID, App.prefs.method)
        App.prefs.masajid = emptyList(); App.app.getSharedPreferences("zawiya", 0).edit().remove("masajid").commit(); App.prefs.settle { Engine.shipped.first().first }; assertTrue("a new phone is never given someone else's masjid", App.prefs.masajid.isEmpty())
    }

    @Test fun aCopyBringsEverythingBack() {
        Engine.fromUnload(unload); App.prefs.homeUrl = "http://lights/secret"; App.prefs.spots = listOf(Spot("g", "Gym", 1.0, 2.0)); App.store.keep("2026-12-28", "tilawah", "done"); Engine.madeUp(Prayer.FAJR)
        val was = Copy.save(); assertFalse("the lights address stays out", "secret" in was)
        App.store.tasks().forEach { App.store.dropTask(it.id) }; App.prefs.spots = emptyList(); App.prefs.masajid = emptyList()
        Copy.bring(was); assertEquals(5, App.store.tasks().size); assertEquals("Gym", App.prefs.spots.single().name); assertEquals("ICC Tempe", App.prefs.masajid.single().name); assertEquals("http://lights/secret", App.prefs.homeUrl); assertEquals(2009, Engine.owed().values.sum())
        try { Copy.bring("{\"a\":1}"); error("took a file that isn't a copy") } catch (e: IllegalArgumentException) { }
        assertEquals("and nothing changed", 5, App.store.tasks().size)
        assertTrue("SUMMARY:" in Copy.ics(Engine.planDay(today)))
    }

    @Test fun strictTakesADay() {
        App.prefs.strict = true; Engine.askRelease(); assertFalse(Engine.releaseReady())
        at("2026-12-30T13:59"); assertFalse(Engine.releaseReady()); at("2026-12-30T14:00"); assertTrue(Engine.releaseReady())
        Engine.release(); assertFalse(App.prefs.strict)
    }

    // ---- languages ----

    /** The main screens and the closed phone in every other language, with a picture of each. */
    @Test fun languages() {
        classes()
        for (l in Lang.entries.drop(1)) {
            App.app.speak(l); assertEquals(l, Words.lang); at("2026-12-29T14:00"); Engine.timesChanged()
            val a = main(); assertEquals(if (l.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR, find(a.window.decorView) { it is android.widget.ScrollView }!!.layoutDirection)
            shot(a, "${l.id}_day", 2f); shot(main(MainActivity.ZAWIYA), "${l.id}_zawiya", 1.6f); shot(main(MainActivity.PHONE), "${l.id}_phone"); shot(main(MainActivity.APPS), "${l.id}_apps", 2f)
            shot(main(MainActivity.ZAWIYA, "adhkar after"), "${l.id}_adhkar", 1.6f); shot(main(MainActivity.APPS, "masjid"), "${l.id}_masjid", 1.6f); shot(main(MainActivity.APPS, "language"), "${l.id}_language")
            at("2026-12-29T15:12"); lockShot("${l.id}_lock"); App.store.putPrayer("2026-12-29/asr", Rec(Plan.HOME)); at("2026-12-29T15:25"); lockShot("${l.id}_oath"); App.store.putPrayer("2026-12-29/asr", Rec())
        }
        // a picked language is remembered by Android, and going back to the phone's own works
        App.app.pick(Lang.TR); assertEquals(Lang.TR, App.app.picked); App.app.pick(null); assertNull(App.app.picked); assertEquals(Lang.EN, Words.lang)
    }

    @Test fun theWidget() { classes(); val v = NextWidget.view(App.app).apply(App.app, android.widget.FrameLayout(App.app)); assertTrue(texts(v).any { it.startsWith("Asr, 3:") }) }

    private companion object {
        /** The storage exactly as versions 0.1 and 0.2 made it. */
        val FIRST = listOf(
            "CREATE TABLE prayer(k TEXT PRIMARY KEY, plan TEXT NOT NULL, iqamah INTEGER, arrived INTEGER, done INTEGER, how TEXT)",
            "CREATE TABLE qada(day TEXT NOT NULL, prayer TEXT NOT NULL, n INTEGER NOT NULL, PRIMARY KEY(day, prayer))",
            "CREATE TABLE exits(day TEXT NOT NULL, at INTEGER NOT NULL, reason TEXT NOT NULL)",
            "CREATE TABLE session(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, at INTEGER NOT NULL, pkg TEXT NOT NULL, kind TEXT NOT NULL, who TEXT, secs INTEGER NOT NULL)",
            "CREATE TABLE used(day TEXT NOT NULL, pkg TEXT NOT NULL, secs INTEGER NOT NULL, PRIMARY KEY(day, pkg))",
            "CREATE TABLE outbox(id INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER NOT NULL, body TEXT NOT NULL)",
        )
        val SECOND = listOf(
            "CREATE TABLE task(id TEXT PRIMARY KEY, title TEXT NOT NULL, mins INTEGER, due TEXT, prio INTEGER NOT NULL, doing INTEGER NOT NULL, done TEXT, unload INTEGER NOT NULL)",
            "CREATE TABLE event(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, s INTEGER NOT NULL, e INTEGER NOT NULL)",
            "CREATE TABLE kept(day TEXT NOT NULL, item TEXT NOT NULL, how TEXT NOT NULL, PRIMARY KEY(day, item))",
            "CREATE TABLE added(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, item TEXT NOT NULL, title TEXT NOT NULL, s INTEGER NOT NULL, e INTEGER NOT NULL, done INTEGER NOT NULL DEFAULT 0)",
            "CREATE TABLE closed(day TEXT NOT NULL, item TEXT NOT NULL, PRIMARY KEY(day, item))",
            "CREATE TABLE reflection(day TEXT PRIMARY KEY, words TEXT NOT NULL)",
        )
    }
}
