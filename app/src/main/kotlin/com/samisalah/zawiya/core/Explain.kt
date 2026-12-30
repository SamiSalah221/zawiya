package com.samisalah.zawiya.core

/** What a part of Zawiya says the first time it's turned on: what it does, what it touches, and what happens next. */
data class Explain(val what: String, val next: String, val touches: String = "")

object Explains {
    private const val NOTES = "It uses notifications."
    private const val ACCESS = "It uses Accessibility."
    private const val ALWAYS = "It uses your location all the time."
    private const val SUNNAH = "These go beside the five prayers, and they’re not one of the five."

    private val all: Map<String, Explain> = buildMap {
        fun add(id: String, what: String, next: String, touches: String = "") { put(id, Explain(what, next, touches)) }

        add("times", "Shows the five prayers and when each one starts.", "Tap one if you prayed it and forgot to say.", "It uses your location or your city.")
        add("masjid", "Opens your phone when you get to your masjid.", "Save your masjid once.", ALWAYS)
        add("travel", "Shows the travel way of praying when you’re far from home.", "Scholars differ on parts of it, so ask yours.", "It uses your location.")
        add("lock", "Choose how firm Zawiya is at prayer time.", "Your choice starts with the next prayer.", ACCESS)
        add("calls", "Calls stay open when your phone is closed.", "Answer them as you always do.")
        add("exit", "Your way out, at the bottom of the closed screen.", "The wait grows each time in a day.")
        add("log", "Keeps which prayers you prayed.", "It stays on your phone.")
        add("try", "Closes your phone for 10 seconds, so you see what it does.", "It opens by itself, and nothing counts.", ACCESS)
        add("tools", "Says which app is your Quran, maps and clock, so those stay open.", "Pick each one once.")
        add("extras", "Apps that open even while your phone is closed.", "Keep the list short.")
        add("rest", "For days you don’t pray. Turn it on, then switch on “I’m not praying these days”.", "Turn it off when you pray again.")
        add("adhan", "Tells you when each prayer starts.", "It uses your phone’s usual sound until you pick an adhan.", NOTES)
        add("setup", "Lists what Zawiya still needs from your phone.", "Do them one at a time.")
        add("language", "Choose what’s easy to read.", "The whole app changes.")
        add("reading", "Makes the Arabic and its meaning larger.", "It changes right away.")
        add("updates", "Gets new versions of Zawiya.", "Allow it once, and later ones go in alone.", "It uses the internet.")
        add("data", "Saves everything to a file, for a new phone.", "Pick where it goes, and keep it private.")
        add("about", "What Zawiya is, and what it can see.", "Read it any time.")
        add("feedback", "Send an idea or a problem.", "It opens in your browser.")

        add("day", "Puts your prayers and your day on one page.", "It opens when you open Zawiya.")
        add("qibla", "Points toward the Kaaba.", "Lay your phone flat and turn until the Kaaba is at the top.", "It uses the compass.")

        add("strict", "Makes Zawiya hard to switch off in a weak moment.", "Asking to turn it off takes 24 hours.", ACCESS)
        add("closed", "Keeps Reels, Shorts and sites you pick closed all day.", "It backs you out when you open one.", ACCESS)
        add("lockins", "Closes your phone until you reach a place you promised to be.", "Save a place and pick the days.", ALWAYS)
        add("focus", "Closes your phone while you work on one thing.", "Calls and prayer still come first.", ACCESS)
        add("widgets", "Shows the next prayer on your home screen.", "Hold your home screen, tap Widgets, and find Zawiya.")
        add("atmasjid", "Shows the duas and the time to iqamah at your masjid, and can silence your phone there.", "It shows the next time you arrive.", "It can use Do Not Disturb.")
        add("stand", "Your phone goes dark and quiet while you set it down to pray.", "Pick it up and it asks if you prayed.", "It uses motion, and a sticker if you have one.")
        add("lights", "Changes your lights as a prayer’s time runs out.", "Connect it to your Home Assistant.", "It uses the internet.")
        add("makeups", "Counts down old prayers you missed, to pay them back slowly.", "Put in an honest guess, and tick one whenever you pray it.")
        add("wudu", "Asks now and then if you still have wudu.", "Tap yes or no on the alert.", NOTES)
        add("ramadan", "Shows suhoor, iftar and Taraweeh on your day in Ramadan.", "Check the times against your masjid.", NOTES)
        add("calendars", "Puts your classes and meetings on your day. Zawiya only reads them.", "Pick which calendars.", "It reads your calendar.")
        add("semester", "Checks a term’s classes against every prayer.", "See the weeks that are tight.", "It reads your calendar.")
        add("ask", "Asks what for when you open a scrolling or texting app.", "See the list and take any off.", ACCESS)
        add("report", "Shows where your phone time went. Only you can see it.", "It fills as you use your phone.", ACCESS)
        add("nights", "A star for each day, so you see yourself being steady.", "Today’s star starts with your next prayer.")

        add("spelling", "Writes the Arabic in your own letters, under it, so you can say it.", "You can turn it off under Reading size.")
        add("elsewhere", "For a masjid you haven’t saved. Zawiya takes your word and opens your phone.", "After you pray, it asks once if you want to save it.")

        add("guide", "Walks you through wudu and the prayer, one step at a time, with the words to say.", "Stand the phone in front of you and tap to go on. After a few times it asks if you’d like to see less.", "The screen stays on while it’s open.")
        add("learn", "Teaches al-Fatihah and ten short surahs, one line at a time, with a reciter’s voice.", "It shows your first line. Lines you learn come back on later days so they stay with you.", "It can download the recitation when you ask, and plays sound when you tap Listen.")
        add("adhkar", "Words to say after prayer, morning and night, with counters and where each is from.", "Tap a card to count.")
        add("after", "Brings up the adhkar once you’ve prayed.", "Tap Not now any time.", NOTES)
        add("dhikr", "One short dhikr now and then, with no sound.", "The first one comes in a few hours.", NOTES)
        add("duas", "Keeps the people you want to make dua for.", "Their names show between the adhan and the iqamah.")
        add("sunnah", SUNNAH, "Tick the ones you do.")
        add("s-fajr2", SUNNAH, "Tick them on your day when you pray them.")
        add("s-dhuhr", SUNNAH, "Tick them on your day when you pray them.")
        add("s-maghrib2", SUNNAH, "Tick them on your day when you pray them.")
        add("s-isha2", SUNNAH, "Tick them on your day when you pray them.")
        add("witr", SUNNAH, "Scholars differ on witr, so ask yours.")
        add("duha", SUNNAH, "It shows in the morning.")
        add("night", "A prayer of your own in the last part of the night. It isn’t one of the five.", "It shows on your day, with an alarm if you want one.")
        add("taraweeh", "The night prayer of Ramadan. It isn’t one of the five.", "It shows on your day in Ramadan.")
        add("fasting", "Marks the days of optional fasting.", "They show on your day, with an alarm if you want one.")
        add("friday", "Shows Friday’s extras, like ghusl, al-Kahf and salawat.", "They show on Fridays only.")
        add("habits", "Small daily things with dots, for steadiness.", "Pick one small thing and tick it when you do it.")
        add("quran", "Keeps your page, your pace and your finish date.", "Tell Zawiya your page.")
        add("hearts", "Surahs to turn to for how you feel.", "Tap the closest feeling.")
        add("library", "Shows where each thing in Zawiya comes from.", "Tap a topic.")
        add("khutbah", "Keeps one line from Friday’s khutbah, and brings it back once midweek.", "Write it after Friday prayer.", NOTES)

        add("tasks", "Fits the things you need to do between your prayers.", "Add one, and Zawiya finds a time clear of prayer.")
        add("unload", "Brings in the tasks you share from Unload.", "Share them to Zawiya.")
        add("open-time", "Offers a small good thing when you have free time.", "Saying not today is always fine.")
        add("sleep", "Counts bedtime back from Fajr.", "Say how long you sleep.", NOTES)
        add("nudges", "Tells you when to leave for class or start something.", "It comes as a notification.", NOTES)
        add("export", "Sends today’s plan to another calendar.", "Save the file and open it there.")
        add("hifz", "Brings around what you memorized, so you don’t lose it.", "Mark the parts you know.")
        add("khatmah", "Works out how much to read each day to finish by a date.", "Pick the date.")
        add("lookback", "One or two lines about your day, only on this phone.", "Write them tonight.")
        add("learned", "Times what you do, so your day gets honest.", "After five, your plan gets better.")
    }

    fun of(id: String): Explain? = all[id]
}
