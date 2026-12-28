# Plain Timer for Android

A focus timer that is just a timer. Plain Timer has Focus, Short break and Long break, a large countdown, cycle dots and simple history. It has no account, ads, streaks, share prompts, analytics, AI or server of ours. Your timer, settings and history stay on your phone.

This is **version 1.0.0 (build 1)**, app ID `com.mangotini.plaintimer`.

- Repo: <https://github.com/dirtymangotini-byte/plain-timer-android>
- Release (`v1.0.0`): <https://github.com/dirtymangotini-byte/plain-timer-android/releases/tag/v1.0.0>
- Catch-up page for older installs (`android-latest`): <https://github.com/dirtymangotini-byte/plain-timer-android/releases/tag/android-latest>
- APK name: `plain-timer-1.0.0-debug.apk` (`versionName 1.0.0`, `versionCode 1`)
- Changelog: [CHANGELOG.md](CHANGELOG.md). The same file is bundled into the app for **Settings → What's new**.

## What it does

- **Timer:** a big `mm:ss` countdown, the current phase, cycle dots, Start/Resume and Pause, Stop & reset, and Skip. Four focus sessions normally lead to a long break.
- **Defaults:** Focus 25 minutes, short break 5, long break 15, long break after 4 focus sessions. Auto-start the next phase is off. Sound is Chime, vibration is Light, and keep screen on is off.
- **Settings:** each timer length is editable from 1 to 180 minutes. Long break after is 1 to 12 focus sessions. Sound choices are Off, Chime (the phone's notification sound) and Bell (the phone's alarm sound). Vibration choices are Off, Light and Strong. Keep screen on while running is a switch.
- **History:** a local list of finished focus sessions with date, time and length, plus totals for today and this week (weeks start on Monday). Breaks, skipped phases and reset phases are not saved. There are no scores or advice.
- **What's new:** reads the bundled changelog offline and marks the installed version.
- **Backup:** Settings → Export backup saves settings and focus history as plain JSON through Android's file picker. Nothing is uploaded. There is no restore in 1.0.0.
- **Update check:** About & updates checks the repository's GitHub Releases. It compares the release build number with the installed `versionCode`, shows the release notes, downloads the APK, checks its package, version and signing key, and opens Android's installer. Nothing installs without your tap.
- **No home screen widget** in 1.0.0.

## How it ends on time with the screen off

Plain Timer uses a **foreground service** with an ongoing countdown notification, not `AlarmManager`.

- Exact alarms need a special permission. Inexact alarms can run late, so they cannot meet the on-time rule. WorkManager is not exact either.
- The saved timer holds a **wall-clock end time**. The countdown is always "end time minus now", not a count of ticks.
- While a timer is RUNNING, a foreground service holds a partial wake lock so the processor can finish on time with the screen off and the phone locked. The wake lock is released on pause, reset and finish.
- The foreground service is type `specialUse`, with the manifest description "Countdown timer that must finish on time and signal the user while the screen is off."
- At zero, the service posts a finished notification on a channel for the chosen sound and uses the chosen vibration. Chime uses the phone's notification sound; Bell uses the phone's alarm sound. Each sound has its own channel so a change in Settings applies at once.
- Auto-start is off by default. When on, the next phase starts from the moment the previous phase finishes, not from a time in the past.

### Process death and reboot

Timer state, including the wall-clock end time and cycle position, is saved in DataStore on every button press and phase change. It is not written every second.

- If Android restarts the service after process death, it reads the saved timer and continues.
- After a reboot, a boot receiver restores the timer. A live phase continues with the right remaining time. If the phase ended while the phone was off, it is closed and a finished Focus is saved at its scheduled end time, then signalled. The next phase starts fresh only when Auto-start is on.
- If the app was force-stopped, Android stops its service and receivers until the app is opened again. Opening Plain Timer compares the saved end time with the clock and closes or resumes the timer correctly.

The S23 Ultra test must confirm real Samsung sleep behaviour with the screen off and locked, because an emulator cannot prove it.

## Permissions and privacy

- `POST_NOTIFICATIONS`: asked in the app on Android 13 and newer with one plain sentence on the Timer screen. Used for the running and finished notifications.
- `VIBRATE`: used for the chosen finish vibration. No runtime prompt.
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`: let the running timer use an ongoing notification. Install-time permissions.
- `WAKE_LOCK`: keeps the processor awake only while a timer runs. Install-time permission.
- `RECEIVE_BOOT_COMPLETED`: restores the saved timer after a reboot. Install-time permission.
- `INTERNET`, `REQUEST_INSTALL_PACKAGES`: used only by the update check and APK installer hand-off. No timer or history data is sent.
- No exact-alarm, overlay, battery-optimisation, storage, location, contacts or health permission.
- Android Auto Backup and device-to-device transfer are off. The only network use is the update check and APK download from GitHub.
- The local Room database is not encrypted at rest. It relies on the phone's storage protection and screen lock.

## Install on the phone

The target phone is Mango's Samsung Galaxy S23 Ultra (SM-S918B) on Android 17. The app supports Android 8.0 (API 26) and newer.

1. On the phone, open <https://github.com/dirtymangotini-byte/plain-timer-android/releases/tag/v1.0.0>.
2. Download `plain-timer-1.0.0-debug.apk`.
3. Open the file. If Android asks, allow installs from your browser or Files app, then confirm.
4. Open **Plain Timer**. Allow notifications when the Timer screen asks, so finish alerts show while the app is closed.

With USB debugging, `adb install -r plain-timer-1.0.0-debug.apk` does the same thing.

### Check on the real phone

1. Open Plain Timer. It shows Focus, `25:00`, four cycle dots and Start. The notification card has one sentence and an **Allow notifications** button. Allow it.
2. Open Settings, set Focus to 3 minutes, and save. On the Timer tab, tap **Start**. Turn the screen off and lock the phone. Wait for the end.
3. The finished notification must arrive on time with the chosen sound and vibration, and the screen stays locked. Unlock and open the app: Focus is finished, the next phase is Short break, and History has the session at its end time.
4. Start another 3-minute Focus, lock the phone, and wait past the end. Do not open the app. The alert must still arrive on time.
5. Start a 3-minute Focus, then restart the phone while it runs. After boot, the timer notification must return with the right remaining time, or the finished alert must show if the time passed during the restart.
6. Start a 3-minute Focus, lock the phone, and wait for 1 minute. In the ongoing notification tap **Pause**, then **Stop & reset**. The notification must go away and the timer must be at Focus `25:00` (or your saved Focus length).
7. Set Focus to 3, short break to 2, long break to 4, long break after to 2. Run focus and break through a full cycle. Cycle dots must fill for each completed Focus, a long break must follow the second Focus, and the dots must reset after the long break.
8. Check History totals for today and this week, and export a JSON backup from Settings. Open the file and check it has your settings and sessions.
9. Tap **Skip** on Focus: History must not get a new row, and the dot for that Focus must stay empty.
10. About & updates: tap **Check for updates** when a newer release exists. The app must show its notes. **Download update** then **Install update** must open Android's installer after the signing check. Allow installs from Plain Timer if Android asks.

If Samsung puts Plain Timer to sleep, Android can stop background work. Check **Settings → Battery → Background usage limits** and make sure Plain Timer is not in **Sleeping apps** or **Deep sleeping apps**. The app does not ask for a battery-optimisation exemption.

## In-app updates and releases

- Every version has its own GitHub release tagged `v<version>` with one asset named `plain-timer-<version>-debug.apk`. An existing tag is never changed or overwritten. To publish a fix, bump `versionName` and `versionCode`.
- Each release body starts with `Version <version> · build <versionCode>`, for example `Version 1.0.0 · build 1`. The app reads the newest versioned release and compares its version name, then its build number, with the installed app.
- `android-latest` always points at the newest APK for old installs and holds one APK asset.
- The update check runs at most once a day at app start and stays quiet on network errors. About & updates runs it on demand.
- **Update** downloads the APK into the app cache. Before opening Android's installer, the app checks package name, version code and signing certificate against the installed app. Nothing installs silently.
- Builds are signed with a fixed debug key committed at `app/plain-timer-debug.keystore` (alias `androiddebugkey`, store and key password `android`). It is a public debug key for sideloaded builds, not a Play Store or production secret. The same key for every build lets each APK install over the last one and lets the updater's signature check pass.

## Build and test

Requirements: JDK 17 and an Android SDK with `compileSdk 36` and build-tools. The repo uses Gradle 8.11.1 and has no wrapper; CI installs Gradle with `gradle/actions/setup-gradle`.

```shell
gradle testDebugUnitTest             # JVM unit tests
gradle lintDebug                     # Android lint
gradle assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
gradle connectedDebugAndroidTest     # emulator UI test, needs a running API 36 emulator
```

The GitHub Actions workflow (`.github/workflows/android.yml`) runs on every push and pull request to `main`:

1. **build:** unit tests, Android lint and debug APK build.
2. **emulator:** boots an API 36 emulator, installs the built APK, and runs the Compose journey `PlainTimerJourneyTest` with AndroidX Test Orchestrator, so the test starts with clean app data.
3. **publish:** only on a push to `main`, after both jobs pass. It creates `v<version>` if that tag does not exist, with one APK asset, then creates or updates `android-latest` with the same APK and removes older APK assets so it keeps one APK. If the version tag already exists, publishing is skipped.

### What the tests cover

- **Timer rules (JVM, fake wall clock):** fresh state, start/pause, cycle of four Focus sessions and a long break, auto-start on and off, skip, reset, settings changes on idle/paused/running timers, range clamping, late completion at the scheduled end time, process-death and reboot recovery, time formatting.
- **History totals (JVM):** today, Monday-based week, time zones, future sessions ignored, empty history, plain duration text.
- **Backup (JVM):** settings and sessions in JSON, newest first, no internal database IDs.
- **Changelog (JVM):** the repo `CHANGELOG.md` parses with 1.0.0 first and marked current.
- **Update check (JVM):** release JSON parsing, `android-latest` ignored when a versioned release exists, version/build comparison, APK and tag names, notes cleanup.
- **Emulator UI journey:** Start, countdown movement, Pause holds the time, Stop & reset, Skip focus → short break → focus, History totals and a row from a real Room insert, settings change from 25 to 1 minute, What's new with 1.0.0 marked **This version**, and About showing version 1.0.0 build 1. It does not tap Check for updates, so CI never depends on the live release state.
- The real finish-with-screen-off path cannot be proven by the emulator test. It is checked on the S23 Ultra using the steps above. Foreground-service notification and boot handling are Android framework calls around the tested timer rules.

## Project map

- `CHANGELOG.md` — single source for the repo changelog and the bundled What's new screen.
- `app/src/main/java/com/mangotini/plaintimer/domain/` — pure models, timer rules (`TimerEngine`), history totals, backup JSON and changelog parser.
- `app/src/main/java/com/mangotini/plaintimer/data/` — DataStore timer/settings store and Room entity, DAO, database and history repository.
- `app/src/main/java/com/mangotini/plaintimer/timer/` — `TimerController`, foreground `TimerService`, completion notifier with channels and vibration, notification-action receiver and boot receiver.
- `app/src/main/java/com/mangotini/plaintimer/updates/` — GitHub release parsing, APK download, signature check and installer hand-off.
- `app/src/main/java/com/mangotini/plaintimer/ui/` — Compose screens: Timer, History, Settings, About & updates, What's new, and the update dialog.
- `app/src/main/java/com/mangotini/plaintimer/MainViewModel.kt` — timer actions, daily update check, backup export and update state.
- `app/src/test/` — JVM unit tests.
- `app/src/androidTest/` — emulator UI journey.

## Licence

Plain Timer is free software under the GNU General Public License v3.0. See [LICENSE](LICENSE).
