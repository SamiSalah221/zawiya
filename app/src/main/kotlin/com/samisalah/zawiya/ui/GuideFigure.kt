package com.samisalah.zawiya.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Arch
import com.samisalah.zawiya.core.Blob
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Dot
import com.samisalah.zawiya.core.Limb
import com.samisalah.zawiya.core.Motion
import com.samisalah.zawiya.core.Reel
import com.samisalah.zawiya.core.Role
import com.samisalah.zawiya.core.Shape
import com.samisalah.zawiya.core.Tag
import com.samisalah.zawiya.core.t
import kotlin.math.hypot

/**
 * A step of wudu or of the prayer, shown as it's done. It plays twice and then rests on the moment that says the most, so nothing keeps
 * moving in front of someone who is praying. The small button plays it again, or stops it, and once stopped it stays stopped: [reel] outlives
 * this view. A phone with its animations off starts at rest. The person stands in an arch of the guide’s own tile color.
 */
@SuppressLint("ViewConstructor")
internal class GuideFigure(c: Context, val step: String, woman: Boolean, sitting: Boolean = false, private val reel: Reel = Reel(), private val ink: Ink = Skin.SHUT_NIGHT, /** A picture only, with no button to play it. */ still: Boolean = false) : FrameLayout(c) {
    val clip = Motion.of(step, woman, sitting)
    private val film = Film(c)
    private val again = c.icon(R.drawable.ic_pause, ink.text, 22) as ImageView
    var playing = false; private set
    /** Its ground takes all the height it’s given, with the person standing at the bottom of it. */
    var fills = false
    /** Standing in a door: the door is its ground, and nothing counts under it. */
    var bare = false
    private val one = clip.secs + PAUSE
    private val all = one * (if (clip.secs > LONG) 1 else 2)
    private var lift = 0f
    /** One moment to stay on, for a picture of it. */
    var held: Float? = null; set(x) { field = x; playing = false; film.invalidate() }

    init {
        contentDescription = t(clip.says)
        film.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(film, LayoutParams(FILL, FILL))
        if (clip.moves && !still) {
            again.pad(c.dp(14), c.dp(14), c.dp(14), c.dp(14)); again.isClickable = true; again.isFocusable = true; again.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
            again.background = android.graphics.drawable.InsetDrawable(c.box(ink.bg, ink.edge, 24), c.dp(4))
            again.setOnClickListener { if (playing) stop() else play() }
            addView(again, LayoutParams(c.dp(48), c.dp(48), Gravity.BOTTOM or Gravity.END))
            face()
        }
    }

    private fun face() { again.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_again); again.contentDescription = t(if (playing) "Stop the picture" else "Show it again") }
    fun play() { if (!clip.moves) return; held = null; reel.done = false; reel.since = SystemClock.uptimeMillis(); go() }
    fun stop() { reel.done = true; rest() }
    private fun go() { playing = true; face(); film.invalidate() }
    private fun rest() { playing = false; face(); film.invalidate() }
    private fun gone() = (SystemClock.uptimeMillis() - reel.since) / 1000f

    override fun onVisibilityAggregated(visible: Boolean) {
        super.onVisibilityAggregated(visible)
        if (!clip.moves || held != null) return
        when {
            !visible -> if (playing) rest()
            playing || reel.done || !ValueAnimator.areAnimatorsEnabled() -> {}
            reel.since == 0L -> play()
            gone() < all -> go()
            else -> reel.done = true
        }
    }

    private inner class Film(c: Context) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private val arch = Path().apply {
            val w = Motion.W; val h = Motion.H
            moveTo(0f, h); lineTo(0f, Arch.SPRING); cubicTo(0f, Arch.C1_Y, Arch.C2_X, Arch.C2_Y, w / 2, 0f)
            cubicTo(w - Arch.C2_X, Arch.C2_Y, w, Arch.C1_Y, w, Arch.SPRING); lineTo(w, h); close()
        }

        /** The same arch with its sides drawn up by [more]. */
        private fun tall(more: Float) = Path().apply {
            val w = Motion.W
            moveTo(0f, Motion.H); lineTo(0f, Arch.SPRING - more); cubicTo(0f, Arch.C1_Y - more, Arch.C2_X, Arch.C2_Y - more, w / 2, -more)
            cubicTo(w - Arch.C2_X, Arch.C2_Y - more, w, Arch.C1_Y - more, w, Arch.SPRING - more); lineTo(w, Motion.H); close()
        }

        override fun onDraw(g: Canvas) {
            val k = minOf(width / Motion.W, height / Motion.H); if (k <= 0f) return
            var at = held ?: clip.rest; var next = at; var over = 0f
            if (playing) {
                // a short stop at the end of each time, then it fades over to the start, or to where it rests, instead of jumping
                val gone = gone()
                if (gone >= all) post { if (playing) stop() }
                else { val u = gone % one; at = minOf(u, clip.secs); over = 1 - (one - u) / FADE; next = if (gone + one >= all) clip.rest else 0f; postInvalidateOnAnimation() }
            }
            val spare = if (fills) height / k - Motion.H else 0f
            g.save(); g.translate((width - Motion.W * k) / 2, if (spare > 0) height - Motion.H * k else (height - Motion.H * k) / 2); g.scale(k, k)
            g.clipPath(if (spare > 0) tall(spare) else arch)
            // hands under a tap have nothing to stand on, so they go nearer the middle
            lift = if (clip.id == "hands" || clip.id == "arms") spare * .4f else 0f
            moment(g, at, k)
            // the next moment comes up over this one as a whole, ground and all, so no seam shows through
            if (over > 0f) { g.saveLayerAlpha(0f, 0f, Motion.W, Motion.H, (over.coerceAtMost(1f) * 255).toInt()); moment(g, next, k); g.restore() }
            g.restore()
        }

        private fun moment(g: Canvas, at: Float, k: Float) {
            if (!bare) g.drawColor(ink.panel)
            g.save(); g.translate(0f, -Motion.TOP - lift); for (s in clip.at(at)) if (!(bare && s is Dot && s.role == Role.MARK)) paint(g, s, k); g.restore()
        }

        private fun paint(g: Canvas, s: Shape, k: Float) {
            val alpha = (s.alpha.coerceIn(0f, 1f) * 255).toInt()
            // the dark parts get a light edge first, so they stand out from the ground
            // the round close up is ringed in gold already, and an edge would cover the ring
            val ringed = s is Dot && s.role == Role.MAT && s.rx == s.ry
            Colors.figureEdge(s.role)?.takeIf { !ringed }?.let { p.style = Paint.Style.STROKE; p.strokeWidth = EDGE; p.strokeJoin = Paint.Join.ROUND; p.color = it; p.alpha = alpha; shape(g, s) }
            p.style = Paint.Style.FILL; p.color = Colors.figure(s.role); p.alpha = alpha
            when (s) {
                is Dot, is Limb, is Blob -> shape(g, s)
                is Tag -> {
                    p.typeface = BOLD; p.textAlign = Paint.Align.CENTER; p.textSize = (sp(13.5f) / k).coerceIn(14f, 30f)
                    val m = p.fontMetrics; val word = t(s.word); val half = p.measureText(word) / 2
                    // with large letters it moves in from the edge
                    g.drawText(word, s.x.coerceIn(half + 4, maxOf(half + 4, Motion.W - half - 4)), minOf(s.y - (m.ascent + m.descent) / 2, Motion.H + Motion.TOP - 2 - m.descent), p)
                }
            }
        }

        private fun shape(g: Canvas, s: Shape) {
            when (s) {
                is Dot -> { g.save(); g.translate(s.x, s.y); g.rotate(s.turn); g.drawOval(-s.rx, -s.ry, s.rx, s.ry, p); g.restore() }
                is Limb -> { limb(s); g.drawPath(path, p) }
                is Blob -> { blob(s.xy); g.drawPath(path, p) }
                is Tag -> Unit
            }
        }

        /** Every piece runs the same way round, so where two of them overlap nothing is left out and nothing gets darker. */
        private fun limb(s: Limb) {
            path.rewind()
            for (i in s.wide.indices) path.addCircle(s.xy[2 * i], s.xy[2 * i + 1], s.wide[i] / 2, Path.Direction.CCW)
            for (i in 0 until s.wide.size - 1) {
                val x1 = s.xy[2 * i]; val y1 = s.xy[2 * i + 1]; val x2 = s.xy[2 * i + 2]; val y2 = s.xy[2 * i + 3]; val d = hypot(x2 - x1, y2 - y1); if (d < .01f) continue
                val nx = -(y2 - y1) / d; val ny = (x2 - x1) / d; val a = s.wide[i] / 2; val b = s.wide[i + 1] / 2
                path.moveTo(x1 + nx * a, y1 + ny * a); path.lineTo(x2 + nx * b, y2 + ny * b); path.lineTo(x2 - nx * b, y2 - ny * b); path.lineTo(x1 - nx * a, y1 - ny * a); path.close()
            }
        }

        private fun blob(q: FloatArray) {
            val n = q.size / 2; fun x(i: Int) = q[2 * ((i + n) % n)]
            fun y(i: Int) = q[2 * ((i + n) % n) + 1]
            path.rewind(); path.moveTo(x(0), y(0))
            for (i in 0 until n) path.cubicTo(x(i) + (x(i + 1) - x(i - 1)) / 6, y(i) + (y(i + 1) - y(i - 1)) / 6, x(i + 1) - (x(i + 2) - x(i)) / 6, y(i + 1) - (y(i + 2) - y(i)) / 6, x(i + 1), y(i + 1))
            path.close()
        }

        private fun sp(v: Float) = v * resources.displayMetrics.scaledDensity
    }

    private companion object {
        const val PAUSE = .7f; const val FADE = .22f
        /** Longer than this plays once. */
        const val LONG = 20f
        /** How wide the light edge of a dark part is, half of it showing. */
        const val EDGE = 3.2f
    }
}
