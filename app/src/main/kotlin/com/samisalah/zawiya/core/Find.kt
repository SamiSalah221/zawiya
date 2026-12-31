package com.samisalah.zawiya.core

import java.text.Normalizer
import java.util.Locale

/**
 * One thing the search can show. [name] and [about] are phrases, so whoever draws them looks them up. [words] are what people
 * type in English, with commas between. [room] is a page, or one of the old tab names where it has no page of its own.
 * [setting] is the name in Prefs of a switch that is safe to flip from the search. [hidden] is above the person's level.
 * [also] are other names it answers to, mostly what its page is called at the top. [says] are whole things people type, with commas
 * between them and a plus for each space, and they go ahead of single words. With [alone], one of them shows this and nothing else.
 */
data class Hit(val id: String, val name: String, val about: String, val words: String, val door: Door, val room: String,
    val feature: String? = null, val setting: String? = null, val hidden: Boolean = false,
    val also: List<String> = emptyList(), val says: String = "", val alone: Boolean = false)

/** The search on the first screen: it reads what was typed, in the person's language and in English. */
object Find {
    val all: List<Hit> = buildList {
        fun pray(id: String, name: String, about: String, words: String, room: String, feature: String? = null, setting: String? = null, also: List<String> = emptyList(), says: String = "", alone: Boolean = false) = add(Hit(id, name, about, words, Door.PRAY, room, feature, setting, also = also, says = says, alone = alone))
        fun day(id: String, name: String, about: String, words: String, room: String, feature: String? = null, setting: String? = null, also: List<String> = emptyList(), says: String = "", alone: Boolean = false) = add(Hit(id, name, about, words, Door.DAY, room, feature, setting, also = also, says = says, alone = alone))
        fun phone(id: String, name: String, about: String, words: String, room: String, feature: String? = null, setting: String? = null, also: List<String> = emptyList(), says: String = "", alone: Boolean = false) = add(Hit(id, name, about, words, Door.PHONE, room, feature, setting, also = also, says = says, alone = alone))

        pray("qibla", "Qibla", "Point the phone and turn", "compass,direction,kaaba,mecca,makkah,which,way", "qibla", "qibla")
        pray("times", "Prayer times", "All five, and your masjid’s iqamah", "salah,salat,namaz,when,time,today,fajr,dhuhr,asr,maghrib,isha", "times", "times", says = "when+is,what+time")
        pray("iqamah", "Iqamah times", "Every masjid sets its own, and moves them through the year.", "jamaah,congregation,masjid,time,iqama", "iqamah", "masjid", also = listOf("Iqamah"))
        pray("masjid", "Masjid and prayer times", "Add one, or change your main one", "your,mosque,location,address,jumuah", "masjid", "masjid", also = listOf("Masjid and times"))
        pray("wudu", "How to make wudu", "Washing before you pray", "wash,washing,ablution,water,clean,step", "guide wudu", "guide", says = "wudu")
        pray("guide", "Walk me through a prayer", "Every motion and what to say", "learn,how,pray,new,beginner,convert,steps,guide", "guide pray", "guide", also = listOf("The prayer guide"), says = "how+do+i+pray,how+to+pray")
        pray("learn", "Al-Fatihah and short surahs", "Learn them a line at a time, with the voice", "memorize,learn,recite,hear,listen,surah", "learn", "learn")
        pray("wuducheck", "Wudu check", "Asks now and then if you still have it", "wash,ablution,remind", "addons", "wudu", "wuduOn")
        pray("sunnah", "The sunnahs on your day", "The twelve rakat, Duha, witr and the last third", "extra,prayers,sunnah,nafl,rakat,voluntary,duha,witr", "addons", "sunnah", "sunnahOn")
        pray("prayers", "Prayers", "Fix how one was logged", "late,or,missed,forgot,wrong,log,fix,fajr,dhuhr,asr,maghrib,isha", "prayers", "log", says = "i+missed")
        pray("makeups", "Make ups", "Count down prayers you missed when you were younger", "qada,missed,late,years,owed,makeup,prayers,to,make,up", "makeups", "makeups", "makeUps")
        pray("rest", "Days without prayer", "For a period, or after birth", "period,menstruation,women,cycle,birth,nifas,hayd", "rest", "rest", says = "on+my+period")
        pray("travel", "Travel", "Shorter prayers when you’re far from home", "qasr,trip,journey,shorten,join,combine,travelling", "day", "travel", says = "travelling,im+travelling")
        pray("friday", "Friday extras", "Ghusl, al-Kahf and salawat", "jumuah,jummah,kahf,khutbah,salawat", "addons", "friday", "fridayOn", says = "jumuah")
        pray("adhkar", "Adhkar", "Every set, with where each is from", "dhikr,remembrance,dua,all", "adhkar", "adhkar", says = "adhkar")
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

        day("tasks", "Today’s tasks", "Fit around prayer", "todo,task,list,homework,work", "whole", "tasks")
        day("add", "Add something", "Goes in the first space that fits", "new,task,todo,remind,to,do", "whole", "tasks")
        day("calendars", "Calendars", "Classes, meetings and deadlines, from your phone or any calendar link", "classes,class,school,google,outlook,canvas,event,meeting,schedule", "calendars", "calendars")
        day("semester", "Check my semester", "Where classes meet the prayers, before they do", "class,school,term,conflict,timetable", "semester", "semester", also = listOf("Your semester"))
        day("focus", "Work on one thing", "Closes the phone while you do it", "focus,timer,pomodoro,study,concentrate", "whole", "focus")
        day("lockins", "Lock-ins", "The gym, or anywhere you promised to be", "places,gym,place,go,lock-in,visit", "lock-ins", "lockins")
        day("habits", "Habits", "Small and steady. Missing a day resets nothing.", "streak,daily,routine,goal", "habits", "habits")
        day("sleep", "Sleep", "Bedtime is counted back from getting up for Fajr.", "waking,bed,alarm,wake,night,hours", "day", "sleep")
        day("lookback", "Look back", "A line or two is plenty", "journal,diary,reflect,write,on,the,day", "back", "lookback")
        day("nights", "Last two weeks", "What you kept, day by day", "history,stats,progress,nights,report", "nights", "nights", also = listOf("Nights"))

        phone("closes", "How the phone closes", "Closed until you’ve prayed, and how it opens", "when,lock,locked,block,close,open,unlock,gentle,stuck,urgent,emergency,exit", "closes", "lock", also = listOf("Emergency exit"), says = "locked+out,wont+open,cant+open,phone+locked,phone+is+locked,why+is+my+phone+locked,my+phone+is+stuck,emergency,emergency+exit,unlock,unlock+my+phone,unlock+the+phone,open+my+phone,phone+will+not+open,cant+unlock,wont+unlock,my+phone+back,let+me+in,into+my+phone,turn+off+the+lock", alone = true)
        phone("apps", "Your apps", "Say which app is which, and those stay open when the phone is closed.", "stay,open,allow,uber,ride,medical,exception,which", "apps", "tools")
        phone("reels", "Reels and Shorts", "Closes them inside Instagram, YouTube, Facebook and TikTok’s site. The rest of those apps still work", "close,stop,instagram,tiktok,youtube,scrolling,facebook,addicted", "closed", "closed", "reelsOff", says = "stop+instagram")
        phone("sites", "Sites", "Closed in your browser, by the address bar.", "close,a,website,block,site,web,url", "closed", "closed")
        phone("gaze", "Lowering the gaze", "Closes adult sites. Turning it off takes a while", "porn,adult,haram,block,filter", "closed", "closed")
        phone("ask", "Apps it asks about", "Scrolling apps ask what you’re doing there. Texting apps ask who it’s with. Both close with the phone.", "ask,before,i,scroll,instagram,tiktok,twitter,scrolling,texting,whatsapp", "ask", "ask", "askOn")
        phone("report", "Phone today", "Where today went", "time,on,my,screen,usage,scrolling,hours,report", "usage", "report")
        phone("strict", "Strict mode", "Keeps you from switching Zawiya off", "uninstall,force,disable,cheat", "strict", "strict", says = "delete+zawiya,delete+the+app,uninstall")
        pray("stand", "Prayer stand", "A real one, or any spot where you put your phone down to pray", "nfc,tag,holder,3d,print", "stand", "stand")
        pray("adhan", "Adhan and reminders", "Its sound, and a word before iqamah", "sound,volume,azan,athan,loud,louder,quiet,silent,vibrate,voice", "adhan", "adhan", says = "sound+at+night,off+the+sound")
        pray("before", "Before iqamah", "A quiet word before you need to leave", "reminder,remind,notification,alert,early", "adhan", "adhan")
        phone("reading", "Reading size", "How large the Arabic and its meaning are", "text,big,bigger,font,large,small,see,eyes,letters", "reading", "reading", says = "text+too+small")
        phone("spell", "How to say it", "The Arabic written in your own letters, under it", "spelling,transliteration,pronounce,read,arabic", "reading", "spelling", "spellOn")
        phone("language", "Language", "English, Arabic, Turkish, Spanish, Urdu, Farsi", "arabic,urdu,turkish,spanish,farsi,persian,english", "language", "language", says = "change+language")
        phone("level", "Level", "New, the five, with sunnah, or the full day", "how,much,zawiya,shows,simple,less,more,too,overwhelming,hide,beginner", "level", also = listOf("Pick what fits you", "That’s it"))
        pray("method", "How times are worked out", "The method, and a later Asr", "calculation,isna,mwl,hanafi,egypt,method,angle,asr", "times", "times")
        pray("hijri", "Hijri date", "A moon sighting near you can be a day off.", "islamic,calendar,moon,rajab,ramadan", "masjid", "times")
        pray("ramadan", "Ramadan days", "Suhoor, iftar and Taraweeh, by the Hijri date", "fasting,iftar,suhoor,taraweeh,fast", "addons", "ramadan", "ramadanOn")
        phone("data", "Save a copy", "Save a copy, bring one back, send a day out", "backup,restore,export,transfer,data,move", "data", "data", also = listOf("Your data"), says = "new+phone")
        phone("updates", "Updates", "A newer version, and putting it in", "version,new,upgrade,update", "updates", "updates")
        pray("lights", "Lights", "They change as a prayer’s time runs out", "smart,home,assistant,lamp,at", "lights", "lights")
        phone("suggest", "Suggestions", "An idea, a problem, or your masjid’s times", "send,idea,problem,feedback,bug,broken,contact,help,suggestion", "suggest", "feedback")
        phone("about", "About Zawiya", "Free, open, and what it can see", "privacy,who,made,license,data", "about", "about")
        pray("atmasjid", "At the masjid", "Quiet while you’re there, and what to count", "mosque,arrive,silent,khutbah,quiet", "at-masjid", "atmasjid", says = "at+the+masjid")
        pray("recited", "What he recited", "The surahs from a prayer at the masjid", "imam,recitation,surah,ayah,jamaah", "recited")
        pray("addons", "Add-ons", "Extras you can turn on or leave off", "addons,extra,extras,optional,features", "addons")
        pray("shelves", "Library shelves", "The Quran, surahs, hadith and what stayed with you", "books,shelf,read,learn", "shelves", also = listOf("Library"))
        pray("tree", "The tree", "Adhkar, dua and surahs for how you feel", "dhikr,dua,garden", "tree", "adhkar")
        pray("fountain", "Fountain", "Learn wudu and prayer", "learn,wudu,washing,start,beginner", "fountain")
        day("whole", "See the whole day", "Everything on today, hour by hour", "today,schedule,timeline,plan,all", "whole")
        day("yourday", "Your day", "Travel and sleep settings", "settings,day", "day", "day")
        day("clean", "Clean out", "Clear what looks finished or forgotten", "clear,old,stale,tidy,delete,done", "clean", says = "clean+out")
        day("learned", "What it learned", "How long things really take you", "pace,estimate,timing,numbers", "learned", "learned")
        phone("closed", "What stays closed", "All day, not only at prayer.", "blocked,blocking,closed", "closed", "closed")
        phone("extras", "Others that may open", "Apps that open even while the phone is closed", "allow,exception,add,app,whitelist", "extras", "extras")
        phone("try", "Test the adhan and the lock", "Try them before you need them", "trial,check,try,demo,see", "try", "try", says = "test+the+adhan,test+the+lock")
        phone("setup", "Set up", "What Zawiya still needs from your phone", "permissions,finish,install,start,missing", "setup", "setup", says = "set+up")
        phone("look", "Look", "With the sun, light or dark", "dark,light,night,theme,color,colour,black,white,bright", "reading", "reading", says = "dark+mode")
        phone("more", "More in Zawiya", "What’s out of the way for now", "hidden,missing,other,rest,turn", "more")
    }

    /** A language's words, one thing a line: the id, then what people would type. Lines that start with "#" are notes. */
    fun parse(file: String): Map<String, String> = file.removePrefix("\uFEFF").lineSequence().map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }.associate { it.substringBefore(' ') to it.substringAfter(' ', "").trim() }

    // words that say nothing about what is wanted
    private val FILLER = ("how,do,i,im,am,the,my,make,to,a,an,for,is,can,in,of,on,it,me,what,when,why,turn,off,mode,with,and,want,too," +
        "كيف,على,من,في,أن,انا,أريد,هل,nasıl,için,bir,ve,como,el,la,los,las,de,del,en,mi,y,un,una,کیسے,میں,کا,کی,کو,سے,ہے,کریں,چطور,چگونه,را,از,به,در,من,کنم").split(',').map(::plain).toSet()

    /** One way of writing everything: no capitals, no marks, and the letters that different keyboards give for the same one. */
    fun plain(s: String): String {
        val d = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        val b = StringBuilder(d.length)
        for (ch in d) when {
            // marks, tashkil and the hamza that splits off أ and إ and آ
            Character.getType(ch) == Character.NON_SPACING_MARK.toInt() || ch == '’' || ch == '\'' || ch == 'ـ' -> Unit
            // the zero width space, the non joiner and the marks of direction can't be seen, so they don't count
            Character.getType(ch) == Character.FORMAT.toInt() -> Unit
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

    /** A name or a list, with a word held together by a non joiner also taken apart, since people type it both ways. */
    private fun both(s: String): List<String> = if ('\u200C' in s) split(s) + split(s.replace('\u200C', ' ')) else split(s)

    /** The many Latin spellings of one word. The first is what the others are read as. */
    private val SPELLINGS: Map<String, List<String>> = listOf("wudu,wudhu,wuzu,wadu,ablution", "dhuhr,zuhr,thuhr,zohr,duhr,dhur", "salah,salat,namaz,solat",
        "quran,koran,quraan", "adhkar,azkar,athkar", "isha,esha,ishaa", "jumuah,jummah,juma,jumma,jumah")
        .map { it.split(',') }.flatMap { g -> g.map { it to g } }.toMap()
    private fun one(w: String) = SPELLINGS[w]?.first() ?: w

    /** Words people really type that are one letter from a word here and mean something else. They're never read as a slip. */
    private val REAL = "bank,banka,banco,بنك,بینک,بانک".split(',').map(::plain).toSet()

    private fun same(a: String, b: String) = a == b || a == b + "s" || b == a + "s" || a == b + "es" || b == a + "es"

    /** One letter wrong, missing, extra, or two swapped, in a word of four letters or more. */
    private fun near(a: String, b: String): Boolean {
        if (maxOf(a.length, b.length) < 4 || minOf(a.length, b.length) < 3 || Math.abs(a.length - b.length) > 1 || a in REAL) return false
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

    /** How many words the longest of its whole phrases has that was typed, or 0. A phrase of one word counts only by itself. */
    private fun said(h: Hit, words: Map<String, String>, every: List<String>, asked: List<String>): Int {
        val typed = every.map(::one); val joined = " ${typed.joinToString(" ")} "
        val phrases = h.says.replace('+', ' ').split(',') + words["${h.id}.say"].orEmpty().split(',', '،')
        return phrases.maxOf { phrase ->
            val p = split(phrase).map(::one)
            when {
                p.isEmpty() -> 0
                p.size == 1 -> if (asked.size == 1 && one(asked[0]) == p[0]) 1 else 0
                " ${p.joinToString(" ")} " in joined || p.joinToString("") == typed.joinToString("") -> p.size
                else -> 0
            }
        }
    }

    /** Whether this person's level leaves [h] out. The tree is there as soon as anything on it is. */
    fun hidden(h: Hit, shown: Set<String>): Boolean = if (h.room == "tree") Behind.tree.none { Doors.of(it)?.feature?.let { f -> f in shown } != false }
        else h.feature != null && h.feature !in shown

    private class Scored(val hit: Hit, val found: Int, val said: Int, val sum: Int)

    /**
     * What fits what was typed, best first. [shown] is Levels.shown for this person. [words] is the file for their language,
     * from parse(), and empty in English. What their level hides is still found, and says so.
     */
    fun find(typed: String, shown: Set<String>, words: Map<String, String> = emptyMap()): List<Hit> {
        val every = split(typed)
        val asked = every.filter { it !in FILLER }.ifEmpty { every }
        if (asked.isEmpty()) return emptyList()
        val whole = every.joinToString(" ", transform = ::one)
        val scored = all.map { h ->
            val name = split(h.name); val mine = split(t(h.name))
            val others = (listOf(h.name) + h.also).flatMap { listOf(it, t(it)) }
            val kept = both(h.words.replace(',', ' ')) + both(words[h.id].orEmpty()) + h.also.flatMap { both(it) + both(t(it)) }
            val e = Entry(mine + name, kept + (name + kept).flatMap { SPELLINGS[it].orEmpty() }, split(h.about) + split(t(h.about)))
            var found = 0; var sum = 0
            // the first word of either name is a start
            for (w in asked) { val v = maxOf(score(w, e), if (name.firstOrNull()?.startsWith(w) == true) 70 else 0); if (v > 0) found++; sum += v }
            // typed from the start of one of its names, as whole words, and better still all of it
            val names = others.map { split(it).joinToString(" ", transform = ::one) }
            if (names.any { "$it ".startsWith("$whole ") }) sum += 100
            if (whole in names) sum += 50
            Scored(h, found, said(h, words, every, asked), sum)
        }
        // something that must not be mistaken for anything else
        val only = scored.filter { it.hit.alone && it.said > 0 }
        val full = only.ifEmpty { scored.filter { it.found == asked.size || it.said > 0 } }
        return full.ifEmpty { scored.filter { it.found > 0 } }.sortedWith(compareByDescending<Scored> { it.said }.thenByDescending { it.sum })
            .map { it.hit.copy(hidden = hidden(it.hit, shown)) }
            // the best one stays first whatever it is, and after it comes what they already have
            .let { l -> l.take(1) + l.drop(1).sortedBy { it.hidden } }
    }

    /** What the empty box offers to try: the thing each leads to, and the English. Other languages have theirs in assets/find. */
    private val CHIPS = mapOf("guide" to "how+to+pray", "wudu" to "wudu", "qibla" to "qibla", "times" to "prayer+times", "language" to "language",
        "reading" to "bigger+text", "reels" to "stop+scrolling", "rest" to "period", "adhan" to "make+it+louder")

    /**
     * The things to try, as what's written on each and what it leads to. Someone new to Islam gets what a beginner would ask, and
     * nothing here leads to what their level leaves out. [words] is empty in English.
     */
    fun chips(level: Stage?, shown: Set<String>, words: Map<String, String> = emptyMap()): List<Pair<String, String>> {
        val ids = if (level == Stage.NEW) listOf("guide", "wudu", "qibla", "times", "language", "reading") else listOf("wudu", "qibla", "reading", "reels", "rest", "adhan")
        return ids.filter { id -> !hidden(all.first { it.id == id }, shown) }
            .mapNotNull { id -> (if (words.isEmpty()) CHIPS.getValue(id).replace('+', ' ') else words["$id.chip"])?.let { it to id } }
    }

    /** When nothing fits: the line that offers it as a task, or nothing for an empty box. */
    fun asTask(typed: String): String? = typed.trim().takeIf { it.isNotEmpty() }?.let { t("Add “{0}” as a task").replace("{0}", it) }
}
