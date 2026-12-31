import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Step
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Walk
import com.samisalah.zawiya.ui.GuideView
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.Skin
import com.samisalah.zawiya.ui.SetupPage
import com.samisalah.zawiya.ui.WidgetActivity
import com.samisalah.zawiya.core.SetupSkies
import org.robolectric.Robolectric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every page inside the app in the colors of each prayer, and every line of words on them against what’s behind it. */
class LookTest : Phone() {
    private val wrong = LinkedHashSet<String>()
    private var seen = 0
    /** Words on something that draws itself, and words faded on purpose. Neither can be measured here. */
    private var drawn = 0
    private var faded = 0

    @Test fun setupAndTheRestByDay() = around(false)
    @Test fun setupAndTheRestByNight() = around(true)

    /** Setup, the guide step by step, and the page of widget colors. Setup wears its step’s sky, and the guide goes by the sun. */
    private fun around(night: Boolean) {
        val look = if (night) "night" else "day"
        if (night) App.fixedNow = Engine.shape(today).slots[3].adhan + 60_000
        App.prefs.lat = ICC.lat; App.prefs.lng = ICC.lng; App.prefs.level = 1; Engine.timesChanged()
        for (s in Step.entries - Step.DONE) {
            App.prefs.setup = s.id; App.prefs.setupEnded = false; val a = main()
            assertSame(SetupPage.skyInk(SetupSkies.hour(Step.of(App.prefs.setup)!!)), a.ink); page(a, look, "setup_${s.id}", 1.4f)
        }
        App.prefs.setup = "done"; App.prefs.guideWho = "man"; App.prefs.guideAsked = true
        // opened from inside the app, the guide wears the Fountain’s colors
        val ink = Skin.of(com.samisalah.zawiya.core.Hours.FOUNTAIN)
        // standing, bowing, prostrating and sitting, then two of wudu. A run left over from another test would keep its own look
        for ((room, steps) in listOf("guide pray" to listOf("p-fatihah", "p-ruku", "p-sujud", "p-tashahhud"), "guide wudu" to listOf("hands", "face"))) {
            Walk.page = null
            val a = main(); a.open(room); settle()
            for (step in steps) {
                val run = Walk.page!!; run.at = run.moves.indexOfFirst { it.step == step }; assertTrue("$room has no $step", run.at >= 0); run.page = 0; run.why = false
                a.draw(); settle()
                assertSame("$step by $look", ink, (find(a.window.decorView) { it is GuideView } as GuideView).ink)
                page(a, look, "guide_$step", 1f)
                run.why = true; a.draw(); settle(); page(a, look, "guide_why_$step", 1f)
            }
        }
        Walk.page = null
        val w = Robolectric.buildActivity(WidgetActivity::class.java).setup().get()
        // the preview on it is drawn by the launcher’s own parts, and its colors are measured by the rules
        shot(w, "look_${look}_widgets"); read((w.window.decorView.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup).getChildAt(0).let { page -> (page as ViewGroup).also { it.removeViewAt(it.childCount - 2) } }, "$look widgets")
        assertTrue("${wrong.size} hard to read:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun atFajr() = walk(0, false)
    @Test fun atDhuhr() = walk(1, true)
    @Test fun atAsr() = walk(2, false)
    @Test fun atMaghrib() = walk(3, false)
    @Test fun atIsha() = walk(4, true)

    @Test fun bySun() {
        val day = Engine.shape(today)
        val sunrise = day.sunrise; val maghrib = day.slots[3].adhan
        assertEquals(false, Skin.dark(maghrib - 60_000)); assertEquals(true, Skin.dark(maghrib + 60_000))
        assertEquals(true, Skin.dark(sunrise - 60_000)); assertEquals(false, Skin.dark(sunrise + 60_000))
    }

    /** Someone opens a form, the next adhan comes and they go back to it. Its rows are filled in again with the colors it opened in. */
    @Test fun aSheetLeftOpenOverAnAdhan() {
        val a = day(); a.press("Add"); settle(); assertEquals(true, a.sheets.showing)
        App.fixedNow = Engine.shape(today).slots[2].adhan + 60_000; a.draw(); assertSame("still the colors of Dhuhr", Skin.of(Hours.DHUHR.inside), a.ink)
        a.back(); settle(); a.draw(); assertSame("and once it closes, of Asr", Skin.of(Hours.ASR.inside), a.ink)
    }

    /** The four tabs at one prayer, and with [all] every page on top of them as well. */
    private fun walk(prayer: Int, all: Boolean) {
        App.fixedNow = Engine.shape(today).slots[prayer].adhan + 60_000
        val hour = Hours.all[prayer]; val look = hour.id
        App.store.putTask(Task("t1", "Return the library books", null, null, 2, made = App.now()))
        App.store.putTask(Task("t2", "Lab report", 45, today, 1, made = App.now()))
        val a = main()
        for (tab in listOf(MainActivity.DAY, MainActivity.ZAWIYA, MainActivity.PHONE, MainActivity.APPS)) {
            a.go(tab); settle()
            assertSame("$tab at $look", Skin.of(if (tab == MainActivity.PHONE) Hours.PHONE else hour.inside), a.ink)
            page(a, look, "tab_$tab", 2.6f)
        }
        if (all) {
            val rooms = Doors.rooms.map { it.id } + listOf("adhkar morning", "adhkar after asr", "library The prayers", "guide wudu")
            var opened = 0
            for (room in rooms) {
                a.go(MainActivity.ZAWIYA); a.open(room); settle()
                // the guide covers the screen and keeps the night, and a page that isn’t there goes back to the tab
                if (a.top != room || room == "guide wudu") continue
                opened++; page(a, look, room.replace(' ', '_'), 1.6f)
            }
            assertTrue("only $opened pages opened", opened >= 25)

            // the search, empty, with a switch among what it found and with nothing, and the page of everything
            a.go(MainActivity.APPS); a.open("find"); settle(); page(a, look, "find", 1.2f)
            for ((q, name) in listOf("wudu check" to "find_switch", "qqqq" to "find_nothing")) { (find(a.window.decorView) { it is android.widget.EditText } as android.widget.EditText).setText(q); settle(); page(a, look, name, 1.4f) }
            a.open("everything"); settle(); page(a, look, "everything", 3.6f)

            // what slides up and pops up
            a.go(MainActivity.DAY); settle()
            a.press("Add"); page(a, look, "sheet_add", 1f); a.back(); settle()
            a.sheets.say("Saved.", "Undo") { }; page(a, look, "message", 1f); a.sheets.hush()

            // the day that is only the five prayers
            for (level in 1..3) { App.prefs.level = level; a.go(MainActivity.DAY); settle(); page(a, look, "day_level_$level", 2f) }
        }
        println("$look: $seen lines measured, $drawn on drawn backgrounds and $faded faded ones skipped")
        assertTrue("${wrong.size} hard to read:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    private fun page(a: MainActivity, look: String, name: String, tall: Float) {
        shot(a, "look_${look}_$name", tall)
        read(a.window.decorView, "$look $name")
    }

    private fun read(v: View, where: String) {
        if (v.visibility != View.VISIBLE) return
        if (v is TextView && v.isEnabled) measure(v, where)
        if (v is ViewGroup) (0 until v.childCount).forEach { read(v.getChildAt(it), where) }
    }

    /** The color a background paints: 0 when it paints nothing, and null when it draws itself. */
    private fun color(d: Drawable?): Int? = when (d) {
        null -> 0
        is ColorDrawable -> d.color
        is GradientDrawable -> d.color?.defaultColor ?: 0
        // the mask only shapes the ripple, and is never seen
        is RippleDrawable -> (0 until d.numberOfLayers).filter { d.getId(it) != android.R.id.mask }.map { color(d.getDrawable(it)) }.let { all -> if (all.any { it == null }) null else all.lastOrNull { it!! ushr 24 != 0 } ?: 0 }
        else -> null
    }

    private fun measure(v: TextView, where: String) {
        val hint = v.text.isEmpty()
        val words = (if (hint) v.hint else v.text)?.toString()?.trim().orEmpty()
        if (words.isEmpty()) return
        // walk up to the first solid color, keeping the see through ones on the way
        val washes = ArrayList<Int>()
        var at: View? = v; var under = 0
        while (at != null) {
            if (at.alpha < 1f) { faded++; return }
            val c = color(at.background)
            if (c == null) { drawn++; return }
            if (c ushr 24 == 255) { under = c; break }
            if (c ushr 24 != 0) washes += c
            at = at.parent as? View
        }
        if (under == 0) { drawn++; return }
        washes.asReversed().forEach { under = Colors.over(it, under) }
        val ink = if (hint) v.currentHintTextColor else v.currentTextColor
        val r = Colors.contrast(ink, under)
        seen++
        if (r < 4.5) wrong += "$where: “${words.take(60)}” is ${"%.2f".format(r)} to 1 (${Integer.toHexString(ink)} on ${Integer.toHexString(under)})"
    }
}
