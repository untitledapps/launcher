# Contributing

Issues and pull requests are welcome. The app speaks several languages (see [Translations](#translations)),
but English is its primary language: write issues, pull requests, code comments and new app texts
in English first, short and plain. The other languages follow from the English text.

## Building

You need JDK 21 or later and the Android SDK (Android Studio installs both). The code shared by the
Untitled apps is in [Untitled Kit](https://github.com/untitledapps/kit), a submodule in `kit/`: clone
the launcher with it.

```sh
git clone --recurse-submodules https://github.com/untitledapps/launcher.git
cd launcher
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`. Release builds run the unit tests first;
a failing test stops the build.

The unit tests include screen tests that compare each screen with a reference image in
`app/src/test/screenshots`. Those images are drawn on Windows; on Linux or macOS fonts differ
slightly, so add `-Proborazzi.test.verify=false` to any command that runs the unit tests (the
screens are still opened, only the pixel comparison is skipped). After a change to a screen,
record its new images with `./gradlew testDebugUnitTest -Proborazzi.test.verify=false -Proborazzi.test.record=true`.

Without a signing key, release builds are signed with the debug key, which is fine for trying the
app. To sign with your own key, create one:

```sh
keytool -genkeypair -v -keystore untitled-release.jks -alias untitled -keyalg RSA -keysize 4096 -validity 10000
```

Keep it outside the repository, then add these lines to `~/.gradle/gradle.properties` (or set
environment variables with the same names):

```properties
UNTITLED_STORE_FILE=/path/to/untitled-release.jks
UNTITLED_STORE_PASSWORD=…
UNTITLED_KEY_ALIAS=untitled
UNTITLED_KEY_PASSWORD=…
```

Debug builds install as a separate app (`io.github.untitledapps.launcher.debug`), so you can try
them next to the launcher you use every day.

## How search works

Search runs on the phone, in [`search/`](app/src/main/java/app/untitledlauncher/search):

- **Text** lowers the case, drops accents and turns other scripts into Latin letters, so "é", "E"
  and "e" match.
- **Match** gives a score between 0 and 1, in three bands: whole words, prefixes and initials
  first, then letters spread through the name in order, then names one typo away.
- **Search** adds what you opened before: recent launches, launches at the same hour, and what you
  picked after typing the same first letters.

[`MatchTest`](app/src/test/java/app/untitledlauncher/search/MatchTest.kt) pins the order results
come in. When you change a score, add the case that made you change it.

## Pull requests

Before opening one, run:

```sh
./gradlew lintRelease testDebugUnitTest
```

and add a line to [CHANGELOG.md](CHANGELOG.md) under the next version.

The interface tests (`app/src/androidTest`) run on a phone or an emulator, with one device
connected:

```sh
./gradlew connectedDebugAndroidTest
```

They use the separate debug app, so the launcher you use every day is left alone. With several
devices connected, pick one with `ANDROID_SERIAL`.

## Startup profile

The `baselineprofile` module lists the code Android compiles ahead, at install, so the launcher
opens and searches smoothly from the first launch. The result is committed in
`app/src/release/generated/baselineProfiles/`. After big changes, regenerate it with an emulator or
a phone (Android 13 or later) connected:

```sh
./gradlew :app:generateReleaseBaselineProfile
```

## Translations

The app speaks English and French. Every text is in
[`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml); each language has
its own copy in `values-xx` (French: [`values-fr`](app/src/main/res/values-fr/strings.xml)).

To fix a translation, edit that language's file. To add a language:

1. Copy `values/strings.xml` to `values-xx/strings.xml` (`xx`: the language code, `pt-rBR` for
   Brazilian Portuguese) and translate the texts, not the `name`s.
2. Do the same in [Untitled Kit](https://github.com/untitledapps/kit): it holds the texts the
   Untitled apps share (colors, What's new, updates…).
3. Add the code to `localeFilters` in [`app/build.gradle.kts`](app/build.gradle.kts).

Keep `%1$s` and `%d` as they are. The changelog (What's new) stays in English.
