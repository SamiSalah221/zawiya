package com.samisalah.zawiya.core

/** Decides from a browser's address bar whether a page should close. Runs on the phone and keeps nothing. */
object Sites {
    enum class Why { REELS, MINE, GAZE }

    private val WORDS = listOf("porn", "xxx", "xnxx", "xvideo", "hentai", "nsfw", "onlyfans", "sexcam", "camsex")

    /** "Https://WWW.Example.com/a" becomes "example.com". Null when it isn't an address. */
    fun host(s: String): String? {
        val h = strip(s).substringBefore('/').substringBefore('?').substringBefore(':')
        return h.takeIf { ' ' !in it && '.' in it && it.length > 3 }
    }

    private fun strip(s: String) = s.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").removePrefix("m.")

    fun check(bar: String, mine: Set<String>, reels: Boolean, gaze: Boolean): Why? {
        val h = host(bar) ?: return null
        val path = "/" + strip(bar).substringAfter('/', "")
        fun on(d: String) = h == d || h.endsWith(".$d")
        return when {
            gaze && WORDS.any { it in h } -> Why.GAZE
            mine.any(::on) -> Why.MINE
            reels && (on("tiktok.com") || on("youtube.com") && path.startsWith("/shorts") || (on("instagram.com") || on("facebook.com")) && path.startsWith("/reel")) -> Why.REELS
            else -> null
        }
    }
}
