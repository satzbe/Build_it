package com.example.buildit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.buildit.data.MealOptionJson
import com.example.buildit.data.PlanCustom
import com.example.buildit.data.QuarterNumbers
import com.example.buildit.data.StepGoalJson
import com.example.buildit.data.UserSettings
import com.example.buildit.data.WorkoutJson
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.domain.EditScope
import com.example.buildit.domain.PeriodStats
import com.example.buildit.domain.RenewalMode
import com.example.buildit.domain.TaskEdit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomiseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = TestClock(LocalDateTime.parse("2027-01-12T06:00"))
    private val databases = mutableListOf<BuildItDatabase>()

    private fun newDb(): BuildItDatabase = Room.inMemoryDatabaseBuilder(context, BuildItDatabase::class.java).allowMainThreadQueries().build().also { databases += it }
    private fun container() = AppContainer(context, clock, newDb())
    private fun d(text: String) = LocalDate.parse(text)

    @Before fun freshSettings() = runBlocking { container().settings.update { UserSettings() } }
    @After fun close() = databases.forEach { it.close() }

    @Test fun newTickNumberLeavesEarlierDaysAlone() = runBlocking {
        val repository = container().repository
        val yesterday = d("2027-01-11")
        repository.day(yesterday).tasks.take(5).forEach { repository.tick(yesterday, it.id) }
        repository.day(d("2027-01-12")).tasks.take(5).forEach { repository.tick(d("2027-01-12"), it.id) }
        val plan = repository.plans().single()
        repository.customise(plan.id) { it.withTicks(d("2027-01-12"), 5) }
        assertFalse(repository.facts(yesterday, yesterday).single().isGood)
        assertTrue(repository.facts(d("2027-01-12"), d("2027-01-12")).single().isGood)

        repository.resetCustom(plan.id)
        assertEquals(6, repository.plans().single().ticksFor(d("2027-01-12")))
    }

    @Test fun resetKeepsThePastAsItWas() = runBlocking {
        val repository = container().repository
        val plan = repository.plans().single()
        repository.customise(plan.id) { it.withTicks(d("2027-01-04"), 4) }
        repository.resetCustom(plan.id)
        val after = repository.plans().single()
        assertEquals(4, after.ticksFor(d("2027-01-11")))
        assertEquals(6, after.ticksFor(d("2027-01-12")))
    }

    @Test fun mealsAndWorkoutsChangeButNeverBelowTheFloor() = runBlocking {
        val repository = container().repository
        val plan = repository.plans().single()
        val key = "mon.m1"
        fun withFirst(kcal: Int) = plan.library.meals.getValue(key).map {
            if (it.level == 2000) MealOptionJson(2000, "My breakfast", listOf("eggs"), kcal, it.proteinG) else it
        }
        val original = plan.library.meals.getValue(key).first { it.level == 2000 }.kcal
        assertTrue(runCatching { repository.customise(plan.id) { it.copy(meals = mapOf(key to withFirst(original - 400))) } }.isFailure)

        val gym = plan.library.workouts.getValue("A").title
        repository.customise(plan.id) {
            it.copy(meals = mapOf(key to withFirst(original + 10)), workouts = mapOf("A" to WorkoutJson("Gym A, my way", listOf("Squat"))))
        }
        val library = repository.plans().single().library
        assertEquals("My breakfast", library.meals.getValue(key).first { it.level == 2000 }.summary)
        val gymDay = repository.days(d("2027-01-12"), d("2027-01-18")).flatMap { it.tasks }.filter { it.title.startsWith("Gym A") }
        assertTrue("coming sessions use my text, not '$gym'", gymDay.isNotEmpty() && gymDay.all { it.title == "Gym A, my way" })
        assertTrue("past days keep the plan's text", repository.day(d("2027-01-11")).tasks.none { it.title == "Gym A, my way" })
    }

    @Test fun aLaterTimeChangeKeepsMyTitle() = runBlocking {
        val repository = container().repository
        val day = d("2027-01-15")
        repository.saveEdit(TaskEdit(day, "train", title = "Swim", sub = "Pool", scope = EditScope.WEEKDAY))
        repository.saveEdit(TaskEdit(day, "train", at = "08:00", scope = EditScope.WEEKDAY))
        val task = repository.day(day.plusWeeks(1)).tasks.first { it.id == "train" }
        assertEquals(listOf("Swim", "Pool", "08:00"), listOf(task.title, task.sub, task.at))
    }

    @Test fun myChangesSurviveBackupAndRenewal() = runBlocking {
        val c = container()
        val plan = c.repository.plans().single()
        val quarter = plan.quarters.first()
        c.repository.customise(plan.id) {
            it.withTicks(d("2027-01-12"), 5).copy(sundayPrep = listOf("Boil eggs"), quarters = mapOf(quarter.id to QuarterNumbers(1, 2, 3, 4)))
        }
        val file = c.backup.parse(c.backup.export(d("2027-01-12")))
        val fresh = container()
        fresh.backup.restore(file)
        fresh.repository.reloadAll()
        val restored = fresh.repository.plans().single()
        assertEquals(listOf("Boil eggs"), restored.library.sundayPrep)
        assertEquals(1, restored.quarters.first().goodDays)

        val next = fresh.repository.renew(d("2028-01-01"), RenewalMode.START_OVER, false)
        assertEquals(listOf("Boil eggs"), next.library.sundayPrep)
        assertEquals(5, next.ticksFor(next.start))
        assertEquals("my good-day target carries into next year", 1, next.quarters.first().goodDays)
        fresh.repository.removeFuturePlan(next)
        assertEquals(PlanCustom(), PlanCustom.decode(PlanCustom().encode()))
        assertEquals(1, fresh.repository.plans().size)
    }

    @Test fun changedStepGoalsCarryIntoNextYear() = runBlocking {
        val repository = container().repository
        val plan = repository.plans().single()
        val start = plan.start
        repository.customise(plan.id) {
            it.copy(stepGoals = listOf(StepGoalJson(start.toString(), 7000), StepGoalJson(start.plusWeeks(10).toString(), 9000)))
        }
        assertEquals(7000, repository.plans().single().stepGoal(start))
        val next = repository.renew(d("2028-01-01"), RenewalMode.START_OVER, false)
        assertEquals(7000, next.stepGoal(d("2028-01-01")))
        // The old 10-week goal moves with its week, the same way the plan's own goals do.
        assertEquals(9000, next.stepGoal(d("2028-03-13")))
    }

    @Test fun changedStepGoalsKeepGoingKeepsTheLastOne() = runBlocking {
        val repository = container().repository
        val plan = repository.plans().single()
        val start = plan.start
        repository.customise(plan.id) {
            it.copy(stepGoals = listOf(StepGoalJson(start.toString(), 7000), StepGoalJson(start.plusWeeks(10).toString(), 9000)))
        }
        val next = repository.renew(d("2028-01-01"), RenewalMode.KEEP_GOING, false)
        assertEquals(9000, next.stepGoal(d("2028-01-01")))
    }

    @Test fun myPlanFileBecomesALaterPlan() = runBlocking {
        val repository = container().repository
        val plan = repository.plans().single()
        repository.saveEdit(TaskEdit(d("2027-01-15"), "train", title = "Swim", scope = EditScope.WEEKDAY))
        val text = repository.exportPlanFile(plan.id)

        val file = repository.readPlanFile(text)
        assertTrue(d(file.days.first().date) > plan.end)
        assertEquals(d(file.days.first().date).dayOfWeek, plan.start.dayOfWeek)
        assertEquals("reading saves nothing", 1, repository.plans().size)

        repository.addPlan(file)
        val added = repository.plans().last()
        assertEquals("the next year starts in January", d("2028-12-31"), added.end)
        assertEquals(2, repository.plans().size)
        // 15 January is in the second week of the plan, so the copy has it in its second week.
        val friday = repository.days(added.start.plusWeeks(1), added.start.plusWeeks(1).plusDays(6)).first { it.date.dayOfWeek == d("2027-01-15").dayOfWeek }
        assertEquals("Swim", friday.tasks.first { it.id == "train" }.title)
    }

    @Test fun badPlanFilesAreRefused() = runBlocking {
        val repository = container().repository
        val good = repository.exportPlanFile(repository.plans().single().id)
        listOf("", "hello", "{}", good.take(good.length / 2), good.replaceFirst("buildit-plan", "other"),
            good.replaceFirst(Regex("\"at\": \"\\d\\d:\\d\\d\""), "\"at\": \"99:99\"")
        ).forEach { assertTrue(it.take(60), runCatching { repository.readPlanFile(it) }.isFailure) }
        assertEquals(1, repository.plans().size)
    }

    @Test fun waterStepsAndSleepAreAveragedOnlyOverFilledDays() = runBlocking {
        val repository = container().repository
        repository.updateLog(d("2027-01-11")) { it.copy(steps = 6000, waterGlasses = 8, sleepHours = 7f) }
        repository.updateLog(d("2027-01-12")) { it.copy(steps = 9000) }
        val stats = PeriodStats.of(repository.facts(d("2027-01-11"), d("2027-01-12")))
        assertEquals(7500, stats.averageSteps)
        assertEquals(8f, stats.averageWater!!, 0.001f)
        assertEquals(7f, stats.averageSleep!!, 0.001f)
        assertEquals("health entries never make a good day", 0, stats.goodDays)
    }

    @Test fun aCelebratedRewardStaysCelebratedAfterARestore() = runBlocking {
        val c = container()
        val plan = c.repository.plans().single()
        c.repository.markRewardsCelebrated(plan.id, listOf(30))
        c.repository.markRewardsCelebrated(plan.id, listOf(60))
        val fresh = container()
        fresh.backup.restore(c.backup.parse(c.backup.export(d("2027-01-12"))))
        assertEquals(setOf(30, 60), fresh.repository.celebratedRewards(plan.id))
    }
}
