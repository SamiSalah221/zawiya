package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.t

/** The tall pointed arch, standing on the bottom of [w] by [h] with its left side at [x] and its top at [y]. */
internal fun tallArch(p: Path, x: Float, y: Float, w: Float, h: Float) {
    p.rewind(); p.moveTo(x, y + h); p.lineTo(x, y + h * .46f)
    p.cubicTo(x, y + h * .24f, x + w * .27f, y + h * .16f, x + w / 2, y)
    p.cubicTo(x + w * .73f, y + h * .16f, x + w, y + h * .24f, x + w, y + h * .46f)
    p.lineTo(x + w, y + h); p.close()
}

/** One of the app’s pictures on its own color, filling whatever room it’s given. */
@SuppressLint("ViewConstructor")
internal class PicTile(c: Context, private val pic: Pic, private val part: Float = .8f, private val filled: Boolean = true) : View(c) {
    private val art = c.getDrawable(pic.res)!!
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) {
        if (filled) g.drawColor(pic.color)
        val s = minOf(width * part / 100f, height * part / 70f)
        val x = (width - 100 * s) / 2; val y = (height - 70 * s) / 2
        art.setBounds(x.toInt(), y.toInt(), (x + 100 * s).toInt(), (y + 70 * s).toInt()); art.draw(g)
    }
}

internal fun Context.rounded(color: Int, r: Int = 20): GradientDrawable = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }

/** A touch on something with round corners. */
internal fun Context.wash(r: Int = 20) = RippleDrawable(ColorStateList.valueOf(0x22000000), null, rounded(Color.WHITE, r))

/** Words on a cream card. */
internal fun Context.onCream(s: CharSequence, size: Float = 16f, bold: Boolean = true) = label(s, size, if (bold) Hours.CARD_WORDS else Hours.CARD_SOFT, if (bold) BOLD else TEXT)

/** A cream card. */
internal fun Context.cream(f: LinearLayout.() -> Unit): LinearLayout = col { background = rounded(Hours.CARD); clipToOutline = true; f() }

/** A link on a cream card, dark enough to read. */
internal fun Context.creamLink(s: CharSequence, tap: () -> Unit) = link(s, Night, tap).apply { setTextColor(Hours.CARD_WORDS) }

/**
 * A row that is a cream card: its picture on the start side, its name and how it stands. [end] is a mark or a link of its own.
 * [tag] is the page it opens, which the tests go by.
 */
internal fun Context.picRow(pic: Pic, name: CharSequence, quiet: CharSequence = "", tag: String? = null, end: View? = null, /** Gold for the one that matters most. */ gold: Boolean = false, tap: (() -> Unit)? = null): View = row {
    this.tag = tag; background = rounded(if (gold) Hours.GOLD else Hours.CARD); clipToOutline = true; minimumHeight = dp(72); isBaselineAligned = false
    put(PicTile(this@picRow, pic), 0, dp(if (big > 1.3f) 52 else 72), FILL)
    put(col {
        pad(0, dp(10), 0, dp(10))
        put(onCream(name, 16.5f))
        if (quiet.isNotEmpty()) put(onCream(quiet, 14f, false).apply { if (gold) setTextColor(Hours.CARD_WORDS) }, 2)
    }, 12, 0, WRAP, 1f)
    if (end != null) put(end, 8, WRAP, WRAP)
    pad(0, 0, dp(12), 0)
    if (tap != null) {
        isClickable = true; isFocusable = true; foreground = wash()
        contentDescription = if (quiet.isEmpty()) tr(name) else t("{0}. {1}", tr(name), tr(quiet))
        setOnClickListener { tap() }
    }
}

/** The round cream button that leads back, the same on every page that has one. */
internal fun Context.backButton(tap: () -> Unit): View = row {
    gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t("Back"); setOnClickListener { tap() }
    background = box(Hours.CARD, if (Night.light) 0x332A1430 else 0, 24); foreground = wash(24)
    put(icon(com.samisalah.zawiya.R.drawable.ic_back, Hours.INK, 22), 0, dp(22), dp(22))
}

/** The picture on a row of settings, smaller with large letters so the words keep their room. */
internal fun Context.rowTile(pic: Pic): View = mini(pic, if (big > 1.3f) 32 else 44)

/** An app’s own icon as its row’s picture. */
internal fun Context.appTile(pack: String): View = runCatching { packageManager.getApplicationIcon(pack) }.getOrNull()?.let { d ->
    val side = dp(if (big > 1.3f) 32 else 44)
    // the row lets its picture take whatever size it asks for, so a box holds the icon to the others’ size
    android.widget.FrameLayout(this).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(android.widget.ImageView(context).apply { setImageDrawable(d); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, android.widget.FrameLayout.LayoutParams(side, side))
    }
} ?: rowTile(Pic.APPS)

/** The mark on a card for what’s done. */
internal fun Context.doneBadge(size: Int = 26): View = row {
    gravity = Gravity.CENTER; background = box(Hours.GOLD, 0, size / 2); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    put(icon(com.samisalah.zawiya.R.drawable.ic_check, Hours.INK, size * 2 / 3), 0, dp(size * 2 / 3), dp(size * 2 / 3))
}.also { it.layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)) }

/** The widest word in [names], so a column is never made too narrow for one. */
internal fun Context.widest(names: List<String>, size: Float, face: android.graphics.Typeface = BOLD): Float {
    val p = android.text.TextPaint().apply { textSize = size * resources.displayMetrics.scaledDensity; typeface = face }
    return names.flatMap { it.split(' ') }.maxOfOrNull { p.measureText(it) } ?: 0f
}
