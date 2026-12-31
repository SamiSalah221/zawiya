package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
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
 * ground begins, and [masjid] can be left off. It turns around for Arabic, Urdu and Persian, all but the moon.
 */
@SuppressLint("ViewConstructor")
class SkyPic(c: Context, private val hour: Hour, private val horizon: Float = .78f, private val masjid: Boolean = true) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    var stage: Stage? = null
        set(v) { field = v; invalidate() }

    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val dp = context.dp(1).toFloat()
        p.style = Paint.Style.FILL
        val at = stage
        p.shader = if (at == null) LinearGradient(0f, 0f, 0f, h, hour.skyTop, hour.skyLow, Shader.TileMode.CLAMP) else {
            val held = (at.hold / h).coerceIn(0f, .98f)
            LinearGradient(0f, 0f, 0f, h, intArrayOf(hour.skyTop, hour.skyTop, if (at.top == null) hour.skyTop else hour.skyLow), floatArrayOf(0f, held, (at.ground / h).coerceIn(held + .01f, 1f)), Shader.TileMode.CLAMP)
        }
        g.drawRect(0f, 0f, w, h, p); p.shader = null
        val low = at?.ground ?: (h * horizon)
        // the room between the words and the ground, when this is a whole page
        val free = at?.top?.let { low - it }
        val r = if (free == null) minOf(w, h) * .13f else minOf(46 * dp, free / 4.4f)
        val x = (if (RTL) 1 - hour.orbX else hour.orbX) * w; val y = if (free == null) hour.orbY * h else low - free * .55f
        val scene = at == null || free != null
        if (!scene) Unit
        else if (hour === Hours.ISHA) {
            p.color = WHITE
            val dot = (if (w < 120 * dp) 1.3f else 1.8f) * dp
            for ((sx, sy) in STARS) g.drawCircle((if (RTL) 1 - sx else sx) * w, if (free == null) sy * h else low - free * (1 - sy * 1.6f), dot, p)
            p.color = hour.orb; g.drawCircle(x, y, r * 1.1f, p)
            // the bite out of the moon, in the color of the sky at the top
            p.color = hour.skyTop; g.drawCircle(x + r * .5f, y - r * .25f, r * .95f, p)
        } else {
            p.color = 0x47FFFFFF; g.drawCircle(x, y, r * 1.7f, p)
            p.color = hour.orb; g.drawCircle(x, y, r, p)
        }
        g.save(); if (RTL) g.scale(-1f, 1f, w / 2, 0f)
        if (masjid && scene) {
            val q = minOf(w * .3f, if (free == null) h * .62f else free * .9f); val cx = w * .2f
            p.color = hour.dome
            path.reset(); path.moveTo(cx - q / 2, low + 2 * dp); path.lineTo(cx - q / 2, low - q * .18f)
            path.cubicTo(cx - q / 2, low - q * .5f, cx - q * .12f, low - q * .55f, cx, low - q * .85f)
            path.cubicTo(cx + q * .12f, low - q * .55f, cx + q / 2, low - q * .5f, cx + q / 2, low - q * .18f)
            path.lineTo(cx + q / 2, low + 2 * dp); path.close(); g.drawPath(path, p)
            g.drawRect(cx + q * .66f, low - q * .95f, cx + q * .79f, low + q * .05f, p)
        }
        // a whole page has its ground near the bottom, so the hills are measured there and stay low
        val hill = if (at == null) h else minOf(h, 420 * dp)
        p.color = hour.land
        if (at != null) p.shader = LinearGradient(0f, low, 0f, low + 56 * dp, hour.land, at.foot, Shader.TileMode.CLAMP)
        path.reset(); path.moveTo(0f, low); path.cubicTo(w * .3f, low - hill * .09f, w * .6f, low + hill * .05f, w, low - hill * .05f)
        path.lineTo(w, h); path.lineTo(0f, h); path.close(); if (at == null || low < h) g.drawPath(path, p)
        p.shader = null
        g.restore()
    }

    private companion object {
        val STARS = listOf(.12f to .2f, .24f to .42f, .36f to .14f, .68f to .2f, .8f to .42f, .9f to .16f, .62f to .5f)
    }
}
