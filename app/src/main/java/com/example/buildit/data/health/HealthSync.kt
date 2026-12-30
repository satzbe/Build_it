package com.example.buildit.data.health

import androidx.room.withTransaction
import com.example.buildit.data.PlanRepository
import com.example.buildit.data.db.AppMetadataEntity
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.data.db.HealthDayEntity
import com.example.buildit.domain.ExerciseMatch
import com.example.buildit.domain.HealthDay
import com.example.buildit.domain.HealthType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate

enum class SyncResult { DONE, NOT_CONNECTED, FAILED }

/** Copies daily summaries from [source] into the database, then ticks training that was recorded. */
class HealthSync(
    private val db: BuildItDatabase,
    private val source: HealthSource,
    private val repository: PlanRepository,
    private val clock: Clock
) {
    private val mutex = Mutex()

    suspend fun granted(): Set<HealthType> = try {
        source.granted()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Health Connect not answering counts as not connected; the saved values stay.
        emptySet()
    }

    /** Milliseconds of the last good sync, or null if there was none. */
    suspend fun lastSync(): Long? = db.metadataDao().getMetadata(LAST_SYNC)?.toLongOrNull()

    /** [allAgain] reloads a month, after a permission was added. */
    suspend fun sync(allAgain: Boolean = false): SyncResult = mutex.withLock {
        val types: Set<HealthType>
        val from: LocalDate
        val to = repository.today()
        val days: List<HealthDay>
        try {
            types = source.granted()
            if (types.isEmpty()) return@withLock SyncResult.NOT_CONNECTED
            // Apps can sync late, so the last week is always read again.
            from = to.minusDays(if (allAgain || lastSync() == null) FIRST_DAYS else LATE_DAYS)
            // Everything is read before anything is saved: a read that fails halfway changes nothing.
            days = source.read(from, to, types)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Rate limit, permission just removed, Health Connect busy: keep what is saved.
            return@withLock SyncResult.FAILED
        }
        save(from, to, types, days.associateBy { it.date })
        days.filter { it.exercises.isNotEmpty() }.forEach { tickTraining(it) }
        repository.healthChanged()
        SyncResult.DONE
    }

    /** Types that are not allowed keep what was saved while they were. */
    private suspend fun save(from: LocalDate, to: LocalDate, types: Set<HealthType>, read: Map<LocalDate, HealthDay>) = db.withTransaction {
        val old = db.healthDao().getRange(from.toString(), to.toString()).associateBy { it.date }
        val now = clock.millis()
        generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.forEach { date ->
            val saved = old[date.toString()]?.toDay() ?: HealthDay(date)
            val new = read[date] ?: HealthDay(date)
            val merged = HealthDay(
                date = date,
                steps = if (HealthType.STEPS in types) new.steps else saved.steps,
                distanceM = if (HealthType.DISTANCE in types) new.distanceM else saved.distanceM,
                kcalBurned = if (HealthType.CALORIES in types) new.kcalBurned else saved.kcalBurned,
                sleepHours = if (HealthType.SLEEP in types) new.sleepHours else saved.sleepHours,
                weightKg = if (HealthType.WEIGHT in types) new.weightKg else saved.weightKg,
                heartRate = if (HealthType.HEART_RATE in types) new.heartRate else saved.heartRate,
                restingHeartRate = if (HealthType.RESTING_HEART_RATE in types) new.restingHeartRate else saved.restingHeartRate,
                systolic = if (HealthType.BLOOD_PRESSURE in types) new.systolic else saved.systolic,
                diastolic = if (HealthType.BLOOD_PRESSURE in types) new.diastolic else saved.diastolic,
                exercises = if (HealthType.EXERCISE in types) new.exercises else saved.exercises
            )
            if (merged != HealthDay(date) || date.toString() in old) db.healthDao().insert(HealthDayEntity.of(merged, SOURCE, now))
        }
        db.metadataDao().setMetadata(AppMetadataEntity(LAST_SYNC, now.toString()))
    }

    /** Only once for a task on a day, so a tick the user removes stays removed. */
    private suspend fun tickTraining(health: HealthDay) {
        val day = repository.day(health.date)
        if (!day.hasPlan) return
        val task = ExerciseMatch.trainingTask(day.tasks) ?: return
        if (!ExerciseMatch.fits(task, health.exercises)) return
        val key = "hc_ticked:${health.date}:${task.id}"
        if (db.metadataDao().getMetadata(key) != null) return
        repository.tick(health.date, task.id, source = SOURCE)
        db.metadataDao().setMetadata(AppMetadataEntity(key, "1"))
    }

    companion object {
        const val SOURCE = "health_connect"
        private const val LAST_SYNC = "hc_sync"
        private const val FIRST_DAYS = 29L
        private const val LATE_DAYS = 6L
    }
}
