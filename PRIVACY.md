# Privacy

For Zawiya, the Android app. In effect from December 30, 2026.

Nothing about you leaves your phone unless you connect it to something yourself. There is no account, no ads, no analytics, and no server of mine. I cannot see who uses Zawiya or how. There is nothing for me to sell, share or build a profile from.

When you prayed and what you are learning is about your faith, and that is as private as it gets. It stays on your phone.

## What it asks for, and why

| Permission | What it is for | What it does not do |
|---|---|---|
| Accessibility | Sees which app is open, so it can close the phone at prayer time and ask what you are doing in scrolling apps. If you turn on closing Reels, Shorts or websites, it also checks for those and reads your browser's address bar. In strict mode it looks for its own pages in Settings | It never reads or saves your messages, your passwords or what you type |
| Location, all the time | Knows when you reach the masjid or a place you saved, and follows you when you travel so prayer times stay right. It looks about once an hour, and about every 5 minutes around a prayer if you saved a masjid. You can type your city instead | It is never sent anywhere |
| Calendar | Puts your classes and meetings on your day | It only reads. It never changes your calendar |
| Notifications and exact alarms | The adhan, reminders and the night's report | |
| Ignoring battery saving | Some phones stop apps to save power, and then the adhan and the lock come late | |
| NFC | Reads and writes the sticker in the prayer stand, if you use one. The sticker holds a random address and Zawiya's name | Nothing about you is on it |
| Do Not Disturb | Only if you turn it on. It silences the phone at the masjid until you leave, and in the prayer stand until you pick it up | It never reads your notifications, and your own Do Not Disturb settings stay as they are |
| Installing apps | Puts in a newer version of itself | It only installs itself, and only a version signed with Zawiya's own key |
| Internet | The six things below | |
| Network state | Tells Wi-Fi from mobile data, so the recitation is only fetched again by itself on Wi-Fi | It doesn’t read which network you’re on |

## Every time it uses the internet

1. **New versions.** Twice a day it asks this page on GitHub for the newest version number, and downloads it when there is one. GitHub sees your internet address, the way any website does. [GitHub's privacy page](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement). You can turn this off under Apps, Updates.
2. **Your masjid's iqamah times,** if it posts them on Masjidal and you follow it. Twice a day it asks masjidal.com for that masjid's times. Masjidal sees your internet address and which masjid you asked about. If you paste your masjid's website to find it, Zawiya opens that page once. You can stop it under Apps, Masjid and prayer times, Iqamah times.
3. **Calendar links** you paste, like one from your school or your masjid.
4. **Your own lights,** if you connect Home Assistant.
5. **Links you tap,** like Suggestions, which open in your browser. What you post on GitHub is public.
6. **The recitation,** only if you download it in Learn. Zawiya gets it from the Quran Foundation (quranicaudio.com), the people behind Quran.com, about 8 MB. In a week when you have listened, it fetches it again over Wi-Fi, since no copy is kept for 7 days or more. The Quran Foundation sees your internet address, which surahs were asked for, and when. No name and no account goes with it. [Quran.com's privacy page](https://quran.com/privacy). Remove the recordings, at the bottom of Learn, stops it.

## Where your things are kept

In the app's own storage on your phone, which other apps cannot read. Android's cloud backup is turned off for it. You can save a copy as a file under Apps, Your data, and that file holds everything, so keep it somewhere private. Uninstalling Zawiya deletes all of it.

If you say you’re at a masjid you haven’t saved while location is on, where your phone was is kept until you answer whether to save it, for a day or so at most. A place you turn down is remembered, so you aren’t asked there again. Neither one goes into a saved copy.

"Days without prayer", the names on your dua list and what you wrote about a khutbah are kept the same way, on your phone only. No notification ever shows a name from the list. The city search and the semester check run on the phone too, and an email to a professor only goes out when you send it yourself.

While the phone rests in the stand, Zawiya feels for it being picked up with the motion sensor. That runs only then, and none of it is saved.

## If this changes

The date at the top changes with it, and [every earlier version of this page](https://github.com/SamiSalah221/zawiya/commits/main/PRIVACY.md) stays public. If Zawiya ever starts to use something new, the notes for that version say so.

If something here turns out to be wrong, that is a serious bug. [Tell me](https://github.com/SamiSalah221/zawiya/issues/new/choose).
