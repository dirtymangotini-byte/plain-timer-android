package com.mangotini.plaintimer.timer

import com.mangotini.plaintimer.data.HistoryRepository
import com.mangotini.plaintimer.data.TimerStore
import com.mangotini.plaintimer.domain.AppSettings
import com.mangotini.plaintimer.domain.FocusSession
import com.mangotini.plaintimer.domain.Phase
import com.mangotini.plaintimer.domain.TimerEngine
import com.mangotini.plaintimer.domain.TimerState
import com.mangotini.plaintimer.domain.TimerTransition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one place that changes the timer. The activity, notification buttons and service
 * all call this object, and a mutex makes each change atomic. A finished Focus session is
 * saved only when the phase changes, so the same finish cannot be saved twice.
 */
class TimerController(
    private val store: TimerStore,
    private val history: HistoryRepository,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()

    val state: Flow<TimerState> = store.timerFlow
    val settings: Flow<AppSettings> = store.settingsFlow
    val sessions = history.sessions

    suspend fun start(): TimerState = mutex.withLock {
        store.updateState { state, _ -> TimerEngine.start(state, clock()) }
    }

    suspend fun pause(): TimerState = mutex.withLock {
        store.updateState { state, _ -> TimerEngine.pause(state, clock()) }
    }

    suspend fun reset(): TimerState = mutex.withLock {
        store.updateState { _, settings -> TimerEngine.reset(settings) }
    }

    suspend fun skip(): TimerState = mutex.withLock {
        store.updateState { state, settings -> TimerEngine.skip(state, clock(), settings) }
    }

    suspend fun saveSettings(settings: AppSettings): TimerState = mutex.withLock {
        store.saveSettings(settings)
    }

    /**
     * Completes the running phase if its wall-clock end time has passed. Safe to call
     * from the service loop, app start and the boot receiver. Only the first call that
     * changes the phase gets a non-null [TimerTransition.finished].
     */
    suspend fun tick(): TimerTransition = mutex.withLock {
        var transition: TimerTransition? = null
        store.updateState { state, settings ->
            val next = TimerEngine.tick(state, clock(), settings)
            transition = next
            next.state
        }
        val result = requireNotNull(transition)
        val finished = result.finished
        if (finished != null && finished.phase == Phase.FOCUS) {
            history.add(
                FocusSession(
                    endedAtMillis = finished.endedAtMillis,
                    durationMinutes = finished.durationMinutes
                )
            )
        }
        result
    }

    /** Used when the app opens, after a reboot, or when the service restarts. */
    suspend fun reconcile(): TimerTransition = tick()
}
