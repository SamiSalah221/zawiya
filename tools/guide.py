#!/usr/bin/env python3
"""
Makes core/GuideText.kt, the words of the prayer guide, from tools/guide.json. No Arabic is typed here: every Arabic word is
checked against the hadith databases or the Tanzil text before it is copied, and the script stops if one differs.

  python tools/guide.py <hadith dir> <tanzil quran-simple-plain-marks.txt>            checks and writes
  python tools/guide.py <hadith dir> <tanzil quran-simple-plain-marks.txt> --check    checks, and fails if the Kotlin is out of date
  python tools/guide.py --take <content.json>                                         copies the parts the guide shows into guide.json
"""
import hashlib, json, os, re, sys, unicodedata

sys.stdout.reconfigure(encoding='utf-8')
HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, 'guide.json')
OUT = os.path.join(HERE, '..', 'app/src/main/kotlin/com/samisalah/zawiya/core/GuideText.kt')

FIRST = ['welcome', 'one-thing', 'private', 'guide', 'start-now']
WUDU = ['intention', 'bismillah', 'hands', 'mouth', 'face', 'arms', 'head', 'feet', 'after-wudu']
PRAYER = ['p-intend', 'p-open', 'p-hands', 'p-start', 'p-refuge', 'p-fatihah', 'p-not-yet', 'p-amin', 'p-surah', 'p-ruku', 'p-rise',
          'p-sujud', 'p-between', 'p-sujud-2', 'p-second', 'p-tashahhud', 'p-salawat', 'p-dua', 'p-salam', 'p-three', 'p-four', 'p-loud']
# what to wear, when a full bath is needed and what breaks wudu
CARDS = ['full-bath', 'breaks-sure', 'clothes-men', 'clothes-women']
SURAHS = [1, 112]

# Long words that aren't a list of verses are shown in short pieces. Each piece is a number of whole words, with its share of the meaning.
# The pieces of the meaning must add up to the meaning exactly.
PIECES = {
    'after-wudu': [(6, 'I bear witness that there is no god but Allah,'), (0, 'and that Muhammad is the servant of Allah and His Messenger.')],
    'p-start': [(3, 'Glory be to You, O Allah, and praise be to You.'), (4, 'Blessed is Your name, high is Your majesty,'), (0, 'and there is no god but You.')],
    'p-not-yet': [(2, 'Glory be to Allah.'), (2, 'All praise is for Allah.'), (4, 'There is no god but Allah.'), (2, 'Allah is the greatest.'),
                  (0, 'There is no power and no strength except with Allah.')],
    'p-dua': [(7, 'O Allah, I seek refuge in You from the punishment of Hell,'), (3, 'from the punishment of the grave,'),
              (4, 'from the trials of life and death,'), (0, 'and from the evil of the trial of the false messiah.')],
}
# the meaning of each learning line, for the two sayings the content already cuts into lines
LINES = {
    'p-tashahhud': ['All greetings,', 'prayers and good words are for Allah.', 'Peace be on you, O Prophet, and the mercy of Allah and His blessings.',
                    'Peace be on us and on the good servants of Allah.', 'I bear witness that there is no god but Allah,',
                    'and I bear witness that Muhammad is His servant and His Messenger.'],
    'p-salawat': ['O Allah, send blessings on Muhammad', 'and on the family of Muhammad,', 'as You sent blessings on Ibrahim and on the family of Ibrahim.',
                  'You are Praised, Glorious.', 'O Allah, bless Muhammad', 'and the family of Muhammad,', 'as You blessed Ibrahim', 'and the family of Ibrahim.',
                  'You are Praised, Glorious.'],
}
BOOKS = {'b': 'bukhari', 'm': 'muslim', 'd': 'abudawud', 't': 'tirmidhi', 'n': 'nasai', 'i': 'ibnmajah'}
SHORT = {'b': 'Bukhari', 'm': 'Muslim', 'd': 'Abu Dawud', 't': 'Tirmidhi', 'n': 'Nasa’i', 'i': 'Ibn Majah'}


def take(path):
    d = json.load(open(path, encoding='utf-8'))
    steps = {s['id']: s for sec in d['sections'] for s in sec['steps']}
    out = {'quran': {k: d['quran'][k] for k in ('text', 'license', 'sha256', 'notice')}, 'steps': {}, 'surahs': {}}
    for i in FIRST + CARDS + WUDU + PRAYER:
        s = steps[i]
        out['steps'][i] = {
            'title': s['title'], 'do': s['do'], 'differ': s['differ'],
            'said': [{'source': y['source'], 'meaning': y['meaning'], 'times': y.get('times') or 1,
                      'learn': [x['ar'] for x in y.get('learn') or []]} for y in s['said']],
            'refs': [{'ref': r['ref'], 'says': r['says'], 'grade': r['grade']} for r in s['refs']],
        }
    for n in SURAHS:
        s = next(x for x in d['surahs'] if x['surah'] == n)
        out['surahs'][str(n)] = [{'ayah': x['ayah'], 'ar': x['ar'], 'en': x['en']} for x in s['lines']]
    with open(DATA, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
        f.write('\n')
    print('wrote', DATA)


# ---- the sources ----

def clean(s):
    return re.sub(r'\s+', ' ', re.sub('[\u200e\u200f\u200b\ufeff]', '', s)).strip()


def norm(s):
    """The databases put the vowel on the alef. Moved back to the lam, the same way tools/adhkar.py does it."""
    s = unicodedata.normalize('NFC', re.sub('ـ', '', clean(s)))
    s = re.sub('ل([\u0650]?)ا\u064e\u0651', 'ل\u064e\u0651ا', s)
    s = re.sub('لا\u064e', 'ل\u064eا', s)
    s = re.sub('ى([\u064b-\u0650]*[\u0651\u0652])', 'ي\\1', s)
    s = s.replace('"', '').replace('«', '').replace('»', '')
    return re.sub(r'\s+', ' ', s).strip()


class Sources:
    def __init__(self, hadith, tanzil, sha):
        self.dir, self.books = hadith, {}
        data = open(tanzil, 'rb').read()
        if hashlib.sha256(data).hexdigest() != sha:
            sys.exit('that is not the Tanzil file the words were cut from')
        self.verses = {}
        for line in data.decode('utf-8').splitlines():
            p = line.split('|')
            if len(p) == 3:
                self.verses[(int(p[0]), int(p[1]))] = p[2]

    def verse(self, c, a):
        s = self.verses[(c, a)]
        if a == 1 and c not in (1, 9):  # the download puts the basmalah in front of verse 1
            head = self.verses[(1, 1)] + ' '
            assert s.startswith(head)
            s = s[len(head):]
        return s

    def hadith(self, ref):
        k, n = ref.split(':')
        if k not in self.books:
            self.books[k] = json.load(open(os.path.join(self.dir, f'ara-{BOOKS[k]}.json'), encoding='utf-8'))['hadiths']
        found = [x for x in self.books[k] if str(x.get('arabicnumber', x['hadithnumber']) if k == 'm' else x['hadithnumber']) == n]
        assert len(found) == 1, (ref, len(found))
        return norm(found[0]['text'])


def arabic(src, step, said):
    """The words of one saying, each part checked against where it came from."""
    out = []
    for p in said['source']:
        if p['type'] == 'quran':
            want = src.verse(p['surah'], p['ayah'])
            if p.get('words'):
                want = ' '.join(want.split()[:p['words']])
            if p['text'] != want:
                sys.exit(f"{step}: Quran {p['surah']}:{p['ayah']} differs from Tanzil")
        elif p['text'] not in src.hadith(p['ref']):
            sys.exit(f"{step}: the Arabic is not in {p['ref']}")
        out.append(p['text'])
    return ' '.join(out)


def bare(s):
    return re.sub(r'\s+', ' ', re.sub('[،,.]', '', s)).strip()


def chunks(src, data, step, said):
    """One saying as short pieces of Arabic, each with its share of the meaning."""
    whole = arabic(src, step, said)
    quran = [p for p in said['source'] if p['type'] == 'quran']
    if len(quran) > 1:  # verse by verse, with the meaning the surah list gives each one
        lines = {x['ayah']: x['en'] for x in data['surahs'][str(quran[0]['surah'])]}
        out = [(p['text'], lines[p['ayah']]) for p in quran]
    elif step in LINES and said['learn']:
        out = list(zip(said['learn'], LINES[step], strict=True))
    elif step in PIECES:
        words, out, at = whole.split(' '), [], 0
        for n, en in PIECES[step]:
            end = at + n if n else len(words)
            out.append((' '.join(words[at:end]), en))
            at = end
    else:
        out = [(whole, said['meaning'])]
    if bare(' '.join(a for a, _ in out)) != bare(whole):
        sys.exit(f'{step}: the pieces do not add up to the words')
    if len(out) > 1 and len(quran) <= 1 and ' '.join(e for _, e in out) != said['meaning']:
        sys.exit(f'{step}: the pieces of the meaning do not add up to the meaning')
    return out


# ---- the Kotlin ----

def q(s):
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$') + '"'


def cite(ref):
    k, rest = ref.split(':', 1)
    return f'Quran {rest}' if k == 'q' else f"{SHORT[k]} {rest.split('.')[0]}"


def key(s):
    """The same words get the same id wherever they are said, so learning them once quiets them everywhere."""
    return 'say-' + hashlib.sha256(s.encode()).hexdigest()[:8]


def saying(pairs, times):
    body = ', '.join(f'Chunk({q(a)}, {q(e)})' for a, e in pairs)
    return f'Said({q(key(" ".join(a for a, _ in pairs)))}, listOf({body}), {times})'


def kotlin(src, data):
    def surah(n):
        lines = data['surahs'][str(n)]
        for x in lines:
            if x['ar'] != src.verse(n, x['ayah']):
                sys.exit(f"Quran {n}:{x['ayah']} differs from Tanzil")
        return [(x['ar'], x['en']) for x in lines]

    steps = []
    for i, s in data['steps'].items():
        said = [saying(chunks(src, data, i, y), y['times']) for y in s['said']]
        if i == 'p-surah':  # the content asks for bismillah and a short surah, and al-Ikhlas is the one it starts them on
            said = [saying(surah(1)[:1], 1), saying(surah(112), 1)]
        if i in ('p-three', 'p-four', 'p-loud'):  # only their reports are shown, so their other words aren't put in front of anyone
            only = ''
            if i == 'p-loud':  # and the one sentence that shows under "Out loud"
                only = s['do'].split('. ')[-1]
                assert only == 'On your own, reading the loud ones quietly is fine.', only
            s = dict(s, title='', do=only, differ='')
            said = []
        refs = ', '.join(f"Cited({q(cite(r['ref']))}, {q(r['says'])}{', true' if r['grade'].startswith('Scholars differ') else ''})" for r in s['refs'])
        steps.append(f"        step({q(i)}, {q(re.sub(r'^\d+\. ', '', s['title']))}, {q(s['do'])},\n"
                     f"            {q(s['differ'])},\n"
                     f"            listOf({', '.join(said)}),\n"
                     f"            listOf({refs})),")
    notice = '\n'.join(' * ' + x.lstrip('#').strip() for x in data['quran']['notice'])
    one = surah(1)
    return ('package com.samisalah.zawiya.core\n\n'
            '/*\n * Made by tools/guide.py. Change tools/guide.json and run the script, not this file.\n'
            ' * Every Arabic line was checked against the hadith databases or the Tanzil text. No scholar has read these steps yet.\n'
            ' *\n * The Quran text in this file is the Tanzil Project’s, with its notice:\n *\n' + notice + '\n */\n'
            'object GuideText {\n'
            '    /** al-Fatihah from its second verse, and the bismillah that is its first. */\n'
            f'    val bismillah: Said = {saying(one[:1], 1)}\n\n'
            '    val steps: Map<String, GuideStep> by lazy { listOf(\n' + '\n'.join(steps) + '\n    ).associateBy { it.id } }\n\n'
            '    private fun step(id: String, title: String, text: String, differ: String, said: List<Said>, cited: List<Cited>) = GuideStep(id, title, text, differ, said, cited)\n'
            '}\n')


if __name__ == '__main__':
    if sys.argv[1] == '--take':
        take(sys.argv[2])
        sys.exit()
    data = json.load(open(DATA, encoding='utf-8'))
    text = kotlin(Sources(sys.argv[1], sys.argv[2], data['quran']['sha256']), data)
    if re.search('[\u2013\u2014]', text):
        sys.exit('a long dash got in')
    if '--check' in sys.argv:
        if open(OUT, encoding='utf-8').read() != text:
            sys.exit('GuideText.kt is not what the script makes')
        print('GuideText.kt matches, and every Arabic line matches its source')
    else:
        with open(OUT, 'w', encoding='utf-8', newline='\n') as f:
            f.write(text)
        print('wrote', os.path.normpath(OUT))
