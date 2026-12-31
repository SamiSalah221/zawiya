# What Zawiya is built with

Zawiya's own code is [MIT](../LICENSE). These belong to other people, with thanks.

| What | Whose | Terms |
|---|---|---|
| Prayer times, in `app/src/main/java/com/batoulapps` | [Adhan](https://github.com/batoulapps/adhan-java) by Batoul Apps | [MIT](ADHAN_MIT_LICENSE.txt) |
| Quran text | [Tanzil Project](https://tanzil.net), 2007 to 2026 | Creative Commons Attribution 3.0. It may be copied and shared as it is, with credit and a link to tanzil.net. Changing the text is not allowed. [Its notice](Tanzil.txt) |
| Recitation of the short surahs, downloaded by the person who asks for it. None of it is in this repository or the app | Mahmoud Khalil Al-Hussary, from the Quran Foundation | The Quran Foundation’s terms. [How it is kept](Recitation.md) |
| Hadith text and gradings | [hadith-api](https://github.com/fawazahmed0/hadith-api) by fawazahmed0, checked against [hadith-json](https://github.com/AhmedBaset/hadith-json) by Ahmed Baset | Unlicense, and ISC |
| Places in the city search, in `app/src/main/assets/cities.txt` | [GeoNames](https://www.geonames.org), through the [geonamescache](https://pypi.org/project/geonamescache/) and [cities.json](https://www.npmjs.com/package/cities.json) packages, with some Arabic names by way of [Salati](https://github.com/abujneeh/salati) | [Creative Commons Attribution 4.0](https://creativecommons.org/licenses/by/4.0/). What was changed: only places of about 5,000 people and up are kept, coordinates are rounded to a hundredth of a degree, and some Arabic names were corrected. [`tools/cities.py`](../tools/cities.py) shows all of it |
| El Messiri, for headings | The El Messiri Project Authors | [SIL Open Font License](ElMessiri-OFL.txt) |
| Cairo, for text and buttons | The Cairo Project Authors | [SIL Open Font License](Cairo-OFL.txt) |
| Alexandria, for a few dotted Latin letters in place names | The Alexandria Project Authors | [SIL Open Font License](Alexandria-OFL.txt) |
| Amiri, for the Quran, the hadith and the blessing on the Prophet | The Amiri Project Authors | [SIL Open Font License](Amiri-OFL.txt) |
| Noto Nastaliq Urdu | The Noto Project Authors | [SIL Open Font License](Noto-Nastaliq-Urdu-OFL.txt) |
| Vazirmatn, for Persian | The Vazirmatn Project Authors | [SIL Open Font License](Vazirmatn-OFL.txt) |

The Arabic, Urdu and Persian letters are cut down to what the app uses and sized to sit next to the Latin ones.

The English meanings of the Quran and the hadith are Zawiya's own. The prayer names in calligraphy were made for Zawiya.
