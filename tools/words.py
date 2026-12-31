#!/usr/bin/env python3
"""
Keeps the word files in app/src/main/assets/words in step with the code.

  python3 tools/words.py            what's missing in each language, and what's no longer used
  python3 tools/words.py ar         the phrases Arabic still needs, ready to paste into ar.txt and translate
  python3 tools/words.py --check    fails when a translation lost a {0}, or a phrase is in twice

Every phrase is written in English in the Kotlin code. The word files hold the English line, the translation under it,
then an empty line. A phrase that isn't there yet shows in English, so nothing breaks while a translation catches up.
"""
import os, re, sys
sys.stdout.reconfigure(encoding='utf-8')  # Windows prints in its own alphabet, and Arabic letters stop it
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
CODE = os.path.join(ROOT, 'app/src/main/kotlin/com/samisalah/zawiya')
WORDS = os.path.join(ROOT, 'app/src/main/assets/words')
FORMS = {'ar': 4}
# two small words side by side are usually a key in the code, except these
SMALL = {'phone app', 'your app', 'something else', 'under a minute', 'an hour', 'try again', 'lowering your gaze', 'working on it', 'not yet', 'let go', 'khutbah time', 'full star', 'mawquf sahih', 'traditional pedagogy', 'too big', 'none yet', 'already', 'memorized', 'time here', 'best time that day', 'at the masjid', 'days from now', 'prayed today', 'one more', 'your place'}
NOT_WORDS = {'Content-Type', 'Accept', 'User-Agent', 'Location', 'Activity', 'GlobalActions', 'GrantPermissions', 'Uninstall', 'SamiSalah221/zawiya', '# live:', *'Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec'.split()}
NOT_WORDS.add('ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_')
BOOKS = 'Bukhari|Muslim|Tirmidhi|Abu Dawud|Ibn Majah|Nasa’i|Quran|Ahmad'
# files with nothing for a person to read, or nothing that's translated
QUIET = {'core/Words.kt', 'core/Ical.kt', 'core/Sites.kt', 'data/Store.kt', 'guard/Copy.kt', 'guard/Owner.kt'}


def strings(src):
    """Every string in a Kotlin file: where it starts, where it ends, its text, and whether something is filled into it."""
    out, i, n = [], 0, len(src)

    def one(i):
        raw = src.startswith('"""', i); i += 3 if raw else 1; buf = ''; filled = False
        while True:
            if raw and src.startswith('"""', i): return i + 3, buf, filled
            c = src[i]
            if not raw and c == '"': return i + 1, buf, filled
            if not raw and c == '\\': buf += src[i:i + 2]; i += 2; continue
            if c == '$' and (src[i + 1] == '{' or src[i + 1].isalpha() or src[i + 1] == '_'):
                filled = True
                if src[i + 1] != '{':
                    i += 1
                    while src[i].isalnum() or src[i] == '_': i += 1
                    continue
                j, d = i + 2, 1
                while d:
                    if src[j] == '"': s = j; j, t, f = one(j); out.append((s, j, t, f)); continue
                    d += (src[j] == '{') - (src[j] == '}'); j += 1
                i = j; continue
            buf += c; i += 1

    while i < n:
        if src.startswith('//', i): i = src.find('\n', i); i = n if i < 0 else i; continue
        if src.startswith('/*', i): i = src.find('*/', i) + 2; continue
        if src[i] == "'": i = src.find("'", i + (3 if src[i + 1] == '\\' else 2)) + 1; continue
        if src[i] == '"': s = i; i, t, f = one(i); out.append((s, i, t, f)); continue
        i += 1
    return out


def reads(s):
    """Whether a plain string is something a person reads, and not a key, an address or a pattern."""
    if re.search(r'^(https?|webcal|google\.|geo:|SELECT|CREATE|INSERT|ALTER|DELETE|UPDATE|BEGIN|package:)|::|\^|\\\\|^[a-z0-9_./*-]+$|^[A-Za-z]+/[A-Za-z]|yyyy|HH|^Zawiya prayer log\\n|^(Idea|Problem|Text|Masjid): $|^com\.|^android\.|EEE|MMM|^[A-Z0-9-]{2,}$|^[a-z]+ [a-z]+$', s) and s not in SMALL: return False
    if s in NOT_WORDS or re.fullmatch(r'(' + BOOKS + r')( \d+(:\d+(-\d+)?)?,?)+(, (' + BOOKS + r')( \d+,?)+)*', s): return False
    if re.search('[\u0600-\u06ff]', s): return False
    return bool(re.search(r"[A-Za-z]{2}", s)) and (' ' in s.strip() or s[:1].isupper())


def counted(src, a):
    """Whether the string at a is the thing counted: the last part of plural(...) or count(...), however long the number before it is."""
    if not src[:a].rstrip().endswith(','): return False
    i, d = a - 1, 0
    while i > max(0, a - 400):
        d += (src[i] == ')') - (src[i] == '(')
        if d < 0: return bool(re.search(r'(plural|count)$', src[max(0, i - 10):i]))
        if src[i] in '\n;' and d == 0: return False
        i -= 1
    return False


def phrases():
    """Phrase to the files it's in, in the order they come up."""
    out = {}
    for d, _, fs in sorted(os.walk(CODE)):
        for f in sorted(fs):
            name = os.path.relpath(os.path.join(d, f), CODE).replace(os.sep, '/')
            if name in QUIET and name != 'core/Words.kt': continue
            src = open(os.path.join(d, f), encoding='utf8').read()
            for a, b, s, filled in strings(src):
                before = src[max(0, a - 60):a]
                if filled: continue
                # in Words.kt only what goes through t() is for reading, like the distances
                if name in QUIET and not re.search(r'(?<![\w.])t\($', before): continue
                if counted(src, a): s = '# of ' + s
                elif re.search(r'(?<![\w.])t\($', before): s = s.strip()
                elif not reads(s) or re.search(r'(Log\.\w\("Zawiya", |once\(|getString\(|putExtra\(|Regex\(|\@SuppressLint\(|@Suppress\()$', before): continue
                s = s.strip()
                if re.search(r'[A-Za-z]', re.sub(r'\{\d}', '', s)): out.setdefault(s.replace('\\"', '"'), set()).add(name)
    # the names of the hadith books, which are put in one at a time
    for b in re.findall(r'"([^"]+)"', re.search(r'BOOKS = listOf\((.*?)\)', open(os.path.join(CODE, 'core/Words.kt'), encoding='utf8').read()).group(1)): out.setdefault(b, set()).add('core/Words.kt')
    return out


def load(lang):
    p = os.path.join(WORDS, lang + '.txt'); out, key = [], None
    if not os.path.exists(p): return out
    for x in open(p, encoding='utf8').read().lstrip('\ufeff').split('\n'):
        x = x.strip()
        if x.startswith('# ') and key is None and not x.startswith('# of '): continue
        if not x: key = None
        elif key is None: key = x
        else: out.append((key, x)); key = None
    return out


def check():
    bad = []
    for lang in ('ar', 'tr', 'es', 'ur', 'fa'):
        seen = set()
        for k, v in load(lang):
            if k in seen: bad.append(f'{lang}: twice: {k}')
            seen.add(k)
            if k.startswith('# of '):
                if len(v.split('|')) not in (1, FORMS.get(lang, 2)): bad.append(f'{lang}: {k} needs {FORMS.get(lang, 2)} forms with | between them: {v}')
            elif sorted(set(re.findall(r'\{\d}', k))) != sorted(set(re.findall(r'\{\d}', v))): bad.append(f'{lang}: {k}\n      {v}')
            if '\u2014' in v or '\u2013' in v: bad.append(f'{lang}: has a dash: {v}')
    return bad


if __name__ == '__main__':
    arg = sys.argv[1] if len(sys.argv) > 1 else ''
    if arg == '--check':
        bad = check(); print('\n'.join(bad) or 'The word files are fine.'); sys.exit(1 if bad else 0)
    need = phrases()
    if arg == '--all': print('\n'.join(need)); sys.exit()
    if arg:
        have = {k for k, _ in load(arg)}
        for k in need:
            if k not in have: print(k + '\n\n')
        sys.exit()
    print(len(need), 'phrases in the code')
    for lang in ('ar', 'tr', 'es', 'ur', 'fa'):
        have = {k for k, _ in load(lang)}
        print(f'{lang}: {len(have & set(need))} translated, {len(set(need) - have)} to go, {len(have - set(need))} no longer used')
