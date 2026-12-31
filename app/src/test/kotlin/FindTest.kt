import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Find
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.t as say
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.canSwitch
import com.samisalah.zawiya.ui.isOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The search and the page of everything: what they show, what a switch does there, the way back, and that nothing typed is kept. */
class FindTest : Phone() {
    private val p get() = App.prefs

    private fun search(): MainActivity = main(MainActivity.APPS).also { it.press(say("Find anything")); assertEquals("find", it.top) }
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
        a.back(); settle(); assertNull(a.top)
        a.press("Find anything"); assertEquals("forgotten once it closed", "", a.box().text.toString())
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

    private fun MainActivity.enter() { box().onEditorAction(EditorInfo.IME_ACTION_GO); settle() }

    @Test fun enterOpensTheFirstAndNeverMakesATask() {
        val a = search(); a.ask("qibla"); a.enter(); assertEquals("qibla", a.top)
        a.back(); settle(); a.ask("asdf qwer"); a.enter()
        assertEquals("find", a.top); assertFalse("no task sheet", a.sheets.showing)
    }

    @Test fun withNothingFoundThereIsAQuietDoorAndTheTaskLine() {
        p.level = 0
        val a = search(); a.ask("asdf qwer"); shot(a, "find_nothing_door")
        assertNotNull(a.at("door")); assertNull(a.at("card")); assertTrue(a.shows("as a task"))
        a.touch("door"); assertEquals("hearts", a.top)
    }

    @Test fun anErrandKeepsItsTaskLine() {
        val a = search(); a.ask("buy tissues, baby is crying"); shot(a, "find_errand")
        assertNotNull(a.at("find:hearts")); assertNull(a.at("card")); assertTrue(a.shows("as a task"))
    }

    @Test fun arabicInTheEnglishAppBringsTheCardInEnglish() {
        val a = search(); a.ask("أريد أن أموت"); shot(a, "find_hard_typed_ar")
        assertNotNull(a.at("card")); assertTrue(a.shows(Find.CARD_TITLE)); assertFalse(a.shows("as a task"))
    }

    @Test fun whatTheLevelLeavesOutOpensAsMoreDoesIt() {
        p.level = 1
        val a = search(); a.ask("habits"); a.touch("find:habits"); a.press("Turn it on")
        assertEquals("habits", a.top); assertTrue("habits" in p.opened); a.back(); settle(); assertEquals("find", a.top)
    }

    // ---- someone in distress ----

    /** A keypad on the made up phone, so there's something to open. */
    private fun keypad() {
        val pm = shadowOf(App.app.packageManager); val c = ComponentName("com.android.dialer", "com.android.dialer.Main")
        pm.addActivityIfNotPresent(c)
        pm.addIntentFilterForActivity(c, IntentFilter(Intent.ACTION_DIAL).apply { addCategory(Intent.CATEGORY_DEFAULT) })
    }

    private fun hard(name: String, asked: String, tall: Float = 1f) {
        keypad(); p.level = 1
        val a = search(); a.ask(asked); shot(a, "find_hard_$name", tall)
        assertNotNull(a.at("card")); assertNotNull(a.at("find:hearts"))
        for (x in listOf(Find.CARD_TITLE, Find.CARD_TEXT, Find.CARD_BUTTON)) assertTrue(x, a.shows(say(x)))
    }

    @Test fun hardByDay() { p.look = "light"; hard("day", "i want to die") }
    @Test fun hardByNight() { p.look = "dark"; at("2026-12-29T20:00"); hard("night", "i want to die") }
    @Test fun hardInArabic() { App.app.speak(Lang.AR); hard("ar", "أريد أن أموت") }
    @Test fun hardInUrdu() { App.app.speak(Lang.UR); hard("ur", "میں مرنا چاہتا ہوں") }
    @Test @Config(fontScale = 2f) fun hardOnVeryLargeText() = hard("large", "i want to die", 2f)
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi") fun hardOnASmallPhone() = hard("small", "i want to die")
    @Test fun sadByDay() { p.level = 1; val a = search(); a.ask("i feel sad"); shot(a, "find_sad_day"); assertNotNull(a.at("find:hearts")); assertNull(a.at("card")); assertFalse(a.shows("Not in view at your level")) }

    @Test fun theCardOffersNothingElseAndKeepsNothing() {
        keypad()
        val a = search(); val before = p.stored.toString()
        a.ask("i want to die")
        assertNull("nothing to flip", find(a.window.decorView) { (it.tag as? String)?.startsWith("switch:") == true })
        assertFalse(a.shows("as a task")); assertFalse(a.shows("Nothing by that name")); assertNull(a.at("chip:wudu"))
        a.box().onEditorAction(EditorInfo.IME_ACTION_GO); settle()
        assertEquals("enter opens nothing", "find", a.top); assertFalse(a.sheets.showing)
        assertEquals("nothing kept", before, p.stored.toString())
        a.press(say(Find.CARD_BUTTON))
        val went = shadowOf(a).nextStartedActivity; assertEquals(Intent.ACTION_DIAL, went.action); assertNull("no number", went.data)
    }

    @Test fun withNothingToOpenThereIsNoButton() {
        val a = search(); a.ask("i want to die")
        assertNotNull(a.at("card")); assertFalse(a.shows(Find.CARD_BUTTON))
    }

    @Test fun forHowYouFeelOpensAtLevel1WithoutTurningAnythingOn() {
        p.level = 1
        val a = search(); a.ask("i want to die"); val opened = p.opened; val explained = p.explained
        a.touch("find:hearts")
        assertEquals("hearts", a.top); assertFalse(a.sheets.showing); assertEquals(opened, p.opened); assertEquals(explained, p.explained)
    }

    // ---- the nine switches ----

    private val nine get() = Find.all.filter { it.setting != null }

    /** Every switch at [level]: by its own switch where the level shows it, and by opening it where it doesn't. */
    private fun flipAll(level: Int) {
        shadowOf(App.app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertEquals(9, nine.size)
        for (h in nine) {
            val s = h.setting!!
            if (!canSwitch(s)) continue
            p.level = level; p.opened = emptySet(); p.explained = emptySet()
            // off to begin with, except make ups, which nobody has touched
            if (s != "makeUps" && isOn(s)) p.restore(mapOf(s to false), listOf(s))
            if (s == "momentsOn") p.momentAt = 1234L
            val on = isOn(s); val before = p.stored[s]; val at = p.momentAt
            val a = search(); a.ask(h.name)
            if (a.at("switch:${h.id}") != null) {
                a.touch("switch:${h.id}")
                if (a.sheets.showing) {
                    a.press("Not now"); assertEquals("${h.id}: not now changes nothing", on, isOn(s)); assertEquals(before, p.stored[s])
                    a.touch("switch:${h.id}"); a.press("Turn it on")
                }
                assertEquals("${h.id} flipped", !on, isOn(s))
                a.press("Undo")
                assertEquals("${h.id} undone", on, isOn(s)); assertEquals("${h.id}: stored as before", before, p.stored[s])
                if (s == "momentsOn") assertEquals("the dhikr keeps its time", at, p.momentAt)
            } else {
                a.touch("find:${h.id}")
                if (a.sheets.showing) {
                    val opened = p.opened
                    a.press("Not now"); assertEquals("${h.id}: not now changes nothing", on, isOn(s)); assertEquals(opened, p.opened)
                    a.touch("find:${h.id}"); a.press("Turn it on")
                }
                assertTrue("${h.id} is in view now", h.feature!! in p.explained || p.opened.isNotEmpty())
            }
            a.finish()
        }
    }

    @Test fun theNineSwitchesWhereTheLevelHasThem() = flipAll(4)
    @Test fun theNineSwitchesAtLevel1() = flipAll(1)

    @Test fun dhikrWithoutThePermissionDoesNotSayItIsOn() {
        p.level = 0; p.momentsOn = false
        val a = search(); a.ask("dhikr through the day"); a.touch("switch:dhikr")
        assertFalse(a.shows("is on."))
    }

    @Test fun whileThePhoneIsClosedNothingIsTurnedOn() {
        at("2026-12-29T15:20")
        assertNotNull("closed for Asr", com.samisalah.zawiya.guard.Engine.lock())
        p.level = 1; p.wuduOn = false
        val a = search(); a.ask("wudu check"); val opened = p.opened
        a.touch("find:wuducheck")
        assertFalse(a.sheets.showing); assertFalse(p.wuduOn); assertEquals(opened, p.opened); assertEquals("addons", a.top)
    }

    // ---- leaving ----

    @Test fun leavingZawiyaEmptiesTheBoxAndAPauseDoesNot() {
        val c = Robolectric.buildActivity(MainActivity::class.java, Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).putExtra("tab", MainActivity.APPS)).setup()
        val a = c.get(); settle(); a.press("Find anything"); a.ask("i’m on my period")
        c.pause().resume(); settle(); assertEquals("i’m on my period", a.box().text.toString())
        c.pause().stop(); settle(); assertEquals("", a.box().text.toString()); assertNull(a.at("find:rest"))
        c.restart().start().resume(); settle(); assertEquals("", a.box().text.toString())
    }
}
