package com.example.buildit.data

import androidx.room.withTransaction
import com.example.buildit.data.db.AppMetadataEntity
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.data.db.DayLogEntity
import com.example.buildit.data.db.GoalEntity
import com.example.buildit.data.db.PlanDayEntity
import com.example.buildit.data.db.PlanEntity
import com.example.buildit.data.db.ProblemCorrectionEntity
import com.example.buildit.data.db.ReviewEntity
import com.example.buildit.data.db.TaskTickEntity
import com.example.buildit.data.db.TimeOffEntity
import com.example.buildit.data.db.UserPlanEditEntity
import com.example.buildit.domain.DayFact
import com.example.buildit.domain.DayMealCalculator
import com.example.buildit.domain.DayMealInfo
import com.example.buildit.domain.GoalLink
import com.example.buildit.domain.GoodDayCalculator
import com.example.buildit.domain.HealthDay
import com.example.buildit.domain.PlanEdits
import com.example.buildit.domain.PlanRenewal
import com.example.buildit.domain.PlannedDay
import com.example.buildit.domain.PlannedTask
import com.example.buildit.domain.QuarterTarget
import com.example.buildit.domain.RenewalMode
import com.example.buildit.domain.RunCalculator
import com.example.buildit.domain.ShortGoals
import com.example.buildit.domain.TargetValues
import com.example.buildit.domain.TargetsCalculator
import com.example.buildit.domain.TaskEdit
import com.example.buildit.domain.TaskTotalInfo
import com.example.buildit.domain.TotalsCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

data class PlanInfo(
    val id: String,
    val title: String,
    val start: LocalDate,
    val end: LocalDate,
    val library: PlanLibraryJson,
    /** As the plan came, without the user's changes. */
    val original: PlanLibraryJson = library,
    val custom: PlanCustom = PlanCustom()
) {
    fun ticksFor(date: LocalDate): Int = custom.ticksFor(date, library.rules.goodDayTicks)

    val busyIds: Set<String> = library.busyDay.map { it.id }.toSet()
    val quarters: List<QuarterTarget> = library.quarters.map {
        QuarterTarget(
            it.id, it.title, LocalDate.parse(it.start), LocalDate.parse(it.end),
            it.goodDays, it.strengthSessions, it.dsaTotalByEnd, it.sqlTotalByEnd
        )
    }

    fun stepGoal(date: LocalDate): Int? =
        library.stepGoals.lastOrNull { LocalDate.parse(it.from) <= date }?.steps.takeIf { date in start..end }

    fun weeklyTargets(weekStart: LocalDate): TargetValues? = library.weeklyTargets?.let {
        TargetsCalculator().weeklyTargets(weekStart, end.year, it.untilJune30.toDomain(), it.afterJune30.toDomain())
    }

    private fun TargetValuesJson.toDomain() = TargetValues(goodDays, strength, stepDays, studyHours, dsa, sql)
}

data class DayData(
    val date: LocalDate,
    val plan: PlanInfo,
    val hasPlan: Boolean,
    val isWarmup: Boolean,
    val isTimeOff: Boolean,
    val isBusy: Boolean,
    val tasks: List<PlannedTask>,
    /** The full day, also while busy day is on: ticks made before the switch still count. */
    val normalTasks: List<PlannedTask>,
    val ticks: Map<String, TaskTickEntity>,
    val corrections: Map<String, ProblemCorrectionEntity>,
    val log: DayLogEntity?,
    val health: HealthDay? = null
) {
    // What the user typed always wins over what another app recorded.
    val steps: Int? get() = log?.steps ?: health?.steps?.toInt()
    val sleepHours: Float? get() = log?.sleepHours ?: health?.sleepHours
    val weight: Float? get() = log?.weight ?: health?.weightKg
}

/** The only place that reads and writes the plan and the user's data. */
class PlanRepository(
    private val db: BuildItDatabase,
    private val settings: UserSettingsRepository,
    private val clock: Clock,
    private val ensureImported: suspend () -> Unit
) {
    private val runCalculator = RunCalculator()
    private val totalsCalculator = TotalsCalculator()
    private val mealCalculator = DayMealCalculator()
    private var cachedPlans: List<PlanInfo>? = null

    private val _changes = MutableStateFlow(0)

    /** Goes up after every write, so open screens can refresh, also when a notification ticked a task. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private val customStore = PlanCustomStore(db, ::plans, ::today, { cachedPlans = null }, { changed(schedule = true) })
    private val fileStore = PlanFileStore(db, ::plans, ::today, { cachedPlans = null }, { changed(schedule = true) })
    val extras = ExtrasStore(db) { changed() }

    suspend fun setAlarmTask(taskId: String, on: Boolean) {
        extras.setAlarmTask(taskId, on)
        changed(schedule = true)
    }

    /** Set by the app to keep reminders in step with the plan. */
    var onScheduleChanged: suspend () -> Unit = {}

    fun today(): LocalDate = LocalDate.now(clock)

    // ---- Plans ----

    suspend fun plans(): List<PlanInfo> {
        cachedPlans?.let { return it }
        ensureImported()
        val stored = db.planDao().getPlans()
        val changes = stored.mapNotNull { plan -> db.metadataDao().getMetadata(PlanCustom.key(plan.id))?.let { plan.id to it } }.toMap()
        return withContext(Dispatchers.Default) {
            stored.map {
                val original = PlanLibraryParser.parse(it.libraryJson)
                val custom = changes[it.id]?.let(PlanCustom::decode) ?: PlanCustom()
                PlanInfo(it.id, it.title, LocalDate.parse(it.start), LocalDate.parse(it.end), custom.applyTo(original), original, custom)
            }
        }.also { cachedPlans = it }
    }

    /** The plan running on [date]. Before the first plan this is the first one, after the last the last one. */
    suspend fun planFor(date: LocalDate): PlanInfo = plans().let { all -> all.lastOrNull { it.start <= date } ?: all.first() }

    suspend fun firstDay(): LocalDate = plans().first().start

    /** Makes next year's plan. The old plan and everything ticked in it stay as they are. */
    suspend fun renew(start: LocalDate, mode: RenewalMode, carryGoals: Boolean): PlanInfo = withContext(Dispatchers.Default) {
        val old = plans().last()
        require(start > old.end) { "The new plan must start after the old one ends" }
        val end = PlanRenewal.endFor(start)
        val oldFrom = old.start.toString()
        val oldTo = old.end.toString()
        val tasks = db.planDao().getTasksInRange(oldFrom, oldTo).groupBy { it.date }
        val oldDays = db.planDao().getDaysInRange(oldFrom, oldTo).map { day ->
            PlannedDay(LocalDate.parse(day.date), tasks[day.date].orEmpty().map(PlanMapping::toTask), day.need, day.warmup)
        }
        val edits = db.userPlanEditDao().getEditsInRange(oldFrom, oldTo).map(PlanMapping::toEdit)
        val days = PlanRenewal.renew(oldDays, old.start, old.end, start, end, mode, edits)
        check(days.isNotEmpty()) { "Nothing to copy" }
        val quarters = PlanRenewal.quarters(old.quarters, days, start, end, mode)
        val rawLibrary = db.planDao().getPlans().last().libraryJson
        val library = LibraryRenewal.renew(rawLibrary, old.start, start, end, quarters, mode)
        val id = start.toString()

        db.withTransaction {
            db.planDao().insertPlan(PlanEntity(id, start.year.toString(), id, end.toString(), "renewed", library))
            days.forEach { day ->
                db.planDao().insertDay(PlanDayEntity(day.date.toString(), warmup = false, need = day.need))
                db.planDao().insertTasks(day.tasks.map { PlanMapping.toEntity(day.date, it) })
            }
            if (carryGoals) {
                db.goalDao().getGoalsForPlan(old.id).filter { !it.completed && !it.archived && !ShortGoals.isShort(it.quarterId) }.forEachIndexed { i, goal ->
                    db.goalDao().insertGoal(goal.copy(id = "$id:${UUID.randomUUID()}", planId = id, quarterId = quarters.first().id, sortOrder = i))
                }
            }
            // The 3 goals written in the yearly review.
            extras.nextGoals(old.end.year).filter { it.isNotBlank() }.forEachIndexed { i, title ->
                db.goalDao().insertGoal(GoalEntity("$id:next$i", title, GoalLink.MANUAL.category, planId = id, quarterId = quarters.first().id, sortOrder = 50 + i))
            }
            db.metadataDao().setMetadata(AppMetadataEntity("goals_seeded:$id", "true"))
            db.metadataDao().setMetadata(AppMetadataEntity(PlanCustom.key(id), old.custom.carriedTo(start, old.start, mode).encode()))
        }
        cachedPlans = null
        changed(schedule = true)
        plans().last()
    }

    /** Only a plan that has not started, and never the only one. */
    suspend fun canRemove(plan: PlanInfo): Boolean = plans().size > 1 && plan == plans().last() && plan.start > today()

    suspend fun removeFuturePlan(plan: PlanInfo) {
        check(canRemove(plan)) { "Only a plan that has not started can be removed" }
        val from = plan.start.toString()
        val to = plan.end.toString()
        db.withTransaction {
            db.planDao().deleteDays(from, to)
            db.userPlanEditDao().deleteEdits(from, to)
            db.goalDao().deleteGoalsForPlan(plan.id)
            db.planDao().deletePlan(plan.id)
            db.metadataDao().delete(PlanCustom.key(plan.id))
            db.metadataDao().delete("goals_seeded:${plan.id}")
        }
        cachedPlans = null
        changed(schedule = true)
    }

    // ---- Days ----

    suspend fun day(date: LocalDate): DayData = days(date, date).single()

    suspend fun days(from: LocalDate, to: LocalDate): List<DayData> = withContext(Dispatchers.Default) {
        val plans = plans()
        val first = plans.first().start
        val a = from.toString()
        val b = to.toString()
        val planDays = db.planDao().getDaysInRange(a, b).associateBy { it.date }
        val tasks = db.planDao().getTasksInRange(a, b).groupBy { it.date }
        val edits = db.userPlanEditDao().getEditsInRange(a, b).groupBy { it.date }
        val ticks = db.taskTickDao().getTicksInRange(a, b).groupBy { it.date }
        val logs = db.dayLogDao().getDayLogsInRange(a, b).associateBy { it.date }
        val corrections = db.problemCorrectionDao().getCorrectionsInRange(a, b).groupBy { it.date }
        val timeOff = db.timeOffDao().getAll().toSet()
        val health = db.healthDao().getRange(a, b).associateBy { it.date }
        val atHome = settings.current().trainAtHome
        val today = today()

        generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.map { date ->
            val key = date.toString()
            val plan = plans.lastOrNull { it.start <= date } ?: plans.first()
            val hasPlan = planDays.containsKey(key)
            val isBusy = hasPlan && logs[key]?.isBusyDay == true
            val normal = PlanEdits.apply(tasks[key].orEmpty().map(PlanMapping::toTask), edits[key].orEmpty().map(PlanMapping::toEdit))
                // Past days keep what was planned then.
                .map { if (date >= today) PlanMapping.withMyWorkout(it, plan) else it }
                .map { if (atHome && date >= today) atHome(it, plan.library) else it }
            DayData(
                date = date,
                plan = plan,
                hasPlan = hasPlan,
                isWarmup = planDays[key]?.warmup == true || date < first,
                isTimeOff = key in timeOff,
                isBusy = isBusy,
                tasks = if (isBusy) busyTasks(plan.library, date) else normal,
                normalTasks = normal,
                ticks = ticks[key].orEmpty().associateBy { it.taskId },
                corrections = corrections[key].orEmpty().associateBy { it.taskId },
                log = logs[key],
                health = health[key]?.toDay()
            )
        }.toList()
    }

    fun isGood(day: DayData, tickedIds: Set<String> = day.ticks.filterValues { it.done }.keys): Boolean =
        GoodDayCalculator(normalTicks = day.plan.ticksFor(day.date))
            .isGoodDay(day.isWarmup, tickedIds, day.plan.busyIds)

    suspend fun facts(from: LocalDate, to: LocalDate): List<DayFact> {
        val days = days(from, to)
        val kcalLevel = settings.current().kcalLevel
        return withContext(Dispatchers.Default) { days.map { fact(it, kcalLevel) } }
    }

    private fun fact(day: DayData, kcalLevel: Int): DayFact {
        val ticked = day.ticks.filterValues { it.done }.keys
        val all = (day.normalTasks + busyTasks(day.plan.library, day.date)).distinctBy { it.id }
        val meals = all.mapNotNull { task ->
            val meal = task.meal?.let { mealForLevel(day.plan.library.meals[it], kcalLevel) } ?: return@mapNotNull null
            DayMealInfo(meal.kcal, meal.proteinG) to (task.id in ticked)
        }
        return DayFact(
            date = day.date,
            hasPlan = day.hasPlan,
            isWarmup = day.isWarmup,
            isTimeOff = day.isTimeOff,
            isGood = isGood(day, ticked),
            ticks = ticked.size,
            totals = totalsCalculator.calculateTotals(all.map {
                TaskTotalInfo(
                    studyMin = it.studyMin ?: 0, dsa = it.dsa ?: 0, sql = it.sql ?: 0,
                    isTicked = it.id in ticked, isWarmup = day.isWarmup,
                    dsaCorrection = day.corrections[it.id]?.dsaCorrection,
                    sqlCorrection = day.corrections[it.id]?.sqlCorrection
                )
            }),
            strength = all.count { it.isStrength && it.id in ticked },
            weight = day.weight,
            waist = day.log?.waist,
            steps = day.steps,
            waterGlasses = day.log?.waterGlasses,
            sleepHours = day.sleepHours,
            stepGoalMet = day.steps?.let { steps -> day.plan.stepGoal(day.date)?.let { steps >= it } } == true,
            spendingPaise = day.log?.unplannedSpending ?: 0,
            skippedTitles = if (day.date < today() && !day.isTimeOff) {
                day.tasks.filter { it.id !in ticked }.map { it.title }
            } else emptyList(),
            mealSummary = mealCalculator.sum(meals)
        )
    }

    suspend fun run(): Int {
        val today = today()
        val first = firstDay()
        if (today < first) return 0
        // Look back in growing steps, so opening Today stays fast after years of use.
        var window = 60L
        while (true) {
            val from = maxOf(first, today.minusDays(window))
            val facts = facts(from, today).associateBy { it.date }
            var reached = today
            val run = runCalculator.calculateRun(today, from, { facts[it]?.isTimeOff == true }) {
                reached = it
                facts[it]?.isGood == true
            }
            if (reached > from || from == first) return run
            window *= 4
        }
    }

    // ---- Daily writes ----

    /** Ticking twice changes nothing. Returns false if it was already ticked. */
    suspend fun tick(date: LocalDate, taskId: String, differently: Boolean = false, source: String = "manual"): Boolean {
        val added = db.withTransaction {
            val existing = db.taskTickDao().getTicksForDate(date.toString()).any { it.taskId == taskId && it.done }
            if (!existing) {
                db.taskTickDao().insertTick(
                    TaskTickEntity(date.toString(), taskId, true, differently, source, clock.millis())
                )
            }
            !existing
        }
        if (added) changed(schedule = true)
        return added
    }

    /** Puts ticks back to exactly how they were: null means there was no tick. */
    suspend fun setTicks(date: LocalDate, ticks: Map<String, TaskTickEntity?>) {
        db.withTransaction {
            ticks.forEach { (taskId, tick) ->
                if (tick == null) db.taskTickDao().deleteTick(date.toString(), taskId) else db.taskTickDao().insertTick(tick)
            }
        }
        changed(schedule = true)
    }

    suspend fun updateLog(date: LocalDate, schedule: Boolean = false, change: (DayLogEntity) -> DayLogEntity) {
        db.withTransaction {
            val old = db.dayLogDao().getDayLog(date.toString()) ?: DayLogEntity(date.toString())
            db.dayLogDao().insertDayLog(change(old))
        }
        changed(schedule)
    }

    suspend fun adjustProblems(date: LocalDate, task: PlannedTask, isDsa: Boolean, delta: Int) {
        db.withTransaction {
            val old = db.problemCorrectionDao().getCorrectionsForDate(date.toString()).find { it.taskId == task.id }
                ?: ProblemCorrectionEntity(date.toString(), task.id)
            val current = if (isDsa) old.dsaCorrection ?: task.dsa ?: 0 else old.sqlCorrection ?: task.sql ?: 0
            val new = (current + delta).coerceAtLeast(0)
            db.problemCorrectionDao().insertCorrection(if (isDsa) old.copy(dsaCorrection = new) else old.copy(sqlCorrection = new))
        }
        changed()
    }

    suspend fun lastWeight(before: LocalDate): Float? {
        val typed = db.dayLogDao().getLastWeighed(before.toString())
        val recorded = db.healthDao().getLastWeight(before.toString())
        // The newer day wins; on the same day, the typed one.
        val latest = if (recorded != null && (typed == null || recorded.date > typed.date)) recorded.weightKg else typed?.weight
        return latest ?: settings.current().startWeightKg
    }

    /** Called after a health sync, so screens, goals and reminders catch up. */
    suspend fun healthChanged() = changed(schedule = true)

    // ---- Plan edits ----

    suspend fun saveEdit(edit: TaskEdit) {
        require(edit.date >= today()) { "Past days never change" }
        val dates = PlanEdits.datesFor(edit.scope, edit.date, planFor(edit.date).end)
        db.withTransaction {
            val from = dates.first().toString()
            val to = dates.last().toString()
            val planned = db.planDao().getTasksInRange(from, to).filter { it.id == edit.taskId }.map { it.date }.toSet()
            val existing = db.userPlanEditDao().getEditsInRange(from, to).filter { it.taskId == edit.taskId }.associateBy { it.date }
            val planDays = db.planDao().getDaysInRange(from, to).map { it.date }.toSet()
            dates.map { it.toString() }.forEach { date ->
                val old = existing[date]
                val isAdded = edit.isAdded || old?.isAdded == true
                val applies = date in planned || old?.isAdded == true || (edit.isAdded && date in planDays)
                // A change of time keeps an earlier change of title or note.
                if (applies) db.userPlanEditDao().insertEdit(
                    UserPlanEditEntity(date, edit.taskId, edit.at, edit.min, edit.title ?: old?.newTitle, edit.sub ?: old?.newSub, edit.skipped, edit.scope.key, isAdded)
                )
            }
        }
        changed(schedule = true)
    }

    fun newTaskId(): String = "u-${UUID.randomUUID()}"

    /** Removes every change from today on. Past days keep what they were. */
    suspend fun restoreOriginalPlan() {
        db.userPlanEditDao().deleteEdits(today().toString(), "9999-12-31")
        changed(schedule = true)
    }

    suspend fun timeOff(): List<LocalDate> = db.timeOffDao().getAll().map(LocalDate::parse)

    suspend fun setTimeOff(from: LocalDate, to: LocalDate, off: Boolean) {
        require(from <= to)
        if (off) {
            db.timeOffDao().insert(generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.map { TimeOffEntity(it.toString()) }.toList())
        } else {
            db.timeOffDao().delete(from.toString(), to.toString())
        }
        changed(schedule = true)
    }

    // ---- My own rules, meals and lists ----

    suspend fun customise(planId: String, change: (PlanCustom) -> PlanCustom) = customStore.customise(planId, change)

    /** Puts rules, targets, meals and lists back. Good days already earned stay as they were. */
    suspend fun resetCustom(planId: String) = customStore.reset(planId)

    // ---- Plan files ----

    suspend fun exportPlanFile(planId: String): String = fileStore.export(planId)

    /** Checks a plan file and moves it to start after the last plan. Nothing is saved yet. */
    suspend fun readPlanFile(text: String): PlanFile = fileStore.read(text)

    suspend fun addPlan(file: PlanFile) = fileStore.add(file)

    // ---- Goals and reviews ----

    suspend fun goals(plan: PlanInfo): List<GoalEntity> {
        val seededKey = "goals_seeded:${plan.id}"
        db.withTransaction {
            if (db.metadataDao().getMetadata(seededKey) != "true") {
                plan.library.quarters.forEach { quarter ->
                    quarter.mustFinish.forEachIndexed { i, item ->
                        db.goalDao().insertGoal(
                            GoalEntity("${plan.id}:${item.id}", item.title, "must_finish", planId = plan.id, quarterId = quarter.id, sortOrder = i)
                        )
                    }
                }
                db.metadataDao().setMetadata(AppMetadataEntity(seededKey, "true"))
            }
        }
        return db.goalDao().getGoalsForPlan(plan.id)
    }

    suspend fun celebratedRewards(planId: String): Set<Int> =
        db.metadataDao().getMetadata("celebrated:$planId").orEmpty().split(',').mapNotNull(String::toIntOrNull).toSet()

    suspend fun markRewardsCelebrated(planId: String, goodDays: List<Int>) {
        val all = celebratedRewards(planId) + goodDays
        db.metadataDao().setMetadata(AppMetadataEntity("celebrated:$planId", all.joinToString(",")))
        changed()
    }

    suspend fun saveGoal(goal: GoalEntity) {
        db.goalDao().insertGoal(goal)
        changed()
    }

    suspend fun reviews(): List<ReviewEntity> = db.reviewDao().getAll()
    suspend fun review(id: String): ReviewEntity? = db.reviewDao().get(id)
    suspend fun saveReview(review: ReviewEntity) {
        db.reviewDao().save(review)
        changed()
    }

    /** After a restore everything may be different. */
    suspend fun reloadAll() {
        cachedPlans = null
        changed(schedule = true)
    }

    private suspend fun changed(schedule: Boolean = false) {
        _changes.update { it + 1 }
        if (schedule) onScheduleChanged()
    }

    // ---- Mapping ----

    private fun busyTasks(library: PlanLibraryJson, date: LocalDate): List<PlannedTask> {
        val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
        return library.busyDay.map {
            val min = if (weekend) it.weekendMin ?: it.min else it.min
            PlannedTask(
                id = it.id, at = it.at, min = min,
                title = if (weekend) it.weekendTitle ?: it.title else it.title,
                sub = it.sub,
                studyMin = if (weekend && it.studyMin != null) it.weekendMin ?: it.studyMin else it.studyMin
            )
        }
    }

    private fun atHome(task: PlannedTask, library: PlanLibraryJson): PlannedTask {
        val gym = listOfNotNull(library.workouts["A"]?.title, library.workouts["B"]?.title)
        val home = library.workouts["H"] ?: return task
        return if (task.isStrength && gym.any { task.title.startsWith(it) }) {
            task.copy(title = home.title, steps = home.steps, sub = null)
        } else task
    }
}
