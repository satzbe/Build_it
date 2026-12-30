package com.example.buildit

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.buildit.data.PlanImporter
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.domain.GoodDayCalculator
import com.example.buildit.domain.RunCalculator
import com.example.buildit.domain.TaskTotalInfo
import com.example.buildit.domain.TargetValues
import com.example.buildit.domain.TargetsCalculator
import com.example.buildit.domain.TotalsCalculator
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlanImportAndRulesTest {

    private lateinit var db: BuildItDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, BuildItDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun testImportAndFacts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val importer = PlanImporter(db, context)
        importer.importIfNeeded()
        importer.importIfNeeded()

        val dayCount = db.planDao().getDayCount()
        val taskCount = db.planDao().getTaskCount()

        assertEquals(363, dayCount)
        assertEquals(3210, taskCount)

        val tasks4 = db.planDao().getTasksForDate("2027-01-04")
        assertEquals(9, tasks4.size)
        assertEquals("08:00", tasks4.first().at)
        assertTrue(tasks4.any { it.title.contains("Home strength") })

        val tasks9 = db.planDao().getTasksForDate("2027-01-09")
        assertEquals(8, tasks9.size)

        val tasks11 = db.planDao().getTasksForDate("2027-01-11")
        assertEquals("07:00", tasks11.first().at)
        assertTrue(tasks11.any { it.title.contains("Gym A") })

        val tasks13 = db.planDao().getTasksForDate("2027-01-13")
        assertTrue(tasks13.any { it.title.contains("Gym B") })

        val tasks15 = db.planDao().getTasksForDate("2027-01-15")
        assertTrue(tasks15.any { it.title.contains("Gym A") })
    }

    @Test
    fun testGoodDayRules() {
        val calc = GoodDayCalculator()
        assertFalse(calc.isGoodDay(false, (1..5).map { "t$it" }.toSet(), emptySet()))
        assertTrue(calc.isGoodDay(false, (1..6).map { "t$it" }.toSet(), emptySet()))
        assertTrue(calc.isGoodDay(false, setOf("b1", "b2", "b3"), setOf("b1", "b2", "b3")))

        assertTrue(calc.isGoodDay(true, setOf("t1", "t2"), emptySet()))
        assertFalse(calc.isGoodDay(true, setOf("t1"), emptySet()))
    }

    @Test
    fun testRunRules() {
        val runCalc = RunCalculator()
        val today = LocalDate.of(2027, 1, 10)

        val goodDays1 = setOf(
            LocalDate.of(2027, 1, 10),
            LocalDate.of(2027, 1, 8)
        )
        val run1 = runCalc.calculateRun(today, LocalDate.of(2027, 1, 4)) { date -> goodDays1.contains(date) }
        assertEquals(2, run1)

        val goodDays2 = setOf(
            LocalDate.of(2027, 1, 10),
            LocalDate.of(2027, 1, 7)
        )
        val run2 = runCalc.calculateRun(today, LocalDate.of(2027, 1, 4)) { date -> goodDays2.contains(date) }
        assertEquals(1, run2)

        val goodDays3 = setOf(
            LocalDate.of(2027, 1, 9),
            LocalDate.of(2027, 1, 8)
        )
        val run3 = runCalc.calculateRun(today, LocalDate.of(2027, 1, 4)) { date -> goodDays3.contains(date) }
        assertEquals(2, run3)
    }

    @Test
    fun testTotalsRules() {
        val totalsCalc = TotalsCalculator()
        val tasks = listOf(
            TaskTotalInfo(studyMin = 60, dsa = 1, sql = 1, isTicked = true, isWarmup = true),
            TaskTotalInfo(studyMin = 45, dsa = 1, sql = 0, isTicked = true),
            TaskTotalInfo(studyMin = 30, dsa = 0, sql = 1, isTicked = false)
        )
        val totals = totalsCalc.calculateTotals(tasks)
        assertEquals(45, totals.totalStudyMin)
        assertEquals(1, totals.totalDsa)
        assertEquals(0, totals.totalSql)
    }

    @Test
    fun testHalfYearProblemsWhenAllTicked() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        PlanImporter(db, context).importIfNeeded()
        val tasks = db.planDao().getTasksInRange("2027-01-04", "2027-06-30").map {
            TaskTotalInfo(studyMin = it.studyMin ?: 0, dsa = it.dsa ?: 0, sql = it.sql ?: 0, isTicked = true)
        }
        val totals = TotalsCalculator().calculateTotals(tasks)
        assertEquals(98, totals.totalDsa)
        assertEquals(50, totals.totalSql)
    }

    @Test
    fun testTargetRules() {
        val calc = TargetsCalculator()
        val early = TargetValues(goodDays = 6, strength = 3, stepDays = 6, studyHours = 11, dsa = 4, sql = 2)
        val late = TargetValues(goodDays = 5, strength = 3, stepDays = 5, studyHours = 5, dsa = 2, sql = 0)
        assertEquals(early, calc.weeklyTargets(LocalDate.of(2027, 6, 28), 2027, early, late))
        assertEquals(late, calc.weeklyTargets(LocalDate.of(2027, 7, 5), 2027, early, late))
        assertEquals(early, calc.weeklyTargets(LocalDate.of(2028, 6, 26), 2028, early, late))
    }
}
