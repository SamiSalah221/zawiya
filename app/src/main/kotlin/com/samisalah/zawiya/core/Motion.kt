package com.samisalah.zawiya.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * The moving pictures of the guide: how each part of wudu is washed, and how the body moves in the prayer.
 * Everything is worked out here as plain shapes in a box 240 wide and 200 tall, so any computer can test it, and the screen only
 * has to paint. The people have no faces. What each one shows is what the step says in GuideText, nothing more.
 */

/** What a shape is, so the screen picks the color. */
enum class Role { SKIN, SKIN2, CLOTH, CLOTH2, COVER, SCARF, HAIR, WATER, WET, MARK, MAT, STONE }

sealed class Shape { abstract val role: Role; abstract val alpha: Float }
/** A line with round ends that can get thinner along the way. [xy] are its points and [wide] its width at each. */
class Limb(override val role: Role, val xy: FloatArray, val wide: FloatArray, override val alpha: Float = 1f) : Shape()
class Dot(override val role: Role, val x: Float, val y: Float, val rx: Float, val ry: Float = rx, val turn: Float = 0f, override val alpha: Float = 1f) : Shape()
/** A closed outline with soft corners through its points. */
class Blob(override val role: Role, val xy: FloatArray, override val alpha: Float = 1f) : Shape()
/** A word beside the picture, like which side comes first. Looked up in the person's language when it's painted. */
class Tag(val word: String, val x: Float, val y: Float, override val alpha: Float = 1f) : Shape() { override val role = Role.MARK }

/** One moving picture. [rest] is the moment that says the most, for when nothing should move. */
class Clip(val id: String, val secs: Float, val rest: Float, /** What a screen reader says. */ val says: String, private val draw: (Float) -> List<Shape>) {
    val moves: Boolean get() = secs > 0f
    fun at(t: Float): List<Shape> = draw(t.coerceIn(0f, secs))
    fun still(): List<Shape> = at(rest)
}

object Motion {
    const val W = 240f
    const val H = 206f
    /** Where the top edge is, a little above 0 so a head never touches it. */
    const val TOP = -6f
    private const val FLOOR = 180f

    // ---- small tools ----

    private fun f(vararg n: Number) = FloatArray(n.size) { n[it].toFloat() }
    private fun ease(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * (3 - 2 * x) }
    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
    /** From 0 to 1 between [a] and [b], softly. */
    private fun part(t: Float, a: Float, b: Float) = ease((t - a) / (b - a))
    /** Up and back down, [n] times over the stretch from [a] to [b]. */
    private fun rub(t: Float, a: Float, b: Float, n: Int) = if (t <= a || t >= b) 0f else sin((t - a) / (b - a) * n * 2 * PI).toFloat()
    private fun rad(d: Float) = d * PI.toFloat() / 180f

    /** Where the joint between two bones goes. [side] picks which way it bends. */
    fun joint(ax: Float, ay: Float, bx: Float, by: Float, one: Float, two: Float, side: Float): FloatArray {
        val d = hypot(bx - ax, by - ay).coerceIn(abs(one - two) + .01f, one + two - .01f)
        val base = atan2(by - ay, bx - ax); val open = acos(((one * one + d * d - two * two) / (2 * one * d)).coerceIn(-1f, 1f))
        return f(ax + one * cos(base + side * open), ay + one * sin(base + side * open))
    }

    /** Runs through [keys], each a time and what the body looks like then. */
    private fun <T> along(keys: List<Pair<Float, T>>, t: Float, blend: (T, T, Float) -> T): T {
        val i = keys.indexOfLast { it.first <= t }.coerceAtLeast(0); val a = keys[i]; val b = keys.getOrNull(i + 1) ?: return a.second
        return blend(a.second, b.second, ease((t - a.first) / (b.first - a.first)))
    }

    // ---- someone seen from their right side, facing the qiblah ----

    const val SHIN = 42f; const val THIGH = 42f; const val BACK = 50f; const val ARM = 30f; private const val FOOT = 17f

    /**
     * How the body is placed. [lean] is the back, 0 upright and 90 level. [nod] is the head, the same way. [foot] is the near foot, 0 flat
     * and 90 on its toes, [far] the other one. [reach] shortens the arm when the elbow points away from the back.
     */
    class Side(val hx: Float, val hy: Float, val ax: Float, val ay: Float, val lean: Float, val nod: Float, val px: Float, val py: Float,
               val foot: Float = 0f, val far: Float = 0f, val reach: Float = 1f) {
        val shoulder get() = f(hx + BACK * sin(rad(lean)), hy - BACK * cos(rad(lean)))
        val head get() = shoulder.let { f(it[0] + 23 * sin(rad(nod)), it[1] - 23 * cos(rad(nod))) }
        val knee get() = joint(hx, hy, ax, ay, THIGH, SHIN, -1f)
        val elbow get() = shoulder.let { joint(it[0], it[1], px, py, ARM * reach, ARM * reach, 1f) }
        val toe get() = f(ax + FOOT * cos(rad(foot)), minOf(ay + FOOT * sin(rad(foot)), FLOOR))
    }

    private fun blend(a: Side, b: Side, t: Float) = Side(mix(a.hx, b.hx, t), mix(a.hy, b.hy, t), mix(a.ax, b.ax, t), mix(a.ay, b.ay, t), mix(a.lean, b.lean, t), mix(a.nod, b.nod, t),
        mix(a.px, b.px, t), mix(a.py, b.py, t), mix(a.foot, b.foot, t), mix(a.far, b.far, t), mix(a.reach, b.reach, t))

    val STAND = Side(76f, 90.5f, 76f, 174f, 0f, 6f, 82f, 98f)
    val FOLD = Side(76f, 90.5f, 76f, 174f, 0f, 14f, 95f, 68f)
    val BOW = Side(66f, 91f, 76f, 174f, 90f, 90f, 77f, 133f)
    private val SQUAT = Side(66f, 136f, 76f, 174f, 48f, 40f, 112f, 134f, reach = .95f)
    private val FOURS = Side(103f, 133f, 76f, 165f, 98f, 84f, 152f, 177f, 72f, 72f, .9f)
    val DOWN = Side(103f, 134f, 76f, 165f, 115f, 124f, 150f, 177f, 72f, 72f, .62f)
    val SIT = Side(77f, 153f, 74f, 166f, 2f, 12f, 111f, 157f, 72f, 180f)

    private fun side(s: Side, woman: Boolean): List<Shape> = buildList {
        val sh = s.shoulder; val hd = s.head; val k = s.knee; val e = s.elbow; val toe = s.toe
        val leg = if (woman) Role.CLOTH else Role.CLOTH2
        // the far leg and foot, a little behind
        val fx = s.ax + 5; val fy = s.ay + 9 * part(s.far, 90f, 180f)
        add(Limb(Role.SKIN2, f(fx, fy, fx + FOOT * cos(rad(s.far)), minOf(fy + FOOT * sin(rad(s.far)), FLOOR)), f(8, 6)))
        add(Limb(Role.CLOTH2, f(s.hx + 3, s.hy, k[0] + 5, k[1] - 1, s.ax + 5, s.ay - 3), f(18, 15, 11), .75f))
        add(Limb(Role.SKIN, f(s.ax, s.ay, toe[0], toe[1]), f(9, 7)))
        add(Limb(leg, f(s.hx, s.hy, k[0], k[1], mix(k[0], s.ax, if (woman) .8f else 1f), mix(k[1], s.ay - 3, if (woman) .8f else 1f)), if (woman) f(31, 31, 29) else f(23, 17, 12)))
        if (woman) add(Blob(Role.CLOTH, f(s.hx - 6, s.hy, k[0], k[1] + 6, mix(k[0], s.ax, .8f) - 6, mix(k[1], s.ay, .8f))))
        else add(Limb(Role.CLOTH, f(s.hx, s.hy, mix(s.hx, k[0], .62f), mix(s.hy, k[1], .62f)), f(27, 24)))
        add(Limb(Role.CLOTH, f(s.hx, s.hy, mix(s.hx, sh[0], .55f), mix(s.hy, sh[1], .55f), sh[0], sh[1]), f(28, 30, 22)))
        // neck, head and what covers it. The bump is the nose, so it's clear which way they face and what touches the floor
        add(Limb(Role.SKIN, f(sh[0], sh[1], hd[0], hd[1]), f(11, 11)))
        val n = rad(s.nod); fun at(x: Float, y: Float) = f(hd[0] + x * cos(n) - y * sin(n), hd[1] + x * sin(n) + y * cos(n))
        fun round(vararg q: Number): FloatArray { val o = FloatArray(q.size); for (i in q.indices step 2) at(q[i].toFloat(), q[i + 1].toFloat()).copyInto(o, i); return o }
        val nose = at(13.5f, 3f); add(Dot(Role.SKIN, hd[0], hd[1], 14f)); add(Dot(Role.SKIN, nose[0], nose[1], 3.2f))
        if (!woman) add(Blob(Role.COVER, round(12, -7, 8, -15, -3, -17.5, -13, -12, -15, -3, -4, -5)))
        // the near arm, with a thin edge so it reads against the shirt
        add(Limb(Role.CLOTH2, f(sh[0], sh[1] + 3, e[0], e[1], mix(e[0], s.px, .82f), mix(e[1], s.py, .82f)), f(17, 14.5, 12.5)))
        add(Limb(Role.CLOTH, f(sh[0], sh[1] + 3, e[0], e[1], mix(e[0], s.px, .8f), mix(e[1], s.py, .8f)), f(14, 11.5, 9.5)))
        // her scarf goes round the face and falls over the shoulder
        if (woman) add(Blob(Role.SCARF, round(11, -11, 3, -17, -9, -15.5, -17, -6, -18, 8, -20, 24, -17, 38, -2, 43, 13, 38, 17, 24, 13, 15, 6, 12, 2.5, 4, 5, -5)))
        // a palm lies flat once it's on the floor
        val flat = part(s.py, 160f, 176f); add(Limb(Role.SKIN, f(s.px - 2 * flat, s.py, s.px + 11 * flat, s.py), f(10.8 - 3 * flat, 10.8 - 5.4 * flat)))
    }

    private fun mat(): List<Shape> = listOf(Limb(Role.MAT, f(52, FLOOR + 5, 200, FLOOR + 5), f(7, 7)), Limb(Role.MARK, f(192, FLOOR + 5, 200, FLOOR + 5), f(7, 7), .7f))

    private fun side(id: String, says: String, woman: Boolean, rest: Float, vararg keys: Pair<Float, Side>, more: (Float) -> List<Shape> = { emptyList() }): Clip {
        val all = keys.toList()
        return Clip(id, all.last().first, rest, says) { t -> mat() + side(along(all, t, ::blend), woman) + more(t) }
    }

    /** The same shape somewhere else, [k] times as big. */
    private fun moved(s: Shape, dx: Float, dy: Float, k: Float = 1f): Shape { fun q(v: FloatArray) = FloatArray(v.size) { v[it] * k + if (it % 2 == 0) dx else dy }
        return when (s) { is Limb -> Limb(s.role, q(s.xy), FloatArray(s.wide.size) { s.wide[it] * k }, s.alpha); is Dot -> Dot(s.role, s.x * k + dx, s.y * k + dy, s.rx * k, s.ry * k, s.turn, s.alpha)
            is Blob -> Blob(s.role, q(s.xy), s.alpha); is Tag -> Tag(s.word, s.x * k + dx, s.y * k + dy, s.alpha) } }
    private fun Clip.shifted(dx: Float, dy: Float = 0f, k: Float = 1f) = Clip(id, secs, rest, says) { t -> at(t).map { moved(it, dx, dy, k) } }

    /** A soft ring on what the step is about. */
    private fun ring(x: Float, y: Float, a: Float, r: Float = 9f): List<Shape> = if (a <= 0f) emptyList() else listOf(Dot(Role.MARK, x, y, r, r, 0f, .28f * a), Dot(Role.MARK, x, y, r * .42f, r * .42f, 0f, a))

    // ---- someone facing us. Their right is on our left ----

    /** [rx],[ry] is the right hand and [lx],[ly] the left, from the middle of the body. [open] shows the palms. [turn] is the head, -1 to their right. [bend] is 1 with the elbows out and -1 with them under raised hands. */
    class Front(val rx: Float, val ry: Float, val lx: Float, val ly: Float, val open: Float = 0f, val turn: Float = 0f, val bend: Float = 1f)

    private fun blend(a: Front, b: Front, t: Float) = Front(mix(a.rx, b.rx, t), mix(a.ry, b.ry, t), mix(a.lx, b.lx, t), mix(a.ly, b.ly, t), mix(a.open, b.open, t), mix(a.turn, b.turn, t), mix(a.bend, b.bend, t))

    val SIDES = Front(-29f, 111.4f, 29f, 111.4f)
    val RAISED = Front(-41f, 58f, 41f, 58f, 1f, bend = -1f)
    val FOLDED = Front(9f, 81f, -11f, 90f)
    private val LAP = Front(-27f, 146f, 27f, 146f)

    private fun front(s: Front, woman: Boolean, sits: Boolean): List<Shape> = buildList {
        val c = W / 2; val top = if (sits) 86f else 48f; val low = if (sits) 146f else 104f
        if (sits) {
            // knees to the front, with the shins folded under
            add(Blob(Role.CLOTH2, f(c - 47, 170, c - 40, 152, c - 14, 144, c + 14, 144, c + 40, 152, c + 47, 170, c + 34, 180, c - 34, 180)))
            add(Limb(Role.CLOTH, f(c - 13, 150, c - 32, 165), f(27, 25))); add(Limb(Role.CLOTH, f(c + 13, 150, c + 32, 165), f(27, 25)))
        } else {
            add(Limb(Role.SKIN, f(c - 11, 176, c - 14, 179), f(11, 9))); add(Limb(Role.SKIN, f(c + 11, 176, c + 14, 179), f(11, 9)))
            if (woman) add(Blob(Role.CLOTH, f(c - 19, 96, c - 25, 140, c - 29, 174, c, 177, c + 29, 174, c + 25, 140, c + 19, 96)))
            else {
                add(Limb(Role.CLOTH2, f(c - 9, 110, c - 11, 171), f(19, 14))); add(Limb(Role.CLOTH2, f(c + 9, 110, c + 11, 171), f(19, 14)))
                add(Blob(Role.CLOTH, f(c - 20, 90, c - 23, 124, c - 21, 142, c, 144, c + 21, 142, c + 23, 124, c + 20, 90)))
            }
        }
        add(Blob(Role.CLOTH, f(c - 9, top - 9, c - 24, top - 3, c - 27, top + 10, c - 22, mix(top, low, .5f), c - 21, low, c, low + 4, c + 21, low, c + 22, mix(top, low, .5f), c + 27, top + 10, c + 24, top - 3, c + 9, top - 9)))
        val hy = top - 27; val x = c + s.turn * 3
        add(Limb(Role.SKIN, f(c, top - 6, c, hy), f(12, 12)))
        add(Dot(Role.SKIN, x, hy, 14.5f, 16f))
        val a = abs(s.turn).coerceAtMost(1f); fun nose(x: Float, r: Float) = Blob(Role.SKIN, f(x, hy - 5, x + s.turn * r * .8 * a, hy - .5, x + s.turn * r * a, hy + 2.5, x + s.turn * r * .7 * a, hy + 5, x, hy + 7))
        if (a > .1f) add(nose(x + s.turn * 12, 6.5f))
        if (woman) {
            val o = s.turn * 5.5f
            add(Blob(Role.SCARF, f(c - 20, hy + 4, c - 17, hy - 14, c, hy - 21, c + 17, hy - 14, c + 20, hy + 4, c + 24, hy + 26, c + 14, hy + 36, c, hy + 38, c - 14, hy + 36, c - 24, hy + 26)))
            add(Dot(Role.SKIN, x + o, hy + 1, 11.5f, 13.5f));
            if (a > .1f) add(nose(x + o + s.turn * 9f, 6.5f))
        } else {
            add(Blob(Role.COVER, f(x - 14.5, hy - 5, x - 12, hy - 15, x, hy - 19, x + 12, hy - 15, x + 14.5, hy - 5, x, hy - 8)))
            if (a > .1f) add(Dot(Role.SKIN2, x - s.turn * 5, hy + 3, 2.8f, 4.4f, 0f, a))
        }
        // the left arm first, so the right hand lies over it
        fun arm(side: Float, px: Float, py: Float) {
            val sx = c + side * 21; val sy = top + 4; val j = joint(sx, sy, c + px, py, ARM, ARM, -side); val u = (1 - s.bend) / 2; val o = joint(sx, sy, c + px, py, ARM, ARM, side); val e = f(mix(j[0], o[0], u), mix(j[1], o[1], u))
            val wx = mix(e[0], c + px, .8f); val wy = mix(e[1], py, .8f)
            add(Limb(Role.CLOTH2, f(sx, sy, e[0], e[1], wx, wy), f(17, 14.5, 12.5))); add(Limb(Role.CLOTH, f(sx, sy, e[0], e[1], wx, wy), f(14, 11.5, 9.5)))
            val a = atan2(py - e[1], c + px - e[0]) * 180f / PI.toFloat()
            if (s.open > .5f) addAll(hand(c + px, py + 2, -90f - side * 4, .62f, -side, .5f))
            else add(Limb(Role.SKIN, f(wx, wy, c + px + 4 * cos(rad(a)), py + 4 * sin(rad(a))), f(8.5, 9.5)))
        }
        arm(1f, s.lx, s.ly); arm(-1f, s.rx, s.ry)
    }

    private fun front(id: String, says: String, woman: Boolean, sits: Boolean, rest: Float, vararg keys: Pair<Float, Front>, more: (Float) -> List<Shape> = { emptyList() }): Clip {
        val all = keys.toList(); val rug = listOf(Dot(Role.MAT, W / 2, FLOOR + 3, 74f, 9f))
        return Clip(id, all.last().first, rest, says) { t -> rug + front(along(all, t, ::blend), woman, sits) + more(t) }
    }

    /**
     * A hand from its wrist at [x],[y], pointing [a] degrees. [thumb] is the side the thumb is on. [spread] opens the fingers.
     */
    private fun hand(x: Float, y: Float, a: Float, k: Float, thumb: Float, spread: Float = .3f, role: Role = Role.SKIN): List<Shape> = buildList {
        val c = cos(rad(a)); val s = sin(rad(a)); fun p(u: Float, v: Float) = f(x + (u * c - v * s) * k, y + (u * s + v * c) * k)
        fun line(w1: Float, w2: Float, vararg q: Float) { val m = FloatArray(q.size); for (i in q.indices step 2) p(q[i], q[i + 1]).copyInto(m, i); add(Limb(role, m, FloatArray(q.size / 2) { mix(w1, w2, it / (q.size / 2 - 1f)) * k })) }
        val t = thumb
        line(9f, 7f, 6f, 9f * t, 15f, (15f + 4 * spread) * t, 23f, (17f + 7 * spread) * t)
        line(17f, 23f, 0f, 0f, 15f, 0f)
        val long = floatArrayOf(18f, 21f, 19.5f, 15f)
        for (i in 0..3) { val v = (8.4f - i * 5.6f) * t; val o = (1.5f - i) * spread * 5f * t; line(6.6f, 5.4f, 18f, v, 18f + long[i], v + o) }
    }

    // ---- close by, for washing ----

    /** Falling water, always on the move. */
    private fun stream(x: Float, top: Float, low: Float, t: Float, wide: Float = 7f): List<Shape> = buildList {
        add(Limb(Role.WATER, f(x, top, x, low), f(wide, wide * .8f), .55f))
        for (i in 0..2) { val p = ((t * 1.6f + i / 3f) % 1f); add(Limb(Role.WATER, f(x - 1, mix(top, low - 8, p), x - 1, mix(top, low - 8, p) + 7), f(2.4, 2.4), .9f)) }
        for (i in 0..3) { val p = ((t * 1.3f + i / 4f) % 1f); val d = if (i % 2 == 0) 1 else -1; add(Dot(Role.WATER, x + d * (5 + 17 * p), low + 3 - 10 * p * (1 - p) * 3 + 9 * p, 2.3f, 2.3f, 0f, .85f * (1 - p))) }
    }

    private fun tap(x: Float, y: Float): List<Shape> = listOf(Limb(Role.STONE, f(x - 46, y - 4, x - 6, y - 4, x, y + 6), f(11, 11, 11)), Limb(Role.STONE, f(x - 26, y - 4, x - 26, y - 15), f(6, 6)), Limb(Role.STONE, f(x - 34, y - 16, x - 18, y - 16), f(6, 6)))

    /** The three times, filling one by one. */
    private fun times(t: Float, each: Float, n: Int = 3): List<Shape> = (0 until n).map { Dot(Role.MARK, W / 2 + (it - (n - 1) / 2f) * 14, 192f, 3.6f, 3.6f, 0f, if (t >= (it + .75f) * each) 1f else .28f) }

    private fun hands(): Clip = Clip("hands", 7.2f, 6.65f, "Two hands under running water, rubbing palm on palm, then between the fingers") { t ->
        val x = W / 2; val mid = part(t, 3.0f, 3.6f) - part(t, 6.7f, 7.2f)
        buildList {
            addAll(tap(x, 26f)); addAll(stream(x, 38f, 92f, t))
            val r = rub(t % 2.4f, .1f, 2.3f, 2) * 11
            // the left hand lies under and the right one goes over it. Then they meet from both sides, fingers between fingers
            val la = mix(-24f, -8f, mid); val ra = mix(204f, 188f, mid); val gap = mix(0f, 9f, mid)
            val lx = x - 40 - gap - r * mid * .5f; val ly = 124f - 6 * mid; val rx = x + 40 + gap + r * mix(.9f, .5f, mid); val ry = 110f + mix(0f, 9f, mid) - r * .35f * (1 - mid)
            add(Limb(Role.CLOTH2, f(lx - 78, ly + 38, lx - 44, ly + 20), f(37, 33))); add(Limb(Role.SKIN2, f(lx - 44, ly + 20, lx, ly), f(25, 20))); addAll(hand(lx, ly, la, 1.42f, -1f, .1f + .5f * mid, Role.SKIN2))
            add(Limb(Role.CLOTH2, f(rx + 78, ry + 42, rx + 44, ry + 22), f(37, 33))); add(Limb(Role.SKIN, f(rx + 44, ry + 22, rx, ry), f(25, 20))); addAll(hand(rx, ry, ra, 1.42f, 1f, .1f + .5f * mid))
            for (i in 0..2) { val p = (t * 1.1f + i / 3f) % 1f; add(Dot(Role.WATER, x - 18 + i * 18, 136 + 40 * p, 2.6f, 3.4f, 0f, .8f * (1 - p))) }
            addAll(times(t, 2.4f))
        }
    }

    /** A head from the side, with no eye. The nose, lips and chin only mark where the water goes. */
    private fun profile(x: Float, y: Float, woman: Boolean): List<Shape> = listOf(
        Limb(Role.SKIN, f(x - 8, y + 30, x - 14, y + 84), f(36, 42)),
        Blob(Role.CLOTH, f(x - 32, y + 72, x - 60, y + 90, x - 78, y + 128, x - 20, y + 134, x + 44, y + 130, x + 34, y + 96, x + 12, y + 78, x - 10, y + 80)),
        Blob(Role.SKIN, f(x - 38, y - 10, x - 30, y - 40, x, y - 50, x + 28, y - 40, x + 36, y - 16, x + 38, y - 4, x + 50, y + 11, x + 48, y + 17, x + 37, y + 19, x + 41, y + 26, x + 37, y + 30, x + 39, y + 36, x + 33, y + 39, x + 31, y + 50, x + 14, y + 55, x - 8, y + 44, x - 28, y + 24)),
    ) + if (woman) listOf(Blob(Role.SCARF, f(x + 35, y - 25, x + 27, y - 50, x, y - 61, x - 36, y - 52, x - 50, y - 18, x - 48, y + 30, x - 62, y + 84, x - 42, y + 110, x + 18, y + 114, x + 40, y + 92, x + 30, y + 66, x + 24, y + 53, x + 6, y + 44, x - 5, y + 20, x - 1, y - 10, x + 13, y - 30)))
        else listOf(Blob(Role.HAIR, f(x + 33, y - 24, x + 26, y - 47, x - 2, y - 58, x - 34, y - 48, x - 46, y - 16, x - 38, y + 18, x - 24, y + 26, x - 16, y + 8, x - 10, y - 14, x + 8, y - 28)), Dot(Role.SKIN2, x - 9f, y + 4f, 7f, 10.5f, 12f))

    private fun cup(x: Float, y: Float, water: Float): List<Shape> = buildList {
        add(Limb(Role.CLOTH2, f(x + 46, y + 104, x + 40, y + 66), f(40, 36))); add(Limb(Role.SKIN, f(x + 40, y + 66, x + 22, y + 14), f(25, 19)))
        if (water > 0) add(Dot(Role.WATER, x + 1, y - 3, 13f, 6f * water, -8f, .85f))
        add(Limb(Role.SKIN, f(x + 20, y + 13, x + 6, y + 9, x - 9, y + 5, x - 17, y - 2), f(20, 16, 11, 7))); add(Limb(Role.SKIN, f(x + 20, y + 8, x + 17, y - 6), f(10, 7)))
    }

    private fun mouth(woman: Boolean): Clip = Clip("mouth", 8f, 1.5f, "A hand brings water to the mouth and the water comes out again, then the same with the nose") { t ->
        buildList {
            val x = 92f; val y = 72f; addAll(profile(x, y, woman))
            val second = t >= 4f; val u = t % 4f; val up = part(u, .2f, 1.1f) - part(u, 1.9f, 2.6f)
            val tx = x + if (second) 57 else 50; val ty = y + if (second) 24 else 38
            val hx = mix(x + 92, tx, up); val hy = mix(y + 76, ty, up); val left = 1 - part(u, 1.1f, 1.7f)
            // out again, away from the face
            val out = (u - 2.3f) / 1.3f
            if (out in 0f..1f) for (i in 0..6) { val p = (out * 1.35f - i * .06f); if (p in 0f..1f) add(Dot(Role.WATER, x + (if (second) 47 else 42) + (if (second) 22 else 44) * p + i % 3 * 2, y + (if (second) 21 else 31) + 74 * p * p + (i % 2) * 3, 3.1f - i * .2f, 3.6f - i * .2f, 0f, .9f * (1 - p * .7f))) }
            val a = part(u, .9f, 1.3f) - part(u, 2.9f, 3.5f)
            addAll(ring(x + if (second) 47 else 40, y + if (second) 13 else 30, a, 12f))
            addAll(cup(hx, hy, left))
        }
    }

    private fun face(woman: Boolean): Clip = Clip("face", 5.2f, 2.1f, "Two wet hands wash the face, from the hairline down to the chin and out to the ears") { t ->
        buildList {
            val x = W / 2; val y = 84f
            add(Limb(Role.SKIN, f(x, y + 40, x, y + 78), f(38, 42))); add(Blob(Role.CLOTH, f(x - 26, y + 70, x - 70, y + 84, x - 92, y + 128, x, y + 134, x + 92, y + 128, x + 70, y + 84, x + 26, y + 70, x, y + 80)))
            if (woman) add(Blob(Role.SCARF, f(x - 50, y - 14, x - 41, y - 48, x, y - 66, x + 41, y - 48, x + 50, y - 14, x + 51, y + 38, x + 68, y + 90, x, y + 112, x - 68, y + 90, x - 51, y + 38)))
            else { add(Dot(Role.SKIN2, x - 42, y + 2, 7f, 11f)); add(Dot(Role.SKIN2, x + 42, y + 2, 7f, 11f)) }
            val up = if (woman) y - 42 else y - 54
            add(Blob(Role.SKIN, f(x - 41, y - 12, x - 34, up + 12, x, up, x + 34, up + 12, x + 41, y - 12, x + 37, y + 20, x + 20, y + 46, x, y + 53, x - 20, y + 46, x - 37, y + 20)))
            if (!woman) add(Blob(Role.HAIR, f(x - 43, y - 8, x - 42, y - 38, x - 20, y - 60, x, y - 64, x + 20, y - 60, x + 42, y - 38, x + 43, y - 8, x + 34, y - 28, x, y - 38, x - 34, y - 28)))
            val come = part(t, .1f, .9f); val down = part(t, 1.0f, 2.5f); val apart = part(t, 2.5f, 3.3f); val gone = part(t, 3.6f, 4.4f)
            // the wet part grows behind the hands, out to the ears at the end
            if (down > 0) add(Blob(Role.WET, mix(18f, 35f, apart).let { w -> val e = mix(y - 34, y + 46, down); f(x - w * .9f, y - 27, x, y - 33, x + w * .9f, y - 27, x + w, mix(y - 28, y + 6, down), x + w * .55f, e, x, e + 3, x - w * .55f, e, x - w, mix(y - 28, y + 6, down)) }, .38f * (1 - part(t, 4.7f, 5.2f))))
            val hy = mix(mix(y + 118, y + 22, come), y + 72, down) + 40 * gone - 34 * apart; val hx = 17 + 23 * apart + 14 * gone
            for (s in listOf(-1f, 1f)) { val a = -90f - s * mix(6f, -9f, apart)
                add(Limb(Role.CLOTH2, f(x + s * (hx + 44), hy + 74, x + s * (hx + 32), hy + 52), f(34, 30))); add(Limb(Role.SKIN2, f(x + s * (hx + 32), hy + 52, x + s * hx, hy), f(22, 18))); addAll(hand(x + s * hx, hy, a, 1.3f, -s, .12f, Role.SKIN2)) }
            for (i in 0..3) { val p = (t * .9f + i / 4f) % 1f; if (down > .3f && gone < 1f) add(Dot(Role.WATER, x - 21 + i * 14, y + 50 + 42 * p, 2.4f, 3.2f, 0f, .8f * (1 - p))) }
        }
    }

    private fun flip(s: Shape): Shape = when (s) {
        is Limb -> Limb(s.role, FloatArray(s.xy.size) { if (it % 2 == 0) W - s.xy[it] else s.xy[it] }, s.wide, s.alpha)
        is Dot -> Dot(s.role, W - s.x, s.y, s.rx, s.ry, -s.turn, s.alpha)
        is Blob -> Blob(s.role, FloatArray(s.xy.size) { if (it % 2 == 0) W - s.xy[it] else s.xy[it] }, s.alpha)
        is Tag -> s
    }

    /** The right one first and then the left, with its name beside it. */
    private fun both(id: String, one: Float, rest: Float, says: String, draw: (Float) -> List<Shape>) = Clip(id, one * 2, rest, says) { t ->
        val left = t >= one; val u = if (left) t - one else t
        (if (left) draw(u).map(::flip) else draw(u)) + Tag(if (left) "Left" else "Right", W / 2, 190f)
    }

    private fun arms(): Clip = both("arms", 4.6f, 2.5f, "A hand washes the right arm from the fingertips to past the elbow, then the left arm the same way") { t ->
        buildList {
            // their own arm, held out with the sleeve rolled up over the elbow
            val sx = 218f; val sy = 74f; val ex = 144f; val ey = 104f; val wx = 74f; val wy = 88f
            add(Limb(Role.SKIN, f(sx, sy, ex, ey, wx, wy), f(38, 31, 21))); addAll(hand(wx, wy, 194f, 1.35f, 1f, .15f))
            add(Limb(Role.CLOTH, f(sx + 26, sy - 12, 184, 88), f(54, 46))); add(Limb(Role.CLOTH2, f(177, 72, 188, 108), f(9, 9)))
            val go = part(t, .7f, 3.1f); val here = part(t, 0f, .6f) - part(t, 3.5f, 4.3f); val k = go * 1.62f
            fun on(q: Float): FloatArray = when { q < .35f -> f(mix(28f, wx, q / .35f), mix(77f, wy, q / .35f)); q < 1.25f -> f(mix(wx, ex, (q - .35f) / .9f), mix(wy, ey, (q - .35f) / .9f)); else -> f(mix(ex, 168f, (q - 1.25f) / .37f), mix(ey, 94f, (q - 1.25f) / .37f)) }
            if (go > 0) { val line = ArrayList<Float>(); var q = 0f; while (q < k) { on(q).forEach(line::add); q += .08f }; on(k).forEach(line::add)
                add(Limb(Role.WET, line.toFloatArray(), FloatArray(line.size / 2) { mix(20f, 30f, it / (line.size / 2f)) }, .42f * (1 - part(t, 4.1f, 4.6f)))) }
            val p = on(k); val hy = p[1] + 13 + 74 * (1 - here); val hx = p[0] + 6 + rub(t, .7f, 3.1f, 5) * 2.5f
            add(Limb(Role.CLOTH2, f(hx + 50, hy + 82, hx + 38, hy + 58), f(36, 32))); add(Limb(Role.SKIN2, f(hx + 38, hy + 58, hx + 12, hy + 20), f(24, 19))); addAll(hand(hx + 12, hy + 20, 246f, 1.3f, 1f, .1f, Role.SKIN2))
            if (here > .5f) for (i in 0..2) { val d = (t * 1.2f + i / 3f) % 1f; add(Dot(Role.WATER, p[0] - 14 + i * 9, p[1] + 20 + 46 * d, 2.5f, 3.3f, 0f, .8f * (1 - d))) }
        }
    }

    private fun head(): Clip = Clip("head", 7f, 1.7f, "Wet hands wipe the head once, from the front to the back and return, then the ears") { t ->
        buildList {
            val x = 116f; val y = 82f; addAll(profile(x, y, false))
            // along the top of the head, from the hairline to the nape
            fun on(q: Float): FloatArray { val a = mix(-38f, -172f, q); return f(x - 6 + 34 * cos(rad(a)), y - 14 + 37 * sin(rad(a))) }
            val back = part(t, .9f, 2.3f); val home = part(t, 2.4f, 3.7f); val q = back - home; val ear = part(t, 3.9f, 4.6f); val gone = part(t, 6.1f, 6.9f); val come = part(t, .1f, .8f)
            if (back > 0) { val line = ArrayList<Float>(); for (i in 0..14) on(back * i / 14f).forEach(line::add); add(Limb(Role.WATER, line.toFloatArray(), FloatArray(15) { 15f }, .5f * (1 - part(t, 6.3f, 7f)))) }
            val p = on(q); val s = rub(t, 4.6f, 6.1f, 2) * 3
            val hx = mix(mix(p[0] + 40, p[0], come), x - 9, ear) + 60 * gone; val hy = mix(mix(p[1] - 6, p[1], come), y + 4 + s, ear) + 30 * gone
            if (ear > .6f) addAll(ring(x - 9, y + 4, (1 - gone), 13f))
            // the arm comes over from the front
            val tip = mix(mix(186f, 150f, q), 200f, ear); val wx = hx - 34 * cos(rad(tip)); val wy = hy - 34 * sin(rad(tip)) - 6 * (1 - ear)
            add(Limb(Role.CLOTH2, f(222, y + 82, 212, y + 48), f(38, 34))); add(Limb(Role.SKIN2, f(212, y + 48, mix(wx, 212f, .3f) + 12, mix(wy, y + 48, .3f) - 4, wx, wy), f(25, 23, 18)))
            if (ear < .5f) addAll(hand(wx, wy, tip, 1.15f, -1f, .1f, Role.SKIN2))
            else { add(Limb(Role.SKIN2, f(wx, wy, mix(wx, hx, .55f), mix(wy, hy, .55f)), f(20, 19))); add(Limb(Role.SKIN2, f(mix(wx, hx, .5f), mix(wy, hy, .5f) - 4, hx + 1, hy), f(8, 6.5))); add(Limb(Role.SKIN2, f(mix(wx, hx, .4f), mix(wy, hy, .4f) + 7, hx + 6, hy + 11), f(8, 6.5))) }
        }
    }

    private fun feet(): Clip = both("feet", 4.6f, 2.3f, "A hand washes the right foot, between the toes and up over the ankle, then the left foot the same way") { t ->
        buildList {
            add(Limb(Role.STONE, f(26, 170, 214, 170), f(8, 8), .6f))
            // the lower leg with the trouser rolled up, the heel on the right and the toes on the left
            add(Limb(Role.SKIN, f(166, 40, 164, 92, 161, 134), f(41, 33, 28))); add(Blob(Role.SKIN, f(147, 122, 128, 134, 98, 146, 70, 151, 60, 158, 66, 165, 110, 166, 150, 166, 176, 165, 184, 154, 177, 136, 175, 122)))
            for (i in 0..4) add(Dot(Role.SKIN, 62f + i * 5.6f, 158.5f - i * 1.3f - (if (i == 0) 0f else 1f), if (i == 0) 9f else 5.6f, if (i == 0) 7f else 5.2f))
            for (i in 1..4) add(Limb(Role.SKIN2, f(61.5 + i * 5.7, 151.5 - i * 1.2, 60.5 + i * 5.7, 157 - i * 1.2), f(1.6, 1.6)))
            add(Dot(Role.SKIN2, 160f, 138f, 5.5f, 6f, 0f, .8f)); add(Limb(Role.CLOTH, f(168, 16, 166, 46), f(56, 52))); add(Limb(Role.CLOTH2, f(142, 54, 191, 54), f(9, 9)))
            val here = part(t, 0f, .6f) - part(t, 3.6f, 4.4f); val go = part(t, 1.7f, 3.2f)
            fun on(q: Float): FloatArray = if (q < .7f) f(mix(74f, 140f, q / .7f), mix(150f, 133f, q / .7f)) else f(mix(140f, 156f, (q - .7f) / .3f), mix(133f, 100f, (q - .7f) / .3f))
            // the water follows the inside of the foot, however far the hand has come
            if (t > .7f) { val path = f(73, 157, 108, 154, 142, 148, 160, 136, 164, 98); val wide = f(11, 17, 24, 27, 30); val n = go * 4; val line = ArrayList<Float>(); val w = ArrayList<Float>()
                for (i in 0..minOf(n.toInt(), 4)) { line += path[2 * i]; line += path[2 * i + 1]; w += wide[i] }
                if (n < 4) { val i = n.toInt(); val r = n - i; line += mix(path[2 * i], path[2 * i + 2], r); line += mix(path[2 * i + 1], path[2 * i + 3], r); w += mix(wide[i], wide[i + 1], r) }
                add(Limb(Role.WET, line.toFloatArray(), w.toFloatArray(), .42f * part(t, .7f, 1.1f) * (1 - part(t, 4.1f, 4.6f)))) }
            // between the toes first, then up
            val r = rub(t, .7f, 1.7f, 3) * 5; val p = on(go); val hx = p[0] + r - 4; val hy = p[1] - 8 - 66 * (1 - here)
            val a = mix(104f, 62f, go); val wx = hx - 32 * cos(rad(a)); val wy = hy - 32 * sin(rad(a))
            add(Limb(Role.CLOTH2, f(20, wy - 52, 40, wy - 34), f(36, 32))); add(Limb(Role.SKIN2, f(40, wy - 34, wx, wy), f(24, 18))); addAll(hand(wx, wy, a, 1.1f, 1f, .25f, Role.SKIN2))
            if (here > .4f) for (i in 0..3) { val d = (t * 1.2f + i / 4f) % 1f; add(Dot(Role.WATER, p[0] - 8 + i * 8, p[1] + 10 + 14 * d, 2.4f, 3f, 0f, .85f * (1 - d))) }
        }
    }

    // ---- which picture goes with which step ----

    /** Each washing after the other, for someone who knows wudu and only wants the order. */
    private fun whole(woman: Boolean): Clip { val all = listOf("hands", "mouth", "face", "arms", "head", "feet").map { of(it, woman) }
        return Clip(Guide.WHOLE_WUDU, all.sumOf { it.secs.toDouble() }.toFloat(), all[0].rest, "The whole of wudu, one washing after the other") { t -> var left = t; var i = 0; while (i < all.lastIndex && left > all[i].secs) { left -= all[i].secs; i++ }; all[i].at(left) } }

    /** The first of the times is held, and then the person moves. Times are in seconds. [sitting] is for standing up after the first tashahhud. */
    fun of(step: String, woman: Boolean = false, sitting: Boolean = false): Clip = when (step) {
        "hands" -> hands(); "mouth" -> mouth(woman); "face" -> face(woman); "arms" -> arms(); "head" -> head(); "feet" -> feet(); Guide.WHOLE_WUDU -> whole(woman)
        "p-open" -> front(step, "A person raises both hands to shoulder height", woman, false, 1.9f, 0f to SIDES, .6f to SIDES, 1.6f to RAISED, 3.2f to RAISED)
        "p-hands" -> front(step, "A person lowers their hands and puts the right one over the left", woman, false, 2.2f, 0f to RAISED, .5f to RAISED, 1.8f to FOLDED, 3.8f to FOLDED) { t -> ring(W / 2 + 11, 82f, part(t, 1.7f, 2.1f) * .9f, 11f) }
        "p-start", "p-refuge", "p-fatihah", "p-not-yet", "p-amin", "p-surah" -> front(step, "A person standing with the right hand over the left", woman, false, 0f, 0f to FOLDED)
        "p-ruku" -> side(step, "A person bows until the back is flat, with hands on the knees", woman, 2.4f, 0f to FOLD, .7f to FOLD, 2.1f to BOW, 4.6f to BOW).shifted(26f)
        "p-rise" -> side(step, "A person comes up from bowing and stands straight", woman, 2.6f, 0f to BOW, .8f to BOW, 2.2f to STAND, 4.2f to STAND).shifted(26f)
        "p-sujud" -> side(step, "A person goes down until the forehead and nose, hands, knees and toes are on the floor", woman, 4.2f, 0f to STAND, .6f to STAND, 1.6f to SQUAT, 2.5f to FOURS, 3.3f to DOWN, 6f to DOWN) { t -> points(part(t, 3.3f, 3.9f)) }
        "p-between" -> side(step, "A person sits up from the floor, on the left foot, and rests", woman, 2.4f, 0f to DOWN, .8f to DOWN, 2.2f to SIT, 4.4f to SIT)
        "p-sujud-2" -> side(step, "A person goes down again to the same place", woman, 2.6f, 0f to SIT, .7f to SIT, 1.4f to FOURS, 2.1f to DOWN, 4.8f to DOWN) { t -> points(part(t, 2.1f, 2.7f)) }
        "p-second" -> side(step, "A person stands up from the floor", woman, 3.4f, 0f to (if (sitting) SIT else DOWN), .7f to (if (sitting) SIT else DOWN), 1.5f to FOURS, 2.3f to SQUAT, 3.2f to FOLD, 4.8f to FOLD)
        "p-tashahhud" -> side(step, "A person sits up from the floor, rests both hands on the thighs, and raises the right index finger", woman, 4f, 0f to DOWN, .6f to DOWN, 1.8f to SIT, 6.2f to SIT) { t -> finger(part(t, 2.7f, 3.5f), part(t, 1.7f, 2.2f)) }.shifted(-14f)
        "p-salawat", "p-dua" -> front(step, "A person sitting with hands on the thighs", woman, true, 0f, 0f to LAP)
        "p-salam" -> LAP.let { l -> fun turned(n: Float) = Front(l.rx, l.ry, l.lx, l.ly, turn = n)
            front(step, "A person turns their head to the right, then to the left", woman, true, 1.8f, 0f to l, .6f to l, 1.3f to turned(-1f), 2.7f to turned(-1f), 3.9f to turned(1f), 5.3f to turned(1f), 6f to l) { t ->
                val r = part(t, .9f, 1.3f) - part(t, 2.7f, 3.0f); val f = part(t, 3.6f, 3.9f) - part(t, 5.3f, 5.6f)
                listOfNotNull(if (r > .02f) Tag("Right", W / 2 - 49, 60f, r) else null, if (f > .02f) Tag("Left", W / 2 + 49, 60f, f) else null) }.shifted(-60f, -14f, 1.5f) }
        "after-wudu", "bismillah" -> front(step, "A person standing", woman, false, 0f, 0f to SIDES)
        "intention", "p-intend" -> front(step, "A person standing still", woman, false, 1.2f, 0f to SIDES, 2.4f to SIDES) { t -> (.5f + .5f * sin(t / 2.4f * 2 * PI).toFloat()).let { listOf(Dot(Role.MARK, W / 2 + 8, 66f, 7f + 4 * it, 7f + 4 * it, 0f, .3f), Dot(Role.MARK, W / 2 + 8, 66f, 5f, 5f, 0f, .95f)) } }
        else -> front(step, "A person standing", woman, false, 0f, 0f to SIDES)
    }

    /** The right hand on the thigh, seen close by while the index finger goes up. */
    private fun finger(a: Float, shown: Float): List<Shape> = if (shown < .02f) emptyList() else buildList {
        val x = 186f; val y = 78f; val d = rad(mix(28f, -24f, a))
        add(Limb(Role.MARK, f(SIT.px + 6, SIT.py - 8, x - 26, y + 40), f(1.6, 1.6), .5f)); add(Dot(Role.MARK, x, y, 47f, 47f, 0f, .9f)); add(Dot(Role.MAT, x, y, 45.5f))
        add(Blob(Role.CLOTH, f(x - 43, y + 12, x - 20, y + 13, x + 14, y + 15, x + 32, y + 22, x + 30, y + 32, x + 12, y + 43, x - 14, y + 43, x - 34, y + 30)))
        add(Limb(Role.CLOTH2, f(x - 30, y - 15, x - 24, y - 10), f(19, 19))); add(Limb(Role.SKIN, f(x - 26, y - 10, x - 6, y + 1), f(15, 20)))
        // the other fingers stay folded
        add(Limb(Role.SKIN, f(x + 2, y - 2, x + 4 + 25 * cos(d), y - 2 + 25 * sin(d)), f(9, 7)))
        for (i in 0..2) add(Limb(if (i % 2 == 0) Role.SKIN2 else Role.SKIN, f(x + 5 - i * 5, y + 5 + i * 1.5, x + 9 - i * 5, y + 11 + i), f(8, 7.5)))
        add(Limb(Role.SKIN2, f(x - 6, y - 3, x + 7, y + 3), f(7, 6)))
    }.map { moved(it, 186f * (1 - shown), 78f * (1 - shown), shown) }

    /** What rests on the floor when prostrating. */
    private fun points(a: Float): List<Shape> = listOf(DOWN.head[0] - 2, DOWN.px + 5, DOWN.knee[0], DOWN.toe[0]).map { Dot(Role.MARK, it, FLOOR + 5, 6.5f * a, 3.5f * a, 0f, a) }
}
