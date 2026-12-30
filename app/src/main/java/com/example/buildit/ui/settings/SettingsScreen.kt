package com.example.buildit.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.data.UserSettings
import com.example.buildit.domain.ActivityLevel
import com.example.buildit.domain.ReminderStyle
import com.example.buildit.domain.WaterGoal
import com.example.buildit.reminders.Notifications
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.ConfirmDialog
import com.example.buildit.ui.common.DateField
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.NumberField
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.pretty
import java.time.LocalDate

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit, onYears: () -> Unit, onReminderHelp: () -> Unit, onHealth: () -> Unit) {
    AppScreen(stringResource(R.string.settings_title), onBack = onBack) { padding ->
        Loaded(viewModel) { settings ->
            ScrollColumn(padding) {
                BodySection(settings, viewModel)
                Section(stringResource(R.string.training_place)) {
                    Choices(listOf(false to stringResource(R.string.gym), true to stringResource(R.string.home)), settings.trainAtHome) { home ->
                        viewModel.update(reschedule = true) { it.copy(trainAtHome = home) }
                    }
                    Text(stringResource(R.string.training_place_text), style = MaterialTheme.typography.bodySmall)
                }
                ReminderSection(settings, viewModel, onReminderHelp)
                Section(stringResource(R.string.health_connect)) {
                    Text(stringResource(R.string.health_intro))
                    OutlinedButton(onClick = onHealth, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.open_health)) }
                }
                BackupSection(settings, viewModel)
                Section(stringResource(R.string.my_years)) {
                    Text(stringResource(R.string.years_text))
                    OutlinedButton(onClick = onYears, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.open)) }
                }
                Text(stringResource(R.string.doctor_message), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun BodySection(settings: UserSettings, viewModel: SettingsViewModel) = Section(stringResource(R.string.about_you)) {
    var start by rememberSaveable { mutableStateOf(settings.startWeightKg?.toString().orEmpty()) }
    var goal by rememberSaveable { mutableStateOf(settings.goalWeightKg?.toString().orEmpty()) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var years by rememberSaveable { mutableStateOf(settings.age?.toString().orEmpty()) }
    var tall by rememberSaveable { mutableStateOf(settings.heightCm?.toString().orEmpty()) }
    NumberField(stringResource(R.string.start_weight), start, { start = it; saved = false })
    NumberField(stringResource(R.string.goal_weight), goal, { goal = it; saved = false })
    NumberField(stringResource(R.string.age_label), years, { years = it; saved = false })
    NumberField(stringResource(R.string.height_label), tall, { tall = it; saved = false })
    Button(onClick = {
        viewModel.update { it.copy(startWeightKg = weight(start), goalWeightKg = weight(goal), age = age(years), heightCm = height(tall)) }
        saved = true
    }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.save)) }
    if (saved) Text(stringResource(R.string.settings_saved), color = MaterialTheme.colorScheme.primary)
    DateField(stringResource(R.string.goal_date), settings.goalDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }) { date ->
        viewModel.update { it.copy(goalDate = date.toString()) }
    }
    Text(stringResource(R.string.sex_label), style = MaterialTheme.typography.titleSmall)
    SexChoices(settings.male) { male -> viewModel.update { it.copy(male = male) } }
    ActivityChoices(ActivityLevel.of(settings.activity)) { level -> viewModel.update { it.copy(activity = level.key) } }
    Text(stringResource(R.string.water_goal), style = MaterialTheme.typography.titleSmall)
    val weightNow by viewModel.weightKg.collectAsState()
    val suggested = WaterGoal.suggestedGlasses(settings.male, weightNow ?: settings.startWeightKg, ActivityLevel.of(settings.activity))
    val current = settings.waterGoal(weightNow)
    // 0 stands for "use the suggestion".
    val own = current.takeIf { settings.waterGoal(null) == settings.waterGoalGlasses && settings.waterGoalManual != false } ?: 0
    Choices(
        listOf(0 to stringResource(R.string.water_suggested, WaterGoal.ml(suggested))) +
            listOf(6, 8, 10, 12).map { it to stringResource(R.string.ml_value, WaterGoal.ml(it)) },
        own
    ) { glasses ->
        viewModel.update {
            if (glasses == 0) it.copy(waterGoalManual = false) else it.copy(waterGoalGlasses = glasses, waterGoalManual = true)
        }
    }
    Text(stringResource(R.string.water_explain), style = MaterialTheme.typography.bodySmall)
    Text(stringResource(R.string.sleep_goal), style = MaterialTheme.typography.titleSmall)
    Choices(listOf(7f, 7.5f, 8f, 8.5f).map { it to it.toString() }, settings.sleepGoalHours) { hours -> viewModel.update { it.copy(sleepGoalHours = hours) } }
    Text(stringResource(R.string.show_calories), style = MaterialTheme.typography.titleSmall)
    Choices(listOf(true to stringResource(R.string.yes), false to stringResource(R.string.no)), settings.showCalories) { show -> viewModel.update { it.copy(showCalories = show) } }
    val latest by viewModel.weightKg.collectAsState()
    SuggestionText(settings.male, settings.age, settings.heightCm, latest ?: settings.startWeightKg, settings.goalWeightKg, ActivityLevel.of(settings.activity))
    Text(stringResource(R.string.calorie_level), style = MaterialTheme.typography.titleSmall)
    Choices(listOf(2300, 2150, 2000).map { it to it.toString() }, settings.kcalLevel) { level -> viewModel.update { it.copy(kcalLevel = level) } }
}

@Composable
internal fun SexChoices(male: Boolean?, onSelect: (Boolean?) -> Unit) {
    Choices(
        listOf(
            "m" to stringResource(R.string.sex_male),
            "f" to stringResource(R.string.sex_female),
            "" to stringResource(R.string.sex_unsaid)
        ),
        when (male) { true -> "m"; false -> "f"; null -> "" }
    ) { onSelect(when (it) { "m" -> true; "f" -> false; else -> null }) }
}

/** Empty or impossible weights are stored as "not set". */
internal fun weight(text: String): Float? = text.toFloatOrNull()?.takeIf { it in 20f..400f }

@Composable
private fun ReminderSection(settings: UserSettings, viewModel: SettingsViewModel, onHelp: () -> Unit) = Section(stringResource(R.string.reminders)) {
    val context = LocalContext.current
    var allowed by rememberSaveable { mutableStateOf(Notifications.allowed(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        allowed = Notifications.allowed(context)
        onPauseOrDispose { }
    }
    Choices(
        listOf(
            ReminderStyle.KEY_ONES to stringResource(R.string.reminders_key),
            ReminderStyle.ALL to stringResource(R.string.reminders_all),
            ReminderStyle.OFF to stringResource(R.string.reminders_off)
        ), settings.reminders
    ) { style -> viewModel.update(reschedule = true) { it.copy(reminderStyle = style.key) } }
    if (!allowed) {
        Text(stringResource(R.string.notifications_blocked), color = MaterialTheme.colorScheme.primary)
        Button(onClick = { context.openNotificationSettings() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.turn_on)) }
    }
    Text(stringResource(R.string.sound_text), style = MaterialTheme.typography.bodySmall)
    SoundPicker(alarm = false)
    SoundPicker(alarm = true)
    OutlinedButton(onClick = { viewModel.sendTest(alarm = true) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.test_alarm)) }
    OutlinedButton(onClick = onHelp, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.reminder_help)) }
}

@Composable
private fun BackupSection(settings: UserSettings, viewModel: SettingsViewModel) = Section(stringResource(R.string.backup)) {
    val context = LocalContext.current
    val state by viewModel.backup.collectAsState()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.saveTo(context.applicationContext, uri)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.check(context.applicationContext, uri)
    }
    val working = state == BackupState.Working
    Text(
        settings.lastBackupDate?.let { stringResource(R.string.last_backup, LocalDate.parse(it).pretty()) } ?: stringResource(R.string.no_backup_yet)
    )
    Button(onClick = { save.launch(viewModel.backupName()) }, enabled = !working, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.backup_save)) }
    // Some file apps don't know the type of a .json file, so every file can be picked. The content is checked.
    OutlinedButton(onClick = { open.launch(arrayOf("*/*")) }, enabled = !working, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.backup_restore)) }
    val message = when (state) {
        BackupState.Working -> R.string.working
        BackupState.Saved -> R.string.backup_saved
        BackupState.Restored -> R.string.backup_restored
        BackupState.Damaged -> R.string.backup_damaged
        BackupState.Newer -> R.string.backup_newer
        BackupState.Failed -> R.string.backup_failed
        else -> null
    }
    message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.primary) }
    (state as? BackupState.Ready)?.let { ready ->
        val s = ready.summary
        val ticks = if (s.ticks == 0) stringResource(R.string.backup_no_ticks)
        else stringResource(R.string.backup_ticks, s.ticks, LocalDate.parse(s.firstTick).pretty(), LocalDate.parse(s.lastTick).pretty())
        ConfirmDialog(
            title = stringResource(R.string.restore_question),
            text = stringResource(R.string.restore_details, LocalDate.parse(s.date).pretty(), s.plans.joinToString(), ticks),
            confirm = stringResource(R.string.backup_restore),
            onDismiss = { viewModel.backup.value = BackupState.Idle },
            onConfirm = { viewModel.restore(ready.file) }
        )
    }
}

@Composable
fun ReminderHelpScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var sent by rememberSaveable { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    AppScreen(stringResource(R.string.reminder_help), onBack = onBack) { padding ->
        ScrollColumn(padding) {
            Text(stringResource(R.string.reminder_help_intro))
            Section(stringResource(R.string.help_autostart)) { Text(stringResource(R.string.help_autostart_text)) }
            Section(stringResource(R.string.help_battery)) { Text(stringResource(R.string.help_battery_text)) }
            OutlinedButton(onClick = { failed = !context.openAppSettings() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.open_app_settings)) }
            OutlinedButton(onClick = { failed = !context.open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.open_battery_settings))
            }
            OutlinedButton(onClick = { failed = !context.openNotificationSettings() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.open_notification_settings)) }
            if (failed) Text(stringResource(R.string.settings_page_missing), color = MaterialTheme.colorScheme.primary)
            Button(onClick = { viewModel.sendTest(); sent = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.send_test)) }
            if (sent) Text(stringResource(R.string.test_sent), color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun Context.open(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}

private fun Context.openAppSettings() = open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

private fun Context.openNotificationSettings() =
    open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
