import com.samisalah.zawiya.core.*
import java.io.File

/** The downloaded recitation: the list of files, when one has to go, and that nothing is tried twice in half a day. */
fun reciteRules(root: File) {
    val listed = Regex("\"(\\d{6}\\.mp3)\": \\[(\\d+), \"([0-9a-f]{64})\"]").findAll(File(root, "tools/husary.json").readText()).map { it.groupValues.drop(1) }.toList()
    eq(listed.size to Voices.all.size, 53 to 53, "53 files, and the app knows each")
    eq(Voices.all.map { listOf(it.key, it.value.size.toString(), it.value.sha256) }, listed, "with the size and hash that were listed. Run tools/husary.py")
    eq(Voices.all.values.sumOf { it.size.toLong() } to Voices.TOTAL, 7_903_762L to 7_903_762L, "about 8 MB")
    for (s in Surahs.all) eq(Voices.whole(s.n), s.verses.map { Voices.line(s.n, it.ayah) }, "surah ${s.n} has a file for every verse, in order")
    eq(Surahs.all.flatMap { Voices.whole(it.n) }.toSet(), Voices.all.keys, "and no file besides")
    eq(Voices.line(2, 1) to Voices.line(1, 8), null to null, "nothing for a verse that isn't here")
    eq(Voices.noRoom, setOf("107004.mp3"), "only 107:4 leaves no room after it")
    eq(Voices.SITE.startsWith("https://"), true, "over https")
    eq(File(root, "app/src/main/assets/voice").exists(), false, "no sound ships with the app")

    val now = 1_800_000_000_000L
    val day = 24 * HOUR
    eq(Recite.gone(now - Recite.KEEP + 1, now) to Recite.gone(now - Recite.KEEP, now), false to true, "gone a little before 7 days")
    eq(Recite.KEEP + Recite.SLACK, 7 * day, "so even one dated ahead never gets to 7 days")
    eq(Recite.gone(now + 10 * MIN, now) to Recite.gone(now + 10 * MIN + 1, now), false to true, "and when it says it's from the future, by more than a clock is set back")
    eq(Recite.goes(now - Recite.KEEP + HOUR + 1, now) to Recite.goes(now - Recite.KEEP + HOUR, now), false to true, "and the last hour goes along with it")
    eq(Recite.old(now - 5 * day + 1, now) to Recite.old(now - 5 * day, now), false to true, "fetched again from 5 days")

    fun again(have: Boolean = true, played: Long = now - day, stale: Boolean = true, unmetered: Boolean = true, tried: Long = now - 12 * HOUR) = Recite.again(have, played, stale, unmetered, tried, now)
    eq(again(), true, "has it, listens, it's old, on Wi-Fi, and half a day since the last try")
    eq(listOf(again(have = false), again(stale = false), again(unmetered = false)), listOf(false, false, false), "all of those are needed")
    eq(listOf(again(played = now - 7 * day), again(played = 0), again(played = now + 1)), listOf(false, false, false), "and listening this week")
    eq(listOf(again(tried = now - 12 * HOUR + 1), again(tried = now), again(tried = now + HOUR)), listOf(false, false, false), "never within half a day of the last try")

    // 0.5.0 downloaded several times a second. Here it fails every time, and is asked every second for three days
    var tried = 0L; var tries = 0
    for (second in 0 until 3 * 24 * 3600) {
        val at = now + second * 1000L
        if (Recite.again(true, at, true, true, tried, at)) { tried = at; tries++ }
    }
    eq(tries, 6, "twice a day and no more")
}
