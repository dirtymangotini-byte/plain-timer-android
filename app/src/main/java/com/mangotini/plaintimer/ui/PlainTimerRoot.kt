package com.mangotini.plaintimer.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mangotini.plaintimer.BuildConfig
import com.mangotini.plaintimer.MainViewModel
import com.mangotini.plaintimer.TimerUiState
import com.mangotini.plaintimer.domain.HistoryCalculator
import com.mangotini.plaintimer.domain.Phase
import com.mangotini.plaintimer.domain.TimerEngine
import com.mangotini.plaintimer.domain.TimerStatus
import com.mangotini.plaintimer.ui.theme.TimerNumberStyle
import com.mangotini.plaintimer.updates.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

enum class AppScreen(val isTab: Boolean) {
    TIMER(true), HISTORY(true), SETTINGS(true), ABOUT(false), WHATS_NEW(false)
}

@Composable
fun PlainTimerRoot(viewModel: MainViewModel) {
    var screenName by rememberSaveable { mutableStateOf(AppScreen.TIMER.name) }
    val screen = AppScreen.valueOf(screenName)
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val updateMessage by viewModel.updateMessage.collectAsStateWithLifecycle()
    val updateBusy by viewModel.updateBusy.collectAsStateWithLifecycle()
    val downloadedApk by viewModel.downloadedApk.collectAsStateWithLifecycle()
    val updateInfo by viewModel.updateInfo.collectAsStateWithLifecycle()
    val backupMessage by viewModel.backupMessage.collectAsStateWithLifecycle()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    BackHandler(enabled = !screen.isTab) {
        screenName = AppScreen.SETTINGS.name
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (screen.isTab) {
                NavigationBar {
                    NavigationBarItem(
                        selected = screen == AppScreen.TIMER,
                        onClick = { screenName = AppScreen.TIMER.name },
                        icon = { Icon(Icons.Outlined.Timer, contentDescription = null) },
                        label = { Text("Timer") },
                        modifier = Modifier.testTag("tab_timer")
                    )
                    NavigationBarItem(
                        selected = screen == AppScreen.HISTORY,
                        onClick = { screenName = AppScreen.HISTORY.name },
                        icon = { Icon(Icons.Outlined.History, contentDescription = null) },
                        label = { Text("History") },
                        modifier = Modifier.testTag("tab_history")
                    )
                    NavigationBarItem(
                        selected = screen == AppScreen.SETTINGS,
                        onClick = { screenName = AppScreen.SETTINGS.name },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        label = { Text("Settings") },
                        modifier = Modifier.testTag("tab_settings")
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (screen) {
                AppScreen.TIMER -> TimerScreen(
                    ui = ui,
                    onStart = viewModel::start,
                    onPause = viewModel::pause,
                    onReset = viewModel::reset,
                    onSkip = viewModel::skip
                )
                AppScreen.HISTORY -> HistoryScreen(ui = ui)
                AppScreen.SETTINGS -> SettingsScreen(
                    settings = ui.settings,
                    backupMessage = backupMessage,
                    onSave = viewModel::saveSettings,
                    onExportBackup = { exportLauncher.launch(viewModel.suggestedBackupName()) },
                    onOpenAbout = { screenName = AppScreen.ABOUT.name },
                    onOpenWhatsNew = { screenName = AppScreen.WHATS_NEW.name }
                )
                AppScreen.ABOUT -> AboutScreen(
                    updateMessage = updateMessage,
                    updateBusy = updateBusy,
                    onBack = { screenName = AppScreen.SETTINGS.name },
                    onCheckForUpdate = viewModel::checkForUpdate,
                    onOpenWhatsNew = { screenName = AppScreen.WHATS_NEW.name }
                )
                AppScreen.WHATS_NEW -> WhatsNewScreen(
                    onBack = { screenName = AppScreen.SETTINGS.name }
                )
            }
        }
    }

    val info = updateInfo
    if (info != null) {
        UpdateDialog(
            info = info,
            message = updateMessage,
            busy = updateBusy,
            hasApk = downloadedApk != null,
            onDownload = viewModel::downloadUpdate,
            onInstall = viewModel::installUpdate,
            onDismiss = viewModel::dismissUpdate
        )
    }
}

@Composable
private fun TimerScreen(
    ui: TimerUiState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit
) {
    val state = ui.state
    val settings = ui.settings

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.status, state.endAtMillis) {
        now = System.currentTimeMillis()
        if (state.status == TimerStatus.RUNNING) {
            while (isActive) {
                now = System.currentTimeMillis()
                delay(200L)
            }
        }
    }
    val remaining = TimerEngine.remainingAt(state, now)

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn, state.status) {
        view.keepScreenOn = settings.keepScreenOn && state.status == TimerStatus.RUNNING
        onDispose { view.keepScreenOn = false }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Plain Timer",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(22.dp))

        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.phase.label.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 2.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("phase_label")
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = TimerEngine.formatTime(remaining),
                    style = TimerNumberStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_text")
                        .semantics { contentDescription = "Time remaining ${TimerEngine.formatTime(remaining)}" }
                )
                Spacer(Modifier.height(12.dp))
                CycleDots(
                    focuses = state.focusesInCycle.coerceIn(0, settings.longBreakAfter),
                    total = settings.longBreakAfter,
                    phase = state.phase
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = cycleHint(state.phase, state.focusesInCycle, settings.longBreakAfter),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        NotificationPermissionCard()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onStart,
                enabled = state.status != TimerStatus.RUNNING,
                modifier = Modifier.weight(1f).testTag("start_button")
            ) { Text(if (state.status == TimerStatus.PAUSED) "Resume" else "Start") }
            FilledTonalButton(
                onClick = onPause,
                enabled = state.status == TimerStatus.RUNNING,
                modifier = Modifier.weight(1f).testTag("pause_button")
            ) { Text("Pause") }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.weight(1f).testTag("reset_button")
            ) { Text("Stop & reset") }
            OutlinedButton(
                onClick = onSkip,
                modifier = Modifier.weight(1f).testTag("skip_button")
            ) { Text("Skip") }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "Focus ${settings.focusMinutes} min · Short break ${settings.shortBreakMinutes} min · " +
                "Long break ${settings.longBreakMinutes} min · Long break after ${settings.longBreakAfter}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CycleDots(focuses: Int, total: Int, phase: Phase) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    Row(
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("cycle_dots")
    ) {
        for (i in 0 until total) {
            val current = phase == Phase.FOCUS && i == focuses
            val color: Color = when {
                i < focuses -> primary
                current -> primary.copy(alpha = 0.35f)
                else -> outline
            }
            Box(
                modifier = Modifier
                    .size(if (current) 14.dp else 10.dp)
                    .clip(CircleShape)
                    .background(color)
                    .then(if (current) Modifier.border(2.dp, primary, CircleShape) else Modifier)
                    .testTag("dot_$i")
                    .semantics {
                        contentDescription = when {
                            i < focuses -> "Focus ${i + 1} done"
                            current -> "Focus ${i + 1} now"
                            else -> "Focus ${i + 1} not done"
                        }
                    }
            )
        }
    }
}

private fun cycleHint(phase: Phase, focusesInCycle: Int, longBreakAfter: Int): String = when (phase) {
    Phase.FOCUS -> {
        val number = (focusesInCycle % longBreakAfter) + 1
        "Focus $number of $longBreakAfter before a long break"
    }
    Phase.SHORT_BREAK -> "$focusesInCycle of $longBreakAfter focus sessions done"
    Phase.LONG_BREAK -> "Long break after $longBreakAfter focus sessions"
}

@Composable
private fun NotificationPermissionCard() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasNotificationPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        granted = allowed
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = hasNotificationPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (!granted) {
        Spacer(Modifier.height(12.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = "Allow notifications so Plain Timer can tell you when a session ends while the app is closed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.testTag("allow_notifications")
                ) { Text("Allow notifications") }
            }
        }
    }
}

private fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
}

@Composable
private fun HistoryScreen(ui: TimerUiState) {
    val totals = remember(ui.sessions) {
        HistoryCalculator.totals(ui.sessions, System.currentTimeMillis())
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        Text("History", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Finished focus sessions on this phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TotalCard(
                label = "Today",
                minutes = totals.todayMinutes,
                count = totals.todayCount,
                modifier = Modifier.weight(1f).testTag("today_total")
            )
            TotalCard(
                label = "This week",
                minutes = totals.weekMinutes,
                count = totals.weekCount,
                modifier = Modifier.weight(1f).testTag("week_total")
            )
        }
        Spacer(Modifier.height(22.dp))
        if (ui.sessions.isEmpty()) {
            Text(
                "No finished focus sessions yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("history_empty")
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (session in ui.sessions) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().testTag("session_row").semantics(mergeDescendants = true) {}
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    HistoryCalculator.formatDate(session.endedAtMillis),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Focus",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                HistoryCalculator.formatDuration(session.durationMinutes),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun TotalCard(
    label: String,
    minutes: Int,
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.semantics(mergeDescendants = true) {}
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(6.dp))
            Text(
                HistoryCalculator.formatDuration(minutes),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                if (count == 1) "1 session" else "$count sessions",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun UpdateDialog(
    info: UpdateInfo,
    message: String?,
    busy: Boolean,
    hasApk: Boolean,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Plain Timer ${info.versionName} is ready") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Build ${info.buildNumber} · you have ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(info.notes, style = MaterialTheme.typography.bodyMedium)
                if (message != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (busy) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = if (hasApk) onInstall else onDownload,
                enabled = !busy,
                modifier = Modifier.testTag("update_action")
            ) { Text(if (hasApk) "Install update" else "Download update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Later") }
        }
    )
}
