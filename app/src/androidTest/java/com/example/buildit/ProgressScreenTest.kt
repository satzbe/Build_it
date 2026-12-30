package com.example.buildit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.ui.common.LoadState
import com.example.buildit.ui.common.short
import com.example.buildit.ui.progress.ProgressData
import com.example.buildit.ui.progress.ProgressScreen
import com.example.buildit.ui.progress.ProgressViewModel
import com.example.buildit.ui.progress.Span
import com.example.buildit.ui.theme.BuildItTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@RunWith(AndroidJUnit4::class)
class ProgressScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: android.content.Context
    private lateinit var container: AppContainer
    private lateinit var viewModel: ProgressViewModel

    private val fixedClock = Clock.fixed(
        Instant.parse("2027-01-04T10:00:00Z"),
        ZoneId.of("Asia/Kolkata")
    )
    private val day = LocalDate.of(2027, 1, 4)

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BuildItDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        container = AppContainer(context, fixedClock, db)
        viewModel = ProgressViewModel(container)
        composeRule.setContent {
            BuildItTheme {
                ProgressScreen(viewModel)
            }
        }
        composeRule.waitUntil(timeoutMillis = 40_000) { readyOrNull() != null }
        composeRule.waitForIdle()
    }

    @After
    fun teardown() {
        container.database.close()
    }

    private fun readyOrNull(): ProgressData? = (viewModel.state.value as? LoadState.Ready<*>)?.data as? ProgressData

    private fun waitForSpan(span: Span) {
        composeRule.waitUntil(timeoutMillis = 15_000) { readyOrNull()?.span == span }
        composeRule.waitForIdle()
    }

    private fun dayLabel(date: LocalDate) = date.format(DateTimeFormatter.ofPattern("EEEE d MMMM"))

    private fun dayTitle(date: LocalDate) = date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))

    private fun openDay(date: LocalDate) {
        composeRule.onNodeWithContentDescription(dayLabel(date)).performClick()
        waitForSpan(Span.DAY)
    }

    @Test
    fun tappingADayOpensTheDayView() {
        openDay(day)
        composeRule.onNodeWithText(dayTitle(day)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.day_summary)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.food)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.tasks_for_day)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun dayViewShowsTickedMealLogAndNote() {
        runBlocking {
            val data = container.repository.day(day)
            val mealTask = data.tasks.first { it.meal != null }
            container.repository.tick(day, mealTask.id)
            container.repository.updateLog(day) { it.copy(weight = 70.5f, waist = 34.5f, unplannedSpending = 5000L, note = "Test note") }
            composeRule.waitUntil(timeoutMillis = 15_000) {
                readyOrNull()?.facts?.any { it.date == day && it.ticks == 1 && it.weight == 70.5f && it.waist == 34.5f } == true
            }
            openDay(day)
            val fact = readyOrNull()!!.facts.single()
            val meals = requireNotNull(fact.mealSummary)
            composeRule.onNodeWithText(context.getString(R.string.kg_value, 70.5f)).assertIsDisplayed()
            composeRule.onNodeWithText(context.getString(R.string.inch_value, 34.5f)).assertIsDisplayed()
            composeRule.onNodeWithText(context.getString(R.string.money_rupees, 50L)).assertIsDisplayed()
            composeRule.onNodeWithText("Test note").assertIsDisplayed()
            composeRule.onNodeWithText(context.getString(R.string.calories)).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText(
                context.getString(R.string.calories_of_planned, meals.caloriesTicked, meals.caloriesPlanned)
            ).assertIsDisplayed()
            composeRule.onNodeWithText(
                context.getString(R.string.protein_of_planned, meals.proteinTicked, meals.proteinPlanned)
            ).assertIsDisplayed()
            composeRule.onNodeWithText(context.getString(R.string.time_and_title, mealTask.at, mealTask.title))
                .performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText(context.getString(R.string.done)).assertIsDisplayed()
        }
    }

    @Test
    fun monthWeightChartShowsStartToGoalLine() {
        val goalDate = LocalDate.of(2027, 1, 14)
        runBlocking {
            container.settings.update { it.copy(startWeightKg = 80f, goalWeightKg = 70f, goalDate = goalDate.toString()) }
            listOf(
                LocalDate.of(2027, 1, 4) to 79f,
                LocalDate.of(2027, 1, 5) to 78.5f,
                LocalDate.of(2027, 1, 6) to 78f
            ).forEach { (date, weight) ->
                container.repository.updateLog(date) { it.copy(weight = weight) }
            }
        }
        composeRule.waitUntil(timeoutMillis = 15_000) {
            val data = readyOrNull()
            data?.goalLine != null && data.weights.size == 3
        }
        composeRule.onNodeWithText(context.getString(R.string.month)).performClick()
        waitForSpan(Span.MONTH)
        composeRule.waitUntil(timeoutMillis = 15_000) { readyOrNull()?.weights?.size == 3 }
        composeRule.waitForIdle()
        val data = readyOrNull()!!
        val line = requireNotNull(data.goalLine)
        assertEquals(LocalDate.of(2027, 1, 4), line.fromDate)
        assertEquals(goalDate, line.toDate)
        val expected = context.getString(
            R.string.weight_spoken_goal_date,
            data.averages.first().second,
            data.averages.last().second,
            data.start.short(),
            data.end.short(),
            line.fromKg,
            line.toKg,
            goalDate.short()
        )
        composeRule.onNodeWithContentDescription(expected).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun monthTotalsShowAverageWaist() {
        runBlocking {
            container.repository.updateLog(LocalDate.of(2027, 1, 10)) { it.copy(waist = 34f) }
            container.repository.updateLog(LocalDate.of(2027, 1, 17)) { it.copy(waist = 36f) }
        }
        composeRule.waitUntil(timeoutMillis = 15_000) { readyOrNull()?.facts?.any { it.waist == 34f } == true }
        composeRule.onNodeWithText(context.getString(R.string.month)).performClick()
        waitForSpan(Span.MONTH)
        composeRule.waitUntil(timeoutMillis = 15_000) {
            val data = readyOrNull()
            data?.start == LocalDate.of(2027, 1, 1) && data.now.averageWaist == 35f
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.average_waist)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.inch_value, 35f)).assertIsDisplayed()
    }

    @Test
    fun dayArrowsMoveOneDay() {
        openDay(day)
        composeRule.onNodeWithContentDescription(context.getString(R.string.next)).performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            val data = readyOrNull()
            data?.span == Span.DAY && data.start == day.plusDays(1)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(dayTitle(day.plusDays(1))).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.previous)).performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            val data = readyOrNull()
            data?.span == Span.DAY && data.start == day
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(dayTitle(day)).assertIsDisplayed()
    }
}
