"""Makes core/Recited.kt: what the Prophet ﷺ is reported to have recited, and in which prayer. Run it the same way as
adhkar.py. The Arabic of every report is cut from the databases. The only Arabic typed here is search words.

It stops if a report does not hold the surahs or verses it is listed under, if something is called his habit and the
words do not say so, or if a grader it reads calls the report weak."""
import os,sys
sys.dont_write_bytecode=True
HERE=os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(HERE,'adhkar.py'),encoding='utf8').read().split("AH='Abu Hurayrah")[0])   # only its functions, up to where its own texts begin

# number: (name, words that show a report means it, words near the surah's own start in the Quran or '' for a name only)
SURAHS={2:('Al-Baqarah','البقرة',''),3:('Al Imran','آل عمران',''),4:('An-Nisa','النساء',''),7:('Al-A’raf','الأعراف',''),
17:('Al-Isra','بني إسرائيل',''),23:('Al-Mu’minun','المؤمنين',''),32:('As-Sajdah','السجدة|الم تنزيل','تنزيل الكتاب'),
39:('Az-Zumar','الزمر',''),50:('Qaf','ق والقرآن|بقاف|أخذت ق','والقرآن المجيد'),52:('At-Tur','الطور','والطور'),54:('Al-Qamar','اقتربت','اقتربت الساعة'),
62:('Al-Jumu’ah','سورة الجمعة',''),63:('Al-Munafiqun','المنافق','المنافقون'),76:('Al-Insan','هل أتى','هل أتى على الإنسان'),
77:('Al-Mursalat','المرسلات','والمرسلات عرفا'),81:('At-Takwir','عسعس','والليل إذا عسعس'),85:('Al-Buruj','البروج','ذات البروج'),
86:('At-Tariq','الطارق','والسماء والطارق'),87:('Al-A’la','سبح اسم ربك','سبح اسم ربك الأعلى'),88:('Al-Ghashiyah','الغاشية|هل أتاك','حديث الغاشية'),
91:('Ash-Shams','الشمس وضحاها','والشمس وضحاها'),92:('Al-Layl','الليل إذا يغشى','والليل إذا يغشى'),95:('At-Tin','التين','والتين والزيتون'),
99:('Az-Zalzalah','إذا زلزلت','إذا زلزلت الأرض'),109:('Al-Kafirun','الكافرون','قل يا أيها الكافرون'),112:('Al-Ikhlas','قل هو الله أحد','قل هو الله أحد'),
113:('Al-Falaq','الفلق|المعوذتين','أعوذ برب الفلق'),114:('An-Nas','برب الناس|المعوذتين','أعوذ برب الناس')}
VERSES={'2:136':'قولوا آمنا بالله وما أنزل إلينا','3:52':'آمنا بالله واشهد بأنا مسلمون','3:64':'تعالوا إلى كلمة سواء'}

Q={(v['chapter'],v['verse']):v['text'] for v in json.load(open('simple.json',encoding='utf8'))['quran']}
# the Quran file spells a few words its own way, so compare without alefs and hamzas
def loose(s): return re.sub('[اءو ]','',flat(s)[0])
for n,(_,_,q) in SURAHS.items():
    if q: assert loose(q) in loose(' '.join(Q[n,v] for v in range(1,19) if (n,v) in Q)),('not how surah starts',n)
for k,w in VERSES.items(): assert loose(w) in loose(Q[tuple(map(int,k.split(':')))]),('not that verse',k)

SHORT={'b':'Bukhari','m':'Muslim','d':'Abu Dawud','t':'Tirmidhi','n':'Nasa’i','i':'Ibn Majah'}
WEAK=('daif','shadh','munkar','mawdu')
def letters(s): return re.sub(' +',' ',re.sub('[^ء-ي ]','',flat(s)[0]))
def holds(ref,surahs,verses):
    s=letters(raw(ref)[0])
    if verses=='3:190-200':   # a report names the surah, or quotes how the first of these verses goes on
        o=letters('والنهار لآيات'); assert letters('آل عمران') in s or o in s,(ref,verses); return
    if verses:
        for v in verses.split(', '): assert letters(VERSES[v]) in s,(ref,'lacks verse',v)
        return
    for n in surahs: assert any(letters(w) in s for w in SURAHS[n][1].split('|')),(ref,'lacks surah',n)
def sound(ref):
    if ref[0] in 'bm': return
    _,x,b0=raw(ref); g=x.get('grades') or load(b0)[1].get(x['hadithnumber'],{}).get('grades') or []
    mine=[i for i in g if i['name'] in WHO]
    assert mine,(ref,'no grade')
    for i in mine: assert not any(w in i['grade'].lower() for w in WEAK),(ref,i['name'],i['grade'])
def cite(refs):
    books={}
    for r in refs:
        b,n=r.split(':'); n=n.split('.')[0]
        if n not in books.setdefault(b,[]): books[b].append(n)
    return ', '.join(f'{SHORT[b]} {", ".join(v)}' for b,v in books.items())

def r(ref,start,end,surahs,habit,en,also=(),verses='',**which):
    ar=tidy(cut(raw(ref)[0],start,end,**which))
    for a,b in ('﴿﴾','()'):   # a cut that ends on the last word of a verse leaves its bracket behind
        if ar.count(a)>ar.count(b): ar+=b
    if surahs: holds(ref,surahs,verses)
    for a in also:
        if surahs: holds(a,surahs,verses)
    for x in (ref,*also): sound(x)
    if habit:
        f=flat(ar)[0]
        assert re.search(r'(كان|كانت|لا ينام).*(يقرا|يقرو|فقرا|يوتر|حتي يقرا|فيخفف)',f) or ' كل ' in f,(ref,'the words do not say it was his habit',ar)
    names(ref,en,ar)
    return dict(surahs=list(surahs),verses=verses,habit=habit,ar=ar,en=en,cite=cite((ref,*also)),grades=grades(ref))

# what the English names, and what the Arabic on the page then has to hold: a cut that stops early or starts late fails here
NAMED={'Fajr':'الفجر|الصبح|الغداة','Dhuhr':'الظهر','Asr':'العصر','Maghrib':'المغرب','Isha':'العشاء','Jumu’ah':'الجمعة','Friday':'جمعة','two Eids':'العيدين',
    'the Messenger of Allah':'رسول الله','the Prophet':'النبي|رسول الله','Abu Hurayrah':'ابي هريرة|ابو هريرة','Aishah':'عائشة','Hudhayfah':'حذيفة',
    'Awf ibn Malik':'عوف بن مالك','Ibn Abbas':'ابن عباس|عبد الله بن عباس','Maymunah':'ميمونة','Umm Hisham':'ام هشام','Umm al-Fadl':'ام الفضل',
    'Amr ibn Hurayth':'عمرو بن حريث','Juhaynah':'جهينة','Uqbah':'عقبة','as-Sa’ib':'السائب','Jubayr':'جبير','Al-Bara':'البراء','Zayd':'زيد',
    'Marwan':'مروان','Umar':'عمر','Abu Waqid':'ابا واقد','An-Nu’man':'النعمان'}
def names(ref,en,ar):
    a=letters(ar)
    for word,need in NAMED.items():
        if re.search(r'\b'+word+r'\b',en): assert any(letters(n) in a for n in need.split('|')),(ref,'the English names '+word+' and the Arabic shown does not',ar)

# ---- what is reported ----
friday_fajr=[r('b:891','كان النبي','على الإنسان',[32,76],True,
    "On Fridays, in the Fajr prayer, the Prophet ﷺ used to recite Alif Lam Mim, Tanzil, as-Sajdah, and Has there not come upon man.",also=['b:1068','m:879.01','m:880.02'])]
jumuah=[
    r('m:879.01','أن النبي','والمنافقين',[62,63],True,na=2,en="In the Jumu’ah prayer the Prophet ﷺ used to recite Surah al-Jumu’ah and al-Munafiqun.",also=['m:877.01']),
    r('n:1422','كان رسول الله','الغاشية',[87,88],True,"The Messenger of Allah ﷺ used to recite in the Jumu’ah prayer: Glorify the name of your Lord, the Most High, and Has there come to you the story of the Overwhelming.",also=['m:878.01','d:1125']),
    r('m:878.03','كتب الضحاك','هل أتاك',[62,88],True,"An-Nu’man ibn Bashir was asked what the Messenger of Allah ﷺ recited on Friday besides Surah al-Jumu’ah. He said: He used to recite, Has there come to you.",also=['d:1123'])]
eid=[
    r('m:891.01','أن عمر','وانشق القمر',[50,54],True,"Umar asked Abu Waqid what the Messenger of Allah ﷺ used to recite at al-Adha and al-Fitr. He said: He used to recite in them Qaf, by the glorious Quran, and The Hour has drawn near and the moon has split.",also=['t:534']),
    r('m:878.01','كان رسول الله','الغاشية',[87,88],True,"The Messenger of Allah ﷺ used to recite at the two Eids and at Jumu’ah: Glorify the name of your Lord, the Most High, and Has there come to you the story of the Overwhelming.",also=['n:1568','t:533'])]
before_fajr=[
    r('m:726','أن رسول الله','هو الله أحد',[109,112],False,"In the two rakat of Fajr the Messenger of Allah ﷺ recited Say, O you who disbelieve, and Say, He is Allah, One.",also=['d:1256','n:945','i:1148']),
    r('m:727.02','كان رسول الله','وبينكم',[2,3],True,"In the two rakat of Fajr the Messenger of Allah ﷺ used to recite Say, we believe in Allah and what was sent down to us, and the verse in Al Imran, Come to a word that is fair between us and you.",verses='2:136, 3:64'),
    r('m:727.01','أن رسول الله','مسلمون',[2,3],True,"In the first of the two rakat of Fajr he used to recite the verse in al-Baqarah, Say, we believe in Allah and what was sent down to us, and in the second, We believe in Allah, and bear witness that we have submitted.",verses='2:136, 3:52')]
before_fajr_len=[r('m:724.04','عن عائشة','بأم القرآن',[],True,"Aishah said: The Messenger of Allah ﷺ used to pray the two rakat of Fajr so lightly that I would say, did he recite al-Fatihah in them?")]
witr=[r('n:1699','أن رسول الله','هو الله أحد',[87,109,112],True,"The Messenger of Allah ﷺ used to pray witr with three rakat. In the first he would recite Glorify the name of your Lord, the Most High, in the second Say, O you who disbelieve, and in the third Say, He is Allah, One.",also=['t:462','i:1171','i:1172'])]
tawaf=[r('t:869','أن رسول الله','هو الله أحد',[109,112],False,"In the two rakat of tawaf the Messenger of Allah ﷺ recited the two surahs of sincerity, Say, O you who disbelieve, and Say, He is Allah, One.",also=['m:1218.01','n:2963'])]
sleep=[
    r('b:5017','أن النبي','ثلاث مرات',[112,113,114],True,"Every night when he went to his bed, the Prophet ﷺ would bring his palms together, blow into them, and recite into them Say, He is Allah, One, and Say, I seek refuge in the Lord of daybreak, and Say, I seek refuge in the Lord of people. Then he would wipe what he could of his body, starting with his head, his face and the front of his body. He did that three times.",also=['d:5056','t:3402']),
    r('t:2920','كان النبي','والزمر',[17,39],True,"The Prophet ﷺ would not sleep until he had recited Bani Isra’il and az-Zumar.",also=['t:3405'])]
minbar=[r('m:873.02','عن أم هشام','خطب الناس',[50],True,"Umm Hisham said: For two years, or a year and part of one, our oven and the oven of the Messenger of Allah ﷺ were one. I learned Qaf, by the glorious Quran, from nowhere but the tongue of the Messenger of Allah ﷺ. He recited it every Friday on the minbar when he spoke to the people.",also=['m:872.01','d:1102'])]
night=[
    r('m:772','عن حذيفة','تعوذ تعوذ',[2,4,3],False,"Hudhayfah said: I prayed with the Prophet ﷺ one night. He began al-Baqarah. I thought he would bow at a hundred verses, but he went on. I thought he would pray it through in one rakah, but he went on. I thought he would bow with it. Then he began an-Nisa and recited it, then he began Al Imran and recited it. He recited slowly. At a verse that glorifies Allah he glorified Him, at a verse with something to ask for he asked, and at a verse about seeking refuge he sought refuge."),
    r('d:873','عن عوف','سورة سورة',[2,3],False,"Awf ibn Malik said: I stood with the Messenger of Allah ﷺ one night. He stood and recited Surah al-Baqarah, stopping to ask at every verse of mercy and to seek refuge at every verse of punishment. Then he bowed as long as he had stood, saying: Glory be to the Owner of might, dominion, greatness and majesty. Then he prostrated as long as he had stood and said the same. Then he stood and recited Al Imran, and then one surah after another."),
    r('b:183','أن عبد الله بن عباس','سورة آل عمران',[3],False,"On waking in the night. Ibn Abbas spent a night at the house of his aunt Maymunah, the wife of the Prophet ﷺ. He lay across the pillow, and the Messenger of Allah ﷺ and his wife lay along it. The Messenger of Allah ﷺ slept until the middle of the night, or a little before or after. Then he woke, sat up wiping the sleep from his face with his hand, and recited the last ten verses of Surah Al Imran.",verses='3:190-200',also=['b:4569','b:4570'])]
fajr=[
    r('m:458.01','إن النبي','المجيد',[50],True,"The Prophet ﷺ used to recite Qaf, by the glorious Quran, in Fajr.",also=['m:457.01']),
    r('m:456','عن عمرو بن حريث','عسعس',[81],False,"Amr ibn Hurayth heard the Prophet ﷺ recite in Fajr: By the night as it departs."),
    r('d:816','أن رجلا','عمدا',[99],False,"A man of Juhaynah heard the Prophet ﷺ recite When the earth is shaken in both rakat of Fajr. He said: I do not know whether the Messenger of Allah ﷺ forgot, or did that on purpose."),
    r('n:952','عن عقبة بن عامر','صلاة الفجر',[113,114],False,"Uqbah ibn Amir asked the Prophet ﷺ about the two surahs of refuge. Uqbah said: So the Messenger of Allah ﷺ led us with them in the Fajr prayer."),
    r('m:455','عن عبد الله بن السائب','سعلة فركع',[23],False,"Abdullah ibn as-Sa’ib said: The Prophet ﷺ led us in Fajr in Makkah. He began Surah al-Mu’minin, and when he reached the mention of Musa and Harun, or of Isa, a cough took him, so he bowed.")]
buruj=r('n:979','أن النبي','ونحوهما',[85,86],True,"The Prophet ﷺ used to recite in Dhuhr and Asr By the sky with its great stars, and By the sky and the night comer, and surahs like them.",also=['d:805','t:307'])
dhuhr=[buruj,
    r('m:459','كان النبي','أطول من ذلك',[92],True,"The Prophet ﷺ used to recite in Dhuhr By the night as it covers, in Asr something like it, and in Fajr something longer."),
    r('m:460','أن النبي','أطول من ذلك',[87],True,"The Prophet ﷺ used to recite in Dhuhr Glorify the name of your Lord, the Most High, and in Fajr something longer.")]
asr=[buruj]
maghrib=[
    r('b:765','عن محمد بن جبير','بالطور',[52],False,"Jubayr ibn Mut’im said: I heard the Messenger of Allah ﷺ recite at-Tur in Maghrib.",also=['m:463.01']),
    r('b:763','عن ابن عباس','في المغرب',[77],False,"Umm al-Fadl heard her son Ibn Abbas reciting al-Mursalat and said: My son, your reciting has reminded me of this surah. It was the last I heard the Messenger of Allah ﷺ recite in Maghrib.",also=['m:462.01']),
    r('n:991','أن رسول الله','ركعتين',[7],False,"The Messenger of Allah ﷺ recited Surah al-A’raf in the Maghrib prayer, dividing it between two rakat.")]
isha=[
    r('n:999','أن رسول الله','من السور',[91],True,"The Messenger of Allah ﷺ used to recite in the Isha prayer By the sun and its brightness, and surahs like it.",also=['t:309']),
    r('b:769','سمع البراء','قراءة',[95],False,"Al-Bara said: I heard the Prophet ﷺ recite By the fig and the olive in Isha, and I never heard anyone with a finer voice or recitation than his.",also=['b:767','m:464.01'])]

# ---- how long ----
longer_first=r('b:759','كان النبي','من صلاة الصبح ويقصر في الثانية',[],True,"In the first two rakat of Dhuhr the Prophet ﷺ used to recite al-Fatihah and two surahs, making the first rakah longer and the second shorter, and sometimes he let a verse be heard. In Asr he used to recite al-Fatihah and two surahs, and made the first rakah longer. He used to lengthen the first rakah of Fajr and shorten the second.")
verses=r('m:452.02','أن النبي','قدر نصف ذلك',[],True,"In each of the first two rakat of Dhuhr the Prophet ﷺ used to recite about thirty verses, and in the last two about fifteen. In each of the first two of Asr about fifteen verses, and in the last two half of that.")
LIKE="Abu Hurayrah said he never prayed behind anyone whose prayer was closer to that of the Messenger of Allah ﷺ than one man. "
def like(end,says): return r('n:983','عن أبي هريرة',end,[],False,LIKE+says)
sixty=r('m:461.01','أن رسول الله','إلى المائة',[],True,"The Messenger of Allah ﷺ used to recite from sixty to a hundred verses in the Fajr prayer.",also=['b:541'])
whole='سورتين طويلتين'
his_like=like(whole,"That man made the first two rakat of Dhuhr long and the last two light, kept Asr light, recited the short surahs of the last part of the Quran in Maghrib, By the sun and its brightness and surahs like it in Isha, and two long surahs in Fajr.")
zayd=r('b:764','عن مروان','الطوليين',[],False,"Zayd ibn Thabit asked Marwan: Why do you recite short surahs in Maghrib, when I have heard the Prophet ﷺ recite the longer of the two long ones?")

NOTHING='Nothing is fixed for this prayer'
def occ(id,title,said,told,length=(),brief=NOTHING): return (id,title,said,brief,told,list(length))
OCCASIONS=[
occ('fajr','Fajr','Nothing is fixed for Fajr. He recited different surahs.',fajr,[sixty,longer_first,his_like]),
occ('friday_fajr','Fajr on Friday','For Fajr on Friday, he used to recite these two.',friday_fajr,brief='As-Sajdah and Al-Insan'),
occ('dhuhr','Dhuhr','Nothing is fixed for Dhuhr. He recited different surahs.',dhuhr,[verses,longer_first,his_like]),
occ('asr','Asr','Nothing is fixed for Asr. He recited different surahs.',asr,[verses,longer_first,his_like]),
occ('maghrib','Maghrib','Nothing is fixed for Maghrib. He recited different surahs, some of them long.',maghrib,[zayd,his_like]),
occ('isha','Isha','Nothing is fixed for Isha. He recited different surahs.',isha,[his_like]),
occ('jumuah','Jumu’ah','For Jumu’ah, he used to recite one of these pairs.',jumuah,brief='He had pairs he used to recite'),
occ('eid','The Eid prayers','At both Eids, he used to recite one of these pairs.',eid,brief='He had pairs he used to recite'),
occ('before_fajr','Two rakat before Fajr','In the two light rakat before Fajr, these are reported.',before_fajr,before_fajr_len),
occ('after_maghrib','Two rakat after Maghrib','Nothing is fixed for the two rakat after Maghrib. Scholars differ on the reports that name surahs, so they’re left out.',[]),
occ('witr','Witr','In witr of three rakat, he used to recite one of these in each.',witr),
occ('night','Night prayer','Nothing is fixed for the night prayer.',night),
occ('tawaf','Two rakat after tawaf','In the two rakat after tawaf, these are reported.',tawaf),
occ('sleep','Before sleeping','Before sleeping, he used to recite these.',sleep),
occ('minbar','On Friday, from the minbar','In his Friday khutbah, he used to recite this.',minbar)]
# witr is one surah a rakah
assert OCCASIONS[10][0]=='witr'
OCCASIONS[10]=('witr','Witr','In witr of three rakat, he used to recite these, one in each.',NOTHING,witr,[])

def k(s): return '"'+nf(s).replace('\\','\\\\').replace('"','\\"').replace('$','\\$')+'"'
def lst(t,v): return 'listOf<%s>(%s)'%(t,', '.join(v))
def told(x): return 'Told(%s, %s, %s,\n            %s,\n            %s,\n            %s, %s)'%(lst('Int',map(str,x['surahs'])),k(x['verses']),'true' if x['habit'] else 'false',k(x['ar']),k(x['en']),k(x['cite']),lst('Pair<String, String>',[f'{k(a)} to {k(b)}' for a,b in x['grades']]))
used=sorted({n for o in OCCASIONS for x in o[4] for n in x['surahs']})
assert set(used)==set(SURAHS),set(SURAHS)^set(used)
o=['package com.samisalah.zawiya.core','','import java.time.DayOfWeek','import java.time.LocalDate','',
'/** One report. [habit] is true when its own words say he used to do it, and false when it tells of a time he was heard or seen. A report about how long he recited names no [surahs]. */',
'class Told(val surahs: List<Int>, val verses: String, val habit: Boolean, val ar: String, val en: String, val cite: String, val grades: List<Pair<String, String>>)','',
'/** One prayer or time. [said] is the answer in one plain sentence, and [brief] the same in a few words. */',
'class Recital(val id: String, val title: String, val said: String, val brief: String, val told: List<Told>, val length: List<Told>)','',
'/**',' * What the Prophet ﷺ is reported to have recited. Made by tools/recited.py, which cuts the Arabic out of the hadith databases,',
' * so change the script and not this file. Weak and disputed reports are left out. Everything here is still pending scholar review.',' */','object Recited {',
'    val names: Map<Int, String> = mapOf(%s)'%', '.join(f'{n} to {k(SURAHS[n][0])}' for n in used),'']
for id,title,said,brief,t_,ln in OCCASIONS:
    o.append(f'    private fun {id}() = Recital({k(id)}, {k(title)},\n        {k(said)},\n        {k(brief)},\n        {lst("Told",[told(x) for x in t_])},\n        {lst("Told",[told(x) for x in ln])})\n')
o+=['    val all: List<Recital> by lazy { listOf(%s) }'%', '.join(o_[0]+'()' for o_ in OCCASIONS),
'    fun get(id: String): Recital? = all.firstOrNull { it.id == id }','',
'    /**',
'     * What belongs to [prayer] on [date], the prayer itself first and then what is prayed or done around it.',
'     * [jumuah] is true when this Dhuhr is Jumu’ah at the masjid. Someone praying at home on Friday prays Dhuhr.',
'     */',
'    fun of(prayer: Prayer, date: LocalDate, jumuah: Boolean, hijri: Hijri): List<Recital> {',
'        val friday = date.dayOfWeek == DayOfWeek.FRIDAY',
'        val own = when {',
'            prayer == Prayer.FAJR && friday -> "friday_fajr"',
'            prayer == Prayer.DHUHR && friday && jumuah -> "jumuah"',
'            else -> prayer.id',
'        }',
'        val around = when (prayer) {',
'            Prayer.FAJR -> listOf("before_fajr")',
'            Prayer.DHUHR -> if (own == "jumuah") listOf("minbar") else emptyList()',
'            Prayer.ASR -> emptyList()',
'            Prayer.MAGHRIB -> listOf("after_maghrib")',
'            Prayer.ISHA -> listOf("witr", "night", "sleep")',
'        }',
'        // the Eid prayer is in the morning, so it sits with Fajr and with Dhuhr',
'        val feast = if (hijri.eid && (prayer == Prayer.FAJR || prayer == Prayer.DHUHR)) listOf("eid") else emptyList()',
'        return (listOf(own) + feast + around).mapNotNull(::get)',
'    }','}','']
open(os.path.join(HERE,'../app/src/main/kotlin/com/samisalah/zawiya/core/Recited.kt'),'w',encoding='utf8',newline='\n').write('\n'.join(o))
print(len(OCCASIONS),'occasions,',sum(len(x[4])+len(x[5]) for x in OCCASIONS),'entries')
if len(sys.argv)>2:
    for x in OCCASIONS:
        for y in x[4]+x[5]: print('##',x[0],y['cite'],y['grades'],'\n   ',y['ar'])
