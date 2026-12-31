import android.content.Intent
import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.Skin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The bar at the bottom: its four tabs, the doorway for adding, the way back, and the colors of each prayer. */
class BarTest : Phone() {
    private val tabs = listOf(MainActivity.DAY to "day", MainActivity.ZAWIYA to "zawiya", MainActivity.PHONE to "phone", MainActivity.APPS to "apps")

    private fun MainActivity.part(id: String): View = find(window.decorView) { it.tag == "tab:$id" }!!
    private fun MainActivity.tap(id: String) { settle(); part(id).performClick(); settle() }
    private fun MainActivity.on(): List<String> = tabs.map { it.first }.filter { part(it).isSelected }
    private fun open(tab: String = MainActivity.DAY) = Robolectric.buildActivity(MainActivity::class.java, Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).putExtra("tab", tab)).setup()

    @Test fun eachTabOpens() {
        val a = main()
        assertEquals(listOf(MainActivity.DAY), a.on())
        for ((tab, words) in listOf(MainActivity.ZAWIYA to "Your corner", MainActivity.PHONE to "Phone today", MainActivity.APPS to "Your apps", MainActivity.DAY to "Asr")) {
            a.tap(tab); assertEquals(listOf(tab), a.on()); assertTrue("$tab has $words", a.shows(words))
        }
    }

    @Test fun thePlusAdds() {
        for ((tab, _) in tabs) { val a = main(tab); a.tap("add"); assertTrue(tab, a.sheets.showing && a.shows("Something to do")) }
    }

    @Test fun backLeadsToTheDayAndThenOut() {
        val a = main(); a.tap(MainActivity.APPS); a.into("reading")
        a.back(); settle(); assertNull(a.top); assertEquals(listOf(MainActivity.APPS), a.on())
        a.back(); settle(); assertEquals(listOf(MainActivity.DAY), a.on())
        assertFalse(a.isFinishing); a.back(); assertTrue(a.isFinishing)
    }

    @Test fun aSwipeMovesBetweenTheTabs() {
        fun MainActivity.swipe(from: Float, to: Float) {
            settle(); val w = window.decorView.width; val y = window.decorView.height * .5f; val t = android.os.SystemClock.uptimeMillis()
            for ((act, x) in listOf(android.view.MotionEvent.ACTION_DOWN to from, android.view.MotionEvent.ACTION_MOVE to (from + to) / 2, android.view.MotionEvent.ACTION_UP to to))
                android.view.MotionEvent.obtain(t, t, act, x * w, y, 0).let { dispatchTouchEvent(it); it.recycle() }
            settle()
        }
        val a = main(MainActivity.ZAWIYA)
        a.swipe(.8f, .2f); assertEquals(listOf(MainActivity.PHONE), a.on()); a.swipe(.2f, .8f); assertEquals(listOf(MainActivity.ZAWIYA), a.on())
        a.swipe(.6f, .45f); assertEquals("a small one does nothing", listOf(MainActivity.ZAWIYA), a.on())
        a.tap(MainActivity.ZAWIYA); a.into("quran"); a.swipe(.2f, .8f); assertNull("out of a room", a.top)
        a.tap(MainActivity.APPS); a.swipe(.8f, .2f); assertEquals("nothing past the last", listOf(MainActivity.APPS), a.on())
    }

    @Test fun aTurnOfThePhoneKeepsThePlace() {
        val c = open(); settle(); c.get().tap(MainActivity.ZAWIYA); c.get().into("quran")
        c.recreate(); settle()
        assertEquals("quran", c.get().top); assertEquals(listOf(MainActivity.ZAWIYA), c.get().on())
    }

    @Test fun theOldNamesStillLead() {
        for ((name, tab) in listOf("today" to MainActivity.DAY, "zawiya" to MainActivity.ZAWIYA, "report" to MainActivity.PHONE, "phone" to MainActivity.PHONE, "apps" to MainActivity.APPS, "settings" to MainActivity.APPS))
            assertEquals(name, listOf(tab), main(name).on())
        val a = main("settings", "iqamah"); assertEquals("iqamah", a.top); a.back(); settle(); assertEquals(listOf(MainActivity.APPS), a.on())
    }

    /** Every tab at every prayer, with a picture of each. The Phone tab stays the color of the night. */
    @Test fun theColorsFollowThePrayer() {
        for ((i, hour) in Hours.all.withIndex()) {
            App.fixedNow = Engine.shape(today).slots[i].adhan + 60_000
            for ((tab, name) in tabs) {
                val a = main(tab)
                assertSame("$name at ${hour.id}", Skin.of(if (tab == MainActivity.PHONE) Hours.PHONE else hour.inside), a.ink)
                shot(a, "tab_${name}_${hour.id}")
            }
        }
    }

    @Test fun anOpenScreenTurnsAtTheAdhan() {
        val a = main(MainActivity.ZAWIYA); assertSame(Skin.of(Hours.DHUHR.inside), a.ink)
        App.fixedNow = Engine.shape(today).slots[2].adhan + 60_000
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertSame(Skin.of(Hours.ASR.inside), a.ink)
    }

    private fun pictures(name: String) { for ((tab, n) in tabs) shot(main(tab), "bar_${name}_$n") }
    @Test fun inArabic() { App.app.speak(Lang.AR); pictures("ar") }
    @Test fun inUrdu() { App.app.speak(Lang.UR); pictures("ur") }
    /** In every language, on a narrow phone too, no name is broken in the middle of a word, and the doorway covers no place. */
    private fun nothingBroken() {
        for (l in Lang.entries) for (level in listOf(4, 1)) {
            App.app.speak(l); com.samisalah.zawiya.App.prefs.level = level
            val a = main(); settle()
            val door = android.graphics.Rect().also { a.part("add").getGlobalVisibleRect(it) }
            for ((tab, _) in tabs) {
                val v = a.part(tab); if (!v.isShown) continue
                val name = find(v) { it is android.widget.TextView } as android.widget.TextView; val lay = name.layout
                for (k in 1 until lay.lineCount) assertTrue("${l.id} $tab: ${name.text}", name.text[lay.getLineEnd(k - 1) - 1].isWhitespace())
                assertEquals("${l.id} $tab is whole", 0, lay.getEllipsisCount(lay.lineCount - 1))
                val r = android.graphics.Rect().also { v.getGlobalVisibleRect(it) }
                if (a.part("add").isShown) assertFalse("${l.id} $tab at level $level is clear of the doorway", android.graphics.Rect.intersects(r, android.graphics.Rect(door.left + 4, r.top, door.right - 4, r.bottom)))
            }
        }
    }
    @Test @Config(qualifiers = "+w320dp-h640dp") fun namesStayWholeOnANarrowPhone() = nothingBroken()
    @Test @Config(qualifiers = "+w360dp-h780dp") fun namesStayWhole() = nothingBroken()

    @Test @Config(fontScale = 2f) fun withTheLargestText() = pictures("big")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun onASmallPhoneWithTheLargestText() = pictures("small")
}
