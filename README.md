<p align="center"><img src="docs/icon.png" width="112" alt="Zawiya's icon, a blue corner of a mosque with two lit doorways"></p>

<h1 align="center">Zawiya زاوية</h1>

<p align="center"><b>The day, built around the five prayers.</b><br>Free, open source, no ads, no account. For Android 13 and up.<br>English · العربية · Türkçe · Español · اردو · فارسی</p>

<p align="center"><a href="https://github.com/SamiSalah221/zawiya/releases/latest/download/Zawiya.apk"><b>Download Zawiya.apk</b></a> · <a href="GUIDE.md">Guide</a> · <a href="https://github.com/SamiSalah221/zawiya/issues/new/choose">Suggest something</a> · <a href="docs/ROADMAP.md">What's next</a></p>

![The day in five colors, the phone closed at Maghrib, the eight arches of Zawiya, where the phone took the day, a step of the prayer guide, habits as strings of lanterns, the search, and the day in Arabic](docs/screens.png)

I wanted a phone that would not open anything until I had prayed. So I built that first, and then the rest of the day grew around it: the masjid, the classes, the Quran, the adhkar, the hours that go to scrolling. Prayer holds still and everything else moves around it.

It started as an app for one phone, mine. Now it belongs to whoever wants it.

## What it does

- **Shows more than it says.** The day is in five parts, each in the color of its prayer, and every choice has a picture. If you can't find something, type it your own way and it brings up the page.
- **Starts where you are.** New to Islam, just pray on time, prayers with sunnah and adhkar, or the full day. Pick one and the rest stays out of the way until you want it. Each part says what it does before you turn it on.
- **Teaches the prayer.** Wudu and every motion and word, one step at a time, with a moving figure, the Arabic, how to say it, and what it means. It shows less as you learn. No scholar has read it yet, so go over it with someone you trust.
- **Al-Fatihah and ten short surahs,** a line at a time, recited by Mahmoud Khalil Al-Hussary if you download it.
- **Closes the phone at prayer time.** It asks if you are going to the masjid or praying at home. If you say masjid, it opens when you get there. If you say home, it opens when you say you prayed. If you're already at a masjid it doesn't know, say so and it opens. It can also close gently and open by itself after a while, or only remind you.
- **Knows your masjid.** It follows the iqamah times your masjid posts and tells you when one moves. When you get there, the dua for going in comes up with a countdown, and the phone goes silent if you want it to.
- **Plans the day around prayer.** Your calendars, classes and tasks fill the space between the prayers, and a class that lands on an iqamah moves the prayer to just before or just after.
- **Adhkar with a counter on each one,** for after every prayer (longer after Fajr and Maghrib), morning, evening, before sleep and more. Tap the gold line on any of them for the whole hadith, who told it, and what scholars said about it. The ones scholars differ on sit apart and say so.
- **Checks a whole semester before you sign up for it.** Every class against every prayer, week by week, with a way through for the tight ones and an email to your professor for you to finish.
- **What the Prophet ﷺ recited,** prayer by prayer, only where a sound report says so.
- **A list of people to make dua for,** who come back between the adhan and the iqamah. And one line from each khutbah, so it stays with you past Friday.
- **Rests while you pray.** Set the phone down, or in [the stand](stand) you can print yourself, and it stays dark and quiet until you pick it up.
- **Asks what you are doing** when you open a scrolling app, and shows you at night where the time went.
- **Days without prayer,** for a period or after birth. Nothing closes, and nothing counts as missed.
- Quran pace and revision, qibla, travel, Ramadan, make ups, lock ins for the gym, two home screen widgets, and lights through Home Assistant.

Calls, maps, your Quran and the clock always open. There is an emergency exit too.

## Install it

1. On your phone, download [Zawiya.apk](https://github.com/SamiSalah221/zawiya/releases/latest/download/Zawiya.apk) and open it.
2. Android will ask if it may install apps from your browser. Say yes. If Play Protect warns you, choose More details, then Install anyway. It warns about any app that is not from the Play Store.
3. Open Zawiya and follow the steps. Each one says what it's for, and nothing closes until you finish. If Android holds back the accessibility switch, Zawiya shows you what to tap.
4. **Hold the prayer times up against your masjid's before you trust them.** If they are off, pick another method under Apps, Masjid and prayer times.

After that it looks here for new versions and can put them in by itself.

## Where it stands

This is early. It has a lot of checks behind it, but it has only lived on one kind of phone, a Pixel on Android 16, and 0.7.0 is new even there. **No scholar has reviewed the texts yet.** Every one shows its source so you can check it yourself, and [docs/TEXTS.md](docs/TEXTS.md) keeps track of what has been reviewed and by whom. If you are a student of knowledge, that is the help I need most. That goes for the prayer guide too. The Arabic, Turkish, Spanish, Urdu and Persian have not been read by a native speaker either, so expect lines that sound off, and [tell me or fix them](CONTRIBUTING.md#fix-a-translation).

It asks for strong permissions, and you should know why before you give them. [PRIVACY.md](PRIVACY.md) says what each one is for and everything the app touches, and [TERMS.md](TERMS.md) says what you can count on. The short version: no account, no server of mine, and nothing about you leaves your phone unless you connect it to something yourself.

## Help build it

You do not need to write code. Send an idea, a problem, a mistake in a text, or your masjid's timetable, from the app (Apps, Suggestions) or [here](https://github.com/SamiSalah221/zawiya/issues/new/choose). Vote with a 👍 on [the ideas that are open](https://github.com/SamiSalah221/zawiya/issues?q=is%3Aissue+is%3Aopen+label%3Avote+sort%3Areactions-%2B1-desc). I read all of it, and I am the one who puts it in.

If you do write code, start with [CONTRIBUTING.md](CONTRIBUTING.md).

## Build it

```
git clone https://github.com/SamiSalah221/zawiya
cd zawiya
./gradlew :app:assembleDebug
```

You need JDK 17 and the Android SDK (platform 36). It is Kotlin and plain Android views, and the app has no outside libraries. `./gradlew :app:testDebugUnitTest` runs every test and saves a picture of each screen in `app/build/shots`. `./run-core-tests.sh` runs the prayer and planning rules on their own, without Android.

## License

[MIT](LICENSE). Use it, change it, make your own from it. The fonts, the Quran text and the prayer time library belong to other people and keep their own terms, listed in [licenses/](licenses/README.md).
