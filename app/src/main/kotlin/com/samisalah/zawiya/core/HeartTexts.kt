package com.samisalah.zawiya.core

/**
 * Short dhikr that aren’t tied to a time or a place, and the reports behind the dua list.
 * Made by tools/heart.py, which cuts the Arabic out of the same databases as core/Adhkar.kt, so none of it is typed by hand.
 * Everything here is still pending scholar review.
 */
object HeartTexts {
    /** Between the adhan and the iqamah. */
    val answered = Saying("لَا يُرَدُّ الدُّعَاءُ بَيْنَ الأَذَانِ وَالإِقَامَةِ", "“Dua between the adhan and the iqamah is not turned away.”", "Abu Dawud 521, Tirmidhi 212")
    /** Making dua for someone who isn’t there. */
    val ameen = Saying("مَنْ دَعَا لأَخِيهِ بِظَهْرِ الْغَيْبِ قَالَ الْمَلَكُ الْمُوَكَّلُ بِهِ آمِينَ وَلَكَ بِمِثْلٍ", "“When someone makes dua for his brother who isn’t there, the angel given this task says: Ameen, and the same for you.”", "Muslim 2732")

    /** The ones that aren’t already in [Adhkar.sources]. */
    val sources: Map<String, Source> by lazy { mapOf(
        "light" to Source(Level.BOTH, "Abu Hurayrah, who passed on more hadith than any other companion",
            "قَالَ رَسُولُ اللَّهِ صلى الله عليه وسلم «كَلِمَتَانِ خَفِيفَتَانِ عَلَى اللِّسَانِ، ثَقِيلَتَانِ فِي الْمِيزَانِ، حَبِيبَتَانِ إِلَى الرَّحْمَنِ سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ»",
            "The Messenger of Allah ﷺ said: “Two phrases are light on the tongue, heavy in the scale, and dear to the Most Merciful: Glory be to Allah, and praise be to Him. Glory be to Allah, the Most Great.”",
            "حَدَّثَنَا قُتَيْبَةُ بْنُ سَعِيدٍ، حَدَّثَنَا مُحَمَّدُ بْنُ فُضَيْلٍ، حَدَّثَنَا عُمَارَةُ بْنُ الْقَعْقَاعِ، عَنْ أَبِي زُرْعَةَ، عَنْ أَبِي هُرَيْرَةَ، قَالَ",
            "Sahih al-Bukhari 6682, in its book of Oaths and Vows", listOf<String>("Sahih Muslim 2694", "Jami at-Tirmidhi 3467", "Sunan Ibn Majah 3806"), listOf<Pair<String, String>>(), "Light on the tongue, heavy in the scale, and dear to the Most Merciful.", "Al-Bukhari also has it at 6406, with the two phrases the other way around."),
        "treasure" to Source(Level.BOTH, "Abu Musa al-Ash’ari, whose name was Abdullah ibn Qays",
            "قَالَ كُنَّا مَعَ النَّبِيِّ صلى الله عليه وسلم فِي سَفَرٍ فَكُنَّا إِذَا عَلَوْنَا كَبَّرْنَا فَقَالَ النَّبِيُّ صلى الله عليه وسلم «أَيُّهَا النَّاسُ ارْبَعُوا عَلَى أَنْفُسِكُمْ، فَإِنَّكُمْ لَا تَدْعُونَ أَصَمَّ وَلَا غَائِبًا، وَلَكِنْ تَدْعُونَ سَمِيعًا بَصِيرًا». ثُمَّ أَتَى عَلَيَّ وَأَنَا أَقُولُ فِي نَفْسِي لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ. فَقَالَ «يَا عَبْدَ اللَّهِ بْنَ قَيْسٍ قُلْ لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ فَإِنَّهَا. كَنْزٌ مِنْ كُنُوزِ الْجَنَّةِ». أَوْ قَالَ «أَلَا أَدُلُّكَ عَلَى كَلِمَةٍ هِيَ كَنْزٌ مِنْ كُنُوزِ الْجَنَّةِ، لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ»",
            "We were on a journey with the Prophet ﷺ, and whenever we climbed we said Allahu akbar. The Prophet ﷺ said: “People, go easy on yourselves. You aren’t calling someone deaf or absent. You are calling One who hears and sees.” Then he came up to me while I was saying to myself, There is no power and no strength except through Allah. He said: “Abdullah ibn Qays, say, There is no power and no strength except through Allah, for it is one of the treasures of Paradise.” Or he said: “Shall I tell you of a phrase that is one of the treasures of Paradise? There is no power and no strength except through Allah.”",
            "حَدَّثَنَا سُلَيْمَانُ بْنُ حَرْبٍ، حَدَّثَنَا حَمَّادُ بْنُ زَيْدٍ، عَنْ أَيُّوبَ، عَنْ أَبِي عُثْمَانَ، عَنْ أَبِي مُوسَى رضي الله عنه",
            "Sahih al-Bukhari 6384, in its book of Supplications", listOf<String>("Sahih Muslim 2704", "Sunan Ibn Majah 3825"), listOf<Pair<String, String>>(), "It is one of the treasures of Paradise.", ""),
        "salawat-short" to Source(Level.SOUND, "Zayd ibn Kharijah",
            "قَالَ سَأَلْتُ زَيْدَ بْنَ خَارِجَةَ قَالَ أَنَا سَأَلْتُ، رَسُولَ اللَّهِ صلى الله عليه وسلم فَقَالَ «صَلُّوا عَلَيَّ وَاجْتَهِدُوا فِي الدُّعَاءِ وَقُولُوا اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ»",
            "Musa ibn Talhah said: I asked Zayd ibn Kharijah, and he said: I asked the Messenger of Allah ﷺ, and he said: “Send blessings on me, try hard in dua, and say: O Allah, send blessings on Muhammad and on the family of Muhammad.”",
            "أَخْبَرَنَا سَعِيدُ بْنُ يَحْيَى بْنِ سَعِيدٍ الأُمَوِيُّ، فِي حَدِيثِهِ عَنْ أَبِيهِ، عَنْ عُثْمَانَ بْنِ حَكِيمٍ، عَنْ خَالِدِ بْنِ سَلَمَةَ، عَنْ مُوسَى بْنِ طَلْحَةَ",
            "Sunan an-Nasa’i 1292, in its book of Forgetfulness in Prayer", listOf<String>(), listOf<Pair<String, String>>("Al-Albani" to "Sahih, authentic", "Zubair Ali Zai" to "Its chain is hasan"), "", ""),
        "salawat-one" to Source(Level.MUSLIM, "Abu Hurayrah, who passed on more hadith than any other companion",
            "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم قَالَ «مَنْ صَلَّى عَلَيَّ وَاحِدَةً صَلَّى اللَّهُ عَلَيْهِ عَشْرًا»",
            "The Messenger of Allah ﷺ said: “Whoever sends one blessing on me, Allah sends ten on him.”",
            "حَدَّثَنَا يَحْيَى بْنُ أَيُّوبَ، وَقُتَيْبَةُ، وَابْنُ، حُجْرٍ قَالُوا حَدَّثَنَا إِسْمَاعِيلُ، - وَهُوَ ابْنُ جَعْفَرٍ - عَنِ الْعَلَاءِ، عَنْ أَبِيهِ، عَنْ أَبِي هُرَيْرَةَ",
            "Sahih Muslim 408, in its book of Prayer", listOf<String>("Sunan Abi Dawud 1530", "Sunan an-Nasa’i 1296"), listOf<Pair<String, String>>(), "For each one, Allah sends ten blessings on you.", ""),
        "four" to Source(Level.MUSLIM, "Samurah ibn Jundub",
            "قَالَ رَسُولُ اللَّهِ صلى الله عليه وسلم «أَحَبُّ الْكَلَامِ إِلَى اللَّهِ أَرْبَعٌ سُبْحَانَ اللَّهِ وَالْحَمْدُ لِلَّهِ وَلَا إِلَهَ إِلَّا اللَّهُ وَاللَّهُ أَكْبَرُ. لَا يَضُرُّكَ بَأَيِّهِنَّ بَدَأْتَ. وَلَا تُسَمِّيَنَّ غُلَامَكَ يَسَارًا وَلَا رَبَاحًا وَلَا نَجِيحًا وَلَا أَفْلَحَ فَإِنَّكَ تَقُولُ أَثَمَّ هُوَ فَلَا يَكُونُ فَيَقُولُ لَا» إِنَّمَا هُنَّ أَرْبَعٌ فَلَا تَزِيدُنَّ عَلَيَّ",
            "The Messenger of Allah ﷺ said: “The words most loved by Allah are four: Glory be to Allah, all praise is for Allah, there is no god but Allah, and Allah is the greatest. It doesn’t matter which of them you begin with. And don’t name your boy Yasar, Rabah, Najih or Aflah. You would ask, Is he there? He wouldn’t be, and someone would say, No.” They are only four, so don’t pass on more than that from me.",
            "حَدَّثَنَا أَحْمَدُ بْنُ عَبْدِ اللَّهِ بْنِ يُونُسَ، حَدَّثَنَا زُهَيْرٌ، حَدَّثَنَا مَنْصُورٌ، عَنِ هِلَالِ بْنِ يَسَافٍ، عَنْ رَبِيعِ بْنِ عُمَيْلَةَ، عَنْ سَمُرَةَ بْنِ جُنْدَبٍ، قَالَ",
            "Sahih Muslim 2137, in its book of Manners", listOf<String>(), listOf<Pair<String, String>>(), "The words most loved by Allah.", "The second half is about names, which mean ease, profit, success and doing well. It’s here because it’s the same report."),
        "four-sun" to Source(Level.MUSLIM, "Abu Hurayrah, who passed on more hadith than any other companion",
            "قَالَ رَسُولُ اللَّهِ صلى الله عليه وسلم «لأَنْ أَقُولَ سُبْحَانَ اللَّهِ وَالْحَمْدُ لِلَّهِ وَلَا إِلَهَ إِلَّا اللَّهُ وَاللَّهُ أَكْبَرُ أَحَبُّ إِلَيَّ مِمَّا طَلَعَتْ عَلَيْهِ الشَّمْسُ»",
            "The Messenger of Allah ﷺ said: “To say Glory be to Allah, all praise is for Allah, there is no god but Allah, and Allah is the greatest, is dearer to me than everything the sun rises over.”",
            "حَدَّثَنَا أَبُو بَكْرِ بْنُ أَبِي شَيْبَةَ، وَأَبُو كُرَيْبٍ قَالَا حَدَّثَنَا أَبُو مُعَاوِيَةَ، عَنِ الأَعْمَشِ، عَنْ أَبِي صَالِحٍ، عَنْ أَبِي هُرَيْرَةَ، قَالَ",
            "Sahih Muslim 2695, in its book of Remembrance and Supplication", listOf<String>(), listOf<Pair<String, String>>(), "Dearer to him than everything the sun rises over.", ""),
    ) }

    /** In the order they come around. */
    val all: List<Dhikr> = listOf(
        Dhikr("m-glory", "Glory and praise", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", "Glory be to Allah, and praise be to Him.", "Bukhari 6405, Muslim 2691", 100, listOf("glory-sins"), "The report says a hundred times in a day."),
        Dhikr("m-light", "Two light phrases", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ", "Glory be to Allah, and praise be to Him. Glory be to Allah, the Most Great.", "Bukhari 6682, Muslim 2694", 1, listOf("light"), "The report doesn’t name a number. Say it as much as you like.", choices = listOf(1, 10, 100)),
        Dhikr("m-treasure", "A treasure of Paradise", "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ", "There is no power and no strength except through Allah.", "Bukhari 6384, Muslim 2704", 1, listOf("treasure"), "The report doesn’t name a number. Say it as much as you like.", choices = listOf(1, 10, 100)),
        Dhikr("m-turn", "Seeking forgiveness", "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ", "I seek Allah’s forgiveness, and I turn back to Him.", "Bukhari 6307, Muslim 2702", 100, listOf("turn", "turn-b"), "He said he did this a hundred times a day."),
        Dhikr("m-alone", "There is no god but Allah", "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ، وَلَهُ الْحَمْدُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ", "There is no god but Allah, alone, without partner. His is the dominion and His is the praise, and He is able to do all things.", "Bukhari 3293, Muslim 2691", 100, listOf("hundred"), "The report says a hundred times in a day."),
        Dhikr("m-salawat", "Salawat", "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ", "O Allah, send blessings on Muhammad and on the family of Muhammad.", "Nasa’i 1292", 1, listOf("salawat-short", "salawat-one"), "The report doesn’t name a number. Say it as much as you like.", choices = listOf(1, 10, 100)),
        Dhikr("m-four", "The four most loved phrases", "سُبْحَانَ اللَّهِ وَالْحَمْدُ لِلَّهِ وَلَا إِلَهَ إِلَّا اللَّهُ وَاللَّهُ أَكْبَرُ", "Glory be to Allah, all praise is for Allah, there is no god but Allah, and Allah is the greatest.", "Muslim 2137", 1, listOf("four", "four-sun"), "The report doesn’t name a number. Say it as much as you like.", choices = listOf(1, 10, 100)),
    )

    /** Where one of them comes from, wherever its report is kept. */
    fun source(id: String): Source = sources[id] ?: Adhkar.sources.getValue(id)
}
