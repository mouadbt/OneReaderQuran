# OneReader Quran

A calm, offline Quran reader for Android. Black and white by default, Material 3 Expressive design, no permissions, no ads, no tracking.

## The Quran text

The text must be exactly right, so it is never typed or edited by hand.

- **Source:** [Tanzil Project](https://tanzil.net), Uthmani script, riwayah Hafs, verified by Tanzil against the Madinah Mushaf. License: Creative Commons Attribution 3.0, verbatim copies only.
- **Download:** the [Fetch Quran data](.github/workflows/fetch-quran-data.yml) workflow downloads the text and metadata from tanzil.net byte for byte and records their SHA-256 in [`tools/quran.lock.json`](tools/quran.lock.json).
- **Second-source check:** the same workflow compares every ayah, letter by letter, with an independent copy and writes [`tools/crosscheck-report.md`](tools/crosscheck-report.md). Differences are reviewed by hand.
- **Every build:** [`tools/verify_quran.py`](tools/verify_quran.py) checks the hashes, the 114 surahs, the 6,236 ayahs, every surah's ayah count, the 30 juz starts, the 240 hizb quarters and the 604 pages. Unit tests load the text exactly as the app does.
- **On the phone:** the app checks the text's fingerprint each time it starts and refuses to show it if anything differs.
- **Display:** each ayah is shown exactly as stored. The app only adds the ayah number ornament and shows the basmala above each surah (taken from ayah 1:1, not typed).

Warsh and IndoPak are not included yet. They will only be added from an official King Fahd Complex source, with the same checks.

## Build

APKs are built by GitHub Actions ([build.yml](.github/workflows/build.yml)). Locally:

```
./gradlew testDebugUnitTest assembleDebug
```

Pushing a tag such as `v0.1.0` publishes a signed APK as a GitHub release (needs the `ORQ_*` signing secrets).

## Credits and licenses

- Quran text and metadata: Tanzil Project, CC BY 3.0. Copyright (C) 2007-2021 Tanzil Project.
- Font: [Amiri Quran](https://github.com/aliftype/amiri) by Khaled Hosny, SIL Open Font License 1.1 (`app/src/main/assets/licenses/amiri-OFL.txt`).
- App code: GPL-3.0-or-later ([LICENSE](LICENSE)).
