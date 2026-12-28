package com.mangotini.plaintimer.domain

import kotlin.math.ceil

/**
 * Pure timer rules. No Android, clock or storage code lives here, so unit tests can
 * drive every phase change with a fake wall clock.
 */
object TimerEngine {

    fun durationMinutes(phase: Phase, settings: AppSettings): Int = when (phase) {
        Phase.FOCUS -> settings.focusMinutes
        Phase.SHORT_BREAK -> settings.shortBreakMinutes
        Phase.LONG_BREAK -> settings.longBreakMinutes
    }.coerceIn(AppSettings.MIN_MINUTES, AppSettings.MAX_MINUTES)

    fun durationMillis(phase: Phase, settings: AppSettings): Long =
        durationMinutes(phase, settings) * 60_000L

    /** A fresh cycle in Focus, not started. */
    fun initial(settings: AppSettings): TimerState {
        val safe = settings.sanitized()
        return TimerState(
            phase = Phase.FOCUS,
            status = TimerStatus.IDLE,
            remainingMillis = durationMillis(Phase.FOCUS, safe),
            endAtMillis = 0L,
            focusesInCycle = 0
        )
    }

    /** Starts an idle or paused timer from its remaining time. Running is unchanged. */
    fun start(state: TimerState, now: Long): TimerState {
        if (state.status == TimerStatus.RUNNING) return state
        val remaining = state.remainingMillis.coerceAtLeast(0L)
        if (remaining <= 0L) return state
        return state.copy(status = TimerStatus.RUNNING, endAtMillis = now + remaining)
    }

    /** Pauses a running timer and freezes the exact remaining time. */
    fun pause(state: TimerState, now: Long): TimerState {
        if (state.status != TimerStatus.RUNNING) return state
        val remaining = (state.endAtMillis - now).coerceAtLeast(0L)
        return state.copy(
            status = TimerStatus.PAUSED,
            remainingMillis = remaining,
            endAtMillis = 0L
        )
    }

    /** Stops and resets to a fresh Focus phase at the start of the cycle. */
    fun reset(settings: AppSettings): TimerState = initial(settings)

    /**
     * Settings changes never move a running or paused timer. An idle timer takes the
     * new length for its current phase, and the cycle count is kept in range.
     */
    fun applySettings(state: TimerState, settings: AppSettings): TimerState {
        val safe = settings.sanitized()
        if (state.status != TimerStatus.IDLE) return state
        return state.copy(
            remainingMillis = durationMillis(state.phase, safe),
            endAtMillis = 0L,
            focusesInCycle = state.focusesInCycle.coerceIn(0, safe.longBreakAfter)
        )
    }

    /**
     * Moves to the next phase without saving a focus session. A skipped Focus does not
     * fill a cycle dot. If Auto-start is on, the next phase starts now.
     */
    fun skip(state: TimerState, now: Long, settings: AppSettings): TimerState {
        val safe = settings.sanitized()
        val cycle = state.focusesInCycle.coerceIn(0, safe.longBreakAfter)
        val (nextPhase, nextCycle) = when (state.phase) {
            Phase.FOCUS -> Phase.SHORT_BREAK to cycle
            Phase.SHORT_BREAK -> Phase.FOCUS to cycle
            Phase.LONG_BREAK -> Phase.FOCUS to 0
        }
        val idle = TimerState(
            phase = nextPhase,
            status = TimerStatus.IDLE,
            remainingMillis = durationMillis(nextPhase, safe),
            endAtMillis = 0L,
            focusesInCycle = nextCycle
        )
        return if (safe.autoStart) start(idle, now) else idle
    }

    /**
     * Handles a clock tick. When the wall-clock end time is reached, the phase finishes.
     * A finished Focus saves the session at its scheduled end time, then a short or long
     * break follows. Auto-start starts the next phase from [now], not in the past.
     */
    fun tick(state: TimerState, now: Long, settings: AppSettings): TimerTransition {
        if (state.status != TimerStatus.RUNNING) return TimerTransition(state, null)
        if (state.endAtMillis <= 0L || now < state.endAtMillis) return TimerTransition(state, null)
        return finishCurrent(state, now, settings)
    }

    /** Completes the current running phase exactly once and moves to the next phase. */
    fun finishCurrent(state: TimerState, now: Long, settings: AppSettings): TimerTransition {
        if (state.status != TimerStatus.RUNNING) return TimerTransition(state, null)
        val safe = settings.sanitized()
        val finished = FinishedPhase(
            phase = state.phase,
            endedAtMillis = if (state.endAtMillis > 0L) state.endAtMillis else now,
            durationMinutes = durationMinutes(state.phase, safe)
        )
        val cycle = state.focusesInCycle.coerceIn(0, safe.longBreakAfter)
        val (nextPhase, nextCycle) = when (state.phase) {
            Phase.FOCUS -> {
                val done = (cycle + 1).coerceAtMost(safe.longBreakAfter)
                if (done >= safe.longBreakAfter) Phase.LONG_BREAK to done
                else Phase.SHORT_BREAK to done
            }
            Phase.SHORT_BREAK -> Phase.FOCUS to cycle
            Phase.LONG_BREAK -> Phase.FOCUS to 0
        }
        val idle = TimerState(
            phase = nextPhase,
            status = TimerStatus.IDLE,
            remainingMillis = durationMillis(nextPhase, safe),
            endAtMillis = 0L,
            focusesInCycle = nextCycle
        )
        val next = if (safe.autoStart) start(idle, now) else idle
        return TimerTransition(state = next, finished = finished)
    }

    /** The remaining time to show for [state] at wall-clock time [now]. */
    fun remainingAt(state: TimerState, now: Long): Long =
        if (state.status == TimerStatus.RUNNING) {
            (state.endAtMillis - now).coerceAtLeast(0L)
        } else {
            state.remainingMillis.coerceAtLeast(0L)
        }

    /** Formats milliseconds as mm:ss. Part seconds round up, so a fresh timer shows 25:00. */
    fun formatTime(millis: Long): String {
        val totalSeconds = if (millis <= 0L) 0L else (millis + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(minutes, seconds)
    }
}
