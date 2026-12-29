package com.samisalah.zawiya.guard

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.telecom.TelecomManager
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.R
import com.samisalah.zawiya.ui.appName

/** Which of his apps is his Quran, maps, adhkar, clock and calls. These open even while the phone is closed. */
object Apps {
    enum class Tool(val id: String, val label: String, val icon: Int, val hints: List<String>) {
        QURAN("quran", "Quran", R.drawable.ic_quran, listOf("quran", "qur’an", "qur’an", "ayah", "tarteel", "mushaf", "khatmah", "قرآن", "القران", "مصحف", "آية")),
        MAPS("maps", "Maps", R.drawable.ic_maps, listOf("maps", "waze")),
        ADHKAR("adhkar", "Adhkar", R.drawable.ic_adhkar, listOf("adhkar", "azkar", "athkar", "dhikr", "zikr", "hisn", "أذكار", "اذكار", "حصن")),
        CLOCK("clock", "Clock", R.drawable.ic_clock, listOf("clock", "alarm", "الساعة")),
        CALLS("calls", "Calls", R.drawable.ic_calls, listOf("phone", "dialer"));
    }

    private var at = 0L
    private var all: List<Pair<String, String>> = emptyList()
    private var allow: Set<String> = emptySet()
    fun forget() { at = 0L }

    /** Every app with an icon, except scrolling and texting ones, so none of those can be let in as something else. */
    fun installed(c: Context): List<Pair<String, String>> {
        if (System.currentTimeMillis() - at > 5 * 60_000 || all.isEmpty()) {
            all = c.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName }.distinct().filter { it != c.packageName }.map { it to appName(c, it) }.sortedBy { it.second.lowercase() }
            at = System.currentTimeMillis(); allow = emptySet()
        }
        val no = App.prefs.feeds + App.prefs.chats
        return all.filter { it.first !in no }
    }

    private fun has(c: Context, pkg: String): Boolean = try { c.packageManager.getApplicationInfo(pkg, 0); true } catch (e: Exception) { false }

    private fun handles(c: Context, t: Tool): Set<String> {
        val i = when (t) {
            Tool.MAPS -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))
            Tool.CLOCK -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            Tool.CALLS -> Intent(Intent.ACTION_DIAL)
            else -> return emptySet()
        }
        return c.packageManager.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo.packageName }.toSet()
    }

    /** Likely ones first, for the question "which one is yours?". */
    fun candidates(c: Context, t: Tool): List<Pair<String, String>> {
        val can = handles(c, t)
        return installed(c).filter { (p, n) -> t.hints.any { it in n.lowercase() || it in p.lowercase() } || p in can }
            .sortedBy { (p, n) -> if (t.hints.any { it in n.lowercase() || it in p.lowercase() }) 0 else 1 }
    }

    /** The one he picked, or the only one there is. Null means ask him. */
    fun mine(c: Context, t: Tool): String? {
        val p = App.prefs.tool(t.id)
        if (p.isNotEmpty() && has(c, p)) return p
        if (t == Tool.CALLS) return runCatching { c.getSystemService(TelecomManager::class.java).defaultDialerPackage }.getOrNull()
        return candidates(c, t).singleOrNull()?.first
    }

    fun pick(t: Tool, pkg: String) { App.prefs.setTool(t.id, pkg); if (t == Tool.ADHKAR) App.prefs.adhkar = "own"; forget() }

    /** Tools on the closed screen. Adhkar is there only when he uses his own app. */
    fun dock(): List<Tool> = Tool.entries.filter { it != Tool.ADHKAR || App.prefs.adhkar == "own" }

    fun intent(c: Context, t: Tool, where: Spot? = null): Intent? {
        val pkg = mine(c, t)
        val to = where ?: App.prefs.masajid.firstOrNull()?.let { Spot("", it.name, it.lat, it.lng) }
        val i = when (t) {
            Tool.CALLS -> Intent(Intent.ACTION_DIAL).apply { if (pkg != null) setPackage(pkg) }
            Tool.CLOCK -> Intent(AlarmClock.ACTION_SHOW_ALARMS).apply { if (pkg != null) setPackage(pkg) }
            Tool.MAPS -> if (to == null) null else when (pkg) {
                "com.google.android.apps.maps" -> Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${to.lat},${to.lng}")).setPackage(pkg)
                "com.waze" -> Intent(Intent.ACTION_VIEW, Uri.parse("https://waze.com/ul?ll=${to.lat},${to.lng}&navigate=yes")).setPackage(pkg)
                null -> null
                else -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:${to.lat},${to.lng}?q=${to.lat},${to.lng}(${Uri.encode(to.name)})")).setPackage(pkg)
            }
            else -> null
        }
        if (i != null && c.packageManager.resolveActivity(i, 0) != null) return i
        return pkg?.let { c.packageManager.getLaunchIntentForPackage(it) }
    }

    /** Everything that may stay open during a lock. */
    fun allowed(c: Context): Set<String> {
        installed(c)
        if (allow.isEmpty()) allow = Tool.entries.mapNotNull { mine(c, it) }.toSet() + App.prefs.extras
        return allow - App.prefs.feeds - App.prefs.chats
    }
}
