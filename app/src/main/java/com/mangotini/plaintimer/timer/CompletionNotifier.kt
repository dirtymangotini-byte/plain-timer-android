package com.mangotini.plaintimer.timer

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mangotini.plaintimer.MainActivity
import com.mangotini.plaintimer.R
import com.mangotini.plaintimer.domain.AppSettings
import com.mangotini.plaintimer.domain.FinishedPhase
import com.mangotini.plaintimer.domain.Phase
import com.mangotini.plaintimer.domain.SoundChoice
import com.mangotini.plaintimer.domain.VibrationChoice

/**
 * Notification channels and the finished signal. Each sound has its own channel so a
 * change in Settings applies at once. The channels carry the sound; vibration is done
 * directly so the two choices stay independent.
 */
object CompletionNotifier {

    const val RUNNING_CHANNEL = "timer_running"
    const val RUNNING_NOTIFICATION_ID = 41
    const val COMPLETION_NOTIFICATION_ID = 42

    private const val CHANNEL_OFF = "finished_off"
    private const val CHANNEL_CHIME = "finished_chime"
    private const val CHANNEL_BELL = "finished_bell"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val running = NotificationChannel(
            RUNNING_CHANNEL,
            "Running timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Ongoing notification with the countdown and pause controls."
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(running)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_OFF, "Timer finished: silent", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "A finished timer with sound turned off."
                enableVibration(false)
                setSound(null, null)
            }
        )
        // Chime uses the phone's notification sound. Bell uses the phone's alarm sound.
        val chimeUri: Uri? = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val bellUri: Uri? = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: chimeUri
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_CHIME, "Timer finished: chime", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "A finished timer with the phone's notification sound."
                enableVibration(false)
                setSound(chimeUri, attrs)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_BELL, "Timer finished: bell", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "A finished timer with the phone's alarm sound."
                enableVibration(false)
                setSound(bellUri, attrs)
            }
        )
    }

    /** Shows the finished notification and vibrates as chosen. Call only when a phase ends. */
    fun notifyCompleted(context: Context, finished: FinishedPhase, settings: AppSettings) {
        ensureChannels(context)
        vibrate(context, settings.vibration)

        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed) return

        val (title, text) = when (finished.phase) {
            Phase.FOCUS -> "Focus finished" to when {
                settings.autoStart -> "Your break has started."
                else -> "Take a break when you are ready."
            }
            Phase.SHORT_BREAK -> "Short break finished" to "Ready for the next focus session."
            Phase.LONG_BREAK -> "Long break finished" to "A new focus cycle is ready."
        }
        val channel = when (settings.sound) {
            SoundChoice.OFF -> CHANNEL_OFF
            SoundChoice.CHIME -> CHANNEL_CHIME
            SoundChoice.BELL -> CHANNEL_BELL
        }
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(COMPLETION_NOTIFICATION_ID, notification)
        }
    }

    private fun vibrate(context: Context, choice: VibrationChoice) {
        if (choice == VibrationChoice.OFF) return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
        if (vibrator?.hasVibrator() != true) return
        val effect = when (choice) {
            VibrationChoice.LIGHT -> VibrationEffect.createOneShot(180L, 110)
            VibrationChoice.STRONG -> VibrationEffect.createOneShot(450L, VibrationEffect.DEFAULT_AMPLITUDE)
            VibrationChoice.OFF -> return
        }
        runCatching { vibrator.vibrate(effect) }
    }
}
