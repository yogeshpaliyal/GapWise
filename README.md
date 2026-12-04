<p align="center">
  <img src="docs/banner.png" alt="GapWise: remember the last time, know the next" width="100%">
</p>

<p align="center">
  <a href="https://github.com/yogeshpaliyal/GapWise/releases/latest"><img src="https://img.shields.io/github/v/release/yogeshpaliyal/GapWise?color=7B2D7F&label=release" alt="Latest release"></a>
  <a href="https://github.com/yogeshpaliyal/GapWise/releases"><img src="https://img.shields.io/github/downloads/yogeshpaliyal/GapWise/total?color=7B2D7F" alt="Downloads"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/yogeshpaliyal/GapWise?color=7B2D7F" alt="GPL-3.0"></a>
  <img src="https://img.shields.io/badge/F--Droid%20build-reproducible-1976D2?logo=f-droid&logoColor=white" alt="Reproducible F-Droid build">
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.yogeshpaliyal.gapwise"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80"></a>
  <a href="https://github.com/yogeshpaliyal/GapWise/releases/latest"><img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" alt="Get it on GitHub" height="80"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.yogeshpaliyal.gapwise%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fyogeshpaliyal%2FGapWise%22%2C%22author%22%3A%22yogeshpaliyal%22%2C%22name%22%3A%22GapWise%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%20%5C%22-app%5C%5C%5C%5C.apk%24%5C%22%7D%22%7D"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54"></a>
</p>

<p align="center">F-Droid and IzzyOnDroid listings are on the way.</p>

**Remember the last time. Know the next.**

GapWise tracks how long it's been since you last did the things that don't run on a fixed schedule: a haircut, an oil change, calling home, washing the bedsheets. It learns your usual rhythm and gives you a gentle nudge around when something is usually due. There are no streaks and no guilt.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="19%">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="19%">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="19%">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="19%">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="19%">
</p>

## Features

- **One-tap logging.** Tap a tile to log it, with undo. Long-press or tap ⓘ to open the details.
- **Learned rhythm.** After 3 logs it estimates your usual gap (for example, "Usually every 36 days") and when the next one is expected. One-off long gaps, like a trip, are ignored.
- **Gentle nudges.** A notification arrives around when something is usually due. You can log straight from it, and ignoring it is fine.
- **Multi-day events.** Periods, trips and sick days have a start tap and an end tap. GapWise shows how long they usually last.
- **17 languages.** English, Hindi, Bengali, Marathi, Telugu, Tamil, Gujarati, Kannada, Malayalam, Punjabi, Odia, Spanish, Portuguese (Brazil), German, French, Indonesian and Japanese. Pick one per app in Android 13+ settings.
- **Milestones.** Count up from a fixed date, like a wedding, a birthday or a quit date: "4 years, 2 months, 9 days", the next anniversary, and round numbers like 1,000 days, with an optional notification on the day. Milestones never reset by accident.
- **Insights.** Each event has a gap chart, a calendar and an editable history with notes. You can log a past day.
- **Organize.** Categories, pin, hide, pause, search, sorting (due soon, recent, name), and grid or list view.
- **Log from anywhere.** There's a home-screen widget (tap a row to log it) and launcher shortcuts for your top events.
- **Welcome tour.** Over 40 starter events, each seeded with an approximate last date.
- **Private.** No account and no ads. JSON export and import for backups. The GitHub and Play builds send anonymous usage stats through Firebase Analytics (which features get used, never your items, notes, dates or numbers, and no advertising ID), and you can turn that off in Settings. The F-Droid build has no analytics and no internet access at all.

## Design

The app uses Material 3 Expressive. Each event's icon sits in a shape that shows where it is in its cycle: a circle when it's fresh, a scallop as it builds, a sun when it's around now, and a soft burst when it's past your usual. Logging morphs the shape back. Numbers are set in Bitter and the interface text in DM Sans. Both fonts are under the SIL Open Font License; see `licenses/`.

## Google Drive backup

Settings has **Back up now**, **Restore** (replaces everything on the phone) and an optional **Back up every day** (Wi-Fi only). Backups go to the hidden Drive *app data* folder (`drive.appdata` scope), so they don't clutter the user's Drive and only GapWise can read them.

Google needs to know the app before it can grant Drive access. One-time setup in [Google Cloud Console](https://console.cloud.google.com/):

1. Create (or pick) a project and **enable the Google Drive API**.
2. **OAuth consent screen**: set it up as *External*, add the `.../auth/drive.appdata` scope, and while in *Testing* add your Google account as a test user.
3. **Credentials → Create credentials → OAuth client ID → Android**:
   - Package name: `com.yogeshpaliyal.gapwise`
   - SHA-1: `3E:6A:14:8B:1D:1D:79:61:16:12:E6:55:8B:35:E4:1A:68:BE:A5:CE` (the committed `app/debug.keystore`, which also signs the latest-master APK)
   - Add another Android client with your release key's SHA-1 (or Play App Signing's) when you ship on Play.

No client ID goes into the code: Google matches the package name and signing certificate.

This is already configured in the Google Cloud project `gapwise-515217`: consent screen in Testing, `drive.appdata` scope, and Android clients for the debug key and the release upload key (SHA-1 `87:BA:2F:A9:26:DE:9F:D0:33:2A:93:74:B4:5C:1A:9A:69:31:69:78`). Play App Signing's SHA-1 still needs its own client once the app is on Play. Until this is done, Drive actions show a message pointing here.

## Store listing

The Play listing lives in `fastlane/metadata/android/en-US/` (title, descriptions, screenshots, feature graphic and icon). The art is generated from real screenshots in `docs/screenshots/` in the same style as Halo:

```
python3 docs/play_screenshots.py docs/screenshots fastlane/metadata/android/en-US/images/phoneScreenshots
python3 docs/play_assets.py docs/screenshots fastlane/metadata/android/en-US/images
python3 docs/play_foldable.py docs/screenshots docs/foldable
python3 docs/readme_banner.py docs/screenshots docs/banner.svg && rsvg-convert docs/banner.svg -o docs/banner.png && rm docs/banner.svg
for f in fastlane/metadata/android/en-US/images/{,phoneScreenshots/}*.svg; do rsvg-convert "$f" -o "${f%.svg}.png" && rm "$f"; done
for f in docs/foldable/*.svg; do rsvg-convert "$f" -o "${f%.svg}.png" && rm "$f"; done
```

Needs `rsvg-convert`, Pillow, and the Bitter, DM Sans and TeX Gyre Chorus fonts.

## Build

```
./gradlew :app:assembleDebug
```

Debug and CI builds are signed with the committed `app/debug.keystore` (standard debug passwords), so a new APK installs over the previous one.

Requires JDK 17 and the Android SDK (compileSdk 37, minSdk 26). The stack is Kotlin, Jetpack Compose with Material 3, Room, WorkManager and Glance.

## Flavors and updates

| Flavor | Where it ships | Update check |
|---|---|---|
| `github` | APK on GitHub | Release builds: newest GitHub Release (`vX.Y.Z`). Debug builds: the rolling `latest-master` pre-release. Updating opens the APK download. |
| `play` | Google Play | Play In-App Updates (flexible: downloads in the background, then "Restart now"). Rating uses Play In-App Review. |
| `fdroid` | F-Droid, IzzyOnDroid, and `gapwise-vX-fdroid.apk` on GitHub | None, the store updates it. Free software only, so no Google Drive backup. No internet permission. Reproducible builds, same signing key. See [fdroid/README.md](fdroid/README.md). |

**Releasing** works like Halo: open *Actions → Release → Run workflow* and pick patch, minor or major. The workflow checks the signing secrets, bumps `versionName`/`versionCode` in `app/build.gradle.kts`, runs the tests, builds the signed GitHub APK, F-Droid APK and Play AAB, checks that an unsigned rebuild of the F-Droid APK matches the signed one, verifies the signing certificate, then commits the bump and tag to `master` in one atomic push and publishes a GitHub Release with notes built from the commits (plus the certificate fingerprint and checksums). It then announces the release in GitHub Discussions, and on Telegram, Bluesky and Mastodon when their secrets are set. Play needs the bundle signed with your upload key (`SIGNING_*` secrets), and Drive backup needs another Android OAuth client with Play's app-signing SHA-1.

Debug builds install as **GapWise Debug** (`com.yogeshpaliyal.gapwise.debug`) next to the release and Play apps.

## Latest build

Every push to `master` that touches the app builds a GitHub-flavor debug APK and publishes it to the [`latest-master`](../../releases/tag/latest-master) release.

## License

GapWise is free software under the [GNU General Public License v3.0 or later](LICENSE). The Bitter and DM Sans fonts are under the SIL Open Font License ([licenses/](licenses/)).

## Firebase Analytics (GitHub and Play builds)

Analytics is off unless these three repository secrets are set. Find the values in the Firebase console under Project settings → Your apps (Android app `com.yogeshpaliyal.gapwise`):

| Secret | Where it comes from |
| --- | --- |
| `FIREBASE_APP_ID` | App ID, like `1:1234567890:android:abc123…` |
| `FIREBASE_API_KEY` | Web API key |
| `FIREBASE_PROJECT_ID` | Project ID |

For a local build, put the same names in `~/.gradle/gradle.properties`. The F-Droid flavor never includes Firebase, and CI fails if its APK contains any Firebase or Google Play services code.
