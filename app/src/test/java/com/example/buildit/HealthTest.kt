package com.example.buildit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.buildit.data.UserSettings
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.data.health.HealthSource
import com.example.buildit.data.health.HealthSync
import com.example.buildit.data.health.SyncResult
import com.example.buildit.domain.ExerciseKind
import com.example.buildit.domain.ExerciseMatch
import com.example.buildit.domain.ExerciseSession
import com.example.buildit.domain.HealthDay
import com.example.buildit.domain.HealthType
import com.example.buildit.domain.PlannedTask
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime

private class FakeHealth : HealthSource {
    var types = HealthType.entries.toSet()
    var days = listOf<HealthDay>()
    var fails = false
    var asked: Pair<LocalDate, LocalDate>? = null

    override suspend fun granted() = types

    override suspend fun read(from: LocalDate, to: LocalDate, types: Set<HealthType>): List<HealthDay> {
        asked = from to to
        if (fails) throw IOException("stopped halfway")
        return days.filter { it.date in from..to }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HealthTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = TestClock(LocalDateTime.parse("2027-04-07T20:00"))
    private val db = Room.inMemoryDatabaseBuilder(context, BuildItDatabase::class.java).allowMainThreadQueries().build()
    private val fake = FakeHealth()
    private val container = AppContainer(context, clock, db, fake)
    private val repository = container.repository
    private val sync = container.health
    private val today = LocalDate.parse("2027-04-07")

    @Before fun freshSettings() = runBlocking { container.settings.update { UserSettings(startWeightKg = 80f) } }
    @After fun close() = db.close()

    private fun gym(minutes: Int) = listOf(ExerciseSession(ExerciseKind.STRENGTH, minutes))
    private suspend fun trained() = repository.day(today).ticks["train"]

    @Test fun withoutPermissionNothingIsReadOrChanged() = runBlocking {
        fake.types = emptySet()
        assertEquals(SyncResult.NOT_CONNECTED, sync.sync())
        assertNull(fake.asked)
        assertNull(repository.day(today).health)
        assertNull(sync.lastSync())
    }

    @Test fun onlyAllowedTypesAreTakenAndNoDataIsNeverZero() = runBlocking {
        fake.types = setOf(HealthType.STEPS)
        fake.days = listOf(HealthDay(today, steps = 4200, sleepHours = 7f))
        assertEquals(SyncResult.DONE, sync.sync())
        val day = repository.day(today)
        assertEquals(4200, day.steps)
        assertNull(day.sleepHours)
        assertNull(repository.day(today.minusDays(1)).steps)
    }

    @Test fun typedValuesWinOverRecordedOnes() = runBlocking {
        fake.days = listOf(HealthDay(today, steps = 4200, weightKg = 79f, sleepHours = 6f))
        sync.sync()
        assertEquals(79f, repository.lastWeight(today.plusDays(1)))
        repository.updateLog(today) { it.copy(steps = 9000, weight = 78.5f) }
        val fact = repository.facts(today, today).single()
        assertEquals(9000, fact.steps)
        assertEquals(78.5f, fact.weight)
        assertEquals(6f, fact.sleepHours)
        assertEquals(78.5f, repository.lastWeight(today.plusDays(1)))
    }

    @Test fun removedPermissionKeepsSavedValues() = runBlocking {
        fake.days = listOf(HealthDay(today, steps = 4200, sleepHours = 7f))
        sync.sync()
        fake.types = setOf(HealthType.SLEEP)
        fake.days = listOf(HealthDay(today, sleepHours = 8f))
        sync.sync()
        assertEquals(4200, repository.day(today).steps)
        assertEquals(8f, repository.day(today).sleepHours)
    }

    @Test fun lateDataIsPickedUpFromTheLastSevenDays() = runBlocking {
        sync.sync()
        assertEquals(today.minusDays(29) to today, fake.asked)
        fake.days = listOf(HealthDay(today.minusDays(6), steps = 100))
        sync.sync()
        assertEquals(today.minusDays(6) to today, fake.asked)
        assertEquals(100, repository.day(today.minusDays(6)).steps)
    }

    @Test fun afterMidnightTheNewDayIsRead() = runBlocking {
        sync.sync()
        clock.now = LocalDateTime.parse("2027-04-08T00:01")
        sync.sync()
        assertEquals(today.plusDays(1), fake.asked!!.second)
    }

    @Test fun aSyncThatFailsChangesNothing() = runBlocking {
        fake.days = listOf(HealthDay(today, steps = 4200))
        sync.sync()
        val before = sync.lastSync()
        clock.now = clock.now.plusHours(1)
        fake.fails = true
        assertEquals(SyncResult.FAILED, sync.sync())
        assertEquals(4200, repository.day(today).steps)
        assertEquals(before, sync.lastSync())
    }

    @Test fun recordedTrainingTicksOnceAndStaysRemoved() = runBlocking {
        fake.days = listOf(HealthDay(today, exercises = gym(45)))
        sync.sync()
        assertEquals(HealthSync.SOURCE, trained()!!.source)
        repository.setTicks(today, mapOf("train" to null))
        sync.sync()
        assertNull(trained())
    }

    @Test fun shortOrWrongExerciseDoesNotTick() = runBlocking {
        // 7 April is a strength day.
        fake.days = listOf(HealthDay(today, exercises = gym(19) + ExerciseSession(ExerciseKind.CARDIO, 60)))
        sync.sync()
        assertNull(trained())
    }

    @Test fun walkAndCardioDaysAcceptWalkingRunningOrCycling() {
        val cardio = listOf(ExerciseSession(ExerciseKind.CARDIO, 20))
        for (kind in listOf("cardio", "walk")) {
            val task = PlannedTask("train", "07:30", 30, "Move", kind = kind)
            assertTrue(ExerciseMatch.fits(task, cardio))
            assertFalse(ExerciseMatch.fits(task, gym(60)))
        }
        assertNull(ExerciseMatch.trainingTask(listOf(PlannedTask("snack", "17:00", 10, "Snack"))))
    }

    @Test fun healthDaysAreInTheBackup() = runBlocking {
        fake.days = listOf(HealthDay(today, steps = 4200, exercises = gym(45)))
        sync.sync()
        val json = container.backup.export(today)
        repository.setTicks(today, mapOf("train" to null))
        container.backup.restore(container.backup.parse(json))
        assertEquals(4200, repository.day(today).steps)
        assertEquals(gym(45), repository.day(today).health!!.exercises)
    }
}
