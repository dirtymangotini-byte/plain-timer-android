package com.mangotini.plaintimer.timer

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mangotini.plaintimer.MainActivity
import com.mangotini.plaintimer.PlainTimerApp
import com.mangotini.plaintimer.R
import com.mangotini.plaintimer.domain.TimerEngine
import com.mangotini.plaintimer.domain.TimerState
import com.mangotini.plaintimer.domain.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Runs only while the timer is RUNNING. It shows the ongoing countdown notification and
 * holds a partial wake lock so the processor can finish the timer while the screen is
 * off. The end time is a wall-clock value; the service does not count ticks.
 */
class TimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var worker: Job? = null
    private lateinit var wakeLock: PowerManager.WakeLock
    private lateinit var controller: TimerController

    override fun onCreate() {
        super.onCreate()
        controller = (application as PlainTimerApp).container.controller
        CompletionNotifier.ensureChannels(this)
        val power = getSystemService(PowerManager::class.java)
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PlainTimer:runningTimer").apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (worker?.isActive != true) {
            showForeground(placeholderNotification())
            worker = scope.launch { runTimer() }
        }
        // If Android restarts the service after process death, restore and keep going.
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        worker?.cancel()
        scope.cancel()
        releaseWake()
        super.onDestroy()
    }

    private suspend fun runTimer() {
        var wakeForEndAt = -1L
        try {
            while (currentCoroutineContext().isActive) {
                val state = controller.state.first()
                val settings = controller.settings.first()
                if (state.status != TimerStatus.RUNNING) {
                    releaseWake()
                    wakeForEndAt = -1L
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return
                }

                val now = System.currentTimeMillis()
                val remaining = TimerEngine.remainingAt(state, now)
                if (state.endAtMillis != wakeForEndAt) {
                    releaseWake()
                    wakeForEndAt = state.endAtMillis
                    if (remaining > 0L) {
                        // One phase is at most 180 minutes. The extra minute is a safety margin.
                        wakeLock.acquire(remaining + 60_000L)
                    }
                }

                if (remaining <= 0L) {
                    val transition = controller.tick()
                    val finished = transition.finished
                    if (finished != null) {
                        CompletionNotifier.notifyCompleted(this, finished, controller.settings.first())
                    }
                    continue
                }

                val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (canNotify) {
                    runCatching {
                        NotificationManagerCompat.from(this)
                            .notify(CompletionNotifier.RUNNING_NOTIFICATION_ID, ongoingNotification(state, remaining))
                    }
                }
                // Wake early on a button press; otherwise refresh the countdown once a second.
                withTimeoutOrNull(minOf(remaining, 300L)) {
                    controller.state.drop(1).first()
                }
            }
        } finally {
            releaseWake()
        }
    }

    private fun showForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                CompletionNotifier.RUNNING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(CompletionNotifier.RUNNING_NOTIFICATION_ID, notification)
        }
    }

    private fun ongoingNotification(state: TimerState, remainingMillis: Long): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pause = PendingIntent.getBroadcast(
            this,
            1,
            Intent(this, TimerActionReceiver::class.java).setAction(TimerActionReceiver.ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val reset = PendingIntent.getBroadcast(
            this,
            2,
            Intent(this, TimerActionReceiver::class.java).setAction(TimerActionReceiver.ACTION_RESET),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CompletionNotifier.RUNNING_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("${state.phase.label} · ${TimerEngine.formatTime(remainingMillis)}")
            .setContentText("Plain Timer is running")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp)
            .addAction(0, "Pause", pause)
            .addAction(0, "Stop & reset", reset)
            .build()
    }

    private fun placeholderNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CompletionNotifier.RUNNING_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Plain Timer")
            .setContentText("Timer is running")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(openApp)
            .build()
    }

    private fun releaseWake() {
        if (wakeLock.isHeld) runCatching { wakeLock.release() }
    }

    companion object {
        private const val ACTION_START = "com.mangotini.plaintimer.action.START_TIMER"

        /** Starts the ongoing-notification service. Call only when the timer is RUNNING. */
        fun start(context: Context) {
            val app = context.applicationContext
            val intent = Intent(app, TimerService::class.java).setAction(ACTION_START)
            runCatching { ContextCompat.startForegroundService(app, intent) }
        }
    }
}
