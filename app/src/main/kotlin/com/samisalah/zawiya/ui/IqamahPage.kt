package com.samisalah.zawiya.ui

import android.text.InputType
import android.view.Gravity
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.IqRule
import com.samisalah.zawiya.core.Iqamah
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.MasjidTimes
import java.time.Instant
import java.time.LocalTime

/** When each prayer starts at the masjid: followed from what the masjid posts, or set by hand. */
internal class IqamahPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private fun again() { Engine.timesChanged(); Engine.tripsChanged(); Beat.schedule(a); GuardService.poke(); a.draw(true) }

    /** One line for the masjid's own page. */
    fun line(): String = when {
        MasjidTimes.id() != null -> if (App.prefs.liveAt == 0L) "Followed live" else t("Followed live. Checked {0}", ago())
        App.prefs.iqamahMine.any { it != null } -> t("Set by you")
        Engine.timetable().lastDay != null -> t("From your timetable, until {0}", Say.short(Engine.timetable().lastDay!!))
        else -> t("Set each prayer, or follow your masjid")
    }
    private fun ago(): String { val at = App.prefs.liveAt; if (at == 0L) return t("not yet"); val d = Engine.date(at); val n = Engine.date(System.currentTimeMillis())
        return if (d == n) t("today at {0}", Engine.hm(at)) else if (d == n.minusDays(1)) t("yesterday at {0}", Engine.hm(at)) else Say.short(d) }

    fun draw(): Unit = with(a) {
        val p = App.prefs; val today = Engine.date(); val tt = Engine.timetable(); val live = MasjidTimes.id() != null; val slots = Engine.slots(today)
        head("Iqamah", "Every masjid sets its own, and moves them through the year.", pic = picFor("iqamah").takeIf { p.masajid.isEmpty() })
        if (p.masajid.isEmpty()) { page.put(button("Add my masjid", ink, true) { places.masjid(null) }, 20); return@with }

        page.put(card(ink) {
            pad(dp(18), dp(4), dp(10), dp(4))
            Prayer.entries.forEachIndexed { i, x ->
                if (i > 0) put(rule(ink), 0, FILL, dp(1)); val sl = slots[i]; val mine = p.iqamahMine[i]; val iq = sl.iqamahs.firstOrNull()
                val r = mine ?: tt.rows[today]?.let { how(i) } ?: tt.rules?.get(i)
                put(item(x.label, (when {
                    sl.jumuah -> t("Jumu’ah today")
                    r == null -> t("About {0} after the adhan", Reports.plural(p.gaps[i], "minute"))
                    r.at == null -> t("{0} after the adhan", Reports.plural(r.after, "minute"))
                    iq != null && Engine.date(iq) == today && Instant.ofEpochMilli(iq).atZone(Engine.zone).toLocalTime() != r.at -> t("Posted as {0}, but the adhan has reached it", Say.clock(r.at))
                    else -> t("Set, until they move it")
                }) + if (mine != null) t(". Set by you") else "", ink, skyTile(com.samisalah.zawiya.core.Hours.of(x.id)), row {
                    put(label((if (sl.estimated) t("about ") else "") + if (iq == null) "" else Engine.hm(iq), 17f, ink.gold, MEDIUM), 0, WRAP); put(icon(R.drawable.ic_next, ink.soft, 18), 6, WRAP)
                }) { set(x) })
            }
        }, 20)

        if (live) {
            val next = Iqamah.coming(tt.rows, today)
            if (next.isNotEmpty()) {
                section("Coming up", "What your masjid has posted so far. It can still change.")
                page.put(card(ink) { pad(dp(18), dp(12), dp(18), dp(12)); next.groupBy { it.on }.entries.take(6).forEachIndexed { i, (d, l) -> put(row { put(label(Say.short(d), 15.5f, ink.soft), 0, dp(96)); put(label(l.joinToString(t(", ")) { t("{0} {1}", it.prayer.label, Say.clock(it.to)) }, 16f, ink.text, MEDIUM), 10, 0, WRAP, 1f) }, if (i == 0) 0 else 10) } }, 12)
            }
            section("Followed live", t("From the times {0} posts on Masjidal. Zawiya looks twice a day, and keeps the last ones for when there’s no internet. Checked {1}.", p.masajid[0].name, ago()))
            page.put(button("Check now", ink, false) { s.say("Looking"); MasjidTimes.look(true) { m -> if (!isDestroyed) { s.say(m); draw(true) } } }, 12)
            page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); put(switch("Tell me when one moves", "The evening before, or right away if it’s sudden", p.iqamahNews, icon = rowTile(Pic.BELL)) { p.iqamahNews = it }) }, 14)
            page.put(link("Stop following it", ink) { s.ask("Stop following your masjid?", "The times it posted go away, and you set each prayer yourself.", "Stop following it") { MasjidTimes.stop(); draw(true) } }, 8, WRAP)
        } else {
            section("Follow your masjid", "If it posts its times on Masjidal or Athan+, Zawiya can keep up with them by itself. Paste its website, or the link to its times.")
            val f = field("", "yourmasjid.org").apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }; page.put(f, 12)
            page.put(button("Find it", ink, true) { if (f.text.isBlank()) { f.error = t("Paste a link first"); return@button }; s.say("Looking"); MasjidTimes.find(f.text.toString()) { got, why -> if (isDestroyed) return@find; if (got == null) s.ask("Not found", why, "OK", "Close") {} else sure(got) } }, 12)
            page.put(small("If it isn’t there, tap a prayer above and set it once. You’d change it here when they do.", ink), 12)
        }
    }

    /** How today's posted time is meant: a time that stays, or one that follows the adhan. */
    private fun how(i: Int): IqRule? { val d = Engine.date(); val r = Engine.timetable().rows; return Iqamah.learn((-3L..2L).mapNotNull { x -> r[d.plusDays(x)]?.let { d.plusDays(x) to it } }.toMap())?.get(i)?.let { q -> if (q.at == null) q else IqRule(r[d]!!.iqamah[i]) } }

    private fun sure(f: MasjidTimes.Found) = s.show {
        put(a.title(f.posted.name.ifEmpty { t("This masjid") }, ink, 22f), 18); if (f.posted.address.isNotEmpty()) put(a.body(f.posted.address, ink), 4)
        val r = f.posted.rows[Engine.date()] ?: f.posted.rows.values.first()
        put(a.card(ink) { pad(a.dp(18), a.dp(10), a.dp(18), a.dp(10)); Prayer.entries.forEachIndexed { i, x -> put(a.row { minimumHeight = a.dp(36); put(a.label(x.label, 16f, ink.text), 0, 0, WRAP, 1f); put(a.label(Say.clock(r.iqamah[i]), 16f, ink.gold, MEDIUM), 10, WRAP) }) } }, 16)
        put(a.button("This is my masjid", ink, true) { s.close(); MasjidTimes.follow(f); a.draw(true); s.say("Following it.") }, 18); put(a.button("It isn’t", ink, false) { s.close() }, 10)
    }

    /** Setting one prayer by hand: the masjid's way, a time that stays, or minutes after the adhan. */
    private fun set(x: Prayer) {
        val i = x.ordinal; val known = Engine.timetable().rules != null
        fun put(r: IqRule?) { App.prefs.iqamahMine = App.prefs.iqamahMine.toMutableList().also { it[i] = r }; again() }
        fun now(): IqRule = Engine.slots(Engine.date())[i].let { sl -> IqRule(Instant.ofEpochMilli(sl.iqamahs.first { true }).atZone(Engine.zone).toLocalTime()) }
        fun open(): Unit = s.show {
            val r = App.prefs.iqamahMine[i]; val way = if (r == null) "" else if (r.at != null) "at" else "after"
            put(a.title(t("{0} iqamah", x.label), ink, 22f), 18)
            put(a.pills(listOf("", "at", "after"), way, { when (it) { "" -> if (known) "As my masjid posts it" else "Not set"; "at" -> "At a set time"; else -> "After the adhan" } }) { put(when (it) { "" -> null; "at" -> now(); else -> IqRule(null, App.prefs.gaps[i]) }); open() }, 16)
            if (r?.at != null) { put(a.row { gravity = Gravity.CENTER; put(a.stepper("iqamah time", Say.clock(r.at), ink, { put(IqRule(r.at.minusMinutes(5))); open() }) { put(IqRule(r.at.plusMinutes(5))); open() }, 0, WRAP) }, 18); put(a.small("It stays at this time until you change it here.", ink), 12) }
            if (r != null && r.at == null) { put(a.row { gravity = Gravity.CENTER; put(a.stepper("minutes after the adhan", t("{0} min", r.after), ink, if (r.after > 0) ({ put(IqRule(null, r.after - 1)); open() }) else null) { put(IqRule(null, (r.after + 1).coerceAtMost(90))); open() }, 0, WRAP) }, 18); put(a.small("It moves with the adhan every day.", ink), 12) }
            put(a.button("Done", ink, true) { s.close(); a.draw(true) }, 22)
        }
        open()
    }
}
