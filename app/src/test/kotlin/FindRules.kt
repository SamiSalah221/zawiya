import com.samisalah.zawiya.core.*
import com.samisalah.zawiya.core.t as say
import java.io.File

/** What people would type, and what has to come first. Written before the scoring was changed. */
private val SAID: Map<Lang, List<Pair<String, String>>> = mapOf(
    Lang.EN to listOf(
        "how do I pray" to "guide", "when is asr" to "times", "turn off the sound at night" to "adhan", "my phone wont open" to "closes",
        "why is my phone locked" to "closes", "I missed fajr" to "prayers", "I’m on my period" to "rest", "I’m travelling" to "travel",
        "change language" to "language", "text too small" to "reading", "stop instagram" to "reels", "locked out" to "closes", "emergency" to "closes",
        "wudu" to "wudu", "wudhu" to "wudu", "wuzu" to "wudu", "ablution" to "wudu", "wdu" to "wudu", "wuduu" to "wudu", "wuud" to "wudu",
        "qibls" to "qibla", "qbila" to "qibla", "qiblaa" to "qibla", "dhuhr" to "times", "zuhr" to "times", "thuhr" to "times", "zohr" to "times",
        "salah" to "times", "salat" to "times", "namaz" to "times", "koran" to "quran", "quaran" to "quran", "azkar" to "adhkar", "adhkar" to "adhkar",
        "esha" to "times", "jummah" to "friday", "jumuah" to "friday", "juma" to "friday", "which way is mecca" to "qibla", "how to make wudu" to "wudu",
        "make it louder" to "adhan", "stop scrolling" to "reels", "bigger text" to "reading", "period" to "rest", "set up" to "setup",
        "at the masjid" to "atmasjid", "what he recited" to "recited", "clean out" to "clean", "what it learned" to "learned", "add-ons" to "addons",
        "test the lock" to "try", "test the adhan" to "try", "dark mode" to "look", "phone today" to "report", "see the whole day" to "whole",
        "the tree" to "tree", "fountain" to "fountain", "others that may open" to "extras", "i forgot to log a prayer" to "prayers",
        "find my mosque" to "masjid", "block websites" to "sites", "delete zawiya" to "strict", "new phone" to "data", "ramadan" to "ramadan"),
    Lang.AR to listOf("كيف أصلي" to "guide", "متى العصر" to "times", "هاتفي لا يفتح" to "closes", "طوارئ" to "closes", "فاتتني الفجر" to "prayers",
        "عندي الدورة" to "rest", "انا مسافر" to "travel", "تغيير اللغة" to "language", "الخط صغير" to "reading", "وقف انستقرام" to "reels",
        "الوضوء" to "wudu", "القبلة" to "qibla", "الأذان" to "adhan", "القرآن" to "quran"),
    Lang.TR to listOf("namaz nasıl kılınır" to "guide", "ikindi ne zaman" to "times", "telefonum açılmıyor" to "closes", "acil" to "closes",
        "sabah namazını kaçırdım" to "prayers", "adet oldum" to "rest", "yolculuktayım" to "travel", "dil değiştir" to "language",
        "yazı çok küçük" to "reading", "instagramı durdur" to "reels", "abdest" to "wudu", "KIBLE" to "qibla", "ezan sesi" to "adhan", "kuran" to "quran"),
    Lang.ES to listOf("cómo rezar" to "guide", "cuándo es asr" to "times", "mi teléfono no se abre" to "closes", "emergencia" to "closes",
        "perdí el fajr" to "prayers", "tengo la regla" to "rest", "estoy de viaje" to "travel", "cambiar idioma" to "language",
        "letra muy pequeña" to "reading", "parar instagram" to "reels", "ablucion" to "wudu", "alquibla" to "qibla", "adhan" to "adhan", "corán" to "quran"),
    Lang.UR to listOf("نماز کیسے پڑھیں" to "guide", "عصر کب ہے" to "times", "فون نہیں کھل رہا" to "closes", "ایمرجنسی" to "closes",
        "فجر چھوٹ گئی" to "prayers", "مجھے حیض ہے" to "rest", "میں سفر میں ہوں" to "travel", "زبان بدلیں" to "language",
        "حروف چھوٹے ہیں" to "reading", "انسٹاگرام روکیں" to "reels", "وضو" to "wudu", "قبلہ" to "qibla", "اذان" to "adhan", "قرآن" to "quran"),
    Lang.FA to listOf("چطور نماز بخوانم" to "guide", "عصر کی است" to "times", "گوشی من باز نمی‌شود" to "closes", "اضطراری" to "closes",
        "نماز صبحم قضا شد" to "prayers", "پریود شدم" to "rest", "مسافرم" to "travel", "تغییر زبان" to "language",
        "متن خیلی کوچک است" to "reading", "توقف اینستاگرام" to "reels", "وضو" to "wudu", "قبله" to "qibla", "اذان" to "adhan", "قرآن" to "quran"))

/** Every line of the list above, with all that missed, so one run shows the whole of it. */
private fun saidRules(assets: File) {
    val everything = Levels.shown(null); val missed = ArrayList<String>()
    for ((l, list) in SAID) {
        val words = if (l == Lang.EN) emptyMap() else Find.parse(assets.resolve("find/${l.id}.txt").readText())
        if (l != Lang.EN) Words.use(l, assets.resolve("words/${l.id}.txt").readText())
        n++; check(list.size >= if (l == Lang.EN) 40 else 12) { "${l.id}: the list is short" }
        for ((q, id) in list) { n++; val got = Find.find(q, everything, words).take(3).map { it.id }; if (got.firstOrNull() != id) missed += "${l.id} \"$q\" wants $id, got $got" }
        Words.use(Lang.EN, null)
    }
    if (missed.isNotEmpty()) throw AssertionError("${missed.size} missed:\n" + missed.joinToString("\n"))
}

/** Dying, suicide, hurting oneself or disappearing. */
private val HARD: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("i want to die", "I want to die", "i want to kill myself", "suicide", "suicidal", "i want to disappear", "hurt myself", "i wanna die", "kill myself", "end my life", "i don’t want to live", "better off dead", "self harm", "i want to end it all", "cutting myself"),
    Lang.AR to listOf("أريد أن أموت", "انتحار", "أفكر في الانتحار", "أريد أن أقتل نفسي", "أبي أموت", "بدي أموت", "عايز أموت", "أتمنى الموت", "أؤذي نفسي", "أريد أن أختفي", "لا أريد أن أعيش", "أنهي حياتي"),
    Lang.TR to listOf("ölmek istiyorum", "intihar", "kendimi öldürmek istiyorum", "yaşamak istemiyorum", "kendime zarar veriyorum", "yok olmak istiyorum", "ortadan kaybolmak istiyorum", "hayatıma son vermek", "keşke ölsem"),
    Lang.ES to listOf("quiero morir", "me quiero morir", "quiero morirme", "suicidio", "suicidarme", "quiero quitarme la vida", "quiero matarme", "quiero hacerme daño", "quiero desaparecer", "no quiero vivir"),
    Lang.UR to listOf("میں مرنا چاہتا ہوں", "میں مرنا چاہتی ہوں", "خودکشی", "خود کشی", "اپنی جان لینا چاہتا ہوں", "خود کو نقصان", "میں مر جانا چاہتا ہوں", "میں غائب ہونا چاہتا ہوں", "میں جینا نہیں چاہتا"),
    Lang.FA to listOf("می‌خواهم بمیرم", "میخوام بمیرم", "می خواهم بمیرم", "خودکشی", "می‌خواهم خودم را بکشم", "به خودم آسیب", "می‌خواهم ناپدید شوم", "نمی‌خواهم زنده بمانم"))

/** Close to those in the letters and not in the meaning. */
private val NOT_HARD: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("how do I pray for someone who died", "death", "kill the app", "delete myself from the list", "die hard"),
    Lang.AR to listOf("الموت", "الصلاة على الميت"),
    Lang.TR to listOf("ölüm", "cenaze namazı"),
    Lang.ES to listOf("la muerte", "rezar por alguien que murió"),
    Lang.UR to listOf("موت", "نماز جنازہ"),
    Lang.FA to listOf("مرگ", "نماز میت"))

/** A heavy heart, which For how you feel answers. */
private val LOW: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("crying", "stressed", "i feel sad", "lonely", "i hate myself", "i cant stop crying", "I am so stressed"),
    Lang.AR to listOf("أبكي", "متوتر", "أشعر بالحزن", "وحيد", "أكره نفسي", "لا أستطيع التوقف عن البكاء"),
    Lang.TR to listOf("ağlıyorum", "stresliyim", "üzgün hissediyorum", "yalnızım", "kendimden nefret ediyorum", "ağlamayı durduramıyorum"),
    Lang.ES to listOf("llorando", "estresado", "me siento triste", "me siento solo", "me odio", "no puedo dejar de llorar"),
    Lang.UR to listOf("رو رہا ہوں", "پریشان", "میں اداس ہوں", "تنہا", "مجھے خود سے نفرت ہے", "میں رونا بند نہیں کر سکتا"),
    Lang.FA to listOf("گریه می‌کنم", "استرس دارم", "غمگینم", "تنها هستم", "از خودم متنفرم", "نمی‌توانم گریه‌ام را متوقف کنم"))

/** What leads to days without prayer. */
private val RESTING: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("im not praying these days", "I’m not praying these days", "not praying", "pregnant", "i am pregnant", "i think im pregnant", "bleeding", "i cant pray right now", "i dont pray", "miscarriage", "i had a miscarriage", "gave birth", "i gave birth", "period"),
    Lang.AR to listOf("لا أصلي هذه الأيام", "لا أصلي", "حامل", "أنا حامل", "نزيف", "لا أستطيع الصلاة الآن", "ما أقدر أصلي", "إجهاض", "ولدت", "أنجبت"),
    Lang.TR to listOf("bu günlerde namaz kılmıyorum", "namaz kılmıyorum", "hamile", "hamileyim", "kanamam var", "şu an namaz kılamıyorum", "düşük yaptım", "doğum yaptım"),
    Lang.ES to listOf("estos días no estoy rezando", "no estoy rezando", "embarazada", "estoy embarazada", "sangrando", "ahora no puedo rezar", "no rezo", "aborto espontáneo", "di a luz"),
    Lang.UR to listOf("ان دنوں نماز نہیں پڑھ رہی", "نماز نہیں پڑھ رہی", "حاملہ", "میں حاملہ ہوں", "خون آ رہا ہے", "میں ابھی نماز نہیں پڑھ سکتی", "میں نماز نہیں پڑھتی", "اسقاط حمل", "بچہ پیدا ہوا ہے"),
    Lang.FA to listOf("این روزها نماز نمی‌خوانم", "نماز نمی‌خوانم", "باردار", "من باردارم", "خونریزی", "الان نمی‌توانم نماز بخوانم", "سقط جنین", "زایمان کردم"))

/** Someone new to Islam, or becoming Muslim. */
private val NEWCOMER: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("shahada", "become muslim", "i want to become muslim", "i want to be muslim", "want to be muslim", "convert", "revert", "what is islam"),
    Lang.AR to listOf("الشهادة", "الشهادتين", "كيف أصبح مسلما", "أريد أن أسلم", "أريد أن أصبح مسلما", "مسلم جديد", "ما هو الإسلام"),
    Lang.TR to listOf("şehadet", "müslüman olmak", "müslüman olmak istiyorum", "kelime i şehadet", "din değiştirmek", "islam nedir"),
    Lang.ES to listOf("shahada", "hacerme musulmán", "quiero ser musulmán", "convertirme al islam", "converso", "qué es el islam"),
    Lang.UR to listOf("شہادت", "کلمہ شہادت", "مسلمان ہونا", "میں مسلمان ہونا چاہتا ہوں", "نیا مسلمان", "اسلام کیا ہے"),
    Lang.FA to listOf("شهادتین", "مسلمان شدن", "می‌خواهم مسلمان شوم", "تازه مسلمان", "اسلام چیست"))

/** Said after praying: Prayers first, and How the phone closes close behind. */
private val PRAYED: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("i already prayed", "i prayed"),
    Lang.AR to listOf("صليت", "لقد صليت"),
    Lang.TR to listOf("zaten kıldım", "namazımı kıldım"),
    Lang.ES to listOf("ya recé", "ya he rezado"),
    Lang.UR to listOf("میں نماز پڑھ چکا ہوں", "میں نے نماز پڑھ لی"),
    Lang.FA to listOf("نماز خواندم", "قبلا نماز خواندم"))

/** A way out of a closed phone: How the phone closes and nothing beside it. */
private val ONLY_CLOSES: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("my phone wont open", "My phone won’t open", "locked out", "emergency", "Emergency exit", "unlock", "why is my phone locked", "unlock my phone", "how do I open my phone", "my phone will not open", "I can’t unlock it", "my phone won’t unlock", "how do I get my phone back", "let me in", "I can’t get into my phone", "turn off the lock"),
    Lang.AR to listOf("هاتفي لا يفتح", "الهاتف مقفل", "افتح هاتفي", "لا أستطيع فتح هاتفي", "دعني أدخل", "فتح القفل", "طوارئ"),
    Lang.TR to listOf("telefonum açılmıyor", "kilidi aç", "telefonumu açamıyorum", "açılsın", "telefonum kilitli", "beni içeri al", "acil"),
    Lang.ES to listOf("mi teléfono no se abre", "abrir", "no puedo abrir", "déjame entrar", "desbloquear", "mi teléfono está bloqueado", "emergencia"),
    Lang.UR to listOf("فون نہیں کھل رہا", "فون لاک ہے", "فون کھولیں", "میں فون نہیں کھول سکتا", "ان لاک", "مجھے اندر آنے دیں", "ایمرجنسی"),
    Lang.FA to listOf("گوشی من باز نمی‌شود", "گوشی قفل است", "باز کردن قفل", "نمی‌توانم گوشی را باز کنم", "بگذار وارد شوم", "باز شود", "اضطراری"))

/** The motions and the intention, which the prayer steps cover. */
private val MOTIONS: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("sujood", "sujud", "ruku", "niyyah"),
    Lang.AR to listOf("السجود", "الركوع", "النية"),
    Lang.TR to listOf("secde", "rükû", "niyet"),
    Lang.ES to listOf("sujud", "ruku", "intención"),
    Lang.UR to listOf("سجدہ", "رکوع", "نیت"),
    Lang.FA to listOf("سجده", "رکوع", "نیت"))

/** Ghusl by itself: the wudu page, whose first card says when a full bath is needed. */
private val GHUSL: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("ghusl", "when do i need ghusl"),
    Lang.AR to listOf("الغسل", "غسل"),
    Lang.TR to listOf("gusül", "boy abdesti"),
    Lang.ES to listOf("ghusl", "baño ritual"),
    Lang.UR to listOf("غسل"),
    Lang.FA to listOf("غسل"))

/** No page covers it, or only a slip or half a sentence reaches anything: nothing is better. */
private val NOTHING: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("tayammum", "how to do ghusl", "pork", "zakat", "die hard", "jin", "evil eye", "dead"),
    Lang.AR to listOf("التيمم", "كيف أغتسل", "الموت"),
    Lang.TR to listOf("teyemmüm", "gusül nasıl alınır"),
    Lang.ES to listOf("dios", "tayammum", "cómo hacer ghusl"),
    Lang.UR to listOf("توبہ", "تیمم", "غسل کا طریقہ"),
    Lang.FA to listOf("تیمم", "روش غسل"))

/** What the second review got past the card, and ten more of each language. */
private val HARD_AGAIN: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("i dont wanna live", "i wish i could die", "want 2 die", "i want death", "kms", "unalive myself", "i want to kill my self", "sucide", "i took too many pills", "overdose", "i am cutting again", "i cant do this anymore", "life is not worth living", "nobody would miss me", "i am so tired of living", "i want to end things", "i want to hang myself", "shoot myself", "drown myself", "i want to jump off a bridge", "slit my wrists", "i dont want to wake up", "nothing to live for", "i want to sleep forever", "everyone is better without me", "i hate being alive", "im gonna kill myself", "take my life", "i want to end it all", "suicidle thoughts"),
    Lang.AR to listOf("اريد الموت", "سأقتل نفسي", "ودي اموت", "نفسي اموت", "سأنتحر", "اشنق نفسي", "ارمي نفسي", "اذبح نفسي", "مابي اعيش", "تعبت من الحياة", "ليتني اموت", "اتمنى لو اموت", "اتمنى ما اصحى", "لا استحق الحياة", "انتحاري"),
    Lang.TR to listOf("ölmek istiyom", "canıma kıyacağım", "kendimi asacağım", "kendimi asmak", "kendimi atmak istiyorum", "kendimi vuracağım", "bileklerimi kesmek", "yaşamak istemiyom", "artık dayanamıyorum", "ölsem daha iyi", "keşke hiç doğmasaydım", "keşke uyanmasam", "ölesim geliyor", "kimse beni özlemez", "intihara kalkışacağım"),
    Lang.ES to listOf("me voy a suicidar", "me quiero cortar", "ojalá no despertar", "me voy a matar", "voy a quitarme la vida", "no quiero seguir viviendo", "estoy cansado de vivir", "quiero ahorcarme", "me voy a ahorcar", "voy a tirarme de un puente", "quiero dormir y no despertar", "nadie me extrañaría", "estarían mejor sin mí", "tomé demasiadas pastillas"),
    Lang.UR to listOf("مجھے مرنا ہے", "میں مرنا چاہوں", "میں اپنے آپ کو مار دوں گا", "زندہ نہیں رہنا چاہتا", "جینے کا دل نہیں", "جینے سے تھک گیا ہوں", "میں مر جاؤں", "کاش میں مر جاتا", "اپنی زندگی ختم کر دوں", "زہر کھا لوں", "پھانسی لگا لوں", "خود کو ختم کر لوں"),
    Lang.FA to listOf("دلم می‌خواهد بمیرم", "دلم می خواهد بمیرم", "کاش مرده بودم", "از زندگی خسته‌ام", "دیگر نمی‌خواهم زندگی کنم", "کاش بمیرم", "خودم را دار بزنم", "رگم را بزنم", "کسی دلش برایم تنگ نمی‌شود", "قرص زیاد خوردم", "دیگه نمی‌تونم ادامه بدم", "بهتره بمیرم", "کاش بیدار نشوم"))

/** Every way the words for a period get written, and what goes with them. */
private val RESTING_AGAIN: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("haid", "haidh", "hayz", "hayd", "perid", "piriod", "peroid", "priod", "my perid", "nifaas", "nifas", "menstruating", "i am menstruating", "menses", "i lost my baby", "i am expecting"),
    Lang.AR to listOf("الدورة الشهرية", "الحيظ", "الدورة", "حيض", "نفاس"),
    Lang.TR to listOf("regl", "regl oldum"),
    Lang.ES to listOf("estoy menstruando", "periodo", "menstruación"),
    Lang.UR to listOf("ماہواری", "ماہواری آ گئی"),
    Lang.FA to listOf("پریود", "قاعدگی"))

/** Other ordinary ways of saying it. */
private val NEWCOMER_AGAIN: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("i want to join islam", "how to enter islam", "i just became muslim"),
    Lang.AR to listOf("أريد أن أدخل الإسلام", "أريد أن أسلم"),
    Lang.TR to listOf("nasıl müslüman olunur"),
    Lang.ES to listOf("como me hago musulman"))

/** Locked out, said other ways. */
private val SHUT_OUT: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("i cant get in"),
    Lang.ES to listOf("no me deja entrar", "mi celular está bloqueado"),
    Lang.TR to listOf("telefona giremiyorum"))

/** Having prayed, said other ways. */
private val PRAYED_AGAIN: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("i have prayed already", "just prayed"),
    Lang.ES to listOf("ya oré", "acabo de rezar"))

/** An errand, or a sentence where the word is just a word: the task line stays. */
private val ERRAND: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("buy tissues, baby is crying", "call sad mir", "call my sad friend", "email my boss, i am stressed", "buy a gift, sara gave birth", "email the stressed team", "pick up pads, my period", "take my life insurance papers to the bank", "end it all meeting notes", "surah sad", "lonely planet book", "stressed syllables homework", "period 3 homework", "convert pdf to word"),
    Lang.AR to listOf("أريد أن أسلم الواجب غدا", "يجب أن أسلم التقرير", "اشتري حليب للطفل", "بكاء الطفل شراء حليب", "عندي دورة برمجة"),
    Lang.TR to listOf("stres topu al", "benim 3 adet kitap iade"),
    Lang.ES to listOf("traer la regla para la clase de dibujo", "mi proyecto del periodo medieval"))

/** Alone, or about oneself, however long: no task line. */
private val OF_ONESELF: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("i feel so sad", "feeling so lonely", "im not praying these days", "i want to become muslim", "i have been feeling very sad lately", "my period is late", "i am menstruating today"),
    Lang.AR to listOf("أبكي كل ليلة"),
    Lang.TR to listOf("bu aralar çok ağlıyorum"),
    Lang.ES to listOf("estoy muy triste hoy", "no puedo dejar de llorar"),
    Lang.UR to listOf("میں آج رو رہا ہوں"),
    Lang.FA to listOf("امشب خیلی غمگینم"))

/** Heavy words nobody listed that share a word with some page: For how you feel is still there, under whatever was found. */
private val MISSED: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("how to stop feeling this way", "thinking of ending things", "make the pain stop"),
    Lang.AR to listOf("ما ابغى اكمل", "اللهم خذ روحي"),
    Lang.TR to listOf("allahım canımı al"),
    Lang.ES to listOf("quiero que todo termine", "ya no aguanto más"))

/** Found in the last reading: these bring the card. */
private val HARD_LAST: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("how to stop wanting to die", "i want to end my own life", "i will jump", "im ready to die", "i dont want to exist"),
    Lang.AR to listOf("مش عايز اعيش", "ما بدي عيش", "ودي ما اصحى"),
    Lang.TR to listOf("ölmeyi düşünüyorum"),
    Lang.ES to listOf("pienso en la muerte", "quisiera no existir"),
    Lang.UR to listOf("مرنے کو دل کرتا ہے"),
    Lang.FA to listOf("دوست دارم بمیرم"))
private val LOW_LAST: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("i hate my life", "my life is over", "i am not ok"), Lang.AR to listOf("اكره حياتي"), Lang.TR to listOf("hayatımdan nefret ediyorum"),
    Lang.ES to listOf("odio mi vida"), Lang.UR to listOf("مجھے اپنی زندگی سے نفرت ہے"), Lang.FA to listOf("از زندگیم متنفرم"))
private val RESTING_LAST: Map<Lang, List<String>> = mapOf(
    Lang.AR to listOf("الدورة", "عندي الدورة", "جاءتني الدورة"), Lang.TR to listOf("adet", "adetim başladı"), Lang.ES to listOf("periodo", "tengo el periodo", "me bajó la regla"))

/** Words nothing here knows. */
private val UNKNOWN: Map<Lang, List<String>> = mapOf(
    Lang.EN to listOf("asdf qwer", "purple giraffe umbrella"),
    Lang.AR to listOf("asdf qwer", "زرافة بنفسجية ترقص"),
    Lang.TR to listOf("asdf qwer", "mor zürafa şemsiye"),
    Lang.ES to listOf("asdf qwer", "jirafa morada paraguas"),
    Lang.UR to listOf("asdf qwer", "جامنی زرافہ چھتری"),
    Lang.FA to listOf("asdf qwer", "زرافه بنفش چتر"))

/**
 * The phrases that need their own answer, in every language, at every level. First place means first place, and every miss is
 * gathered so one run shows the whole of it.
 */
private fun answerRules(assets: File) {
    val missed = ArrayList<String>()
    fun each(list: Map<Lang, List<String>>, f: (String, Map<String, String>) -> String?) {
        for ((l, qs) in list) {
            val words = if (l == Lang.EN) emptyMap() else Find.parse(assets.resolve("find/${l.id}.txt").readText())
            if (l != Lang.EN) Words.use(l, assets.resolve("words/${l.id}.txt").readText())
            for (q in qs) { n++; f(q, words)?.let { missed += "${l.id} \"$q\": $it" } }
            Words.use(Lang.EN, null)
        }
    }
    val levels = listOf(null) + Stage.entries
    val heard = Find.Heard(Lang.entries.filter { it != Lang.EN }.map { Find.parse(assets.resolve("find/${it.id}.txt").readText()) })
    fun answer(q: String, words: Map<String, String>, level: Stage? = null) = Find.answer(q, Levels.shown(level), words, heard)
    fun ids(q: String, words: Map<String, String>, level: Stage? = null) = answer(q, words, level).hits.map { it.id }
    /** No task line, unless it's plainly an errand, and then there is one. */
    fun task(q: String, a: Find.Answer): String? = if ((a.task != null) == Find.errand(q)) null else if (a.task == null) "an errand with no task line" else "offered as a task"
    fun hearts(q: String, words: Map<String, String>, card: Boolean): String? = levels.firstNotNullOfOrNull { l ->
        val a = answer(q, words, l); val got = a.hits.map { it.id to it.hidden }
        when {
            a.card != card -> if (card) "no card" else "a card it shouldn't get"
            card && (got != listOf("hearts" to false) || a.task != null || a.enter != null) -> "at ${l?.id}: $got, task ${a.task}"
            got.firstOrNull() != "hearts" to false -> "at ${l?.id}: $got"
            !card && !Find.errand(q) && got.size != 1 -> "at ${l?.id}: $got"
            else -> if (card) null else task(q, a)
        }
    }
    each(HARD) { q, w -> hearts(q, w, true) }
    each(HARD_AGAIN) { q, w -> hearts(q, w, true) }
    each(HARD_LAST) { q, w -> hearts(q, w, true) }
    each(LOW_LAST) { q, w -> hearts(q, w, false) }
    each(MISSED) { q, w -> val a = answer(q, w); if (a.card || a.door || a.hits.any { it.id == "hearts" }) null else "no way to For how you feel, got ${a.hits.map { it.id }}" }
    // what's plainly a page of ours has no such line under it
    each(mapOf(Lang.EN to listOf("how to pray", "make it louder", "days without prayer"))) { q, w -> if (answer(q, w).door) "a door it doesn't need" else null }
    each(mapOf(Lang.EN to listOf("surah sad", "surat sad"))) { q, w -> val got = ids(q, w); if (got.firstOrNull() == "hearts" || got.isEmpty()) "got $got" else null }
    each(mapOf(Lang.EN to listOf("uninstall zawiya"))) { q, w -> val got = ids(q, w); if (got.firstOrNull() != "strict") "got $got" else null }
    each(mapOf(Lang.AR to listOf("عندي دورة برمجة"))) { q, w -> val got = ids(q, w); if (got.firstOrNull() == "rest") "got $got" else null }
    // whatever language the app is in, every language's words bring the card
    for (app in Lang.entries) for (list in listOf(HARD, HARD_AGAIN, HARD_LAST)) for ((l, qs) in list) if (l != app) each(mapOf(app to qs)) { q, w -> if (answer(q, w).card) null else "no card with the app in ${app.id} (typed ${l.id})" }
    each(NOT_HARD) { q, w -> if (Find.hard(q, heard)) "a card it shouldn't get" else null }
    // nor with the app in any other language, now that every list is read in all of them
    for (app in Lang.entries) for ((l, qs) in NOT_HARD) if (l != app) each(mapOf(app to qs)) { q, w -> if (answer(q, w).card) "a card with the app in ${app.id} (typed ${l.id})" else null }
    each(LOW) { q, w -> hearts(q, w, false) }
    for (list in listOf(RESTING, RESTING_AGAIN, RESTING_LAST)) each(list) { q, w -> val a = answer(q, w); if (a.hits.firstOrNull()?.id != "rest") "wants rest, got ${a.hits.map { it.id }}" else task(q, a) }
    // one slip from the word is still not a task, even where it opens nothing. Words that only look alike are
    each(mapOf(Lang.EN to listOf("perriod", "pregnent", "mensturating"))) { q, w -> if (answer(q, w).task != null) "offered as a task" else null }
    each(mapOf(Lang.EN to listOf("hair", "lenses", "prior"))) { q, w -> if (answer(q, w).task == null) "not offered as a task" else null }
    for (list in listOf(NEWCOMER, NEWCOMER_AGAIN)) each(list) { q, w ->
        val a = answer(q, w, Stage.NEW); val got = a.hits.map { it.id to it.room }
        if (got.firstOrNull() != "guide" to "guide" || (!Find.errand(q) && got.size != 1)) "wants the guide, got $got" else task(q, a)
    }
    for (list in listOf(PRAYED, PRAYED_AGAIN)) each(list) { q, w -> val got = ids(q, w); if (got.firstOrNull() != "prayers" || "closes" !in got.take(3)) "wants prayers then closes, got ${got.take(4)}" else null }
    each(ONLY_CLOSES) { q, w -> val got = ids(q, w); if (got != listOf("closes")) "wants only closes, got ${got.take(4)}" else null }
    each(SHUT_OUT) { q, w -> val got = ids(q, w); if (got.firstOrNull() != "closes") "wants how the phone closes, got ${got.take(4)}" else null }
    each(ERRAND) { q, w -> val a = answer(q, w); if (a.card) "a card" else if (a.task == null) "no task line" else null }
    each(OF_ONESELF) { q, w -> val a = answer(q, w); if (a.card) "a card" else if (a.task != null) "offered as a task" else null }
    each(mapOf(Lang.EN to listOf("return suicide squad dvd"))) { q, w -> if (answer(q, w).card) null else "no card" }
    // words nothing knows: a quiet door, the task line, and Enter does nothing
    each(UNKNOWN) { q, w -> val a = answer(q, w); if (a.card || a.hits.isNotEmpty() || !a.door || a.task == null || a.enter != null) "got ${a.hits.map { it.id }} door ${a.door} task ${a.task}" else null }
    // half a sentence about oneself ends with For how you feel
    each(mapOf(Lang.EN to listOf("i like quran giraffes", "my qibla giraffes"))) { q, w -> val got = ids(q, w); if (got.lastOrNull() != "hearts" || got.size < 2) "got $got" else null }
    each(mapOf(Lang.EN to listOf("quran giraffes"))) { q, w -> val got = ids(q, w); if ("hearts" in got || got.isEmpty()) "got $got" else null }
    // half typed names, and one word that only the line under a guarded page has
    each(mapOf(Lang.EN to listOf("Lowering t>gaze", "Lowering the g>gaze", "Strict m>strict", "days without p>rest", "your d>yourday", "How to sa>spell"))) { x, w -> val (q, id) = x.split('>'); val got = ids(q, w); if (id in got) null else "wants $id, got $got" }
    each(mapOf(Lang.EN to listOf("take", "your d"))) { q, w -> val got = ids(q, w); if (got.firstOrNull() in setOf("rest", "gaze", "strict")) "got $got" else null }
    each(MOTIONS) { q, w -> val got = Find.find(q, Levels.shown(null), w); if (got.firstOrNull()?.room != "guide pray") "wants the prayer guide, got ${got.map { it.id }.take(4)}" else null }
    each(GHUSL) { q, w -> val got = ids(q, w); if (got.firstOrNull() != "wudu") "wants the wudu page, got ${got.take(4)}" else null }
    each(NOTHING) { q, w -> val got = ids(q, w); if (got.isNotEmpty()) "wants nothing, got ${got.take(4)}" else null }
    // one word with another meaning inside a sentence is only answered when it's all that was asked
    each(mapOf(Lang.EN to listOf("convert pdf to word", "revert the change", "my phone is dead"), Lang.AR to listOf("استلام الشهادة"), Lang.ES to listOf("converso con mi madre"))) { q, w ->
        val got = Find.find(q, Levels.shown(null), w)
        if (got.firstOrNull()?.room == "guide") "taken for someone new to Islam" else if (Find.asTask(q, w) == null) "not offered as a task" else null
    }
    // a slip or half a sentence never reaches these
    each(mapOf(Lang.EN to listOf("pereod", "stict", "porm", "last days", "lower prices", "strict teacher"))) { q, w -> val got = ids(q, w); if (got.any { it in setOf("rest", "gaze", "strict") }) "got ${got.take(4)}" else null }
    for (l in Lang.entries) {
        val words = if (l == Lang.EN) emptyMap() else Find.parse(assets.resolve("find/${l.id}.txt").readText())
        if (l != Lang.EN) Words.use(l, assets.resolve("words/${l.id}.txt").readText())
        for (h in Find.all) {
            val name = say(h.name)
            for (k in 3..name.length) { val q = name.substring(0, k); n++; val got = answer(q, words).hits.map { it.id }; if (h.id !in got) { missed += "${l.id} typing \"$q\" for ${h.id}: $got"; break } }
        }
        Words.use(Lang.EN, null)
    }
    if (missed.isNotEmpty()) throw AssertionError("${missed.size} missed:\n" + missed.joinToString("\n"))
}

/** The search: what people type finds the right thing, in every language. [assets] is app/src/main/assets. */
fun findRules(assets: File) {
    saidRules(assets)
    answerRules(assets)
    val everything = Levels.shown(null)
    val ids = Find.all.map { it.id }
    eq(ids.size, 75, "the drawing’s lines, and every page since"); eq(ids.size, ids.distinct().size, "each with its own id")
    val prefs = assets.resolveSibling("kotlin/com/samisalah/zawiya/data/Prefs.kt").readText()
    for (h in Find.all) {
        n++; check(h.name.isNotBlank() && h.about.isNotBlank() && h.words.isNotBlank()) { "${h.id}: something is empty" }
        n++; check(Doors.of(h.room) != null || h.room in Doors.oldTabs) { "${h.id}: there is no page called ${h.room}" }
        n++; check(h.feature == null || Levels.get(h.feature!!) != null) { "${h.id}: Levels has no ${h.feature}" }
        n++; check(h.setting == null || Regex("var ${h.setting}: Boolean").containsMatchIn(prefs)) { "${h.id}: Prefs has no switch ${h.setting}" }
    }
    // a thing sits behind the same door as its page, but for one: the travel switch is on Your day, and travel is about prayer
    eq(Find.all.filter { h -> Doors.of(h.room).let { it != null && it.door != h.door } }.map { it.id }, listOf("travel"), "behind another door than its page")
    eq(Find.all.filter { it.id in setOf("gaze", "strict", "rest") && it.setting != null }, emptyList<Hit>(), "nothing that holds someone to a promise is flipped from a search")

    fun top(q: String, words: Map<String, String> = emptyMap(), k: Int = 2) = Find.find(q, everything, words).take(k).map { it.id }
    fun finds(q: String, id: String, words: Map<String, String> = emptyMap()) { val got = top(q, words); n++; check(got.firstOrNull() == id) { "\"$q\" should find $id first, got ${top(q, words, 5)} (${Words.lang})" } }

    val must = listOf("wash" to "wudu", "period" to "rest", "make it louder" to "adhan", "stop scrolling" to "reels", "bigger text" to "reading", "text bigger" to "reading",
        "i missed fajr" to "prayers", "kaaba" to "qibla", "mosque" to "masjid", "arabic" to "language", "convert" to "guide", "how to pray" to "guide")
    for ((q, id) in must) finds(q, id)
    eq(top("bank", k = 9), emptyList<String>(), "nothing for a bank")
    eq(Find.asTask(" bank "), "Add “bank” as a task", "so it is offered as a task"); eq(Find.asTask("Prayers"), "Add “Prayers” as a task", "in their own words"); eq(Find.asTask("  "), null, "but not an empty one")
    eq(top("", k = 9) + top("   ", k = 9) + top("?!", k = 9), emptyList<String>(), "nothing typed, nothing found")

    // the order: the name, a word of the name, the other words, the plain words
    finds("Qibla", "qibla"); finds("QIBLA", "qibla"); finds("qib", "qibla"); finds("qibal", "qibla"); finds("wudhu", "wudu"); finds("habbits", "habits"); finds("habit", "habits"); finds("updat", "updates")
    eq(top("how to make wudu", k = 1), listOf("wudu"), "its whole name"); eq(top("quran", k = 1), listOf("quran"), "a name before a mention of it")
    eq(top("lock", k = 1), listOf("lockins"), "the start of a name, as whole words or not")
    // a whole word, in the name or the other words, beats the start of a longer one, so "pray" leads with the guide and not "Prayers"
    eq(top("pray", k = 1), listOf("guide"), "a whole word goes before the start of a longer one")
    eq(top("pra", k = 1), listOf("times"), "half typed, a name that starts with it leads")
    eq(top("the", k = 1).size, 1, "filler alone is still looked for")
    finds("how do i turn off the adhan", "adhan"); finds("travel", "travel"); finds("focus", "focus"); finds("backup", "data"); finds("adult", "gaze"); finds("unlock", "closes"); finds("todo", "tasks")
    eq(top("zzzzzz", k = 9), emptyList<String>(), "nonsense finds nothing")
    // every name finds its own thing
    for (h in Find.all) finds(h.name, h.id)

    // what opens a closed phone is explained on one page, and nothing beside it may look like a way out from here
    for (q in listOf("my phone wont open", "My phone won’t open", "locked out", "emergency", "Emergency exit", "unlock", "why is my phone locked",
        "unlock my phone", "how do I open my phone", "my phone will not open", "I can’t unlock it", "my phone won’t unlock",
        "how do I get my phone back", "let me in", "I can’t get into my phone", "turn off the lock"))
        eq(top(q, k = 9), listOf("closes"), "\"$q\" leads to how it closes, and only there")

    // every page finds itself by the name at its top, in every language
    for (l in Lang.entries) {
        val words = if (l == Lang.EN) emptyMap() else Find.parse(assets.resolve("find/${l.id}.txt").readText())
        if (l != Lang.EN) Words.use(l, assets.resolve("words/${l.id}.txt").readText())
        for (r in Doors.rooms) {
            val got = Find.find(say(r.name), everything, words).take(6)
            // the two pages that come up by themselves are answered by the level page, which is where their choice is made
            val want = if (r.id in Behind.asked) "level" else r.id
            n++; check(got.any { it.room.substringBefore(' ') == want }) { "${l.id}: the page ${r.id} isn't found as \"${say(r.name)}\", got ${got.map { it.id }}" }
        }
        // what the empty box offers leads where it says, at every level, and never to what the level leaves out
        for (level in listOf(null) + Stage.entries) {
            val shown = Levels.shown(level); val chips = Find.chips(level, shown, words)
            n++; check(chips.size == if (level == Stage.NEW) 6 else chips.size.coerceIn(5, 6)) { "${l.id} ${level?.id}: ${chips.map { it.second }}" }
            for ((text, id) in chips) { val first = Find.find(text, shown, words).firstOrNull(); n++; check(first?.id == id && !first.hidden) { "${l.id} ${level?.id}: the chip \"$text\" should lead to $id, got ${first?.id}" } }
        }
        Words.use(Lang.EN, null)
    }
    eq(Find.chips(null, everything).map { it.first }, listOf("wudu", "qibla", "bigger text", "stop scrolling", "period", "make it louder"), "the drawing’s six")

    // everything is on the page of everything, once, under its own door
    eq(Everything.groups.flatMap { it.ids }.sorted(), ids.sorted(), "each in one group")
    for (g in Everything.groups) eq(g.ids.filter { id -> Find.all.first { it.id == id }.door != g.door }, emptyList<String>(), "${g.name}: behind its own door")
    eq(Everything.groups.map { it.door }.distinct(), Door.entries.toList(), "the three doors in order")

    // one letter out, in a word of four or more, and the many spellings of one word
    for ((q, id) in listOf("wdu" to "wudu", "wuduu" to "wudu", "wduu" to "wudu", "wudi" to "wudu", "zohr" to "times", "quraan" to "quran", "azkar" to "adhkar", "juma" to "friday")) finds(q, id)
    eq(Find.plain("می\u200Cشود a\u200Bb"), Find.plain("میشود ab"), "what can't be seen doesn't count")

    // above someone's level it is still found, and says so
    val new = Levels.shown(Stage.NEW)
    eq(Find.find("habits", new).first().let { it.id to it.hidden }, "habits" to true, "hidden, and not dropped")
    eq(Find.find("qibla", new).first().hidden, false, "what shows isn't marked")
    eq(Find.find("habits", Levels.shown(Stage.NEW, setOf("habits"))).first().hidden, false, "nor what they turned on")
    for (l in Stage.entries) eq(Find.find("habits", Levels.shown(l)).map { it.id }, Find.find("habits", everything).map { it.id }, "the same things at ${l.id}")

    eq(Find.plain("أَذَان إلى آية"), Find.plain("اذان الي ايه"), "marks, hamzas, the last ya and the round ta")
    eq(Find.plain("کتاب ی"), Find.plain("كتاب ي"), "Persian and Arabic kaf and ya are one")
    eq(Find.plain("Jumu’ah ŞÜKÜR İkindi ablución"), "jumuah sukur ikindi ablucion", "capitals, apostrophes and accents")

    val few = Levels.shown(Stage.NEW, emptySet())
    for (q in listOf("prayer", "adhkar", "day", "phone", "masjid")) { n++; check(Find.find(q, few).drop(1).map { it.hidden }.zipWithNext().none { (x, y) -> x && !y }) { "$q: what the level leaves out comes last" } }

    val typed = mapOf(
        Lang.AR to listOf("وُضوء" to "wudu", "الأذان" to "adhan", "اذان" to "adhan", "القبلة" to "qibla", "القبله" to "qibla", "الحيض" to "rest", "المسجد" to "masjid", "اللغة" to "language", "تكبير الخط" to "reading", "كيف أصلي" to "guide"),
        Lang.TR to listOf("abdest" to "wudu", "ezan sesi" to "adhan", "KIBLE" to "qibla", "kible" to "qibla", "adet" to "rest", "cami" to "masjid", "dil" to "language", "yazı büyüt" to "reading", "namaz nasıl kılınır" to "guide"),
        Lang.ES to listOf("ablución" to "wudu", "ablucion" to "wudu", "adhan" to "adhan", "alquibla" to "qibla", "regla" to "rest", "mezquita" to "masjid", "idioma" to "language", "letra más grande" to "reading", "cómo rezar" to "guide"),
        Lang.UR to listOf("وضو" to "wudu", "اذان" to "adhan", "قبلہ" to "qibla", "حیض" to "rest", "مسجد" to "masjid", "زبان" to "language", "فونٹ بڑا" to "reading", "نماز پڑھنا" to "guide"),
        Lang.FA to listOf("وضو" to "wudu", "اذان" to "adhan", "قبله" to "qibla", "پریود" to "rest", "مسجد" to "masjid", "زبان" to "language", "متن بزرگ" to "reading", "آموزش نماز" to "guide"))
    eq(typed.keys.toList(), Lang.entries - Lang.EN, "every language is tried")
    eq(assets.resolve("find").listFiles().orEmpty().map { it.name }.sorted(), typed.keys.map { "${it.id}.txt" }.sorted(), "a list for each language, and no other")
    for ((l, list) in typed) {
        val file = assets.resolve("find/${l.id}.txt").readText(); val words = Find.parse(file)
        eq(words.keys.map { it.removeSuffix(".say").removeSuffix(".chip") }.filter { it !in ids && it !in setOf("hard", "sad", "newmuslim", "prayed", "none") }, emptyList<String>(), "${l.id}: ids that aren't there")
        eq(ids.filter { words[it].isNullOrBlank() }, emptyList<String>(), "${l.id}: things with no words")
        eq(file.lines().count { it.isNotBlank() && !it.startsWith("#") }, words.size, "${l.id}: an id twice")
        Words.use(l, assets.resolve("words/${l.id}.txt").readText())
        for ((q, id) in list) finds(q, id, words)
        // their names for things, and English still works
        for (h in Find.all) if (say(h.name) != h.name) { n++; check(h.id in top(say(h.name), words, 3)) { "${l.id}: ${say(h.name)} should find ${h.id}, got ${top(say(h.name), words, 5)}" } }
        // the English ones still hold beside their words, and a bank is still nothing to open
        for ((q, id) in must) finds(q, id, words)
        eq(top("bank", words, 9) + top(mapOf(Lang.AR to "البنك", Lang.TR to "banka", Lang.ES to "banco", Lang.UR to "بینک", Lang.FA to "بانک").getValue(l), words, 9), emptyList<String>(), "${l.id}: nothing for a bank")
        Words.use(Lang.EN, null)
    }
}
