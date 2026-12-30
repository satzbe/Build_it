package com.example.buildit.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.domain.AttachedFile
import com.example.buildit.domain.DayFact
import com.example.buildit.domain.HealthDay
import com.example.buildit.domain.quarterStart
import com.example.buildit.domain.PeriodStats
import com.example.buildit.domain.TargetValues
import com.example.buildit.domain.WeightGoal
import com.example.buildit.domain.WeightGoalLine
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.PeriodHeader
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.SettingsAction
import com.example.buildit.ui.common.pretty
import com.example.buildit.ui.common.short
import com.example.buildit.ui.today.KolamLoop
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

enum class Span { DAY, WEEK, MONTH, QUARTER, YEAR }

data class ProgressData(
    val span: Span,
    val start: LocalDate,
    val end: LocalDate,
    val today: LocalDate,
    val facts: List<DayFact>,
    val now: PeriodStats,
    val before: PeriodStats,
    val targets: TargetValues?,
    val weights: List<Pair<LocalDate, Float>>,
    val averages: List<Pair<LocalDate, Float>>,
    val goalLine: WeightGoalLine?,
    val goalDate: LocalDate?,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val dayTasks: List<DayTaskRow> = emptyList(),
    val note: String? = null,
    val spendingPaise: Long? = null,
    val dayFiles: List<AttachedFile> = emptyList(),
    val health: HealthDay? = null,
    /** The first plan day, while it is still ahead. Totals are hidden until then. */
    val startsOn: LocalDate? = null
)

class ProgressViewModel(container: AppContainer) : LoadViewModel<ProgressData>(container) {
    private var span = Span.WEEK
    private var anchor: LocalDate? = null

    init { start() }

    override suspend fun load(): ProgressData {
        val repository = container.repository
        val today = repository.today()
        val first = repository.firstDay()
        val day = anchor ?: maxOf(today, first)
        val (start, end) = range(day)
        val (oldStart, oldEnd) = range(start.minusDays(1))
        // Six days more, so the 7-day average is right from the first day shown.
        val facts = repository.facts(start.minusDays(6), end)
        val points = facts.mapNotNull { fact -> fact.weight?.let { fact.date to it } }
        val shown = facts.filter { it.date >= start }
        val settings = container.settings.current()
        val goalDate = settings.goalDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val dayData = if (span == Span.DAY) repository.day(day) else null
        val journal = if (dayData != null) repository.extras.journal(day) else null
        val dayTasks = dayData?.let { d ->
            d.tasks.map { task ->
                val tick = d.ticks[task.id]?.takeIf { it.done }
                DayTaskRow(
                    task.at, task.title, tick != null, tick?.didItDifferently == true,
                    journal?.taskNotes?.get(task.id), journal?.filesFor(task.id).orEmpty()
                )
            }
        }.orEmpty()
        return ProgressData(
            span, start, end, today, shown, PeriodStats.of(shown), PeriodStats.of(repository.facts(oldStart, oldEnd)),
            targets = when (span) {
                Span.WEEK -> repository.planFor(start).weeklyTargets(start)
                // A quarter has its own target for good days and strength sessions only.
                Span.QUARTER -> repository.planFor(start.plusDays(45)).quarters
                    .firstOrNull { start.plusDays(45) in it.start..it.end }
                    ?.let { TargetValues(goodDays = it.goodDays, strength = it.strength) }
                else -> null
            },
            weights = points.filter { it.first >= start },
            averages = PeriodStats.sevenDayAverage(points).filter { it.first >= start },
            goalLine = WeightGoal.line(settings.startWeightKg, settings.goalWeightKg, goalDate, first, start, end),
            goalDate = goalDate,
            canGoBack = start > first,
            canGoForward = end < repository.plans().last().end,
            dayTasks = dayTasks,
            note = dayData?.log?.note,
            spendingPaise = dayData?.log?.unplannedSpending,
            dayFiles = journal?.filesFor(null).orEmpty(),
            health = dayData?.health,
            startsOn = first.takeIf { today < it }
        )
    }

    private fun range(day: LocalDate): Pair<LocalDate, LocalDate> = when (span) {
        Span.DAY -> day to day
        Span.WEEK -> day.with(DayOfWeek.MONDAY).let { it to it.plusDays(6) }
        Span.MONTH -> day.withDayOfMonth(1).let { it to it.plusMonths(1).minusDays(1) }
        Span.QUARTER -> quarterStart(day).let { it to it.plusMonths(3).minusDays(1) }
        Span.YEAR -> LocalDate.of(day.year, 1, 1) to LocalDate.of(day.year, 12, 31)
    }

    fun show(newSpan: Span) {
        span = newSpan
        anchor = null
        reload()
    }

    fun openDay(date: LocalDate) {
        span = Span.DAY
        anchor = date
        reload()
    }

    fun move(data: ProgressData, forward: Boolean) {
        anchor = if (forward) data.end.plusDays(1) else data.start.minusDays(1)
        reload()
    }
}

@Composable
fun ProgressScreen(viewModel: ProgressViewModel, onSettings: () -> Unit = {}, onMoney: () -> Unit = {}) {
    val actions: @Composable RowScope.() -> Unit = {
        TextButton(onClick = onMoney) { Text(stringResource(R.string.money)) }
        SettingsAction(onSettings)
    }
    AppScreen(stringResource(R.string.nav_progress), actions = actions) { padding ->
        Loaded(viewModel) { data ->
            ScrollColumn(padding) {
                Choices(
                    listOf(
                        Span.DAY to stringResource(R.string.day),
                        Span.WEEK to stringResource(R.string.week),
                        Span.MONTH to stringResource(R.string.month),
                        Span.QUARTER to stringResource(R.string.quarter),
                        Span.YEAR to stringResource(R.string.year)
                    ),
                    data.span, viewModel::show
                )
                val title = when (data.span) {
                    Span.DAY -> data.start.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))
                    Span.WEEK -> "${data.start.short()} – ${data.end.short()}"
                    Span.MONTH -> data.start.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                    Span.QUARTER -> stringResource(
                        R.string.quarter_title, (data.start.monthValue - 1) / 3 + 1, data.start.year
                    )
                    Span.YEAR -> data.start.year.toString()
                }
                PeriodHeader(title, { viewModel.move(data, false) }, { viewModel.move(data, true) }, data.canGoBack, data.canGoForward)
                when (data.span) {
                    Span.DAY -> DaySection(data)
                    Span.WEEK -> WeekDays(data, viewModel::openDay)
                    Span.MONTH -> MonthCalendar(stringResource(R.string.days), data.start, data.facts, data.today, viewModel::openDay)
                    Span.QUARTER -> data.facts.groupBy { it.date.withDayOfMonth(1) }.forEach { (month, facts) ->
                        MonthCalendar(month.format(DateTimeFormatter.ofPattern("MMMM")), month, facts, data.today, viewModel::openDay)
                    }
                    Span.YEAR -> YearKolam(data.facts, data.now.goodDays, data.start.year)
                }
                data.startsOn?.let { Text(stringResource(R.string.numbers_from, it.pretty())) }
                val started = data.startsOn == null
                if (started && data.span != Span.DAY) Totals(data)
                if (started && (data.span == Span.MONTH || data.span == Span.QUARTER || data.span == Span.YEAR)) WeightSection(data)
                if (started && data.span == Span.MONTH) StepsSection(data.facts)
                Section(stringResource(R.string.money)) {
                    Text(stringResource(R.string.money_card))
                    Button(onClick = onMoney, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.open_money)) }
                }
            }
        }
    }
}

@Composable
private fun WeekDays(data: ProgressData, onDay: (LocalDate) -> Unit) = Section(stringResource(R.string.days)) {
    Row(Modifier.fillMaxWidth()) { data.facts.forEach { DayCell(it, data.today, onDay, Modifier.weight(1f), showName = true) } }
}

@Composable
private fun MonthCalendar(title: String, start: LocalDate, facts: List<DayFact>, today: LocalDate, onDay: (LocalDate) -> Unit) = Section(title) {
    Row(Modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach {
            Text(it.getDisplayName(TextStyle.NARROW, Locale.getDefault()), Modifier.weight(1f).clearAndSetSemantics {}, textAlign = TextAlign.Center)
        }
    }
    val cells: List<DayFact?> = List(start.dayOfWeek.value - 1) { null } + facts
    cells.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            (0..6).forEach { i ->
                val fact = week.getOrNull(i)
                if (fact == null) Spacer(Modifier.weight(1f)) else DayCell(fact, today, onDay, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayCell(fact: DayFact, today: LocalDate, onDay: (LocalDate) -> Unit, modifier: Modifier, showName: Boolean = false) {
    val good = stringResource(R.string.good_day)
    val off = stringResource(R.string.time_off)
    val spoken = fact.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) + when {
        fact.isGood -> ", $good"
        fact.isTimeOff -> ", $off"
        else -> ""
    }
    Column(
        modifier.heightIn(min = 56.dp).clickable { onDay(fact.date) }.semantics(mergeDescendants = true) { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        if (showName) Text(fact.date.format(DateTimeFormatter.ofPattern("EEE")), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall)
        Text(
            fact.date.dayOfMonth.toString(), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodyMedium,
            color = if (fact.date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        Box(Modifier.height(24.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            if (fact.isGood) KolamLoop(size = 22.dp, contentDescription = good) else if (fact.isTimeOff) Text("–")
        }
    }
}

/** The year as one kolam: 12 rows, one dot a day. Good days get a loop, neighbours are joined. */
@Composable
internal fun YearKolam(facts: List<DayFact>, goodDays: Int, year: Int) = Section(stringResource(R.string.year_kolam)) {
    val spoken = stringResource(R.string.year_kolam_spoken, goodDays, year)
    val loop = MaterialTheme.colorScheme.primary
    val dot = MaterialTheme.colorScheme.outline
    val good = facts.filter { it.isGood && !it.isWarmup }.map { it.date }.toSet()
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken }) {
        Column(Modifier.clearAndSetSemantics {}) {
            Month.entries.forEach {
                Box(Modifier.height(24.dp), contentAlignment = Alignment.CenterStart) {
                    Text(it.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Canvas(Modifier.weight(1f).height((24 * 12).dp)) {
            val stepX = size.width / 32f
            val stepY = size.height / 12f
            fun place(date: LocalDate) = Offset(stepX * date.dayOfMonth, stepY * (date.monthValue - 0.5f))
            val radius = minOf(stepX, stepY) * 0.42f
            facts.forEach { fact ->
                val center = place(fact.date)
                drawCircle(dot, radius * 0.28f, center)
                if (fact.date in good) {
                    drawCircle(loop, radius, center, style = Stroke(radius * 0.3f))
                    val next = fact.date.plusDays(1)
                    if (next in good && next.month == fact.date.month) {
                        drawLine(loop, center + Offset(radius, 0f), place(next) - Offset(radius, 0f), radius * 0.3f)
                    }
                }
            }
        }
    }
}

@Composable
private fun Totals(data: ProgressData) = Section(stringResource(R.string.totals)) {
    val before = stringResource(
        when (data.span) {
            Span.DAY -> R.string.day_before
            Span.WEEK -> R.string.last_week
            Span.MONTH -> R.string.last_month
            Span.QUARTER -> R.string.last_quarter
            Span.YEAR -> R.string.last_year
        }
    )
    val now = data.now
    val old = data.before
    TotalRow(stringResource(R.string.good_days), "${now.goodDays}", data.targets?.goodDays, before, "${old.goodDays}")
    TotalRow(stringResource(R.string.strength_sessions), "${now.strength}", data.targets?.strength, before, "${old.strength}")
    TotalRow(stringResource(R.string.study_hours), hours(now.studyMin), data.targets?.studyHours, before, hours(old.studyMin))
    TotalRow(stringResource(R.string.dsa_problems), "${now.dsa}", data.targets?.dsa, before, "${old.dsa}")
    TotalRow(stringResource(R.string.sql_problems), "${now.sql}", data.targets?.sql, before, "${old.sql}")
    val none = stringResource(R.string.no_data)
    TotalRow(stringResource(R.string.average_weight), kg(now.averageWeight) ?: none, null, before, kg(old.averageWeight) ?: none)
    TotalRow(
        stringResource(R.string.average_waist),
        now.averageWaist?.let { stringResource(R.string.inch_value, it) } ?: none,
        null, before, old.averageWaist?.let { stringResource(R.string.inch_value, it) } ?: none
    )
    TotalRow(stringResource(R.string.step_goal_days), "${now.stepDays}", data.targets?.stepDays, before, "${old.stepDays}")
    TotalRow(stringResource(R.string.average_steps), now.averageSteps?.toString() ?: none, null, before, old.averageSteps?.toString() ?: none)
    TotalRow(stringResource(R.string.average_water), now.averageWater?.let { "%.1f".format(it) } ?: none, null, before, old.averageWater?.let { "%.1f".format(it) } ?: none)
    TotalRow(stringResource(R.string.average_sleep), now.averageSleep?.let { "%.1f".format(it) } ?: none, null, before, old.averageSleep?.let { "%.1f".format(it) } ?: none)
    TotalRow(
        stringResource(R.string.unplanned_spending), stringResource(R.string.money_rupees, now.spendingPaise / 100), null,
        before, stringResource(R.string.money_rupees, old.spendingPaise / 100)
    )
}

@Composable
private fun TotalRow(label: String, value: String, target: Int?, beforeLabel: String, before: String) {
    val goal = target?.takeIf { it > 0 }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f))
            Text(if (goal != null) stringResource(R.string.value_of_target, value, goal) else value, style = MaterialTheme.typography.titleMedium)
        }
        Text(stringResource(R.string.field_value, beforeLabel, before), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun hours(minutes: Int) = "%.1f".format(minutes / 60f)
private fun kg(value: Float?) = value?.let { "%.1f kg".format(it) }

@Composable
private fun WeightSection(data: ProgressData) = Section(stringResource(R.string.weight_chart)) {
    if (data.weights.size < 3) {
        Text(stringResource(R.string.weight_need_more))
        return@Section
    }
    var tapped by remember(data.start) { mutableStateOf<Int?>(null) }
    val line = MaterialTheme.colorScheme.primary
    val points = MaterialTheme.colorScheme.outline
    val grid = MaterialTheme.colorScheme.outlineVariant
    val label = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurface)
    val measurer = rememberTextMeasurer()
    val goalLine = data.goalLine
    val spoken = when {
        goalLine == null -> stringResource(
            R.string.weight_spoken, data.averages.first().second, data.averages.last().second, data.start.short(), data.end.short()
        )
        data.goalDate != null -> stringResource(
            R.string.weight_spoken_goal_date,
            data.averages.first().second, data.averages.last().second, data.start.short(), data.end.short(),
            goalLine.fromKg, goalLine.toKg, data.goalDate.short()
        )
        else -> stringResource(
            R.string.weight_spoken_goal,
            data.averages.first().second, data.averages.last().second, data.start.short(), data.end.short(),
            goalLine.fromKg, goalLine.toKg
        )
    }
    val all = data.weights.map { it.second } + listOfNotNull(goalLine?.fromKg, goalLine?.toKg)
    val low = floor(all.min() - 0.5f)
    val high = ceil(all.max() + 0.5f)
    val days = ChronoUnit.DAYS.between(data.start, data.end).toFloat()

    Canvas(
        Modifier.fillMaxWidth().height(220.dp).semantics { contentDescription = spoken }
            .pointerInput(data) {
                val left = 44.dp.toPx()
                detectTapGestures { offset ->
                    val day = (offset.x - left) / (size.width - left) * days
                    tapped = data.weights.indices.minByOrNull { abs(ChronoUnit.DAYS.between(data.start, data.weights[it].first) - day) }
                }
            }
    ) {
        val left = 44.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        val top = 8.dp.toPx()
        fun x(date: LocalDate) = left + (size.width - left - 6.dp.toPx()) * ChronoUnit.DAYS.between(data.start, date) / days
        fun y(value: Float) = bottom - (bottom - top) * (value - low) / (high - low)
        (0..4).forEach { i ->
            val value = low + (high - low) * i / 4
            drawLine(grid, Offset(left, y(value)), Offset(size.width, y(value)))
            drawText(measurer, "%.1f".format(value), Offset(0f, (y(value) - 8.dp.toPx()).coerceAtLeast(0f)), label)
        }
        listOf(data.start, data.start.plusDays((days / 2).toLong())).forEach { drawText(measurer, it.short(), Offset(x(it), bottom + 4.dp.toPx()), label, maxLines = 1, softWrap = false) }
        goalLine?.let {
            drawLine(
                points, Offset(x(it.fromDate), y(it.fromKg)), Offset(x(it.toDate), y(it.toKg)),
                2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f))
            )
        }
        data.weights.forEachIndexed { i, (date, value) -> drawCircle(if (i == tapped) line else points, (if (i == tapped) 5 else 3).dp.toPx(), Offset(x(date), y(value))) }
        data.averages.zipWithNext { a, b ->
            // More than a week without a reading is a gap, not a line.
            if (ChronoUnit.DAYS.between(a.first, b.first) <= 7) drawLine(line, Offset(x(a.first), y(a.second)), Offset(x(b.first), y(b.second)), 3.dp.toPx())
        }
    }
    val chosen = tapped?.let { data.weights.getOrNull(it) }
    Text(
        if (chosen != null) stringResource(R.string.weight_on_day, chosen.first.short(), chosen.second) else stringResource(R.string.weight_legend),
        style = MaterialTheme.typography.bodySmall
    )
}
