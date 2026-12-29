package com.samisalah.zawiya.core

/** The six stretches a day is drawn in. */
enum class Band(val id: String, val label: String) {
    FAJR("fajr", "Fajr"), MORNING("morning", "Morning"), DHUHR("dhuhr", "Dhuhr"), ASR("asr", "Asr"), MAGHRIB("maghrib", "Maghrib"), ISHA("isha", "Isha")
}

/** Something from his day that isn't obligatory. Shown as a star to fill, never as something missed. */
data class Sunnah(val id: String, val title: String, val sub: String, val band: Band, val at: Long, val cite: String, val rakat: Int = 0, /** Why a day is one to fast, in English, to find its text. */ val why: String = "")

/** How the Prophet's day ran, laid over this one. From the plan's day template and entries 3, 4, 9 to 22. */
object Prophetic {
    /** The twelve a day that come with the five prayers. */
    const val TWELVE = 12
    private fun hm(t: Long, d: DayShape) = Say.clock(t, d.zone)

    fun rows(d: DayShape, fridayExtras: Boolean = true, /** The day he got back from a journey. */ home: Boolean = false): List<Sunnah> {
        val s = d.slots; val k = d.kind; val out = ArrayList<Sunnah>()
        val h = k.hijri
        if (h != null && !k.travel) Islamic.fast(d.date, h)?.let { (why, cite) -> out += Sunnah("fast", "Fast today", t("{0}. Until Maghrib, {1}", why, hm(s[3].adhan, d)), Band.FAJR, d.wake - 1, cite, why = why) }
        out += Sunnah("s-fajr2", "Two rakat before Fajr", "Better than the world and all it holds", Band.FAJR, s[0].adhan, "Muslim 725", 2)
        if (k.travel) {
            // on the road he kept these and left the rest
            out += Sunnah("witr", "Witr", "Kept even when travelling", Band.ISHA, s[4].adhan + 30 * MIN, "Bukhari 1000")
            out += Sunnah("night", "The last third of the night", t("From {0}", hm(d.lastThird, d)), Band.ISHA, d.lastThird, "Bukhari 1145")
            return out
        }
        out += Sunnah("s-sit", "Stay until sunrise", t("Adhkar and Quran, until {0}", hm(d.sunrise, d)), Band.FAJR, s[0].adhan + 45 * MIN, "Muslim 2322")
        if (s[1].jumuah && fridayExtras) out += Sunnah("s-ghusl", "Ghusl for Jumu’ah", "Then go early", Band.MORNING, d.duha.s, "Bukhari 877")
        if (home) out += Sunnah("home2", "Two rakat at the masjid", "You’re back. He went there first", Band.MORNING, d.duha.s + 1, "Muslim 716", 2)
        val duha = (d.duha.s + d.duha.e) / 2
        if (!k.eid) out += Sunnah("duha", "Duha, if you like", t("{0}, two rakat", hm(duha, d)), Band.MORNING, duha, "Muslim 748", 2)
        out += Sunnah("qaylulah", "Rest before Dhuhr", "20 minutes, so the night is easier", Band.MORNING, s[1].adhan - 50 * MIN, "al-Tabarani, discussed")
        if (s[1].jumuah) out += Sunnah("s-jumuah", "After Jumu’ah", "Four at the masjid, or two at home", Band.DHUHR, s[1].iqamahs[0] + 35 * MIN, "Muslim 881, 882", 4)
        else out += Sunnah("s-dhuhr", "Four before, two after", "6 of the day’s 12 rakat", Band.DHUHR, s[1].adhan + 1, "Tirmidhi 415", 6)
        out += Sunnah("s-maghrib2", "Two rakat after, at home", "", Band.MAGHRIB, s[3].adhan + 15 * MIN, "Bukhari 1180", 2)
        out += Sunnah("s-isha2", "Two rakat after", if (s[1].jumuah) "" else "That makes all 12", Band.ISHA, s[4].adhan + 25 * MIN, "Bukhari 1180", 2)
        if (k.ramadan) out += Sunnah("taraweeh", "Taraweeh", "Standing the nights of Ramadan", Band.ISHA, s[4].adhan + 30 * MIN, "Bukhari 37")
        out += Sunnah("witr", "Witr", "Before you sleep, or late in the night", Band.ISHA, s[4].adhan + 60 * MIN, "Bukhari 998")
        out += Sunnah("night", "The last third of the night", t("From {0}. Open with two light rakat", hm(d.lastThird, d)), Band.ISHA, d.lastThird, "Bukhari 1145, Muslim 768")
        return out
    }

    /** When voluntary prayer isn't allowed: a start, and a quiet line about it. The one before Maghrib is part of Asr's own line. */
    fun rests(d: DayShape): List<Pair<Long, String>> = listOf(d.nahi[0].s to t("No voluntary prayer until {0}, while the sun rises", hm(d.nahi[0].e, d)), d.nahi[1].s to t("No voluntary prayer from {0} until Dhuhr", hm(d.nahi[1].s, d)))

    /** One guiding line for each part of the day. */
    fun line(b: Band, d: DayShape): String = when (b) {
        Band.FAJR -> if (d.kind.fasting || d.kind.ramadan) t("Suhoor before {0}. There’s barakah in it.", hm(d.slots[0].adhan, d)) else if (d.friday) "On Fridays he recited as-Sajdah and al-Insan in Fajr." else ""
        Band.MORNING -> if (d.kind.eid) "Eid mubarak. No work today." else "The hours he asked barakah for. Hardest work first."
        Band.DHUHR -> if (d.kind.travel) "Shorten to two. Join it with Asr if you’re on the move." else ""
        Band.ASR -> when {
            d.friday && !d.kind.travel -> "The last hour before Maghrib is where to look for the hour that dua is answered."
            else -> "No voluntary prayer from here until the sun sets. Dua and dhikr instead."
        }
        Band.MAGHRIB -> when {
            d.kind.fasting || d.kind.ramadan -> t("Break your fast at {0}. This window belongs to your family.", hm(d.slots[3].adhan, d))
            d.kind.travel -> "Three rakat, never shortened. Isha is two."
            else -> "This window belongs to your family. Dinner, no work."
        }
        Band.ISHA -> "He disliked talk after Isha, and slept early."
    }

    /** Rakat of the twelve kept so far. */
    fun twelve(kept: Set<String>): Int = (if ("s-fajr2" in kept) 2 else 0) + (if ("s-dhuhr" in kept) 6 else 0) + (if ("s-maghrib2" in kept) 2 else 0) + (if ("s-isha2" in kept) 2 else 0)
}
