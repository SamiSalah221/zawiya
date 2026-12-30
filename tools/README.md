# How the adhkar are made

`adhkar.py` writes `core/Adhkar.kt`. It cuts the Arabic of each dhikr and each hadith out of published databases, letter for letter, so nothing Arabic is typed by hand and a typo cannot slip in. It stops if a text is not where it should be, or if a grading does not match the group a dhikr was put in. Six reports are not in those databases. They are marked `typed()` and need the closest look.

To run it, put these in one folder:

| Files | From |
|---|---|
| `ara-*.json` and `eng-*.json` for bukhari, muslim, abudawud, tirmidhi, nasai and ibnmajah | [fawazahmed0/hadith-api](https://github.com/fawazahmed0/hadith-api), the `editions` folder |
| `simple.json`, which is `ara-quransimple.json` renamed | [fawazahmed0/quran-api](https://github.com/fawazahmed0/quran-api), the text of the [Tanzil Project](https://tanzil.net) |

Then:

```
python3 tools/adhkar.py path/to/that/folder
```

`heart.py` is run the same way and writes `core/HeartTexts.kt`: the short dhikr for through the day, and the reports behind the dua list. It uses the same functions, so run it again if you change how `adhkar.py` cuts.

`recited.py` is run the same way (with `python3 -X utf8` on Windows) and writes `core/Recited.kt`: what he is reported to have recited, by prayer. It stops if a report does not hold the surahs it is listed under, or a grader calls it weak.

`look.py` prints any hadith with its gradings: from inside that folder, `python3 path/to/look.py bukhari:6306 muslim:2723`.

# How the city list is made

`cities.py` writes `app/src/main/assets/cities.txt`, the list behind the city search. It keeps places of about 5,000 people and up from [GeoNames](https://www.geonames.org) (CC BY 4.0), with Arabic names where there are any. The top of the script says what it reads, how the file is laid out, and which Arabic names were corrected by hand. A wrong name is one line in `BETTER`.

```
pip install geonamescache && npm pack cities.json
python3 -I tools/cities.py path/to/geonamescache/data path/to/admin1.json app/src/main/assets/cities.txt
```

With the `places.zip` of [Salati](https://github.com/abujneeh/salati) as one more argument it finds a few more Arabic names. The list in the app was made with it.
