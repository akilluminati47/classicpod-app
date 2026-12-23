# uPod

An offline music and video player for Android with an iPod-style click wheel. Package: `com.akilluminati47.upod`, Android 6.0 or newer.

**[Website](https://akilluminati47.github.io/upod/)** · **[Download the latest APK](https://github.com/akilluminati47/upod/releases/latest/download/uPod.apk)**

It plays from the folders you pick and has no internet permission.

Settings > Style dresses the player as one of 15 generations, from the 2001 original to the last Nano, with the Shuffle from the icon as the finale. Each has its own body, controls, screen shape and menus. Most come in several body colors.

- Music > Search finds songs by title, artist or album. Capitals and accents don't matter.
- In a long list, keep spinning the wheel quickly to jump from letter to letter.
- Settings > Repeat goes through All, One and Off.
- The song, artist and cover show on the lock screen.
- Settings > Classic Limits gives each player a size it was really sold in, such as 4 GB for a Nano 2 or 160 GB for a Classic, or no limit.
- Settings > Individual Storage gives every generation and color its own music and playlists.
- Songs that can't be played are skipped.

Forked from [MortalStin/classicpod-app](https://github.com/MortalStin/classicpod-app), whose source was recovered from the original ClassicPod.apk. Up to version 1.3 this fork had that name too. uPod is a separate app: it installs next to the old one, which you can uninstall. Your music files stay where they are.

## Individual Storage

Turned on, your music folder gets a `uPod Players` folder with one folder for every generation and color, such as `uPod Players/Nano 5 (2009)/Blue`. Settings > Transfer Music copies or moves songs between them. You can also fill the folders from a computer. Used this before the app became uPod? Rename the folder `ClassicPod Players` to `uPod Players`, and `ClassicPod` inside it to `uPod`, then turn Individual Storage on.

They are ordinary files. Every copy is read back and compared with the original, and nothing is overwritten. Turned off, all folders are read as one library again, songs you copied show up once, and nothing has to be moved.

The sizes and the players' measurements come from Apple's lists of [iPod](https://support.apple.com/en-us/103823) and [iPod nano](https://support.apple.com/112309) models.

## Layout

- `app/src/main/java`: app code (Java)
- `app/src/main/res`: layouts, images, icon (`layout/activity_main.xml` is the main screen)
- `app/src/main/assets`: wheel sounds and the pixel lettering for the black and white screens
- `Pod*.java`: the player styles (`PodStyle.java` has the sizes and colors)
- `Library.java`: finds the songs in the background and remembers them for the next start
- `Store.java`: the sizes, and which folder belongs to which player
- `Transfer.java`: copies and moves songs between players
- `MusicPlaybackService.java`: plays the music
- `app/build.gradle`: app version, Android version and libraries
- `tools/icon/make_icon.py`: draws the icon, the same Shuffle as in the app

The libraries come from Google and Maven Central, at the same versions as the original APK.

## Build

You need JDK 17 or newer and the Android SDK (platform 36). Android Studio has both.

- Debug: `gradlew assembleDebug`. Installs next to the release app.
- Release on Windows: `powershell -ExecutionPolicy Bypass -File build-release.ps1`. Puts the signed APK in `dist`.
- Release elsewhere: `./gradlew assembleRelease`

## Signing

The release key is not in this repo. To sign your own builds, make a PKCS12 key and add a `keystore.properties` file next to this README:

```
storeFile=/path/to/your-key.p12
storePassword=your password
keyAlias=your alias
```

Without that file the release APK comes out unsigned.

Android only installs an update over an app signed with the same key. To go from a downloaded uPod to your own build or back, uninstall the other one first.
