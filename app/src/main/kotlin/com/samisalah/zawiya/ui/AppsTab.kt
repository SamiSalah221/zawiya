package com.samisalah.zawiya.ui

import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Updates

/** Everything Zawiya has to be told, as pictures in five groups, one on each prayer’s color, with Find on top. */
internal class AppsTab(private val a: MainActivity, private val pages: AppsPage) {
    private val ink: Ink get() = Night
    private val page get() = a.page

    fun draw(): Unit = with(a) {
        val p = App.prefs
        page.pad(0, 0, 0, dp(24))
        page.put(col {
            pad(dp(14), dp(14), dp(14), dp(14))
            put(title("Apps", ink, 29f).apply { pad(dp(4), 0, 0, 0) })
            put(row {
                background = box(WHITE, 0, 28); minimumHeight = dp(56); pad(dp(20), dp(8), dp(18), dp(8)); tag = "find"
                put(icon(R.drawable.ic_search, Hours.INK, 20), 0, dp(20), dp(20))
                put(label("Find anything", 16f, Hours.INK, MEDIUM), 14, 0, WRAP, 1f)
                isClickable = true; isFocusable = true; foreground = press(Hours.INK); contentDescription = t("Find anything")
                setOnClickListener { open("find") }
            }, 12)
        })

        fun card(name: String, id: String, quiet: String = "", pic: Pic = picFor(id), tag: String? = id, tap: () -> Unit = { open(id) }) = Card(name, pic, quiet, tag = tag, tap = tap)
        fun shown(f: String, c: () -> Card): Card? = if (p.shows(f)) c() else null

        val tools = Apps.Tool.entries.filter { it != Apps.Tool.ADHKAR }.map { tool ->
            Card(tool.label, picOf(tool), Apps.mine(a, tool)?.let { appName(a, it) } ?: "Tap to pick yours", tag = "tool-${tool.name.lowercase()}") { pages.which(tool) }
        }
        group(Hours.FAJR, "Open when the phone is closed", tools + listOfNotNull(
            card("Others that may open", "extras", if (p.extras.isEmpty()) "None" else p.extras.joinToString(t(", ")) { appName(a, it) }),
            shown("adhkar") { card("Adhkar", "apps", when (p.adhkar) { "own" -> "My own app"; "none" -> "Neither"; else -> "In Zawiya" }, Pic.BEADS) }))

        val calendars = p.links.count { it.on } + Calendars.phone(a).count { it.on }
        group(Hours.DHUHR, "What fills your day", listOfNotNull(
            shown("calendars") { card("Calendars", "calendars", if (calendars == 0) "None yet" else t("{0} on your day", Reports.plural(calendars, "calendar"))) },
            shown(if (p.shows("unload")) "unload" else "tasks") { card(if (p.unloadAt == 0L) "Bring in tasks" else "Tasks from Unload", "tasks", if (p.unloadAt == 0L) "" else t("Last {0}", pages.dayAnd(p.unloadAt)), tag = null) { fromUnload() } },
            shown("tasks") { card("Clean out", "clean") },
            shown("lockins") { card("Lock-ins", "lock-ins", p.lockIns.joinToString(t(", ")) { it.title }) },
            card("Your day", "day"),
            shown("learned") { card("What it learned", "learned") }))

        group(Hours.ASR, "Prayer", listOf(
            card("Masjid and prayer times", "masjid", p.masajid.firstOrNull()?.name ?: "No masjid saved yet"),
            card("Prayer times", "times"),
            card("Adhan and reminders", "adhan"),
            card("Days without prayer", "rest", if (Engine.resting) "On now" else ""),
            card("Test the adhan and the lock", "try")))

        group(Hours.MAGHRIB, "Your phone", listOfNotNull(
            shown("ask") { card("Apps it asks about", "ask", if (!p.askOn) "Off" else t("{0} for scrolling, {1} for texting", p.feeds.count(::installed), p.chats.count(::installed))) },
            shown("closed") { card("What stays closed", "closed", listOfNotNull(if (p.reelsOff) "Reels and Shorts" else null, if (p.sites.isEmpty()) null else Reports.plural(p.sites.size, "site"), if (p.gazeOn) "lowering your gaze" else null).joinToString(t(", ")) { tr(it) }.ifEmpty { "Nothing extra yet" }) },
            card("How it closes", "closes", ClosesPage(a).now()),
            shown("strict") { card("Strict mode", "strict", if (p.strict) "On" else "Off") }))

        val left = todo().size
        group(Hours.ISHA, "Zawiya itself", listOf(
            card("Level", "level", levels.now()),
            card("Language", "language", App.app.picked?.label ?: "The same as your phone"),
            card("Reading size", "reading"),
            card("Your data", "data"),
            card("Updates", "updates", Updates.ready(a)?.let { t("{0} is ready", it.name) } ?: t("You have {0}", version())),
            card("Add-ons", "addons"),
            card(if (left == 0) "Set up" else "Finish setting up", "setup", if (left == 0) "All done." else t("{0} left", Reports.plural(left, "thing"))),
            card("Suggestions", "suggest"),
            card("About Zawiya", "about")))

        a.levels.inset { a.levels.moreRow() }
        page.put(small(t("Zawiya {0}. Nothing about you leaves this phone, except to what you connect yourself.", version()), ink).apply { pad(dp(18), 0, dp(18), 0) }, 22)
    }

    private fun installed(p: String) = try { a.packageManager.getApplicationInfo(p, 0); true } catch (e: Exception) { false }

    private fun group(h: Hour, name: String, list: List<Card>) {
        if (list.isEmpty()) return
        page.put(a.col {
            setBackgroundColor(h.band); pad(a.dp(14), a.dp(12), a.dp(14), a.dp(16))
            put(a.label(name, 19f, h.onBand, BOLD) { isAccessibilityHeading = true; pad(a.dp(4), 0, 0, 0) })
            cards(a.across(list, 3, a.resources.displayMetrics.widthPixels - a.dp(28)), list, 10)
        })
    }
}
