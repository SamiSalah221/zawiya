# Privacy

Nothing about you leaves your phone unless you connect it to something yourself. There is no account, no ads, no analytics, and no server of mine. I cannot see who uses Zawiya or how.

## What it asks for, and why

| Permission | What it is for | What it does not do |
|---|---|---|
| Accessibility | Sees which app is open, so it can close the phone at prayer time and ask what you are doing in scrolling apps. If you turn on closing Reels, Shorts or websites, it also checks for those and reads your browser's address bar. In strict mode it looks for its own pages in Settings | It never reads or saves your messages, your passwords or what you type |
| Location, all the time | Knows when you reach the masjid or a place you saved, and follows you when you travel so prayer times stay right. It looks about once an hour, and about every 5 minutes around a prayer if you saved a masjid. You can type your city instead | It is never sent anywhere |
| Do Not Disturb | Only if you turn on going quiet at the masjid. It silences the phone when you arrive and puts the sound back when you leave | It does not read your notifications or change who you let through |
| Calendar | Puts your classes and meetings on your day | It only reads. It never changes your calendar |
| Notifications and exact alarms | The adhan, reminders and the night's report | |
| Ignoring battery saving | Some phones stop apps to save power, and then the adhan and the lock come late | |
| NFC | Reads and writes the sticker in the prayer stand, if you use one. The sticker holds a random address and Zawiya's name | Nothing about you is on it |
| Do Not Disturb access | Silences the phone while it rests in the stand, if you allow it. Calls and alarms still ring | It never reads your notifications, and your own Do Not Disturb settings stay as they are |
| Installing apps | Puts in a newer version of itself | It only installs itself, and only a version signed with Zawiya's own key |
| Internet | The four things below | |

## Every time it uses the internet

1. **New versions.** Twice a day it asks this page on GitHub for the newest version number, and downloads it when there is one. GitHub sees your internet address, the way any website does. You can turn this off under Apps, Updates.
2. **Calendar links** you paste, like one from your school or your masjid.
3. **Your own lights,** if you connect Home Assistant.
4. **Links you tap,** like Suggestions, which open in your browser. What you post on GitHub is public.

## Where your things are kept

In the app's own storage on your phone, which other apps cannot read. Android's cloud backup is turned off for it. You can save a copy as a file under Apps, Your data, and that file holds everything, so keep it somewhere private. Uninstalling Zawiya deletes all of it.

"Days without prayer" is kept the same way, on your phone only.

While the phone rests in the stand, Zawiya feels for it being picked up with the motion sensor. That runs only then, and none of it is saved.

If something here turns out to be wrong, that is a serious bug. [Tell me](https://github.com/SamiSalah221/zawiya/issues/new/choose).
