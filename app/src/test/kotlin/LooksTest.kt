import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.PowerManager
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.Tone
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Walk
import com.samisalah.zawiya.ui.ArchHead
import com.samisalah.zawiya.ui.GuideView
import com.samisalah.zawiya.ui.KhattView
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.Skin
import com.samisalah.zawiya.ui.WidgetActivity
import com.samisalah.zawiya.ui.Widgets
import com.samisalah.zawiya.ui.picker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** What keeps its own colors: the guide, the widgets and setup. And the pickers, and the name on the first page of setup. */
class LooksTest : Phone() {
    private val p get() = App.prefs

    @After fun closeGuide() { Walk.page = null }

    /** Set up before this version, with nothing wrong and nothing due. */
    private fun old() {
        val app = RuntimeEnvironment.getApplication()
        android.provider.Settings.Secure.putString(app.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "${app.packageName}/.guard.GuardService")
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
        p.setup = "done"
    }

    /** Opening the guide from its page settles its colors again. A redraw doesn’t, and nor does leaving it on the closed phone. */
    @Test fun theGuideOpenedAgain() {
        p.look = "light"; p.guideWho = "man"; p.guideAsked = true
        val a = main(); a.open("guide pray"); settle(); assertEquals(false, Walk.page?.night)
        p.look = "dark"; a.draw(); settle(); assertEquals("in the middle of it", false, Walk.page?.night)
        a.open("guide pray"); settle(); assertEquals(true, Walk.page?.night)

        val run = Run("closed", Guide.prayer(Prayer.FAJR, false, false), Prayer.FAJR)
        val host = object : GuideView.Host { override fun leave() = Unit; override val keeps = true }
        GuideView(RuntimeEnvironment.getApplication(), run, null, host).leave()
        p.look = "light"; assertSame(Skin.SHUT_NIGHT, GuideView(RuntimeEnvironment.getApplication(), run, null, host).ink)
    }

    /** Which colors each choice gives, on either side of Maghrib and of sunrise. */
    @Test fun eachChoiceThroughTheDay() {
        val day = Engine.shape(today); val d = Colors.WIDGET_DARK; val l = Colors.WIDGET_LIGHT
        for ((moment, dark) in listOf(day.sunrise - 60_000 to true, day.sunrise + 60_000 to false, day.slots[3].adhan - 60_000 to false, day.slots[3].adhan + 60_000 to true)) {
            App.fixedNow = moment
            fun look(choice: String): Pair<Tone, Tone> { p.widgetLook = choice; return Widgets.look() }
            val now = if (dark) d else l
            p.look = "sun"; assertEquals(now to now, look("sun")); assertEquals(d to d, look("night")); assertEquals(l to d, look("phone")); assertEquals(Colors.WIDGET_CLEAR to Colors.WIDGET_CLEAR, look("clear"))
            p.look = "light"; assertEquals("like Zawiya", l to l, look("sun"))
            p.look = "dark"; assertEquals("like Zawiya", d to d, look("sun"))
        }
    }

    /** The calligraphy is in the arch, or in the page when there’s no room for the arch. It is never gone. */
    @Test fun theFirstPageKeepsItsName() {
        App.app.getSharedPreferences("zawiya", 0).edit().clear().commit(); p.setup = "hello"; Engine.timesChanged()
        val a = main(); val root = a.window.decorView
        fun arch() = find(root) { it is ArchHead } as ArchHead
        fun name() = find(root) { it is KhattView } as KhattView
        val seen = HashSet<Boolean>()
        for (tall in listOf(1f, .9f, .8f, .7f, .6f, .5f, .4f, 1f)) {
            save(root, "setup_hello_${(tall * 100).toInt()}", tall)
            assertEquals("in the page only without an arch, at $tall", arch().bareNow, name().height > 0); seen += arch().bareNow
        }
        assertEquals("some tall enough for the arch and some not", setOf(true, false), seen)
    }

    /** The guide takes the closed phone’s colors when it opens, and keeps them however the sun moves. */
    @Test fun theGuideByDayAndByNight() {
        for ((look, ink) in listOf("light" to Skin.SHUT_DAY, "dark" to Skin.SHUT_NIGHT)) for (who in listOf("man", "woman")) {
            p.look = look; p.guideWho = who; p.guideAsked = true
            val run = Run("wudu", Guide.prayer(Prayer.FAJR, false, false), Prayer.FAJR)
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
    @Test fun setupAtNight() { old(); setupByNight("setup_night") }

    /** The date and time pickers match the page under them: dark on the pages inside, and by the Look setting during setup. */
    @Test fun pickers() {
        val a = main()
        assertEquals(com.samisalah.zawiya.R.style.PickerNight, picker())
        for ((name, d) in listOf("date" to android.app.DatePickerDialog(a, picker(), null, 2026, 11, 29), "time" to android.app.TimePickerDialog(a, picker(), { _, _, _ -> }, 13, 30, false))) {
            d.show(); settle(); save(d.window!!.decorView, "picker_$name", .8f); d.dismiss()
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
