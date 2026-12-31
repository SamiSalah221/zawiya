import android.content.Intent
import android.net.Uri
import android.widget.EditText
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Semester
import com.samisalah.zawiya.data.Link
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Semesters
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.TermView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate

/** The semester check, from a made up spring term. */
class SemesterTest : Phone() {
    @Before fun clean() = Semesters.forget()

    /** A spring term the way a school sends it: an evening class over Maghrib, a Friday lab at Jumu'ah, two that are fine, and an exam. */
    private fun spring() {
        fun week(id: String, title: String, day: String, from: String, to: String, by: String) = listOf("BEGIN:VEVENT", "UID:$id", "DTSTART;TZID=America/Phoenix:${day}T$from", "DTEND;TZID=America/Phoenix:${day}T$to", "RRULE:FREQ=WEEKLY;BYDAY=$by;UNTIL=20270430T235900Z", "SUMMARY:$title", "END:VEVENT")
        File(App.app.filesDir, "link-s.ics").writeText((listOf("BEGIN:VCALENDAR", "X-WR-CALNAME:Spring") + week("a", "Evening Pottery", "20270111", "163000", "191500", "MO,WE") + week("b", "Marine Biology Lab", "20270115", "120000", "131500", "FR") +
            week("c", "World History", "20270112", "090000", "101500", "TU,TH") + week("d", "Statistics", "20270112", "133000", "144500", "TU,TH") +
            listOf("BEGIN:VEVENT", "UID:e", "DTSTART;TZID=America/Phoenix:20270121T170000", "DTEND;TZID=America/Phoenix:20270121T190000", "SUMMARY:Placement exam", "END:VEVENT", "END:VCALENDAR")).joinToString("\r\n"))
        App.prefs.links = listOf(Link("s", "https://example.com/s.ics", "Spring", true, System.currentTimeMillis())); Calendars.forget(); Engine.tripsChanged()
    }

    /** The check runs on another thread, so this waits for it the way someone would. */
    private fun MainActivity.wait(s: String) { repeat(100) { settle(); if (shows(s)) return; Thread.sleep(50) }; assertTrue("never showed \"$s\"", shows(s)) }

    @Test fun nothingYet() {
        val a = main(MainActivity.APPS, "calendars"); a.press("Check my semester"); assertTrue(a.shows("Bring in your classes first")); shot(a, "semester_1_new")
        a.press("Type a class in"); a.press("Check it"); assertEquals("not without a name", 0, App.prefs.classes.size)
        a.type("Night Lab"); a.press("Check it"); assertEquals("or a day", 0, App.prefs.classes.size); a.press("Monday"); a.press("Wednesday"); shot(a, "semester_2_type"); a.press("Check it")
        App.prefs.classes.single().let { assertEquals("Night Lab", it.title); assertEquals(setOf(1, 3), it.days); assertEquals(9 * 60, it.start); assertEquals(today, it.first) }
        a.wait("1 class, and every prayer has room."); assertTrue("it's only for the check", Engine.planDay(LocalDate.parse("2026-12-30")).entries.none { it.title == "Night Lab" })
        a.press("1 class with room for every prayer"); a.press("Night Lab"); assertTrue(a.shows("Mon and Wed, 9:00 to 10:15 AM")); a.press("Remove it"); assertEquals(0, App.prefs.classes.size); a.press("Undo"); assertEquals(1, App.prefs.classes.size)
    }

    @Test fun theTerm() {
        spring(); val a = main(MainActivity.APPS, "semester"); a.wait("4 classes, 1 needs a plan and 1 more to know about."); shot(a, "semester_3_term", 1.9f)
        assertTrue(a.shows("The whole time for Maghrib falls inside it.")); assertTrue(a.shows("The 1:30 and 2:40 fit, the 12:30 doesn’t.")); assertTrue("the exam is on its own", a.shows("Placement exam")); assertFalse("the fine ones are folded", a.shows("World History"))
        a.press("2 classes with room"); assertTrue(a.shows("World History")); a.press("Evening Pottery"); assertTrue(a.shows("Mon and Wed, 4:30 to 7:15 PM")); assertTrue(a.shows("Step out for about 10 minutes"))
        val v = find(a.window.decorView) { it is TermView }; assertNotNull("the picture", v); assertTrue("${v!!.contentDescription}", v.contentDescription.startsWith("A picture of 16 weeks. Maghrib comes in at 5:")); shot(a, "semester_4_class", 1.6f)
        a.press("Leave it out of this check"); a.wait("3 classes, 1 to know about."); assertTrue(a.shows("1 thing left out")); a.press("1 thing left out. Bring back"); a.wait("4 classes, 1 needs a plan and 1 more")
        a.press("Check Jumu’ah"); a.wait("4 classes, 1 needs a plan."); assertFalse("for anyone who prays Dhuhr on Fridays", a.shows("The 1:30 and 2:40"))
    }

    @Test fun theEmail() {
        spring(); val a = main(MainActivity.APPS, "semester"); a.wait("4 classes"); a.press("Evening Pottery"); a.press("Write to the professor"); shot(a, "semester_5_email", 1.3f)
        assertTrue(a.shows("Dear Professor [last name],")); assertTrue(a.shows("the time for the sunset prayer (Maghrib) falls during class")); assertFalse("no choice of language in English", a.shows("Español"))
        val all = ArrayList<EditText>(); find(a.window.decorView) { if (it is EditText) all += it; false }; all.single { it.text.startsWith("Dear") }.let { it.setText(it.text.toString().replace("[last name]", "Rivers")) }
        a.draw(); assertTrue("what he changed stays", a.shows("Dear Professor Rivers,")); a.press("Open in my email app")
        shadowOf(a).nextStartedActivity.let { i -> assertEquals(Intent.ACTION_SENDTO, i.action); assertEquals("mailto", i.data!!.scheme); val body = Uri.decode(i.dataString!!.substringAfter("&body=")); assertTrue(body, body.startsWith("Dear Professor Rivers,\n\nMy name is [your name]")); assertTrue(Uri.decode(i.dataString).startsWith("mailto:?subject=A small request about Evening Pottery&")) }
        a.press("Copy it"); assertTrue(a.pasted()!!.startsWith("Dear Professor Rivers,")); a.press("Start over"); assertTrue(a.shows("Dear Professor [last name],"))
        a.back(); a.press("Write to a manager instead"); assertTrue(a.shows("Hi [name],"))
    }

    @Test fun rightToLeft() {
        spring(); App.app.speak(Lang.AR); val a = main(MainActivity.APPS, "semester"); a.wait("Evening Pottery"); shot(a, "semester_6_arabic", 1.9f)
        a.press("Evening Pottery"); shot(a, "semester_7_arabic_class", 1.6f)
        a.open("semester/letter/class/" + Semester.key("Evening Pottery", 990, 1155)); assertTrue("English first", a.shows("Dear Professor [last name],")); assertTrue(a.shows("English")); shot(a, "semester_8_arabic_email", 1.3f)
    }

    @Test fun aNewTermIsOfferedOnce() {
        val a = day(); assertFalse(a.shows("A new term is on your calendar")); spring()
        fun offer() = a.dayPage.warnings(today, false).firstOrNull { it.id == "semester" }
        for (i in 0 until 100) { a.draw(); settle(); if (offer() != null) break; Thread.sleep(30) }
        // the strip shows one thing at a time, and the permissions this phone lacks come first
        assertEquals("A new term is on your calendar", offer()!!.title); shot(a, "semester_9_offer"); offer()!!.tap(); settle(); a.wait("4 classes"); a.go(MainActivity.DAY); settle(); assertFalse("once is enough", a.shows("A new term is on your calendar"))
        App.prefs.semesterOffer = "2026-12-24"; a.draw(); assertFalse("and it goes away by itself", a.shows("A new term is on your calendar"))
    }

    @Test fun typedClassesAreInACopy() {
        val x = Semester.Typed("c1", "Late shift", setOf(5, 6), 22 * 60, 6 * 60, today, today.plusDays(90), true); App.prefs.classes = listOf(x); App.prefs.semesterRange = "2027-01-11 2027-05-07"
        val s = Copy.save(); App.prefs.classes = emptyList(); App.prefs.semesterRange = ""; Copy.bring(s); assertEquals(listOf(x), App.prefs.classes); assertEquals(LocalDate.parse("2027-01-11") to LocalDate.parse("2027-05-07"), Semesters.range())
        App.prefs.semesterRange = "2026-08-20 2026-12-04"; assertEquals("a term that's over goes back to the next 18 weeks", today, Semesters.range().first)
    }
}
