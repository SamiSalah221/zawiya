package com.samisalah.zawiya.core

import java.time.LocalDate

/** What the level does on the day and the pages, and what someone who was here before levels keeps. */
object DayLevels {
    /**
     * What was on by itself in 0.5.3, as it's stored. It's written down for whoever was here before, so a default that changes later
     * can't take anything from them. Kept as plain values on purpose: the getters may answer differently one day.
     */
    val DEFAULTS: Map<String, Any> = mapOf(
        "wuduOn" to true, "fridayOn" to true, "ramadanOn" to true, "sunnahOn" to true, "nudges" to true, "afterOn" to true, "duasOn" to true,
        "countOn" to true, "wallahi" to true, "spellOn" to true, "closing" to "full", "adhkar" to "zawiya", "suggestMax" to 3, "sleepHours" to 8f,
        "feeds" to setOf(
            "com.instagram.android", "com.google.android.youtube", "com.zhiliaoapp.musically", "com.twitter.android", "com.facebook.katana", "com.reddit.frontpage",
            "com.snapchat.android", "com.instagram.barcelona", "com.netflix.mediaclient", "tv.twitch.android.app", "com.pinterest", "com.linkedin.android",
        ),
        "chats" to setOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.google.android.apps.messaging", "com.facebook.orca", "com.discord", "org.thoughtcrime.securesms"),
    )

    /** The two habits everyone had in 0.5.3 without picking them. */
    val HABITS = listOf("adhkar-am", "tilawah")

    /** Someone who used Zawiya before there were levels. They're asked once, and nothing is taken from them. */
    fun usedBeforeLevels(level: Int, stored: Map<String, Any?>, prayed: Boolean): Boolean =
        Setup.oldPerson(level, "lat" in stored || stored["masajid"].let { it is String && it != "[]" }, "lockWas" in stored, prayed)

    private val SUNNAHS: List<String> get() = Levels.all.filter { "sunnah" in it.needs }.map { it.id }

    /**
     * Everything that's on for them, whether they switched it on or it came that way. [prefs] is every setting as stored, after [DEFAULTS]
     * filled the gaps, [kept] what was ever ticked, [tables] the database tables with something in them.
     */
    fun had(prefs: Map<String, Any?>, kept: Set<String>, tables: Set<String>, calendars: Boolean): Set<String> {
        val out = LinkedHashSet(Levels.found(prefs, kept, tables))
        fun yes(k: String) = prefs[k] == true
        fun full(k: String) = (prefs[k] as? Set<*>)?.isNotEmpty() == true
        // they had these in view, and nothing says whether they read the last two, so they stay
        out += "nights"; out += "library"; out += "hearts"
        if (yes("fridayOn")) { out += "friday"; out += "khutbah" }
        if (yes("ramadanOn")) out += "ramadan"
        if (yes("sunnahOn")) { out += "sunnah"; out += SUNNAHS }
        if (yes("wuduOn")) out += "wudu"
        if (yes("spellOn")) out += "spelling"
        if (full("feeds") || full("chats")) { out += "ask"; out += "report" }
        if ((prefs["adhkar"] ?: "none") != "none") { out += "adhkar"; if (yes("afterOn")) out += "after" }
        if (yes("duasOn") || yes("countOn")) out += "atmasjid"
        if (yes("nudges")) out += "nudges"
        out += "sleep"
        if (((prefs["suggestMax"] as? Int) ?: 0) > 0) out += "open-time"
        val habits = prefs["minimums"] as? String ?: ""
        if ("\"id\"" in habits) out += "habits"
        if ("\"tilawah\"" in habits) out += "quran"
        if ("\"hifz\"" in habits || "\"murajaah\"" in habits) out += "hifz"
        if ("\"adhkar-" in habits) out += "adhkar"
        if (calendars) out += "calendars"
        if ("session" in tables || "used" in tables) out += "report"
        if ("timed" in tables) out += "learned"
        if ("went" in tables) out += "lockins"
        return out
    }

    /** Whether something shows. With no level picked everything does, and so does anything that isn't on the list. */
    fun shows(id: String, level: Int, opened: Set<String>): Boolean = Stage.of(level) == null || Levels.get(id) == null || Levels.shows(id, Stage.of(level), opened)

    /** The feature a row beside the prayers belongs to. */
    fun row(id: String): String = when { Levels.get(id) != null -> id; id == "fast" -> "fasting"; id == "s-ghusl" || id == "s-jumuah" -> "friday"; else -> "sunnah" }

    private val DAY = listOf("sunnah", "friday", "habits", "quran", "adhkar", "after", "khutbah", "duas", "tasks", "unload", "open-time", "sleep", "nudges", "lockins", "focus")

    /** Levels 1 and 2 are the five prayers and little else, unless something of theirs belongs on the day too. */
    fun simple(level: Int, shown: (String) -> Boolean, calendars: Boolean): Boolean = level in 1..2 && !calendars && DAY.none(shown)

    /** Turned on or used, any of these keeps the whole day at level 3. */
    private val OWN = listOf("habits", "quran", "hifz", "khatmah", "tasks", "unload", "open-time", "sleep", "nudges", "lockins", "focus", "calendars")

    /**
     * Level 3 with nothing else of theirs on the day: the five prayers, and beside them what's extra. [old] is whoever had Zawiya before
     * levels, [stored] the names of the settings written down, and [things] a task, a lock-in or a calendar of theirs.
     */
    fun beside(level: Int, old: Boolean, opened: Set<String>, stored: Set<String>, things: Boolean): Boolean =
        level == 3 && !old && !things && "minimums" !in stored && opened.none { it in OWN }

    /** What's listed under "More in Zawiya": what's out of the way, leaving out what comes along with something else there. */
    fun more(level: Int, opened: Set<String>, unload: Boolean): List<Feature> {
        val stage = Stage.of(level) ?: return emptyList()
        val shown = Levels.shown(stage, opened)
        return Levels.all.filter { f -> f.id !in shown && f.needs.all { it in shown } && (f.id != "unload" || unload) }
    }

    /** What a yes to [id] opens. The sunnahs come together. */
    fun opens(id: String): Set<String> = if (id == "sunnah") setOf(id) + SUNNAHS else setOf(id)

    // ---- the phone closing ----

    /**
     * When the phone will close for [next], asked of the same rule the lock goes by, so the day can't promise what won't happen.
     * Null when it won't close for it by itself: only reminding, joined with the next one, already let go.
     */
    fun closesAt(now: Long, next: Slot, slots: List<Slot>, recs: Map<String, Rec>, rules: Rules, startedAt: Long, how: How): Long? {
        val iqamah = recs[next.key]?.iqamah ?: next.iqamahs.firstOrNull()
        // the only moments it can change: when it first asks, the adhan, and when it's time to leave
        return listOfNotNull(next.opensAt(rules.leadMin), next.adhan, iqamah?.let { it - rules.leadMin * MIN }).filter { it > now }.sorted()
            .firstOrNull { at -> Closes.evaluate(at, slots, recs, rules, startedAt, how).gate.let { it.locked && it.slot?.key == next.key } }
    }

    /**
     * The next minute the phone closes for any prayer: the one that is in and still waits, one joined into the next, or the next
     * itself. Null when nothing is going to close it.
     */
    fun closesNext(now: Long, slots: List<Slot>, recs: Map<String, Rec>, rules: Rules, startedAt: Long, how: How): Long? {
        val next = slots.filter { it.adhan > now }.minByOrNull { it.adhan }; val last = slots.filter { it.adhan <= now }.maxByOrNull { it.adhan }
        return listOfNotNull(last, next).flatMap { x -> listOfNotNull(x.opensAt(rules.leadMin), x.adhan, (recs[x.key]?.iqamah ?: x.iqamahs.firstOrNull())?.let { it - rules.leadMin * MIN }) }
            .filter { it > now }.sorted().firstOrNull { Closes.evaluate(it, slots, recs, rules, startedAt, how).gate.locked }
    }

    // ---- the one screen for whoever was here before ----

    /** A prayer is waiting, or it's around its adhan or its iqamah. Not a moment to ask anything. */
    fun busy(slots: List<Slot>, recs: Map<String, Rec>, now: Long): Boolean = slots.any { s ->
        recs[s.key]?.doneAt == null && now >= s.adhan - 10 * MIN && now < maxOf(s.adhan + 45 * MIN, (s.iqamahs.maxOrNull() ?: 0L) + 20 * MIN)
    }

    /** Once, and once more on a later visit if they left it. [asks] is how often it was put up. */
    fun mayAsk(old: Boolean, level: Int, asks: Int, askedAt: Long, now: Long, closed: Boolean, busy: Boolean): Boolean =
        old && level == 0 && asks < 2 && (asks == 0 || now - askedAt >= 6 * HOUR) && !closed && !busy

    // ---- suggestions ----

    /** The days that are over, as the suggestions read them. [recs] are by "date/prayer", [kept] the days each thing was ticked. */
    fun past(recs: Map<String, Rec>, kept: Map<String, Set<String>>, today: LocalDate): List<PastDay> {
        val how = HashMap<LocalDate, HashMap<Prayer, String>>()
        for ((k, r) in recs) {
            val h = r.how ?: continue
            val day = runCatching { LocalDate.parse(k.substringBefore('/')) }.getOrNull() ?: continue
            val p = Prayer.entries.firstOrNull { it.id == k.substringAfter('/') } ?: continue
            how.getOrPut(day) { HashMap() }[p] = h
        }
        val ticked = HashMap<String, HashSet<String>>()
        kept.forEach { (item, days) -> days.forEach { ticked.getOrPut(it) { HashSet() }.add(item) } }
        return how.keys.filter { it < today }.sorted().map { PastDay(it, how.getValue(it), ticked[it.toString()] ?: emptySet()) }
    }

    /** A reminder for one prayer isn't built yet, so it's treated as already turned down, and the next suggestion gets its turn. */
    fun noReminders(m: Memory, today: LocalDate): Memory = turnedDown(m, today, Prayer.entries.map { "remind:${it.id}" })

    /**
     * What can't be taken up as things are, treated the same way and never saved: any sunnah while they're switched off, adhkar habits with no
     * adhkar picked, and the adhkar after prayer unless adhkar are in view already, since they'd bring the morning and evening ones along.
     */
    fun barred(m: Memory, today: LocalDate, sunnahOn: Boolean, adhkar: String, shown: Set<String>): Memory = turnedDown(noReminders(m, today), today, buildList {
        if (!sunnahOn) SUNNAHS.forEach { add("add:$it") }
        if (adhkar == "none") add("add:adhkar-am")
        if (adhkar == "none" || "adhkar" !in shown) add("add:after")
    })

    private fun turnedDown(m: Memory, today: LocalDate, ids: List<String>): Memory = m.copy(answers = m.answers + ids.associateWith { Answer(2, today, false) })
}
