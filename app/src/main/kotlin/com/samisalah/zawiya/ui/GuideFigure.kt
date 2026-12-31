package com.samisalah.zawiya.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import com.samisalah.zawiya.core.Pose
import com.samisalah.zawiya.core.t

/** A person with no face, in one of the positions of the prayer. Blue marks what is washed. */
internal class GuideFigure(c: Context, val pose: Pose, private val woman: Boolean, private val wet: String? = null) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    init {
        contentDescription = t(when (pose) {
            Pose.STILL -> "A person standing"; Pose.OPEN -> "A person raising both hands"; Pose.FOLD -> "A person standing with hands folded"
            Pose.BOW -> "A person bowing"; Pose.DOWN -> "A person prostrating"; Pose.SIT -> "A person sitting"; Pose.SALAM -> "A person turning their head to give the salam"
        })
    }

    /** Head, then back, legs and arms as lines of points, in a box 200 wide and 175 tall. */
    private class Body(val head: FloatArray, val back: List<FloatArray>, val legs: List<FloatArray>, val arms: List<FloatArray>)

    private fun l(vararg n: Int) = FloatArray(n.size) { n[it].toFloat() }

    private fun body(): Body = when (pose) {
        Pose.OPEN -> Body(l(100, 34), listOf(l(100, 60, 100, 112)), listOf(l(93, 112, 91, 160), l(107, 112, 109, 160)), listOf(l(86, 64, 68, 78, 72, 46), l(114, 64, 132, 78, 128, 46)))
        Pose.FOLD -> Body(l(100, 34), listOf(l(100, 60, 100, 112)), listOf(l(93, 112, 91, 160), l(107, 112, 109, 160)), listOf(l(86, 64, 80, 88, 106, 90), l(114, 64, 120, 88, 94, 84)))
        Pose.STILL -> Body(l(100, 34), listOf(l(100, 60, 100, 112)), listOf(l(93, 112, 91, 160), l(107, 112, 109, 160)), listOf(l(86, 64, 80, 90, 82, 112), l(114, 64, 120, 90, 118, 112)))
        Pose.BOW -> Body(l(158, 92), listOf(l(84, 102, 136, 98)), listOf(l(80, 106, 82, 160)), listOf(l(130, 104, 90, 132)))
        Pose.DOWN -> Body(l(146, 148), listOf(l(68, 122, 126, 140)), listOf(l(66, 124, 90, 157, 44, 158)), listOf(l(122, 142, 112, 152, 128, 161)))
        Pose.SIT -> Body(l(88, 62), listOf(l(78, 142, 84, 90)), listOf(l(76, 148, 122, 154, 56, 160)), listOf(l(84, 96, 100, 122, 114, 146)))
        Pose.SALAM -> Body(l(100, 62), listOf(l(100, 90, 100, 138)), listOf(l(72, 154, 128, 154)), listOf(l(86, 94, 78, 122, 88, 144), l(114, 94, 122, 122, 112, 144)))
    }

    private val wetAt: List<FloatArray> get() = when (wet) {
        "hands" -> listOf(l(82, 112, 11), l(118, 112, 11)); "mouth" -> listOf(l(100, 42, 9)); "face" -> listOf(l(100, 36, 15))
        "arms" -> listOf(l(80, 90, 12), l(120, 90, 12), l(82, 112, 11), l(118, 112, 11)); "head" -> listOf(l(100, 24, 14)); "feet" -> listOf(l(91, 160, 12), l(109, 160, 12))
        else -> emptyList()
    }

    override fun onDraw(g: Canvas) {
        val k = minOf(width / 210f, height / 178f); if (k <= 0f) return
        g.save(); g.translate((width - 200 * k) / 2f, (height - 176 * k) / 2f); g.scale(k, k)
        val b = body(); val gold = Skin.OLD.gold
        p.style = Paint.Style.FILL; p.color = gold; p.alpha = 90; g.drawOval(18f, 161f, 182f, 175f, p); p.alpha = 255
        lines(g, b.legs, if (woman) 27f else 17f, if (woman) 0xFFE8EDFF.toInt() else 0xFFAEBBE6.toInt())
        lines(g, b.back, 31f, 0xFFE8EDFF.toInt())
        lines(g, b.arms, 16f, Skin.OLD.bg); lines(g, b.arms, 11f, WHITE)
        val x = b.head[0]; val y = b.head[1]
        p.style = Paint.Style.FILL
        if (woman) {
            g.save(); g.rotate(when (pose) { Pose.DOWN -> 100f; Pose.BOW -> 60f; else -> 0f }, x, y)
            path.rewind(); path.moveTo(x - 19, y); path.arcTo(x - 19, y - 19, x + 19, y + 19, 180f, 180f, false)
            path.rQuadTo(0f, 14f, if (pose == Pose.BOW) -2f else 5f, 26f); path.rQuadTo(-24f, 9f, -48f, 0f); path.rQuadTo(5f, -12f, 5f, -26f); path.close()
            p.color = gold; g.drawPath(path, p); g.restore()
            p.color = 0xFFD9A77F.toInt(); g.drawCircle(x, y, 12f, p)
        } else {
            p.color = 0xFFD9A77F.toInt(); g.drawCircle(x, y, 15f, p)
            p.color = gold; g.drawArc(RectF(x - 15, y - 17, x + 15, y + 13), 180f, 180f, true, p)
        }
        if (pose == Pose.SALAM) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.color = gold
            path.rewind(); path.moveTo(124f, 48f); path.rQuadTo(18f, 12f, 8f, 30f); path.rLineTo(-7f, -7f); path.moveTo(132f, 78f); path.rLineTo(9f, -5f)
            g.drawPath(path, p)
        }
        for (w in wetAt) {
            p.style = Paint.Style.FILL; p.color = 0x997DD3FF.toInt(); g.drawCircle(w[0], w[1], w[2], p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = WHITE; g.drawCircle(w[0], w[1], w[2], p)
        }
        g.restore()
    }

    private fun lines(g: Canvas, all: List<FloatArray>, wide: Float, color: Int) {
        p.style = Paint.Style.STROKE; p.strokeWidth = wide; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = color
        for (q in all) {
            path.rewind(); path.moveTo(q[0], q[1]); var i = 2; while (i < q.size) { path.lineTo(q[i], q[i + 1]); i += 2 }
            g.drawPath(path, p)
        }
    }
}
