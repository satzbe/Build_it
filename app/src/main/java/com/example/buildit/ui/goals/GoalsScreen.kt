package com.example.buildit.ui.goals

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.data.PlanInfo
import com.example.buildit.data.RewardJson
import com.example.buildit.data.db.GoalEntity
import com.example.buildit.domain.GoalLink
import com.example.buildit.domain.GoalRules
import com.example.buildit.domain.LinkedGoals
import com.example.buildit.domain.HalfYearTarget
import com.example.buildit.domain.Pace
import com.example.buildit.domain.PeriodStats
import com.example.buildit.domain.QuarterTarget
import com.example.buildit.domain.ShortGoals
import com.example.buildit.domain.TargetsCalculator
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.SettingsAction
import com.example.buildit.ui.common.pretty
import com.example.buildit.ui.common.short
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

data class TargetLine(val label: Int, val done: Int, val target: Int, val pace: Pace)
data class QuarterGoals(val quarter: QuarterTarget, val isCurrent: Boolean, val goals: List<GoalEntity>, val showWhy: Set<String>)

data class GoalsData(
    val plan: PlanInfo,
    val weekEnd: LocalDate,
    val week: List<TargetLine>,
    val half: HalfYearTarget?,
    val daysLeftInHalf: Long,
    val halfLines: List<TargetLine>,
    val quarter: QuarterTarget?,
    val daysLeftInQuarter: Long,
    val quarterLines: List<TargetLine>,
    val year: List<TargetLine>,
    val quarters: List<QuarterGoals>,
    val yearGoodDays: Int,
    val rewards: List<RewardJson>,
    val goalReached: Celebration.Goal?,
    val rewardReached: Celebration.Reward?,
    /** Latest weight and recent average steps, for linked goals. Null when not known yet. */
    val weightNow: Float?,
    val stepsNow: Int?,
    val treat: String?,
    val weekKey: String,
    val weekGoals: List<GoalEntity>,
    val monthKey: String,
    val monthGoals: List<GoalEntity>,
    /** The first plan day, while it is still ahead. Targets are hidden until then. */
    val startsOn: LocalDate?
)

class GoalsViewModel(container: AppContainer) : LoadViewModel<GoalsData>(container) {
    private val targets = TargetsCalculator()
    /** The goal just ticked. Rewards are remembered in the database instead, so they show once. */
    private var reachedGoal: Celebration.Goal? = null

    init { start() }

    override suspend fun load(): GoalsData {
        val repository = container.repository
        val today = repository.today()
        val plan = repository.planFor(today)
        val day = today.coerceIn(plan.start, plan.end)
        val facts = repository.facts(plan.start, plan.end)

        val monday = day.with(DayOfWeek.MONDAY)
        val sunday = monday.plusDays(6)
        val weekStats = PeriodStats.of(repository.facts(monday, sunday))
        val week = repository.planFor(monday).weeklyTargets(monday)?.let { goal ->
            listOf(
                Triple(R.string.good_days, weekStats.goodDays, goal.goodDays),
                Triple(R.string.strength_sessions, weekStats.strength, goal.strength),
                Triple(R.string.study_hours, weekStats.studyMin / 60, goal.studyHours),
                Triple(R.string.dsa_problems, weekStats.dsa, goal.dsa),
                Triple(R.string.sql_problems, weekStats.sql, goal.sql)
            ).filter { it.third > 0 }.map { (label, done, target) -> TargetLine(label, done, target, targets.pace(done, target, monday, sunday, today)) }
        }.orEmpty()

        val half = targets.halfYearFor(day, plan.quarters)
        val halfLines = half?.let { h ->
            val inHalf = PeriodStats.of(facts.filter { it.date in h.start..h.end })
            val sofar = PeriodStats.of(facts.filter { it.date <= h.end })
            val before = plan.quarters.lastOrNull { it.end < h.start }
            fun line(label: Int, done: Int, target: Int, startValue: Int = 0) =
                TargetLine(label, done, target, targets.pace(done, target, h.start, h.end, today, startValue))
            listOf(
                line(R.string.good_days, inHalf.goodDays, h.goodDays),
                line(R.string.strength_sessions, inHalf.strength, h.strength),
                line(R.string.dsa_total, sofar.dsa, h.dsaTotalByEnd, before?.dsaTotalByEnd ?: 0),
                line(R.string.sql_total, sofar.sql, h.sqlTotalByEnd, before?.sqlTotalByEnd ?: 0)
            ).filter { it.target > 0 }
        }.orEmpty()

        val quarter = targets.quarterFor(day, plan.quarters)
        val quarterLines = quarter?.let { q ->
            val inQuarter = PeriodStats.of(facts.filter { it.date in q.start..q.end })
            val sofar = PeriodStats.of(facts.filter { it.date <= q.end })
            val before = plan.quarters.lastOrNull { it.end < q.start }
            fun line(label: Int, done: Int, target: Int, startValue: Int = 0) =
                TargetLine(label, done, target, targets.pace(done, target, q.start, q.end, today, startValue))
            listOf(
                line(R.string.good_days, inQuarter.goodDays, q.goodDays),
                line(R.string.strength_sessions, inQuarter.strength, q.strength),
                line(R.string.dsa_total, sofar.dsa, q.dsaTotalByEnd, before?.dsaTotalByEnd ?: 0),
                line(R.string.sql_total, sofar.sql, q.sqlTotalByEnd, before?.sqlTotalByEnd ?: 0)
            ).filter { it.target > 0 }
        }.orEmpty()

        val total = PeriodStats.of(facts)
        val last = plan.quarters.lastOrNull()
        val year = if (last == null) emptyList() else listOf(
            Triple(R.string.good_days, total.goodDays, plan.quarters.sumOf { it.goodDays }),
            Triple(R.string.strength_sessions, total.strength, plan.quarters.sumOf { it.strength }),
            Triple(R.string.dsa_problems, total.dsa, last.dsaTotalByEnd),
            Triple(R.string.sql_problems, total.sql, last.sqlTotalByEnd)
        ).filter { it.third > 0 }.map { (label, done, target) ->
            // Early quarters carry more problems than late ones, so the year only says done or not.
            TargetLine(label, done, target, if (done >= target) Pace.Done else Pace.OnPace)
        }

        val stepsFilled = facts.filter { it.date <= today }.mapNotNull { it.steps }
        val weightNow = repository.lastWeight(today.plusDays(1))
        val goals = tickReached(repository.goals(plan).filter { !it.archived }, weightNow, stepsFilled)
        val lastWeek = PeriodStats.of(repository.facts(monday.minusWeeks(1), monday.minusDays(1)))
        val lastTarget = repository.planFor(monday.minusWeeks(1)).weeklyTargets(monday.minusWeeks(1))?.goodDays?.takeIf { it > 0 } ?: 5
        // A small treat after a good week, taken in turn from the interests.
        val treat = repository.extras.interests().takeIf { it.isNotEmpty() && lastWeek.goodDays >= lastTarget }
            ?.let { it[(monday.toEpochDay() / 7).mod(it.size)] }
        val behind = quarterLines.any { it.pace is Pace.Behind }
        val newReward = GoalRules.newRewards(total.goodDays, plan.library.rewards.map { it.goodDays }, repository.celebratedRewards(plan.id))
            .lastOrNull()?.let { days -> Celebration.Reward(days, plan.library.rewards.first { it.goodDays == days }.title) }
        return GoalsData(
            plan, sunday, week,
            half, half?.let { ChronoUnit.DAYS.between(today, it.end).coerceAtLeast(0) } ?: 0, halfLines,
            quarter, quarter?.let { ChronoUnit.DAYS.between(today, it.end).coerceAtLeast(0) } ?: 0, quarterLines, year,
            plan.quarters.map { q ->
                val mine = goals.filter { it.quarterId == q.id }
                val slipping = mine.filter { GoalRules.showWhy(it.completed, q, today, q == quarter && behind) }
                QuarterGoals(q, q == quarter, mine, slipping.map { it.id }.toSet())
            },
            total.goodDays, plan.library.rewards, reachedGoal, newReward,
            weightNow, LinkedGoals.recentSteps(stepsFilled), treat,
            ShortGoals.weekKey(today), goals.filter { it.quarterId == ShortGoals.weekKey(today) },
            ShortGoals.monthKey(today), goals.filter { it.quarterId == ShortGoals.monthKey(today) },
            plan.start.takeIf { today < it }
        )
    }

    private suspend fun tickReached(goals: List<GoalEntity>, weight: Float?, steps: List<Int>): List<GoalEntity> {
        val start = container.settings.current().startWeightKg
        return goals.map { goal ->
            val target = goal.targetValue
            val reached = !goal.completed && target != null && when (GoalLink.of(goal.category)) {
                GoalLink.MANUAL -> false
                GoalLink.WEIGHT -> LinkedGoals.weightReached(start, weight, target)
                GoalLink.STEPS -> LinkedGoals.stepsReached(steps, target.toInt())
            }
            if (!reached) return@map goal
            // Saved once, so it stays reached even if the number moves back later.
            reachedGoal = Celebration.Goal(goal.id, goal.title)
            goal.copy(completed = true).also { container.repository.saveGoal(it) }
        }
    }

    fun toggle(goal: GoalEntity) = write {
        reachedGoal = if (goal.completed) null else Celebration.Goal(goal.id, goal.title)
        container.repository.saveGoal(goal.copy(completed = !goal.completed))
    }

    fun dismissGoal() {
        reachedGoal = null
        reload()
    }

    // Every reward earned so far counts as seen, so they do not queue up.
    fun dismissReward(data: GoalsData) = write {
        container.repository.markRewardsCelebrated(data.plan.id, data.rewards.map { it.goodDays }.filter { it <= data.yearGoodDays })
    }
    fun save(goal: GoalEntity) = write { container.repository.saveGoal(goal) }
    fun new(plan: PlanInfo, quarterId: String) = GoalEntity(
        "${plan.id}:${UUID.randomUUID()}", "", "must_finish", planId = plan.id, quarterId = quarterId, sortOrder = 100
    )
}

@Composable
fun GoalsScreen(viewModel: GoalsViewModel, onSettings: () -> Unit = {}, onReviews: () -> Unit) {
    var editing by remember { mutableStateOf<GoalEntity?>(null) }
    AppScreen(stringResource(R.string.nav_goals), actions = { SettingsAction(onSettings) }) { padding ->
        Loaded(viewModel) { data ->
            ScrollColumn(padding) {
                data.rewardReached?.let { CelebrationCard(it) { viewModel.dismissReward(data) } }
                data.treat?.let { Section(stringResource(R.string.treat_heading)) { Text(stringResource(R.string.treat_text, it)) } }
                Button(onClick = onReviews, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.reviews)) }
                val started = data.startsOn == null
                data.startsOn?.let { Text(stringResource(R.string.numbers_from, it.pretty())) }
                // A plan without targets shows no empty cards.
                if (started && data.week.isNotEmpty()) Section(stringResource(R.string.week_targets, data.weekEnd.short())) { data.week.forEach { TargetRow(it) } }
                data.half?.takeIf { started && data.halfLines.isNotEmpty() }?.let { half ->
                    Section(stringResource(if (half.firstHalf) R.string.first_half else R.string.second_half, data.plan.end.year)) {
                        Text(stringResource(R.string.days_left, data.daysLeftInHalf, half.end.pretty()), style = MaterialTheme.typography.bodySmall)
                        data.halfLines.forEach { TargetRow(it) }
                    }
                }
                data.quarter?.takeIf { started && data.quarterLines.isNotEmpty() }?.let { quarter ->
                    Section(quarter.title) {
                        Text(stringResource(R.string.days_left, data.daysLeftInQuarter, quarter.end.pretty()), style = MaterialTheme.typography.bodySmall)
                        data.quarterLines.forEach { TargetRow(it) }
                    }
                }
                OwnGoals(R.string.own_week_goals, data.weekKey, data.weekGoals, data, viewModel) { editing = it }
                OwnGoals(R.string.own_month_goals, data.monthKey, data.monthGoals, data, viewModel) { editing = it }
                // The current quarter first, then the rest in order.
                data.quarters.sortedByDescending { it.isCurrent }.forEach { group ->
                    Section(stringResource(R.string.must_finish, group.quarter.title)) {
                        group.goals.forEach { goal ->
                            GoalRow(goal, goal.id in group.showWhy, linkedLine(goal, data), { viewModel.toggle(goal) }, { editing = goal })
                            // Under the goal just ticked, so it is seen without scrolling.
                            data.goalReached?.takeIf { it.id == goal.id }?.let { CelebrationCard(it) { viewModel.dismissGoal() } }
                        }
                        TextButton(onClick = { editing = viewModel.new(data.plan, group.quarter.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.add_goal))
                        }
                    }
                }
                if (started && data.year.isNotEmpty()) Section(stringResource(R.string.whole_year, data.plan.title)) { data.year.forEach { TargetRow(it, showPace = it.pace == Pace.Done) } }
                if (data.rewards.isNotEmpty()) {
                    Section(stringResource(R.string.rewards)) {
                        data.rewards.forEach { reward ->
                            val reached = data.yearGoodDays >= reward.goodDays
                            Text(
                                stringResource(if (reached) R.string.reward_reached else R.string.reward_waiting, reward.goodDays, reward.title),
                                color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
    editing?.let { goal -> GoalEditor(goal, { editing = null }) { viewModel.save(it); editing = null } }
}

/** The user's own goals for this week or this month. */
@Composable
private fun OwnGoals(title: Int, key: String, goals: List<GoalEntity>, data: GoalsData, viewModel: GoalsViewModel, onEdit: (GoalEntity) -> Unit) {
    Section(stringResource(title)) {
        goals.forEach { goal ->
            GoalRow(goal, false, linkedLine(goal, data), { viewModel.toggle(goal) }, { onEdit(goal) })
            data.goalReached?.takeIf { it.id == goal.id }?.let { CelebrationCard(it) { viewModel.dismissGoal() } }
        }
        TextButton(onClick = { onEdit(viewModel.new(data.plan, key)) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.add_goal))
        }
    }
}

@Composable
private fun TargetRow(line: TargetLine, showPace: Boolean = true) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(line.label), Modifier.weight(1f))
            Text(stringResource(R.string.value_of_target, line.done.toString(), line.target), style = MaterialTheme.typography.titleMedium)
        }
        if (showPace) Text(
            when (val pace = line.pace) {
                Pace.Done -> stringResource(R.string.pace_done)
                Pace.OnPace -> stringResource(R.string.pace_on)
                is Pace.Behind -> stringResource(R.string.pace_behind, pace.by)
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun linkedLine(goal: GoalEntity, data: GoalsData): String? {
    val target = goal.targetValue ?: return null
    return when (GoalLink.of(goal.category)) {
        GoalLink.MANUAL -> null
        GoalLink.WEIGHT -> data.weightNow?.let { stringResource(R.string.goal_weight_now, it, target) }
            ?: stringResource(R.string.goal_weight_none, target)
        GoalLink.STEPS -> data.stepsNow?.let { stringResource(R.string.goal_steps_now, it, target.toInt()) }
            ?: stringResource(R.string.goal_steps_none, target.toInt())
    }
}
