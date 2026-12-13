# Submitting to F-Droid

Do this after the `v0.1.0` tag exists on GitHub.

1. Sign in to GitLab and fork https://gitlab.com/fdroid/fdroiddata
2. In your fork, add `metadata/io.github.mouadbt.onereaderquran.yml` with the content of
   [io.github.mouadbt.onereaderquran.yml](io.github.mouadbt.onereaderquran.yml).
3. Open a merge request to `fdroid/fdroiddata` using the "App inclusion" template.
   Tick the checklist. Mention:
   - The Quran text is the Tanzil Uthmani text (CC BY 3.0, verbatim copies only), and the font is
     Amiri Quran (OFL). Both are bundled in the repo; nothing is downloaded at build time.
   - The app has no internet permission, no ads, no tracking.
4. Answer reviewer comments on the merge request. F-Droid builds and signs the app itself.

Notes
- Reviewers may add the "NonFreeAssets" label because Tanzil does not allow changing the text.
  That is expected for a verbatim Quran text and does not block inclusion.
- Store text and the icon come from `fastlane/metadata/android/`.
- New versions: bump `versionCode`/`versionName` in `app/build.gradle.kts`, add
  `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, and push a `vX.Y.Z` tag.
  F-Droid picks up new tags automatically.
