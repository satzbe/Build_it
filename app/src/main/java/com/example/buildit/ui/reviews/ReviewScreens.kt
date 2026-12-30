package com.example.buildit.ui.reviews

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.data.db.ReviewEntity
import com.example.buildit.domain.PeriodStats
import com.example.buildit.domain.ReviewPeriod
import com.example.buildit.domain.ReviewSchedule
import com.example.buildit.domain.ReviewType
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.pretty
import com.example.buildit.ui.common.short
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun reviewTitle(type: ReviewType): String = stringResource(
    when (type) {
        ReviewType.WEEK -> R.string.review_week
        ReviewType.MONTH -> R.string.review_month
        ReviewType.QUARTER -> R.string.review_quarter
        ReviewType.YEAR -> R.string.review_year
    }
)

// ---- List ----

data class ReviewList(val open: List<ReviewPeriod>, val done: List<ReviewEntity>)

class ReviewListViewModel(container: AppContainer) : LoadViewModel<ReviewList>(container) {
    init { start() }

    override suspend fun load(): ReviewList {
        val all = container.repository.reviews()
        val done = all.filter { it.done }
        val ids = done.map { it.id }.toSet()
        val open = ReviewSchedule.available(container.repository.today(), container.repository.firstDay()).filter { it.id !in ids }
        // Started earlier and never finished: still here to complete.
        val drafts = all.filter { !it.done && open.none { p -> p.id == it.id } }.map {
            ReviewPeriod(ReviewType.entries.first { t -> t.key == it.type }, LocalDate.parse(it.periodStart), LocalDate.parse(it.periodEnd))
        }
        return ReviewList(open + drafts, done)
    }
}

@Composable
fun ReviewListScreen(viewModel: ReviewListViewModel, onOpen: (String) -> Unit, onBack: () -> Unit) {
    AppScreen(stringResource(R.string.reviews), onBack = onBack) { padding ->
        Loaded(viewModel) { data ->
            ScrollColumn(padding) {
                if (data.open.isEmpty() && data.done.isEmpty()) Text(stringResource(R.string.reviews_empty))
                data.open.forEach { period ->
                    Section(reviewTitle(period.type)) {
                        Text("${period.start.pretty()} – ${period.end.pretty()}")
                        Button(onClick = { onOpen(period.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.review_start)) }
                    }
                }
                data.done.forEach { review ->
                    Section(reviewTitle(ReviewType.entries.first { it.key == review.type })) {
                        Text("${LocalDate.parse(review.periodStart).pretty()} – ${LocalDate.parse(review.periodEnd).pretty()}")
                        TextButton(onClick = { onOpen(review.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.open)) }
                    }
                }
            }
        }
    }
}

// ---- One review ----

data class ReviewData(
    val period: ReviewPeriod,
    val now: PeriodStats,
    val before: PeriodStats,
    val saved: ReviewEntity,
    val lastChange: String?,
    val earlierAnswers: List<ReviewEntity>,
    val results: List<Result>,
    val year: YearData?
)

class ReviewViewModel(container: AppContainer, private val id: String) : LoadViewModel<ReviewData>(container) {
    init { start() }

    override suspend fun load(): ReviewData {
        val repository = container.repository
        val type = ReviewType.entries.first { it.key == id.substringBefore(':') }
        val period = ReviewSchedule.latest(type, LocalDate.parse(id.substringAfter(':')))
        val length = ChronoUnit.DAYS.between(period.start, period.end) + 1
        val all = repository.reviews()
        val now = PeriodStats.of(repository.facts(period.start, period.end))
        return ReviewData(
            period,
            now,
            PeriodStats.of(repository.facts(period.start.minusDays(length), period.start.minusDays(1))),
            repository.review(id) ?: ReviewEntity(id, type.key, period.start.toString(), period.end.toString()),
            all.firstOrNull { it.done && it.type == type.key && it.periodEnd < period.end.toString() }?.change?.ifBlank { null },
            if (type == ReviewType.YEAR) {
                all.filter { it.done && it.type != ReviewType.WEEK.key && it.id != id && LocalDate.parse(it.periodEnd) in period.start..period.end }.reversed()
            } else emptyList(),
            results(container, period, now),
            if (type == ReviewType.YEAR) yearData(container, period, now) else null
        )
    }

    fun save(review: ReviewEntity) = write { container.repository.saveReview(review) }
    fun saveNextGoals(year: Int, goals: List<String>) = write { container.repository.extras.saveNextGoals(year, goals) }
}

@Composable
fun ReviewScreen(viewModel: ReviewViewModel, onBack: () -> Unit) {
    AppScreen(stringResource(R.string.review), onBack = onBack) { padding ->
        Loaded(viewModel) { data -> ScrollColumn(padding) { ReviewForm(data, viewModel::save, viewModel::saveNextGoals, onBack) } }
    }
}

@Composable
private fun ReviewForm(data: ReviewData, onSave: (ReviewEntity) -> Unit, onNextGoals: (Int, List<String>) -> Unit, onDone: () -> Unit) {
    // What is on screen is the newest version. Each change is also saved, so a draft survives closing the app.
    var well by rememberSaveable { mutableStateOf(data.saved.wentWell) }
    var not by rememberSaveable { mutableStateOf(data.saved.didNot) }
    var change by rememberSaveable { mutableStateOf(data.saved.change) }
    var worked by rememberSaveable { mutableStateOf(data.saved.lastChangeWorked) }
    fun current(done: Boolean = data.saved.done) =
        data.saved.copy(wentWell = well, didNot = not, change = change, lastChangeWorked = worked, done = done)

    val now = data.now
    Text(reviewTitle(data.period.type), style = MaterialTheme.typography.headlineSmall)
    Text("${data.period.start.pretty()} – ${data.period.end.pretty()}")
    Section(stringResource(R.string.the_numbers)) {
        Text(stringResource(R.string.now_and_before, stringResource(R.string.good_days), now.goodDays.toString(), data.before.goodDays.toString()))
        Text(stringResource(R.string.now_and_before, stringResource(R.string.strength_sessions), now.strength.toString(), data.before.strength.toString()))
        Text(stringResource(R.string.now_and_before, stringResource(R.string.study_hours), "${now.studyMin / 60}", "${data.before.studyMin / 60}"))
        Text(stringResource(R.string.now_and_before, stringResource(R.string.dsa_problems), now.dsa.toString(), data.before.dsa.toString()))
        Text(stringResource(R.string.now_and_before, stringResource(R.string.sql_problems), now.sql.toString(), data.before.sql.toString()))
        now.averageSteps?.let { Text(stringResource(R.string.field_value, stringResource(R.string.average_steps), it.toString())) }
        now.averageSleep?.let { Text(stringResource(R.string.field_value, stringResource(R.string.average_sleep), "%.1f".format(it))) }
        now.averageWater?.let { Text(stringResource(R.string.field_value, stringResource(R.string.average_water), "%.1f".format(it))) }
        now.weightChange?.let { Text(stringResource(R.string.weight_change, it)) }
        now.bestDay?.let { Text(stringResource(R.string.best_day, it.short())) }
        now.mostSkipped?.let { Text(stringResource(R.string.most_skipped, it)) }
    }
    ResultsSection(data.results)
    data.year?.let { year -> YearSection(year) { onNextGoals(year.year, it) } }
    if (data.earlierAnswers.isNotEmpty()) {
        Section(stringResource(R.string.your_answers)) {
            data.earlierAnswers.forEach { answer ->
                Text(LocalDate.parse(answer.periodEnd).pretty(), style = MaterialTheme.typography.titleSmall)
                listOf(answer.wentWell, answer.didNot, answer.change).filter { it.isNotBlank() }.forEach { Text(stringResource(R.string.bullet_item, it)) }
            }
        }
    }
    data.lastChange?.let { last ->
        Section(stringResource(R.string.did_it_work)) {
            Text(last)
            Choices(listOf(true to stringResource(R.string.yes), false to stringResource(R.string.not_really)), worked) { worked = it; onSave(current()) }
        }
    }
    val goodIdea = stringResource(R.string.idea_good_days, now.goodDays)
    val trainIdea = stringResource(R.string.idea_strength, now.strength)
    Question(stringResource(R.string.q_well), well, listOfNotNull(goodIdea.takeIf { now.goodDays > 0 }, trainIdea.takeIf { now.strength > 0 })) { well = it; onSave(current()) }
    val skippedIdea = now.mostSkipped?.let { stringResource(R.string.idea_skipped, it) }
    Question(stringResource(R.string.q_not), not, listOfNotNull(skippedIdea, stringResource(R.string.idea_late))) { not = it; onSave(current()) }
    val firstIdea = now.mostSkipped?.let { stringResource(R.string.idea_first, it) }
    Question(
        stringResource(R.string.q_change), change, listOfNotNull(firstIdea, stringResource(R.string.idea_busy), stringResource(R.string.idea_night_before))
    ) { change = it; onSave(current()) }
    Button(onClick = { onSave(current(done = true)); onDone() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.finish_review))
    }
}

@Composable
private fun Question(title: String, value: String, ideas: List<String>, onChange: (String) -> Unit) = Section(title) {
    Choices(ideas.map { it to it }, value) { onChange(it) }
    OutlinedTextField(value, { onChange(it.take(500)) }, label = { Text(stringResource(R.string.your_words)) }, modifier = Modifier.fillMaxWidth())
}
