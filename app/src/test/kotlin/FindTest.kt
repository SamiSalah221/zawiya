import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.t as say
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** The search and the page of everything: what they show, what a switch does there, the way back, and that nothing typed is kept. */
class FindTest : Phone() {
    private val p get() = App.prefs

    private fun search(): MainActivity = main().also { it.press(say("Find or add")); assertEquals("find", it.top) }
    private fun MainActivity.box() = find(window.decorView) { it is EditText } as EditText
    private fun MainActivity.ask(s: String) { box().setText(s); box().setSelection(s.length); settle() }
    private fun MainActivity.at(tag: String): View? = find(window.decorView) { it.tag == tag }
    private fun MainActivity.touch(tag: String) { settle(); assertNotNull("nothing tagged $tag", at(tag)); at(tag)!!.performClick(); settle() }

    private fun pictures(name: String, asked: String, tall: Float = 1f) {
        val a = search(); shot(a, "find_empty_$name", tall)
        a.ask(asked); shot(a, "find_results_$name", tall)
        a.ask("qqqq"); shot(a, "find_nothing_$name", tall)
        a.ask(""); a.press(say("See everything Zawiya does")); shot(a, "find_everything_$name", tall + 2.6f)
    }

    @Test fun byDay() { p.look = "light"; pictures("day", "wudu") }
    @Test fun byNight() { p.look = "dark"; at("2026-12-29T20:00"); pictures("night", "wudu") }
    @Test fun level1() {
        p.level = 1; pictures("level1", "prayer")
        val a = search(); assertNotNull(a.at("chip:guide")); assertNull("nothing a beginner can't open", a.at("chip:reels"))
        a.ask("habits"); shot(a, "find_above_level"); assertTrue(a.shows("Not in view at your level"))
        a.ask("qqqq"); assertFalse("no tasks at this level", a.shows("as a task"))
    }
    @Test @Config(fontScale = 2f) fun onVeryLargeText() { pictures("large", "wudu", 2f) }
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi") fun onASmallPhone() { pictures("small", "wudu") }
    @Test fun inArabic() { App.app.speak(Lang.AR); pictures("ar", "وضوء") }
    @Test fun inUrdu() { App.app.speak(Lang.UR); pictures("ur", "وضو") }
    @Test fun inFarsi() { App.app.speak(Lang.FA); pictures("fa", "وضو") }

    @Test fun aChipFillsTheBox() {
        val a = search(); a.touch("chip:wudu")
        assertEquals("wudu", a.box().text.toString()); assertNotNull(a.at("find:wudu"))
    }

    @Test fun aSwitchDoesWhatItsPageDoesAndCanBeUndone() {
        p.wuduOn = false
        val a = search(); a.ask("wudu check"); val box = a.box()
        a.touch("switch:wuducheck"); shot(a, "find_switched")
        assertTrue(p.wuduOn); assertTrue(a.shows("Wudu check is on."))
        assertSame("the box stays as it is", box, a.box()); assertEquals("wudu check", a.box().text.toString())
        a.press("Undo"); assertFalse(p.wuduOn)
    }

    @Test fun whatHoldsSomeoneHasNoSwitchHere() {
        val a = search()
        for (q in listOf("days without prayer" to "rest", "lowering the gaze" to "gaze", "strict mode" to "strict", "how the phone closes" to "closes")) {
            a.ask(q.first); assertNotNull(a.at("find:${q.second}")); assertNull(q.second, a.at("switch:${q.second}"))
        }
    }

    @Test fun backFromAPageComesBackToWhatWasTyped() {
        val a = search(); a.ask("qibla"); a.touch("find:qibla"); assertEquals("qibla", a.top)
        a.back(); settle(); assertEquals("find", a.top); assertEquals("qibla", a.box().text.toString())
        a.back(); settle(); assertNull(a.top); assertNull(a.door)
        a.press("Find or add"); assertEquals("forgotten once it closed", "", a.box().text.toString())
    }

    @Test fun whatHadADoorComesBackTooAndThePageOfEverythingDoes() {
        val a = search(); a.ask("phone today"); a.touch("find:report"); assertEquals("usage", a.top); a.back(); settle(); assertEquals("find", a.top)
        a.ask("today’s tasks"); a.touch("find:tasks"); assertEquals("whole", a.top); a.back(); settle(); assertEquals("find", a.top)
        a.ask(""); a.press("See everything Zawiya does"); a.touch("all:qibla"); assertEquals("qibla", a.top)
        a.back(); settle(); assertEquals("everything", a.top); a.back(); settle(); assertEquals("find", a.top)
    }

    @Test fun whatWasTypedIsNotSavedWithTheScreen() {
        val a = search(); a.ask("something private"); assertFalse(a.box().isSaveEnabled)
        assertFalse("something private" in a.window.saveHierarchyState().toString())
        assertTrue("nor among the settings", App.prefs.stored.values.none { "something private" in it.toString() })
    }

    @Test fun enterOpensTheFirstOrMakesATask() {
        val a = search(); a.ask("qibla"); a.box().onEditorAction(EditorInfo.IME_ACTION_GO); settle(); assertEquals("qibla", a.top)
        a.back(); settle(); a.ask("zzzz"); a.box().onEditorAction(EditorInfo.IME_ACTION_GO); settle()
        assertTrue("the task sheet, with the words in it", a.sheets.showing); assertTrue(a.shows("Something to do"))
    }

    @Test fun whatTheLevelLeavesOutOpensAsMoreDoesIt() {
        p.level = 1
        val a = search(); a.ask("habits"); a.touch("find:habits"); a.press("Turn it on")
        assertEquals("habits", a.top); assertTrue("habits" in p.opened); a.back(); settle(); assertEquals("find", a.top)
    }
}
