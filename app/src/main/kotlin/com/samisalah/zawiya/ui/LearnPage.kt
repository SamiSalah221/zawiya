package com.samisalah.zawiya.ui

import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Recite
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Surah
import com.samisalah.zawiya.core.SurahPath
import com.samisalah.zawiya.core.Surahs
import com.samisalah.zawiya.core.Verse
import com.samisalah.zawiya.core.Voices
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Recitation
import com.samisalah.zawiya.guard.Voice

/**
 * Al-Fatihah and the short surahs, a line at a time. It always says what comes next. Nothing here writes to the Quran page or
 * to Memorizing, which stay the person's own.
 */
internal class LearnPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page

    /** What's on the line screen, so it starts fresh when that changes. */
    private var shown = ""
    private var hidden = false
    /** They said they already know the line in front of them. */
    private var knew = false
    /** They've had it hidden once, so the two answers stay while they look. */
    private var tried = false
    /** They asked for one more line than today's. */
    private var more = false

    private val dayNow: Long get() = Engine.date().toEpochDay()
    private var known: Map<String, SurahPath.Known>
        get() = SurahPath.read(App.prefs.learn)
        set(v) { App.prefs.learn = SurahPath.write(v) }

    fun room(part: String): Boolean {
        val n = part.substringAfter(' ', "").toIntOrNull()
        // a download moves on while they look, so the page it's watched from is drawn again
        val on = a.top
        Recitation.changed = { if (!a.isDestroyed && a.top == on) a.draw(true) }
        when (part.substringBefore(' ')) {
            "" -> home()
            "go" -> lineScreen()
            "sofar" -> soFar(Surahs.get(n ?: 0) ?: return false)
            "surah" -> surah(Surahs.get(n ?: 0) ?: return false)
            else -> return false
        }
        return true
    }

    private fun home(): Unit = with(a) {
        val m = known; val day = dayNow; val plan = SurahPath.today(m, day, App.prefs.learnAt)
        more = false; shown = ""
        head("Al-Fatihah and short surahs", "One line at a time, about ten minutes a day.")
        page.put(small("No scholar has heard or read this yet. The recitation is by Mahmoud Khalil Al-Hussary, from the Quran Foundation, and the meanings are Zawiya’s own.", ink), 8)
        if (Recitation.progress != null) getting() else wrong()
        page.put(card(ink) {
            val away = m.isNotEmpty() && m.values.maxOf { it.last } < day - 7
            val due = plan.reviews.firstOrNull()
            val fresh = plan.fresh
            when {
                due != null -> {
                    put(label(if (away) "Good to see you. Let’s start with one you know." else "Say what you know", 19f, ink.text, BOLD))
                    put(small(if (due.whole) t("All of {0}", t(Surahs.get(due.surah)!!.name)) else lineName(SurahPath.verse(due.ids.first())!!), ink), 4)
                    put(button("Start", ink, true) { open("learn go") }, 14)
                    if (plan.waiting > 0) put(small("The rest can wait.", ink), 10)
                }
                fresh != null -> {
                    put(label("Your new line", 19f, ink.text, BOLD)); put(small(lineName(fresh), ink), 4)
                    put(button("Learn it", ink, true) { open("learn go") }, 14)
                }
                else -> {
                    put(label("That’s enough for today", 19f, ink.text, BOLD))
                    put(small("What you learned comes back on its own days.", ink), 4)
                    val next = SurahPath.next(m, App.prefs.learnAt)
                    if (next != null) put(button("Learn one more line", ink, false) { more = true; open("learn go") }, 14)
                }
            }
            val last = m.entries.maxByOrNull { it.value.last }?.key?.let(SurahPath::verse)
            if (due == null && last != null && Surahs.get(last.surah)!!.verses.count { it.id in m } > 1)
                put(link("Say what you have, from the start", ink) { open("learn sofar ${last.surah}") }, 8, WRAP)
        }, 18)
        section("Your surahs", "One is enough to pray with. Take your time.")
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            Surahs.all.forEachIndexed { i, s ->
                if (i > 0) put(rule(ink), 0, FILL, dp(1))
                val have = s.verses.count { it.id in m }
                val where = if (have == s.verses.size) t("Learned") else if (have == 0) t(s.means) else t("{0} of {1} lines", have, s.verses.size)
                put(item(t(s.name), where, ink, null, if (have == s.verses.size) icon(com.samisalah.zawiya.R.drawable.ic_check, ink.gold, 22) else null) { open("learn surah ${s.n}") })
            }
        }, 12)
        section("Longer surahs", "Read and learn those in your own Quran app.")
        page.put(button("Open your Quran app", ink, false) {
            val i = Apps.intent(a, Apps.Tool.QURAN)
            if (i == null) { go(MainActivity.APPS); sheets.say("Say which app is your Quran first.") } else startActivity(i)
        }, 12)
        if (Recitation.any() || App.prefs.reciteHave) page.put(link("Remove the recordings", ink) { Recitation.remove(); draw(true); sheets.say("Removed.") }, 26, WRAP)
    }

    private fun lineName(v: Verse): String = t("{0}, line {1}", t(Surahs.get(v.surah)!!.name), v.ayah)

    /** The line in front of them: one that's due, or a new one. */
    private fun lineScreen() {
        val m = known; val plan = SurahPath.today(m, dayNow, App.prefs.learnAt)
        val due = plan.reviews.firstOrNull()
        val fresh = if (due != null) null else plan.fresh ?: if (more) SurahPath.next(m, App.prefs.learnAt) else null
        when {
            due != null -> review(due)
            fresh != null -> line(fresh)
            else -> done()
        }
    }

    private fun done(): Unit = with(a) {
        head("That’s enough for today", "What you learned comes back on its own days.")
        page.put(button("Back", ink, true) { back() }, 24)
    }

    private fun starts(what: String, hide: Boolean) { if (shown != what) { shown = what; hidden = hide; knew = false; tried = false; Voice.stop() } }

    private fun line(v: Verse): Unit = with(a) {
        starts("new ${v.id}", false)
        val s = Surahs.get(v.surah)!!
        head(s.name, t("Line {0} of {1}", v.ayah, s.verses.size))
        if (hidden) page.put(body("Say it, then check.", ink), 40)
        else {
            val heard = Voices.line(s.n, v.ayah)?.let { Recitation.ready(listOf(it)) } == true
            page.put(small(if (heard) "Listen, and say it after the reciter. Then hide it and say it alone." else "Say it a few times. Then hide it and say it alone.", ink), 12)
            verse(v, 30f)
        }
        listen("line ${v.id}", listOfNotNull(Voices.line(s.n, v.ayah)), true)
        page.put(button(if (hidden) "Show it" else "Hide it", ink, !hidden && !tried) { hidden = !hidden; if (hidden) tried = true; draw(true) }, 11)
        if (hidden || tried) {
            answers({
                val had = knew
                known = SurahPath.learned(known, v.id, dayNow, had); more = false; shown = ""; Voice.stop()
                if (!had && s.verses.count { it.id in known } > 1) { back(); open("learn sofar ${s.n}") } else { draw(); show(page) }
            }, { hidden = false; knew = false; tried = false; draw(true) })
        } else page.put(link("I know this one", ink) { knew = true; hidden = true; tried = true; draw(true) }, 8, WRAP)
    }

    private fun review(r: SurahPath.Review): Unit = with(a) {
        starts("review ${r.ids.joinToString()} $dayNow", true)
        val s = Surahs.get(r.surah)!!; val lines = r.ids.mapNotNull(SurahPath::verse)
        if (r.whole) head(s.name, "All of it, from the start") else head(s.name, t("Line {0} of {1}", lines.first().ayah, s.verses.size))
        if (hidden) {
            page.put(body("Say it, then check.", ink), 40)
            if (!r.whole && lines.first().ayah > 1) { page.put(small("It comes after this line", ink), 20); page.put(arabic(s.verses[lines.first().ayah - 2].ar, ink.soft, 22f), 6) }
        } else lines.forEach { verse(it, if (r.whole) 26f else 30f) }
        val name = "review ${r.ids.first()}"
        if (r.whole) listen(name, Voices.whole(s.n), false) else listen(name, lines.mapNotNull { Voices.line(s.n, it.ayah) }, true)
        if (hidden) page.put(button("Show it", ink, true) { hidden = false; draw(true) }, 11)
        else {
            fun said(had: Boolean) { known = SurahPath.answer(known, r.ids, had, dayNow); shown = ""; Voice.stop(); draw(); show(page) }
            answers({ said(true) }, { said(false) })
        }
    }

    private fun answers(yes: () -> Unit, no: () -> Unit) {
        page.put(a.button("I had it", ink, true) { yes() }, 11)
        page.put(a.button("Not quite", ink, false) { no() }, 11)
    }

    /** Everything learned of a surah, said once through. */
    private fun soFar(s: Surah): Unit = with(a) {
        starts("sofar ${s.n}", false)
        val m = known; val lines = s.verses.filter { it.id in m }
        head(s.name, "Now say what you have, from the start, once.")
        if (hidden) page.put(body("Say it, then check.", ink), 40) else lines.forEach { verse(it, 26f) }
        listen("sofar ${s.n}", lines.mapNotNull { Voices.line(s.n, it.ayah) }, false)
        page.put(button(if (hidden) "Show it" else "Hide it", ink, false) { hidden = !hidden; draw(true) }, 11)
        page.put(button("Done", ink, true) { shown = ""; back() }, 11)
    }

    private fun surah(s: Surah): Unit = with(a) {
        val m = known; val left = s.verses.count { it.id !in m }
        head(s.name, s.means)
        page.put(small(s.why, ink), 8)
        listen("surah ${s.n}", Voices.whole(s.n), false, "Listen to the whole surah")
        if (Recitation.ready(Voices.whole(s.n))) page.put(small("He reads slowly, and leaves room for you to say it back.", ink), 8)
        s.verses.forEach { v ->
            verse(v, 26f)
            Voices.line(s.n, v.ayah)?.takeIf { Recitation.ready(listOf(it)) }?.let { file ->
                val name = "one ${v.id}"
                page.put(link(if (Voice.playing == name) "Stop" else "Listen", ink) { toggle(name, listOf(file), 1) }, 2, WRAP)
            }
        }
        if (left > 0) {
            page.put(button(if (left == s.verses.size) "Learn this surah" else "Carry on learning it", ink, true) { App.prefs.learnAt = s.n; more = true; open("learn go") }, 26)
            page.put(link("I already know this surah", ink) {
                val was = known
                known = SurahPath.knows(was, s, dayNow); draw(true)
                sheets.say("It will come back in a few days.", "Undo") { known = was; draw(true) }
            }, 8, WRAP)
        }
    }

    private fun verse(v: Verse, size: Float) {
        page.put(a.col {
            put(a.arabic(v.ar, ink.text, size))
            spelled(v.ar, ink)
            if (Say.meaning(v.en)) put(a.label(v.en, 15.5f, ink.soft), 6)
        }, 22)
    }

    /** Listen, and how many times over. Until the recordings are here, the way to get them. */
    private fun listen(name: String, files: List<String>, times: Boolean, says: String = "Listen") {
        if (!Recitation.ready(files)) {
            if (Recitation.progress != null) getting() else { page.put(a.button("Get the recitation", ink, false) { offer() }, 22); wrong() }
            return
        }
        val n = if (times) App.prefs.learnTimes else 1
        page.put(a.button(if (Voice.playing == name) "Stop" else says, ink, false) { toggle(name, files, n) }, 22)
        if (times) page.put(a.pills(listOf(1, 3, 5), n, { Reports.plural(it, "time") }) { App.prefs.learnTimes = it; Voice.stop(); a.draw(true) }, 10)
    }

    private fun getting() {
        val (done, of) = Recitation.progress ?: return
        page.put(a.small(t("Getting the recitation, {0} of {1}", done, of), ink), 22)
        page.put(a.button("Stop", ink, false) { Recitation.stop() }, 10)
    }

    /** What went wrong with the last try, for half a day and then no more. */
    private fun wrong() { App.prefs.reciteSaid.takeIf { it.isNotEmpty() && App.now() - App.prefs.reciteTried < Recite.APART }?.let { page.put(a.small(it, ink), 10) } }

    /** What it is, where it comes from and what they see, before anything is downloaded. */
    private fun offer() = a.sheets.show {
        put(a.title("Get the recitation", Night, 22f), 18)
        put(a.body("It’s Mahmoud Khalil Al-Hussary, a well known reciter from Egypt, reading slowly for learners.", Night), 8)
        put(a.body("About 8 MB, from the Quran Foundation. They see your phone’s internet address and which surahs it asks for.", Night), 12)
        put(a.body("It works without internet for up to a week. In weeks you listen, it’s fetched again over Wi-Fi.", Night), 12)
        put(a.button("Download", Night, true) { a.sheets.close(); Recitation.get(); a.draw(true) }, 22)
        put(a.button("Not now", Night, false) { a.sheets.close() }, 10)
    }

    private fun toggle(name: String, files: List<String>, times: Int) {
        if (Voice.playing == name) Voice.stop()
        else {
            // told when it ends, so the button says Listen again. Not once the app is in the back
            val on = a.top
            if (!Voice.play(a, name, on, files, times, true) { if (!a.isDestroyed && a.top == on) a.draw(true) }) a.sheets.say("Can’t play it right now.")
        }
        a.draw(true)
    }
}
