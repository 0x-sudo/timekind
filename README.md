# Timekind

An offline Android clock with Material 3 Expressive design. No accounts or analytics.

- **Clock** — local time, favorite cities, and time-zone comparison.
- **Alarm** — repeat on weekdays, skip one occurrence, and snooze.
- **Timer** — editable number rail, quick presets, and parallel countdowns.
- **Stopwatch** — record, undo, compare, and share laps.
- **Widgets** — Clock, Next alarm, and 1- or 5-minute Timer shortcuts.

## Build

Use JDK 27, Android SDK Platform 37.2, and Build Tools 37.0.0. Set `ANDROID_HOME` to your SDK directory.

```sh
./gradlew :app:assembleDebug
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

## Check

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
```

[Design and previews](docs/design.md) · [Release setup](docs/releasing.md) · [Icon and font credits](app/src/main/assets/licenses/)