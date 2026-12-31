package com.samisalah.zawiya.ui

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Sizes
import com.samisalah.zawiya.core.Spell
import com.samisalah.zawiya.core.Words

/** How large the Arabic is set, and the meaning under it, with a real dhikr that changes as they're tapped. */
internal class ReadingPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page

    fun draw(): Unit = with(a) {
        val p = App.prefs; val y = Adhkar.sets.first { it.id == "morning" }.all.first { it.id == "noharm" }; val steps = Sizes.STEPS.indices.toList()
        head("Reading size", "For every dua, hadith and ayah in Zawiya, and on the closed phone.")
        section("The Arabic"); page.put(pills(steps, p.arabicStep, { Sizes.STEPS[it] }) { p.arabicStep = it; draw(true) }, 12)
        if (Say.meaning(y.en)) { section("Its meaning"); page.put(pills(steps, p.meaningStep, { Sizes.STEPS[it] }) { p.meaningStep = it; draw(true) }, 12) }
        if (Spell.can(Words.lang)) {
            section("How to say it")
            page.put(switch("Show how to say it", "The Arabic written in your own letters, under it", p.spellOn, ink) { on -> turn("spelling", on) { p.spellOn = on; draw(true) } }, 4)
            if (p.spellOn) page.put(small("A doubled vowel, like aa, is held longer. ‘ and ’ are small catches in the throat.", ink), 4)
        }
        page.put(card(ink) {
            put(label(y.name, 16.5f, ink.text, BOLD)); put(arabic(y.ar, ink.text, 26f), 6); spelled(y.ar, ink)
            if (Say.meaning(y.en)) put(label(y.en, 15f, ink.soft), 8)
            put(label(Say.cite(y.cite), 13.5f, ink.gold, MEDIUM), 8)
        }, 26)
        page.put(small("Your phone’s own text size still counts on top of this.", ink), 14)
        section("Look"); page.put(pills(listOf("sun", "light", "dark"), p.look, { when (it) { "sun" -> "With the sun"; "light" -> "Light"; else -> "Dark" } }) { p.look = it; draw(true) }, 12)
    }
}
