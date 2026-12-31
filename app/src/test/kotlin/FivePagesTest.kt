import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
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
import com.samisalah.zawiya.ui.Card
import com.samisalah.zawiya.ui.FruitBall
import com.samisalah.zawiya.ui.GuideView
import com.samisalah.zawiya.ui.Pic
import com.samisalah.zawiya.ui.PlaceTree
import com.samisalah.zawiya.ui.cards
import com.samisalah.zawiya.ui.picFor
import com.samisalah.zawiya.ui.featurePic
import com.samisalah.zawiya.core.Levels
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Everything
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
            assertTrue("$room is a drawing", find(a.window.decorView) { it is PlaceArt || it is com.samisalah.zawiya.ui.PlaceTree } != null)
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

    /** Every fruit keeps its own room: no name on a neighbor’s fruit or name, and nothing against the edge. */
    @Test fun theTreeHasRoom() {
        ready()
        for (width in listOf(320, 411)) for (text in listOf(1f, 1.3f)) for (lang in listOf(Lang.EN, Lang.AR, Lang.TR, Lang.ES, Lang.UR, Lang.FA)) {
            RuntimeEnvironment.setQualifiers("+w${width}dp"); RuntimeEnvironment.setFontScale(text); App.app.speak(lang)
            val where = "${lang.id} at $width, text $text"
            val a = main(MainActivity.ZAWIYA, "tree")
            shot(a, "five_tree_${lang.id}_${width}_${(text * 10).toInt()}", 2f)
            val tree = find(a.window.decorView) { it is PlaceTree } as PlaceTree
            val fruit = ArrayList<List<Rect>>()
            fun look(v: View) {
                if (v !is ViewGroup) return
                if (v.getChildAt(0) is FruitBall) fruit.add((0 until v.childCount).map { i ->
                    val c = v.getChildAt(i); Rect(0, 0, c.width, c.height).also { tree.offsetDescendantRectToMyCoords(c, it) }
                }) else for (i in 0 until v.childCount) look(v.getChildAt(i))
            }
            look(tree)
            assertEquals(where, 11, fruit.size)
            val edge = (6 * a.resources.displayMetrics.density).toInt()
            for (boxes in fruit) for (x in boxes) assertTrue("$where: $x is against the edge of ${tree.width}", x.width() > 0 && x.left >= edge && x.right <= tree.width - edge)
            for (i in fruit.indices) for (j in fruit.indices) if (i != j) for (x in fruit[i]) for (y in fruit[j])
                assertTrue("$where: $x lies on $y", !Rect.intersects(x, y))
        }
    }

    @Test fun aCardOnItsOwnLiesAcrossTheRow() {
        ready()
        val a = main()
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        box.cards(2, List(3) { Card("Card $it", Pic.RUG, tag = "c$it") })
        box.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        box.layout(0, 0, 1000, box.measuredHeight)
        assertEquals(1000, find(box) { it.tag == "c2" }!!.width)
        assertTrue(find(box) { it.tag == "c0" }!!.width < 500)
    }

    /** No plate on a drawing lies over the touch of another. */
    @Test fun eachPlateKeepsItsOwnRoom() {
        ready()
        for (width in listOf(320, 411)) for (text in listOf(1f, 1.3f)) for (lang in listOf(Lang.EN, Lang.AR, Lang.TR, Lang.ES, Lang.UR, Lang.FA)) {
            RuntimeEnvironment.setQualifiers("+w${width}dp"); RuntimeEnvironment.setFontScale(text); App.app.speak(lang)
            for (room in listOf("shelves", "fountain")) {
                val a = main(MainActivity.ZAWIYA, room); settle()
                val art = find(a.window.decorView) { it is PlaceArt } as ViewGroup? ?: continue
                save(a.window.decorView, "five_${room}_${lang.id}_${width}_${(text * 10).toInt()}", 2f)
                fun rect(v: View) = Rect(0, 0, v.width, v.height).also { art.offsetDescendantRectToMyCoords(v, it) }
                val spots = (0 until art.childCount).map { art.getChildAt(it) }.filter { it.tag != null && it.isClickable } as List<View>
                for (x in spots) for (y in spots) if (x !== y)
                    assertTrue("${lang.id} at $width, text $text: ${x.tag}’s name lies on ${y.tag}", !Rect.intersects(rect((x as ViewGroup).getChildAt(0)), rect(y)))
            }
        }
    }

    @Test fun lookBackNeverCountsADayBeforeTheApp() {
        ready()
        App.prefs.startedAt = t("2026-12-29T00:00")
        val a = main(MainActivity.ZAWIYA, "back")
        a.press(com.samisalah.zawiya.core.Say.long(today.minusDays(1)))
        assertTrue(a.shows("Before you started here"))
    }

    @Test fun undoAfterTheLastPagePutsItBack() {
        ready()
        App.prefs.setQuran("page", "603"); App.prefs.setQuran("pos", "113:1")
        val a = main(MainActivity.ZAWIYA, "quran")
        a.press("I read a page"); assertEquals("1", App.prefs.quran("page"))
        a.press("Undo"); assertEquals("603", App.prefs.quran("page")); assertEquals("113:1", App.prefs.quran("pos")); assertTrue("tilawah" !in App.store.kept("2026-12-29"))
    }

    /** On the page of everything, no two things under one tab wear the same picture. */
    @Test fun everythingHasAPictureOfItsOwn() {
        for (d in Door.entries) {
            // adhkar after prayer are adhkar, and wear their beads
            val ids = Everything.groups.filter { it.door == d }.flatMap { it.ids } - "after"
            assertEquals("$d: ${ids.groupBy(::picFor).filter { it.value.size > 1 }}", ids.size, ids.map(::picFor).distinct().size)
        }
    }

    /** Nor do two things in the list of what’s out of the way. */
    @Test fun whatsOutOfTheWayHasAPictureOfItsOwn() {
        // two pairs are one thing each: the adhkar after prayer are adhkar, and sending to a calendar is the calendar
        val ids = Levels.all.filter { !it.always }.map { it.id } - listOf("after", "export")
        assertEquals("${ids.groupBy(::featurePic).filter { it.value.size > 1 }}", ids.size, ids.map(::featurePic).distinct().size)
    }
}
