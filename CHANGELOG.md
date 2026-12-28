# Plain Timer changelog

## 1.0.0 — current

First release of Plain Timer. A focus timer that is just a timer.

- Focus, short break and long break phases with a large `mm:ss` countdown and cycle dots.
- Start, Pause, Stop and reset, and Skip. Auto-start the next phase is off by default.
- Pomodoro lengths from 1 to 180 minutes: focus 25, short break 5, long break 15, long break after 4 focus sessions.
- A foreground service with a wall-clock end time keeps the timer running with the screen off and the phone locked. The finished notification plays the chosen chime or bell and can vibrate.
- The running timer is saved on the phone. It is restored after process death and reboot, with the remaining time still correct.
- History lists finished focus sessions with date, time and length, plus totals for today and this week.
- Calm Material 3 design. No account, ads, streaks, share prompts, analytics, AI or server of ours. Data stays on the phone.
- JSON backup export from Settings. Sound, vibration and keep-screen-on choices.
- About with a daily GitHub update check, APK signature check and Android installer hand-off. What's new reads this changelog offline.
- Android 8.0 (API 26) and newer. Tested by unit tests and an API 36 emulator journey.
