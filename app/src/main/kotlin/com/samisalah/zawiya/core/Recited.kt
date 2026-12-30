package com.samisalah.zawiya.core

import java.time.DayOfWeek
import java.time.LocalDate

/** One report. [habit] is true when its own words say he used to do it, and false when it tells of a time he was heard or seen. A report about how long he recited names no [surahs]. */
class Told(val surahs: List<Int>, val verses: String, val habit: Boolean, val ar: String, val en: String, val cite: String, val grades: List<Pair<String, String>>)

/** One prayer or time. [said] is the answer in one plain sentence, and [brief] the same in a few words. */
class Recital(val id: String, val title: String, val said: String, val brief: String, val told: List<Told>, val length: List<Told>)

/**
 * What the Prophet ﷺ is reported to have recited. Made by tools/recited.py, which cuts the Arabic out of the hadith databases,
 * so change the script and not this file. Weak and disputed reports are left out. Everything here is still pending scholar review.
 */
object Recited {
    val names: Map<Int, String> = mapOf(2 to "Al-Baqarah", 3 to "Al Imran", 4 to "An-Nisa", 7 to "Al-A’raf", 17 to "Al-Isra", 23 to "Al-Mu’minun", 32 to "As-Sajdah", 39 to "Az-Zumar", 50 to "Qaf", 52 to "At-Tur", 54 to "Al-Qamar", 62 to "Al-Jumu’ah", 63 to "Al-Munafiqun", 76 to "Al-Insan", 77 to "Al-Mursalat", 81 to "At-Takwir", 85 to "Al-Buruj", 86 to "At-Tariq", 87 to "Al-A’la", 88 to "Al-Ghashiyah", 91 to "Ash-Shams", 92 to "Al-Layl", 95 to "At-Tin", 99 to "Az-Zalzalah", 109 to "Al-Kafirun", 112 to "Al-Ikhlas", 113 to "Al-Falaq", 114 to "An-Nas")

    private fun fajr() = Recital("fajr", "Fajr",
        "Nothing is fixed for Fajr. He recited different surahs.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(50), "", true,
            "إِنَّ النَّبِيَّ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي الْفَجْرِ بِ ﴿ق وَالْقُرْآنِ الْمَجِيدِ﴾",
            "The Prophet ﷺ used to recite Qaf, by the glorious Quran, in Fajr.",
            "Muslim 458, 457", listOf<Pair<String, String>>()), Told(listOf<Int>(81), "", false,
            "عَنْ عَمْرِو بْنِ حُرَيْثٍ، أَنَّهُ سَمِعَ النَّبِيَّ صلى الله عليه وسلم يَقْرَأُ فِي الْفَجْرِ ﴿وَاللَّيْلِ إِذَا عَسْعَسَ﴾",
            "Amr ibn Hurayth heard the Prophet ﷺ recite in Fajr: By the night as it departs.",
            "Muslim 456", listOf<Pair<String, String>>()), Told(listOf<Int>(99), "", false,
            "أَنَّ رَجُلاً، مِنْ جُهَيْنَةَ أَخْبَرَهُ أَنَّهُ سَمِعَ النَّبِيَّ صلى الله عليه وسلم يَقْرَأُ فِي الصُّبْحِ ﴿إِذَا زُلْزِلَتِ الأَرْضُ﴾ فِي الرَّكْعَتَيْنِ كِلْتَيْهِمَا فَلَا أَدْرِي أَنَسِيَ رَسُولُ اللَّهِ صلى الله عليه وسلم أَمْ قَرَأَ ذَلِكَ عَمْدًا",
            "A man of Juhaynah heard the Prophet ﷺ recite When the earth is shaken in both rakat of Fajr. He said: I do not know whether the Messenger of Allah ﷺ forgot, or did that on purpose.",
            "Abu Dawud 816", listOf<Pair<String, String>>("Al-Albani" to "Hasan, good", "Zubair Ali Zai" to "Its chain is hasan")), Told(listOf<Int>(113, 114), "", false,
            "عَنْ عُقْبَةَ بْنِ عَامِرٍ، أَنَّهُ سَأَلَ النَّبِيَّ صلى الله عليه وسلم عَنِ الْمُعَوِّذَتَيْنِ قَالَ عُقْبَةُ فَأَمَّنَا بِهِمَا رَسُولُ اللَّهِ صلى الله عليه وسلم فِي صَلَاةِ الْفَجْرِ",
            "Uqbah ibn Amir asked the Prophet ﷺ about the two surahs of refuge. Uqbah said: So the Messenger of Allah ﷺ led us with them in the Fajr prayer.",
            "Nasa’i 952", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Hasan, good")), Told(listOf<Int>(23), "", false,
            "عَنْ عَبْدِ اللَّهِ بْنِ السَّائِبِ، قَالَ صَلَّى لَنَا النَّبِيُّ صلى الله عليه وسلم الصُّبْحَ بِمَكَّةَ فَاسْتَفْتَحَ سُورَةَ الْمُؤْمِنِينَ حَتَّى جَاءَ ذِكْرُ مُوسَى وَهَارُونَ أَوْ ذِكْرُ عِيسَى - مُحَمَّدُ بْنُ عَبَّادٍ يَشُكُّ أَوِ اخْتَلَفُوا عَلَيْهِ - أَخَذَتِ النَّبِيَّ صلى الله عليه وسلم سَعْلَةٌ فَرَكَعَ",
            "Abdullah ibn as-Sa’ib said: The Prophet ﷺ led us in Fajr in Makkah. He began Surah al-Mu’minin, and when he reached the mention of Musa and Harun, or of Isa, a cough took him, so he bowed.",
            "Muslim 455", listOf<Pair<String, String>>())),
        listOf<Told>(Told(listOf<Int>(), "", true,
            "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي صَلَاةِ الْغَدَاةِ مِنَ السِّتِّينَ إِلَى الْمِائَةِ",
            "The Messenger of Allah ﷺ used to recite from sixty to a hundred verses in the Fajr prayer.",
            "Muslim 461, Bukhari 541", listOf<Pair<String, String>>()), Told(listOf<Int>(), "", true,
            "كَانَ النَّبِيُّ صلى الله عليه وسلم يَقْرَأُ فِي الرَّكْعَتَيْنِ الأُولَيَيْنِ مِنْ صَلَاةِ الظُّهْرِ بِفَاتِحَةِ الْكِتَابِ وَسُورَتَيْنِ، يُطَوِّلُ فِي الأُولَى، وَيُقَصِّرُ فِي الثَّانِيَةِ، وَيُسْمِعُ الآيَةَ أَحْيَانًا، وَكَانَ يَقْرَأُ فِي الْعَصْرِ بِفَاتِحَةِ الْكِتَابِ وَسُورَتَيْنِ، وَكَانَ يُطَوِّلُ فِي الأُولَى، وَكَانَ يُطَوِّلُ فِي الرَّكْعَةِ الأُولَى مِنْ صَلَاةِ الصُّبْحِ، وَيُقَصِّرُ فِي الثَّانِيَةِ",
            "In the first two rakat of Dhuhr the Prophet ﷺ used to recite al-Fatihah and two surahs, making the first rakah longer and the second shorter, and sometimes he let a verse be heard. In Asr he used to recite al-Fatihah and two surahs, and made the first rakah longer. He used to lengthen the first rakah of Fajr and shorten the second.",
            "Bukhari 759", listOf<Pair<String, String>>()), Told(listOf<Int>(), "", false,
            "عَنْ أَبِي هُرَيْرَةَ، قَالَ مَا صَلَّيْتُ وَرَاءَ أَحَدٍ أَشْبَهَ صَلَاةً بِرَسُولِ اللَّهِ صلى الله عليه وسلم مِنْ فُلَانٍ. فَصَلَّيْنَا وَرَاءَ ذَلِكَ الإِنْسَانِ وَكَانَ يُطِيلُ الأُولَيَيْنِ مِنَ الظُّهْرِ وَيُخَفِّفُ فِي الأُخْرَيَيْنِ وَيُخَفِّفُ فِي الْعَصْرِ وَيَقْرَأُ فِي الْمَغْرِبِ بِقِصَارِ الْمُفَصَّلِ وَيَقْرَأُ فِي الْعِشَاءِ بِالشَّمْسِ وَضُحَاهَا وَأَشْبَاهِهَا وَيَقْرَأُ فِي الصُّبْحِ بِسُورَتَيْنِ طَوِيلَتَيْنِ",
            "Abu Hurayrah said he never prayed behind anyone whose prayer was closer to that of the Messenger of Allah ﷺ than one man. That man made the first two rakat of Dhuhr long and the last two light, kept Asr light, recited the short surahs of the last part of the Quran in Maghrib, By the sun and its brightness and surahs like it in Isha, and two long surahs in Fajr.",
            "Nasa’i 983", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Hasan, good"))))

    private fun friday_fajr() = Recital("friday_fajr", "Fajr on Friday",
        "For Fajr on Friday, he used to recite these two.",
        "As-Sajdah and Al-Insan",
        listOf<Told>(Told(listOf<Int>(32, 76), "", true,
            "كَانَ النَّبِيُّ صلى الله عليه وسلم يَقْرَأُ فِي الْجُمُعَةِ فِي صَلَاةِ الْفَجْرِ ﴿الم * تَنْزِيلُ﴾ السَّجْدَةَ وَ﴿هَلْ أَتَى عَلَى الإِنْسَانِ﴾",
            "On Fridays, in the Fajr prayer, the Prophet ﷺ used to recite Alif Lam Mim, Tanzil, as-Sajdah, and Has there not come upon man.",
            "Bukhari 891, 1068, Muslim 879, 880", listOf<Pair<String, String>>())),
        listOf<Told>())

    private fun dhuhr() = Recital("dhuhr", "Dhuhr",
        "Nothing is fixed for Dhuhr. He recited different surahs.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(85, 86), "", true,
            "أَنَّ النَّبِيَّ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي الظُّهْرِ وَالْعَصْرِ بِالسَّمَاءِ ذَاتِ الْبُرُوجِ وَالسَّمَاءِ وَالطَّارِقِ وَنَحْوِهِمَا",
            "The Prophet ﷺ used to recite in Dhuhr and Asr By the sky with its great stars, and By the sky and the night comer, and surahs like them.",
            "Nasa’i 979, Abu Dawud 805, Tirmidhi 307", listOf<Pair<String, String>>("Al-Albani" to "Hasan sahih, good to authentic", "Zubair Ali Zai" to "Its chain is hasan")), Told(listOf<Int>(92), "", true,
            "كَانَ النَّبِيُّ صلى الله عليه وسلم يَقْرَأُ فِي الظُّهْرِ بِ ﴿اللَّيْلِ إِذَا يَغْشَى﴾ وَفِي الْعَصْرِ نَحْوَ ذَلِكَ وَفِي الصُّبْحِ أَطْوَلَ مِنْ ذَلِكَ",
            "The Prophet ﷺ used to recite in Dhuhr By the night as it covers, in Asr something like it, and in Fajr something longer.",
            "Muslim 459", listOf<Pair<String, String>>()), Told(listOf<Int>(87), "", true,
            "أَنَّ النَّبِيَّ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي الظُّهْرِ بِ ﴿سَبِّحِ اسْمَ رَبِّكَ الأَعْلَى﴾ وَفِي الصُّبْحِ بِأَطْوَلَ مِنْ ذَلِكَ",
            "The Prophet ﷺ used to recite in Dhuhr Glorify the name of your Lord, the Most High, and in Fajr something longer.",
            "Muslim 460", listOf<Pair<String, String>>())),
        listOf<Told>(Told(listOf<Int>(), "", true,
            "أَنَّ النَّبِيَّ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي صَلَاةِ الظُّهْرِ فِي الرَّكْعَتَيْنِ الأُولَيَيْنِ فِي كُلِّ رَكْعَةٍ قَدْرَ ثَلَاثِينَ آيَةً وَفِي الأُخْرَيَيْنِ قَدْرَ خَمْسَ عَشَرَةَ آيَةً أَوْ قَالَ نِصْفَ ذَلِكَ وَفِي الْعَصْرِ فِي الرَّكْعَتَيْنِ الأُولَيَيْنِ فِي كُلِّ رَكْعَةٍ قَدْرَ قِرَاءَةِ خَمْسَ عَشْرَةَ آيَةً وَفِي الأُخْرَيَيْنِ قَدْرَ نِصْفِ ذَلِكَ",
            "In each of the first two rakat of Dhuhr the Prophet ﷺ used to recite about thirty verses, and in the last two about fifteen. In each of the first two of Asr about fifteen verses, and in the last two half of that.",
            "Muslim 452", listOf<Pair<String, String>>()), Told(listOf<Int>(), "", true,
            "كَانَ النَّبِيُّ صلى الله عليه وسلم يَقْرَأُ فِي الرَّكْعَتَيْنِ الأُولَيَيْنِ مِنْ صَلَاةِ الظُّهْرِ بِفَاتِحَةِ الْكِتَابِ وَسُورَتَيْنِ، يُطَوِّلُ فِي الأُولَى، وَيُقَصِّرُ فِي الثَّانِيَةِ، وَيُسْمِعُ الآيَةَ أَحْيَانًا، وَكَانَ يَقْرَأُ فِي الْعَصْرِ بِفَاتِحَةِ الْكِتَابِ وَسُورَتَيْنِ، وَكَانَ يُطَوِّلُ فِي الأُولَى، وَكَانَ يُطَوِّلُ فِي الرَّكْعَةِ الأُولَى مِنْ صَلَاةِ الصُّبْحِ، وَيُقَصِّرُ فِي الثَّانِيَةِ",
            "In the first two rakat of Dhuhr the Prophet ﷺ used to recite al-Fatihah and two surahs, making the first rakah longer and the second shorter, and sometimes he let a verse be heard. In Asr he used to recite al-Fatihah and two surahs, and made the first rakah longer. He used to lengthen the first rakah of Fajr and shorten the second.",
            "Bukhari 759", listOf<Pair<String, String>>()), Told(listOf<Int>(), "", false,
            "عَنْ أَبِي هُرَيْرَةَ، قَالَ مَا صَلَّيْتُ وَرَاءَ أَحَدٍ أَشْبَهَ صَلَاةً بِرَسُولِ اللَّهِ صلى الله عليه وسلم مِنْ فُلَانٍ. فَصَلَّيْنَا وَرَاءَ ذَلِكَ الإِنْسَانِ وَكَانَ يُطِيلُ الأُولَيَيْنِ مِنَ الظُّهْرِ وَيُخَفِّفُ فِي الأُخْرَيَيْنِ وَيُخَفِّفُ فِي الْعَصْرِ وَيَقْرَأُ فِي الْمَغْرِبِ بِقِصَارِ الْمُفَصَّلِ وَيَقْرَأُ فِي الْعِشَاءِ بِالشَّمْسِ وَضُحَاهَا وَأَشْبَاهِهَا وَيَقْرَأُ فِي الصُّبْحِ بِسُورَتَيْنِ طَوِيلَتَيْنِ",
            "Abu Hurayrah said he never prayed behind anyone whose prayer was closer to that of the Messenger of Allah ﷺ than one man. That man made the first two rakat of Dhuhr long and the last two light, kept Asr light, recited the short surahs of the last part of the Quran in Maghrib, By the sun and its brightness and surahs like it in Isha, and two long surahs in Fajr.",
            "Nasa’i 983", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Hasan, good"))))

    private fun asr() = Recital("asr", "Asr",
        "Nothing is fixed for Asr. He recited different surahs.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(85, 86), "", true,
            "أَنَّ النَّبِيَّ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي الظُّهْرِ وَالْعَصْرِ بِالسَّمَاءِ ذَاتِ الْبُرُوجِ وَالسَّمَاءِ وَالطَّارِقِ وَنَحْوِهِمَا",
            "The Prophet ﷺ used to recite in Dhuhr and Asr By the sky with its great stars, and By the sky and the night comer, and surahs like them.",
            "Nasa’i 979, Abu Dawud 805, Tirmidhi 307", listOf<Pair<String, String>>("Al-Albani" to "Hasan sahih, good to authentic", "Zubair Ali Zai" to "Its chain is hasan"))),
        listOf<Told>(Told(listOf<Int>(), "", true,
            "أَنَّ النَّبِيَّ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي صَلَاةِ الظُّهْرِ فِي الرَّكْعَتَيْنِ الأُولَيَيْنِ فِي كُلِّ رَكْعَةٍ قَدْرَ ثَلَاثِينَ آيَةً وَفِي الأُخْرَيَيْنِ قَدْرَ خَمْسَ عَشَرَةَ آيَةً أَوْ قَالَ نِصْفَ ذَلِكَ وَفِي الْعَصْرِ فِي الرَّكْعَتَيْنِ الأُولَيَيْنِ فِي كُلِّ رَكْعَةٍ قَدْرَ قِرَاءَةِ خَمْسَ عَشْرَةَ آيَةً وَفِي الأُخْرَيَيْنِ قَدْرَ نِصْفِ ذَلِكَ",
            "In each of the first two rakat of Dhuhr the Prophet ﷺ used to recite about thirty verses, and in the last two about fifteen. In each of the first two of Asr about fifteen verses, and in the last two half of that.",
            "Muslim 452", listOf<Pair<String, String>>()), Told(listOf<Int>(), "", true,
            "كَانَ النَّبِيُّ صلى الله عليه وسلم يَقْرَأُ فِي الرَّكْعَتَيْنِ الأُولَيَيْنِ مِنْ صَلَاةِ الظُّهْرِ بِفَاتِحَةِ الْكِتَابِ وَسُورَتَيْنِ، يُطَوِّلُ فِي الأُولَى، وَيُقَصِّرُ فِي الثَّانِيَةِ، وَيُسْمِعُ الآيَةَ أَحْيَانًا، وَكَانَ يَقْرَأُ فِي الْعَصْرِ بِفَاتِحَةِ الْكِتَابِ وَسُورَتَيْنِ، وَكَانَ يُطَوِّلُ فِي الأُولَى، وَكَانَ يُطَوِّلُ فِي الرَّكْعَةِ الأُولَى مِنْ صَلَاةِ الصُّبْحِ، وَيُقَصِّرُ فِي الثَّانِيَةِ",
            "In the first two rakat of Dhuhr the Prophet ﷺ used to recite al-Fatihah and two surahs, making the first rakah longer and the second shorter, and sometimes he let a verse be heard. In Asr he used to recite al-Fatihah and two surahs, and made the first rakah longer. He used to lengthen the first rakah of Fajr and shorten the second.",
            "Bukhari 759", listOf<Pair<String, String>>()), Told(listOf<Int>(), "", false,
            "عَنْ أَبِي هُرَيْرَةَ، قَالَ مَا صَلَّيْتُ وَرَاءَ أَحَدٍ أَشْبَهَ صَلَاةً بِرَسُولِ اللَّهِ صلى الله عليه وسلم مِنْ فُلَانٍ. فَصَلَّيْنَا وَرَاءَ ذَلِكَ الإِنْسَانِ وَكَانَ يُطِيلُ الأُولَيَيْنِ مِنَ الظُّهْرِ وَيُخَفِّفُ فِي الأُخْرَيَيْنِ وَيُخَفِّفُ فِي الْعَصْرِ وَيَقْرَأُ فِي الْمَغْرِبِ بِقِصَارِ الْمُفَصَّلِ وَيَقْرَأُ فِي الْعِشَاءِ بِالشَّمْسِ وَضُحَاهَا وَأَشْبَاهِهَا وَيَقْرَأُ فِي الصُّبْحِ بِسُورَتَيْنِ طَوِيلَتَيْنِ",
            "Abu Hurayrah said he never prayed behind anyone whose prayer was closer to that of the Messenger of Allah ﷺ than one man. That man made the first two rakat of Dhuhr long and the last two light, kept Asr light, recited the short surahs of the last part of the Quran in Maghrib, By the sun and its brightness and surahs like it in Isha, and two long surahs in Fajr.",
            "Nasa’i 983", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Hasan, good"))))

    private fun maghrib() = Recital("maghrib", "Maghrib",
        "Nothing is fixed for Maghrib. He recited different surahs, some of them long.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(52), "", false,
            "عَنْ مُحَمَّدِ بْنِ جُبَيْرِ بْنِ مُطْعِمٍ، عَنْ أَبِيهِ، قَالَ سَمِعْتُ رَسُولَ اللَّهِ صلى الله عليه وسلم قَرَأَ فِي الْمَغْرِبِ بِالطُّورِ",
            "Jubayr ibn Mut’im said: I heard the Messenger of Allah ﷺ recite at-Tur in Maghrib.",
            "Bukhari 765, Muslim 463", listOf<Pair<String, String>>()), Told(listOf<Int>(77), "", false,
            "عَنِ ابْنِ عَبَّاسٍ رضي الله عنهما أَنَّهُ قَالَ إِنَّ أُمَّ الْفَضْلِ سَمِعَتْهُ وَهُوَ يَقْرَأُ ﴿وَالْمُرْسَلَاتِ عُرْفًا﴾ فَقَالَتْ يَا بُنَيَّ وَاللَّهِ لَقَدْ ذَكَّرْتَنِي بِقِرَاءَتِكَ هَذِهِ السُّورَةَ، إِنَّهَا لآخِرُ مَا سَمِعْتُ مِنْ رَسُولِ اللَّهِ صلى الله عليه وسلم يَقْرَأُ بِهَا فِي الْمَغْرِبِ",
            "Umm al-Fadl heard her son Ibn Abbas reciting al-Mursalat and said: My son, your reciting has reminded me of this surah. It was the last I heard the Messenger of Allah ﷺ recite in Maghrib.",
            "Bukhari 763, Muslim 462", listOf<Pair<String, String>>()), Told(listOf<Int>(7), "", false,
            "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم قَرَأَ فِي صَلَاةِ الْمَغْرِبِ بِسُورَةِ الأَعْرَافِ فَرَّقَهَا فِي رَكْعَتَيْنِ",
            "The Messenger of Allah ﷺ recited Surah al-A’raf in the Maghrib prayer, dividing it between two rakat.",
            "Nasa’i 991", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Its chain is sahih"))),
        listOf<Told>(Told(listOf<Int>(), "", false,
            "عَنْ مَرْوَانَ بْنِ الْحَكَمِ، قَالَ قَالَ لِي زَيْدُ بْنُ ثَابِتٍ مَا لَكَ تَقْرَأُ فِي الْمَغْرِبِ بِقِصَارٍ، وَقَدْ سَمِعْتُ النَّبِيَّ صلى الله عليه وسلم يَقْرَأُ بِطُولِ الطُّولَيَيْنِ",
            "Zayd ibn Thabit asked Marwan: Why do you recite short surahs in Maghrib, when I have heard the Prophet ﷺ recite the longer of the two long ones?",
            "Bukhari 764", listOf<Pair<String, String>>()), Told(listOf<Int>(), "", false,
            "عَنْ أَبِي هُرَيْرَةَ، قَالَ مَا صَلَّيْتُ وَرَاءَ أَحَدٍ أَشْبَهَ صَلَاةً بِرَسُولِ اللَّهِ صلى الله عليه وسلم مِنْ فُلَانٍ. فَصَلَّيْنَا وَرَاءَ ذَلِكَ الإِنْسَانِ وَكَانَ يُطِيلُ الأُولَيَيْنِ مِنَ الظُّهْرِ وَيُخَفِّفُ فِي الأُخْرَيَيْنِ وَيُخَفِّفُ فِي الْعَصْرِ وَيَقْرَأُ فِي الْمَغْرِبِ بِقِصَارِ الْمُفَصَّلِ وَيَقْرَأُ فِي الْعِشَاءِ بِالشَّمْسِ وَضُحَاهَا وَأَشْبَاهِهَا وَيَقْرَأُ فِي الصُّبْحِ بِسُورَتَيْنِ طَوِيلَتَيْنِ",
            "Abu Hurayrah said he never prayed behind anyone whose prayer was closer to that of the Messenger of Allah ﷺ than one man. That man made the first two rakat of Dhuhr long and the last two light, kept Asr light, recited the short surahs of the last part of the Quran in Maghrib, By the sun and its brightness and surahs like it in Isha, and two long surahs in Fajr.",
            "Nasa’i 983", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Hasan, good"))))

    private fun isha() = Recital("isha", "Isha",
        "Nothing is fixed for Isha. He recited different surahs.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(91), "", true,
            "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي صَلَاةِ الْعِشَاءِ الآخِرَةِ بِالشَّمْسِ وَضُحَاهَا وَأَشْبَاهِهَا مِنَ السُّوَرِ",
            "The Messenger of Allah ﷺ used to recite in the Isha prayer By the sun and its brightness, and surahs like it.",
            "Nasa’i 999, Tirmidhi 309", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Its chain is hasan")), Told(listOf<Int>(95), "", false,
            "سَمِعَ الْبَرَاءَ، رضي الله عنه قَالَ سَمِعْتُ النَّبِيَّ صلى الله عليه وسلم يَقْرَأُ ﴿وَالتِّينِ وَالزَّيْتُونِ﴾ فِي الْعِشَاءِ، وَمَا سَمِعْتُ أَحَدًا أَحْسَنَ صَوْتًا مِنْهُ أَوْ قِرَاءَةً",
            "Al-Bara said: I heard the Prophet ﷺ recite By the fig and the olive in Isha, and I never heard anyone with a finer voice or recitation than his.",
            "Bukhari 769, 767, Muslim 464", listOf<Pair<String, String>>())),
        listOf<Told>(Told(listOf<Int>(), "", false,
            "عَنْ أَبِي هُرَيْرَةَ، قَالَ مَا صَلَّيْتُ وَرَاءَ أَحَدٍ أَشْبَهَ صَلَاةً بِرَسُولِ اللَّهِ صلى الله عليه وسلم مِنْ فُلَانٍ. فَصَلَّيْنَا وَرَاءَ ذَلِكَ الإِنْسَانِ وَكَانَ يُطِيلُ الأُولَيَيْنِ مِنَ الظُّهْرِ وَيُخَفِّفُ فِي الأُخْرَيَيْنِ وَيُخَفِّفُ فِي الْعَصْرِ وَيَقْرَأُ فِي الْمَغْرِبِ بِقِصَارِ الْمُفَصَّلِ وَيَقْرَأُ فِي الْعِشَاءِ بِالشَّمْسِ وَضُحَاهَا وَأَشْبَاهِهَا وَيَقْرَأُ فِي الصُّبْحِ بِسُورَتَيْنِ طَوِيلَتَيْنِ",
            "Abu Hurayrah said he never prayed behind anyone whose prayer was closer to that of the Messenger of Allah ﷺ than one man. That man made the first two rakat of Dhuhr long and the last two light, kept Asr light, recited the short surahs of the last part of the Quran in Maghrib, By the sun and its brightness and surahs like it in Isha, and two long surahs in Fajr.",
            "Nasa’i 983", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Hasan, good"))))

    private fun jumuah() = Recital("jumuah", "Jumu’ah",
        "For Jumu’ah, he used to recite one of these pairs.",
        "He had pairs he used to recite",
        listOf<Told>(Told(listOf<Int>(62, 63), "", true,
            "أَنَّ النَّبِيَّ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي صَلَاةِ الْجُمُعَةِ سُورَةَ الْجُمُعَةِ وَالْمُنَافِقِينَ",
            "In the Jumu’ah prayer the Prophet ﷺ used to recite Surah al-Jumu’ah and al-Munafiqun.",
            "Muslim 879, 877", listOf<Pair<String, String>>()), Told(listOf<Int>(87, 88), "", true,
            "كَانَ رَسُولُ اللَّهِ صلى الله عليه وسلم يَقْرَأُ فِي صَلَاةِ الْجُمُعَةِ بِ ﴿سَبِّحِ اسْمَ رَبِّكَ الأَعْلَى﴾ وَ﴿هَلْ أَتَاكَ حَدِيثُ الْغَاشِيَةِ﴾",
            "The Messenger of Allah ﷺ used to recite in the Jumu’ah prayer: Glorify the name of your Lord, the Most High, and Has there come to you the story of the Overwhelming.",
            "Nasa’i 1422, Muslim 878, Abu Dawud 1125", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Its chain is sahih")), Told(listOf<Int>(62, 88), "", true,
            "كَتَبَ الضَّحَّاكُ بْنُ قَيْسٍ إِلَى النُّعْمَانِ بْنِ بَشِيرٍ يَسْأَلُهُ أَيَّ شَيْءٍ قَرَأَ رَسُولُ اللَّهِ صلى الله عليه وسلم يَوْمَ الْجُمُعَةِ سِوَى سُورَةِ الْجُمُعَةِ فَقَالَ كَانَ يَقْرَأُ ﴿هَلْ أَتَاكَ﴾",
            "An-Nu’man ibn Bashir was asked what the Messenger of Allah ﷺ recited on Friday besides Surah al-Jumu’ah. He said: He used to recite, Has there come to you.",
            "Muslim 878, Abu Dawud 1123", listOf<Pair<String, String>>())),
        listOf<Told>())

    private fun eid() = Recital("eid", "The Eid prayers",
        "At both Eids, he used to recite one of these pairs.",
        "He had pairs he used to recite",
        listOf<Told>(Told(listOf<Int>(50, 54), "", true,
            "أَنَّ عُمَرَ بْنَ الْخَطَّابِ، سَأَلَ أَبَا وَاقِدٍ اللَّيْثِيَّ مَا كَانَ يَقْرَأُ بِهِ رَسُولُ اللَّهِ صلى الله عليه وسلم فِي الأَضْحَى وَالْفِطْرِ فَقَالَ كَانَ يَقْرَأُ فِيهِمَا بِ ﴿ق وَالْقُرْآنِ الْمَجِيدِ﴾ وَ ﴿اقْتَرَبَتِ السَّاعَةُ وَانْشَقَّ الْقَمَرُ﴾",
            "Umar asked Abu Waqid what the Messenger of Allah ﷺ used to recite at al-Adha and al-Fitr. He said: He used to recite in them Qaf, by the glorious Quran, and The Hour has drawn near and the moon has split.",
            "Muslim 891, Tirmidhi 534", listOf<Pair<String, String>>()), Told(listOf<Int>(87, 88), "", true,
            "كَانَ رَسُولُ اللَّهِ صلى الله عليه وسلم يَقْرَأُ فِي الْعِيدَيْنِ وَفِي الْجُمُعَةِ بِ ﴿سَبِّحِ اسْمَ رَبِّكَ الأَعْلَى﴾ وَ ﴿هَلْ أَتَاكَ حَدِيثُ الْغَاشِيَةِ﴾",
            "The Messenger of Allah ﷺ used to recite at the two Eids and at Jumu’ah: Glorify the name of your Lord, the Most High, and Has there come to you the story of the Overwhelming.",
            "Muslim 878, Nasa’i 1568, Tirmidhi 533", listOf<Pair<String, String>>())),
        listOf<Told>())

    private fun before_fajr() = Recital("before_fajr", "Two rakat before Fajr",
        "In the two light rakat before Fajr, these are reported.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(109, 112), "", false,
            "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم قَرَأَ فِي رَكْعَتَىِ الْفَجْرِ ﴿قُلْ يَا أَيُّهَا الْكَافِرُونَ﴾ وَ ﴿قُلْ هُوَ اللَّهُ أَحَدٌ﴾",
            "In the two rakat of Fajr the Messenger of Allah ﷺ recited Say, O you who disbelieve, and Say, He is Allah, One.",
            "Muslim 726, Abu Dawud 1256, Nasa’i 945, Ibn Majah 1148", listOf<Pair<String, String>>()), Told(listOf<Int>(2, 3), "2:136, 3:64", true,
            "كَانَ رَسُولُ اللَّهِ صلى الله عليه وسلم يَقْرَأُ فِي رَكْعَتَىِ الْفَجْرِ ﴿قُولُوا آمَنَّا بِاللَّهِ وَمَا أُنْزِلَ إِلَيْنَا﴾ وَالَّتِي فِي آلِ عِمْرَانَ ﴿تَعَالَوْا إِلَى كَلِمَةٍ سَوَاءٍ بَيْنَنَا وَبَيْنَكُمْ﴾",
            "In the two rakat of Fajr the Messenger of Allah ﷺ used to recite Say, we believe in Allah and what was sent down to us, and the verse in Al Imran, Come to a word that is fair between us and you.",
            "Muslim 727", listOf<Pair<String, String>>()), Told(listOf<Int>(2, 3), "2:136, 3:52", true,
            "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم كَانَ يَقْرَأُ فِي رَكْعَتَىِ الْفَجْرِ فِي الأُولَى مِنْهُمَا ﴿قُولُوا آمَنَّا بِاللَّهِ وَمَا أُنْزِلَ إِلَيْنَا﴾ الآيَةَ الَّتِي فِي الْبَقَرَةِ وَفِي الآخِرَةِ مِنْهُمَا ﴿آمَنَّا بِاللَّهِ وَاشْهَدْ بِأَنَّا مُسْلِمُونَ﴾",
            "In the first of the two rakat of Fajr he used to recite the verse in al-Baqarah, Say, we believe in Allah and what was sent down to us, and in the second, We believe in Allah, and bear witness that we have submitted.",
            "Muslim 727", listOf<Pair<String, String>>())),
        listOf<Told>(Told(listOf<Int>(), "", true,
            "عَنْ عَائِشَةَ، أَنَّهَا كَانَتْ تَقُولُ كَانَ رَسُولُ اللَّهِ صلى الله عليه وسلم يُصَلِّي رَكْعَتَىِ الْفَجْرِ فَيُخَفِّفُ حَتَّى إِنِّي أَقُولُ هَلْ قَرَأَ فِيهِمَا بِأُمِّ الْقُرْآنِ",
            "Aishah said: The Messenger of Allah ﷺ used to pray the two rakat of Fajr so lightly that I would say, did he recite al-Fatihah in them?",
            "Muslim 724", listOf<Pair<String, String>>())))

    private fun after_maghrib() = Recital("after_maghrib", "Two rakat after Maghrib",
        "Nothing is fixed for the two rakat after Maghrib. Scholars differ on the reports that name surahs, so they’re left out.",
        "Nothing is fixed for this prayer",
        listOf<Told>(),
        listOf<Told>())

    private fun witr() = Recital("witr", "Witr",
        "In witr of three rakat, he used to recite these, one in each.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(87, 109, 112), "", true,
            "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم كَانَ يُوتِرُ بِثَلَاثِ رَكَعَاتٍ كَانَ يَقْرَأُ فِي الأُولَى بِ ﴿سَبِّحِ اسْمَ رَبِّكَ الأَعْلَى﴾ وَفِي الثَّانِيَةِ بِ ﴿قُلْ يَا أَيُّهَا الْكَافِرُونَ﴾ وَفِي الثَّالِثَةِ بِ ﴿قُلْ هُوَ اللَّهُ أَحَدٌ﴾",
            "The Messenger of Allah ﷺ used to pray witr with three rakat. In the first he would recite Glorify the name of your Lord, the Most High, in the second Say, O you who disbelieve, and in the third Say, He is Allah, One.",
            "Nasa’i 1699, Tirmidhi 462, Ibn Majah 1171, 1172", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Sahih, authentic"))),
        listOf<Told>())

    private fun night() = Recital("night", "Night prayer",
        "Nothing is fixed for the night prayer.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(2, 4, 3), "", false,
            "عَنْ حُذَيْفَةَ، قَالَ صَلَّيْتُ مَعَ النَّبِيِّ صلى الله عليه وسلم ذَاتَ لَيْلَةٍ فَافْتَتَحَ الْبَقَرَةَ فَقُلْتُ يَرْكَعُ عِنْدَ الْمِائَةِ. ثُمَّ مَضَى فَقُلْتُ يُصَلِّي بِهَا فِي رَكْعَةٍ فَمَضَى فَقُلْتُ يَرْكَعُ بِهَا. ثُمَّ افْتَتَحَ النِّسَاءَ فَقَرَأَهَا ثُمَّ افْتَتَحَ آلَ عِمْرَانَ فَقَرَأَهَا يَقْرَأُ مُتَرَسِّلاً إِذَا مَرَّ بِآيَةٍ فِيهَا تَسْبِيحٌ سَبَّحَ وَإِذَا مَرَّ بِسُؤَالٍ سَأَلَ وَإِذَا مَرَّ بِتَعَوُّذٍ تَعَوَّذَ",
            "Hudhayfah said: I prayed with the Prophet ﷺ one night. He began al-Baqarah. I thought he would bow at a hundred verses, but he went on. I thought he would pray it through in one rakah, but he went on. I thought he would bow with it. Then he began an-Nisa and recited it, then he began Al Imran and recited it. He recited slowly. At a verse that glorifies Allah he glorified Him, at a verse with something to ask for he asked, and at a verse about seeking refuge he sought refuge.",
            "Muslim 772", listOf<Pair<String, String>>()), Told(listOf<Int>(2, 3), "", false,
            "عَنْ عَوْفِ بْنِ مَالِكٍ الأَشْجَعِيِّ، قَالَ قُمْتُ مَعَ رَسُولِ اللَّهِ صلى الله عليه وسلم لَيْلَةً فَقَامَ فَقَرَأَ سُورَةَ الْبَقَرَةِ لَا يَمُرُّ بِآيَةِ رَحْمَةٍ إِلَّا وَقَفَ فَسَأَلَ وَلَا يَمُرُّ بِآيَةِ عَذَابٍ إِلَّا وَقَفَ فَتَعَوَّذَ - قَالَ - ثُمَّ رَكَعَ بِقَدْرِ قِيَامِهِ يَقُولُ فِي رُكُوعِهِ سُبْحَانَ ذِي الْجَبَرُوتِ وَالْمَلَكُوتِ وَالْكِبْرِيَاءِ وَالْعَظَمَةِ. ثُمَّ سَجَدَ بِقَدْرِ قِيَامِهِ ثُمَّ قَالَ فِي سُجُودِهِ مِثْلَ ذَلِكَ - ثُمَّ قَامَ فَقَرَأَ بِآلِ عِمْرَانَ ثُمَّ قَرَأَ سُورَةً سُورَةً",
            "Awf ibn Malik said: I stood with the Messenger of Allah ﷺ one night. He stood and recited Surah al-Baqarah, stopping to ask at every verse of mercy and to seek refuge at every verse of punishment. Then he bowed as long as he had stood, saying: Glory be to the Owner of might, dominion, greatness and majesty. Then he prostrated as long as he had stood and said the same. Then he stood and recited Al Imran, and then one surah after another.",
            "Abu Dawud 873", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Its chain is sahih")), Told(listOf<Int>(3), "3:190-200", false,
            "أَنَّ عَبْدَ اللَّهِ بْنَ عَبَّاسٍ، أَخْبَرَهُ أَنَّهُ، بَاتَ لَيْلَةً عِنْدَ مَيْمُونَةَ زَوْجِ النَّبِيِّ صلى الله عليه وسلم وَهِيَ خَالَتُهُ فَاضْطَجَعْتُ فِي عَرْضِ الْوِسَادَةِ، وَاضْطَجَعَ رَسُولُ اللَّهِ صلى الله عليه وسلم وَأَهْلُهُ فِي طُولِهَا، فَنَامَ رَسُولُ اللَّهِ صلى الله عليه وسلم حَتَّى إِذَا انْتَصَفَ اللَّيْلُ، أَوْ قَبْلَهُ بِقَلِيلٍ أَوْ بَعْدَهُ بِقَلِيلٍ، اسْتَيْقَظَ رَسُولُ اللَّهِ صلى الله عليه وسلم فَجَلَسَ يَمْسَحُ النَّوْمَ عَنْ وَجْهِهِ بِيَدِهِ، ثُمَّ قَرَأَ الْعَشْرَ الآيَاتِ الْخَوَاتِمَ مِنْ سُورَةِ آلِ عِمْرَانَ",
            "On waking in the night. Ibn Abbas spent a night at the house of his aunt Maymunah, the wife of the Prophet ﷺ. He lay across the pillow, and the Messenger of Allah ﷺ and his wife lay along it. The Messenger of Allah ﷺ slept until the middle of the night, or a little before or after. Then he woke, sat up wiping the sleep from his face with his hand, and recited the last ten verses of Surah Al Imran.",
            "Bukhari 183, 4569, 4570", listOf<Pair<String, String>>())),
        listOf<Told>())

    private fun tawaf() = Recital("tawaf", "Two rakat after tawaf",
        "In the two rakat after tawaf, these are reported.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(109, 112), "", false,
            "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم قَرَأَ فِي رَكْعَتَىِ الطَّوَافِ بِسُورَتَىِ الإِخْلَاصِْ: ( قُلْ يَا أَيُّهَا الْكَافِرُونَ ) وَ ( قُلْ هُوَ اللَّهُ أَحَدٌ)",
            "In the two rakat of tawaf the Messenger of Allah ﷺ recited the two surahs of sincerity, Say, O you who disbelieve, and Say, He is Allah, One.",
            "Tirmidhi 869, Muslim 1218, Nasa’i 2963", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Sahih, authentic"))),
        listOf<Told>())

    private fun sleep() = Recital("sleep", "Before sleeping",
        "Before sleeping, he used to recite these.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(112, 113, 114), "", true,
            "أَنَّ النَّبِيَّ صلى الله عليه وسلم كَانَ إِذَا أَوَى إِلَى فِرَاشِهِ كُلَّ لَيْلَةٍ جَمَعَ كَفَّيْهِ ثُمَّ نَفَثَ فِيهِمَا فَقَرَأَ فِيهِمَا ﴿قُلْ هُوَ اللَّهُ أَحَدٌ﴾ وَ﴿قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ﴾ وَ﴿قُلْ أَعُوذُ بِرَبِّ النَّاسِ﴾ ثُمَّ يَمْسَحُ بِهِمَا مَا اسْتَطَاعَ مِنْ جَسَدِهِ يَبْدَأُ بِهِمَا عَلَى رَأْسِهِ وَوَجْهِهِ وَمَا أَقْبَلَ مِنْ جَسَدِهِ يَفْعَلُ ذَلِكَ ثَلَاثَ مَرَّاتٍ",
            "Every night when he went to his bed, the Prophet ﷺ would bring his palms together, blow into them, and recite into them Say, He is Allah, One, and Say, I seek refuge in the Lord of daybreak, and Say, I seek refuge in the Lord of people. Then he would wipe what he could of his body, starting with his head, his face and the front of his body. He did that three times.",
            "Bukhari 5017, Abu Dawud 5056, Tirmidhi 3402", listOf<Pair<String, String>>()), Told(listOf<Int>(17, 39), "", true,
            "كَانَ النَّبِيُّ صلى الله عليه وسلم لَا يَنَامُ حَتَّى يَقْرَأَ بَنِي إِسْرَائِيلَ وَالزُّمَرَ",
            "The Prophet ﷺ would not sleep until he had recited Bani Isra’il and az-Zumar.",
            "Tirmidhi 2920, 3405", listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Its chain is hasan"))),
        listOf<Told>())

    private fun minbar() = Recital("minbar", "On Friday, from the minbar",
        "In his Friday khutbah, he used to recite this.",
        "Nothing is fixed for this prayer",
        listOf<Told>(Told(listOf<Int>(50), "", true,
            "عَنْ أُمِّ هِشَامٍ بِنْتِ حَارِثَةَ بْنِ النُّعْمَانِ، قَالَتْ لَقَدْ كَانَ تَنُّورُنَا وَتَنُّورُ رَسُولِ اللَّهِ صلى الله عليه وسلم وَاحِدًا سَنَتَيْنِ أَوْ سَنَةً وَبَعْضَ سَنَةٍ وَمَا أَخَذْتُ ﴿ق وَالْقُرْآنِ الْمَجِيدِ﴾ إِلَّا عَنْ لِسَانِ رَسُولِ اللَّهِ صلى الله عليه وسلم يَقْرَؤُهَا كُلَّ يَوْمِ جُمُعَةٍ عَلَى الْمِنْبَرِ إِذَا خَطَبَ النَّاسَ",
            "Umm Hisham said: For two years, or a year and part of one, our oven and the oven of the Messenger of Allah ﷺ were one. I learned Qaf, by the glorious Quran, from nowhere but the tongue of the Messenger of Allah ﷺ. He recited it every Friday on the minbar when he spoke to the people.",
            "Muslim 873, 872, Abu Dawud 1102", listOf<Pair<String, String>>())),
        listOf<Told>())

    val all: List<Recital> by lazy { listOf(fajr(), friday_fajr(), dhuhr(), asr(), maghrib(), isha(), jumuah(), eid(), before_fajr(), after_maghrib(), witr(), night(), tawaf(), sleep(), minbar()) }
    fun get(id: String): Recital? = all.firstOrNull { it.id == id }

    /**
     * What belongs to [prayer] on [date], the prayer itself first and then what is prayed or done around it.
     * [jumuah] is true when this Dhuhr is Jumu’ah at the masjid. Someone praying at home on Friday prays Dhuhr.
     */
    fun of(prayer: Prayer, date: LocalDate, jumuah: Boolean, hijri: Hijri): List<Recital> {
        val friday = date.dayOfWeek == DayOfWeek.FRIDAY
        val own = when {
            prayer == Prayer.FAJR && friday -> "friday_fajr"
            prayer == Prayer.DHUHR && friday && jumuah -> "jumuah"
            else -> prayer.id
        }
        val around = when (prayer) {
            Prayer.FAJR -> listOf("before_fajr")
            Prayer.DHUHR -> if (own == "jumuah") listOf("minbar") else emptyList()
            Prayer.ASR -> emptyList()
            Prayer.MAGHRIB -> listOf("after_maghrib")
            Prayer.ISHA -> listOf("witr", "night", "sleep")
        }
        // the Eid prayer is in the morning, so it sits with Fajr and with Dhuhr
        val feast = if (hijri.eid && (prayer == Prayer.FAJR || prayer == Prayer.DHUHR)) listOf("eid") else emptyList()
        return (listOf(own) + feast + around).mapNotNull(::get)
    }
}
