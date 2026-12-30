package com.example.buildit.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.buildit.domain.ExerciseKind
import com.example.buildit.domain.ExerciseSession
import com.example.buildit.domain.HealthDay
import com.example.buildit.domain.HealthType
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.reflect.KClass

/** Reads Health Connect. It never writes. */
class HealthConnectSource(context: Context) : HealthSource {
    private val appContext = context.applicationContext
    val available get() = HealthConnectClient.getSdkStatus(appContext) == HealthConnectClient.SDK_AVAILABLE
    private val client by lazy { HealthConnectClient.getOrCreate(appContext) }

    private suspend fun permissions(): Set<String> = if (available) client.permissionController.getGrantedPermissions() else emptySet()

    override suspend fun granted(): Set<HealthType> {
        val held = permissions()
        return HealthType.entries.filter { permission(it) in held }.toSet()
    }

    suspend fun historyGranted() = HISTORY in permissions()
    suspend fun backgroundGranted() = BACKGROUND in permissions()

    fun historySupported() = supported(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY)
    fun backgroundSupported() = supported(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND)

    private fun supported(feature: Int) =
        available && client.features.getFeatureStatus(feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    override suspend fun read(from: LocalDate, to: LocalDate, types: Set<HealthType>): List<HealthDay> {
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.associateWith { HealthDay(it) }.toMutableMap()
        fun change(date: LocalDate, block: (HealthDay) -> HealthDay) {
            days[date]?.let { days[date] = block(it) }
        }
        val start = from.atStartOfDay()
        val end = to.plusDays(1).atStartOfDay()

        if (HealthType.STEPS in types) daily(StepsRecord.COUNT_TOTAL, start, end) { date, r ->
            change(date) { it.copy(steps = r[StepsRecord.COUNT_TOTAL]) }
        }
        if (HealthType.DISTANCE in types) daily(DistanceRecord.DISTANCE_TOTAL, start, end) { date, r ->
            change(date) { it.copy(distanceM = r[DistanceRecord.DISTANCE_TOTAL]?.inMeters) }
        }
        if (HealthType.CALORIES in types) daily(TotalCaloriesBurnedRecord.ENERGY_TOTAL, start, end) { date, r ->
            change(date) { it.copy(kcalBurned = r[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories) }
        }
        if (HealthType.HEART_RATE in types) daily(HeartRateRecord.BPM_AVG, start, end) { date, r ->
            change(date) { it.copy(heartRate = r[HeartRateRecord.BPM_AVG]) }
        }
        if (HealthType.RESTING_HEART_RATE in types) daily(RestingHeartRateRecord.BPM_AVG, start, end) { date, r ->
            change(date) { it.copy(restingHeartRate = r[RestingHeartRateRecord.BPM_AVG]) }
        }
        // Sleep belongs to the day of waking up, so each day runs from 18:00 to 18:00.
        if (HealthType.SLEEP in types) {
            val evening = LocalTime.of(18, 0)
            daily(SleepSessionRecord.SLEEP_DURATION_TOTAL, from.minusDays(1).atTime(evening), to.atTime(evening)) { before, r ->
                change(before.plusDays(1)) { day -> day.copy(sleepHours = r[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.let { it.toMinutes() / 60f }) }
            }
        }
        if (HealthType.WEIGHT in types) {
            records(WeightRecord::class, start, end).groupBy { day(it.time, it.zoneOffset) }.forEach { (date, all) ->
                change(date) { it.copy(weightKg = all.minBy { w -> w.time }.weight.inKilograms.toFloat()) }
            }
        }
        if (HealthType.BLOOD_PRESSURE in types) {
            records(BloodPressureRecord::class, start, end).groupBy { day(it.time, it.zoneOffset) }.forEach { (date, all) ->
                val last = all.maxBy { it.time }
                change(date) {
                    it.copy(systolic = last.systolic.inMillimetersOfMercury.toInt(), diastolic = last.diastolic.inMillimetersOfMercury.toInt())
                }
            }
        }
        if (HealthType.EXERCISE in types) {
            records(ExerciseSessionRecord::class, start, end).groupBy { day(it.startTime, it.startZoneOffset) }.forEach { (date, all) ->
                change(date) { day ->
                    day.copy(exercises = all.map { ExerciseSession(kind(it.exerciseType), Duration.between(it.startTime, it.endTime).toMinutes().toInt()) })
                }
            }
        }
        return days.values.filter { it != HealthDay(it.date) }
    }

    private suspend fun <T : Any> daily(
        metric: AggregateMetric<T>, start: LocalDateTime, end: LocalDateTime, use: (LocalDate, AggregationResult) -> Unit
    ) {
        client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(metric), TimeRangeFilter.between(start, end), Period.ofDays(1)))
            .forEach { use(it.startTime.toLocalDate(), it.result) }
    }

    /** Follows every page. */
    private suspend fun <T : Record> records(type: KClass<T>, start: LocalDateTime, end: LocalDateTime): List<T> {
        val all = mutableListOf<T>()
        var page: String? = null
        do {
            val response = client.readRecords(ReadRecordsRequest(type, TimeRangeFilter.between(start, end), pageToken = page))
            all += response.records
            page = response.pageToken
        } while (!page.isNullOrEmpty())
        return all
    }

    private fun day(time: Instant, offset: ZoneOffset?): LocalDate =
        time.atZone(offset ?: ZoneId.systemDefault()).toLocalDate()

    private fun kind(type: Int) = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> ExerciseKind.STRENGTH
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> ExerciseKind.CARDIO
        else -> ExerciseKind.OTHER
    }

    companion object {
        fun permission(type: HealthType): String = HealthPermission.getReadPermission(
            when (type) {
                HealthType.STEPS -> StepsRecord::class
                HealthType.DISTANCE -> DistanceRecord::class
                HealthType.EXERCISE -> ExerciseSessionRecord::class
                HealthType.SLEEP -> SleepSessionRecord::class
                HealthType.WEIGHT -> WeightRecord::class
                HealthType.HEART_RATE -> HeartRateRecord::class
                HealthType.RESTING_HEART_RATE -> RestingHeartRateRecord::class
                HealthType.BLOOD_PRESSURE -> BloodPressureRecord::class
                HealthType.CALORIES -> TotalCaloriesBurnedRecord::class
            }
        )

        const val HISTORY = "android.permission.health.READ_HEALTH_DATA_HISTORY"
        const val BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"
        val READ_ALL: Set<String> get() = HealthType.entries.map(::permission).toSet()
    }
}
