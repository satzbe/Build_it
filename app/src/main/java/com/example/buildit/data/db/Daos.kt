package com.example.buildit.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PlanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDay(day: PlanDayEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<PlanTaskEntity>)

    @Query("SELECT COUNT(*) FROM plan_days")
    suspend fun getDayCount(): Int

    @Query("SELECT COUNT(*) FROM plan_tasks")
    suspend fun getTaskCount(): Int

    @Query("SELECT * FROM plan_days WHERE date = :date")
    suspend fun getDay(date: String): PlanDayEntity?

    @Query("SELECT * FROM plan_days WHERE date >= :start AND date <= :end ORDER BY date ASC")
    suspend fun getDaysInRange(start: String, end: String): List<PlanDayEntity>

    @Query("SELECT * FROM plan_tasks WHERE date = :date ORDER BY at ASC")
    suspend fun getTasksForDate(date: String): List<PlanTaskEntity>

    @Query("SELECT * FROM plan_tasks WHERE date >= :start AND date <= :end ORDER BY date ASC, at ASC")
    suspend fun getTasksInRange(start: String, end: String): List<PlanTaskEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlan(plan: PlanEntity)

    @Query("SELECT * FROM plans ORDER BY start")
    suspend fun getPlans(): List<PlanEntity>

    @Query("DELETE FROM plans WHERE id = :id")
    suspend fun deletePlan(id: String)

    @Query("DELETE FROM plan_days WHERE date >= :start AND date <= :end")
    suspend fun deleteDays(start: String, end: String)
}

@Dao
interface DayLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDayLog(log: DayLogEntity)

    @Query("SELECT * FROM day_logs WHERE date = :date")
    suspend fun getDayLog(date: String): DayLogEntity?

    @Query("SELECT * FROM day_logs WHERE date >= :start AND date <= :end")
    suspend fun getDayLogsInRange(start: String, end: String): List<DayLogEntity>

    @Query("SELECT weight FROM day_logs WHERE date < :beforeDate AND weight IS NOT NULL ORDER BY date DESC LIMIT 1")
    suspend fun getLastWeight(beforeDate: String): Float?

    @Query("SELECT * FROM day_logs WHERE date < :beforeDate AND weight IS NOT NULL ORDER BY date DESC LIMIT 1")
    suspend fun getLastWeighed(beforeDate: String): DayLogEntity?
}

@Dao
interface HealthDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(day: HealthDayEntity)

    @Query("SELECT * FROM health_days WHERE date >= :start AND date <= :end")
    suspend fun getRange(start: String, end: String): List<HealthDayEntity>

    @Query("SELECT * FROM health_days WHERE date < :beforeDate AND weightKg IS NOT NULL ORDER BY date DESC LIMIT 1")
    suspend fun getLastWeight(beforeDate: String): HealthDayEntity?
}

@Dao
interface TaskTickDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTick(tick: TaskTickEntity)

    @Query("SELECT * FROM task_ticks WHERE date = :date")
    suspend fun getTicksForDate(date: String): List<TaskTickEntity>

    @Query("SELECT * FROM task_ticks WHERE date >= :start AND date <= :end")
    suspend fun getTicksInRange(start: String, end: String): List<TaskTickEntity>

    @Query("DELETE FROM task_ticks WHERE date = :date AND taskId = :taskId")
    suspend fun deleteTick(date: String, taskId: String)
}

@Dao
interface ProblemCorrectionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCorrection(correction: ProblemCorrectionEntity)

    @Query("SELECT * FROM problem_corrections WHERE date = :date")
    suspend fun getCorrectionsForDate(date: String): List<ProblemCorrectionEntity>

    @Query("SELECT * FROM problem_corrections WHERE date >= :start AND date <= :end")
    suspend fun getCorrectionsInRange(start: String, end: String): List<ProblemCorrectionEntity>
}

@Dao
interface GoalDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalEntity)

    @Query("SELECT * FROM goals")
    suspend fun getAllGoals(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE planId = :planId ORDER BY quarterId, sortOrder, title")
    suspend fun getGoalsForPlan(planId: String): List<GoalEntity>

    @Query("DELETE FROM goals WHERE planId = :planId")
    suspend fun deleteGoalsForPlan(planId: String)
}

@Dao
interface UserPlanEditDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEdit(edit: UserPlanEditEntity)

    @Query("SELECT * FROM user_plan_edits WHERE date = :date")
    suspend fun getEditsForDate(date: String): List<UserPlanEditEntity>

    @Query("SELECT * FROM user_plan_edits WHERE date >= :start AND date <= :end")
    suspend fun getEditsInRange(start: String, end: String): List<UserPlanEditEntity>

    @Query("DELETE FROM user_plan_edits WHERE date >= :start AND date <= :end")
    suspend fun deleteEdits(start: String, end: String)
}

@Dao
interface MetadataDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setMetadata(metadata: AppMetadataEntity)

    @Query("SELECT value FROM app_metadata WHERE `key` = :key")
    suspend fun getMetadata(key: String): String?

    @Query("DELETE FROM app_metadata WHERE `key` = :key")
    suspend fun delete(key: String)
}


@Dao
interface TimeOffDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(days: List<TimeOffEntity>)

    @Query("SELECT date FROM time_off ORDER BY date")
    suspend fun getAll(): List<String>

    @Query("DELETE FROM time_off WHERE date >= :start AND date <= :end")
    suspend fun delete(start: String, end: String)
}

@Dao
interface ReviewDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(review: ReviewEntity)

    @Query("SELECT * FROM reviews ORDER BY periodEnd DESC")
    suspend fun getAll(): List<ReviewEntity>

    @Query("SELECT * FROM reviews WHERE id = :id")
    suspend fun get(id: String): ReviewEntity?
}
