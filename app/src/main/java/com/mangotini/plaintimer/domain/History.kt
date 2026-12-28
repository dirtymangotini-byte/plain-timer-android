package com.mangotini.plaintimer.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Totals for the History screen. Weeks start on Monday. */
object HistoryCalculator {

    fun totals(
        sessions: List<FocusSession>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): HistoryTotals {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        var todayCount = 0
        var todayMinutes = 0
        var weekCount = 0
        var weekMinutes = 0
        for (session in sessions) {
            val date = Instant.ofEpochMilli(session.endedAtMillis).atZone(zone).toLocalDate()
            if (date.isAfter(today)) continue
            if (date == today) {
                todayCount++
                todayMinutes += session.durationMinutes
            }
            if (!date.isBefore(weekStart)) {
                weekCount++
                weekMinutes += session.durationMinutes
            }
        }
        return HistoryTotals(todayCount, todayMinutes, weekCount, weekMinutes)
    }

    fun formatDate(endedAtMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofPattern("EEE, d MMM · HH:mm", Locale.getDefault())
            .format(Instant.ofEpochMilli(endedAtMillis).atZone(zone))

    fun formatDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val rest = safe % 60
        return when {
            hours == 0 -> "$safe min"
            rest == 0 -> "$hours h"
            else -> "$hours h $rest min"
        }
    }
}
