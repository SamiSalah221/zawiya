package com.samisalah.zawiya.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Outline
import android.graphics.Rect
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.window.OnBackInvokedDispatcher
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Engine

/** "What are you doing?" Shown when a distracting app opens, runs long, or starts to look like scrolling. */
class AskActivity : Activity() {
    private lateinit var page: LinearLayout
    private var pkg = ""
    private var mode = OPEN
    /** The closed phone’s colors, settled when a question comes up, so one question never mixes two looks. */
    private var ink = Skin.SHUT_DAY
    /** A name on its way in. It stays if the page is drawn again. */
    private var typed = ""
    /** They said they're texting someone, so the page with the name is the one to draw again. */
    private var naming = false
    private var away = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        typed = b?.getString("typed").orEmpty(); naming = b?.getBoolean("naming") == true
        // the phone turned on its side brings back the first question it ever asked, not this one
        b?.getString("pkg")?.let { setIntent(Intent(intent).putExtra("pkg", it).putExtra("mode", b.getString("mode"))) }
        page = col()
        page.pad(dp(24), dp(40), dp(24), dp(24))
        val scroll = ScrollView(this).apply {
            isFillViewport = true; layoutDirection = if (RTL) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR; addView(page)
            // when the keyboard comes up, the box and the button under it stay in sight, however many names are above them
            addOnLayoutChangeListener { v, _, _, _, bottom, _, _, _, before -> if (bottom < before) v.post { inSight() } }
        }
        setContentView(FrameLayout(this).apply {
            addView(scroll)
            setOnApplyWindowInsetsListener { v, i ->
                val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(s.left, s.top, s.right, s.bottom); i
            }
        })
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { leave() }
        read(intent)
    }

    /** Many apps say they opened more than once. The same question, already up, stays as it is, or it would wipe a name as it's typed. */
    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i); val p = i.getStringExtra("pkg")
        val same = p == pkg && (i.getStringExtra("mode") ?: OPEN) == mode
        if (!away && same) return
        if (!same) naming = false
        if (p != pkg) typed = ""
        setIntent(i); read(i)
    }

    // with two apps side by side the question can be left waiting, so it doesn't stand in the way of the next one
    override fun onResume() { super.onResume(); away = false; up = if (isInMultiWindowMode) null else pkg to mode }
    override fun onPause() { super.onPause(); up = null }
    override fun onStop() { super.onStop(); away = true }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("typed", typed); o.putBoolean("naming", naming); o.putString("pkg", pkg); o.putString("mode", mode) }

    private fun inSight() {
        val box = page.findFocus() ?: return
        listOfNotNull(page.getChildAt(page.indexOfChild(box) + 1), box).forEach { it.requestRectangleOnScreen(Rect(0, 0, it.width, it.height), true) }
    }

    private fun read(i: Intent) {
        pkg = i.getStringExtra("pkg") ?: return finish()
        mode = i.getStringExtra("mode") ?: OPEN
        ink = Skin.shut(); (page.parent.parent as View).setBackgroundColor(ink.bg)
        when { mode == PAUSE || mode == SITE -> pause(); naming || pkg in App.prefs.chats && mode == OPEN -> who(); else -> what() }
    }

    private fun name(): String = appName(this, pkg)
    private fun today(): String = Engine.day().let { d ->
        val s = App.store.used(d)[pkg] ?: 0
        if (s < 60) name() else t("{0}, {1} today", name(), Reports.dur(s))
    }

    private fun head(big: String, more: String?) {
        page.removeAllViews()
        page.put(label(today(), 15f, ink.gold, MEDIUM))
        page.put(title(big, ink, 32f), 6)
        if (more != null) page.put(body(more, ink), 10)
    }

    private fun what() {
        val l = Engine.live
        when (mode) {
            SCROLLING -> head("This looks like scrolling", t("You said {0}. What is it really?", l?.kind?.label?.let { t(it).lowercase(Words.lang.locale) } ?: "something else"))
            AGAIN -> head("Still at it?", t("That’s {0} of {1}.", Reports.dur(l?.secs ?: 0), doing(l?.kind, l?.who)))
            else -> head("What are you doing?", null)
        }
        if (mode == AGAIN && l != null)
            page.put(choice(t("Yes, {0}", Reports.plural(maxOf(l.kind.budgetMin / 2, 1), "more minute")), ink, true, Pic.TIMER) {
                l.budgetSecs = l.secs + maxOf(l.kind.budgetMin / 2, 1) * 60; back()
            }, 24)
        val lock = Reports.plural(Engine.scrollLockMin(), "minute")
        page.put(choice("Doom scrolling", ink, false, Pic.REELS, t("Closes the phone for {0}", lock)) { Engine.start(Kind.SCROLL, null, pkg); home() }, if (mode == AGAIN) 10 else 24)
        if (mode == AGAIN) { page.put(choice("I’m done", ink, false, Pic.TICK) { leave() }, 10); return }
        page.put(choice("Texting someone", ink, false, Pic.PEOPLE) { who() }, 10)
        for (k in listOf(Kind.WORK, Kind.POST, Kind.LOOKUP))
            page.put(choice(k.label, ink, false, when (k) { Kind.WORK -> Pic.WORK; Kind.POST -> Pic.VOICE; else -> Pic.ASK }, Reports.plural(k.budgetMin, "minute")) { go(k, null) }, 10)
        page.put(link("Never mind", ink) { leave() }, 12)
    }

    /** Something he asked to keep closed. Nothing about it is saved. */
    private fun pause() {
        page.removeAllViews()
        // on a short screen or with large words the arch would push the buttons down, so it isn’t there
        if (resources.configuration.screenHeightDp >= 700 && big <= 1.2f) page.put(ArchHead(this, ink, null, 150, 0, Skin.hour()).apply { clipToOutline = true; outlineProvider = rounded(20) })
        page.put(title(if (mode == SITE) "You wanted this one closed" else "A pause", ink, 32f), 20)
        page.put(body(if (mode == SITE) "It’s on the list you made." else "Breathe once. This isn’t saved anywhere.", ink), 8)
        if (mode == PAUSE) page.put(col { saying(Texts.glance, ink) }, 22)
        val t = try { Engine.planDay(Engine.currentDay()).entries.firstOrNull { it.kind == com.samisalah.zawiya.core.Block.TASK } } catch (e: Exception) { null }
        Apps.intent(this, Apps.Tool.QURAN)?.let { i -> page.put(choice("Open the Quran", ink, true, Pic.QURAN) { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish() }, 26) }
        if (t != null) page.put(choice(t.title, ink, false, Pic.CALENDAR, "From your day") { startActivity(Intent(this, MainActivity::class.java)); finish() }, 10)
        page.put(choice("Go home", ink, false, Pic.HOME) { home() }, 10)
    }

    private fun rounded(r: Int) = object : ViewOutlineProvider() {
        override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, dp(r).toFloat())
    }

    private fun doing(k: Kind?, who: String?): String = when {
        k == Kind.TEXT && who != null -> t("texting {0}", who)
        k == null -> "time here"
        else -> t(k.label).lowercase(Words.lang.locale)
    }

    private fun who() {
        naming = true
        head("Who are you texting?", "Saves the name and the minutes. Never the messages.")
        val field = field(typed, "Name", ink).apply { imeOptions = EditorInfo.IME_ACTION_GO; inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_FLAG_CAP_WORDS; setSelection(text.length)
            addTextChangedListener(object : TextWatcher { override fun afterTextChanged(e: Editable) { typed = e.toString() }; override fun beforeTextChanged(c: CharSequence?, a: Int, b: Int, d: Int) = Unit; override fun onTextChanged(c: CharSequence?, a: Int, b: Int, d: Int) = Unit }) }
        fun send() { val n = field.text.toString().trim(); if (n.isEmpty()) field.error = "Type a name" else go(Kind.TEXT, n) }
        field.setOnEditorActionListener { _, _, _ -> send(); true }
        val known = App.store.people()
        val counts = App.store.sessions(Engine.day()).filter { it.kind == Kind.TEXT }.groupingBy { it.who?.lowercase() ?: "" }.eachCount()
        known.forEachIndexed { i, n ->
            val c = counts[n.lowercase()] ?: 0
            page.put(button(n, ink, false, if (c == 0) null else t("{0} today", Reports.plural(c, "time"))) { go(Kind.TEXT, n) }, if (i == 0) 24 else 8)
        }
        page.put(field, 24)
        page.put(button(t("Start, {0} minutes", Kind.TEXT.budgetMin), ink, true) { send() }, 10)
        if (pkg in App.prefs.chats) page.put(link("I’m just scrolling through chats", ink) { mode = SCROLLING; Engine.start(Kind.SCROLL, null, pkg); home() }, 12)
        page.put(link("Never mind", ink) { leave() }, 0)
    }

    private fun go(k: Kind, who: String?) { Engine.flushLive(); Engine.start(k, who, pkg); back() }

    /** Back into the app he came from. */
    private fun back() {
        Engine.live?.seenAt = App.now()
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        finish()
    }

    private fun home() { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish() }
    private fun leave() { Engine.flushLive(); Engine.live = null; home() }

    companion object {
        /** The app being asked about and why, while the question is on the screen. */
        internal var up: Pair<String, String>? = null
        const val OPEN = "open"
        const val AGAIN = "again"
        const val SCROLLING = "scrolling"
        /** Lowering the gaze, and sites on his own list. */
        const val PAUSE = "pause"
        const val SITE = "site"
    }
}

fun appName(c: android.content.Context, pkg: String): String = try {
    c.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() }
} catch (e: Exception) { pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() } }
