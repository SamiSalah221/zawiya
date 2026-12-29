package com.samisalah.zawiya.core

/** A hadith, verse or saying: the Arabic first, then what it means, then where it's from. */
data class Saying(val ar: String, val en: String, val cite: String)

/**
 * Arabic copied from the hadith collections and the Quran (Tanzil simple text), not typed by hand.
 * Everything here is still pending scholar review.
 */
object Texts {
    val onTime = Saying("الصَّلَاةُ عَلَى وَقْتِهَا", "“Prayer at its proper time.” His answer when asked which deed is most beloved to Allah.", "Bukhari 527")
    val steady = Saying("وَأَنَّ أَحَبَّ الأَعْمَالِ أَدْوَمُهَا إِلَى اللَّهِ، وَإِنْ قَلَّ", "The deeds most loved by Allah are the steady ones, even if small.", "Bukhari 6464")
    val account = Saying("حَاسِبُوا أَنْفُسَكُمْ قَبْلَ أَنْ تُحَاسَبُوا، وَزِنُوا أَعْمَالَكُمْ قَبْلَ أَنْ تُوزَنَ", "Hold yourselves accountable before you are held accountable, and weigh your deeds before they are weighed.", "Umar ibn al-Khattab")
    val tomorrow = Saying("يَا أَيُّهَا الَّذِينَ آمَنُوا اتَّقُوا اللَّهَ وَلْتَنْظُرْ نَفْسٌ مَا قَدَّمَتْ لِغَدٍ", "“O you who believe, fear Allah, and let every soul look to what it has put forth for tomorrow.”", "Quran 59:18")
    val learn = Saying("خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ", "“The best of you are those who learn the Quran and teach it.”", "Bukhari 5027")
    val refresh = Saying("تَعَاهَدُوا الْقُرْآنَ فَوَالَّذِي نَفْسِي بِيَدِهِ لَهُوَ أَشَدُّ تَفَصِّيًا مِنَ الإِبِلِ فِي عُقُلِهَا", "“Keep refreshing your knowledge of the Quran. By Him in Whose Hand is my soul, it escapes faster than camels from their ropes.”", "Bukhari 5033")
    val rights = Saying("إِنَّ لِرَبِّكَ عَلَيْكَ حَقًّا، وَلِنَفْسِكَ عَلَيْكَ حَقًّا، وَلأَهْلِكَ عَلَيْكَ حَقًّا، فَأَعْطِ كُلَّ ذِي حَقٍّ حَقَّهُ", "“Your Lord has a right over you, your self has a right over you, and your family has a right over you, so give each its due right.” Salman said it, and the Prophet said: “Salman has spoken the truth.”", "Bukhari 1968")
    val early = Saying("اللَّهُمَّ بَارِكْ لأُمَّتِي فِي بُكُورِهَا", "“O Allah, bless my Ummah in its early mornings.”", "Tirmidhi 1212, hasan")
    val easy = Saying("إِنَّ الدِّينَ يُسْرٌ، وَلَنْ يُشَادَّ الدِّينَ أَحَدٌ إِلاَّ غَلَبَهُ، فَسَدِّدُوا وَقَارِبُوا وَأَبْشِرُوا، وَاسْتَعِينُوا بِالْغَدْوَةِ وَالرَّوْحَةِ وَشَيْءٍ مِنَ الدُّلْجَةِ", "“The religion is easy, and no one overburdens himself in it except that it overwhelms him. So aim for what is right, come close, take heart, and lean on the morning, the evening and part of the night.”", "Bukhari 39")
    val struggle = Saying("الْمَاهِرُ بِالْقُرْآنِ مَعَ السَّفَرَةِ الْكِرَامِ الْبَرَرَةِ وَالَّذِي يَقْرَأُ الْقُرْآنَ وَيَتَتَعْتَعُ فِيهِ وَهُوَ عَلَيْهِ شَاقٌّ لَهُ أَجْرَانِ", "“The one skilled in the Quran is with the noble, dutiful scribes. The one who recites it stumbling, finding it hard, has two rewards.”", "Muslim 798")
    val repent = Saying("كُلُّ بَنِي آدَمَ خَطَّاءٌ وَخَيْرُ الْخَطَّائِينَ التَّوَّابُونَ", "“Every child of Adam sins, and the best of those who sin are those who repent.”", "Ibn Majah 4251, hasan")
    val body = Saying("فَإِنَّ لِجَسَدِكَ عَلَيْكَ حَقًّا، وَإِنَّ لِعَيْنِكَ عَلَيْكَ حَقًّا، وَإِنَّ لِزَوْجِكَ عَلَيْكَ حَقًّا", "“Your body has a right over you, your eyes have a right over you, and your wife has a right over you.”", "Bukhari 5199")
    val heavy = Saying("لَيْسَ صَلَاةٌ أَثْقَلَ عَلَى الْمُنَافِقِينَ مِنَ الْفَجْرِ وَالْعِشَاءِ، وَلَوْ يَعْلَمُونَ مَا فِيهِمَا لأَتَوْهُمَا وَلَوْ حَبْوًا", "“No prayer is heavier on the hypocrites than Fajr and Isha. If they knew what is in them, they would come to them even crawling.”", "Bukhari 657")
    val mine = Saying("لَكِنِّي أَصُومُ وَأُفْطِرُ، وَأُصَلِّي وَأَرْقُدُ وَأَتَزَوَّجُ النِّسَاءَ، فَمَنْ رَغِبَ عَنْ سُنَّتِي فَلَيْسَ مِنِّي", "“I fast and I break my fast, I pray and I sleep, and I marry women. Whoever turns away from my sunnah is not of me.”", "Bukhari 5063")
    val believer = Saying("عَجَبًا لأَمْرِ الْمُؤْمِنِ إِنَّ أَمْرَهُ كُلَّهُ خَيْرٌ وَلَيْسَ ذَاكَ لأَحَدٍ إِلاَّ لِلْمُؤْمِنِ إِنْ أَصَابَتْهُ سَرَّاءُ شَكَرَ فَكَانَ خَيْرًا لَهُ وَإِنْ أَصَابَتْهُ ضَرَّاءُ صَبَرَ فَكَانَ خَيْرًا لَهُ", "“How wonderful is the affair of the believer. All of it is good for him, and that is for no one but the believer. If ease comes to him he is thankful, and that is good for him. If hardship comes to him he is patient, and that is good for him.”", "Muslim 2999")
    val home = Saying("خَيْرُكُمْ خَيْرُكُمْ لأَهْلِهِ وَأَنَا خَيْرُكُمْ لأَهْلِي", "“The best of you are the best to their families, and I am the best of you to my family.”", "Tirmidhi 3895")
    val makeUp = Saying("وَكَانَ إِذَا غَلَبَهُ نَوْمٌ أَوْ وَجَعٌ عَنْ قِيَامِ اللَّيْلِ صَلَّى مِنَ النَّهَارِ ثِنْتَيْ عَشْرَةَ رَكْعَةً", "If sleep or pain kept him from the night prayer, he prayed twelve rakat in the day. A missed routine is made up calmly.", "Muslim 746")
    val gaze = Saying("قُلْ لِلْمُؤْمِنِينَ يَغُضُّوا مِنْ أَبْصَارِهِمْ وَيَحْفَظُوا فُرُوجَهُمْ ۚ ذَٰلِكَ أَزْكَىٰ لَهُمْ", "“Tell the believing men to lower their gaze and guard their private parts. That is purer for them.”", "Quran 24:30")
    val glance = Saying("سَأَلْتُ رَسُولَ اللَّهِ صلى الله عليه وسلم عَنْ نَظَرِ الْفُجَاءَةِ فَأَمَرَنِي أَنْ أَصْرِفَ بَصَرِي", "Jarir said: “I asked the Messenger of Allah about the sudden glance, and he told me to turn my eyes away.”", "Muslim 2159")
    val near = Saying("وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ ۖ أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ", "“When My servants ask you about Me, I am near. I answer the call of the one who calls when he calls on Me.”", "Quran 2:186")
    val enter = Saying("اللَّهُمَّ افْتَحْ لِي أَبْوَابَ رَحْمَتِكَ", "Going in: “O Allah, open for me the doors of Your mercy.”", "Muslim 713")
    val light = Saying("اللَّهُمَّ اجْعَلْ فِي قَلْبِي نُورًا، وَفِي بَصَرِي نُورًا، وَفِي سَمْعِي نُورًا، وَعَنْ يَمِينِي نُورًا، وَعَنْ يَسَارِي نُورًا، وَفَوْقِي نُورًا، وَتَحْتِي نُورًا، وَأَمَامِي نُورًا، وَخَلْفِي نُورًا، وَاجْعَلْ لِي نُورًا", "“O Allah, put light in my heart, light in my sight, light in my hearing, light on my right, light on my left, light above me, light below me, light before me, light behind me, and give me light.”", "Bukhari 6316")
    val wudu = Saying("أَشْهَدُ أَنْ لَا إِلَهَ إِلَّا اللَّهُ وَأَنَّ مُحَمَّدًا عَبْدُ اللَّهِ وَرَسُولُهُ", "After wudu: “I bear witness that there is no god but Allah, and that Muhammad is the servant of Allah and His Messenger.”", "Muslim 234")
    val eat = Saying("يَا غُلَامُ سَمِّ اللَّهَ، وَكُلْ بِيَمِينِكَ وَكُلْ مِمَّا يَلِيكَ", "“Young man, say the name of Allah, eat with your right hand, and eat from what is near you.”", "Bukhari 5376")
    val fed = Saying("الْحَمْدُ لِلَّهِ كَثِيرًا طَيِّبًا مُبَارَكًا فِيهِ، غَيْرَ مَكْفِيٍّ، وَلَا مُوَدَّعٍ وَلَا مُسْتَغْنًى عَنْهُ، رَبَّنَا", "After eating: “All praise is for Allah, praise that is abundant, good and blessed, never enough, never left, never done without, our Lord.”", "Bukhari 5458")
    val iftar = Saying("ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ وَثَبَتَ الأَجْرُ إِنْ شَاءَ اللَّهُ", "Breaking the fast: “The thirst is gone, the veins are wet, and the reward is sure, if Allah wills.”", "Abu Dawud 2357, hasan")
    val journey = Saying("سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ وَإِنَّا إِلَى رَبِّنَا لَمُنْقَلِبُونَ", "Setting out, after three takbirs: “Glory to Him who placed this at our service, when we could never have done it ourselves, and to our Lord we will return.”", "Muslim 1342, Quran 43:13")
    val join = Saying("كَانَ النَّبِيُّ صلى الله عليه وسلم إِذَا ارْتَحَلَ قَبْلَ أَنْ تَزِيغَ الشَّمْسُ أَخَّرَ الظُّهْرَ إِلَى وَقْتِ الْعَصْرِ، ثُمَّ يَجْمَعُ بَيْنَهُمَا، وَإِذَا زَاغَتْ صَلَّى الظُّهْرَ ثُمَّ رَكِبَ", "If he set out before the sun passed its height, he delayed Dhuhr to Asr’s time and joined them. If it had passed, he prayed Dhuhr and then rode.", "Bukhari 1111")
    val shorten = Saying("صَحِبْتُ رَسُولَ اللَّهِ صلى الله عليه وسلم فَكَانَ لَا يَزِيدُ فِي السَّفَرِ عَلَى رَكْعَتَيْنِ، وَأَبَا بَكْرٍ وَعُمَرَ وَعُثْمَانَ كَذَلِكَ", "Ibn Umar said: “I kept company with the Messenger of Allah, and on a journey he never prayed more than two rakat. Abu Bakr, Umar and Uthman were the same.”", "Bukhari 1102")
    val ramadan = Saying("شَهْرُ رَمَضَانَ الَّذِي أُنْزِلَ فِيهِ الْقُرْآنُ هُدًى لِلنَّاسِ وَبَيِّنَاتٍ مِنَ الْهُدَىٰ وَالْفُرْقَانِ", "“The month of Ramadan, in which the Quran was sent down as guidance for people and clear proofs of guidance and the criterion.”", "Quran 2:185")

    /** One for each day, in turn. */
    val daily = listOf(steady, onTime, rights, learn, early, easy, account, refresh, struggle, repent, heavy, body, mine, believer, home, near, tomorrow)

    /** Everything the day is built on, in the order it happens. The numbers are the entries in his plan. */
    val behind: List<Pair<String, List<Pair<String, Saying>>>> = listOf(
        "The prayers" to listOf("Why prayers never move" to Saying("إِنَّ الصَّلَاةَ كَانَتْ عَلَى الْمُؤْمِنِينَ كِتَابًا مَوْقُوتًا", "“Prayer is prescribed for the believers at set times.”", "Quran 4:103"), "Praying on time" to onTime, "Why Fajr and Isha get the most help" to heavy,
            "Three times with no prayer" to Saying("ثَلَاثُ سَاعَاتٍ كَانَ رَسُولُ اللَّهِ صلى الله عليه وسلم يَنْهَانَا أَنْ نُصَلِّيَ فِيهِنَّ أَوْ أَنْ نَقْبُرَ فِيهِنَّ مَوْتَانَا حِينَ تَطْلُعُ الشَّمْسُ بَازِغَةً حَتَّى تَرْتَفِعَ وَحِينَ يَقُومُ قَائِمُ الظَّهِيرَةِ حَتَّى تَمِيلَ الشَّمْسُ وَحِينَ تَضَيَّفُ الشَّمْسُ لِلْغُرُوبِ حَتَّى تَغْرُبَ", "“Three times the Messenger of Allah forbade us to pray or bury our dead: when the sun begins to rise until it is up, when it stands at midday until it passes, and when it nears setting until it has set.”", "Muslim 831"),
            "The twelve rakat" to Saying("مَنْ صَلَّى اثْنَتَيْ عَشْرَةَ رَكْعَةً فِي يَوْمٍ وَلَيْلَةٍ بُنِيَ لَهُ بِهِنَّ بَيْتٌ فِي الْجَنَّةِ", "“Whoever prays twelve rakat in a day and night, a house is built for him in Paradise.” Four before Dhuhr and two after, two after Maghrib, two after Isha, two before Fajr.", "Muslim 728, Tirmidhi 415")),
        "The morning" to listOf("Two before Fajr" to Saying("رَكْعَتَا الْفَجْرِ خَيْرٌ مِنَ الدُّنْيَا وَمَا فِيهَا", "“The two rakat of Fajr are better than the world and all it holds.”", "Muslim 725"),
            "Sitting until sunrise" to Saying("كَانَ لَا يَقُومُ مِنْ مُصَلاَّهُ الَّذِي يُصَلِّي فِيهِ الصُّبْحَ حَتَّى تَطْلُعَ الشَّمْسُ", "He would not get up from where he prayed Fajr until the sun rose.", "Muslim 2322"), "The early hours" to early,
            "Duha" to Saying("صَلَاةُ الأَوَّابِينَ حِينَ تَرْمَضُ الْفِصَالُ", "“The prayer of those who often turn back to Allah is when the young camels feel the heat of the sand.” Late morning.", "Muslim 748"),
            "What Duha covers" to Saying("يُصْبِحُ عَلَى كُلِّ سُلَامَى مِنْ أَحَدِكُمْ صَدَقَةٌ، وَيُجْزِئُ مِنْ ذَلِكَ رَكْعَتَانِ يَرْكَعُهُمَا مِنَ الضُّحَى", "“Every morning, charity is due on every joint of yours, and two rakat of Duha are enough for all of it.”", "Muslim 720, shortened"),
            "Midday rest" to Saying("قِيلُوا، فَإِنَّ الشَّيَاطِينَ لَا تَقِيلُ", "“Take a midday rest, for the shayatin do not.” Scholars differ on whether this is the Prophet’s own words or Umar’s.", "al-Tabarani, discussed")),
        "The evening and night" to listOf("After Asr" to Saying("لَا صَلَاةَ بَعْدَ الصُّبْحِ حَتَّى تَرْتَفِعَ الشَّمْسُ، وَلَا صَلَاةَ بَعْدَ الْعَصْرِ حَتَّى تَغِيبَ الشَّمْسُ", "“No prayer after Subh until the sun has risen, and no prayer after Asr until the sun has set.”", "Bukhari 586"), "Family" to home,
            "How he split his time at home" to Saying("جَزَّأَ دُخُولَهُ ثَلَاثَةَ أَجْزَاءٍ: جُزْءًا لِلَّهِ، وَجُزْءًا لِأَهْلِهِ، وَجُزْءًا لِنَفْسِهِ", "He divided his time at home into three parts: one for Allah, one for his family, and one for himself.", "al-Shama’il, from Ali. The chain is discussed"),
            "Early sleep" to Saying("كَانَ يَكْرَهُ النَّوْمَ قَبْلَ الْعِشَاءِ وَالْحَدِيثَ بَعْدَهَا", "He disliked sleeping before Isha and talking after it.", "Bukhari 568"),
            "The shape of the night" to Saying("كَانَ يَنَامُ أَوَّلَ اللَّيْلِ وَيُحْيِي آخِرَهُ", "He would sleep in the first part of the night and stay up in its last part.", "Muslim 739"),
            "The last third" to Saying("يَنْزِلُ رَبُّنَا تَبَارَكَ وَتَعَالَى كُلَّ لَيْلَةٍ إِلَى السَّمَاءِ الدُّنْيَا حِينَ يَبْقَى ثُلُثُ اللَّيْلِ الآخِرُ يَقُولُ مَنْ يَدْعُونِي فَأَسْتَجِيبَ لَهُ مَنْ يَسْأَلُنِي فَأُعْطِيَهُ مَنْ يَسْتَغْفِرُنِي فَأَغْفِرَ لَهُ", "“Our Lord comes down every night to the lowest heaven when the last third of the night remains, saying: Who calls on Me, that I may answer him? Who asks of Me, that I may give him? Who seeks My forgiveness, that I may forgive him?”", "Bukhari 1145"),
            "Opening the night prayer" to Saying("إِذَا قَامَ أَحَدُكُمْ مِنَ اللَّيْلِ فَلْيَفْتَتِحْ صَلَاتَهُ بِرَكْعَتَيْنِ خَفِيفَتَيْنِ", "“When one of you gets up at night, let him open his prayer with two light rakat.”", "Muslim 768"),
            "Ending with witr" to Saying("اجْعَلُوا آخِرَ صَلَاتِكُمْ بِاللَّيْلِ وِتْرًا", "“Make witr the last of your prayer at night.”", "Bukhari 998"), "When the night is missed" to makeUp),
        "Steady and light" to listOf("Small and steady" to steady, "Religion is easy" to easy, "Everyone’s due" to rights, "Your body’s due" to body, "His own balance" to mine, "Looking back" to account, "For tomorrow" to tomorrow, "Coming back" to repent),
        "Quran" to listOf("It comes for its people" to Saying("اقْرَءُوا الْقُرْآنَ فَإِنَّهُ يَأْتِي يَوْمَ الْقِيَامَةِ شَفِيعًا لأَصْحَابِهِ", "“Read the Quran, for on the Day of Resurrection it comes as an intercessor for its companions.”", "Muslim 804"), "Keep revising" to refresh, "Learn and teach" to learn, "If it’s hard for you" to struggle,
            "Reviewing with Jibril" to Saying("كَانَ يَعْرِضُ عَلَى النَّبِيِّ صلى الله عليه وسلم الْقُرْآنَ كُلَّ عَامٍ مَرَّةً، فَعَرَضَ عَلَيْهِ مَرَّتَيْنِ فِي الْعَامِ الَّذِي قُبِضَ", "The Quran was reviewed with the Prophet once every year, and twice in the year he passed away.", "Bukhari 4998")),
        "Friday" to listOf("The best day" to Saying("خَيْرُ يَوْمٍ طَلَعَتْ عَلَيْهِ الشَّمْسُ يَوْمُ الْجُمُعَةِ", "“The best day the sun has risen on is Friday.”", "Muslim 854"), "Ghusl" to Saying("إِذَا جَاءَ أَحَدُكُمُ الْجُمُعَةَ فَلْيَغْتَسِلْ", "“When one of you comes to Jumu’ah, let him bathe.”", "Bukhari 877"),
            "Salawat" to Saying("فَأَكْثِرُوا عَلَىَّ مِنَ الصَّلَاةِ فِيهِ فَإِنَّ صَلَاتَكُمْ مَعْرُوضَةٌ عَلَىَّ", "“So send many blessings on me that day, for your blessings are shown to me.”", "Abu Dawud 1047"),
            "The hour" to Saying("فَالْتَمِسُوهَا آخِرَ سَاعَةٍ بَعْدَ الْعَصْرِ", "“Look for it in the last hour after Asr.”", "Abu Dawud 1048")),
        "Fasting" to listOf("Mondays and Thursdays" to Saying("تُعْرَضُ الأَعْمَالُ يَوْمَ الاِثْنَيْنِ وَالْخَمِيسِ فَأُحِبُّ أَنْ يُعْرَضَ عَمَلِي وَأَنَا صَائِمٌ", "“Deeds are shown on Monday and Thursday, and I love for mine to be shown while I’m fasting.”", "Tirmidhi 747"),
            "Three days a month" to Saying("أَوْصَانِي خَلِيلِي صلى الله عليه وسلم بِثَلَاثٍ صِيَامِ ثَلَاثَةِ أَيَّامٍ مِنْ كُلِّ شَهْرٍ، وَرَكْعَتَيِ الضُّحَى، وَأَنْ أُوتِرَ قَبْلَ أَنْ أَنَامَ", "Abu Hurairah said: “My close friend ﷺ advised me to do three things: fast three days of every month, pray two rakat of Duha, and pray witr before I sleep.”", "Bukhari 1981"),
            "The white days" to Saying("يَأْمُرُنَا أَنْ نَصُومَ الْبِيضَ ثَلَاثَ عَشْرَةَ وَأَرْبَعَ عَشْرَةَ وَخَمْسَ عَشْرَةَ", "He would tell us to fast the white days, the thirteenth, fourteenth and fifteenth.", "Abu Dawud 2449"),
            "Arafah" to Saying("صِيَامُ يَوْمِ عَرَفَةَ أَحْتَسِبُ عَلَى اللَّهِ أَنْ يُكَفِّرَ السَّنَةَ الَّتِي قَبْلَهُ وَالسَّنَةَ الَّتِي بَعْدَهُ", "“Fasting the day of Arafah, I hope from Allah that it wipes away the year before it and the year after it.”", "Muslim 1162"),
            "Ashura" to Saying("وَصِيَامُ يَوْمِ عَاشُورَاءَ أَحْتَسِبُ عَلَى اللَّهِ أَنْ يُكَفِّرَ السَّنَةَ الَّتِي قَبْلَهُ", "“Fasting the day of Ashura, I hope from Allah that it wipes away the year before it.”", "Muslim 1162"),
            "Suhoor" to Saying("تَسَحَّرُوا فَإِنَّ فِي السَّحُورِ بَرَكَةً", "“Eat suhoor, for there is barakah in it.”", "Bukhari 1923"), "Breaking the fast" to iftar),
        "Ramadan" to listOf("The month" to ramadan, "Fasting it" to Saying("مَنْ صَامَ رَمَضَانَ إِيمَانًا وَاحْتِسَابًا غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ", "“Whoever fasts Ramadan out of faith and hope for the reward, his past sins are forgiven.”", "Bukhari 38"),
            "Standing its nights" to Saying("مَنْ قَامَ رَمَضَانَ إِيمَانًا وَاحْتِسَابًا غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ", "“Whoever stands Ramadan in prayer out of faith and hope for the reward, his past sins are forgiven.”", "Bukhari 37"),
            "Laylat al-Qadr" to Saying("تَحَرَّوْا لَيْلَةَ الْقَدْرِ فِي الْوِتْرِ مِنَ الْعَشْرِ الأَوَاخِرِ مِنْ رَمَضَانَ", "“Look for Laylat al-Qadr in the odd nights of the last ten of Ramadan.”", "Bukhari 2017")),
        "Food" to listOf("Before eating" to eat, "After eating" to fed, "He never put food down" to Saying("مَا عَابَ النَّبِيُّ صلى الله عليه وسلم طَعَامًا قَطُّ، إِنِ اشْتَهَاهُ أَكَلَهُ، وَإِنْ كَرِهَهُ تَرَكَهُ", "The Prophet never criticized food. If he wanted it he ate it, and if he disliked it he left it.", "Bukhari 5409")),
        "Travel" to listOf("Shortening" to shorten, "Joining" to join, "Setting out" to journey, "Coming home" to Saying("كَانَ لَا يَقْدَمُ مِنْ سَفَرٍ إِلاَّ نَهَارًا فِي الضُّحَى فَإِذَا قَدِمَ بَدَأَ بِالْمَسْجِدِ فَصَلَّى فِيهِ رَكْعَتَيْنِ ثُمَّ جَلَسَ فِيهِ", "He would only return from a journey by day, in the late morning. He began with the masjid, prayed two rakat in it, then sat there.", "Muslim 716")))

    /** The text behind each thing in the library. */
    val library: Map<String, Saying> by lazy {
        val b = behind.flatMap { it.second }.toMap()
        mapOf("adhkar-am" to b.getValue("Sitting until sunrise"), "tilawah" to steady, "hifz" to refresh, "murajaah" to refresh, "family" to home, "duha" to b.getValue("Duha"), "qaylulah" to b.getValue("Midday rest"),
            "dua-asr" to b.getValue("After Asr"), "adhkar-pm" to b.getValue("The shape of the night"), "salawat" to b.getValue("Salawat"))
    }
}

/** A surah to sit with. [firm] means the link comes from the text itself or an authentic report, not from popular habit. */
data class Turn(val surah: Int, val name: String, val ar: String, val verse: String, val en: String, val why: String, val note: String, val firm: Boolean)

/**
 * The Quran for how he feels. A reminder, not a prescription, and the two kinds are kept apart on purpose:
 * most stories that promise a certain benefit from a certain surah are weak.
 */
object Hearts {
    val duha = Turn(93, "Ad-Duha", "مَا وَدَّعَكَ رَبُّكَ وَمَا قَلَىٰ", "93:3", "“Your Lord has not left you, and He is not displeased.”", "Revelation had paused, and people told the Prophet he’d been abandoned. This came as the answer.", "Bukhari 4983", true)
    val sharh = Turn(94, "Ash-Sharh", "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا", "94:5 to 6", "“With hardship comes ease. With hardship comes ease.”", "Said twice, to someone carrying a great deal.", "The verse says it plainly", true)
    val fatihah = Turn(1, "Al-Fatihah", "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ", "1:5", "“You alone we worship, and You alone we ask for help.”", "It puts the heart back in order, and a companion recited it for healing with the Prophet’s approval.", "Bukhari 5736", true)
    val yunus = Turn(21, "Al-Anbiya", "لَا إِلَٰهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ", "21:87", "“There is no god but You. Glory be to You. I was among the wrongdoers.”", "What Yunus said from inside the whale. The next verse says he was answered, and so are the believers.", "Tirmidhi 3505", true)
    val zumar = Turn(39, "Az-Zumar", "لَا تَقْنَطُوا مِنْ رَحْمَةِ اللَّهِ ۚ إِنَّ اللَّهَ يَغْفِرُ الذُّنُوبَ جَمِيعًا", "39:53", "“Do not despair of Allah’s mercy. Allah forgives all sins.”", "Spoken to those who went too far against themselves.", "The verse says it plainly", true)
    val talaq = Turn(65, "At-Talaq", "وَمَنْ يَتَّقِ اللَّهَ يَجْعَلْ لَهُ مَخْرَجًا ۝ وَيَرْزُقْهُ مِنْ حَيْثُ لَا يَحْتَسِبُ", "65:2 to 3", "“Whoever is mindful of Allah, He makes a way out for him, and provides for him from where he never expected.”", "For when there’s no way out that you can see.", "The verse says it plainly", true)
    val rad = Turn(13, "Ar-Ra’d", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ", "13:28", "“It is in the remembrance of Allah that hearts find rest.”", "It names what settles a heart.", "The verse says it plainly", true)
    val imran = Turn(3, "Al Imran", "وَالْكَاظِمِينَ الْغَيْظَ وَالْعَافِينَ عَنِ النَّاسِ", "3:134", "“Those who hold back their anger and pardon people.”", "Among the people it praises are those who had anger, and held it.", "The verse says it plainly", true)
    val ibrahim = Turn(14, "Ibrahim", "لَئِنْ شَكَرْتُمْ لَأَزِيدَنَّكُمْ", "14:7", "“If you are thankful, I will surely give you more.”", "A promise tied to thanks.", "The verse says it plainly", true)
    val baqarah = Turn(2, "Al-Baqarah", "يَا أَيُّهَا الَّذِينَ آمَنُوا اسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ", "2:153", "“O you who believe, seek help through patience and prayer.”", "Two things you can do right now.", "The verse says it plainly", true)

    val yusuf = Turn(12, "Yusuf", "إِنَّمَا أَشْكُو بَثِّي وَحُزْنِي إِلَى اللَّهِ", "12:86", "“I only complain of my grief and sorrow to Allah.”", "One long story of loss, patience and reunion.", "Much loved for grief. No authentic hadith tells you to recite it for that", false)
    val maryam = Turn(19, "Maryam", "وَهُزِّي إِلَيْكِ بِجِذْعِ النَّخْلَةِ تُسَاقِطْ عَلَيْكِ رُطَبًا جَنِيًّا", "19:25", "“Shake the trunk of the palm toward you, and it will drop fresh ripe dates on you.”", "She was alone, and looked after.", "A popular choice for loneliness, by its theme", false)
    val rahman = Turn(55, "Ar-Rahman", "فَبِأَيِّ آلَاءِ رَبِّكُمَا تُكَذِّبَانِ", "55:13", "“Which of your Lord’s favors will you both deny?”", "It lists gift after gift.", "A popular choice for gratitude, by its theme", false)
    val mulk = Turn(67, "Al-Mulk", "الَّذِي خَلَقَ الْمَوْتَ وَالْحَيَاةَ لِيَبْلُوَكُمْ أَيُّكُمْ أَحْسَنُ عَمَلًا", "67:2", "“He created death and life to test which of you is best in deeds.”", "It gives things their real size.", "That it intercedes for its reader is hasan, Tirmidhi 2891. Some other promises about it are weak", false)
    val kahf = Turn(18, "Al-Kahf", "رَبَّنَا آتِنَا مِنْ لَدُنْكَ رَحْمَةً وَهَيِّئْ لَنَا مِنْ أَمْرِنَا رَشَدًا", "18:10", "“Our Lord, give us mercy from Yourself, and guide us rightly through our affair.”", "Four stories, four tests: faith, wealth, knowledge and power.", "Memorizing its first ten verses guards from the Dajjal, Muslim 809. Using it for confusion is by theme", false)
    val yasin = Turn(36, "Ya-Sin", "سَلَامٌ قَوْلًا مِنْ رَبٍّ رَحِيمٍ", "36:58", "“Peace, a word from a merciful Lord.”", "It speaks of mercy and the life after.", "That it’s the heart of the Quran is a weak report", false)

    /** Feeling, then where to turn. The firm ones come first. */
    val all: List<Pair<String, List<Turn>>> = listOf(
        "Anxious" to listOf(rad, sharh, yunus), "Sad" to listOf(duha, sharh, yusuf), "Overwhelmed" to listOf(sharh, baqarah, fatihah), "Guilty" to listOf(zumar, yunus),
        "Alone" to listOf(duha, maryam), "Angry" to listOf(imran, rad), "Stuck" to listOf(talaq, yunus, kahf), "Grieving" to listOf(baqarah, yusuf, yasin), "Afraid" to listOf(rad, fatihah, mulk), "Grateful" to listOf(ibrahim, rahman))
    const val CARE = "All healing is from Allah. This is a reminder, and it doesn’t replace talking to someone you trust, a doctor or a counselor."
}

/** Which surah a page of the Madani mushaf opens in. */
object Mushaf {
    private val START = intArrayOf(1, 2, 50, 77, 106, 128, 151, 177, 187, 208, 221, 235, 249, 255, 262, 267, 282, 293, 305, 312, 322, 332, 342, 350, 359, 367, 377, 385, 396, 404,
        411, 415, 418, 428, 434, 440, 446, 453, 458, 467, 477, 483, 489, 496, 499, 502, 507, 511, 515, 518, 520, 523, 526, 528, 531, 534, 537, 542, 545, 549,
        551, 553, 554, 556, 558, 560, 562, 564, 566, 568, 570, 572, 574, 575, 577, 578, 580, 582, 583, 585, 586, 587, 587, 589, 590, 591, 591, 592, 593, 594,
        595, 595, 596, 596, 597, 597, 598, 598, 599, 599, 600, 600, 601, 601, 601, 602, 602, 602, 603, 603, 603, 604, 604, 604)
    private val NAMES = ("الفاتحة,البقرة,آل عمران,النساء,المائدة,الأنعام,الأعراف,الأنفال,التوبة,يونس,هود,يوسف,الرعد,إبراهيم,الحجر,النحل,الإسراء,الكهف,مريم,طه,الأنبياء,الحج,المؤمنون,النور,الفرقان,الشعراء,النمل,القصص,العنكبوت,الروم," +
        "لقمان,السجدة,الأحزاب,سبأ,فاطر,يس,الصافات,ص,الزمر,غافر,فصلت,الشورى,الزخرف,الدخان,الجاثية,الأحقاف,محمد,الفتح,الحجرات,ق,الذاريات,الطور,النجم,القمر,الرحمن,الواقعة,الحديد,المجادلة,الحشر,الممتحنة," +
        "الصف,الجمعة,المنافقون,التغابن,الطلاق,التحريم,الملك,القلم,الحاقة,المعارج,نوح,الجن,المزمل,المدثر,القيامة,الإنسان,المرسلات,النبأ,النازعات,عبس,التكوير,الانفطار,المطففين,الانشقاق,البروج,الطارق,الأعلى,الغاشية,الفجر,البلد," +
        "الشمس,الليل,الضحى,الشرح,التين,العلق,القدر,البينة,الزلزلة,العاديات,القارعة,التكاثر,العصر,الهمزة,الفيل,قريش,الماعون,الكوثر,الكافرون,النصر,المسد,الإخلاص,الفلق,الناس").split(',')
    val size get() = minOf(START.size, NAMES.size)
    fun surah(page: Int): String = NAMES[START.indexOfLast { it <= page.coerceIn(1, 604) }.coerceAtLeast(0)]
    internal val valid get() = START.size == 114 && NAMES.size == 114 && START.toList() == START.sorted()
}

/** The eight stretches of a day that phone time is counted in. */
object Parts {
    val NAMES = listOf("Fajr", "Morning", "Noon", "Dhuhr", "Asr", "Maghrib", "Isha", "Late")
    /** For sentences: "Most of it was after Isha." */
    val WHEN = listOf("after Fajr", "in the morning", "before Dhuhr", "after Dhuhr", "after Asr", "after Maghrib", "after Isha", "after your bedtime")

    fun of(t: Long, d: DayShape): Int {
        val s = d.slots; val mid = (d.sunrise + s[1].adhan) / 2
        return when { t < d.wake - 90 * MIN -> 7; t < d.sunrise -> 0; t < mid -> 1; t < s[1].adhan -> 2; t < s[2].adhan -> 3; t < s[3].adhan -> 4; t < s[4].adhan -> 5; t < d.bed -> 6; else -> 7 }
    }
}
