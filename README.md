# Crossfitter

An app for iPhone, Apple Watch, Android and Wear OS, for tracking CrossFit PRs and benchmark results, and for turning your gym's daily workout into the weights you should actually put on the bar.

<p>
  <img src="docs/screenshots/workout.png" width="240" alt="Today's workout on iPhone, with the user's group highlighted and their 3RM front squat below it">
  <img src="docs/screenshots/lift.png" width="240" alt="Front squat history on iPhone, with a progress chart">
  <img src="docs/screenshots/benchmarks.png" width="240" alt="List of benchmark workouts with best results on iPhone">
</p>
<p>
  <img src="docs/screenshots/watch-workout.png" width="180" alt="Today's workout on Apple Watch">
  <img src="docs/screenshots/watch-lifts.png" width="180" alt="List of lifts with one rep maxes on Apple Watch">
</p>

On Android and Wear OS:

<p>
  <img src="docs/screenshots/android-workout.png" width="240" alt="Today's workout on Android, with the user's group highlighted and their 3RM front squat below it">
  <img src="docs/screenshots/android-lift.png" width="240" alt="Front squat history on Android, with a progress chart">
  <img src="docs/screenshots/android-benchmarks.png" width="240" alt="List of benchmark workouts with best results on Android, in dark mode">
</p>
<p>
  <img src="docs/screenshots/wear-workout.png" width="180" alt="Today's workout on Wear OS">
  <img src="docs/screenshots/wear-lift.png" width="180" alt="Back squat rep maxes on Wear OS">
</p>

The screenshots use made-up data.

## Features

- **Lifts:** 1, 2, 3, 5, 8 and 10 rep maxes with dates, history and progress charts.
- **Benchmarks:** results for the Girls, Heroes, Open workouts and other classics, scored by time, rounds or reps.
- **Daily workout from Arbox:** the next week and the past 30 days, split into strength, skill, metcon and other sections.
- **Weights in kilos:** "80% of 5RM" becomes a weight based on your PRs. For sets such as 5 x 3, it shows your 3RM.
- **Your group:** set when you started CrossFit, and the app highlights the lines written for your experience.
- **Reminders:** a notification when you were signed up for a class whose workout tested a rep max or benchmark, and you haven't logged it.
- **Watch:** see the workout and your PRs, and log results from your wrist.
- **Import:** paste an existing PR note to load your history.
- **Your data in a file:** keep a JSON copy in iCloud Drive, Google Drive or on the phone, and restore from it. The iPhone and Android apps use the same format.

## Requirements

For iPhone and Apple Watch:

- Xcode 26 or later
- iOS 18 and watchOS 11 or later
- An Apple Developer account, to run it on your own devices

For Android and Wear OS:

- JDK 21 and the Android SDK, or a current Android Studio
- Android 8 and Wear OS 3 or later

## Getting started

### iPhone and Apple Watch

1. Open `Crossfitter.xcodeproj`.
2. For both the `Crossfitter` and `CrossfitterWatch` targets, choose your team under **Signing & Capabilities** and change the bundle identifier. The watch app's identifier must start with the iPhone app's, and its `WKCompanionAppBundleIdentifier` must match it.
3. Choose the `Crossfitter` scheme and your iPhone, then press **Run**.
4. If the watch app doesn't install by itself, install it from the **Watch** app on your iPhone.

Run the tests with:

```bash
swift test --package-path Core
```

### Android and Wear OS

Open the `android` folder in Android Studio and run `app` on a phone or `wear` on a watch, or build from the command line:

```bash
cd android
./gradlew :app:assembleDebug :wear:assembleDebug
./gradlew :core:test
```

The phone and watch apps only sync when they are signed with the same key.

Release builds are signed when `~/.gradle/gradle.properties` sets `crossfitterKeystore` (the path to a keystore with a key named `crossfitter`) and `crossfitterKeystorePassword`.

## Project layout

| Folder | Contents |
| --- | --- |
| `Core` | Swift package with the models, workout parsing, note import and Arbox client, plus the tests |
| `Phone` | The iPhone app |
| `Watch` | The Apple Watch app |
| `Config` | The iPhone app's extra `Info.plist` keys |
| `android/core` | Kotlin version of `Core`, with the same tests |
| `android/app` | The Android phone app |
| `android/wear` | The Wear OS app |

## Arbox and privacy

This project is not affiliated with Arbox. Arbox has no public API for gym members, so the app uses the same private service as the members' app. It may stop working at any time, and you should check that using it is acceptable to you and your gym.

Your email and password are sent only to Arbox. The password is never stored; the session tokens are kept in the iPhone's Keychain, or encrypted with a key from the Android Keystore. There is no other server: your results stay on your devices, plus the file you choose to create.

## License

[MIT](LICENSE)
