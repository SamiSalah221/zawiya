package com.samisalah.zawiya.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.window.OnBackInvokedDispatcher
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Elsewhere
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Road
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.OtherMasjid

/**
 * For a masjid that isn't saved: what it will do, "It starts at" if they know, and the button to hold. The closed phone and [ElsewhereActivity]
 * both show this. [told] is the time they tapped.
 */
internal fun LinearLayout.elsewhere(s: Slot, ink: Ink, told: Long?, pick: (Long?) -> Unit, done: () -> Unit, never: () -> Unit) {
    val c = context; val now = App.now(); val p = App.prefs
    val at = Elsewhere.starts(now, s, p.gaps, told)
    put(c.title("At another masjid", ink, 30f))
    put(c.body(when {
        told != null && s.jumuah -> t("The khutbah starts at {0}.", Engine.hm(at))
        told != null -> t("Iqamah is at {0}.", Engine.hm(at))
        s.jumuah -> t("The khutbah time there isn’t known, so about {0}.", Engine.hm(at))
        else -> t("Iqamah there isn’t known, so about {0}.", Engine.hm(at))
    }, ink, 17f), 6)
    put(c.body("Your phone opens now. It’s logged at the masjid a little after it starts.", ink, 17f), 6)
    val all = Elsewhere.choices(now, s)
    if (all.isNotEmpty()) {
        put(c.label("It starts at", 16f, ink.text, MEDIUM), 16)
        all.chunked(3).forEach { row -> put(c.pills(row, told ?: 0L, { Engine.bare(it) }, ink, ink.edge) { pick(if (it == told) null else it) }, 8) }
    }
    fun take(both: Boolean) { OtherMasjid.take(c, s, told, both); done() }
    put(c.body(if (p.swears) "You’re swearing by Allah, so only hold this once it’s true." else "Only hold this once it’s true.", ink), 18)
    put(HoldButton(c, ink, if (p.swears) "Wallahi, I’m at a masjid" else "I’m at a masjid") { take(false) }, 10)
    val next = Road.with(s.prayer)
    if (Engine.travelling && next != null && !s.jumuah) {
        put(c.body(t("Praying {0} and {1} together there? Hold this one instead.", s.label, next.label), ink), 16)
        put(HoldButton(c, ink, if (p.swears) t("Wallahi, I’m at a masjid for {0} and {1}", s.label, next.label) else t("I’m at a masjid for {0} and {1}", s.label, next.label), true) { take(true) }, 10)
    }
    put(c.link("Never mind", ink) { never() }, 10)
}

/**
 * Opens from a notification or from the day. With a prayer's [KEY] it takes their word that they're at a masjid. Without one it asks whether
 * to save the masjid they were at, which is the one place a name can be typed.
 */
class ElsewhereActivity : Activity() {
    private lateinit var page: LinearLayout
    private lateinit var all: ShutColumn
    private var told: Long? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        page = col(); page.pad(dp(24), dp(28), dp(24), dp(24))
        all = ShutColumn(this).apply { layoutDirection = if (RTL) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR }
        all.put(ScrollView(this).apply {
            isFillViewport = true; clipToPadding = false; addView(page)
            setOnApplyWindowInsetsListener { v, i ->
                val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                // under a sky the top is already taken
                v.setPadding(s.left, if (all.childCount > 1) 0 else s.top, s.right, s.bottom); i
            }
        }, 0, FILL, 0, 1f)
        setContentView(all)
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { finish() }
        draw()
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); told = null; draw() }

    private fun draw() {
        val key = intent.getStringExtra(KEY)
        val s = key?.let { k -> Engine.around(App.now()).firstOrNull { it.key == k && OtherMasjid.may(it) } }
        val hour = s?.let { Hours.of(if (it.jumuah) "jumuah" else it.prayer.id) }
        val ink = hour?.let { Skin.of(it.inside) } ?: Skin.shut()
        all.setBackgroundColor(ink.bg)
        page.removeAllViews()
        // the sky stands over the question about a prayer, and nowhere else
        if (all.childCount > 1) all.removeViewAt(0)
        if (s != null) all.addView(ArchHead(this, ink, if (s.jumuah) "jumuah" else s.prayer.id, minOf(240, resources.configuration.screenHeightDp / 4), statusTop(), hour), 0)
        all.getChildAt(all.childCount - 1).requestApplyInsets()
        if (key == null) return save(ink)
        if (s == null) return finish()
        page.put(label(s.label, 16f, ink.gold, MEDIUM))
        page.elsewhere(s, ink, told, { told = it; draw() }, ::finish, ::finish)
    }

    private fun save(ink: Ink) {
        OtherMasjid.question() ?: return finish()
        page.put(title("Save this masjid?", ink, 30f))
        page.put(body("Next time your phone can open there by itself. It uses where your phone was when you said you’re there.", ink, 17f), 8)
        if (App.prefs.masajid.isEmpty()) page.put(body("It’s your first one, so prayer times and iqamah will go by it.", ink), 10)
        val field = field("", "Its name", ink).apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS }
        page.put(field, 20)
        fun send() { val n = field.text.toString().trim(); if (n.isEmpty()) { field.error = t("Type a name"); return }; OtherMasjid.save(n); finish() }
        page.put(button("Save it", ink, true) { send() }, 12)
        page.put(button("No, thanks", ink, false, "Zawiya won’t ask about this place again") { OtherMasjid.no(); finish() }, 10)
    }

    companion object { const val KEY = "key" }
}

/** On the day, while the question is waiting. */
internal fun MainActivity.saveMasjidCard() {
    OtherMasjid.question() ?: return
    page.put(col {
        pad(dp(14), dp(4), dp(14), dp(12))
        put(card(Night) {
            put(label("Save this masjid?", 18f, Night.text, BOLD))
            put(button("Give it a name", Night, true) { startActivity(Intent(this@saveMasjidCard, ElsewhereActivity::class.java)) }, 14)
            put(button("No, thanks", Night, false) { OtherMasjid.no(); draw(true) }, 10)
        })
    })
}
