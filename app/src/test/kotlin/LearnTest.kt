import android.content.Context
import android.content.Intent
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.SurahPath
import com.samisalah.zawiya.guard.Voice
import com.samisalah.zawiya.ui.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The short surahs, a line at a time, and the voice letting go of the sound. */
class LearnTest : Phone() {
    /** Stands in for the phone's player, and remembers what was opened and let go. */
    private class Sound(val file: String) : Voice.Sound {
        var released = false
        override val ms = 2000
        override fun start(done: () -> Unit) = Unit
        override fun release() { released = true }
    }
    private val opened = mutableListOf<Sound>()
    private fun quiet() { Voice.open = { _: Context, f: String -> Sound(f).also { opened += it } } }
    private val real = Voice.open
    @After fun putBack() { Voice.stop(); Voice.open = real }

    private fun letGo() = assertTrue("still holding the sound", Voice.playing == null && opened.all { it.released })

    @Test fun aNewLineThenTheNext() {
        val a = main(MainActivity.ZAWIYA, "learn"); assertTrue(a.shows("No scholar has heard or read this yet") && a.shows("Your new line") && a.shows("Al-Fatihah, line 1")); shot(a, "learn_home", 2f)
        a.press("Learn it"); assertTrue(a.shows("Line 1 of 7") && a.shows("In the name of Allah")); shot(a, "learn_line", 1.6f)
        a.press("Hide it"); assertFalse(a.shows("In the name of Allah")); assertTrue(a.shows("Say it, then check.")); shot(a, "learn_hidden")
        a.press("Not quite"); assertTrue("nothing is kept for a line not had yet", App.prefs.learn.isEmpty() && a.shows("In the name of Allah"))
        a.press("Hide it"); a.press("I had it"); assertEquals(setOf("1:1"), SurahPath.read(App.prefs.learn).keys); assertTrue(a.shows("That’s enough for today"))
        at("2026-12-30T14:00"); val b = main(MainActivity.ZAWIYA, "learn"); assertTrue(b.shows("Say what you know")); b.press("Start")
        assertFalse("hidden until they ask", b.shows("In the name of Allah")); b.press("Show it"); b.press("I had it")
        assertEquals(1, SurahPath.read(App.prefs.learn).getValue("1:1").rung); assertTrue(b.shows("Line 2 of 7"))
        b.press("I know this one"); b.press("I had it"); assertEquals(2, SurahPath.read(App.prefs.learn).getValue("1:2").rung)
    }

    @Test fun nothingIsWrittenToTheirOwnQuran() {
        val a = main(MainActivity.ZAWIYA, "learn surah 112"); a.press("I already know this surah")
        assertEquals(4, SurahPath.read(App.prefs.learn).size)
        for (k in listOf("hifz", "amount", "revising", "juz", "page")) assertEquals("", App.prefs.quran(k))
        assertTrue(App.store.kept(today.toString()).none { it.key == "hifz" || it.key == "murajaah" })
    }

    @Test fun listenAndLeave() {
        quiet()
        val a = main(MainActivity.ZAWIYA, "learn"); a.press("Learn it"); a.press("Listen")
        assertEquals("voice/001_1.ogg", opened.single().file); assertNotNull(Voice.playing); assertTrue(a.shows("Stop"))
        a.press("Stop"); letGo()
        a.press("Listen"); a.press("Hide it"); assertNotNull("hiding the line keeps it playing", Voice.playing)
        a.back(); settle(); letGo()
    }

    @Test fun letsGoWhenTheAppGoesBackOrTheTabChanges() {
        quiet()
        val c = Robolectric.buildActivity(MainActivity::class.java, Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).putExtra("tab", MainActivity.ZAWIYA)).setup()
        val a = c.get(); a.open("learn surah 114"); settle()
        a.press("Listen to the whole surah"); assertEquals("voice/114.ogg", opened.single().file); assertTrue(a.shows("no clear pause"))
        c.pause(); settle(); letGo()
        c.resume(); settle(); a.press("Listen to the whole surah"); a.open("learn surah 1"); settle(); letGo()
        assertNull(Voice.playing)
    }

    @Test fun everyFileThatShipsOpens() {
        val assets = RuntimeEnvironment.getApplication().assets
        for (f in assets.list("voice")!!) assets.openFd("voice/$f").use { assertTrue(f, it.length > 800) }
    }

    @Test fun rightToLeft() {
        App.prefs.learn = SurahPath.write(SurahPath.learned(emptyMap(), "112:1", today.toEpochDay() - 3))
        for (l in listOf(Lang.AR, Lang.UR)) {
            App.app.speak(l)
            shot(main(MainActivity.ZAWIYA, "learn"), "learn_home_${l.id}", 2.2f); shot(main(MainActivity.ZAWIYA, "learn surah 1"), "learn_surah_${l.id}", 2.6f); shot(main(MainActivity.ZAWIYA, "learn go"), "learn_review_${l.id}", 1.6f)
        }
    }

    @Test @Config(fontScale = 1.8f) fun largeText() {
        App.prefs.learn = SurahPath.write(SurahPath.learned(emptyMap(), "112:1", today.toEpochDay() - 3))
        shot(main(MainActivity.ZAWIYA, "learn"), "learn_home_large", 2.6f); shot(main(MainActivity.ZAWIYA, "learn go"), "learn_review_large", 2f); shot(main(MainActivity.ZAWIYA, "learn surah 1"), "learn_surah_large", 4f)
    }
}
