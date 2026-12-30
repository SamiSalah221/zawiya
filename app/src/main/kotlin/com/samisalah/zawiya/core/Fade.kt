package com.samisalah.zawiya.core

/**
 * How much the guide shows of each part, and when it offers to show less. Nothing fades without a yes. A part that needs a tap for
 * help two days running gets one amount back, without a word about it.
 */
object Fade {
    const val FULL = 1
    const val LESS = 2
    const val NUDGE = 3
    const val ALONE = 4

    private const val DAYS = 3
    private const val TIMES = 5

    /** What is kept about one part. Days are counted from 1970, and 0 is never. */
    data class Part(val help: Int = FULL, val times: Int = 0, val cleanDays: Int = 0, val cleanDay: Long = 0, val helpRun: Int = 0, val helpDay: Long = 0)

    data class Memory(val parts: Map<String, Part> = emptyMap(), /** The day it last asked. */ val asked: Long = 0) {
        fun help(part: String): Int = parts[part]?.help ?: FULL

        fun pack(): String = (listOf("$asked") + parts.entries.sortedBy { it.key }.map { (k, p) -> "$k,${p.help},${p.times},${p.cleanDays},${p.cleanDay},${p.helpRun},${p.helpDay}" }).joinToString(";")

        companion object {
            /** Anything that can't be read is left out, so it shows everything. */
            fun read(s: String): Memory {
                val bits = s.split(';')
                val parts = bits.drop(1).mapNotNull { line ->
                    val f = line.split(','); if (f.size != 7) return@mapNotNull null
                    val n = f.drop(1).map { it.toLongOrNull() ?: return@mapNotNull null }
                    f[0] to Part(n[0].toInt().coerceIn(FULL, ALONE), n[1].toInt(), n[2].toInt(), n[3], n[4].toInt(), n[5])
                }.toMap()
                return Memory(parts, bits.first().toLongOrNull() ?: 0)
            }
        }
    }

    /** The whole of wudu is every step, then the names, then only a button. */
    fun most(part: String): Int = if (part == Guide.WHOLE_WUDU) NUDGE else ALONE

    /** One go through the guide: the parts that came up, and the ones that needed a tap for help. */
    fun ran(m: Memory, seen: Set<String>, helped: Set<String>, day: Long): Memory = m.copy(parts = m.parts + (seen + helped).associateWith { k ->
        val p = m.parts[k] ?: Part()
        if (k in helped) {
            val run = if (p.helpDay == day) p.helpRun else if (p.helpDay == day - 1) p.helpRun + 1 else 1
            val back = run >= 2
            p.copy(help = if (back) maxOf(FULL, p.help - 1) else p.help, times = 0, cleanDays = 0, cleanDay = 0, helpRun = if (back) 0 else run, helpDay = day)
        } else {
            // a day that already needed help doesn't count as one without
            if (p.helpDay == day) p
            else p.copy(times = p.times + 1, cleanDays = if (p.cleanDay == day) p.cleanDays else p.cleanDays + 1, cleanDay = day)
        }
    })

    fun ready(part: String, p: Part): Boolean = p.help < most(part) && p.cleanDays >= DAYS && p.times >= TIMES

    /** The one part to ask about after this prayer, the first one ready in the order they came. Once a day at most. */
    fun ask(m: Memory, order: List<String>, day: Long): String? =
        if (m.asked == day) null else order.firstOrNull { k -> m.parts[k]?.let { ready(k, it) } == true }

    /** Yes shows less of it. Either way it starts counting again, and it won't ask about anything else today. */
    fun answer(m: Memory, part: String, yes: Boolean, day: Long): Memory {
        val p = m.parts[part] ?: Part()
        return Memory(m.parts + (part to Part(if (yes) minOf(most(part), p.help + 1) else p.help)), day)
    }
}
