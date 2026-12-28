package com.mangotini.plaintimer

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mangotini.plaintimer.domain.AppSettings
import com.mangotini.plaintimer.domain.BackupCodec
import com.mangotini.plaintimer.domain.FocusSession
import com.mangotini.plaintimer.domain.TimerState
import com.mangotini.plaintimer.domain.TimerStatus
import com.mangotini.plaintimer.timer.CompletionNotifier
import com.mangotini.plaintimer.timer.TimerService
import com.mangotini.plaintimer.updates.UpdateCheck
import com.mangotini.plaintimer.updates.UpdateInfo
import com.mangotini.plaintimer.updates.UpdateResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

data class TimerUiState(
    val state: TimerState = TimerState(),
    val settings: AppSettings = AppSettings(),
    val sessions: List<FocusSession> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PlainTimerApp
    private val container = app.container
    private val controller = container.controller
    private val updateManager = container.updateManager
    private val store = container.updatePreferences

    val ui: StateFlow<TimerUiState> = combine(
        controller.state,
        controller.settings,
        controller.sessions
    ) { state, settings, sessions ->
        TimerUiState(state = state, settings = settings, sessions = sessions)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimerUiState())

    val updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateMessage = MutableStateFlow<String?>(null)
    val updateBusy = MutableStateFlow(false)
    val downloadedApk = MutableStateFlow<File?>(null)
    val backupMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            reconcileAndSync()
            runDailyUpdateCheck()
        }
    }

    /** Restores a saved running timer and closes a phase that ended while the app was gone. */
    private suspend fun reconcileAndSync() {
        val transition = controller.reconcile()
        val finished = transition.finished
        if (finished != null) {
            CompletionNotifier.notifyCompleted(app, finished, controller.settings.first())
        }
        if (transition.state.status == TimerStatus.RUNNING) {
            TimerService.start(app)
        }
    }

    private suspend fun runDailyUpdateCheck() {
        val today = LocalDate.now().toEpochDay()
        if (store.lastUpdateCheckDay() != today) {
            store.setLastUpdateCheckDay(today)
            checkForUpdateInternal(manual = false)
        }
    }

    fun start() {
        viewModelScope.launch {
            controller.start()
            syncService()
        }
    }

    fun pause() {
        viewModelScope.launch { controller.pause() }
    }

    fun reset() {
        viewModelScope.launch { controller.reset() }
    }

    fun skip() {
        viewModelScope.launch {
            controller.skip()
            syncService()
        }
    }

    fun saveSettings(settings: AppSettings) {
        viewModelScope.launch { controller.saveSettings(settings) }
    }

    private suspend fun syncService() {
        if (controller.state.first().status == TimerStatus.RUNNING) {
            TimerService.start(app)
        }
    }

    fun checkForUpdate() {
        viewModelScope.launch { checkForUpdateInternal(manual = true) }
    }

    private suspend fun checkForUpdateInternal(manual: Boolean) {
        if (updateBusy.value) return
        updateBusy.value = true
        if (manual) updateMessage.value = "Checking for updates…"
        try {
            when (val result = updateManager.fetchLatest()) {
                is UpdateResult.Error -> {
                    if (manual) updateMessage.value = result.message
                }
                is UpdateResult.Ok -> {
                    val info = result.value
                    if (UpdateCheck.isNewer(info, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)) {
                        downloadedApk.value = null
                        updateInfo.value = info
                        if (manual) {
                            updateMessage.value = "Version ${info.versionName} (build ${info.buildNumber}) is available."
                        }
                    } else {
                        updateInfo.value = null
                        downloadedApk.value = null
                        if (manual) updateMessage.value = "Plain Timer is up to date."
                    }
                }
            }
        } finally {
            updateBusy.value = false
        }
    }

    fun downloadUpdate() {
        val info = updateInfo.value ?: return
        if (updateBusy.value) return
        viewModelScope.launch {
            updateBusy.value = true
            updateMessage.value = "Downloading version ${info.versionName}…"
            try {
                when (val download = updateManager.downloadApk(info.apkUrl)) {
                    is UpdateResult.Error -> updateMessage.value = download.message
                    is UpdateResult.Ok -> {
                        val file = download.value
                        when (val check = updateManager.installCheck(file)) {
                            is UpdateResult.Error -> {
                                updateMessage.value = check.message
                                file.delete()
                                downloadedApk.value = null
                            }
                            is UpdateResult.Ok -> {
                                downloadedApk.value = file
                                updateMessage.value = "Version ${info.versionName} is ready to install."
                            }
                        }
                    }
                }
            } finally {
                updateBusy.value = false
            }
        }
    }

    fun installUpdate() {
        val file = downloadedApk.value ?: return
        if (!updateManager.canInstall()) {
            updateMessage.value =
                "Allow installs from Plain Timer in Android settings, then come back and tap Install update."
            runCatching { app.startActivity(updateManager.installSettingsIntent()) }
            return
        }
        when (val result = updateManager.install(file)) {
            is UpdateResult.Error -> updateMessage.value = result.message
            is UpdateResult.Ok -> updateMessage.value =
                "Android's installer is open. Confirm there to finish."
        }
    }

    fun dismissUpdate() {
        if (updateBusy.value) return
        updateInfo.value = null
        updateMessage.value = null
        downloadedApk.value = null
    }

    fun suggestedBackupName(): String = BackupCodec.suggestedFileName(System.currentTimeMillis())

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val (settings, sessions) = combine(controller.settings, controller.sessions) { s, h -> s to h }.first()
            val json = BackupCodec.encode(settings, sessions, System.currentTimeMillis())
            val saved = runCatching {
                app.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("No output stream")
            }.isSuccess
            backupMessage.value = if (saved) "Backup saved." else "Could not save the backup. Try again."
        }
    }
}
