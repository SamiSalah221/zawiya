package com.samisalah.zawiya.ui

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Behind
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate

/** Behind Pray: the five, four tiles, and the rest folded at the end. The three short pages behind the tiles are here too. */
internal class PrayDoor(private val a: MainActivity) {
    private val page get() = a.page
    private val cards = FrontCards(a)
    private val today: LocalDate get() = Engine.currentDay()

    fun draw(): Unit = with(a) {
        val p = App.prefs
        val d = today; val day = dayPage
        day.look(d)
        val now = App.now(); val shape = day.shape; val resting = Engine.resting; val first = p.level == Stage.NEW.n
        val next = day.next(); val due = cards.due(now)
        // the one that is in comes before the one that is next, wherever in the week it is from
        val present = due?.key ?: next.slot.key

        fun said(n: Long): String = when {
            resting -> t("Nothing closes for prayer")
            first -> t("There are five.")
            next.waiting != null -> t("{0} in {1}", next.what, day.left(next.at, n))
            due != null -> t("{0}. {1}", t(due.label), t(day.state(own(due, n))))
            else -> t("{0} in {1}", next.what, day.left(next.at, n))
        }
        val line = doorHead(Door.PRAY, "Pray", said(now))

        if (resting) doorMiddle {
            put(label("Not praying these days", 24f, Night.text, BOLD))
            put(label("Nothing closes for prayer, and nothing is owed", 15.5f, Night.soft), 4)
            put(button("I’m praying again", Night, true) { Engine.setRest(false); draw(true) }, 14)
        } else doorMiddle {
            val recs = App.store.prayers(d.toString())
            // five arches side by side need their names whole, so large text and narrow screens get a line for each
            if (first || big > 1.3f || resources.configuration.screenWidthDp < 340) list(shape.slots, recs, present, first) else arches(shape.slots, recs, present)
            // last night’s Isha, before Fajr, isn’t one of today’s five
            if (due != null && shape.slots.none { it.key == due.key }) {
                val x = own(due, now)
                put(col { line(null, R.drawable.ic_prayers, x.label, day.state(x)) { day.prayerSheet(x) } }, 10)
            }
            put(col {
                if (Engine.travelling) line(null, R.drawable.ic_plane, "You’re travelling", "") { day.travel() }
                if (shape.friday && p.fridayOn && p.shows("friday") && "kahf" !in day.kept && now < shape.slots[3].adhan) line(null, R.drawable.ic_quran, "Surat al-Kahf", t("For Friday, before Maghrib")) { open("habits") }
            }, 10)
            if (shape.kind.ramadan && p.shows("ramadan")) put(label(t("Suhoor ends at {0}. Iftar is at {1}.", Engine.hm(shape.slots[0].adhan), Engine.hm(shape.slots[3].adhan)), 15f, Night.soft), 10)
        }

        // without prayer, the two that are for any day are tiles, and the fountain and the qibla wait in the fold
        val shown = (if (resting) Behind.tiles.take(2) else Behind.tiles).filter(::there)
        tiles(shown.map { tile(it, resting, now) }, if (resting) 0 else 4)
        page.put(View(this), 0, FILL, dp(18))

        fold(Door.PRAY, if (first) "Times, adhan and masjid" else "Times, adhan and extra prayers") {
            // someone with two doors has no My day, and the day of prayers with all that goes on it is here
            if (Door.DAY !in doors()) line("whole", R.drawable.ic_day, "Your prayers today", "") { open("whole") }
            if (Door.DAY !in doors()) line("day", R.drawable.ic_moon, "Travel", "") { open("day") }
            if (resting) Behind.tiles.drop(2).filter(::there).forEach { x -> line(x, if (x == "qibla") R.drawable.ic_kaaba else R.drawable.ic_prayers, if (x == "qibla") "Qibla" else "Fountain", "") { open(x) } }
            Behind.prayFold.filter(::there).forEach { row(it) }
        }

        // counting by the minute, and drawn again when an adhan, an iqamah or the end of a prayer’s time comes
        val turns = (listOfNotNull(next.at, due?.ends, shape.sunrise, shape.slots[3].adhan) + AfterPrayer.times(now)).filter { it > now }.minOrNull() ?: next.at
        a.each = { val n = App.now(); if (n >= turns) a.draw(true) else said(n).let { if (line.text.toString() != it) line.text = it } }
    }

    private fun own(x: Slot, now: Long) = Engine.around(now).first { it.key == x.key }

    /** Whether a tile or a row has anything behind it for this person. */
    private fun there(room: String): Boolean = when (room) {
        // surahs alone don’t make a library: they’re at the fountain too
        "shelves" -> (Behind.shelves - "learn").any(::there)
        "tree" -> Behind.tree.any(::there)
        "fountain" -> Behind.fountain.any(::there)
        "makeups" -> inView(room) && Engine.makeUpsOn()
        "khutbah" -> inView(room) && (App.prefs.fridayOn || App.prefs.khutbahs.isNotEmpty())
        else -> inView(room)
    }

    private fun LinearLayout.arches(slots: List<Slot>, recs: Map<String, Rec>, present: String) = put(a.row {
        isBaselineAligned = false; gravity = Gravity.TOP
        slots.forEach { x ->
            val prayed = recs[x.key]?.let { it.doneAt != null && it.how != "missed" && it.how != Engine.EXCUSED } == true
            put(a.col {
                tag = "arch ${x.prayer.id}"; gravity = Gravity.CENTER_HORIZONTAL; minimumWidth = a.dp(48); isClickable = true; isFocusable = true; background = press()
                contentDescription = t("{0}, {1}. {2}", x.label, Engine.hm(x.adhan), a.dayPage.state(x))
                put(PrayerArch(a, prayed, x.key == present), 0, a.dp(40), a.dp(48))
                put(a.label(x.label, 14.5f, Night.text, BOLD) { gravity = Gravity.CENTER; snug() }, 4)
                put(a.label(Engine.bare(x.adhan), 14f, Night.soft) { gravity = Gravity.CENTER; snug() })
                setOnClickListener { a.dayPage.prayerSheet(x) }
            }, 0, 0, WRAP, 1f)
        }
    })

    /** The five as lines. For someone new it says what each one is, until there’s something to say about how it went. */
    private fun LinearLayout.list(slots: List<Slot>, recs: Map<String, Rec>, present: String, first: Boolean) = slots.forEachIndexed { i, x ->
        if (i > 0) put(a.rule(Night), 0, FILL, a.dp(1))
        val r = recs[x.key] ?: Rec()
        val sub = if (first && r.how == null && !x.jumuah && !Engine.travelling && x.adhan >= App.prefs.startedAt) LevelPage.rakats.getValue(x.prayer) else a.dayPage.state(x)
        val now = x.key == present
        put(a.row {
            tag = "arch ${x.prayer.id}"; minimumHeight = a.dp(48); pad(0, a.dp(4), 0, a.dp(4)); isClickable = true; isFocusable = true; background = press()
            contentDescription = t("{0}, {1}. {2}", x.label, Engine.hm(x.adhan), sub)
            put(a.col { put(a.label(x.label, 16.5f, if (now) Night.gold else Night.text, BOLD)); put(a.label(sub, 14.5f, Night.soft)) }, 0, 0, WRAP, 1f)
            put(a.label(Engine.hm(x.adhan), 14.5f, if (now) Night.gold else Night.text, if (now) BOLD else TEXT), 10, WRAP)
            setOnClickListener { a.dayPage.prayerSheet(x) }
        })
    }

    // ---- what’s next behind each tile ----

    private fun tile(room: String, resting: Boolean, now: Long): Tile = when (room) {
        "shelves" -> {
            val (read, goal) = Engine.pagesToday(today)
            Tile(room, "Library", if (!resting && App.prefs.shows("quran") && read < goal) t("Quran, {0} today", Reports.plural(goal - read, "page")) else t("Read and look up"), room)
        }
        "tree" -> Tile(room, "The tree", if (resting) "Adhkar, any time" else adhkarNow(now)?.second ?: if (App.prefs.shows("adhkar")) "Adhkar, any time" else "For how you feel", room)
        "fountain" -> Tile(room, "Fountain", if (inView("guide")) "Learn wudu and prayer" else "Al-Fatihah and short surahs", room)
        else -> Tile(room, "Qibla", "Which way to face", room)
    }

    /** The adhkar that fit this hour and aren’t done, as the room to open and its name. */
    private fun adhkarNow(now: Long): Pair<String, String>? {
        val p = App.prefs
        if (p.adhkar != "zawiya" || !p.shows("adhkar")) return null
        val sh = Engine.shape(today); val kept = App.store.kept(today.toString()); val x = sh.slots
        val after = if (p.shows("after")) AfterPrayer.waiting(now)?.slot?.prayer else null
        return when {
            after != null -> "adhkar after ${after.id}" to t("Adhkar after {0}", after.label)
            p.shows("sleep") && Engine.windingDown(now) && "adhkar-pm" !in kept -> "adhkar sleep" to "Bedtime adhkar"
            now in x[0].adhan until sh.duha.s && "adhkar-am" !in kept -> "adhkar morning" to "Morning adhkar"
            now >= x[2].adhan && now < x[3].adhan && "dua-asr" !in kept -> "adhkar evening" to "Evening adhkar"
            else -> null
        }
    }

    // ---- the fold ----

    private fun LinearLayout.row(room: String) {
        val p = App.prefs
        fun go(icon: Int, name: String, state: String = "") { line(room, icon, name, state) { a.open(room) } }
        when (room) {
            "masjid" -> go(R.drawable.ic_maps, "Masjid and times", p.masajid.firstOrNull()?.name ?: "No masjid saved yet")
            "iqamah" -> go(R.drawable.ic_clock, "Iqamah times")
            "times" -> go(R.drawable.ic_day, "Prayer times")
            "adhan" -> go(R.drawable.ic_adhan, "Adhan and reminders", if (Engine.resting) "Off for now" else if (p.adhanOn) "On" else "Off")
            "at-masjid" -> go(R.drawable.ic_prayers, "At the masjid")
            "makeups" -> go(R.drawable.ic_add, "Make ups", t("{0} left", Say.number(Engine.owed().values.sum())))
            "prayers" -> go(R.drawable.ic_check, "Prayers", "Fix how one was logged")
            "rest" -> go(R.drawable.ic_moon, "Days without prayer", if (Engine.resting) "On now" else "")
            "stand" -> go(R.drawable.ic_stand, "Prayer stand", if (p.standOn) "On" else "")
            "lights" -> go(R.drawable.ic_day, "Lights")
            "addons" -> go(R.drawable.ic_add, "Add-ons")
            "recited" -> go(R.drawable.ic_quran, "What he recited")
        }
    }

    // ---- the short pages behind the tiles ----

    fun room(name: String): Boolean {
        when (name) { "shelves" -> shelves(); "tree" -> tree(); "fountain" -> fountain(); else -> return false }
        return true
    }

    private fun shelves(): Unit = with(a) {
        head("Library")
        val p = App.prefs; val (read, goal) = Engine.pagesToday(today)
        page.put(col {
            Behind.shelves.filter(::there).forEach { x ->
                when (x) {
                    "quran" -> line(x, R.drawable.ic_quran, "Quran", if (read < goal && !Engine.resting) t("{0} today", Reports.plural(goal - read, "page")) else "") { open(x) }
                    "learn" -> line(x, R.drawable.ic_quran, "Al-Fatihah and short surahs") { open(x) }
                    "revise" -> Engine.revise(today).let { r -> line(x, R.drawable.ic_again, "What you carry", if (r.isNotEmpty()) com.samisalah.zawiya.core.Juz.label(r) else "") { open(x) } }
                    "library" -> line(x, R.drawable.ic_library, "Where each thing is from") { open(x) }
                    "khutbah" -> line(x, R.drawable.ic_pen, "What stayed with you") { open(x) }
                }
            }
        }, 14)
        // one saying for the day
        val q = Texts.daily[Math.floorMod(today.toEpochDay(), Texts.daily.size.toLong()).toInt()]
        page.put(View(this).apply { setBackgroundColor(Night.line) }, 24, FILL, dp(1))
        page.put(col { saying(q, Night) }, 20)
    }

    private fun tree(): Unit = with(a) {
        head("The tree")
        val p = App.prefs
        page.put(col {
            // what fits this hour, first
            adhkarNow(App.now())?.let { (room, name) -> line(room, R.drawable.ic_adhkar, name, "Now") { open(room) } }
            Behind.tree.filter(::there).forEach { x ->
                when (x) {
                    "adhkar" -> line(x, R.drawable.ic_adhkar, "Adhkar") { open(x) }
                    "dhikr" -> line(x, R.drawable.ic_again, "Dhikr through the day", if (p.momentsOn) "On" else "") { open(x) }
                    "duas" -> com.samisalah.zawiya.core.Duas.on(p.duas, today).let { on ->
                        line(x, R.drawable.ic_heart, "The dua list", if (on.isEmpty()) "" else on.take(2).joinToString(", ") { it.name } + if (on.size > 2) t(", and {0} more", on.size - 2) else "") { open(x) }
                    }
                    "hearts" -> line(x, R.drawable.ic_heart, "For how you feel") { open(x) }
                }
            }
        }, 14)
    }

    private fun fountain(): Unit = with(a) {
        head("Fountain")
        page.put(col {
            Behind.fountain.filter(::there).forEach { x ->
                when (x) {
                    "guide wudu" -> line(x, R.drawable.ic_prayers, "How to make wudu") { open(x) }
                    // the first time, the short cards for the first day come first
                    "guide" -> line(x, R.drawable.ic_prayers, "Learn to pray") { open("guide"); if (!App.prefs.guideFirst) open("guide first") }
                    "learn" -> line(x, R.drawable.ic_quran, "Al-Fatihah and short surahs") { open(x) }
                }
            }
        }, 14)
    }
}
