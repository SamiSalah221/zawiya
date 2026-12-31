import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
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
        App.store.tasks().single().let { assertEquals("asr", it.part); assertEquals(today, it.due) }
    }

    @Test fun addToAPartLightsItsSun() {
        at("2026-12-29T09:00")
        val a = main(); a.tasks.add("maghrib"); settle(); sheet(a, "plus_add_maghrib")
        assertTrue(a.view("sun-maghrib")!!.isSelected)
    }

    @Test fun withNoSunItWaits() {
        val a = main(); a.press("Add"); a.type("Read about wudu"); a.press("Keep it for later")
        App.store.tasks().single().let { assertNull(it.part); assertNull(it.due) }
    }

    @Test fun aPassedPartMeansTomorrow() {
        val a = main(); a.press("Add"); a.type("Stretch"); a.view("sun-fajr")?.performClick(); settle(); sheet(a, "plus_add_passed")
        a.press("Put it on tomorrow’s Fajr")
        App.store.tasks().single().let { assertEquals("fajr", it.part); assertEquals(today.plusDays(1), it.due) }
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
}
