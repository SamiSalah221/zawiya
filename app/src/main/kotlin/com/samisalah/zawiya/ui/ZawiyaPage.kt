package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Behind
import com.samisalah.zawiya.core.Hearts
import com.samisalah.zawiya.core.Hijri
import com.samisalah.zawiya.core.Item
import com.samisalah.zawiya.core.Juz
import com.samisalah.zawiya.core.Khatmah
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.Mushaf
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Prophetic
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Seg
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Engine
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** The corner itself: what he keeps between him and Allah, one room each. */
internal class ZawiyaPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private val today: LocalDate get() = Engine.currentDay()
    private val adhkar = AdhkarPage(a)
    private val stand = StandPage(a)
    private val learn = LearnPage(a)
    private fun c(i: Int) = POINTS[i].second
    private val whole = Say

    // ---- the front ----

    fun draw(): Unit = with(a) {
        val d = today; val shape = Engine.shape(d)
        page.put(row {
            put(col {
                put(label("Your corner", 15f, ink.soft)); put(label(shape.kind.hijri?.label ?: "", 19f, ink.text, BOLD), 1)
            }, 0, 0, WRAP, 1f)
            put(KhattView(this@with, "zawiya", ink.gold, 66, 190).apply { contentDescription = "Zawiya"; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES }, 12, WRAP)
        })
        val p = App.prefs
        // without a place there are no prayer times to go by
        step().takeIf { p.placed }?.let { (t, sub, icon, go) ->
            page.put(row {
                background = box(ink.panel, 0, 22); pad(dp(16), dp(14), dp(16), dp(14)); isClickable = true; isFocusable = true; contentDescription = t("Now: {0}. {1}", t, sub); setOnClickListener { go() }
                put(DoorIcon(this@with, icon, ink.gold, INK, 48), 0, WRAP)
                put(col { put(label("For now", 13.5f, ink.gold, MEDIUM)); put(label(t, 18f, ink.text, BOLD), 1); if (sub.isNotEmpty()) put(label(sub, 14.5f, ink.soft), 1) }, 14, 0, WRAP, 1f)
                put(icon(R.drawable.ic_next, ink.soft, 20), 8, dp(20), dp(20))
            }, 20)
        }
        fun door(n: String, icon: Int, color: Long, dark: Boolean, room: String) = Arcade.Door(n, icon, color.toInt(), dark, room) { open(room) }
        if (App.prefs.level == 1) page.put(guideRow(this), 16)
        page.put(Arcade(this, listOf<Arcade.Door>(
            door("Prayers", R.drawable.ic_prayers, 0xFF6C82C4, false, "prayers"), door("Quran", R.drawable.ic_quran, 0xFFBFDDED, true, "quran"),
            door("Adhkar", R.drawable.ic_adhkar, 0xFF2F7FB5, false, "adhkar"), door("Habits", R.drawable.ic_check, 0xFFF2BC55, true, "habits"),
            door("Library", R.drawable.ic_library, 0xFFE57B52, true, "library"), door("Look back", R.drawable.ic_pen, 0xFFB8577A, false, "back"),
            door("Nights", R.drawable.ic_moon, 0xFF39427C, false, "nights"), door("Add-ons", R.drawable.ic_add, 0xFFFFD98A, true, "addons")
        ).filter { behind[it.name]?.let(p::shows) != false }), 26)
        // the pages that have no arch of their own
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            if (Behind.shelves.any(::inView)) line("shelves", R.drawable.ic_library, "Library shelves") { open("shelves") }
            if (Behind.tree.any(::inView)) line("tree", R.drawable.ic_adhkar, "The tree") { open("tree") }
            if (Behind.fountain.any(::inView)) line("fountain", R.drawable.ic_prayers, "Fountain") { open("fountain") }
            line("recited", R.drawable.ic_quran, "What he recited") { open("recited") }
        }, 22)
        if (p.shows("duas")) duas.front()
        if (p.shows("nights")) {
            section("Last two weeks", top = 24)
            page.put(NightsView(this, Engine.nights(14), 7).apply { isClickable = true; isFocusable = true; setOnClickListener { open("nights") } }, 12)
        }
        val q = Texts.daily[Math.floorMod(d.toEpochDay(), Texts.daily.size.toLong()).toInt()]
        page.put(View(this).apply { setBackgroundColor(ink.line) }, 28, FILL, dp(1))
        page.put(col { saying(q, ink) }, 22)
        levels.moreRow()
    }

    /** The part of Zawiya behind each door that a level can leave out. */
    private val behind = mapOf("Quran" to "quran", "Adhkar" to "adhkar", "Habits" to "habits", "Library" to "library", "Look back" to "lookback", "Nights" to "nights")

    private data class Step(val title: String, val sub: String, val icon: Int, val go: () -> Unit)

    /** One thing that fits this hour. Never more than one. */
    private fun step(): Step? {
        val now = App.now(); val d = today; val sh = Engine.shape(d); val kept = App.store.kept(d.toString()); val x = sh.slots
        val p = App.prefs; val mine = p.adhkar == "zawiya" && p.shows("adhkar"); val (read, goal) = Engine.pagesToday(d)
        fun adhkar(id: String, t: String, sub: String) = Step(t, sub, R.drawable.ic_adhkar) { a.open("adhkar $id") }
        val quran = if (p.shows("quran") && read < goal) Step(t("{0} of Quran", Reports.plural(goal - read, "page")), (App.prefs.quran("page").toIntOrNull() ?: 0).let { if (it == 0) "Set the page you’re on first" else t("From page {0}", it) }, R.drawable.ic_quran) { a.open("quran") } else null
        val owed = App.store.kept(d.minusDays(1).toString()).let { k -> App.prefs.minimums.firstOrNull { p.shows("habits") && App.prefs.minimumsFrom.isNotEmpty() && App.prefs.minimumsFrom <= d.minusDays(1).toString() && !it.friday && it.id !in Engine.off() && it.id !in k } }
        val after = if (mine && p.shows("after")) AfterPrayer.waiting(now)?.slot?.prayer else null
        return when {
            after != null -> adhkar("after ${after.id}", t("Adhkar after {0}", after.label), if (AfterPrayer.long(after.id)) "Longer than after the other prayers" else "About 5 minutes")
            p.shows("sleep") && Engine.windingDown(now) -> if (mine && "adhkar-pm" !in kept) adhkar("sleep", "Before sleep", t("A few minutes, then bed by {0}", Engine.hm(sh.bed))) else if (p.shows("lookback") && App.store.reflection(d.toString()).isEmpty()) Step("Look back on the day", "A line or two is plenty", R.drawable.ic_pen) { a.open("back") } else null
            now in x[0].adhan until sh.duha.s && mine && "adhkar-am" !in kept -> adhkar("morning", "Morning adhkar", t("He stayed until sunrise, {0}", Engine.hm(sh.sunrise)))
            now >= x[2].adhan && now < x[3].adhan && mine && "dua-asr" !in kept -> adhkar("evening", "Evening adhkar", t("Until Maghrib, {0}", Engine.hm(x[3].adhan)))
            sh.friday && App.prefs.fridayOn && p.shows("friday") && "kahf" !in kept && now < x[3].adhan -> Step("Surat al-Kahf", "For Friday, before Maghrib", R.drawable.ic_quran) { a.open("habits") }
            quran != null -> quran
            owed != null -> Step(t("Yesterday’s {0}", t(owed.title).replaceFirstChar { it.lowercase(Words.lang.locale) }), "You can still make it up", R.drawable.ic_check) { a.open("habits") }
            else -> null
        }
    }

    // ---- the rooms ----

    /** The page that is only Days without prayer. */
    fun restOnly() { with(a) { head("Days without prayer"); women() } }

    fun room(name: String): Boolean {
        val part = name.substringAfter(' ', "")
        when (name.substringBefore(' ')) {
            "prayers" -> prayers(); "qibla" -> qibla(); "quran" -> quran(); "hearts" -> hearts(); "revise" -> revise(); "adhkar" -> if (part.isEmpty()) adhkar.all() else if (!adhkar.room(part)) return false
            "habits" -> habits(); "library" -> if (part.isEmpty()) library() else Texts.behind.firstOrNull { it.first == part }?.let(::shelf) ?: return false
            "back" -> back(); "nights" -> nights(); "addons" -> addons(); "makeups" -> makeUps(); "clean" -> a.tasks.cleanRoom(page); "lock-ins" -> a.places.room(); "stand" -> stand.draw()
            "rest" -> restOnly(); "recited" -> return RecitedPage(a).room(part); "learn" -> return learn.room(part); "guide" -> return GuidePage(a).room(part); "duas" -> a.duas.room(); "khutbah" -> a.khutbah.room(); "dhikr" -> if (part.isEmpty()) a.moments.all() else if (!adhkar.one(part)) return false
            else -> return false
        }
        return true
    }

    // ---- prayers ----

    private var looking: LocalDate? = null
    private fun prayers(): Unit = with(a) {
        val now = App.now(); val d = looking?.takeIf { !it.isAfter(today) } ?: today; val first = Engine.date(App.prefs.startedAt)
        head("Prayers"); dayPage.look(d)
        page.put(row {
            put(label(if (d == today) "Today" else Say.long(d), 18f, ink.text, BOLD), 0, 0, WRAP, 1f)
            fun arrow(i: Int, what: String, on: Boolean, to: LocalDate) = put(row { gravity = Gravity.CENTER; contentDescription = t(what); alpha = if (on) 1f else .3f; if (on) { isClickable = true; isFocusable = true; background = press(); setOnClickListener { looking = to; draw(true) } }; put(icon(i, ink.text, 20), 0, dp(20), dp(20)) }, 0, dp(48), dp(48))
            arrow(R.drawable.ic_back, "Day before", d.isAfter(first), d.minusDays(1)); arrow(R.drawable.ic_next, "Day after", d.isBefore(today), d.plusDays(1))
        }, 14)
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            Engine.slots(d).forEachIndexed { i, x ->
                if (i > 0) put(rule(ink), 0, FILL, dp(1))
                put(item(t("{0} {1}", x.label, Engine.hm(x.adhan)), dayPage.state(x), ink, KhattView(this@with, if (x.jumuah) "jumuah" else x.prayer.id, if (x.adhan <= now) ink.gold else ink.edge, 38, 58, true)) { dayPage.prayerSheet(x) })
            }
        }, 10)
        page.put(small("Tap one to fix how it was logged.", ink), 8)
        val n = Prophetic.twelve(App.store.kept(d.toString()).keys)
        if (App.prefs.sunnahOn && App.prefs.shows("sunnah") && !Engine.resting) page.put(item(t("{0} of {1} sunnah rakat", n, Prophetic.TWELVE), if (n == Prophetic.TWELVE) "A house in Paradise is promised for these twelve" else "Tick them on the day, beside each prayer", ink, DoorIcon(this, R.drawable.ic_prayers, c(3), INK, 44)) { s.show { put(title("The twelve rakat", ink, 22f), 18); put(col { saying(Texts.behind.flatMap { it.second }.first { it.first == "The twelve rakat" }.second, ink) }, 16); put(button("Close", ink, false) { s.close() }, 20) } }, 18)
        page.put(item("Qibla", "Point the phone and turn", ink, DoorIcon(this, R.drawable.ic_kaaba, c(4), INK, 44)) { open("qibla") }.apply { tag = "qibla" }, 2)
        page.put(item("Prayer times and your masjid", if (App.prefs.masajid.isEmpty()) "No masjid saved yet" else App.prefs.masajid[0].name, ink, DoorIcon(this, R.drawable.ic_clock, c(0), INK, 44)) { open("masjid") }.apply { tag = "masjid" }, 2)
        if (Engine.makeUpsOn()) page.put(item("Make ups", t("{0} left", whole.number(Engine.owed().values.sum())), ink, DoorIcon(this, R.drawable.ic_add, c(7), INK, 44)) { open("makeups") }.apply { tag = "makeups" }, 2)
    }

    private fun qibla(): Unit = with(a) {
        val p = App.prefs; val b = Qibla.bearing(p.lat, p.lng)
        head("Qibla", "Lay the phone flat, away from metal, and turn until the Kaaba is at the top.")
        val v = QiblaView(this, b, p.lat, p.lng)
        page.put(v, 28)
        page.put(label(t("{0}° from north, clockwise", Math.round(b)), 17f, ink.text, MEDIUM) { gravity = Gravity.CENTER }, 18)
        page.put(small(if (v.works) "If it drifts, move the phone in a figure eight." else "This phone has no compass, so use the angle with one you trust.", ink).apply { gravity = Gravity.CENTER }, 6)
        page.put(button("Use where I am now", ink, false, t("Otherwise it’s from {0}", if (!p.away && p.masajid.isNotEmpty()) p.masajid[0].name else "the last place it knew")) { here { l -> if (l == null) s.say("Couldn’t tell where you are.") else { page.removeView(v); page.addView(QiblaView(this, Qibla.bearing(l.latitude, l.longitude), l.latitude, l.longitude), 2, v.layoutParams); s.say("That’s from right here.") } } }, 24)
    }

    // ---- Quran ----

    private fun quran(): Unit = with(a) {
        head("Quran")
        val p = App.prefs; val at = p.quran("page").toIntOrNull() ?: 0; val d = today; val (read, goal) = Engine.pagesToday(d)
        page.put(card(ink) {
            if (at == 0) { put(label("Where are you?", 20f, ink.text, BOLD)); put(small("Give it the page you’re on, and it keeps your place.", ink), 4); put(button("Set my page", ink, true) { place() }, 14); return@card }
            put(arabic(Mushaf.surah(at), ink.gold, 30f)); put(label(t("Page {0} of {1}{2}", at, Khatmah.PAGES, p.quran("pos").let { if (it.isEmpty()) "" else t(", at {0}", it) }), 17f, ink.text, MEDIUM), 2)
            put(Bar(this@with, at / Khatmah.PAGES.toFloat()), 12, FILL, dp(6))
            val by = runCatching { LocalDate.parse(p.quran("by")) }.getOrNull(); val per = by?.let { Khatmah.perDay(at, d, it) }
            put(label(t("{0} of {1} today", read, Reports.plural(goal, "page")) + when { by == null -> ""; per == null -> t(". That finish date has passed"); else -> t(". Finishes {0}, about {1} after each prayer", Say.short(by), Math.ceil(goal / 5.0).toInt()) }, 15f, ink.soft), 12)
            put(row {
                listOf(-1, 1, 2, 5, 10).forEachIndexed { i, n -> put(label(if (n < 0) "\u22121" else "+$n", 16f, ink.text, MEDIUM) {
                    gravity = Gravity.CENTER; minHeight = dp(48); isClickable = true; isFocusable = true; background = box(0, ink.edge, 24); contentDescription = if (n < 0) t("One page back") else t("Read {0}", Reports.plural(n, "page"))
                    setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); if (Engine.readPages(n)) s.say("You finished the Quran. Alhamdulillah. Back to page 1.") else if (n > 0 && read < goal && read + n >= goal) s.say("That’s today’s pages."); draw(true) }
                }, if (i == 0) 0 else 7, 0, WRAP, 1f) }
            }, 12)
            put(button(t("Open {0}", Apps.mine(this@with, Apps.Tool.QURAN)?.let { x -> appName(this@with, x) } ?: "your Quran app"), ink, true) { val i = Apps.intent(this@with, Apps.Tool.QURAN); if (i == null) { open("apps"); s.say("Say which app is your Quran first.") } else startActivity(i) }, 14)
        }, 22)
        page.put(item("Change my place", "Page, surah and ayah", ink, DoorIcon(this, R.drawable.ic_pen, c(1), INK, 44)) { place() }, 14)
        page.put(item("Finish by a date", p.quran("by").let { x -> if (x.isEmpty()) t("Or keep {0} a day", Reports.plural(goal, "page")) else Say.full(LocalDate.parse(x)) }, ink, DoorIcon(this, R.drawable.ic_calendar, c(4), INK, 44)) { finishBy() }, 2)
        page.put(item("Al-Fatihah and short surahs", "Learn them a line at a time, with the voice", ink, DoorIcon(this, R.drawable.ic_quran, c(5), INK, 44)) { open("learn") }.apply { tag = "learn" }, 2)
        page.put(item("Memorizing", listOf(p.quran("hifz"), p.quran("amount")).filter { it.isNotEmpty() }.joinToString(t(", ")) { t(it) }.ifEmpty { "New ayat after Fajr, the hour teachers kept for it" }, ink, DoorIcon(this, R.drawable.ic_quran, c(3), INK, 44)) { edit("Memorizing", "hifz" to "Where you are, like 67:1", "amount" to "New each day, like 5 lines") }, 2)
        val rev = Engine.revise(d); val held = Juz.carried(p.quran("juz"))
        page.put(item("What you carry", if (rev.isNotEmpty()) t("Today: {0}", Juz.label(rev)) else p.quran("revising").ifEmpty { "Mark what you’ve memorized, and it comes around to revise" }, ink, DoorIcon(this, R.drawable.ic_quran, c(7), INK, 44), if (held > 0) label(t("{0} juz", held), 15f, ink.gold, MEDIUM) else null) { open("revise") }.apply { tag = "revise" }, 2)
        page.put(item("For how you feel", "Surahs to turn to when you’re anxious, grateful or stuck", ink, DoorIcon(this, R.drawable.ic_heart, c(6), WHITE, 44)) { open("hearts") }.apply { tag = "hearts" }, 2)
        page.put(col { saying(Texts.refresh, ink) }, 26)
    }

    /** The thirty juz, and what comes around today. */
    private fun revise(): Unit = with(a) {
        val p = App.prefs; val map = Juz.map(p.quran("juz")); val every = p.quran("every").toIntOrNull() ?: 30; val rev = Engine.revise(today); val held = Juz.carried(map); val done = "murajaah" in App.store.kept(today.toString())
        head("What you carry", "Tap a juz once when you’re working on it, and again when you know it.")
        page.put(JuzView(this, map) { n -> p.setQuran("juz", Juz.turn(map, n)); draw(true) }, 20)
        if (held > 0) page.put(card(ink) {
            put(label("To revise today", 14f, ink.gold, MEDIUM)); put(label(Juz.label(rev), 19f, ink.text, BOLD), 2); put(small(t("{0}. {1} around within {2}.", Reports.plural(rev.size, "page"), if (held == 1) "All of it comes" else t("All {0} juz come", held), Reports.plural(every, "day")), ink), 4)
            put(button(if (done) "Revised today" else "I revised it", ink, !done) { Engine.keep(today, "murajaah", if (done) null else "done"); draw(true) }, 14)
        }, 20)
        section("Everything comes around in"); page.put(pills(listOf(7, 15, 30, 60), every, { Reports.plural(it, "day") }) { p.setQuran("every", "$it"); draw(true) }, 10)
        section("Three kinds of revising", "How hifz schools do it. It’s a method, not a sunnah. The sunnah is to keep refreshing what you know.")
        val new = listOf(p.quran("hifz"), p.quran("amount")).filter { it.isNotEmpty() }.joinToString(t(", ")) { t(it) }
        page.put(item("New, today", new.ifEmpty { "Set where you are" }, ink) { edit("Memorizing", "hifz" to "Where you are, like 67:1", "amount" to "New each day, like 5 lines") }, 8)
        page.put(item("Recent, every day", p.quran("revising").ifEmpty { "The last week of new lines, until they’re firm" }, ink) { edit("Recent", "revising" to "What you repeat every day for now") }, 2)
        page.put(item("Old, in turn", if (held == 0) "Mark a juz above to start" else Juz.label(rev), ink), 2)
        page.put(col { saying(Texts.refresh, ink) }, 24)
    }

    private fun place() = edit("Where are you?", "page" to "Madani page, 1 to 604", "pos" to "Surah and ayah, like 2:142")

    private fun edit(t: String, vararg fields: Pair<String, String>) = s.show {
        put(a.title(t, ink, 22f), 18)
        val v = fields.map { (k, hint) -> put(a.label(hint, 15f, ink.soft, MEDIUM), 16); k to a.field(App.prefs.quran(k), "").apply { contentDescription = t(hint); if (k == "page") inputType = InputType.TYPE_CLASS_NUMBER }.also { put(it, 6) } }
        put(a.button("Save", ink, true) { v.forEach { (k, f) -> val x = f.text.toString().trim(); App.prefs.setQuran(k, if (k == "page") x.toIntOrNull()?.coerceIn(1, Khatmah.PAGES)?.toString() ?: "" else x) }; s.close(); a.draw(true) }, 22)
        put(a.button("Cancel", ink, false) { s.close() }, 10)
    }

    private fun finishBy() {
        val d = today; fun set(x: LocalDate?) { App.prefs.setQuran("by", x?.toString() ?: ""); a.draw(true) }
        val h = Hijri.of(d, App.prefs.hijriShift); val end = (0L..400L).map { d.plusDays(it) }.first { x -> Hijri.of(x, App.prefs.hijriShift).let { it.m == 10 && it.d == 1 } }.minusDays(1)
        val at = App.prefs.quran("page").toIntOrNull() ?: 1; fun pace(x: LocalDate) = Khatmah.perDay(at, d, x)?.let { t("{0} pages a day", String.format(Locale.US, "%.1f", it)) } ?: ""
        s.list("Finish by when?", rows = listOf(
            Sheets.Row(if (h.ramadan) "The end of this Ramadan" else "The end of next Ramadan", pace(end), R.drawable.ic_moon, c(7)) { set(end) }, Sheets.Row("In 30 days", pace(d.plusDays(30)), R.drawable.ic_calendar, c(1)) { set(d.plusDays(30)) }, Sheets.Row("In 3 months", pace(d.plusMonths(3)), R.drawable.ic_calendar, c(3)) { set(d.plusMonths(3)) },
            Sheets.Row("Another date", "", R.drawable.ic_calendar, c(4)) { val x = d.plusDays(60); DatePickerDialog(a, picker(), { _, y, m, n -> set(LocalDate.of(y, m + 1, n)) }, x.year, x.monthValue - 1, x.dayOfMonth).show() },
            Sheets.Row("No date, just steady", "Choose how many pages a day", R.drawable.ic_check, c(0)) { var n = (App.prefs.quran("goal").toIntOrNull() ?: 2)
                s.show { put(a.title("Pages a day", ink, 22f), 18); val b = a.col(); put(b, 14); fun fill() { b.removeAllViews(); b.put(a.stepper("pages a day", "$n", ink, if (n > 1) ({ n--; fill() }) else null) { n++; fill() }) }; fill(); put(a.button("Save", ink, true) { App.prefs.setQuran("goal", "$n"); s.close(); set(null) }, 20) } }))
    }

    private fun hearts(): Unit = with(a) {
        head("For how you feel", "Tap what’s closest. Links that come from the text itself or an authentic report come first, and popular habits are marked as that.")
        Hearts.all.chunked(if (big > 1.4f) 1 else 2).forEachIndexed { i, two -> page.put(row { two.forEachIndexed { k, (f, turns) -> put(label(f, 17f, ink.text, MEDIUM) {
            gravity = Gravity.CENTER; minHeight = dp(64); background = box(ink.panel, 0, 20); isClickable = true; isFocusable = true
            setOnClickListener { s.show {
                put(title(f, ink, 24f), 18)
                turns.forEach { t -> put(col {
                    put(label(t("{0}, surah {1}", t.name, t.surah), 17f, ink.text, BOLD)); put(small(t.why, ink), 2); put(arabic(t.ar, ink.text, 24f), 10); spelled(t.ar, ink); if (Say.meaning(t.en)) put(label(t.en, 15f, ink.soft), 6)
                    put(label(t("{0}. {1}", t.verse, t.note), 13.5f, if (t.firm) ink.gold else ink.soft, MEDIUM), 4)
                }, 22) }
                put(small(Hearts.CARE, ink), 22); put(button("Close", ink, false) { s.close() }, 16)
            } }
        }, if (k == 0) 0 else 10, 0, WRAP, 1f) } }, if (i == 0) 22 else 10) }
        page.put(small(Hearts.CARE, ink), 22)
    }

    // ---- habits ----

    private fun habits(): Unit = with(a) {
        head("Habits", "Small and steady. Missing a day resets nothing.")
        val d = today; val off = Engine.off(); val all = App.prefs.minimums.filter { it.id !in off }; val kept = App.store.kept(d.toString()); val y = d.minusDays(1)
        if (App.prefs.minimumsFrom.let { it.isNotEmpty() && it <= y.toString() }) {
            val k = App.store.kept(y.toString()); val miss = all.filter { !it.friday && it.id !in k }
            if (miss.isNotEmpty()) page.put(card(ink) {
                put(label("From yesterday", 17f, ink.text, BOLD)); put(small("When sleep or pain kept him from the night prayer, he made it up by day. Muslim 746", ink), 3)
                miss.forEach { m -> put(row { put(label(m.title, 15.5f, ink.text), 0, 0, WRAP, 1f); put(link("Made up", ink) { Engine.keep(y, m.id, "makeup"); draw(true) }, 10, WRAP); put(link("Let it go", ink) { Engine.keep(y, m.id, "let go"); draw(true) }, 18, WRAP) }, 6) }
            }, 20)
        }
        val now = all.filter { !it.friday || d.dayOfWeek.value == 5 }
        if (all.isEmpty()) page.put(body("None yet. Add one that’s small enough for your worst day.", ink), 22)
        for (m in now) page.put(card(ink) {
            pad(dp(8), dp(10), dp(16), dp(16)); val (n, dots) = Engine.consistency(m.id, d); val lived = dots.count { it != null }
            put(row {
                put(TickView(this@with, ink.gold, ink.edge, m.id in kept).apply { contentDescription = t(m.title); setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONFIRM); Engine.keep(d, m.id, if (m.id in kept) null else "done"); draw(true) } }, 0, dp(48), dp(48))
                put(col { put(label(m.title, 17f, ink.text, MEDIUM)); put(small(t("{0}, {1} min", m.seg?.label ?: "Any time", m.minutes), ink), 1) }, 4, 0, WRAP, 1f)
                put(row { gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t("Change {0}", m.title); background = press(); setOnClickListener { change(m) }; put(icon(R.drawable.ic_gear, ink.soft, 20), 0, dp(20), dp(20)) }, 4, dp(48), dp(48))
            })
            put(DotsView(this@with, dots).apply { contentDescription = t("Kept {0} of the last {1}", n, Reports.plural(lived, "day")); pad(dp(8), 0, 0, 0) }, 8, FILL, dp(12)); put(small(t("Kept {0} of the last {1}", n, Reports.plural(lived, "day")), ink).apply { pad(dp(8), 0, 0, 0) }, 6)
        }, 12)
        val later = all.filter { it.friday && d.dayOfWeek.value != 5 }; if (later.isNotEmpty()) page.put(small(t("On Fridays: {0}.", later.joinToString(t(" and ")) { it.title }), ink), 14)
        page.put(button("Add one from his day", ink, true) { pick() }, 22); page.put(button("Add my own", ink, false) { own() }, 10)
    }

    private fun change(m: Item) = s.list(m.title, m.about, listOf(
        Sheets.Row("Remove it", "The days you kept stay yours", R.drawable.ic_broom, c(6)) { val was = App.prefs.minimums; App.prefs.minimums = was.filter { it.id != m.id }; a.draw(true); s.say(t("{0} is off your habits.", m.title), "Undo") { App.prefs.minimums = was; a.draw(true) } }),
        more = Texts.library[m.id]?.let { x -> { put(a.col { saying(x, ink) }, 16) } })

    private fun addHabit(i: Item) { App.prefs.minimums = App.prefs.minimums + i; if (App.prefs.minimumsFrom.isEmpty()) App.prefs.minimumsFrom = today.toString(); a.draw(true); s.say(t("{0} is on your day now.", i.title)) }

    private fun pick() { val mine = App.prefs.minimums.map { it.id }; s.list("From his day", "All optional.", Library.all.filter { it.id !in mine && it.id !in Engine.off() }.map { i -> Sheets.Row(i.title, t("{0}, {1} min. {2}", if (i.friday) "Fridays" else i.seg?.label ?: "Any time", i.minutes, i.about), R.drawable.ic_add, c(3)) { addHabit(i) } }) }

    private fun own() {
        val name = a.field("", "Like witr before sleep"); var seg: Seg? = null; var mins = 10
        s.show {
            put(a.title("Your own habit", ink, 22f), 18); put(name, 14); val b = a.col(); put(b)
            fun fill() { b.removeAllViews(); with(b) {
                put(a.label("When does it fit?", 15f, ink.soft, MEDIUM), 18); val all = listOf(null to "Any time", Seg.BARAKAH to "After Fajr", Seg.MORNING to "Morning", Seg.AFTERNOON to "Afternoon", Seg.ASR to "After Asr", Seg.ISHA to "After Isha")
                all.chunked(3).forEach { l -> put(a.pills(l, all.first { it.first == seg }, { it.second }) { seg = it.first; fill() }, 8) }
                put(a.label("How long?", 15f, ink.soft, MEDIUM), 18); put(a.pills(listOf(5, 10, 15, 20, 30), mins, { "$it" }) { mins = it; fill() }, 8)
            } }
            fill()
            put(a.button("Add it", ink, true) { val t = name.text.toString().trim(); if (t.isEmpty()) { name.error = "Give it a name"; return@button }; s.close(); addHabit(Item("own${App.now()}", t, seg, mins)) }, 22); put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

    // ---- library ----

    private fun library(): Unit = with(a) {
        head("Library", "What your day is built on, in Arabic and English, with where each one is from.")
        val icons = mapOf("The prayers" to R.drawable.ic_prayers, "The morning" to R.drawable.ic_day, "The evening and night" to R.drawable.ic_moon, "Quran" to R.drawable.ic_quran, "Friday" to R.drawable.ic_zawiya, "Ramadan" to R.drawable.ic_moon, "Fasting" to R.drawable.ic_heart, "Food" to R.drawable.ic_heart, "Travel" to R.drawable.ic_plane)
        page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); Texts.behind.forEachIndexed { i, (t, l) -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); val k = listOf(0, 4, 7, 3, 1, 5, 6, 2)[i % 8]; put(item(t, "${l.take(2).joinToString(t(", ")) { it.first }}${if (l.size > 2) t(", and {0} more", l.size - 2) else ""}", ink, DoorIcon(this@with, icons[t] ?: R.drawable.ic_library, c(k), if (k == 2 || k == 6) WHITE else INK, 46)) { open("library $t") }) } }, 20)
        page.put(small("Each one is quoted from the collection named under it. Have a scholar you trust look them over before you teach from them.", ink), 14)
    }

    private fun shelf(x: Pair<String, List<Pair<String, com.samisalah.zawiya.core.Saying>>>): Unit = with(a) {
        head(x.first)
        x.second.forEachIndexed { i, (t, y) -> page.put(col { put(label(t, 18f, ink.text, BOLD)); put(col { saying(y, ink) }, 10) }, if (i == 0) 24 else 22); if (i < x.second.lastIndex) page.put(View(this), 22, FILL, dp(1)).setBackgroundColor(ink.line) }
        val mine = App.prefs.minimums.map { it.id }; val segs = mapOf("The morning" to listOf("adhkar-am", "duha", "qaylulah"), "The evening and night" to listOf("dua-asr", "adhkar-pm"), "Quran" to listOf("tilawah", "hifz", "murajaah"), "Friday" to listOf("kahf", "salawat"))[x.first] ?: return@with
        section("Make it a habit"); segs.mapNotNull(Library::get).forEach { i -> page.put(item(i.title, if (i.id in mine) "On your day" else t("{0} min", i.minutes), ink, null, if (i.id in mine) icon(R.drawable.ic_check, ink.gold, 22) else link("Add", ink) { addHabit(i) }), 2) }
    }

    // ---- looking back ----

    private fun back(): Unit = with(a) {
        val d = today; val day = d.toString(); val pr = App.store.prayers(day).filter { it.key.startsWith("$day/") && it.value.doneAt != null && it.value.how != "missed" && it.value.how != Engine.EXCUSED }; val excused = App.store.prayers(day).any { it.key.startsWith("$day/") && it.value.how == Engine.EXCUSED }
        val mins = App.prefs.minimums.filter { it.id !in Engine.off() && (!it.friday || d.dayOfWeek.value == 5) }; val kept = App.store.kept(day); val r = Reports.build(App.store.used(day), App.store.sessions(day), App.prefs.feeds)
        head("Look back", "Only on this phone.")
        page.put(col { saying(Texts.account, ink) }, 20)
        page.put(card(ink) {
            pad(dp(18), dp(6), dp(18), dp(6))
            fun n(t: String, v: String, first: Boolean = false) { if (!first) put(rule(ink), 0, FILL, dp(1)); put(row { minimumHeight = dp(50); pad(0, dp(6), 0, dp(6)); put(label(t, 16f, ink.text), 0, 0, WRAP, 1f); put(label(v, 16f, ink.gold, MEDIUM) { gravity = Gravity.END; maxWidth = resources.displayMetrics.widthPixels / 2 }, 12, WRAP) }) }
            if (excused) n("Prayers", "Not these days", true) else n("Prayers", t("{0} of 5{1}", pr.size, pr.count { it.value.how == "mosque" }.let { if (it > 0) t(", {0} at the masjid", it) else "" }), true)
            if (mins.isNotEmpty()) n("Habits", t("{0} of {1}", mins.count { it.id in kept }, mins.size))
            n("Quran", Engine.pagesToday(d).let { t("{0} of {1}", it.first, Reports.plural(it.second, "page")) }); n("Things done", "${App.store.finished(day).size}"); n("Lost to scrolling", if (r.lostSecs < 60) "None" else Reports.dur(r.lostSecs))
            val ex = App.store.exits(Engine.day()); if (ex > 0) n("Emergency exit", if (ex == 1) "Once" else Reports.plural(ex, "time"))
        }, 24)
        if (App.store.exits(Engine.day()) > 0) page.put(small("An exit takes nothing away from what you kept. It’s here so you can be honest with yourself.", ink), 8)
        val was = App.store.reflection(day)
        section("In your words", "What went well? What will you do differently tomorrow?")
        // kept while he writes, so leaving the app and coming back loses nothing
        val f = field(draft?.takeIf { it.first == day }?.second ?: was, "A line or two is plenty", ink, 4); page.put(f, 12)
        f.addTextChangedListener(object : android.text.TextWatcher { override fun afterTextChanged(e: android.text.Editable) { draft = day to e.toString() }; override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit; override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit })
        page.put(button("Keep it", ink, true) { App.store.reflect(day, f.text.toString().trim()); draft = null; (getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(f.windowToken, 0); draw(true); s.say("Kept.") }, 12)
        val old = App.store.reflections().filter { it.first != day }
        if (old.isNotEmpty()) { section("Before"); old.forEach { (x, w) -> page.put(label(Say.long(LocalDate.parse(x)), 14f, ink.gold, MEDIUM), 16); page.put(label(w, 16f, ink.text), 3) } }
    }

    private var draft: Pair<String, String>? = null

    private fun nights(): Unit = with(a) {
        val all = Engine.nights(28); head("Nights", "Each day is a star with eight points. Every part of it you keep lights one up.")
        page.put(NightsView(this, all), 24)
        val lit = all.filterNotNull(); page.put(label(if (lit.isEmpty()) "Your first star starts today." else t("{0} full, {1} points lit in {2}", lit.count { it.size == 8 }, lit.sumOf { it.size }, Reports.plural(lit.size, "day")), 16f, ink.text, MEDIUM), 16)
        val why = listOf("Prayed", "Read, memorized or revised", "Prayed", "Finished something", "Prayed", "Prayed", "Time with your family", "Prayed")
        page.put(col { POINTS.forEachIndexed { i, (n, k) -> put(row { minimumHeight = dp(40); put(View(this@with).apply { background = box(k, 0, 7) }, 0, dp(14), dp(14)); put(label(n, 15.5f, ink.text, MEDIUM), 12, dp(92)); put(label(why[i], 15f, ink.soft), 0, 0, WRAP, 1f) }) } }, 18)
        page.put(small("Family lights up when you tick family time on your day.", ink), 10)
    }

    // ---- add-ons ----

    private fun addons(): Unit = with(a) {
        val p = App.prefs; head("Add-ons", "Extras you can turn on or leave off. The day works without any of them.")
        if (p.shows("lockins") || p.shows("closed")) section("Places and focus", top = 26)
        rows(14,
            "lockins" gives { put(item("Lock-ins", if (p.lockIns.isEmpty()) "The gym, or anywhere you promised to be" else p.lockIns.joinToString(t(", ")) { it.title }, ink, DoorIcon(this@with, R.drawable.ic_maps, c(4), INK, 44)) { open("lock-ins") }.apply { tag = "lock-ins" }) },
            "closed" gives { put(item("What stays closed", "Reels, Shorts, sites, and lowering your gaze", ink, DoorIcon(this@with, R.drawable.ic_shut, c(5), INK, 44)) { open("closed") }.apply { tag = "closed" }) },
        )
        // at level 1 it has its own row at the top of the Zawiya page
        val guide = if (p.level != 1) arrayOf<Pair<String?, LinearLayout.() -> Unit>>("guide" gives { put(guideRow(this@with)) }) else emptyArray()
        if (guide.isNotEmpty() || listOf("sunnah", "friday", "ramadan", "wudu", "makeups", "duas", "khutbah", "dhikr").any(p::shows)) section("Worship")
        rows(14, *guide,
            "sunnah" gives { put(switch("The sunnahs on your day", "The twelve rakat, Duha, witr and the last third", p.sunnahOn) { on -> flip("sunnahOn", on) }) },
            "friday" gives { put(switch("Friday extras", "Ghusl, al-Kahf and salawat", p.fridayOn) { on -> flip("fridayOn", on) }) },
            "ramadan" gives { put(switch("Ramadan days", "Suhoor, iftar and Taraweeh, by the Hijri date", p.ramadanOn) { on -> flip("ramadanOn", on) }) },
            "wudu" gives {
                put(switch("Wudu check", "Asks now and then if you still have it", p.wuduOn) { on -> flip("wuduOn", on) })
                if (p.wuduOn) put(col { put(small("Ask every", ink)); put(pills(listOf(60, 90, 120), p.wuduEveryMin, { if (it % 60 == 0) t("{0} h", it / 60) else t("{0} min", it) }) { p.wuduEveryMin = it; com.samisalah.zawiya.guard.Beat.schedule(this@with); draw(true) }, 6); pad(0, 0, 0, dp(14)) })
            },
            "makeups" gives {
                put(switch("Make ups", "Count down prayers you missed when you were younger", Engine.makeUpsOn()) { on -> flip("makeUps", on) })
                if (Engine.makeUpsOn()) put(item("Open make ups", t("{0} left", whole.number(Engine.owed().values.sum())), ink) { open("makeups") }.apply { tag = "makeups" })
            },
            (listOf("duas", "khutbah", "dhikr").firstOrNull(p::shows) ?: "dhikr") gives { moments.worship(this) },
        )
        women()
        if (p.shows("stand") || p.shows("lights")) section("At home")
        rows(14,
            "stand" gives { put(item("Prayer stand", if (p.standOn) "On" else "Set your phone down to pray, and it goes quiet", ink, DoorIcon(this@with, R.drawable.ic_stand, c(7), INK, 44)) { open("stand") }.apply { tag = "stand" }) },
            "lights" gives { put(item("Lights", if (p.homeUrl.isEmpty()) "They change as a prayer’s time runs out" else "Connected to Home Assistant", ink, DoorIcon(this@with, R.drawable.ic_day, c(4), INK, 44)) { open("lights") }.apply { tag = "lights" }) },
        )
        page.put(small("On the Home Screen, hold an empty spot and look under Widgets for Zawiya, for the next prayer at a glance.", ink), 18)
    }

    /** Days without prayer. It lives in Add-ons and under Apps. */
    private fun MainActivity.women() {
        val p = App.prefs
        section("For women")
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            put(switch("Days without prayer", "For a period, or after birth", p.restOn) { on ->
                // otherwise it would be a way around strict mode
                if (on && p.strict) { s.say("Turn strict mode off first, then turn this on."); draw(true); return@switch }
                // no panel here: nothing may stand between this and the switch under it
                p.restOn = on; if (!on) Engine.setRest(false); draw(true)
            })
            if (p.restOn) {
                if (!Engine.resting) put(small("Nothing changes until you switch on “I’m not praying these days”.", ink).apply { pad(0, 0, 0, dp(8)) })
                put(rule(ink), 0, FILL, dp(1))
                put(switch("I’m not praying these days", if (Engine.resting) t("Since {0}. Turn it off when you’re praying again", Say.short(Engine.date(p.restFrom))) else "Nothing closes for prayer, no adhan, and nothing counts as missed", Engine.resting) { Engine.setRest(it); draw(true) })
                put(small("Adhkar, dua and the rest of your day stay as they are. If it began or ended during a prayer’s time, ask someone you trust whether to make that one up. Scholars differ. Fasts missed in Ramadan are made up, prayers aren’t. Bukhari 321, Muslim 335. This stays on your phone.", ink).apply { pad(0, dp(4), 0, dp(14)) })
            }
        }, 14)
    }

    private fun makeUps(): Unit = with(a) {
        val left = Engine.owed(); val total = left.values.sum(); val done = App.store.qada(today.toString())
        head("Make ups", "One with each prayer is a fine pace. Steady is the goal, not fast.")
        if (left.isEmpty() || total == 0 && App.prefs.owedFrom.isEmpty()) {
            page.put(card(ink) { put(label("How many are there?", 19f, ink.text, BOLD)); put(small("An honest estimate is enough. You can change it any time.", ink), 4); put(button("Work it out", ink, true) { estimate() }, 16); if (App.prefs.unloadAt != 0L) put(button("Bring it from Unload", ink, false) { fromUnload() }, 10) }, 22); return@with
        }
        page.put(label(whole.number(total), 46f, ink.text, BOLD), 20); page.put(label(t("left. {0}", if (done.values.sum() == 0) "None yet today" else t("{0} today", done.values.sum())), 16f, ink.soft))
        val days = (29 downTo 0).map { App.store.qada(today.minusDays(it.toLong()).toString()).values.sum() }; val per = days.sum() / 30.0
        if (total > 0) page.put(small(if (per < .5) t("With one after each prayer, you’d finish around {0}.", Say.month(today.plusDays((left.values.max()).toLong()))) else t("At your pace, {0} a day, you’d finish around {1}.", String.format(Locale.US, "%.0f", per), Say.month(today.plusDays((total / per).toLong()))), ink), 6)
        page.put(card(ink) { pad(dp(18), dp(6), dp(12), dp(6)); left.entries.forEachIndexed { i, (x, n) -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(row { minimumHeight = dp(66)
            put(col { put(label(x.label, 17f, ink.text, MEDIUM)); put(small(t("{0} left", whole.number(n)), ink), 1) }, 0, 0, WRAP, 1f)
            put(stepper(t("{0} make ups prayed today", x.label), "${done[x.id] ?: 0}", ink, if ((done[x.id] ?: 0) > 0) ({ Engine.giveBack(x); draw(true) }) else null, if (n > 0) ({ Engine.madeUp(x); draw(true) }) else null), 8, WRAP) }) } }, 20)
        page.put(small("The number between the buttons is how many you made up today.", ink), 8)
        page.put(col { saying(Texts.steady, ink) }, 24); page.put(link("Change how many are left", ink) { estimate() }, 14, WRAP)
    }

    private fun estimate() {
        var y = 1; var m = 0
        s.show {
            put(a.title("About how long did you miss?", ink, 22f), 18); put(a.small("It sets the same number for each of the five. You can fix one prayer on its own below.", ink), 5); val b = a.col(); put(b, 12)
            fun n() = Math.round(y * 365.25 + m * 30.4).toInt()
            fun fill() { b.removeAllViews(); with(b) {
                put(a.row { put(a.label("Years", 16f, ink.text), 0, 0, WRAP, 1f); put(a.stepper("years", "$y", ink, if (y > 0) ({ y--; fill() }) else null) { y++; fill() }, 0, WRAP) }); put(a.row { put(a.label("Months", 16f, ink.text), 0, 0, WRAP, 1f); put(a.stepper("months", "$m", ink, if (m > 0) ({ m--; fill() }) else null, if (m < 11) ({ m++; fill() }) else null), 0, WRAP) }, 10)
                put(a.label(t("{0} of each, {1} in all", whole.number(n()), whole.number(n() * 5)), 17f, ink.gold, MEDIUM), 14)
            } }
            fill(); put(a.button("Set them all", ink, true) { val k = n(); Prayer.entries.forEach { Engine.setLeft(it, k) }; App.prefs.makeUps = true; s.close(); a.draw(true) }, 20)
            put(a.button("Set them one by one", ink, false) { each5() }, 10); put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

    private fun each5() {
        val now = Engine.owed()
        s.show {
            put(a.title("How many are left?", ink, 22f), 18)
            val v = Prayer.entries.map { p -> val f = a.field("${now[p] ?: 0}", p.label).apply { inputType = InputType.TYPE_CLASS_NUMBER; contentDescription = t(p.label) }; put(a.row { put(a.label(p.label, 16f, ink.text, MEDIUM), 0, 0, WRAP, 1f); put(f, 12, a.dp(140)) }, 10); p to f }
            put(a.button("Save", ink, true) { v.forEach { (p, f) -> f.text.toString().trim().toIntOrNull()?.let { Engine.setLeft(p, it.coerceIn(0, 99_999)) } }; App.prefs.makeUps = true; s.close(); a.draw(true) }, 20); put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

}

/** Thirty doorways, one for each juz: empty, half lit while he works on it, and full once he knows it. */
@SuppressLint("ViewConstructor")
class JuzView(c: Context, private val map: String, private val tap: (Int) -> Unit) : android.view.ViewGroup(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path(); private val cols = 6
    init {
        setWillNotDraw(false)
        for (n in 1..30) addView(View(c).apply { isClickable = true; isFocusable = true; background = press(); contentDescription = t("Juz {0}, {1}", n, when (map[n - 1]) { '#' -> "memorized"; '-' -> "working on it"; else -> "not yet" }); setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); tap(n) } })
    }
    private val rowH get() = context.dp(64)
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), rowH * 5)
    override fun onLayout(ch: Boolean, l: Int, t: Int, r: Int, b: Int) { val w = width / cols; for (i in 0 until childCount) getChildAt(i).layout(i % cols * w, i / cols * rowH, (i % cols + 1) * w, (i / cols + 1) * rowH) }
    override fun onDraw(g: Canvas) {
        val w = width / cols.toFloat(); val dp = context.dp(1).toFloat(); val dw = minOf(w - 8 * dp, 50 * dp); val dh = rowH - 8 * dp
        for (i in 0 until 30) {
            val x = (i % cols + .5f) * w; val base = (i / cols + 1f) * rowH - 3 * dp; val s = map[i]
            Niche.carve(g, p, path, x, base, dw, dh, if (s == '#') Night.accent else mix(Night.bg, Night.edge, .35f))
            if (s == '-') { g.save(); g.clipRect(x - dw, base - dh * .45f, x + dw, base); Niche.carve(g, p, path, x, base, dw, dh, 0xFFE2A94C.toInt()); g.restore() }
            p.style = Paint.Style.FILL; p.color = if (s == '#') Night.onAccent else if (s == '-') INK else Night.text; p.typeface = MEDIUM; p.textAlign = Paint.Align.CENTER; p.textSize = 15f * resources.displayMetrics.scaledDensity
            g.drawText("${i + 1}", x + 1.5f * dp, base - dh * .30f, p)
        }
    }
}

/** How far along something is. */
@SuppressLint("ViewConstructor")
class Bar(c: Context, part: Float) : View(c) {
    var part = part; set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) { val h = height.toFloat(); p.color = mix(Night.bg, Night.edge, .35f); g.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2, h / 2, p); if (part > 0) { p.color = Night.gold; g.drawRoundRect(0f, 0f, maxOf(h, width * part), h, h / 2, h / 2, p) } }
}

object Qibla {
    private const val LAT = 21.4225241; private const val LNG = 39.8261818
    /** Degrees clockwise from true north, along the shortest way around the earth. */
    fun bearing(lat: Double, lng: Double): Double { val a = Math.toRadians(lat); val b = Math.toRadians(LAT); val d = Math.toRadians(LNG - lng); return (Math.toDegrees(atan2(sin(d), cos(a) * tan(b) - sin(a) * cos(d))) + 360) % 360 }
}

/** A compass whose doorway faces the Kaaba. */
@SuppressLint("ViewConstructor")
class QiblaView(c: Context, private val bearing: Double, lat: Double, lng: Double) : View(c), SensorEventListener {
    private val sm = c.getSystemService(SensorManager::class.java); private val sensor: Sensor? = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    val works get() = sensor != null
    private val off = GeomagneticField(lat.toFloat(), lng.toFloat(), 0f, System.currentTimeMillis()).declination
    private var north = 0f; private var near = false; private val m = FloatArray(9); private val o = FloatArray(3)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path(); private val kaaba = c.getDrawable(R.drawable.ic_kaaba)!!.mutate()
    init { contentDescription = t("Compass. The qibla is {0} degrees from north", Math.round(bearing)) }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); sensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) } }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); sm.unregisterListener(this) }
    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
    override fun onSensorChanged(e: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(m, e.values); SensorManager.getOrientation(m, o)
        val t = Math.toDegrees(o[0].toDouble()).toFloat() + off; var d = (t - north) % 360; if (d > 180) d -= 360; if (d < -180) d += 360; north += d * .25f
        val on = Math.abs(((bearing - north) % 360 + 540) % 360 - 180) < 4
        if (on && !near) performHapticFeedback(HapticFeedbackConstants.CONFIRM); near = on; invalidate()
    }
    override fun onMeasure(w: Int, h: Int) = MeasureSpec.getSize(w).let { val k = minOf(it, context.dp(320)); setMeasuredDimension(it, k) }
    override fun onDraw(g: Canvas) {
        val x = width / 2f; val y = height / 2f; val r = height * .46f; val dp = context.dp(1).toFloat()
        p.style = Paint.Style.FILL; p.color = Night.panel; g.drawCircle(x, y, r, p)
        g.save(); g.rotate(-north, x, y)
        for (i in 0 until 72) { p.color = if (i % 18 == 0) Night.text else Night.edge; p.strokeWidth = (if (i % 18 == 0) 2.4f else 1.2f) * dp; g.drawLine(x, y - r + 6 * dp, x, y - r + (if (i % 18 == 0) 18 else if (i % 6 == 0) 13 else 10) * dp, p); g.rotate(5f, x, y) }
        p.typeface = BOLD; p.textAlign = Paint.Align.CENTER; p.textSize = 17 * dp
        listOf("N", "E", "S", "W").forEach { p.color = if (it == "N") Night.warn else Night.text; g.drawText(it, x, y - r + 38 * dp, p); g.rotate(90f, x, y) }
        g.rotate(bearing.toFloat(), x, y)
        val base = y - r * .12f; p.color = if (near) Night.accent else 0xFF6C82C4.toInt(); Niche.path(path, x, base, r * .46f, r * .62f, .84f); g.drawPath(path, p)
        val k = (r * .13f).toInt(); kaaba.setTint(if (near) Night.onAccent else WHITE); kaaba.setBounds(x.toInt() - k, (base - r * .12f).toInt() - 2 * k, x.toInt() + k, (base - r * .12f).toInt()); kaaba.draw(g); g.restore()
        p.color = if (near) Night.gold else Night.text; path.reset(); path.moveTo(x, y - r - 1 * dp); path.lineTo(x - 9 * dp, y - r - 15 * dp); path.lineTo(x + 9 * dp, y - r - 15 * dp); path.close(); g.drawPath(path, p)
    }
}
