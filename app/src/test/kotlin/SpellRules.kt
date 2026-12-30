import com.samisalah.zawiya.core.*

/** How the Arabic is said, in the letters of the person's own language. */
fun spellRules() {
    fun check(lang: Lang, cases: List<Pair<String, String>>) { for ((ar, said) in cases) eq(Spell.say(ar, lang), said, "$lang $ar") }

    // English: the same sounds as the transliteration in Fortress of the Muslim (Hisn al-Muslim), sunnah.com/hisn
    check(Lang.EN, listOf(
        "قُلْ هُوَ اللَّهُ أَحَدٌ" to "Qul huwallaahu aḥad", // 112:1
        "اللَّهُ الصَّمَدُ" to "Allaahuṣ-ṣamad", // 112:2
        "لَمْ يَلِدْ وَلَمْ يُولَدْ" to "Lam yalid walam yoolad", // 112:3
        "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ" to "Walam yakun lahu kufuwan aḥad", // 112:4
        "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ" to "Qul a‘oodhu birabbil-falaq", // 113:1
        "مِن شَرِّ مَا خَلَقَ" to "Min sharri maa khalaq", // 113:2
        "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ" to "Wamin sharri ghaasiqin idhaa waqab", // 113:3
        "وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ" to "Wamin sharrin-naffaathaati fil-‘uqad", // 113:4
        "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ" to "Wamin sharri ḥaasidin idhaa ḥasad", // 113:5
        "قُلْ أَعُوذُ بِرَبِّ النَّاسِ" to "Qul a‘oodhu birabbin-naas", // 114:1
        "مَلِكِ النَّاسِ" to "Malikin-naas", // 114:2
        "إِلَٰهِ النَّاسِ" to "Ilaahin-naas", // 114:3
        "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ" to "Min sharril-waswaasil-khannaas", // 114:4
        "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ" to "Al-ladhee yuwaswisu fee ṣudoorin-naas", // 114:5
        "مِنَ الْجِنَّةِ وَالنَّاسِ" to "Minal-jinnati wan-naas", // 114:6
        "أَسْتَغْفِرُ اللَّهَ" to "Astaghfirullaah", // forgive
        "سُبْحَانَ اللَّهِ" to "Subḥaanallaah", // subhan
        "الْحَمْدُ لِلَّهِ" to "Al-ḥamdu lillaah", // hamd
        "اللَّهُ أَكْبَرُ" to "Allaahu akbar", // akbar
        "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ" to "Laa ilaaha illallaahu waḥdahu laa shareeka lahu lahul-mulku walahul-ḥamdu wahuwa ‘alaa kulli shay’in qadeer", // tamam
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ" to "Allaahumma a‘innee ‘alaa dhikrika washukrika waḥusni ‘ibaadatik", // help-me
        "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ، أَصْلِحْ لِي شَأْنِي كُلَّهُ، وَلَا تَكِلْنِي إِلَى نَفْسِي طَرْفَةَ عَيْنٍ" to "Yaa ḥayyu yaa qayyoomu biraḥmatika astagheeth, aṣliḥ lee sha’nee kullah, walaa takilnee ilaa nafsee ṭarfata ‘ayn", // living
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ" to "Subḥaanallaahi wabiḥamdih", // glory
        "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ" to "A‘oodhu bikalimaatillaahit-taammaati min sharri maa khalaq", // words
        "اللَّهُمَّ قِنِي عَذَابَكَ يَوْمَ تَبْعَثُ عِبَادَكَ" to "Allaahumma qinee ‘adhaabaka yawma tab‘athu ‘ibaadak", // cheek
        "الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ" to "Al-ḥamdu lillaahil-ladhee aḥyaanaa ba‘da maa amaatanaa wa’ilayhin-nushoor", // waking
        "اللَّهُمَّ افْتَحْ لِي أَبْوَابَ رَحْمَتِكَ" to "Allaahumma-ftaḥ lee abwaaba raḥmatik", // doors
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ مِنْ فَضْلِكَ" to "Allaahumma innee as’aluka min faḍlik", // leaving
    ))

    // Turkish: the same letters as Tanzil's Turkish transliteration, tanzil.net/trans/tr.transliteration, written the everyday way
    check(Lang.TR, listOf(
        "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ" to "Bismillâhir-rahmânir-rahîm", // 1:1
        "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ" to "El-hamdü lillâhi rabbil-’âlemîn", // 1:2
        "الرَّحْمَٰنِ الرَّحِيمِ" to "Er-rahmânir-rahîm", // 1:3
        "مَالِكِ يَوْمِ الدِّينِ" to "Mâliki yevmid-dîn", // 1:4
        "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ" to "İyyâke na’büdü ve’iyyâke neste’în", // 1:5
        "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ" to "İhdines-sırâtal-müstekîm", // 1:6
        "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ" to "Sırâtal-lezîne en’amte ’aleyhim gayril-mağdûbi ’aleyhim veled-dâllîn", // 1:7
        "اللَّهُ الصَّمَدُ" to "Allâhüs-samed", // 112:2
        "لَمْ يَلِدْ وَلَمْ يُولَدْ" to "Lem yelid velem yûled", // 112:3
        "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ" to "Kul e’ûzü birabbil-felek", // 113:1
        "مِن شَرِّ مَا خَلَقَ" to "Min şerri mâ halek", // 113:2
        "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ" to "Vemin şerri gâsikın izâ vekab", // 113:3
        "وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ" to "Vemin şerrin-neffâsâti fil-’ükad", // 113:4
        "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ" to "Vemin şerri hâsidin izâ hased", // 113:5
        "قُلْ أَعُوذُ بِرَبِّ النَّاسِ" to "Kul e’ûzü birabbin-nâs", // 114:1
        "مَلِكِ النَّاسِ" to "Melikin-nâs", // 114:2
        "إِلَٰهِ النَّاسِ" to "İlâhin-nâs", // 114:3
        "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ" to "Min şerril-vesvâsil-hannâs", // 114:4
        "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ" to "El-lezî yüvesvisü fî sudûrin-nâs", // 114:5
        "مِنَ الْجِنَّةِ وَالنَّاسِ" to "Minel-cinneti ven-nâs", // 114:6
        "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا" to "Fe’inne me’al-’üsri yüsrâ", // 94:5
    ))

    // Spanish: the same sounds as La fortaleza del musulmán, translated by Muhammad Isa García, which writes j for ha and y for jim
    check(Lang.ES, listOf(
        "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ" to "Qul a‘uudhu birabbil-falaq", // 113:1
        "قُلْ أَعُوذُ بِرَبِّ النَّاسِ" to "Qul a‘uudhu birabbin-naas", // 114:1
        "سُبْحَانَ اللَّهِ" to "Subjaanallaah", // subhan
        "الْحَمْدُ لِلَّهِ" to "Al-jamdu lillaah", // hamd
        "اللَّهُ أَكْبَرُ" to "Allaahu akbar", // akbar
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ" to "Allaahumma a‘innii ‘alaa dhikrika washukrika wajusni ‘ibaadatik", // help-me
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ مِنْ فَضْلِكَ" to "Allaahumma innii as’aluka min faḍlik", // leaving
    ))
    // one rule at a time
    val basm = "بِسْمِ اللَّهِ"
    eq(Spell.say("الم", Lang.EN), "Alif laam meem", "the opening letters by name")
    eq(Spell.say("الم", Lang.TR), "Elif lâm mîm", "and in Turkish")
    eq(Spell.say("$basm ۝١ $basm", Lang.EN), "Bismillaah · bismillaah", "a verse number is left out, and is a stop")
    eq(Spell.say("﴿$basm﴾", Lang.EN), "Bismillaah", "brackets around a verse")
    eq(Spell.say("$basm، $basm.", Lang.EN), "Bismillaah, bismillaah.", "commas and periods stay, and are stops")
    eq(Spell.say("الرَّحْمَٰنِ الرَّحِيمِ", Lang.EN), "Ar-raḥmaanir-raḥeem", "a sun letter keeps both its letters")
    eq(Spell.say("لَا إِلَهَ", Lang.EN), "Laa ilaah", "the long a the hadith books leave unwritten")
    eq(Spell.say("هَذَا", Lang.EN), "Haadhaa", "and in this word")
    eq(Spell.say("الصَّلَاةِ", Lang.EN), "Aṣ-ṣalaah", "ta marbuta at a stop")
    eq(Spell.say("الصَّلَاةُ عَلَى", Lang.EN), "Aṣ-ṣalaatu ‘alaa", "ta marbuta going on")
    eq(Spell.say("الْقُرْآنَ", Lang.EN), "Al-qur’aan", "a moon letter, and madd")
    eq(Spell.say("رَبِّ الْعَالَمِينَ", Lang.EN), "Rabbil-‘aalameen", "the silent alif when joined")
    eq(Spell.say("فِي الْأَرْضِ", Lang.EN), "Fil-’arḍ", "a long vowel is cut short before it")
    eq(Spell.say("مُحَمَّدٌ رَسُولُ", Lang.ES), "Mujammadun rasuul", "tanwin going on")
    eq(Spell.say("شَيْئًا", Lang.EN), "Shay’aa", "tanwin fath at a stop")
    eq(Spell.say("مِنْ شَرِّ", Lang.EN), Spell.say("مِن شَرِّ", Lang.EN), "with or without the sukun on a hidden nun")
    eq(Spell.say("يَكُن لَّهُ", Lang.EN), "Yakun lah", "merging is left out")
    eq(Spell.say("صلى الله عليه وسلم", Lang.EN), "Ṣallallaahu ‘alayhi wasallam", "the blessing on the Prophet, which is written bare")
    // it never guesses
    for (bad in listOf("محمد", "الْحَمْدُ لله رب", "لأَهْلِهِ", "بِسْمِ abc", "", "۝١")) eq(Spell.say(bad, Lang.EN), null, "left alone: $bad")
    for (l in listOf(Lang.AR, Lang.UR, Lang.FA)) eq(Spell.say(basm, l) to Spell.can(l), null to false, "$l reads the script")

    // every dhikr in the app can be said
    for (d in Adhkar.sets.flatMap { it.all + it.more } + HeartTexts.all) for (l in listOf(Lang.EN, Lang.ES, Lang.TR)) eq(Spell.say(d.ar, l) != null, true, "${d.id} in $l")
}
