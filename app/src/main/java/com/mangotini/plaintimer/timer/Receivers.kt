package com.mangotini.plaintimer.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mangotini.plaintimer.PlainTimerApp
import com.mangotini.plaintimer.domain.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Pause and Stop and reset buttons on the ongoing notification. */
class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val controller = (context.applicationContext as PlainTimerApp).container.controller
                when (action) {
                    ACTION_PAUSE -> controller.pause()
                    ACTION_RESET -> controller.reset()
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.mangotini.plaintimer.action.PAUSE"
        const val ACTION_RESET = "com.mangotini.plaintimer.action.RESET"
    }
}

/**
 * Restores a saved timer after the phone restarts. A live timer continues with the right
 * remaining time. A phase that ended while the phone was off is closed, saved when it is
 * Focus, and signalled; the next phase starts fresh only when Auto-start is on.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as PlainTimerApp
                val controller = app.container.controller
                val transition = controller.reconcile()
                val finished = transition.finished
                if (finished != null) {
                    CompletionNotifier.notifyCompleted(app, finished, controller.settings.first())
                }
                if (transition.state.status == TimerStatus.RUNNING) {
                    TimerService.start(app)
                }
            } catch (_: Exception) {
                // The saved state is still on disk. Opening the app restores it.
            } finally {
                pending.finish()
            }
        }
    }
}
