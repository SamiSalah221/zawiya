package com.samisalah.zawiya.core

/** Whether a file is a newer version of this app, made with the same key. Android checks the key again when it installs. */
object Update {
    enum class Answer { NEWER, SAME, OLDER, OTHER_KEY, OTHER_APP, BROKEN }

    /** What a file says about itself. Null when it isn't an app at all. */
    data class Found(val pkg: String, val code: Long, val name: String, val keys: Set<String>)

    fun judge(mine: Found, f: Found?): Answer = when {
        f == null -> Answer.BROKEN
        f.pkg != mine.pkg -> Answer.OTHER_APP
        f.keys.isEmpty() || f.keys != mine.keys -> Answer.OTHER_KEY
        f.code > mine.code -> Answer.NEWER
        f.code == mine.code -> Answer.SAME
        else -> Answer.OLDER
    }

    fun say(a: Answer, f: Found?): String = when (a) {
        Answer.NEWER -> t("Zawiya {0} is ready.", f?.name)
        Answer.SAME -> "That’s the version you have."
        Answer.OLDER -> t("That’s an older one, {0}.", f?.name)
        Answer.OTHER_KEY -> "That one isn’t signed by Zawiya, so it can’t update this one."
        Answer.OTHER_APP -> "That’s a different app."
        Answer.BROKEN -> "That isn’t a finished app file. Try downloading it again."
    }

    // ---- where new versions come from ----

    const val REPO = "SamiSalah221/zawiya"
    const val HOME = "https://github.com/$REPO"
    /** Sends anyone who asks to the newest version's page, whose address ends in its number. */
    const val LATEST = "$HOME/releases/latest"
    fun file(tag: String) = "$HOME/releases/download/$tag/Zawiya.apk"
    fun news(tag: String) = "$HOME/releases/download/$tag/whats-new.txt"

    /** "v0.4.1" out of the address of its page. Null when there's no version there. */
    fun tag(page: String?): String? = page?.let { Regex("/releases/tag/(v?[0-9]+(?:\\.[0-9]+)*)$").find(it)?.groupValues?.get(1) }

    /** Whether [tag] is a later version than [mine]. */
    fun later(tag: String, mine: String): Boolean {
        fun parts(v: String) = v.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(tag); val b = parts(mine)
        for (i in 0 until maxOf(a.size, b.size)) { val d = (a.getOrNull(i) ?: 0) - (b.getOrNull(i) ?: 0); if (d != 0) return d > 0 }
        return false
    }
}

/** What strict mode keeps him out of: the pages that could switch Zawiya off, and nothing else. */
object StrictPages {
    const val SETTINGS = "com.android.settings"
    val INSTALLERS = setOf("com.google.android.packageinstaller", "com.android.packageinstaller")
    val PROMPTS = setOf("com.google.android.permissioncontroller", "com.android.permissioncontroller")
    val ALL = INSTALLERS + PROMPTS + SETTINGS + "com.google.android.settings.intelligence"
    private val REMOVE = listOf("uninstall", "إلغاء التثبيت", "إلغاء تثبيت")
    private val STOP = REMOVE + listOf("force stop", "فرض الإيقاف", "إيقاف إجباري")

    /**
     * [names] is everything Zawiya is called on this phone, [service] the lock's own name in Accessibility, and [sent] true for a
     * short while after Zawiya itself opened a page. Updating, and answering a question Zawiya asked, go through. Removing it never does.
     */
    fun leave(pkg: String, window: String, names: List<String>, service: String, sent: Boolean, shows: (String) -> Boolean): Boolean = when {
        pkg !in ALL || names.none(shows) -> false
        pkg in INSTALLERS -> "Uninstall" in window || REMOVE.any(shows)
        pkg in PROMPTS -> !sent && "GrantPermissions" !in window
        sent -> shows(service) || STOP.any(shows)
        else -> true
    }
}
