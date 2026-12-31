package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.R

/** Panels that slide up from the bottom, and the short messages near the bottom of the screen. */
class Sheets(private val a: Activity, private val root: FrameLayout) {
    private var open: View? = null
    private var note: View? = null
    /** What to do when they close the sheet that’s up. Another sheet taking its place isn’t closing it. */
    private var closing: (() -> Unit)? = null
    /** A short message is on the screen, maybe with something to tap. */
    val saying: Boolean get() = note != null
    private val main = Handler(Looper.getMainLooper())
    /** Room for the gesture bar. */
    var bottom = 0
    /** How far the bar stands above the bottom, so a message doesn’t cover it. */
    var lift = 0
    var onChange: () -> Unit = {}
    val showing: Boolean get() = open != null

    fun show(closed: (() -> Unit)? = null, build: LinearLayout.() -> Unit) {
        close(false); hush(); closing = closed
        val box = a.col {
            background = GradientDrawable().apply { setColor(Night.bg); val r = a.dp(28).toFloat(); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
            pad(a.dp(22), a.dp(10), a.dp(22), bottom + a.dp(18)); isClickable = true
            put(View(a).apply { background = a.box(Night.edge, 0, 3) }, 0, a.dp(40), a.dp(4)).let { (it.layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER_HORIZONTAL }
            build()
        }
        val scroll = object : ScrollView(a) {
            override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec((MeasureSpec.getSize(h) * .9f).toInt(), MeasureSpec.AT_MOST))
        }.apply { addView(box); isVerticalScrollBarEnabled = false }
        val all = FrameLayout(a).apply {
            setBackgroundColor(0xA60A0E24.toInt()); isClickable = true; contentDescription = t("Close"); setOnClickListener { close() }
            addView(scroll, FrameLayout.LayoutParams(FILL, WRAP, Gravity.BOTTOM))
        }
        root.addView(all, FrameLayout.LayoutParams(FILL, FILL)); open = all
        all.alpha = 0f; all.animate().alpha(1f).setDuration(140).start()
        scroll.translationY = a.dp(60).toFloat(); scroll.animate().translationY(0f).setDuration(200).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        scroll.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
        onChange()
    }

    fun close(tell: Boolean = true) {
        val v = open ?: return
        open = null
        val done = closing; closing = null
        (a.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0)
        v.isClickable = false; v.animate().alpha(0f).setDuration(120).withEndAction { root.removeView(v) }.start()
        if (tell) { onChange(); done?.invoke() }
    }

    /** A yes or no question. */
    fun ask(title: String, text: String, yes: String, no: String = "Cancel", f: () -> Unit) = show {
        put(a.title(title, Night, 22f), 18); if (text.isNotEmpty()) put(a.body(text, Night), 8)
        put(a.button(yes, Night, true) { close(); f() }, 22); put(a.button(no, Night, false) { close() }, 10)
    }

    class Row(val title: String, val sub: String = "", val icon: Int = 0, val color: Int = 0xFF6C82C4.toInt(), val pic: Pic? = null, /** A row that is an app wears the app’s own icon. */ val app: String? = null, val tap: () -> Unit)

    /** A list of things to do. */
    /** Null when the phone won’t give it, and the row’s own picture stands in. */
    private fun appIcon(p: String): View? = runCatching { a.packageManager.getApplicationIcon(p) }.getOrNull()?.let { d ->
        // the row lets its picture take whatever size it asks for, so a box holds the icon to the others’ size
        FrameLayout(a).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addView(ImageView(a).apply { setImageDrawable(d); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, FrameLayout.LayoutParams(a.dp(44), a.dp(44)))
        }
    }

    fun list(title: String, sub: String = "", rows: List<Row>, more: (LinearLayout.() -> Unit)? = null) = show {
        put(a.title(title, Night, 22f), 18); if (sub.isNotEmpty()) put(a.small(sub, Night), 5)
        more?.invoke(this)
        put(View(a), 8, FILL, 1)
        rows.forEachIndexed { i, r ->
            if (i > 0) put(a.rule(Night), 0, FILL, a.dp(1))
            put(a.item(r.title, r.sub, Night, r.app?.let { appIcon(it) } ?: (r.pic ?: rowPic(r.icon))?.let { a.mini(it, 44) }) { close(); r.tap() })
        }
        put(a.button("Close", Night, false) { close() }, 14)
    }

    /** One line above the box at the bottom, gone after a few seconds, with something to tap if he wants to change it. */
    fun say(text: String, act: String? = null, f: (() -> Unit)? = null) {
        hush()
        val v = a.row {
            // the two colors of the page turned around, so it stands out from either one
            val under = Night.text; val words = Night.bg
            val go = if (Night.light) Skin.DARK.accent else Skin.LIGHT.accent
            background = a.box(under, 0, 18); pad(a.dp(18), a.dp(10), a.dp(10), a.dp(10)); minimumHeight = a.dp(54); elevation = a.dp(6).toFloat()
            put(a.label(text, 15f, words, MEDIUM), 0, 0, WRAP, 1f)
            if (act != null) put(a.label(act, 15f, go, BOLD) { gravity = Gravity.CENTER; minHeight = a.dp(48); pad(a.dp(12), 0, a.dp(10), 0); isClickable = true; isFocusable = true; setOnClickListener { hush(); f?.invoke() } }, 6, WRAP)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(v, FrameLayout.LayoutParams(FILL, WRAP, Gravity.BOTTOM).apply { setMargins(a.dp(14), 0, a.dp(14), bottom + maxOf(a.dp(90), lift + a.dp(10))) }); note = v
        main.postDelayed({ if (note === v) hush() }, if (act == null) 4000L else 8000L)
    }
    fun hush() { note?.let { root.removeView(it) }; note = null }
}
