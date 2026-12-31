package com.samisalah.zawiya.ui

import android.location.Geocoder
import android.location.Location
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.LockIn
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.data.Masjid
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Where
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The places he saves, and what he promises to be at. */
internal class Places(private val a: MainActivity) {
    private val s get() = a.sheets
    private val ink: Ink get() = Night
    private fun c(i: Int) = POINTS[i].second

    // ---- finding a place ----

    /** A saved place, or a new one. */
    fun pick(title: String, hint: String = "", then: (Spot) -> Unit) {
        val all = App.prefs.spots
        if (all.isEmpty()) return new(title, hint, then)
        s.list(title, rows = all.map { p -> Sheets.Row(p.name, "", R.drawable.ic_maps, c(4)) { then(p) } } + Sheets.Row("A new place", "", R.drawable.ic_add, c(0)) { new(title, hint, then) })
    }

    private fun new(title: String, hint: String, then: (Spot) -> Unit) = find(title, "What do you call it?", hint) { name, lat, lng ->
        val p = Spot("p" + App.now().toString(36), name, lat, lng); App.prefs.spots = App.prefs.spots + p; then(p)
    }

    /** By where he is, by a search, or by numbers copied from a map. */
    private fun find(title: String, ask: String, hint: String, then: (String, Double, Double) -> Unit) {
        val name = a.field("", ask); val q = a.field(hint, "Address, name, or 33.42, -111.93")
        s.show {
            put(a.title(title, ink, 22f), 18); put(name, 14)
            val list = a.col()
            fun ok(lat: Double, lng: Double, fallback: String) { val n = name.text.toString().trim().ifEmpty { fallback }; if (n.isEmpty()) { name.error = "Give it a name"; return }; s.close(); then(n, lat, lng) }
            put(a.picRow(Pic.PIN, "I’m there now", "Saves this exact spot", gold = true) {
                if (name.text.isBlank()) { name.error = "Give it a name first"; return@picRow }
                list.removeAllViews(); list.put(a.small("Getting your location", ink), 8)
                a.here { l -> list.removeAllViews(); if (l == null || l.accuracy > 60f) list.put(a.small("Couldn’t get a sharp enough fix. Try near a window, or search instead.", ink), 8) else ok(l.latitude, l.longitude, "") }
            }, 14)
            put(a.label("Or look it up", 15f, ink.soft, MEDIUM), 20); put(q, 8)
            fun search() {
                val t = q.text.toString().trim(); if (t.isEmpty()) { q.error = "Type a place"; return }
                numbers(t)?.let { (x, y) -> ok(x, y, ""); return }
                list.removeAllViews()
                if (!Geocoder.isPresent()) { list.put(a.small("This phone can’t search for places. Paste its numbers from your maps app instead.", ink), 8); return }
                list.put(a.small("Looking", ink), 8)
                Geocoder(a, Locale.US).getFromLocationName(t, 5) { r -> a.runOnUiThread {
                    list.removeAllViews()
                    if (r.isEmpty()) list.put(a.small("Nothing found. Add the city, or paste its numbers from your maps app.", ink), 8)
                    r.forEach { x -> list.put(a.item(x.featureName ?: t, x.getAddressLine(0) ?: "", ink, a.rowTile(Pic.PIN)) { ok(x.latitude, x.longitude, x.featureName ?: t) }) }
                } }
            }
            q.imeOptions = EditorInfo.IME_ACTION_SEARCH; q.setOnEditorActionListener { _, _, _ -> search(); true }
            put(a.button("Search", ink, false) { search() }, 10); put(list, 6)
            put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

    /** "33.424, -111.936", or a map link that holds it. */
    internal fun numbers(t: String): Pair<Double, Double>? = Regex("(-?\\d{1,2}\\.\\d+)\\s*,\\s*(-?\\d{1,3}\\.\\d+)").find(t)?.let { m ->
        val x = m.groupValues[1].toDouble(); val y = m.groupValues[2].toDouble(); if (x in -90.0..90.0 && y in -180.0..180.0) x to y else null
    }

    // ---- lock-ins ----

    private fun when_(w: LockIn): String = listOf(
        if (w.date != null) Say.short(LocalDate.parse(w.date)) else if (w.days.size == 7) "Every day" else w.days.sorted().joinToString(" ") { Say.weekday(DayOfWeek.of(it), TextStyle.SHORT) },
        w.at?.let { clock(it) } ?: listOf("best time that day", "morning", "afternoon", "evening")[w.part], Reports.dur(w.mins * 60)).joinToString(t(", ")) { t(it) }
    private fun clock(m: Int) = Say.clock(java.time.LocalTime.of(m / 60, m % 60))

    fun room() = with(a) {
        head("Lock-ins", "Places you promise yourself to be. When it’s time to leave, the phone closes until you’re there. Prayer always comes first.", pic = picFor("lock-ins").takeIf { App.prefs.lockIns.size <= 1 && App.prefs.spots.size <= 1 && App.prefs.eventSpots.isEmpty() })
        val all = App.prefs.lockIns; val spots = App.prefs.spots.associateBy { it.id }
        if (all.isEmpty()) page.put(card(ink) {
            put(label("The gym is a good first one", 17f, ink.text, MEDIUM))
            put(small("Save where it is, pick your days, and Zawiya finds a time that’s clear of every prayer and class.", ink), 4)
        }, 24)
        for (w in all) page.put(card(ink) {
            pad(dp(18), dp(6), dp(18), dp(6))
            put(item(w.title, t("{0}. {1}{2}", when_(w), spots[w.spot]?.name ?: "Place removed", if (w.closes) "" else t(". Phone stays open")), ink, a.mini(Pic.GYM, 44).apply { alpha = if (w.on) 1f else .45f }) { lockIn(w) })
        }, 12)
        page.put(button("Add one", ink, true) { lockIn(null) }, 20)
        val went = App.store.wentSince(Engine.currentDay().minusDays(29).toString())
        if (went.isNotEmpty()) { section("Last 30 days"); went.groupBy { it.first }.forEach { (t, l) -> page.put(item(t, t("Went {0}, skipped {1}", Reports.plural(l.count { it.second == "there" }, "time"), l.count { it.second == "skipped" }), ink, rowTile(Pic.BACK)), 2) } }
        val tied = App.prefs.eventSpots
        if (tied.isNotEmpty()) {
            section("Classes and meetings", "These close the phone until you arrive too.")
            tied.forEach { (k, id) -> page.put(item(k.split('|')[1].replaceFirstChar { it.uppercase() }, spots[id]?.name ?: "", ink, rowTile(Pic.KLASS), link("Stop", ink) { App.prefs.eventSpots = App.prefs.eventSpots - k; done() }), 2) }
        }
        if (spots.isNotEmpty()) {
            section("Your places")
            spots.values.forEach { p -> page.put(item(p.name, t("Opens the phone within {0}", Say.far(p.radiusM.toFloat())), ink, rowTile(Pic.PIN)) { place(p) }, 2) }
        }
    }

    private fun done() { Engine.tripsChanged(); Beat.schedule(a); GuardService.poke(); a.draw(true) }

    private fun place(p: Spot) = s.list(p.name, rows = listOf(
        Sheets.Row("I’m there now", "Moves it to this exact spot", R.drawable.ic_maps, c(4)) { a.here { l -> if (l == null || l.accuracy > 60f) s.say("Couldn’t get a sharp enough fix.") else { App.prefs.spots = App.prefs.spots.map { if (it.id == p.id) it.copy(lat = l.latitude, lng = l.longitude) else it }; done(); s.say("Saved.") } } },
        Sheets.Row("Open from further away", t("For a big building or a parking lot. Now {0}", Say.far(p.radiusM.toFloat())), R.drawable.ic_focus, c(3), Pic.WIDER) { App.prefs.spots = App.prefs.spots.map { if (it.id == p.id) it.copy(radiusM = if (it.radiusM >= 480) 120 else it.radiusM * 2) else it }; done() },
        Sheets.Row("Remove", "Lock-ins there stop too", R.drawable.ic_broom, c(6)) { App.prefs.spots = App.prefs.spots.filter { it.id != p.id }; App.prefs.lockIns = App.prefs.lockIns.filter { it.spot != p.id }; App.prefs.eventSpots = App.prefs.eventSpots.filterValues { it != p.id }; done() }))

    fun lockIn(w: LockIn?, first: String = "") {
        if (w == null) return a.turn("lockins", true, App.prefs.lockIns.isNotEmpty() || App.prefs.spots.isNotEmpty() || App.prefs.eventSpots.isNotEmpty()) {
            pick("Where do you need to be?") { p -> form(LockIn("l" + App.now().toString(36), first.ifEmpty { p.name }, p.id, setOf(1, 3, 5)), p.name, true) }
        }
        s.list(w.title, Say.stop(when_(w)), listOf(
            Sheets.Row("Change it", "", R.drawable.ic_pen, c(0)) { form(w, App.prefs.spots.firstOrNull { it.id == w.spot }?.name ?: "", false) },
            Sheets.Row(if (w.on) "Pause it" else "Turn it back on", "", R.drawable.ic_clock, c(4)) { put(w.copy(on = !w.on)) },
            Sheets.Row("Remove it", "", R.drawable.ic_broom, c(6)) { App.prefs.lockIns = App.prefs.lockIns.filter { it.id != w.id }; done() }))
    }

    private fun put(w: LockIn) { App.prefs.lockIns = App.prefs.lockIns.filter { it.id != w.id } + w; done() }

    private fun form(first: LockIn, where: String, new: Boolean) {
        var w = first; val name = a.field(w.title, "What is it?")
        s.show {
            put(a.title(if (new) t("What’s at {0}?", where) else "Change it", ink, 22f), 18); put(name, 14)
            val box = a.col(); put(box)
            fun fill() { box.removeAllViews(); with(box) {
                fun head(x: String) = put(a.label(x, 15f, ink.soft, MEDIUM), 18)
                head("Which days?")
                put(a.pills(listOf(false, true), w.date != null, { if (it) "One time" else "Every week" }) { one -> w = if (one) w.copy(date = Engine.currentDay().toString()) else w.copy(date = null); fill() }, 8)
                if (w.date == null) put(a.row { for (d in 1..7) put(a.label(Say.weekday(DayOfWeek.of(d), TextStyle.NARROW), 15f, if (d in w.days) ink.onAccent else ink.text, MEDIUM) {
                    gravity = android.view.Gravity.CENTER; minHeight = a.dp(46); isClickable = true; isFocusable = true; isSelected = d in w.days; contentDescription = Say.weekday(DayOfWeek.of(d))
                    background = a.box(if (d in w.days) ink.accent else 0, if (d in w.days) 0 else mix(ink.bg, ink.edge, .6f), 23); setOnClickListener { w = w.copy(days = if (d in w.days) w.days - d else w.days + d); fill() }
                }, if (d == 1) 0 else 6, 0, WRAP, 1f) }, 10)
                else put(a.row { put(a.body(Say.long(LocalDate.parse(w.date)), ink), 0, 0, WRAP, 1f); put(a.stepper("days from now", "", ink, if (LocalDate.parse(w.date).isAfter(Engine.currentDay())) ({ w = w.copy(date = LocalDate.parse(w.date).minusDays(1).toString()); fill() }) else null) { w = w.copy(date = LocalDate.parse(w.date).plusDays(1).toString()); fill() }, 8, WRAP) }, 10)
                head("What time?")
                put(a.pills(listOf(false, true), w.at != null, { if (it) "A set time" else "Zawiya finds it" }) { set -> w = w.copy(at = if (set) 17 * 60 else null); fill() }, 8)
                if (w.at == null) put(a.pills(listOf(0, 1, 2, 3), w.part, { listOf("Any", "Morning", "Afternoon", "Evening")[it] }) { w = w.copy(part = it); fill() }, 10)
                else put(a.row { put(a.body("Prayer moves it if they meet", ink), 0, 0, WRAP, 1f); put(a.stepper("time", clock(w.at!!), ink, { w = w.copy(at = (w.at!! - 15).coerceAtLeast(0)); fill() }) { w = w.copy(at = (w.at!! + 15).coerceAtMost(23 * 60 + 45)); fill() }, 8, WRAP) }, 10)
                head("How long are you there?"); put(a.pills(listOf(30, 45, 60, 90, 120), w.mins, { if (it % 60 == 0) t("{0} h", it / 60) else "$it" }) { w = w.copy(mins = it); fill() }, 8)
                head("How long to get there?"); put(a.pills(listOf(5, 10, 15, 20, 30), w.goMin, { "$it" }) { w = w.copy(goMin = it); fill() }, 8)
                put(a.switch("Close the phone until I’m there", "Emergency exit still works", w.closes, icon = a.rowTile(Pic.LOCK)) { w = w.copy(closes = it) }, 14)
            } }
            fill()
            put(a.button(if (new) "Lock it in" else "Save", ink, true) {
                if (w.date == null && w.days.isEmpty()) { s.say("Pick at least one day."); return@button }
                w = w.copy(title = name.text.toString().trim().ifEmpty { where }); s.close(); put(w)
                val d = (0L..7L).map { Engine.currentDay().plusDays(it) }.firstOrNull { w.on(it) } ?: return@button
                val e = Engine.planDay(d).entries.firstOrNull { it.trip == "$d/${w.id}" && it.title == w.title }
                s.say(if (e == null) t("There’s no room for it {0}. Try a shorter time.", name(d)) else t("{0} is {1} at {2}.{3}", w.title, name(d), Engine.hm(e.s), if (e.note.isNotEmpty()) t(" {0}.", e.note) else ""))
            }, 18)
            put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }
    private fun name(d: LocalDate) = if (d == Engine.currentDay()) "today" else Say.weekday(d.dayOfWeek)

    // ---- masjids ----

    fun masjid(m: Masjid?) {
        if (m == null) return find("Your masjid", "Its name", "") { n, lat, lng -> saved(App.prefs.masajid + Masjid(n, lat, lng, 120)); s.say(t("{0} is saved.", n)) }
        s.list(m.name, rows = listOfNotNull(
            Sheets.Row("I’m there now", "Moves it to this exact spot, sharper than the map", R.drawable.ic_maps, c(4)) { a.here { l -> if (l == null || l.accuracy > 60f) s.say("Couldn’t get a sharp enough fix. Try near a window or outside.") else { saved(App.prefs.masajid.map { if (it == m) it.copy(lat = l.latitude, lng = l.longitude) else it }); s.say("Saved.") } } },
            if (App.prefs.masajid.firstOrNull() != m) Sheets.Row("Make it the main one", "Prayer times and directions follow it", R.drawable.ic_check, c(3), Pic.MASJID) { saved(listOf(m) + App.prefs.masajid.filter { it != m }) } else null,
            Sheets.Row("Remove", "", R.drawable.ic_broom, c(6)) { s.ask(t("Remove {0}?", m.name), "The phone won’t open there anymore.", "Remove") { saved(App.prefs.masajid.filter { it != m }) } }))
    }

    private fun saved(all: List<Masjid>) {
        val first = App.prefs.masajid.isEmpty(); App.prefs.masajid = all; if (first) App.prefs.away = false
        all.firstOrNull()?.let { if (!App.prefs.away) { App.prefs.lat = it.lat; App.prefs.lng = it.lng } }
        Where.hold(); Engine.timesChanged(); Beat.schedule(a); GuardService.moved(); a.draw(true)
    }

    /** How far, for the qibla and the travel card. */
    fun miles(l: Location, m: Masjid): Int { val o = FloatArray(1); Location.distanceBetween(l.latitude, l.longitude, m.lat, m.lng, o); return (o[0] / 1609.34f).toInt() }
}
