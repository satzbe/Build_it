package com.example.buildit.ui.today

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.data.mealForLevel
import com.example.buildit.domain.DayJournal
import com.example.buildit.domain.DayText
import com.example.buildit.domain.DayTextTask
import com.example.buildit.domain.PlannedTask
import com.example.buildit.ui.common.AttachedFiles
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.pretty
import kotlinx.coroutines.delay

internal const val TAG_DAY_NOTE = "day_note_field"

/** A long note that saves itself shortly after typing stops, and again when it leaves the screen. */
@Composable
private fun SavedNote(key: String, saved: String, label: String, minLines: Int, enabled: Boolean, tag: String, onSave: (String) -> Unit) = key(key) {
    // A new day or task gets a fresh field, so one note is never saved over another.
    var text by rememberSaveable { mutableStateOf(saved) }
    val save by rememberUpdatedState(onSave)
    val latest by rememberUpdatedState(saved)
    LaunchedEffect(text) {
        if (text != latest) {
            delay(400L)
            save(text)
        }
    }
    DisposableEffect(Unit) { onDispose { if (text != latest) save(text) } }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.take(DayJournal.NOTE_LIMIT) },
        label = { Text(label) },
        enabled = enabled,
        minLines = minLines,
        maxLines = 12,
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )
}

/** The whole day in the user's own words: what was eaten, the workout done, anything else. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayNotesCard(state: TodayUiState.Content, viewModel: TodayViewModel) = Section(stringResource(R.string.day_notes)) {
    val context = LocalContext.current
    val date = state.date
    var copied by rememberSaveable(date.toString()) { mutableStateOf(false) }
    Text(stringResource(R.string.day_notes_hint), style = MaterialTheme.typography.bodySmall)
    SavedNote("day/$date", state.dayLog?.note.orEmpty(), stringResource(R.string.note_label), 4, state.canEdit, TAG_DAY_NOTE) {
        viewModel.setNote(date, it)
    }
    AttachedFiles(
        state.journal.filesFor(null),
        onAttach = if (state.canEdit) { uri, name -> viewModel.attach(date, null, uri, name) } else null,
        onRemove = if (state.canEdit) { file -> viewModel.removeFile(date, file) } else null
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { context.copy(dayReport(context, state)); copied = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.copy_day))
        }
        OutlinedButton(onClick = { context.share(dayReport(context, state)) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.share_day))
        }
    }
    if (copied) Text(stringResource(R.string.day_copied), color = MaterialTheme.colorScheme.primary)
}

/** Under an opened task: what happened, its files, and whether it rings like an alarm. */
@Composable
internal fun TaskExtras(task: PlannedTask, state: TodayUiState.Content, viewModel: TodayViewModel) {
    val date = state.date
    SavedNote("task/$date/${task.id}", state.journal.taskNotes[task.id].orEmpty(), stringResource(R.string.task_day_note), 2, state.canEdit, "task_note_${task.id}") {
        viewModel.setTaskNote(date, task.id, it)
    }
    AttachedFiles(
        state.journal.filesFor(task.id),
        onAttach = if (state.canEdit) { uri, name -> viewModel.attach(date, task.id, uri, name) } else null,
        onRemove = if (state.canEdit) { file -> viewModel.removeFile(date, file) } else null
    )
    val label = stringResource(R.string.ring_like_alarm)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(
            checked = task.id in state.alarmTaskIds,
            onCheckedChange = { viewModel.setAlarm(task.id, it) },
            modifier = Modifier.semantics { contentDescription = label }
        )
    }
}

private fun dayReport(context: Context, state: TodayUiState.Content): String {
    val tasks = state.tasks.map { task ->
        val tick = state.ticks[task.id]?.takeIf { it.done }
        val meal = task.meal?.let { mealForLevel(state.plan.library.meals[it], state.settings.kcalLevel) }
        var line = context.getString(R.string.time_and_title, task.at, task.title)
        if (tick?.didItDifferently == true) line += " (" + context.getString(R.string.did_it_differently) + ")"
        val details = buildList {
            meal?.let { add(it.summary); addAll(it.items) }
            addAll(task.steps)
            state.journal.taskNotes[task.id]?.let { add(it) }
            addAll(state.journal.filesFor(task.id).map { it.name })
        }
        DayTextTask(line, tick != null, details)
    }
    val log = state.dayLog
    fun fact(label: Int, value: Any?) = value?.let { context.getString(R.string.field_value, context.getString(label), it.toString()) }
    val facts = listOfNotNull(
        fact(R.string.weight_label, log?.weight),
        fact(R.string.waist_label, log?.waist),
        fact(R.string.water_label, log?.waterGlasses),
        fact(R.string.steps_label, log?.steps),
        fact(R.string.sleep_label, log?.sleepHours),
        fact(R.string.unplanned_spending, log?.unplannedSpending?.let { context.getString(R.string.money_rupees, it / 100) })
    )
    return DayText.build(state.date.pretty(), tasks, facts, context.getString(R.string.day_notes), log?.note, state.journal.filesFor(null).map { it.name })
}

private fun Context.copy(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(getString(R.string.day_notes), text))
}

private fun Context.share(text: String) {
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
}
