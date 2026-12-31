import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.ui.PlaceArt
import com.samisalah.zawiya.ui.Skin
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Walk
import com.samisalah.zawiya.ui.GuideView
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/** The pages behind the Zawiya tab: the arches, the three places, Prayers, Quran, Habits, Look back and the steps of the guide. */
class FivePagesTest : Phone() {
    private fun ready() {
        App.prefs.lat = ICC.lat; App.prefs.lng = ICC.lng; App.prefs.level = 4; App.prefs.setup = "done"; Engine.timesChanged()
        App.prefs.minimums = listOf("tilawah", "adhkar-am", "duha").map { Library.get(it)!! }; App.prefs.minimumsFrom = "2026-12-20"
        for (d in 20..28 step 2) App.store.keep("2026-12-$d", "tilawah", "done")
        App.store.keep("2026-12-29", "adhkar-am", "done"); App.store.reflect("2026-12-28", "A calm day.")
        App.prefs.setQuran("page", "50"); App.prefs.guideWho = "man"; App.prefs.guideAsked = true; App.prefs.guideFirst = true
    }

    private val rooms = listOf("prayers", "shelves", "tree", "fountain", "quran", "habits", "back", "guide steps wudu", "guide steps asr", "library", "adhkar")

    private fun pictures(name: String, all: List<String> = rooms) {
        ready()
        shot(main(MainActivity.ZAWIYA), "five_${name}_zawiya", 1.8f)
        for (room in all) {
            val a = main(MainActivity.ZAWIYA, room); assertEquals(room, a.top)
            shot(a, "five_${name}_${room.replace(' ', '_')}", if (room.startsWith("guide")) 3f else 2f)
        }
    }

    @Test fun english() {
        pictures("en")
        for (room in listOf("shelves", "tree", "fountain")) {
            val a = main(MainActivity.ZAWIYA, room)
            assertTrue("$room is a drawing", find(a.window.decorView) { it is PlaceArt } != null)
        }
    }

    @Test fun theGuideOnTheClosedPhoneWearsThatPrayersColors() {
        for (x in Engine.slots(today)) {
            App.prefs.guideAsked = true; App.prefs.level = 1; Walk.end()
            App.fixedNow = x.adhan + 8 * 60_000
            for (before in Engine.slots(today)) if (before.adhan < x.adhan) pray(before.key)
            App.store.putPrayer(x.key, Rec(Plan.HOME))
            val l = lockShot("five_closed_${x.prayer.id}")
            assertTrue(x.prayer.id, tap(l, "Walk me through it"))
            val v = find(l) { it is GuideView } as GuideView
            assertSame(x.prayer.id, Skin.of(Hours.of(x.prayer.id).inside), v.ink)
            save(l, "five_closed_${x.prayer.id}_guide")
        }
        Walk.end()
    }
    @Test fun inArabic() { App.app.speak(Lang.AR); pictures("ar") }
    @Test fun inUrdu() { App.app.speak(Lang.UR); pictures("ur") }
    @Test fun inTurkish() { App.app.speak(Lang.TR); pictures("tr", listOf("shelves", "tree", "fountain")) }
    @Test fun inSpanish() { App.app.speak(Lang.ES); pictures("es", listOf("shelves", "tree", "fountain")) }
    @Test fun inFarsi() { App.app.speak(Lang.FA); pictures("fa", listOf("shelves", "tree", "fountain")) }
    @Test fun largestText() { RuntimeEnvironment.setFontScale(2f); pictures("large") }
    @Test fun aNarrowPhone() { RuntimeEnvironment.setQualifiers("+w320dp-h640dp"); pictures("narrow") }

    /** The pages that wear the prayer’s colors, at each prayer. */
    @Test fun atEachPrayer() {
        ready()
        for (x in Engine.slots(today)) {
            App.fixedNow = x.adhan + 60_000
            shot(main(MainActivity.ZAWIYA), "five_${x.prayer.id}_zawiya", 1.8f)
            for (room in listOf("prayers", "quran")) shot(main(MainActivity.ZAWIYA, room), "five_${x.prayer.id}_$room", 2f)
        }
    }

    @Test fun eachArchAndFruitOpensItsPage() {
        ready()
        for ((name, room) in listOf("Prayers" to "prayers", "The tree" to "tree", "Fountain" to "fountain", "Library" to "shelves", "Look back" to "back", "Habits" to "habits")) {
            val a = main(MainActivity.ZAWIYA); a.press(name); assertEquals(room, a.top)
        }
        val a = main(MainActivity.ZAWIYA, "tree"); a.press("With food"); assertEquals("adhkar food", a.top)
        val b = main(MainActivity.ZAWIYA, "fountain"); b.press("Make wudu"); assertEquals("guide steps wudu", b.top)
        val c = main(MainActivity.ZAWIYA, "shelves"); c.press("Where each thing is from"); assertEquals("library", c.top)
    }

    @Test fun aLanternLightsAndGoesOut() {
        ready()
        val a = main(MainActivity.ZAWIYA, "habits")
        a.press("Light it: Quran reading"); assertTrue("tilawah" in App.store.kept("2026-12-29"))
        a.press("Lit: Quran reading"); assertTrue("tilawah" !in App.store.kept("2026-12-29"))
    }

    @Test fun aStepCardOpensThatStep() {
        ready(); Walk.page = null
        val a = main(MainActivity.ZAWIYA, "guide steps wudu")
        a.press("3. "); assertEquals("guide wudu", a.top)
        val v = find(a.window.decorView) { it is GuideView } as GuideView
        assertEquals("hands", v.run.move.step)
        shot(a, "five_step_on_the_screen")
        Walk.page = null
    }

    @Test fun anEarlierDayCanBeLookedAt() {
        ready()
        val a = main(MainActivity.ZAWIYA, "back")
        a.press(com.samisalah.zawiya.core.Say.long(today.minusDays(1)))
        assertTrue(a.shows("A calm day."))
        shot(a, "five_back_yesterday", 2f)
    }
}
