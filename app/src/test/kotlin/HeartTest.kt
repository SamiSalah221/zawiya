import android.app.Activity
import android.app.NotificationManager
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Dua
import com.samisalah.zawiya.core.HeartTexts
import com.samisalah.zawiya.core.Kept
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Heart
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

/** The dua list, what stayed from the khutbah, and dhikr through the day, on a made up phone. */
class HeartTest : Phone() {
    private val nm get() = shadowOf(App.app.getSystemService(NotificationManager::class.java))
    private fun told() = nm.allNotifications.flatMap { n -> listOf("android.title", "android.text", "android.title.big", "android.bigText").mapNotNull { n.extras.getCharSequence(it)?.toString() } }
    private fun Activity.fields(): List<EditText> { val out = ArrayList<EditText>(); fun all(v: View) { if (v is EditText) out += v; if (v is ViewGroup) for (i in 0 until v.childCount) all(v.getChildAt(i)) }; all(window.decorView); return out }
    private fun people() { App.prefs.duas = listOf(Dua("a", "Yusuf", "his exam on Thursday", LocalDate.parse("2026-12-31"), 1), Dua("b", "Maryam", made = 2), Dua("c", "Grandfather", "his health", made = 3), Dua("d", "Bilal", made = 4), Dua("e", "Hana", "a safe trip", LocalDate.parse("2026-12-20"), 5)) }

    // ---- the dua list ----

    @Test fun addingSomeone() {
        val a = day(); a.press("Add"); a.press("Someone to make dua for"); shot(a, "heart_add")
        a.press("Add to the list"); assertTrue("it needs a name", App.prefs.duas.isEmpty())
        a.fields().let { it[0].setText("Yusuf"); it[1].setText("his exam on Thursday") }; a.press("A week"); assertEquals("changing the day keeps what's written", "Yusuf", a.fields()[0].text.toString()); a.press("Add to the list")
        App.prefs.duas.single().let { assertEquals("Yusuf", it.name); assertEquals("his exam on Thursday", it.about); assertEquals(LocalDate.parse("2027-01-05"), it.until) }
        assertTrue(a.shows("Yusuf is on your dua list")); a.press("Back"); a.press("Back"); a.press("Pray"); a.press("The tree"); assertTrue("behind Pray", a.shows("The dua list")); shot(a, "heart_doors", 1.4f)
        a.press("The dua list"); assertTrue(a.shows("until Jan 5")); a.press("Yusuf"); a.press("Take off the list"); assertTrue(App.prefs.duas.isEmpty()); a.press("Undo"); assertEquals(1, App.prefs.duas.size)
    }

    @Test fun theDuaRoom() {
        assertFalse("nothing under the doors until there's someone", main(MainActivity.ZAWIYA).shows("The dua list"))
        val e = main(MainActivity.ZAWIYA, "adhkar"); assertTrue("but it can be found", e.shows("The dua list")); e.press("The dua list"); shot(e, "heart_dua_empty")
        people(); val a = main(MainActivity.ZAWIYA, "duas"); assertTrue(a.shows("Past") && a.shows("Hana") && a.shows("Abu Dawud 521")); shot(a, "heart_duas", 1.5f)
        a.press("Hana"); shot(a, "heart_dua_back"); a.press("Always"); a.press("Save"); assertNull(App.prefs.duas.last().until); assertFalse("back from the past", a.shows("Past"))
        assertTrue("in a copy", "his exam on Thursday" in Copy.save()); val was = App.prefs.duas; val copy = Copy.save(); App.prefs.duas = emptyList(); Copy.bring(copy); assertEquals(was, App.prefs.duas)
    }

    @Test fun betweenTheAdhanAndTheIqamah() {
        people(); assertFalse(day().shows("Make dua for"))
        at("2026-12-29T15:20"); val a = day(); assertTrue(a.shows("Make dua for") && a.shows("Yusuf") && a.shows("Maryam") && a.shows("Grandfather")); assertFalse("a few at a time", a.shows("Bilal")); assertFalse("not the past ones", a.shows("Hana")); shot(a, "heart_day", 1.6f)
        a.press("Yusuf"); assertTrue(a.shows("Yusuf. his exam on Thursday. Said")); a.press("Yusuf"); assertFalse("a second tap takes it back", a.shows("Yusuf. his exam on Thursday. Said"))
        for (x in listOf("Yusuf", "Maryam", "Grandfather")) a.press(x); assertTrue("then the next", a.shows("Bilal")); assertFalse(a.shows("Maryam"))
        at("2026-12-29T16:00"); assertNull(Heart.between()); assertFalse("gone at the iqamah", day().shows("Make dua for"))
        at("2026-12-29T17:30"); day().let { assertTrue("the ones who waited longest come first at Maghrib", it.shows("Yusuf") && it.shows("Maryam")) }
    }

    @Test fun onTheClosedPhone() {
        people(); at("2026-12-29T15:12"); val l = lockShot("heart_lock_ask"); val all = texts(l); fun where(s: String) = all.indexOfFirst { it.startsWith(s) }
        assertTrue("below everything he has to do", where("Masjid or home?") in 0 until where("Praying at home") && where("Praying at home") < where("Make dua for")); assertTrue(all.any { "Abu Dawud 521" in it })
        assertTrue(tap(l, "Maryam")); assertTrue(App.prefs.duas[1].said > 0); assertTrue(texts(l).any { it == "Maryam. Said" })
        App.store.putPrayer("2026-12-29/asr", Rec(Plan.HOME)); at("2026-12-29T15:25"); lockShot("heart_lock_home").let { assertTrue(texts(it).any { x -> x.startsWith("Wallahi, I have prayed Asr") } && texts(it).any { x -> x == "Make dua for" }) }
        // the screen that's already up changes by itself when the adhan comes, and again at the iqamah
        App.store.putPrayer("2026-12-29/asr", Rec(Plan.HOME, doneAt = App.now(), how = "home")); at("2026-12-29T17:00"); val m = lockShot("heart_lock_before"); assertFalse("not before the adhan", texts(m).any { it == "Make dua for" })
        at("2026-12-29T17:30"); m.update(Engine.lock()!!, null, App.now()); assertTrue(texts(m).any { it == "Make dua for" }); at("2026-12-29T17:36"); m.update(Engine.lock()!!, null, App.now()); assertFalse(texts(m).any { it == "Make dua for" })
        App.prefs.duas = emptyList(); at("2026-12-29T17:31"); assertFalse("nobody, nothing", texts(lockShot("x")).any { it == "Make dua for" })
    }

    @Test fun withNoMasjid() {
        people(); App.prefs.lat = ICC.lat; App.prefs.lng = ICC.lng; App.prefs.masajid = emptyList(); Engine.timesChanged()
        at("2026-12-29T15:25"); assertNotNull(Heart.between()); at("2026-12-29T15:35"); assertNull("twenty minutes", Heart.between())
    }

    @Test fun namesStayHere() {
        people(); App.prefs.momentsOn = true; App.prefs.momentsEvery = 1
        for (x in listOf("2026-12-29T15:00", "2026-12-29T15:12", "2026-12-29T15:30", "2026-12-29T17:20", "2026-12-29T17:30", "2026-12-29T22:01")) { at(x); Beat.run(App.app) }
        assertTrue(told().isNotEmpty()); for (p in App.prefs.duas) assertFalse("${p.name} is in a notification", told().any { p.name in it })
    }

    // ---- what stayed ----

    @Test fun afterJumuah() {
        at("2027-01-01T15:20"); assertFalse("not while a khutbah may be going", day().shows("What stayed with you")); at("2027-01-01T15:26")
        val a = day(); assertTrue(a.shows("What stayed with you from the khutbah?")); shot(a, "heart_friday", 2f); a.press("Write a line"); a.type("Call your parents before they ask"); shot(a, "heart_write"); a.press("Keep it")
        assertEquals(listOf(Kept(LocalDate.parse("2027-01-01"), "Call your parents before they ask")), App.prefs.khutbahs); assertFalse("once", a.shows("What stayed with you from the khutbah?"))
        at("2027-01-05T14:00"); assertFalse("rests until Tuesday evening", day().shows("From Friday’s khutbah"))
        at("2027-01-05T18:00"); val b = day(); assertTrue(b.shows("From Friday’s khutbah") && b.shows("Call your parents before they ask")); shot(b, "heart_midweek", 1.6f); b.press("Not yet"); assertFalse(b.shows("From Friday’s khutbah")); b.press("Undo"); assertTrue(b.shows("From Friday’s khutbah"))
        at("2027-01-06T12:00"); val c = day(); c.press("Did it"); assertEquals("did", App.prefs.khutbahs[0].back); assertFalse(day().shows("From Friday’s khutbah"))
        App.prefs.khutbahs = App.prefs.khutbahs + Kept(LocalDate.parse("2026-12-25"), "Slow down in ruku"); val r = main(MainActivity.ZAWIYA, "khutbah"); assertTrue(r.shows("Slow down in ruku")); shot(r, "heart_khutbah"); r.press("Slow down in ruku"); r.type("Slow down in ruku and sujud"); r.press("Keep it"); assertTrue(r.shows("Slow down in ruku and sujud")); assertTrue("Slow down in ruku and sujud" in Copy.save())
    }

    @Test fun skippingTheQuestion() {
        at("2027-01-01T15:30"); val a = day(); a.press("Not this week"); assertFalse(a.shows("What stayed with you from the khutbah?")); assertFalse("not again that week", day().shows("What stayed with you from the khutbah?"))
        at("2027-01-08T15:30"); assertTrue("but the next Friday", day().shows("What stayed with you from the khutbah?")); App.prefs.fridayOn = false; assertFalse("and not with Friday extras off", day().shows("What stayed with you from the khutbah?"))
        App.prefs.fridayOn = true; App.store.putPrayer("2027-01-08/dhuhr", Rec(Plan.HOME, doneAt = App.now(), how = "home")); assertFalse("nor to someone who prayed at home", day().shows("What stayed with you from the khutbah?"))
    }

    @Test fun theMidweekReminder() {
        App.prefs.khutbahs = listOf(Kept(LocalDate.parse("2027-01-01"), "A private line")); App.prefs.startedAt = t("2027-01-05T18:10"); at("2027-01-05T18:12"); assertNull(Engine.lock())
        Beat.run(App.app); assertFalse("only for whoever asked", told().any { it == "From Friday’s khutbah" })
        App.prefs.khutbahTell = true; Beat.run(App.app); assertTrue(told().any { it == "From Friday’s khutbah" }); assertFalse("without his words", told().any { "private" in it }); assertEquals("2027-01-01", App.prefs.khutbahTold)
    }

    // ---- dhikr through the day ----

    @Test fun dhikrThroughTheDay() {
        assertFalse("off until it's turned on", App.prefs.momentsOn); assertNull(Heart.moment())
        val a = main(MainActivity.ZAWIYA, "addons"); a.press("Dhikr through the day"); assertTrue(App.prefs.momentsOn); a.press("1 h"); assertEquals(1, App.prefs.momentsEvery); shot(a, "heart_addons", 2.4f)
        fun ar() = told().firstOrNull { x -> HeartTexts.all.any { it.ar == x } }
        Beat.run(App.app); assertNull("not the same minute", ar()); at("2026-12-29T15:00"); Beat.run(App.app); assertEquals(HeartTexts.all[0].ar, ar()); assertEquals("m-glory", App.prefs.momentLast)
        at("2026-12-29T16:25"); assertNotNull(Engine.lock()); Beat.run(App.app); assertEquals("never while the phone is closed", "m-glory", App.prefs.momentLast)
        pray("2026-12-29/asr"); assertNull(Engine.lock()); Beat.run(App.app); assertEquals("a different one after it", "m-light", App.prefs.momentLast); Beat.run(App.app); assertEquals("and only once", "m-light", App.prefs.momentLast)
        a.press("Dhikr through the day"); assertFalse(App.prefs.momentsOn); assertNull(Heart.moment())
    }

    @Test fun openingOne() {
        val a = main(MainActivity.ZAWIYA, "dhikr"); shot(a, "heart_dhikr_all"); a.press("The four most loved phrases"); assertTrue(a.shows("Samurah ibn Jundub") && a.shows("Sahih Muslim 2137") && a.shows(HeartTexts.source("four").ar)); shot(a, "heart_dhikr", 2.6f)
        for (y in HeartTexts.all) { val b = main(MainActivity.ZAWIYA, "dhikr ${y.id}"); assertTrue(y.id, b.shows(y.ar) && y.src.all { b.shows(HeartTexts.source(it).story) }); b.press(y.name); assertEquals(1, App.prefs.said(today.toString(), "moments ${y.id}")) }
    }

    // ---- days without prayer, and other languages ----

    @Test fun daysWithoutPrayer() {
        people(); App.prefs.restOn = true; Engine.setRest(true); at("2026-12-29T15:20"); assertNull(Engine.lock()); assertTrue("the dua list stays", day().shows("Make dua for"))
        App.prefs.momentsOn = true; assertNotNull("so does the dhikr", Heart.moment()); at("2027-01-01T15:30"); Engine.lock(); assertTrue("and the khutbah line", day().shows("What stayed with you from the khutbah?"))
    }

    @Test fun inArabic() { App.app.speak(Lang.AR); people(); at("2026-12-29T15:20"); shot(day(), "heart_ar_day", 1.6f); lockShot("heart_ar_lock"); shot(main(MainActivity.ZAWIYA, "duas"), "heart_ar_duas", 1.5f) }
}
