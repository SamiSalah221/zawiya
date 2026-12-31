import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.app.KeyguardManager
import android.location.LocationManager
import android.media.AudioManager
import android.os.PowerManager
import android.view.WindowManager
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.End
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.ui.HoldButton
import com.samisalah.zawiya.core.slot
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.Walk
import com.samisalah.zawiya.ui.GuideFigure
import com.samisalah.zawiya.ui.GuideView
import com.samisalah.zawiya.ui.LockView
import com.samisalah.zawiya.ui.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Duration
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

    /** Long enough after the last tap that the next one counts. */
    private fun pause() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900)) }
    private fun press(l: View, what: String) { pause(); assertTrue("nothing to tap called \"$what\" in ${texts(l).filter { it.length < 60 }}", tap(l, what)); lay(l) }
    private fun tapPage(l: View) { pause(); guide(l).pager.performClick(); lay(l) }

    /** The test's screens aren't in a window, so isShown is false for all of them. */
    private fun shown(v: View, root: View): Boolean { var x: View = v; while (true) { if (x.visibility != View.VISIBLE) return false; if (x === root) return true; x = x.parent as? View ?: return false } }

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
        val buttons = all(g).filter { it.isClickable && shown(it, root) && it !== pager && it.parent !== pager }
        assertTrue("$where: no button found at all", buttons.isNotEmpty())
        for (v in buttons) assertTrue("$where: a button is off the screen", v.height > 0 && bottom(v, root) <= root.height)
        pager.turnTo(0); lay(root)
    }

    private fun closed(asked: Boolean = true, shot: String = "guide_closed_pray"): LockView {
        App.prefs.guideAsked = asked; App.prefs.level = 1; App.store.putPrayer("2026-12-29/asr", Rec(Plan.HOME)); at("2026-12-29T15:12")
        val l = lockShot(shot)
        assertTrue(tap(l, t("Walk me through it"))); lay(l)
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
        val l = closed(shot = "${shot}_start"); val g = guide(l); val run = g.run
        for (i in run.moves.indices) {
            val where = "${run.moves[i].step} at help $help"
            run.at = i; run.page = 0; run.why = false; g.draw(); fits(l, g, where)
            val exit = all(l).first { it.tag == "exit" }
            assertTrue("$where: the exit", shown(exit, l) && exit.height >= dp(48) && bottom(exit, l) <= l.height)
            val row = exit.parent as ViewGroup; val dock = row.getChildAt(row.indexOfChild(exit) - 1) as ViewGroup
            assertTrue("$where: the apps", shown(dock, l) && dock.childCount > 0 && bottom(dock, l) <= l.height)
            val step = run.moves[i].step
            val picture = i == 0 || step == "p-fatihah" && run.moves[i].rakah == 1 || step == "p-tashahhud" || step.startsWith("clothes")
            if (picture) save(l, "${shot}_${i}_$step")
            run.why = true; run.page = 0; g.draw(); fits(l, g, "why of $where")
            if (step == "p-tashahhud" || step == "p-fatihah" && run.moves[i].rakah == 1) { save(l, "${shot}_why_${i}"); g.pager.turnTo(1); lay(l); save(l, "${shot}_why_${i}_more") }
        }
        run.why = false; run.end = End.PRAYED; run.page = 0; g.draw(); fits(l, g, "the question")
        run.end = End.ASK; run.ask = run.moves.flatMap { it.said }.first().id; run.page = 0; g.draw(); fits(l, g, "asking to show less")
        save(l, "${shot}_ask")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun fitsASmallPhoneWithTheLargestText() = walkThrough(1, "guide_small")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun fitsInArabicToo() { App.app.speak(Lang.AR); walkThrough(1, "guide_small_ar") }
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun fitsInUrduToo() { App.app.speak(Lang.UR); walkThrough(1, "guide_small_ur") }
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun fitsInFarsiToo() { App.app.speak(Lang.FA); walkThrough(1, "guide_small_fa") }
    @Test fun looks() = walkThrough(1, "guide")
    @Test fun looksInArabic() { App.app.speak(Lang.AR); walkThrough(1, "guide_ar") }
    @Test fun looksWithLess() = walkThrough(3, "guide_less")

    @Test @Config(qualifiers = "w320dp-h480dp-notlong-320dpi", fontScale = 1.3f) fun theSmallestPhone() = walkThrough(1, "five_closed_small_en_13")
    @Test @Config(qualifiers = "w320dp-h480dp-notlong-320dpi", fontScale = 2f) fun theSmallestPhoneWithTheLargestText() = walkThrough(1, "five_closed_small_en_20")
    @Test @Config(qualifiers = "w320dp-h480dp-notlong-320dpi", fontScale = 1.3f) fun theSmallestPhoneInArabic() { App.app.speak(Lang.AR); walkThrough(1, "five_closed_small_ar_13") }
    @Test @Config(qualifiers = "w320dp-h480dp-notlong-320dpi", fontScale = 2f) fun theSmallestPhoneInArabicWithTheLargestText() { App.app.speak(Lang.AR); walkThrough(1, "five_closed_small_ar_20") }

    private val done get() = App.store.prayers("2026-12-29")["2026-12-29/asr"]?.doneAt

    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun aPictureComesWithItsName() {
        val l = closed(); val g = guide(l)
        g.run.at = g.run.moves.indexOfFirst { it.step == "p-fatihah" }; g.run.page = 0; g.draw(); lay(l)
        assertTrue("there’s a picture", g.pager.pages[0].any { it is GuideFigure })
        assertTrue("and what it is", g.pager.pages[0].any { it is TextView && it.text.toString() == "Recite al-Fatihah" })
    }

    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun tappingReachesTheEndOfWhyAndOfTheQuestion() {
        App.prefs.arabicStep = 3; App.prefs.meaningStep = 3
        val l = closed(); val g = guide(l); val run = g.run
        run.at = run.moves.indexOfFirst { it.step == "p-fatihah" }; run.page = 0; g.draw(); lay(l)
        press(l, "Why")
        fun toTheEnd(what: String) {
            val last = g.pager.pages.lastIndex
            repeat(last + 2) { tapPage(l) }
            assertEquals("a tap reaches the end of $what and stops there", last, g.pager.page)
        }
        assertTrue("why takes more than one screen at this size", g.pager.pages.size > 1)
        toTheEnd("why"); assertTrue("still on why", run.why)
        assertTrue(g.pager.pages.last().any { it is TextView && ("scholar" in it.text || "Tanzil" in it.text) })
        press(l, "Back to the step")
        run.why = false; run.end = End.ASK; run.ask = run.moves.flatMap { it.said }.first().id; run.page = 0; g.draw(); lay(l)
        toTheEnd("the question"); assertEquals(End.ASK, run.end)
    }

    @Test fun twoTapsCloseTogetherAreOne() {
        val l = closed(); val g = guide(l)
        g.run.at = g.run.moves.indexOfFirst { it.step == "p-ruku" }; g.draw(); lay(l); val from = g.run.at
        pause(); g.pager.performClick(); g.pager.performClick(); lay(l)
        assertEquals(from + 1, g.run.at)
    }

    @Test fun aTapOnAFadedStepBringsTheWordsBack() {
        App.prefs.guideFade = "0;p-ruku,4,0,0,0,0,0"
        val l = closed(); val g = guide(l)
        g.run.at = g.run.moves.indexOfFirst { it.step == "p-ruku" }; g.draw(); lay(l); val from = g.run.at
        tapPage(l); assertEquals("the same step", from, g.run.at); assertTrue(g.run.revealed() && "p-ruku" in g.run.helped)
        press(l, "Next"); assertTrue("and Next goes on", g.run.at > from || g.pager.page > 0)
    }

    @Test fun theTapThatEndedItDoesNotAnswer() {
        val l = closed(); val g = guide(l)
        at("2026-12-29T15:20")
        g.run.at = g.run.moves.lastIndex; g.draw(); lay(l)
        while (g.run.end == null) press(l, "Next")
        assertTrue(tap(l, "Not yet")); lay(l)
        assertNotNull("a tap that came with the screen is nothing", find(l) { it is GuideView })
    }

    @Test fun theCardsComeFirstAndOneTapSkipsThem() {
        val l = closed(); val g = guide(l)
        assertEquals("full-bath", g.run.move.step); save(l, "guide_card_bath")
        press(l, "Skip these"); assertEquals("intention", g.run.move.step)
        assertTrue("nothing skipped is counted", g.run.seen.isEmpty())
    }

    @Test fun cardsSeenLessOfAreLeftOut() {
        App.prefs.guideFade = "0;" + Guide.CARDS.joinToString(";") { "$it,2,0,0,0,0,0" }
        assertEquals("intention", guide(closed()).run.move.step)
    }

    private fun cards(who: String, lang: Lang, shot: String) {
        App.app.speak(lang); App.prefs.guideWho = who
        val l = closed(); val g = guide(l)
        g.run.at = g.run.moves.indexOfFirst { it.step.startsWith("clothes") }; g.draw(); fits(l, g, "what to wear, $who")
        assertEquals(if (who == "man") "clothes-men" else "clothes-women", g.run.move.step)
        assertEquals(1, g.run.moves.count { it.step.startsWith("clothes") })
        save(l, shot)
    }
    @Test fun whatAManWears() = cards("man", Lang.EN, "guide_wear_man")
    @Test fun whatAWomanWears() = cards("woman", Lang.EN, "guide_wear_woman")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun whatAManWearsInArabicAndLarge() = cards("man", Lang.AR, "guide_wear_man_ar_large")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun whatAWomanWearsInArabicAndLarge() = cards("woman", Lang.AR, "guide_wear_woman_ar_large")

    @Test fun whoThePicturesShowIsAskedOnce() {
        val l = closed(asked = false); var g = guide(l)
        assertTrue(g.run.who); assertTrue(texts(l).any { it == "No scholar has read this yet." }); save(l, "guide_closed_who")
        press(l, "Next"); assertTrue("not answering doesn’t stand in the way", !g.run.who && g.run.at == 0); assertEquals("", App.prefs.guideWho)
        press(l, "Close"); press(l, "Start again"); g = guide(l); assertTrue("and it isn’t asked again", !g.run.who)
        App.prefs.guideAsked = false; Walk.end(); g = guide(closed(asked = false))
        val v = g.parent.parent as View
        press(v, "A woman"); assertEquals("woman", App.prefs.guideWho); assertTrue(g.run.moves.none { it.step == "clothes-men" })
    }

    @Test fun noScholarIsSaidOnTheFirstScreenWhenWuduHasFaded() {
        App.prefs.guideFade = "0;wudu,3,0,0,0,0,0;" + Guide.CARDS.joinToString(";") { "$it,2,0,0,0,0,0" }
        val l = closed(); val g = guide(l)
        assertEquals(Guide.WHOLE_WUDU, g.run.move.step)
        assertTrue(g.pager.pages[0].any { it is TextView && it.text.toString() == "No scholar has read this yet." })
    }

    @Test fun closingKeepsThePlace() {
        val l = closed(); var g = guide(l)
        g.run.at = 9; g.draw(); lay(l)
        press(l, "Close")
        assertNull(find(l) { it is GuideView }); assertNull("nothing is held open", Walk.holding())
        assertNotNull("still closed", Engine.lock()); assertNull("nothing logged", done)
        press(l, "Go on where you were"); g = guide(l); assertEquals(9, g.run.at)
        press(l, "Close"); press(l, "Start again"); assertEquals(0, guide(l).run.at)
    }

    @Test fun theExitWorksInTheMiddle() {
        val l = closed()
        assertTrue(tap(l, "Emergency exit")); lay(l)
        assertNull("the guide steps aside", find(l) { it is GuideView })
        assertNull("and holds nothing open", Walk.holding())
    }

    /** At 15:20, when Asr can be confirmed, at the question. */
    private fun asked(): LockView {
        App.prefs.wallahi = true
        val l = closed(); at("2026-12-29T15:20"); val g = guide(l)
        g.run.at = g.run.moves.lastIndex; g.draw(); lay(l)
        var n = 0; while (g.run.end == null && n++ < 10) press(l, "Next")
        if (g.run.end == End.ASK) press(l, "Not yet")
        assertEquals(End.PRAYED, g.run.end); pause()
        return l
    }

    /** Puts the closed screen in a window, since a view outside one keeps what it was told to do later. */
    private fun window(l: View) { Robolectric.buildActivity(android.app.Activity::class.java).setup().get().setContentView(l); settle(); lay(l) }

    private fun hold(l: View) {
        val b = find(l) { it is HoldButton && "I have prayed" in it.contentDescription } ?: error("no button to hold in ${texts(l)}")
        fun draw() = l.draw(Canvas(Bitmap.createBitmap(screen.widthPixels, screen.heightPixels, Bitmap.Config.ARGB_8888)))
        draw()
        val now = SystemClock.uptimeMillis(); b.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1f, 1f, 0))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(4)); draw(); settle()
    }

    @Test fun holdingTheButtonLogsIt() {
        val l = asked(); save(l, "guide_did_you_pray")
        assertTrue("nobody new is asked to swear", texts(l).any { "I have prayed Asr" in it } && texts(l).none { "Wallahi" in it })
        assertNull(done)
        window(l); hold(l); assertNotNull("it’s logged", done); assertNull(Walk.closed); assertNull(Engine.lock())
    }

    @Test fun nothingElseLogs() {
        val l = asked(); val g = guide(l)
        tapPage(l); tapPage(l); assertNull(done)
        press(l, "Not yet"); assertNull(done)
        press(l, "Go on where you were"); press(l, "Close"); assertNull(done)
        press(l, "Start again"); press(l, "Back"); assertNull(done)
        assertNotNull(Engine.lock()); assertTrue(g !== find(l) { it is GuideView })
    }

    @Test fun theButtonComesWhenTheTimeDoes() {
        val l = closed(); window(l); val g = guide(l)
        g.run.at = g.run.moves.lastIndex; g.run.end = End.PRAYED; g.draw(); lay(l)
        assertNull(find(l) { it is HoldButton })
        at("2026-12-29T15:20"); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(10)); lay(l)
        assertNotNull(find(l) { it is HoldButton })
    }

    @Test fun theClosedScreenUnderTheGuideButtonCanBeScrolledTo() {
        App.prefs.level = 1; App.store.putPrayer("2026-12-29/asr", Rec(Plan.HOME)); at("2026-12-29T15:20")
        val l = lockShot("guide_closed_pray_later")
        val s = find(l) { it is ScrollView } as ScrollView
        assertTrue("it shows there’s more", s.isVerticalFadingEdgeEnabled)
        val hold = find(l) { it is HoldButton }!!
        assertTrue("and it’s all on the page", bottom(hold, s.getChildAt(0)) <= s.getChildAt(0).height)
    }

    /** What watches the phone, with its screen up. */
    private fun service(): GuardService {
        val s = Robolectric.buildService(GuardService::class.java).get()
        fun set(n: String, v: Any) = GuardService::class.java.getDeclaredField(n).apply { isAccessible = true }.set(s, v)
        set("wm", App.app.getSystemService(WindowManager::class.java)); set("power", App.app.getSystemService(PowerManager::class.java))
        set("keyguard", App.app.getSystemService(KeyguardManager::class.java)); set("audio", App.app.getSystemService(AudioManager::class.java))
        set("location", App.app.getSystemService(LocationManager::class.java)); set("app", "com.example.game")
        return s
    }
    private fun up(s: GuardService) = GuardService::class.java.getDeclaredField("view").apply { isAccessible = true }.get(s) as LockView?

    /** Asr, the gentle way, with someone in the guide. */
    private fun inTheGuide(): Pair<GuardService, LockView> {
        App.prefs.closing = "gentle"; App.prefs.level = 1; App.prefs.guideAsked = true
        App.store.putPrayer("2026-12-29/asr", Rec(Plan.HOME)); at("2026-12-29T15:12")
        val s = service(); s.check(); val l = up(s)!!; lay(l)
        press(l, "Walk me through it")
        return s to l
    }

    @Test fun theGentleWayWaitsForTheGuide() {
        val (s, l) = inTheGuide()
        at("2026-12-29T15:19"); Walk.touch()
        at("2026-12-29T15:25"); assertNull("it would have opened by now", Engine.lock())
        s.check(); assertNotNull("but it stays while they’re in it", up(s)); assertNotNull(find(l) { it is GuideView })
        at("2026-12-29T15:40"); s.check(); assertNull("left alone it lets go", up(s))
        assertNull(done)
    }

    @Test fun aScreenThatCameDownHoldsNothing() {
        val (s, _) = inTheGuide(); val power = shadowOf(App.app.getSystemService(PowerManager::class.java))
        power.turnScreenOn(false); s.check(); assertNull(up(s)); assertNull("the next lock isn’t taken for this one", Walk.holding())
        power.turnScreenOn(true); s.check(); val again = up(s)!!; lay(again)
        assertNotNull("the same prayer opens where they were", find(again) { it is GuideView }); assertNotNull(Walk.holding())
    }

    @Test fun theNextPrayerWaitsForTheGuide() {
        val (s, l) = inTheGuide(); val g = guide(l)
        at("2026-12-29T17:40"); Walk.touch(); s.check()
        val next = (Engine.lock() as Lock.Prayer).gate.slot!!
        assertTrue(next.key != Walk.slot!!.key)
        at("2026-12-29T17:45"); s.check(); lay(l)
        assertTrue("the same guide, at the same place", up(s) === l && find(l) { it is GuideView } === g)
        assertNull("its count hasn’t started behind the guide", App.prefs.shut[next.key])
        assertTrue(tap(l, "Emergency exit")); lay(l); assertNull("the exit works", find(l) { it is GuideView })
        press(l, "Never mind"); assertNotNull("and they can go back", find(l) { it is GuideView })
        at("2026-12-29T17:58"); s.check(); lay(l)
        assertNotNull("then the next prayer’s screen, with the phone never open", up(s))
        assertNull(find(l) { it is GuideView }); assertNull(Walk.closed)
    }

    @Test fun aScreenReadersTapsCount() {
        val l = closed(); val g = guide(l)
        at("2026-12-29T15:19"); press(l, "Next")
        at("2026-12-29T15:25"); assertNotNull(Walk.holding()); assertTrue(g.keepScreenOn)
    }

    @Test fun thePages() {
        App.prefs.level = 1; App.prefs.guideFirst = true; App.prefs.guideAsked = true
        shot(main(MainActivity.ZAWIYA), "guide_in_zawiya", 1.4f)
        shot(main(MainActivity.ZAWIYA, "guide"), "guide_page", 1.8f)
        val a = main(MainActivity.ZAWIYA, "guide pray asr")
        shot(a, "guide_on_a_page")
        assertNotNull(a.cover)
        assertTrue("it says which prayer", a.shows("Asr"))
        pause(); a.press("Close"); assertNull(a.cover); assertNull(Walk.page)
        App.app.speak(Lang.AR); shot(main(MainActivity.ZAWIYA, "guide"), "guide_page_ar", 1.8f); shot(main(MainActivity.ZAWIYA, "guide wudu"), "guide_wudu_ar")
    }

    @Test fun theFirstDayAsksThenShowsEveryCard() {
        App.prefs.level = 1
        val a = main(MainActivity.ZAWIYA, "guide first")
        val g = a.cover!!
        assertTrue(g.run.who); pause(); a.press("A woman"); assertEquals("woman", App.prefs.guideWho)
        assertEquals(Guide.FIRST + listOf("full-bath", "breaks-sure", "clothes-women"), g.run.moves.map { it.step })
        var n = 0; while (g.run.end == null && n++ < 60) { g.next(); settle() }
        assertEquals(End.DONE, g.run.end); pause(); a.press("Next"); assertEquals(Guide.cards("woman").map { it.step } + Guide.WUDU, a.cover!!.run.moves.map { it.step })
    }

    @Test fun aPracticeRunIsNeverAboutAPrayerThatIsNotDue() {
        App.prefs.level = 1; App.prefs.guideAsked = true
        val g = main(MainActivity.ZAWIYA, "guide pray isha").cover!!
        g.run.at = g.run.moves.lastIndex; g.draw(); var n = 0; while (g.run.end == null && n++ < 20) { g.next(); settle() }
        assertEquals(End.DONE, g.run.end)
        assertEquals(Run("x", Guide.prayer(Prayer.ISHA)).moves.size, g.run.moves.size)
    }
}
