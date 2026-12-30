package com.samisalah.zawiya.core

/*
 * PLEASE DO NOT REMOVE OR CHANGE THIS COPYRIGHT BLOCK
 * ====================================================================
 *
 * Tanzil Quran Text (Simple Plain, Version 1.1)
 * Copyright (C) 2007-2026 Tanzil Project
 * License: Creative Commons Attribution 3.0
 *
 * This copy of the Quran text is carefully produced, highly
 * verified and continuously monitored by a group of specialists
 * at Tanzil Project.
 *
 * TERMS OF USE:
 *
 * - Permission is granted to copy and distribute verbatim copies
 * of this text, but CHANGING IT IS NOT ALLOWED.
 *
 * - This Quran text can be used in any website or application,
 * provided that its source (Tanzil Project) is clearly indicated,
 * and a link is made to tanzil.net to enable users to keep
 * track of changes.
 *
 * - This copyright notice shall be included in all verbatim copies
 * of the text, and shall be reproduced appropriately in all files
 * derived from or containing substantial portion of this text.
 *
 * Please check updates at: http://tanzil.net/updates/
 *
 * ====================================================================
 */

/** One verse, as it is in the source, and what it means. */
class Verse(val surah: Int, val ayah: Int, val ar: String, val en: String) {
    val id: String get() = "$surah:$ayah"
}

class Surah(val n: Int, val name: String, val means: String, val why: String, val verses: List<Verse>)

/**
 * The surahs that can be learned here, in the order they are taught. Made by tools/learn.py, so change the script and not this file.
 * No scholar has read the meanings yet.
 */
object Surahs {
    private fun s1() = Surah(1, "Al-Fatihah", "The Opening",
        "No prayer without it (al-Bukhari 756). Learn this first.",
        listOf(
            Verse(1, 1, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                "In the name of Allah, the Most Merciful, the Giver of mercy."),
            Verse(1, 2, "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ",
                "All praise is for Allah, Lord of all worlds."),
            Verse(1, 3, "الرَّحْمَٰنِ الرَّحِيمِ",
                "The Most Merciful, the Giver of mercy."),
            Verse(1, 4, "مَالِكِ يَوْمِ الدِّينِ",
                "Master of the Day of Judgment."),
            Verse(1, 5, "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ",
                "You alone we worship, and You alone we ask for help."),
            Verse(1, 6, "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ",
                "Guide us on the straight path,"),
            Verse(1, 7, "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ",
                "the path of those You have blessed, not of those who earned anger, nor of those who went astray."),
        ))

    private fun s112() = Surah(112, "Al-Ikhlas", "Purity of faith",
        "Four short lines with one rhyme. It says who Allah is, and it equals a third of the Quran (al-Bukhari 5013).",
        listOf(
            Verse(112, 1, "قُلْ هُوَ اللَّهُ أَحَدٌ",
                "Say: He is Allah, the One."),
            Verse(112, 2, "اللَّهُ الصَّمَدُ",
                "Allah, the One everything depends on."),
            Verse(112, 3, "لَمْ يَلِدْ وَلَمْ يُولَدْ",
                "He has no child and was not born."),
            Verse(112, 4, "وَلَمْ يَكُنْ لَهُ كُفُوًا أَحَدٌ",
                "And there is nothing equal to Him."),
        ))

    private fun s108() = Surah(108, "Al-Kawthar", "Abundance",
        "The shortest surah in the Quran, three lines.",
        listOf(
            Verse(108, 1, "إِنَّا أَعْطَيْنَاكَ الْكَوْثَرَ",
                "We have given you abundant good."),
            Verse(108, 2, "فَصَلِّ لِرَبِّكَ وَانْحَرْ",
                "So pray to your Lord and sacrifice."),
            Verse(108, 3, "إِنَّ شَانِئَكَ هُوَ الْأَبْتَرُ",
                "The one who hates you is the one cut off."),
        ))

    private fun s103() = Surah(103, "Al-Asr", "Time",
        "Three lines that sum up what a good life is.",
        listOf(
            Verse(103, 1, "وَالْعَصْرِ",
                "By time."),
            Verse(103, 2, "إِنَّ الْإِنْسَانَ لَفِي خُسْرٍ",
                "People are surely in loss,"),
            Verse(103, 3, "إِلَّا الَّذِينَ آمَنُوا وَعَمِلُوا الصَّالِحَاتِ وَتَوَاصَوْا بِالْحَقِّ وَتَوَاصَوْا بِالصَّبْرِ",
                "except those who believe, do good, and urge one another to truth and to patience."),
        ))

    private fun s110() = Surah(110, "An-Nasr", "Help",
        "Three lines, and it ends by asking forgiveness.",
        listOf(
            Verse(110, 1, "إِذَا جَاءَ نَصْرُ اللَّهِ وَالْفَتْحُ",
                "When Allah’s help comes, and the victory,"),
            Verse(110, 2, "وَرَأَيْتَ النَّاسَ يَدْخُلُونَ فِي دِينِ اللَّهِ أَفْوَاجًا",
                "and you see people entering Allah’s religion in crowds,"),
            Verse(110, 3, "فَسَبِّحْ بِحَمْدِ رَبِّكَ وَاسْتَغْفِرْهُ ۚ إِنَّهُ كَانَ تَوَّابًا",
                "then glorify your Lord with praise and ask His forgiveness. He always accepts those who turn back."),
        ))

    private fun s113() = Surah(113, "Al-Falaq", "Daybreak",
        "Also said after prayer (Abu Dawud 1523) and before sleep (al-Bukhari 5017), so it gets practiced daily.",
        listOf(
            Verse(113, 1, "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ",
                "Say: I seek refuge with the Lord of daybreak,"),
            Verse(113, 2, "مِنْ شَرِّ مَا خَلَقَ",
                "from the evil of what He created,"),
            Verse(113, 3, "وَمِنْ شَرِّ غَاسِقٍ إِذَا وَقَبَ",
                "from the evil of darkness when it settles,"),
            Verse(113, 4, "وَمِنْ شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ",
                "from the evil of those who blow on knots,"),
            Verse(113, 5, "وَمِنْ شَرِّ حَاسِدٍ إِذَا حَسَدَ",
                "and from the evil of an envier when he envies."),
        ))

    private fun s114() = Surah(114, "An-Nas", "People",
        "Pairs with al-Falaq and shares its rhythm.",
        listOf(
            Verse(114, 1, "قُلْ أَعُوذُ بِرَبِّ النَّاسِ",
                "Say: I seek refuge with the Lord of people,"),
            Verse(114, 2, "مَلِكِ النَّاسِ",
                "the King of people,"),
            Verse(114, 3, "إِلَٰهِ النَّاسِ",
                "the God of people,"),
            Verse(114, 4, "مِنْ شَرِّ الْوَسْوَاسِ الْخَنَّاسِ",
                "from the evil of the whisperer who slips away,"),
            Verse(114, 5, "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ",
                "who whispers into the hearts of people,"),
            Verse(114, 6, "مِنَ الْجِنَّةِ وَالنَّاسِ",
                "from among jinn and people."),
        ))

    private fun s106() = Surah(106, "Quraysh", "The tribe of Quraysh",
        "Four short lines about being fed and kept safe.",
        listOf(
            Verse(106, 1, "لِإِيلَافِ قُرَيْشٍ",
                "For the safety of Quraysh,"),
            Verse(106, 2, "إِيلَافِهِمْ رِحْلَةَ الشِّتَاءِ وَالصَّيْفِ",
                "their safety on the winter and summer journeys,"),
            Verse(106, 3, "فَلْيَعْبُدُوا رَبَّ هَٰذَا الْبَيْتِ",
                "let them worship the Lord of this House,"),
            Verse(106, 4, "الَّذِي أَطْعَمَهُمْ مِنْ جُوعٍ وَآمَنَهُمْ مِنْ خَوْفٍ",
                "who fed them against hunger and made them safe from fear."),
        ))

    private fun s105() = Surah(105, "Al-Fil", "The Elephant",
        "A story that is easy to picture, which helps memory.",
        listOf(
            Verse(105, 1, "أَلَمْ تَرَ كَيْفَ فَعَلَ رَبُّكَ بِأَصْحَابِ الْفِيلِ",
                "Have you not seen how your Lord dealt with the people of the elephant?"),
            Verse(105, 2, "أَلَمْ يَجْعَلْ كَيْدَهُمْ فِي تَضْلِيلٍ",
                "Did He not turn their plot to nothing?"),
            Verse(105, 3, "وَأَرْسَلَ عَلَيْهِمْ طَيْرًا أَبَابِيلَ",
                "He sent against them birds in flocks,"),
            Verse(105, 4, "تَرْمِيهِمْ بِحِجَارَةٍ مِنْ سِجِّيلٍ",
                "pelting them with stones of baked clay,"),
            Verse(105, 5, "فَجَعَلَهُمْ كَعَصْفٍ مَأْكُولٍ",
                "and made them like eaten straw."),
        ))

    private fun s107() = Surah(107, "Al-Ma’un", "Small kindnesses",
        "About caring for others and not praying only to be seen.",
        listOf(
            Verse(107, 1, "أَرَأَيْتَ الَّذِي يُكَذِّبُ بِالدِّينِ",
                "Have you seen the one who denies the Judgment?"),
            Verse(107, 2, "فَذَٰلِكَ الَّذِي يَدُعُّ الْيَتِيمَ",
                "That is the one who pushes the orphan away,"),
            Verse(107, 3, "وَلَا يَحُضُّ عَلَىٰ طَعَامِ الْمِسْكِينِ",
                "and does not urge the feeding of the poor."),
            Verse(107, 4, "فَوَيْلٌ لِلْمُصَلِّينَ",
                "So woe to those who pray"),
            Verse(107, 5, "الَّذِينَ هُمْ عَنْ صَلَاتِهِمْ سَاهُونَ",
                "but are heedless of their prayer,"),
            Verse(107, 6, "الَّذِينَ هُمْ يُرَاءُونَ",
                "those who do it to be seen,"),
            Verse(107, 7, "وَيَمْنَعُونَ الْمَاعُونَ",
                "and hold back small help."),
        ))

    private fun s109() = Surah(109, "Al-Kafirun", "Those who disbelieve",
        "Last, because its lines repeat with small changes and are easy to mix up.",
        listOf(
            Verse(109, 1, "قُلْ يَا أَيُّهَا الْكَافِرُونَ",
                "Say: You who disbelieve,"),
            Verse(109, 2, "لَا أَعْبُدُ مَا تَعْبُدُونَ",
                "I do not worship what you worship,"),
            Verse(109, 3, "وَلَا أَنْتُمْ عَابِدُونَ مَا أَعْبُدُ",
                "and you do not worship what I worship."),
            Verse(109, 4, "وَلَا أَنَا عَابِدٌ مَا عَبَدْتُمْ",
                "I will not worship what you have worshipped,"),
            Verse(109, 5, "وَلَا أَنْتُمْ عَابِدُونَ مَا أَعْبُدُ",
                "and you will not worship what I worship."),
            Verse(109, 6, "لَكُمْ دِينُكُمْ وَلِيَ دِينِ",
                "For you is your religion, and for me is mine."),
        ))

    val all: List<Surah> by lazy { listOf(s1(), s112(), s108(), s103(), s110(), s113(), s114(), s106(), s105(), s107(), s109()) }
    fun get(n: Int): Surah? = all.firstOrNull { it.n == n }
}
