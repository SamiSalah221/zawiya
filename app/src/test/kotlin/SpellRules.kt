import com.samisalah.zawiya.core.*

/** How the Arabic is said, in the letters of the person's own language. */
fun spellRules() {
    fun check(lang: Lang, cases: List<Pair<String, String>>) { for ((ar, said) in cases) eq(Spell.say(ar, lang), said, "$lang $ar") }

    // English: the same sounds as the transliteration in Fortress of the Muslim (Hisn al-Muslim), sunnah.com/hisn
    check(Lang.EN, listOf(
        "قُلْ هُوَ اللَّهُ أَحَدٌ" to "Qul huwallaahu ahad", // 112:1
        "اللَّهُ الصَّمَدُ" to "Allaahus-samad", // 112:2
        "لَمْ يَلِدْ وَلَمْ يُولَدْ" to "Lam yalid walam yoolad", // 112:3
        "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ" to "Walam yakun lahu kufuwan ahad", // 112:4
        "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ" to "Qul a‘oodhu birabbil-falaq", // 113:1
        "مِن شَرِّ مَا خَلَقَ" to "Min sharri maa khalaq", // 113:2
        "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ" to "Wamin sharri ghaasiqin idhaa waqab", // 113:3
        "وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ" to "Wamin sharrin-naffaathaati fil-‘uqad", // 113:4
        "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ" to "Wamin sharri haasidin idhaa hasad", // 113:5
        "قُلْ أَعُوذُ بِرَبِّ النَّاسِ" to "Qul a‘oodhu birabbin-naas", // 114:1
        "مَلِكِ النَّاسِ" to "Malikin-naas", // 114:2
        "إِلَٰهِ النَّاسِ" to "Ilaahin-naas", // 114:3
        "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ" to "Min sharril-waswaasil-khannaas", // 114:4
        "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ" to "Al-ladhee yuwaswisu fee sudoorin-naas", // 114:5
        "مِنَ الْجِنَّةِ وَالنَّاسِ" to "Minal-jinnati wan-naas", // 114:6
        "أَسْتَغْفِرُ اللَّهَ" to "Astaghfirullaah", // forgive
        "سُبْحَانَ اللَّهِ" to "Subhaanallaah", // subhan
        "الْحَمْدُ لِلَّهِ" to "Al-hamdu lillaah", // hamd
        "اللَّهُ أَكْبَرُ" to "Allaahu akbar", // akbar
        "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ" to "Laa ilaaha illallaahu wahdahu laa shareeka lah, lahul-mulku walahul-hamd, wahuwa ‘alaa kulli shay’in qadeer", // tamam
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ" to "Allaahumma a‘innee ‘alaa dhikrika washukrika wahusni ‘ibaadatik", // help-me
        "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ، أَصْلِحْ لِي شَأْنِي كُلَّهُ، وَلَا تَكِلْنِي إِلَى نَفْسِي طَرْفَةَ عَيْنٍ" to "Yaa hayyu yaa qayyoomu birahmatika astagheeth, aslih lee sha’nee kullah, walaa takilnee ilaa nafsee tarfata ‘ayn", // living
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ" to "Subhaanallaahi wabihamdih", // glory
        "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ" to "A‘oodhu bikalimaatillaahit-taammaati min sharri maa khalaq", // words
        "اللَّهُمَّ قِنِي عَذَابَكَ يَوْمَ تَبْعَثُ عِبَادَكَ" to "Allaahumma qinee ‘adhaabaka yawma tab‘athu ‘ibaadak", // cheek
        "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا" to "Bismika allaahumma amootu wa’ahyaa", // die-live
        "الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ" to "Al-hamdu lillaahil-ladhee ahyaanaa ba‘da maa amaatanaa wa’ilayhin-nushoor", // waking
        "اللَّهُمَّ افْتَحْ لِي أَبْوَابَ رَحْمَتِكَ" to "Allaahumma-ftah lee abwaaba rahmatik", // doors
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ مِنْ فَضْلِكَ" to "Allaahumma innee as’aluka min fadlik", // leaving
    ))

    // Turkish: checked against Tanzil’s transliteration, tanzil.net/trans/tr.transliteration, and Milliyet’s reading of al-Fatihah. Written the everyday way,
    // so it differs from Tanzil where Tanzil has no dotless i, and in the vowel before Allah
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
        "وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ" to "Vemin şerrin-neffâsâti fil-’ukad", // 113:4
        "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ" to "Vemin şerri hâsidin izâ hased", // 113:5
        "قُلْ أَعُوذُ بِرَبِّ النَّاسِ" to "Kul e’ûzü birabbin-nâs", // 114:1
        "مَلِكِ النَّاسِ" to "Melikin-nâs", // 114:2
        "إِلَٰهِ النَّاسِ" to "İlâhin-nâs", // 114:3
        "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ" to "Min şerril-vesvâsil-hannâs", // 114:4
        "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ" to "El-lezî yüvesvisü fî sudûrin-nâs", // 114:5
        "مِنَ الْجِنَّةِ وَالنَّاسِ" to "Minel-cinneti ven-nâs", // 114:6
        "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا" to "Fe’inne me’al-’usri yüsrâ", // 94:5
    ))

    // Spanish: the same sounds as La fortaleza del musulmán, translated by Muhammad Isa García, which writes j for ha and y for jim
    check(Lang.ES, listOf(
        "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ" to "Qul a‘uudhu birabbil-falaq", // 113:1
        "قُلْ أَعُوذُ بِرَبِّ النَّاسِ" to "Qul a‘uudhu birabbin-naas", // 114:1
        "سُبْحَانَ اللَّهِ" to "Subjaanallaah", // subhan
        "الْحَمْدُ لِلَّهِ" to "Al-jamdu lillaah", // hamd
        "اللَّهُ أَكْبَرُ" to "Allaahu akbar", // akbar
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ" to "Allaahumma a‘innii ‘alaa dhikrika washukrika wajusni ‘ibaadatik", // help-me
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ مِنْ فَضْلِكَ" to "Allaahumma innii as’aluka min fadlik", // leaving
    ))
    // one rule at a time
    val basm = "بِسْمِ اللَّهِ"
    eq(Spell.say("الم", Lang.EN), "Alif laam meem", "the opening letters by name")
    eq(Spell.say("الم", Lang.TR), "Elif lâm mîm", "and in Turkish")
    eq(Spell.say("$basm ۝١ $basm", Lang.EN), "Bismillaah · bismillaah", "a verse number is left out, and is a stop")
    eq(Spell.say("﴿$basm﴾", Lang.EN), "Bismillaah", "brackets around a verse")
    eq(Spell.say("$basm، $basm.", Lang.EN), "Bismillaah, bismillaah.", "commas and periods stay, and are stops")
    eq(Spell.say("الرَّحْمَٰنِ الرَّحِيمِ", Lang.EN), "Ar-rahmaanir-raheem", "a sun letter keeps both its letters")
    eq(Spell.say("لَا إِلَهَ", Lang.EN), "Laa ilaah", "the long a the hadith books leave unwritten")
    eq(Spell.say("هَذَا", Lang.EN), "Haadhaa", "and in this word")
    eq(Spell.say("الصَّلَاةِ", Lang.EN), "As-salaah", "ta marbuta at a stop")
    eq(Spell.say("الصَّلَاةُ عَلَى", Lang.EN), "As-salaatu ‘alaa", "ta marbuta going on")
    eq(Spell.say("الْقُرْآنَ", Lang.EN), "Al-qur’aan", "a moon letter, and madd")
    eq(Spell.say("رَبِّ الْعَالَمِينَ", Lang.EN), "Rabbil-‘aalameen", "the silent alif when joined")
    eq(Spell.say("فِي الْأَرْضِ", Lang.EN), "Fil-ard", "a long vowel is cut short before it")
    eq(Spell.say("مُحَمَّدٌ رَسُولُ", Lang.ES), "Mujammadun rasuul", "tanwin going on")
    eq(Spell.say("شَيْئًا", Lang.EN), "Shay’aa", "tanwin fath at a stop")
    eq(Spell.say("مِنْ شَرِّ", Lang.EN), Spell.say("مِن شَرِّ", Lang.EN), "with or without the sukun on a hidden nun")
    eq(Spell.say("يَكُن لَّهُ", Lang.EN), "Yakun lah", "merging is left out")
    eq(Spell.say("صلى الله عليه وسلم", Lang.EN), "Sallallaahu ‘alayhi wasallam", "the blessing on the Prophet, which is written bare")
    eq(Spell.say("ابْنُ", Lang.EN) to Spell.say("اسْمُ", Lang.EN), "Ibn" to "Ism", "a noun that starts with a silent alif takes i")
    eq(Spell.say("اُدْعُ", Lang.EN), "Ud‘", "a verb takes the sound of its own vowel")
    eq(Spell.say("لَكُنَّ", Lang.EN) to Spell.say("لَكِنَّ", Lang.EN), "Lakunn" to "Laakinn", "only the word for but is held")
    eq(Spell.say("مُؤْوِيَ", Lang.EN), "Mu’wee", "a stop on a ya after i leaves it held")
    eq(Spell.say("بِاسْمِكَ اللَّهُمَّ", Lang.EN), "Bismika allaahumm", "O Allah starts fresh, and the word before keeps its ending")
    eq(Spell.say("الْأَعْلَى", Lang.EN), "Al-a‘laa", "after the hyphen a hamza isn’t written")
    eq(Spell.say("وَأَعُوذُ", Lang.ES), "Wa-a‘uudh", "nor beside an ‘ayn, where a hyphen shows the break")
    for (d in Adhkar.sets.flatMap { it.all + it.more } + HeartTexts.all) for (l in listOf(Lang.EN, Lang.ES)) eq(Spell.say(d.ar, l)!!.none { it in "\u1e25\u1e63\u1e0d\u1e6d\u1e93\u1e24\u1e62\u1e0c\u1e6c\u1e92" }, true, "no dots in ${d.id}, $l")
    // "O Allah" starts fresh
    eq(Spell.say("سُبْحَانَكَ اللَّهُمَّ", Lang.EN), "Subhaanaka allaahumm", "it runs on from glory be to You")
    eq(Spell.say("وَالْآخِرَةِ اللَّهُمَّ", Lang.EN), "Wal-aakhirah allaahumm", "and nowhere else")
    eq(Spell.say("شَيْءٌ اقْضِ", Lang.EN), "Shay’uni-qd", "a tanwin running on has one n")
    eq(Spell.say("قَدِيرٌ الَّذِي", Lang.ES), "Qadiirunil-ladhii", "one n before the word for who")
    eq(Spell.say("فَإِذَا فَرَغْتَ فَانصَبْ", Lang.EN), "Fa’idhaa faraghta fansab", "a hidden nun with no sukun, 94:7")
    eq(Spell.say("الْأَرْضِ", Lang.TR), "El-’ard", "a heavy letter heard through an r")
    eq(Spell.say("وَحْدَهُ", Lang.TR), "Vahdeh", "a throat letter colors the a before it")
    eq(Spell.say("يَعْلَمُ", Lang.TR), "Ya’lem", "and so does ayn")
    eq(Spell.say("الْتَمِسُوا", Lang.EN), "Iltamisoo", "a verb that only looks like the")
    for (bad in listOf("اِيمَانًا", "اُوتِيَ")) eq(Spell.say(bad, Lang.EN), null, "marks that don’t add up, and no crash: $bad")
    // a long dua is broken where Fortress of the Muslim breaks it
    eq(Spell.say("لَا شَرِيكَ لَهُ لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى", Lang.EN), "Laa shareeka lah, lahul-mulku walahul-hamd, wahuwa ‘alaa", "two sentences and the start of a third")

    // it never guesses
    for (bad in listOf("محمد", "الْحَمْدُ لله رب", "لأَهْلِهِ", "بِسْمِ abc", "", "۝١")) eq(Spell.say(bad, Lang.EN), null, "left alone: $bad")
    for (l in listOf(Lang.AR, Lang.UR, Lang.FA)) eq(Spell.say(basm, l) to Spell.can(l), null to false, "$l reads the script")

    // every dhikr in the app can be said
    for (d in Adhkar.sets.flatMap { it.all + it.more } + HeartTexts.all) for (l in listOf(Lang.EN, Lang.ES, Lang.TR)) eq(Spell.say(d.ar, l) != null, true, "${d.id} in $l")
}
