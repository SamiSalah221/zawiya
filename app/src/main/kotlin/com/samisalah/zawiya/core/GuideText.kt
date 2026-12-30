package com.samisalah.zawiya.core

/*
 * Made by tools/guide.py. Change tools/guide.json and run the script, not this file.
 * Every Arabic line was checked against the hadith databases or the Tanzil text. No scholar has read these steps yet.
 *
 * The Quran text in this file is the Tanzil Project’s, with its notice:
 *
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
object GuideText {
    /** al-Fatihah from its second verse, and the bismillah that is its first. */
    val bismillah: Said = Said("say-43ffde22", listOf(Chunk("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "In the name of Allah, the Most Merciful, the Giver of mercy.")), 1)

    val steps: Map<String, GuideStep> by lazy { listOf(
        step("welcome", "You are starting clean", "Nothing from before is held against you. You do not make up any prayer from before you became Muslim.",
            "",
            listOf(),
            listOf(Cited("Muslim 121", "The Prophet ﷺ told a man that Islam wipes out what came before it."))),
        step("one-thing", "One thing at a time", "The shahadah comes first, then the five prayers. The rest is learned after, step by step.",
            "",
            listOf(),
            listOf(Cited("Bukhari 1496", "When the Prophet ﷺ sent Mu’adh to teach people, he told him to start with the shahadah, then tell them of five prayers each day and night."), Cited("Bukhari 39", "The Prophet ﷺ said the religion is ease, and whoever makes it too hard for himself will be overcome. So aim for what is right, come close, and be glad."))),
        step("private", "Your safety comes first", "If telling people could put you in danger or cost you your home, you may keep it to yourself for now. Turn the sounds off and pray somewhere quiet.",
            "",
            listOf(),
            listOf(Cited("Bukhari 3522", "Abu Dharr accepted Islam in Makkah at a dangerous time, and the Prophet ﷺ told him to keep it quiet and go home for now."))),
        step("guide", "You may follow a guide while you learn", "Pray with the words in front of you, on a phone or paper where you can see them. You will need them less each week.",
            "Scholars differ on reading during prayer, mostly on holding a copy of the Quran. Many allow it when there is a need.",
            listOf(),
            listOf()),
        step("start-now", "Start with the next prayer", "When the next prayer time comes, pray it as well as you can. You do not have to know everything first.",
            "",
            listOf(),
            listOf(Cited("Quran 2:286", "Allah does not ask of a soul more than it can carry."))),
        step("full-bath", "When you need a full bath instead", "After sex or a release of fluid in sleep or awake, and when a period or the bleeding after birth ends, take a full bath (ghusl) before praying.",
            "",
            listOf(),
            listOf(Cited("Quran 5:6", "If you are in a state of major impurity, purify yourselves."))),
        step("breaks-sure", "What breaks wudu", "After the toilet, passing wind or deep sleep, make wudu again before praying. If you only doubt it, your wudu still counts.",
            "Scholars differ on how deep a sleep must be to break it.",
            listOf(),
            listOf(Cited("Bukhari 135", "Passing wind breaks wudu."), Cited("Bukhari 177", "Do not leave your prayer over a doubt, unless you hear a sound or smell something."), Cited("Abu Dawud 203", "Whoever sleeps should make wudu.", true))),
        step("clothes-men", "What to wear: men", "Clean clothes that cover at least from the navel to the knees, with something over the shoulders.",
            "Scholars differ on whether covering the shoulders is required or recommended.",
            listOf(),
            listOf(Cited("Bukhari 359", "None of you should pray in one cloth with nothing on the shoulders."), Cited("Quran 7:31", "Dress well at every place of prayer."))),
        step("clothes-women", "What to wear: women", "Loose clothes that cover the whole body and hair. The face and hands stay uncovered.",
            "Most scholars say the feet are covered too. The Hanafi school does not require it.",
            listOf(),
            listOf(Cited("Abu Dawud 641", "Allah does not accept the prayer of a grown woman without a head cover."))),
        step("intention", "Intend it", "Know in your heart that you are washing for prayer. Nothing is said for this.",
            "The Hanafi school holds wudu is valid without the intention, though it is better with it.",
            listOf(),
            listOf(Cited("Bukhari 1", "Deeds are by their intentions."))),
        step("bismillah", "Say bismillah", "Say it once before you start.",
            "The Hanbali school holds it is required when you remember. Most others hold it is recommended.",
            listOf(Said("say-e04227e7", listOf(Chunk("بِسْمِ اللَّهِ", "In the name of Allah.")), 1)),
            listOf(Cited("Abu Dawud 101", "There is no wudu for the one who does not mention Allah’s name over it."))),
        step("hands", "Wash your hands", "Wash both hands to the wrists, between the fingers too. Three times.",
            "",
            listOf(),
            listOf(Cited("Bukhari 164", "Uthman washed this way, step by step, and said he saw the Prophet ﷺ make wudu like it."))),
        step("mouth", "Rinse your mouth and nose", "Take water into your mouth and spit it out. Sniff a little into your nose and blow it out, up to three times each.",
            "The Hanbali school holds rinsing the mouth and nose is required. Most others hold it is recommended.",
            listOf(),
            listOf(Cited("Bukhari 164", "Part of the same report."))),
        step("face", "Wash your face", "From the hairline to the chin, and from ear to ear. Once is enough, three times is better.",
            "",
            listOf(),
            listOf(Cited("Bukhari 164", "Part of the same report."), Cited("Quran 5:6", "Wash your faces."))),
        step("arms", "Wash your arms", "Right arm then left, from the fingertips to past the elbow. Once is enough, three times is better.",
            "",
            listOf(),
            listOf(Cited("Bukhari 164", "Part of the same report."))),
        step("head", "Wipe your head", "With wet hands, wipe once from the front of your head to the back and return. Then wipe inside and behind your ears.",
            "Scholars differ on how much of the head must be wiped, and on whether wiping the ears is required.",
            listOf(),
            listOf(Cited("Bukhari 185", "The Prophet ﷺ wiped his head from the front to the back and returned."))),
        step("feet", "Wash your feet", "Right foot then left, up over the ankles, between the toes too. Once is enough, three times is better.",
            "",
            listOf(),
            listOf(Cited("Bukhari 164", "Part of the same report."))),
        step("after-wudu", "Finish with the shahadah", "Say these words after you finish.",
            "",
            listOf(Said("say-52cefa8d", listOf(Chunk("أَشْهَدُ أَنْ لَا إِلَهَ إِلَّا اللَّهُ", "I bear witness that there is no god but Allah,"), Chunk("وَأَنَّ مُحَمَّدًا عَبْدُ اللَّهِ وَرَسُولُهُ", "and that Muhammad is the servant of Allah and His Messenger.")), 1)),
            listOf(Cited("Muslim 234", "Whoever makes wudu well and then says this, the gates of Paradise are opened to him."))),
        step("p-intend", "Stand and intend", "Stand facing the qiblah and know which prayer you are about to pray. Nothing is said for this.",
            "",
            listOf(),
            listOf(Cited("Bukhari 1", "Deeds are by their intentions."))),
        step("p-open", "Raise your hands and begin", "Raise your hands to shoulder height and say the words. The prayer has started, so do not talk or eat until the end.",
            "",
            listOf(Said("say-38d2a0f6", listOf(Chunk("اللَّهُ أَكْبَرُ", "Allah is the greatest.")), 1)),
            listOf(Cited("Bukhari 757", "The Prophet ﷺ taught a man: when you stand to pray, say the takbir."), Cited("Bukhari 735", "He raised his hands level with his shoulders when he opened the prayer."), Cited("Muslim 537", "Ordinary talk does not belong in the prayer."))),
        step("p-hands", "Fold your hands", "Put your right hand over your left hand or forearm, on your body. Look at the spot where your forehead will go.",
            "Scholars differ on where the hands rest, and many Malikis leave them at the sides.",
            listOf(),
            listOf(Cited("Bukhari 740", "People were told to place the right hand on the left forearm in prayer."))),
        step("p-start", "An opening praise", "Say this quietly, in the first rakah only.",
            "Other opening words are reported too, and the Maliki school does not say one in obligatory prayers.",
            listOf(Said("say-b31dbef1", listOf(Chunk("سُبْحَانَكَ اللَّهُمَّ وَبِحَمْدِكَ", "Glory be to You, O Allah, and praise be to You."), Chunk("وَتَبَارَكَ اسْمُكَ وَتَعَالَى جَدُّكَ", "Blessed is Your name, high is Your majesty,"), Chunk("وَلَا إِلَهَ غَيْرُكَ", "and there is no god but You.")), 1)),
            listOf(Cited("Abu Dawud 776", "This is what the Prophet ﷺ said when he opened the prayer."))),
        step("p-refuge", "Seek refuge and name Allah", "Before reciting, say these two lines quietly.",
            "Scholars differ on whether the second line is a verse of al-Fatihah, and whether it is said aloud.",
            listOf(Said("say-3f5df472", listOf(Chunk("أَعُوذُ بِاللَّهِ مِنَ الشَّيْطَانِ الرَّجِيمِ", "I seek refuge in Allah from the rejected devil.")), 1), Said("say-43ffde22", listOf(Chunk("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "In the name of Allah, the Most Merciful, the Giver of mercy.")), 1)),
            listOf(Cited("Quran 16:98", "When you recite the Quran, seek refuge in Allah from the rejected devil."))),
        step("p-fatihah", "Recite al-Fatihah", "Recite it standing, in every rakah. Take your time, one line at a time.",
            "Scholars differ on whether someone praying behind an imam recites it too.",
            listOf(Said("say-ae3e36a7", listOf(Chunk("الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ", "All praise is for Allah, Lord of all worlds."), Chunk("الرَّحْمَٰنِ الرَّحِيمِ", "The Most Merciful, the Giver of mercy."), Chunk("مَالِكِ يَوْمِ الدِّينِ", "Master of the Day of Judgment."), Chunk("إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ", "You alone we worship, and You alone we ask for help."), Chunk("اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ", "Guide us on the straight path,"), Chunk("صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ", "the path of those You have blessed, not of those who earned anger, nor of those who went astray.")), 1)),
            listOf(Cited("Bukhari 756", "There is no prayer for the one who does not recite al-Fatihah."))),
        step("p-not-yet", "If you do not know al-Fatihah yet", "Until you learn it, say these words in its place. Start learning al-Fatihah today.",
            "Some scholars also say: if you know even one verse of al-Fatihah, repeat it.",
            listOf(Said("say-dc27257a", listOf(Chunk("سُبْحَانَ اللَّهِ", "Glory be to Allah."), Chunk("وَالْحَمْدُ لِلَّهِ", "All praise is for Allah."), Chunk("وَلَا إِلَهَ إِلَّا اللَّهُ", "There is no god but Allah."), Chunk("وَاللَّهُ أَكْبَرُ", "Allah is the greatest."), Chunk("وَلَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ", "There is no power and no strength except with Allah.")), 1)),
            listOf(Cited("Abu Dawud 832", "A man said he could not memorise anything from the Quran, and the Prophet ﷺ gave him these words to say instead."), Cited("Tirmidhi 302", "Teaching a man how to pray, the Prophet ﷺ said: if you know some Quran, recite it, and if not, praise Allah, say He is the greatest, and say there is no god but Him."))),
        step("p-amin", "Say amin", "After al-Fatihah, say amin.",
            "Some schools say it aloud in the loud prayers, others quietly.",
            listOf(Said("say-68c21c49", listOf(Chunk("آمِينَ", "O Allah, answer.")), 1)),
            listOf(Cited("Muslim 410", "When the imam says amin, say amin."))),
        step("p-surah", "A surah or some verses", "In the first two rakat, say bismillah quietly, then a short surah or a few verses. Until you know one, al-Fatihah alone is enough.",
            "The Hanafi school holds that adding some verses is required.",
            listOf(Said("say-43ffde22", listOf(Chunk("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "In the name of Allah, the Most Merciful, the Giver of mercy.")), 1), Said("say-5874a261", listOf(Chunk("قُلْ هُوَ اللَّهُ أَحَدٌ", "Say: He is Allah, the One."), Chunk("اللَّهُ الصَّمَدُ", "Allah, the One everything depends on."), Chunk("لَمْ يَلِدْ وَلَمْ يُولَدْ", "He has no child and was not born."), Chunk("وَلَمْ يَكُنْ لَهُ كُفُوًا أَحَدٌ", "And there is nothing equal to Him.")), 1)),
            listOf(Cited("Bukhari 759", "The Prophet ﷺ recited al-Fatihah and a surah in each of the first two rakat."), Cited("Bukhari 772", "Abu Hurayrah said that if you add nothing to al-Fatihah, it is enough."))),
        step("p-ruku", "Bow", "Say Allahu akbar and bow, back flat and hands on your knees. Stay still and say the words, three times is good.",
            "Saying it once is required in the Hanbali school. Others hold it is recommended. The stillness is required for most.",
            listOf(Said("say-38d2a0f6", listOf(Chunk("اللَّهُ أَكْبَرُ", "Allah is the greatest.")), 1), Said("say-37c9aff1", listOf(Chunk("سُبْحَانَ رَبِّيَ الْعَظِيمِ", "Glory be to my Lord, the Most Great.")), 3)),
            listOf(Cited("Bukhari 757", "Bow until you are still in your bowing."), Cited("Abu Dawud 871", "This is what the Prophet ﷺ said while bowing."), Cited("Bukhari 803", "Abu Hurayrah said Allahu akbar as he moved through the prayer, as the Prophet ﷺ did."))),
        step("p-rise", "Rise from bowing", "Say the first line as you come up. Stand fully straight and still, then say the second.",
            "",
            listOf(Said("say-bdb0272c", listOf(Chunk("سَمِعَ اللَّهُ لِمَنْ حَمِدَهُ", "Allah hears the one who praises Him.")), 1), Said("say-7052f581", listOf(Chunk("اللَّهُمَّ رَبَّنَا وَلَكَ الْحَمْدُ", "O Allah, our Lord, and Yours is all praise.")), 1)),
            listOf(Cited("Bukhari 757", "Rise until you stand straight."), Cited("Bukhari 795", "These are the Prophet’s ﷺ words on rising."))),
        step("p-sujud", "Prostrate", "Say Allahu akbar and go down on your forehead and nose, palms, knees and toes, elbows off the floor. Stay still and say the words.",
            "Scholars differ on whether hands or knees go down first, and many teach women to stay more closed in.",
            listOf(Said("say-38d2a0f6", listOf(Chunk("اللَّهُ أَكْبَرُ", "Allah is the greatest.")), 1), Said("say-e803345e", listOf(Chunk("سُبْحَانَ رَبِّيَ الأَعْلَى", "Glory be to my Lord, the Most High.")), 3)),
            listOf(Cited("Bukhari 812", "Prostrate on seven bones: the forehead and nose, the hands, the knees and the ends of the feet."), Cited("Abu Dawud 871", "This is what the Prophet ﷺ said while prostrating."))),
        step("p-between", "Sit between the two", "Say Allahu akbar, sit up on your left foot and rest still. Then say the words.",
            "The sitting is required. Saying these words is required in the Hanbali school and recommended for others.",
            listOf(Said("say-38d2a0f6", listOf(Chunk("اللَّهُ أَكْبَرُ", "Allah is the greatest.")), 1), Said("say-89c5087a", listOf(Chunk("رَبِّ اغْفِرْ لِي رَبِّ اغْفِرْ لِي", "My Lord, forgive me. My Lord, forgive me.")), 1)),
            listOf(Cited("Bukhari 757", "Rise until you sit still."), Cited("Abu Dawud 874", "This is what the Prophet ﷺ said between the two prostrations."))),
        step("p-sujud-2", "Prostrate again", "Say Allahu akbar and prostrate a second time, the same as before. That completes one rakah.",
            "",
            listOf(Said("say-38d2a0f6", listOf(Chunk("اللَّهُ أَكْبَرُ", "Allah is the greatest.")), 1), Said("say-e803345e", listOf(Chunk("سُبْحَانَ رَبِّيَ الأَعْلَى", "Glory be to my Lord, the Most High.")), 3)),
            listOf(Cited("Bukhari 757", "Then do that in your whole prayer."))),
        step("p-second", "Stand for the second rakah", "Say Allahu akbar, stand, and do it all again from al-Fatihah to the second prostration. Leave out the opening praise.",
            "",
            listOf(Said("say-38d2a0f6", listOf(Chunk("اللَّهُ أَكْبَرُ", "Allah is the greatest.")), 1)),
            listOf(Cited("Bukhari 759", "The second rakah also has al-Fatihah and a surah, a little shorter."))),
        step("p-tashahhud", "Sit and say the tashahhud", "After the second rakah, say Allahu akbar and sit. Rest your hands on your thighs or knees and raise your right index finger.",
            "Other wordings are sound too. Scholars differ on moving the finger, and on how the feet are placed.",
            listOf(Said("say-38d2a0f6", listOf(Chunk("اللَّهُ أَكْبَرُ", "Allah is the greatest.")), 1), Said("say-f3b8bffe", listOf(Chunk("التَّحِيَّاتُ لِلَّهِ", "All greetings,"), Chunk("وَالصَّلَوَاتُ وَالطَّيِّبَاتُ", "prayers and good words are for Allah."), Chunk("السَّلَامُ عَلَيْكَ أَيُّهَا النَّبِيُّ وَرَحْمَةُ اللَّهِ وَبَرَكَاتُهُ", "Peace be on you, O Prophet, and the mercy of Allah and His blessings."), Chunk("السَّلَامُ عَلَيْنَا وَعَلَى عِبَادِ اللَّهِ الصَّالِحِينَ", "Peace be on us and on the good servants of Allah."), Chunk("أَشْهَدُ أَنْ لَا إِلَهَ إِلَّا اللَّهُ", "I bear witness that there is no god but Allah,"), Chunk("وَأَشْهَدُ أَنَّ مُحَمَّدًا عَبْدُهُ وَرَسُولُهُ", "and I bear witness that Muhammad is His servant and His Messenger.")), 1)),
            listOf(Cited("Bukhari 831", "The Prophet ﷺ taught his companions to say these words when sitting in prayer."), Cited("Muslim 579", "He placed his hands on his thighs and pointed with his finger."))),
        step("p-salawat", "Ask blessings on the Prophet", "In the last sitting, after the tashahhud, say this.",
            "The Shafi’i and Hanbali schools hold it is required. The Hanafi and Maliki schools hold it is recommended.",
            listOf(Said("say-4d21b110", listOf(Chunk("اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ", "O Allah, send blessings on Muhammad"), Chunk("وَعَلَى آلِ مُحَمَّدٍ", "and on the family of Muhammad,"), Chunk("كَمَا صَلَّيْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ", "as You sent blessings on Ibrahim and on the family of Ibrahim."), Chunk("إِنَّكَ حَمِيدٌ مَجِيدٌ", "You are Praised, Glorious."), Chunk("اللَّهُمَّ بَارِكْ عَلَى مُحَمَّدٍ", "O Allah, bless Muhammad"), Chunk("وَعَلَى آلِ مُحَمَّدٍ", "and the family of Muhammad,"), Chunk("كَمَا بَارَكْتَ عَلَى إِبْرَاهِيمَ", "as You blessed Ibrahim"), Chunk("وَعَلَى آلِ إِبْرَاهِيمَ", "and the family of Ibrahim."), Chunk("إِنَّكَ حَمِيدٌ مَجِيدٌ", "You are Praised, Glorious.")), 1)),
            listOf(Cited("Bukhari 3370", "The companions asked how to send blessings on him, and he taught them these words."))),
        step("p-dua", "Ask for protection", "Before the end, you may say this, and then ask Allah for anything in your own words.",
            "Scholars differ on making your own dua in a language other than Arabic inside the prayer.",
            listOf(Said("say-fa212852", listOf(Chunk("اللَّهُمَّ إِنِّي أَعُوذُ بِكَ مِنْ عَذَابِ جَهَنَّمَ", "O Allah, I seek refuge in You from the punishment of Hell,"), Chunk("وَمِنْ عَذَابِ الْقَبْرِ", "from the punishment of the grave,"), Chunk("وَمِنْ فِتْنَةِ الْمَحْيَا وَالْمَمَاتِ", "from the trials of life and death,"), Chunk("وَمِنْ شَرِّ فِتْنَةِ الْمَسِيحِ الدَّجَّالِ", "and from the evil of the trial of the false messiah.")), 1)),
            listOf(Cited("Muslim 588", "When one of you finishes the tashahhud, let him seek refuge from four things."))),
        step("p-salam", "Give the salam", "Turn your head to the right and say it, then to the left and say it again. Your prayer is complete.",
            "Most scholars hold the first salam is the required one. Some hold both are.",
            listOf(Said("say-1e592f20", listOf(Chunk("السَّلَامُ عَلَيْكُمْ وَرَحْمَةُ اللَّهِ", "Peace be on you, and the mercy of Allah.")), 2)),
            listOf(Cited("Abu Dawud 996", "The Prophet ﷺ gave salam to his right and his left with these words."))),
        step("p-three", "", "",
            "",
            listOf(),
            listOf(Cited("Bukhari 776", "In the later rakat the Prophet ﷺ recited al-Fatihah only."), Cited("Bukhari 828", "A companion described the Prophet’s ﷺ sitting after two rakat and at the end."))),
        step("p-four", "", "",
            "",
            listOf(),
            listOf(Cited("Bukhari 776", "In the later two rakat the Prophet ﷺ recited al-Fatihah only."))),
        step("p-loud", "", "On your own, reading the loud ones quietly is fine.",
            "",
            listOf(),
            listOf(Cited("Bukhari 772", "Every prayer has recitation. What the Prophet ﷺ let them hear, they recite aloud, and what he kept quiet, they keep quiet."))),
    ).associateBy { it.id } }

    private fun step(id: String, title: String, text: String, differ: String, said: List<Said>, cited: List<Cited>) = GuideStep(id, title, text, differ, said, cited)
}
