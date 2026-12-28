package com.mangotini.plaintimer.domain

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Builds a simple JSON backup of settings and focus history. No data leaves the phone. */
object BackupCodec {

    fun encode(
        settings: AppSettings,
        sessions: List<FocusSession>,
        exportedAtMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val safe = settings.sanitized()
        val root = JSONObject()
        root.put("app", "Plain Timer")
        root.put("format", 1)
        root.put("exportedAt", Instant.ofEpochMilli(exportedAtMillis).toString())
        root.put("settings", JSONObject().apply {
            put("focusMinutes", safe.focusMinutes)
            put("shortBreakMinutes", safe.shortBreakMinutes)
            put("longBreakMinutes", safe.longBreakMinutes)
            put("longBreakAfter", safe.longBreakAfter)
            put("autoStart", safe.autoStart)
            put("sound", safe.sound.name)
            put("vibration", safe.vibration.name)
            put("keepScreenOn", safe.keepScreenOn)
        })
        val history = JSONArray()
        val formatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME
        for (session in sessions.sortedByDescending { it.endedAtMillis }) {
            val zoned = Instant.ofEpochMilli(session.endedAtMillis).atZone(zone)
            history.put(JSONObject().apply {
                put("endedAtMillis", session.endedAtMillis)
                put("endedAtLocal", formatter.format(zoned))
                put("durationMinutes", session.durationMinutes)
            })
        }
        root.put("focusSessions", history)
        return root.toString(2)
    }

    fun suggestedFileName(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return "plain-timer-backup-$date.json"
    }
}
