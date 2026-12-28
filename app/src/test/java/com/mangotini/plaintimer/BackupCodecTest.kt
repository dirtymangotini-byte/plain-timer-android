package com.mangotini.plaintimer

import com.mangotini.plaintimer.domain.AppSettings
import com.mangotini.plaintimer.domain.BackupCodec
import com.mangotini.plaintimer.domain.FocusSession
import com.mangotini.plaintimer.domain.SoundChoice
import com.mangotini.plaintimer.domain.VibrationChoice
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class BackupCodecTest {

    @Test
    fun encode_containsSettingsAndHistoryInPlainJson() {
        val zone = ZoneId.of("UTC")
        val settings = AppSettings(
            focusMinutes = 30,
            shortBreakMinutes = 7,
            longBreakMinutes = 20,
            longBreakAfter = 3,
            autoStart = true,
            sound = SoundChoice.BELL,
            vibration = VibrationChoice.STRONG,
            keepScreenOn = true
        )
        val sessions = listOf(
            FocusSession(id = 9, endedAtMillis = Instant.parse("2026-12-28T10:15:00Z").toEpochMilli(), durationMinutes = 30),
            FocusSession(id = 4, endedAtMillis = Instant.parse("2026-12-29T11:45:00Z").toEpochMilli(), durationMinutes = 25)
        )
        val json = BackupCodec.encode(
            settings = settings,
            sessions = sessions,
            exportedAtMillis = Instant.parse("2026-12-30T12:00:00Z").toEpochMilli(),
            zone = zone
        )
        val root = JSONObject(json)
        assertEquals("Plain Timer", root.getString("app"))
        assertEquals(1, root.getInt("format"))
        assertEquals("2026-12-30T12:00:00Z", root.getString("exportedAt"))

        val saved = root.getJSONObject("settings")
        assertEquals(30, saved.getInt("focusMinutes"))
        assertEquals(7, saved.getInt("shortBreakMinutes"))
        assertEquals(20, saved.getInt("longBreakMinutes"))
        assertEquals(3, saved.getInt("longBreakAfter"))
        assertTrue(saved.getBoolean("autoStart"))
        assertEquals("BELL", saved.getString("sound"))
        assertEquals("STRONG", saved.getString("vibration"))
        assertTrue(saved.getBoolean("keepScreenOn"))

        val history = root.getJSONArray("focusSessions")
        assertEquals(2, history.length())
        // Newest first, and internal Room ids are not exported.
        assertEquals("2026-12-29T11:45:00Z", history.getJSONObject(0).getString("endedAtLocal"))
        assertEquals(25, history.getJSONObject(0).getInt("durationMinutes"))
        assertEquals("2026-12-28T10:15:00Z", history.getJSONObject(1).getString("endedAtLocal"))
        assertFalse(history.getJSONObject(0).has("id"))
        assertTrue(json.contains("focusSessions"))
    }

    @Test
    fun suggestedFileName_isDated() {
        val name = BackupCodec.suggestedFileName(
            Instant.parse("2026-12-30T12:00:00Z").toEpochMilli(),
            ZoneId.of("UTC")
        )
        assertEquals("plain-timer-backup-2026-12-30.json", name)
    }
}
