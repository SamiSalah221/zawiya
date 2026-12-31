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
import android.widget.LinearLayout
import android.widget.ScrollView
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.R

/** Panels that slide up from the bottom, and the short messages near the bottom of the screen. */
class Sheets(private val a: Activity, private val root: FrameLayout) {
    private var open: View? = null
    private var note: View? = null
    private val main = Handler(Looper.getMainLooper())
    /** Room for the gesture bar. */
    var bottom = 0
    var onChange: () -> Unit = {}
    val showing: Boolean get() = open != null

    fun show(build: LinearLayout.() -> Unit) {
        close(false); hush()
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
        (a.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0)
        v.isClickable = false; v.animate().alpha(0f).setDuration(120).withEndAction { root.removeView(v) }.start()
        if (tell) onChange()
    }

    /** A yes or no question. */
    fun ask(title: String, text: String, yes: String, no: String = "Cancel", f: () -> Unit) = show {
        put(a.title(title, Night, 22f), 18); if (text.isNotEmpty()) put(a.body(text, Night), 8)
        put(a.button(yes, Night, true) { close(); f() }, 22); put(a.button(no, Night, false) { close() }, 10)
    }

    class Row(val title: String, val sub: String = "", val icon: Int = 0, val color: Int = 0xFF6C82C4.toInt(), val tap: () -> Unit)

    /** A list of things to do. */
    fun list(title: String, sub: String = "", rows: List<Row>, more: (LinearLayout.() -> Unit)? = null) = show {
        put(a.title(title, Night, 22f), 18); if (sub.isNotEmpty()) put(a.small(sub, Night), 5)
        more?.invoke(this)
        put(View(a), 8, FILL, 1)
        rows.forEachIndexed { i, r ->
            if (i > 0) put(a.rule(Night), 0, FILL, a.dp(1))
            put(a.item(r.title, r.sub, Night, if (r.icon == 0) null else DoorIcon(a, r.icon, r.color, INK, 44)) { close(); r.tap() })
        }
        put(a.button("Close", Night, false) { close() }, 14)
    }

    /** One line above the box at the bottom, gone after a few seconds, with something to tap if he wants to change it. */
    fun say(text: String, act: String? = null, f: (() -> Unit)? = null) {
        hush()
        val v = a.row {
            // the two colors of the page turned around, so it stands out from either one
            val old = Night === Skin.OLD; val under = if (old) WHITE else Night.text; val words = if (old) INK else Night.bg
            val go = if (old) 0xFF1F5F8C.toInt() else if (Night === Skin.LIGHT) Skin.DARK.accent else Skin.LIGHT.accent
            background = a.box(under, 0, 18); pad(a.dp(18), a.dp(10), a.dp(10), a.dp(10)); minimumHeight = a.dp(54); elevation = a.dp(6).toFloat()
            put(a.label(text, 15f, words, MEDIUM), 0, 0, WRAP, 1f)
            if (act != null) put(a.label(act, 15f, go, BOLD) { gravity = Gravity.CENTER; minHeight = a.dp(48); pad(a.dp(12), 0, a.dp(10), 0); isClickable = true; isFocusable = true; setOnClickListener { hush(); f?.invoke() } }, 6, WRAP)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(v, FrameLayout.LayoutParams(FILL, WRAP, Gravity.BOTTOM).apply { setMargins(a.dp(14), 0, a.dp(14), bottom + a.dp(90)) }); note = v
        main.postDelayed({ if (note === v) hush() }, if (act == null) 4000L else 8000L)
    }
    fun hush() { note?.let { root.removeView(it) }; note = null }
}

/** The way into Zawiya: striped doorways, like the ones on buildings from Salah ad-Din's time. Each one is a room. */
@SuppressLint("ViewConstructor")
class Arcade(c: Context, private val doors: List<Door>) : ViewGroup(c) {
    class Door(val name: String, val icon: Int, val color: Int, val dark: Boolean, val tap: () -> Unit)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    private val icons = doors.map { c.getDrawable(it.icon)!!.mutate().apply { setTint(if (it.dark) INK else WHITE) } }
    private val cols = 4; private val doorH get() = context.dp(124); private val large = c.big.coerceAtMost(1.6f); private val rowH get() = context.dp(142 + 22 * large)

    init {
        setWillNotDraw(false)
        doors.forEach { q -> addView(View(c).apply { isClickable = true; isFocusable = true; contentDescription = t(q.name); background = press(); setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); q.tap() } }) }
    }

    private fun col(i: Int) = if (RTL) cols - 1 - i % cols else i % cols
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), rowH * ((doors.size + cols - 1) / cols) - context.dp(10))
    override fun onLayout(ch: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val cw = width / cols
        for (i in 0 until childCount) { val x = col(i) * cw; getChildAt(i).layout(x, i / cols * rowH, x + cw, i / cols * rowH + rowH - context.dp(10)) }
    }

    override fun onDraw(g: Canvas) {
        val cw = width / cols.toFloat(); val dp = context.dp(1).toFloat(); val sp = minOf(resources.displayMetrics.scaledDensity, 1.6f * dp)
        val w = minOf(cw - 6 * dp, 92 * dp); val h = doorH.toFloat(); val stripes = intArrayOf(0xFF56629F.toInt(), 0xFF333C73.toInt())
        // one size for all of them, the largest that the longest name fits in
        p.typeface = MEDIUM; p.textSize = 14f * sp; while (doors.any { p.measureText(t(it.name)) > cw - 4 * dp } && p.textSize > 18) p.textSize -= 1f
        doors.forEachIndexed { i, d ->
            val cx = (col(i) + .5f) * cw; val name = t(d.name); val y = (i / cols) * rowH.toFloat(); val base = y + h
            Niche.door(g, p, path, cx, base, w, h - 2 * dp, 9.5f * dp, 13.6f * dp, stripes[0], stripes[1], d.color, dp)
            val s = (15 * dp).toInt(); val iy = (base - 38 * dp).toInt(); icons[i].setBounds(cx.toInt() - s, iy - s, cx.toInt() + s, iy + s); icons[i].draw(g)
            p.color = Night.text; p.textAlign = Paint.Align.CENTER
            g.drawText(name, cx, base + 21 * large * dp, p)
        }
    }
}
