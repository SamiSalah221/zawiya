#!/usr/bin/env python3
"""Writes app/src/main/assets/cities.txt, the list behind the city search. It needs no internet when it runs, only these three:

  geonamescache   the Python package, for the places (pip install geonamescache)
  admin1.json     the names of states and provinces, from the npm package cities.json (npm pack cities.json)
  places.zip      optional, from the Salati project, which has a few more Arabic names

  python3 -I tools/cities.py path/to/geonamescache/data path/to/admin1.json app/src/main/assets/cities.txt [path/to/places.zip]

All three carry GeoNames data, geonames.org, CC BY 4.0. What this script changed: it keeps places of about 5,000 people and up, rounds
where they are to a hundredth of a degree (about a kilometer), and keeps only the names people here would type.

The file, one place on each line, under a line for each region:
  =TR<tab>Istanbul<tab>Europe/Istanbul           country, region, time zone
  Istanbul<tab>uZsQxA<tab>إسطنبول<tab>Estambul   name, size and place, Arabic name, other names with | between them
Size and place is six letters out of 64: how big it is (four steps for each doubling, from 1,000), then latitude and longitude as one number.
"""
import difflib, json, math, re, sys, unicodedata, zipfile, zlib

ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
ARABIC = re.compile("^[\u0621-\u063a\u0641-\u0652 ()\u060c-]+$")            # Arabic's own letters
SCRIPT = re.compile("^[\u0620-\u065f\u066e-\u06d3\u06d5\u06ee\u06ef\u06fa-\u06ff\u200c '-]+$")  # and those of Urdu and Persian
LATIN = re.compile("^[A-Z\u00c0-\u00d6\u00d8-\u00de\u0100-\u024f\u1e00-\u1eff][A-Za-z\u00c0-\u024f\u1e00-\u1eff .'\u2018\u2019\u02bb\u02bf-]+$")
# The name people in Arabic use, where the pick below lands on an old, foreign or misspelled one. Everything else in GeoNames still finds the place.
BETTER = dict(x.split("=") for x in """
AE Abu Dhabi=أبوظبي
AE Ajman=عجمان
AE Dubai=دبي
AE Ras Al Khaimah=رأس الخيمة
AE Sharjah=الشارقة
AU Melbourne=ملبورن
BH Ar Rifā‘=الرفاع
BH Manama=المنامة
CA Surrey=سري
DE Essen=إسن
DE Köln=كولونيا
DE Munich=ميونخ
DZ Algiers=الجزائر
DZ Béjaïa=بجاية
DZ Chlef=الشلف
DZ Djelfa=الجلفة
DZ Oran=وهران
DZ Sétif=سطيف
EG Alexandria=الإسكندرية
EG Cairo=القاهرة
EG Hurghada=الغردقة
EG Ismailia=الإسماعيلية
EG Kom Ombo=كوم أمبو
EG Port Said=بورسعيد
EG Suez=السويس
ES Alicante=أليكانتي
ES Málaga=مالقة
ES Zaragoza=سرقسطة
FR Marseille=مرسيليا
GB Glasgow=غلاسكو
GB London=لندن
IL Beersheba=بئر السبع
IL Haifa=حيفا
IL Jerusalem=القدس
IL Lod=اللد
IL Nazareth=الناصرة
IL Ramla=الرملة
IN Kolkata=كولكاتا
IQ As Samawah=السماوة
IQ Basrah=البصرة
IQ Karbala=كربلاء
IQ Mosul=الموصل
IQ Najaf=النجف
IQ Ramadi=الرمادي
IR Ahvaz=الأهواز
IR Arāk=أراك
IR Tehran=طهران
JO Amman=عمّان
JO Aqaba=العقبة
JO Mafraq=المفرق
JO Zarqa=الزرقاء
KW Kuwait City=مدينة الكويت
LB Aley=عاليه
LB Byblos=جبيل
LB En Nâqoûra=الناقورة
LB Jounieh=جونية
LB Nabatîyé et Tahta=النبطية
LB Sarafand=الصرفند
LB Tripoli=طرابلس
LY Benghazi=بنغازي
LY Sabha=سبها
LY Tripoli=طرابلس
MA Casablanca=الدار البيضاء
MA Nador=الناظور
MA Rabat=الرباط
MA Tangier=طنجة
NG Lagos=لاغوس
OM Şalālah=صلالة
OM ‘Ibrī=عبري
PK Islamabad=إسلام آباد
PK Karachi=كراتشي
PK Quetta=كويتا
PS Bayt Ḩānūn=بيت حانون
QA Doha=الدوحة
SA Dammam=الدمام
SA Dhahran=الظهران
SA Khobar=الخبر
SA Madinah=المدينة المنورة
SA Makkah=مكة المكرمة
SA Riyadh=الرياض
SA Sulţānah=السلطانة
SA Ta’if=الطائف
SD El Obeid=الأبيض
SD Kassala=كسلا
SD Khartoum North=الخرطوم بحري
SD Khartoum=الخرطوم
SD Kosti=كوستي
SD Port Sudan=بورتسودان
SE Gothenburg=غوتنبرغ
SY Al Qāmishlī=القامشلي
SY Ar Raqqah=الرقة
SY As Salamīyah=السلمية
SY Damascus=دمشق
SY Latakia=اللاذقية
SY Ţarţūs=طرطوس
TN Monastir=المنستير
TR Ankara=أنقرة
TR Batman=باتمان
TR Elazığ=إلازيغ
TR Erzurum=أرضروم
TR Istanbul=إسطنبول
TR Kayseri=قيصري
TR Mersin=مرسين
US Chicago=شيكاغو
US Los Angeles=لوس أنجلوس
US San Jose=سان خوسيه
US Tempe=تيمبي
""".strip().split("\n"))
LETTERS = {"\u0131": "i", "\u00f8": "o", "\u0142": "l", "\u0111": "d", "\u00f0": "d", "\u00fe": "th", "\u00df": "ss", "\u00e6": "ae", "\u0153": "oe", "\u0259": "a", "\u0127": "h",
           "\u0623": "\u0627", "\u0625": "\u0627", "\u0622": "\u0627", "\u0671": "\u0627", "\u0629": "\u0647", "\u06c1": "\u0647", "\u06be": "\u0647", "\u06c3": "\u0647", "\u06d5": "\u0647",
           "\u0649": "\u064a", "\u06cc": "\u064a", "\u06d2": "\u064a", "\u0626": "\u064a", "\u0624": "\u0648", "\u06a9": "\u0643", "\u06aa": "\u0643", "\u0640": ""}

NEAR = str.maketrans("qcpvxjz" + "بتثجدذرزسشصضطظغفقكلمن", "kkbfkgs" + "bttgddrssssdtsgfkklmn")

def fold(s):
    """The same as Cities.fold in core/Cities.kt: how two spellings are told to be one."""
    s = unicodedata.normalize("NFD", "".join(LETTERS.get(c, c) for c in s.lower()))
    s = "".join(LETTERS.get(c, c) for c in s if not unicodedata.combining(c))
    return re.sub(" +", " ", "".join(" " if c in "-_/.,()\u060c" else c for c in s if c.isalnum() or c in " -_/.,()\u060c")).strip()

def bones(s):
    """What's left of a name in either script once vowels and near sounds are taken out, to tell which Arabic name says the Latin one."""
    s = fold(s)
    for a, b in (("kh", "h"), ("gh", "g"), ("sh", "s"), ("ch", "s"), ("th", "t"), ("dh", "d"), ("ph", "f"), ("ck", "k")): s = s.replace(a, b)
    s = s.translate(NEAR)
    return re.sub(r"(.)\1+", r"\1", re.sub("[^bcdfgklmnrst ]", "", s))

def best(own, name, alts):
    """The Arabic name that sounds most like what the place is called in Latin letters, by its first name or any other."""
    latin = [(bones(name), 1.0)] + [(bones(a), .93) for a in alts if LATIN.match(a)]
    folds = {fold(a) for a in own}
    def score(a):
        b = bones(a); near = max(difflib.SequenceMatcher(None, b.replace(" ", ""), x.replace(" ", "")).ratio() * w - .04 * abs(b.count(" ") - x.count(" ")) for x, w in latin)
        # careful spelling wins between two that sound the same: its al, its ta marbuta, its hamza
        return near + .08 * (a.startswith("ال") and fold(a)[2:] in folds) + .02 * ("ة" in a) + .02 * any(c in a for c in "أإئؤ") - .03 * a.endswith("ى") - .06 * ("آ" in a) - .004 * len(a)
    return max(sorted(own), key=score) if own else ""

def main():
    data, admin, out = sys.argv[1:4]
    places = json.load(open(f"{data}/cities5000.json", encoding="utf8"))
    names = {x["code"]: x["name"] for x in json.load(open(admin, encoding="utf8"))}
    extra = {}
    if len(sys.argv) > 4:
        with zipfile.ZipFile(sys.argv[4]) as z:
            for cc in (x[0] for x in json.loads(z.read("index"))):
                for v in json.loads(z.read(cc)).values():
                    if ARABIC.match(v[0]): extra[(cc, round(v[1][0], 4), round(v[1][1], 4))] = v[0]
    groups = {}; count = arabic = 0
    for v in places.values():
        cc, name, pop, alts = v["countrycode"], v["name"].strip(), v["population"], v["alternatenames"]
        if pop < 4500 and pop != 0 or "\t" in name: continue
        own = [re.sub("[\u064b-\u0652]|،.*| *\\(.*", "", a).strip() for a in alts if ARABIC.match(a)]
        own += [a for a in [extra.get((cc, round(v["latitude"], 4), round(v["longitude"], 4)))] if a]
        ar = BETTER.get(f"{cc} {name}") or best(own, name, alts)
        size = max(0, min(63, round(4 * math.log2(max(pop, 1000) / 1000))))
        n = round((v["latitude"] + 90) * 100) * 36001 + round((v["longitude"] + 180) * 100)
        where = ALPHABET[size] + "".join(ALPHABET[n >> s & 63] for s in (24, 18, 12, 6, 0))
        # other spellings, each only when it would find the place where its name doesn't
        seen = [fold(name), fold(ar)]; more = []
        def add(a):
            f = fold(a)
            if len(f) > 1 and not any(f == s or s.startswith(f + " ") or s.startswith(f) and len(f) > 3 for s in seen): seen.append(f); more.append(a)
        for a in sorted((a for a in alts if SCRIPT.match(a) and re.search("[\u0620-\u06d3]", a)), key=len): add(a) if pop >= SCRIPTS else None
        for a in sorted((a for a in alts if LATIN.match(a) and not (len(a) == 3 and a.isupper())), key=len): add(a) if pop >= LATINS else None
        groups.setdefault((cc, names.get(f"{cc}.{v['admin1code']}", ""), v["timezone"]), []).append((-size, name, where, ar, "|".join(more)))
        count += 1; arabic += bool(ar)
    text = ["# Places from GeoNames, geonames.org, CC BY 4.0. Made by tools/cities.py, which says what was changed."]
    for k in sorted(groups):
        text.append("=" + "\t".join(k))
        for _, name, where, ar, more in sorted(groups[k]): text.append("\t".join([name, where, ar, more]).rstrip("\t"))
    b = ("\n".join(text) + "\n").encode("utf8"); open(out, "wb").write(b)
    print(f"{count} places, {arabic} with an Arabic name, {len(b)} bytes, {len(zlib.compress(b, 9))} compressed")

SCRIPTS, LATINS = 0, 200000
if __name__ == "__main__": main()
