"""Makes core/HeartTexts.kt: the short dhikr for through the day, and the two reports behind the dua list.
Run it the same way as adhkar.py. It cuts, cleans and checks with the same functions, so both files come out alike."""
import os,sys
sys.dont_write_bytecode=True
HERE=os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(HERE,'adhkar.py'),encoding='utf8').read().split("AH='Abu Hurayrah")[0])   # only its functions, up to where its own texts begin
PART.update({('b',83):'Oaths and Vows',('m',4):'Prayer',('m',38):'Manners',('n',13):'Forgetfulness in Prayer'})
AH='Abu Hurayrah, who passed on more hadith than any other companion'

src('light','BOTH',AH,'b:6682','قال رسول الله',"The Messenger of Allah ﷺ said: “Two phrases are light on the tongue, heavy in the scale, and dear to the Most Merciful: Glory be to Allah, and praise be to Him. Glory be to Allah, the Most Great.”",
    also=['m:2694','t:3467','i:3806'],promise='Light on the tongue, heavy in the scale, and dear to the Most Merciful.',note='Al-Bukhari also has it at 6406, with the two phrases the other way around.')
src('treasure','BOTH','Abu Musa al-Ash’ari, whose name was Abdullah ibn Qays','b:6384','قال كنا مع النبي',"We were on a journey with the Prophet ﷺ, and whenever we climbed we said Allahu akbar. The Prophet ﷺ said: “People, go easy on yourselves. You aren’t calling someone deaf or absent. You are calling One who hears and sees.” Then he came up to me while I was saying to myself, There is no power and no strength except through Allah. He said: “Abdullah ibn Qays, say, There is no power and no strength except through Allah, for it is one of the treasures of Paradise.” Or he said: “Shall I tell you of a phrase that is one of the treasures of Paradise? There is no power and no strength except through Allah.”",
    also=['m:2704.01','i:3825'],promise='It is one of the treasures of Paradise.')
src('salawat-short','SOUND','Zayd ibn Kharijah','n:1292','قال سألت زيد',"Musa ibn Talhah said: I asked Zayd ibn Kharijah, and he said: I asked the Messenger of Allah ﷺ, and he said: “Send blessings on me, try hard in dua, and say: O Allah, send blessings on Muhammad and on the family of Muhammad.”")
src('salawat-one','MUSLIM',AH,'m:408','أن رسول الله',"The Messenger of Allah ﷺ said: “Whoever sends one blessing on me, Allah sends ten on him.”",also=['d:1530','n:1296'],promise='For each one, Allah sends ten blessings on you.')
src('four','MUSLIM','Samurah ibn Jundub','m:2137.01','قال رسول الله',"The Messenger of Allah ﷺ said: “The words most loved by Allah are four: Glory be to Allah, all praise is for Allah, there is no god but Allah, and Allah is the greatest. It doesn’t matter which of them you begin with. And don’t name your boy Yasar, Rabah, Najih or Aflah. You would ask, Is he there? He wouldn’t be, and someone would say, No.” They are only four, so don’t pass on more than that from me.",
    promise='The words most loved by Allah.',note='The second half is about names, which mean ease, profit, success and doing well. It’s here because it’s the same report.')
src('four-sun','MUSLIM',AH,'m:2695','قال رسول الله',"The Messenger of Allah ﷺ said: “To say Glory be to Allah, all praise is for Allah, there is no god but Allah, and Allah is the greatest, is dearer to me than everything the sun rises over.”",promise='Dearer to him than everything the sun rises over.')

def of(ref,a,b,**which): return tidy(cut(raw(ref)[0],a,b,**which))
THERE='سبحان الله والحمد لله ولا إله إلا الله والله أكبر'
FREE='The report doesn’t name a number. Say it as much as you like.'
# id, name, arabic, meaning, cite, times, sources, tip, other counts. "glory-sins", "turn", "turn-b" and "hundred" are already in core/Adhkar.kt
ALL=[
('m-glory','Glory and praise',of('b:6405','سبحان الله','وبحمده'),"Glory be to Allah, and praise be to Him.",'Bukhari 6405, Muslim 2691',100,'glory-sins','The report says a hundred times in a day.',[]),
('m-light','Two light phrases',of('b:6682','سبحان الله وبحمده','العظيم'),"Glory be to Allah, and praise be to Him. Glory be to Allah, the Most Great.",'Bukhari 6682, Muslim 2694',1,'light',FREE,[1,10,100]),
('m-treasure','A treasure of Paradise',of('m:2704.01','لا حول','إلا بالله',na=1,nb=1),"There is no power and no strength except through Allah.",'Bukhari 6384, Muslim 2704',1,'treasure',FREE,[1,10,100]),
('m-turn','Seeking forgiveness',of('b:6307','أستغفر الله','وأتوب إليه'),"I seek Allah’s forgiveness, and I turn back to Him.",'Bukhari 6307, Muslim 2702',100,'turn,turn-b','He said he did this a hundred times a day.',[]),
('m-alone','There is no god but Allah',of('b:3293','لا إله إلا الله','على كل شيء قدير'),"There is no god but Allah, alone, without partner. His is the dominion and His is the praise, and He is able to do all things.",'Bukhari 3293, Muslim 2691',100,'hundred','The report says a hundred times in a day.',[]),
('m-salawat','Salawat',of('n:1292','اللهم صل','آل محمد'),"O Allah, send blessings on Muhammad and on the family of Muhammad.",'Nasa’i 1292',1,'salawat-short,salawat-one',FREE,[1,10,100]),
('m-four','The four most loved phrases',of('m:2137.01',THERE,'أكبر'),"Glory be to Allah, all praise is for Allah, there is no god but Allah, and Allah is the greatest.",'Muslim 2137',1,'four,four-sun',FREE,[1,10,100]),
]
SAY=[
('answered','Between the adhan and the iqamah.',of('d:521','لا يرد الدعاء','والإقامة'),"“Dua between the adhan and the iqamah is not turned away.”",'Abu Dawud 521, Tirmidhi 212',('d:521','t:212')),
('ameen','Making dua for someone who isn’t there.',of('m:2732.02','من دعا لأخيه','ولك بمثل'),"“When someone makes dua for his brother who isn’t there, the angel given this task says: Ameen, and the same for you.”",'Muslim 2732',()),
]
for id,_,_,_,_,refs in SAY:
    for r in refs:
        g=grades(r); assert g and not any('weak' in y or 'reject' in y for _,y in g),(id,r,g); print(id,r,g)
assert flat('حديث أنس حديث حسن')[0] in flat(raw('t:212')[0])[0]   # at-Tirmidhi's own word on it
def k(s): return '"'+nf(s).replace('\\','\\\\').replace('"','\\"').replace('$','\\$')+'"'
o=['package com.samisalah.zawiya.core','','/**',' * Short dhikr that aren’t tied to a time or a place, and the reports behind the dua list.',' * Made by tools/heart.py, which cuts the Arabic out of the same databases as core/Adhkar.kt, so none of it is typed by hand.',' * Everything here is still pending scholar review.',' */','object HeartTexts {']
for id,ab,ar,en,c,_ in SAY: o+= [f'    /** {ab} */',f'    val {id} = Saying({k(ar)}, {k(en)}, {k(c)})']
o+=['','    /** The ones that aren’t already in [Adhkar.sources]. */','    val sources: Map<String, Source> by lazy { mapOf(']
for id,s in SRC.items():
    o.append(f'        {k(id)} to Source(Level.{s["level"]}, {k(s["who"])},\n            {k(s["ar"])},\n            {k(s["story"])},\n            {k(s["chain"])},\n            {k(s["at"])}, listOf<String>({", ".join(map(k,s["also"]))}), listOf<Pair<String, String>>({", ".join(k(a)+" to "+k(b) for a,b in s["grades"])}), {k(s["promise"])}, {k(s["note"])}),')
o+=['    ) }','','    /** In the order they come around. */','    val all: List<Dhikr> = listOf(']
for id,n,ar,en,c,t,sr,tip,ch in ALL:
    o.append(f'        Dhikr({k(id)}, {k(n)}, {k(ar)}, {k(en)}, {k(c)}, {t}, listOf({", ".join(map(k,sr.split(",")))}), {k(tip)}'+(f', choices = listOf({", ".join(map(str,ch))})' if ch else '')+'),')
o+=['    )','','    /** Where one of them comes from, wherever its report is kept. */','    fun source(id: String): Source = sources[id] ?: Adhkar.sources.getValue(id)','}','']
open(os.path.join(HERE,'../app/src/main/kotlin/com/samisalah/zawiya/core/HeartTexts.kt'),'w',encoding='utf8').write('\n'.join(o))
print(len(SRC),'sources',len(ALL),'dhikr')
