package com.samisalah.zawiya.ui

import android.view.Gravity
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hijri
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Recital
import com.samisalah.zawiya.core.Recited
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Suggest
import com.samisalah.zawiya.core.Told
import com.samisalah.zawiya.core.t
import java.time.LocalDate

private fun recitals(prayer: Prayer, date: LocalDate, jumuah: Boolean): List<Recital> = Recited.of(prayer, date, jumuah, Hijri.of(date, App.prefs.hijriShift))

/** The one quiet line on a prayer's sheet. */
internal fun recitedRow(a: MainActivity, x: Slot): Sheets.Row =
    Sheets.Row("What the Prophet ﷺ recited", recitals(x.prayer, x.date, x.jumuah).first().brief, R.drawable.ic_quran, POINTS[1].second) {
        a.open("recited ${if (x.jumuah) "jumuah" else x.prayer.id} ${x.date}")
    }

/**
 * What the Prophet ﷺ is reported to have recited. [what] is a prayer and its day, one time's name, or nothing for all of them.
 * It tells and never asks anything of anyone: behind an imam the choice isn't theirs.
 */
internal class RecitedPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page

    fun room(what: String): Boolean {
        if (what.isEmpty()) { all(); return true }
        val part = what.split(' ')
        if (part.size == 1) { show(listOf(Recited.get(what) ?: return false), false); return true }
        val jumuah = part[0] == "jumuah"
        val prayer = if (jumuah) Prayer.DHUHR else Prayer.entries.firstOrNull { it.id == part[0] } ?: return false
        show(recitals(prayer, LocalDate.parse(part[1]), jumuah), true)
        return true
    }

    private fun all(): Unit = with(a) {
        head("What he recited", "By prayer and by time, as the reports have it.")
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            Recited.all.forEachIndexed { i, x -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(item(x.title, x.said, ink) { open("recited ${x.id}") }) }
        }, 18)
        page.put(small("In the six books Zawiya searched, no report gives each day of the week its own surah.", ink), 14)
        foot("What he recited")
    }

    private fun show(list: List<Recital>, prayed: Boolean): Unit = with(a) {
        val first = list.first()
        head(first.title, first.said)
        if (prayed) page.put(small("Behind an imam you don’t choose. This is only what’s reported, so you know it when you hear it.", ink), 10)
        list.forEachIndexed { i, x ->
            if (i > 0) section(x.title, x.said)
            x.told.forEach { page.put(report(it), 14) }
            if (x.length.isNotEmpty()) {
                section("How long he recited", top = 24)
                x.length.forEach { page.put(report(it), 14) }
            }
        }
        if (prayed) page.put(button("Every prayer and time", ink, false) { open("recited") }, 26)
        foot(first.title)
    }

    private fun report(x: Told): LinearLayout = with(a) {
        card(ink) {
            pad(dp(18), dp(14), dp(18), dp(16))
            if (x.surahs.isNotEmpty()) put(label(x.surahs.joinToString(if (RTL) "، " else ", ") { t(Recited.names.getValue(it)) }, 19f, ink.gold, BOLD))
            if (x.verses.isNotEmpty()) put(label(t("Verses {0}", x.verses), 14f, ink.soft), 2)
            if (x.surahs.isNotEmpty()) put(label(if (x.habit) "Reported as something he used to do" else "Reported as something he did, not as a habit", 13.5f, ink.soft), 3)
            put(arabic(x.ar, ink.text, 22f), 10)
            if (Say.meaning(x.en)) put(label(x.en, 15.5f, ink.text), 10)
            put(label(Say.cite(x.cite), 14f, ink.soft, MEDIUM), 10)
            // the two Sahih books need no grading of their own
            if (x.grades.isEmpty()) put(label("Sahih, authentic", 14f, ink.soft), 2)
            else x.grades.forEach { (who, said) -> put(row { gravity = Gravity.TOP; put(label(who, 14f, ink.soft, MEDIUM), 0, 0, WRAP, .8f); put(label(said, 14f, ink.soft), 12, 0, WRAP, 1f) }, 4) }
        }
    }

    private fun foot(about: String): Unit = with(a) {
        page.put(small("Weak and disputed reports are left out. The English is Zawiya’s own, for the meaning. No scholar has checked this page yet.", ink), 22)
        page.put(link("Something wrong here? Tell us", ink) { a.suggest(Suggest.Kind.TEXT, t("{0}: ", t(about))) }, 8, WRAP)
    }
}
