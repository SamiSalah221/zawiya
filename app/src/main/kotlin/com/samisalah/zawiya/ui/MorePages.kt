package com.samisalah.zawiya.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.App
import android.widget.LinearLayout
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Suggest
import com.samisalah.zawiya.core.Update
import com.samisalah.zawiya.core.t

/** The suggestions box, and what Zawiya is. */
internal class MorePages(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private var kind = Suggest.Kind.IDEA
    // kept while they write, so leaving and coming back loses nothing
    private var words = ""

    fun start(k: Suggest.Kind, first: String) { kind = k; words = first }

    fun suggest(): Unit = with(a) {
        head("Suggestions", "Zawiya is made with the people who use it. Everything sent here is read, and the best of it gets built.")
        page.put(pills(Suggest.Kind.entries.take(2), kind, { it.label }) { kind = it; draw(true) }, 22)
        page.put(pills(Suggest.Kind.entries.drop(2), kind, { it.label }) { kind = it; draw(true) }, 10)
        val f = field(words, kind.ask, ink, 6); page.put(f, 18)
        f.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable) { words = e.toString() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
        })
        page.put(picRow(Pic.LETTER, "Send it", "Opens GitHub with this written in. It needs a free account", gold = true) {
            if (words.isBlank()) { f.error = "Write something first"; return@picRow }
            web(Suggest.link(kind, words, version(), "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"))
        }, 14)
        page.put(small(t("Anyone can read what’s posted there, so leave out names and anything private.{0}", if (kind == Suggest.Kind.WRONG) t(" Your phone’s model and Zawiya’s version go with it, and you can take them out before posting.") else ""), ink), 10)
        page.put(picRow(Pic.PEOPLE, "Vote on what’s next", "Ideas from other people, most wanted first") { web(Suggest.VOTES) }, 22)
    }

    fun language(): Unit = with(a) {
        head("Language", "Zawiya is written in English, and people who speak the others put it into them.")
        val now = App.app.picked
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            fun one(l: Lang?, name: String, sub: String) = put(item(name, sub, ink, null, row { put(TickView(this@with, ink.gold, ink.edge, now == l, true).apply { isClickable = false; isFocusable = false }, 0, dp(44), dp(44)) }) { if (now != l) { App.app.pick(l); recreate() } })
            one(null, "The same as your phone", "")
            Lang.entries.forEach { put(rule(ink), 0, FILL, dp(1)); one(it, it.label, if (it.checked) "" else "Not checked by a native speaker yet") }
        }, 20)
        page.put(small("Anything that isn’t translated yet shows in English. The Arabic of every dua and hadith is the same in all of them.", ink), 14)
        page.put(picRow(picFor("language"), "Fix a translation", "Opens the word files on GitHub") { web("${Update.HOME}/tree/main/app/src/main/assets/words") }, 20)
    }

    fun about(): Unit = with(a) {
        head("About Zawiya", t("The day built around the five prayers. {0}.", version()))
        page.put(card(ink) {
            listOf("Free, all of it" to "Nothing to buy, now or later, and no ads.", "Yours alone" to "No account, and nothing about you is collected. What you put in stays on this phone.",
                "Open source" to "Anyone can read how it works, change it, or make their own from it.").forEachIndexed { i, (t, w) -> put(label(t, 18f, ink.text, BOLD), if (i == 0) 0 else 18); put(label(w, 15.5f, ink.soft), 3) }
        }, 22)
        section("Why it asks for so much")
        page.put(card(ink) {
            listOf("Accessibility" to "To see which app is open, so it can close the phone at prayer time. It never reads or saves your messages.", "Location, all the time" to "To know you reached the masjid, and to follow you when you travel. It isn’t sent anywhere.",
                "Internet" to "To look for new versions on GitHub, to read your masjid’s iqamah times and the calendar links you add, to get the recitation from the Quran Foundation when you ask, and to reach your own lights if you connect them.").forEachIndexed { i, (t, w) -> put(label(t, 16.5f, ink.text, MEDIUM), if (i == 0) 0 else 16); put(label(w, 15f, ink.soft), 3) }
        }, 12)
        section("Look inside")
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            fun go(t: String, sub: String, icon: Int, i: Int, url: String) = put(item(t, sub, ink, mini(mapOf(R.drawable.ic_library to Pic.BOOKS, R.drawable.ic_shut to Pic.SHIELD, R.drawable.ic_quran to Pic.QURAN, R.drawable.ic_pen to Pic.LETTER)[icon] ?: Pic.ABOUT, 44)) { web(url) })
            go("The code", "On GitHub, for anyone to check", R.drawable.ic_library, 1, Update.HOME); put(rule(ink), 0, FILL, dp(1))
            go("What’s reviewed", "Where the texts came from, and what a scholar has checked", R.drawable.ic_check, 3, "${Update.HOME}/blob/main/docs/TEXTS.md"); put(rule(ink), 0, FILL, dp(1))
            go("Privacy", "Everything it touches, in plain words", R.drawable.ic_shut, 5, "${Update.HOME}/blob/main/PRIVACY.md")
        }, 14)
        section("With thanks to")
        page.put(small("The Quran text is from the Tanzil Project, tanzil.net, unchanged. The surahs are recited by Mahmoud Khalil Al-Hussary, and downloaded from the Quran Foundation when you ask. Hadith come from the hadith-api and hadith-json collections. Prayer times use Adhan by Batoul Apps. Letters are set in El Messiri, Cairo, Amiri, Alexandria, Noto Nastaliq Urdu and Vazirmatn.", ink), 6)
        page.put(small("The cities you can search come from GeoNames, geonames.org, under CC BY 4.0.", ink), 8)
    }

    private fun web(url: String) = try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) { a.copy(url, "No browser here, so the link is copied.") }
}
