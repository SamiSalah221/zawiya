package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Cited
import com.samisalah.zawiya.core.End
import com.samisalah.zawiya.core.Fade
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.GuideText
import com.samisalah.zawiya.core.Move
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.Said
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Sizes
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Spell
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine

/**
 * The prayer guide, the same one on a page and on the closed phone: back and close at the top, the step, and Why and Next always at
 * the bottom. Nothing on it scrolls, long words take more than one short screen. [slot] is the prayer it can ask about at the end,
 * null when it's only practice.
 */
@SuppressLint("ViewConstructor")
internal class GuideView(c: Context, val run: Run, private val slot: Slot?, private val host: Host) : LinearLayout(c) {
    interface Host {
        /** They closed it, or went back past the first screen. */
        fun leave()
        /** Something they did here, so it isn't left alone. */
        fun touched() {}
        /** Leaving keeps their place, so this go isn't written down yet. */
        val keeps: Boolean get() = false
        /** The colors of where it was opened from. */
        val colors: Ink? get() = null
        /** They held the button and it's logged. */
        fun prayed() = leave()
        /** A button at the end that opens another part of the guide. */
        fun open(room: String) {}
    }

    /** The closed phone’s own colors, settled when the guide opens, so it never turns in the middle of a prayer. */
    private val shut: Ink = if (run.night ?: runCatching { Skin.dark() }.getOrDefault(false).also { run.night = it }) Skin.SHUT_NIGHT else Skin.SHUT_DAY
    /** The page’s colors. The moving figures keep their own ground. */
    val ink: Ink = host.colors ?: shut
    private val upper = c.row { minimumHeight = c.dp(52); pad(c.dp(16), c.dp(4), c.dp(16), 0) }
    private val bar = c.row { pad(c.dp(20), 0, c.dp(20), 0) }
    val pager = GuidePager(c, ink)
    private val foot = c.col { pad(c.dp(16), c.dp(2), c.dp(16), c.dp(8)) }
    private var memory = Fade.Memory.read(App.prefs.guideFade)
    private val sleep = Runnable { keepScreenOn = false }
    private val help: (String) -> Int = { memory.help(it) }

    private var tappedAt = SystemClock.uptimeMillis()
    private var quietUntil = 0L
    private var shown: End? = run.end
    /** For a prayer finished before it can be confirmed, so the button comes by itself. */
    private val recheck = Runnable { if (run.end == End.PRAYED) draw() }

    init {
        orientation = VERTICAL; layoutDirection = if (RTL) LAYOUT_DIRECTION_RTL else LAYOUT_DIRECTION_LTR
        addView(upper, LayoutParams(FILL, WRAP)); addView(bar, LayoutParams(FILL, c.dp(5)))
        pager.pad(c.dp(20), c.dp(8), c.dp(20), 0)
        pager.setOnClickListener { tapped { touchPage() } }
        pager.settled = { run.page = it }
        addView(pager, LayoutParams(FILL, 0, 1f)); addView(foot, LayoutParams(FILL, WRAP))
        // ask once who the pictures show, before the first of them
        if (!App.prefs.guideAsked && App.prefs.guideWho.isEmpty() && run.at == 0 && run.end == null && run.seen.isEmpty()) { run.who = true; App.prefs.guideAsked = true }
        awake(); draw()
    }

    /**
     * Every tap goes through here, a screen reader's too. Two close together are one, so a sleeve or a double tap doesn't skip a step,
     * and a screen that just appeared at the end isn't answered by the tap that brought it.
     */
    private fun tapped(f: () -> Unit) {
        awake(); host.touched()
        val now = SystemClock.uptimeMillis()
        if (now - tappedAt < 500 || now < quietUntil) return
        tappedAt = now; f()
    }

    private fun turn(): Boolean = (pager.page < pager.pages.lastIndex).also { if (it) pager.turnTo(pager.page + 1) }

    /** A tap on the page itself. On Why and at the end it only turns the page, and where help has faded it brings the words back. */
    private fun touchPage() {
        when {
            run.who || run.why || run.end != null -> turn()
            run.hides(help) -> { run.reveal(help); draw() }
            else -> next()
        }
    }

    private fun awake() { keepScreenOn = true; removeCallbacks(sleep); postDelayed(sleep, 10 * 60_000L) }
    override fun dispatchTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_DOWN) { awake(); host.touched() }; return super.dispatchTouchEvent(e) }

    // ---- moving ----

    fun next() {
        if (run.why) { run.why = false; draw(); return }
        if (turn()) return
        if (run.who) { run.who = false; draw(); return }
        if (run.next()) draw() else finish()
    }

    fun back() {
        if (pager.page > 0) { pager.turnTo(pager.page - 1); return }
        if (!run.who && run.back()) draw() else leave()
    }

    fun leave() { if (!host.keeps) count(); host.leave() }

    private fun today() = Engine.date(App.now()).toEpochDay()

    /** Writes down once how this go went. */
    private fun count() {
        if (run.counted || run.name == "first" || run.seen.isEmpty()) return
        run.counted = true
        memory = Fade.ran(memory, run.seen, run.helped, today()); App.prefs.guideFade = memory.pack()
    }

    private fun finish() {
        if (run.name == "first") { App.prefs.guideFirst = true; run.end = End.DONE; draw(); return }
        count()
        // only after a whole prayer, and only about one thing
        run.ask = if (run.moves.any { it.rakah > 0 }) Fade.ask(memory, run.seen.toList(), today()) else null
        if (run.ask != null) { memory = memory.copy(asked = today()); App.prefs.guideFade = memory.pack(); run.end = End.ASK; draw() } else after()
    }

    private fun due(): Boolean = slot != null && App.now() >= slot.adhan && App.store.prayers(slot.date.toString())[slot.key]?.doneAt == null

    private fun after() { run.end = if (due()) End.PRAYED else End.DONE; draw() }

    // ---- drawing ----

    fun draw() {
        upper.removeAllViews(); bar.removeAllViews(); foot.removeAllViews(); removeCallbacks(recheck)
        header()
        val end = run.end
        if (end != shown) { shown = end; if (end != null) quietUntil = SystemClock.uptimeMillis() + 700 }
        val groups = when { run.who -> who(); run.why -> why(run.move); end != null -> ending(end); else -> step(run.move) }
        pager.show(groups, run.page)
        buttons()
    }

    private fun header() {
        val c = context
        upper.put(c.row {
            gravity = Gravity.CENTER; background = c.box(Color.TRANSPARENT, ink.line, 24); isClickable = true; isFocusable = true
            contentDescription = t("Back"); setOnClickListener { tapped { back() } }
            put(c.icon(R.drawable.ic_back, ink.text, 22), 0, c.dp(22), c.dp(22))
        }, 0, c.dp(48), c.dp(48))
        val m = run.move
        val count = if (run.end == null && !run.why && !run.who && m.rakah > 0 && App.prefs.guideRakah) t("Rakah {0} of {1}", m.rakah, m.of) else ""
        // which prayer this is, so nobody follows the wrong one
        val prayer = run.prayer?.let { t(if (slot?.jumuah == true) "Dhuhr" else it.label) }.orEmpty()
        val tag = listOf(prayer, count).filter { it.isNotEmpty() }.joinToString(" · ")
        upper.put(c.label(tag, 14f, ink.gold, MEDIUM) { gravity = Gravity.CENTER; if (tag.isNotEmpty()) snug() else maxLines = 1 }, 8, 0, WRAP, 1f)
        upper.put(c.link("Close", ink) { tapped { leave() } }.apply { minWidth = c.dp(48); gravity = Gravity.CENTER }, 8, WRAP)
        if (run.end == null && !run.who) {
            val done = run.at + 1; val all = run.moves.size
            bar.addView(View(c).apply { background = c.box(ink.gold, 0, 3) }, LayoutParams(0, FILL, done.toFloat()))
            bar.addView(View(c).apply { background = c.box(ink.line, 0, 3) }, LayoutParams(0, FILL, (all - done).toFloat()))
        }
    }

    private fun link(s: String, f: () -> Unit) = context.link(s, ink) { tapped(f) }.apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }

    private fun buttons() {
        val c = context
        fun button(s: String, strong: Boolean, f: () -> Unit) = c.button(s, ink, strong) { tapped(f) }
        fun big(s: String, strong: Boolean, f: () -> Unit) = foot.put(button(s, strong, f), 8)
        if (run.who) {
            foot.put(c.row { put(button("A man", false) { pick("man") }, 0, 0, FILL, 1f); put(button("A woman", false) { pick("woman") }, 10, 0, FILL, 1f) }, 4)
            big("Next", true) { next() }
            return
        }
        when (run.end) {
            null -> if (run.why) big("Back to the step", true) { run.why = false; draw() } else {
                if (run.move.step in Guide.CARDS) foot.put(link("Skip these") { if (run.skipCards()) draw() else finish() }, 0)
                if (run.hides(help)) foot.put(link("Show me") { run.reveal(help); draw() }, 0)
                foot.put(c.row {
                    if (run.name != "first") put(button("Why", false) { run.why = true; run.page = 0; draw() }, 0, 0, FILL, 1f)
                    put(button("Next", true) { next() }, if (run.name != "first") 10 else 0, 0, FILL, 2f)
                }, 4)
            }
            // yes sits higher than where Next was, so a second tap on the last step can't answer it
            End.ASK -> { big("Yes", false) { answer(true) }; big("Not yet", true) { answer(false) } }
            End.PRAYED -> prayed()
            End.DONE -> when (run.name) {
                "first" -> { big("Next", true) { host.open("guide wudu") }; foot.put(link("Close") { leave() }, 4) }
                "wudu" -> big("Walk me through a prayer", true) { host.open("guide pray") }
                else -> big("Close", true) { leave() }
            }
        }
    }

    private fun pick(who: String) {
        App.prefs.guideWho = who
        run.drop(if (who == "man") "clothes-women" else "clothes-men")
        run.who = false; run.page = 0; draw()
    }

    private fun answer(yes: Boolean) {
        run.ask?.let { memory = Fade.answer(memory, it, yes, today()); App.prefs.guideFade = memory.pack() }
        run.ask = null; after()
    }

    /** Finishing asks. It never logs a prayer by itself. */
    private fun prayed() {
        val c = context; val s = slot!!
        val from = s.adhan + App.prefs.rules.minPrayMin * com.samisalah.zawiya.core.MIN
        if (App.now() >= from) {
            val name = if (s.jumuah) "Dhuhr" else s.label
            val swear = App.prefs.swears
            foot.put(HoldButton(c, ink, if (swear) t("Wallahi, I have prayed {0}", name) else t("I have prayed {0}", name)) {
                if (due()) Engine.swore(s, App.now() >= s.ends)
                host.prayed()
            }, 8)
        } else postDelayed(recheck, from - App.now())
        foot.put(link("Not yet") { leave() }, 4)
    }

    // ---- what's on a screen ----

    private fun words(s: String, size: Float, color: Int, top: Int = 8, face: android.graphics.Typeface? = null, head: Boolean = false) =
        Bit.Words(t(s), top, head) { context.label(it, size, color, face ?: TEXT) { gravity = Gravity.CENTER_HORIZONTAL; textAlignment = View.TEXT_ALIGNMENT_CENTER } }

    private fun heading(s: String) = words(s, 24f, ink.text, 6, BOLD, true)

    /** Something small to tap inside a step. */
    private fun choice(s: String, f: () -> Unit): Bit = Bit.Words(t(s), 4) { link(it, f) }

    private fun unread() = words("No scholar has read this yet.", 14f, ink.soft, 4)

    private fun who(): List<List<Bit>> = listOf(listOf(heading("Who should the pictures show?")), listOf(unread()), listOf(words("You can change this any time.", 16f, ink.soft)))

    private fun arabic(s: String, top: Int = 10) = Bit.Words(s, top) { context.arabic(it, ink.text, 28f, true) }
    private fun meaning(s: String, top: Int = 2) = Bit.Words(t(s), top) {
        context.label(it, Sizes.meaning(15f, App.prefs.meaningStep), ink.soft) { gravity = Gravity.CENTER_HORIZONTAL; textAlignment = View.TEXT_ALIGNMENT_CENTER }
    }
    private fun spelled(s: String) = Bit.Words(s, 2) {
        context.label(breakAtHyphens(it), 16f, ink.gold, MEDIUM) { textDirection = View.TEXT_DIRECTION_LTR; textLocale = Words.lang.locale; textAlignment = View.TEXT_ALIGNMENT_CENTER; tag = SPELLED }
    }

    private fun art(m: Move): List<Bit> = listOf(Bit.Art {
        val woman = when (m.step) { "clothes-women" -> true; "clothes-men" -> false; else -> App.prefs.guideWho == "woman" }
        GuideFigure(context, m.step, woman, sitting = m.rakah == 3, reel = run.reel(), ink = shut)
    })

    private fun saying(s: Said, amount: Int): List<List<Bit>> {
        if (amount >= Fade.ALONE) return emptyList()
        if (amount == Fade.NUDGE) return listOf(listOf(arabic(s.chunks.first().ar.substringBefore(' ') + " …")))
        return s.chunks.mapIndexed { i, ch ->
            buildList {
                if (i == 0 && s.times > 1) add(Bit.Words(t("{0} times", s.times), 10) { context.label(it, 14f, ink.gold, MEDIUM) { textAlignment = View.TEXT_ALIGNMENT_CENTER } })
                add(arabic(ch.ar))
                if (amount == Fade.FULL) {
                    if (App.prefs.spellOn) Spell.say(ch.ar, Words.lang)?.let { add(spelled(it)) }
                    if (Say.meaning(ch.en)) add(meaning(ch.en))
                }
            }
        }
    }

    private fun step(m: Move): List<List<Bit>> {
        val out = ArrayList<List<Bit>>()
        // a card that's shown is shown in full
        val own = if (run.revealed() || m.step in Guide.CARDS) Fade.FULL else help(if (m.wudu) Guide.WHOLE_WUDU else m.part)
        fun have() { if (m.wudu && run.moves.any { it.rakah > 0 } && run.moves.indexOfFirst { it.wudu } == run.at) out += listOf(listOf(choice("I already have wudu") { run.skipWudu(); draw() })) }
        out += art(m)
        // right under the picture, so it's on the first short screen however much has faded
        if (run.at == 0) out += listOf(listOf(unread()))
        if (m.step == Guide.WHOLE_WUDU) {
            out += listOf(listOf(heading(m.title)))
            if (own == Fade.LESS) Guide.NAMES.forEach { out += listOf(listOf(words(it, 17f, ink.text, 2))) }
            have()
            return out
        }
        if (own < Fade.ALONE) out += listOf(buildList {
            add(heading(m.title))
            if (own == Fade.FULL && m.text.isNotEmpty()) add(words(m.text, 16f, ink.soft))
            m.loud?.let { add(words(if (it) "Out loud" else "Quietly", 14f, ink.gold, 6, MEDIUM)) }
            if (m.loud == true && own == Fade.FULL) add(words(GuideText.steps.getValue("p-loud").text, 14f, ink.soft, 2))
        })
        if (m.step == "p-intend" && own == Fade.FULL && Engine.travelling && m.of < 4) out += listOf(listOf(words("You’re travelling, so the longer prayers are two rakat.", 14f, ink.soft)))
        have()
        // before the words, so it isn't behind all of them
        if (m.step == "p-fatihah" && m.rakah == 1 && own < Fade.ALONE) out += listOf(listOf(choice("I can’t say al-Fatihah yet") { know(false) }))
        if (m.step == "p-not-yet" && m.rakah == 1 && own < Fade.ALONE) out += listOf(listOf(choice("I know al-Fatihah") { know(true) }))
        for (s in m.said) out += saying(s, if (run.revealed()) Fade.FULL else help(s.id))
        return out
    }

    private fun know(yes: Boolean) {
        App.prefs.guideNotYet = !yes
        val prayer = run.prayer ?: return
        run.swap(Guide.prayer(prayer, Engine.travelling, !yes)); draw()
    }

    private fun why(m: Move): List<List<Bit>> {
        val step = GuideText.steps[m.step]
        val out = ArrayList<List<Bit>>()
        fun add(vararg b: Bit) { out += b.toList() }
        add(heading(m.title))
        val means = m.said.flatMap { it.chunks }.filter { Say.meaning(it.en) }
        if (means.isNotEmpty()) { add(words("What it means", 17f, ink.text, 14, BOLD)); means.forEach { add(meaning(it.en, 4)) } }
        // standing for the third or fourth rakah isn't the second one, so it has the reports for longer prayers instead
        val longer = if (m.of > 2 && (m.step == "p-tashahhud" || m.step == "p-second" && m.rakah > 2)) GuideText.steps.getValue(if (m.of == 3) "p-three" else "p-four").cited else emptyList()
        val own: List<Cited> = if (m.step == "p-second" && m.rakah > 2) emptyList() else step?.cited ?: if (m.wudu) Guide.WUDU.flatMap { GuideText.steps.getValue(it).cited }.distinctBy { it.cite } else emptyList()
        val cited = own + longer + (if (m.loud != null) GuideText.steps.getValue("p-loud").cited else emptyList())
        for (c in cited) {
            add(words(Say.cite(c.cite), 15f, ink.gold, 14, MEDIUM), words(c.says, 16f, ink.soft, 2))
            if (c.unsure) add(words("Scholars differ on whether this report is sound.", 14f, ink.soft, 2))
        }
        if (cited.isEmpty()) add(words("No report is written down for this step.", 16f, ink.soft, 14))
        val differ = step?.differ.orEmpty()
        if (differ.isNotEmpty()) add(words("Where scholars differ", 17f, ink.text, 16, BOLD), words(differ, 16f, ink.soft, 4), words("Ask your own imam.", 16f, ink.soft, 4))
        add(words("No scholar has read this yet.", 15f, ink.text, 18, MEDIUM))
        if (m.said.isNotEmpty() || cited.any { it.cite.startsWith("Quran") }) add(words("Quran text from the Tanzil Project, tanzil.net", 13.5f, ink.soft, 6))
        return out
    }

    private fun ending(e: End): List<List<Bit>> {
        val out = ArrayList<List<Bit>>()
        fun add(vararg b: Bit) { out += b.toList() }
        when (e) {
            End.ASK -> {
                val part = run.ask.orEmpty()
                val said = run.moves.flatMap { it.said }.firstOrNull { it.id == part }
                if (said != null) { add(heading("Show less of these words?")); add(arabic(said.chunks.first().ar)) }
                else add(Bit.Words(t("Try “{0}” with less on the screen?", if (part == Guide.WHOLE_WUDU) "Make wudu" else GuideText.steps[part]?.title.orEmpty()), 6) {
                    context.label(it, 24f, ink.text, BOLD) { textAlignment = View.TEXT_ALIGNMENT_CENTER } })
                add(words("You’ve done it a few times without needing help. It comes back with one tap.", 16f, ink.soft, 10))
            }
            End.PRAYED -> {
                val s = slot!!; val from = s.adhan + App.prefs.rules.minPrayMin * com.samisalah.zawiya.core.MIN
                add(Bit.Words(t("Did you pray {0}?", if (s.jumuah) "Dhuhr" else s.label), 6) { context.label(it, 26f, ink.text, BOLD) { textAlignment = View.TEXT_ALIGNMENT_CENTER } })
                add(if (App.now() < from) Bit.Words(t("You can confirm from {0}.", Engine.hm(from)), 10) { context.label(it, 16f, ink.soft) { textAlignment = View.TEXT_ALIGNMENT_CENTER } }
                    else words("Only hold this once it’s true.", 16f, ink.soft, 10))
            }
            End.DONE -> add(heading(when (run.name) { "first" -> "How to make wudu"; "wudu" -> "You’re ready to pray."; else -> "That’s the whole prayer." }))
        }
        return out
    }
}
