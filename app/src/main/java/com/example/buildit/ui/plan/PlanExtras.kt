package com.example.buildit.ui.plan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.data.PlanInfo
import com.example.buildit.domain.PeriodStats
import com.example.buildit.domain.PlanRenewal
import com.example.buildit.domain.RenewalMode
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.ConfirmDialog
import com.example.buildit.ui.common.DateField
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.pretty
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

// ---- Sunday prep and shopping ----

data class Prep(val steps: List<String>, val shopping: List<String>, val monday: LocalDate, val ticked: Set<String>)

class PrepViewModel(container: AppContainer) : LoadViewModel<Prep>(container) {
    init { start() }

    override suspend fun load(): Prep {
        val library = container.repository.planFor(container.repository.today()).library
        val level = container.settings.current().kcalLevel
        val list = library.shoppingForTwo.firstOrNull { it.level == level } ?: library.shoppingForTwo.firstOrNull()
        // Sunday prep is for the week that starts the next day.
        val monday = container.repository.today().plusDays(1).with(java.time.DayOfWeek.MONDAY)
        return Prep(library.sundayPrep, list?.items.orEmpty(), monday, container.repository.extras.prepTicks(monday))
    }

    fun toggle(prep: Prep, item: String) = write { container.repository.extras.togglePrep(prep.monday, item)
    }
}

@Composable
fun PrepScreen(viewModel: PrepViewModel, onBack: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    AppScreen(stringResource(R.string.prep_title), onBack = onBack) { padding ->
        Loaded(viewModel) { prep ->
            ScrollColumn(padding) {
                Section(stringResource(R.string.prep_steps)) {
                    if (prep.steps.isEmpty()) Text(stringResource(R.string.nothing_yet))
                    prep.steps.forEach { step -> CheckRow(step, "s:" + step in prep.ticked) { viewModel.toggle(prep, "s:" + step) } }
                }
                Section(stringResource(R.string.shopping_list)) {
                    if (prep.shopping.isEmpty()) Text(stringResource(R.string.nothing_yet))
                    prep.shopping.forEach { item -> CheckRow(item, "b:" + item in prep.ticked) { viewModel.toggle(prep, "b:" + item) } }
                    Button(onClick = { clipboard.setText(AnnotatedString(prep.shopping.joinToString("\n"))) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.copy_list))
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox) { onToggle() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text, Modifier.padding(start = 12.dp))
    }
}

// ---- Time off ----

data class TimeOffRange(val from: LocalDate, val to: LocalDate)

class TimeOffViewModel(container: AppContainer) : LoadViewModel<List<TimeOffRange>>(container) {
    val today: LocalDate = container.repository.today()

    init { start() }

    override suspend fun load(): List<TimeOffRange> {
        val ranges = mutableListOf<TimeOffRange>()
        container.repository.timeOff().forEach { day ->
            val last = ranges.lastOrNull()
            if (last != null && last.to.plusDays(1) == day) ranges[ranges.lastIndex] = last.copy(to = day) else ranges += TimeOffRange(day, day)
        }
        return ranges.reversed()
    }

    fun add(from: LocalDate, to: LocalDate) = write { container.repository.setTimeOff(from, to, off = true) }
    fun remove(range: TimeOffRange) = write { container.repository.setTimeOff(range.from, range.to, off = false) }
}

@Composable
fun TimeOffScreen(viewModel: TimeOffViewModel, onBack: () -> Unit) {
    var from by remember { mutableStateOf(viewModel.today) }
    var to by remember { mutableStateOf(viewModel.today) }
    AppScreen(stringResource(R.string.time_off), onBack = onBack) { padding ->
        Loaded(viewModel) { ranges ->
            ScrollColumn(padding) {
                Text(stringResource(R.string.time_off_explain))
                DateField(stringResource(R.string.from_date), from) { from = it; if (to < it) to = it }
                DateField(stringResource(R.string.to_date), to) { to = it; if (from > it) from = it }
                // A year at most, so a wrong year in the picker can't fill the whole calendar.
                val tooLong = from.plusYears(1) < to
                Button(onClick = { viewModel.add(from, to) }, enabled = !tooLong, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.add_time_off))
                }
                ranges.forEach { range ->
                    Section(if (range.from == range.to) range.from.pretty() else "${range.from.pretty()} – ${range.to.pretty()}") {
                        TextButton(onClick = { viewModel.remove(range) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.remove)) }
                    }
                }
            }
        }
    }
}

// ---- My years ----

data class YearRow(val plan: PlanInfo, val goodDays: Int, val removable: Boolean)
data class Years(val rows: List<YearRow>, val earliestStart: LocalDate, val defaultStart: LocalDate)

class YearsViewModel(container: AppContainer) : LoadViewModel<Years>(container) {
    val busy = MutableStateFlow(false)
    val failed = MutableStateFlow(false)

    init { start() }

    override suspend fun load(): Years {
        val repository = container.repository
        val plans = repository.plans()
        val rows = plans.map { plan ->
            val end = minOf(plan.end, repository.today())
            val good = if (end < plan.start) 0 else PeriodStats.of(repository.facts(plan.start, end)).goodDays
            YearRow(plan, good, repository.canRemove(plan))
        }
        val lastEnd = plans.last().end
        return Years(rows.reversed(), lastEnd.plusDays(1), PlanRenewal.defaultStart(lastEnd, repository.today()))
    }

    fun renew(start: LocalDate, mode: RenewalMode, carryGoals: Boolean) {
        if (busy.value) return
        busy.value = true
        failed.value = false
        write {
            try {
                container.repository.renew(start, mode, carryGoals)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failed.value = true
            } finally {
                busy.value = false
            }
        }
    }

    fun remove(plan: PlanInfo) = write { container.repository.removeFuturePlan(plan) }
}

@Composable
fun YearsScreen(viewModel: YearsViewModel, onBack: () -> Unit) {
    val busy = viewModel.busy.collectAsState().value
    val failed = viewModel.failed.collectAsState().value
    var removing by remember { mutableStateOf<PlanInfo?>(null) }

    AppScreen(stringResource(R.string.my_years), onBack = onBack) { padding ->
        Loaded(viewModel) { years ->
            ScrollColumn(padding) {
                NewYearSection(years, busy, failed, viewModel::renew)
                years.rows.forEach { row ->
                    Section(row.plan.title) {
                        Text("${row.plan.start.pretty()} – ${row.plan.end.pretty()}")
                        Text(stringResource(R.string.good_days_count, row.goodDays))
                        if (row.removable) {
                            TextButton(onClick = { removing = row.plan }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.remove_plan)) }
                        }
                    }
                }
            }
        }
    }
    removing?.let { plan ->
        ConfirmDialog(
            stringResource(R.string.remove_plan), stringResource(R.string.remove_plan_text, plan.title), stringResource(R.string.remove),
            onDismiss = { removing = null }, onConfirm = { viewModel.remove(plan) }
        )
    }
}

@Composable
private fun NewYearSection(years: Years, busy: Boolean, failed: Boolean, onCreate: (LocalDate, RenewalMode, Boolean) -> Unit) {
    var start by remember(years.defaultStart) { mutableStateOf(years.defaultStart) }
    var mode by rememberSaveable { mutableStateOf(RenewalMode.START_OVER) }
    var carry by rememberSaveable { mutableStateOf(true) }
    val valid = start >= years.earliestStart

    Section(stringResource(R.string.next_year_title, start.year)) {
        Text(stringResource(R.string.next_year_text))
        listOf(
            Triple(RenewalMode.START_OVER, R.string.mode_start_over, R.string.mode_start_over_text),
            Triple(RenewalMode.KEEP_GOING, R.string.mode_keep_going, R.string.mode_keep_going_text)
        ).forEach { (value, title, text) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(mode == value, role = Role.RadioButton) { mode = value },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = mode == value, onClick = null)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(text), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        DateField(stringResource(R.string.start_date), start) { start = it }
        if (!valid) Text(stringResource(R.string.start_too_early, years.earliestStart.pretty()), color = MaterialTheme.colorScheme.primary)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(carry, role = Role.Checkbox) { carry = it },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = carry, onCheckedChange = null)
            Text(stringResource(R.string.carry_goals), Modifier.padding(start = 12.dp))
        }
        Button(onClick = { onCreate(start, mode, carry) }, enabled = valid && !busy, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (busy) R.string.making_plan else R.string.make_plan, start.year))
        }
        if (failed) Text(stringResource(R.string.renew_failed), color = MaterialTheme.colorScheme.primary)
    }
}
