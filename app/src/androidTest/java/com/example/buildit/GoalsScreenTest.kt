package com.example.buildit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.ui.common.LoadState
import com.example.buildit.ui.common.pretty
import com.example.buildit.ui.goals.GoalsData
import com.example.buildit.ui.goals.GoalsScreen
import com.example.buildit.ui.goals.GoalsViewModel
import com.example.buildit.ui.theme.BuildItTheme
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
class GoalsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: android.content.Context
    private lateinit var container: AppContainer
    private lateinit var viewModel: GoalsViewModel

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
        viewModel = GoalsViewModel(container)
        composeRule.setContent {
            BuildItTheme {
                GoalsScreen(viewModel, onReviews = {})
            }
        }
        composeRule.waitUntil(timeoutMillis = 40_000) { readyOrNull() != null }
        composeRule.waitForIdle()
    }

    @After
    fun teardown() {
        container.database.close()
    }

    private fun readyOrNull(): GoalsData? = (viewModel.state.value as? LoadState.Ready<*>)?.data as? GoalsData

    @Test
    fun goalsShowHalfYearTargets() {
        val data = readyOrNull()!!
        val half = requireNotNull(data.half)
        val halfEnd = LocalDate.of(2027, 6, 30)
        assertEquals(halfEnd, half.end)
        assertEquals(146, half.goodDays)
        assertEquals(listOf(146, 74, 100, 50), data.halfLines.map { it.target })
        composeRule.onNodeWithText(context.getString(R.string.first_half, 2027)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.days_left, data.daysLeftInHalf, halfEnd.pretty()))
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.value_of_target, "0", 74))
            .performScrollTo().assertIsDisplayed()
    }
}
