package com.samisalah.zawiya.ui

import android.widget.TextView
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.Entry
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Band
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Prophetic
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.TaskPic
import com.samisalah.zawiya.core.Why
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Levelled
import java.time.LocalDate
import kotlin.math.roundToInt

/** One thing in a part of the day. A [small] one is a pill under the cards, and a [dashed] one is only an idea. */
internal class Thing(val at: Long, val name: String, val quiet: String, val pic: Pic, val done: Boolean = false,
    val mark: (() -> Unit)? = null, val tap: (() -> Unit)? = null, val small: Boolean = false, val dashed: Boolean = false,
    /** Everything about it, for a screen reader, when the card says less. */ val said: String? = null)

/** The five parts of My day: what's in each, the open one, and the strips. */
internal class FiveParts(private val a: MainActivity, private val reads: DayPage) {
    private val s get() = a.sheets

    fun picOf(t: Task): Pic = Pic.of(TaskPic.of(t.title, t.pic)) ?: Pic.WORK
    private fun guess(title: String, otherwise: Pic): Pic = TaskPic.guess(title)?.let(Pic::of) ?: otherwise

    /** One of the app’s own goes by its id, and only what they named goes by its words. */
    private fun ownPic(id: String?, otherwise: Pic): Pic = id?.let(TaskPic::builtIn)?.let(Pic::of) ?: otherwise

    // ---- what's in each part ----

    fun things(d: LocalDate, live: Boolean, now: Long): Map<String, List<Thing>> {
        val shape = reads.shape; val plan = reads.plan; val kept = reads.kept
        val out = HashMap<String, ArrayList<Thing>>()
        val first = shape.span(Band.FAJR).s
        fun add(x: Thing) { out.getOrPut(Hours.of(shape.band(maxOf(x.at, first))).id) { ArrayList() }.add(x) }
        for (e in plan.entries) entry(e, d, live, now)?.let(::add)
        // what was finished stays where it was finished, with its tick
        for ((x, at) in App.store.finishedAt(d.toString())) add(Thing(at, x.title, t("Done"), picOf(x), true, { App.store.unfinishTask(x.id); a.draw(true) }))
        val shown = plan.entries.mapNotNull { it.item }.toSet()
        for (x in App.store.addedDone(d.toString())) if (x.item !in shown) add(Thing(x.s, x.title, t("Done"), ownPic(x.item, Pic.READ), true))
        for (e in Engine.events(shape)) if (e.due && Engine.date(e.s) == d) {
            val whole = java.time.Instant.ofEpochMilli(e.s).atZone(Engine.zone).toLocalTime() == java.time.LocalTime.MIDNIGHT
            // due with no time of its own goes where they're looking
            val at = if (!whole) e.s else if (live) now else first
            add(Thing(at, e.title, if (whole) t("due today") else t("Due {0}.", Engine.hm(e.s)).removeSuffix("."), guess(e.title, Pic.TERM), tap = { reads.due(e) }))
        }
        val sunnahs = reads.sunnahsOn()
        for (x in reads.sunnahRows()) if (x.id !in shown) add(Thing(x.at, x.title, x.sub, ownPic(x.id, Pic.RUG), x.id in kept, { reads.mark(x.id) }, { reads.about(x) }, small = true))
        if (d == Engine.currentDay(now) || !live) for (g in plan.suggestions) if (!(Engine.resting && g.item.id == "duha"))
            add(Thing(g.s, g.item.title, "", ownPic(g.item.id, Pic.READ), tap = { reads.suggestion(g) }, small = true, dashed = true))
        if (live && Levelled.wudu && !Engine.resting) {
            val on = App.prefs.wudu
            add(Thing(now, "Wudu", if (on) t("Since {0}", Engine.hm(App.prefs.wuduAt)) else t("Tap when you have it"), Pic.DROP, on, { App.prefs.wudu = !on; App.prefs.wuduAt = App.now(); a.draw(true) }, small = true))
        }
        return out.mapValues { (_, v) -> v.sortedBy { it.at } }
    }

    private fun entry(e: Entry, d: LocalDate, live: Boolean, now: Long): Thing? {
        val at = Engine.hm(e.s); val gone = live && e.e <= now; val on = live && now >= e.s && now < e.e; val kept = reads.kept
        return when (e.kind) {
            Block.PRAYER, Block.REST -> null
            Block.TASK -> {
                val x = e.task!!
                val time = if (x.doing) t("Started {0}", if (x.began > 0) Engine.hm(x.began) else "already") else if (on) t("Now") else at
                val days = x.daysLeft(d)
                val due = if (days != null && days <= 0) reads.due(x).trimStart(',', '،', ' ') else ""
                Thing(e.s, x.title, if (due.isEmpty()) time else time + "\n" + due, picOf(x), mark = { a.tasks.tick(x) }, tap = { a.tasks.open(e, x) },
                    said = t("{0}, {1}{2}", time, Reports.dur(((e.e - e.s) / 1000).toInt()), reads.due(x)))
            }
            Block.EVENT -> {
                val went = e.trip?.let { App.store.went(d.toString())[it] }
                val time = if (on) t("Now, until {0}", Engine.hm(e.e)) else at
                val how = when { went == "there" -> t("You went"); went == "skipped" -> t("Skipped"); e.trip != null && gone -> t("Didn’t happen"); else -> "" }
                var full = (if (on) time else t("{0} to {1}", Engine.bare(e.s), Engine.hm(e.e))) + if (e.place.isNotEmpty() && e.place != e.title) t(", {0}", e.place) else ""
                if (how.isNotEmpty()) full = Say.stop(full) + " " + Say.stop(how)
                if (e.note.isNotEmpty()) full = Say.stop(full) + " " + Say.stop(t(e.note))
                Thing(e.s, e.title, if (how.isEmpty()) time else time + "\n" + how, guess(e.title, if (e.trip != null) Pic.PIN else Pic.CALENDAR),
                    tap = { if (e.trip != null) reads.trip(e) else a.tasks.event(e) }, said = full)
            }
            Block.ADDED -> Thing(e.s, e.title, at, ownPic(e.item, Pic.READ), e.item in kept, { reads.markEntry(e.item, e.added) })
            Block.ROUTINE -> when {
                (e.title == "Wind down" || e.title == "Sleep") && !App.prefs.shows("sleep") -> null
                e.item != null && !(gone && e.item !in kept && e.title == "Wind down") ->
                    Thing(e.s, if (e.title == "Wind down") "Bedtime adhkar" else e.title, at, ownPic(e.item, Pic.READ), e.item in kept, { reads.keep(e.item!!) }, { reads.room(e.item!!) })
                gone && e.title != "Sleep" -> null
                e.title == "Sleep" -> Thing(e.s, "Sleep", t("Asleep, then {0}", t(e.note).replaceFirstChar { it.lowercase(Words.lang.locale) }), ownPic("Sleep", Pic.SLEEP), tap = { reads.alarm(reads.shape.nextWake, if (reads.shape.kind.fastsNext) "Suhoor" else "Fajr") })
                e.trip != null || e.place.isNotEmpty() -> Thing(e.s, e.title, at, Pic.PIN)
                "Eid" in e.title || "Suhoor" in e.title || "Iftar" in e.title || "Taraweeh" in e.title ->
                    Thing(e.s, e.title, at, ownPic(e.title, Pic.MEAL), tap = { reads.food(e.title, e.note) })
                else -> Thing(e.s, e.title, at, ownPic(e.title, Pic.READ))
            }
        }
    }

    // ---- one part ----

    private fun slot(h: Hour): Slot = reads.shape.slots.first { it.prayer.id == h.id }
    private fun prayed(x: Slot) = App.store.prayers(x.date.toString())[x.key]?.how.let { it == "mosque" || it == "home" || it == "late" }

    private fun badge(size: Int): View = a.row {
        gravity = Gravity.CENTER; background = a.box(Color.WHITE, 0, size / 2); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        put(a.icon(R.drawable.ic_check, 0xFF1E7A4C.toInt(), size * 2 / 3), 0, a.dp(size * 2 / 3), a.dp(size * 2 / 3))
    }

    /** A strip: its sky, its name and time, and up to three small pictures of what's in it. */
    fun closed(h: Hour, mine: List<Thing>, d: LocalDate, open: () -> Unit): Unit = with(a) {
        val x = slot(h); val done = prayed(x) && !Engine.resting
        val cards = mine.filter { !it.dashed }
        val shown = if (cards.size > 3) 2 else cards.size
        val first = cards.distinctBy { it.pic }
        val pics = first + cards.filter { it !in first }
        a.page.put(row {
            background = box(h.band, 0, 0); minimumHeight = dp(78); isClickable = true; isFocusable = true; isBaselineAligned = false
            foreground = press(h.onBand); isAccessibilityHeading = true
            val names = mine.filter { !it.dashed }.joinToString(", ") { tr(it.name) }
            val said = t("{0}, {1}. {2}", x.label, Engine.hm(x.adhan), if (done) t("Prayed") else reads.state(x))
            contentDescription = if (names.isEmpty()) said else t("{0}. {1}", Say.stop(said).removeSuffix("."), names)
            tag = "strip-${h.id}"; setOnClickListener { open() }
            put(SkyPic(a, h, .72f, false, 10), 0, dp(58), FILL)
            val under = big > 1.15f || resources.displayMetrics.widthPixels < dp(350)
            fun minis() = row {
                pics.take(shown).forEachIndexed { k, m -> put(mini(m.pic, 36), if (k == 0) 0 else 6, dp(36), dp(36)) }
                if (cards.size > 3) put(label("+${Say.number(cards.size - shown)}", 15f, h.onBand, BOLD) { gravity = Gravity.CENTER; minWidth = dp(36); minHeight = dp(36); background = box(0, h.onBand, 11); pad(dp(4), 0, dp(4), 0) }, 6, WRAP)
            }
            put(col {
                pad(0, dp(10), 0, dp(10))
                put(row {
                    put(label(x.label, 18f, h.onBand, BOLD), 0, WRAP)
                    if (done) put(badge(22), 8, dp(22), dp(22))
                })
                put(label(Engine.hm(x.adhan), 14f, h.softBand), 1)
                if (under && cards.isNotEmpty()) put(minis(), 8)
            }, 12, 0, WRAP, 1f)
            if (!under) put(minis(), 8, WRAP)
            pad(0, 0, dp(14), 0)
        })
        share(a.page.getChildAt(a.page.childCount - 1))
    }

    /** On a tall window the strips and the open sky take up what’s left, so no bare ground shows under the five. */
    private fun share(v: View) { (v.layoutParams as LinearLayout.LayoutParams).weight = 1f }

    /** The part that's open: its sky, what's theirs as cards, and the small things under them. */
    fun opened(h: Hour, mine: List<Thing>, d: LocalDate, live: Boolean, now: Long, current: Boolean): Unit = with(a) {
        val x = slot(h); val shape = reads.shape
        val cards = mine.filter { !it.small }; val pills = mine.filter { it.small }
        val morning = live && h === Hours.FAJR && now >= shape.sunrise && now < shape.slots[1].adhan
        val ink = Ink(h.band, h.band, h.onBand, h.softBand, h.softBand, h.onBand, h.onBand, h.band, h.onBand)
        a.page.put(sky(h, x, morning, current, empty = cards.isEmpty() && pills.isEmpty()))
        a.nowAt = a.page.getChildAt(a.page.childCount - 1)
        share(a.page.getChildAt(a.page.childCount - 1))
        a.page.put(col {
            setBackgroundColor(h.band); pad(0, dp(12), 0, dp(14)); tag = "body"
            if (cards.isNotEmpty()) row(cards, this)
            if (pills.isNotEmpty()) put(pills(pills, h), if (cards.isNotEmpty()) 10 else 0)
            val extra = col { pad(dp(14), 0, dp(14), 0) }
            // Friday's question and what stayed from it go where they're looking, not only in Dhuhr
            if (live && current) {
                if (App.prefs.shows("duas")) a.duas.now(extra, ink)
                if (App.prefs.shows("khutbah")) a.khutbah.now(extra, Band.DHUHR, true, ink)
            }
            if (current) a.levels.offerCard(extra)
            if (extra.childCount > 0) put(extra, 4)
            put(label(t("Add to {0}", x.label), 16f, Color.WHITE, BOLD) {
                gravity = Gravity.CENTER; minHeight = dp(48); background = box(a.ink.bg, 0, 24); setTextColor(a.ink.text); pad(dp(16), dp(8), dp(16), dp(8))
                isClickable = true; isFocusable = true; setOnClickListener { tasks.add(h.id) }
            }, 12, FILL)
            (getChildAt(childCount - 1).layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(14); marginEnd = dp(14) }
        })
    }

    /** The sky at the head of the open part, with its name, its time and the line about it. A tap fixes how it was logged. */
    private fun sky(h: Hour, x: Slot, morning: Boolean, current: Boolean, empty: Boolean): View = with(a) {
        val done = prayed(x) && !Engine.resting
        val name = if (morning) t("Morning") else t("{0} {1}", x.label, Engine.bare(x.adhan))
        val logged = App.store.prayers(x.date.toString())[x.key]?.how != null
        // after sunrise nothing here may read as if Fajr can still be prayed on time
        val line = if (morning) t("Sunrise {0}", Engine.hm(reads.shape.sunrise)) else reads.state(x)
        val fajr = if (!morning) "" else if (!logged && x.adhan < App.prefs.startedAt) t("Before you started here") else if (logged) t("Fajr, {0}", reads.state(x)) else if (Engine.resting) "" else t("Fajr isn’t marked yet")
        val free = if (empty) freeFor(h) else ""
        FrameLayout(a).apply {
            tag = "sky-${h.id}"; background = SkyArt(a, h, .8f, true, 26, words = true).also { it.reach = { wordsReach() } }; minimumHeight = dp(if (empty) 176 else 136)
            isClickable = true; isFocusable = true; foreground = press(h.onSky); isAccessibilityHeading = true
            contentDescription = listOf(t("{0}, {1}. {2}", x.label, Engine.hm(x.adhan), line), fajr, free).filter { it.isNotEmpty() }.joinToString(" ")
            setOnClickListener { reads.prayerSheet(x) }
            val sky = this; val said = contentDescription
            // large text takes the whole width, so the calligraphy gets a line of its own under the words
            val khatt = if (morning) null else KhattView(a, if (x.jumuah) "jumuah" else h.id, if (big > 1.3f) h.onSky else h.pen, 48, 92)
            addView(col {
                pad(dp(18), dp(12), dp(if (big > 1.3f) 18 else 110), dp(18))
                put(row {
                    put(label(name, 29f, h.onSky, BOLD) { setLineSpacing(0f, if (RTL) 1f else 1f) }, 0, WRAP, WRAP, 0f)
                    if (done && !morning) put(badge(24), 8, dp(24), dp(24))
                })
                put(label(line, 15f, h.onSky), 2)
                if (fajr.isNotEmpty()) put(label(fajr, 15f, h.onSky), 2)
                if (current && !Engine.resting) { val c = label("", 17f, h.onSky, BOLD); put(c, 4); count(sky, said, c) }
                if (free.isNotEmpty()) put(label(free, 15f, h.onSky, MEDIUM), 8)
                if (khatt != null && big > 1.3f) put(khatt, 4, WRAP).let { (khatt.layoutParams as LinearLayout.LayoutParams).gravity = Gravity.END }
            }, FrameLayout.LayoutParams(FILL, WRAP))
            if (khatt != null && big <= 1.3f) addView(khatt, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END).apply { setMargins(dp(14), 0, dp(14), dp(12)); marginEnd = dp(14) })
        }
    }

    /** The countdown is drawn on the sky, so the screen reader hears it as part of the sky. It is not a live region, or it would speak every minute. */
    private fun count(sky: View, said: CharSequence, line: TextView) {
        reads.count(line)
        val tick = a.each
        a.each = { tick(); sky.invalidate(); sky.contentDescription = if (line.text.isEmpty()) said else t("{0}. {1}", said.toString().trimEnd('.'), line.text.toString()) }
    }

    /** What an empty part is free for, from what the day already says about this time. */
    private fun freeFor(h: Hour): String {
        if (!reads.sunnahsOn() || !App.prefs.shows("sunnah")) return ""
        return Hours.bands(h).map { Prophetic.line(it, reads.shape) }.firstOrNull { it.isNotEmpty() }?.let { t(it) }.orEmpty()
    }

    // ---- the cards ----

    private fun card(x: Thing) = Card(x.name, x.pic, x.quiet, x.done, start = true, mark = x.mark, tap = x.tap, said = x.said)

    /** Three across. More than that slide sideways, with the next one showing its edge. */
    private fun row(cards: List<Thing>, box: LinearLayout): Unit = with(a) {
        val dm = resources.displayMetrics; val wide = dm.widthPixels
        // no card so narrow that a word of a name would be broken in two
        val paint = android.text.TextPaint().apply { textSize = 16f * dm.scaledDensity; typeface = BOLD }
        val word = cards.flatMap { tr(it.name).toString().split(' ') }.maxOfOrNull { paint.measureText(it) } ?: 0f
        val need = maxOf(dp(96) * big.coerceAtMost(1.6f), word + dp(18))
        val across = ((wide - dp(24)) / (need + dp(10))).toInt().coerceIn(1, 3)
        if (cards.size <= across) {
            val grid = col { pad(dp(14), 0, dp(14), 0) }
            grid.cards(across, cards.map(::card))
            box.put(grid); return
        }
        // the edge of the next one is always in sight, a third of a card
        val w = ((wide - dp(14) - across * dp(10)) / (across + .34f)).roundToInt()
        val line = row {
            isBaselineAligned = false; pad(dp(14), 0, dp(14), 0)
            cards.forEachIndexed { i, x -> put(picCard(card(x)), if (i == 0) 0 else 10, w, FILL) }
        }
        box.put(Slides(a, w + dp(10)).apply { addView(line, FrameLayout.LayoutParams(WRAP, WRAP)) })
    }

    /** The small row: a picture, a name, and a tick where there is one. A dashed one is only an idea. */
    private fun pills(list: List<Thing>, h: Hour): View = with(a) {
        val line = row {
            isBaselineAligned = false; pad(dp(14), 0, dp(14), 0)
            list.forEachIndexed { i, x ->
                val words = if (x.dashed) h.onBand else Hours.CARD_WORDS; val soft = if (x.dashed) h.softBand else Hours.CARD_SOFT
                put(row {
                    pad(dp(8), dp(4), dp(if (x.mark == null) 16 else 2), dp(4)); minimumHeight = dp(52)
                    background = if (!x.dashed) box(Hours.CARD, 0, 26) else GradientDrawable().apply { cornerRadius = dp(26).toFloat(); setStroke(dp(2), h.onBand, dp(6).toFloat(), dp(4).toFloat()) }
                    put(mini(x.pic, 34), 0, dp(34), dp(34))
                    put(col {
                        put(label(x.name, 15.5f, words, BOLD) { maxWidth = resources.displayMetrics.widthPixels - dp(150) })
                        if (x.quiet.isNotEmpty()) put(label(x.quiet, 13.5f, soft) { maxWidth = resources.displayMetrics.widthPixels - dp(150) })
                    }, 10, WRAP)
                    x.mark?.let { mark ->
                        put(TickView(a, Hours.INK, Hours.CARD_SOFT, x.done, true, Hours.CARD).apply {
                            contentDescription = tr(x.name); setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); mark() }
                        }, 4, dp(48), dp(48))
                    }
                    x.tap?.let { go -> isClickable = true; isFocusable = true; foreground = press(words); contentDescription = if (x.quiet.isEmpty()) tr(x.name) else t("{0}. {1}", tr(x.name), tr(x.quiet)); setOnClickListener { go() } }
                    if (x.dashed) tag = "idea"
                }, if (i == 0) 0 else 8, WRAP, FILL)
            }
        }
        HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(line, FrameLayout.LayoutParams(WRAP, WRAP)) }
    }

    // ---- under the five ----

    /** A task on cream, with its tick. It opens what it always did, and that's its way onto a day. */
    fun taskRow(x: Task, d: LocalDate): View = with(a) {
        val sub = Reports.dur(x.estimate() * 60) + reads.due(x)
        row {
            background = box(Hours.CARD, 0, 16); pad(dp(10), dp(8), dp(4), dp(8)); isClickable = true; isFocusable = true
            contentDescription = t("{0}. {1}", x.title, sub); setOnClickListener { s.close(); tasks.open(null, x) }
            put(mini(picOf(x), 40), 0, dp(40), dp(40))
            put(col { put(label(x.title, 16f, Hours.CARD_WORDS, BOLD)); put(label(sub, 13.5f, Hours.CARD_SOFT), 1) }, 12, 0, WRAP, 1f)
            put(TickView(a, Hours.INK, Hours.CARD_SOFT, false, true, Hours.CARD).apply {
                contentDescription = t("Done: {0}", x.title); setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); s.close(); tasks.tick(x) }
            }, 4, dp(52), dp(52))
        }
    }

    fun under(d: LocalDate, live: Boolean): Unit = with(a) {
        val box = col { pad(dp(18), dp(4), dp(18), dp(4)) }
        fun h(t: String, sub: String = "") { box.put(label(t, 18f, ink.text, BOLD) { isAccessibilityHeading = true }, 22); if (sub.isNotEmpty()) box.put(label(sub, 14f, ink.soft), 3) }
        if (!live) {
            val on = reads.plan.entries.mapNotNull { it.task?.id }.toSet()
            val due = App.store.tasks().filter { it.due == d && it.id !in on }
            if (due.isNotEmpty()) { h("Due this day"); due.forEach { box.put(taskRow(it, d), 10) } }
        }
        // what was finished before the time was written down has no part to stay in
        val timed = App.store.finishedAt(d.toString()).map { it.first.id }.toSet()
        val done = App.store.finished(d.toString()).filter { it.first !in timed }; val cleared = App.store.cleared(d.toString())
        fun past(id: String, t: String, sub: String) = box.put(row { minimumHeight = dp(48); put(col { put(label(t, 15.5f, ink.text)); if (sub.isNotEmpty()) put(label(sub, 13.5f, ink.soft)) }, 0, 0, WRAP, 1f); put(link("Put back", ink) { App.store.unfinishTask(id); draw(true) }, 12, WRAP) })
        if (done.isNotEmpty()) { h("Done"); done.forEach { (id, t) -> past(id, t, "") } }
        if (cleared.isNotEmpty()) { h("Cleared"); cleared.forEach { (id, t, w) -> past(id, t, when (w) { Why.BEFORE -> "Already done"; Why.UNREAL -> "Not real"; else -> "Not needed" }) } }
        if (live && App.store.tasks().isEmpty() && !Calendars.any(a)) {
            h("Fill your day", "Add what you need to do, or bring in your calendars. Zawiya fits it all around the prayers.")
            box.put(button("Add something", ink, true) { tasks.add() }, 14)
        }
        if (box.childCount > 0) a.page.put(box)
    }

    // ---- new to Islam ----

    /** The five, each under its own sky. The one that's next stands taller and counts down. */
    fun skies(today: LocalDate, first: Boolean): Unit = with(a) {
        val now = App.now(); val mine = reads.shape.slots
        val recs = App.store.prayers(today.toString())
        // after Isha nothing is left today, so Fajr's sky counts to the next one
        val present = mine.lastOrNull { it.adhan <= now && now < it.ends && recs[it.key]?.doneAt == null } ?: mine.firstOrNull { it.adhan > now } ?: mine.first()
        // the heading is for a screen reader: the skies say it by themselves to everyone else
        a.page.put(View(a).apply {
            contentDescription = t("Your prayers today") + if (first) ". " + t("There are five. Zawiya walks you through each one.") else ""
            isAccessibilityHeading = true; isScreenReaderFocusable = true
        }, 0, FILL, 1)
        mine.forEach { x ->
            val h = Hours.of(x.prayer.id); val here = x.key == present?.key
            val r = recs[x.key] ?: Rec()
            val sub = when {
                r.how != null || Engine.resting || x.adhan < App.prefs.startedAt -> reads.state(x)
                !first || x.jumuah || Engine.travelling -> reads.state(x)
                else -> LevelPage.rakats.getValue(x.prayer)
            }
            val done = prayed(x) && !Engine.resting
            a.page.put(FrameLayout(a).apply {
                background = SkyArt(a, h, .8f, true, if (here) 26 else 20, words = true).also { it.reach = { wordsReach() } }
                minimumHeight = dp(if (here) 136 else 100); isClickable = true; isFocusable = true; foreground = press(h.onSky)
                contentDescription = t("{0}, {1}. {2}", x.label, Engine.hm(x.adhan), sub); setOnClickListener { reads.prayerSheet(x) }
                if (here) a.nowAt = this
                val sky = this; val said = contentDescription
                val khatt = KhattView(a, if (x.jumuah) "jumuah" else h.id, if (big > 1.3f) h.onSky else h.pen, 44, 88)
                addView(col {
                    pad(dp(18), dp(12), dp(if (big > 1.3f) 18 else 110), dp(14))
                    put(row { put(label(t("{0} {1}", x.label, Engine.bare(x.adhan)), if (here) 29f else 24f, h.onSky, BOLD), 0, WRAP); if (done) put(badge(22), 8, dp(22), dp(22)) })
                    if (sub.isNotEmpty()) put(label(sub, 14.5f, h.onSky), 1)
                    if (here) { val c = label("", 17f, h.onSky, BOLD); put(c, 4); count(sky, said, c) }
                    if (big > 1.3f) put(khatt, 4, WRAP).let { (khatt.layoutParams as LinearLayout.LayoutParams).gravity = Gravity.END }
                }, FrameLayout.LayoutParams(FILL, WRAP))
                if (big <= 1.3f) addView(khatt, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END).apply { setMargins(dp(14), 0, dp(14), dp(10)); marginEnd = dp(14) })
            })
        }
    }
}
