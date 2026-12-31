package com.samisalah.zawiya.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Chronometer
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Following
import com.samisalah.zawiya.core.Arrive
import com.samisalah.zawiya.core.Adhans
import com.samisalah.zawiya.core.Cities
import com.samisalah.zawiya.core.City
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Saying
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AtMasjid
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.LevelStart
import com.samisalah.zawiya.guard.Levelled
import com.samisalah.zawiya.guard.MasjidNotes
import com.samisalah.zawiya.guard.Where

/** What happens at the masjid, which adhan calls, and which city it's all for. */
internal class MasjidPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private val p get() = App.prefs
    private fun c(i: Int) = POINTS[i].second
    private fun box(f: LinearLayout.() -> Unit): View = with(a) { page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); f() }, 12) }
    private fun LinearLayout.line() = put(a.rule(ink), 0, FILL, a.dp(1))

    // ---- at the masjid ----

    fun room(): Unit = with(a) {
        AtMasjid.again(this)
        head("At the masjid", "When you reach a masjid you saved around a prayer’s time, Zawiya notices by itself. You don’t have to say you’re going.")
        masjidCard(ink) { draw(true) }?.let { page.put(it, 20) }
        if (p.masajid.isEmpty()) page.put(picRow(Pic.MASJID, "Add my masjid", "So Zawiya knows where it is", gold = true) { places.masjid(null) }, 20)
        else {
            if (!GuardService.running || !has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
                page.put(small("It can’t look for you yet. It needs the prayer lock switched on, and location allowed all the time.", ink), 16)
                page.put(link("See what’s missing", ink) { open("setup") }, 0, WRAP)
            }
            if (!p.quietOn && !p.quietAsked) page.put(card(ink) {
                put(label("Let your phone go quiet by itself?", 18f, ink.text, BOLD)); put(small("It turns on Do Not Disturb when you arrive. When you leave, the sound comes back the way it was.", ink), 4)
                put(button("Yes, go quiet there", ink, true) { LevelStart.onlyAtMasjid(); turn("atmasjid", true) { quietly(true) } }, 16); put(button("Not now", ink, false) { p.quietAsked = true; draw(true) }, 10)
            }, 20)
        }
        box {
            put(switch("Silence my phone", "Do Not Disturb when you arrive, and the sound back when you leave", p.quietOn, icon = rowTile(Pic.MOON)) { on -> LevelStart.onlyAtMasjid(); turn("atmasjid", on) { quietly(on) } }); line()
            put(switch("The duas", "For going in and for going out", p.duasOn && p.shows("atmasjid"), icon = rowTile(Pic.DUAS)) { on -> LevelStart.onlyAtMasjid("duas"); turn("atmasjid", on) { p.duasOn = on; Beat.schedule(this@with) } }); line()
            put(switch("Countdown to iqamah", "On your day, and in a notification", p.countOn && p.shows("atmasjid"), icon = rowTile(Pic.TIMER)) { on -> LevelStart.onlyAtMasjid("count"); turn("atmasjid", on) { p.countOn = on; Beat.schedule(this@with) } })
        }
        if (p.quietOn && !AtMasjid.allowed(this)) page.put(picRow(Pic.BELL, "Allow Do Not Disturb", "Android hasn’t let Zawiya use it yet", gold = true) { allowQuiet() }, 14)
        page.put(small("If your phone can’t tell that you left, the sound still comes back by itself, after 90 minutes at the most. It’s two hours for Jumu’ah, and two and a half for Isha in Ramadan.", ink), 14)
        page.put(small("Who can still ring is up to your phone’s own Do Not Disturb settings. If you change the sound yourself while you’re there, Zawiya leaves it alone.", ink), 10)
        section("What it reminds you of")
        for ((name, x) in listOf("Going in" to AtMasjid.goingIn.let { Saying(it.ar, it.en, it.cite) }, "Before you sit" to Arrive.two, "Going out" to AtMasjid.goingOut.let { Saying(it.ar, it.en, it.cite) })) { page.put(label(name, 15f, ink.gold, MEDIUM), 18); page.put(col { saying(x, ink) }, 4) }
        page.put(small("Scholars differ on praying these two rakat at some times, like while the khutbah is being given. Ask yours.", ink), 14)
        section("How often it looks")
        page.put(small("Around a prayer it looks at where you are every 5 minutes, and less often when you’re far away. It starts 45 minutes before iqamah and stops 30 minutes after. On Friday it starts an hour before the khutbah. The rest of the day it’s once an hour, the same as always. None of it is sent anywhere.", ink), 6)
        page.put(small("If your home is right next to the masjid, your phone can’t always tell one from the other.", ink), 10)
    }

    fun quietly(yes: Boolean) {
        p.quietAsked = true; AtMasjid.quietly(a, yes); a.draw(true)
        if (yes && !AtMasjid.allowed(a)) s.ask("One switch in your phone’s settings", "Android only lets an app use Do Not Disturb once you say so. On the next page, find Zawiya and switch it on, then come back.", "Open that page", "Not now") { allowQuiet() }
    }
    private fun allowQuiet() = try { a.leave(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) } catch (e: Exception) { s.say("Your phone doesn’t have that page.") }

    /** On top of the day while he's there, and a note when the picked city is on another clock. */
    fun onDay(): Unit = with(a) {
        masjidCard(ink) { draw(true) }?.let { v -> page.put(col { pad(dp(14), dp(4), dp(14), dp(12)); put(v) }) }
        if (Where.clockOff()) page.put(col { pad(dp(18), dp(2), dp(18), dp(8)); clockNote(this) })
    }

    private fun clockNote(l: LinearLayout) { Where.city?.let { l.put(a.label(t("Your phone’s clock isn’t on {0}’s time, so prayer times will look off until it is.", Where.name(it)), 14.5f, ink.gold)); l.put(a.link("Change the city", ink) { city() }, 0, WRAP) } }

    // ---- in "Masjid and prayer times" ----

    fun links(): Unit = with(a) {
        page.put(item("At the masjid", if (p.quietOn) "Goes quiet, the duas, a countdown" else "The duas, and a countdown to iqamah", ink, rowTile(picFor("at-masjid"))) { open("at-masjid") }.apply { tag = "at-masjid" }, 14)
        section("Where you are"); val x = Where.city
        if (x == null) {
            page.put(small("Prayer times follow your phone. If you’d rather not use location, type your city.", ink), 4)
            page.put(picRow(Pic.HOME, "Type my city", "No location and no internet needed") { city() }, 12)
        } else {
            page.put(label(Where.name(x), 18f, ink.text, MEDIUM), 10); Where.about(x).let { if (it.isNotEmpty()) page.put(small(it, ink), 1) }
            page.put(small("You picked this one, so it holds until you follow your phone again.", ink), 6)
            if (Where.clockOff()) page.put(col { clockNote(this) }, 10) else page.put(link("Change the city", ink) { city() }, 2, WRAP)
            page.put(picRow(Pic.PIN, "Follow where I am", "Uses your phone’s location again") { follow() }, 8)
        }
    }

    private fun follow() {
        if (!a.has(Manifest.permission.ACCESS_FINE_LOCATION)) { a.allow(1, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION); return }
        s.say("Finding you"); a.here { l -> if (a.isDestroyed) return@here; if (l == null) s.say("Couldn’t find you. Try again by a window.") else { Where.follow(l); a.draw(true); s.say("Prayer times follow you again.") } }
    }

    // ---- finding a city ----

    fun city() {
        var all: Cities? = null; val f = a.field("", "Type a city"); val list = a.col()
        fun look() {
            val q = f.text.toString(); list.removeAllViews(); if (Cities.fold(q).length < 2) return
            val r = all?.find(q, Words.lang.locale, 12) ?: run { list.put(a.small("Getting the list ready", ink), 10); return }
            if (r.isEmpty()) list.put(a.small("Nothing by that name. Try another spelling, or the closest bigger town.", ink), 10)
            val arabic = Words.lang.rtl || q.any { it in '\u0600'..'\u06ff' }; val same = r.groupingBy { Where.name(it, arabic) to it.cc }.eachCount()
            r.forEachIndexed { i, x -> val n = Where.name(x, arabic)
                if (i > 0) list.put(a.rule(ink), 0, FILL, a.dp(1))
                list.put(a.item(n, if (same.getValue(n to x.cc) > 1) Where.about(x, true) else Where.about(x), ink, a.rowTile(Pic.PIN)) { s.close(); pick(x, n) }, if (i == 0) 6 else 0) }
        }
        s.show {
            put(a.title("Where are you?", ink, 22f), 18); put(a.small("Any town of about 5,000 people or more. The list is inside Zawiya, so nothing is sent anywhere.", ink), 5); put(f, 14); put(list, 4)
            put(a.button("Cancel", ink, false) { s.close() }, 16)
        }
        f.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable) = look()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
        })
        f.requestFocus(); f.postDelayed({ a.getSystemService(InputMethodManager::class.java)?.showSoftInput(f, 0) }, 220)
        // read once for each search, and let go of when this closes
        Thread { val x = try { Where.read(a) } catch (e: Exception) { null }; a.runOnUiThread { if (f.isAttachedToWindow) { all = x; if (x == null) s.say("Couldn’t open the list of cities.") else look() } } }.start()
    }

    private fun pick(x: City, name: String) {
        Where.pick(x); a.draw(true)
        s.say(if (Where.clockOff()) t("Set to {0}. Your phone’s clock is on another time, so prayer times will look off until it changes.", name) else t("Set to {0}. Check the times against a masjid there.", name))
    }

    // ---- the adhan ----

    private fun coming(): Slot? = Adhans.next(App.now(), Engine.around(App.now()))

    private fun skip(x: Slot, yes: Boolean) {
        val was = p.skipAdhan; p.skipAdhan = if (yes) x.key else ""; Beat.schedule(a); a.draw(true)
        s.say(if (yes) t("{0} won’t call this time. The lock and the prayer stay the same.", x.label) else t("{0} will call.", x.label), "Undo") { p.skipAdhan = was; Beat.schedule(a); a.draw(true) }
    }

    /** The next adhan, with one tap to not hear it. */
    fun next(): Unit = with(a) {
        if (!p.placed || !p.adhanOn) return@with
        val x = coming() ?: return@with; val off = !Adhans.sounds(x, p.skipAdhan)
        page.put(card(ink) {
            put(label(t("{0} is next, at {1}", x.label, Engine.hm(x.adhan)), 18f, ink.text, BOLD))
            put(small(if (off) "This one won’t call. The phone still closes for the prayer, as usual." else "Not a good time for a sound? Skip only this one. The phone still closes for the prayer, as usual.", ink), 4)
            put(button(if (off) "Let it call" else "Skip this adhan", ink, false) { skip(x, !off) }, 14)
        }, 20)
    }

    /** The same, in the panel that opens from a prayer on the day. Only for the next one. */
    fun skipRow(x: Slot): Sheets.Row? {
        if (!p.adhanOn || x.key != coming()?.key) return null
        val off = !Adhans.sounds(x, p.skipAdhan)
        return Sheets.Row(if (off) "Let this adhan call" else "Skip this adhan", if (off) "It’s set to stay silent" else "Only its sound, and only this once. The lock and the prayer stay the same", R.drawable.ic_adhan, c(1)) { skip(x, !off) }
    }

    /** The adhkar that come up once a prayer is done. */
    fun after(): Unit = with(a) {
        section("After you pray")
        if (p.adhkar == "none") { page.put(small("Adhkar are off on the Apps tab, so nothing comes up.", ink), 4); return@with }
        fun set(f: () -> Unit) { f(); Beat.schedule(this); draw(true) }
        box {
            put(switch("Bring up the adhkar", "At home, as soon as you say you’ve prayed. At the masjid, a while after iqamah", p.afterOn, icon = rowTile(Pic.BEADS)) { on -> turn("after", on) { set { p.afterOn = on } } })
        }
        if (!p.afterOn) return@with
        page.put(label("How long after iqamah", 16f, ink.text, MEDIUM), 16)
        page.put(pills(Following.WAITS, p.afterMin, { t("{0} min", it) }) { set { p.afterMin = it } }, 10)
        page.put(small("At the masjid it never makes a sound. It’s in your notifications, and on the screen when you pick up the phone. On Friday it waits until the prayer after the khutbah is over.", ink), 10)
    }

    fun calls(): Unit = with(a) {
        section("Fajr")
        box {
            put(switch("Its own sound for Fajr", "A different adhan for the early one", p.fajrOwn, icon = rowTile(Pic.MORNING)) { p.fajrOwn = it; if (it) MasjidNotes.fajr(this@with); draw(true) })
            if (p.fajrOwn) { line(); put(item("Fajr’s sound", "Pick any adhan saved on this phone", ink, rowTile(Pic.VOICE)) { leave(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName).putExtra(Settings.EXTRA_CHANNEL_ID, MasjidNotes.FAJR)) }) }
        }
        section("Before iqamah")
        if (p.masajid.isEmpty()) { page.put(small("Add your masjid, and Zawiya can tell you before its iqamah.", ink), 4); page.put(link("Add my masjid", ink) { places.masjid(null) }, 0, WRAP); return@with }
        page.put(pills(listOf(0, 5, 10, 15), p.iqamahMin, { if (it == 0) "None" else t("{0} min", it) }) { p.iqamahMin = it; Beat.schedule(this); draw(true) }, 10)
        page.put(small("Not when you’re already there, when you’ve prayed, or when you said you’re praying at home. When iqamah comes right after the adhan, as at Maghrib, the adhan tells you.", ink), 10)
    }
}

/** The visit the card is about, while there is something to say about it. */
internal fun visitShown(now: Long = App.now()): Arrive.Visit? = AtMasjid.visit?.takeIf { v -> v.on(now) || (v.left != 0L && now - v.left in 0..10 * MIN && v.came && Levelled.duas) }

/**
 * The masjid he's at: how long until iqamah, the dua, and whether the phone is quiet. Null when he isn't at one. The closed phone shows it too, and [gate]
 * is what it's asking there, so he can say he's here for that prayer with one tap.
 */
internal fun Context.masjidCard(ink: Ink, gate: Gate? = null, done: () -> Unit): View? {
    val now = App.now(); val v = visitShown(now) ?: return null; val p = App.prefs
    val out = v.left != 0L && now - v.left in 0..10 * MIN
    val x = AtMasjid.slot(v); val name = x?.label ?: ""
    fun LinearLayout.leaving() { put(label("On your way out", 17f, ink.text, MEDIUM)); put(col { AtMasjid.goingOut.let { saying(Saying(it.ar, it.en, it.cite), ink) } }, 8) }
    return card(ink) {
        layoutParams = LinearLayout.LayoutParams(FILL, WRAP).apply { bottomMargin = dp(18) }
        if (out) { leaving(); return@card }
        put(label(t("You’re at {0}", v.masjid), 17f, ink.text, MEDIUM))
        if (Levelled.count && v.at > now) {
            put(label(if (v.jumuah) "The khutbah starts in" else t("{0} iqamah in", name), 14.5f, ink.soft), 8)
            put(Chronometer(this@masjidCard).apply {
                isCountDown = true; base = SystemClock.elapsedRealtime() + v.at - now; typeface = BOLD; textSize = 40f; setTextColor(ink.gold)
                setOnChronometerTickListener { if (App.now() >= v.at) { it.stop(); it.text = t("It has started") } else it.text = Say.count(it.base - SystemClock.elapsedRealtime()) }; start()
            })
        } else if (v.at <= now) put(label("It has started", 14.5f, ink.soft), 2)
        if (Levelled.duas && v.came) {
            if (now < v.at + 10 * MIN) {
                put(col { AtMasjid.goingIn.let { saying(Saying(it.ar, it.en, it.cite), ink) } }, 12)
                if (v.at - now > 3 * MIN) put(label(t("Pray two rakat before you sit. {0}", Say.cite(Arrive.two.cite)), 14.5f, ink.text), 10)
            } else put(col { leaving() }, 14)
        }
        val s = when (gate) { is Gate.Ask -> gate.slot; is Gate.PrayHome -> gate.slot; else -> null }
        if (s != null && s.key == v.key) put(picRow(Pic.TICK, t("I’m here for {0}", name), "Your phone opens, and it’s logged after iqamah", gold = true) { AtMasjid.praying(v); done() }, 14)
        if (AtMasjid.quiet) { put(small(t("Your phone is quiet. The sound comes back when you leave, or at {0} at the latest.", Engine.hm(v.until)), ink), 12); put(link("Bring the sound back now", ink) { AtMasjid.loud(context); done() }, 0, WRAP) }
    }
}
