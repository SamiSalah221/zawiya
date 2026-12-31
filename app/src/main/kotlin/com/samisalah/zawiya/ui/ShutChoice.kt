package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.t

/**
 * One of a few things to pick on the closed phone: its picture on its color, the name and a quiet line. [strong] is the main one, on cream.
 * It says and does what [button] does. With large text the picture stands over the words, so they get the whole width.
 */
fun Context.choice(s: CharSequence, ink: Ink, strong: Boolean, pic: Pic, sub: CharSequence? = null, tap: () -> Unit): View =
    choice(s, ink, strong, pic.color, getDrawable(pic.res)!!, 100, 70, sub, tap)

/** The same with a picture from somewhere else, such as an app's own icon. [wide] and [tall] are the shape it was drawn in. */
fun Context.choice(s: CharSequence, ink: Ink, strong: Boolean, color: Int, art: Drawable, wide: Int, tall: Int, sub: CharSequence? = null, tap: () -> Unit): View = LinearLayout(this).apply {
    val stacked = big >= 1.5f
    orientation = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
    layoutDirection = if (RTL) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    minimumHeight = dp(if (big >= 1.5f) 64 else 88); gravity = Gravity.CENTER_VERTICAL
    background = RippleDrawable(ColorStateList.valueOf(0x33808080), box(if (strong) Hours.CARD else ink.panel, 0, 24), box(Color.WHITE, 0, 24))
    // the edge is drawn over the picture, so it goes all the way round
    if (!strong) foreground = box(Color.TRANSPARENT, ink.edge, 24)
    clipToOutline = true
    // on a small phone with large words, the words come first: only a band of its color is left of the picture
    val tight = stacked && resources.configuration.screenHeightDp < 720
    val tile = if (tight) View(context).apply { setBackgroundColor(color); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO } else ChoiceArt(context, color, art, wide, tall, if (stacked) 60 else 88)
    if (stacked) addView(tile, LinearLayout.LayoutParams(FILL, if (tight) dp(8) else WRAP)) else addView(tile, LinearLayout.LayoutParams(dp(if (resources.configuration.screenWidthDp < 360) 84 else 108), FILL))
    val words = col {
        pad(dp(14), dp(10), dp(14), dp(10)); gravity = Gravity.CENTER_VERTICAL
        put(label(s, 18f, if (strong) Hours.CARD_WORDS else ink.text, BOLD))
        if (sub != null) put(label(sub, 13.5f, if (strong) Hours.CARD_SOFT else ink.soft), 2)
    }
    if (stacked) addView(words, LinearLayout.LayoutParams(FILL, WRAP)) else addView(words, LinearLayout.LayoutParams(0, WRAP, 1f))
    isClickable = true; isFocusable = true
    contentDescription = if (sub == null) tr(s) else t("{0}. {1}", tr(s), tr(sub))
    setOnClickListener { tap() }
}

/** A small picture on its color, for the row of apps that stay open. */
fun Context.picTile(pic: Pic): View = ChoiceArt(this, pic.color, getDrawable(pic.res)!!, 100, 70, 44).apply { background = box(pic.color, 0, 14); clipToOutline = true }

/** Words under the sky stand in the middle of the page. */
fun <T : TextView> T.centred(): T = apply { gravity = Gravity.CENTER_HORIZONTAL; textAlignment = View.TEXT_ALIGNMENT_CENTER }

/** The picture, in the middle of its own color. It's as tall as the words beside it. */
@SuppressLint("ViewConstructor")
private class ChoiceArt(c: Context, private val color: Int, private val art: Drawable, private val wide: Int, private val tall: Int, private val least: Int) : View(c) {
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(
        MeasureSpec.getSize(w), if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.getSize(h) else context.dp(least))
    override fun onDraw(g: Canvas) {
        g.drawColor(color)
        val s = minOf(minOf(width * .7f, context.dp(68).toFloat()) / wide, minOf(height * .72f, context.dp(48).toFloat()) / tall)
        val x = (width - wide * s) / 2; val y = (height - tall * s) / 2
        art.layoutDirection = layoutDirection; art.setBounds(x.toInt(), y.toInt(), (x + wide * s).toInt(), (y + tall * s).toInt()); art.draw(g)
    }
}
