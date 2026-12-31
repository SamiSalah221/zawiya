import com.samisalah.zawiya.core.*
import kotlin.math.abs
import kotlin.math.hypot

/** The moving pictures show what the step says, and nothing jumps or falls outside. */
fun motionRules() {
    val steps = GuideText.steps.keys + Guide.WHOLE_WUDU; val floor = 180f
    fun points(s: Shape): FloatArray = when (s) { is Limb -> s.xy; is Blob -> s.xy; is Dot -> floatArrayOf(s.x, s.y); is Tag -> floatArrayOf(s.x, s.y) }
    val body = setOf(Role.SKIN, Role.SKIN2, Role.CLOTH, Role.CLOTH2, Role.COVER, Role.SCARF, Role.HAIR)

    for (id in steps) for (woman in listOf(false, true)) {
        val c = Motion.of(id, woman); eq(c.says.isNotBlank(), true, "$id says what it shows"); eq(c.rest in 0f..c.secs, true, "$id rests on one of its own moments")
        var before: List<Shape>? = null; var t = 0f
        while (t <= c.secs) {
            val now = c.at(t)
            eq(now.all { s -> points(s).all { it.isFinite() } && s.alpha.isFinite() && s.alpha in -.001f..1.001f }, true, "$id at $t is whole")
            // the same piece of the same person never leaps. Looked at this closely, quick is still small and only a leap is far
            val was = before
            if (was != null && was.size == now.size && id != Guide.WHOLE_WUDU) for (i in now.indices) { val a = points(was[i]); val b = points(now[i])
                if (now[i].role in body && was[i].role == now[i].role && a.size == b.size && c.moves) for (j in a.indices step 2) if (hypot(a[j] - b[j], a[j + 1] - b[j + 1]) > 4f && (id != "arms" && id != "feet" || abs(t - c.secs / 2) > .05f)) error("$id leaps at $t, from ${a[j]},${a[j + 1]} to ${b[j]},${b[j + 1]}") }
            before = now; t += 1f / 120
        }
        if (id.startsWith("p-") || id == "after-wudu") eq(c.at(0f).none { it.role == Role.HAIR } && (!woman || c.at(0f).any { it.role == Role.SCARF }), true, "$id: her hair is covered in the prayer")
    }
    for (id in listOf("mouth", "face")) eq(Motion.of(id, true).still().none { it.role == Role.HAIR }, true, "$id with her scarf on")
    for (id in listOf("hands", "mouth", "face", "arms", "head", "feet", "p-open", "p-hands", "p-ruku", "p-rise", "p-sujud", "p-between", "p-sujud-2", "p-second", "p-tashahhud", "p-salam")) eq(Motion.of(id).moves, true, "$id is shown moving")
    // everything in every prayer has a picture of its own, not the plain one kept for what has none
    for (p in Prayer.entries) for (m in Guide.wudu() + Guide.prayer(p)) if (m.step != "bismillah") eq(Motion.of(m.step).says == "A person standing", m.step == "after-wudu", "${m.step} has a picture")

    // the arch behind the person leaves them whole all through the prayer, and leaves every word in on every picture.
    // The close ups of wudu run out of the frame already, and the arch crops those the same way
    for (id in steps) for (woman in listOf(false, true)) for (sitting in listOf(false, true)) {
        val c = Motion.of(id, woman, sitting); val whole = id.startsWith("p-") || id == "after-wudu"; var t = 0f
        fun out(x: Float, y: Float) = (y - Motion.TOP).let { v -> x in 0f..Motion.W && v in 0f..Motion.H && !Arch.inside(x, v + 1) }
        while (t <= c.secs) {
            for (s in c.at(t)) if (s.alpha > .05f) {
                val cut = when (s) {
                    is Limb -> whole && s.wide.indices.any { i -> val h = s.wide[i] / 2; val x = s.xy[2 * i]; val y = s.xy[2 * i + 1]; out(x - h, y) || out(x + h, y) || out(x, y - h) }
                    is Blob -> whole && (0 until s.xy.size / 2).any { i -> out(s.xy[2 * i], s.xy[2 * i + 1]) }
                    is Dot -> whole && (out(s.x - s.rx, s.y) || out(s.x + s.rx, s.y) || out(s.x, s.y - s.ry))
                    // about the width of the two words at their usual size
                    is Tag -> s.x.coerceIn(24f, Motion.W - 24).let { x -> out(x - 20, s.y - 7) || out(x + 20, s.y - 7) }
                }
                n++; if (cut) error("$id at $t goes outside the arch: ${s.role}")
            }
            t += 1f / 20
        }
    }

    // raising: "to shoulder height", which is at 48
    for (y in listOf(Motion.RAISED.ry, Motion.RAISED.ly)) eq(abs(y - 48f) < 14f, true, "the hands are level with the shoulders")
    // folding: "your right hand over your left hand or forearm". The right arm is painted last, so it lies on top
    eq(Motion.FOLDED.ry < Motion.FOLDED.ly, true, "the right hand is over the left")
    // bowing: "back flat and hands on your knees"
    Motion.BOW.let { b -> eq(abs(b.shoulder[1] - b.hy) < 2f, true, "the back is level"); eq(hypot(b.px - b.knee[0], b.py - b.knee[1]) < 9f, true, "the hand is on the knee") }
    // prostrating: "forehead and nose, palms, knees and toes, elbows off the floor"
    Motion.DOWN.let { d ->
        eq(abs(d.head[1] + 14 - floor) < 4f, true, "the head reaches the floor"); eq(floor - d.py < 6f, true, "the palm"); eq(floor - d.knee[1] < 14f && d.knee[1] < floor, true, "the knee"); eq(floor - d.toe[1] < 3f, true, "the toes")
        eq(floor - d.elbow[1] > 9f, true, "the elbow is off the floor"); eq(d.hy < d.shoulder[1], true, "the hips are above the shoulders"); eq(d.head[0] > d.knee[0], true, "the head is in front of the knees") }
    // sitting and standing
    Motion.SIT.let { s -> eq(s.lean < 10f && s.hy - s.shoulder[1] > 40f, true, "sitting up straight"); eq(floor - s.hy < 30f, true, "on the foot"); eq(hypot(s.px - s.knee[0], s.py - s.knee[1]) < 24f, true, "hands on the thigh, near the knee") }
    Motion.STAND.let { s -> eq(s.lean, 0f, "standing straight") }

    // the right side comes first, in washing and in the salam
    fun side(c: Clip, t: Float) = c.at(t).filterIsInstance<Tag>().maxByOrNull { it.alpha }?.word
    for (id in listOf("arms", "feet", "p-salam")) { val c = Motion.of(id); eq(side(c, c.secs * .3f), "Right", "$id: right first"); eq(side(c, c.secs * .8f), "Left", "$id: then left") }
    // facing us, their right is on our left
    eq(Motion.of("p-salam").at(1.8f).filterIsInstance<Tag>().first().x < Motion.W / 2, true, "their right side is on our left")
    // the third rakah starts from sitting and the second from the floor
    fun top(c: Clip) = c.at(0f).filter { it.role == Role.COVER }.minOf { s -> points(s).filterIndexed { i, _ -> i % 2 == 1 }.min() }
    eq(top(Motion.of("p-second", sitting = true)) < top(Motion.of("p-second")) - 40, true, "up from the first tashahhud")
    // the hands wash three times, and the whole of wudu goes through all six in order
    eq(Motion.of("hands").still().count { it is Dot && it.role == Role.MARK && it.alpha > .9f }, 3, "three times")
    eq(Motion.of(Guide.WHOLE_WUDU).secs, listOf("hands", "mouth", "face", "arms", "head", "feet").map { Motion.of(it).secs }.sum(), "the whole of wudu")
}
