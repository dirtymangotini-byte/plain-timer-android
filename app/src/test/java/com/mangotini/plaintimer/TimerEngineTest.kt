package com.mangotini.plaintimer

import com.mangotini.plaintimer.domain.AppSettings
import com.mangotini.plaintimer.domain.Phase
import com.mangotini.plaintimer.domain.TimerEngine
import com.mangotini.plaintimer.domain.TimerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {

    private val settings = AppSettings()
    private val minute = 60_000L

    @Test
    fun initial_isFreshFocusAt25Minutes() {
        val state = TimerEngine.initial(settings)
        assertEquals(Phase.FOCUS, state.phase)
        assertEquals(TimerStatus.IDLE, state.status)
        assertEquals(25 * minute, state.remainingMillis)
        assertEquals(0L, state.endAtMillis)
        assertEquals(0, state.focusesInCycle)
        assertEquals("25:00", TimerEngine.formatTime(state.remainingMillis))
    }

    @Test
    fun start_usesWallClockEndTime_andPauseFreezesTheRemainder() {
        val startAt = 1_000_000L
        val running = TimerEngine.start(TimerEngine.initial(settings), startAt)
        assertEquals(TimerStatus.RUNNING, running.status)
        assertEquals(startAt + 25 * minute, running.endAtMillis)
        assertEquals(25 * minute - 61_000L, TimerEngine.remainingAt(running, startAt + 61_000L))

        val paused = TimerEngine.pause(running, startAt + 61_000L)
        assertEquals(TimerStatus.PAUSED, paused.status)
        assertEquals(25 * minute - 61_000L, paused.remainingMillis)
        assertEquals(0L, paused.endAtMillis)

        // A paused timer never finishes, even when the old end time passes.
        val tick = TimerEngine.tick(paused, startAt + 60 * minute, settings)
        assertNull(tick.finished)
        assertEquals(paused, tick.state)

        // Resuming counts from the new start time, not from the old end time.
        val resumed = TimerEngine.start(paused, startAt + 100 * minute)
        assertEquals(startAt + 100 * minute + paused.remainingMillis, resumed.endAtMillis)
    }

    @Test
    fun reset_returnsToFreshFocus() {
        val running = TimerEngine.start(
            TimerEngine.initial(settings).copy(phase = Phase.SHORT_BREAK, focusesInCycle = 2),
            10_000L
        )
        val reset = TimerEngine.reset(settings)
        assertEquals(Phase.FOCUS, reset.phase)
        assertEquals(TimerStatus.IDLE, reset.status)
        assertEquals(25 * minute, reset.remainingMillis)
        assertEquals(0, reset.focusesInCycle)
        assertEquals(TimerStatus.RUNNING, running.status)
    }

    @Test
    fun focusCompletion_finishesAtScheduledEnd_andStartsShortBreakOnlyWhenAutoStartIsOff() {
        val startAt = 5_000L
        val running = TimerEngine.start(TimerEngine.initial(settings), startAt)
        val endAt = startAt + 25 * minute
        var tick = TimerEngine.tick(running, endAt - 1L, settings)
        assertNull(tick.finished)
        assertEquals(TimerStatus.RUNNING, tick.state.status)

        tick = TimerEngine.tick(running, endAt + 30_000L, settings)
        val finished = assertNotNull(tick.finished).let { tick.finished!! }
        assertEquals(Phase.FOCUS, finished.phase)
        assertEquals(endAt, finished.endedAtMillis)
        assertEquals(25, finished.durationMinutes)

        assertEquals(Phase.SHORT_BREAK, tick.state.phase)
        assertEquals(TimerStatus.IDLE, tick.state.status)
        assertEquals(5 * minute, tick.state.remainingMillis)
        assertEquals(1, tick.state.focusesInCycle)

        // A second tick cannot finish the same Focus again.
        val again = TimerEngine.tick(tick.state, endAt + 31_000L, settings)
        assertNull(again.finished)
        assertEquals(tick.state, again.state)
    }

    @Test
    fun fourFocusSessions_thenLongBreak_thenCycleResets() {
        var state = TimerEngine.start(TimerEngine.initial(settings), 0L)
        var now = 25 * minute
        repeat(4) { index ->
            assertEquals(Phase.FOCUS, state.phase)
            var tick = TimerEngine.tick(state, now, settings)
            assertNotNull(tick.finished)
            assertEquals(Phase.FOCUS, tick.finished!!.phase)
            state = tick.state
            assertEquals(index + 1, state.focusesInCycle)
            if (index < 3) {
                assertEquals(Phase.SHORT_BREAK, state.phase)
                assertEquals(TimerStatus.IDLE, state.status)
                state = TimerEngine.start(state, now)
                now += 5 * minute
                tick = TimerEngine.tick(state, now, settings)
                assertNotNull(tick.finished)
                assertEquals(Phase.SHORT_BREAK, tick.finished!!.phase)
                assertEquals(5, tick.finished!!.durationMinutes)
                state = tick.state
                assertEquals(Phase.FOCUS, state.phase)
                assertEquals(index + 1, state.focusesInCycle)
                state = TimerEngine.start(state, now)
                now += 25 * minute
            } else {
                assertEquals(Phase.LONG_BREAK, state.phase)
                assertEquals(TimerStatus.IDLE, state.status)
                assertEquals(4, state.focusesInCycle)
                assertEquals(15 * minute, state.remainingMillis)
            }
        }

        val longBreak = TimerEngine.start(state, now)
        val done = TimerEngine.tick(longBreak, now + 15 * minute, settings)
        assertNotNull(done.finished)
        assertEquals(Phase.LONG_BREAK, done.finished!!.phase)
        assertEquals(15, done.finished!!.durationMinutes)
        assertEquals(Phase.FOCUS, done.state.phase)
        assertEquals(TimerStatus.IDLE, done.state.status)
        assertEquals(0, done.state.focusesInCycle)
    }

    @Test
    fun autoStart_startsTheNextPhaseAtNow_notInThePast() {
        val auto = AppSettings(autoStart = true)
        val running = TimerEngine.start(TimerEngine.initial(auto), 1_000L)
        val late = 1_000L + 25 * minute + 7 * minute // phone was off for a while
        val tick = TimerEngine.tick(running, late, auto)
        assertNotNull(tick.finished)
        assertEquals(1_000L + 25 * minute, tick.finished!!.endedAtMillis)
        assertEquals(Phase.SHORT_BREAK, tick.state.phase)
        assertEquals(TimerStatus.RUNNING, tick.state.status)
        assertEquals(late + 5 * minute, tick.state.endAtMillis)
        assertEquals(5 * minute, TimerEngine.remainingAt(tick.state, late))
    }

    @Test
    fun skip_movesOnWithoutCountingAFocus() {
        val runningFocus = TimerEngine.start(TimerEngine.initial(settings), 0L)
        val toBreak = TimerEngine.skip(runningFocus, 10_000L, settings)
        assertEquals(Phase.SHORT_BREAK, toBreak.phase)
        assertEquals(TimerStatus.IDLE, toBreak.status)
        assertEquals(0, toBreak.focusesInCycle)
        assertEquals(5 * minute, toBreak.remainingMillis)

        val toFocus = TimerEngine.skip(toBreak, 20_000L, settings)
        assertEquals(Phase.FOCUS, toFocus.phase)
        assertEquals(0, toFocus.focusesInCycle)
        assertEquals(25 * minute, toFocus.remainingMillis)
    }

    @Test
    fun skip_longBreak_resetsCycle_andAutoStartHonoursSetting() {
        val atLongBreak = TimerEngine.initial(settings).copy(
            phase = Phase.LONG_BREAK,
            remainingMillis = 15 * minute,
            focusesInCycle = 4
        )
        val skipped = TimerEngine.skip(atLongBreak, 50_000L, AppSettings(autoStart = true))
        assertEquals(Phase.FOCUS, skipped.phase)
        assertEquals(0, skipped.focusesInCycle)
        assertEquals(TimerStatus.RUNNING, skipped.status)
        assertEquals(50_000L + 25 * minute, skipped.endAtMillis)

        val noAuto = TimerEngine.skip(atLongBreak, 50_000L, settings)
        assertEquals(TimerStatus.IDLE, noAuto.status)
        assertEquals(0, noAuto.focusesInCycle)
    }

    @Test
    fun settingsChanges_onlyMoveAnIdleTimer() {
        val idle = TimerEngine.initial(settings).copy(phase = Phase.SHORT_BREAK, remainingMillis = 5 * minute)
        val changed = TimerEngine.applySettings(idle, AppSettings(shortBreakMinutes = 8, longBreakAfter = 3))
        assertEquals(8 * minute, changed.remainingMillis)
        assertEquals(TimerStatus.IDLE, changed.status)

        val paused = idle.copy(status = TimerStatus.PAUSED, remainingMillis = 123_456L)
        val pausedAfter = TimerEngine.applySettings(paused, AppSettings(shortBreakMinutes = 8))
        assertEquals(paused, pausedAfter)

        val running = TimerEngine.start(idle, 1_000L)
        val runningAfter = TimerEngine.applySettings(running, AppSettings(shortBreakMinutes = 8))
        assertEquals(running, runningAfter)

        val clampedCycle = TimerEngine.applySettings(
            TimerEngine.initial(settings).copy(focusesInCycle = 4),
            AppSettings(longBreakAfter = 2)
        )
        assertEquals(2, clampedCycle.focusesInCycle)
    }

    @Test
    fun settings_areClampedToSafeRanges() {
        val wild = AppSettings(
            focusMinutes = 0,
            shortBreakMinutes = 500,
            longBreakMinutes = -3,
            longBreakAfter = 100
        ).sanitized()
        assertEquals(1, wild.focusMinutes)
        assertEquals(180, wild.shortBreakMinutes)
        assertEquals(1, wild.longBreakMinutes)
        assertEquals(12, wild.longBreakAfter)

        val high = TimerEngine.initial(AppSettings(focusMinutes = 999))
        assertEquals(180 * minute, high.remainingMillis)
        assertEquals("180:00", TimerEngine.formatTime(high.remainingMillis))
    }

    @Test
    fun rebootRecovery_keepsTheRemainingTime_andClosesALateFocusAtItsScheduledEnd() {
        val saved = TimerEngine.start(TimerEngine.initial(settings), 1_000_000L)
        val endAt = 1_000_000L + 25 * minute

        // Phone comes back before the end: the remaining time is still right.
        val earlyNow = 1_000_000L + 10 * minute
        assertEquals(15 * minute, TimerEngine.remainingAt(saved, earlyNow))
        val earlyTick = TimerEngine.tick(saved, earlyNow, settings)
        assertNull(earlyTick.finished)
        assertEquals(saved, earlyTick.state)

        // Phone comes back long after the end: the session is dated at the scheduled end.
        val lateNow = endAt + 3 * 60 * minute
        val lateTick = TimerEngine.tick(saved, lateNow, settings)
        assertNotNull(lateTick.finished)
        assertEquals(endAt, lateTick.finished!!.endedAtMillis)
        assertEquals(25, lateTick.finished!!.durationMinutes)
        assertEquals(Phase.SHORT_BREAK, lateTick.state.phase)
        assertEquals(TimerStatus.IDLE, lateTick.state.status)
    }

    @Test
    fun formatTime_roundsPartSecondsUp() {
        assertEquals("00:00", TimerEngine.formatTime(0L))
        assertEquals("00:00", TimerEngine.formatTime(-5L))
        assertEquals("00:01", TimerEngine.formatTime(1L))
        assertEquals("00:01", TimerEngine.formatTime(999L))
        assertEquals("00:01", TimerEngine.formatTime(1_000L))
        assertEquals("01:00", TimerEngine.formatTime(59_999L))
        assertEquals("01:00", TimerEngine.formatTime(60_000L))
        assertEquals("01:01", TimerEngine.formatTime(60_001L))
        assertEquals("25:00", TimerEngine.formatTime(25 * minute))
        assertEquals("180:00", TimerEngine.formatTime(180 * minute))
    }

    @Test
    fun focusAfterLongBreak_followsAShortBreakNotAnotherLongBreak() {
        val atLongBreakDone = TimerEngine.initial(settings).copy(
            phase = Phase.LONG_BREAK,
            status = TimerStatus.RUNNING,
            endAtMillis = 5_000L,
            remainingMillis = 0L,
            focusesInCycle = 4
        )
        val finished = TimerEngine.tick(atLongBreakDone, 6_000L, settings)
        assertEquals(Phase.FOCUS, finished.state.phase)
        assertEquals(0, finished.state.focusesInCycle)

        val firstNewFocus = TimerEngine.finishCurrent(
            finished.state.copy(status = TimerStatus.RUNNING, endAtMillis = 20_000L),
            21_000L,
            settings
        )
        assertEquals(Phase.SHORT_BREAK, firstNewFocus.state.phase)
        assertEquals(1, firstNewFocus.state.focusesInCycle)
        assertFalse(firstNewFocus.finished == null)
        assertTrue(firstNewFocus.finished!!.durationMinutes == 25)
    }
}
