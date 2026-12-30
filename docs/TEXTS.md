# The texts, and who has reviewed them

## Reviewed so far

| What | By | When |
|---|---|---|
| Nothing yet | | |

If you studied hadith, fiqh or Arabic and can look at any part of this, even one page, please [open a post](https://github.com/SamiSalah221/zawiya/issues/new?template=3-text.yml) or reply to one. Say what you looked at, what is right and what is not.

## What needs a look

1. **[The adhkar](ADHKAR.md).** 62 of them from 59 reports. The Arabic of the six reports marked `typed()` in [`tools/adhkar.py`](../tools/adhkar.py) matters most, since those did not come from a database.
2. **What counts as accepted and what counts as differed on.** 10 reports are marked as ones scholars differ on, and the app keeps them apart from the rest.
3. **The English,** which was written for Zawiya and not taken from a published translation.
4. **The hadith around the app,** in [`core/Texts.kt`](../app/src/main/kotlin/com/samisalah/zawiya/core/Texts.kt), like the ones for travel, fasting and hard days. The seven short dhikr that come through the day, and the two reports behind the dua list, are in [`core/HeartTexts.kt`](../app/src/main/kotlin/com/samisalah/zawiya/core/HeartTexts.kt).
5. **The same meanings in Turkish, Spanish, Urdu and Persian,** in [the word files](../app/src/main/assets/words). Nobody who grew up with those languages has read them yet.
6. **Days without prayer.** What it says, and what it does when it starts or ends in the middle of a prayer's time.
7. **Travel.** When it shortens, and how it joins two prayers.
8. **Swearing by Allah to open the phone.** Whether that is right to ask of people. The plain words "I have prayed" are a choice now, and the question is which one it should start with.
9. **The semester check.** Isha is counted until the middle of the night, and the app asks for ten minutes to step out and pray.
10. **At the masjid.** The duas for going in and out, and the two rakat before sitting.
11. **Far north.** Above 48 degrees, Fajr and Isha are kept within a seventh of the night. Where the sun does not set or rise for weeks, times go by 65 degrees north.
12. **The short surahs to learn.** The meaning of each verse in [`tools/learn.py`](../tools/learn.py) was written for Zawiya. The [recitation](../licenses/Recitation.md) is Mahmoud Khalil Al-Hussary’s teaching recording, a file for each verse, downloaded from the Quran Foundation. Nothing was cut or changed, and nobody here has checked by ear that each file is its whole verse and nothing else.
13. **The prayer guide,** in [`tools/guide.json`](../tools/guide.json). Wudu, the full bath, what to wear, and every motion and word of the prayer. It teaches one way and says where scholars differ. The first question is whether someone who is learning may follow a phone while they pray.
14. **What the Prophet ﷺ recited,** in [`tools/recited.py`](../tools/recited.py). Whether each report is read right, and whether "he used to" and "he did" are told apart.
15. **How to say it.** The Arabic spelled in English, Turkish and Spanish letters, made by rules in [`core/Spell.kt`](../app/src/main/kotlin/com/samisalah/zawiya/core/Spell.kt).

## How they were gathered

- The Quran is the Tanzil Project's text, unchanged. Verse numbers are added in between.
- Hadith are cut by a script from [hadith-api](https://github.com/fawazahmed0/hadith-api), so they are not retyped. [How that works](../tools/README.md).
- Gradings are the ones recorded there for al-Albani, Shuayb al-Arna'ut, Zubair Ali Zai and at-Tirmidhi himself, plus a few named scholars where those four were silent. When any of them called a report weak and others accepted it, the app says scholars differ.
- Where a dhikr changes by prayer, the app follows the report. After Fajr and Maghrib that means the ten, and the three surahs three times each.
