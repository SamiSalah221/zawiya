# The recitation

The surahs in Learn are recited by **Mahmoud Khalil Al-Hussary**, in the slow style he recorded for teaching. The files come from the **Quran Foundation**, at
`https://mirrors.quranicaudio.com/everyayah/Husary_Muallim_128kbps/`.

None of the sound is in this repository or in the app, and it is not ours to give out. It follows the Quran Foundation’s terms, as we read them:

- A phone downloads it only when its person asks, and then again in weeks they listen, over Wi-Fi.
- It stays in the app’s own private storage, where other apps can’t get it.
- No copy is kept for 7 days or more.
- It is never put up anywhere else.

There are 53 files, 7903762 bytes in all. Their names, sizes and SHA-256 are in [`tools/husary.json`](../tools/husary.json), and
[`tools/husary.py`](../tools/husary.py) makes the list the app checks them against. A file that doesn’t match is never played.
