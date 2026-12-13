# Submitting to F-Droid

Do this after the `v0.1.0` tag exists on GitHub.

1. Sign in to GitLab and fork https://gitlab.com/fdroid/fdroiddata
2. In your fork, add `metadata/io.github.mouadbt.onereaderquran.yml` with the content of
   [io.github.mouadbt.onereaderquran.yml](io.github.mouadbt.onereaderquran.yml).
3. Open a merge request to `fdroid/fdroiddata` using the "App inclusion" template.
   Tick the checklist. Mention:
   - The Quran text and its font are from the King Fahd Glorious Qur'an Printing Complex (free to
     use, must not be modified or sold). Copy/share text and surah names: Tanzil (CC BY 3.0,
     verbatim). Surah-name font: Amiri Quran (OFL). All are bundled in the repo; nothing is
     downloaded at build time.
   - The app has no internet permission, no ads, no tracking.
4. Answer reviewer comments on the merge request. F-Droid builds and signs the app itself.

Notes
- Reviewers will likely add the "NonFreeAssets" anti-feature because the King Fahd Complex text and
  font may not be modified (and Tanzil's text is verbatim-only). That is expected for a Quran text
  and does not block inclusion. If they ask, add `AntiFeatures: NonFreeAssets` to the metadata.
- Store text and the icon come from `fastlane/metadata/android/`.
- New versions: bump `versionCode`/`versionName` in `app/build.gradle.kts`, add
  `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, and push a `vX.Y.Z` tag.
  F-Droid picks up new tags automatically.
