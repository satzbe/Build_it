package com.example.buildit.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.domain.AttachedFile
import com.example.buildit.ui.common.AttachedFiles
import com.example.buildit.ui.common.Section

data class DayTaskRow(
    val at: String,
    val title: String,
    val isTicked: Boolean,
    val didItDifferently: Boolean,
    val note: String? = null,
    val files: List<AttachedFile> = emptyList()
)

/** A read-only look at one day: what was planned, ticked and logged. */
@Composable
fun DaySection(data: ProgressData) {
    val fact = data.facts.firstOrNull() ?: return
    val none = stringResource(R.string.no_data)
    Section(stringResource(R.string.day_summary)) {
        if (fact.isGood) Text(stringResource(R.string.good_day_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        if (fact.isWarmup) Text(stringResource(R.string.warm_up_day), style = MaterialTheme.typography.bodyMedium)
        if (fact.isTimeOff) Text(stringResource(R.string.time_off), style = MaterialTheme.typography.bodyMedium)
        DayLine(stringResource(R.string.ticks_count), fact.ticks.toString())
        DayLine(stringResource(R.string.strength_sessions), fact.strength.toString())
        DayLine(stringResource(R.string.study_minutes), stringResource(R.string.minutes_short, fact.totals.totalStudyMin))
        DayLine(stringResource(R.string.dsa_problems), fact.totals.totalDsa.toString())
        DayLine(stringResource(R.string.sql_problems), fact.totals.totalSql.toString())
        DayLine(stringResource(R.string.weight_label), fact.weight?.let { stringResource(R.string.kg_value, it) } ?: none)
        DayLine(stringResource(R.string.waist_label), fact.waist?.let { stringResource(R.string.inch_value, it) } ?: none)
        DayLine(stringResource(R.string.steps_label), fact.steps?.toString() ?: none)
        DayLine(stringResource(R.string.water_label), fact.waterGlasses?.let { stringResource(R.string.ml_value, com.example.buildit.domain.WaterGoal.ml(it)) } ?: none)
        DayLine(stringResource(R.string.sleep_label), fact.sleepHours?.let { stringResource(R.string.hours_value, "%.1f".format(it)) } ?: none)
        data.health?.let { health ->
            DayLine(stringResource(R.string.distance_label), health.distanceM?.let { stringResource(R.string.km_value, it / 1000) } ?: none)
            DayLine(stringResource(R.string.calories_burned_label), health.kcalBurned?.let { "%.0f".format(it) } ?: none)
            DayLine(stringResource(R.string.heart_rate_label), health.heartRate?.toString() ?: none)
            DayLine(stringResource(R.string.resting_heart_rate_label), health.restingHeartRate?.toString() ?: none)
            DayLine(
                stringResource(R.string.blood_pressure_label),
                if (health.systolic != null && health.diastolic != null) "${health.systolic}/${health.diastolic}" else none
            )
        }
        DayLine(
            stringResource(R.string.unplanned_spending),
            data.spendingPaise?.let { stringResource(R.string.money_rupees, it / 100) } ?: none
        )
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
            Text(stringResource(R.string.note_label), style = MaterialTheme.typography.bodyMedium)
            Text(data.note?.takeIf { it.isNotBlank() } ?: stringResource(R.string.no_note), style = MaterialTheme.typography.bodyMedium)
        }
        if (data.dayFiles.isNotEmpty()) AttachedFiles(data.dayFiles, onAttach = null, onRemove = null)
    }
    Section(stringResource(R.string.food)) {
        val meals = fact.mealSummary
        if (meals == null) {
            Text(none)
        } else {
            DayLine(
                stringResource(R.string.calories),
                stringResource(R.string.calories_of_planned, meals.caloriesTicked, meals.caloriesPlanned)
            )
            DayLine(
                stringResource(R.string.protein),
                stringResource(R.string.protein_of_planned, meals.proteinTicked, meals.proteinPlanned)
            )
        }
    }
    Section(stringResource(R.string.tasks_for_day)) {
        if (data.dayTasks.isEmpty()) {
            Text(stringResource(R.string.no_plan_for_day))
        } else {
            data.dayTasks.forEach { task ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.time_and_title, task.at, task.title))
                        if (task.didItDifferently) {
                            Text(
                                stringResource(R.string.did_it_differently),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (task.isTicked) Text(stringResource(R.string.done), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                task.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (task.files.isNotEmpty()) AttachedFiles(task.files, onAttach = null, onRemove = null)
            }
        }
    }
}

@Composable
private fun DayLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End)
    }
}
