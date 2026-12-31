package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.t

/** One picture card: what it’s called, its picture, a quiet line if it has one, and what a tap does. [done] puts a tick on it and [ring] a gold edge. */
class Card(val name: String, val pic: Pic, val quiet: String = "", val done: Boolean = false, val ring: Boolean = false, val tag: String? = null,
    /** Words from the start side, and not in the middle. */ val start: Boolean = false,
    /** A round tick of its own, 48dp, that marks it done or not. [done] says which it is. */ val mark: (() -> Unit)? = null, val tap: (() -> Unit)? = null,
    /** What a screen reader hears in place of the quiet line, when there’s more to say than fits. */ val said: String? = null)

/** The picture on its color, over the name on cream. Names wrap and the card grows, so nothing is ever cut. */
fun Context.picCard(c: Card): View = col {
    val round = dp(20).toFloat()
    background = GradientDrawable().apply { setColor(Hours.CARD); cornerRadius = round }; clipToOutline = true
    val wash = RippleDrawable(ColorStateList.valueOf(0x22000000), null, GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = round })
    foreground = if (!c.ring) wash else LayerDrawable(arrayOf<Drawable>(GradientDrawable().apply { setStroke(dp(3), Hours.GOLD); cornerRadius = round }, wash))
    isClickable = c.tap != null; isFocusable = true; tag = c.tag
    val under = c.said ?: c.quiet
    val said = if (under.isEmpty()) tr(c.name).toString() else t("{0}. {1}", tr(c.name), tr(under))
    contentDescription = if (c.done) t("Done: {0}", said) else said
    put(FrameLayout(this@picCard).apply {
        addView(PicArt(this@picCard, c.pic, clear = if (c.mark != null || c.done) 40 else 0), FrameLayout.LayoutParams(FILL, WRAP))
        if (c.mark != null) addView(tickButton(c), FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END))
        else if (c.done) addView(row {
            gravity = Gravity.CENTER; background = box(Hours.GOLD, 0, 13)
            put(icon(R.drawable.ic_check, Hours.INK, 16), 0, dp(16), dp(16))
        }, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.END).apply { setMargins(dp(8), dp(8), dp(8), dp(8)) })
    })
    put(col {
        val side = if (c.start) Gravity.START else Gravity.CENTER_HORIZONTAL
        val align = if (c.start) View.TEXT_ALIGNMENT_VIEW_START else View.TEXT_ALIGNMENT_CENTER
        gravity = if (c.start) Gravity.START else Gravity.CENTER; pad(dp(8), dp(8), dp(8), dp(10))
        put(label(c.name, 16f, Hours.CARD_WORDS, BOLD) { gravity = side; textAlignment = align })
        if (c.quiet.isNotEmpty()) put(label(c.quiet, 13.5f, Hours.CARD_SOFT) { gravity = side; textAlignment = align }, 1)
    }, 0, FILL, 0, 1f)
    c.tap?.let { go -> setOnClickListener { go() } }
}

/** The round tick on a card: a ring until it's done, then white with a green check. 48dp to touch. */
private fun Context.tickButton(c: Card): View = FrameLayout(this).apply {
    addView(View(context).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (c.done) Color.WHITE else 0x55000000); setStroke(dp(2), Color.WHITE) }
    }, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
    if (c.done) addView(icon(R.drawable.ic_check, 0xFF1E7A4C.toInt(), 18), FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
    isClickable = true; isFocusable = true; contentDescription = t("Done: {0}", tr(c.name))
    accessibilityDelegate = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(v: View, i: android.view.accessibility.AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(v, i); i.className = "android.widget.CheckBox"; i.isCheckable = true; i.isChecked = c.done
        }
    }
    setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); c.mark?.invoke() }
}

/** Cards [across] to a row, two with large text and one with the largest. Cards in a row are as tall as each other. */
fun LinearLayout.cards(across: Int, list: List<Card>, top: Int = 0) {
    val big = context.big
    val n = if (big >= 1.7f) 1 else if (big >= 1.3f) minOf(across, 2) else across
    list.chunked(n).forEachIndexed { i, some ->
        put(context.row {
            isBaselineAligned = false
            some.forEachIndexed { k, x -> put(context.picCard(x), if (k == 0) 0 else context.dp(10), 0, FILL, 1f) }
            // as tall as the row and never the one that decides it: a spacer with a height of its own squashes the cards beside it
            repeat(n - some.size) { put(android.widget.Space(context), context.dp(10), 0, FILL, 1f) }
        }, if (i == 0) top else 10)
    }
}

/** A picture at three quarters of its part, on its own color. */
@SuppressLint("ViewConstructor")
private class PicArt(c: Context, private val pic: Pic, /** Dp at the end side that a tick stands in, which the drawing keeps out of. */ private val clear: Int) : View(c) {
    private val art = c.getDrawable(pic.res)!!
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) {
        val wide = MeasureSpec.getSize(w)
        setMeasuredDimension(wide, minOf(context.dp(104), maxOf(context.dp(68), wide * 62 / 100)))
    }
    override fun onDraw(g: Canvas) {
        g.drawColor(pic.color)
        // the drawings are 100 wide and 70 tall
        val off = context.dp(clear).toFloat(); val room = width - off
        val s = minOf(room * (if (clear > 0) .88f else .76f) / 100f, height * .9f / 70f)
        val x = (if (RTL) off else 0f) + (room - 100 * s) / 2; val y = (height - 70 * s) / 2
        art.setBounds(x.toInt(), y.toInt(), (x + 100 * s).toInt(), (y + 70 * s).toInt()); art.draw(g)
    }
}
