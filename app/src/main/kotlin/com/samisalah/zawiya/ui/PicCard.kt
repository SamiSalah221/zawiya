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
class Card(val name: String, val pic: Pic, val quiet: String = "", val done: Boolean = false, val ring: Boolean = false, val tag: String? = null, val tap: () -> Unit)

/** The picture on its color, over the name on cream. Names wrap and the card grows, so nothing is ever cut. */
fun Context.picCard(c: Card): View = col {
    val round = dp(20).toFloat()
    background = GradientDrawable().apply { setColor(Hours.CARD); cornerRadius = round }; clipToOutline = true
    val wash = RippleDrawable(ColorStateList.valueOf(0x22000000), null, GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = round })
    foreground = if (!c.ring) wash else LayerDrawable(arrayOf<Drawable>(GradientDrawable().apply { setStroke(dp(3), Hours.GOLD); cornerRadius = round }, wash))
    isClickable = true; isFocusable = true; tag = c.tag
    val said = if (c.quiet.isEmpty()) tr(c.name).toString() else t("{0}. {1}", tr(c.name), tr(c.quiet))
    contentDescription = if (c.done) t("Done: {0}", said) else said
    put(FrameLayout(this@picCard).apply {
        addView(PicArt(this@picCard, c.pic), FrameLayout.LayoutParams(FILL, WRAP))
        if (c.done) addView(row {
            gravity = Gravity.CENTER; background = box(Hours.GOLD, 0, 13)
            put(icon(R.drawable.ic_check, Hours.INK, 16), 0, dp(16), dp(16))
        }, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.END).apply { setMargins(dp(8), dp(8), dp(8), dp(8)) })
    })
    put(col {
        gravity = Gravity.CENTER; pad(dp(8), dp(8), dp(8), dp(10))
        put(label(c.name, 16f, Hours.CARD_WORDS, BOLD) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
        if (c.quiet.isNotEmpty()) put(label(c.quiet, 13.5f, Hours.CARD_SOFT) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, 1)
    }, 0, FILL, 0, 1f)
    setOnClickListener { c.tap() }
}

/** Cards [across] to a row, two with large text and one with the largest. Cards in a row are as tall as each other. */
fun LinearLayout.cards(across: Int, list: List<Card>, top: Int = 0) {
    val big = context.big
    val n = if (big >= 1.7f) 1 else if (big >= 1.3f) minOf(across, 2) else across
    list.chunked(n).forEachIndexed { i, some ->
        put(context.row {
            isBaselineAligned = false
            some.forEachIndexed { k, x -> put(context.picCard(x), if (k == 0) 0 else context.dp(10), 0, FILL, 1f) }
            repeat(n - some.size) { put(View(context), context.dp(10), 0, 1, 1f) }
        }, if (i == 0) top else 10)
    }
}

/** A picture at three quarters of its part, on its own color. */
@SuppressLint("ViewConstructor")
private class PicArt(c: Context, private val pic: Pic) : View(c) {
    private val art = c.getDrawable(pic.res)!!
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) {
        val wide = MeasureSpec.getSize(w)
        setMeasuredDimension(wide, minOf(context.dp(104), maxOf(context.dp(68), wide * 62 / 100)))
    }
    override fun onDraw(g: Canvas) {
        g.drawColor(pic.color)
        // the drawings are 100 wide and 70 tall
        val s = minOf(width * .76f / 100f, height * .9f / 70f)
        val x = (width - 100 * s) / 2; val y = (height - 70 * s) / 2
        art.setBounds(x.toInt(), y.toInt(), (x + 100 * s).toInt(), (y + 70 * s).toInt()); art.draw(g)
    }
}
