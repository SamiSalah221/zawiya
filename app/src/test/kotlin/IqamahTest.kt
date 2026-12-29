import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.IqRule
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Masjidal
import com.samisalah.zawiya.core.Row
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.MasjidTimes
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Following a masjid's own times, and setting them by hand. */
class IqamahTest : Phone() {
    private fun posted(asr: String = "16:00", from: String = "2026-12-28"): Masjidal.Posted {
        val a = LocalDate.parse("2026-12-28"); fun x(s: String) = LocalTime.parse(s)
        return Masjidal.Posted("ICC Tempe", "", (0L..40L).associate { n -> val d = a.plusDays(n); d to Row(listOf("06:02", "12:30", "15:11", "17:29", "18:43").map(::x), listOf(x("06:30"), x("13:00"), if (d.toString() >= from) x(asr) else x("16:00"), x("17:36"), if (n >= 17) x("19:15") else x("19:00")), x("07:31")) }, listOf(x("12:30"), x("13:30")))
    }

    @Test fun followsWhatIsPosted() {
        assertEquals("the masjid that ships with its number is followed", "wLVOJlAJ", MasjidTimes.id()); MasjidTimes.keep("wLVOJlAJ", posted())
        assertEquals("4:00", Engine.bare(Engine.slots(today)[2].iqamahs[0])); assertEquals("a khutbah the feed leaves out stays", 3, Engine.slots(LocalDate.parse("2027-01-01"))[1].iqamahs.size)
        MasjidTimes.keep("wLVOJlAJ", posted("16:20", "2026-12-29")); assertEquals("what's posted now wins over the copy in the app", "4:20", Engine.bare(Engine.slots(today)[2].iqamahs[0]))
        val a = main(MainActivity.APPS, "iqamah"); shot(a, "95_iqamah", 1.7f); assertTrue(a.shows("Stays at 4:20 PM until they move it")); assertTrue(a.shows("7 minutes after the adhan")); assertTrue(a.shows("Isha 7:15 PM")); assertTrue(main(MainActivity.APPS, "masjid").shows("Followed live"))
        App.app.speak(Lang.AR); shot(main(MainActivity.APPS, "iqamah"), "95_iqamah_ar", 1.7f); App.app.speak(Lang.EN)
        a.press("Stop following it"); a.press("Stop following it"); assertNull(MasjidTimes.id()); assertEquals("back to the copy that came with the app", "4:00", Engine.bare(Engine.slots(today)[2].iqamahs[0])); shot(main(MainActivity.APPS, "iqamah"), "95_iqamah_find", 1.7f)
    }

    @Test fun setByHand() {
        val a = main(MainActivity.APPS, "iqamah"); a.press("Dhuhr"); a.press("At a set time"); shot(a, "95_iqamah_set"); a.press("More: iqamah time"); assertEquals("1:05", Engine.bare(Engine.slots(today)[1].iqamahs[0])); a.press("Done")
        App.prefs.iqamahMine = listOf(null, null, IqRule(null, 25), null, null); Engine.timesChanged(); val far = LocalDate.parse("2027-04-05"); Engine.slots(far)[2].let { assertEquals(it.adhan + 25 * 60_000L, it.iqamahs[0]); assertFalse(it.estimated) }
        assertTrue("the rest is said to be about", Engine.slots(far)[0].estimated)
    }

    @Test fun findsIt() {
        MasjidTimes.fetch = { u -> if ("masjidal.com" in u) """{"data":{"salah":[{"date":"Tuesday, Dec 29, 2026","fajr":"6:02AM","sunrise":"7:31AM","zuhr":"12:30PM","asr":"3:11PM","maghrib":"5:29PM","isha":"6:43PM"}],"iqamah":[{"date":"Tuesday, Dec 29, 2026","fajr":"6:30AM","zuhr":"1:15PM","asr":"4:00PM","maghrib":"5:36PM","isha":"7:00PM"}],"masjid_info":{"name":"A Masjid","location":"1 Main St"}}}""" else "<iframe src=\"https://timing.athanplus.com/masjid/widgets/embed?theme=1&masjid_id=AbCdEfGh\">" }
        var got: MasjidTimes.Found? = null; var why = ""; fun wait(s: String) { got = null; why = "…"; MasjidTimes.find(s) { f, w -> got = f; why = w }; repeat(100) { if (why == "…") { Thread.sleep(20); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() } } }
        wait("amasjid.org"); assertEquals(why, "AbCdEfGh", got?.id); assertEquals("A Masjid", got?.posted?.name); MasjidTimes.follow(got!!); assertEquals("AbCdEfGh", MasjidTimes.id()); assertEquals("1:15", Engine.bare(Engine.slots(today)[1].iqamahs[0]))
        MasjidTimes.fetch = { "<html>Powered by Masjidal</html>" }; wait("amasjid.org"); assertNull(got); assertTrue(why, "doesn’t show its number" in why); wait("not a link"); assertNull(got)
        MasjidTimes.fetch = { error("no internet") }; wait("amasjid.org"); assertNull(got); assertTrue(why, "Check the link" in why); assertEquals("a failed look keeps the last times", "1:15", Engine.bare(Engine.slots(today)[1].iqamahs[0]))
    }
}
