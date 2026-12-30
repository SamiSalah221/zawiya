#!/usr/bin/env python3
"""
Makes core/Surahs.kt, the surahs that can be learned a line at a time. No Arabic is typed here. Every verse is copied out of the
Tanzil Quran Text, Simple Plain 1.1 (https://tanzil.net/download), with pause marks, the same text the app uses elsewhere:

  python3 tools/learn.py path/to/quran-simple-plain.txt

The file is checked against its sha256 first, and every verse in what was written is compared with it again.
The first verse of a surah has the basmalah in front of it in that file, except in al-Fatihah where it is a verse of its own.
It is taken off, since it isn't part of the verse.
"""
import hashlib, os, re, sys

SHA = 'e9f4aa7ba1bea8c5245dc75354e28fd448a423d5d8826f50295416634f506b80'
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/kotlin/com/samisalah/zawiya/core/Surahs.kt')

# number, name, what the name means, why it comes where it does, and the meaning of each verse in plain words
SURAHS = [
    (1, 'Al-Fatihah', 'The Opening', 'No prayer without it (al-Bukhari 756). Learn this first.', [
        'In the name of Allah, the Most Merciful, the Giver of mercy.',
        'All praise is for Allah, Lord of all worlds.',
        'The Most Merciful, the Giver of mercy.',
        'Master of the Day of Judgment.',
        'You alone we worship, and You alone we ask for help.',
        'Guide us on the straight path,',
        'the path of those You have blessed, not of those who earned anger, nor of those who went astray.']),
    (112, 'Al-Ikhlas', 'Purity of faith', 'Four short lines with one rhyme. It says who Allah is, and it equals a third of the Quran (al-Bukhari 5013).', [
        'Say: He is Allah, the One.',
        'Allah, the One everything depends on.',
        'He has no child and was not born.',
        'And there is nothing equal to Him.']),
    (108, 'Al-Kawthar', 'Abundance', 'The shortest surah in the Quran, three lines.', [
        'We have given you abundant good.',
        'So pray to your Lord and sacrifice.',
        'The one who hates you is the one cut off.']),
    (103, 'Al-Asr', 'Time', 'Three lines that sum up what a good life is.', [
        'By time.',
        'People are surely in loss,',
        'except those who believe, do good, and urge one another to truth and to patience.']),
    (110, 'An-Nasr', 'Help', 'Three lines, and it ends by asking forgiveness.', [
        'When Allah’s help comes, and the victory,',
        'and you see people entering Allah’s religion in crowds,',
        'then glorify your Lord with praise and ask His forgiveness. He always accepts those who turn back.']),
    (113, 'Al-Falaq', 'Daybreak', 'Also said after prayer (Abu Dawud 1523) and before sleep (al-Bukhari 5017), so it gets practiced daily.', [
        'Say: I seek refuge with the Lord of daybreak,',
        'from the evil of what He created,',
        'from the evil of darkness when it settles,',
        'from the evil of those who blow on knots,',
        'and from the evil of an envier when he envies.']),
    (114, 'An-Nas', 'People', 'Pairs with al-Falaq and shares its rhythm.', [
        'Say: I seek refuge with the Lord of people,',
        'the King of people,',
        'the God of people,',
        'from the evil of the whisperer who slips away,',
        'who whispers into the hearts of people,',
        'from among jinn and people.']),
    (106, 'Quraysh', 'The tribe of Quraysh', 'Four short lines about being fed and kept safe.', [
        'For the safety of Quraysh,',
        'their safety on the winter and summer journeys,',
        'let them worship the Lord of this House,',
        'who fed them against hunger and made them safe from fear.']),
    (105, 'Al-Fil', 'The Elephant', 'A story that is easy to picture, which helps memory.', [
        'Have you not seen how your Lord dealt with the people of the elephant?',
        'Did He not turn their plot to nothing?',
        'He sent against them birds in flocks,',
        'pelting them with stones of baked clay,',
        'and made them like eaten straw.']),
    (107, 'Al-Ma’un', 'Small kindnesses', 'About caring for others and not praying only to be seen.', [
        'Have you seen the one who denies the Judgment?',
        'That is the one who pushes the orphan away,',
        'and does not urge the feeding of the poor.',
        'So woe to those who pray',
        'but are heedless of their prayer,',
        'those who do it to be seen,',
        'and hold back small help.']),
    (109, 'Al-Kafirun', 'Those who disbelieve', 'Last, because its lines repeat with small changes and are easy to mix up.', [
        'Say: You who disbelieve,',
        'I do not worship what you worship,',
        'and you do not worship what I worship.',
        'I will not worship what you have worshipped,',
        'and you will not worship what I worship.',
        'For you is your religion, and for me is mine.']),
]


def read(path):
    data = open(path, 'rb').read()
    if hashlib.sha256(data).hexdigest() != SHA: sys.exit('This is not the file these texts were made from. Check the download.')
    text, notice = {}, []
    for line in data.decode('utf-8-sig').split('\n'):
        line = line.strip()
        if line.startswith('#'): notice.append(line)
        elif line:
            s, a, t = line.split('|')
            text[int(s), int(a)] = t
    return text, notice


def verse(text, s, a):
    t = text[s, a]
    if s != 1 and a == 1:
        first = text[1, 1] + ' '
        assert t.startswith(first), (s, 'does not start with the basmalah')
        t = t[len(first):]
    return t


def k(s): return '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$') + '"'


def main(path):
    text, notice = read(path)
    out = ['package com.samisalah.zawiya.core', '', '/*'] + [(' * ' + n.lstrip('#').strip()).rstrip() for n in notice] + [' */', '',
           '/** One verse, as it is in the source, and what it means. */', 'class Verse(val surah: Int, val ayah: Int, val ar: String, val en: String) {',
           '    val id: String get() = "$surah:$ayah"', '}', '',
           'class Surah(val n: Int, val name: String, val means: String, val why: String, val verses: List<Verse>)', '',
           '/**', ' * The surahs that can be learned here, in the order they are taught. Made by tools/learn.py, so change the script and not this file.',
           ' * No scholar has read the meanings yet.', ' */', 'object Surahs {']
    for n, name, means, why, meanings in SURAHS:
        count = len([1 for s, _ in text if s == n])
        assert count == len(meanings), (n, 'has', count, 'verses')
        out.append('    private fun s%d() = Surah(%d, %s, %s,\n        %s,\n        listOf(' % (n, n, k(name), k(means), k(why)))
        out += ['            Verse(%d, %d, %s,\n                %s),' % (n, a, k(verse(text, n, a)), k(en)) for a, en in enumerate(meanings, 1)]
        out += ['        ))', '']
    out += ['    val all: List<Surah> by lazy { listOf(%s) }' % ', '.join('s%d()' % s[0] for s in SURAHS),
            '    fun get(n: Int): Surah? = all.firstOrNull { it.n == n }', '}', '']
    open(OUT, 'w', encoding='utf8', newline='\n').write('\n'.join(out))
    note = ['The Quran verses in app/src/main/kotlin/com/samisalah/zawiya/core, in Surahs.kt and GuideText.kt, are copied from this text. Its own notice:', ''] + notice
    open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../licenses/Tanzil.txt'), 'w', encoding='utf8', newline='\n').write('\n'.join(note) + '\n')
    made = re.findall(r'Verse\((\d+), (\d+), "([^"]*)"', open(OUT, encoding='utf8').read())
    for s, a, ar in made: assert ar == verse(text, int(s), int(a)), (s, a, 'differs from the source')
    assert len(made) == sum(len(s[4]) for s in SURAHS)
    print(len(SURAHS), 'surahs,', len(made), 'verses, all the same as the source')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'quran-simple-plain.txt')
