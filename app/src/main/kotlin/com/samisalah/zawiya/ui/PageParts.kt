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
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO; tag = pic }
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
internal fun Context.picRow(pic: Pic, name: CharSequence, quiet: CharSequence = "", tag: String? = null, end: View? = null, /** Gold for the one that matters most. */ gold: Boolean = false, tap: (() -> Unit)? = null): View = PicRow(this).apply {
    this.tag = tag; background = rounded(if (gold) Hours.GOLD else Hours.CARD); clipToOutline = true; minimumHeight = dp(72); isBaselineAligned = false
    put(PicTile(this@picRow, pic), 0, dp(if (big > 1.3f) 52 else 72), FILL)
    words = col {
        pad(0, dp(10), 0, dp(10))
        put(onCream(name, 16.5f))
        if (quiet.isNotEmpty()) put(onCream(quiet, 14f, false).apply { if (gold) setTextColor(Hours.CARD_WORDS) }, 2)
    }
    put(words!!, 12, 0, WRAP, 1f)
    if (end != null) put(end, 8, WRAP, WRAP)
    pad(0, 0, dp(12), 0)
    if (tap != null) {
        isClickable = true; isFocusable = true; foreground = wash()
        contentDescription = if (quiet.isEmpty()) tr(name) else t("{0}. {1}", tr(name), tr(quiet))
        setOnClickListener { tap() }
    }
}

/** A [picRow], which the tests know by its kind. */
internal class PicRow(c: Context) : FitRow(c)

/**
 * A row of a picture, words and perhaps something at the end. Where a word wouldn’t fit beside the others they stand one under the
 * other, and a word too long even for that gets smaller letters. So no word is ever broken in two.
 */
open class FitRow(c: Context) : LinearLayout(c) {
    /** The column of words in the row. */
    var words: LinearLayout? = null
    private var beside: List<LayoutParams>? = null
    private var stacked = false
    init { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    override fun onMeasure(w: Int, h: Int) {
        val col = words
        if (col != null && MeasureSpec.getMode(w) != MeasureSpec.UNSPECIFIED) {
            val kept = beside ?: (0 until childCount).map { LayoutParams(getChildAt(it).layoutParams as LayoutParams) }.also { beside = it }
            val across = MeasureSpec.getSize(w) - paddingLeft - paddingRight
            var taken = 0
            for (i in kept.indices) {
                val v = getChildAt(i); val lp = kept[i]
                taken += lp.marginStart + lp.marginEnd
                if (v !== col) taken += if (lp.width >= 0) lp.width else { val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED); v.measure(any, any); v.measuredWidth }
            }
            val word = widest(col)
            stand(word > across - taken, kept)
            if (stacked) fit(col, across - (col.layoutParams as LayoutParams).marginStart)
        }
        super.onMeasure(w, h)
    }

    private fun texts(v: View): List<android.widget.TextView> = when (v) {
        is android.widget.TextView -> listOf(v)
        is android.view.ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }

    private fun longest(t: android.widget.TextView): Float = t.text.toString().split(' ', '\n', '-', '/').maxOfOrNull { t.paint.measureText(it) } ?: 0f

    private fun widest(col: View): Int = kotlin.math.ceil(texts(col).maxOfOrNull { longest(it) + it.paddingLeft + it.paddingRight } ?: 0f).toInt()

    private fun stand(up: Boolean, kept: List<LayoutParams>) {
        if (up == stacked) return
        stacked = up; orientation = if (up) VERTICAL else HORIZONTAL; gravity = if (up) Gravity.START else Gravity.CENTER_VERTICAL
        val at = indexOfChild(words)
        for (i in kept.indices) {
            val v = getChildAt(i); val lp = v.layoutParams as LayoutParams; val was = kept[i]
            lp.width = was.width; lp.height = was.height; lp.weight = was.weight; lp.gravity = was.gravity; lp.topMargin = was.topMargin; lp.marginStart = was.marginStart; lp.marginEnd = was.marginEnd
            if (!up) { lp.resolveLayoutDirection(layoutDirection); continue }
            lp.weight = 0f; lp.topMargin = if (i == 0) 0 else context.dp(8)
            // a card’s picture becomes a band across its head
            if (was.height == LayoutParams.MATCH_PARENT) { lp.width = LayoutParams.MATCH_PARENT; lp.height = context.dp(56); lp.marginEnd = -paddingEnd; clipToPadding = false }
            if (i == at) { lp.width = LayoutParams.MATCH_PARENT; if (paddingLeft == 0 && kept[0].height != LayoutParams.MATCH_PARENT) lp.marginStart = 0 }
            if (i > at) lp.gravity = Gravity.END
            lp.resolveLayoutDirection(layoutDirection) // it is in the middle of being measured, so the sides are settled here
        }
    }

    private fun fit(col: View, room: Int) {
        val least = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 13.5f, resources.displayMetrics)
        for (t in texts(col)) {
            val space = room - col.paddingLeft - col.paddingRight - t.paddingLeft - t.paddingRight
            val word = longest(t)
            if (space > 0 && word > space && t.textSize > least) t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, maxOf(least, t.textSize * space / word - 1))
        }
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

/** A prayer’s own sky as its row’s picture, the same sun or moon as on its strip. */
internal fun Context.skyTile(hour: com.samisalah.zawiya.core.Hour): View = android.widget.FrameLayout(this).apply {
    val side = dp(if (big > 1.3f) 32 else 44)
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO; background = rounded(hour.skyTop, if (big > 1.3f) 10 else 13); clipToOutline = true
    addView(SkyPic(context, hour, .72f, false, if (big > 1.3f) 6 else 8), android.widget.FrameLayout.LayoutParams(side, side))
}

private val icons = java.util.concurrent.Executors.newSingleThreadExecutor()

/** An app’s own icon as its row’s picture. The icon comes a moment later, and until then, or if the phone won’t give it, [else_] stands there. */
internal fun Context.appTile(pack: String, else_: Pic = Pic.APPS): View {
    val side = dp(if (big > 1.3f) 32 else 44)
    val art = android.widget.ImageView(this).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    // the row lets its picture take whatever size it asks for, so a box holds the icon to the others’ size
    val tile = android.widget.FrameLayout(this).apply {
        tag = APP_ICON; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO; background = rounded(else_.color, if (big > 1.3f) 10 else 13)
        addView(art, android.widget.FrameLayout.LayoutParams(side, side))
    }
    val pm = packageManager
    icons.execute {
        val d = runCatching { pm.getApplicationIcon(pack) }.getOrNull()
        mainExecutor.execute {
            if (d != null) { art.setImageDrawable(d); tile.background = null } else art.setImageDrawable(PicDrawable(getDrawable(else_.res)!!))
        }
    }
    return tile
}

/** How a tile with an app’s icon is known. */
internal const val APP_ICON = "app-icon"

/** A picture kept to its own shape in a square. */
private class PicDrawable(private val art: android.graphics.drawable.Drawable) : android.graphics.drawable.Drawable() {
    override fun draw(g: Canvas) { val w = bounds.width() * 72 / 100; val h = w * 7 / 10; val x = bounds.left + (bounds.width() - w) / 2; val y = bounds.top + (bounds.height() - h) / 2; art.setBounds(x, y, x + w, y + h); art.draw(g) }
    override fun setAlpha(a: Int) = Unit
    override fun setColorFilter(f: android.graphics.ColorFilter?) = Unit
    @Deprecated("Deprecated in Java") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}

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
