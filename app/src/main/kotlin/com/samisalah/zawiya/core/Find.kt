package com.samisalah.zawiya.core

import java.text.Normalizer
import java.util.Locale

/**
 * One thing the search can show. [name] and [about] are phrases, so whoever draws them looks them up. [words] are what people
 * type in English, with commas between. [room] is a page, or one of the old tab names where it has no page of its own.
 * [setting] is the name in Prefs of a switch that is safe to flip from the search. [hidden] is above the person's level.
 */
data class Hit(val id: String, val name: String, val about: String, val words: String, val door: Door, val room: String,
    val feature: String? = null, val setting: String? = null, val hidden: Boolean = false)

/** The search on the first screen: it reads what was typed, in the person's language and in English. */
object Find {
    val all: List<Hit> = buildList {
        fun pray(id: String, name: String, about: String, words: String, room: String, feature: String? = null, setting: String? = null) = add(Hit(id, name, about, words, Door.PRAY, room, feature, setting))
        fun day(id: String, name: String, about: String, words: String, room: String, feature: String? = null, setting: String? = null) = add(Hit(id, name, about, words, Door.DAY, room, feature, setting))
        fun phone(id: String, name: String, about: String, words: String, room: String, feature: String? = null, setting: String? = null) = add(Hit(id, name, about, words, Door.PHONE, room, feature, setting))

        pray("qibla", "Qibla", "Point the phone and turn", "compass,direction,kaaba,mecca,makkah,which,way", "qibla", "qibla")
        pray("times", "Prayer times", "All five, and your masjid’s iqamah", "salah,salat,namaz,when,time,today,fajr,dhuhr,asr,maghrib,isha", "times", "times")
        pray("iqamah", "Iqamah times", "Every masjid sets its own, and moves them through the year.", "jamaah,congregation,masjid,time,iqama", "iqamah", "masjid")
        pray("masjid", "Masjid and prayer times", "Add one, or change your main one", "your,mosque,location,address,jumuah", "masjid", "masjid")
        pray("wudu", "How to make wudu", "Washing before you pray", "wash,washing,ablution,water,clean,step", "guide wudu", "guide")
        pray("guide", "Walk me through a prayer", "Every motion and what to say", "learn,how,pray,new,beginner,convert,steps,guide", "guide pray", "guide")
        pray("learn", "Al-Fatihah and short surahs", "Learn them a line at a time, with the voice", "memorize,learn,recite,hear,listen,surah", "learn", "learn")
        pray("wuducheck", "Wudu check", "Asks now and then if you still have it", "wash,ablution,remind", "addons", "wudu", "wuduOn")
        pray("sunnah", "The sunnahs on your day", "The twelve rakat, Duha, witr and the last third", "extra,prayers,sunnah,nafl,rakat,voluntary,duha,witr", "addons", "sunnah", "sunnahOn")
        pray("prayers", "Prayers", "Fix how one was logged", "late,or,missed,forgot,wrong,log,fix,fajr,dhuhr,asr,maghrib,isha", "prayers", "log")
        pray("makeups", "Make ups", "Count down prayers you missed when you were younger", "qada,missed,late,years,owed,makeup,prayers,to,make,up", "makeups", "makeups", "makeUps")
        pray("rest", "Days without prayer", "For a period, or after birth", "period,menstruation,women,cycle,birth,nifas,hayd", "rest", "rest")
        pray("travel", "Travel", "Shorter prayers when you’re far from home", "qasr,trip,journey,shorten,join,combine,travelling", "day", "travel")
        pray("friday", "Friday extras", "Ghusl, al-Kahf and salawat", "jumuah,jummah,kahf,khutbah,salawat", "addons", "friday", "fridayOn")
        pray("after", "Adhkar after prayer", "Short words to say, with their source", "dhikr,tasbih,adhkar,subhanallah,count,beads,after,each", "adhkar", "after")
        pray("morning", "Morning adhkar", "From Fajr until the sun is up", "dhikr,morning,dua,protection", "adhkar morning", "adhkar")
        pray("evening", "Evening adhkar", "From Asr until after sunset", "dhikr,evening,dua,protection", "adhkar evening", "adhkar")
        pray("bedtime", "Before sleep", "A few minutes, then bed", "dhikr,night,dua,sleeping,bedtime", "adhkar sleep", "adhkar")
        pray("dhikr", "Dhikr through the day", "One short dhikr at a time, without a sound. Never near a prayer or during a class", "remind,tasbih", "dhikr", "dhikr", "momentsOn")
        pray("duas", "The dua list", "They come up between the adhan and the iqamah", "people,to,make,dua,for,list,names,pray,someone", "duas", "duas")
        pray("quran", "Quran", "Your place, and how many pages today", "my,khatmah,pages,read,bookmark,finish", "quran", "quran")
        pray("hifz", "What you carry", "Mark what you’ve memorized, and it comes around to revise", "memorized,hifz,murajaah,revise,juz,carry", "revise", "hifz")
        pray("hearts", "For how you feel", "Surahs to turn to when you’re anxious, grateful or stuck", "surahs,anxious,sad,worried,stress,depressed,angry,lonely,grateful,feeling", "hearts", "hearts")
        pray("library", "Library", "What your day is built on, in Arabic and English, with where each one is from.", "hadith,source,proof,why,evidence,read", "library", "library")
        pray("khutbah", "What stayed with you", "One line from each khutbah, back again midweek", "friday,khutbah,note,lesson", "khutbah", "khutbah")

        day("tasks", "Today’s tasks", "Fit around prayer", "todo,task,list,homework,work", "today", "tasks")
        day("add", "Add something", "Goes in the first space that fits", "new,task,todo,remind,to,do", "today", "tasks")
        day("calendars", "Calendars", "Classes, meetings and deadlines, from your phone or any calendar link", "classes,class,school,google,outlook,canvas,event,meeting,schedule", "calendars", "calendars")
        day("semester", "Check my semester", "Where classes meet the prayers, before they do", "class,school,term,conflict,timetable", "semester", "semester")
        day("focus", "Work on one thing", "Closes the phone while you do it", "focus,timer,pomodoro,study,concentrate", "today", "focus")
        day("lockins", "Lock-ins", "The gym, or anywhere you promised to be", "places,gym,place,go,lock-in,visit", "lock-ins", "lockins")
        day("habits", "Habits", "Small and steady. Missing a day resets nothing.", "streak,daily,routine,goal", "habits", "habits")
        day("sleep", "Sleep", "Bedtime is counted back from getting up for Fajr.", "waking,bed,alarm,wake,night,hours", "day", "sleep")
        day("lookback", "Look back", "A line or two is plenty", "journal,diary,reflect,write,on,the,day", "back", "lookback")
        day("nights", "Last two weeks", "What you kept, day by day", "history,stats,progress,nights,report", "nights", "nights")

        phone("closes", "How the phone closes", "Closed until you’ve prayed", "when,lock,block,close,open,gentle", "closes", "lock")
        phone("apps", "Your apps", "Say which app is which, and those stay open when the phone is closed.", "stay,open,allow,uber,ride,medical,emergency,exception,which", "apps", "tools")
        phone("reels", "Reels and Shorts", "Closes them inside Instagram, YouTube, Facebook and TikTok’s site. The rest of those apps still work", "close,stop,instagram,tiktok,youtube,scrolling,facebook,addicted", "closed", "closed", "reelsOff")
        phone("sites", "Sites", "Closed in your browser, by the address bar.", "close,a,website,block,site,web,url", "closed", "closed")
        phone("gaze", "Lowering the gaze", "Closes adult sites. Turning it off takes a while", "porn,adult,haram,block,filter", "closed", "closed")
        phone("ask", "Apps it asks about", "Scrolling apps ask what you’re doing there. Texting apps ask who it’s with. Both close with the phone.", "ask,before,i,scroll,instagram,tiktok,twitter,scrolling,texting,whatsapp", "ask", "ask", "askOn")
        phone("report", "Phone today", "Where today went", "time,on,my,screen,usage,scrolling,hours,report", "phone", "report")
        phone("strict", "Strict mode", "Keeps you from switching Zawiya off", "uninstall,force,disable,cheat", "strict", "strict")
        phone("exit", "Emergency exit", "How to open a closed phone", "help,urgent,unlock,stuck,open", "closes", "exit")
        pray("stand", "Prayer stand", "A real one, or any spot where you put your phone down to pray", "nfc,tag,holder,3d,print", "stand", "stand")
        pray("adhan", "Adhan and reminders", "Its sound, and a word before iqamah", "sound,volume,azan,athan,loud,louder,quiet,silent,vibrate,voice", "adhan", "adhan")
        pray("before", "Before iqamah", "A quiet word before you need to leave", "reminder,remind,notification,alert,early", "adhan", "adhan")
        phone("reading", "Reading size", "How large the Arabic and its meaning are", "text,big,bigger,font,large,small,see,eyes,letters", "reading", "reading")
        phone("spell", "How to say it", "The Arabic written in your own letters, under it", "spelling,transliteration,pronounce,read,arabic", "reading", "spelling", "spellOn")
        phone("language", "Language", "English, Arabic, Turkish, Spanish, Urdu, Farsi", "arabic,urdu,turkish,spanish,farsi,persian,english", "language", "language")
        phone("level", "Level", "New, the five, with sunnah, or the full day", "how,much,zawiya,shows,simple,less,more,too,overwhelming,hide,beginner", "level")
        pray("method", "How times are worked out", "The method, and a later Asr", "calculation,isna,mwl,hanafi,egypt,method,angle,asr", "times", "times")
        pray("hijri", "Hijri date", "A moon sighting near you can be a day off.", "islamic,calendar,moon,rajab,ramadan", "masjid", "times")
        pray("ramadan", "Ramadan days", "Suhoor, iftar and Taraweeh, by the Hijri date", "fasting,iftar,suhoor,taraweeh,fast", "addons", "ramadan", "ramadanOn")
        phone("data", "Save a copy", "Save a copy, bring one back, send a day out", "backup,restore,export,transfer,data,move", "data", "data")
        phone("updates", "Updates", "A newer version, and putting it in", "version,new,upgrade,update", "updates", "updates")
        pray("lights", "Lights", "They change as a prayer’s time runs out", "smart,home,assistant,lamp,at", "lights", "lights")
        phone("suggest", "Suggestions", "An idea, a problem, or your masjid’s times", "send,idea,problem,feedback,bug,broken,contact,help,suggestion", "suggest", "feedback")
        phone("about", "About Zawiya", "Free, open, and what it can see", "privacy,who,made,license,data", "about", "about")
    }

    /** A language's words, one thing a line: the id, then what people would type. Lines that start with "#" are notes. */
    fun parse(file: String): Map<String, String> = file.removePrefix("\uFEFF").lineSequence().map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }.associate { it.substringBefore(' ') to it.substringAfter(' ', "").trim() }

    // words that say nothing about what is wanted
    private val FILLER = ("how,do,i,the,my,make,to,a,an,for,is,can,in,of,on,it,me,what,when,turn,off,mode,with,and,want," +
        "كيف,على,من,في,أن,انا,أريد,هل,nasıl,için,bir,ve,como,el,la,los,las,de,del,en,mi,y,un,una,کیسے,میں,کا,کی,کو,سے,ہے,کریں,چطور,چگونه,را,از,به,در,من,کنم").split(',').map(::plain).toSet()

    /** One way of writing everything: no capitals, no marks, and the letters that different keyboards give for the same one. */
    fun plain(s: String): String {
        val d = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        val b = StringBuilder(d.length)
        for (ch in d) when {
            // marks, tashkil and the hamza that splits off أ and إ and آ
            Character.getType(ch) == Character.NON_SPACING_MARK.toInt() || ch == '’' || ch == '\'' || ch == 'ـ' -> Unit
            ch == 'ٱ' -> b.append('ا')
            ch == 'ة' || ch == 'ہ' || ch == 'ۃ' -> b.append('ه')
            ch == 'ى' || ch == 'ی' || ch == 'ے' -> b.append('ي')
            ch == 'ک' -> b.append('ك')
            ch == 'ı' -> b.append('i')
            ch.isLetterOrDigit() -> b.append(ch)
            else -> b.append(' ')
        }
        return b.toString()
    }

    private fun split(s: String): List<String> = plain(s).split(' ').filter { it.isNotEmpty() }.map {
        // "the adhan" is one word in Arabic
        if (it.length > 3 && it.startsWith("ال")) it.substring(2) else it
    }

    private fun same(a: String, b: String) = a == b || a == b + "s" || b == a + "s" || a == b + "es" || b == a + "es"

    /** One letter wrong, missing, extra, or two swapped. Only for words long enough that it can't be another word by luck. */
    private fun near(a: String, b: String): Boolean {
        if (a.length < 5 || b.length < 4 || Math.abs(a.length - b.length) > 1) return false
        var i = 0; while (i < a.length && i < b.length && a[i] == b[i]) i++
        if (a.length == b.length) return i >= a.length - 1 || a.substring(i + 1) == b.substring(i + 1) ||
            (a[i] == b[i + 1] && a[i + 1] == b[i] && a.substring(i + 2) == b.substring(i + 2))
        val long = if (a.length > b.length) a else b; val short = if (a.length > b.length) b else a
        return long.substring(i + 1) == short.substring(i)
    }

    private class Entry(val name: List<String>, val words: List<String>, val about: List<String>)

    /** How well one typed word fits: the name first, then the other words, then the plain ones. A whole word beats part of one. */
    private fun score(w: String, e: Entry): Int = when {
        e.name.any { same(it, w) } -> 90
        e.words.any { same(it, w) } -> 80
        e.name.firstOrNull()?.startsWith(w) == true -> 70
        w.length > 1 && e.name.any { it.startsWith(w) } -> 60
        w.length > 2 && e.words.any { it.startsWith(w) } -> 50
        e.name.any { near(w, it) } -> 45
        e.words.any { near(w, it) } -> 40
        e.about.any { same(it, w) } -> 30
        w.length > 2 && e.about.any { it.startsWith(w) } -> 20
        else -> 0
    }

    /**
     * What fits what was typed, best first. [shown] is Levels.shown for this person. [words] is the file for their language,
     * from parse(), and empty in English. What their level hides is still found, and says so.
     */
    fun find(typed: String, shown: Set<String>, words: Map<String, String> = emptyMap()): List<Hit> {
        val every = split(typed)
        val asked = every.filter { it !in FILLER }.ifEmpty { every }
        if (asked.isEmpty()) return emptyList()
        val whole = every.joinToString(" ")
        val scored = all.map { h ->
            val name = split(h.name); val mine = split(t(h.name))
            val e = Entry(mine + name, split(h.words.replace(',', ' ')) + split(words[h.id].orEmpty()), split(h.about) + split(t(h.about)))
            var found = 0; var sum = 0
            // the first word of either name is a start
            for (w in asked) { val v = maxOf(score(w, e), if (name.firstOrNull()?.startsWith(w) == true) 70 else 0); if (v > 0) found++; sum += v }
            // typed from the start of the name, as whole words
            if (listOf(name, mine).any { (it.joinToString(" ") + " ").startsWith("$whole ") }) sum += 100
            Triple(h, found, sum)
        }
        // everything typed, if anything has all of it
        val full = scored.filter { it.second == asked.size }
        return full.ifEmpty { scored.filter { it.second > 0 } }.sortedByDescending { it.third }
            .map { val h = it.first; h.copy(hidden = h.feature != null && h.feature !in shown) }
    }

    /** When nothing fits: the line that offers it as a task, or nothing for an empty box. */
    fun asTask(typed: String): String? = typed.trim().takeIf { it.isNotEmpty() }?.let { t("Add “{0}” as a task").replace("{0}", it) }
}
