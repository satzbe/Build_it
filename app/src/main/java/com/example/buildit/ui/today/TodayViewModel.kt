package com.example.buildit.ui.today

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.buildit.AppContainer
import com.example.buildit.data.DayData
import com.example.buildit.data.PlanInfo
import com.example.buildit.data.UserSettings
import com.example.buildit.data.db.DayLogEntity
import com.example.buildit.data.db.ProblemCorrectionEntity
import com.example.buildit.data.db.TaskTickEntity
import com.example.buildit.domain.AttachedFile
import com.example.buildit.domain.DayJournal
import com.example.buildit.domain.DayPart
import com.example.buildit.domain.HealthDay
import com.example.buildit.domain.HealthType
import com.example.buildit.domain.dayPart
import com.example.buildit.domain.Cheer
import com.example.buildit.domain.Cheers
import com.example.buildit.domain.PeriodStats
import com.example.buildit.domain.PlannedTask
import com.example.buildit.domain.ReviewPeriod
import com.example.buildit.domain.ReviewSchedule
import com.example.buildit.domain.ReviewType
import com.example.buildit.domain.ShortGoals
import com.example.buildit.domain.SleepSpan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class WeekDayInfo(
    val date: LocalDate,
    val isGoodDay: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
    val hasPlan: Boolean
)

/** At most one card at a time, so Today stays calm. */
sealed interface TodayCard {
    data class RenewPlan(val planTitle: String, val end: LocalDate, val nextYear: Int) : TodayCard
    data class ReviewDue(val period: ReviewPeriod) : TodayCard
    data object BackupDue : TodayCard
}

sealed interface TodayUiState {
    data object Loading : TodayUiState
    data class Empty(
        val date: LocalDate,
        val weekDays: List<WeekDayInfo>,
        val daysUntilStart: Long?,
        val card: TodayCard?,
        val dayPart: DayPart?
    ) : TodayUiState
    data class Content(
        val date: LocalDate,
        val today: LocalDate,
        val canEdit: Boolean,
        val isBusyDay: Boolean,
        val isTimeOff: Boolean,
        val dayNumber: Int?,
        val planDays: Int,
        val isWarmup: Boolean,
        val weekDays: List<WeekDayInfo>,
        val tasks: List<PlannedTask>,
        val ticks: Map<String, TaskTickEntity>,
        val corrections: Map<String, ProblemCorrectionEntity>,
        val dayLog: DayLogEntity?,
        val lastWeightKg: Float?,
        val nowTaskId: String?,
        val isGoodDay: Boolean,
        val justBecameGoodDay: Boolean,
        val undoEventId: Long,
        val run: Int,
        val stepGoal: Int?,
        val cheers: List<Cheer>,
        val focus: String?,
        val card: TodayCard?,
        val settings: UserSettings,
        val plan: PlanInfo,
        val dayPart: DayPart?,
        val journal: DayJournal,
        val alarmTaskIds: Set<String>,
        val health: HealthDay?,
        val healthTypes: Set<HealthType>,
        val latestWeightKg: Float?,
        /** Unticked tasks whose time ended before the one shown as "Now". */
        val earlierOpen: Int
    ) : TodayUiState
    data object Error : TodayUiState
}

private data class Undo(val date: LocalDate, val before: Map<String, TaskTickEntity?>, val atMillis: Long)

class TodayViewModel(
    private val container: AppContainer,
    private val vibrator: Vibrator? = null
) : ViewModel() {

    private val repository = container.repository
    private val _uiState = MutableStateFlow<TodayUiState>(TodayUiState.Loading)
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private val today = MutableStateFlow(LocalDate.now(container.clock))
    private val selected = MutableStateFlow(today.value)
    private val minute = MutableStateFlow(0)
    private val tickMutex = Mutex()
    private var undo: Undo? = null
    private var undoEventId = 0L
    private var justBecameGoodDay = false

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Pull to refresh: read Health Connect again. */
    fun refreshHealth() {
        viewModelScope.launch {
            _refreshing.value = true
            try {
                container.health.sync()
            } finally {
                _refreshing.value = false
            }
            minute.value++
        }
    }

    init {
        viewModelScope.launch {
            combine(selected, minute, repository.changes, container.settings.settings) { date, _, _, settings -> date to settings }
                .collectLatest { (date, settings) ->
                    _uiState.value = try {
                        load(date, settings)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        TodayUiState.Error
                    }
                }
        }
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                refreshClock()
            }
        }
    }

    /** Moves to the new day after midnight, also when the app comes back after a night in the background. */
    fun refreshClock() {
        val now = LocalDate.now(container.clock)
        val old = today.value
        if (now != old) {
            today.value = now
            if (selected.value == old) selected.value = now
        }
        minute.value++
    }

    fun selectDate(date: LocalDate) {
        if (selected.value == date) return
        undo = null
        justBecameGoodDay = false
        selected.value = date
    }

    fun goToToday() = selectDate(today.value)

    fun undoLastTick() {
        val entry = undo ?: return
        undo = null
        // A little longer than the message is visible, so a tap at the last moment still counts.
        if (System.currentTimeMillis() - entry.atMillis > 6_000L) return
        justBecameGoodDay = false
        viewModelScope.launch { tickMutex.withLock { repository.setTicks(entry.date, entry.before) } }
    }

    fun toggleTick(task: PlannedTask, didItDifferently: Boolean = false) {
        val state = editable() ?: return
        viewModelScope.launch {
            // Read the saved tick inside the lock, so a quick second tap sees the first tap's write.
            tickMutex.withLock {
                val day = repository.day(state.date)
                val existing = day.ticks[task.id]?.takeIf { it.done }
                rememberUndo(state, mapOf(task.id to existing))
                if (existing != null) {
                    justBecameGoodDay = false
                    repository.setTicks(state.date, mapOf(task.id to null))
                } else {
                    val wasGood = repository.isGood(day)
                    val nowGood = repository.isGood(day, day.ticks.filterValues { it.done }.keys + task.id)
                    justBecameGoodDay = justBecameGoodDay || (!wasGood && nowGood)
                    vibrateTick()
                    repository.tick(state.date, task.id, didItDifferently)
                }
            }
        }
    }

    fun tickDueTasks() {
        val state = editable() ?: return
        if (state.date != today.value) return
        val now = LocalTime.now(container.clock)
        val due = state.tasks.filter { LocalTime.parse(it.at) <= now && state.ticks[it.id]?.done != true }.map { it.id }
        if (due.isEmpty()) return
        rememberUndo(state, due.associateWith { null })
        markGoodDay(state, due.toSet())
        vibrateTick()
        val millis = container.clock.millis()
        viewModelScope.launch {
            repository.setTicks(state.date, due.associateWith { TaskTickEntity(state.date.toString(), it, true, false, "manual", millis) })
        }
    }

    private fun rememberUndo(state: TodayUiState.Content, before: Map<String, TaskTickEntity?>) {
        undo = Undo(state.date, before, System.currentTimeMillis())
        undoEventId++
    }

    private fun markGoodDay(state: TodayUiState.Content, added: Set<String>) {
        val day = currentDay ?: return
        val ticked = state.ticks.filterValues { it.done }.keys
        justBecameGoodDay = justBecameGoodDay || (!state.isGoodDay && repository.isGood(day, ticked + added))
    }

    fun setBusyDay(enabled: Boolean) = write { state -> repository.updateLog(state.date, schedule = true) { it.copy(isBusyDay = enabled) } }

    fun endTimeOff() = write { state -> repository.setTimeOff(state.date, state.date, off = false) }

    fun setWeight(kg: Float) = write { state -> repository.updateLog(state.date) { it.copy(weight = kg.coerceIn(20f, 400f)) } }

    fun setWaist(inches: Float) = write { state -> repository.updateLog(state.date) { it.copy(waist = inches.coerceIn(15f, 100f)) } }

    fun setSteps(steps: Int) = write { state -> repository.updateLog(state.date) { it.copy(steps = steps.coerceIn(0, 100_000)) } }

    fun setWater(glasses: Int) = write { state -> repository.updateLog(state.date) { it.copy(waterGlasses = glasses.coerceIn(0, 30)) } }

    fun setSleep(hours: Float) = write { state -> repository.updateLog(state.date) { it.copy(sleepHours = hours.coerceIn(0f, 16f)) } }

    /** Saves the night's hours and remembers the two times for tomorrow. */
    fun setSleepTimes(bed: String, wake: String) {
        setSleep(SleepSpan.hours(bed, wake))
        viewModelScope.launch { container.settings.update { it.copy(bedTime = bed, wakeTime = wake) } }
    }

    fun addUnplannedSpending(paise: Long) = write { state ->
        repository.updateLog(state.date) { it.copy(unplannedSpending = (it.unplannedSpending ?: 0L) + paise) }
    }

    fun clearSpending() = write { state -> repository.updateLog(state.date) { it.copy(unplannedSpending = null) } }

    fun setNote(date: LocalDate, note: String) {
        viewModelScope.launch { repository.updateLog(date) { it.copy(note = note.take(DayJournal.NOTE_LIMIT).ifBlank { null }) } }
    }

    fun setTaskNote(date: LocalDate, taskId: String, note: String) = journal(date) { it.withTaskNote(taskId, note) }

    fun attach(date: LocalDate, taskId: String?, uri: String, name: String) = journal(date) { it.attach(AttachedFile(uri, name, taskId)) }

    fun removeFile(date: LocalDate, file: AttachedFile) = journal(date) { it.detach(file) }

    fun setAlarm(taskId: String, on: Boolean) {
        viewModelScope.launch { repository.setAlarmTask(taskId, on) }
    }

    private fun journal(date: LocalDate, change: (DayJournal) -> DayJournal) {
        viewModelScope.launch { repository.extras.updateJournal(date, change) }
    }

    fun adjustProblemCount(task: PlannedTask, isDsa: Boolean, delta: Int) =
        write { state -> repository.adjustProblems(state.date, task, isDsa, delta) }

    private fun editable() = (_uiState.value as? TodayUiState.Content)?.takeIf { it.canEdit }

    private fun write(block: suspend (TodayUiState.Content) -> Unit) {
        val state = editable() ?: return
        viewModelScope.launch { block(state) }
    }

    private fun vibrateTick() {
        if (vibrator?.hasVibrator() != true) return
        runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    private var currentDay: DayData? = null

    private suspend fun load(date: LocalDate, settings: UserSettings): TodayUiState {
        val today = today.value
        val day = repository.day(date)
        currentDay = day
        val monday = date.with(DayOfWeek.MONDAY)
        val weekDays = repository.facts(monday, monday.plusDays(6)).map {
            WeekDayInfo(it.date, it.isGood, it.date == today, it.date == date, it.hasPlan)
        }
        val card = card(today, settings)
        val greeting = if (date == today) dayPart(LocalTime.now(container.clock)) else null
        if (!day.hasPlan) {
            val until = ChronoUnit.DAYS.between(date, repository.firstDay())
            return TodayUiState.Empty(date, weekDays, until.takeIf { it > 0 }, card, greeting)
        }

        val now = LocalTime.now(container.clock)
        val open = day.tasks.filter { day.ticks[it.id]?.done != true }
        val current = open.firstOrNull { now < LocalTime.parse(it.at).plusMinutes(it.min.toLong()) || LocalTime.parse(it.at).plusMinutes(it.min.toLong()) < LocalTime.parse(it.at) }
        return TodayUiState.Content(
            date = date,
            today = today,
            canEdit = date <= today,
            isBusyDay = day.isBusy,
            isTimeOff = day.isTimeOff,
            dayNumber = if (day.isWarmup) null else ChronoUnit.DAYS.between(day.plan.start, date).toInt() + 1,
            planDays = ChronoUnit.DAYS.between(day.plan.start, day.plan.end).toInt() + 1,
            isWarmup = day.isWarmup,
            weekDays = weekDays,
            tasks = day.tasks,
            ticks = day.ticks,
            corrections = day.corrections,
            dayLog = day.log,
            lastWeightKg = repository.lastWeight(date),
            nowTaskId = (if (date == today) current ?: open.firstOrNull() else open.firstOrNull())?.id,
            isGoodDay = repository.isGood(day),
            justBecameGoodDay = justBecameGoodDay,
            undoEventId = undoEventId,
            run = repository.run(),
            stepGoal = day.plan.stepGoal(date),
            cheers = if (date == today) cheers(day, settings) else emptyList(),
            focus = focus(today),
            card = card,
            settings = settings,
            plan = day.plan,
            dayPart = greeting,
            journal = repository.extras.journal(date),
            alarmTaskIds = repository.extras.alarmTasks(),
            health = day.health,
            healthTypes = container.health.granted(),
            latestWeightKg = repository.lastWeight(date.plusDays(1)),
            earlierOpen = if (date == today && current != null) open.indexOf(current) else 0
        )
    }

    /** Today, this week, this quarter and weight: whatever is worth a kind word. */
    private suspend fun cheers(day: DayData, settings: UserSettings): List<Cheer> {
        val date = day.date
        val ticked = day.ticks.filterValues { it.done }.keys
        val need = when {
            day.isWarmup -> 2
            day.isBusy -> day.tasks.size
            else -> day.plan.ticksFor(date)
        }
        val monday = date.with(DayOfWeek.MONDAY)
        val week = PeriodStats.of(repository.facts(monday, date)).goodDays
        val weekTarget = day.plan.weeklyTargets(monday)?.goodDays?.takeIf { it > 0 } ?: Cheers.DEFAULT_WEEK_TARGET
        val quarter = day.plan.quarters.firstOrNull { date in it.start..it.end }
        val inQuarter = quarter?.let { PeriodStats.of(repository.facts(it.start, date)).goodDays } ?: 0
        val goalDate = settings.goalDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val goals = repository.goals(day.plan).filter { !it.archived }
        fun done(key: String) = ShortGoals.allDone(goals.filter { it.quarterId == key }.map { it.completed })
        return listOfNotNull(
            Cheers.weight(settings.startWeightKg, settings.goalWeightKg, repository.lastWeight(date.plusDays(1)), date, goalDate),
            Cheers.quarter(inQuarter, quarter?.goodDays ?: 0) ?: Cheers.week(week, weekTarget),
            Cheers.day(ticked.size, need, repository.isGood(day)),
            Cheer.OwnWeekGoalsDone.takeIf { done(ShortGoals.weekKey(date)) },
            Cheer.OwnMonthGoalsDone.takeIf { done(ShortGoals.monthKey(date)) }
        )
    }

    private suspend fun card(today: LocalDate, settings: UserSettings): TodayCard? {
        val last = repository.plans().last()
        if (today >= last.end.minusDays(30)) {
            return TodayCard.RenewPlan(last.title, last.end, maxOf(last.end.plusDays(1), today).year)
        }
        val done = repository.reviews().filter { it.done }.map { it.id }.toSet()
        ReviewSchedule.due(today, repository.firstDay(), done)?.let { return TodayCard.ReviewDue(it) }
        return if (settings.backupDue(today)) TodayCard.BackupDue else null
    }

    /** "What I will change" from the last weekly review, shown during the week after it. */
    private suspend fun focus(today: LocalDate): String? = repository.reviews()
        .firstOrNull { it.done && it.type == ReviewType.WEEK.key && it.change.isNotBlank() }
        ?.takeIf { today <= LocalDate.parse(it.periodEnd).plusDays(7) }?.change
}

internal fun Context.vibrator(): Vibrator? = getSystemService(Vibrator::class.java)
