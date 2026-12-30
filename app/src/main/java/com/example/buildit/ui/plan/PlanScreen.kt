package com.example.buildit.ui.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.data.DayData
import com.example.buildit.domain.EditScope
import com.example.buildit.domain.FreeBlock
import com.example.buildit.domain.FreeTime
import com.example.buildit.domain.PlanEdits
import com.example.buildit.domain.PlannedTask
import com.example.buildit.domain.TaskEdit
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.ConfirmDialog
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.NumberField
import com.example.buildit.ui.common.PeriodHeader
import com.example.buildit.ui.common.SettingsAction
import com.example.buildit.ui.common.TimeField
import com.example.buildit.ui.common.short
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class PlanWeek(
    val monday: LocalDate, val today: LocalDate, val days: List<DayData>, val quarter: String?, val note: String?,
    val blocks: List<FreeBlock>
)

class PlanViewModel(container: AppContainer) : LoadViewModel<PlanWeek>(container) {
    private var monday: LocalDate? = null

    init { start() }

    override suspend fun load(): PlanWeek {
        val today = container.repository.today()
        val from = monday ?: maxOf(today, container.repository.firstDay()).with(DayOfWeek.MONDAY).also { monday = it }
        val days = container.repository.days(from, from.plusDays(6))
        val plan = days.last().plan
        val breakNote = plan.library.dietBreak?.takeIf {
            LocalDate.parse(it.from) <= from.plusDays(6) && LocalDate.parse(it.to) >= from
        }?.note
        return PlanWeek(from, today, days, plan.quarters.firstOrNull { from.plusDays(6) in it.start..it.end }?.title, breakNote, container.repository.extras.freeBlocks())
    }

    fun move(weeks: Long) {
        monday = monday?.plusWeeks(weeks)
        reload()
    }

    fun save(edit: TaskEdit) = write { container.repository.saveEdit(edit) }
    fun restore() = write { container.repository.restoreOriginalPlan() }
    fun newTaskId() = container.repository.newTaskId()
}

internal data class Editing(val day: DayData, val task: PlannedTask?, val blocks: List<FreeBlock> = emptyList())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(viewModel: PlanViewModel, onPrep: () -> Unit, onTimeOff: () -> Unit, onYears: () -> Unit, onMyWeek: () -> Unit, onCustomise: () -> Unit, onFreeTime: () -> Unit = {}, onSettings: () -> Unit = {}) {
    var editing by remember { mutableStateOf<Editing?>(null) }
    var restoring by remember { mutableStateOf(false) }

    AppScreen(stringResource(R.string.nav_plan), actions = { SettingsAction(onSettings) }) { padding ->
        Loaded(viewModel) { week ->
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    PeriodHeader("${week.monday.short()} – ${week.monday.plusDays(6).short()}", { viewModel.move(-1) }, { viewModel.move(1) })
                    week.quarter?.let { Text(it, Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                    week.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(R.string.my_week to onMyWeek, R.string.free_time to onFreeTime, R.string.customise to onCustomise, R.string.prep_title to onPrep, R.string.time_off to onTimeOff, R.string.my_years to onYears).forEach { (label, action) ->
                            OutlinedButton(onClick = action, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(label)) }
                        }
                    }
                }
                items(week.days, key = { it.date.toString() }) { day ->
                    DayCard(day, canEdit = day.date >= week.today && day.hasPlan && !day.isBusy, onTask = { editing = Editing(day, it, week.blocks) })
                }
                item {
                    TextButton(onClick = { restoring = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.restore_plan)) }
                }
            }
        }
    }

    editing?.let { current ->
        TaskEditor(current.day, current.task, viewModel::newTaskId, blocks = current.blocks, onDismiss = { editing = null }, onSave = {
            viewModel.save(it)
            editing = null
        })
    }
    if (restoring) {
        ConfirmDialog(
            stringResource(R.string.restore_plan), stringResource(R.string.restore_plan_text), stringResource(R.string.restore_plan),
            onDismiss = { restoring = false }, onConfirm = viewModel::restore
        )
    }
}

@Composable
internal fun DayCard(day: DayData, canEdit: Boolean, onTask: (PlannedTask?) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(day.date.format(DateTimeFormatter.ofPattern("EEEE d MMM")), style = MaterialTheme.typography.titleMedium)
            if (day.isTimeOff) Text(stringResource(R.string.time_off), color = MaterialTheme.colorScheme.primary)
            if (day.isBusy) Text(stringResource(R.string.busy_day_on), color = MaterialTheme.colorScheme.primary)
            if (!day.hasPlan) Text(stringResource(R.string.no_plan_for_day))
            day.tasks.forEach { task ->
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(enabled = canEdit, onClickLabel = stringResource(R.string.change_task)) { onTask(task) }
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(stringResource(R.string.time_and_title, task.at, task.title), style = MaterialTheme.typography.bodyLarge)
                    task.sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (canEdit) TextButton(onClick = { onTask(null) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.add_task)) }
        }
    }
}

@Composable
internal fun TaskEditor(
    day: DayData, task: PlannedTask?, newId: () -> String, onDismiss: () -> Unit, onSave: (TaskEdit) -> Unit,
    firstScope: EditScope = EditScope.THIS_DAY, blocks: List<FreeBlock> = emptyList()
) {
    var title by remember { mutableStateOf(task?.title.orEmpty()) }
    var at by remember { mutableStateOf(task?.at ?: "18:00") }
    var minutes by remember { mutableStateOf((task?.min ?: 30).toString()) }
    var note by remember { mutableStateOf(task?.sub.orEmpty()) }
    var scope by remember { mutableStateOf(firstScope) }
    val min = minutes.toFloatOrNull()?.toInt()?.takeIf { it in 1..600 }
    val overlap = min?.let { PlanEdits.overlap(day.tasks, task?.id, at, it) }
    val outside = min != null && FreeTime.isOutside(day.date, at, min, blocks)
    val slot = min?.takeIf { outside || overlap != null }?.let { FreeTime.nearestSlot(day.date, day.tasks, task?.id, at, it, blocks) }
    val weekday = day.date.format(DateTimeFormatter.ofPattern("EEEE"))

    fun edit(skip: Boolean) = TaskEdit(
        date = day.date,
        taskId = task?.id ?: newId(),
        at = at,
        min = min ?: task?.min,
        // An unchanged title stays the plan's own, so each day keeps its own study topic.
        title = title.trim().takeIf { it.isNotEmpty() && it != task?.title } ?: task?.title?.takeIf { task.id.startsWith("u-") },
        sub = note.trim().takeIf { it != task?.sub.orEmpty() },
        skipped = skip,
        isAdded = task == null,
        scope = scope
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (task == null) R.string.add_task else R.string.change_task)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it.take(80) }, label = { Text(stringResource(R.string.task_title)) }, modifier = Modifier.fillMaxWidth())
                TimeField(stringResource(R.string.start_time), at) { at = it }
                NumberField(stringResource(R.string.length_minutes), minutes, { minutes = it })
                OutlinedTextField(note, { note = it.take(200) }, label = { Text(stringResource(R.string.task_note)) }, modifier = Modifier.fillMaxWidth())
                overlap?.let { Text(stringResource(R.string.overlaps, it.title, it.at), color = MaterialTheme.colorScheme.primary) }
                if (outside) Text(stringResource(R.string.outside_free_time), color = MaterialTheme.colorScheme.primary)
                slot?.let { free ->
                    TextButton(onClick = { at = free }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.use_free_slot, free)) }
                }
                Text(stringResource(R.string.apply_to), style = MaterialTheme.typography.titleSmall)
                Choices(
                    listOf(
                        EditScope.THIS_DAY to stringResource(R.string.only_this_day),
                        EditScope.FUTURE to stringResource(R.string.this_and_future),
                        EditScope.WEEKDAY to stringResource(R.string.every_weekday, weekday)
                    ), scope, { scope = it }
                )
                if (scope != EditScope.THIS_DAY) Text(stringResource(R.string.lasting_hint), style = MaterialTheme.typography.bodySmall)
                if (task != null) {
                    TextButton(onClick = { onSave(edit(skip = true)) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.skip_task)) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = min != null && title.isNotBlank(), onClick = {
                onSave(edit(skip = false).let { if (task == null) it.copy(title = title.trim()) else it })
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
