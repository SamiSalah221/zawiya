package com.samisalah.zawiya.ui

import android.Manifest
import android.view.Gravity
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Band
import com.samisalah.zawiya.core.Change
import com.samisalah.zawiya.core.Closes
import com.samisalah.zawiya.core.DayShape
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.Explains
import com.samisalah.zawiya.core.Facts
import com.samisalah.zawiya.core.Habit
import com.samisalah.zawiya.core.Levels
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.Memory
import com.samisalah.zawiya.core.Offer
import com.samisalah.zawiya.core.Offers
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.Style
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.guard.AtMasjid
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Heart
import com.samisalah.zawiya.guard.LevelStart
import com.samisalah.zawiya.guard.Levelled
import java.time.LocalDate

/**
 * The one place that turns a part of Zawiya on or off for someone. The first time it's turned on it says what it does and waits for a
 * yes. Whatever they touched stays in view at every level. With no level picked it simply does what was asked.
 */
internal fun MainActivity.turn(id: String, on: Boolean, uses: Boolean = false, apply: () -> Unit) {
    val p = App.prefs
    fun see() { if (p.level != 0) p.opened = p.opened + DayLevels.opens(id) }
    fun keep() { see(); if (p.level != 0) p.explained = p.explained + id }
    val x = Explains.of(id)
    // [uses] is someone who has it already, so there's nothing to tell them
    if (p.level == 0 || !on || uses || id in p.explained || x == null) { keep(); apply(); return }
    // no panel over a closed phone. It says what it does the next time
    if (Engine.lock() != null) { see(); apply(); return }
    // so the switch behind shows how things really are until they say yes
    draw(true)
    sheets.show {
        put(title(Levels.get(id)?.name ?: "", Night, 22f), 18)
        put(body(x.what, Night), 10)
        if (x.touches.isNotEmpty()) put(small(x.touches, Night), 10)
        put(small(x.next, Night), 6)
        put(button("Turn it on", Night, true) { sheets.close(); keep(); apply(); draw(true) }, 22)
        put(button("Not now", Night, false) { sheets.close() }, 10)
    }
}

/** A row and the part of Zawiya it belongs to. */
internal infix fun String?.gives(row: LinearLayout.() -> Unit): Pair<String?, LinearLayout.() -> Unit> = this to row

/** A card of rows, each there only while its part of Zawiya is in view. Nothing at all when none are. */
internal fun MainActivity.rows(top: Int, vararg all: Pair<String?, LinearLayout.() -> Unit>) {
    val mine = all.filter { (id, _) -> id == null || App.prefs.shows(id) }
    if (mine.isEmpty()) return
    page.put(card(Night) { pad(dp(18), dp(4), dp(18), dp(4)); mine.forEachIndexed { i, (_, content) -> if (i > 0) put(rule(Night), 0, FILL, dp(1)); content() } }, top)
}

/** Picking a level, what's out of the way, and the one suggestion on the day. */
internal class LevelPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private val p get() = App.prefs
    private var choice: Stage? = null
    private var found: Pair<String, Offer?>? = null

    companion object {
        /** What each level gives, in a line. */
        val about = mapOf(
            Stage.NEW to "It walks you through wudu and the prayer, a little at a time.",
            Stage.ON_TIME to "Five prayers and a phone that closes for them. Nothing else.",
            Stage.SUNNAH to "The extra prayers, and what to say after each one.",
            Stage.FULL to "Your tasks and classes too, fit around prayer.",
        )

        /** What each of the five is, for someone new. */
        val rakats = mapOf(Prayer.FAJR to "Before sunrise, 2 rakat", Prayer.DHUHR to "Midday, 4 rakat", Prayer.ASR to "Afternoon, 4 rakat",
            Prayer.MAGHRIB to "At sunset, 3 rakat", Prayer.ISHA to "At night, 4 rakat")
    }

    // ---- the day that starts from the five prayers, at levels 1 to 3 ----

    /** The day runs to the edges of the screen for its colors. What's added here keeps the margin every other page has. */
    fun inset(content: () -> Unit) {
        val whole = a.page; val inner = a.col { pad(a.dp(22), 0, a.dp(22), 0) }
        whole.put(inner); a.page = inner
        try { content() } finally { a.page = whole }
    }

    fun simple(): Boolean = beside() || p.level in 1..2 && DayLevels.simple(p.level, p::shows, Calendars.any(a))

    /** Level 3 with nothing else of theirs on the day. */
    private fun beside(): Boolean = DayLevels.beside(p.level, p.hadBefore == true, p.opened, p.stored.keys,
        App.store.tasks().isNotEmpty() || p.lockIns.isNotEmpty() || p.eventSpots.isNotEmpty() || Calendars.any(a))

    fun day(today: LocalDate, shape: DayShape): Unit = with(a) {
        val now = App.now(); val first = p.level == Stage.NEW.n
        masjidPage.onDay(); saveMasjidCard(); dayPage.notices(today)
        inset { simpleDay(today, shape, now, first) }
    }

    private fun simpleDay(today: LocalDate, shape: DayShape, now: Long, first: Boolean): Unit = with(a) {
        val next = Engine.around(now).first { it.adhan > now }
        page.put(col {
            gravity = Gravity.CENTER_HORIZONTAL; pad(dp(20), dp(12), dp(20), dp(8))
            put(KhattView(a, next.prayer.id, ink.gold, 64, 180), 0, WRAP)
            val t = label("", 27f, ink.text, BOLD) { gravity = Gravity.CENTER }; put(t, 8); dayPage.count(t)
        })
        section("Your prayers today", if (first) "There are five. Zawiya walks you through each one." else "", 14)
        val recs = App.store.prayers(today.toString())
        val mine = shape.slots
        val present = mine.lastOrNull { it.adhan <= now && now < it.ends && recs[it.key]?.doneAt == null } ?: mine.firstOrNull { it.adhan > now }
        val v = card(ink) {
            pad(dp(18), dp(6), dp(18), dp(6))
            mine.forEachIndexed { i, x ->
                if (i > 0) put(rule(ink), 0, FILL, dp(1))
                val r = recs[x.key] ?: Rec()
                // what it is, until there's something to say about how it went
                val sub = when {
                    r.how != null || Engine.resting || x.adhan < p.startedAt -> dayPage.state(x)
                    !first || x.jumuah || Engine.travelling -> dayPage.state(x)
                    else -> rakats.getValue(x.prayer)
                }
                val mark = if (x.key == present?.key) t("Next, {0}", Engine.hm(x.adhan)) else Engine.hm(x.adhan)
                put(row {
                    minimumHeight = dp(56); isClickable = true; isFocusable = true; background = press(); contentDescription = t("{0}, {1}. {2}", x.label, Engine.hm(x.adhan), sub)
                    setOnClickListener { dayPage.prayerSheet(x) }
                    val time = label(mark, 14.5f, if (x.key == present?.key) ink.gold else ink.soft)
                    // with large text, side by side cuts words in the middle
                    val under = resources.configuration.fontScale > 1.5f
                    put(col { put(label(x.label, 18f, ink.text, BOLD)); if (sub.isNotEmpty()) put(label(sub, 14f, ink.soft), 1); if (under) { put(time, 1); pad(0, dp(8), 0, dp(8)) } }, 0, 0, WRAP, 1f)
                    if (!under) put(time, 10, WRAP)
                })
            }
        }
        page.put(v, 12); nowAt = null
        // the dua list and Friday's question keep their place, for whoever has them
        if (p.shows("duas")) a.duas.now(page, ink)
        if (p.shows("khutbah")) a.khutbah.now(page, Band.DHUHR, true, ink)
        if (!first) {
            if (p.level == Stage.ON_TIME.n) closes(now, next)?.let { page.put(body(it, ink), 14) }
            if (shape.kind.ramadan && p.shows("ramadan")) page.put(body(t("Suhoor ends at {0}. Iftar is at {1}.", Engine.hm(mine[0].adhan), Engine.hm(mine[3].adhan)), ink), 6)
        }
        if (Levelled.wudu && !Engine.resting) page.put(dayPage.wuduRow(), 8)
        if (first) learn()
        if (p.level == Stage.SUNNAH.n) extra()
        offerCard(page)
        moreRow()
    }

    /** What's extra, kept apart from the five so nobody takes it for one of them. */
    private fun extra(): Unit = with(a) {
        val after = p.shows("after") && p.adhkar != "none"
        val rows = dayPage.extras()
        if (rows.isEmpty() && !after) return
        section("Beside them, if you like", "Extra prayers. They are not one of the five.", 24)
        page.put(card(ink) {
            pad(dp(18), dp(6), dp(18), dp(6))
            rows.forEach { put(it, 4) }
            if (after) put(item("Adhkar after prayer", "Short words to say, with their source", ink) { open("adhkar after") })
        }, 10)
    }

    /** When the phone closes next, or nothing if it isn't going to. */
    private fun closes(now: Long, next: Slot): String? {
        val at = closesAt(now, next) ?: return null
        return t("Your phone closes at {0}, for {1}.", Engine.hm(at), next.label)
    }

    /** The minute it closes next, by the rules that close it. */
    private fun closesAt(now: Long, next: Slot): Long? {
        if (!GuardService.running || Engine.resting || !p.placed) return null
        val recs = App.store.prayers(Engine.date(now).minusDays(2).toString())
        // the emergency exit holds it open for a while, whatever the time says
        return DayLevels.closesAt(now, next, Engine.around(now), recs, p.rules, p.countFrom, Closing.how())?.takeIf { it >= p.exitUntil }
    }

    /** Until when the phone stays open, or nothing when it isn’t going to close. */
    fun openUntil(now: Long): Long? {
        if (!GuardService.running || Engine.resting || !p.placed) return null
        val recs = App.store.prayers(Engine.date(now).minusDays(2).toString())
        return DayLevels.closesNext(now, Engine.around(now), recs, p.rules, p.countFrom, Closing.how())?.takeIf { it >= p.exitUntil }
    }

    /** The first lessons. */
    private fun learn(): Unit = with(a) {
        val rows = listOf(
            Triple("learn", "Learn Al-Fatihah", "The part you say in every prayer"),
            Triple("guide pray", "Walk me through a prayer", "The one whose time it is"),
            Triple("guide wudu", "How to make wudu", "Washing before you pray"),
        )
        section("Ten minutes, when you have them", top = 24)
        page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); rows.forEachIndexed { i, (room, name, sub) -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(item(name, sub, ink) { open(room) }) } }, 10)
    }

    fun room(name: String): Boolean {
        when (name) { "pick-level" -> pick(true); "level" -> pick(false); "picked" -> picked(); "more" -> more(); else -> return false }
        return true
    }

    /** What the Level row says. */
    fun now(): String = Stage.of(p.level)?.label ?: "Not picked yet"

    /** [first] is the one screen for someone who was here before there were levels. */
    private fun pick(first: Boolean): Unit = with(a) {
        val on = choice ?: Stage.of(p.level) ?: Stage.FULL
        if (first) page.put(title("Pick what fits you", ink, 28f)) else head("Level")
        page.put(body("Everything you use stays as it is. This only decides what else you see.", ink), 10)
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(12), dp(4))
            Stage.entries.forEachIndexed { i, x ->
                if (i > 0) put(rule(ink), 0, FILL, dp(1))
                put(item(x.label, about.getValue(x), ink, null, row { put(TickView(this@with, ink.accent, ink.edge, x == on, true, ink.onAccent).apply { isClickable = false; isFocusable = false }, 0, dp(44), dp(44)) }) { choice = x; draw(true) }.apply { isSelected = x == on })
            }
        }, 18)
        page.put(android.view.View(this), 0, FILL, 0, 1f)
        page.put(button("Keep going", ink, true) {
            choice = null; LevelStart.pick(this, on); back()
            if (first) open("picked")
            if (!softer() && !first) s.say("Done. You can change it any day.")
        }, 22)
        if (first) page.put(link("Not now", ink) { choice = null; back() }, 6, WRAP)
    }

    /**
     * Someone who was here before and is learning to pray now is asked once whether the phone may open by itself, the way it does for
     * people who start out new. Only a yes changes anything. When it can't be asked now, their day asks the next time it's opened. Whether it asked.
     */
    fun softer(): Boolean {
        if (p.level != Stage.NEW.n || p.softAsked || Closing.style != Style.FULL || !Closing.enabled(a) || Engine.lock() != null) return false
        // strict mode would turn a yes down, so there's nothing to ask
        if (!Closes.may(p.strict, Closing.how(), Closing.how().copy(style = Style.GENTLE, minutes = Closes.USUAL))) return false
        p.softAsked = true
        s.ask(t("Open by itself after {0}?", Reports.plural(Closes.USUAL, "minute")), "At prayer time your phone stays closed until you’ve prayed. It can open by itself instead. You can change it any day under How the phone closes.",
            "Yes, open by itself", "Keep it as it is") {
            val said = Closing.set(Style.GENTLE, Closes.USUAL); a.draw(true)
            s.say(if (said == Closing.Said.NEXT) "It starts with the next prayer." else "Done. You can change it any day.")
        }
        return true
    }

    /** After the one screen for whoever was here before: where they are now, and where the rest went. */
    private fun picked(): Unit = with(a) {
        page.put(title("That’s it", ink, 28f))
        page.put(label((Stage.of(p.level) ?: Stage.FULL).label, 19f, ink.gold, BOLD), 16)
        val n = DayLevels.more(p.level, p.opened, p.unloadAt != 0L).size
        if (n > 0) page.put(body(if (n == 1) t("One thing you never used is out of the way. It’s under More in Zawiya, on the Apps tab, if you want it.")
            else t("{0} you never used are out of the way. They’re under More in Zawiya, on the Apps tab, if you want them.", Reports.plural(n, "thing")), ink), 10)
        page.put(android.view.View(this), 0, FILL, 0, 1f)
        page.put(button("Go to today", ink, true) { go(MainActivity.DAY) }, 22)
    }

    /** The quiet row under the day and the two pages, for whatever their level leaves out. */
    fun moreRow(top: Int = 22) {
        if (DayLevels.more(p.level, p.opened, p.unloadAt != 0L).isEmpty()) return
        page.put(a.item("More in Zawiya", "What’s out of the way for now", ink) { a.open("more") }, top)
    }

    private fun more(): Unit = with(a) {
        head("More in Zawiya", "Turn one on and it stays, whatever your level.")
        DayLevels.more(p.level, p.opened, p.unloadAt != 0L).groupBy { it.level }.forEach { (stage, list) ->
            section(stage.label)
            page.put(card(ink) {
                pad(dp(18), dp(4), dp(18), dp(4))
                list.forEachIndexed { i, f -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(item(f.name, Explains.of(f.id)?.what, ink) { turn(f.id, true) { add(f.id) } }) }
            }, 10)
        }
    }

    /** Puts a part in view the way More in Zawiya does, and then [then] opens what they were after. */
    fun bring(id: String, then: () -> Unit) = a.turn(id, true) { add(id, then) }

    /** Switches on what has a switch, and opens its page when there's more to set up there. */
    private fun add(id: String, then: (() -> Unit)? = null): Unit = with(a) {
        p.opened = p.opened + DayLevels.opens(id); p.explained = p.explained + id
        fun adhkar() { if (p.adhkar == "none") p.adhkar = "zawiya" }
        when (id) {
            "sunnah" -> p.sunnahOn = true
            "friday" -> p.fridayOn = true
            "ramadan" -> p.ramadanOn = true
            "wudu" -> p.wuduOn = true
            "makeups" -> p.makeUps = true
            "nudges" -> p.nudges = true
            "ask" -> p.askOn = true
            "open-time" -> if (p.suggestMax == 0) p.suggestMax = 3
            "atmasjid" -> { p.duasOn = true; p.countOn = true }  // asked for as a whole part
            "adhkar" -> adhkar()
            "after" -> { adhkar(); p.afterOn = true }
            "dhikr" -> { Heart.moments(true, this); if (!has(Manifest.permission.POST_NOTIFICATIONS)) allow(3, Manifest.permission.POST_NOTIFICATIONS) }
        }
        Engine.timesChanged(); Engine.tripsChanged(); Beat.schedule(this); GuardService.poke()
        if (then != null) { then(); return@with }
        val room = when (id) {
            "lockins" -> "lock-ins"; "atmasjid" -> "at-masjid"; "lookback" -> "back"; "export" -> "data"; "hifz", "khatmah" -> "quran"; "sleep", "open-time" -> "day"
            "closed", "strict", "stand", "lights", "makeups", "calendars", "semester", "ask", "habits", "quran", "hearts", "library", "khutbah", "adhkar", "dhikr", "duas", "nights", "learned", "qibla" -> id
            else -> null
        }
        if (room != null) open(room) else if (id == "report") go(MainActivity.PHONE) else { draw(true); s.say(t("{0} is in view now.", Levels.get(id)?.name ?: "")) }
    }

    // ---- one suggestion ----

    /** What to suggest today, or null. Worked out again only when something it goes by has changed. */
    private fun offer(): Offer? {
        val stage = Stage.of(p.level) ?: return null
        // habits they never picked aren't on this day, so there's nothing to set down
        val today = Engine.currentDay(); val habits = (if (beside() && "minimums" !in p.stored) emptyList() else p.minimums).map { Habit(it.id, it.title, it.friday) }
        val opened = p.opened
        fun key() = "$today ${stage.n} ${opened.sorted()} ${p.offers} ${habits.map { it.id }} ${p.quietOn} ${p.sunnahOn} ${p.adhkar}"
        found?.let { if (it.first == key()) return it.second }
        val was = Memory.parse(p.offers); val m = was.noted(habits, today)
        if (m != was) p.offers = m.pack()
        val from = today.minusDays(45).toString()
        val shown = Levels.shown(stage, opened)
        val facts = Facts(
            today, DayLevels.past(App.store.prayers(from), App.store.keptSince(from), today), stage, shown, habits,
            resting = Engine.resting, travelling = Engine.travelling, ramadan = Engine.kind(today).ramadan, quiet = p.quietOn || p.quietAsked,
        )
        val o = Offers.next(facts, DayLevels.barred(m, today, p.sunnahOn, p.adhkar, shown))
        found = key() to o
        return o
    }

    /** The card on today, at most one a week, with its reason. */
    fun offerCard(box: LinearLayout): Unit = with(a) {
        if (Engine.resting || Engine.lock() != null) return
        val o = offer() ?: return
        val today = Engine.currentDay()
        val was = Memory.parse(p.offers); val seen = was.shown(o, today)
        if (seen != was) p.offers = seen.pack()
        box.put(card(ink) {
            put(label("One small step?", 14f, ink.gold, MEDIUM))
            put(label(o.title, 18f, ink.text, BOLD), 3)
            put(body(o.reason, ink, 15f), 6)
            Texts.behind.flatMap { it.second }.firstOrNull { it.first == o.text }?.let { (name, words) ->
                put(link("Where it comes from", ink) { s.show { put(title(name, ink, 22f), 18); put(col { saying(words, ink) }, 16); put(button("Close", ink, false) { s.close() }, 20) } }, 2, WRAP)
            }
            val yes = when (o.change) { is Change.RestHabit -> "Yes, let it rest"; Change.Quiet -> "Yes, go quiet there"; else -> "Yes, add it" }
            put(button(yes, ink, true) {
                if (o.change != Change.Quiet) accept(o) else {
                    // the same explanation as the switch on its page, and nothing else starts with it
                    val undo = before(); LevelStart.onlyAtMasjid(); turn("atmasjid", true) { accept(o, undo) }
                }
            }, 12)
            put(button("Not now", ink, false) { p.offers = Memory.parse(p.offers).no(o.id, Engine.currentDay()).pack(); draw(true); s.say("That’s fine. It won’t ask again for a long while.") }, 10)
        }, 14)
    }

    /** How things are stored now, as a way back. */
    private fun before(): () -> Unit {
        val was = p.stored.toMap()
        return {
            val quiet = was["quietOn"] == true
            if (p.quietOn != quiet) AtMasjid.quietly(a, quiet)
            p.restore(was, listOf("opened", "explained", "offers", "minimums", "minimumsFrom", "sunnahOn", "afterOn", "duasOn", "countOn", "quietOn", "quietAsked"))
        }
    }

    /** Does exactly what the card said, and keeps what was there for the undo. */
    private fun accept(o: Offer, undo: () -> Unit = before()): Unit = with(a) {
        p.offers = Memory.parse(p.offers).yes(o.id, Engine.currentDay()).pack()
        var said = t("{0} is on your day now.", o.title)
        when (val c = o.change) {
            is Change.Keep -> {
                p.opened = p.opened + c.id; p.explained = p.explained + c.id
                if (c.id == "after") { p.afterOn = true; said = "Your adhkar will come up after each prayer." }
            }
            is Change.AddHabit -> Library.get(c.id)?.let { item ->
                // habits that were out of the way don't bring their usual ones along
                p.minimums = if (p.shows("habits") && !beside()) p.minimums.filter { it.id != item.id } + item else listOf(item)
                p.opened = p.opened + "habits"; p.explained = p.explained + "habits"
                if (p.minimumsFrom.isEmpty()) p.minimumsFrom = Engine.currentDay().toString()
                said = t("{0} is on your day now.", item.title)
            }
            is Change.RestHabit -> { val x = p.minimums.firstOrNull { it.id == c.id }; p.minimums = p.minimums.filter { it.id != c.id }; said = t("{0} is off your habits.", x?.title ?: "") }
            Change.Quiet -> said = "Your phone will go quiet at the masjid."
            is Change.Remind -> Unit
        }
        Beat.schedule(this); GuardService.poke()
        if (o.change == Change.Quiet) masjidPage.quietly(true) else draw(true)
        s.say(said, "Undo") { undo(); Beat.schedule(this); GuardService.poke(); draw(true) }
    }
}
