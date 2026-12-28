package com.mangotini.plaintimer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mangotini.plaintimer.domain.AppSettings
import com.mangotini.plaintimer.domain.Phase
import com.mangotini.plaintimer.domain.SoundChoice
import com.mangotini.plaintimer.domain.TimerEngine
import com.mangotini.plaintimer.domain.TimerState
import com.mangotini.plaintimer.domain.TimerStatus
import com.mangotini.plaintimer.domain.VibrationChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.timerDataStore: DataStore<Preferences> by preferencesDataStore(name = "plain_timer")

/**
 * Saves the timer and settings in one DataStore file. State changes are small and happen
 * only on a button press or a phase change, never on every tick.
 */
class TimerStore(context: Context) {

    private val dataStore = context.applicationContext.timerDataStore

    val timerFlow: Flow<TimerState> = dataStore.data.map { readState(it) }
    val settingsFlow: Flow<AppSettings> = dataStore.data.map { readSettings(it) }

    /** Atomically reads the timer and settings, writes the changed timer and returns it. */
    suspend fun updateState(transform: (TimerState, AppSettings) -> TimerState): TimerState {
        var result: TimerState? = null
        dataStore.edit { prefs ->
            val state = readState(prefs)
            val settings = readSettings(prefs)
            val next = transform(state, settings)
            writeState(prefs, next)
            result = next
        }
        return requireNotNull(result)
    }

    /** Saves settings and updates an idle timer in the same DataStore edit. */
    suspend fun saveSettings(settings: AppSettings): TimerState {
        val safe = settings.sanitized()
        var result: TimerState? = null
        dataStore.edit { prefs ->
            writeSettings(prefs, safe)
            val next = TimerEngine.applySettings(readState(prefs), safe)
            writeState(prefs, next)
            result = next
        }
        return requireNotNull(result)
    }

    suspend fun lastUpdateCheckDay(): Long = dataStore.data.first()[KEY_LAST_UPDATE_DAY] ?: -1L

    suspend fun setLastUpdateCheckDay(epochDay: Long) {
        dataStore.edit { it[KEY_LAST_UPDATE_DAY] = epochDay }
    }

    private fun readState(prefs: Preferences): TimerState {
        val phase = enumOr(prefs[KEY_PHASE], Phase.FOCUS)
        val status = enumOr(prefs[KEY_STATUS], TimerStatus.IDLE)
        val settings = readSettings(prefs)
        val fallback = TimerEngine.initial(settings)
        return TimerState(
            phase = phase,
            status = status,
            remainingMillis = (prefs[KEY_REMAINING] ?: fallback.remainingMillis).coerceAtLeast(0L),
            endAtMillis = (prefs[KEY_END_AT] ?: 0L).coerceAtLeast(0L),
            focusesInCycle = (prefs[KEY_FOCUSES] ?: 0).coerceIn(0, settings.longBreakAfter)
        )
    }

    private fun writeState(prefs: MutablePreferences, state: TimerState) {
        prefs[KEY_PHASE] = state.phase.name
        prefs[KEY_STATUS] = state.status.name
        prefs[KEY_REMAINING] = state.remainingMillis.coerceAtLeast(0L)
        prefs[KEY_END_AT] = state.endAtMillis.coerceAtLeast(0L)
        prefs[KEY_FOCUSES] = state.focusesInCycle.coerceAtLeast(0)
    }

    private fun readSettings(prefs: Preferences): AppSettings = AppSettings(
        focusMinutes = prefs[KEY_FOCUS_MIN] ?: 25,
        shortBreakMinutes = prefs[KEY_SHORT_MIN] ?: 5,
        longBreakMinutes = prefs[KEY_LONG_MIN] ?: 15,
        longBreakAfter = prefs[KEY_LONG_AFTER] ?: 4,
        autoStart = prefs[KEY_AUTO_START] ?: false,
        sound = enumOr(prefs[KEY_SOUND], SoundChoice.CHIME),
        vibration = enumOr(prefs[KEY_VIBRATION], VibrationChoice.LIGHT),
        keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: false
    ).sanitized()

    private fun writeSettings(prefs: MutablePreferences, s: AppSettings) {
        prefs[KEY_FOCUS_MIN] = s.focusMinutes
        prefs[KEY_SHORT_MIN] = s.shortBreakMinutes
        prefs[KEY_LONG_MIN] = s.longBreakMinutes
        prefs[KEY_LONG_AFTER] = s.longBreakAfter
        prefs[KEY_AUTO_START] = s.autoStart
        prefs[KEY_SOUND] = s.sound.name
        prefs[KEY_VIBRATION] = s.vibration.name
        prefs[KEY_KEEP_SCREEN_ON] = s.keepScreenOn
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        if (name == null) fallback else runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

    private companion object {
        val KEY_PHASE = stringPreferencesKey("phase")
        val KEY_STATUS = stringPreferencesKey("status")
        val KEY_REMAINING = longPreferencesKey("remaining_ms")
        val KEY_END_AT = longPreferencesKey("end_at_ms")
        val KEY_FOCUSES = intPreferencesKey("focuses_in_cycle")
        val KEY_FOCUS_MIN = intPreferencesKey("focus_minutes")
        val KEY_SHORT_MIN = intPreferencesKey("short_break_minutes")
        val KEY_LONG_MIN = intPreferencesKey("long_break_minutes")
        val KEY_LONG_AFTER = intPreferencesKey("long_break_after")
        val KEY_AUTO_START = booleanPreferencesKey("auto_start")
        val KEY_SOUND = stringPreferencesKey("sound")
        val KEY_VIBRATION = stringPreferencesKey("vibration")
        val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val KEY_LAST_UPDATE_DAY = longPreferencesKey("last_update_check_day")
    }
}
