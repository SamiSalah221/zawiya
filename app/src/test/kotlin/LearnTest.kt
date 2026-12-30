import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.SurahPath
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The short surahs, a line at a time, and the voice letting go of the sound. */
class LearnTest : Phone() {
    /** Stands in for the phone's player, and remembers what was opened and let go. */
    private class Sound(val file: String) : Voice.Sound {
        var released = false
        var finish: () -> Unit = {}
        override val ms = 2000
        override fun start(done: () -> Unit) { finish = done }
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

    private fun idle(ms: Long = 0) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun MainActivity.awake() = find(window.decorView) { it.keepScreenOn } != null

    @Test fun aLineRepeatsWithRoomToSayItAndNoWaitAtTheEnd() {
        quiet()
        val a = main(MainActivity.ZAWIYA, "learn"); a.press("Learn it"); assertFalse(a.awake())
        a.press("Listen"); assertTrue("the screen stays on while it plays", a.awake())
        for (n in 1..2) { opened.last().finish(); idle(2600); assertEquals("room to say it", n, opened.size); idle(200); assertEquals(n + 1, opened.size) }
        opened.last().finish(); idle(); letGo(); settle()
        assertEquals(List(3) { "voice/001_1.ogg" }, opened.map { it.file }); assertTrue(a.shows("Listen") && !a.shows("Stop")); assertFalse("and lets go after", a.awake())
    }

    @Test fun aWholeSurahPlaysInOrder() {
        quiet()
        val a = main(MainActivity.ZAWIYA, "learn surah 112"); assertTrue(a.shows("The reciter says these words before verse 1.")); a.press("Listen to the whole surah")
        repeat(5) { opened.last().finish(); idle() }
        assertEquals(List(5) { "voice/112_$it.ogg" }, opened.map { it.file }); letGo(); settle(); assertFalse(a.shows("Stop"))
        assertTrue(main(MainActivity.ZAWIYA, "learn surah 1").shows("seeks refuge"))
    }

    @Test fun aSurahWithOnlyAWholeRecordingStillHasSomethingToHear() {
        quiet(); App.prefs.learnAt = 103
        val a = main(MainActivity.ZAWIYA, "learn"); a.press("Learn it"); assertTrue(a.shows("say it with the reciter")); a.press("Listen to the whole surah"); assertEquals("voice/103.ogg", opened.last().file); shot(a, "learn_line_whole_only", 1.8f)
        Voice.stop()
        App.prefs.learn = SurahPath.write(SurahPath.learned(SurahPath.learned(emptyMap(), "103:1", today.toEpochDay() - 1), "103:2", today.toEpochDay()))
        for (room in listOf("learn go", "learn sofar 103")) { val b = main(MainActivity.ZAWIYA, room); b.press("Listen to the whole surah"); assertEquals("voice/103.ogg", opened.last().file); Voice.stop() }
    }

    @Test fun theAnswersStayOnceItWasHidden() {
        val a = main(MainActivity.ZAWIYA, "learn"); a.press("Learn it"); assertFalse(a.shows("I had it"))
        a.press("Hide it"); a.press("Show it"); assertTrue(a.shows("In the name of Allah") && a.shows("I had it") && a.shows("Not quite"))
        a.press("Not quite"); assertFalse(a.shows("I had it"))
        a.press("I know this one"); a.press("Show it"); a.press("I had it"); assertEquals(2, SurahPath.read(App.prefs.learn).getValue("1:1").rung)
    }

    private fun listening(): MainActivity { quiet(); return main(MainActivity.ZAWIYA, "learn surah 112").also { it.press("Listen to the whole surah"); assertNotNull(Voice.playing) } }

    @Test fun anotherTabStopsIt() { val a = listening(); a.go(MainActivity.DAY); settle(); letGo() }

    @Test fun anotherAppTakingTheSoundStopsIt() { listening(); Voice.lost.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); settle(); letGo() }

    @Test fun headphonesComingOutStopIt() {
        listening(); RuntimeEnvironment.getApplication().sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); settle(); letGo()
    }

    @Test fun aPrayerComingInStopsIt() {
        Beat.run(App.app); listening()
        App.fixedNow = Engine.around(App.now()).first { it.adhan > App.now() }.adhan; Engine.tripsChanged()
        Beat.run(App.app); idle(); letGo()
    }

    @Test fun thePhoneClosingStopsIt() {
        val s = Robolectric.buildService(GuardService::class.java).get()
        GuardService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(s)
        listening(); at("2026-12-29T15:12"); assertNotNull(Engine.lock()); s.check(); idle(); letGo(); s.onDestroy()
    }

    @Test fun everyFileThatShipsOpens() {
        val assets = RuntimeEnvironment.getApplication().assets
        for (f in assets.list("voice")!!) assets.openFd("voice/$f").use { assertTrue(f, it.length > 800) }
    }

    @Test fun rightToLeft() {
        App.prefs.learn = SurahPath.write(SurahPath.learned(emptyMap(), "112:1", today.toEpochDay() - 3))
        for (l in listOf(Lang.AR, Lang.UR, Lang.FA)) {
            App.app.speak(l)
            shot(main(MainActivity.ZAWIYA, "learn"), "learn_home_${l.id}", 2.2f); shot(main(MainActivity.ZAWIYA, "learn surah 1"), "learn_surah_${l.id}", 2.6f); shot(main(MainActivity.ZAWIYA, "learn go"), "learn_review_${l.id}", 1.6f)
        }
    }

    @Test @Config(fontScale = 1.8f) fun largeText() {
        App.prefs.learn = SurahPath.write(SurahPath.learned(emptyMap(), "112:1", today.toEpochDay() - 3))
        shot(main(MainActivity.ZAWIYA, "learn"), "learn_home_large", 2.6f); shot(main(MainActivity.ZAWIYA, "learn go"), "learn_review_large", 2f); shot(main(MainActivity.ZAWIYA, "learn surah 1"), "learn_surah_large", 4f)
    }
}
