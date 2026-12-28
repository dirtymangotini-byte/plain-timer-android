package com.mangotini.plaintimer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mangotini.plaintimer.BuildConfig
import com.mangotini.plaintimer.domain.AppSettings
import com.mangotini.plaintimer.domain.ChangelogEntry
import com.mangotini.plaintimer.domain.ChangelogParser
import com.mangotini.plaintimer.domain.SoundChoice
import com.mangotini.plaintimer.domain.VibrationChoice

@Composable
fun SettingsScreen(
    settings: AppSettings,
    backupMessage: String?,
    onSave: (AppSettings) -> Unit,
    onExportBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenWhatsNew: () -> Unit
) {
    var focusText by remember { mutableStateOf(settings.focusMinutes.toString()) }
    var shortText by remember { mutableStateOf(settings.shortBreakMinutes.toString()) }
    var longText by remember { mutableStateOf(settings.longBreakMinutes.toString()) }
    var afterText by remember { mutableStateOf(settings.longBreakAfter.toString()) }
    var autoStart by remember { mutableStateOf(settings.autoStart) }
    var sound by remember { mutableStateOf(settings.sound) }
    var vibration by remember { mutableStateOf(settings.vibration) }
    var keepScreenOn by remember { mutableStateOf(settings.keepScreenOn) }
    var dirty by remember { mutableStateOf(false) }
    var justSaved by remember { mutableStateOf(false) }

    LaunchedEffect(settings) {
        if (!dirty) {
            focusText = settings.focusMinutes.toString()
            shortText = settings.shortBreakMinutes.toString()
            longText = settings.longBreakMinutes.toString()
            afterText = settings.longBreakAfter.toString()
            autoStart = settings.autoStart
            sound = settings.sound
            vibration = settings.vibration
            keepScreenOn = settings.keepScreenOn
        }
    }

    val focusValue = inRange(focusText, AppSettings.MIN_MINUTES, AppSettings.MAX_MINUTES)
    val shortValue = inRange(shortText, AppSettings.MIN_MINUTES, AppSettings.MAX_MINUTES)
    val longValue = inRange(longText, AppSettings.MIN_MINUTES, AppSettings.MAX_MINUTES)
    val afterValue = inRange(afterText, AppSettings.MIN_LONG_BREAK_AFTER, AppSettings.MAX_LONG_BREAK_AFTER)
    val valid = focusValue != null && shortValue != null && longValue != null && afterValue != null

    fun changed() {
        dirty = true
        justSaved = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Choose your rhythm. Changes apply to an idle timer. A running or paused timer keeps its time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            "Timer lengths",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp)
        )
        NumberField(
            label = "Focus (minutes)",
            value = focusText,
            onChange = { focusText = it; changed() },
            range = AppSettings.MIN_MINUTES..AppSettings.MAX_MINUTES,
            errorText = "Enter 1 to 180.",
            tag = "focus_minutes"
        )
        NumberField(
            label = "Short break (minutes)",
            value = shortText,
            onChange = { shortText = it; changed() },
            range = AppSettings.MIN_MINUTES..AppSettings.MAX_MINUTES,
            errorText = "Enter 1 to 180.",
            tag = "short_minutes"
        )
        NumberField(
            label = "Long break (minutes)",
            value = longText,
            onChange = { longText = it; changed() },
            range = AppSettings.MIN_MINUTES..AppSettings.MAX_MINUTES,
            errorText = "Enter 1 to 180.",
            tag = "long_minutes"
        )
        NumberField(
            label = "Long break after (focus sessions)",
            value = afterText,
            onChange = { afterText = it; changed() },
            range = AppSettings.MIN_LONG_BREAK_AFTER..AppSettings.MAX_LONG_BREAK_AFTER,
            errorText = "Enter 1 to 12.",
            tag = "long_after"
        )

        SettingSwitch(
            title = "Auto-start the next phase",
            description = "Off by default. Starts the next break or focus session without a tap.",
            checked = autoStart,
            onChange = { autoStart = it; changed() },
            tag = "auto_start_switch"
        )
        SettingSwitch(
            title = "Keep screen on while running",
            description = "Off by default. The screen stays awake only while the timer runs.",
            checked = keepScreenOn,
            onChange = { keepScreenOn = it; changed() },
            tag = "keep_screen_on_switch"
        )

        Text(
            "Sound when a session ends",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 6.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (choice in SoundChoice.entries) {
                FilterChip(
                    selected = sound == choice,
                    onClick = { sound = choice; changed() },
                    label = { Text(choice.label) },
                    modifier = Modifier.testTag("sound_${choice.name}")
                )
            }
        }

        Text(
            "Vibration when a session ends",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (choice in VibrationChoice.entries) {
                FilterChip(
                    selected = vibration == choice,
                    onClick = { vibration = choice; changed() },
                    label = { Text(choice.label) },
                    modifier = Modifier.testTag("vibration_${choice.name}")
                )
            }
        }

        Button(
            onClick = {
                val newSettings = AppSettings(
                    focusMinutes = focusValue ?: settings.focusMinutes,
                    shortBreakMinutes = shortValue ?: settings.shortBreakMinutes,
                    longBreakMinutes = longValue ?: settings.longBreakMinutes,
                    longBreakAfter = afterValue ?: settings.longBreakAfter,
                    autoStart = autoStart,
                    sound = sound,
                    vibration = vibration,
                    keepScreenOn = keepScreenOn
                ).sanitized()
                onSave(newSettings)
                dirty = false
                justSaved = true
            },
            enabled = valid,
            modifier = Modifier.fillMaxWidth().testTag("save_settings")
        ) { Text("Save settings") }
        if (justSaved) {
            Text(
                "Settings saved.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("settings_saved")
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))

        Text(
            "Your data",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        OutlinedButton(
            onClick = onExportBackup,
            modifier = Modifier.fillMaxWidth().testTag("export_backup")
        ) { Text("Export backup (JSON)") }
        Text(
            "Saves settings and focus history to a file you choose. Nothing is uploaded.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (backupMessage != null) {
            Text(
                backupMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("backup_message")
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))

        Text(
            "About",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        OutlinedButton(
            onClick = onOpenAbout,
            modifier = Modifier.fillMaxWidth().testTag("open_about")
        ) { Text("About & updates") }
        OutlinedButton(
            onClick = onOpenWhatsNew,
            modifier = Modifier.fillMaxWidth().testTag("open_whats_new")
        ) { Text("What's new") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    range: IntRange,
    errorText: String,
    tag: String
) {
    val bad = inRange(value, range.first, range.last) == null
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onChange(raw.filter { it.isDigit() }.take(3)) },
        label = { Text(label) },
        singleLine = true,
        isError = bad,
        supportingText = { if (bad) Text(errorText) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )
}

private fun inRange(text: String, min: Int, max: Int): Int? =
    text.toIntOrNull()?.takeIf { it in min..max }

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}

@Composable
fun AboutScreen(
    updateMessage: String?,
    updateBusy: Boolean,
    onBack: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onOpenWhatsNew: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        ScreenTopBar(title = "About & updates", onBack = onBack)
        Spacer(Modifier.height(12.dp))
        Text("Plain Timer", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("version_text")
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "A focus timer that is just a timer. No account, ads, streaks, share prompts, analytics, AI or server of ours.",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Your timer, settings and history stay on this phone. The only network use is the update check and APK download from GitHub Releases.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(24.dp))
        Text(
            "Updates",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onCheckForUpdate,
            enabled = !updateBusy,
            modifier = Modifier.fillMaxWidth().testTag("check_update")
        ) {
            if (updateBusy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Checking…")
            } else {
                Text("Check for updates")
            }
        }
        if (updateMessage != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                updateMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("update_message")
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "The start check runs at most once a day and stays quiet when GitHub cannot be reached. " +
                "A new APK is checked for the right package, build and signing key before Android's installer opens. Nothing installs without your tap.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onOpenWhatsNew,
            modifier = Modifier.fillMaxWidth().testTag("open_whats_new_about")
        ) { Text("What's new") }

        Spacer(Modifier.height(24.dp))
        Text(
            "Source and licence",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Plain Timer is free software under the GNU General Public License v3.0. " +
                "Source: github.com/dirtymangotini-byte/plain-timer-android",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun WhatsNewScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val entries = remember {
        runCatching {
            context.assets.open("changelog.md").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.map { ChangelogParser.parse(it) }.getOrElse { emptyList() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        ScreenTopBar(title = "What's new", onBack = onBack)
        Spacer(Modifier.height(8.dp))
        Text(
            "Newest first. This screen works offline and reads the same changelog as the repository.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        if (entries.isEmpty()) {
            Text(
                "Could not read the changelog.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                for (entry in entries) {
                    ChangelogCard(entry)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ChangelogCard(entry: ChangelogEntry) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Version ${entry.version}",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.testTag("changelog_version_${entry.version}")
                )
                if (entry.version == BuildConfig.VERSION_NAME || entry.markedCurrent) {
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            "This version",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            ChangelogBody(entry.body)
        }
    }
}

@Composable
private fun ChangelogBody(body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for (rawLine in body.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("- ")) {
                Row {
                    Text("•", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(16.dp))
                    Text(line.removePrefix("- "), style = MaterialTheme.typography.bodyMedium)
                }
            } else if (line.startsWith("### ")) {
                Text(
                    line.removePrefix("### "),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (!line.startsWith("# ")) {
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ScreenTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}
