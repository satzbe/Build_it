package com.example.buildit.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.domain.ExerciseKind
import com.example.buildit.domain.ExerciseMatch
import com.example.buildit.domain.HealthType
import com.example.buildit.domain.SleepSpan
import com.example.buildit.domain.WaterGoal
import com.example.buildit.ui.common.TimeField
import com.example.buildit.ui.common.NumberDialog
import com.example.buildit.ui.common.Section

/**
 * Water, steps and sleep for one day, from what was typed or from Health Connect. They sit beside the
 * ticks and never count towards a good day.
 */
@Composable
internal fun HealthCard(state: TodayUiState.Content, viewModel: TodayViewModel) = Section(stringResource(R.string.health_title)) {
    val log = state.dayLog
    val health = state.health
    val canEdit = state.canEdit && state.date <= state.today
    var typing by rememberSaveable(state.date.toString()) { mutableStateOf(false) }
    var timing by rememberSaveable(state.date.toString()) { mutableStateOf(false) }

    /** What an empty value means: nothing typed, no permission for it, or nothing recorded. */
    @Composable
    fun missing(type: HealthType?) = stringResource(
        when {
            type == null || state.healthTypes.isEmpty() -> R.string.not_entered
            type in state.healthTypes -> R.string.no_data
            else -> R.string.not_connected
        }
    )

    @Composable
    fun row(label: String, value: String?, type: HealthType?, goal: String?, step: Float, change: (Int) -> Unit) {
        val shown = value ?: missing(type)
        val text = if (goal != null) stringResource(R.string.of_goal, shown, goal) else shown
        if (canEdit) StepperRow(label, text, step, { change(-1) }, { change(1) })
        else Text(stringResource(R.string.field_value, label, text))
    }

    @Composable
    fun source(typed: Any?, recorded: Any?) {
        if (typed == null && recorded != null) Text(stringResource(R.string.from_health_connect), style = MaterialTheme.typography.bodySmall)
    }

    val water = log?.waterGlasses
    val waterGoal = state.settings.waterGoal(state.latestWeightKg)
    row(
        stringResource(R.string.water_label), water?.let { stringResource(R.string.ml_value, WaterGoal.ml(it)) }, null,
        stringResource(R.string.ml_value, WaterGoal.ml(waterGoal)), 1f
    ) { viewModel.setWater((water ?: 0) + it) }
    Text(stringResource(R.string.glass_hint, WaterGoal.GLASS_ML), style = MaterialTheme.typography.bodySmall)
    val steps = log?.steps ?: health?.steps?.toInt()
    row(stringResource(R.string.steps_label), steps?.toString(), HealthType.STEPS, state.stepGoal?.toString(), 500f) {
        viewModel.setSteps((steps ?: 0) + it * 500)
    }
    source(log?.steps, health?.steps)
    if (canEdit) {
        TextButton(onClick = { typing = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.type_steps)) }
    }
    val sleep = log?.sleepHours ?: health?.sleepHours
    row(
        stringResource(R.string.sleep_label), sleep?.let { "%.1f".format(it) }, HealthType.SLEEP,
        stringResource(R.string.hours_value, "%.1f".format(state.settings.sleepGoalHours)), 0.5f
    ) { viewModel.setSleep(if (sleep == null) state.settings.sleepGoalHours else sleep + it * 0.5f) }
    source(log?.sleepHours, health?.sleepHours)
    if (canEdit) {
        val bed = state.settings.bedTime
        val wake = state.settings.wakeTime
        if (sleep == null && bed != null && wake != null) {
            TextButton(onClick = { viewModel.setSleepTimes(bed, wake) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.sleep_same, bed, wake))
            }
        }
        TextButton(onClick = { timing = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.sleep_enter_times)) }
    }
    if (timing) SleepDialog(state.settings.bedTime ?: "23:00", state.settings.wakeTime ?: "07:00", { timing = false }, viewModel::setSleepTimes)

    if (state.healthTypes.isNotEmpty()) {
        val weight = state.latestWeightKg?.let { stringResource(R.string.kg_value, it) } ?: missing(HealthType.WEIGHT)
        Text(stringResource(R.string.field_value, stringResource(R.string.latest_weight), weight))
    }
    val session = health?.exercises?.filter { it.minutes >= ExerciseMatch.MIN_MINUTES }?.maxByOrNull { it.minutes }
    if (session != null) {
        val kind = stringResource(
            when (session.kind) {
                ExerciseKind.STRENGTH -> R.string.exercise_strength
                ExerciseKind.CARDIO -> R.string.exercise_cardio
                ExerciseKind.OTHER -> R.string.exercise_other
            }
        )
        Text(stringResource(R.string.exercise_recorded, kind, session.minutes))
        // Recorded but not ticked: the type did not fit, or the tick was removed. Only suggest it.
        val task = ExerciseMatch.trainingTask(state.tasks)
        if (task != null && state.ticks[task.id]?.done != true) {
            Text(stringResource(R.string.exercise_suggestion, task.title), style = MaterialTheme.typography.bodySmall)
        }
    }

    if (typing) {
        NumberDialog(stringResource(R.string.steps_label), (steps ?: 0).toString(), { typing = false }) { viewModel.setSteps(it.toInt()) }
    }
}

/** Two times are easier to remember than a number of hours. */
@Composable
private fun SleepDialog(usualBed: String, usualWake: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var bed by rememberSaveable { mutableStateOf(usualBed) }
    var wake by rememberSaveable { mutableStateOf(usualWake) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_label)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeField(stringResource(R.string.went_to_bed), bed) { bed = it }
                TimeField(stringResource(R.string.woke_up), wake) { wake = it }
                Text(stringResource(R.string.hours_value, "%.1f".format(SleepSpan.hours(bed, wake))))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(bed, wake); onDismiss() }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
