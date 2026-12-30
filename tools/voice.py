#!/usr/bin/env python3
"""
Makes the recitation in app/src/main/assets/voice, core/Voices.kt and licenses/Recitation.md.

  python3 tools/voice.py folder path/to/ffmpeg

[folder] holds files.json, what was read on each recording's own page at Wikimedia Commons, and audio/001.mp3 and so on.

A surah is cut at its silences into the opening (seeking refuge before al-Fatihah, the basmalah before the others) and one piece
for each verse. The pieces tile the recording, so nothing is left out or said twice. Nobody listens here, so a surah is only cut
when every way of measuring the silence finds the same number of pieces as there are verses, and every piece is a likely length for
its words. Otherwise it is kept whole, with a reason the app shows.
"""
import array, json, math, os, re, subprocess, sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
CORE = os.path.join(ROOT, 'app/src/main/kotlin/com/samisalah/zawiya/core')
OUT = os.path.join(ROOT, 'app/src/main/assets/voice')
RATE = 48000
FRAME = RATE // 50
# How quiet a silence is, in dB above the recording's own background noise, and how long it lasts, in frames of 20 ms. All must agree.
# The noise differs by 17 dB from one recording to another, so one fixed level would miss the pauses in the noisier ones
WAYS = [(up, n) for up in (8, 11, 14) for n in (10, 12)]
LIMIT = 2_500_000
NO_PAUSE = 'This recording has no clear pause between every line, so only the whole surah can be played.'


def verses():
    """Surah number to its verses, as tools/learn.py wrote them."""
    out = {}
    for s, a, ar in re.findall(r'Verse\((\d+), (\d+), "([^"]*)"', open(os.path.join(CORE, 'Surahs.kt'), encoding='utf8').read()):
        out.setdefault(int(s), []).append(ar)
    return out


def letters(s): return len(re.findall('[\u0621-\u064a]', s))


def levels(pcm):
    return [10 * math.log10(max(1, sum(x * x for x in pcm[i:i + FRAME]) / FRAME) / 32768 ** 2) for i in range(0, len(pcm) - FRAME + 1, FRAME)]


def noise(db): return sorted(db)[len(db) // 20]


def pieces(db, quiet, long):
    """Stretches of sound as (first frame, frame after the last), split wherever it stays quiet for [long] frames."""
    loud = [x >= quiet for x in db]
    out, i, n = [], 0, len(db)
    while i < n:
        if not loud[i]: i += 1; continue
        j = last = i
        while j < n and j - last <= long:
            if loud[j]: last = j
            j += 1
        out.append((i, last + 1)); i = last + 1
    # a click in a silence isn't a piece
    return [(a, b) for a, b in out if sum(loud[a:b]) >= 25]


def cut(db, want):
    """The pieces, or None when the ways of measuring don't all find [want] of them, cut in the same places."""
    found = [pieces(db, noise(db) + up, n) for up, n in WAYS]
    if any(len(f) != want for f in found): return None, [len(f) for f in found]
    # the same places: a cut made between two pieces falls between those two however the silence was measured
    at = found[2]
    for i in range(want - 1):
        c = middle(db, at[i][1], at[i + 1][0])
        if not all(f[i][1] <= c <= f[i + 1][0] for f in found): return None, 'the cuts move'
    return at, want


def middle(db, a, b):
    """The middle of the longest quiet stretch between two pieces, where the cut goes."""
    best, i = (0, (a + b) // 2), a
    while i < b:
        j = i
        while j < b and db[j] < noise(db) + WAYS[0][0]: j += 1
        if j - i > best[0]: best = (j - i, (i + j) // 2)
        i = max(j, i + 1)
    return best[1]


def decode(ffmpeg, path):
    return array.array('h', subprocess.run([ffmpeg, '-v', 'error', '-i', path, '-ac', '1', '-ar', str(RATE), '-f', 's16le', '-'], capture_output=True, check=True).stdout)


def encode(ffmpeg, pcm, path):
    subprocess.run([ffmpeg, '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact',
                    '-flags:a', '+bitexact', '-c:a', 'libopus', '-b:a', '32k', '-application', 'audio', '-f', 'ogg', path], input=pcm.tobytes(), check=True)
    got = len(decode(ffmpeg, path))
    assert abs(got - len(pcm)) <= RATE // 20, (path, 'is', got, 'samples and should be', len(pcm))


def k(s): return '"' + s + '"'


def main(folder, ffmpeg):
    said = verses()
    files = {r['surah']: r for r in json.load(open(os.path.join(folder, 'files.json'), encoding='utf8')) if r['surah'] in said}
    assert set(files) == set(said), 'a surah has no recording'
    os.makedirs(OUT, exist_ok=True)
    heard, found, whole = {}, {}, {}
    for n, r in sorted(files.items()):
        assert r['license'] == 'CC0' and re.search(r'\{\{self\|cc(-zero|0)\}\}', r['wikitext']), (n, 'is not CC0')
        pcm = decode(ffmpeg, os.path.join(folder, 'audio', '%03d.mp3' % n))
        db = levels(pcm)
        # the opening is one piece more
        want = len(said[n]) + 1
        at, how = cut(db, want)
        heard[n] = (pcm, db)
        if at: found[n] = at
        else: whole[n] = 'found %s pieces for %d' % (how, want)

    # how long each piece sounds, against its words. The basmalah is in every surah, so it says what a likely pace is
    seconds = {n: [(b - a) / 50 for a, b in at] for n, at in found.items()}
    openings = sorted(s[1] if n == 1 else s[0] for n, s in seconds.items())
    usual = openings[len(openings) // 2]
    pace = sorted(x / letters(v) for n, s in seconds.items() for x, v in zip(s[1:], said[n]))
    middling = pace[len(pace) // 2]
    for n in list(found):
        s, bad = seconds[n], []
        if not 0.75 * usual <= s[1 if n == 1 else 0] <= 1.25 * usual: bad.append('the basmalah is %.1f s and is usually %.1f' % (s[1 if n == 1 else 0], usual))
        for i, (x, v) in enumerate(zip(s[1:], said[n]), 1):
            if not 0.6 * middling <= x / letters(v) <= 1.7 * middling: bad.append('verse %d is %.1f s for %d letters' % (i, x, letters(v)))
            for j in range(i + 1, len(said[n]) + 1):
                if v == said[n][j - 1] and abs(x - s[j]) > 0.15 * x: bad.append('verses %d and %d are the same words, %.1f and %.1f s' % (i, j, x, s[j]))
        if bad: whole[n] = ', '.join(bad); del found[n]

    for f in os.listdir(OUT):
        assert re.fullmatch(r'\d{3}(_\d+)?\.ogg', f), (f, 'does not belong in the voice folder')
        os.remove(os.path.join(OUT, f))
    for n, (pcm, db) in heard.items():
        if n not in found:
            encode(ffmpeg, pcm, os.path.join(OUT, '%03d.ogg' % n))
            print(n, 'whole only:', whole[n])
            continue
        at = found[n]
        cuts = [0] + [middle(db, at[i][1], at[i + 1][0]) * FRAME for i in range(len(at) - 1)] + [len(pcm)]
        parts = [pcm[a:b] for a, b in zip(cuts, cuts[1:])]
        assert sum(map(len, parts)) == len(pcm) and all(a < b for a, b in zip(cuts, cuts[1:])), (n, 'the pieces do not tile the recording')
        for i, p in enumerate(parts):
            # piece 0 is the opening, then one for each verse
            encode(ffmpeg, p, os.path.join(OUT, '%03d_%d.ogg' % (n, i)))
        print(n, 'cut:', ' '.join('%.1f' % x for x in seconds[n]), 's')

    size = sum(os.path.getsize(os.path.join(OUT, f)) for f in os.listdir(OUT))
    print(len(os.listdir(OUT)), 'files,', size, 'bytes')
    assert size < LIMIT, 'too big to bundle, ask first'

    cutting = ', '.join('%d to %d' % (n, len(said[n])) for n in sorted(found))
    kt = ['package com.samisalah.zawiya.core', '',
          '/**', ' * The recitation that ships with the app, by Aaqib Azeez, CC0. Made by tools/voice.py, so change the script and not this file.',
          ' * Cut at the silences by measure, so every piece still has to be heard by a person who knows the Quran.', ' */', 'object Voices {',
          '    /** Surahs cut verse by verse, with how many verses each has. Piece 0 is what is said before the first. */',
          '    private val cut = mapOf(%s)' % cutting,
          '    private fun file(n: Int, part: Int? = null): String = "voice/" + n.toString().padStart(3, \'0\') + (if (part == null) "" else "_$part") + ".ogg"', '',
          '    /** The sound of one verse, or null when [why] says so. */',
          '    fun line(n: Int, ayah: Int): String? = cut[n]?.takeIf { ayah in 1..it }?.let { file(n, ayah) }', '',
          '    /** A whole surah, its pieces in order. */',
          '    fun whole(n: Int): List<String> = cut[n]?.let { verses -> (0..verses).map { file(n, it) } } ?: if (n in alone) listOf(file(n)) else emptyList()', '',
          '    private val alone = setOf(%s)' % ', '.join(map(str, sorted(whole))), '',
          '    /** Why single lines of [n] are silent, or null when they aren\'t. */',
          '    fun why(n: Int): String? = if (n in cut) null else %s' % k(NO_PAUSE), '}', '']
    open(os.path.join(CORE, 'Voices.kt'), 'w', encoding='utf8', newline='\n').write('\n'.join(kt))

    md = ['# The recitation in `app/src/main/assets/voice`', '',
          'Uploaded to Wikimedia Commons by Atcovi under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/), recitation by **Aaqib Azeez**, in the murattal style.',
          'On [their Commons talk page](https://commons.wikimedia.org/wiki/User_talk:Atcovi) the uploader confirms that the recordings are their own: "I\'ve already confirmed that these are my own recordings".',
          'CC0 asks for nothing. The name is here with thanks. Each recording was made mono Opus, and most were cut at the silences between verses by `tools/voice.py`.', '',
          'Each file\'s own page was read before it was used:', '', '| Surah | Page | Uploaded | Licence | Read on | SHA-1 of the file |', '|---|---|---|---|---|---|']
    for n, r in sorted(files.items()):
        md.append('| %d | [%s](%s) | %s | %s | %s | `%s` |' % (n, r['title'][5:-4], r['page'], r['uploaded'][:10], r['license'], r['checked'], r['sha1']))
    open(os.path.join(ROOT, 'licenses/Recitation.md'), 'w', encoding='utf8', newline='\n').write('\n'.join(md) + '\n')


if __name__ == '__main__':
    if len(sys.argv) < 3: sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
