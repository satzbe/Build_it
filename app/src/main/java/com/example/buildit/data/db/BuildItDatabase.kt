package com.example.buildit.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlanDayEntity::class,
        PlanTaskEntity::class,
        DayLogEntity::class,
        TaskTickEntity::class,
        ProblemCorrectionEntity::class,
        GoalEntity::class,
        UserPlanEditEntity::class,
        AppMetadataEntity::class,
        PlanEntity::class,
        TimeOffEntity::class,
        ReviewEntity::class,
        HealthDayEntity::class
    ],
    version = BuildItDatabase.VERSION,
    exportSchema = true
)
abstract class BuildItDatabase : RoomDatabase() {
    abstract fun planDao(): PlanDao
    abstract fun dayLogDao(): DayLogDao
    abstract fun healthDao(): HealthDao
    abstract fun taskTickDao(): TaskTickDao
    abstract fun problemCorrectionDao(): ProblemCorrectionDao
    abstract fun goalDao(): GoalDao
    abstract fun userPlanEditDao(): UserPlanEditDao
    abstract fun metadataDao(): MetadataDao
    abstract fun timeOffDao(): TimeOffDao
    abstract fun reviewDao(): ReviewDao

    companion object {
        const val VERSION = 4

        @Volatile
        private var INSTANCE: BuildItDatabase? = null

        /** Version 2: more than one yearly plan, time off, reviews, longer-lasting edits. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `plans` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `start` TEXT NOT NULL, `end` TEXT NOT NULL, `source` TEXT NOT NULL, `libraryJson` TEXT NOT NULL, PRIMARY KEY(`id`))")
                // Version 1 only ever held the 2027 plan.
                db.execSQL("INSERT INTO plans (id, title, start, `end`, source, libraryJson) SELECT '2027-01-04', '2027', '2027-01-04', '2027-12-31', 'imported', jsonContent FROM plan_library WHERE `key` = 'library_json'")
                db.execSQL("DROP TABLE plan_library")
                db.execSQL("CREATE TABLE IF NOT EXISTS `time_off` (`date` TEXT NOT NULL, PRIMARY KEY(`date`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `reviews` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `periodStart` TEXT NOT NULL, `periodEnd` TEXT NOT NULL, `wentWell` TEXT NOT NULL, `didNot` TEXT NOT NULL, `change` TEXT NOT NULL, `lastChangeWorked` INTEGER, `done` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("ALTER TABLE goals ADD COLUMN `planId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE goals ADD COLUMN `quarterId` TEXT")
                db.execSQL("ALTER TABLE goals ADD COLUMN `why` TEXT")
                db.execSQL("ALTER TABLE goals ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_plan_edits ADD COLUMN `scope` TEXT NOT NULL DEFAULT 'day'")
                db.execSQL("ALTER TABLE user_plan_edits ADD COLUMN `isAdded` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Version 3: steps, water and sleep, entered by hand. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE day_logs ADD COLUMN `steps` INTEGER")
                db.execSQL("ALTER TABLE day_logs ADD COLUMN `waterGlasses` INTEGER")
                db.execSQL("ALTER TABLE day_logs ADD COLUMN `sleepHours` REAL")
            }
        }

        /** Version 4: daily summaries read from Health Connect. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `health_days` (`date` TEXT NOT NULL, `steps` INTEGER, `distanceM` REAL, `kcalBurned` REAL, `sleepHours` REAL, `weightKg` REAL, `heartRate` INTEGER, `restingHeartRate` INTEGER, `systolic` INTEGER, `diastolic` INTEGER, `exercisesJson` TEXT NOT NULL, `source` TEXT NOT NULL, `syncedAt` INTEGER NOT NULL, PRIMARY KEY(`date`))")
            }
        }

        fun getDatabase(context: Context): BuildItDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BuildItDatabase::class.java,
                    "buildit_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
        }
    }
}
