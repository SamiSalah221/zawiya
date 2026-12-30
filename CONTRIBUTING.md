# Help build Zawiya

Zawiya is driven by the people who use it. I decide what goes in and I put out the versions, and what I work on next comes from here.

## Without writing code

- **An idea or a problem.** Use the app (Apps, Suggestions) or [open one here](https://github.com/SamiSalah221/zawiya/issues/new/choose). One thing per post is easier to follow.
- **A vote.** Put a 👍 on [an open idea](https://github.com/SamiSalah221/zawiya/issues?q=is%3Aissue+is%3Aopen+label%3Avote+sort%3Areactions-%2B1-desc). It counts for more than a comment saying "me too".
- **Your masjid's timetable.** See below. This is the fastest way to help your own community.
- **A correction to a hadith or a dua.** Say which one, what is wrong, and where you saw the right one.
- **Review.** If you studied hadith or fiqh, please look at [docs/ADHKAR.md](docs/ADHKAR.md). Every text is there in full with its sources. Your name goes in [docs/TEXTS.md](docs/TEXTS.md) if you want it there.
- **A phone I do not have.** Tell me what works and what breaks on a Samsung, a Xiaomi, anything that is not a Pixel.

## Fix a translation

Every phrase in the app is in one plain file per language, in [`app/src/main/assets/words`](app/src/main/assets/words): `ar.txt`, `tr.txt`, `es.txt`, `ur.txt` and `fa.txt`. Each one holds the English line, the translation under it, then an empty line.

1. Open your language's file here and look for the words you saw in the app.
2. Tap the pencil, change the line under the English, and propose it. GitHub makes the copy for you.
3. Leave `{0}` and `{1}` in. The app puts a prayer, a time or a name there.

If that sounds like a lot, send me the line from the app (Apps, Suggestions) and I'll put it in. The hadith and the duas matter most, so if you can only read one part, read those. The words may come from anyone, but if a line changes what a hadith means, say where you checked it.

`python3 tools/words.py` shows what a language is missing, and `--check` makes sure nothing broke. For a language that isn't here yet, open an issue first.

## Add your masjid

If your masjid posts its times on Masjidal or Athan+, you don't need any of this. Open Apps, Masjid and prayer times, Iqamah times, and paste its website.

Zawiya knows the iqamah times of any masjid that has a file in [`app/src/main/assets/masajid`](app/src/main/assets/masajid). Anyone who saves that masjid in the app gets them.

1. Copy `icc-tempe.csv` and name it after your masjid and city, in small letters, like `masjid-al-noor-chicago.csv`.
2. Change the `# name:`, `# at:` (latitude, longitude) and `# from:` lines. The last one is where the times were published.
3. One line per day: `date, fajr, iqamah, sunrise, dhuhr, iqamah, asr, iqamah, maghrib, iqamah, isha, iqamah`, in 24 hour time. The `jumuah` line lists when each khutbah starts.
4. Open a pull request, or paste the file in [a masjid post](https://github.com/SamiSalah221/zawiya/issues/new?template=4-masjid.yml) and I will add it.

Make sure the masjid is fine with it. A test checks that every file reads right and that no iqamah comes before its adhan.

## With code

**Talk first.** Open an issue or say on an existing one that you want to build it. I would rather agree on it in two lines than turn down a weekend of your work.

What a change needs:

- **Rules go in `core/`,** which is plain Kotlin with no Android in it, and they get a test next to the ones in `CoreTest.kt`. Screens get a test like the ones in `PhoneTest.kt`, which also saves a picture of each one.
- **Words go through `t()`,** or one of the building blocks in `ui/Ui.kt`, so they can be translated. Write them in English and leave the other languages to `tools/words.py`.
- **No new libraries** in the app, no analytics, and nothing that sends anything about a person anywhere.
- **Words are plain.** Say what it does in the fewest words a tired person would understand.
- **Anything about the deen needs its source,** in Arabic and in English, with who graded it. If scholars differ, the app says so and does not pick a side.
- **Never lock someone out.** Calls and the emergency exit always work.

```
./run-core-tests.sh                 # the rules, needs kotlinc
./gradlew :app:testDebugUnitTest    # everything, pictures in app/build/shots
```

The adhkar in `core/Adhkar.kt`, the short ones in `core/HeartTexts.kt` and the city list are made by scripts, so change [the script](tools/README.md) and not the file it writes.

## How versions go out

I merge, build and sign each version, and put it under [Releases](https://github.com/SamiSalah221/zawiya/releases). Phones check there twice a day. They only accept a version signed with Zawiya's key, which is not in this repository and never will be, so nobody can push a fake one to your phone, even from inside this page.

By sending a change you agree it is shared under the [MIT license](LICENSE).
