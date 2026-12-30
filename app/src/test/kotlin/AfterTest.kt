import android.app.NotificationManager
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Notes
import com.samisalah.zawiya.ui.AfterActivity
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import android.content.Intent

/** The adhkar that come up once a prayer is done. */
class AfterTest : Phone() {
    private val nm get() = shadowOf(App.app.getSystemService(NotificationManager::class.java))
    private fun note() = nm.getNotification(AfterPrayer.ID)
    private fun asr() = Engine.slots(today).first { it.prayer == Prayer.ASR }
    private fun started() = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity?.takeIf { it.component?.className == AfterActivity::class.java.name }
    private fun show(app: String = "com.example", free: Set<String> = emptySet(), busy: Boolean = false) = AfterPrayer.show(App.app, app, free, busy)
    private fun screen(p: String) = Robolectric.buildActivity(AfterActivity::class.java, Intent(RuntimeEnvironment.getApplication(), AfterActivity::class.java).putExtra("prayer", p)).setup().get().also { settle() }

    @Test fun atHome() {
        Notes.channels(App.app); at("2026-12-29T15:20"); assertNull("nothing before he prays", AfterPrayer.due()); Engine.plan(asr(), Plan.HOME); Engine.swore(asr(), false)
        assertEquals("the moment he says it", Prayer.ASR, AfterPrayer.due()?.slot?.prayer); assertNotNull("with the lock service off, a notification", note()); assertNull("never a sound", note()?.sound)
        assertFalse("not over a call", show(busy = true)); assertTrue("the screen", show()); assertEquals("asr", started()?.getStringExtra("prayer")); assertFalse("once", show()); assertNull(AfterPrayer.due()); assertNotNull("the Zawiya page still offers them", AfterPrayer.waiting())
        val a = screen("asr"); shot(a, "after_home"); assertTrue(a.shows("Adhkar after Asr")); a.press("Read them now"); assertTrue(a.isFinishing); assertNull(note()); assertNull("read", AfterPrayer.waiting())
        val go = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity ?: shadowOf(a).nextStartedActivity; assertEquals("adhkar after asr", go.getStringExtra("room"))
    }

    @Test fun atTheMasjid() {
        Notes.channels(App.app); at("2026-12-29T15:50"); Engine.plan(asr(), Plan.MASJID, asr().iqamahs[0]); Engine.arrived(asr()); Beat.run(App.app); assertNull(AfterPrayer.due()); assertNull(note())
        assertTrue("it wakes up for it", asr().iqamahs[0] + 12 * MIN in AfterPrayer.times(App.now()))
        at("2026-12-29T16:11"); Beat.run(App.app); assertNull("he’s still praying", note()); at("2026-12-29T16:12"); Beat.run(App.app); assertEquals("Adhkar after Asr", note().extras.getString("android.title"))
        assertFalse("never over a map or a Quran", show("com.maps", setOf("com.maps"))); assertTrue("once he’s on something else", show()); assertEquals("asr", started()?.getStringExtra("prayer")); assertFalse(show())
        AfterPrayer.clear(App.app); at("2026-12-29T16:20"); Beat.run(App.app); assertNull("told once", note())
    }

    @Test fun readEarly() {
        at("2026-12-29T15:50"); Engine.plan(asr(), Plan.MASJID, asr().iqamahs[0]); Engine.arrived(asr()); at("2026-12-29T16:08"); main(MainActivity.ZAWIYA, "adhkar after"); at("2026-12-29T16:12"); assertNull("he already has", AfterPrayer.due()); assertFalse(show())
    }

    @Test fun offAndLater() {
        Notes.channels(App.app); val a = main(MainActivity.APPS, "adhan"); assertTrue(a.shows("Bring up the adhkar")); a.press("15 min"); assertEquals("the word before iqamah and this share a number", true, App.prefs.afterMin == 15 || App.prefs.iqamahMin == 15); shot(a, "after_settings", 2.2f)
        App.prefs.afterMin = 20; at("2026-12-29T15:50"); Engine.plan(asr(), Plan.MASJID, asr().iqamahs[0]); Engine.arrived(asr()); at("2026-12-29T16:15"); assertNull(AfterPrayer.due()); at("2026-12-29T16:20"); assertNotNull(AfterPrayer.due())
        App.prefs.afterOn = false; assertNull(AfterPrayer.due()); App.prefs.afterOn = true; App.prefs.adhkar = "none"; assertNull(AfterPrayer.due())
        App.prefs.adhkar = "zawiya"; assertTrue(main(MainActivity.ZAWIYA).shows("Adhkar after Asr"))
    }

    @Test fun everyPrayerAndLanguage() {
        for (p in Prayer.entries) assertTrue(screen(p.id).let { shot(it, "after_${p.id}"); it.shows("Adhkar after ${p.label}") })
        for (l in listOf(Lang.AR, Lang.TR, Lang.ES, Lang.UR, Lang.FA)) { App.app.speak(l); shot(screen("maghrib"), "after_${l.name.lowercase()}") }
    }
}
