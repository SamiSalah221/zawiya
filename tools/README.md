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

`look.py` prints any hadith with its gradings: from inside that folder, `python3 path/to/look.py bukhari:6306 muslim:2723`.
