import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Spell
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The line under the Arabic that says how to say it. */
class SpellTest : Phone() {
    private fun said(ar: String, l: Lang = Lang.EN) = Spell.say(ar, l)!!
    private val sample get() = Adhkar.sets.first { it.id == "morning" }.all.first { it.id == "noharm" }
    private fun find(v: View, s: String): TextView? = (v as? TextView)?.takeIf { it.text.toString() == s } ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it), s) } }

    @Test fun onTheReadingSizePage() {
        val a = main(MainActivity.APPS, "reading")
        val line = find(a.window.decorView, said(sample.ar))!!
        assertEquals("left to right", View.TEXT_DIRECTION_LTR, line.textDirection)
        val at = (line.parent as ViewGroup).indexOfChild(line)
        val meaning = (line.parent as ViewGroup).getChildAt(at + 1) as TextView
        assertEquals("the meaning is still under it", sample.en, meaning.text.toString())
        assertEquals("a screen reader hears the Arabic once", View.IMPORTANT_FOR_ACCESSIBILITY_NO, line.importantForAccessibility)
        shot(a, "spell_reading", 1.5f)
        a.press("Show how to say it"); assertFalse(App.prefs.spellOn); assertFalse(a.shows(said(sample.ar)))
        val copy = Copy.save(); App.prefs.spellOn = true; Copy.bring(copy); assertFalse("off stays off in a copy", App.prefs.spellOn)
    }

    @Test fun underTheAdhkar() {
        val after = Adhkar.sets.first { it.id == "after" }.all
        val a = main(MainActivity.ZAWIYA, "adhkar after")
        assertTrue(after.any { a.shows(said(it.ar)) })
        shot(a, "spell_adhkar", 2.2f)
        App.prefs.spellOn = false
        val b = main(MainActivity.ZAWIYA, "adhkar after")
        assertFalse(after.any { b.shows(said(it.ar)) })
    }

    @Test fun inTurkishAndSpanish() {
        for (l in listOf(Lang.TR, Lang.ES)) { App.app.speak(l); val a = main(MainActivity.APPS, "reading"); assertTrue(a.shows(said(sample.ar, l))); shot(a, "spell_${l.name.lowercase()}", 1.5f) }
    }

    @Test fun arabicAndUrduReadTheScript() {
        for (l in listOf(Lang.AR, Lang.UR)) { App.app.speak(l); val a = main(MainActivity.APPS, "reading"); assertFalse(a.shows(said(sample.ar))); shot(a, "spell_${l.name.lowercase()}", 1.3f) }
    }

    @Test fun onTheClosedPhone() {
        at("2026-12-29T15:12")
        val all = texts(lockShot("spell_lock"))
        assertTrue(Texts.onTime.ar in all)
        assertFalse("a quote is read, not recited", said(Texts.onTime.ar) in all)
    }
}
