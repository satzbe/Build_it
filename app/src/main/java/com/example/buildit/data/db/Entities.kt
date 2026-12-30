package com.example.buildit.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.buildit.domain.ExerciseSession
import com.example.buildit.domain.HealthDay
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import kotlinx.serialization.Serializable

@Entity(tableName = "plan_days")
data class PlanDayEntity(
    @PrimaryKey val date: String,
    val warmup: Boolean,
    val need: Int
)

@Entity(
    tableName = "plan_tasks",
    primaryKeys = ["date", "id"],
    foreignKeys = [
        ForeignKey(
            entity = PlanDayEntity::class,
            parentColumns = ["date"],
            childColumns = ["date"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("date")]
)
data class PlanTaskEntity(
    val date: String,
    val id: String,
    val at: String,
    val min: Int,
    val title: String,
    val sub: String?,
    val stepsJson: String,
    val kind: String?,
    val studyMin: Int?,
    val dsa: Int?,
    val sql: Int?,
    val meal: String?
)

@Entity(tableName = "day_logs")
data class DayLogEntity(
    @PrimaryKey val date: String,
    val isBusyDay: Boolean = false,
    val weight: Float? = null,
    val waist: Float? = null,
    val note: String? = null,
    val unplannedSpending: Long? = null,
    val steps: Int? = null,
    val waterGlasses: Int? = null,
    val sleepHours: Float? = null
)

@Entity(
    tableName = "task_ticks",
    primaryKeys = ["date", "taskId"]
)
data class TaskTickEntity(
    val date: String,
    val taskId: String,
    val done: Boolean,
    val didItDifferently: Boolean = false,
    val source: String = "manual",
    val timestamp: Long = 0L
)

@Entity(
    tableName = "problem_corrections",
    primaryKeys = ["date", "taskId"]
)
data class ProblemCorrectionEntity(
    val date: String,
    val taskId: String,
    val dsaCorrection: Int? = null,
    val sqlCorrection: Int? = null
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val targetValue: Float? = null,
    val currentValue: Float? = null,
    val completed: Boolean = false,
    val archived: Boolean = false,
    @ColumnInfo(defaultValue = "") val planId: String = "",
    val quarterId: String? = null,
    val why: String? = null,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0
)

@Entity(
    tableName = "user_plan_edits",
    primaryKeys = ["date", "taskId"]
)
data class UserPlanEditEntity(
    val date: String,
    val taskId: String,
    val newAt: String? = null,
    val newMin: Int? = null,
    val newTitle: String? = null,
    val newSub: String? = null,
    val skipped: Boolean = false,
    @ColumnInfo(defaultValue = "day") val scope: String = "day",
    @ColumnInfo(defaultValue = "0") val isAdded: Boolean = false
)

@Entity(tableName = "app_metadata")
data class AppMetadataEntity(
    @PrimaryKey val key: String,
    val value: String
)

/** One yearly plan. Old years stay, so history is never lost. [id] is the first day. */
@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey val id: String,
    val title: String,
    val start: String,
    val end: String,
    val source: String,
    val libraryJson: String
)

@Entity(tableName = "time_off")
data class TimeOffEntity(@PrimaryKey val date: String)

@Entity(tableName = "reviews")
data class ReviewEntity(
    @PrimaryKey val id: String,
    val type: String,
    val periodStart: String,
    val periodEnd: String,
    val wentWell: String = "",
    val didNot: String = "",
    val change: String = "",
    val lastChangeWorked: Boolean? = null,
    val done: Boolean = false
)

@Serializable
data class PlanDayJson(
    val date: String,
    val warmup: Boolean? = null,
    val need: Int = 6,
    val tasks: List<PlanTaskJson>
)

@Serializable
data class PlanTaskJson(
    val id: String,
    val at: String,
    val min: Int,
    val title: String,
    val sub: String? = null,
    val steps: List<String> = emptyList(),
    val kind: String? = null,
    val studyMin: Int? = null,
    val dsa: Int? = null,
    val sql: Int? = null,
    val meal: String? = null
)

/** What Health Connect held for one day, so screens work without asking it each time. */
@Entity(tableName = "health_days")
data class HealthDayEntity(
    @PrimaryKey val date: String,
    val steps: Long?,
    val distanceM: Double?,
    val kcalBurned: Double?,
    val sleepHours: Float?,
    val weightKg: Float?,
    val heartRate: Long?,
    val restingHeartRate: Long?,
    val systolic: Int?,
    val diastolic: Int?,
    val exercisesJson: String,
    val source: String,
    val syncedAt: Long
) {
    fun toDay() = HealthDay(
        LocalDate.parse(date), steps, distanceM, kcalBurned, sleepHours, weightKg, heartRate, restingHeartRate, systolic, diastolic,
        Json.decodeFromString(ListSerializer(ExerciseSession.serializer()), exercisesJson)
    )

    companion object {
        fun of(day: HealthDay, source: String, syncedAt: Long) = HealthDayEntity(
            day.date.toString(), day.steps, day.distanceM, day.kcalBurned, day.sleepHours, day.weightKg, day.heartRate,
            day.restingHeartRate, day.systolic, day.diastolic,
            Json.encodeToString(ListSerializer(ExerciseSession.serializer()), day.exercises), source, syncedAt
        )
    }
}
