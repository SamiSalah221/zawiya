package com.samisalah.zawiya.ui

import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.InputMethodManager
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Find
import com.samisalah.zawiya.core.Hit
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Levels
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t

/** The box at the bottom of the first screen: type a few words, and tap what you meant. */
internal class FindPage(private val a: MainActivity) {
    private val s get() = a.sheets

    /** What people type in their own language, beside the English. */
    private fun words(): Map<String, String> = if (Words.lang == Lang.EN) emptyMap() else
        runCatching { a.assets.open("find/${Words.lang.id}.txt").bufferedReader().use { Find.parse(it.readText()) } }.getOrDefault(emptyMap())

    fun open() {
        val mine = words(); val p = App.prefs
        val shown = Levels.shown(Stage.of(p.level), p.opened)
        s.show {
            put(a.title("Find or add", Night, 22f), 18)
            val field = a.field("", "Find or add"); put(field, 14)
            val found = a.col(); put(found, 8)
            fun fill(typed: String) {
                found.removeAllViews()
                Find.find(typed, shown, mine).take(8).forEachIndexed { i, hit ->
                    if (i > 0) found.put(a.rule(Night), 0, FILL, a.dp(1))
                    found.put(a.item(hit.name, if (hit.hidden) "Not in view at your level" else hit.about, Night) { go(hit) })
                }
                // tasks are offered to whoever has them
                Find.asTask(typed)?.takeIf { p.shows("tasks") }?.let { line -> found.put(a.link(line, Night) { s.close(); a.tasks.edit(null, typed.trim()) }, 8) }
            }
            field.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(t: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(t: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(e: Editable?) = fill(e?.toString().orEmpty())
            })
            // asking for focus alone leaves the keyboard down
            field.requestFocus(); field.postDelayed({ a.getSystemService(InputMethodManager::class.java)?.showSoftInput(field, 0) }, 220)
        }
    }

    /** Some things have no page of their own, and are a door instead. */
    private fun go(hit: Hit) {
        s.close()
        when (hit.room) {
            "today" -> { a.goDoor(Door.DAY); if (hit.id == "add") a.tasks.add() }
            "phone" -> { a.goDoor(Door.PHONE); if (App.prefs.shows("report")) a.open("usage") }
            else -> a.open(hit.room)
        }
    }
}
