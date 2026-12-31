package com.samisalah.zawiya.core

/*
 * The prayer guide: which screen comes after which. The words are in GuideText.kt, made by tools/guide.py.
 * Pure Kotlin, so the order of every prayer is tested on any computer.
 */

/** A short piece of what is said, with its share of the meaning. */
class Chunk(val ar: String, val en: String)
/** One saying. [id] is the same wherever it is said, so learning it once quiets it everywhere. */
class Said(val id: String, val chunks: List<Chunk>, val times: Int = 1)
/** A report behind a step, in plain words. [unsure] when scholars differ on whether it is sound. */
class Cited(val cite: String, val says: String, val unsure: Boolean = false)
class GuideStep(val id: String, val title: String, val text: String, val differ: String, val said: List<Said>, val cited: List<Cited>)

/**
 * One thing to do. [step] is where its sources are in GuideText and which moving picture it has in Motion, [part] is what gets learned as one thing, and [rakah] is 0 outside
 * the prayer. [loud] is set where something is recited.
 */
data class Move(
    val step: String, val part: String, val title: String, val text: String, val said: List<Said> = emptyList(),
    val rakah: Int = 0, val of: Int = 0, val loud: Boolean? = null,
) {
    val wudu: Boolean get() = step in Guide.WUDU || step == Guide.WHOLE_WUDU
}

object Guide {
    val FIRST = listOf("welcome", "one-thing", "private", "guide", "start-now")
    /** What to know before washing and before praying. They can all be skipped with one tap. */
    val CARDS = listOf("full-bath", "breaks-sure", "clothes-men", "clothes-women")
    val WUDU = listOf("intention", "bismillah", "hands", "mouth", "face", "arms", "head", "feet", "after-wudu")
    /** The whole of wudu as one part. It fades as a list. */
    const val WHOLE_WUDU = "wudu"
    /** The names of the eight washings, for someone who knows how. */
    val NAMES = listOf("Intention", "Bismillah", "Hands", "Mouth and nose", "Face", "Arms", "Head", "Feet", "Shahadah")

    /** Two for Fajr, three for Maghrib and four for the rest. On a journey the fours are two. */
    fun rakat(p: Prayer, travelling: Boolean): Int = if (travelling) Road.rakat(p) else when (p) { Prayer.FAJR -> 2; Prayer.MAGHRIB -> 3; else -> 4 }

    /** Recited out loud in the first two rakat of Fajr, Maghrib and Isha. */
    fun loud(p: Prayer, rakah: Int): Boolean = rakah <= 2 && (p == Prayer.FAJR || p == Prayer.MAGHRIB || p == Prayer.ISHA)

    private fun step(id: String): GuideStep = GuideText.steps.getValue(id)
    private fun move(id: String, part: String = id, said: List<Said> = step(id).said, title: String = step(id).title, text: String = step(id).text) =
        Move(id, part, title, text, said)

    /** The cards for who the pictures show, "man" or "woman". Until that's said, what to wear is there for both. */
    fun cards(who: String): List<Move> = CARDS.filter { !(who == "man" && it == "clothes-women" || who == "woman" && it == "clothes-men") }
        .map { move(it, said = emptyList()) }

    /** The first day's short cards. */
    fun first(): List<Move> = FIRST.map { move(it, said = emptyList()) }

    /** [help] is how much the whole of wudu has faded. Past the first it is one screen. */
    fun wudu(help: Int = 1): List<Move> = if (help > 1) listOf(Move(WHOLE_WUDU, WHOLE_WUDU, "Make wudu", ""))
        else WUDU.map { move(it) }

    /** Every screen of one prayer in order. [notYet] puts the short words in the place of al-Fatihah. */
    fun prayer(p: Prayer, travelling: Boolean = false, notYet: Boolean = false): List<Move> {
        val n = rakat(p, travelling); val out = ArrayList<Move>()
        val takbir = step("p-open").said
        for (r in 1..n) {
            fun add(m: Move) { out += m.copy(rakah = r, of = n) }
            if (r == 1) {
                add(move("p-intend")); add(move("p-open")); add(move("p-hands"))
                add(move("p-start")); add(move("p-refuge"))
            } else if (r == 2) add(move("p-second"))
            else add(move("p-second", said = takbir, title = "Stand up",
                text = if (notYet) "Say Allahu akbar and stand." else "Say Allahu akbar and stand. This rakah has al-Fatihah alone."))

            val loud = loud(p, r)
            if (notYet) add(move("p-not-yet").copy(loud = loud))
            else {
                // the first rakah says bismillah just before, with seeking refuge. Later ones say it on its own, quietly
                if (r > 1) add(move("p-refuge", said = listOf(GuideText.bismillah), title = "Say bismillah", text = "").copy(loud = false))
                add(move("p-fatihah").copy(loud = loud))
                add(move("p-amin"))
                if (r <= 2) add(move("p-surah").copy(loud = loud))
            }
            add(move("p-ruku")); add(move("p-rise")); add(move("p-sujud"))
            add(move("p-between")); add(move("p-sujud-2", part = "p-sujud"))

            if (r == 2 && n > 2) add(move("p-tashahhud", text = "After the second rakah, say Allahu akbar and sit. Rest your hands on your thighs or knees and raise your right index finger. Say the tashahhud only, then stand."))
            if (r == n) {
                add(if (n == 2) move("p-tashahhud")
                    else move("p-tashahhud", title = "The last sitting", text = "Say Allahu akbar and sit. Rest your hands on your thighs or knees and raise your right index finger. Say the tashahhud again."))
                add(move("p-salawat")); add(move("p-dua")); add(move("p-salam"))
            }
        }
        return out
    }
}

/** The screens after the last step. */
enum class End { /** Show less of one part? */ ASK, /** Did you pray? */ PRAYED, DONE }

/** How far the picture of one step has played. A redraw, or a look at the next screen and back, carries on from here and never starts it over. */
class Reel(val at: Int = -1, val step: String = "") { /** When it began, 0 before that. */ var since = 0L; /** Stopped, or played to its end. */ var done = false }

/** Where someone is in the guide. It lives outside the screen, so a call or a redraw doesn't lose their place. */
class Run(val name: String, moves: List<Move>, /** The prayer it walks through, if it does. */ val prayer: Prayer? = null) {
    var moves: List<Move> = moves; private set
    var at = 0
    /** The short screen within one move. */
    var page = 0
    var why = false
    /** Asking who the pictures show, before the first of them. */
    var who = false
    var end: End? = null
    var ask: String? = null
    /** It has been written down how this go went, so it isn't counted twice. */
    var counted = false
    /** The colors it opened in, so a redraw in the middle of a prayer doesn’t turn them. Null until it opens, and when it’s opened again from its page. */
    var night: Boolean? = null
    val seen = LinkedHashSet<String>()
    val helped = LinkedHashSet<String>()
    private val opened = HashSet<Int>()

    val move: Move get() = moves[at]

    private var reel = Reel()
    /** The one of this step. Coming back to a step later plays it again. */
    fun reel(): Reel { if (reel.at != at || reel.step != move.step) reel = Reel(at, move.step); return reel }

    /** What is learned on this screen. */
    fun parts(m: Move = move): List<String> = if (m.wudu) listOf(Guide.WHOLE_WUDU) else listOf(m.part) + m.said.map { it.id }
    fun revealed(): Boolean = at in opened
    /** Something here is shown smaller than in full. */
    fun hides(help: (String) -> Int): Boolean = !revealed() && move.step !in Guide.CARDS && parts().any { help(it) > Fade.FULL }

    /** A tap for help. The faded list of wudu opens into its steps. */
    fun reveal(help: (String) -> Int) {
        if (!hides(help)) return
        helped += parts().filter { help(it) > Fade.FULL }
        if (move.step == Guide.WHOLE_WUDU) {
            val before = moves.take(at); val after = moves.drop(at + 1); val all = Guide.wudu()
            moves = before + all + after; opened += before.size until before.size + all.size
        } else opened += at
        page = 0
    }

    /** Past wudu, for someone who already has it. */
    fun skipWudu() { seen.remove(Guide.WHOLE_WUDU); val i = moves.indexOfFirst { it.rakah > 0 }; if (i >= 0) { at = i; page = 0 } else at = moves.lastIndex }

    /** Past the cards with one tap. False when nothing comes after them. */
    fun skipCards(): Boolean {
        val i = (at..moves.lastIndex).firstOrNull { moves[it].step !in Guide.CARDS }
        at = i ?: moves.lastIndex; page = 0
        return i != null
    }

    /** Takes out a card that turned out to be for someone else. */
    fun drop(step: String) { val before = moves.take(at).count { it.step == step }; moves = moves.filter { it.step != step }; at = (at - before).coerceIn(0, moves.lastIndex) }

    /** The same place with other words, when they say whether they know al-Fatihah. */
    fun swap(new: List<Move>) {
        fun recites(m: Move) = m.step == "p-fatihah" || m.step == "p-not-yet"
        val rakah = move.rakah
        moves = moves.filter { it.rakah == 0 } + new
        at = moves.indexOfFirst { it.rakah == rakah && recites(it) }.coerceAtLeast(0); page = 0
    }

    /** On to the next move. False when that was the last one. */
    fun next(): Boolean {
        seen += parts()
        if (at >= moves.lastIndex) return false
        at++; page = 0; reel = Reel()
        return true
    }

    /** One step back. False when there is nowhere back to go, and they're leaving. */
    fun back(): Boolean {
        if (why) why = false
        else if (end != null) end = null
        else if (at > 0) { at--; page = Int.MAX_VALUE; reel = Reel() }
        else return false
        return true
    }
}
