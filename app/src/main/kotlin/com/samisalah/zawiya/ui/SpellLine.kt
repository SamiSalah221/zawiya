package com.samisalah.zawiya.ui

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.HeartTexts
import com.samisalah.zawiya.core.Spell
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Words

/** Marks the line, so what comes under it still counts as sitting under the Arabic. */
internal const val SPELLED = "spelled"

/** The Arabic that's there to be said, and not only read: every dhikr, and the duas among the other texts. */
private val RECITED: Set<String> by lazy {
    (Adhkar.sets.flatMap { it.all + it.more } + HeartTexts.all).mapTo(HashSet()) { it.ar } + listOf(Texts.iftar, Texts.fed, Texts.journey, Texts.light).map { it.ar }
}
fun recited(ar: String): Boolean = ar in RECITED

/**
 * A spelled line, ready to show: it may also wrap after each hyphen, by way of a space with no width, so a long joined word
 * on large text isn’t cut in the middle. For showing only, so anything that shows what Spell.say gives goes through this.
 */
fun breakAtHyphens(said: String): String = said.replace("-", "-\u200b")

/** How to say the Arabic just above, in the person's own letters. Nothing where it's off, or where it can't be worked out. */
fun LinearLayout.spelled(ar: String, ink: Ink, top: Int = 6) {
    if (!App.prefs.spellOn) return
    // a line that can't be worked out is left out, and never takes the screen down with it
    val s = runCatching { Spell.say(ar, Words.lang) }.getOrNull() ?: return
    put(context.spelling(s, ink), top)
}

private fun Context.spelling(s: String, ink: Ink): TextView = label(breakAtHyphens(s), 15f, ink.soft) {
    tag = SPELLED; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO // the Arabic is read out already
    textDirection = View.TEXT_DIRECTION_LTR; textLocale = Words.lang.locale
}
