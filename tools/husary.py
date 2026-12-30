#!/usr/bin/env python3
"""
Makes core/Voices.kt and licenses/Recitation.md from tools/husary.json, which has each file's name, size in bytes and SHA-256.

  python3 tools/husary.py

The recitation is Mahmoud Khalil Al-Hussary's teaching recording. The sound is never in this repository or in the app. The app
downloads it when someone asks, and only plays a file whose size and SHA-256 are the ones listed here.
"""
import json, os, re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
CORE = os.path.join(ROOT, 'app/src/main/kotlin/com/samisalah/zawiya/core')
SITE = 'https://mirrors.quranicaudio.com/everyayah/Husary_Muallim_128kbps/'
# measured: he runs straight on into the next verse here, so the app leaves the room to say it back
NO_ROOM = ['107004.mp3']


def verses():
    """Surah number to how many verses it has, as tools/learn.py wrote them."""
    out = {}
    for s in re.findall(r'Verse\((\d+), \d+, "', open(os.path.join(CORE, 'Surahs.kt'), encoding='utf8').read()):
        out[int(s)] = out.get(int(s), 0) + 1
    return out


def write(path, lines):
    open(path, 'w', encoding='utf8', newline='\n').write('\n'.join(lines) + '\n')


def main():
    files = json.load(open(os.path.join(ROOT, 'tools/husary.json'), encoding='utf8'))
    count = verses()
    assert set(files) == {'%03d%03d.mp3' % (s, a) for s, n in count.items() for a in range(1, n + 1)}, 'one file for each verse, and no other'
    assert all(re.fullmatch(r'[0-9a-f]{64}', h) and 0 < size < 1_000_000 for size, h in files.values())
    assert set(NO_ROOM) <= set(files)
    total = sum(size for size, _ in files.values())

    kt = ['package com.samisalah.zawiya.core', '',
          '/**', ' * Mahmoud Khalil Al-Hussary\'s teaching recitation, a file for each verse. Made by tools/husary.py, so change the script and not this file.',
          ' * None of the sound ships with the app. guard/Recitation.kt downloads it, and checks each file against what is written here.', ' */', 'object Voices {',
          '    class Recording(val size: Int, val sha256: String)', '',
          '    const val SITE = "%s"' % SITE, '',
          '    /** Every file, by its name. */', '    val all: Map<String, Recording> = linkedMapOf(']
    for name, (size, sha) in sorted(files.items()):
        kt.append('        "%s" to Recording(%d, "%s"),' % (name, size, sha))
    kt += ['    )', '',
           '    /** All of them together, in bytes. */', '    const val TOTAL = %dL' % total, '',
           '    /** The files that don\'t end with room to say them back. */',
           '    val noRoom: Set<String> = setOf(%s)' % ', '.join('"%s"' % n for n in NO_ROOM), '',
           '    /** The sound of one verse, or null when there is no such verse here. */',
           '    fun line(n: Int, ayah: Int): String? = (n.toString().padStart(3, \'0\') + ayah.toString().padStart(3, \'0\') + ".mp3").takeIf { it in all }', '',
           '    /** A whole surah, its verses in order. */',
           '    fun whole(n: Int): List<String> = generateSequence(1) { it + 1 }.map { line(n, it) }.takeWhile { it != null }.filterNotNull().toList()', '}']
    write(os.path.join(CORE, 'Voices.kt'), kt)

    md = ['# The recitation', '',
          'The surahs in Learn are recited by **Mahmoud Khalil Al-Hussary**, in the slow style he recorded for teaching. The files come from the **Quran Foundation**, at',
          '`%s`.' % SITE, '',
          'None of the sound is in this repository or in the app, and it is not ours to give out. It follows the Quran Foundation’s terms, as we read them:', '',
          '- A phone downloads it only when its person asks, and then again in weeks they listen, over Wi-Fi.',
          '- It stays in the app’s own private storage, where other apps can’t get it.',
          '- No copy is kept for 7 days or more.',
          '- It is never put up anywhere else.', '',
          'There are %d files, %d bytes in all. Their names, sizes and SHA-256 are in [`tools/husary.json`](../tools/husary.json), and' % (len(files), total),
          '[`tools/husary.py`](../tools/husary.py) makes the list the app checks them against. A file that doesn’t match is never played.']
    write(os.path.join(ROOT, 'licenses/Recitation.md'), md)


if __name__ == '__main__':
    main()
