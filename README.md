# OneReader Quran

A calm, offline Quran reader for Android. Black and white by default, Material 3 Expressive design, no permissions, no ads, no tracking.

## The Quran text

The text must be exactly right, so it is never typed or edited by hand.

- **Source:** the [King Fahd Glorious Qur'an Printing Complex](https://qurancomplex.gov.sa/en/techquran/dev/) (KFGQPC), Hafs text v18 (Uthmani script, riwayah Hafs) and the Complex's Hafs font v18, which is made for that text. Terms: free to use; must not be modified or sold.
- **Download:** the [Fetch Quran data](.github/workflows/fetch-quran-data.yml) workflow downloads the KFGQPC file and font byte for byte from a public mirror ([thetruetruth/quran-data-kfgqpc](https://github.com/thetruetruth/quran-data-kfgqpc)) and saves nothing unless every ayah is identical to quran.com's copy of the same KFGQPC text and the font is byte for byte quran.com's copy. Result: [`tools/kfgqpc-check.md`](tools/kfgqpc-check.md). All SHA-256 hashes go in [`tools/quran.lock.json`](tools/quran.lock.json).
- **App file:** [`tools/quran_assets.py`](tools/quran_assets.py) builds `app/src/main/assets/quran/hafs.tsv` from the KFGQPC file: each ayah's text copied byte for byte, plus its page and hizb quarter.
- **Copy and share:** other apps cannot draw the KFGQPC encoding, so copied or shared ayahs use the [Tanzil Project](https://tanzil.net) Uthmani text in standard Unicode (CC BY 3.0, verbatim). Surah names also come from Tanzil.
- **Comparison report:** [`tools/crosscheck-report.md`](tools/crosscheck-report.md) lists, word by word, where the Tanzil and KFGQPC texts are written differently (mostly encoding; a few spelling conventions such as the hamza seat in 14 words).
- **Every build:** [`tools/verify_quran.py`](tools/verify_quran.py) checks the hashes, rebuilds `hafs.tsv` and compares it byte for byte, and checks the 114 surahs, the 6,236 ayahs, every surah's ayah count, the 30 juz starts, the 240 hizb quarters, the 604 pages and the 15 sajdahs. Unit tests load the text exactly as the app does.
- **On the phone:** the app checks the files' fingerprints each time it starts and refuses to show the text if anything differs.
- **Display:** each ayah is shown exactly as stored, with its own number, which the KFGQPC font draws as the ayah-end sign. The basmala above each surah is ayah 1:1 without its number (not typed).
- **Juz:** juz 4 and 11 start at 3:93 and 9:93, where the Mushaf prints the ۞ juz mark. (The KFGQPC file's page-based juz field puts them at 3:92 and 9:94, the first ayah of those pages.)

Warsh and IndoPak are not included yet. They will only be added from an official King Fahd Complex source, with the same checks (the same mirror has the KFGQPC Warsh text).

## Build

APKs are built by GitHub Actions ([build.yml](.github/workflows/build.yml)). Locally:

```
./gradlew testDebugUnitTest assembleDebug
```

Pushing a tag such as `v0.1.0` publishes a signed APK as a GitHub release (needs the `ORQ_*` signing secrets).

## Credits and licenses

- Quran text and font shown in the reader: King Fahd Glorious Qur'an Printing Complex, Madinah (https://qurancomplex.gov.sa). Free to use; not to be modified or sold.
- Text for copy and share, and surah names: Tanzil Project, CC BY 3.0. Copyright (C) 2007-2026 Tanzil Project.
- Font for surah names: [Amiri Quran](https://github.com/aliftype/amiri) by Khaled Hosny, SIL Open Font License 1.1 (`app/src/main/assets/licenses/amiri-OFL.txt`).
- App code: GPL-3.0-or-later ([LICENSE](LICENSE)).
