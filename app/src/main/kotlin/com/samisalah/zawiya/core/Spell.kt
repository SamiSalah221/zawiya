package com.samisalah.zawiya.core

/**
 * How to say a voweled Arabic text, written the way the person's own language spells. Worked out by rule from the text itself,
 * so nobody types a spelling by hand. It never guesses: a letter that should carry a mark and doesn't gives null.
 *
 * A stop, at the end of a text, a verse or a sentence, drops the last short vowel. Tajweed merging (nun into the next letter and
 * the like) is left out, and every letter is written as itself.
 */
object Spell {
    /** Arabic, Urdu and Persian readers read the script, and so does anyone whose language isn't listed here. */
    fun can(lang: Lang): Boolean = lang == Lang.EN || lang == Lang.ES || lang == Lang.TR

    fun say(arabic: String, lang: Lang): String? {
        val style = when (lang) { Lang.EN -> English; Lang.ES -> Spanish; Lang.TR -> Turkish; else -> return null }
        // the blessing on the Prophet is mostly written bare, and it is only ever read one way
        val tokens = broken(tokens(arabic.replace(BLESSING, BLESSING_READ).replace("\ufdfa", BLESSING_READ)) ?: return null)
        val out = StringBuilder()
        var joinable: End? = null // how the word before ended, while the next one can still run on from it
        var said = false
        for ((i, t) in tokens.withIndex()) {
            when (t) {
                is Mark -> { out.append(t.sign); joinable = null }
                is Names -> { if (out.isNotEmpty()) out.append(' '); out.append(t.letters.map { style.name(it) }.joinToString(" ")); joinable = null; said = true }
                is Word -> {
                    val next = tokens.getOrNull(i + 1) as? Word
                    val stop = next == null || called(next.letters) && skeleton(t.letters) !in RUNS_ON
                    val w = Reader(t.letters, style, stop, next?.letters?.first()).read(joinable != null && !called(t.letters)) ?: return null
                    // the lam of Allah is heavy after a and u, and Turkish shows that in the vowel before it
                    if (w.joins) {
                        val before = joinable!!
                        // a long vowel is cut short before a joined word, and a tanwin takes a helping i
                        if (before.long != null) { out.setLength(out.length - style.long(before.long).length); out.append(style.short(before.long, before.after)) }
                        if (before.tanwin) out.append(style.short('i', before.after))
                        if (w.allah) style.heavy(out)
                        out.append(w.head)
                        if (w.hyphen) out.append('-')
                        out.append(w.body)
                    } else {
                        if (out.isNotEmpty()) out.append(' ')
                        out.append(w.head); if (w.hyphen) out.append('-'); out.append(w.body)
                    }
                    joinable = if (stop) null else w.end
                    said = true
                }
            }
        }
        return if (said) capital(style.tidy(out.toString().removeSuffix(" ·").trim()), style) else null
    }

    private const val BLESSING = "صلى الله عليه وسلم"
    private const val BLESSING_READ = "صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ"

    /** "O Allah" as one word. It's said on its own breath, so it isn't run into the word before. */
    private fun called(l: List<Letter>) = skeleton(l) == "اللهم"
    private val RUNS_ON = setOf("باسمك", "بسمك", "سبحانك")
    private fun skeleton(l: List<Letter>) = l.joinToString("") { it.c.toString() }

    /**
     * Where a long dua is printed with nothing between its sentences, the places Fortress of the Muslim (sunnah.com/hisn) breaks
     * it in its transliteration: the words before a break, a bar, and the words after it.
     */
    private val BREAKS by lazy {
        listOf(
            "شريك له|له الملك", "وله الحمد|وهو على", "قدير|لا حول", "قدير|رب أسألك",
            "بالله|لا إله", "إلا الله|ولا نعبد", "إياه|له النعمة", "الفضل|وله الثناء", "الحسن|لا إله", "إلا الله|مخلصين", "له الدين|ولو",
            "الملك لله|والحمد", "والحمد لله|لا إله", "بعده|رب أعوذ", "بعدها|رب أعوذ", "الكسل|وسوء", "الكبر|رب أعوذ",
            "توكلت|وهو رب",
            "والشهادة|فاطر", "والأرض|رب كل", "ومليكه|أشهد", "إلا أنت|أعوذ بك", "نفسي|ومن شر",
            "ودنياي|وأهلي", "وأهلي|ومالي", "عوراتي|وآمن", "يدي|ومن خلفي", "خلفي|وعن يميني", "يميني|وعن شمالي", "شمالي|ومن فوقي", "فوقي|وأعوذ",
            "عرشك|وملائكتك", "خلقك|أنك", "إلا أنت|وحدك", "شريك لك|وأن محمدا",
            "نعمة|فمنك", "شريك لك|فلك",
            "توفاها|لك", "ومحياها|إن", "فاحفظها|وإن",
            "العظيم|ربنا ورب", "كل شيء|فالق", "والنوى|ومنزل", "والإنجيل|والفرقان", "والفرقان|أعوذ", "قبلك شيء|وأنت", "بعدك شيء|وأنت", "فوقك شيء|وأنت", "دونك شيء|اقض", "الدين|وأغننا",
            "وسقانا|وكفانا", "وكفانا|وآوانا", "وآوانا|فكم",
        ).map { b -> b.split('|').let { it[0].split(' ') to it[1].split(' ') } }
    }

    private fun broken(tokens: List<Token>): List<Token> {
        val words = tokens.map { (it as? Word)?.let { w -> skeleton(w.letters) } }
        val out = ArrayList<Token>()
        for ((i, t) in tokens.withIndex()) {
            out += t
            if (words[i] == null || words.getOrNull(i + 1) == null) continue
            val here = BREAKS.any { (before, after) ->
                before.indices.all { words.getOrNull(i - before.lastIndex + it) == before[it] } && after.indices.all { words.getOrNull(i + 1 + it) == after[it] }
            }
            if (here) out += Mark(",")
        }
        return out
    }

    private fun capital(s: String, style: Style): String {
        val i = s.indexOfFirst { it.isLetter() }
        return if (i < 0) s else s.substring(0, i) + s[i].toString().uppercase(style.locale) + s.substring(i + 1)
    }

    // ---- reading the text ----

    private sealed interface Token
    private class Word(val letters: List<Letter>) : Token
    private class Names(val letters: String) : Token
    private class Mark(val sign: String) : Token

    private data class Letter(val c: Char, var vowel: Char? = null, var tanwin: Boolean = false, var shadda: Boolean = false, var sukun: Boolean = false, var dagger: Boolean = false, var merges: Boolean = false) {
        val bare get() = vowel == null && !sukun && !shadda && !dagger
    }

    private const val FATHA = '\u064e'
    private const val DAMMA = '\u064f'
    private const val KASRA = '\u0650'
    private const val SHADDA = '\u0651'
    private const val SUKUN = '\u0652'
    private const val DAGGER = '\u0670'
    private const val ALIF = 'ا'
    private const val MAQSURA = 'ى'
    private const val WAW = 'و'
    private const val YA = 'ي'
    private const val LAM = 'ل'
    private const val MARBUTA = 'ة'
    private const val HAMZAS = "ءأإؤئ"
    /** Two letters of the same spot in one word, where the first is left without a sukun and the second carries a shadda. */
    private val SAME_PLACE = setOf("دت", "تد", "تط", "طت", "ذظ", "قك")
    /** Nouns that start with the silent alif, without it. Their third letter is their ending, so it says nothing about the alif. */
    private val NOUNS = listOf("بن", "سم", "مر", "ثن")
    private const val HIDES = "تثجدذزسشصضطظفقك"
    private const val SUN = "تثدذرزسشصضطظلن"
    /** The letters that open some surahs, said by their names. Only a bare word that is exactly one of these. */
    private val OPENING = setOf("الم", "المص", "الر", "المر", "كهيعص", "طه", "طس", "طسم", "يس", "ص", "حم", "عسق", "ق", "ن")

    private fun tokens(text: String): List<Token>? {
        val out = ArrayList<Token>()
        val word = StringBuilder()
        var bad = false
        fun end() {
            if (word.isEmpty()) return
            val w = word.toString(); word.setLength(0)
            if (w in OPENING) out += Names(w) else {
                val l = letters(w)
                // a shadda on a first letter only says the word before merges into it, so it's said once here
                if (l == null) bad = true else { l[0].merges = l[0].shadda; l[0].shadda = false; out += Word(l) }
            }
        }
        fun mark(sign: String) { end(); if (out.isNotEmpty() && out.last() !is Mark) out += Mark(sign) }
        for (c in text) {
            when {
                c in '\u0621'..'\u063a' || c in '\u0641'..'\u0652' || c == DAGGER -> word.append(c)
                c == ' ' || c == '\n' || c == '\u00a0' -> end()
                // quotes, the small signs for pausing and the sign of prostration aren't said
                c == '«' || c == '»' || c == '-' || c == '\u0640' || c in '\u06d6'..'\u06dc' || c in '\u06de'..'\u06e4' || c == '\u06e9' || c == '\u200f' || c == '\u200e' || c == '\ufeff' -> end()
                c == '،' || c == ',' -> mark(",")
                c == '.' -> mark(".")
                c == '؛' || c == ';' -> mark(";")
                c == ':' -> mark(":")
                c == '؟' || c == '?' -> mark("?")
                c == '!' -> mark("!")
                c == '…' -> { end(); out += Mark(" …") }
                // where one verse ends and the next begins, with or without its number
                c == '\u06dd' || c == '\ufd3e' || c == '\ufd3f' || c in '\u0660'..'\u0669' || c in '0'..'9' -> mark(" ·")
                else -> return null
            }
        }
        end()
        return if (bad) null else out
    }

    private fun letters(w: String): List<Letter>? {
        val out = ArrayList<Letter>()
        for (c in w) {
            if (c < '\u064b' && c != DAGGER) { out += Letter(c); continue }
            var l = out.lastOrNull() ?: return null
            // the hadith books often write the mark after the alif that follows a lam: it belongs to the lam
            val before = out.getOrNull(out.size - 2)
            if (l.c == ALIF && before != null && (c == SHADDA || c == FATHA && before.c == LAM || c == '\u064b')) l = before
            when (c) {
                FATHA, DAMMA, KASRA -> l.vowel = c
                '\u064b' -> { l.vowel = FATHA; l.tanwin = true }
                '\u064c' -> { l.vowel = DAMMA; l.tanwin = true }
                '\u064d' -> { l.vowel = KASRA; l.tanwin = true }
                SHADDA -> l.shadda = true
                SUKUN -> l.sukun = true
                DAGGER -> l.dagger = true
                else -> return null
            }
        }
        usual(out)
        return out
    }

    /**
     * A few words are always written without the long a they're said with, and the hadith books leave the small alif off.
     * This is the closed list of them. Each is a whole word, with the joined words that can stand in front of it.
     */
    private val USUAL: List<Pair<Regex, Int>> = listOf(
        // the word, and which of its letters, counting from where it starts, is held long
        "هذا" to 0, "هذه" to 0, "هذان" to 0, "هؤلاء" to 0, "ذلك" to 0, "ذلكم" to 0, "لكن" to 0, "لكني" to 0, "لكنه" to 0, "لكنهم" to 0,
        "إله" to 1, "إلها" to 1, "إلهي" to 1, "إلهك" to 1, "إلهنا" to 1, "إلهكم" to 1,
        "الله" to 2, "اللهم" to 2, "لله" to 1,
        "الرحمن" to 4, "رحمن" to 2, "السموات" to 3, "سموات" to 1, "أولئك" to 2,
    ).map { (w, at) -> Regex("^([وفبكأل]{0,2})$w$") to at }

    private fun usual(l: List<Letter>) {
        val bare = l.joinToString("") { it.c.toString() }
        for ((w, at) in USUAL) {
            val m = w.find(bare) ?: continue
            val i = m.groupValues[1].length + at
            // only where the long a isn't written already, and only on a letter that takes a short a
            // "but" has a kasra on its kaf, and the word that looks like it doesn't
            if (bare.startsWith("لكن", m.groupValues[1].length) && l.getOrNull(i + 1)?.vowel != KASRA) return
            if (i < l.size && l[i].vowel == FATHA && l.getOrNull(i + 1)?.c != ALIF) l[i].dagger = true
            return
        }
    }

    // ---- saying a word ----

    private class End(val long: Char?, val after: Char, val tanwin: Boolean)
    /** [head] is what runs on from the word before when [joins], and [body] the rest. */
    private class Said(val head: String, val body: String, val hyphen: Boolean, val joins: Boolean, val end: End, val allah: Boolean = false)

    private class Reader(val l: List<Letter>, val style: Style, val stop: Boolean, val follows: Letter?) {
        private val out = StringBuilder()
        private var long: Char? = null
        private var after = 'ء'
        private var tanwin = false

        /** Takes the last [n] letters back. False where there aren't that many, so the marks don't add up. */
        private fun back(n: Int): Boolean {
            if (out.length < n) return false
            out.setLength(out.length - n); return true
        }

        private fun consonant(c: Char, twice: Boolean, first: Boolean) {
            val s = style.consonant(c, first)
            if (c in HAMZAS && first && out.isEmpty()) return
            out.append(s); if (twice) out.append(s)
            long = null; tanwin = false
        }

        private fun vowel(v: Char, held: Boolean, c: Char) {
            out.append(if (held) style.long(v) else style.short(v, c))
            long = if (held) v else null; after = c; tanwin = false
        }

        fun read(running: Boolean): Said? {
            // the little words written onto the front (and, so, with, like, for), before a silent alif
            var i = (1..2).firstOrNull { k -> k < l.size && (0 until k).all { front(l[it]) } && wasl(k, l[k - 1]) } ?: 0
            val alif = i < l.size && l[i].c == ALIF && (i == 0 && l.size > 1 || i > 0 && wasl(i, l[i - 1]))
            // for the, the alif isn't even written: لِل
            val forThe = !alif && (0..1).firstOrNull { k -> k + 2 < l.size && l[k].c == LAM && l[k].vowel == KASRA && !l[k].shadda && l[k + 1].c == LAM && (l[k + 1].shadda || l[k + 1].bare || l[k + 1].sukun) && (l[k + 1].shadda || l[k + 2].shadda || k + 3 < l.size) && (k == 0 || l[0].c in "وف") } != null
            if (forThe) i = if (l[0].c == LAM) 0 else 1

            // whatever stands in front, said as part of this word
            for (k in 0 until i) if (!step(k, l.size)) return null
            val front = out.toString(); out.setLength(0)

            if (forThe) {
                if (!step(i, l.size)) return null
                return article(front + out, i + 1, false)
            }
            if (!alif) {
                if (!rest(i)) return null
                return Said("", front + out, false, false, end())
            }
            val a = l[i]
            val article = i + 2 < l.size && l[i + 1].c == LAM && !l[i + 1].tanwin && (l[i + 1].shadda || l[i + 1].sukun || l[i + 1].bare) &&
                !(l[i + 1].sukun && l[i + 2].c == 'ت' && !l[i + 2].shadda)
            val joins = i == 0 && running
            // the vowel the alif has when nothing comes before it
            val own = a.vowel ?: if (article) FATHA else if (l.getOrNull(i + 2)?.vowel == DAMMA && NOUNS.none { n -> n.indices.all { l.getOrNull(i + 1 + it)?.c == n[it] } }) DAMMA else KASRA
            val lead = if (i > 0) front else if (joins) "" else style.short(own, if (article) 'ء' else l[1].c)
            if (article) return article(lead, i + 1, joins)
            if (!rest(i + 1)) return null
            return if (joins) Said("", out.toString(), true, true, end()) else Said("", lead + out, false, false, end())
        }

        private fun front(x: Letter) = x.c in "وفبكلأت" && (x.vowel != null || x.c == LAM && x.bare) && !x.tanwin && !x.shadda

        /** Whether the letter at [i] is an alif that's silent after [before], because the next letter takes the vowel. */
        private fun wasl(i: Int, before: Letter): Boolean {
            val a = l.getOrNull(i) ?: return false
            val next = l.getOrNull(i + 1) ?: return false
            if (a.c != ALIF || a.shadda || a.vowel == FATHA || a.vowel == DAMMA) return false
            if (before.vowel == KASRA) return true
            // after "and" and "so" a long a looks the same, so it takes a letter that no long a stands before
            // the Quran's spelling also leaves the sukun off a hidden nun
            val hidden = next.c == 'ن' && next.bare && l.getOrNull(i + 2)?.c.let { it != null && (it in HIDES || it == 'ب') }
            return next.sukun || hidden || next.c == LAM && next.shadda || next.c == 'ت' && next.shadda || next.c == LAM && next.bare && i + 2 < l.size
        }

        /** The word "the", whose lam is at [at]. */
        private fun article(front: String, at: Int, joins: Boolean): Said? {
            val lam = l[at]
            out.setLength(0)
            val next = l.getOrNull(at + 1) ?: return null
            if (lam.shadda) {
                // Allah, and the words like "who", where the two lams are written as one
                if (!rest(at)) return null
                val body = out.toString()
                val one = style.consonant(LAM, false)
                val allah = next.c == 'ه'
                return if (allah) Said("", style.heavy(StringBuilder(front)).toString() + body, false, joins, end(), true)
                else Said((if (joins) "" else front) + one, body.removePrefix(one), true, joins, end())
            }
            val sun = next.c in SUN && next.shadda
            // a sun letter without its doubling isn't something to guess at
            if (lam.bare && next.c in SUN && !next.shadda) return null
            if (next.c == ALIF && next.vowel != null) {
                // "the" before a second silent alif: the lam takes its vowel
                out.append(style.consonant(LAM, false)).append(style.short(next.vowel!!, LAM))
                if (!rest(at + 2)) return null
                return Said(front, out.toString(), false, joins, end())
            }
            if (!rest(at + 1)) return null
            val body = out.toString()
            // Allah is one word, however it's joined
            if (next.c == LAM && l.getOrNull(at + 2)?.c == 'ه') return Said("", style.heavy(StringBuilder(front)).toString() + body, false, joins, end(), true)
            val one = style.consonant(if (sun) next.c else LAM, false)
            return Said(front + one, if (sun) body.removePrefix(one) else body, true, joins, end())
        }

        private fun end() = End(long, after, tanwin)

        private fun rest(from: Int): Boolean {
            var i = from
            while (i < l.size) { if (!step(i, l.size)) return false; i++ }
            return true
        }

        /** Says the letter at [i]. False where a mark is missing and it could be read two ways. */
        private fun step(i: Int, size: Int): Boolean {
            val x = l[i]; val prev = l.getOrNull(i - 1); val next = l.getOrNull(i + 1)
            val last = i == size - 1
            val pause = stop && (last || i == size - 2 && next!!.c in "$ALIF$MAQSURA" && next.bare && x.tanwin)
            val first = i == 0

            if (x.c == 'آ') { consonant('ء', false, first); vowel(FATHA, true, 'ء'); return true }
            if (x.c == ALIF || x.c == MAQSURA && x.bare) {
                if (prev == null) return false
                if (x.c == ALIF && prev.vowel == KASRA && next?.c == 'ئ') return true
                // the alif that only carries a tanwin, and the one after "they"
                if (prev.tanwin && prev.vowel == FATHA) return true
                if (prev.c == WAW && last && x.c == ALIF && (prev.vowel != FATHA)) return true
                if (prev.dagger) return true
                if (prev.vowel == FATHA) {
                    // "I" is said short
                    if (last && x.c == ALIF && prev.c == 'ن' && !prev.shadda && l.getOrNull(i - 2)?.c == 'أ' && (i == 2 || i == 3)) return true
                    if (!back(style.short(FATHA, prev.c).length)) return false; vowel(FATHA, true, prev.c); return true
                }
                if (x.c == MAQSURA && prev.vowel == KASRA) { if (!back(style.short(KASRA, prev.c).length)) return false; vowel(KASRA, true, prev.c); return true }
                return false
            }
            // the waw in "those" isn't held
            if (x.c == WAW && x.bare && prev?.c == 'أ' && prev.vowel == DAMMA && next?.c == LAM && l.getOrNull(i + 2)?.c == 'ئ') return true
            if (x.bare && (x.c == WAW && prev?.vowel == DAMMA && !prev.tanwin || x.c == YA && prev?.vowel == KASRA && !prev.tanwin)) {
                val v = prev!!.vowel!!
                if (!back(style.short(v, prev.c).length)) return false; vowel(v, true, prev.c); return true
            }
            // the small alif over a waw or a ya that isn't said itself
            if ((x.c == WAW || x.c == MAQSURA) && x.dagger && x.vowel == null && prev?.vowel == FATHA) { if (!back(style.short(FATHA, prev.c).length)) return false; vowel(FATHA, true, prev.c); return true }


            val c = if (x.c == MAQSURA) YA else x.c
            if (c == MARBUTA) {
                if (pause) { consonant('ه', false, false); return true }
                if (x.vowel == null) return false
                consonant('ت', x.shadda, false); vowel(x.vowel!!, false, 'ت'); if (x.tanwin) { out.append(style.consonant('ن', false)); tanwin = true }
                return true
            }
            // the Quran's own spelling leaves the sukun off a nun that's hidden or merged, and off a letter merged into the next word
            val after = next ?: follows
            val doubled = after != null && (after.shadda || after.merges)
            val merged = after != null && (doubled && (last || c == 'ن') || c == 'ن' && (after.c in HIDES || after.c == 'ب' || last && after.c in "وي") || c == 'م' && last && after.c == 'ب' || after.shadda && "$c${after.c}" in SAME_PLACE)
            if (x.vowel == null && !x.sukun && !x.shadda && !x.dagger && !(last && stop) && !merged) return false
            // and marks the merging with a shadda on the letter after, which is said once
            if (pause && !x.tanwin && !x.shadda && x.vowel == FATHA && (c == YA && prev?.vowel == KASRA || c == WAW && prev?.vowel == DAMMA)) {
                val v = prev.vowel!!
                if (!back(style.short(v, prev.c).length)) return false; vowel(v, true, prev.c); return true
            }
            consonant(c, x.shadda && !(prev != null && prev.bare && "${prev.c}${x.c}" in SAME_PLACE), first)
            val v = if (x.dagger) FATHA else x.vowel ?: return true
            if (pause) {
                if (x.tanwin && x.vowel == FATHA) vowel(FATHA, true, c)
                else if (x.dagger) vowel(FATHA, true, c)
                return true
            }
            // a heavy or throat letter closing the syllable colors the vowel before it, and so does a heavy one heard through an r
            val closes = next != null && (next.sukun || next.shadda) && (next.c in "خصضطظقغحع" || next.c == 'ر' && next.sukun && l.getOrNull(i + 2)?.c.let { it != null && it in "خصضطظقغ" })
            vowel(v, x.dagger, if (v == FATHA && closes) next!!.c else c)
            if (x.tanwin) { out.append(style.consonant('ن', false)); long = null; tanwin = true }
            return true
        }
    }

    // ---- the three ways of writing it ----

    private abstract class Style(val locale: java.util.Locale) {
        abstract fun consonant(c: Char, first: Boolean): String
        abstract fun short(v: Char, after: Char): String
        abstract fun long(v: Char): String
        /** Changes the end of [s], which the heavy lam of Allah follows, where that's written differently. */
        open fun heavy(s: StringBuilder): StringBuilder = s
        /** A last look over the whole line. */
        open fun tidy(s: String): String = s
        /** The name of one of the opening letters. */
        abstract fun name(c: Char): String

        protected fun table(s: String): Map<Char, String> = s.split(' ').associate { it[0] to it.substring(2) }
    }

    /** English and Spanish: plain letters, with nothing under them. */
    private abstract class Plain(locale: java.util.Locale) : Style(locale) {
        /** A hyphen already shows the break a hamza would, so only one of the two is written: al-a‘laa, wa-a‘oodhu. */
        override fun tidy(s: String) = s.replace("-’", "-").replace(AND_BEFORE_AYN, "$1-")
    }

    private val AND_BEFORE_AYN = Regex("\\b([Ww]a|[Ff]a)’(?=[aiu]{1,2}‘)")

    private object English : Plain(java.util.Locale.US) {
        private val c by lazy { table("ء=’ أ=’ إ=’ ؤ=’ ئ=’ ب=b ت=t ث=th ج=j ح=h خ=kh د=d ذ=dh ر=r ز=z س=s ش=sh ص=s ض=d ط=t ظ=z ع=‘ غ=gh ف=f ق=q ك=k ل=l م=m ن=n ه=h و=w ي=y") }
        private val names by lazy { table("ا=alif ل=laam م=meem ر=raa ص=saad ك=kaaf ه=haa ي=yaa ع=‘ayn ط=taa س=seen ح=haa ق=qaaf ن=noon") }
        override fun consonant(c: Char, first: Boolean) = this.c.getValue(c)
        override fun short(v: Char, after: Char) = if (v == FATHA) "a" else if (v == DAMMA) "u" else "i"
        override fun long(v: Char) = if (v == FATHA) "aa" else if (v == DAMMA) "oo" else "ee"
        override fun name(c: Char) = names.getValue(c)
    }

    /** As Spanish books of prayer write it: j and kh for the two rough h sounds, y for jim, z for tha, and double vowels held long. */
    private object Spanish : Plain(java.util.Locale("es")) {
        private val c by lazy { table("ء=’ أ=’ إ=’ ؤ=’ ئ=’ ب=b ت=t ث=z ج=y ح=j خ=kh د=d ذ=dh ر=r ز=z س=s ش=sh ص=s ض=d ط=t ظ=z ع=‘ غ=gh ف=f ق=q ك=k ل=l م=m ن=n ه=h و=w ي=y") }
        private val names by lazy { table("ا=alif ل=laam م=miim ر=raa ص=saad ك=kaaf ه=haa ي=yaa ع=‘ayn ط=taa س=siin ح=jaa ق=qaaf ن=nuun") }
        override fun consonant(c: Char, first: Boolean) = this.c.getValue(c)
        override fun short(v: Char, after: Char) = if (v == FATHA) "a" else if (v == DAMMA) "u" else "i"
        override fun long(v: Char) = if (v == FATHA) "aa" else if (v == DAMMA) "uu" else "ii"
        override fun name(c: Char) = names.getValue(c)
    }

    /** As Turkish prayer books write it: the vowel follows the weight of its letter, and a hat marks a long one. */
    private object Turkish : Style(java.util.Locale("tr")) {
        private val c by lazy { table("ء=’ أ=’ إ=’ ؤ=’ ئ=’ ب=b ت=t ث=s ج=c ح=h خ=h د=d ذ=z ر=r ز=z س=s ش=ş ص=s ض=d ط=t ظ=z ع=’ غ=ğ ف=f ق=k ك=k ل=l م=m ن=n ه=h و=v ي=y") }
        private val names by lazy { table("ا=elif ل=lâm م=mîm ر=râ ص=sâd ك=kâf ه=hâ ي=yâ ع=ayn ط=tâ س=sîn ح=hâ ق=kâf ن=nûn") }
        private const val HEAVY = "خصضطظقغ"
        override fun consonant(c: Char, first: Boolean) = if (c == 'غ' && first) "g" else this.c.getValue(c)
        override fun short(v: Char, after: Char) = when (v) {
            FATHA -> if (after in HEAVY || after in "رحع") "a" else "e"
            DAMMA -> if (after in HEAVY || after in "رحع") "u" else "ü"
            else -> if (after in HEAVY) "ı" else "i"
        }
        override fun long(v: Char) = if (v == FATHA) "â" else if (v == DAMMA) "û" else "î"
        override fun name(c: Char) = names.getValue(c)
        override fun heavy(s: StringBuilder) = s.apply { if (endsWith("e")) setCharAt(length - 1, 'a') }
    }
}
