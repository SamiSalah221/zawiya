import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The line on a prayer's sheet and the pages behind it. */
class RecitedTest : Phone() {
    @Test fun fromAPrayersSheet() {
        val a = main(room = "prayers"); a.press("Asr"); assertTrue(a.shows("What the Prophet ﷺ recited") && a.shows("Nothing is fixed for this prayer")); shot(a, "recited_sheet")
        a.press("What the Prophet ﷺ recited"); assertTrue(a.shows("Nothing is fixed for Asr.") && a.shows("Behind an imam") && a.shows("Al-Buruj, At-Tariq") && a.shows("How long he recited")); shot(a, "recited_asr", 2.4f)
        a.press("Every prayer and time"); assertTrue(a.shows("Two rakat after tawaf") && a.shows("day of the week")); shot(a, "recited_all", 2f)
        a.press("Two rakat after tawaf"); assertTrue(a.shows("Al-Kafirun, Al-Ikhlas")); assertFalse("no imam line for this one", a.shows("Behind an imam")); shot(a, "recited_tawaf")
    }

    @Test fun friday() {
        val a = main(MainActivity.ZAWIYA, "recited jumuah 2027-01-01"); assertTrue(a.shows("Al-Jumu’ah, Al-Munafiqun") && a.shows("On Friday, from the minbar")); shot(a, "recited_jumuah", 3f)
        val b = main(MainActivity.ZAWIYA, "recited fajr 2027-01-01"); assertTrue(b.shows("As-Sajdah, Al-Insan") && b.shows("Bukhari 891")); shot(b, "recited_friday_fajr", 2.4f)
    }

    @Test fun rightToLeft() {
        for (l in listOf(Lang.AR, Lang.UR, Lang.FA)) { App.app.speak(l); shot(main(MainActivity.ZAWIYA, "recited isha 2026-12-29"), "recited_${l.id}", 2.4f) }
    }
}
