package com.mangotini.plaintimer

import com.mangotini.plaintimer.domain.FocusSession
import com.mangotini.plaintimer.domain.HistoryCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class HistoryCalculatorTest {

    private val utc = ZoneId.of("UTC")

    private fun at(iso: String): Long = Instant.parse(iso).toEpochMilli()

    @Test
    fun totals_separateToday_andTheWeekStartingMonday() {
        // Wednesday 30 December 2026, 12:00 UTC.
        val now = at("2026-12-30T12:00:00Z")
        val sessions = listOf(
            FocusSession(endedAtMillis = at("2026-12-27T23:59:00Z"), durationMinutes = 50), // Sunday, last week
            FocusSession(endedAtMillis = at("2026-12-28T00:00:00Z"), durationMinutes = 25), // Monday, this week
            FocusSession(endedAtMillis = at("2026-12-29T15:00:00Z"), durationMinutes = 25), // Tuesday
            FocusSession(endedAtMillis = at("2026-12-30T08:00:00Z"), durationMinutes = 25), // today
            FocusSession(endedAtMillis = at("2026-12-30T09:30:00Z"), durationMinutes = 15), // today
            FocusSession(endedAtMillis = at("2026-12-31T08:00:00Z"), durationMinutes = 99)  // future, ignored
        )
        val totals = HistoryCalculator.totals(sessions, now, utc)
        assertEquals(2, totals.todayCount)
        assertEquals(40, totals.todayMinutes)
        assertEquals(4, totals.weekCount)
        assertEquals(90, totals.weekMinutes)
    }

    @Test
    fun mondayOnlyCountsMonday_andNotTheSundayBefore() {
        // Monday 28 December 2026, 09:00 UTC.
        val now = at("2026-12-28T09:00:00Z")
        val sessions = listOf(
            FocusSession(endedAtMillis = at("2026-12-27T22:00:00Z"), durationMinutes = 25),
            FocusSession(endedAtMillis = at("2026-12-28T00:01:00Z"), durationMinutes = 25)
        )
        val totals = HistoryCalculator.totals(sessions, now, utc)
        assertEquals(1, totals.todayCount)
        assertEquals(25, totals.todayMinutes)
        assertEquals(1, totals.weekCount)
        assertEquals(25, totals.weekMinutes)
    }

    @Test
    fun totals_useThePhoneTimeZone() {
        // 02:00 UTC on 30 December is 21:00 on 29 December in New York.
        val newYork = ZoneId.of("America/New_York")
        val now = at("2026-12-30T02:00:00Z")
        val sessions = listOf(
            FocusSession(endedAtMillis = at("2026-12-30T01:00:00Z"), durationMinutes = 25) // 29 Dec locally
        )
        val totals = HistoryCalculator.totals(sessions, now, newYork)
        assertEquals(1, totals.todayCount)
        assertEquals(25, totals.todayMinutes)
    }

    @Test
    fun emptyHistory_hasZeroTotals() {
        val totals = HistoryCalculator.totals(emptyList(), at("2026-12-30T12:00:00Z"), utc)
        assertEquals(0, totals.todayCount)
        assertEquals(0, totals.todayMinutes)
        assertEquals(0, totals.weekCount)
        assertEquals(0, totals.weekMinutes)
    }

    @Test
    fun durationText_isPlain() {
        assertEquals("0 min", HistoryCalculator.formatDuration(0))
        assertEquals("25 min", HistoryCalculator.formatDuration(25))
        assertEquals("1 h", HistoryCalculator.formatDuration(60))
        assertEquals("1 h 20 min", HistoryCalculator.formatDuration(80))
        assertEquals("2 h 5 min", HistoryCalculator.formatDuration(125))
    }
}
