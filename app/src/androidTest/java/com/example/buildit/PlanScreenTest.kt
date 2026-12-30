package com.example.buildit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.domain.PlannedTask
import com.example.buildit.ui.common.LoadState
import com.example.buildit.ui.plan.PlanScreen
import com.example.buildit.ui.plan.PlanViewModel
import com.example.buildit.ui.plan.PlanWeek
import com.example.buildit.ui.theme.BuildItTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class PlanScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: android.content.Context
    private lateinit var container: AppContainer
    private lateinit var viewModel: PlanViewModel

    private val fixedClock = Clock.fixed(
        Instant.parse("2027-01-04T10:00:00Z"),
        ZoneId.of("Asia/Kolkata")
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BuildItDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        container = AppContainer(context, fixedClock, db)
        viewModel = PlanViewModel(container)
        composeRule.setContent {
            BuildItTheme {
                PlanScreen(viewModel, onPrep = {}, onTimeOff = {}, onYears = {}, onMyWeek = {}, onCustomise = {})
            }
        }
        composeRule.waitUntil(timeoutMillis = 40_000) { viewModel.state.value is LoadState.Ready<*> }
        composeRule.waitForIdle()
    }

    @After
    fun teardown() {
        container.database.close()
    }

    @Suppress("UNCHECKED_CAST")
    private fun week(): PlanWeek = (viewModel.state.value as LoadState.Ready<PlanWeek>).data

    private fun todayTask(): PlannedTask = week().let { w -> w.days.first { it.date == w.today }.tasks.first() }

    private fun rowText(task: PlannedTask) = context.getString(R.string.time_and_title, task.at, task.title)

    private fun openTaskWindow(task: PlannedTask) {
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(rowText(task)))
        composeRule.onAllNodesWithText(rowText(task)).onFirst().performClick()
        composeRule.onNodeWithText("Change task").assertIsDisplayed()
    }

    @Test
    fun changeTaskWindowOpensAndCancelClosesIt() {
        openTaskWindow(todayTask())
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Change task").assertDoesNotExist()
    }

    @Test
    fun changeTaskWindowSavesANewTitle() {
        val task = todayTask()
        openTaskWindow(task)
        // The title field is the first text field in the window.
        composeRule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("My test task")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            val ready = viewModel.state.value as? LoadState.Ready<*> ?: return@waitUntil false
            val w = ready.data as PlanWeek
            w.days.first { it.date == w.today }.tasks.any { it.id == task.id && it.title == "My test task" }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.time_and_title, task.at, "My test task")).assertIsDisplayed()
    }
}
