package com.example.buildit.ui.reviews

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.domain.DayFact
import com.example.buildit.domain.PeriodStats
import com.example.buildit.domain.ReviewPeriod
import com.example.buildit.domain.ReviewType
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.progress.YearKolam

data class Result(val label: Int, val done: Int, val target: Int)

/** What only the yearly review shows. */
data class YearData(
    val year: Int,
    val facts: List<DayFact>,
    val goodDays: Int,
    val firstWeight: Float?,
    val lastWeight: Float?,
    val goalsDone: List<String>,
    val nextGoals: List<String>
)

/** The period's numbers against its targets. A month has no target of its own. */
internal suspend fun results(container: AppContainer, period: ReviewPeriod, now: PeriodStats): List<Result> {
    val plan = container.repository.planFor(period.start)
    val quarters = plan.quarters
    return when (period.type) {
        ReviewType.WEEK -> plan.weeklyTargets(period.start)?.let {
            listOf(
                Result(R.string.good_days, now.goodDays, it.goodDays),
                Result(R.string.strength_sessions, now.strength, it.strength),
                Result(R.string.step_goal_days, now.stepDays, it.stepDays),
                Result(R.string.study_hours, now.studyMin / 60, it.studyHours),
                Result(R.string.dsa_problems, now.dsa, it.dsa),
                Result(R.string.sql_problems, now.sql, it.sql)
            )
        }.orEmpty()
        ReviewType.MONTH -> emptyList()
        ReviewType.QUARTER -> quarters.firstOrNull { period.end in it.start..it.end }?.let {
            listOf(Result(R.string.good_days, now.goodDays, it.goodDays), Result(R.string.strength_sessions, now.strength, it.strength))
        }.orEmpty()
        ReviewType.YEAR -> listOf(
            Result(R.string.good_days, now.goodDays, quarters.sumOf { it.goodDays }),
            Result(R.string.strength_sessions, now.strength, quarters.sumOf { it.strength }),
            Result(R.string.dsa_problems, now.dsa, quarters.lastOrNull()?.dsaTotalByEnd ?: 0),
            Result(R.string.sql_problems, now.sql, quarters.lastOrNull()?.sqlTotalByEnd ?: 0)
        )
    }.filter { it.target > 0 }
}

internal suspend fun yearData(container: AppContainer, period: ReviewPeriod, now: PeriodStats): YearData {
    val repository = container.repository
    val facts = repository.facts(period.start, period.end)
    val weights = facts.mapNotNull { it.weight }
    val plan = repository.planFor(period.end)
    return YearData(
        period.end.year, facts, now.goodDays, weights.firstOrNull(), weights.lastOrNull(),
        repository.goals(plan).filter { it.completed }.map { it.title },
        repository.extras.nextGoals(period.end.year)
    )
}

@Composable
internal fun ResultsSection(results: List<Result>) {
    if (results.isEmpty()) return
    Section(stringResource(R.string.against_targets)) {
        results.forEach { Text(stringResource(R.string.field_value, stringResource(it.label), stringResource(R.string.value_of_target, it.done.toString(), it.target))) }
    }
}

@Composable
internal fun YearSection(year: YearData, onNextGoals: (List<String>) -> Unit) {
    YearKolam(year.facts, year.goodDays, year.year)
    Section(stringResource(R.string.year_weight)) {
        if (year.firstWeight == null || year.lastWeight == null) Text(stringResource(R.string.no_data))
        else Text(stringResource(R.string.first_and_last_weight, year.firstWeight, year.lastWeight))
    }
    Section(stringResource(R.string.goals_finished)) {
        if (year.goalsDone.isEmpty()) Text(stringResource(R.string.goals_finished_none))
        year.goalsDone.forEach { Text(stringResource(R.string.bullet_item, it)) }
    }
    Section(stringResource(R.string.next_goals)) {
        Text(stringResource(R.string.next_goals_explain))
        var one by rememberSaveable { mutableStateOf(year.nextGoals.getOrElse(0) { "" }) }
        var two by rememberSaveable { mutableStateOf(year.nextGoals.getOrElse(1) { "" }) }
        var three by rememberSaveable { mutableStateOf(year.nextGoals.getOrElse(2) { "" }) }
        fun save() = onNextGoals(listOf(one, two, three))
        listOf<Triple<Int, String, (String) -> Unit>>(
            Triple(1, one, { one = it }), Triple(2, two, { two = it }), Triple(3, three, { three = it })
        ).forEach { (number, value, set) ->
            OutlinedTextField(
                value, { set(it.take(120)); save() },
                label = { Text(stringResource(R.string.next_goal_number, number)) }, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
