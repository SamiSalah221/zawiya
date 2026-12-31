import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.PowerManager
import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.guard.Calls
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.ui.GuideView
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.Skin
import com.samisalah.zawiya.ui.WidgetActivity
import com.samisalah.zawiya.ui.picker
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** The card that says the app looks different, and pictures of what else changed its colors. */
class NewLookTest : Phone() {
    private val p get() = App.prefs
    private val title = "Zawiya looks different"

    /** Set up before this version, with nothing wrong and nothing due. */
    private fun old() {
        val app = RuntimeEnvironment.getApplication()
        android.provider.Settings.Secure.putString(app.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "${app.packageName}/.guard.GuardService")
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
        p.setup = "done"; p.newLook = ""
    }

    /** The clock jumps in these, so an adhan can look late. That is looked at first, or it would stand in the card’s way. */
    private fun home(): MainActivity = Calls.notice(App.now()).let { Calls.seen(); main() }

    private fun card(name: String) {
        old(); val a = home()
        assertTrue("the card is up", a.sheets.showing); assertEquals("shown", p.newLook); shot(a, name)
        val lang = App.app.picked
        if (lang == null) { assertTrue(a.shows(title)); a.press("Got it"); assertFalse(a.sheets.showing) }
    }

    @Test fun onceForSomeoneWhoWasHere() { card("new_look"); assertFalse("never twice", home().sheets.showing) }
    @Test fun inArabic() { App.app.speak(Lang.AR); card("new_look_ar") }
    @Test @Config(fontScale = 2f) fun withLargeText() = card("new_look_big")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 1.3f) fun onASmallPhone() = card("new_look_small")

    @Test fun neverForSomeoneNew() {
        old(); p.setup = "hello"
        assertFalse(home().sheets.showing); assertEquals("no", p.newLook)
        p.setup = "done"; assertFalse("and not once they’re through either", home().sheets.showing)
    }

    @Test fun itWaitsForAPrayer() {
        old(); at("2026-12-29T16:20")
        assertFalse(home().sheets.showing); assertEquals("still owed", "due", p.newLook)
        pray("2026-12-29/asr"); assertTrue(home().sheets.showing)
    }

    @Test fun aSavedCopyDoesNotBringItBack() {
        p.newLook = "due"; val copy = Copy.save()
        assertFalse("never in a saved copy", JSONObject(copy).getJSONObject("prefs").has("newLook"))
        p.newLook = "shown"; Copy.bring(copy); assertEquals("shown", p.newLook)
    }

    /** The guide takes the closed phone’s colors when it opens, and keeps them however the sun moves. */
    @Test fun theGuideByDayAndByNight() {
        for ((look, ink) in listOf("light" to Skin.SHUT_DAY, "dark" to Skin.SHUT_NIGHT)) for (who in listOf("man", "woman")) {
            p.look = look; p.guideWho = who; p.guideAsked = true
            val run = Run("wudu", Guide.prayer(com.samisalah.zawiya.core.Prayer.FAJR, false, false), com.samisalah.zawiya.core.Prayer.FAJR)
            val host = object : GuideView.Host { override fun leave() = Unit }
            val v = GuideView(RuntimeEnvironment.getApplication(), run, null, host)
            assertSame(ink, v.ink); save(v.also { it.setBackgroundColor(it.ink.bg) }, "guide_${look}_$who")
            p.look = if (look == "light") "dark" else "light"
            assertSame("it never turns in the middle", ink, GuideView(RuntimeEnvironment.getApplication(), run, null, host).ink)
        }
    }

    private fun setupByNight(name: String) {
        p.look = "dark"
        for (s in listOf("hello", "times", "why", "held", "ready")) { p.setup = s; shot(main(), "${name}_$s") }
    }
    @Test fun setupAtNight() { old(); p.newLook = "no"; setupByNight("setup_night") }

    @Test fun pickers() {
        for (look in listOf("light", "dark")) {
            p.look = look; val a = main(); assertEquals(if (look == "light") com.samisalah.zawiya.R.style.PickerDay else com.samisalah.zawiya.R.style.PickerNight, picker())
            for ((name, d) in listOf("date" to android.app.DatePickerDialog(a, picker(), null, 2026, 11, 29), "time" to android.app.TimePickerDialog(a, picker(), { _, _, _ -> }, 13, 30, false))) {
                d.show(); settle(); save(d.window!!.decorView, "picker_${name}_$look", .8f); d.dismiss()
            }
        }
    }

    @Test fun eachWidgetChoice() {
        at("2026-12-29T16:20")
        for (look in listOf("light", "dark")) for (choice in listOf("sun", "night", "clear", "phone")) {
            p.look = look; p.widgetLook = choice
            val a = Robolectric.buildActivity(WidgetActivity::class.java, Intent(RuntimeEnvironment.getApplication(), WidgetActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 71)).setup().get()
            shot(a, "widgets_${look}_$choice")
        }
    }

    @Test fun whoPickedOneKeepsIt() {
        assertEquals("with the sun until someone picks", "sun", p.widgetLook)
        p.widgetLook = "night"; assertEquals("night", p.widgetLook)
    }
}
