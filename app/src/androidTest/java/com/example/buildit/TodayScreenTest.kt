package com.example.buildit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.ui.theme.BuildItTheme
import com.example.buildit.ui.today.TAG_BUSY_DAY
import com.example.buildit.ui.today.TAG_DONE_BUTTON
import com.example.buildit.ui.today.TAG_GOOD_DAY
import com.example.buildit.ui.today.TAG_NEXT_DAY
import com.example.buildit.ui.today.TAG_PREV_DAY
import com.example.buildit.ui.today.TAG_TASK_LIST
import com.example.buildit.ui.today.TAG_TICK_CIRCLE
import com.example.buildit.ui.today.TodayScreen
import com.example.buildit.ui.today.TodayUiState
import com.example.buildit.ui.today.TodayViewModel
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

@RunWith(AndroidJUnit4::class)
class TodayScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var container: AppContainer
    private lateinit var viewModel: TodayViewModel

    private val fixedClock = Clock.fixed(
        Instant.parse("2027-01-04T10:00:00Z"),
        ZoneId.of("Asia/Kolkata")
    )

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BuildItDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        container = AppContainer(context, fixedClock, db)
        viewModel = TodayViewModel(container)
        composeRule.setContent {
            BuildItTheme {
                TodayScreen(viewModel = viewModel, onSettingsClick = {})
            }
        }
        waitForContent(LocalDate.of(2027, 1, 4), 9)
    }

    @After
    fun teardown() {
        container.database.close()
    }

    private fun content(): TodayUiState.Content? = viewModel.uiState.value as? TodayUiState.Content

    private fun waitForContent(date: LocalDate, taskCount: Int) {
        composeRule.waitUntil(timeoutMillis = 40_000) {
            val current = content()
            current != null && current.date == date && current.tasks.size == taskCount
        }
        composeRule.onNodeWithTag(TAG_DONE_BUTTON).assertIsDisplayed()
        composeRule.waitForIdle()
    }

    private fun tickCount(date: String): Int = runBlocking {
        container.database.taskTickDao().getTicksForDate(date).count { it.done }
    }

    private fun tickTask(date: String, index: Int, taskId: String, expectedCount: Int) {
        composeRule.waitUntil(timeoutMillis = 15_000) {
            val current = content()
            current != null && current.date == LocalDate.parse(date)
        }
        val current = content()!!
        val headerCount = 6 +
            (if (current.isWarmup) 1 else 0) +
            (if (current.justBecameGoodDay && current.isGoodDay) 1 else 0) +
            (if (!current.canEdit) 1 else 0)
        val lastIndex = headerCount + current.tasks.size - 1
        composeRule.onNodeWithTag(TAG_TASK_LIST)
            .performScrollToIndex((headerCount + index + 2).coerceAtMost(lastIndex))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("${TAG_TICK_CIRCLE}_$taskId").performClick()
        try {
            composeRule.waitUntil(timeoutMillis = 15_000) { tickCount(date) == expectedCount }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError(
                "index=$index taskId=$taskId expected=$expectedCount actual=${tickCount(date)}",
                e
            )
        }
        composeRule.waitForIdle()
    }

    private fun tickTaskAt(date: String, index: Int, expectedCount: Int) {
        val taskId = content()!!.tasks[index].id
        tickTask(date, index, taskId, expectedCount)
    }

    private fun waitForUndoSnackbar() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun tickSavesToRoom() {
        tickTaskAt("2027-01-04", 0, 1)
        waitForUndoSnackbar()
        composeRule.onNodeWithText("Undo").assertIsDisplayed()
    }

    @Test
    fun undoRemovesTick() {
        tickTaskAt("2027-01-04", 0, 1)
        waitForUndoSnackbar()
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) { tickCount("2027-01-04") == 0 }
    }

    @Test
    fun undoAfterUntickPutsTheTickBack() {
        tickTaskAt("2027-01-04", 0, 1)
        tickTaskAt("2027-01-04", 0, 0)
        waitForUndoSnackbar()
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) { tickCount("2027-01-04") == 1 }
    }

    @Test
    fun fastDoubleTapEndsUnticked() {
        val task = content()!!.tasks[0]
        val before = content()!!.undoEventId
        composeRule.runOnIdle {
            viewModel.toggleTick(task)
            viewModel.toggleTick(task)
        }
        composeRule.waitUntil(timeoutMillis = 15_000) {
            (content()?.undoEventId ?: 0L) >= before + 2
        }
        composeRule.waitForIdle()
        assertEquals(0, tickCount("2027-01-04"))
    }

    @Test
    fun busyDaySwitchAndBack() {
        composeRule.onNodeWithTag(TAG_BUSY_DAY).performClick()
        waitForContent(LocalDate.of(2027, 1, 4), 3)
        composeRule.onNodeWithTag(TAG_BUSY_DAY).performClick()
        waitForContent(LocalDate.of(2027, 1, 4), 9)
    }

    @Test
    fun tickingAllMakesGoodDay() {
        val taskIds = content()!!.tasks.take(6).map { it.id }
        taskIds.forEachIndexed { index, taskId ->
            tickTask("2027-01-04", index, taskId, index + 1)
        }
        composeRule.waitUntil(timeoutMillis = 3_000) { composeRule.onAllNodesWithTag(TAG_GOOD_DAY).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag(TAG_GOOD_DAY).assertIsDisplayed()
    }

    @Test
    fun editingYesterdayPersists() {
        composeRule.onNodeWithTag(TAG_PREV_DAY).performClick()
        waitForContent(LocalDate.of(2027, 1, 3), 3)
        tickTaskAt("2027-01-03", 0, 1)
        composeRule.onNodeWithTag(TAG_TASK_LIST).performScrollToIndex(0)
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag(TAG_NEXT_DAY).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(TAG_NEXT_DAY).performClick()
        waitForContent(LocalDate.of(2027, 1, 4), 9)
        composeRule.onNodeWithTag(TAG_TASK_LIST).performScrollToIndex(0)
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag(TAG_PREV_DAY).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(TAG_PREV_DAY).performClick()
        waitForContent(LocalDate.of(2027, 1, 3), 3)
        composeRule.waitUntil(timeoutMillis = 15_000) { tickCount("2027-01-03") == 1 }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Undo").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Undo").assertIsNotDisplayed()
    }
}
