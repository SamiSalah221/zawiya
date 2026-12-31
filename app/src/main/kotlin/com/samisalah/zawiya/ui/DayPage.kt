package com.samisalah.zawiya.ui

import android.content.Intent
import android.graphics.Color
import android.provider.AlarmClock
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Band
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.DayPlan
import com.samisalah.zawiya.core.DayShape
import com.samisalah.zawiya.core.Entry
import com.samisalah.zawiya.core.Event
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Islamic
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prophetic
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Saying
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Suggestion
import com.samisalah.zawiya.core.Sunnah
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Why
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Calls
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.OtherMasjid
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Levelled
import com.samisalah.zawiya.guard.Semesters
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

/** The day, in the colors of its sky. Prayers hold it up, and everything else is laid between them. */
internal class DayPage(private val a: MainActivity) {
    private val page get() = a.page
    private val s get() = a.sheets
    private lateinit var d: LocalDate
    private var live = false
    private var now = 0L
    /** The day last read by look(). Nothing below may be asked before it. */
    internal lateinit var shape: DayShape; private set
    internal lateinit var plan: DayPlan; private set
    internal lateinit var kept: Map<String, String>; private set

    /** The night’s own band of sky. */
    private val ISHA = 0xFF1B2145.toInt()
    private class Look(val bg: Int, val tile: Int, val fg: Int, val line: Int) { val soft = mix(fg, bg, .18f) }
    private val looks = mapOf(
        Band.FAJR to Look(0xFF2C3E6B.toInt(), 0xFF8FA0D8.toInt(), WHITE, 0xFF5B6FA8.toInt()), Band.MORNING to Look(0xFFBFDDED.toInt(), WHITE, INK, 0xFF6E9FB8.toInt()),
        Band.DHUHR to Look(0xFF7DBDE0.toInt(), 0xFFFFF3C9.toInt(), INK, 0xFF3F7FA5.toInt()), Band.ASR to Look(0xFFF2BC55.toInt(), 0xFFFFE3A3.toInt(), INK, 0xFF8A6620.toInt()),
        Band.MAGHRIB to Look(0xFFE57B52.toInt(), 0xFFFFC2A3.toInt(), INK, 0xFF8F3E1F.toInt()), Band.ISHA to Look(ISHA, 0xFF8E9BE0.toInt(), WHITE, 0xFF4A5590.toInt()))

    /** Reads one day without drawing it. The Prayers room uses this too. */
    fun look(x: LocalDate) { now = App.now(); d = x; live = d == Engine.currentDay(now); shape = Engine.shape(d); plan = Engine.planDay(d, now); kept = App.store.kept(d.toString()) }

    fun draw() {
        if (!App.prefs.placed) { welcome(); return }
        val today = Engine.currentDay()
        // at levels 1 and 2 the day is the five prayers, unless something else of theirs belongs on it
        if (a.levels.simple()) { a.day = null; look(today); a.levels.day(today, shape); return }
        look(a.day ?: today)
        week(today)
        if (live) { a.masjidPage.onDay(); a.saveMasjidCard(); notices(today) }
        top()
        val cur = if (live) shape.band(now) else null
        val closing = live && App.prefs.shows("sleep") && Engine.windingDown(now)
        for (b in Band.entries) {
            // near bedtime the page opens on what's left to do, not on the prayer that's done
            if (b == cur && closing) { val n = page.childCount; wind(today); a.nowAt = page.getChildAt(n) }
            val v = band(b, b == cur); if (b == cur && !closing) a.nowAt = v
            if (b == cur) a.levels.inset { a.levels.offerCard(page) }
        }
        after(today)
        a.levels.inset { a.levels.moreRow() }
    }

    /** Before Zawiya knows where this is, any prayer time would be wrong, so it asks first and shows none. */
    fun welcome(): Unit = with(a) {
        page.put(col {
            pad(dp(22), dp(26), dp(22), dp(10))
            put(KhattView(a, "zawiya", Night.gold, 84, 220), 0, WRAP)
            put(title("Where are you?", Night, 30f), 26)
            put(body("Zawiya builds the day around the prayers, so it starts with where you pray. This stays on your phone, and nothing closes until it knows.", Night), 10)
            put(button("Use my location", Night, true) { locate() }, 26)
            put(button("Add my masjid instead", Night, false, "By name, link or numbers") { places.masjid(null) }, 12)
            put(button("Type my city", Night, false, "No location and no internet needed") { masjidPage.city() }, 12)
            put(link("What else it needs", Night) { open("setup") }, 14, WRAP)
        })
    }

    // ---- the week ----

    private fun week(today: LocalDate): Unit = with(a) {
        val mon = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)); val z = Engine.zone
        val from = mon.atStartOfDay(z).toInstant().toEpochMilli(); val to = mon.plusDays(7).atStartOfDay(z).toInstant().toEpochMilli()
        val by = Calendars.events(a, from, to).groupBy { Engine.date(it.s) }
        fun go(x: LocalDate) { day = x.takeIf { it != today }; draw(); if (day == null) jump() }
        page.put(row {
            pad(dp(8), dp(6), dp(8), 0)
            fun arrow(icon: Int, what: String, to: LocalDate) = put(row { gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t(what); background = press(); setOnClickListener { go(to) }; put(icon(icon, Night.soft, 20), 0, dp(20), dp(20)) }, 0, dp(48), dp(44))
            arrow(R.drawable.ic_back, "Week before", d.minusDays(7))
            put(label(t("{0}, {1}", Say.long(d), shape.kind.hijri?.label ?: ""), 14f, Night.soft) { gravity = Gravity.CENTER }, 0, 0, WRAP, 1f)
            arrow(R.drawable.ic_next, "Week after", d.plusDays(7))
        })
        page.put(row {
            pad(dp(10), dp(2), dp(10), dp(12))
            for (i in 0L..6L) {
                val x = mon.plusDays(i); val on = x == d; val n = by[x]?.count { it.solid } ?: 0; val due = by[x]?.any { it.due } == true
                put(col {
                    gravity = Gravity.CENTER; minimumHeight = dp(62); pad(0, dp(7), 0, dp(7)); if (on) background = box(Night.accent, 0, 16) else if (x == today) background = box(Color.TRANSPARENT, Night.edge, 16)
                    isClickable = true; isFocusable = true; isSelected = on
                    contentDescription = Say.long(x) + (if (n > 0) t(", {0}", Reports.plural(n, "event")) else "") + if (due) t(", something due") else ""
                    setOnClickListener { go(x) }
                    val c = if (on) Night.onAccent else Night.text
                    // on the picked day, what’s due is in a color that reads on the gold or the teal under it
                    val dueDot = if (!on) Night.warn else if (Night === Skin.LIGHT) Skin.DARK.accent else 0xFFB5452A.toInt()
                    put(label(Say.weekday(x.dayOfWeek, TextStyle.SHORT), 13f, c) { gravity = Gravity.CENTER; snug() }); put(label("${x.dayOfMonth}", 17f, c, BOLD) { gravity = Gravity.CENTER; snug() })
                    put(row { gravity = Gravity.CENTER; for (k in 0 until minOf(n, 3)) put(View(a).apply { background = box(if (on) Night.onAccent else if (Night === Skin.LIGHT) Night.accent else 0xFF7DBDE0.toInt(), 0, 3) }, if (k == 0) 0 else 3, dp(5), dp(5)); if (due) put(View(a).apply { background = box(dueDot, 0, 3) }, if (n == 0) 0 else 3, dp(5), dp(5)) }, 3, FILL, dp(6))
                }, if (i == 0L) 0 else 3, 0, WRAP, 1f)
            }
        })
    }

    // ---- what needs him first ----

    private fun notice(icon: Int, color: Int, t: String, sub: String, act: String, tap: () -> Unit) = with(a) {
        page.put(row {
            pad(dp(16), dp(8), dp(14), dp(8)); put(DoorIcon(a, icon, color, if (color == Night.accent) Night.onAccent else INK, 40), 0, WRAP)
            put(col { put(label(t, 15.5f, Night.text, MEDIUM)); if (sub.isNotEmpty()) put(label(sub, 13.5f, Night.soft), 1) }, 12, 0, WRAP, 1f)
            put(label(act, 14.5f, Night.onAccent, MEDIUM) { gravity = Gravity.CENTER; minHeight = dp(44); if (big > 1.2f) maxWidth = resources.displayMetrics.widthPixels * 2 / 5; background = box(Night.accent, 0, 22); pad(dp(16), 0, dp(16), 0); isClickable = true; isFocusable = true; contentDescription = t("{0}: {1}", act, t); setOnClickListener { tap() } }, 10, WRAP)
        })
    }

    /** One thing that wants him, and what its button does. [id] says which it is to the first screen. */
    class Notice(val id: String, val icon: Int, val color: Int, val title: String, val sub: String, val act: String, val tap: () -> Unit)

    /** Everything to mention at the top of the day. With [capped], what can wait is left out once three are up. */
    fun warnings(today: LocalDate, capped: Boolean): List<Notice> = buildList {
        fun room() = !capped || size < 3
        if (Engine.resting) add(Notice("rest", R.drawable.ic_moon, POINTS[6].second, "Not praying these days", "Nothing closes for prayer, and nothing is owed", "I’m praying again") { Engine.setRest(false); a.draw(true) })
        val todo = a.todo()
        if (todo.isNotEmpty()) add(Notice("setup", R.drawable.ic_gear, Night.accent, if (todo.any { it.must }) "Finish setting up" else "Make it yours", t("{0} left", Reports.plural(todo.size, "thing")), "Open") { a.open("setup") })
        if (App.prefs.shows("semester") && Semesters.offer(a, today)) add(Notice("semester", R.drawable.ic_calendar, POINTS[3].second, "A new term is on your calendar", "See where its classes meet the prayers", "Check") { a.open("semester") })
        if (Engine.travelling) add(Notice("travel", R.drawable.ic_plane, POINTS[1].second, "You’re travelling", "Four rakat become two, and you can join prayers", "How") { travel() })
        Engine.risk(d)?.let { r -> add(Notice("risk", R.drawable.ic_clock, POINTS[4].second, r.task.title, r.text, "See") { a.tasks.open(null, r.task) }) }
        if (room() && plan.move.isNotEmpty()) { val over = plan.dueMin - plan.freeMin; add(Notice("move", R.drawable.ic_calendar, POINTS[4].second, t("Today is over by {0}", Reports.dur(over * 60)), t("Moving {0} makes it fit", plan.move.joinToString(t(" and ")) { it.title }), "Move") {
            val was = plan.move; was.forEach { App.store.putTask(it.copy(due = today.plusDays(1))) }; a.draw(true); s.say("Moved to tomorrow.", "Undo") { was.forEach(App.store::putTask); a.draw(true) } }) }
        if (room()) Calls.notice(now)?.let { c -> add(Notice("calls", R.drawable.ic_clock, POINTS[4].second, if (c.sent == null) t("The adhan for {0} didn’t come", c.label) else t("The adhan for {0} came {1} late", c.label, Reports.plural(c.late, "minute")), "See what’s holding it back", "Look") { Calls.seen(); a.open("try") }) }
        val stale = Engine.stale()
        if (room() && stale.isNotEmpty()) add(Notice("stale", R.drawable.ic_broom, POINTS[6].second, if (stale.size == 1) t("“{0}” looks stale", stale[0].task.title) else t("{0} things look finished or copied", stale.size), if (stale.size == 1) stale[0].reason else "Clean them out so the day is real", "Look") { a.open("clean") })
    }

    fun notices(today: LocalDate) = warnings(today, true).forEach { notice(it.icon, it.color, it.title, it.sub, it.act, it.tap) }

    fun travel() = s.show {
        put(a.title("Praying on the road", Night, 22f), 18)
        put(a.body("Dhuhr, Asr and Isha are two rakat. Fajr stays two and Maghrib stays three. If you’re on the move, join Dhuhr with Asr, or Maghrib with Isha, in the time of either one. While you’re settled somewhere, he prayed each in its own time.", Night), 8)
        put(a.col { saying(Texts.shorten, Night) }, 20); put(a.col { saying(Texts.join, Night) }, 20); put(a.col { saying(Texts.journey, Night) }, 20)
        put(a.small("Scholars differ on how long a stay still counts as travel, and the Hanafi school keeps every prayer in its own time on the road too. Ask yours.", Night), 16)
        put(a.button("I’m not travelling", Night, false, "Until you’re home again") { App.prefs.travel = "off"; s.close(); Engine.timesChanged(); GuardService.poke(); a.draw(true) }, 20)
        put(a.button("Close", Night, true) { s.close() }, 10)
    }

    private fun wind(today: LocalDate): Unit = with(a) {
        val own = App.prefs.adhkar == "own"
        page.put(col {
            pad(dp(18), dp(8), dp(18), dp(14))
            put(label("The day is closing", 20f, Night.text, BOLD)); put(label(t("In bed by {0}, up at {1}. He slept early, for the end of the night.", Engine.hm(shape.bed), Engine.hm(shape.nextWake)), 14.5f, Night.soft), 3)
            put(row {
                if (App.prefs.adhkar != "none" && App.prefs.shows("adhkar")) put(button("Bedtime adhkar", Night, true) { if (own) com.samisalah.zawiya.guard.Apps.intent(a, com.samisalah.zawiya.guard.Apps.Tool.ADHKAR)?.let(::startActivity) ?: open("adhkar sleep") else open("adhkar sleep") }, 0, 0, WRAP, 1f)
                put(button("Tomorrow", Night, false) { day = today.plusDays(1); draw() }, if (App.prefs.adhkar != "none" && App.prefs.shows("adhkar")) 10 else 0, 0, WRAP, 1f)
            }, 12)
            if (now < shape.bed + 4 * HOUR) put(link("I have to work tonight", Night) { App.prefs.late = "$today ${maxOf(now, shape.bed) + 2 * HOUR}"; draw(true); s.say("Bedtime moved two hours. Fajr didn’t.") }, 2)
        })
    }

    /** What the whole day is, and what's due in it. */
    private fun top(): Unit = with(a) {
        val k = shape.kind
        val lines = ArrayList<Pair<String, Int>>()
        k.hijri?.let(Islamic::special)?.let { lines += it to Night.gold }
        val all = Engine.events(shape)
        all.filter { it.allDay }.forEach { lines += it.title to Night.text }
        if (lines.isNotEmpty()) page.put(col { pad(dp(18), dp(4), dp(18), dp(10)); lines.forEachIndexed { i, (t, c) -> put(label(t, 15.5f, c, MEDIUM), if (i == 0) 0 else 4) } })
        val due = all.filter { it.due && Engine.date(it.s) == d }
        if (due.isNotEmpty()) page.put(col {
            pad(dp(18), dp(4), dp(18), dp(12)); put(label("Due today", 14f, Night.soft, MEDIUM))
            due.forEach { e -> put(row {
                minimumHeight = dp(44); val whole = java.time.Instant.ofEpochMilli(e.s).atZone(Engine.zone).toLocalTime() == java.time.LocalTime.MIDNIGHT
                put(View(a).apply { background = box(Night.warn, 0, 4) }, 0, dp(8), dp(8)); put(label(e.title, 15.5f, Night.text), 12, 0, WRAP, 1f); if (!whole) put(label(Engine.hm(e.s), 14.5f, Night.soft), 10, WRAP)
                isClickable = true; isFocusable = true; background = press(); setOnClickListener { due(e) }
            }) }
        })
    }

    private fun due(e: Event) = s.list(e.title, t("Due {0}.", Say.long(d)), listOf(
        Sheets.Row("Make it a task", "So the day finds time for it", R.drawable.ic_check, POINTS[3].second) { a.tasks.edit(null, e.title) },
        Sheets.Row("Clear it", "Already handed in, or not yours", R.drawable.ic_broom, POINTS[6].second) { val k = Calendars.one(e); App.store.hide(k, e.title, d.toString()); a.draw(true); s.say("Cleared.", "Undo") { App.store.unhide(k); a.draw(true) } }))

    // ---- one stretch of sky ----

    private fun band(b: Band, cur: Boolean): View = with(a) {
        val l = looks.getValue(b); val sp = shape.span(b)
        val laid = if (d.isBefore(Engine.currentDay(now))) 1f else if (!live) 0f else ((now - sp.s).toFloat() / (sp.e - sp.s)).coerceIn(0f, 1f)
        val slot = shape.slots.firstOrNull { it.prayer.id == b.id }
        val v = col {
            background = BandTiles(a, l.bg, l.tile, laid); pad(dp(104), dp(15), dp(18), dp(16)); minimumHeight = dp(136)
            if (slot != null) prayer(slot, l) else put(col { put(label(t("Morning {0}", Engine.bare(shape.sunrise)), 19f, l.fg, BOLD)); put(label("Sunrise", 14f, l.soft), 1) })
            if (cur) { val t = label("", 29f, l.fg, BOLD) { setLineSpacing(0f, .98f) }; put(t, 10); count(t) }
            if (live) Ink(l.bg, l.bg, l.fg, l.soft, l.line, l.line, l.fg, l.bg, l.fg).let { i -> if (cur && App.prefs.shows("duas")) a.duas.now(this, i); if (App.prefs.shows("khutbah")) a.khutbah.now(this, b, cur, i) }
            val rows = ArrayList<Pair<Long, () -> View>>()
            for (e in plan.entries) if (shape.band(e.s.coerceAtLeast(sp.s.takeIf { b == Band.FAJR } ?: e.s)) == b) entry(e, l)?.let { rows += e.s to it }
            val shown = plan.entries.mapNotNull { it.item }.toSet()
            val sunnahs = sunnahsOn()
            sunnahRows().filter { it.band == b && it.id !in shown }.forEach { x -> rows += x.at to { sunnah(x, l) } }
            if (d.isEqual(Engine.currentDay(now)) || !live) plan.suggestions.filter { shape.band(it.s) == b && !(Engine.resting && it.item.id == "duha") }.forEach { g -> rows += g.s to { suggestion(g, l) } }
            if (sunnahs && App.prefs.shows("sunnah") && b == Band.MORNING) Prophetic.rests(shape).forEach { (t, s) -> rows += t to { label(s, 13.5f, l.soft) { pad(0, dp(2), 0, dp(2)) } } }
            rows.sortedBy { it.first }.forEachIndexed { i, (_, f) -> put(f(), if (i == 0) 11 else 8) }
            val line = if (sunnahs && App.prefs.shows("sunnah")) Prophetic.line(b, shape) else ""
            if (line.isNotEmpty()) { put(View(a).apply { setBackgroundColor(l.line) }, 12, FILL, dp(1)); put(label(line, 14.5f, l.fg), 8) }
            if (cur && Levelled.wudu && !Engine.resting) put(wudu(l), 4)
        }
        page.put(v); v
    }

    // sunnah prayers stay off the day while someone isn't praying
    private fun sunnahsOn() = App.prefs.sunnahOn && !(Engine.resting && !d.isBefore(Engine.currentDay(now)))

    fun sunnahRows(): List<Sunnah> = if (!sunnahsOn()) emptyList() else
        Prophetic.rows(shape, App.prefs.fridayOn && App.prefs.shows("friday"), App.prefs.backHome == d.toString()).filter { App.prefs.shows(DayLevels.row(it.id)) && (it.id != "s-sit" || App.prefs.adhkar != "none") }

    /** Friday's two readings, then the day's sunnahs under the name of their time, for the day that starts from the five prayers. */
    fun extras(): List<View> {
        val l = plain()
        val friday = plan.entries.filter { it.item == "kahf" || it.item == "salawat" }.mapNotNull { entry(it, l) }.map { it() }
        return friday + sunnahRows().groupBy { it.band }.toSortedMap().flatMap { (b, all) ->
            listOf(a.small(b.label, Night).apply { isAccessibilityHeading = true; setPadding(0, a.dp(8), 0, 0) }) + all.map { sunnah(it, l) }
        }
    }

    /** What is counted down to: the iqamah of a prayer that is in and not logged, or else the next adhan. */
    class Next(val what: String, val at: Long, /** The prayer whose iqamah it is, when it is one. */ val waiting: Slot?, val slot: Slot)

    fun next(): Next {
        val next = Engine.around(now).first { it.adhan > now }; val iq = shape.slots.firstOrNull { x -> x.adhan <= now && x.iqamahs.any { it > now } && App.store.prayers(d.toString())[x.key]?.doneAt == null }
        val n = App.now()
        iq?.let { x -> x.iqamahs.firstOrNull { it > n }?.let { return Next(if (x.jumuah) "Khutbah" else "Iqamah", it, x, x) } }
        return Next(next.label, next.adhan, null, next)
    }

    /** How long until [at], to the minute. */
    fun left(at: Long, n: Long = App.now()): String = ((at - n) / 1000).toInt().let { if (it < 60) "under a minute" else Reports.dur(it) }

    /** What comes next, big enough to read from across the desk. */
    fun count(t: android.widget.TextView) {
        val x = next()
        a.each = {
            val n = App.now()
            if (n >= x.at) a.draw(true) else t.text = t("{0} in {1}", x.what, left(x.at, n))
        }
    }

    private fun rec(x: Slot) = App.store.prayers(x.date.toString())[x.key] ?: Rec()

    fun state(x: Slot): String {
        val r = rec(x); val moved = plan.entries.firstOrNull { it.kind == Block.PRAYER && it.slot?.key == x.key }?.note ?: ""
        return when {
            r.how == "mosque" -> "At the masjid"; r.how == "home" -> "Prayed"; r.how == "late" -> "Prayed late"; r.how == "missed" -> "Missed. Pray it when you can"; r.how == Engine.EXCUSED -> "Not praying these days"
            r.arrivedAt != null -> "You’re there"
            Engine.resting && x.ends > now -> "Not praying these days"
            live && x.adhan < App.prefs.startedAt -> "Before you started here"
            r.plan == Plan.LATER -> "Joining it with the next one"
            x.jumuah && r.iqamah == null && x.iqamahs.isNotEmpty() -> x.iqamahs.joinToString(t(" or ")) { Engine.hm(it) }
            r.plan == Plan.HOME || x.iqamahs.isEmpty() -> if (moved.isNotEmpty()) moved else if (live && now > x.adhan && now < x.ends) t("Until {0}", Engine.hm(x.ends)) else "At home"
            else -> (if (x.estimated) t("Iqamah about ") else t("Iqamah ")) + Engine.hm(r.iqamah ?: x.iqamahs[0]) + if (moved.isNotEmpty()) t(". {0}", t("Pray {0}", moved.replaceFirstChar { it.lowercase(Words.lang.locale) }).replaceFirstChar { it.uppercase(Words.lang.locale) }) else ""
        }
    }

    private fun LinearLayout.prayer(x: Slot, l: Look) {
        put(a.row {
            isClickable = true; isFocusable = true; background = press(l.fg); contentDescription = t("{0}, {1}. {2}", x.label, Engine.hm(x.adhan), state(x)); setOnClickListener { prayerSheet(x) }
            put(a.col { put(a.label(t("{0} {1}", x.label, Engine.bare(x.adhan)), 19f, l.fg, BOLD)); put(a.label(state(x), 14f, l.soft), 1) }, 0, 0, WRAP, 1f)
            put(KhattView(a, if (x.jumuah) "jumuah" else x.prayer.id, l.fg, 52, 96), 8, WRAP)
        })
    }

    /** Fixing how a prayer was logged, and what goes with it. */
    fun prayerSheet(x: Slot) {
        val r = rec(x); val begun = x.adhan <= App.now(); val name = x.label
        fun set(how: String?, said: String) { val was = rec(x); Engine.fix(x, how); a.draw(true); s.say(said, "Undo") { App.store.putPrayer(x.key, was); GuardService.poke(); a.draw(true) } }
        s.list(t("{0}, {1}", name, Say.short(x.date)), if (begun) Say.stop(state(x)) else t("Adhan at {0}. {1}.", Engine.hm(x.adhan), state(x)), listOfNotNull(
            if (begun && r.how != "mosque") Sheets.Row("I prayed it at the masjid", "", R.drawable.ic_prayers, POINTS[2].second) { set("mosque", t("{0} at the masjid.", name)) } else null,
            if (begun && r.how != "home") Sheets.Row("I prayed it at home", "You’re saying this before Allah", R.drawable.ic_check, POINTS[3].second) { set("home", t("{0}, prayed.", name)) } else null,
            if (begun && r.how != "missed" && App.now() > x.ends) Sheets.Row("I missed it", "No shame in writing it down", R.drawable.ic_pen, POINTS[5].second) { set("missed", "Written down. Make it up when you can.") } else null,
            if (r.doneAt != null) Sheets.Row("I haven’t prayed it yet", "Takes the log off", R.drawable.ic_broom, POINTS[6].second) { set(null, "Taken off.") } else null,
            a.masjidPage.skipRow(x),
            if (OtherMasjid.may(x)) Sheets.Row("I’m already at a masjid", "One you haven’t saved", R.drawable.ic_prayers, POINTS[2].second) { a.startActivity(android.content.Intent(a, ElsewhereActivity::class.java).putExtra(ElsewhereActivity.KEY, x.key)) } else null,
            if (OtherMasjid.taken(x)) Sheets.Row("I’m not there after all", "Takes back that you’re at a masjid", R.drawable.ic_broom, POINTS[6].second) { OtherMasjid.undo(); a.draw(true) } else null,
            recitedRow(a, x),
            if (App.prefs.adhkar == "zawiya" && App.prefs.shows("adhkar")) Sheets.Row("Adhkar after it", if (x.prayer.id == "fajr" || x.prayer.id == "maghrib") "Longer after this one" else "About 5 minutes", R.drawable.ic_adhkar, POINTS[0].second) { a.open("adhkar after ${x.prayer.id}") } else null,
            if (Engine.makeUpsOn()) Sheets.Row(t("I prayed one make up {0} too", name), t("{0} left", left(x)), R.drawable.ic_add, POINTS[7].second) { Engine.madeUp(x.prayer); a.draw(true); s.say(t("One less. {0} left.", left(x)), "Undo") { Engine.giveBack(x.prayer); a.draw(true) } } else null))
    }

    private fun left(x: Slot) = Say.number(Engine.owed()[x.prayer] ?: 0)

    /** For rows that sit on the page itself and not on a band of sky, so they take the page’s colors. */
    private fun plain() = Look(Night.bg, Night.panel, Night.text, Night.line)

    /** The wudu row, for the day that is only the prayers. */
    fun wuduRow(): View = wudu(plain())

    private fun wudu(l: Look) = tick(App.prefs.wudu, "Wudu", if (App.prefs.wudu) t("Since {0}", Engine.hm(App.prefs.wuduAt)) else "Tap when you have it", l, true) { App.prefs.wudu = !App.prefs.wudu; App.prefs.wuduAt = App.now(); a.draw(true) }

    // ---- what's in it ----

    /** [text] opens more about it, the mark on the left changes it. */
    private fun tick(on: Boolean, t: String, sub: String, l: Look, round: Boolean = false, text: (() -> Unit)? = null, set: () -> Unit): View = a.row {
        minimumHeight = a.dp(48)
        put(TickView(a, l.fg, l.fg, on, round, mark = l.bg).apply { contentDescription = tr(t); setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); set() } }, 0, a.dp(48), a.dp(48)); (getChildAt(0).layoutParams as LinearLayout.LayoutParams).marginStart = -a.dp(10)
        put(a.col { put(a.label(t, 15.5f, l.fg, MEDIUM)); if (sub.isNotEmpty()) put(a.label(sub, 13.5f, l.soft), 1); if (text != null) { isClickable = true; isFocusable = true; background = press(l.fg); setOnClickListener { text() } } }, 4, 0, WRAP, 1f)
    }

    private fun keep(id: String, how: String? = "done") { Engine.keep(d, id, if (id in kept) null else how); a.draw(true) }

    private fun sunnah(x: Sunnah, l: Look) = tick(x.id in kept, x.title, x.sub, l, text = { about(x) }) { mark(x.id) }

    /** A sunnah’s own circle. Fasting can be said for a day that isn’t here, and moves the night before it. */
    fun mark(id: String) {
        if (!d.isAfter(Engine.currentDay())) { keep(id); if (id == "fast") Beat() } else if (id == "fast") { keep(id); Beat() } else s.say("That day isn’t here yet.")
    }

    /** The circle beside something on the day. [added] is what they put there from a suggestion. */
    fun markEntry(item: String?, added: Long?) { if (item != null) { Engine.keep(d, item, "done"); added?.let(App.store::finishAdded) }; a.draw(true) }
    @Suppress("FunctionName") private fun Beat() { Engine.tripsChanged(); com.samisalah.zawiya.guard.Beat.schedule(a) }

    private val say = mapOf("s-fajr2" to "Two before Fajr", "s-sit" to "Sitting until sunrise", "s-ghusl" to "Ghusl", "duha" to "Duha", "qaylulah" to "Midday rest", "s-dhuhr" to "The twelve rakat", "s-maghrib2" to "The twelve rakat", "s-isha2" to "The twelve rakat",
        "taraweeh" to "Standing its nights", "witr" to "Ending with witr", "night" to "The last third", "s-jumuah" to "The best day", "home2" to "Coming home")
    private fun about(x: Sunnah) = s.show {
        val y: Saying? = Texts.behind.flatMap { it.second }.firstOrNull { it.first == (say[x.id] ?: when { x.why == "Day of Arafah" -> "Arafah"; "Ashura" in x.why -> "Ashura"; "white" in x.why -> "The white days"; else -> "Mondays and Thursdays" }) }?.second
        put(a.title(x.title, Night, 22f), 18); put(a.body(t("{0}{1}{2}", x.sub, if (x.sub.isNotEmpty()) ". " else "", t(if (x.id == "witr") "Most scholars hold that it’s a confirmed sunnah, and the Hanafi school holds that it’s required." else "Optional, always.")), Night), 6)
        if (y != null) put(a.col { saying(y, Night) }, 20)
        put(a.small(t("Source for this one: {0}", Say.cite(x.cite)), Night), 14)
        if (x.id == "night" || x.id == "fast") put(a.button(t("Set an alarm for {0}", Engine.hm(if (x.id == "night") shape.lastThird else shape.slots[0].adhan - 50 * MIN)), Night, false) { s.close(); alarm(if (x.id == "night") shape.lastThird else shape.slots[0].adhan - 50 * MIN, x.title) }, 18)
        put(a.button("Close", Night, false) { s.close() }, 14)
    }

    private fun alarm(t: Long, what: String) {
        val h = java.time.Instant.ofEpochMilli(t).atZone(Engine.zone)
        try { a.startActivity(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h.hour).putExtra(AlarmClock.EXTRA_MINUTES, h.minute).putExtra(AlarmClock.EXTRA_MESSAGE, what)) } catch (e: Exception) { s.say("No clock app could take that.") }
    }

    private fun line(t: String, r: String, l: Look, tap: (() -> Unit)? = null): View = a.row {
        minimumHeight = a.dp(if (tap == null) 30 else 44); put(a.label(t, 15.5f, l.fg), 0, 0, WRAP, 1f); put(a.label(r, 15f, l.soft), 10, WRAP)
        if (tap != null) { isClickable = true; isFocusable = true; background = press(l.fg); setOnClickListener { tap() } }
    }

    private fun entry(e: Entry, l: Look): (() -> View)? {
        val t = Engine.hm(e.s); val gone = live && e.e <= now; val on = live && now >= e.s && now < e.e
        return when (e.kind) {
            Block.PRAYER -> null
            Block.REST -> null
            Block.TASK -> { { task(e.task!!, t("{0}, {1}{2}", if (e.task!!.doing) t("Started {0}", if (e.task!!.began > 0) Engine.hm(e.task!!.began) else "already") else if (on) "Now" else t, Reports.dur(((e.e - e.s) / 1000).toInt()), due(e.task!!)), e, l) } }
            Block.EVENT -> { { event(e, l, gone, on) } }
            Block.ADDED -> { { tick(e.item in kept, e.title, t, l) { markEntry(e.item, e.added) } } }
            Block.ROUTINE -> when {
                (e.title == "Wind down" || e.title == "Sleep") && !App.prefs.shows("sleep") -> null
                e.item != null && !(gone && e.item !in kept && e.title == "Wind down") -> { { tick(e.item in kept, if (e.title == "Wind down") "Bedtime adhkar" else e.title, t, l, text = { room(e.item!!) }) { keep(e.item!!) } } }
                gone && e.title != "Sleep" -> null
                e.title == "Sleep" -> { { line(t("Asleep, then {0}", t(e.note).replaceFirstChar { it.lowercase(Words.lang.locale) }), t, l) { alarm(shape.nextWake, if (shape.kind.fastsNext) "Suhoor" else "Fajr") } } }
                e.trip != null || e.place.isNotEmpty() -> { { line(e.title, t, l) } }
                "Eid" in e.title || "Suhoor" in e.title || "Iftar" in e.title || "Taraweeh" in e.title -> { { line(e.title, t, l) { food(e.title, e.note) } } }
                else -> { { line(e.title, t, l) } }
            }
        }
    }

    private fun food(t: String, note: String) = s.show {
        put(a.title(t, Night, 22f), 18); if (note.isNotEmpty()) put(a.body(note, Night), 6)
        if ("Iftar" in t) { put(a.col { saying(Texts.iftar, Night) }, 20); put(a.col { saying(Texts.fed, Night) }, 20) } else if ("Suhoor" in t) put(a.col { saying(Texts.behind.first { it.first == "Fasting" }.second.first { it.first == "Suhoor" }.second, Night) }, 20)
        else if ("Taraweeh" in t) put(a.col { saying(Texts.behind.first { it.first == "Ramadan" }.second.first { it.first == "Standing its nights" }.second, Night) }, 20)
        put(a.button("Close", Night, false) { s.close() }, 18)
    }

    fun room(item: String) = when (item) { "adhkar-am" -> a.open("adhkar morning"); "adhkar-pm" -> a.open("adhkar sleep"); "tilawah", "hifz", "murajaah" -> a.open("quran"); else -> a.open("library") }

    private fun due(t: Task): String = when (val n = t.daysLeft(d)) { null -> ""; 0L -> t(", due today"); 1L -> t(", due tomorrow"); else -> if (n < 0) t(", was due {0}", Say.short(t.due!!)) else if (n < 7) t(", due {0}", Say.weekday(t.due!!.dayOfWeek)) else t(", due {0}", Say.short(t.due!!)) }

    private fun task(t: Task, sub: String, e: Entry?, l: Look?): View = with(a) { row {
        background = box(if (l == null) Night.panel else WHITE, 0, 16); pad(dp(16), dp(8), dp(4), dp(8)); isClickable = true; isFocusable = true; contentDescription = t("{0}. {1}", t.title, sub); setOnClickListener { tasks.open(e, t) }
        val fg = if (l == null) Night.text else INK
        put(col { put(label(t.title, 16f, fg, MEDIUM)); put(label(sub, 14f, if (t.doing) (if (l == null) Night.gold else 0xFFB5452A.toInt()) else if (l == null) Night.soft else 0xFF3D4B5C.toInt(), if (t.doing) MEDIUM else TEXT), 1) }, 0, 0, WRAP, 1f)
        put(TickView(a, if (l == null) Night.gold else INK, if (l == null) Night.edge else 0xFF3D4B5C.toInt(), false, true).apply { contentDescription = t("Done: {0}", t.title); setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); tasks.tick(t) } }, 4, dp(52), dp(52))
    } }

    private fun event(e: Entry, l: Look, gone: Boolean, on: Boolean): View = with(a) { col {
        val night = l.bg == ISHA  // on the Isha band a class needs its own lighter card
        background = box(if (night) 0xFF39427C.toInt() else INK, 0, 16); pad(dp(16), dp(11), dp(16), dp(12)); alpha = if (gone) .62f else 1f; isClickable = true; isFocusable = true
        setOnClickListener { if (e.trip != null) trip(e) else tasks.event(e) }
        val went = e.trip?.let { App.store.went(d.toString())[it] }
        put(label(e.title, 16f, WHITE, BOLD))
        val line = (if (on) t("Now, until {0}", Engine.hm(e.e)) else t("{0} to {1}", Engine.bare(e.s), Engine.hm(e.e))) + (if (e.place.isNotEmpty() && e.place != e.title) t(", {0}", e.place) else "") + when { went == "there" -> t(". You went"); went == "skipped" -> t(". Skipped"); e.trip != null && gone -> t(". Didn’t happen"); else -> "" }
        put(label(line, 14f, 0xFFC9D1EE.toInt()), 2); contentDescription = t("{0}. {1}", e.title, line) + if (e.note.isEmpty()) "" else t(". {0}", e.note)
        if (e.note.isNotEmpty()) put(label(Say.stop(t(e.note)), 14f, 0xFFFFD98A.toInt()), 4)
    } }

    private fun trip(e: Entry) {
        val w = App.prefs.lockIns.firstOrNull { e.trip!!.endsWith("/${it.id}") } ?: return; val due = Engine.dues().firstOrNull { it.key == e.trip }
        s.list(e.title, t("{0} to {1}. {2}", Engine.hm(e.s), Engine.hm(e.e), e.note), listOfNotNull(
            if (live) Sheets.Row("Later today", "The next open time, clear of every prayer", R.drawable.ic_clock, POINTS[4].second) { val t = Engine.tripLater(e.trip!!); a.draw(true); s.say(if (t == null) "There’s no open time left today." else t("Moved to {0}.", Engine.hm(t))) } else null,
            if (live && due != null) Sheets.Row("I went", "", R.drawable.ic_check, POINTS[3].second) { Engine.went(due, "there"); a.draw(true) } else null,
            if (live && due != null && now < e.s - w.goMin * MIN) Sheets.Row("Skip it today", "", R.drawable.ic_broom, POINTS[6].second) { Engine.went(due, "skipped"); a.draw(true) } else null,
            Sheets.Row("Change this lock-in", "Days, time, place", R.drawable.ic_pen, POINTS[0].second) { a.places.lockIn(w) }))
    }

    /** What it is and where it's from, or why it's being offered again. */
    private fun more(g: Suggestion): String {
        val today = Engine.revise(d)
        if (g.item.id == "murajaah" && today.isNotEmpty()) return Say.stop(com.samisalah.zawiya.core.Juz.label(today))
        val i = Library.get(g.item.id) ?: return g.why
        return if (App.prefs.minimums.any { it.id == i.id }) g.why else t("{0} {1}.", i.about, Say.cite(i.cite))
    }

    private fun suggestion(g: Suggestion, l: Look): View = with(a) { col {
        background = box(Color.TRANSPARENT, l.line, 16); pad(dp(14), dp(10), dp(14), dp(6))
        put(label(g.item.title, 15.5f, l.fg, MEDIUM)); put(label(t("{0}, {1}. {2}", Engine.hm(g.s), Reports.dur(((g.e - g.s) / 1000).toInt()), more(g)), 13.5f, l.soft), 1)
        put(row { put(link("Add it", l.let { Ink(it.bg, it.bg, it.fg, it.soft, it.line, it.line, it.fg, it.bg, it.fg) }) { App.store.addToDay(d.toString(), g.item.id, g.item.title, g.s, g.e); draw(true) }, 0, WRAP); put(link("Not today", Ink(l.bg, l.bg, l.soft, l.soft, l.line, l.line, l.fg, l.bg, l.fg)) { App.store.close(d.toString(), g.item.id); draw(true) }, 24, WRAP) }, 2)
    } }

    // ---- under the day ----

    private fun after(today: LocalDate): Unit = with(a) {
        val box = col { pad(dp(20), dp(8), dp(20), dp(8)) }
        val on = plan.entries.mapNotNull { it.task?.id }.toSet()
        val wait = (if (live) plan.waiting else emptyList()).filter { it.id !in on }.distinctBy { it.id }
        fun h(t: String, sub: String = "") { box.put(label(t, 18f, Night.text, BOLD), 24); if (sub.isNotEmpty()) box.put(label(sub, 14f, Night.soft), 3) }
        if (!live) {
            val due = App.store.tasks().filter { it.due == d && it.id !in on }
            if (due.isNotEmpty()) { h("Due this day"); due.forEach { box.put(task(it, Reports.dur(it.estimate() * 60), null, null), 10) } }
        }
        if (wait.isNotEmpty()) { h("Not on today", "Each one moves up when there’s room."); wait.take(12).forEach { box.put(task(it, Reports.dur(it.estimate() * 60) + due(it), null, null), 10) }; if (wait.size > 12) box.put(label(t("And {0} more", wait.size - 12), 14f, Night.soft), 10) }
        val done = App.store.finished(d.toString()); val cleared = App.store.cleared(d.toString())
        fun past(id: String, t: String, sub: String) = box.put(row { minimumHeight = dp(48); put(col { put(label(t, 15.5f, Night.text)); if (sub.isNotEmpty()) put(label(sub, 13.5f, Night.soft)) }, 0, 0, WRAP, 1f); put(link("Put back", Night) { App.store.unfinishTask(id); draw(true) }, 12, WRAP) })
        if (done.isNotEmpty()) { h("Done"); done.forEach { (id, t) -> past(id, t, "") } }
        if (cleared.isNotEmpty()) { h("Cleared"); cleared.forEach { (id, t, w) -> past(id, t, when (w) { Why.BEFORE -> "Already done"; Why.UNREAL -> "Not real"; else -> "Not needed" }) } }
        if (live && App.store.tasks().isEmpty() && !Calendars.any(a)) {
            h("Fill your day", "Add what you need to do, or bring in your calendars. Zawiya fits it all around the prayers.")
            box.put(button("Add something", Night, true) { tasks.add() }, 14)
        }
        if (box.childCount > 0) page.put(box)
    }
}
