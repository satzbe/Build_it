package com.example.buildit.ui.plan

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.data.MealOptionJson
import com.example.buildit.data.MealRules
import com.example.buildit.data.PlanCustom
import com.example.buildit.data.PlanFile
import com.example.buildit.data.PlanInfo
import com.example.buildit.data.QuarterNumbers
import com.example.buildit.data.RewardJson
import com.example.buildit.data.StepGoalJson
import com.example.buildit.data.TargetValuesJson
import com.example.buildit.data.WeeklyTargetsJson
import com.example.buildit.data.WorkoutJson
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.ConfirmDialog
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.pretty
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class CustomiseData(val plans: List<PlanInfo>, val plan: PlanInfo, val today: LocalDate)

sealed interface FileState {
    data object Idle : FileState
    data object Saved : FileState
    data object Added : FileState
    data class Ready(val file: PlanFile) : FileState
    data class Problem(val reason: String) : FileState
}

class CustomiseViewModel(container: AppContainer) : LoadViewModel<CustomiseData>(container) {
    private var chosen: String? = null
    val file = MutableStateFlow<FileState>(FileState.Idle)

    override suspend fun load(): CustomiseData {
        val plans = container.repository.plans()
        val today = container.repository.today()
        return CustomiseData(plans, plans.firstOrNull { it.id == chosen } ?: container.repository.planFor(today), today)
    }

    init { start() }

    fun show(planId: String) {
        chosen = planId
        reload()
    }

    fun change(plan: PlanInfo, change: (PlanCustom) -> PlanCustom) = write { container.repository.customise(plan.id, change) }
    fun reset(plan: PlanInfo) = write { container.repository.resetCustom(plan.id) }

    fun export(context: Context, uri: Uri, plan: PlanInfo) = working {
        val text = container.repository.exportPlanFile(plan.id)
        withContext(Dispatchers.IO) {
            (context.contentResolver.openOutputStream(uri, "wt") ?: error("No file")).use { it.write(text.toByteArray()) }
        }
        FileState.Saved
    }

    fun read(context: Context, uri: Uri) = working {
        val text = withContext(Dispatchers.IO) {
            (context.contentResolver.openInputStream(uri) ?: error("No file")).use { it.readBytes().decodeToString() }
        }
        FileState.Ready(container.repository.readPlanFile(text))
    }

    fun add(plan: PlanFile) = working {
        container.repository.addPlan(plan)
        FileState.Added
    }

    private fun working(block: suspend () -> FileState) = write {
        file.value = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FileState.Problem(e.message.orEmpty())
        }
    }
}

/** One dialog for every edit: a title and some labelled text boxes. Save is off until [valid] says yes. */
private data class Form(
    val title: String,
    val labels: List<String>,
    val values: List<String>,
    val numbers: Boolean = false,
    val valid: (List<String>) -> Boolean,
    val save: (List<String>) -> Unit
)

@Composable
private fun FormDialog(form: Form, onDismiss: () -> Unit) {
    var values by remember(form) { mutableStateOf(form.values) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(form.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                form.labels.forEachIndexed { i, label ->
                    OutlinedTextField(
                        values[i], { text -> values = values.toMutableList().also { it[i] = text.take(2000) } },
                        label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = if (form.numbers) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = form.valid(values), onClick = { form.save(values); onDismiss() }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

private fun lines(text: String) = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
private fun whole(text: String, range: IntRange = 0..100_000) = text.trim().toIntOrNull()?.takeIf { it in range }
private fun allWhole(values: List<String>) = values.all { whole(it) != null }

@Composable
private fun EditButton(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(text) }
}

@Composable
fun CustomiseScreen(viewModel: CustomiseViewModel, onBack: () -> Unit) {
    var form by remember { mutableStateOf<Form?>(null) }
    var resetting by remember { mutableStateOf<PlanInfo?>(null) }

    AppScreen(stringResource(R.string.customise), onBack = onBack) { padding ->
        Loaded(viewModel) { data ->
            ScrollColumn(padding) {
                Text(stringResource(R.string.customise_explain))
                if (data.plans.size > 1) Choices(data.plans.map { it.id to it.title }, data.plan.id, viewModel::show)
                Rules(data, viewModel) { form = it }
                Targets(data.plan, viewModel) { form = it }
                Rewards(data.plan, viewModel) { form = it }
                Meals(data.plan, viewModel) { form = it }
                Workouts(data.plan, viewModel) { form = it }
                Lists(data.plan, viewModel) { form = it }
                PlanFileSection(data.plan, viewModel)
                TextButton(onClick = { resetting = data.plan }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.reset_custom)) }
            }
        }
    }
    form?.let { FormDialog(it) { form = null } }
    resetting?.let { plan ->
        ConfirmDialog(
            stringResource(R.string.reset_custom), stringResource(R.string.reset_custom_text), stringResource(R.string.reset_custom),
            onDismiss = { resetting = null }, onConfirm = { viewModel.reset(plan) }
        )
    }
}

@Composable
private fun Rules(data: CustomiseData, viewModel: CustomiseViewModel, open: (Form) -> Unit) = Section(stringResource(R.string.rules_title)) {
    val plan = data.plan
    val from = maxOf(data.today, plan.start)
    val ticks = plan.ticksFor(from)
    val title = stringResource(R.string.good_day_ticks)
    Text(stringResource(R.string.good_day_ticks_text, ticks, from.pretty()))
    EditButton(stringResource(R.string.change_value, title)) {
        open(Form(title, listOf(title), listOf(ticks.toString()), numbers = true,
            valid = { whole(it[0], PlanCustom.MIN_TICKS..PlanCustom.MAX_TICKS) != null },
            save = { v -> viewModel.change(plan) { it.withTicks(from, v[0].trim().toInt()) } }))
    }
    val stepsTitle = stringResource(R.string.step_goals)
    val labels = plan.library.stepGoals.map { stringResource(R.string.from_value, LocalDate.parse(it.from).pretty()) }
    plan.library.stepGoals.forEachIndexed { i, goal -> Text(stringResource(R.string.field_value, labels[i], goal.steps.toString())) }
    if (labels.isNotEmpty()) EditButton(stringResource(R.string.change_value, stepsTitle)) {
        open(Form(stepsTitle, labels, plan.library.stepGoals.map { it.steps.toString() }, numbers = true, valid = ::allWhole,
            save = { v -> viewModel.change(plan) { c -> c.copy(stepGoals = plan.library.stepGoals.mapIndexed { i, g -> StepGoalJson(g.from, v[i].trim().toInt()) }) } }))
    }
}

@Composable
private fun Targets(plan: PlanInfo, viewModel: CustomiseViewModel, open: (Form) -> Unit) = Section(stringResource(R.string.targets_title)) {
    val labels = listOf(
        stringResource(R.string.good_days), stringResource(R.string.strength_sessions), stringResource(R.string.study_hours),
        stringResource(R.string.dsa_problems), stringResource(R.string.sql_problems)
    )
    fun values(t: TargetValuesJson) = listOf(t.goodDays, t.strength, t.studyHours, t.dsa, t.sql).map { it.toString() }
    fun target(v: List<String>, old: TargetValuesJson) = old.copy(
        goodDays = v[0].trim().toInt(), strength = v[1].trim().toInt(), studyHours = v[2].trim().toInt(), dsa = v[3].trim().toInt(), sql = v[4].trim().toInt()
    )
    plan.library.weeklyTargets?.let { weekly ->
        listOf(true to stringResource(R.string.weekly_first_half), false to stringResource(R.string.weekly_second_half)).forEach { (first, title) ->
            EditButton(title) {
                val old = if (first) weekly.untilJune30 else weekly.afterJune30
                open(Form(title, labels, values(old), numbers = true, valid = ::allWhole, save = { v ->
                    viewModel.change(plan) { it.copy(weeklyTargets = if (first) WeeklyTargetsJson(target(v, old), weekly.afterJune30) else WeeklyTargetsJson(weekly.untilJune30, target(v, old))) }
                }))
            }
        }
    }
    val quarterLabels = listOf(labels[0], labels[1], stringResource(R.string.dsa_total), stringResource(R.string.sql_total))
    plan.library.quarters.forEach { q ->
        EditButton(q.title) {
            open(Form(q.title, quarterLabels, listOf(q.goodDays, q.strengthSessions, q.dsaTotalByEnd, q.sqlTotalByEnd).map { it.toString() },
                numbers = true, valid = ::allWhole, save = { v ->
                    val n = v.map { it.trim().toInt() }
                    viewModel.change(plan) { it.copy(quarters = it.quarters + (q.id to QuarterNumbers(n[0], n[1], n[2], n[3]))) }
                }))
        }
    }
}

@Composable
private fun Rewards(plan: PlanInfo, viewModel: CustomiseViewModel, open: (Form) -> Unit) = Section(stringResource(R.string.rewards)) {
    val title = stringResource(R.string.rewards)
    val label = stringResource(R.string.rewards_format)
    fun parse(text: String): List<RewardJson>? {
        val parsed = lines(text).map { line ->
            val days = whole(line.substringBefore(' '), 1..400) ?: return null
            RewardJson(days, line.substringAfter(' ', "").trim().ifEmpty { return null })
        }
        return parsed.sortedBy { it.goodDays }
    }
    plan.library.rewards.forEach { Text(stringResource(R.string.reward_waiting, it.goodDays, it.title)) }
    EditButton(stringResource(R.string.change_value, title)) {
        open(Form(title, listOf(label), listOf(plan.library.rewards.joinToString("\n") { "${it.goodDays} ${it.title}" }),
            valid = { parse(it[0]) != null }, save = { v -> viewModel.change(plan) { it.copy(rewards = parse(v[0])) } }))
    }
}

private val WEEK = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

@Composable
private fun Meals(plan: PlanInfo, viewModel: CustomiseViewModel, open: (Form) -> Unit) = Section(stringResource(R.string.meals_title)) {
    var day by remember { mutableStateOf("mon") }
    var level by remember { mutableStateOf(plan.library.defaultMealLevel) }
    val keys = plan.library.meals.keys
    Choices(keys.map { it.substringBefore('.') }.distinct().sortedBy { WEEK.indexOf(it) }.map { it to it.replaceFirstChar(Char::uppercase) }, day) { day = it }
    Choices(listOf(2300, 2150, 2000).map { it to it.toString() }, level) { level = it }
    val labels = listOf(
        stringResource(R.string.meal_name), stringResource(R.string.meal_items), stringResource(R.string.meal_kcal), stringResource(R.string.meal_protein)
    )
    Text(stringResource(R.string.meal_floor_hint), style = MaterialTheme.typography.bodySmall)
    keys.filter { it.startsWith("$day.") }.forEach { key ->
        val meal = plan.library.meals.getValue(key).firstOrNull { it.level == level } ?: return@forEach
        fun changed(v: List<String>): List<MealOptionJson>? {
            val kcal = whole(v[2], 0..5000) ?: return null
            val protein = whole(v[3], 0..400) ?: return null
            if (v[0].isBlank()) return null
            val new = plan.library.meals.getValue(key).map {
                if (it.level == level) MealOptionJson(level, v[0].trim(), lines(v[1]), kcal, protein) else it
            }
            return new.takeIf { MealRules.allowed(plan.original.meals, plan.library.meals + (key to new)) }
        }
        EditButton(stringResource(R.string.meal_button, meal.summary, meal.kcal)) {
            open(Form(meal.summary, labels, listOf(meal.summary, meal.items.joinToString("\n"), meal.kcal.toString(), meal.proteinG.toString()),
                valid = { changed(it) != null },
                save = { v -> changed(v)?.let { new -> viewModel.change(plan) { it.copy(meals = it.meals + (key to new)) } } }))
        }
    }
}

@Composable
private fun Workouts(plan: PlanInfo, viewModel: CustomiseViewModel, open: (Form) -> Unit) = Section(stringResource(R.string.workouts_title)) {
    val labels = listOf(stringResource(R.string.task_title), stringResource(R.string.workout_steps))
    plan.library.workouts.forEach { (key, workout) ->
        EditButton(workout.title) {
            open(Form(workout.title, labels, listOf(workout.title, workout.steps.joinToString("\n")), valid = { it[0].isNotBlank() },
                save = { v -> viewModel.change(plan) { it.copy(workouts = it.workouts + (key to WorkoutJson(v[0].trim(), lines(v[1])))) } }))
        }
    }
}

@Composable
private fun Lists(plan: PlanInfo, viewModel: CustomiseViewModel, open: (Form) -> Unit) = Section(stringResource(R.string.prep_title)) {
    val label = stringResource(R.string.one_per_line)
    val prep = stringResource(R.string.prep_steps)
    EditButton(stringResource(R.string.change_value, prep)) {
        open(Form(prep, listOf(label), listOf(plan.library.sundayPrep.joinToString("\n")), valid = { true },
            save = { v -> viewModel.change(plan) { it.copy(sundayPrep = lines(v[0])) } }))
    }
    plan.library.shoppingForTwo.forEach { list ->
        val title = stringResource(R.string.shopping_level, list.level)
        EditButton(title) {
            open(Form(title, listOf(label), listOf(list.items.joinToString("\n")), valid = { true },
                save = { v -> viewModel.change(plan) { it.copy(shopping = it.shopping + (list.level to lines(v[0]))) } }))
        }
    }
}

@Composable
private fun PlanFileSection(plan: PlanInfo, viewModel: CustomiseViewModel) = Section(stringResource(R.string.plan_file)) {
    val context = LocalContext.current
    val state by viewModel.file.collectAsState()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(context.applicationContext, uri, plan)
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.read(context.applicationContext, uri)
    }
    Text(stringResource(R.string.plan_file_explain))
    EditButton(stringResource(R.string.plan_file_save, plan.title)) { save.launch("buildit-plan-${plan.title}.json") }
    Button(onClick = { load.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.plan_file_load))
    }
    when (val current = state) {
        FileState.Saved -> Text(stringResource(R.string.plan_file_saved), color = MaterialTheme.colorScheme.primary)
        FileState.Added -> Text(stringResource(R.string.plan_file_added), color = MaterialTheme.colorScheme.primary)
        is FileState.Problem -> Text(stringResource(R.string.plan_file_problem, current.reason), color = MaterialTheme.colorScheme.primary)
        is FileState.Ready -> ConfirmDialog(
            stringResource(R.string.plan_file_load),
            stringResource(
                R.string.plan_file_question, current.file.title,
                LocalDate.parse(current.file.library.start).pretty(), LocalDate.parse(current.file.library.end).pretty(), current.file.days.size
            ),
            stringResource(R.string.add_plan), onDismiss = { viewModel.file.value = FileState.Idle }, onConfirm = { viewModel.add(current.file) }
        )
        FileState.Idle -> Unit
    }
}
