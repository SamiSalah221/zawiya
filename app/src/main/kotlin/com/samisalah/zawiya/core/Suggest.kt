package com.samisalah.zawiya.core

import java.net.URLEncoder

/** The suggestions box. Everything goes to the project's page on GitHub, where anyone can read it, add to it and vote. */
object Suggest {
    /** [form] is the file in .github/ISSUE_TEMPLATE, and [box] the name of its main field. */
    enum class Kind(val label: String, val ask: String, val form: String, val box: String, val title: String) {
        IDEA("An idea", "What would make this better for you?", "1-idea.yml", "idea", "Idea: "),
        WRONG("Something’s wrong", "What happened, and what did you expect?", "2-problem.yml", "problem", "Problem: "),
        TEXT("A hadith or a dua", "Which one, what’s wrong, and where you saw the right one", "3-text.yml", "text", "Text: "),
        MASJID("My masjid’s times", "The masjid, its city, and where it posts its times", "4-masjid.yml", "masjid", "Masjid: ")
    }

    /** Opens the right form with everything already written in it. Long ones are cut to what a link can carry. */
    fun link(k: Kind, words: String, app: String, phone: String): String {
        fun e(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        var w = words.trim(); while (e(w).length > MAX) w = w.dropLast(maxOf(1, w.length / 20))
        // a letter can be two characters long, and half of one breaks the link
        if (w.isNotEmpty() && w.last().isHighSurrogate()) w = w.dropLast(1)
        return "${Update.HOME}/issues/new?template=${k.form}&title=${e(title(k, w))}&${k.box}=${e(w)}" + if (k == Kind.WRONG) "&version=${e(app)}&phone=${e(phone)}" else ""
    }

    fun title(k: Kind, words: String): String = k.title + words.trim().lineSequence().first().let { l -> if (l.length <= 70) l else l.take(70).substringBeforeLast(' ') + "…" }

    /** What's been opened for votes, most wanted first. */
    const val VOTES = "https://github.com/${Update.REPO}/issues?q=is%3Aissue+is%3Aopen+label%3Avote+sort%3Areactions-%2B1-desc"
    private const val MAX = 5500
}
