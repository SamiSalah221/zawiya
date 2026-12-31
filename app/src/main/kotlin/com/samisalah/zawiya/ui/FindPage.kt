package com.samisalah.zawiya.ui

import android.content.Intent
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Everything
import com.samisalah.zawiya.core.Find
import com.samisalah.zawiya.core.Hit
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Levels
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Engine

/**
 * The search, a page of its own, and the page of everything. What was typed lives here and nowhere else: it isn't saved with the
 * screen, stored or logged, and it's forgotten when the search closes, since someone may type something private.
 */
internal class FindPage(private val a: MainActivity) {
    private var typed = ""
    private var cursor = 0
    private var built: View? = null
    private var box: EditText? = null
    private var said: TextView? = null
    private var found: LinearLayout? = null
    /** The colors the page was built with. */
    private var made: Ink? = null
    /** What people type in their own language, read once for each time the page is opened. */
    private var mine: Pair<Lang, Map<String, String>>? = null
    /** Every language's lists for someone's state, read once for each time the page is opened and not for each letter. */
    private var every: Find.Heard? = null

    private val count = Runnable { tell() }
    /** The card was already read out for what's in the box. */
    private var told = false
    /** The switch that was just flipped, so a screen reader can be put back on it. */
    private var flipped: String? = null

    private fun words(): Map<String, String> {
        val l = Words.lang
        mine?.let { if (it.first == l) return it.second }
        val all = if (l == Lang.EN) emptyMap() else runCatching { a.assets.open("find/${l.id}.txt").bufferedReader().use { Find.parse(it.readText()) } }.getOrDefault(emptyMap())
        mine = l to all
        return all
    }

    private fun heard(): Find.Heard = every ?: Find.Heard(Lang.entries.filter { it != Lang.EN }.mapNotNull { l ->
        runCatching { a.assets.open("find/${l.id}.txt").bufferedReader().use { Find.parse(it.readText()) } }.getOrNull()
    }).also { every = it }

    private fun shown(): Set<String> = Levels.shown(Stage.of(App.prefs.level), App.prefs.opened)
    private fun answer(): Find.Answer = Find.answer(typed, shown(), words(), heard())

    fun forget() {
        if (box != null) leave()
        typed = ""; cursor = 0; mine = null; every = null; flipped = null
    }

    /** Zawiya went out of sight: nothing typed is left to be seen on the way back. */
    fun wipe() {
        typed = ""; cursor = 0; flipped = null
        box?.setText("")
    }

    /** Puts the keyboard down, on the way to another page. */
    fun leave() {
        val f = box ?: return
        a.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(f.windowToken, 0)
        f.removeCallbacks(count); box = null; built = null; found = null; said = null
        a.setRecentsScreenshotEnabled(true)
    }

    /** Fills in the results again where the page is already up, in the colors it has. False when it has to be built. */
    fun refresh(): Boolean {
        if (built?.parent !== a.page || made !== Night) return false
        fill()
        focusBack()
        return true
    }

    /** Puts words in the box, as if they’d been typed. */
    fun look(words: String) { box?.let { it.setText(words); it.setSelection(it.text.length) } }

    fun draw(): Unit = with(a) {
        leave()
        // what's typed here is nobody else's, so the list of recent apps keeps no picture of it
        setRecentsScreenshotEnabled(false)
        made = Night
        val f = EditText(this).apply {
            // no saved state, no autofill, and the keyboard is asked not to learn from it
            isSaveEnabled = false; importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            setText(typed); setSelection(cursor.coerceIn(0, typed.length)); hint = tr("Find or add")
            textSize = 17f; typeface = TEXT; isSingleLine = true; background = null; setPadding(0, dp(14), 0, dp(14))
            setTextColor(ink.text); setHintTextColor(ink.soft); textCursorDrawable = textCursorDrawable?.mutate()?.apply { setTint(ink.accent) }
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            setOnEditorActionListener { _, _, key -> if (key == null || key.action == android.view.KeyEvent.ACTION_DOWN) enter(); true }
        }
        val head = row {
            put(backButton { back() }, 0, dp(48), dp(48))
            put(row {
                background = box(ink.panel, ink.line, 28); minimumHeight = dp(56); pad(dp(18), 0, dp(14), 0)
                put(icon(R.drawable.ic_search, ink.soft, 20), 0, dp(20), dp(20))
                put(f, 10, 0, WRAP, 1f)
            }, 4, 0, WRAP, 1f)
        }
        page.put(head)
        val status = label("", 14.5f, ink.soft, MEDIUM) { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE; visibility = View.GONE }
        page.put(status, 14)
        val list = col()
        page.put(list, 4)
        built = head; box = f; said = status; found = list
        f.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(e: Editable?) { typed = e?.toString().orEmpty(); cursor = f.selectionEnd; fill() }
        })
        fill()
        // coming back to what was found, the keyboard stays down so more of it shows
        if (typed.isEmpty()) { f.requestFocus(); f.postDelayed({ if (box === f) getSystemService(InputMethodManager::class.java)?.showSoftInput(f, 0) }, 220) }
    }

    /** How many were found, a moment after the typing stops, so it's heard once and not for each letter. */
    private fun tell() {
        val line = said ?: return
        val answer = answer()
        if (answer.card) {
            line.visibility = View.GONE; line.text = ""
            if (!told) { told = true; box?.announceForAccessibility(t("{0}. {1}", t(Find.CARD_TITLE), t(Find.CARD_TEXT))) }
            return
        }
        told = false
        val n = answer.hits.size
        val now = if (typed.isBlank()) "" else if (n == 0) t("Nothing by that name. Try another word.") else t("{0} found", Say.number(n))
        line.visibility = if (now.isEmpty()) View.GONE else View.VISIBLE
        if (line.text.toString() != now) line.text = now
    }

    private fun fill() {
        val list = found ?: return
        cursor = box?.selectionEnd ?: cursor
        list.removeAllViews()
        said?.let { it.removeCallbacks(count); it.postDelayed(count, 350L) }
        if (typed.isBlank()) { said?.apply { text = ""; visibility = View.GONE }; empty(list); return }
        val answer = answer()
        // and no count from before is left standing over the card
        if (answer.card) { said?.visibility = View.GONE; card(list) }
        answer.hits.forEachIndexed { i, h ->
            if (i > 1) list.put(View(a).apply { setBackgroundColor(Night.line) }, 0, FILL, a.dp(1))
            if (i == 0) best(list, h) else result(list, h)
        }
        // words that were missed still have somewhere to go
        if (answer.door) list.put(a.link("For how you feel", Night) { go(Find.all.first { it.id == "hearts" }) }.apply { tag = "door" }, 6)
        // tasks are offered to whoever has them
        answer.task?.takeIf { App.prefs.shows("tasks") }?.let { line -> list.put(a.link(line, Night) { task() }, 12) }
    }

    /** What comes first for someone who might not be safe: calm, and a way to reach a person. Nothing about it is kept. */
    private fun card(list: LinearLayout) = with(a) {
        list.put(col {
            tag = "card"; background = box(ink.panel, ink.line, 24); pad(dp(20), dp(18), dp(20), dp(18))
            put(label(Find.CARD_TITLE, 22f, ink.text, BOLD) { isAccessibilityHeading = true })
            put(label(Find.CARD_TEXT, 16f, ink.text), 8)
            dialer()?.let { i -> put(button(Find.CARD_BUTTON, Night, true) { leaveKeyboard(); runCatching { startActivity(i) } }, 16) }
        }, 8)
    }

    /** The phone's own keypad with no number on it, which needs no permission. The one they use, so a closed phone lets it through. */
    private fun dialer(): Intent? = listOfNotNull(Apps.intent(a, Apps.Tool.CALLS), Intent(Intent.ACTION_DIAL)).firstOrNull { it.resolveActivity(a.packageManager) != null }

    private fun empty(list: LinearLayout) = with(a) {
        list.put(label("Say it your way. Try", 16f, ink.text, MEDIUM), 8)
        val chips = Find.chips(Stage.of(App.prefs.level), shown(), words()).map { (text, id) ->
            Card(text, picFor(id), tag = "chip:$id") { box?.let { it.setText(text); it.setSelection(it.text.length) } }
        }
        list.cards(across(chips, 2, resources.displayMetrics.widthPixels - dp(44)), chips, 14)
        list.put(link("See everything Zawiya does", ink) { open("everything") }, 22, WRAP)
    }

    /** The name of a tab, as it’s written on the bar. */
    private fun name(d: Door) = when (d) { Door.DAY -> "Day"; Door.ZAWIYA -> "Zawiya"; Door.PHONE -> "Phone"; Door.APPS -> "Apps" }

    private fun line(h: Hit) = if (h.hidden) "Not in view at your level" else h.about

    /** The switch a result carries. What the level leaves out has none: it's opened first, the way More in Zawiya does. */
    private fun setting(h: Hit): String? = h.setting?.takeIf { !h.hidden && canSwitch(it) }

    /** The best one, large, on a card with a gold edge. */
    private fun best(list: LinearLayout, h: Hit) = with(a) {
        list.put(col {
            background = box(ink.panel, ink.gold, 24); clipToOutline = true
            put(col {
                tag = "find:${h.id}"; isClickable = true; isFocusable = true; background = press(); pad(dp(20), dp(16), dp(20), dp(16))
                contentDescription = t("{0}. {1}", t(h.name), t("{0}. {1}", t(line(h)), t(name(h.door))))
                put(mini(picFor(h.id), 64), 0, dp(64), dp(64))
                put(label(name(h.door), 14f, ink.gold, MEDIUM), 10)
                put(label(h.name, 24f, ink.text, BOLD), 2)
                put(label(line(h), 15f, ink.soft), 4)
                setOnClickListener { go(h) }
            })
            setting(h)?.let { s ->
                put(row {
                    pad(dp(20), dp(4), dp(14), dp(4)); minimumHeight = dp(56)
                    put(label(if (isOn(s)) "On" else "Off", 16f, ink.text, MEDIUM), 0, 0, WRAP, 1f)
                    put(toggle(h, s), 10, dp(56), dp(48))
                })
            }
        }, 8)
    }

    private fun result(list: LinearLayout, h: Hit) = with(a) {
        list.put(row {
            put(mini(picFor(h.id), 48), 0, dp(48), dp(48))
            put(col {
                tag = "find:${h.id}"; isClickable = true; isFocusable = true; background = press(); minimumHeight = dp(64); pad(0, dp(10), 0, dp(10))
                contentDescription = t("{0}. {1}", t(h.name), t("{0}. {1}", t(line(h)), t(name(h.door))))
                put(label(h.name, 17f, ink.text, MEDIUM))
                put(label(line(h), 14f, ink.soft), 2)
                put(label(name(h.door), 13.5f, ink.gold, MEDIUM), 3)
                setOnClickListener { go(h) }
            }, 12, 0, WRAP, 1f)
            setting(h)?.let { put(toggle(h, it), 10, dp(56), dp(48)) }
        })
    }

    private fun toggle(h: Hit, setting: String): View = FrameLayout(a).apply {
        val on = isOn(setting); val knob = SwitchView(a, on, Night)
        tag = "switch:${h.id}"; isClickable = true; isFocusable = true; contentDescription = t(h.name)
        addView(knob, FrameLayout.LayoutParams(a.dp(56), a.dp(32), android.view.Gravity.CENTER))
        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(v: View, i: AccessibilityNodeInfo) { super.onInitializeAccessibilityNodeInfo(v, i); i.className = "android.widget.Switch"; i.isCheckable = true; i.isChecked = on }
        }
        setOnClickListener {
            performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK)
            // the keyboard goes down first, so a panel has the room
            leaveKeyboard(); flipped = h.id
            val was = stored()
            a.flip(setting, !on) { more ->
                a.draw(true)
                // without the permission nothing can show, so nothing says it's on
                if (setting == "momentsOn" && !on && !a.has(android.Manifest.permission.POST_NOTIFICATIONS)) return@flip
                a.sheets.say(more ?: t(if (on) "{0} is off." else "{0} is on.", t(h.name)), "Undo") { flipped = h.id; a.putBack(setting, was) }
            }
        }
    }

    /** After a switch, once any panel is gone, the screen reader and the focus are on it again. */
    fun focusBack() {
        val id = flipped ?: return
        a.page.post {
            if (flipped != id || a.sheets.showing) return@post
            val v = a.page.findViewWithTag<View>("switch:$id") ?: return@post
            v.requestFocus(); v.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
            flipped = null
        }
    }

    /** Opens what was tapped, so that back comes back here. */
    private fun go(h: Hit) {
        val to: () -> Unit = {
            when (h.id) {
                // these two are a sheet over the results, and not a page
                "add" -> { leaveKeyboard(); a.tasks.add() }
                "focus" -> { leaveKeyboard(); a.tasks.work() }
                else -> a.open(h.room)
            }
        }
        val f = h.feature
        if (!h.hidden || f == null) return to()
        leaveKeyboard()
        // what the level leaves out is put in view first, exactly as More in Zawiya does it
        if (Engine.lock() == null) return a.levels.bring(f, to)
        // while the phone is closed it's only looked at, and nothing is turned on
        a.open(if (h.id == "add" || h.id == "focus") "whole" else h.room)
        // some pages only list what's in view, so it says why this one may not be there
        a.sheets.say(t("Not in view at your level"))
    }

    private fun leaveKeyboard() { box?.let { a.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(it.windowToken, 0) } }

    private fun task() { leaveKeyboard(); a.tasks.edit(null, typed.trim()) }

    /** Enter opens the first one. With nothing found, or with the card up, it only puts the keyboard down. */
    private fun enter() {
        if (typed.isBlank()) return
        answer().enter?.let(::go) ?: leaveKeyboard()
    }

    /** Every page and thing, under the four tabs, each tab on a band of its own, in short groups. What the level leaves out is at the end. */
    fun everything(): Unit = with(a) {
        page.pad(0, 0, 0, dp(24))
        head("Everything Zawiya does")
        for (i in 0 until page.childCount) (page.getChildAt(i).layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(16); marginEnd = dp(16); topMargin = dp(18) }
        val all = Find.all.associateBy { it.id }; val shown = shown()
        fun band(h: Hour, name: String, size: Float, top: Int, fill: LinearLayout.(Hour) -> Unit) = page.put(col {
            setBackgroundColor(h.band); pad(dp(16), dp(14), dp(16), dp(16))
            put(label(name, size, h.onBand, BOLD) { isAccessibilityHeading = true })
            fill(h)
        }, top)
        fun LinearLayout.entry(x: Hit, h: Hour) {
            put(row {
                tag = "all:${x.id}"; isClickable = true; isFocusable = true; background = press(h.onBand); minimumHeight = dp(60); pad(0, dp(8), 0, dp(8))
                contentDescription = t("{0}. {1}", t(x.name), t(x.about))
                put(mini(picFor(x.id), 44).apply { (background as android.graphics.drawable.GradientDrawable).setStroke(dp(1), h.onBand and 0x55FFFFFF) }, 0, dp(44), dp(44))
                put(col { put(label(x.name, 17f, h.onBand, MEDIUM)); put(label(x.about, 14f, h.onBand), 1) }, 12, 0, WRAP, 1f)
                setOnClickListener { go(x.copy(hidden = Find.hidden(x, shown))) }
            })
        }
        val hours = mapOf(Door.DAY to Hours.FAJR, Door.ZAWIYA to Hours.DHUHR, Door.PHONE to Hours.ASR, Door.APPS to Hours.MAGHRIB)
        var first = true
        for (d in Door.entries) {
            val groups = Everything.groups.filter { it.door == d }.map { g -> g.name to g.ids.map(all::getValue).filter { !Find.hidden(it, shown) } }.filter { it.second.isNotEmpty() }
            if (groups.isEmpty()) continue
            band(hours.getValue(d), name(d), 26f, if (first) 18 else 0) { h ->
                for ((group, hits) in groups) {
                    put(label(group, 17f, h.onBand, BOLD) { isAccessibilityHeading = true }, 16)
                    hits.forEach { entry(it, h) }
                }
            }
            first = false
        }
        val rest = Everything.groups.flatMap { g -> g.ids.map(all::getValue) }.filter { Find.hidden(it, shown) }
        if (rest.isNotEmpty()) band(Hours.ISHA, "More, when you want it", 22f, 0) { h -> rest.forEach { entry(it, h) } }
    }
}

/** Puts small things side by side, and onto the next line when there's no room, from the side a line starts on. */
internal class Flow(c: android.content.Context, private val gap: Int) : ViewGroup(c) {
    private fun place(wide: Int, put: (View, Int, Int) -> Unit): Int {
        var x = 0; var y = 0; var tall = 0
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            if (x > 0 && x + v.measuredWidth > wide) { x = 0; y += tall + gap; tall = 0 }
            put(v, x, y)
            x += v.measuredWidth + gap; tall = maxOf(tall, v.measuredHeight)
        }
        return y + tall
    }

    override fun onMeasure(w: Int, h: Int) {
        val wide = MeasureSpec.getSize(w)
        for (i in 0 until childCount) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(wide, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        setMeasuredDimension(wide, place(wide) { _, _, _ -> })
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val wide = r - l
        place(wide) { v, x, y -> val left = if (RTL) wide - x - v.measuredWidth else x; v.layout(left, y, left + v.measuredWidth, y + v.measuredHeight) }
    }
}
