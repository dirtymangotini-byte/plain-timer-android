package com.mangotini.plaintimer.domain

/** The three phases of a focus cycle. */
enum class Phase(val label: String) {
    FOCUS("Focus"),
    SHORT_BREAK("Short break"),
    LONG_BREAK("Long break")
}

enum class TimerStatus { IDLE, PAUSED, RUNNING }

enum class SoundChoice(val label: String) {
    OFF("Off"),
    CHIME("Chime"),
    BELL("Bell")
}

enum class VibrationChoice(val label: String) {
    OFF("Off"),
    LIGHT("Light"),
    STRONG("Strong")
}

/**
 * The whole saved timer. While RUNNING, [endAtMillis] is the wall-clock time when the
 * phase ends. remainingMillis is the last known remainder for IDLE and PAUSED.
 */
data class TimerState(
    val phase: Phase = Phase.FOCUS,
    val status: TimerStatus = TimerStatus.IDLE,
    val remainingMillis: Long = 25 * 60_000L,
    val endAtMillis: Long = 0L,
    val focusesInCycle: Int = 0
)

/** Pomodoro settings. Each length is editable from 1 to 180 minutes. */
data class AppSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val longBreakAfter: Int = 4,
    val autoStart: Boolean = false,
    val sound: SoundChoice = SoundChoice.CHIME,
    val vibration: VibrationChoice = VibrationChoice.LIGHT,
    val keepScreenOn: Boolean = false
) {
    /** Keeps every numeric value inside the ranges the settings screen offers. */
    fun sanitized(): AppSettings = copy(
        focusMinutes = focusMinutes.coerceIn(MIN_MINUTES, MAX_MINUTES),
        shortBreakMinutes = shortBreakMinutes.coerceIn(MIN_MINUTES, MAX_MINUTES),
        longBreakMinutes = longBreakMinutes.coerceIn(MIN_MINUTES, MAX_MINUTES),
        longBreakAfter = longBreakAfter.coerceIn(MIN_LONG_BREAK_AFTER, MAX_LONG_BREAK_AFTER)
    )

    companion object {
        const val MIN_MINUTES = 1
        const val MAX_MINUTES = 180
        const val MIN_LONG_BREAK_AFTER = 1
        const val MAX_LONG_BREAK_AFTER = 12
    }
}

/** One finished focus session. Breaks are not saved. */
data class FocusSession(
    val id: Long = 0L,
    val endedAtMillis: Long,
    val durationMinutes: Int
)

/** A phase that reached its end time. It is saved in History only when it is Focus. */
data class FinishedPhase(
    val phase: Phase,
    val endedAtMillis: Long,
    val durationMinutes: Int
)

data class TimerTransition(
    val state: TimerState,
    val finished: FinishedPhase? = null
)

data class HistoryTotals(
    val todayCount: Int,
    val todayMinutes: Int,
    val weekCount: Int,
    val weekMinutes: Int
)
