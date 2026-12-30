package com.example.buildit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.buildit.data.PlanImporter
import com.example.buildit.data.PlanRepository
import com.example.buildit.data.UserSettings
import com.example.buildit.data.UserSettingsRepository
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.data.db.GoalEntity
import com.example.buildit.domain.EditScope
import com.example.buildit.domain.FixedPayment
import com.example.buildit.domain.FreeBlock
import com.example.buildit.domain.RenewalMode
import com.example.buildit.domain.ShortGoals
import com.example.buildit.domain.TaskEdit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExtrasTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = TestClock(LocalDateTime.parse("2027-01-12T06:00"))
    private val databases = mutableListOf<BuildItDatabase>()

    private fun newDb(): BuildItDatabase = Room.inMemoryDatabaseBuilder(context, BuildItDatabase::class.java).allowMainThreadQueries().build().also { databases += it }

    @Before fun freshSettings() = runBlocking { UserSettingsRepository(context).update { UserSettings() } }
    @After fun close() = databases.forEach { it.close() }

    @Test fun extrasSurviveABackupAndRestore() = runBlocking {
        val container = AppContainer(context, clock, newDb())
        val extras = container.repository.extras
        container.repository.plans()
        extras.updateFreeBlocks { listOf(FreeBlock(1, "18:00", "20:00")) }
        extras.updateInterests { listOf("Cinema") }
        extras.togglePrep(LocalDate.parse("2027-01-11"), "s:Rice")
        extras.updateMoney { it.copy(payPaise = 5_000_00, payments = listOf(FixedPayment("r", "Rent", 1_000_00, 1, "2027-01"))) }

        val other = AppContainer(context, clock, newDb())
        other.backup.restore(other.backup.parse(container.backup.export(LocalDate.parse("2027-01-12"))))
        val restored = other.repository.extras
        assertEquals(extras.freeBlocks(), restored.freeBlocks())
        assertEquals(listOf("Cinema"), restored.interests())
        assertEquals(setOf("s:Rice"), restored.prepTicks(LocalDate.parse("2027-01-11")))
        assertEquals(extras.money(), restored.money())
    }

    @Test fun goalsForNextYearAreAddedWithTheNewPlan() = runBlocking {
        val repository = AppContainer(context, clock, newDb()).repository
        val old = repository.plans().single()
        repository.extras.saveNextGoals(old.end.year, listOf("Run 5 km", "", "Read more"))
        val new = repository.renew(old.end.plusDays(1), RenewalMode.START_OVER, carryGoals = false)
        assertEquals(listOf("Run 5 km", "Read more"), repository.goals(new).map { it.title })
    }

    @Test fun weekAndMonthGoalsAreNotCarriedIntoNextYear() = runBlocking {
        val repository = AppContainer(context, clock, newDb()).repository
        val old = repository.plans().single()
        val today = LocalDate.parse("2027-01-12")
        listOf(ShortGoals.weekKey(today), ShortGoals.monthKey(today), old.quarters.first().id).forEachIndexed { i, key ->
            repository.saveGoal(GoalEntity("mine$i", "Mine $i", "must_finish", planId = old.id, quarterId = key))
        }
        val new = repository.renew(old.end.plusDays(1), RenewalMode.START_OVER, carryGoals = true)
        val carried = repository.goals(new).map { it.title }
        assertTrue("Mine 2" in carried)
        assertTrue("Mine 0" !in carried && "Mine 1" !in carried)
    }

    /** The plan that ships in the clean build: empty, and filled in by its user. */
    @Test fun cleanSlateTakesMyOwnTasksAndMakesGoodDays() = runBlocking {
        val db = newDb()
        val importer = PlanImporter(db, context) { File("src/clean/assets/$it").inputStream() }
        val early = TestClock(LocalDateTime.parse("2026-12-29T06:00"))
        val repository = PlanRepository(db, UserSettingsRepository(context), early) { importer.importIfNeeded() }
        val today = LocalDate.parse("2026-12-29")

        val empty = repository.day(today)
        assertTrue(empty.hasPlan && !empty.isWarmup && empty.tasks.isEmpty())
        assertEquals("2027", repository.plans().single().title)
        listOf("07:00", "13:00", "19:00").forEachIndexed { i, at ->
            repository.saveEdit(TaskEdit(today, "u-$i", at, 30, "Task $i", isAdded = true, scope = EditScope.WEEKDAY))
        }
        val aWeekLater = LocalDate.parse("2027-01-05")
        assertEquals(3, repository.day(aWeekLater).tasks.size)
        repository.day(aWeekLater).tasks.forEach { repository.tick(aWeekLater, it.id) }
        assertTrue(repository.facts(aWeekLater, aWeekLater).single().isGood)
    }
}
