import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.End
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.slot
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.Walk
import com.samisalah.zawiya.ui.GuideView
import com.samisalah.zawiya.ui.LockView
import com.samisalah.zawiya.ui.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The prayer guide: it fits, nobody is stuck in it, and it never logs a prayer. */
class GuideTest : Phone() {
    @After fun closeGuide() { Walk.end(); Walk.page = null }

    private val screen get() = RuntimeEnvironment.getApplication().resources.displayMetrics
    private fun dp(v: Int) = (v * screen.density).toInt()

    private fun lay(v: View) {
        v.measure(View.MeasureSpec.makeMeasureSpec(screen.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(screen.heightPixels, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, screen.widthPixels, screen.heightPixels)
    }

    /** Where [v] ends, counted from the top of [root]. */
    private fun bottom(v: View, root: View): Int { var y = v.bottom; var p = v.parent as View; while (p !== root) { y += p.top; p = p.parent as View }; return y }

    private fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())

    /** Every short screen of the step that's up is whole, and so is everything under it. */
    private fun fits(root: View, g: GuideView, where: String) {
        lay(root)
        val pager = g.pager
        assertTrue("$where has no room, ${pager.height}", pager.height > dp(100))
        for (page in pager.pages.indices) {
            pager.turnTo(page); lay(root)
            for (v in pager.pages[page]) {
                assertTrue("$where, screen $page: something hangs off the bottom", v.top >= 0 && v.bottom <= pager.height)
                if (v is TextView) assertTrue("$where, screen $page: \"${v.text}\" is cut", v.layout.height + v.paddingTop + v.paddingBottom <= v.height)
            }
        }
        for (v in all(g).filter { it.isClickable && it.isShown && it !== pager }) assertTrue("$where: a button is off the screen", bottom(v, root) <= root.height)
        pager.turnTo(0); lay(root)
    }

    private fun closed(): LockView {
        App.prefs.level = 1; App.store.putPrayer("2026-12-29/asr", Rec(Plan.HOME)); at("2026-12-29T15:12")
        val l = lockShot("guide_closed_pray")
        assertTrue(tap(l, "Walk me through it")); lay(l)
        return l
    }
    private fun guide(l: View) = find(l) { it is GuideView } as GuideView

    /** On the closed phone: every step, its why and its end, with the exit and the apps still there. */
    private fun walkThrough(help: Int, shot: String) {
        App.prefs.arabicStep = 3; App.prefs.meaningStep = 3; App.prefs.spellOn = true
        if (help > 1) {
            val parts = listOf(Guide.WHOLE_WUDU) + Guide.prayer(Prayer.ASR).flatMap { listOf(it.part) + it.said.map { s -> s.id } }
            App.prefs.guideFade = parts.distinct().joinToString(";") { "$it,$help,0,0,-9,0,-9" }
        }
        val l = closed(); val g = guide(l); val run = g.run
        for (i in run.moves.indices) {
            val where = "${run.moves[i].step} at help $help"
            run.at = i; run.page = 0; run.why = false; g.draw(); fits(l, g, where)
            val exit = all(l).first { it.tag == "exit" }
            assertTrue("$where: the exit", exit.isShown && exit.height >= dp(48) && bottom(exit, l) <= l.height)
            val row = exit.parent as ViewGroup; val dock = row.getChildAt(row.indexOfChild(exit) - 1) as ViewGroup
            assertTrue("$where: the apps", dock.isShown && dock.childCount > 0 && bottom(dock, l) <= l.height)
            if (i == 0 || run.moves[i].step == "p-fatihah") save(l, "${shot}_${i}")
            run.why = true; run.page = 0; g.draw(); fits(l, g, "why of $where")
        }
        run.why = false; run.end = End.PRAYED; run.page = 0; g.draw(); fits(l, g, "the question")
        run.end = End.ASK; run.ask = run.moves.flatMap { it.said }.first().id; run.page = 0; g.draw(); fits(l, g, "asking to show less")
        save(l, "${shot}_ask")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun fitsASmallPhoneWithTheLargestText() = walkThrough(1, "guide_small")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun fitsInArabicToo() { App.app.speak(Lang.AR); walkThrough(1, "guide_small_ar") }
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun fitsInUrduToo() { App.app.speak(Lang.UR); walkThrough(1, "guide_small_ur") }
    @Test fun looks() = walkThrough(1, "guide")
    @Test fun looksWithLess() = walkThrough(3, "guide_less")

    @Test fun leavingInTheMiddleLeavesNothingBehind() {
        val l = closed(); val g = guide(l)
        repeat(6) { g.next(); lay(l) }
        g.leave(); lay(l)
        assertNull(Walk.closed); assertTrue("back on the closed screen", texts(l).any { it == "Walk me through it" })
        assertNotNull("still closed", Engine.lock()); assertNull("nothing logged", App.store.prayers("2026-12-29")["2026-12-29/asr"]?.doneAt)
    }

    @Test fun theExitWorksInTheMiddle() {
        val l = closed()
        assertTrue(tap(l, "Emergency exit")); lay(l)
        assertNull("the guide steps aside", find(l) { it is GuideView })
        assertNull("and holds nothing open", Walk.holding())
    }

    @Test fun finishingAsksAndDoesNotLog() {
        App.prefs.wallahi = true
        val l = closed(); val g = guide(l)
        var n = 0; while (g.run.end == null && n++ < 400) { g.next(); lay(l) }
        if (g.run.end == End.ASK) { tap(l, "Not yet"); lay(l) }
        assertEquals(End.PRAYED, g.run.end); save(l, "guide_did_you_pray")
        assertTrue("nobody new is asked to swear", texts(l).none { "Wallahi" in it })
        assertNull(App.store.prayers("2026-12-29")["2026-12-29/asr"]?.doneAt)
        assertTrue(tap(l, "Not yet")); lay(l)
        assertNotNull(Engine.lock()); assertNull(App.store.prayers("2026-12-29")["2026-12-29/asr"]?.doneAt)
    }

    @Test fun theGentleWayWaitsForTheGuide() {
        App.prefs.closing = "gentle"
        val l = closed()
        val s = (Engine.lock() as Lock.Prayer).gate.slot!!
        Closing.shown(Engine.lock()!!)
        at("2026-12-29T15:19"); Walk.touch()
        at("2026-12-29T15:25"); assertNull("it would have opened by now", Engine.lock())
        assertEquals("but it stays while they're in it", s.key, (Walk.holding() as Lock.Prayer).gate.slot!!.key)
        at("2026-12-29T15:40"); assertNull("left alone it lets go", Walk.holding())
        at("2026-12-29T15:25"); Walk.touch(); pray(s.key, "home"); assertNull("and once it's prayed", Walk.holding())
        lay(l)
    }

    @Test fun thePages() {
        App.prefs.level = 1; App.prefs.guideFirst = true
        shot(main(MainActivity.ZAWIYA), "guide_in_zawiya", 1.4f)
        shot(main(MainActivity.ZAWIYA, "guide"), "guide_page", 1.8f)
        val a = main(MainActivity.ZAWIYA, "guide pray asr")
        shot(a, "guide_on_a_page")
        assertNotNull(a.cover)
        a.press("Close"); assertNull(a.cover); assertNull(Walk.page)
        App.app.speak(Lang.AR); shot(main(MainActivity.ZAWIYA, "guide"), "guide_page_ar", 1.8f); shot(main(MainActivity.ZAWIYA, "guide wudu"), "guide_wudu_ar")
    }

    @Test fun theFirstDayThenWhoThePicturesShow() {
        App.prefs.level = 1
        val a = main(MainActivity.ZAWIYA, "guide first")
        val g = a.cover!!
        var n = 0; while (g.run.end == null && n++ < 60) { g.next(); settle() }
        assertEquals(End.WHO, g.run.end); shot(a, "guide_who")
        a.press("A woman"); assertEquals("woman", App.prefs.guideWho)
    }

    @Test fun aPracticeRunIsNeverAboutAPrayerThatIsNotDue() {
        App.prefs.level = 1
        val g = main(MainActivity.ZAWIYA, "guide pray isha").cover!!
        g.run.at = g.run.moves.lastIndex; g.draw(); var n = 0; while (g.run.end == null && n++ < 20) { g.next(); settle() }
        assertEquals(End.DONE, g.run.end)
        assertEquals(Run("x", Guide.prayer(Prayer.ISHA)).moves.size, g.run.moves.size)
    }
}
