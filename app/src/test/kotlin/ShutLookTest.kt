import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Arrive
import com.samisalah.zawiya.core.Dua
import com.samisalah.zawiya.core.HeartTexts
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Saying
import com.samisalah.zawiya.core.Spell
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.slot
import com.samisalah.zawiya.core.t as word
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.AtMasjid
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Due
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Heart
import com.samisalah.zawiya.guard.Levelled
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.OtherMasjid
import com.samisalah.zawiya.guard.Stand
import com.samisalah.zawiya.guard.Trial
import com.samisalah.zawiya.guard.Walk
import com.samisalah.zawiya.ui.AfterActivity
import com.samisalah.zawiya.ui.ArchHead
import com.samisalah.zawiya.ui.AskActivity
import com.samisalah.zawiya.ui.ElsewhereActivity
import com.samisalah.zawiya.ui.HoldButton
import com.samisalah.zawiya.ui.LockView
import com.samisalah.zawiya.ui.RestView
import com.samisalah.zawiya.ui.breakAtHyphens
import com.samisalah.zawiya.ui.recited
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The closed phone and the screens that belong with it, in every state: a picture of each, nothing cut or too small to tap, the way out in
 * reach, and every word and thing to tap in its order, as they were before the new look. A change to the look can't drop one.
 */
class ShutLookTest : Phone() {
    /** A screen, and what it says from top to bottom. Times and counts are read as “#”. */
    private class Seen(val root: View, val words: List<String>? = null)

    private val c get() = RuntimeEnvironment.getApplication()

    @After fun clear() { Stand.forget(); Walk.end(); App.prefs.quietFor = emptySet(); App.prefs.visit = ""; App.prefs.atIn = false; Apps.forget() }

    // ---- reading a screen ----

    private fun plain(s: String) = s.replace(Regex("[\u2066-\u2069\u200b]"), "").replace(Regex("[0-9]+([.][0-9]+)?"), "#")

    private fun said(v: View): List<String> {
        if (v.visibility != View.VISIBLE) return emptyList()
        val name = v.contentDescription?.toString()
        return when {
            v is HoldButton -> listOf("hold: " + name!!.removeSuffix(". Press and hold for three seconds."))
            v is EditText -> listOf("box: " + v.hint)
            v.isClickable && v !is ScrollView && v !is RestView -> listOf("tap: " + (name ?: (v as TextView).text.toString()))
            v is TextView -> listOf(v.text.toString())
            else -> listOfNotNull(name) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { said(g.getChildAt(it)) } } ?: emptyList())
        }.filter { it.isNotEmpty() }
    }

    private fun all(v: View): List<View> = if (v.visibility != View.VISIBLE) emptyList() else
        listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())

    private fun bottom(v: View, root: View): Int { var y = v.height; var at: View = v; while (at !== root) { y += at.top; at = at.parent as View; y -= at.scrollY }; return y }

    private fun fits(root: View, where: String) {
        val d = c.resources.displayMetrics.density
        val tap = (48 * d).toInt()
        for (v in all(root)) {
            if (v is TextView && v !is EditText && v.text.isNotEmpty()) {
                val l = v.layout ?: error("$where: “${v.text}” was never laid out")
                assertTrue("$where: “${v.text}” is cut", l.height + v.compoundPaddingTop + v.compoundPaddingBottom <= v.height + 1)
                assertTrue("$where: “${v.text}” is cut short", l.getLineEnd(l.lineCount - 1) >= v.text.length && (0 until l.lineCount).all { l.getEllipsisCount(it) == 0 })
            }
            if (v.isClickable && v !is ScrollView && v !is LockView && v !is RestView) assertTrue("$where: ${said(v)} is too small to tap, ${v.width} by ${v.height}", v.height >= tap && v.width >= tap)
            if (v is ArchHead) assertFalse("$where: “${v.line}” runs out of its place", v.spills)
            if (v.tag == "exit") assertTrue("$where: the exit is off the screen", bottom(v, root) <= root.height)
            if (v is ScrollView) {
                assertTrue("$where: no room left for the words", v.height >= tap)
                // when there's more than fits, the arch has already gone
                val head = all(root).filterIsInstance<ArchHead>().firstOrNull()
                if (head != null && all(v).none { it === head } && v.getChildAt(0).height > v.height + 1) assertTrue("$where: the arch stayed while words are off the screen", head.height < (150 * d).toInt())
            }
        }
    }

    // ---- what many of them share ----

    private val dock = listOf("tap: Quran", "tap: Maps", "tap: Clock", "tap: Calls")
    private val exit = "tap: Emergency exit"
    private val end get() = dock + exit
    private val asrKey = "2026-12-29/asr"

    private fun spelled(ar: String) = listOfNotNull(if (recited(ar) && App.prefs.spellOn) Spell.say(ar, Words.lang)?.let(::breakAtHyphens) else null)
    /** As the closed phone writes one of its sayings. */
    private fun saying(s: Saying) = listOf(s.ar) + spelled(s.ar) + if (Say.meaning(s.en)) "${s.en} ${Say.cite(s.cite)}" else Say.cite(s.cite)
    /** As a card writes one. */
    private fun card(ar: String, en: String, cite: String) = listOf(ar) + spelled(ar) + listOfNotNull(en.takeIf { Say.meaning(it) }) + Say.cite(cite)
    private val wudu get() = if (Levelled.wudu) listOf("Make wudu first.", "tap: I have it") else emptyList()
    private val swear = "You’re swearing by Allah, so only hold this once it’s true."

    private fun fresh(time: String = "2026-12-29T15:20") {
        Stand.stop(); Stand.forget(); Walk.end(); Apps.forget()
        with(App.prefs) { level = 0; closing = "full"; travel = "auto"; standOn = false; duas = emptyList(); wudu = false; wallahi = true; visit = ""; atIn = false; shut = emptyMap(); quietFor = emptySet(); startedAt = t("2026-12-29T00:00") }
        App.store.putPrayer(asrKey, Rec()); App.store.putPrayer("2026-12-29/maghrib", Rec())
        at(time)
    }

    private fun closed(lock: Lock? = Engine.lock(), metres: Float? = null, since: Long = App.now()) = LockView(c, host).also { it.update(lock ?: error("not locked"), metres, since) }
    private fun gate() = (Engine.lock() as Lock.Prayer).gate
    private fun press(v: View, s: String) { assertTrue("nothing to tap called $s in ${texts(v)}", tap(v, s)) }

    // ---- the states ----

    private fun ask(): Seen {
        fresh("2026-12-29T15:12")
        return Seen(closed(), listOf("Iqamah in # min", "Masjid or home?", "Adhan was 3:11 PM. Iqamah is at 4:00 PM.", "tap: Going to the masjid. Phone closes at 3:20 PM until you get there",
            "tap: Praying at home. Phone stays closed until you’ve prayed", "tap: I’m already at a masjid. One you haven’t saved") + saying(Texts.onTime) + end)
    }

    private fun gentle(): Seen {
        fresh("2026-12-29T15:12"); App.prefs.closing = "gentle"
        val s = gate().slot!!
        return Seen(closed(), listOf("Iqamah in # min", "Masjid or home?", "Adhan was 3:11 PM. Iqamah is at 4:00 PM.", "It opens by itself at 3:22 PM.",
            "tap: Going to the masjid. " + Closing.going(t("2026-12-29T15:20")), "tap: Praying at home. " + Closing.home(s), "tap: I’m already at a masjid. One you haven’t saved") + saying(Texts.onTime) + end)
    }

    private fun dua(): Seen {
        fresh(); App.prefs.duas = listOf(Dua("a", "Yusuf", "his exam on Thursday", made = 1), Dua("b", "Maryam", made = 2))
        val v = closed()
        val up = Heart.up(Heart.between()!!).map { "tap: " + if (it.about.isEmpty()) it.name else "${it.name}. ${it.about}" }
        val y = HeartTexts.answered
        return Seen(v, listOf("Iqamah in # min", "Masjid or home?", "Adhan was 3:11 PM. Iqamah is at 4:00 PM.", "tap: Going to the masjid. Phone stays closed until you get there",
            "tap: Praying at home. Phone stays closed until you’ve prayed", "tap: I’m already at a masjid. One you haven’t saved", "Make dua for") + up +
            y.ar + (if (Say.meaning(y.en)) "${y.en} ${Say.cite(y.cite)}" else Say.cite(y.cite)) + saying(Texts.onTime) + end)
    }

    private fun friday(): Seen {
        fresh("2027-01-01T11:55"); App.prefs.startedAt = t("2027-01-01T07:00")
        val s = gate().slot!!; val now = App.now()
        val khutbahs = s.iqamahs.filter { it > now - 30 * 60_000 }.map { "tap: Khutbah at ${Engine.hm(it)}. " +
            if (it - 40 * 60_000 <= now) "Phone stays closed until you get there" else "Phone closes at ${Engine.hm(it - 40 * 60_000)} until you get there" }
        val home = "tap: Praying Dhuhr at home. " + if (now < s.adhan) "Phone closes at the adhan until you’ve prayed" else "Phone stays closed until you’ve prayed"
        val there = if (OtherMasjid.may(s)) listOf("tap: I’m already at a masjid. One you haven’t saved") else emptyList()
        return Seen(closed(), listOf("Jumu’ah", "Masjid or home?", "Which khutbah are you going to?") + khutbahs + home + there + saying(Texts.onTime) + end)
    }

    private val head = listOf("40 min left", "Head to the masjid", "Iqamah is at 4:00 PM. Your phone opens when you get there.")
    private val otherWays = listOf("tap: I’m already at a masjid", "tap: I’m praying at home instead")

    private fun go(stuck: Boolean): Seen {
        fresh(); App.store.putPrayer(asrKey, Rec(Plan.MASJID, iqamah = t("2026-12-29T16:00")))
        return if (stuck) Seen(closed(since = App.now() - 3 * 60_000),
            head + "Finding you" + "tap: Directions" + "GPS can’t confirm you’re there. If you are, hold this." + "hold: Wallahi, I’m at the masjid" + wudu + otherWays + end)
        else Seen(closed(metres = 1450f), head + word("{0} away", Say.far(1450f)) + "tap: Directions" + wudu + otherWays + end)
    }

    private fun elsewhereWords(): List<String> {
        val s = Engine.around(App.now()).first { it.key == asrKey }
        return listOf("At another masjid", "Iqamah there isn’t known, so about 3:56 PM.", "Your phone opens now. It’s logged at the masjid a little after it starts.", "It starts at") +
            com.samisalah.zawiya.core.Elsewhere.choices(App.now(), s).map { "tap: " + Engine.bare(it) } + swear + "hold: Wallahi, I’m at a masjid" + "tap: Never mind"
    }

    private fun there(): Seen {
        fresh(); val v = closed()
        press(v, word("I’m already at a masjid"))
        return Seen(v, elsewhereWords() + end)
    }

    private fun home(time: String = "2026-12-29T15:20", stand: Boolean = false): Seen {
        fresh(time); App.store.putPrayer(asrKey, Rec(Plan.HOME)); App.prefs.standOn = stand
        val down = if (stand) listOf("tap: Phone’s down. Goes quiet until you pick it up") else emptyList()
        val oath = if (time.endsWith("15:12")) listOf("You can confirm from 3:16 PM.") else listOf(swear, "hold: Wallahi, I have prayed Asr")
        return Seen(closed(), listOf("Adhan was 3:11 PM", "Pray Asr", "Your phone stays closed until you’ve prayed.") + wudu + down + oath +
            "tap: I’m going to the masjid instead" + "tap: I’m already at a masjid" + saying(Texts.onTime) + end)
    }

    private fun new(): Seen {
        fresh(); App.store.putPrayer(asrKey, Rec(Plan.HOME)); App.prefs.level = 1
        return Seen(closed(), listOf("Adhan was 3:11 PM", "Pray Asr", "tap: Walk me through it. Wudu first, then each step", "Your phone stays closed until you’ve prayed.") + wudu +
            "Only hold this once it’s true." + "hold: I have prayed Asr" + "tap: I’m going to the masjid instead" + "tap: I’m already at a masjid" + saying(Texts.onTime) + end)
    }

    private fun travelling(): Seen {
        fresh("2026-12-29T17:40"); App.prefs.travel = "on"; pray(asrKey); App.store.putPrayer("2026-12-29/maghrib", Rec(Plan.HOME))
        val s = gate().slot!!
        val masjid = if (s.iqamahs.isNotEmpty()) listOf("tap: I’m going to the masjid instead") else emptyList()
        val there = if (OtherMasjid.may(s)) listOf("tap: I’m already at a masjid") else emptyList()
        return Seen(closed(), listOf("Adhan was 5:29 PM", "Pray Maghrib", "Your phone stays closed until you’ve prayed.") + wudu + swear + "hold: Wallahi, I have prayed Maghrib" +
            "hold: Wallahi, Maghrib and Isha together" + "tap: I’ll join it with Isha" + masjid + there + saying(Texts.join) + end)
    }

    private fun late(): Seen {
        fresh("2026-12-29T17:35")
        return Seen(closed(), listOf("Its time ended at " + Engine.hm(gate().slot!!.ends), "Asr is still waiting", "Pray it now, then carry on with your day.") + wudu + swear + "hold: Wallahi, I have prayed Asr" + saying(Texts.onTime) + end)
    }

    private fun trial(): Seen {
        fresh()
        return Seen(closed(Trial.Shown(Trial.example(), SystemClock.elapsedRealtime()), since = 0L), listOf("Opens in # seconds", "This is a test",
            "When it’s time to pray, your phone closes like this. Calls are here, and the emergency exit is at the bottom.", "#", "tap: Open it now") + saying(Texts.onTime) + end)
    }

    private fun away(stuck: Boolean): Seen {
        fresh(); val now = App.now()
        val due = Due("w|x", "Gym", Spot("g", "City Gym", 33.4, -111.9), now - 10 * 60_000, now + 20 * 60_000, now + 80 * 60_000, true)
        val words = listOf("Time for Gym", "It starts at 3:40 PM. Your phone opens when you get to City Gym, or at 4:40 PM.", if (stuck) "Finding you" else word("{0} away", Say.far(2100f)), "tap: Directions") +
            (if (stuck) listOf("GPS can’t confirm you’re there. If you are, hold this.", "hold: I’m at City Gym") else emptyList()) +
            "tap: Later today. Moves it to the next open time, clear of every prayer" + "Not going today? Hold this." + "hold: Skip it today" + end
        return Seen(closed(Lock.Away(due), if (stuck) null else 2100f, if (stuck) now - 3 * 60_000 else now), words)
    }

    private fun focus(): Seen {
        fresh()
        return Seen(closed(Lock.Focus(App.now() + 45 * 60_000, "Study")), listOf("#:#", "Study", "You closed the phone to work on this. It opens at 4:05 PM.", "tap: I’m done",
            "Stopping early? Hold this.", "hold: Open my phone") + saying(Texts.early) + end)
    }

    private fun scrolling(): Seen {
        fresh()
        val v = closed(Lock.Scroll(App.now() + 15 * 60_000))
        return Seen(v, listOf("Closed until 3:35 PM", "You said doom scrolling. Here’s what this time could be instead.") + Reports.instead(16 * 60, Engine.makeUpsOn()) + word("Time with someone near you") + saying(Texts.steady) + end)
    }

    private fun why(): Seen {
        fresh(); val v = closed()
        press(v, word("Emergency exit"))
        return Seen(v, listOf("What do you need?", "Phone calls always work, no exit needed. For anything else, wait # minute and the phone opens for #.",
            "tap: Something urgent", "tap: Work or school", "tap: I’m travelling", "tap: I just want my phone", "tap: Never mind"))
    }

    private fun waiting(): Seen {
        fresh(); val v = closed()
        press(v, word("Emergency exit")); press(v, word("Something urgent"))
        return Seen(v, listOf("#:#", "Emergency exit", "Keep this screen open. The wait doubles each time you use it today.", "tap: Stay closed"))
    }

    /** Two clocks, so it has to ask which one. */
    private fun picking(): Seen {
        fresh()
        val pm = shadowOf(c.packageManager)
        for (n in listOf("one", "two")) {
            val name = ComponentName("app.clock.$n", "app.clock.$n.Main")
            pm.addOrUpdateActivity(ActivityInfo().apply { packageName = name.packageName; this.name = name.className })
            pm.addIntentFilterForActivity(name, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        }
        Apps.forget()
        val v = closed()
        press(v, com.samisalah.zawiya.core.t("Clock"))
        return Seen(v, listOf("Which one is your Clock app?", "Zawiya remembers it. You can change it under Apps.") +
            Apps.candidates(c, Apps.Tool.CLOCK).take(6).map { "tap: " + it.second } + "tap: Never mind" + exit)
    }

    private fun atMasjid(): Seen {
        fresh("2026-12-29T15:45"); AtMasjid.seen(App.app, Arrive.Fix("ICC Tempe", 40f, 120, 20f), true)
        val g = AtMasjid.goingIn
        return Seen(closed(), listOf("Iqamah in # min", "You’re at ICC Tempe", "Asr iqamah in", "#:#") + card(g.ar, g.en, g.cite) +
            word("Pray two rakat before you sit. {0}", Say.cite(Arrive.two.cite)) + "tap: I’m here for Asr. Your phone opens, and it’s logged after iqamah" +
            "Masjid or home?" + "Adhan was 3:11 PM. Iqamah is at 4:00 PM." + "tap: Going to the masjid. Phone stays closed until you get there" +
            "tap: Praying at home. Phone stays closed until you’ve prayed" + "tap: I’m already at a masjid. One you haven’t saved" + saying(Texts.onTime) + end)
    }

    private fun resting(): Seen {
        fresh(); App.prefs.standOn = true; Stand.put(App.app)
        return Seen(closed(), listOf("Resting. Double tap when you’re done.", "Pick it up when you’ve prayed."))
    }

    private fun picked(time: String) {
        fresh(); App.prefs.standOn = true; Stand.put(App.app)
        val down = Stand.rest!!.down
        for (i in 0..16) { App.fixedNow = down + i * 200L; Stand.felt(false) }
        at(time); Stand.handled()
    }

    private fun restAsks(): Seen { picked("2026-12-29T15:25"); return Seen(closed(), listOf("Did you pray Asr?", swear, "hold: Wallahi, I have prayed Asr", "tap: Not yet")) }
    private fun restEarly(): Seen { picked("2026-12-29T15:21"); return Seen(closed(), listOf("Still resting", "Set it back down whenever you’re ready, and it carries on.", "tap: Stop resting")) }

    private fun <T : Activity> open(kind: Class<T>, i: Intent.() -> Unit): T = Robolectric.buildActivity(kind, Intent(c, kind).apply(i)).setup().get().also { settle() }

    private fun after(): Seen {
        fresh()
        val a = open(AfterActivity::class.java) { putExtra("prayer", "asr") }
        val y = Adhkar.sets.first { it.id == "after" }.all.first()
        val long = if (AfterPrayer.long("asr")) "Longer than after the other prayers" else "About 5 minutes"
        return Seen(a.window.decorView, listOf("May Allah accept it.", "Adhkar after Asr", Say.stop(word(long)), "tap: Read them now", "tap: Not now") + card(y.ar, y.en, y.cite))
    }

    private fun elsewhere(): Seen {
        fresh()
        val a = open(ElsewhereActivity::class.java) { putExtra(ElsewhereActivity.KEY, asrKey) }
        return Seen(a.window.decorView, listOf("Asr") + elsewhereWords())
    }

    private fun asking(): Seen {
        fresh()
        val a = open(AskActivity::class.java) { putExtra("pkg", "com.instagram.android"); putExtra("mode", AskActivity.OPEN) }
        return Seen(a.window.decorView, listOf("Android", "What are you doing?", "tap: Doom scrolling. Closes the phone for # minutes", "tap: Texting someone") +
            listOf(Kind.WORK, Kind.POST, Kind.LOOKUP).map { "tap: ${it.label}. ${Reports.plural(it.budgetMin, "minute")}" } + "tap: Never mind")
    }

    private fun texting(): Seen {
        val a = asking().root
        press(a, word("Texting someone")); settle()
        return Seen(a, listOf("Android", "Who are you texting?", "Saves the name and the minutes. Never the messages.", "box: Name", "tap: Start, # minutes", "tap: Never mind"))
    }

    private fun pause(): Seen {
        fresh()
        return Seen(open(AskActivity::class.java) { putExtra("pkg", "com.android.chrome"); putExtra("mode", AskActivity.PAUSE) }.window.decorView)
    }

    private val states: List<Pair<String, () -> Seen>> = listOf(
        "ask" to ::ask, "gentle" to ::gentle, "dua" to ::dua, "friday" to ::friday, "go" to { go(false) }, "stuck" to { go(true) }, "there" to ::there,
        "home_early" to { home("2026-12-29T15:12") }, "home" to { home() }, "home_stand" to { home(stand = true) }, "new" to ::new, "travel" to ::travelling, "late" to ::late,
        "trial" to ::trial, "away" to { away(false) }, "away_stuck" to { away(true) }, "focus" to ::focus, "scroll" to ::scrolling, "why" to ::why, "wait" to ::waiting,
        "pick" to ::picking, "at_masjid" to ::atMasjid, "resting" to ::resting, "rest_asks" to ::restAsks, "rest_early" to ::restEarly, "after" to ::after,
        "elsewhere" to ::elsewhere, "what" to ::asking, "who" to ::texting, "pause" to ::pause)

    /** Resting covers the closed phone, and these two are already on the way out. */
    private val noExit = setOf("resting", "rest_asks", "rest_early", "why", "wait")

    /** [words] is off for the other languages, where the lists are the same screens in other words. */
    private fun walk(look: String, variant: String, words: Boolean = true) {
        App.prefs.look = look
        val wrong = ArrayList<String>()
        for ((name, make) in states) {
            // one bad state still leaves a picture of all the others
            try {
                val x = make(); val shot = "shut_${name}_$variant"
                save(x.root, shot)
                fits(x.root, shot)
                if (x.root is LockView && name !in noExit) assertEquals("$shot: the way out", 1, all(x.root).count { it.tag == "exit" })
                if (words) x.words?.let { assertEquals(shot, it.map(::plain).joinToString("\n"), said(x.root).map(::plain).joinToString("\n")) }
            } catch (e: Throwable) { wrong += "$name: ${e.message}" }
        }
        assertTrue(wrong.joinToString("\n\n"), wrong.isEmpty())
    }

    @Test fun byDay() = walk("light", "day")
    @Test fun byNight() = walk("dark", "night")
    @Test @Config(fontScale = 2f) fun withLargeText() = walk("light", "large")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi") fun onASmallPhone() = walk("light", "small")
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun onASmallPhoneWithLargeText() = walk("dark", "small_large")
    @Test @Config(qualifiers = "w914dp-h411dp-notlong-land-420dpi") fun sideways() = walk("light", "side")
    @Test fun inArabic() { App.app.speak(Lang.AR); walk("light", "ar", false) }
    @Test fun inUrdu() { App.app.speak(Lang.UR); walk("light", "ur", false) }
    @Test fun inFarsi() { App.app.speak(Lang.FA); walk("light", "fa", false) }
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 2f) fun inUrduOnASmallPhone() { App.app.speak(Lang.UR); walk("dark", "ur_small", false) }

    /** A prayer’s screen keeps that prayer’s colors through a redraw, whatever the Look setting says, and nothing held is lost. */
    @Test fun itTurnsWithTheNextRedraw() {
        App.prefs.look = "light"; fresh(); App.store.putPrayer(asrKey, Rec(Plan.HOME))
        val v = closed(); fun floor() = (v.background as ColorDrawable).color
        val hold = find(v) { it is HoldButton }!!
        assertEquals(Hours.ASR.page, floor())
        App.prefs.look = "dark"; v.update(Engine.lock()!!, null, App.now())
        assertSame("what’s being held stays", hold, find(v) { it is HoldButton }); assertEquals(Hours.ASR.page, floor())
        press(v, "I have it")
        assertEquals(Hours.ASR.page, floor())
    }
}
