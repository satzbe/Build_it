package com.example.buildit

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.buildit.domain.AttachedFile
import com.example.buildit.data.BackupException
import com.example.buildit.data.PlanImporter
import com.example.buildit.data.UserSettings
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.data.db.GoalEntity
import com.example.buildit.data.db.HealthDayEntity
import com.example.buildit.domain.HealthDay
import com.example.buildit.data.db.ReviewEntity
import com.example.buildit.domain.EditScope
import com.example.buildit.domain.PeriodStats
import com.example.buildit.domain.RenewalMode
import com.example.buildit.domain.TaskEdit
import com.example.buildit.reminders.ReminderActionReceiver
import com.example.buildit.reminders.ReminderPresenter
import com.example.buildit.reminders.ReminderScheduler
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** A clock that tests can move, including to another time zone. */
class TestClock(var now: LocalDateTime, private var id: ZoneId = ZoneId.of("Asia/Kolkata")) : Clock() {
    override fun getZone(): ZoneId = id
    override fun withZone(zone: ZoneId): Clock = apply { id = zone }
    override fun instant(): Instant = now.atZone(id).toInstant()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = TestClock(LocalDateTime.parse("2027-01-11T06:00"))
    private val databases = mutableListOf<BuildItDatabase>()

    private fun newDb(): BuildItDatabase = Room.inMemoryDatabaseBuilder(context, BuildItDatabase::class.java).allowMainThreadQueries().build().also { databases += it }
    private fun container(db: BuildItDatabase = newDb()) = AppContainer(context, clock, db)
    private fun d(text: String) = LocalDate.parse(text)

    @Before fun freshSettings() = runBlocking { container().settings.update { UserSettings() } }
    @After fun close() = databases.forEach { it.close() }

    // ---- Import and upgrade ----

    @Test fun stoppedImportLeavesNothingAndCanRunAgain() = runBlocking {
        val db = newDb()
        val broken = PlanImporter(db, context) { name ->
            val stream = context.assets.open(name)
            if (name != "plan_days.json") stream else object : java.io.InputStream() {
                private var left = 100_000
                override fun read(): Int = if (left-- > 0) stream.read() else throw IOException("stopped halfway")
            }
        }
        assertTrue(runCatching { broken.importIfNeeded() }.isFailure)
        assertEquals(0, db.planDao().getDayCount())
        assertEquals(0, db.planDao().getPlans().size)
        PlanImporter(db, context).importIfNeeded()
        assertEquals(363, db.planDao().getDayCount())
        assertEquals(3210, db.planDao().getTaskCount())
    }

    @Test fun upgradeFromVersionOneKeepsEverything() = runBlocking {
        val name = "upgrade_test"
        context.deleteDatabase(name)
        val schema = Json.parseToJsonElement(File("schemas/com.example.buildit.data.db.BuildItDatabase/1.json").readText()).jsonObject.getValue("database").jsonObject
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
                        val table = entity.getValue("tableName").jsonPrimitive.content
                        fun sql(text: String) = db.execSQL(text.replace("\${TABLE_NAME}", table))
                        sql(entity.getValue("createSql").jsonPrimitive.content)
                        entity["indices"]?.jsonArray?.forEach { sql(it.jsonObject.getValue("createSql").jsonPrimitive.content) }
                    }
                    schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        )
        val library = context.assets.open("plan_library.json").bufferedReader().readText()
        helper.writableDatabase.apply {
            execSQL("INSERT INTO plan_library VALUES ('library_json', ?)", arrayOf(library))
            execSQL("INSERT INTO app_metadata VALUES ('imported', 'true')")
            execSQL("INSERT INTO plan_days VALUES ('2027-01-11', 0, 6)")
            execSQL("INSERT INTO task_ticks VALUES ('2027-01-11', 'train', 1, 0, 'manual', 5)")
            execSQL("INSERT INTO day_logs VALUES ('2027-01-11', 0, 81.5, NULL, 'note', 5000)")
            execSQL("INSERT INTO user_plan_edits VALUES ('2027-01-11', 'train', '07:30', NULL, NULL, NULL, 0)")
        }
        helper.close()

        // Room compares every table with what it expects and fails if the upgrade got one wrong.
        val db = Room.databaseBuilder(context, BuildItDatabase::class.java, name).addMigrations(BuildItDatabase.MIGRATION_1_2, BuildItDatabase.MIGRATION_2_3, BuildItDatabase.MIGRATION_3_4).allowMainThreadQueries().build().also { databases += it }
        val repository = container(db).repository
        assertEquals(d("2027-12-31"), repository.plans().single().end)
        val day = repository.day(d("2027-01-11"))
        assertTrue(day.ticks.getValue("train").done)
        assertEquals(81.5f, day.log!!.weight!!, 0.001f)
        assertEquals("day", db.userPlanEditDao().getEditsForDate("2027-01-11").single().scope)
        assertTrue(repository.goals(repository.plans().single()).any { it.title.startsWith("Resume v1") })
    }

    // ---- Targets come from the plan ----

    @Test fun quarterTargetsComeFromThePlan() = runBlocking {
        val q1 = container().repository.plans().single().quarters.first()
        assertEquals(listOf(70, 35, 46, 24), listOf(q1.goodDays, q1.strength, q1.dsaTotalByEnd, q1.sqlTotalByEnd))
    }

    // ---- Daily use ----

    @Test fun busyDayKeepsTicksAndCorrectionsCount() = runBlocking {
        val repository = container().repository
        val today = d("2027-01-11")
        val dsa = repository.day(today).tasks.first { it.dsa != null }
        assertTrue(repository.tick(today, dsa.id))
        assertFalse("ticking twice changes nothing", repository.tick(today, dsa.id))
        repository.adjustProblems(today, dsa, isDsa = true, delta = 2)
        repository.updateLog(today) { it.copy(isBusyDay = true) }
        assertEquals(3, repository.day(today).tasks.size)
        val fact = repository.facts(today, today).single()
        assertEquals((dsa.dsa ?: 0) + 2, fact.totals.totalDsa)
        repository.updateLog(today) { it.copy(isBusyDay = false) }
        assertTrue(repository.day(today).ticks.containsKey(dsa.id))
    }

    @Test fun editsRestoreAndPastDays() = runBlocking {
        val repository = container().repository
        val friday = d("2027-01-15")
        repository.saveEdit(TaskEdit(friday, "train", at = "07:45", scope = EditScope.WEEKDAY))
        assertEquals("07:45", repository.day(friday).tasks.first { it.id == "train" }.at)
        assertEquals("07:45", repository.day(friday.plusWeeks(10)).tasks.first { it.id == "train" }.at)
        assertNotEquals("07:45", repository.day(friday.minusDays(2)).tasks.first { it.id == "train" }.at)
        assertTrue(runCatching { repository.saveEdit(TaskEdit(d("2027-01-10"), "train", at = "05:00")) }.isFailure)
        repository.restoreOriginalPlan()
        assertNotEquals("07:45", repository.day(friday).tasks.first { it.id == "train" }.at)
    }

    @Test fun homeTrainingReplacesGymFromTodayOn() = runBlocking {
        val c = container()
        c.settings.update { it.copy(trainAtHome = true) }
        assertEquals("Home strength", c.repository.day(d("2027-01-11")).tasks.first { it.isStrength }.title)
        clock.now = LocalDateTime.parse("2027-01-12T06:00")
        assertTrue("past days keep what was planned", c.repository.day(d("2027-01-11")).tasks.first { it.isStrength }.title.startsWith("Gym A"))
    }

    // ---- A new year ----

    @Test fun nextYearKeepsHistoryAndCanBeDoneAgain() = runBlocking {
        val repository = container().repository
        clock.now = LocalDateTime.parse("2027-12-20T09:00")
        val old = repository.plans().single()
        val goals = repository.goals(old)
        repository.saveGoal(goals.first().copy(completed = true))
        repository.tick(d("2027-12-20"), "train")

        val new = repository.renew(d("2028-01-01"), RenewalMode.START_OVER, carryGoals = true)
        assertEquals("2028", new.title)
        assertEquals(d("2028-12-31"), new.end)
        val days = repository.days(new.start, new.end)
        assertEquals(366, days.size)
        assertTrue(days.all { it.hasPlan && it.tasks.isNotEmpty() })
        assertEquals(repository.day(d("2027-01-04")).tasks.map { it.title }, repository.day(d("2028-01-03")).tasks.map { it.title })
        assertTrue("old ticks stay", repository.day(d("2027-12-20")).ticks.containsKey("train"))
        assertEquals("the old plan still runs until its end", "2027", repository.planFor(d("2027-12-31")).title)
        assertEquals("2028", repository.planFor(d("2028-01-01")).title)
        assertEquals(goals.size - 1, repository.goals(new).size)
        assertEquals(new.start, new.quarters.first().start)
        assertEquals(new.end, new.quarters.last().end)
        assertTrue(new.quarters.all { it.goodDays in 1..92 })
        assertNotNull(new.weeklyTargets(d("2028-01-03")))
        assertEquals(6000, new.stepGoal(d("2028-01-01")))
        assertEquals("problem goals are reachable", new.quarters.last().dsaTotalByEnd, days.sumOf { day -> day.tasks.sumOf { it.dsa ?: 0 } })

        clock.now = LocalDateTime.parse("2028-12-20T09:00")
        val third = repository.renew(d("2029-01-01"), RenewalMode.KEEP_GOING, carryGoals = false)
        assertEquals(365, repository.days(third.start, third.end).count { it.hasPlan })
        assertEquals(3, repository.plans().size)
        assertTrue(repository.goals(third).isEmpty())
        assertTrue(runCatching { repository.renew(d("2029-05-01"), RenewalMode.START_OVER, false) }.isFailure)
    }

    @Test fun onlyAFuturePlanCanBeRemoved() = runBlocking {
        val repository = container().repository
        clock.now = LocalDateTime.parse("2027-12-20T09:00")
        assertFalse(repository.canRemove(repository.plans().single()))
        val new = repository.renew(d("2028-01-01"), RenewalMode.KEEP_GOING, false)
        repository.removeFuturePlan(new)
        assertEquals(1, repository.plans().size)
        assertFalse(repository.day(d("2028-01-05")).hasPlan)
        assertTrue(repository.day(d("2027-12-31")).hasPlan)
        repository.renew(d("2028-01-01"), RenewalMode.START_OVER, false)
        clock.now = LocalDateTime.parse("2028-01-01T09:00")
        assertFalse("a running plan stays", repository.canRemove(repository.plans().last()))
    }

    @Test fun runContinuesIntoTheNewYear() = runBlocking {
        val repository = container().repository
        clock.now = LocalDateTime.parse("2028-01-02T20:00")
        repository.renew(d("2028-01-01"), RenewalMode.START_OVER, false).also { assertEquals("2028", it.title) }
        (0L..99L).forEach { back ->
            val date = d("2028-01-02").minusDays(back)
            repository.day(date).tasks.take(6).forEach { repository.tick(date, it.id) }
        }
        assertEquals("longer than the first look back", 100, repository.run())
        assertEquals(31, PeriodStats.of(repository.facts(d("2027-12-01"), d("2027-12-31"))).goodDays)
    }

    // ---- Backup ----

    @Test fun backupRestoresEveryTable() = runBlocking {
        val db = newDb()
        val c = container(db)
        val today = d("2027-01-11")
        c.settings.update { UserSettings(startWeightKg = 82.5f, kcalLevel = 2150, onboardingDone = true) }
        c.repository.tick(today, "train", differently = true)
        c.repository.updateLog(today) { it.copy(weight = 81.4f, note = "Ünïcode “quotes” ₹", unplannedSpending = 15000) }
        c.repository.adjustProblems(today, c.repository.day(today).tasks.first { it.dsa != null }, true, 1)
        c.repository.saveEdit(TaskEdit(today, "train", at = "09:00"))
        c.repository.setTimeOff(d("2027-02-01"), d("2027-02-03"), true)
        c.repository.saveGoal(GoalEntity("x", "Goal", "must_finish", planId = "2027-01-04", targetValue = 1.5f))
        c.repository.saveReview(ReviewEntity("week:2027-01-10", "week", "2027-01-04", "2027-01-10", change = "Sleep", lastChangeWorked = true, done = true))
        c.repository.renew(d("2028-01-01"), RenewalMode.START_OVER, true)
        db.healthDao().insert(HealthDayEntity.of(HealthDay(today, steps = 4200), "health_connect", 1))
        val text = c.backup.export(today)
        val before = Json.parseToJsonElement(text)
        val file = c.backup.parse(text)
        assertTrue("every table has something in it", file.tables.values.all { it.rows.isNotEmpty() })
        assertEquals(12, file.tables.size)
        assertEquals(1, c.backup.summary(file).ticks)
        assertEquals(listOf("2027", "2028"), c.backup.summary(file).plans)

        // A new phone: empty database, other settings.
        val fresh = container()
        fresh.settings.update { UserSettings() }
        fresh.backup.restore(file)
        fresh.repository.reloadAll()
        assertEquals(before, Json.parseToJsonElement(fresh.backup.export(today)))
        assertEquals(82.5f, fresh.settings.current().startWeightKg)
        assertEquals("09:00", fresh.repository.day(today).tasks.first { it.id == "train" }.at)
    }

    @Test fun dayNotesFilesAndAlarmChoiceSurviveBackup() = runBlocking {
        val c = container()
        val day = d("2027-04-07")
        c.repository.plans()
        val long = "Squat\n".repeat(200)
        c.repository.updateLog(day) { it.copy(note = long) }
        c.repository.extras.updateJournal(day) { it.withTaskNote("train", "5x5").attach(AttachedFile("content://a", "a.pdf")) }
        c.repository.setAlarmTask("snack", true)
        val json = c.backup.export(day)

        val other = container()
        other.backup.restore(other.backup.parse(json))
        assertEquals(long, other.repository.day(day).log?.note)
        assertEquals("5x5", other.repository.extras.journal(day).taskNotes["train"])
        assertEquals("a.pdf", other.repository.extras.journal(day).files.single().name)
        assertEquals(setOf("snack"), other.repository.extras.alarmTasks())
    }

    @Test fun backupFileCarriesItsDate() = runBlocking {
        val c = container()
        val today = d("2027-01-11")
        c.repository.plans()
        assertEquals(null, c.settings.current().lastBackupDate)
        val file = c.backup.parse(c.backup.export(today))
        assertEquals("2027-01-11", file.settings.lastBackupDate)

        val fresh = container()
        fresh.settings.update { UserSettings() }
        fresh.backup.restore(file)
        assertEquals("2027-01-11", fresh.settings.current().lastBackupDate)
    }

    @Test fun restoreKeepsLocalNotificationAsked() = runBlocking {
        val c = container()
        c.repository.plans()
        c.settings.update { UserSettings(notificationAsked = true, onboardingDone = true) }
        val file = c.backup.parse(c.backup.export(d("2027-01-11")))

        val fresh = container()
        fresh.settings.update { UserSettings(notificationAsked = false) }
        fresh.backup.restore(file)
        assertFalse(fresh.settings.current().notificationAsked)
        assertTrue(fresh.settings.current().onboardingDone)
    }

    @Test fun badBackupsChangeNothing() = runBlocking {
        val c = container()
        val today = d("2027-01-11")
        c.repository.plans()
        c.repository.tick(today, "train")
        val good = c.backup.export(today)
        fun reason(text: String) = (runCatching { c.backup.parse(text) }.exceptionOrNull() as BackupException).reason
        listOf("", "hello", "{}", "[]", good.take(good.length / 2), good.replace("buildit-backup", "other")).forEach {
            assertEquals(BackupException.Reason.DAMAGED, reason(it))
        }
        assertEquals(BackupException.Reason.NEWER, reason(good.replaceFirst("\"version\":${BuildItDatabase.VERSION}", "\"version\":99")))
        // Looks right but has a row the database must refuse: a task on a day that is not in the plan.
        val file = c.backup.parse(good)
        val broken = file.copy(tables = file.tables + ("plan_days" to file.tables.getValue("plan_days").let { it.copy(rows = it.rows.drop(5)) }))
        assertTrue(runCatching { c.backup.restore(broken) }.exceptionOrNull() is BackupException)
        assertEquals(good, c.backup.export(today))
    }

    // ---- Reminders ----

    private val alarms get() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    @Test fun alarmsNeverDoubleAndFollowThePlan() = runBlocking {
        val c = container()
        c.repository.onScheduleChanged = c.scheduler::reschedule
        c.scheduler.reschedule()
        val first = alarms.size
        assertTrue(first > 5)
        repeat(3) { c.scheduler.reschedule() }
        assertEquals(first, alarms.size)

        c.repository.saveEdit(TaskEdit(d("2027-01-11"), "train", at = "15:00"))
        fun at(text: String) = LocalDateTime.parse(text).atZone(clock.zone).toInstant().toEpochMilli()
        assertTrue(alarms.any { it.triggerAtTime == at("2027-01-11T14:50") })

        c.repository.updateLog(d("2027-01-11"), schedule = true) { it.copy(isBusyDay = true) }
        assertFalse("busy day has no training", alarms.any { it.triggerAtTime == at("2027-01-11T14:50") })
        c.repository.setTimeOff(d("2027-01-11"), d("2027-01-14"), true)
        assertEquals("no reminders on time off", 0, alarms.size)
    }

    @Test fun timeZoneChangeKeepsTheClockTime() = runBlocking {
        val c = container()
        c.scheduler.reschedule()
        val before = alarms.minOf { it.triggerAtTime }
        clock.withZone(ZoneId.of("Asia/Dubai"))
        c.scheduler.reschedule()
        assertEquals("Dubai is 90 minutes behind India", before + 90 * 60_000, alarms.minOf { it.triggerAtTime })
    }

    @Test fun doneOnTheNotificationTicksOnceWithoutTheApp() = runBlocking {
        shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val c = container()
        val manager = shadowOf(context.getSystemService(NotificationManager::class.java))
        val alarm = Intent().putExtra(ReminderScheduler.EXTRA_KEY, "2027-01-11/after/train")
            .putExtra(ReminderScheduler.EXTRA_DATE, "2027-01-11").putExtra(ReminderScheduler.EXTRA_ENDED, "train")
        ReminderPresenter.show(context, c, alarm)
        assertEquals(1, manager.size())
        assertEquals(2, manager.allNotifications.single().actions.size)

        val done = Intent(ReminderActionReceiver.ACTION_DONE).putExtras(alarm)
            .putExtra(ReminderActionReceiver.EXTRA_TAG, "2027-01-11/after/train").putExtra(ReminderActionReceiver.EXTRA_TASK, "train")
        repeat(2) { ReminderActionReceiver.handle(context, c, done) }
        assertEquals(0, manager.size())
        assertEquals(1, c.repository.day(d("2027-01-11")).ticks.size)
        ReminderPresenter.show(context, c, alarm)
        assertEquals("a ticked task stays quiet", 0, manager.size())
    }

    @Test fun snoozeSurvivesAReschedule() = runBlocking {
        val c = container()
        val alarm = Intent().putExtra(ReminderScheduler.EXTRA_KEY, "2027-01-11/after/train").putExtra(ReminderScheduler.EXTRA_DATE, "2027-01-11")
        c.scheduler.reschedule()
        val before = alarms.size
        c.scheduler.snooze(alarm, 10)
        c.scheduler.reschedule()
        assertEquals(before + 1, alarms.size)
    }

    // ---- Settings ----

    @Test fun backupNudgeAndCalorieFloor() = runBlocking {
        assertFalse(UserSettings().backupDue(d("2027-01-11")))
        assertFalse(UserSettings(firstUseDate = "2027-01-01").backupDue(d("2027-01-14")))
        assertTrue(UserSettings(firstUseDate = "2027-01-01").backupDue(d("2027-01-15")))
        assertFalse(UserSettings(firstUseDate = "2027-01-01", lastBackupDate = "2027-01-10").backupDue(d("2027-01-15")))
        val settings = container().settings
        settings.update { it.copy(kcalLevel = 1200, goalWeightKg = 70f) }
        assertEquals(2000, settings.current().kcalLevel)
        settings.update { it.copy(goalWeightKg = null) }
        assertNull("a number can be cleared", settings.current().goalWeightKg)
    }
}
