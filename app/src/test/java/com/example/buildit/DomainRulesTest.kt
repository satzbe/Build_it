package com.example.buildit

import com.example.buildit.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class DomainRulesTest {
    private fun d(text: String) = LocalDate.parse(text)
    private fun task(id: String, at: String, min: Int, kind: String? = null, dsa: Int? = null) = PlannedTask(id, at, min, id, kind = kind, dsa = dsa)

    // ---- Run ----

    private fun run(today: String, good: Set<String>, off: Set<String> = emptySet()) =
        RunCalculator().calculateRun(d(today), d("2027-01-04"), { it.toString() in off }) { it.toString() in good }

    @Test fun runCrossesNewYear() = assertEquals(3, run("2028-01-01", setOf("2028-01-01", "2027-12-31", "2027-12-30")))

    @Test fun timeOffDoesNotBreakTheRun() {
        val off = (10..20).map { "2027-02-$it" }.toSet()
        assertEquals(2, run("2027-02-21", setOf("2027-02-21", "2027-02-09"), off))
        assertEquals("without time off it breaks", 1, run("2027-02-21", setOf("2027-02-21", "2027-02-09")))
    }

    @Test fun goodDayDuringTimeOffCounts() = assertEquals(2, run("2027-02-02", setOf("2027-02-02", "2027-02-01"), setOf("2027-02-01")))

    @Test fun twoMissesAcrossTimeOffStillBreak() =
        assertEquals(1, run("2027-02-05", setOf("2027-02-05", "2027-02-01"), setOf("2027-02-03")))

    // ---- Good day ----

    @Test fun normalDayIsGoodWithAllBusyTasks() {
        val calc = GoodDayCalculator()
        val busy = setOf("b1", "b2", "b3")
        assertTrue(calc.isGoodDay(false, busy + "x", busy))
        assertFalse(calc.isGoodDay(false, setOf("b1", "b2", "x"), busy))
    }

    // ---- Pace ----

    @Test fun pace() {
        val calc = TargetsCalculator()
        fun at(done: Int, today: String) = calc.pace(done, 7, d("2027-01-04"), d("2027-01-10"), d(today))
        assertEquals(Pace.OnPace, at(0, "2027-01-04"))
        assertEquals(Pace.OnPace, at(3, "2027-01-07"))
        assertEquals(Pace.Behind(3), at(0, "2027-01-07"))
        assertEquals(Pace.Done, at(7, "2027-01-08"))
        assertEquals("after the end one short is behind", Pace.Behind(1), at(6, "2027-01-11"))
        assertEquals("before the start", Pace.OnPace, at(0, "2026-12-28"))
    }

    // ---- Edits ----

    @Test fun editsMoveSkipAndAdd() {
        val tasks = listOf(task("a", "08:00", 30), task("b", "09:00", 30), task("c", "10:00", 30))
        val day = d("2027-01-08")
        val result = PlanEdits.apply(tasks, listOf(
            TaskEdit(day, "a", at = "11:00"),
            TaskEdit(day, "b", skipped = true),
            TaskEdit(day, "u-1", at = "07:00", min = 15, title = "Read", isAdded = true)
        ))
        assertEquals(listOf("u-1", "c", "a"), result.map { it.id })
        assertEquals("11:00", result.last().at)
    }

    @Test fun editDatesAndOverlap() {
        val fridays = PlanEdits.datesFor(EditScope.WEEKDAY, d("2027-01-08"), d("2027-02-01"))
        assertEquals(4, fridays.size)
        assertTrue(fridays.all { it.dayOfWeek == DayOfWeek.FRIDAY })
        val tasks = listOf(task("a", "08:00", 30))
        assertEquals("a", PlanEdits.overlap(tasks, null, "08:29", 10)?.id)
        assertNull("touching is not overlapping", PlanEdits.overlap(tasks, null, "08:30", 10))
        assertNull("not with itself", PlanEdits.overlap(tasks, "a", "08:10", 10))
    }

    // ---- Renewal ----

    private val oldStart = d("2027-01-04")
    private val oldEnd = d("2027-12-31")

    @Test fun weekdaysAlwaysMatch() {
        for (mode in RenewalMode.entries) for (start in listOf("2028-01-01", "2028-03-15", "2028-12-30")) {
            generateSequence(d(start)) { it.plusDays(1) }.takeWhile { it <= d("2028-12-31") }.forEach { date ->
                val source = PlanRenewal.sourceDate(date, d(start), oldStart, oldEnd, mode)!!
                assertEquals(date.dayOfWeek, source.dayOfWeek)
                assertTrue(source in oldStart..oldEnd)
            }
        }
    }

    @Test fun startOverBeginsWithWeekOneAndKeepGoingWithTheEnd() {
        val monday = d("2028-01-03")
        assertEquals(d("2027-01-04"), PlanRenewal.sourceDate(monday, monday, oldStart, oldEnd, RenewalMode.START_OVER))
        assertEquals(d("2027-09-27"), PlanRenewal.sourceDate(monday, monday, oldStart, oldEnd, RenewalMode.KEEP_GOING))
    }

    @Test fun defaultStartNeverLeavesAHoleOrGoesBack() {
        assertEquals(d("2028-01-01"), PlanRenewal.defaultStart(oldEnd, d("2027-12-10")))
        assertEquals(d("2028-03-05"), PlanRenewal.defaultStart(oldEnd, d("2028-03-05")))
    }

    @Test fun lastingChangesCarryOverAndOneDayChangesDoNot() {
        val days = generateSequence(oldStart) { it.plusDays(1) }.takeWhile { it <= oldEnd }.map { PlannedDay(it, listOf(task("gym", "07:00", 45))) }.toList()
        val edits = listOf(
            TaskEdit(d("2027-06-04"), "gym", at = "07:30", scope = EditScope.WEEKDAY),
            TaskEdit(d("2027-11-05"), "gym", at = "18:00", scope = EditScope.WEEKDAY),
            TaskEdit(d("2027-12-06"), "gym", at = "20:00"),
            TaskEdit(d("2027-11-04"), "u-1", at = "06:00", min = 10, title = "Read", isAdded = true, scope = EditScope.WEEKDAY)
        )
        val new = PlanRenewal.renew(days, oldStart, oldEnd, d("2028-01-01"), d("2028-12-31"), RenewalMode.START_OVER, edits)
        assertEquals("leap year", 366, new.size)
        assertTrue(new.filter { it.date.dayOfWeek == DayOfWeek.FRIDAY }.all { it.tasks.single().at == "18:00" })
        assertTrue(new.filter { it.date.dayOfWeek == DayOfWeek.MONDAY }.all { it.tasks.single().at == "07:00" })
        assertTrue(new.filter { it.date.dayOfWeek == DayOfWeek.THURSDAY }.all { it.tasks.map { t -> t.id } == listOf("u-1", "gym") })
    }

    @Test fun halfYearAddsItsQuartersAndUsesTheirEndTargets() {
        val quarters = listOf(
            QuarterTarget("q1", "Quarter 1", d("2027-01-04"), d("2027-03-31"), 70, 35, 46, 24),
            QuarterTarget("q2", "Quarter 2", d("2027-04-01"), d("2027-06-30"), 76, 39, 100, 50),
            QuarterTarget("q3", "Quarter 3", d("2027-07-01"), d("2027-09-30"), 66, 36, 124, 50),
            QuarterTarget("q4", "Quarter 4", d("2027-10-01"), d("2027-12-31"), 66, 36, 136, 50)
        )
        val calc = TargetsCalculator()
        val first = calc.halfYearFor(d("2027-05-16"), quarters)!!
        assertTrue(first.firstHalf)
        assertEquals(d("2027-01-04"), first.start)
        assertEquals(d("2027-06-30"), first.end)
        assertEquals(146, first.goodDays)
        assertEquals(74, first.strength)
        assertEquals(100, first.dsaTotalByEnd)
        assertEquals(50, first.sqlTotalByEnd)
        val second = calc.halfYearFor(d("2027-08-01"), quarters)!!
        assertFalse(second.firstHalf)
        assertEquals(d("2027-07-01"), second.start)
        assertEquals(d("2027-12-31"), second.end)
        assertEquals(132, second.goodDays)
        assertEquals(72, second.strength)
        assertEquals(136, second.dsaTotalByEnd)
        assertNull(calc.halfYearFor(d("2027-03-01"), emptyList()))
    }

    @Test fun lateStartDropsPastQuarters() {
        val old = listOf(QuarterTarget("q1", "Quarter 1", d("2027-01-04"), d("2027-03-31"), 70, 35, 46, 24), QuarterTarget("q2", "Quarter 2", d("2027-04-01"), d("2027-06-30"), 76, 39, 100, 50))
        val quarters = PlanRenewal.quarters(old, emptyList(), d("2028-05-16"), d("2028-12-31"), RenewalMode.START_OVER)
        assertEquals(listOf("q2", "q3", "q4"), quarters.map { it.id })
        assertEquals(d("2028-05-16"), quarters.first().start)
        assertEquals("about half of the quarter", 38, quarters.first().goodDays)
    }

    // ---- Reviews ----

    @Test fun reviewsBecomeDue() {
        val first = d("2027-01-04")
        assertNull(ReviewSchedule.due(d("2027-01-09"), first, emptySet()))
        assertEquals("week:2027-01-10", ReviewSchedule.due(d("2027-01-10"), first, emptySet())?.id)
        assertEquals("still there later in the week", "week:2027-01-10", ReviewSchedule.due(d("2027-01-13"), first, emptySet())?.id)
        assertNull(ReviewSchedule.due(d("2027-01-13"), first, setOf("week:2027-01-10")))
        assertEquals("month:2027-02-28", ReviewSchedule.due(d("2027-02-28"), first, emptySet())?.id)
        assertEquals("quarter:2027-03-31", ReviewSchedule.due(d("2027-03-31"), first, emptySet())?.id)
        assertEquals("year:2027-12-31", ReviewSchedule.due(d("2028-01-05"), first, emptySet())?.id)
    }

    // ---- Statistics ----

    private fun fact(date: String, good: Boolean = true, weight: Float? = null, warmup: Boolean = false, waist: Float? = null) =
        DayFact(d(date), true, warmup, false, good, 6, GrandTotals(60, 1, 1), 1, weight, waist)

    @Test fun statsSkipWarmupAndHandleEmptyWeeks() {
        val stats = PeriodStats.of(listOf(fact("2027-01-03", warmup = true, weight = 99f), fact("2027-01-31", weight = 80f), fact("2027-02-01", weight = 79f)))
        assertEquals(2, stats.goodDays)
        assertEquals(120, stats.studyMin)
        assertEquals(-1f, stats.weightChange!!, 0.001f)
        val empty = PeriodStats.of(emptyList())
        assertEquals(0, empty.goodDays)
        assertNull("no data is never 0", empty.averageWeight)
    }

    @Test fun statsAverageWaistSkipsWarmupAndMissingDays() {
        val stats = PeriodStats.of(
            listOf(
                fact("2027-01-03", warmup = true, waist = 50f),
                fact("2027-01-10", waist = 34f),
                fact("2027-01-17", waist = 32f),
                fact("2027-01-24")
            )
        )
        assertEquals(33f, stats.averageWaist!!, 0.001f)
        assertNull("no waist is missing, never 0", PeriodStats.of(listOf(fact("2027-01-10"))).averageWaist)
        assertNull(PeriodStats.of(emptyList()).averageWaist)
    }

    @Test fun averageUsesOnlyTheLastSevenDays() {
        val average = PeriodStats.sevenDayAverage(listOf(d("2027-01-04") to 80f, d("2027-01-10") to 78f, d("2027-01-11") to 76f))
        assertEquals(79f, average[1].second, 0.001f)
        assertEquals(77f, average[2].second, 0.001f)
    }

    @Test fun dayMealsAreMissingWithoutMealsAndCountOnlyTicked() {
        val calc = DayMealCalculator()
        assertNull("no meals is missing, not 0", calc.sum(emptyList()))
        val summary = calc.sum(
            listOf(DayMealInfo(600, 30) to true, DayMealInfo(800, 40) to false)
        )!!
        assertEquals(1400, summary.caloriesPlanned)
        assertEquals(600, summary.caloriesTicked)
        assertEquals(70, summary.proteinPlanned)
        assertEquals(30, summary.proteinTicked)
        val noneTicked = calc.sum(listOf(DayMealInfo(600, 30) to false))!!
        assertEquals(0, noneTicked.caloriesTicked)
        assertEquals(0, noneTicked.proteinTicked)
    }

    @Test fun weightGoalLineFollowsGoalDateAndClipsToShownDays() {
        val anchor = d("2027-01-04")
        val monthStart = d("2027-01-01")
        val monthEnd = d("2027-01-31")
        val line = WeightGoal.line(80f, 70f, d("2027-02-03"), anchor, monthStart, monthEnd)!!
        assertEquals(d("2027-01-04"), line.fromDate)
        assertEquals(d("2027-01-31"), line.toDate)
        assertEquals(80f, line.fromKg, 0.001f)
        assertEquals(71f, line.toKg, 0.001f)
        val whole = WeightGoal.line(80f, 70f, d("2027-02-03"), anchor, d("2027-01-01"), d("2027-02-28"))!!
        assertEquals("ends on the goal date with the goal weight", d("2027-02-03"), whole.toDate)
        assertEquals(70f, whole.toKg, 0.001f)
        assertNull("no line after the goal date", WeightGoal.line(80f, 70f, d("2027-02-03"), anchor, d("2027-02-04"), d("2027-02-28")))
        val past = WeightGoal.line(80f, 70f, d("2027-01-01"), anchor, monthStart, monthEnd)!!
        assertEquals("a goal date before the start is flat at the goal", WeightGoalLine(monthStart, 70f, monthEnd, 70f), past)
    }

    @Test fun weightGoalLineFallsBackWithoutGoalDateOrStartWeight() {
        val anchor = d("2027-01-04")
        val start = d("2027-01-01")
        val end = d("2027-01-31")
        assertEquals(WeightGoalLine(start, 80f, end, 70f), WeightGoal.line(80f, 70f, null, anchor, start, end))
        assertEquals("without start weight the goal line stays flat", WeightGoalLine(start, 70f, end, 70f), WeightGoal.line(null, 70f, null, anchor, start, end))
        assertNull("no goal means no line", WeightGoal.line(80f, null, null, anchor, start, end))
        assertNull(WeightGoal.line(null, null, d("2027-02-03"), anchor, start, end))
    }

    // ---- Reminders ----

    private val day = d("2027-01-11")
    private fun plan(tasks: List<PlannedTask>, style: ReminderStyle = ReminderStyle.ALL, ticked: Set<String> = emptySet()) =
        ReminderPlanner.forDay(day, tasks, ticked, style, null)

    @Test fun beforeAndAfter() {
        val result = plan(listOf(task("a", "07:30", 45)))
        assertEquals(listOf("2027-01-11T07:20", "2027-01-11T08:15"), result.map { it.at.toString() })
    }

    @Test fun closeTasksShareOneReminder() {
        val joined = plan(listOf(task("a", "07:00", 30), task("b", "07:45", 30)))
        assertEquals(3, joined.size)
        assertEquals("a" to "b", joined[1].endedTaskId to joined[1].nextTaskId)
        assertEquals("16 minutes apart is two reminders", 4, plan(listOf(task("a", "07:00", 30), task("b", "07:46", 30))).size)
    }

    @Test fun keyStyleOffStyleAndTicked() {
        val tasks = listOf(task("start", "07:00", 10), task("m1", "09:00", 30), task("dsa", "11:00", 45, dsa = 1), task("snack", "17:00", 15))
        assertEquals(setOf("start", "dsa"), plan(tasks, ReminderStyle.KEY_ONES).flatMap { listOfNotNull(it.endedTaskId, it.nextTaskId) }.toSet())
        assertTrue(plan(tasks, ReminderStyle.OFF).isEmpty())
        assertTrue(plan(tasks, ReminderStyle.ALL, setOf("dsa")).none { it.nextTaskId == "dsa" || it.endedTaskId == "dsa" })
    }

    @Test fun onlyTheNext48Hours() {
        val all = (0L..4L).flatMap { ReminderPlanner.forDay(day.plusDays(it), listOf(task("a", "07:30", 45)), emptySet(), ReminderStyle.ALL, "22:30") }
        val now = LocalDateTime.parse("2027-01-11T08:00")
        val upcoming = ReminderPlanner.upcoming(all, now)
        assertTrue(upcoming.all { it.at > now && it.at <= now.plusHours(48) })
        assertEquals(6, upcoming.size)
    }

    @Test fun taskPastMidnightEndsTheNextDay() =
        assertEquals("2027-01-12T00:15", plan(listOf(task("a", "23:45", 30))).last().at.toString())
}
