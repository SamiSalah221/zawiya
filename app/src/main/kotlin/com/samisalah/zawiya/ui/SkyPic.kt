package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours

/**
 * Where things stand when the sky is a whole page: the color at the top is held down to [hold], so words there read, the ground begins
 * at [ground] and deepens to [foot], and the sun or moon and the masjid stand between [top] and the ground. Without a [top] there’s no
 * room for them.
 */
class Stage(val hold: Float, val top: Float?, val ground: Float, val foot: Int)

/**
 * The sky of one part of the day at any size: the sun or the moon and stars, a masjid on the ground. [horizon] is how far down the
 * ground begins, and [masjid] can be left off. [orbSize] is the sun's radius in dp, or a part of the size when not given. It turns
 * around for Arabic, Urdu and Persian, all but the moon.
 */
class SkyArt(private val context: Context, private val hour: Hour, private val horizon: Float = .78f, private val masjid: Boolean = true, private val orbSize: Int = 0,
    /** There are words on it, from the start side: the sun or moon stands further along, and no star or tall dome is in their way. */ private val words: Boolean = false,
    /** Where the sun or the moon stands across, when something else needs its place. */ private val orbX: Float = if (words) .66f else hour.orbX) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    var stage: Stage? = null
        set(v) { field = v; invalidateSelf() }
    /** How far the words on it go: from the side they start on, and down. */
    var reach: () -> PointF = { PointF(bounds.width() * .5f, 0f) }

    override fun draw(g: Canvas) {
        val w = bounds.width().toFloat(); val h = bounds.height().toFloat(); val dp = context.dp(1).toFloat()
        g.save(); g.translate(bounds.left.toFloat(), bounds.top.toFloat()); g.clipRect(0f, 0f, w, h)
        p.style = Paint.Style.FILL
        val at = stage
        p.shader = if (at == null) LinearGradient(0f, 0f, 0f, h, hour.skyTop, hour.skyLow, Shader.TileMode.CLAMP) else {
            val held = (at.hold / h).coerceIn(0f, .98f)
            LinearGradient(0f, 0f, 0f, h, intArrayOf(hour.skyTop, hour.skyTop, if (at.top == null) hour.skyTop else hour.skyLow), floatArrayOf(0f, held, (at.ground / h).coerceIn(held + .01f, 1f)), Shader.TileMode.CLAMP)
        }
        g.drawRect(0f, 0f, w, h, p); p.shader = null
        val said = if (words) reach() else null
        // the ground begins under the last line, so no word stands on the hill
        val low = at?.ground ?: maxOf(h * horizon, minOf((said?.y ?: 0f) + 6 * dp, h - 4 * dp))
        // the room between the words and the ground, when this is a whole page
        val free = at?.top?.let { low - it }
        val r = if (free != null) minOf(46 * dp, free / 4.4f) else if (words) minOf(orbSize * dp, w * .065f) else if (orbSize > 0) orbSize * dp else minOf(w, h) * .13f
        val x = (if (RTL) 1 - orbX else orbX) * w; val y = if (free == null) hour.orbY * h else low - free * .55f
        val scene = at == null || free != null
        if (!scene) Unit
        else if (hour === Hours.ISHA) {
            p.color = WHITE
            val dot = (if (w < 120 * dp) 1.3f else 1.8f) * dp
            for ((sx, sy) in STARS) if (!words || sx > .4f) g.drawCircle((if (RTL) 1 - sx else sx) * w, if (free == null) sy * h else low - free * (1 - sy * 1.6f), dot, p)
            p.color = hour.orb; g.drawCircle(x, y, r * 1.1f, p)
            // the bite out of the moon, in the color of the sky at the top
            p.color = hour.skyTop; g.drawCircle(x + r * .5f, y - r * .25f, r * .95f, p)
        } else {
            p.color = 0x47FFFFFF; g.drawCircle(x, y, r * 1.7f, p)
            p.color = hour.orb; g.drawCircle(x, y, r, p)
        }
        if (words) {
            // as far as the longest line goes, and over the sun when a line does. Past that the sky is its own again
            val full = minOf(said!!.x + 10 * dp, w); val end = full + w * .16f
            p.shader = LinearGradient(if (RTL) w else 0f, 0f, if (RTL) w - end else end, 0f, intArrayOf(hour.veil, hour.veil, hour.veil and 0xFFFFFF), floatArrayOf(0f, full / end, 1f), Shader.TileMode.CLAMP)
            g.drawRect(0f, 0f, w, h, p); p.shader = null
        }
        g.save(); if (RTL) g.scale(-1f, 1f, w / 2, 0f)
        if (masjid && scene) {
            val q = minOf(w * .3f, if (free == null) h * (if (words) .5f else .62f) else free * .9f); val cx = w * .2f
            p.color = hour.dome; if (words) p.alpha = 0x66
            path.reset(); path.moveTo(cx - q / 2, low + 2 * dp); path.lineTo(cx - q / 2, low - q * .18f)
            path.cubicTo(cx - q / 2, low - q * .5f, cx - q * .12f, low - q * .55f, cx, low - q * .85f)
            path.cubicTo(cx + q * .12f, low - q * .55f, cx + q / 2, low - q * .5f, cx + q / 2, low - q * .18f)
            path.lineTo(cx + q / 2, low + 2 * dp); path.close(); g.drawPath(path, p)
            g.drawRect(cx + q * .66f, low - q * .95f, cx + q * .79f, low + q * .05f, p); p.alpha = 255
        }
        // a whole page has its ground near the bottom, so the hills are measured there and stay low
        val hill = if (words) minOf(h, 136 * dp) else if (at == null) h else minOf(h, 420 * dp)
        p.color = hour.land
        if (at != null) p.shader = LinearGradient(0f, low, 0f, low + 56 * dp, hour.land, at.foot, Shader.TileMode.CLAMP)
        path.reset(); path.moveTo(0f, low); path.cubicTo(w * .3f, low - hill * .09f, w * .6f, low + hill * .05f, w, low - hill * .05f)
        path.lineTo(w, h); path.lineTo(0f, h); path.close(); if (at == null || low < h) g.drawPath(path, p)
        p.shader = null
        g.restore()
        g.restore()
    }

    override fun setAlpha(a: Int) = Unit
    override fun setColorFilter(f: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.OPAQUE

    private companion object {
        // all high up: one lower down reads as a dot on the prayer's name, or sits on the dome
        val STARS = listOf(.1f to .2f, .22f to .1f, .35f to .17f, .47f to .28f, .76f to .1f, .86f to .19f, .94f to .11f)
    }
}

/** [SkyArt] as a view of its own, for a small sky beside something. */
@SuppressLint("ViewConstructor")
class SkyPic(c: Context, hour: Hour, horizon: Float = .78f, masjid: Boolean = true, orbSize: Int = 0, orbX: Float = hour.orbX) : View(c) {
    private val art = SkyArt(c, hour, horizon, masjid, orbSize, orbX = orbX)
    /** Set when the sky is a whole page. */
    var stage: Stage?
        get() = art.stage
        set(v) { art.stage = v; invalidate() }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) { art.setBounds(0, 0, width, height); art.draw(g) }
}

/** How far the longest line inside goes, from the side the reading starts on, and how far down the last one is. */
fun ViewGroup.wordsReach(): PointF {
    var far = 0f; var down = 0f
    fun look(v: View, left: Float, top: Float) {
        if (v.visibility != View.VISIBLE) return
        if (v is TextView) v.layout?.let { l ->
            val x = left + v.totalPaddingLeft
            if (v.text.isNotEmpty()) down = maxOf(down, top + v.totalPaddingTop + l.getLineBaseline(l.lineCount - 1) + v.paint.fontMetrics.descent * .6f)
            if (v.text.isNotEmpty()) for (i in 0 until l.lineCount) far = maxOf(far, if (RTL) width - x - l.getLineLeft(i) else x + l.getLineRight(i))
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) v.getChildAt(i).let { look(it, left + it.left, top + it.top) }
    }
    look(this, 0f, 0f)
    return PointF(far, down)
}
