package com.samisalah.zawiya.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Learn
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Method
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Sites
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Update
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.House
import com.samisalah.zawiya.guard.Notes
import com.samisalah.zawiya.guard.Owner
import com.samisalah.zawiya.guard.Updates
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** His apps, his calendars, his masjid: everything about him that Zawiya has to be told, one page each. */
internal class AppsPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private fun c(i: Int) = POINTS[i].second
    val more = MorePages(a)
    private val closes = ClosesPage(a)
    private val iqamah = IqamahPage(a)
    private val semester = SemesterPage(a)
    private fun box(f: LinearLayout.() -> Unit): View = with(a) { page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); f() }, 12) }
    private fun LinearLayout.line() = put(a.rule(ink), 0, FILL, a.dp(1))

    fun draw() = AppsTab(a, this).draw()

    /** Which app is which, and the adhkar. */
    private fun tools(): Unit = with(a) {
        val p = App.prefs
        box {
            Apps.Tool.entries.filter { it != Apps.Tool.ADHKAR }.forEachIndexed { i, t -> if (i > 0) line(); val m = Apps.mine(this@with, t); put(item(t.label, m?.let { appName(this@with, it) } ?: "Tap to pick yours", ink, mini(picOf(t), 44)) { which(t) }) }
            line(); put(item("Others that may open", if (p.extras.isEmpty()) "None" else p.extras.joinToString(t(", ")) { appName(this@with, it) }, ink, mini(Pic.APPS, 44)) { open("extras") }.apply { tag = "extras" })
        }
        if (p.shows("adhkar")) {
        section("Adhkar")
        page.put(pills(listOf("zawiya", "own", "none"), p.adhkar, { when (it) { "zawiya" -> "In Zawiya"; "own" -> "My own app"; else -> "Neither" } }) { x -> turn("adhkar", x != "none") { p.adhkar = x; Apps.forget(); if (x == "own" && Apps.mine(this, Apps.Tool.ADHKAR) == null) which(Apps.Tool.ADHKAR); draw(true) } }, 12)
        page.put(small(when (p.adhkar) { "own" -> t("Zawiya reminds you and opens {0}. Its own adhkar stay out of the way.", Apps.mine(this, Apps.Tool.ADHKAR)?.let { appName(this, it) } ?: "your app"); "none" -> "No adhkar anywhere on your day."; else -> "The full Arabic is under Zawiya, and on your day." }, ink), 10)
        if (p.adhkar == "own") page.put(link("Pick a different app", ink) { which(Apps.Tool.ADHKAR) }, 0, WRAP)
        }
    }

    private fun toolsPage() { a.head("Your apps", "Say which app is which, and those stay open when the phone is closed."); tools() }

    fun room(name: String): Boolean {
        if (semester.room(name)) return true
        when (name) { "apps" -> toolsPage(); "setup" -> setup(); "calendars" -> calendars(); "masjid" -> masjid(); "day" -> day(); "ask" -> ask(); "extras" -> extras(); "closed" -> closed(); "strict" -> strict(); "learned" -> learned(); "data" -> data(); "lights" -> lights(); "updates" -> updates(); "times" -> times(); "suggest" -> more.suggest(); "about" -> more.about(); "language" -> more.language(); "closes" -> closes.draw(); "try" -> TryPage(a).draw(); "reading" -> ReadingPage(a).draw(); "iqamah" -> iqamah.draw(); "adhan" -> adhan(); "at-masjid" -> a.masjidPage.room(); else -> return false }
        return true
    }

    private fun version() = a.version()
    private fun installed(p: String) = try { a.packageManager.getApplicationInfo(p, 0); true } catch (e: Exception) { false }
    fun dayAnd(t: Long): String = Engine.date(t).let { val n = Engine.date(); if (it == n) t("today") else if (it == n.plusDays(1)) t("tomorrow") else if (it == n.minusDays(1)) t("yesterday") else Say.short(it) } + t(" at {0}", Engine.hm(t))

    // ---- which app is which ----

    fun which(t: Apps.Tool) {
        val likely = Apps.candidates(a, t); val now = Apps.mine(a, t); val rest = if (t == Apps.Tool.CALLS) emptyList() else Apps.installed(a).filter { x -> likely.none { it.first == x.first } }
        fun rows(l: List<Pair<String, String>>) = l.map { (p, n) -> Sheets.Row(n, if (p == now) "This one now" else "", if (p == now) R.drawable.ic_check else t.icon, c(if (p == now) 4 else 3), app = p) { Apps.pick(t, p); GuardService.poke(); a.draw(true); s.say(t("{0} is your {1}.", n, t(t.label).lowercase())) } }
        s.list(t("Which one is your {0}?", if (t == Apps.Tool.CALLS) "phone app" else t.label), if (likely.isEmpty()) "Nothing on this phone looks like one. Pick from everything, or install it first." else "", rows(likely) + if (rest.isEmpty()) emptyList() else listOf(Sheets.Row("Something else", "Every app on this phone", R.drawable.ic_apps, c(7)) { s.list("All your apps", "Scrolling and texting apps are left out, so they can’t be let in this way.", rows(rest)) }))
    }

    private fun extras(): Unit = with(a) {
        head("Others that may open", "These open even while the phone is closed. Keep it short: a ride app, your bank, a medical app.")
        val on = App.prefs.extras; val tools = Apps.Tool.entries.mapNotNull { Apps.mine(this, it) }
        Apps.installed(this).filter { it.first !in tools }.sortedBy { if (it.first in on) 0 else 1 }.forEachIndexed { i, (p, n) -> page.put(switch(n, null, p in on, icon = appTile(p)) { x -> App.prefs.extras = if (x) App.prefs.extras + p else App.prefs.extras - p; Apps.forget(); GuardService.poke() }, if (i == 0) 14 else 0) }
    }

    private fun ask(): Unit = with(a) {
        head("Apps it asks about", "Scrolling apps ask what you’re doing there. Texting apps ask who it’s with. Both close with the phone.")
        page.put(switch("Ask what you’re doing", "When you open one of them", App.prefs.askOn, icon = rowTile(picFor("ask"))) { flip("askOn", it) }, 14)
        val pm = Apps.Tool.entries.mapNotNull { Apps.mine(this, it) } + "com.android.settings"
        val all = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).map { it.activityInfo.packageName }.distinct().filter { it != packageName && it !in pm }.map { it to appName(this, it) }
        fun kind(x: String) = if (x in App.prefs.feeds) 0 else if (x in App.prefs.chats) 1 else 2
        val names = listOf("Scrolling", "Texting", "Leave alone")
        all.sortedWith(compareBy({ kind(it.first) }, { it.second.lowercase() })).forEachIndexed { i, (p, n) -> val state = label(names[kind(p)], 15f, if (kind(p) == 2) ink.soft else ink.gold, MEDIUM)
            lateinit var row: View
            fun read() { row.contentDescription = t("{0}. {1}", n, t(names[kind(p)])) }
            row = item(n, null, ink, appTile(p), state) {
            val k = (kind(p) + 1) % 3; if (p in App.prefs.feeds && k != 0) Owner.feeds(this, false)
            App.prefs.feeds = if (k == 0) App.prefs.feeds + p else App.prefs.feeds - p; App.prefs.chats = if (k == 1) App.prefs.chats + p else App.prefs.chats - p
            state.text = names[k]; state.setTextColor(if (k == 2) ink.soft else ink.gold); read(); Apps.forget(); GuardService.poke()
            }
            read(); page.put(row, if (i == 0) 14 else 0)
        }
    }

    // ---- setting up ----

    private fun setup(): Unit = with(a) {
        val all = todo(); head("Set up", if (all.isEmpty()) "All done." else if (all.any { it.must }) "The first ones make the lock work. The rest make it yours." else "None of these are needed. They make it yours.", pic = picFor("setup").takeIf { all.size <= 3 })
        all.forEachIndexed { i, t -> page.put(picRow(t.pic, t.title, t.sub, gold = i == 0, tap = t.tap), if (i == 0) 22 else 12) }
        if (all.isEmpty()) page.put(picRow(Pic.MORNING, "Back to my day", gold = true) { go(MainActivity.DAY) }, 22)
        page.put(link("Test the adhan and the lock", ink) { open("try") }, 14, WRAP)
    }

    // ---- calendars ----

    private fun calendars(): Unit = with(a) {
        val p = App.prefs; head("Calendars", "Classes, meetings and deadlines go on your day, and everything else is fit around them. Zawiya only reads them.")
        section("On this phone", "Anything your phone’s calendar shows, like Google or your school account.")
        if (!Calendars.allowed(this)) page.put(button("Let Zawiya see them", ink, true) { firstCalendar { allow(4, Manifest.permission.READ_CALENDAR) } }, 12)
        else {
            val all = Calendars.phone(this); if (all.isEmpty()) page.put(small("There are none on this phone yet.", ink), 10)
            all.groupBy { it.account }.forEach { (acc, l) -> page.put(label(acc, 14f, ink.gold, MEDIUM), 16); l.forEach { x -> page.put(switch(x.name, null, x.on, icon = rowTile(Pic.CALENDAR)) { Calendars.turn(x.id, it); Engine.tripsChanged() }) } }
        }
        section("From a link", "Canvas, Outlook, Google and most masjids give one. It usually ends in .ics.")
        p.links.forEach { l -> page.put(row {
            put(switch(l.name, if (l.error.isNotEmpty()) t("{0}. Showing the last copy", l.error) else t("Updated {0}", dayAnd(l.at)), l.on, icon = rowTile(Pic.CALENDAR)) { Calendars.turn(l, it); Engine.tripsChanged() }, 0, 0, WRAP, 1f)
            put(row { gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t("Remove {0}", l.name); background = press(); setOnClickListener { s.ask(t("Remove {0}?", l.name), "Its events leave your day. The calendar itself isn’t touched.", "Remove") { Calendars.remove(l); draw(true) } }; put(icon(R.drawable.ic_close, ink.soft, 20), 0, dp(20), dp(20)) }, 6, dp(48), dp(48))
        }, 6) }
        page.put(button("Paste a link", ink, p.links.isEmpty()) { firstCalendar { paste() } }, 14)
        if (p.links.isNotEmpty()) page.put(link("Refresh them now", ink) { s.say("Refreshing"); Calendars.refresh(true) { x -> s.say(x); draw(true) } }, 6, WRAP)
        page.put(link("Where do I find my link?", ink) { s.show {
            put(title("Finding your link", ink, 22f), 18)
            listOf("Canvas" to "Open Calendar on the website, then Calendar Feed, near the bottom right.", "Google Calendar" to "On a computer: Settings, pick the calendar, then “Secret address in iCal format”. Treat it like a password.", "Outlook" to "On the website: Settings, Calendar, Shared calendars, Publish, then copy the ICS link.", "A masjid" to "Look for “Subscribe” or “Add to calendar” on its events page.")
                .forEach { (t, x) -> put(label(t, 16f, ink.text, MEDIUM), 16); put(small(x, ink), 2) }
            put(small("Menus change now and then, so the names may differ a little.", ink), 16); put(button("Close", ink, false) { s.close() }, 16)
        } }, 0, WRAP)
        section("Your whole term"); page.put(picRow(picFor("semester"), "Check my semester", "Where classes meet the prayers, before they do") { open("semester") }.apply { tag = "semester" }, 12)
        section("Getting to class"); page.put(pills(listOf(5, 10, 15, 20, 30), p.leaveMin, { t("{0} min", it) }) { p.leaveMin = it; Engine.tripsChanged(); Beat.schedule(this); draw(true) }, 10); page.put(small("Kept free before anything that has a place.", ink), 8)
        val gone = App.store.hidden(); if (gone.isNotEmpty()) page.put(link(t("{0} cleared from your calendar", Reports.plural(gone.size, "thing")), ink) { open("clean") }.apply { tag = "clean" }, 14, WRAP)
    }

    private fun firstCalendar(go: () -> Unit) = a.turn("calendars", true, App.prefs.links.isNotEmpty() || Calendars.allowed(a), go)

    private fun paste() {
        val had = a.pasted()?.trim()?.takeIf { Regex("^(webcals?|https?)://\\S+$").matches(it) } ?: ""; val f = a.field(had, "https://… or webcal://…").apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }
        s.show { put(a.title("Paste a calendar link", ink, 22f), 18); put(f, 14); put(a.button("Add it", ink, true) { val u = f.text.toString().trim(); if (u.isEmpty()) { f.error = "Paste the link"; return@button }; s.close(); a.link(u) }, 18); put(a.button("Cancel", ink, false) { s.close() }, 10) }
    }

    // ---- masjid and times ----

    private fun again() { Engine.timesChanged(); Beat.schedule(a); GuardService.poke(); a.draw(true) }

    private fun methods(): Unit = with(a) {
        val p = App.prefs
        if (!p.picked) page.put(small("Picked for the country you’re in. Check it against your masjid.", ink), 8)
        Method.entries.chunked(3).forEach { l -> page.put(pills(l, p.method, { it.label }) { p.method = it; again() }, 10) }
        page.put(switch("Later Asr", "When a shadow is twice its length, as the Hanafi school holds", p.laterAsr, icon = rowTile(Pic.TIMES)) { p.laterAsr = it; again() }, 10)
    }

    /** Part of setting up: today's times, to hold up against the masjid's. */
    private fun times(): Unit = with(a) {
        head("Prayer times", "Hold these up against your masjid’s. If one is off by more than a few minutes, try another way below.")
        box { Engine.slots(Engine.date()).forEachIndexed { i, x -> if (i > 0) line(); put(row { minimumHeight = dp(52); put(label(x.prayer.label, 17f, ink.text, MEDIUM), 0, 0, WRAP, 1f); put(label(Engine.hm(x.adhan), 17f, ink.gold, MEDIUM), 12, WRAP) }) } }
        section("How they’re worked out"); methods()
        page.put(button("These are right", ink, true) { App.prefs.method = App.prefs.method; again(); back() }, 22)
    }

    private fun masjid(): Unit = with(a) {
        val p = App.prefs; head("Masjid and times")
        if (p.masajid.isEmpty()) page.put(small("Add the one you pray at. Zawiya knows you’ve arrived by its location.", ink), 14)
        p.masajid.forEachIndexed { i, m -> page.put(item(m.name, if (i == 0) "Your main one" else "Opens the phone too", ink, mini(Pic.MASJID, 44)) { places.masjid(m) }, if (i == 0) 16 else 2) }
        page.put(button(if (p.masajid.isEmpty()) "Add my masjid" else "Add another", ink, p.masajid.isEmpty()) { places.masjid(null) }, 12)
        masjidPage.links()
        val last = Engine.timetable().lastDay
        page.put(item("Iqamah times", iqamah.line(), ink, mini(Pic.CLOCK, 44)) { open("iqamah") }.apply { tag = "iqamah" }, 12)
        page.put(link("Load a timetable file", ink) { file(11, "*/*") }, 6, WRAP)
        section("Jumu’ah", if (p.jumuahAt.isEmpty() && last != null) "From your timetable." else "When the khutbah starts.")
        p.jumuahAt.forEachIndexed { i, t -> page.put(row { put(label(Say.clock(t), 17f, ink.text, MEDIUM), 0, 0, WRAP, 1f); fun to(x: LocalTime?) { p.jumuahAt = p.jumuahAt.toMutableList().also { if (x == null) it.removeAt(i) else it[i] = x }.sorted(); again() }; put(stepper("khutbah time", "", ink, { to(t.minusMinutes(5)) }) { to(t.plusMinutes(5)) }, 8, WRAP); put(link("Remove", ink) { to(null) }, 12, WRAP) }, 8) }
        page.put(link(if (p.jumuahAt.isEmpty()) "Set it myself" else "Add another", ink) { p.jumuahAt = (p.jumuahAt + (p.jumuahAt.lastOrNull()?.plusHours(1) ?: LocalTime.of(13, 0))).sorted(); again() }, 4, WRAP)
        section("How times are worked out", "Used on days your timetable doesn’t cover, and when you travel."); methods()
        section("Closing before iqamah", "When you’ve said you’re going to the masjid."); page.put(pills(listOf(20, 30, 40, 50), p.lead, { t("{0} min", it) }) { p.lead = it; GuardService.poke(); draw(true) }, 10)
        section("Getting there"); page.put(pills(listOf(5, 10, 15, 20, 30), p.masjidMin, { t("{0} min", it) }) { p.masjidMin = it; again() }, 10)
        section("Hijri date", "A moon sighting near you can be a day off."); page.put(row { put(label(Engine.kind(Engine.currentDay()).hijri?.label ?: "", 17f, ink.text, MEDIUM), 0, 0, WRAP, 1f); put(stepper("days", if (p.hijriShift == 0) "0" else String.format(Locale.US, "%+d", p.hijriShift), ink, if (p.hijriShift > -2) ({ p.hijriShift--; again() }) else null, if (p.hijriShift < 2) ({ p.hijriShift++; again() }) else null), 8, WRAP) }, 10)
    }

    // ---- his day ----

    private fun day(): Unit = with(a) {
        val p = App.prefs; head("Your day", pic = picFor("day"))
        if (p.shows("sleep")) { section("Sleep", "Bedtime is counted back from getting up for Fajr."); page.put(pills(listOf(6f, 6.5f, 7f, 7.5f, 8f), p.sleepHours, { if (it % 1f == 0f) t("{0} h", it.toInt()) else t("{0} h", it) }) { p.sleepHours = it; again() }, 10) }
        if (p.shows("open-time")) { section("Suggestions", "Small things from his day, offered in open time. You can always say not today."); page.put(pills(listOf(0, 1, 2, 3), p.suggestMax, { if (it == 0) "None" else "$it" }) { x -> turn("open-time", x > 0) { p.suggestMax = x; draw(true) } }, 10) }
        section("Travel", "Shorter prayers, and joining them if your school does. On its own, it follows how far you are from your masjid."); page.put(pills(listOf("auto", "on", "off"), p.travel, { when (it) { "auto" -> "On its own"; "on" -> "Travelling"; else -> "Never" } }) { p.travel = it; again() }, 10)
    }

    // ---- adhan and reminders ----

    private fun adhan(): Unit = with(a) {
        val p = App.prefs; head("Adhan and reminders", "What you hear, and when."); masjidPage.next()
        section("Before the adhan", "Time to finish up and make wudu. Not for Fajr, when you may be asleep."); page.put(pills(listOf(0, 5, 10, 20), p.before, { if (it == 0) "None" else t("{0} min", it) }) { p.before = it; Beat.schedule(this); draw(true) }, 10)
        section("Reminders")
        box {
            put(switch("The adhan", "A notification when each prayer comes in", p.adhanOn, icon = rowTile(Pic.ADHAN)) { p.adhanOn = it; Beat.schedule(this@with) }); line()
            put(item("Its sound", "Pick any adhan saved on this phone", ink, rowTile(Pic.TONE)) { leave(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName).putExtra(Settings.EXTRA_CHANNEL_ID, Notes.ADHAN)) }); line()
            put(item("Test the adhan and the lock", "And see when the last ones really came", ink, rowTile(picFor("try"))) { open("try") }.apply { tag = "try" }); line()
            if (p.shows("nudges")) { put(switch("Leaving and starting", "When it’s time to go to class, or begin something", p.nudges, icon = rowTile(Pic.BELL)) { on -> turn("nudges", on) { p.nudges = on; Beat.schedule(this@with) } }); line() }
            if (p.unloadAt != 0L) put(switch("Send each prayer to Unload", "A quiet notification your email forwarder can pick up", p.unloadNotes, icon = rowTile(Pic.LETTER)) { p.unloadNotes = it })
        }
        masjidPage.calls(); if (p.shows("after")) masjidPage.after()
    }

    // ---- what stays closed ----

    private fun closed(): Unit = with(a) {
        val p = App.prefs; head("What stays closed", "All day, not only at prayer.")
        page.put(switch("Reels and Shorts", "Closes them inside Instagram, YouTube, Facebook and TikTok’s site. The rest of those apps still work", p.reelsOff, icon = rowTile(picFor("reels"))) { on -> flip("reelsOff", on) }, 14)
        page.put(small("It goes by names inside those apps, so an update of theirs can break it.", ink), 2)
        section("Sites", "Closed in your browser, by the address bar.")
        p.sites.sorted().forEach { x -> page.put(item(x, null, ink, rowTile(picFor("sites")), link("Remove", ink) { p.sites = p.sites - x; GuardService.poke(); draw(true) })) }
        val f = field("", "example.com").apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }; page.put(f, 10)
        page.put(button("Keep it closed", ink, false) { val h = Sites.host(f.text.toString()); if (h == null) f.error = "Type a site, like example.com" else turn("closed", true) { p.sites = p.sites + h; GuardService.poke(); draw(true) } }, 10)
        section("Lowering the gaze")
        page.put(col { saying(Texts.gaze, ink) }, 12)
        val end = p.gazeEnds
        if (p.gazeOn && end != 0L && App.now() >= end) { p.gazeOn = false; p.gazeEnds = 0L }
        if (!p.gazeOn) {
            page.put(small("Closes adult sites. Turning it off takes as long as you choose now, so it can’t happen in a weak minute. Nothing is counted or saved, not even that it closed something.", ink), 16)
            page.put(pills(listOf(1, 12, 24, 72), p.gazeWait, { if (it == 1) "1 hour" else if (it == 72) "3 days" else t("{0} h", it) }) { p.gazeWait = it; draw(true) }, 12)
            page.put(picRow(picFor("gaze"), "Turn it on", t("Turning it off will take {0}", if (p.gazeWait == 1) "an hour" else if (p.gazeWait == 72) "3 days" else t("{0} hours", p.gazeWait)), gold = true) { turn("closed", true) { p.gazeOn = true; p.gazeEnds = 0L; GuardService.poke(); draw(true); s.say("On. May Allah make it easy.") } }, 14)
        } else if (p.gazeEnds == 0L) {
            page.put(label("It’s on.", 17f, ink.gold, MEDIUM), 16); page.put(picRow(Pic.TIMER, "Ask to turn it off", t("Takes {0}", Reports.dur(p.gazeWait * 3600))) { p.gazeEnds = App.now() + p.gazeWait * HOUR; draw(true) }, 12)
        } else { page.put(label(t("It turns off {0}.", dayAnd(p.gazeEnds)), 17f, ink.text, MEDIUM), 16); page.put(button("Keep it on", ink, true) { p.gazeEnds = 0L; draw(true) }, 12) }
        page.put(item("For every app, not only the browser", "Your phone’s private DNS can filter all of it", ink, rowTile(Pic.SHIELD)) { s.show {
            put(title("Filter the whole phone", ink, 22f), 18); put(body("In your phone’s settings, search for Private DNS, choose the hostname option, and type a family filter such as family.cloudflare-dns.com. It covers every app on any network. Zawiya doesn’t change this for you.", ink), 8)
            put(button("Copy that address", ink, true) { s.close(); copy("family.cloudflare-dns.com", "Copied.") }, 18); put(button("Close", ink, false) { s.close() }, 10)
        } }, 16)
        page.put(col { saying(Texts.glance, ink) }, 22)
    }

    // ---- strict mode ----

    private fun strict(): Unit = with(a) {
        val p = App.prefs; val owner = Owner.active(this)
        head("Strict mode", if (owner) "Full strength. Scrolling apps vanish while the phone is closed, and Zawiya can’t be uninstalled or force stopped." else "Keeps you out of the settings pages that could switch Zawiya off. To make scrolling apps vanish too, connect the phone to a computer once and follow the guide.", pic = picFor("strict"))
        if (!p.strict) page.put(picRow(picFor("strict"), "Turn it on", t("Turning it off again takes {0} hours", Engine.RELEASE_HOURS), gold = true) { turn("strict", true) { s.ask("Turn on strict mode?", t("You won’t be able to switch Zawiya off right away. When you ask, it takes {0} hours. Calls and the emergency exit still work.", Engine.RELEASE_HOURS), "Turn it on", "Not now") { p.strict = true; p.releaseAt = 0L; Owner.harden(this, true); draw() } } }, 22)
        else if (Engine.releaseReady()) { page.put(picRow(Pic.TICK, "Turn it off now", "The wait is over") { Engine.release(); draw() }, 22); page.put(button("Keep it on", ink, true) { p.releaseAt = 0L; draw() }, 10) }
        else if (p.releaseAt != 0L) { page.put(label(if (App.now() >= p.releaseAt) "The wait is over. Connect to the internet for a moment, so the time can be checked." else t("Turns off {0}. Come back then to confirm.", dayAnd(p.releaseAt)), 17f, ink.text, MEDIUM), 22); page.put(button("Keep it on", ink, true) { p.releaseAt = 0L; draw() }, 14) }
        else page.put(picRow(Pic.TIMER, "Ask to turn it off", t("Takes {0} hours", Engine.RELEASE_HOURS)) { Engine.askRelease(); draw() }, 22)
        if (owner) page.put(switch("Hide scrolling apps completely", "Off greys them out, which keeps their spot on your home screen", p.hideFeeds, icon = rowTile(Pic.EYE)) { p.hideFeeds = it; GuardService.poke() }, 18)
    }

    // ---- updates ----

    private fun updates(): Unit = with(a) {
        val p = App.prefs; val r = Updates.ready(this); val may = Updates.allowed(this)
        head("Updates", t("You have {0}. Zawiya can put in a newer version of itself, and everything you have stays.", version()), pic = picFor("updates").takeIf { r == null })
        if (r != null) page.put(card(ink) {
            put(label(t("{0} is ready", r.name), 19f, ink.text, BOLD)); put(small("Zawiya closes for a few seconds, and tells you when it’s done.", ink), 4)
            if (p.updateNews.isNotEmpty()) { put(label("What’s new", 15f, ink.gold, BOLD), 16); put(label(p.updateNews, 15.5f, ink.text), 5) }
            put(button("Update now", ink, true) { if (Updates.allowed(this@with)) { s.say("Updating"); Updates.install(this@with) { s.say(it) } } else letUpdate() }, 16)
        }, 20)
        if (!may) page.put(picRow(Pic.SHIELD, "Let Zawiya update itself", "Android asks for this once", gold = r == null) { letUpdate() }, 20)
        page.put(picRow(picFor("updates"), "Look for a new version", if (p.updateAt == 0L) "On the project’s page" else t("Last looked {0}. {1}", dayAnd(p.updateAt), p.updateSaid).trim(), gold = may && r == null) { s.say("Looking"); Updates.check(this, true) { said -> if (!isDestroyed) { draw(true); s.say(said) } } }, if (may) 20 else 12)
        page.put(switch("Look twice a day", "On Zawiya’s page on GitHub. It sends nothing about you", p.updateLook, icon = rowTile(Pic.CLOCK)) { p.updateLook = it }, 18)
        page.put(switch("Put it in without asking", "Never while the phone is closed, or while you’re in Zawiya", p.updateSelf, icon = rowTile(Pic.TICK)) { p.updateSelf = it }, 2)
        page.put(link("Update from a file", ink) { file(15, "*/*") }, 10, WRAP)
        page.put(small("It only takes a version signed by Zawiya. Strict mode lets updates through, and still keeps Zawiya from being removed.", ink), 8)
    }

    // ---- learned, data, lights ----

    private fun learned(): Unit = with(a) {
        val all = App.store.timed(); val pace = Learn.pace(all); head("What it learned", "Plain numbers from things you started and finished here. Nothing else.", pic = picFor("learned").takeIf { all.size <= 3 })
        page.put(label(if (all.size < Learn.ENOUGH) "Not enough yet" else if (pace == 1.0) "You take about what you plan" else t("Things take you {0} times what you plan", pace), 22f, ink.text, BOLD), 24)
        page.put(body(if (all.size < Learn.ENOUGH) t("It’s timed {0}. After {1}, it starts sizing your day from them. Tap a task and choose Start to time it.", Reports.plural(all.size, "thing"), Learn.ENOUGH) else t("So your day gives each one that much room. It goes by the middle of your last {0}.", minOf(all.size, 20)), ink), 8)
        if (all.isNotEmpty()) { section("Your last ones"); all.takeLast(8).reversed().forEach { page.put(row { minimumHeight = dp(44); put(label(t("Planned {0}", Reports.dur(it.planned * 60)), 16f, ink.text), 0, 0, WRAP, 1f); put(label(t("Took {0}", Reports.dur(it.took * 60)), 16f, ink.gold, MEDIUM), 12, WRAP) }) }; page.put(button("Forget all of it", ink, false) { s.ask("Forget what it learned?", "Your day goes back to the lengths you type.", "Forget it") { App.store.forgetTimed(); draw() } }, 20) }
    }

    private fun data(): Unit = with(a) {
        val day = Engine.currentDay(); head("Your data", "It’s all on this phone. A copy is a plain file, so keep it somewhere private. It includes your calendar links.", pic = picFor("data"))
        page.put(picRow(Pic.SAVE, "Save a copy", "Prayers, habits, tasks, places, everything", gold = true) { save("Zawiya copy $day.json", "application/json", Copy.save()) }, 22)
        page.put(picRow(Pic.FILE, "Bring a copy back", "For a new phone. It replaces what’s here") { file(14, "*/*") }, 12)
        page.put(picRow(Pic.CALENDAR, "Send today to another calendar", "A file any calendar app can open") { save("Zawiya $day.ics", "text/calendar", Copy.ics(Engine.planDay(day))) }, 12)
        page.put(small("The lights address, strict mode and lowering the gaze aren’t in a copy.", ink), 14)
    }

    private fun lights(): Unit = with(a) {
        val p = App.prefs; head("Lights", "Through Home Assistant. They change as a prayer’s time runs out, and go back once you’ve prayed.", pic = picFor("lights"))
        val f = field(p.homeUrl, "http://homeassistant.local:8123/api/webhook/…").apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI; textSize = 15f; id = android.view.View.generateViewId() }
        page.put(label("Webhook address", 15f, ink.soft, MEDIUM).apply { labelFor = f.id }, 22); page.put(f, 6)
        page.put(button("Save and test", ink, true) { val u = f.text.toString().trim(); if (u.isNotEmpty() && !u.startsWith("http://") && !u.startsWith("https://")) { f.error = "Start with http:// or https://"; return@button }; p.homeUrl = u; if (u.isEmpty()) s.say("Lights are off.") else turn("lights", true) { House.sendDay(App.now()); House.flush { r -> runOnUiThread { s.say(r) } } } }, 14)
        page.put(small("The guide has the file to add on the Home Assistant side.", ink), 12)
    }
}
